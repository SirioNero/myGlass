package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.cutOut
import io.github.sirionero.myglass.apps.ownTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** The old icons that are a tile already, or a disc, whose colour goes on to the edge in place of a plate. */
class OwnTileTest {
    private val side = 168
    private val middle = (side - 1) / 2f

    /** An icon by what it has at each point, as far from its middle. */
    private fun icon(at: (Float, Float) -> Long) = IntArray(side * side) { at(it % side - middle, it / side - middle).toInt() }

    /** How far from the edge of a tile with round corners, or of a disc, a point inside it is. */
    private val disc = { x: Float, y: Float -> 75f - hypot(x, y) }
    private val tile = { x: Float, y: Float ->
        val dx = abs(x) - 52
        val dy = abs(y) - 52
        20f - if (dx > 0 && dy > 0) hypot(dx, dy) else maxOf(dx, dy)
    }

    /** A tile of [colour] with a smoothed edge, a shadow under it, and a white ring in the middle. */
    private fun old(outline: (Float, Float) -> Float, colour: Long) = icon { x, y ->
        val in_ = outline(x, y)
        when {
            abs(hypot(x, y) - 30) < 6 -> 0xFFFFFFFF
            in_ >= 1 -> 0xFF000000 or colour
            in_ > 0 -> ((in_ * 255).toLong() shl 24) or colour
            in_ > -4 -> (((4 + in_) * 15).toLong() shl 24)
            else -> 0
        }
    }

    @Test
    fun `a disc and a tile give their colour, and nothing of their edge is left`() {
        for (outline in listOf(disc, tile)) for (colour in listOf(0x00897BL, 0xD84315L, 0xFFFFFFL)) {
            val own = ownTile(old(outline, colour), side)
            assertNotNull(own)
            assertEquals((0xFF000000 or colour).toInt(), own!!.colour)
            for (i in own.pixels.indices) {
                val far = outline(i % side - middle, i / side - middle)
                val opacity = own.pixels[i] ushr 24
                if (far < 1.5f) assertEquals("at $far from the edge", 0, opacity)
                if (far > 4.5f) assertEquals("at $far from the edge", 255, opacity)
                // Whatever is left is of the tile or of its drawing: no shade of the shadow.
                val left = own.pixels[i] and 0xFFFFFF
                if (opacity > 0) assertTrue("%06x".format(left), left == colour.toInt() || left == 0xFFFFFF)
            }
        }
    }

    @Test
    fun `on glass there is its drawing alone`() {
        val own = ownTile(old(disc, 0x00897BL), side)!!
        cutOut(own.pixels, side)
        for (i in own.pixels.indices) {
            val drawn = abs(hypot(i % side - middle, i / side - middle) - 30) < 6
            assertEquals(if (drawn) 255 else 0, own.pixels[i] ushr 24)
        }
    }

    @Test
    fun `an icon with another outline, or of many colours, is no tile`() {
        assertNull("nothing", ownTile(IntArray(side * side), side))
        assertNull("a drawing on nothing", ownTile(icon { x, y -> if (abs(hypot(x, y) - 40) < 14) 0xFF23272E else 0 }, side))
        assertNull("a sheet, narrow and high", ownTile(icon { x, y -> if (abs(x) < 50 && abs(y) < 75) 0xFF1A237E else 0 }, side))
        assertNull("a photo", ownTile(icon { x, y -> 0xFF000000 or ((x + 90).toLong() shl 16) or (y + 90).toLong() }, side))
        assertNull("half of one colour and half of another", ownTile(icon { x, y -> if (disc(x, y) < 0) 0 else if (y < 0) 0xFF00897B else 0xFFD84315 }, side))
    }
}
