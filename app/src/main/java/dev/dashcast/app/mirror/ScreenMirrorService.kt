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
import dev.dashcast.app.data.CarMode
import dev.dashcast.app.data.MirrorState
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service owning the MediaProjection capture session, VirtualDisplay,
 * display rotation updates, and optional keep-awake dimmer.
 */
class ScreenMirrorService : Service() {

    private val app by lazy { application as DashCastApplication }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var displayManager: DisplayManager
    private lateinit var windowManager: WindowManager
    private lateinit var keepAwakeDimController: KeepAwakeDimController

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var stopRequestedByUser = false
    private var lastWidth = 0
    private var lastHeight = 0
    private var keepAwakeDimPreference = true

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
                val nextState = if (!stopRequestedByUser && isLockedProvider()) {
                    MirrorState.STOPPED_BY_LOCK
                } else {
                    MirrorState.STOPPED
                }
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
                updateCaptureMetricsIfChanged()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        displayManager = getSystemService(DisplayManager::class.java)
        windowManager = getSystemService(WindowManager::class.java)
        keepAwakeDimController = KeepAwakeDimController(this)
        ensureNotificationChannel()

        serviceScope.launch {
            app.preferences.keepAwakeDimEnabled.collectLatest { enabled ->
                keepAwakeDimPreference = enabled
                keepAwakeDimController.setActive(enabled && mediaProjection != null)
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
        stopRequestedByUser = true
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
        }.getOrNull()

        if (projection == null) {
            stopSelf()
            return
        }

        val (width, height, dpi) = currentPhoneMetrics()
        lastWidth = width
        lastHeight = height

        val inputSurface = app.mirrorController.acquireMirrorInputSurface(width, height)
        if (inputSurface == null) {
            runCatching { projection.stop() }
            stopSelf()
            return
        }

        projection.registerCallback(projectionCallback, mainHandler)

        val vd = runCatching {
            projection.createVirtualDisplay(
                VIRTUAL_DISPLAY_NAME,
                width,
                height,
                dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                inputSurface,
                null,
                mainHandler
            )
        }.onFailure { error ->
            Log.e(TAG, "Failed to create MediaProjection VirtualDisplay", error)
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
        keepAwakeDimController.setActive(keepAwakeDimPreference)
        DashCastLogger.i(
            LogCategory.MIRROR,
            "capture_started",
            mapOf("w" to width, "h" to height, "dpi" to dpi, "keepAwake" to keepAwakeDimPreference)
        )
    }

    private fun updateCaptureMetricsIfChanged() {
        val vd = virtualDisplay ?: return
        val (width, height, dpi) = currentPhoneMetrics()
        if (width <= 0 || height <= 0 || (width == lastWidth && height == lastHeight)) return

        lastWidth = width
        lastHeight = height
        app.mirrorController.updateMirrorSourceSize(width, height)
        runCatching { vd.resize(width, height, dpi) }
        DashCastLogger.i(
            LogCategory.MIRROR,
            "capture_resized",
            mapOf("w" to width, "h" to height, "dpi" to dpi)
        )
    }

    private fun teardownCapture(finalState: MirrorState) {
        val wasRunning = mediaProjection != null || virtualDisplay != null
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

    private fun currentPhoneMetrics(): Triple<Int, Int, Int> {
        val bounds = windowManager.maximumWindowMetrics.bounds
        val rawW = bounds.width().coerceAtLeast(1)
        val rawH = bounds.height().coerceAtLeast(1)
        val dpi = resources.displayMetrics.densityDpi.coerceAtLeast(160)
        val longEdge = maxOf(rawW, rawH)
        return if (longEdge > MAX_CAPTURE_LONG_EDGE) {
            val scale = MAX_CAPTURE_LONG_EDGE.toFloat() / longEdge.toFloat()
            Triple(
                (rawW * scale).toInt().coerceAtLeast(1),
                (rawH * scale).toInt().coerceAtLeast(1),
                (dpi * scale).toInt().coerceAtLeast(160)
            )
        } else {
            Triple(rawW, rawH, dpi)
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
        private const val MAX_CAPTURE_LONG_EDGE = 1920

        const val ACTION_START = "dev.dashcast.app.action.START_MIRROR"
        const val ACTION_STOP = "dev.dashcast.app.action.STOP_MIRROR"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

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
