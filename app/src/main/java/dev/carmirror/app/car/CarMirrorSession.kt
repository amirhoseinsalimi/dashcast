package dev.carmirror.app.car

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import dev.carmirror.app.CarMirrorApplication

class CarMirrorSession : Session(), DefaultLifecycleObserver {

    private val repository by lazy {
        (carContext.applicationContext as CarMirrorApplication).sessionRepository
    }

    override fun onCreateScreen(intent: Intent): Screen {
        lifecycle.addObserver(this)
        repository.onCarConnectedLocked()
        return SafetyGateScreen(carContext)
    }

    override fun onDestroy(owner: LifecycleOwner) {
        repository.onCarDisconnected()
    }
}
