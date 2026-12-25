package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.shadeRoom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadeTest {
    /** What Android blurs by, for a blur of this radius; it spreads three times as far. */
    private fun spread(soft: Float) = 3 * (0.57735f * soft + 0.5f)

    @Test
    fun `the picture of a shadow holds the shape and all of its blur`() {
        // An icon of 64 dp in the emulator, where a dp is 2.625 pixels: the shadow is 3 dp down, and blurred by 10.
        val room = shadeRoom(0f, 7.875f, 168f, 175.875f, 26.25f)
        val out = spread(26.25f)
        assertTrue(room.x <= 0f - out)
        assertTrue(room.y <= 7.875f - out)
        assertTrue(room.x + room.width >= 168f + out)
        assertTrue(room.y + room.height >= 175.875f + out)
    }

    @Test
    fun `it is not much larger than that`() {
        val room = shadeRoom(0f, 7.875f, 168f, 175.875f, 26.25f)
        val out = spread(26.25f)
        assertTrue(room.width <= 168f + 2 * out + 4)
        assertTrue(room.height <= 168f + 2 * out + 4)
    }

    @Test
    fun `a shape on whole pixels has the same room on every side`() {
        val room = shadeRoom(10f, 20f, 110f, 220f, 6f)
        assertEquals(10 - room.x, room.x + room.width - 110)
        assertEquals(20 - room.y, room.y + room.height - 220)
        assertEquals(10 - room.x, 20 - room.y)
    }

    @Test
    fun `an icon that has no size yet has a picture all the same`() {
        // Before it is measured an icon is nothing wide, and so is its shadow.
        val room = shadeRoom(0f, 7.875f, 0f, 7.875f, 26.25f)
        assertTrue(room.width > 0)
        assertTrue(room.height > 0)
        assertTrue(room.x <= -spread(26.25f))
        // Nor would one that came out less than nothing wide, as a shadow narrower than its icon did.
        val less = shadeRoom(2.625f, 10.5f, -2.625f, -2.625f, 18.375f)
        assertTrue(less.width > 0)
        assertTrue(less.height > 0)
        assertTrue(less.x <= -2.625f - spread(18.375f))
    }
}
