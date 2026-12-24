package dev.carmirror.app.car

import android.os.Handler
import android.os.Looper
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Header
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import dev.carmirror.app.CarMirrorApplication
import dev.carmirror.app.R
import dev.carmirror.app.data.AspectMode
import dev.carmirror.app.data.BrowserCommand
import dev.carmirror.app.data.CarMode
import dev.carmirror.app.data.MirrorState
import dev.carmirror.app.mirror.MirrorTouchBridge
import kotlinx.coroutines.launch

/**
 * Unified Android Auto surface host supporting both:
 *  - Independent Car Browser (private VirtualDisplay + WebView)
 *  - Full Phone Screen Mirror (MediaProjection + OpenGL ES + optional Accessibility touch)
 *
 * Only instantiated after the user confirms the mandatory safety gate.
 */
class CarHostScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

    private val app by lazy { carContext.applicationContext as CarMirrorApplication }
    private val repository by lazy { app.sessionRepository }
    private val mirrorController by lazy { app.mirrorController }
    private val mainHandler = Handler(Looper.getMainLooper())

    private val browserRenderer = VirtualWebViewRenderer(
        context = carContext,
        initialUrl = repository.currentUrl.value,
        onUrlChanged = { url -> repository.updateCurrentUrl(url) }
    )

    private var activeSurfaceContainer: SurfaceContainer? = null
    private var attachedSurfaceOwner: CarMode? = null

    // Debounced scroll accumulator for smooth AccessibilityService swipe gestures in Mirror mode
    private var pendingScrollDx = 0f
    private var pendingScrollDy = 0f
    private val flushMirrorScrollRunnable = Runnable { flushMirrorScroll() }

    private val surfaceCallback = object : SurfaceCallback {
        override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
            activeSurfaceContainer = surfaceContainer
            rebindSurfaceProducer()
        }

        override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
            mainHandler.removeCallbacks(flushMirrorScrollRunnable)
            pendingScrollDx = 0f
            pendingScrollDy = 0f
            detachCurrentProducer()
            if (activeSurfaceContainer?.surface === surfaceContainer.surface) {
                activeSurfaceContainer = null
            }
        }

        override fun onClick(x: Float, y: Float) {
            when (attachedSurfaceOwner) {
                CarMode.BROWSER -> browserRenderer.onClick(x, y)
                CarMode.MIRROR -> {
                    val point = mirrorController.currentMapping()?.mapCarToPhone(x, y) ?: return
                    MirrorTouchBridge.tap(point.x, point.y)
                }

                null -> Unit
            }
        }

        override fun onScroll(distanceX: Float, distanceY: Float) {
            when (attachedSurfaceOwner) {
                CarMode.BROWSER -> browserRenderer.onScroll(distanceX, distanceY)
                CarMode.MIRROR -> {
                    pendingScrollDx += distanceX
                    pendingScrollDy += distanceY
                    mainHandler.removeCallbacks(flushMirrorScrollRunnable)
                    mainHandler.postDelayed(flushMirrorScrollRunnable, MIRROR_SCROLL_DEBOUNCE_MS)
                }

                null -> Unit
            }
        }

        override fun onFling(velocityX: Float, velocityY: Float) {
            when (attachedSurfaceOwner) {
                CarMode.BROWSER -> browserRenderer.onFling(velocityX, velocityY)
                CarMode.MIRROR -> {
                    mainHandler.removeCallbacks(flushMirrorScrollRunnable)
                    pendingScrollDx = 0f
                    pendingScrollDy = 0f
                    val mapping = mirrorController.currentMapping() ?: return
                    val delta = mapping.mapCarDeltaToPhoneDelta(velocityX * 0.14f, velocityY * 0.14f)
                    val cx = mapping.sourceWidth / 2f
                    val cy = mapping.sourceHeight / 2f
                    val endX = (cx + delta.dx).coerceIn(1f, (mapping.sourceWidth - 1).coerceAtLeast(1).toFloat())
                    val endY = (cy + delta.dy).coerceIn(1f, (mapping.sourceHeight - 1).coerceAtLeast(1).toFloat())
                    MirrorTouchBridge.swipe(cx, cy, endX, endY, durationMs = 120L)
                }

                null -> Unit
            }
        }
    }

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(surfaceCallback)

        lifecycleScope.launch {
            repository.activeMode.collect {
                rebindSurfaceProducer()
                invalidate()
            }
        }

        lifecycleScope.launch {
            repository.mirrorState.collect {
                rebindSurfaceProducer()
                invalidate()
            }
        }

        lifecycleScope.launch {
            repository.aspectMode.collect {
                invalidate()
            }
        }

        lifecycleScope.launch {
            repository.commands.collect { command ->
                when (command) {
                    is BrowserCommand.LoadUrl -> browserRenderer.loadUrl(command.url)
                    BrowserCommand.Back -> browserRenderer.goBack()
                    BrowserCommand.Forward -> browserRenderer.goForward()
                    BrowserCommand.Reload -> browserRenderer.reload()
                    BrowserCommand.Home -> browserRenderer.loadHome()
                }
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        mainHandler.removeCallbacks(flushMirrorScrollRunnable)
        detachCurrentProducer()
        activeSurfaceContainer = null
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(null)
        browserRenderer.destroy()
    }

    override fun onGetTemplate(): Template {
        val mode = repository.activeMode.value
        val mirrorState = repository.mirrorState.value

        if (mode == CarMode.MIRROR && mirrorState != MirrorState.ACTIVE) {
            return buildMirrorWaitingTemplate(mirrorState)
        }

        return when (mode) {
            CarMode.BROWSER -> buildBrowserTemplate()
            CarMode.MIRROR -> buildMirrorTemplate()
        }
    }

    private fun buildBrowserTemplate(): Template {
        val actionStrip = ActionStrip.Builder()
            .addAction(iconAction(R.drawable.ic_car_back) { browserRenderer.goBack() })
            .addAction(iconAction(R.drawable.ic_car_refresh) { browserRenderer.reload() })
            .addAction(iconAction(R.drawable.ic_car_home) { browserRenderer.loadHome() })
            .addAction(
                iconAction(R.drawable.ic_car_mirror) {
                    repository.setActiveMode(CarMode.MIRROR)
                }
            )
            .build()

        val mapActionStrip = ActionStrip.Builder()
            .addAction(Action.PAN)
            .addAction(
                iconAction(R.drawable.ic_car_bookmarks) {
                    screenManager.push(CarBookmarksScreen(carContext))
                }
            )
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(actionStrip)
            .setMapActionStrip(mapActionStrip)
            .build()
    }

    private fun buildMirrorTemplate(): Template {
        val actionStrip = ActionStrip.Builder()
            .addAction(
                iconAction(R.drawable.ic_car_back) {
                    MirrorTouchBridge.performBack()
                }
            )
            .addAction(
                iconAction(R.drawable.ic_car_home) {
                    MirrorTouchBridge.performHome()
                }
            )
            .addAction(
                iconAction(R.drawable.ic_car_aspect) {
                    val next = if (repository.aspectMode.value == AspectMode.FIT) {
                        AspectMode.FILL
                    } else {
                        AspectMode.FIT
                    }
                    repository.setAspectMode(next)
                    mirrorController.setAspectMode(next)
                    lifecycleScope.launch { app.preferences.setAspectMode(next) }
                }
            )
            .addAction(
                iconAction(R.drawable.ic_car_browser) {
                    repository.setActiveMode(CarMode.BROWSER)
                }
            )
            .build()

        val mapActionStrip = ActionStrip.Builder()
            .addAction(Action.PAN)
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(actionStrip)
            .setMapActionStrip(mapActionStrip)
            .build()
    }

    private fun buildMirrorWaitingTemplate(mirrorState: MirrorState): Template {
        val titleRes = if (mirrorState == MirrorState.STOPPED_BY_LOCK) {
            R.string.car_mirror_locked_title
        } else {
            R.string.car_mirror_waiting_title
        }

        val messageRes = if (mirrorState == MirrorState.STOPPED_BY_LOCK) {
            R.string.car_mirror_locked_message
        } else {
            R.string.car_mirror_waiting_message
        }

        val switchToBrowserAction = Action.Builder()
            .setTitle(carContext.getString(R.string.car_switch_to_browser))
            .setBackgroundColor(CarColor.PRIMARY)
            .setFlags(Action.FLAG_PRIMARY)
            .setOnClickListener {
                repository.setActiveMode(CarMode.BROWSER)
            }
            .build()

        val icon = CarIcon.Builder(
            IconCompat.createWithResource(carContext, R.drawable.ic_car_mirror)
        ).build()

        val header = Header.Builder()
            .setTitle(carContext.getString(titleRes))
            .setStartHeaderAction(Action.APP_ICON)
            .build()

        return MessageTemplate.Builder(carContext.getString(messageRes))
            .setHeader(header)
            .setIcon(icon)
            .addAction(switchToBrowserAction)
            .build()
    }

    private fun rebindSurfaceProducer() {
        val container = activeSurfaceContainer
        val desiredOwner = when (repository.activeMode.value) {
            CarMode.BROWSER -> CarMode.BROWSER
            CarMode.MIRROR -> if (repository.mirrorState.value == MirrorState.ACTIVE) {
                CarMode.MIRROR
            } else {
                null
            }
        }

        if (container == null || container.surface == null) {
            detachCurrentProducer()
            return
        }

        if (attachedSurfaceOwner == desiredOwner) {
            return
        }

        detachCurrentProducer()

        val surface = container.surface ?: return
        when (desiredOwner) {
            CarMode.BROWSER -> {
                browserRenderer.onSurfaceAvailable(container)
                attachedSurfaceOwner = CarMode.BROWSER
            }

            CarMode.MIRROR -> {
                mirrorController.attachCarSurface(surface, container.width, container.height)
                attachedSurfaceOwner = CarMode.MIRROR
            }

            null -> Unit
        }
    }

    private fun detachCurrentProducer() {
        when (attachedSurfaceOwner) {
            CarMode.BROWSER -> {
                activeSurfaceContainer?.let { browserRenderer.onSurfaceDestroyed(it) }
                    ?: browserRenderer.destroy()
            }

            CarMode.MIRROR -> {
                mirrorController.detachCarSurface()
            }

            null -> Unit
        }
        attachedSurfaceOwner = null
    }

    private fun flushMirrorScroll() {
        val dx = pendingScrollDx
        val dy = pendingScrollDy
        pendingScrollDx = 0f
        pendingScrollDy = 0f

        if (dx == 0f && dy == 0f) return
        val mapping = mirrorController.currentMapping() ?: return
        val delta = mapping.mapCarDeltaToPhoneDelta(-dx, -dy)

        val cx = mapping.sourceWidth / 2f
        val cy = mapping.sourceHeight / 2f
        val endX = (cx + delta.dx).coerceIn(1f, (mapping.sourceWidth - 1).coerceAtLeast(1).toFloat())
        val endY = (cy + delta.dy).coerceIn(1f, (mapping.sourceHeight - 1).coerceAtLeast(1).toFloat())
        MirrorTouchBridge.swipe(cx, cy, endX, endY, durationMs = 150L)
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

    companion object {
        private const val MIRROR_SCROLL_DEBOUNCE_MS = 100L
    }
}
