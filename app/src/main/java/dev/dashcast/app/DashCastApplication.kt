package dev.dashcast.app

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.PowerManager
import android.provider.Settings
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.CarCategoryManager
import dev.dashcast.app.data.CarConnectionState
import dev.dashcast.app.data.CarSessionRepository
import dev.dashcast.app.data.MirrorState
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import dev.dashcast.app.logging.MainThreadWatchdog
import dev.dashcast.app.media.DashCastMediaListenerService
import dev.dashcast.app.media.WheelMediaController
import dev.dashcast.app.mirror.MirrorController
import dev.dashcast.app.mirror.MirrorTouchBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class DashCastApplication : Application() {

    private val appScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + DashCastLogger.coroutineExceptionHandler("appScope")
    )

    lateinit var preferences: AppPreferences
        private set

    lateinit var categoryManager: CarCategoryManager
        private set

    lateinit var sessionRepository: CarSessionRepository
        private set

    lateinit var mirrorController: MirrorController
        internal set

    lateinit var wheelMediaController: WheelMediaController
        private set

    private lateinit var mainThreadWatchdog: MainThreadWatchdog

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        categoryManager = CarCategoryManager(this)
        sessionRepository = CarSessionRepository()
        mirrorController = MirrorController()
        wheelMediaController = WheelMediaController(this)
        mainThreadWatchdog = MainThreadWatchdog()

        DashCastLogger.init(this)
        DashCastLogger.installCrashHandler()
        val snapshot = DashCastLogger.environmentSnapshot(
            appVersion = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            slot = categoryManager.currentSlot().name,
            overlayGranted = runCatching { Settings.canDrawOverlays(this) }.getOrDefault(false),
            accessibilityEnabled = MirrorTouchBridge.isEnabled.value
        ).toMutableMap().apply {
            put("notificationAccessGranted", DashCastMediaListenerService.isPermissionGranted(this@DashCastApplication))
            put("androidAutoVersion", resolveAndroidAutoVersion())
        }
        DashCastLogger.i(LogCategory.APP, "app_started", snapshot)

        logRecentProcessExitReasons()
        registerThermalListener()

        appScope.launch {
            preferences.debugLoggingEnabled.collectLatest { enabled ->
                DashCastLogger.setEnabled(enabled)
            }
        }

        appScope.launch {
            combine(
                sessionRepository.connectionState,
                sessionRepository.mirrorState,
                preferences.wheelButtonMode,
                DashCastMediaListenerService.isConnected
            ) { connection, mirror, wheelMode, listenerConnected ->
                val activeInCar = connection != CarConnectionState.DISCONNECTED || mirror == MirrorState.ACTIVE
                val mirrorActive = mirror == MirrorState.ACTIVE
                Triple(activeInCar, mirrorActive, wheelMode to listenerConnected)
            }.collectLatest { (activeInCar, mirrorActive, mediaPair) ->
                val (wheelMode, listenerConnected) = mediaPair
                DashCastLogger.d(
                    LogCategory.APP,
                    "car_active_state_changed",
                    mapOf(
                        "activeInCar" to activeInCar,
                        "mirrorActive" to mirrorActive,
                        "wheelMode" to wheelMode.name,
                        "listenerConnected" to listenerConnected
                    )
                )
                mainThreadWatchdog.setActive(activeInCar)
                // Only hijack third-party MediaSessions (YouTube, VLC, etc.) while Phone Mirror
                // is actively casting. Car Browser handles ±10s seek internally via its WebView JS
                // shim, so non-mirrored apps like Telegram keep their native Next/Prev behavior.
                wheelMediaController.updateState(wheelMode, mirrorActive)
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        DashCastLogger.w(LogCategory.APP, "low_memory")
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN) {
            DashCastLogger.w(
                LogCategory.APP,
                "memory_pressure",
                mapOf("trimLevel" to level)
            )
        }
    }

    private fun logRecentProcessExitReasons() {
        runCatching {
            val am = getSystemService(ActivityManager::class.java) ?: return
            val reasons = am.getHistoricalProcessExitReasons(packageName, 0, MAX_EXIT_REASONS)
            if (reasons.isEmpty()) return

            val prefs = getSharedPreferences(DIAG_PREFS_NAME, Context.MODE_PRIVATE)
            val lastLoggedTs = prefs.getLong(KEY_LAST_EXIT_TS, 0L)
            var newestTs = lastLoggedTs

            reasons
                .filter { it.timestamp > lastLoggedTs }
                .sortedBy { it.timestamp }
                .forEach { info ->
                    if (info.timestamp > newestTs) newestTs = info.timestamp
                    val traceSnippet = runCatching {
                        info.traceInputStream?.bufferedReader()?.use { reader ->
                            reader.readText().take(MAX_EXIT_TRACE_CHARS)
                        }
                    }.getOrNull().orEmpty()

                    DashCastLogger.w(
                        LogCategory.APP,
                        "previous_process_exit",
                        mapOf(
                            "exitTs" to info.timestamp,
                            "process" to info.processName,
                            "reason" to info.reason,
                            "reasonName" to DashCastLogger.exitReasonName(info.reason),
                            "status" to info.status,
                            "importance" to info.importance,
                            "pssKb" to info.pss,
                            "rssKb" to info.rss,
                            "description" to (info.description ?: ""),
                            "trace" to traceSnippet
                        )
                    )
                }

            if (newestTs > lastLoggedTs) {
                prefs.edit().putLong(KEY_LAST_EXIT_TS, newestTs).apply()
            }
        }
    }

    private fun resolveAndroidAutoVersion(): String {
        return runCatching {
            val info = packageManager.getPackageInfo("com.google.android.projection.gearhead", 0)
            "${info.versionName ?: "unknown"} (${info.longVersionCode})"
        }.getOrDefault("not_installed")
    }

    private fun registerThermalListener() {
        runCatching {
            val pm = getSystemService(PowerManager::class.java) ?: return
            pm.addThermalStatusListener { status ->
                if (status >= PowerManager.THERMAL_STATUS_MODERATE) {
                    DashCastLogger.w(
                        LogCategory.APP,
                        "thermal_status_changed",
                        mapOf("status" to status)
                    )
                } else {
                    DashCastLogger.d(
                        LogCategory.APP,
                        "thermal_status_changed",
                        mapOf("status" to status)
                    )
                }
            }
        }
    }

    companion object {
        private const val DIAG_PREFS_NAME = "dashcast_diag"
        private const val KEY_LAST_EXIT_TS = "last_logged_exit_ts"
        private const val MAX_EXIT_REASONS = 10
        private const val MAX_EXIT_TRACE_CHARS = 1500
    }
}
