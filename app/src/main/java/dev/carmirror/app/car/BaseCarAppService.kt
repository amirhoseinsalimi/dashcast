package dev.carmirror.app.car

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.validation.HostValidator

abstract class BaseCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(sessionInfo: SessionInfo): Session {
        return CarMirrorSession()
    }
}

class WeatherCarAppService : BaseCarAppService()

class NavigationCarAppService : BaseCarAppService()
