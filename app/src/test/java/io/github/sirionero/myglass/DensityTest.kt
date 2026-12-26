package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.densityFor
import io.github.sirionero.myglass.theme.IconLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How fine a picture Android is asked for, for an icon: enough not to be stretched, and not much more. */
class DensityTest {
    private val all = listOf(160, 240, 320, 480, 640)

    @Test
    fun `a picture is asked for at the least density where it is as large as it is drawn`() {
        for (dp in listOf(48, 108)) for (pixels in 1..500) {
            val density = densityFor(dp, pixels)
            assertTrue("$density is one of those that apps have", density in all)
            assertTrue("$dp dp on $pixels pixels are stretched at $density", density == 640 || dp * density >= pixels * 160)
            for (less in all.filter { it < density }) assertTrue("$dp dp on $pixels pixels are enough at $less", dp * less < pixels * 160)
        }
    }

    @Test
    fun `an old icon of the Home is asked for finer than the phone is, and a small one is not`() {
        // 64 dp on a phone of 420 and on one of 480: its picture there is 126 and 144 pixels wide, and a tile is drawn on 202 and 230.
        assertEquals(listOf(640, 640), listOf(168, 192).map { IconArt.density(it, layers = false) })
        assertEquals("in layers it has pixels to spare", listOf(480, 480), listOf(168, 192).map { IconArt.density(it, layers = true) })
        // 40 dp, as what the search finds.
        assertEquals(listOf(480, 480), listOf(105, 120).map { IconArt.density(it, layers = false) })
        assertEquals(listOf(240, 320), listOf(105, 120).map { IconArt.density(it, layers = true) })
        // A tile is drawn a fifth larger than the icon is, see OwnTile: 144 pixels of 480 are enough for this side, and not for that.
        assertEquals("a tile of 156 pixels", 640, IconArt.density(130, layers = false))
        // The badge on a shortcut of the Home.
        val badge = IconArt.badgeSide(168, IconLook.Colour, IconShape.Squircle)
        assertEquals(52, badge)
        assertEquals(listOf(240, 160), listOf(false, true).map { IconArt.density(badge, it) })
    }

    @Test
    fun `none is drawn from a picture much larger than it, but for the smallest`() {
        for (side in 27..400) {
            // On its plate an old icon is at 0.72 of the side: the least it is drawn at. In layers there is all of it.
            val old = 48 * IconArt.density(side, layers = false) / 160 / (side * 0.72f)
            val layered = 108 * IconArt.density(side, layers = true) / 160 / (side * 1.5f)
            assertTrue("an old one on $side pixels, $old times as large", old < 2.5f)
            assertTrue("one in layers on $side pixels, $layered times as large", layered < if (side < 72) 2.7f else 1.52f)
        }
    }
}
