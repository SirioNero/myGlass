package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.FAINT
import io.github.sirionero.myglass.apps.Found
import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.apps.On
import io.github.sirionero.myglass.apps.cutOut
import io.github.sirionero.myglass.apps.fills
import io.github.sirionero.myglass.apps.find
import io.github.sirionero.myglass.apps.groundBehind
import io.github.sirionero.myglass.apps.within
import io.github.sirionero.myglass.glass.paneRadius
import io.github.sirionero.myglass.glass.softenPixels
import io.github.sirionero.myglass.glass.squirclePoints
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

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
    fun `a drawing is cut out of a background that goes from one colour to another`() {
        // From violet to orange, corner to corner, with a white square in the middle.
        val back = icon { x, y -> ((x + y) * 255L / (2 * side - 2)).let { 0xFF000000 or (120 + it / 2 shl 16) or (60 + it / 2 shl 8) or (240 - it * 3 / 4) } }
        val front = icon { x, y -> if (x in 16..31 && y in 16..31) 0xFFFFFFFF else 0 }
        val both = icon { x, y -> if (front[y * side + x] != 0) 0xFFFFFFFF else back[y * side + x].toLong() and 0xFFFFFFFF }
        fun left(pixels: IntArray) = pixels.indices.count { front[it] == 0 && pixels[it] ushr 24 > 0 }

        val alone = both.clone().also { cutOut(it, side) }
        assertTrue("compared with one colour, a corner of the background is part of the drawing", left(alone) > 0)
        val cut = both.clone().also { cutOut(it, side, groundBehind(back, front)) }
        assertEquals("nothing of the background is left", 0, left(cut))
        for (i in cut.indices) if (front[i] != 0) assertEquals(255, cut[i] ushr 24)
    }

    @Test
    fun `what is behind a drawing is not asked of a picture that covers it, nor of a background with holes`() {
        val back = icon { _, _ -> 0xFF3060D0 }
        assertSame(back, groundBehind(back, icon { x, y -> if (x in 8..39 && y in 8..39) 0xFFFFFFFF else 0 }))
        assertNull("the picture has a ground of its own", groundBehind(back, icon { x, _ -> if (x > 4) 0xFFFFFFFF else 0 }))
        assertNull("a disc, with nothing around it", groundBehind(icon { x, y -> if ((x - 24) * (x - 24) + (y - 24) * (y - 24) < 500) 0xFF3060D0 else 0 }, icon { _, _ -> 0 }))
    }

    @Test
    fun `an icon of one colour on nothing stays whole`() {
        val pixels = icon { x, y -> if (x in 8..39 && y in 8..39) 0xFF20A0F0 else 0 }
        cutOut(pixels, side)
        assertEquals(255, pixels.opacity(24, 24))
        assertEquals(0, pixels.opacity(1, 1))
    }

    @Test
    fun `details show inside an outline, bright on a faint one, or as holes in a full one where they are few`() {
        /** How opaque are a dark square, so many points wide, on a light card, and the card. */
        fun card(wide: Int, points: Int): Pair<Int, Int> {
            val pixels = icon { x, y -> if (x in 24 until 24 + points && y in 24 - points / 2 until 24 + points / 2) 0xFF101010 else if (x in 24 - wide / 2 until 24 + wide / 2 && y in 10..37) 0xFFF0F0F0 else 0 }
            cutOut(pixels, side)
            assertEquals("nothing around it", 0, pixels.opacity(1, 1))
            return pixels.opacity(24, 24) to pixels.opacity(12, 15)
        }
        assertEquals("a third of the card: it is still there, under them", 255 to 76, card(40, 20))
        assertEquals("few, as the eyes of a robot: it is the drawing", 0 to 255, card(40, 8))
        assertEquals("as few, on a tile: a full one would be a white square", 255 to 76, card(28, 8))
    }

    @Test
    fun `what was found on an icon in one size counts in every other`() {
        val blue = 0xFF2050A0.toInt()
        /** How opaque are a line on a sheet, and the sheet: one that lies on nothing, or on a ground. */
        fun left(ground: Long, found: Found? = null): Pair<Int, Int> {
            val sheet = icon { x, y -> if (x !in 8..39 || y !in 8..39) ground else if (y in 21..26) 0xFFFFFFFF else 0xFF2050A0 }
            cutOut(sheet, side, found = found ?: find(sheet, side))
            return sheet.opacity(24, 24) to sheet.opacity(24, 14)
        }
        val faint = (255 * FAINT).toInt()
        assertEquals("its line", 255 to faint, left(0))
        assertEquals("nothing was on it", 255 to 255, left(0, Found(false, blue, null)))
        assertEquals("the sheet was its drawing", faint to 255, left(0, Found(false, blue, On(blue, true))))
        val grey = 0xFF808080
        assertEquals("its line, on a ground", 255 to faint, left(grey))
        assertEquals("nothing was on it, on a ground", 255 to 255, left(grey, Found(true, grey.toInt(), null)))
    }

    @Test
    fun `a few points in a hundred are details too, and fewer are not`() {
        /** A card of 40 by 25 points, light or of three hundred dark colours, with so many of another colour in the middle of it: how opaque the middle and a corner are. */
        fun card(points: Int, light: Boolean): Pair<Int, Int> {
            val pixels = icon { x, y ->
                val at = (y - 10) * 40 + x - 4L
                when {
                    x !in 4..43 || y !in 10..34 -> 0
                    x - 20 + (y - 20) * 5 in 0 until points && x in 20..24 -> if (light) 0xFF101010 else 0xFFFFFFFF
                    light -> 0xFFF0F0F0
                    else -> 0xFF000000 or (at % 7 * 16 shl 16) or (at / 7 % 7 * 16 shl 8) or (at / 49 % 7 * 16)
                }
            }
            cutOut(pixels, side)
            return pixels.opacity(20, 20) to pixels.opacity(4, 10)
        }
        for (light in listOf(true, false)) {
            assertEquals("two in a hundred", 0 to 255, card(20, light))
            assertEquals("one less, and the card is whole", 255 to 255, card(19, light))
        }
    }

    @Test
    fun `so few are no detail where they lie along the edge of an icon`() {
        /** How opaque a row of forty points of another colour is on glass, on a card of a thousand: a hole in it, if it is a detail. */
        fun card(row: Int): Int {
            val pixels = icon { x, y -> if (x !in 4..43 || y !in 10..34) 0 else if (y == row) 0xFFFFFFFF else 0xFF204060 }
            cutOut(pixels, side)
            return pixels.opacity(24, row)
        }
        assertEquals("inside it is a line, along its edge it is where two colours meet", listOf(0, 255, 255), listOf(11, 10, 34).map(::card))
    }

    @Test
    fun `so few details are a drawing when they lie together, and not the crumbs of an old icon`() {
        val side = 120
        /** A card of 80 by 80 points with less than five in a hundred of another colour: how many are bright on glass, and how many faint. */
        fun card(drawn: (Int, Int) -> Boolean): Pair<Int, Int> {
            val pixels = IntArray(side * side) {
                val x = it % side - 20
                val y = it / side - 20
                if (x !in 0..79 || y !in 0..79) 0 else if (drawn(x, y)) 0xFFFFFFFF.toInt() else 0xFF204060.toInt()
            }
            cutOut(pixels, side)
            return pixels.count { it ushr 24 == 255 } to pixels.count { it ushr 24 == 76 }
        }
        // A square of 14 by 14 points, but for its corners; and fifty grains of two by three.
        assertEquals(192 to 80 * 80 - 192, card { x, y -> x in 33..46 && y in 33..46 })
        assertEquals("the card is whole", 80 * 80 to 0, card { x, y -> x % 8 in 3..4 && y % 16 in 3..5 })
    }

    @Test
    fun `an icon that has most of the colour of its drawing, on a ground of many, still has the drawing in it`() {
        // A tile that goes from blue to red with a white square on it, a quarter of it: there is less of any other colour.
        val pixels = icon { x, y ->
            when {
                x !in 8..39 || y !in 8..39 -> 0
                x in 16..31 && y in 16..31 -> 0xFFFFFFFF
                else -> ((x + y) * 255L / (2 * side - 2)).let { 0xFF003C00 or (it shl 16) or (255 - it) }
            }
        }
        cutOut(pixels, side)
        assertEquals("the drawing", 255, pixels.opacity(24, 24))
        assertEquals("what it lies on is faint, and still there", listOf(76, 76, 76), listOf(8 to 8, 15 to 24, 39 to 39).map { (x, y) -> pixels.opacity(x, y) })
        assertEquals(0, pixels.opacity(1, 1))
    }

    @Test
    fun `what is drawn on a full block is seen, and a block with nothing on it stays whole`() {
        /** How opaque some points are of what lies on a blue ground: the first two are in a square, the others off it. */
        fun left(vararg at: Pair<Int, Int>, drawn: (Int, Int) -> Long): List<Int> {
            val pixels = icon { x, y -> drawn(x, y).let { if (it == 0L) 0xFF03A9F4 else it } }
            cutOut(pixels, side)
            return at.map { (x, y) -> pixels.opacity(x, y) }
        }
        fun sheet(x: Int, y: Int, on: (Int, Int) -> Long) = if (x !in 10..37 || y !in 10..37) 0 else on(x, y)

        assertEquals(
            "a white sheet with three light grey lines",
            listOf(255, 76, 76, 0),
            left(24 to 17, 24 to 20, 10 to 10, 4 to 4) { x, y -> sheet(x, y) { _, _ -> if (x in 14..33 && y in listOf(16, 17, 22, 23, 28, 29)) 0xFFE0E0E0 else 0xFFFFFFFF } },
        )
        assertEquals(
            "its edge is half of its ground, and no line",
            listOf(255, 76, 0),
            left(24 to 17, 10 to 24, 4 to 4) { x, y -> sheet(x, y) { _, _ -> if (x == 10 || x == 37 || y == 10 || y == 37) 0xFF81D4FA else if (x in 14..33 && y in 16..17) 0xFFE0E0E0 else 0xFFFFFFFF } },
        )
        assertEquals(
            "a card with a line on it: the line is a hole, and the card is full to its edge",
            listOf(0, 255, 255, 0),
            left(24 to 24, 24 to 17, 6 to 12, 2 to 24) { x, y -> if (x !in 6..41 || y !in 12..35) 0 else if (x in 14..33 && y in 23..25) 0xFFC0C0C0 else 0xFFFFFFFF },
        )
        assertEquals("with nothing on it", listOf(255, 255, 0), left(24 to 17, 10 to 10, 4 to 4) { x, y -> sheet(x, y) { _, _ -> 0xFFFFFFFF } })
        assertEquals(
            "one that shades has nothing on it either",
            listOf(255, 255, 255, 0),
            left(11 to 24, 24 to 24, 36 to 24, 4 to 4) { x, y -> sheet(x, y) { _, _ -> 0xFFFF0000 or ((x - 10L) * 6 shl 8) } },
        )
        // Most of what stands out is white in these two as well.
        assertEquals(
            "two things side by side, of which neither lies on the other",
            listOf(255, 255, 0),
            left(14 to 24, 34 to 24, 28 to 24) { x, y -> if (y !in 10..37) 0 else if (x in 8..25) 0xFFFFFFFF else if (x in 31..39) 0xFFFFD000 else 0 },
        )
        assertEquals(
            "a frame, which is seen as it is",
            listOf(255, 255, 0),
            left(12 to 24, 36 to 24, 24 to 24) { x, y -> sheet(x, y) { _, _ -> if (x in 15..32 && y in 15..32) 0 else if (x < 32) 0xFFFFFFFF else 0xFFFFD000 } },
        )
    }

    @Test
    fun `what is one point wide in an old icon is no detail of it, unless the icon is a small one`() {
        /** A card with a square on it, a line of two points, a thread and some points, on nothing; and how opaque each of its points is on glass. */
        fun card(side: Int): (Int, Int) -> Int {
            val colours = IntArray(side * side) {
                val x = it % side
                val y = it / side
                val white = x in side / 3..side / 2 && y in side / 3..side / 2 || y in side * 2 / 3..side * 2 / 3 + 1 && x > side / 4 || y == side / 4 || x == side / 4 && y % 5 == 0
                if (x !in side / 6 until side - side / 6 || y !in side / 6 until side - side / 6) 0 else if (white) 0xFFFFFFFF.toInt() else 0xFF204060.toInt()
            }
            cutOut(colours, side)
            return { x, y -> colours[y * side + x] ushr 24 }
        }
        for (side in listOf(168, 60)) {
            val left = card(side)
            val crumb = if (side < 100) 255 else 76
            assertEquals("a thread", crumb, left(side / 2, side / 4))
            assertEquals("a point", crumb, left(side / 4, side / 2 / 5 * 5))
            assertEquals("a line of two points", 255 to 255, left(side / 2, side * 2 / 3) to left(side / 2, side * 2 / 3 + 1))
            assertEquals("and what is under it", 76, left(side / 2, side * 2 / 3 + 2))
            // The square is there from edge to edge, and nothing around it.
            assertEquals(List(3) { 255 }, listOf(side / 3, 5 * side / 12, side / 2).map { left(it, 5 * side / 12) })
            assertEquals(76 to 76, left(side / 3 - 1, 5 * side / 12) to left(side / 2 + 1, 5 * side / 12))
            assertEquals("nor of the card", listOf(0, 76), listOf(side / 6 - 1, side / 6).map { left(it, side * 5 / 7) }.sorted())
        }
    }

    @Test
    fun `lines one point wide are the drawing where there is little else`() {
        val side = 168
        // Words on a sheet, as an old icon of 192 points has them when it is made smaller.
        val sheet = IntArray(side * side) {
            val x = it % side
            val y = it / side
            if (x !in 28..139 || y !in 28..139) 0 else if (y % 8 == 0 && x in 36..131) 0xFF302010.toInt() else 0xFFE8D0A0.toInt()
        }
        cutOut(sheet, side)
        assertEquals("a line, and the sheet", 255 to 76, sheet[64 * side + 80] ushr 24 to (sheet[68 * side + 80] ushr 24))
    }

    @Test
    fun `where the threads between its squares close, the ground of a game is still told from them`() {
        val side = 168
        val colours = listOf(0xFFE02020, 0xFF40C020, 0xFFF0A020, 0xFF20A0F0)
        // Ten by ten squares of eleven points and one between them, on black, which a fifth of them have none on.
        fun there(x: Int, y: Int) = x in 24..143 && y in 24..143
        fun free(x: Int, y: Int) = ((x - 24) / 12 + (y - 24) / 12 * 2) % 5 == 0
        val game = IntArray(side * side) {
            val x = it % side
            val y = it / side
            val thread = (x - 24) % 12 == 11 || (y - 24) % 12 == 11
            if (!there(x, y)) 0 else if (thread || free(x, y)) 0xFF000000.toInt() else colours[((x - 24) / 12 + (y - 24) / 12) % 4].toInt()
        }
        cutOut(game, side)
        for (y in 29..143 step 12) for (x in 29..143 step 12) assertEquals("at $x, $y", if (free(x, y)) 76 else 255, game[y * side + x] ushr 24)
    }

    @Test
    fun `a drawing has two levels, whatever greys its icon has`() {
        /** An icon that goes from its ground to white in as many steps as it is wide, from its left edge to the right one. */
        fun shades(filled: Boolean): List<Int> {
            // The frame that says what the ground is lies a little inside the edge: above and below it there is the ground alone.
            val pixels = icon { x, y ->
                val grey = if (y in 12..35) 0xFF else 0
                if (grey == 0) (if (filled || y in 8..39) 0xFF000000 else 0) else (x * 255L / (side - 1)).let { 0xFF000000 or (it shl 16) or (it shl 8) or it }
            }
            cutOut(pixels, side)
            return (0 until side).map { pixels.opacity(it, 24) }
        }
        for (filled in listOf(true, false)) {
            val faint = if (filled) 0 else 76
            val across = shades(filled)
            assertEquals("from the darkest to the brightest", across.sorted(), across)
            assertEquals(faint, across.first())
            assertEquals(255, across.last())
            // A fifth of all the greys there can be is all that is neither.
            val between = across.count { it != faint && it != 255 }
            assertTrue("$between of $side are neither faint nor full", between <= side / 5)
        }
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
    fun `a drawing that goes on to the edges is told from one that leaves its ground free`() {
        val side = 100
        /** What is left on glass of an icon that is white where it is [drawn], on blue. */
        fun left(drawn: (Int, Int) -> Boolean) = IntArray(side * side) { if (drawn(it % side, it / side)) 0xFFFFFFFF.toInt() else 0xFF2050A0.toInt() }.also { cutOut(it, side) }
        // The frame that says which the ground is goes through both: a hill is less of it than the sky.
        assertTrue("a landscape", fills(left { x, y -> y > 75 - x / 4 || hypot(x - 30f, y - 30f) < 12 }, side))
        assertTrue("a pole, as high as the icon", fills(left { x, _ -> x in 45..55 }, side))
        assertFalse("a disc", fills(left { x, y -> hypot(x - 49.5f, y - 49.5f) < 36 }, side))
        assertFalse("eight tenths", fills(left { x, y -> x in 10..89 && y in 30..69 }, side))
        assertTrue("and a little more", fills(left { x, y -> x in 10..90 && y in 30..69 }, side))
        assertFalse("nothing at all", fills(IntArray(side * side), side))
        // A trace of its ground, that nobody sees, doesn't count.
        assertFalse(fills(IntArray(side * side) { if (it % side in 30..69 && it / side in 30..69) 0xFFFFFFFF.toInt() else 0x20FFFFFF }, side))
    }

    @Test
    fun `a drawing larger than the others is made as large as they are, and no other`() {
        val side = 200
        fun drawn(x: IntRange, y: IntRange) = IntArray(side * side) { if (it % side in x && it / side in y) 0xFFFFFFFF.toInt() else 0x20FFFFFF }
        assertEquals(1f, within(drawn(60..139, 90..109), side, 111f), 0f)
        assertEquals("by its longer side", 111f / 160, within(drawn(20..179, 90..109), side, 111f), 0.0001f)
        assertEquals(111f / 200, within(drawn(90..109, 0..199), side, 111f), 0.0001f)
        assertEquals("nothing at all", 1f, within(IntArray(side * side), side, 111f), 0f)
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
