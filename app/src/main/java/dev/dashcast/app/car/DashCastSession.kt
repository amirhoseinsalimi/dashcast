package dev.dashcast.app.car

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import dev.dashcast.app.DashCastApplication
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory
import java.util.concurrent.atomic.AtomicInteger

class DashCastSession(
    private val serviceName: String = "DashCastCarAppService",
    private val sessionInfo: SessionInfo? = null
) : Session(), DefaultLifecycleObserver {

    private val sessionTag = "s${sessionCounter.incrementAndGet()}"

    private val app by lazy {
        carContext.applicationContext as DashCastApplication
    }

    private val repository by lazy { app.sessionRepository }

    override fun onCreateScreen(intent: Intent): Screen {
        lifecycle.addObserver(this)
        // Detach any stale EGL output surface left behind if a previous CarAppService component
        // was disabled or killed without delivering onSurfaceDestroyed (prevents EGL_BAD_SURFACE).
        app.mirrorController.detachCarSurface()
        DashCastLogger.i(
            LogCategory.CAR,
            "session_created",
            mapOf(
                "sessionTag" to sessionTag,
                "service" to serviceName,
                "displayType" to (sessionInfo?.displayType ?: -1),
                "sessionId" to (sessionInfo?.sessionId ?: "")
            )
        )
        repository.onCarConnectedLocked(sessionTag)
        return SafetyGateScreen(carContext)
    }

    override fun onNewIntent(intent: Intent) {
        DashCastLogger.d(
            LogCategory.CAR,
            "session_new_intent",
            mapOf("sessionTag" to sessionTag, "action" to (intent.action ?: ""))
        )
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        DashCastLogger.d(
            LogCategory.CAR,
            "session_config_changed",
            mapOf(
                "sessionTag" to sessionTag,
                "uiMode" to newConfiguration.uiMode,
                "dpi" to newConfiguration.densityDpi
            )
        )
    }

    override fun onStart(owner: LifecycleOwner) {
        DashCastLogger.d(LogCategory.CAR, "session_started", mapOf("sessionTag" to sessionTag))
    }

    override fun onStop(owner: LifecycleOwner) {
        DashCastLogger.d(LogCategory.CAR, "session_stopped", mapOf("sessionTag" to sessionTag))
    }

    override fun onDestroy(owner: LifecycleOwner) {
        DashCastLogger.i(
            LogCategory.CAR,
            "session_destroyed",
            mapOf("sessionTag" to sessionTag, "service" to serviceName)
        )
        repository.onCarDisconnected(sessionTag)
    }

    companion object {
        private val sessionCounter = AtomicInteger(0)
    }
}
