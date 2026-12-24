package dev.carmirror.app.mirror

import android.view.Surface
import dev.carmirror.app.data.AspectMode
import dev.carmirror.app.data.CarMode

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
        getOrCreateEngine().attachOutputSurface(surface, width, height)
    }

    fun detachCarSurface() {
        synchronized(lock) { engine }?.detachOutputSurface()
    }

    fun acquireBrowserInputSurface(width: Int, height: Int): Surface? {
        return getOrCreateEngine().acquireInputSurface(CarMode.BROWSER, width, height)
    }

    fun releaseBrowserInputSurface() {
        synchronized(lock) { engine }?.releaseInputSurface(CarMode.BROWSER)
    }

    fun acquireMirrorInputSurface(width: Int, height: Int): Surface? {
        return getOrCreateEngine().acquireInputSurface(CarMode.MIRROR, width, height)
    }

    fun releaseMirrorInputSurface() {
        synchronized(lock) { engine }?.releaseInputSurface(CarMode.MIRROR)
    }

    fun updateMirrorSourceSize(width: Int, height: Int) {
        synchronized(lock) { engine }?.updateSourceSize(CarMode.MIRROR, width, height)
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
