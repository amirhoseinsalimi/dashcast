package dev.dashcast.app.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Header
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.Lifecycle
import dev.dashcast.app.DashCastApplication
import dev.dashcast.app.R
import dev.dashcast.app.logging.DashCastLogger
import dev.dashcast.app.logging.LogCategory

/**
 * Blocking safety confirmation shown at the start of every Android Auto session.
 * No browser, virtual display, or projection surface is created until the user confirms.
 */
class SafetyGateScreen(carContext: CarContext) : Screen(carContext) {

    private val repository by lazy {
        (carContext.applicationContext as DashCastApplication).sessionRepository
    }

    override fun onGetTemplate(): Template {
        DashCastLogger.i(LogCategory.CAR, "safety_gate_shown")
        val confirmAction = Action.Builder()
            .setTitle(carContext.getString(R.string.car_safety_confirm))
            .setBackgroundColor(CarColor.PRIMARY)
            .setFlags(Action.FLAG_PRIMARY)
            .setOnClickListener {
                DashCastLogger.i(LogCategory.CAR, "safety_confirmed")
                repository.onSafetyConfirmed()
                screenManager.push(CarHostScreen(carContext))
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) {
                    finish()
                }
            }
            .build()

        val cancelAction = Action.Builder()
            .setTitle(carContext.getString(R.string.car_safety_cancel))
            .setOnClickListener {
                DashCastLogger.i(LogCategory.CAR, "safety_cancelled")
                carContext.finishCarApp()
            }
            .build()

        val shieldIcon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_car_shield)
        ).build()

        val header = Header.Builder()
            .setTitle(carContext.getString(R.string.car_safety_title))
            .setStartHeaderAction(Action.APP_ICON)
            .build()

        return MessageTemplate.Builder(carContext.getString(R.string.car_safety_message))
            .setHeader(header)
            .setIcon(shieldIcon)
            .addAction(confirmAction)
            .addAction(cancelAction)
            .build()
    }
}
