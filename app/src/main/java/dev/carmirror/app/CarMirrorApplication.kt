package dev.carmirror.app

import android.app.Application
import dev.carmirror.app.data.AppPreferences
import dev.carmirror.app.data.CarCategoryManager
import dev.carmirror.app.data.CarSessionRepository

class CarMirrorApplication : Application() {

    lateinit var preferences: AppPreferences
        private set

    lateinit var categoryManager: CarCategoryManager
        private set

    lateinit var sessionRepository: CarSessionRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        categoryManager = CarCategoryManager(this)
        sessionRepository = CarSessionRepository()
    }
}
