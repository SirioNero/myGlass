package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.glass.boxes
import io.github.sirionero.myglass.glass.haze
import io.github.sirionero.myglass.glass.shade
import io.github.sirionero.myglass.glass.softenPixels
import io.github.sirionero.myglass.glass.spread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class LayTest {
    private val screen = Size(1080f, 2400f)
    private val wide = Size(3200f, 2400f)
    private val tall = Size(1000f, 4000f)

    private fun same(expected: Rect, now: Rect) {
        for ((one, other) in listOf(expected.left to now.left, expected.top to now.top, expected.right to now.right, expected.bottom to now.bottom)) {
            assertEquals("$expected and $now", one, other, 0.02f)
        }
    }

    /** What of the picture is under a point of the screen. */
    private fun Lay.under(at: Offset, picture: Size): Offset {
        val part = part(picture, screen)
        return Offset(part.left + at.x / screen.width * part.width, part.top + at.y / screen.height * part.height)
    }

    @Test
    fun `a picture nobody moved is in the middle, and covers the screen`() {
        same(Rect(1060f, 0f, 2140f, 2400f), Lay().part(wide, screen))
        val high = 2400f * 1000 / 1080
        same(Rect(0f, 2000 - high / 2, 1000f, 2000 + high / 2), Lay().part(tall, screen))
        // A wallpaper as they come with myGlass, on a screen of its shape: all of it.
        same(Rect(0f, 0f, 1440f, 3200f), Lay().part(Size(1440f, 3200f), screen))
    }

    @Test
    fun `whatever the numbers, what is seen is inside the picture and as the screen is`() {
        for (picture in listOf(wide, tall, screen, Size(7f, 3000f))) {
            for (x in listOf(-3f, 0f, 0.31f, 1f, 1e30f)) for (zoom in listOf(-1f, 0f, 1f, 1.7f, 4f, 900f)) {
                val part = Lay(x, 1 - x, zoom).part(picture, screen)
                val where = "$picture, at $x, $zoom times: $part"
                assertTrue(where, part.left >= 0f && part.top >= 0f && part.right <= picture.width * 1.0001f && part.bottom <= picture.height * 1.0001f)
                assertEquals(where, screen.width / screen.height, part.width / part.height, 0.002f)
            }
        }
        assertEquals(1080 / 4f, Lay(zoom = 900f).part(wide, screen).width, 0.01f)
    }

    @Test
    fun `the picture follows the finger, and stops at its edge`() {
        val at = Offset(300f, 1000f)
        val was = Lay().under(at, wide)
        val moved = Lay().moved(wide, screen, at, Offset(-200f, 0f), 1f)
        same(Rect(was, 1f), Rect(moved.under(at + Offset(-200f, 0f), wide), 1f))
        // Up and down there is nothing more of it: it stays.
        assertEquals(0.5f, moved.moved(wide, screen, at, Offset(0f, 500f), 1f).y, 0.0001f)
        // Pulled far beyond the edge, it comes back at the first pixel.
        val end = moved.moved(wide, screen, at, Offset(-9000f, 0f), 1f)
        assertEquals(3200f, end.part(wide, screen).right, 0.02f)
        assertEquals(3190f, end.moved(wide, screen, at, Offset(10f, 0f), 1f).part(wide, screen).right, 0.02f)
    }

    @Test
    fun `what is between the fingers stays between them`() {
        val at = Offset(200f, 700f)
        val pan = Offset(12f, -30f)
        for (start in listOf(Lay(), Lay(0.3f, 0.6f, 1.5f))) {
            val was = start.under(at, wide)
            val new = start.moved(wide, screen, at, pan, 1.6f)
            assertEquals(start.zoom * 1.6f, new.zoom, 0.0001f)
            same(Rect(was, 1f), Rect(new.under(at + pan, wide), 1f))
        }
        // No nearer than it can be, no farther than it takes to cover the screen.
        assertEquals(4f, Lay(zoom = 3f).moved(wide, screen, at, pan, 5f).zoom, 0f)
        assertEquals(1f, Lay(zoom = 3f).moved(wide, screen, at, pan, 0.1f).zoom, 0f)
    }

    @Test
    fun `what the Home does to a picture stays when it is moved, and doesn't leave the Home`() {
        val lay = Lay(0.2f, 0.4f, 2f, 0.5f, 0.3f)
        val moved = lay.moved(wide, screen, Offset.Zero, Offset(40f, 40f), 1f)
        assertEquals(0.5f to 0.3f, moved.blur to moved.dark)
        assertEquals(Lay(0.2f, 0.4f, 2f), lay.spot)
    }

    @Test
    fun `a slider at its beginning leaves the picture sharp, and from there it only grows`() {
        assertEquals(0f, spread(0f, 1080f), 0f)
        assertEquals(0f, spread(0.03f, 1080f), 0f)
        val all = (4..100).map { spread(it / 100f, 1080f) }
        assertTrue(all.zipWithNext().all { (one, next) -> next > one })
        // The first step can just be seen, and the last leaves only the colours.
        assertEquals(2.8f, all.first(), 0.1f)
        assertEquals(64.8f, all.last(), 0.1f)
        assertEquals(0f, shade(0f), 0f)
        assertEquals(0.8f, shade(1f), 0.0001f)
        assertEquals(0.8f, shade(7f), 0.0001f)
    }

    @Test
    fun `a blur is made on few pixels, and spreads as far as it was asked to`() {
        assertNull(haze(0f))
        for (spread in listOf(0.7f, 2.8f, 5f, 9f, 20f, 65f, 200f)) {
            val haze = haze(spread)
            assertNotNull(haze)
            assertTrue("$spread", haze!!.scale in 0f..1f && haze.radius in 1..4)
            // On a card, a blur of less than a pixel is one of a pixel and a half.
            assertEquals("$spread", maxOf(spread, boxes(1)), boxes(haze.radius) / haze.scale, 0.01f)
            if (spread > 3f) assertTrue("$spread: ${haze.scale}", haze.scale <= 0.5f)
        }
    }

    @Test
    fun `three passes of a box spread as much as they are said to`() {
        for (radius in 1..4) {
            // A white line in the middle of black: how far its light goes, sideways.
            val side = 61
            val pixels = IntArray(side * side) { (0xFF shl 24) or if (it % side == side / 2) 0xFFFFFF else 0 }
            softenPixels(pixels, side, side, radius)
            val row = (0 until side).map { pixels[side / 2 * side + it] and 0xFF }
            val sum = row.sum().toDouble()
            val spread = sqrt(row.withIndex().sumOf { (x, light) -> light * (x - side / 2.0) * (x - side / 2.0) } / sum)
            assertTrue("$radius: $spread", abs(spread - boxes(radius)) < 0.25)
        }
    }
}
