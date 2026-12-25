package dev.dashcast.app.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import dev.dashcast.app.DashCastApplication
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory

class DashCastSession : Session(), DefaultLifecycleObserver {

    private val repository by lazy {
        (carContext.applicationContext as DashCastApplication).sessionRepository
    }

    override fun onCreateScreen(intent: Intent): Screen {
        lifecycle.addObserver(this)
        DashCastLogger.i(LogCategory.CAR, "session_created")
        repository.onCarConnectedLocked()
        return SafetyGateScreen(carContext)
    }

    override fun onDestroy(owner: LifecycleOwner) {
        DashCastLogger.i(LogCategory.CAR, "session_destroyed")
        repository.onCarDisconnected()
    }
}
