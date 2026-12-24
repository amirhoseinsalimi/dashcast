package dev.carmirror.app.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dev.carmirror.app.car.NavigationCarAppService
import dev.carmirror.app.car.WeatherCarAppService

class CarCategoryManager(private val context: Context) {

    private val weatherComponent = ComponentName(context, WeatherCarAppService::class.java)
    private val navigationComponent = ComponentName(context, NavigationCarAppService::class.java)

    fun currentSlot(): CarCategorySlot {
        val navState = context.packageManager.getComponentEnabledSetting(navigationComponent)
        return if (navState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
            CarCategorySlot.NAVIGATION
        } else {
            CarCategorySlot.WEATHER
        }
    }

    fun selectSlot(slot: CarCategorySlot) {
        val pm = context.packageManager
        when (slot) {
            CarCategorySlot.WEATHER -> {
                pm.setComponentEnabledSetting(
                    weatherComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    navigationComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }

            CarCategorySlot.NAVIGATION -> {
                pm.setComponentEnabledSetting(
                    navigationComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    weatherComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
