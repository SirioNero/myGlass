package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.discOf
import io.github.sirionero.myglass.apps.drawingAlone
import io.github.sirionero.myglass.apps.drawingOff
import io.github.sirionero.myglass.apps.isWhite
import io.github.sirionero.myglass.apps.onGround
import io.github.sirionero.myglass.apps.ownColour
import io.github.sirionero.myglass.apps.ownTile
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.ownPlates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** The old icons that are a white tile or a white disc: a stamp, whose drawing goes on a pale plate of its own colour. */
class WhiteTileTest {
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

    /** A white tile with a smoothed edge, a grey line along it and a shadow under it, and a ring of [colour] in the middle. */
    private fun stamp(outline: (Float, Float) -> Float, colour: Long) = icon { x, y ->
        val inside = outline(x, y)
        when {
            abs(hypot(x, y) - 30) < 6 -> 0xFF000000 or colour
            inside >= 3 -> 0xFFFFFFFF
            inside >= 1 -> 0xFFBDBDBD
            inside > 0 -> ((inside * 255).toLong() shl 24) or 0xBDBDBD
            inside > -4 -> (((4 + inside) * 15).toLong() shl 24)
            else -> 0
        }
    }

    private fun ring(i: Int) = abs(hypot(i % side - middle, i / side - middle) - 30)

    @Test
    fun `white is a colour so light and so grey that a drawing on it is a stamp`() {
        for (white in listOf("#FFFFFF", "#F2F2F2", "#FFF4F4", "#F4F7FA")) assertTrue(white, isWhite(hexToArgb(white)!!))
        for (other in listOf("#EEEEEE", "#FFEFEF", "#E3F2FD", "#FFF59D", "#000000", "#1976D2")) assertFalse(other, isWhite(hexToArgb(other)!!))
    }

    @Test
    fun `the drawing of a white tile is alone, in its own colours, and nothing of the white is left`() {
        val pixels = stamp(tile, 0x1976D2)
        val own = ownColour(pixels, side)
        assertEquals("it is a tile of its own", -1, own)
        val alone = ownTile(pixels, side, own!!)!!.drawingAlone(side)!!
        for (i in alone.indices) {
            if (ring(i) < 5) assertEquals("on its ring", 0xFF1976D2.toInt(), alone[i])
            if (ring(i) > 8) assertEquals("at ${ring(i)} from its ring", 0, alone[i] ushr 24)
        }
        // It lies on its own pale plate: a blue one.
        assertEquals("#DDE8F4", argbToHex(ownPlates(alone).light))
    }

    @Test
    fun `the drawing of a white disc is alone too, without the line along its rim and its shadow`() {
        val pixels = stamp(disc, 0xD32F2F)
        val white = discOf(pixels, side)
        assertNotNull("it is a disc", white)
        assertTrue(isWhite(white!!.colour))
        val alone = drawingOff(pixels, side, onGround(pixels, side)!!)!!
        for (i in alone.indices) {
            if (ring(i) < 5) assertEquals("on its ring", 0xFFD32F2F.toInt(), alone[i])
            if (ring(i) > 8) assertEquals("at ${ring(i)} from its ring", 0, alone[i] ushr 24)
        }
    }

    @Test
    fun `a white tile with nothing on it has no drawing alone`() {
        val blank = icon { x, y -> if (tile(x, y) >= 1) 0xFFFFFFFF else 0 }
        assertNull(ownTile(blank, side, -1)?.drawingAlone(side))
    }
}
