package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import io.github.sirionero.myglass.glass.inSight
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A pane nobody can see is not drawn again; one that shows by a pixel is. */
class SightTest {
    private val width = 1080f
    private val height = 2400f

    /** A pane that stands upright, by its sides. */
    private fun upright(left: Float, top: Float, right: Float, bottom: Float) =
        inSight(Offset(left, top), Offset(right, top), Offset(right, bottom), Offset(left, bottom), width, height)

    @Test
    fun `a pane on the screen is in sight`() {
        assertTrue(upright(100f, 200f, 400f, 500f))
        assertTrue("as large as the screen", upright(0f, 0f, width, height))
        assertTrue("larger than the screen", upright(-500f, -500f, 3000f, 3000f))
    }

    @Test
    fun `a pane past any side is out of sight`() {
        assertFalse("the page on the left", upright(-1080f, 200f, -40f, 500f))
        assertFalse("the page on the right", upright(1120f, 200f, 2160f, 500f))
        assertFalse("scrolled away above", upright(100f, -700f, 400f, -400f))
        assertFalse("not scrolled to yet", upright(100f, 2500f, 400f, 2800f))
        assertFalse("two pages away", upright(2200f, 200f, 3200f, 500f))
    }

    @Test
    fun `a pane that shows by a pixel is in sight, one that only touches the side is not`() {
        assertTrue(upright(-299f, 200f, 1f, 500f))
        assertTrue(upright(1079f, 200f, 1400f, 500f))
        assertTrue(upright(100f, -299f, 400f, 1f))
        assertTrue(upright(100f, 2399f, 400f, 2700f))
        assertFalse(upright(-300f, 200f, 0f, 500f))
        assertFalse(upright(1080f, 200f, 1400f, 500f))
        assertFalse(upright(100f, -300f, 400f, 0f))
        assertFalse(upright(100f, 2400f, 400f, 2700f))
    }

    @Test
    fun `the corners can come in any order`() {
        // A page turned upside down, or mirrored, is the same box.
        assertTrue(inSight(Offset(400f, 500f), Offset(100f, 500f), Offset(100f, 200f), Offset(400f, 200f), width, height))
        assertFalse(inSight(Offset(-40f, 500f), Offset(-1080f, 500f), Offset(-1080f, 200f), Offset(-40f, 200f), width, height))
    }

    @Test
    fun `a pane that is turned counts by the box around it`() {
        // A square on its corner, half over the left side.
        assertTrue(inSight(Offset(0f, 300f), Offset(100f, 400f), Offset(0f, 500f), Offset(-100f, 400f), width, height))
        // The same square away from the side.
        assertFalse(inSight(Offset(-200f, 300f), Offset(-100f, 400f), Offset(-200f, 500f), Offset(-300f, 400f), width, height))
        // Past the corner of the screen its box still reaches in, and it counts as seen: drawn once too often, never once too few.
        assertTrue(inSight(Offset(-60f, -160f), Offset(40f, -60f), Offset(-60f, 40f), Offset(-160f, -60f), width, height))
    }

    @Test
    fun `a corner that is not a number leaves the pane in sight`() {
        val nowhere = Offset(Float.NaN, Float.NaN)
        assertTrue(inSight(nowhere, nowhere, nowhere, nowhere, width, height))
        assertTrue(inSight(Offset(Float.NaN, 200f), Offset(400f, 200f), Offset(400f, 500f), Offset(100f, 500f), width, height))
        // Even where the numbers it has would put it out.
        assertTrue(inSight(Offset(Float.NaN, -700f), Offset(400f, -700f), Offset(400f, -400f), Offset(100f, -400f), width, height))
        assertTrue(inSight(Offset(Float.NEGATIVE_INFINITY, 200f), Offset(Float.POSITIVE_INFINITY, 200f), Offset(400f, 500f), Offset(100f, 500f), width, height))
    }

    @Test
    fun `nothing is in sight in a window with no room`() {
        assertFalse(inSight(Offset(0f, 0f), Offset(10f, 0f), Offset(10f, 10f), Offset(0f, 10f), 0f, 0f))
    }
}
