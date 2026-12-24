package dev.carmirror.app

import android.graphics.Color
import android.graphics.PixelFormat
import android.media.ImageReader
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.carmirror.app.car.VirtualWebViewRenderer
import dev.carmirror.app.data.AspectMode
import dev.carmirror.app.data.CarMode
import dev.carmirror.app.mirror.EglMirrorRenderer
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HardwareRendererE2ETest {

    @Test
    fun eglMirrorRendererCompositesBothChannelsAndSwitchesWithoutProducerError() {
        val outputReader = ImageReader.newInstance(800, 400, PixelFormat.RGBA_8888, 3)
        val renderer = EglMirrorRenderer()

        try {
            renderer.attachOutputSurface(outputReader.surface, 800, 400)

            val browserSurface = renderer.acquireInputSurface(CarMode.BROWSER, 800, 400)
            val mirrorSurface = renderer.acquireInputSurface(CarMode.MIRROR, 1080, 2340)
            assertNotNull(browserSurface)
            assertNotNull(mirrorSurface)

            // Draw into Browser channel
            val browserCanvas = browserSurface!!.lockCanvas(null)
            browserCanvas.drawColor(Color.BLUE)
            browserSurface.unlockCanvasAndPost(browserCanvas)

            // Draw into Mirror channel
            val mirrorCanvas = mirrorSurface!!.lockCanvas(null)
            mirrorCanvas.drawColor(Color.GREEN)
            mirrorSurface.unlockCanvasAndPost(mirrorCanvas)

            // Rapidly toggle modes, aspect ratios, and rotation on the single EGL output surface
            repeat(5) {
                renderer.setActiveChannel(CarMode.MIRROR)
                renderer.setAspectMode(AspectMode.FIT)
                assertNotNull(renderer.currentMapping())
                renderer.setAspectMode(AspectMode.FILL)
                renderer.updateSourceSize(CarMode.MIRROR, 2340, 1080)
                renderer.updateSourceSize(CarMode.MIRROR, 1080, 2340)
                renderer.setActiveChannel(CarMode.BROWSER)
            }

            // Clean detach and re-attach cycle
            renderer.detachOutputSurface()
            renderer.attachOutputSurface(outputReader.surface, 800, 400)
            renderer.releaseInputSurface(CarMode.BROWSER)
            renderer.releaseInputSurface(CarMode.MIRROR)
            renderer.detachOutputSurface()
        } finally {
            renderer.release()
            outputReader.close()
        }
    }

    @Test
    fun virtualWebViewRendererCreatesVirtualDisplayHandlesGesturesAndCleansUp() {
        val context = ApplicationProvider.getApplicationContext<CarMirrorApplication>()
        val reader = ImageReader.newInstance(800, 400, PixelFormat.RGBA_8888, 2)
        val webRenderer = VirtualWebViewRenderer(
            context = context,
            initialUrl = "about:blank",
            onUrlChanged = {}
        )

        try {
            webRenderer.attachSurface(reader.surface, 800, 400, 160)
            Thread.sleep(500)

            webRenderer.onClick(400f, 200f)
            webRenderer.onClick(Float.NaN, 200f)
            webRenderer.onScroll(0f, 40f)
            webRenderer.onScroll(0f, 40f)
            webRenderer.onScroll(Float.NaN, 0f)
            webRenderer.onFling(0f, -200f)
            webRenderer.onFling(Float.POSITIVE_INFINITY, 0f)
            webRenderer.loadUrl("about:blank")
            webRenderer.reload()
            webRenderer.goBack()
            webRenderer.goForward()
            webRenderer.loadHome()

            Thread.sleep(300)
            webRenderer.detachSurface()
        } finally {
            webRenderer.destroy()
            reader.close()
        }
    }
}
