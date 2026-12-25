package dev.dashcast.app

import android.app.Application
import android.provider.Settings
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.CarCategoryManager
import dev.dashcast.app.data.CarSessionRepository
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import dev.dashcast.app.mirror.MirrorController
import dev.dashcast.app.mirror.MirrorTouchBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DashCastApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var preferences: AppPreferences
        private set

    lateinit var categoryManager: CarCategoryManager
        private set

    lateinit var sessionRepository: CarSessionRepository
        private set

    lateinit var mirrorController: MirrorController
        internal set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        categoryManager = CarCategoryManager(this)
        sessionRepository = CarSessionRepository()
        mirrorController = MirrorController()

        DashCastLogger.init(this)
        DashCastLogger.installCrashHandler()
        DashCastLogger.i(
            LogCategory.APP,
            "app_started",
            DashCastLogger.environmentSnapshot(
                appVersion = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
                slot = categoryManager.currentSlot().name,
                overlayGranted = runCatching { Settings.canDrawOverlays(this) }.getOrDefault(false),
                accessibilityEnabled = MirrorTouchBridge.isEnabled.value
            )
        )

        appScope.launch {
            preferences.debugLoggingEnabled.collectLatest { enabled ->
                DashCastLogger.setEnabled(enabled)
            }
        }
    }
}
