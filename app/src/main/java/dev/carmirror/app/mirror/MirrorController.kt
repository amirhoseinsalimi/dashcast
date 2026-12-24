package dev.carmirror.app.mirror

import android.view.Surface
import dev.carmirror.app.data.AspectMode
import java.util.concurrent.atomic.AtomicReference

/**
 * Coordinates the active EglMirrorRenderer hosted by ScreenMirrorService with the
 * Android Auto Surface lifecycle managed by CarHostScreen.
 */
class MirrorController {

    private data class OutputSurfaceSpec(
        val surface: Surface,
        val width: Int,
        val height: Int
    )

    private val rendererRef = AtomicReference<EglMirrorRenderer?>(null)
    private val pendingOutputRef = AtomicReference<OutputSurfaceSpec?>(null)
    private val aspectModeRef = AtomicReference(AspectMode.FIT)

    fun attachRenderer(renderer: EglMirrorRenderer) {
        rendererRef.set(renderer)
        renderer.setAspectMode(aspectModeRef.get())
        pendingOutputRef.get()?.let { spec ->
            if (spec.surface.isValid) {
                renderer.attachOutputSurface(spec.surface, spec.width, spec.height)
            }
        }
    }

    fun detachRenderer(renderer: EglMirrorRenderer) {
        if (rendererRef.compareAndSet(renderer, null)) {
            renderer.detachOutputSurface()
        }
    }

    fun attachCarSurface(surface: Surface, width: Int, height: Int) {
        val spec = OutputSurfaceSpec(surface, width, height)
        pendingOutputRef.set(spec)
        rendererRef.get()?.attachOutputSurface(surface, width, height)
    }

    fun detachCarSurface() {
        pendingOutputRef.set(null)
        rendererRef.get()?.detachOutputSurface()
    }

    fun setAspectMode(mode: AspectMode) {
        aspectModeRef.set(mode)
        rendererRef.get()?.setAspectMode(mode)
    }

    fun currentMapping(): ViewportMapping? = rendererRef.get()?.currentMapping()
}
