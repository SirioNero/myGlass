package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.boxOf
import io.github.sirionero.myglass.apps.groundOf
import io.github.sirionero.myglass.apps.signOf
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

/** Which icons are signs, as those of nearly all the actions of an app, and can lie beside the signs of a menu in one colour. */
class SignTest {
    private val side = 156

    /** An icon by how much of its drawing there is at each point, from 0 to 1, over its ground: in between the two are mixed, as at a smoothed edge. */
    private fun icon(ground: Int = GROUND, round: Boolean = false, ink: (Int, Int) -> Int = { _, _ -> BLUE }, drawing: (Float, Float) -> Float) = IntArray(side * side) { at ->
        val x = at % side
        val y = at / side
        val middle = (side - 1) / 2f
        // A disc of 44 units on 48, as the old ones are.
        if (round && hypot(x - middle, y - middle) > side * 22 / 48f) 0 else mixed(ground, ink(x, y), drawing(x - middle, y - middle))
    }

    private fun mixed(one: Int, other: Int, part: Float): Int {
        fun at(shift: Int) = ((one shr shift and 0xFF) * (1 - part) + (other shr shift and 0xFF) * part + 0.5f).toInt() shl shift
        return OPAQUE or at(16) or at(8) or at(0)
    }

    /** A square, so far from the middle to its sides, with a smoothed edge one point wide. */
    private fun square(half: Float) = { x: Float, y: Float -> (half + 0.5f - maxOf(abs(x), abs(y))).coerceIn(0f, 1f) }

    /** A ring of a line this thick, as the outline of a sign. */
    private fun ring(radius: Float, thick: Float) = { x: Float, y: Float -> (thick / 2 + 0.5f - abs(hypot(x, y) - radius)).coerceIn(0f, 1f) }

    @Test
    fun `a drawing of one colour on a grey ground is a sign, and there is as much of it as there was`() {
        for (ground in listOf(GROUND, WHITE, DARK)) for (round in listOf(false, true)) for (drawing in listOf(square(35f), square(35.4f), ring(30f, 7f), ring(33f, 5.5f))) {
            val sign = signOf(icon(ground, round, drawing = drawing), side)
            assertNotNull("on ${"%08x".format(ground)}, round: $round", sign)
            val middle = (side - 1) / 2f
            for (y in 0 until side) for (x in 0 until side) {
                val point = sign!![y * side + x]
                assertEquals("white, to be given any colour", 0xFFFFFF, point and 0xFFFFFF)
                assertEquals(drawing(x - middle, y - middle), (point ushr 24) / 255f, 0.02f)
            }
        }
    }

    @Test
    fun `a letter on the colour of a contact is a picture`() {
        for (colour in listOf(0xFFDB4437, 0xFF1E8E3E, 0xFF3C5A80)) assertNull(signOf(icon(colour.toInt(), ink = { _, _ -> WHITE }, drawing = square(30f)), side))
    }

    @Test
    fun `a face is a picture, and so is a drawing of two colours`() {
        // All over the icon, or in the middle of a white one.
        val shades = { x: Int, y: Int -> OPAQUE or (90 + x) or (60 + (x + y) / 2 shl 8) or (40 + y shl 16) }
        assertNull(signOf(icon(ink = shades) { _, _ -> 1f }, side))
        assertNull(signOf(icon(ink = shades, drawing = square(40f)), side))
        assertNull(signOf(icon(ink = { x, _ -> if (x < side / 2) BLUE else RED }, drawing = square(35f)), side))
        // A few points of another one are not a second colour.
        assertNotNull(signOf(icon(ink = { x, y -> if (x in 70..85 && y in 70..85) RED else BLUE }, drawing = square(35f)), side))
    }

    @Test
    fun `an icon with nothing in it, or nothing around it, is no sign`() {
        assertNull(signOf(IntArray(side * side), side))
        assertNull(signOf(icon { _, _ -> 0f }, side))
        // A drawing on nothing has no ground to be told from: it may be a picture.
        assertNull(signOf(IntArray(side * side) { if (it % side in 40..115 && it / side in 40..115) BLUE else 0 }, side))
        assertNull("a grey disc, whose ground is all it has", signOf(icon(GREY, round = true) { _, _ -> 0f }, side))
    }

    /** What an app draws on nothing: so much of it at each point, from 0 to 1. */
    private fun alone(ink: (Int, Int) -> Int, drawing: (Float, Float) -> Float) = IntArray(side * side) { at ->
        val middle = (side - 1) / 2f
        val opacity = (drawing(at % side - middle, at / side - middle) * 255 + 0.5f).toInt()
        if (opacity == 0) 0 else (opacity shl 24) or (ink(at % side, at / side) and 0xFFFFFF)
    }

    @Test
    fun `a drawing of one grey on nothing is a sign, as opaque as it was`() {
        val plus = { x: Float, y: Float -> if (abs(y) < abs(x)) (22.5f - abs(x)).coerceIn(0f, 1f) * (3.7f - abs(y)).coerceIn(0f, 1f) else (22.5f - abs(y)).coerceIn(0f, 1f) * (3.7f - abs(x)).coerceIn(0f, 1f) }
        // Wide as the icon, with a hole in it: along the frame there is all of its colour.
        val holed = { x: Float, y: Float -> (71.5f - hypot(x, y)).coerceIn(0f, 1f) * (1f - square(20f)(x, y)) }
        for (ink in listOf(BLACK, WHITE, GREY)) for ((name, drawing) in listOf("a plus" to plus, "a disc with a hole" to holed, "a square" to square(30f))) {
            val icon = alone({ _, _ -> ink }, drawing)
            val sign = signOf(icon, side)
            assertNotNull("$name in ${"%08x".format(ink)}", sign)
            for (at in icon.indices) assertEquals(icon[at] and OPAQUE or 0xFFFFFF, sign!![at])
        }
    }

    @Test
    fun `one of two greys on nothing may be a picture`() {
        // The head of somebody without a face, on a disc that is too small to be a ground.
        assertNull(signOf(alone({ x, y -> if (hypot(x - 77.5f, y - 65f) < 14f) WHITE else GREY }) { x, y -> (50f - hypot(x, y)).coerceIn(0f, 1f) }, side))
        // A photo without colours.
        assertNull(signOf(alone({ x, y -> OPAQUE or (x + y) / 2 * 0x010101 }, square(40f)), side))
    }

    @Test
    fun `where a disc ends there is its shadow, and nothing of the sign`() {
        val drawing = square(24f)
        val icon = icon(WHITE, round = true, ink = { _, _ -> GREY }, drawing = drawing)
        // Below the disc, two points of it that are half there and darker.
        val disc = icon.clone()
        for (y in 2 until side) for (x in 0 until side) if (disc[y * side + x] == 0 && disc[(y - 2) * side + x] != 0) icon[y * side + x] = 0xA0A6A6A6.toInt()
        val sign = signOf(icon, side)!!
        assertArrayEquals("no more than the square", intArrayOf(54, 54, 102, 102), boxOf(sign, side))
        assertEquals(255, sign[77 * side + 77] ushr 24)
    }

    @Test
    fun `the ground is what an icon has along its frame, and how much of it`() {
        val whole = groundOf(icon(WHITE, drawing = square(35f)), side)!!
        assertEquals("as it is, and not as it is counted", WHITE, whole.colour)
        assertEquals(1f, whole.covered, 0f)
        assertEquals(1f, whole.even, 0f)
        val round = groundOf(icon(GROUND, round = true, drawing = square(35f)), side)!!
        assertEquals(GROUND, round.colour)
        assertTrue("a disc leaves the corners of the frame free: ${round.covered}", round.covered in 0.60f..0.80f)
        assertEquals(1f, round.even, 0f)
        val photo = groundOf(icon(ink = { x, y -> OPAQUE or x or (y shl 8) }) { _, _ -> 1f }, side)!!
        assertTrue("many colours: ${photo.even}", photo.even < 0.90f)
        assertNull(groundOf(IntArray(side * side), side))
    }

    @Test
    fun `a sign ends where there is nothing more to see`() {
        val pixels = IntArray(side * side)
        for (y in 20..59) for (x in 31..48) pixels[y * side + x] = WHITE
        // A trace of it farther out doesn't count.
        pixels[5 * side + 5] = 0x20FFFFFF
        assertArrayEquals(intArrayOf(31, 20, 49, 60), boxOf(pixels, side))
        assertNull(boxOf(IntArray(side * side), side))
    }

    private companion object {
        const val OPAQUE = 0xFF000000.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
        const val GROUND = 0xFFF5F5F5.toInt()
        const val DARK = 0xFF202124.toInt()
        const val GREY = 0xFF757575.toInt()
        const val BLACK = 0xFF000000.toInt()
        const val BLUE = 0xFF3F51B5.toInt()
        const val RED = 0xFFDB4437.toInt()
    }
}
