package dev.carmirror.app

import dev.carmirror.app.data.AspectMode
import dev.carmirror.app.mirror.MirrorCoordinateMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MirrorCoordinateMapperTest {

    @Test
    fun portraitPhoneOnLandscapeCarFitModeLetterboxesAndIgnoresBars() {
        val mapping = MirrorCoordinateMapper.compute(
            sourceWidth = 1080,
            sourceHeight = 2160,
            destWidth = 1600,
            destHeight = 800,
            aspectMode = AspectMode.FIT
        )

        assertEquals(0.25f, mapping.glScaleX, 0.001f)
        assertEquals(1.0f, mapping.glScaleY, 0.001f)
        assertEquals(600f, mapping.contentLeft, 0.1f)
        assertEquals(1000f, mapping.contentRight, 0.1f)

        assertNull(mapping.mapCarToPhone(200f, 400f))
        assertNull(mapping.mapCarToPhone(1200f, 400f))

        val center = mapping.mapCarToPhone(800f, 400f)
        assertNotNull(center)
        assertEquals(540f, center!!.x, 0.5f)
        assertEquals(1080f, center.y, 0.5f)

        val delta = mapping.mapCarDeltaToPhoneDelta(100f, 200f)
        assertEquals(270f, delta.dx, 0.5f)
        assertEquals(540f, delta.dy, 0.5f)
    }

    @Test
    fun wideSourceOnTallDestFitModeLetterboxesTopAndBottom() {
        val mapping = MirrorCoordinateMapper.compute(
            sourceWidth = 1920,
            sourceHeight = 1080,
            destWidth = 800,
            destHeight = 800,
            aspectMode = AspectMode.FIT
        )

        assertEquals(1.0f, mapping.glScaleX, 0.001f)
        assertEquals(0.5625f, mapping.glScaleY, 0.001f)
        assertNull(mapping.mapCarToPhone(400f, 10f))
        assertNull(mapping.mapCarToPhone(400f, 790f))

        val center = mapping.mapCarToPhone(400f, 400f)
        assertNotNull(center)
        assertEquals(960f, center!!.x, 1f)
        assertEquals(540f, center.y, 1f)
    }

    @Test
    fun landscapePhoneOnLandscapeCarFillModeMapsCenterAccurately() {
        val mapping = MirrorCoordinateMapper.compute(
            sourceWidth = 2400,
            sourceHeight = 1080,
            destWidth = 1600,
            destHeight = 800,
            aspectMode = AspectMode.FILL
        )

        assertEquals(1.0f, mapping.glScaleY, 0.001f)
        assert(mapping.glScaleX > 1.0f)

        val center = mapping.mapCarToPhone(800f, 400f)
        assertNotNull(center)
        assertEquals(1200f, center!!.x, 0.5f)
        assertEquals(540f, center.y, 0.5f)
    }

    @Test
    fun portraitPhoneOnLandscapeCarFillModeScalesY() {
        val mapping = MirrorCoordinateMapper.compute(
            sourceWidth = 1080,
            sourceHeight = 2160,
            destWidth = 1600,
            destHeight = 800,
            aspectMode = AspectMode.FILL
        )

        assertEquals(1.0f, mapping.glScaleX, 0.001f)
        assertEquals(4.0f, mapping.glScaleY, 0.001f)

        val center = mapping.mapCarToPhone(800f, 400f)
        assertNotNull(center)
        assertEquals(540f, center!!.x, 1f)
        assertEquals(1080f, center.y, 1f)
    }

    @Test
    fun zeroDimensionsReturnSafeFallbackAndNullPoint() {
        val mapping = MirrorCoordinateMapper.compute(0, 0, 1600, 800, AspectMode.FIT)
        assertEquals(1f, mapping.glScaleX, 0.001f)
        assertEquals(1f, mapping.glScaleY, 0.001f)
        assertNull(mapping.mapCarToPhone(100f, 100f))

        val delta = mapping.mapCarDeltaToPhoneDelta(50f, 50f)
        assertEquals(0f, delta.dx, 0.001f)
        assertEquals(0f, delta.dy, 0.001f)
    }
}
