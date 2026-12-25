package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.apps.cutOut
import io.github.sirionero.myglass.glass.paneRadius
import io.github.sirionero.myglass.glass.softenPixels
import io.github.sirionero.myglass.glass.squirclePoints
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelsTest {
    private val side = 48
    private fun icon(colour: (Int, Int) -> Long) = IntArray(side * side) { colour(it % side, it / side).toInt() }
    private fun IntArray.opacity(x: Int, y: Int) = this[y * side + x] ushr 24

    @Test
    fun `a drawing on a filled icon is cut out`() {
        val pixels = icon { x, y -> if (x in 16..31 && y in 16..31) 0xFFFFFFFF else 0xFF3060D0 }
        cutOut(pixels, side)
        assertEquals(255, pixels.opacity(24, 24))
        assertEquals(0, pixels.opacity(3, 3))
    }

    @Test
    fun `an icon of one colour on nothing stays whole`() {
        val pixels = icon { x, y -> if (x in 8..39 && y in 8..39) 0xFF20A0F0 else 0 }
        cutOut(pixels, side)
        assertEquals(255, pixels.opacity(24, 24))
        assertEquals(0, pixels.opacity(1, 1))
    }

    @Test
    fun `details show inside an outline`() {
        val pixels = icon { x, y -> if (x in 20..27 && y in 20..27) 0xFF101010 else if (x in 4..43 && y in 10..37) 0xFFF0F0F0 else 0 }
        cutOut(pixels, side)
        assertEquals(255, pixels.opacity(24, 24))
        assertTrue(pixels.opacity(10, 15) in 80..130)
    }

    @Test
    fun `blurring keeps a plain colour and the average of the others`() {
        val plain = IntArray(30 * 20) { 0xFF336699.toInt() }
        softenPixels(plain, 30, 20, 4)
        assertTrue(plain.all { it == 0xFF336699.toInt() })
        val half = IntArray(40 * 40) { if (it % 40 < 20) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
        softenPixels(half, 40, 40, 3)
        assertTrue((half[20 * 40 + 19] and 0xFF) in 100..155)
        assertEquals(0, half[20 * 40] and 0xFF)
    }

    @Test
    fun `a pane thinner than two pixels has a radius too`() {
        assertEquals(0.6f, paneRadius(18f, 0.6f), 0f)
        assertEquals(0.6f, paneRadius(0f, 0.6f), 0f)
        assertEquals(1f, paneRadius(0f, 40f), 0f)
        assertEquals(18f, paneRadius(18f, 40f), 0f)
    }

    @Test
    fun `the outline of the icons stays inside them`() {
        val points = squirclePoints(60f, 60f, 17f, 2.6f)
        assertTrue(points.all { it in -0.001f..60.001f })
    }

    @Test
    fun `a drawing on glass leaves the lit edge free, and an old square icon is not cut`() {
        val side = 157f
        val points = IconArt.outlinePoints(side, side * IconArt.RIM)
        assertEquals(side * 0.04f, points.min(), 0.01f)
        assertEquals(side * 0.96f, points.max(), 0.01f)
        assertFalse("the corner of a landscape goes", inside(points, side * 0.08f, side * 0.92f))
        // An icon that is not adaptive is drawn at 0.72 of the side.
        for (x in listOf(0.14f, 0.86f)) for (y in listOf(0.14f, 0.86f)) assertTrue(inside(points, side * x, side * y))
    }

    @Test
    fun `an icon in its own colours keeps the whole shape`() {
        assertArrayEquals(squirclePoints(157f, 157f, 157f * IconArt.RADIUS, 2.6f), IconArt.outlinePoints(157f, 0f), 0f)
    }

    /** Whether the point is in the outline, whose points are x, y, x, y, ... in order. */
    private fun inside(points: FloatArray, x: Float, y: Float): Boolean {
        val turns = (points.indices step 2).map { i ->
            val j = (i + 2) % points.size
            (points[j] - points[i]) * (y - points[i + 1]) - (points[j + 1] - points[i + 1]) * (x - points[i])
        }
        return turns.all { it >= 0 } || turns.all { it <= 0 }
    }
}
