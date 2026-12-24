package dev.carmirror.app.car

import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import dev.carmirror.app.CarMirrorApplication
import dev.carmirror.app.R
import dev.carmirror.app.data.BrowserCommand
import kotlinx.coroutines.launch

/**
 * Projects the off-screen browser onto the Android Auto surface.
 * Only instantiated after the user confirms the safety gate.
 */
class CarBrowserScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

    private val app by lazy { carContext.applicationContext as CarMirrorApplication }
    private val repository by lazy { app.sessionRepository }

    private val renderer = VirtualWebViewRenderer(
        context = carContext,
        initialUrl = repository.currentUrl.value,
        onUrlChanged = { url -> repository.updateCurrentUrl(url) }
    )

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(renderer)

        lifecycleScope.launch {
            repository.commands.collect { command ->
                when (command) {
                    is BrowserCommand.LoadUrl -> renderer.loadUrl(command.url)
                    BrowserCommand.Back -> renderer.goBack()
                    BrowserCommand.Forward -> renderer.goForward()
                    BrowserCommand.Reload -> renderer.reload()
                    BrowserCommand.Home -> renderer.loadHome()
                }
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(null)
        renderer.destroy()
    }

    override fun onGetTemplate(): Template {
        val actionStrip = ActionStrip.Builder()
            .addAction(
                iconAction(R.drawable.ic_car_back) {
                    renderer.goBack()
                }
            )
            .addAction(
                iconAction(R.drawable.ic_car_forward) {
                    renderer.goForward()
                }
            )
            .addAction(
                iconAction(R.drawable.ic_car_refresh) {
                    renderer.reload()
                }
            )
            .addAction(
                iconAction(R.drawable.ic_car_home) {
                    renderer.loadHome()
                }
            )
            .build()

        // Action.PAN is required by Android Auto to forward surface taps and drags.
        val mapActionStrip = ActionStrip.Builder()
            .addAction(Action.PAN)
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(actionStrip)
            .setMapActionStrip(mapActionStrip)
            .build()
    }

    private fun iconAction(iconRes: Int, onClick: () -> Unit): Action {
        val icon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, iconRes)
        ).build()
        return Action.Builder()
            .setIcon(icon)
            .setOnClickListener(onClick)
            .build()
    }
}
