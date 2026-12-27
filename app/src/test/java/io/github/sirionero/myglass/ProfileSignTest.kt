package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.badge
import io.github.sirionero.myglass.apps.holed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The sign that Android gives to the apps of another profile, as the work one, on their icons. */
class ProfileSignTest {
    /** Whether a point is inside an outline, given as x, y, x, y, ... */
    private fun FloatArray.holds(x: Float, y: Float): Boolean {
        var inside = false
        var j = size - 2
        for (i in indices step 2) {
            val ax = this[i]
            val ay = this[i + 1]
            val bx = this[j]
            val by = this[j + 1]
            if ((ay > y) != (by > y) && x < (bx - ax) * (y - ay) / (by - ay) + ax) inside = !inside
            j = i
        }
        return inside
    }

    /** Whether all of a disc, by points of its rim, is inside an outline. */
    private fun FloatArray.holdsDisc(x: Float, y: Float, radius: Float) =
        (0 until 72).all { val a = it * PI / 36; holds(x + radius * cos(a).toFloat(), y + radius * sin(a).toFloat()) }

    @Test
    fun `Android's disc is all inside every shape, with the hair around it or the gap`() {
        for (shape in IconShape.entries) {
            // On a picture, with the hair of a line around it, as the badge of a shortcut has.
            val spot = shape.badge(glass = false)
            assertTrue("$shape", shape.points(1f).holdsDisc(spot.middle, spot.middle, spot.size / 2 + IconArt.HAIR))
            // On glass it is a drawing: it ends where the pane takes the light, and the gap around it is on the pane.
            val glass = shape.badge(glass = true)
            assertTrue("$shape, on glass", shape.onGlass.points(1f, IconArt.RIM).holdsDisc(glass.middle, glass.middle, glass.size / 2))
            assertTrue("$shape, on glass", shape.onGlass.points(1f).holdsDisc(glass.middle, glass.middle, glass.size / 2 + glass.gap))
        }
    }

    /** A sign as Android draws the one of the work profile, [side] wide: a white disc with a case of blue in it, on nothing. */
    private fun work(side: Int): IntArray = IntArray(side * side) { at ->
        val x = at % side + 0.5f - side / 2f
        val y = at / side + 0.5f - side / 2f
        when {
            hypot(x, y) > side / 2f -> 0
            x in -side / 4f..side / 4f && y in -side / 6f..side / 5f -> 0xFF1A73E8.toInt()
            else -> -1
        }
    }

    @Test
    fun `on glass its ground is the colour of the drawing, and the case in it a hole`() {
        val side = 48
        val sign = work(side)
        val holed = holed(sign)
        for (at in sign.indices) {
            assertEquals("white, all of it", 0xFFFFFF, holed[at] and 0xFFFFFF)
            val alpha = holed[at] ushr 24
            when (sign[at]) {
                0 -> assertEquals("past the disc there is nothing", 0, alpha)
                -1 -> assertEquals("its ground is whole", 255, alpha)
                else -> assertEquals("the case is a hole", 0, alpha)
            }
        }
        assertEquals("nothing is changed of what Android drew", work(side).toList(), sign.toList())
    }

    @Test
    fun `where the case ends half of it is a hole, and where the disc ends it is as faint as it was`() {
        val blue = 0xFF1A73E8.toInt()
        val half = 0xFF8CB9F3.toInt()
        val faint = 0x60FFFFFF
        val pixels = IntArray(100) { if (it < 10) blue else -1 }.also {
            it[50] = half
            it[60] = faint
        }
        val holed = holed(pixels)
        assertEquals(255, holed[99] ushr 24)
        assertEquals(0, holed[0] ushr 24)
        assertEquals("half of the drawing, half of the ground", 128f, (holed[50] ushr 24).toFloat(), 8f)
        assertEquals(0x60, holed[60] ushr 24)
    }

    @Test
    fun `one with nothing in it is all ground, and nothing is nothing`() {
        val disc = IntArray(64) { if (it % 8 in 2..5) -1 else 0x00FFFFFF }
        assertEquals(disc.map { it ushr 24 }, holed(disc).map { it ushr 24 })
        assertTrue(holed(IntArray(16)).all { it ushr 24 == 0 })
    }
}
