package dev.dashcast.app

import android.app.Application
import dev.dashcast.app.data.AppPreferences
import dev.dashcast.app.data.CarCategoryManager
import dev.dashcast.app.data.CarSessionRepository
import dev.dashcast.app.mirror.MirrorController

class DashCastApplication : Application() {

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
    }
}
