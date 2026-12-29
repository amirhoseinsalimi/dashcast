package dev.dashcast.app.mirror

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.Display
import android.view.WindowManager
import dev.dashcast.app.DashCastApplication
import dev.dashcast.app.MainActivity
import dev.dashcast.app.R
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.CarMode
import dev.dashcast.app.data.MirrorState
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Foreground service owning the MediaProjection capture session, VirtualDisplay,
 * display rotation updates, and optional keep-awake dimmer.
 */
class ScreenMirrorService : Service() {

    private data class CaptureMetrics(
        val captureWidth: Int,
        val captureHeight: Int,
        val captureDpi: Int,
        val physicalWidth: Int,
        val physicalHeight: Int
    )

    private val app by lazy { application as DashCastApplication }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + DashCastLogger.coroutineExceptionHandler("mirrorService")
    )

    private lateinit var displayManager: DisplayManager
    private lateinit var windowManager: WindowManager
    private lateinit var keepAwakeDimController: KeepAwakeDimController

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var stopRequestedByUser = false
    private var lastWidth = 0
    private var lastHeight = 0
    private var keepAwakeDimPreference = true
    private var mirrorBrightnessPreference = AppPreferences.DEFAULT_MIRROR_BRIGHTNESS

    private val resizeDebounceRunnable = Runnable { updateCaptureMetricsIfChanged() }

    internal var projectionFactory: (Int, Intent) -> MediaProjection? = { code, data ->
        getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data)
    }

    internal var isLockedProvider: () -> Boolean = {
        val keyguard = getSystemService(KeyguardManager::class.java)
        val power = getSystemService(PowerManager::class.java)
        keyguard.isKeyguardLocked || !power.isInteractive
    }

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            mainHandler.post {
                val keyguardLocked = runCatching {
                    getSystemService(KeyguardManager::class.java).isKeyguardLocked
                }.getOrDefault(false)
                val isInteractive = runCatching {
                    getSystemService(PowerManager::class.java).isInteractive
                }.getOrDefault(true)
                val locked = isLockedProvider()
                val nextState = if (!stopRequestedByUser && locked) {
                    MirrorState.STOPPED_BY_LOCK
                } else {
                    MirrorState.STOPPED
                }
                DashCastLogger.i(
                    LogCategory.MIRROR,
                    "projection_on_stop",
                    mapOf(
                        "stopRequestedByUser" to stopRequestedByUser,
                        "locked" to locked,
                        "keyguardLocked" to keyguardLocked,
                        "isInteractive" to isInteractive,
                        "nextState" to nextState.name
                    )
                )
                teardownCapture(nextState)
                stopSelf()
            }
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                mainHandler.removeCallbacks(resizeDebounceRunnable)
                mainHandler.postDelayed(resizeDebounceRunnable, DISPLAY_CHANGE_DEBOUNCE_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        DashCastLogger.d(LogCategory.MIRROR, "service_created")
        displayManager = getSystemService(DisplayManager::class.java)
        windowManager = getSystemService(WindowManager::class.java)
        keepAwakeDimController = KeepAwakeDimController(this)
        ensureNotificationChannel()

        serviceScope.launch {
            combine(
                app.preferences.keepAwakeDimEnabled,
                app.preferences.mirrorBrightness
            ) { enabled, brightness ->
                enabled to brightness
            }.collectLatest { (enabled, brightness) ->
                keepAwakeDimPreference = enabled
                mirrorBrightnessPreference = brightness
                keepAwakeDimController.setBrightness(brightness)
                keepAwakeDimController.setActive(enabled && mediaProjection != null, brightness)
            }
        }

        serviceScope.launch {
            app.preferences.aspectMode.collectLatest { mode ->
                app.sessionRepository.setAspectMode(mode)
                app.mirrorController.setAspectMode(mode)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                DashCastLogger.i(LogCategory.MIRROR, "service_stop_requested")
                stopRequestedByUser = true
                teardownCapture(MirrorState.STOPPED)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                DashCastLogger.i(LogCategory.MIRROR, "service_start_requested")
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                val resultData = intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                if (resultData == null) {
                    DashCastLogger.w(LogCategory.MIRROR, "service_start_missing_data")
                    stopSelf()
                    return START_NOT_STICKY
                }
                val fgStarted = runCatching {
                    startForeground(
                        NOTIFICATION_ID,
                        buildNotification(),
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                    )
                }.onFailure { error ->
                    Log.e(TAG, "Unable to enter mediaProjection foreground state", error)
                    DashCastLogger.e(LogCategory.MIRROR, "foreground_start_failed", throwable = error)
                }.isSuccess

                if (!fgStarted) {
                    app.sessionRepository.setMirrorState(MirrorState.STOPPED)
                    stopSelf()
                    return START_NOT_STICKY
                }
                startCapture(resultCode, resultData)
            }

            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        DashCastLogger.d(LogCategory.MIRROR, "service_destroyed")
        stopRequestedByUser = true
        mainHandler.removeCallbacks(resizeDebounceRunnable)
        val finalState = if (app.sessionRepository.mirrorState.value == MirrorState.STOPPED_BY_LOCK) {
            MirrorState.STOPPED_BY_LOCK
        } else {
            MirrorState.STOPPED
        }
        teardownCapture(finalState)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startCapture(resultCode: Int, resultData: Intent) {
        teardownCapture(MirrorState.STOPPED)
        stopRequestedByUser = false

        val projection = runCatching {
            projectionFactory(resultCode, resultData)
        }.onFailure { error ->
            Log.e(TAG, "MediaProjection acquisition failed", error)
            DashCastLogger.e(LogCategory.MIRROR, "projection_acquire_failed", throwable = error)
        }.getOrNull()

        if (projection == null) {
            DashCastLogger.w(LogCategory.MIRROR, "projection_null")
            stopSelf()
            return
        }

        val metrics = currentPhoneMetrics()
        lastWidth = metrics.captureWidth
        lastHeight = metrics.captureHeight

        val inputSurface = app.mirrorController.acquireMirrorInputSurface(
            width = metrics.captureWidth,
            height = metrics.captureHeight,
            physicalWidth = metrics.physicalWidth,
            physicalHeight = metrics.physicalHeight
        )
        if (inputSurface == null) {
            DashCastLogger.e(
                LogCategory.MIRROR,
                "input_surface_acquire_failed",
                mapOf("w" to metrics.captureWidth, "h" to metrics.captureHeight)
            )
            runCatching { projection.stop() }
            stopSelf()
            return
        }

        projection.registerCallback(projectionCallback, mainHandler)

        val vd = runCatching {
            projection.createVirtualDisplay(
                VIRTUAL_DISPLAY_NAME,
                metrics.captureWidth,
                metrics.captureHeight,
                metrics.captureDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                inputSurface,
                null,
                mainHandler
            )
        }.onFailure { error ->
            Log.e(TAG, "Failed to create MediaProjection VirtualDisplay", error)
            DashCastLogger.e(
                LogCategory.MIRROR,
                "virtual_display_failed",
                mapOf("w" to metrics.captureWidth, "h" to metrics.captureHeight, "dpi" to metrics.captureDpi),
                error
            )
        }.getOrNull()

        if (vd == null) {
            runCatching { projection.unregisterCallback(projectionCallback) }
            runCatching { projection.stop() }
            app.mirrorController.releaseMirrorInputSurface()
            stopSelf()
            return
        }

        mediaProjection = projection
        virtualDisplay = vd

        displayManager.registerDisplayListener(displayListener, mainHandler)
        app.mirrorController.setActiveMode(CarMode.MIRROR)
        app.sessionRepository.setMirrorState(MirrorState.ACTIVE)
        app.sessionRepository.setActiveMode(CarMode.MIRROR)

        val shouldKeepAwake = keepAwakeDimPreference
        keepAwakeDimController.setActive(shouldKeepAwake, mirrorBrightnessPreference)
        DashCastLogger.i(
            LogCategory.MIRROR,
            "capture_started",
            mapOf(
                "w" to metrics.captureWidth,
                "h" to metrics.captureHeight,
                "physW" to metrics.physicalWidth,
                "physH" to metrics.physicalHeight,
                "dpi" to metrics.captureDpi,
                "keepAwake" to shouldKeepAwake,
                "brightness" to mirrorBrightnessPreference,
                "overlayGranted" to keepAwakeDimController.isPermissionGranted()
            )
        )
    }

    private fun updateCaptureMetricsIfChanged() {
        val vd = virtualDisplay ?: return
        val metrics = currentPhoneMetrics()
        if (metrics.captureWidth <= 0 || metrics.captureHeight <= 0 ||
            (metrics.captureWidth == lastWidth && metrics.captureHeight == lastHeight)
        ) {
            return
        }

        lastWidth = metrics.captureWidth
        lastHeight = metrics.captureHeight
        app.mirrorController.updateMirrorSourceSize(
            width = metrics.captureWidth,
            height = metrics.captureHeight,
            physicalWidth = metrics.physicalWidth,
            physicalHeight = metrics.physicalHeight
        )
        runCatching { vd.resize(metrics.captureWidth, metrics.captureHeight, metrics.captureDpi) }
            .onFailure { error ->
                DashCastLogger.e(LogCategory.MIRROR, "virtual_display_resize_failed", throwable = error)
            }
        DashCastLogger.i(
            LogCategory.MIRROR,
            "capture_resized",
            mapOf(
                "w" to metrics.captureWidth,
                "h" to metrics.captureHeight,
                "physW" to metrics.physicalWidth,
                "physH" to metrics.physicalHeight,
                "dpi" to metrics.captureDpi
            )
        )
    }

    private fun teardownCapture(finalState: MirrorState) {
        val wasRunning = mediaProjection != null || virtualDisplay != null
        mainHandler.removeCallbacks(resizeDebounceRunnable)
        keepAwakeDimController.hide()
        runCatching { displayManager.unregisterDisplayListener(displayListener) }

        virtualDisplay?.let { runCatching { it.release() } }
        virtualDisplay = null

        app.mirrorController.releaseMirrorInputSurface()

        mediaProjection?.let { projection ->
            runCatching { projection.unregisterCallback(projectionCallback) }
            runCatching { projection.stop() }
        }
        mediaProjection = null

        app.sessionRepository.setMirrorState(finalState)
        if (wasRunning) {
            DashCastLogger.i(
                LogCategory.MIRROR,
                "capture_stopped",
                mapOf("finalState" to finalState.name)
            )
        }
    }

    private fun currentPhoneMetrics(): CaptureMetrics {
        val bounds = windowManager.maximumWindowMetrics.bounds
        val rawW = bounds.width().coerceAtLeast(1)
        val rawH = bounds.height().coerceAtLeast(1)
        val dpi = resources.displayMetrics.densityDpi.coerceAtLeast(160)
        val carSize = app.mirrorController.currentCarSurfaceSize()
        val targetLongEdge = computeAdaptiveLongEdge(
            carWidth = carSize?.first ?: 0,
            carHeight = carSize?.second ?: 0
        )
        val longEdge = maxOf(rawW, rawH)
        return if (longEdge > targetLongEdge) {
            val scale = targetLongEdge.toFloat() / longEdge.toFloat()
            val capW = ((rawW * scale).toInt() and 1.inv()).coerceAtLeast(2)
            val capH = ((rawH * scale).toInt() and 1.inv()).coerceAtLeast(2)
            CaptureMetrics(
                captureWidth = capW,
                captureHeight = capH,
                captureDpi = (dpi * scale).toInt().coerceAtLeast(160),
                physicalWidth = rawW,
                physicalHeight = rawH
            )
        } else {
            CaptureMetrics(
                captureWidth = rawW,
                captureHeight = rawH,
                captureDpi = dpi,
                physicalWidth = rawW,
                physicalHeight = rawH
            )
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.mirror_notification_channel),
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenMirrorService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopAction = Notification.Action.Builder(
            null,
            getString(R.string.mirror_stop_button),
            stopIntent
        ).build()

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_car_app)
            .setContentTitle(getString(R.string.mirror_notification_title))
            .setContentText(getString(R.string.mirror_notification_text))
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .addAction(stopAction)
            .build()
    }

    companion object {
        private const val TAG = "ScreenMirrorService"
        private const val VIRTUAL_DISPLAY_NAME = "DashCastPhoneCapture"
        private const val CHANNEL_ID = "screen_mirror_channel"
        private const val NOTIFICATION_ID = 1001
        private const val DEFAULT_CAPTURE_LONG_EDGE = 1280
        private const val MAX_CAPTURE_LONG_EDGE = 1920
        private const val DISPLAY_CHANGE_DEBOUNCE_MS = 150L

        const val ACTION_START = "dev.dashcast.app.action.START_MIRROR"
        const val ACTION_STOP = "dev.dashcast.app.action.STOP_MIRROR"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        internal fun computeAdaptiveLongEdge(carWidth: Int, carHeight: Int): Int {
            val carLongEdge = maxOf(carWidth, carHeight)
            return if (carLongEdge <= 0) {
                DEFAULT_CAPTURE_LONG_EDGE
            } else {
                carLongEdge.coerceIn(DEFAULT_CAPTURE_LONG_EDGE, MAX_CAPTURE_LONG_EDGE)
            }
        }

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenMirrorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenMirrorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
