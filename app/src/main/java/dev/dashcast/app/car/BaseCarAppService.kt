package dev.dashcast.app.car

import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.validation.HostValidator
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory

abstract class BaseCarAppService : CarAppService() {

    override fun onCreate() {
        super.onCreate()
        DashCastLogger.i(
            LogCategory.CAR,
            "car_service_created",
            mapOf("service" to javaClass.simpleName)
        )
    }

    override fun onDestroy() {
        DashCastLogger.i(
            LogCategory.CAR,
            "car_service_destroyed",
            mapOf("service" to javaClass.simpleName)
        )
        super.onDestroy()
    }

    override fun createHostValidator(): HostValidator {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(sessionInfo: SessionInfo): Session {
        return DashCastSession(
            serviceName = javaClass.simpleName,
            sessionInfo = sessionInfo
        )
    }
}

class WeatherCarAppService : BaseCarAppService()

class NavigationCarAppService : BaseCarAppService()
