package dev.dashcast.app.mirror

import android.view.Surface
import dev.dashcast.app.data.AspectMode
import dev.dashcast.app.data.CarMode

/**
 * Coordinates the single shared MirrorRendererEngine across Android Auto's CarHostScreen,
 * VirtualWebViewRenderer (Car Browser), and ScreenMirrorService (Phone Mirror).
 */
class MirrorController(
    private val engineFactory: () -> MirrorRendererEngine = { EglMirrorRenderer() }
) {

    private val lock = Any()
    private var engine: MirrorRendererEngine? = null
    private var activeMode: CarMode = CarMode.BROWSER
    private var aspectMode: AspectMode = AspectMode.FIT
    private var carSurfaceSize: Pair<Int, Int>? = null

    private fun getOrCreateEngine(): MirrorRendererEngine {
        synchronized(lock) {
            return engine ?: engineFactory().also { created ->
                created.setActiveChannel(activeMode)
                created.setAspectMode(aspectMode)
                engine = created
            }
        }
    }

    fun attachCarSurface(surface: Surface, width: Int, height: Int) {
        if (!surface.isValid || width <= 0 || height <= 0) return
        synchronized(lock) { carSurfaceSize = width to height }
        getOrCreateEngine().attachOutputSurface(surface, width, height)
    }

    fun detachCarSurface() {
        synchronized(lock) {
            carSurfaceSize = null
            engine
        }?.detachOutputSurface()
    }

    fun currentCarSurfaceSize(): Pair<Int, Int>? = synchronized(lock) { carSurfaceSize }

    fun acquireBrowserInputSurface(width: Int, height: Int): Surface? {
        return getOrCreateEngine().acquireInputSurface(CarMode.BROWSER, width, height)
    }

    fun releaseBrowserInputSurface() {
        synchronized(lock) { engine }?.releaseInputSurface(CarMode.BROWSER)
    }

    fun acquireMirrorInputSurface(
        width: Int,
        height: Int,
        physicalWidth: Int = width,
        physicalHeight: Int = height
    ): Surface? {
        val currentEngine = getOrCreateEngine()
        currentEngine.setMirrorPhysicalSize(physicalWidth, physicalHeight)
        return currentEngine.acquireInputSurface(CarMode.MIRROR, width, height)
    }

    fun releaseMirrorInputSurface() {
        synchronized(lock) { engine }?.releaseInputSurface(CarMode.MIRROR)
    }

    fun updateMirrorSourceSize(
        width: Int,
        height: Int,
        physicalWidth: Int = width,
        physicalHeight: Int = height
    ) {
        val currentEngine = synchronized(lock) { engine } ?: return
        currentEngine.setMirrorPhysicalSize(physicalWidth, physicalHeight)
        currentEngine.updateSourceSize(CarMode.MIRROR, width, height)
    }

    fun setActiveMode(mode: CarMode) {
        synchronized(lock) {
            activeMode = mode
            engine
        }?.setActiveChannel(mode)
    }

    fun setAspectMode(mode: AspectMode) {
        synchronized(lock) {
            aspectMode = mode
            engine
        }?.setAspectMode(mode)
    }

    fun currentMapping(): ViewportMapping? = synchronized(lock) { engine }?.currentMapping()

    fun release() {
        val current = synchronized(lock) {
            engine.also { engine = null }
        }
        current?.release()
    }
}
