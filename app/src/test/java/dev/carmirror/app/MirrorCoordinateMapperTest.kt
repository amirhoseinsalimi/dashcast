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
        // Portrait 1080x2160 (aspect 0.5) on landscape 1600x800 (aspect 2.0)
        // Rendered width should be 400px centered at [600..1000]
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

        // Tap inside left letterbox bar is ignored
        assertNull(mapping.mapCarToPhone(200f, 400f))
        // Tap inside right letterbox bar is ignored
        assertNull(mapping.mapCarToPhone(1200f, 400f))

        // Tap at center of car screen maps to center of phone screen
        val center = mapping.mapCarToPhone(800f, 400f)
        assertNotNull(center)
        assertEquals(540f, center!!.x, 0.5f)
        assertEquals(1080f, center.y, 0.5f)
    }

    @Test
    fun landscapePhoneOnLandscapeCarFillModeMapsCenterAccurately() {
        // Landscape 2400x1080 on 1600x800 in FILL mode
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
}
