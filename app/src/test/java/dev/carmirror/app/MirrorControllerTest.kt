package dev.carmirror.app

import android.graphics.SurfaceTexture
import android.view.Surface
import dev.carmirror.app.data.AspectMode
import dev.carmirror.app.data.CarMode
import dev.carmirror.app.mirror.MirrorController
import dev.carmirror.app.mirror.MirrorCoordinateMapper
import dev.carmirror.app.mirror.MirrorRendererEngine
import dev.carmirror.app.mirror.ViewportMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MirrorControllerTest {

    private class FakeEngine : MirrorRendererEngine {
        var currentChannel: CarMode = CarMode.BROWSER
        var currentAspect: AspectMode = AspectMode.FIT
        var attachedOutput: Pair<Int, Int>? = null
        var detachedCount = 0
        var released = false
        val acquiredChannels = mutableListOf<CarMode>()
        val releasedChannels = mutableListOf<CarMode>()
        var updatedSourceSize: Triple<CarMode, Int, Int>? = null
        var mapping: ViewportMapping? = null

        override fun currentMapping(): ViewportMapping? = mapping

        override fun acquireInputSurface(channel: CarMode, width: Int, height: Int): Surface {
            acquiredChannels += channel
            return Surface(SurfaceTexture(channel.ordinal + 1))
        }

        override fun releaseInputSurface(channel: CarMode) {
            releasedChannels += channel
        }

        override fun updateSourceSize(channel: CarMode, width: Int, height: Int) {
            updatedSourceSize = Triple(channel, width, height)
        }

        override fun setActiveChannel(channel: CarMode) {
            currentChannel = channel
        }

        override fun setAspectMode(mode: AspectMode) {
            currentAspect = mode
        }

        override fun attachOutputSurface(surface: Surface, width: Int, height: Int) {
            attachedOutput = width to height
        }

        override fun detachOutputSurface() {
            detachedCount++
            attachedOutput = null
        }

        override fun release() {
            released = true
        }
    }

    @Test
    fun controllerDelegatesLifecycleAndPreservesPreConfiguredModes() {
        val fake = FakeEngine()
        val controller = MirrorController { fake }

        // Configure before engine creation
        controller.setActiveMode(CarMode.MIRROR)
        controller.setAspectMode(AspectMode.FILL)
        assertNull(controller.currentMapping())

        // Invalid dimensions are safely ignored
        val surface = Surface(SurfaceTexture(0))
        controller.attachCarSurface(surface, 0, 400)
        assertNull(fake.attachedOutput)

        // Valid surface attaches and applies queued mode/aspect
        controller.attachCarSurface(surface, 1280, 720)
        assertEquals(1280 to 720, fake.attachedOutput)
        assertEquals(CarMode.MIRROR, fake.currentChannel)
        assertEquals(AspectMode.FILL, fake.currentAspect)

        val browserSurface = controller.acquireBrowserInputSurface(1280, 720)
        val mirrorSurface = controller.acquireMirrorInputSurface(1080, 2340)
        assertNotNull(browserSurface)
        assertNotNull(mirrorSurface)
        assertEquals(listOf(CarMode.BROWSER, CarMode.MIRROR), fake.acquiredChannels)

        controller.updateMirrorSourceSize(2340, 1080)
        assertEquals(Triple(CarMode.MIRROR, 2340, 1080), fake.updatedSourceSize)

        val expectedMapping = MirrorCoordinateMapper.compute(1080, 2340, 1280, 720, AspectMode.FIT)
        fake.mapping = expectedMapping
        assertEquals(expectedMapping, controller.currentMapping())

        controller.setActiveMode(CarMode.BROWSER)
        controller.setAspectMode(AspectMode.FIT)
        assertEquals(CarMode.BROWSER, fake.currentChannel)
        assertEquals(AspectMode.FIT, fake.currentAspect)

        controller.releaseBrowserInputSurface()
        controller.releaseMirrorInputSurface()
        assertEquals(listOf(CarMode.BROWSER, CarMode.MIRROR), fake.releasedChannels)

        controller.detachCarSurface()
        assertEquals(1, fake.detachedCount)

        controller.release()
        assertTrue(fake.released)

        browserSurface?.release()
        mirrorSurface?.release()
        surface.release()
    }
}
