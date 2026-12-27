package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.LARGE
import io.github.sirionero.myglass.apps.closed
import io.github.sirionero.myglass.apps.cutOut
import io.github.sirionero.myglass.apps.discOf
import io.github.sirionero.myglass.apps.fullTile
import io.github.sirionero.myglass.apps.goneOn
import io.github.sirionero.myglass.apps.groundOf
import io.github.sirionero.myglass.apps.largestIn
import io.github.sirionero.myglass.apps.offGround
import io.github.sirionero.myglass.apps.onGround
import io.github.sirionero.myglass.apps.own
import io.github.sirionero.myglass.apps.ownTile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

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
        own.cutOut(side)
        for (i in own.pixels.indices) {
            val drawn = abs(hypot(i % side - middle, i / side - middle) - 30) < 6
            assertEquals(if (drawn) 255 else 0, own.pixels[i] ushr 24)
        }
    }

    @Test
    fun `on glass there is its drawing alone where the edge of the tile is on the frame too`() {
        // The frame that says what the ground of an icon is is 12 points inside this one: with its edge the tile loses those.
        val side = 96
        val own = ownTile(IntArray(side * side) { if (it % side !in 11..84 || it / side !in 11..84) 0 else if (it % side in 40..59 && it / side in 40..59) -1 else 0xFF1976D2.toInt() }, side)!!
        assertNull("nothing is left there", groundOf(own.pixels, side))
        own.cutOut(side)
        for (at in own.pixels.indices) assertEquals(if (at % side in 40..59 && at / side in 40..59) 255 else 0, own.pixels[at] ushr 24)
    }

    @Test
    fun `an icon whose drawing is a hole in its colour is no tile, that would be the colour with nothing on it`() {
        /** An icon of one colour with this outline, and nothing where there is a [hole] in it. */
        fun cut(outline: (Float, Float) -> Float, hole: (Float, Float) -> Boolean) = icon { x, y -> if (outline(x, y) > 0 && !hole(x, y)) 0xFF1976D2 else 0 }
        val holes = listOf<Pair<String, (Float, Float) -> Boolean>>(
            "a ring, or the frame of a photo" to { x, y -> maxOf(abs(x), abs(y)) < 58 && hypot(x, y) < 66 },
            "a clock, with its hands" to { x, y -> hypot(x, y) < 56 && !(abs(x) < 7 && y > -40 && y < 7) && !(abs(y) < 7 && x > 0 && x < 30) },
            "a letter" to { x, y -> abs(x) < 9 && abs(y) < 40 },
            "a figure that is open at the bottom" to { x, y -> abs(x) < 12 && y > -30 },
            "three dots" to { x, y -> minOf(hypot(x - 30, y), hypot(x, y), hypot(x + 30, y)) < 9 },
            "the hole of a record" to { x, y -> hypot(x, y) < 8 },
        )
        for (outline in listOf(disc, tile)) {
            assertNotNull("with nothing cut out of it, it is one", ownTile(cut(outline) { _, _ -> false }, side))
            for ((what, hole) in holes) {
                assertTrue("$what: by its frame alone it is one", groundOf(cut(outline, hole), side)!!.own)
                assertNull(what, ownTile(cut(outline, hole), side))
            }
        }
        assertNull("a ring with hands of another colour", ownTile(icon { x, y -> if (disc(x, y) < 0) 0 else if (hypot(x, y) > 56) 0xFFC62828 else if (abs(x) < 7) 0xFF1565C0 else 0 }, side))
    }

    @Test
    fun `an icon with another outline, or of many colours, is no tile`() {
        assertNull("nothing", ownTile(IntArray(side * side), side))
        assertNull("a drawing on nothing", ownTile(icon { x, y -> if (abs(hypot(x, y) - 40) < 14) 0xFF23272E else 0 }, side))
        assertNull("a sheet, narrow and high", ownTile(icon { x, y -> if (abs(x) < 50 && abs(y) < 75) 0xFF1A237E else 0 }, side))
        assertNull("a photo", ownTile(icon { x, y -> 0xFF000000 or ((x + 90).toLong() shl 16) or (y + 90).toLong() }, side))
        assertNull("half of one colour and half of another", ownTile(icon { x, y -> if (disc(x, y) < 0) 0 else if (y < 0) 0xFF00897B else 0xFFD84315 }, side))
    }

    @Test
    fun `a tile of one colour is less large in a round shape that would cut its drawing`() {
        fun largest(shape: IconShape, at: (Float, Float) -> Long) = largestIn(shape.points(1f), icon(at), side, -1)
        /** How large a white tile is in a shape, with a line along its edge and black where there is a drawing. */
        fun large(shape: IconShape, drawn: (Float, Float) -> Boolean) = largest(shape) { x, y -> if (tile(x, y) < 0) 0 else if (tile(x, y) < 3 || drawn(x, y)) 0xFF000000 else 0xFFFFFFFF }
        val circle = IconShape.Circle
        assertEquals("one with nothing on it", LARGE, large(circle) { _, _ -> false })
        assertEquals("a ring", LARGE, large(circle) { x, y -> abs(hypot(x, y) - 50) < 8 })
        assertEquals("a dot near a corner", 1.1f, large(circle) { x, y -> hypot(x - 47, y - 47) < 5 })
        assertEquals("one that is nearer still", 1f, large(circle) { x, y -> hypot(x - 52, y - 52) < 5 })
        assertEquals("in the corner that a drop has", LARGE, large(IconShape.Drop) { x, y -> hypot(x - 52, y + 52) < 5 })
        assertEquals("a frame, whose corners are cut at any size", LARGE, largest(circle) { x, y -> if (abs(maxOf(abs(x), abs(y)) - 70) < 3) 0xFF000000 else 0xFFFFFFFF })
        assertEquals("a shadow, which is no drawing", LARGE, largest(circle) { x, y -> if (tile(x, y) < 0) 0 else if (x + y > 60) 0xFFB0B0B0 else 0xFFFFFFFF })
    }

    @Test
    fun `a disc is told from a tile, a ring and a figure, and is even when its rim is of one colour`() {
        /** A disc with a line along its edge and a shadow under it, and in it at each point the colour that is there. */
        fun round(colour: (Float, Float) -> Long) = icon { x, y ->
            val in_ = disc(x, y)
            if (in_ >= 2) colour(x, y) else if (in_ >= 0) 0xFF000000 else if (in_ > -4) ((4 + in_) * 15).toLong() shl 24 else 0
        }
        val green = 0xFF2E7D32
        val plain = discOf(round { x, y -> if (hypot(x, y) < 60) 0xFFFFFFFF else green }, side)!!
        // Its last point that is all there is 74.5 from the middle: it is 150 wide, and what there is under it is not of it.
        assertEquals(listOf(84, 84, 150), listOf(plain.x, plain.y, plain.wide).map { (it * side).roundToInt() })
        assertEquals("not the line along its edge", green.toInt(), plain.colour)
        assertTrue("one with another in it", plain.even && !plain.past)
        assertTrue("one with a letter that comes to its rim", discOf(round { x, y -> if (abs(x) < 20) 0xFFFFFFFF else green }, side)!!.even)
        assertFalse("one that shades", discOf(round { _, y -> 0xFF400000 or ((y + 90).toLong() shl 8) }, side)!!.even)
        assertFalse("half of one colour and half of another", discOf(round { _, y -> if (y < 0) green else 0xFFD84315 }, side)!!.even)
        val beside = discOf(icon { x, y -> if (abs(x - 55) < 12 && abs(y - 55) < 12) 0xFFFFC107 else if (disc(x, y) >= 0) green else 0 }, side)!!
        assertTrue("one with a small sign beside it", beside.even && beside.past)

        assertNull("nothing", discOf(IntArray(side * side), side))
        assertNull("a tile", discOf(shadowed { _, _ -> green }, side))
        assertNull("a ring", discOf(icon { x, y -> if (abs(hypot(x, y) - 60) > 14) 0 else green }, side))
        assertNull("one with a hole", discOf(icon { x, y -> if (disc(x, y) < 0 || hypot(x, y) < 12) 0 else green }, side))
        assertNull("one that is hardly there", discOf(icon { x, y -> if (disc(x, y) < 0) 0 else 0x802E7D32 }, side))
        assertNull("an egg", discOf(icon { x, y -> if (hypot(x / 67, y / 75) < 1) green else 0 }, side))
        assertNull("a small one in a corner", discOf(icon { x, y -> if (hypot(x - 40, y - 40) < 40) green else 0 }, side))
    }

    @Test
    fun `a disc in a thin white ring is told from one with a ground of its own, as the dial of a clock`() {
        /** A disc with a line along its edge and a shadow under it, and in it at each point the colour that is there. */
        fun round(colour: (Float, Float) -> Long) = icon { x, y ->
            val in_ = disc(x, y)
            if (in_ >= 2) colour(x, y) else if (in_ >= 0) 0xFF000000 else if (in_ > -4) ((4 + in_) * 15).toLong() shl 24 else 0
        }
        val white = 0xFFFFFFFF
        val dial = 0xFF303030
        // A ring from 66 to 73 of a disc of 75: an eighth of its radius at the most.
        val clock = discOf(round { x, y -> if (hypot(x, y) > 66) white else if (abs(x) < 3 && y < 0) white else dial }, side)!!
        assertTrue("a dark dial in a thin white ring", clock.ringed && clock.even)
        assertFalse("a thick one", discOf(round { x, y -> if (hypot(x, y) > 45) white else dial }, side)!!.ringed)
        assertFalse("a white disc with a sign in it", discOf(round { x, _ -> if (abs(x) < 20) dial else white }, side)!!.ringed)
        assertFalse("a ring of a colour", discOf(round { x, y -> if (hypot(x, y) > 66) 0xFFD84315 else dial }, side)!!.ringed)
        assertFalse("a white ring around a disc nearly as light", discOf(round { x, y -> if (hypot(x, y) > 66) white else 0xFFE0E0E0 }, side)!!.ringed)
    }

    /** A tile with a shadow under it, and at each point of it the colour that is there. */
    private fun shadowed(colour: (Float, Float) -> Long) = icon { x, y ->
        val in_ = tile(x, y)
        if (in_ >= 1) colour(x, y) else if (in_ > -4) ((4 + in_) * 15).toLong() shl 24 else 0
    }

    @Test
    fun `a tile that shades, has a frame or is a picture is one to its edges, without its shadow`() {
        val tiles = listOf(
            "one that shades" to shadowed { _, y -> 0xFF400000 or ((y + 90).toLong() shl 8) },
            "one with a frame" to shadowed { x, y -> if (tile(x, y) < 5) 0xFFFFFFFF else if (y < 10) 0xFF1A237E else 0xFF2E7D32 },
            "half of one colour and half of another" to shadowed { _, y -> if (y < 0) 0xFF00897B else 0xFFD84315 },
        )
        for ((what, pixels) in tiles) {
            assertNull("$what: no colour of it can go on", ownTile(pixels, side))
            val full = fullTile(pixels, side)
            assertNotNull(what, full)
            // Its last point that is all there is 70.5 from the middle: from the 14th to the 155th.
            assertEquals(what, listOf(13, 13, 155, 155), listOf(full!!.left, full.top, full.right, full.bottom).map { (it * side).roundToInt() })
        }
        val photo = fullTile(icon { x, y -> 0xFF000000 or ((x + 90).toLong() shl 16) or (y + 90).toLong() }, side)!!
        assertEquals("a photo that fills its icon", listOf(0f, 0f, 1f, 1f), listOf(photo.left, photo.top, photo.right, photo.bottom))
        assertNotNull("one with corners of a third of it", fullTile(icon { x, y -> if (hypot(maxOf(abs(x) - 25, 0f), maxOf(abs(y) - 25, 0f)) < 50) 0xFF400000 or ((y + 90).toLong() shl 8) else 0 }, side))
        assertNotNull("one with a corner folded a little", fullTile(icon { x, y -> if (maxOf(abs(x), abs(y)) < 75 && x - y < 126) 0xFF400000 or ((y + 90).toLong() shl 8) else 0 }, side))
        // What there is most of along its edge, a little in from the line that it has there.
        val framed = shadowed { x, y -> if (tile(x, y) < 3) 0xFF000000 else if (x < 0 && abs(y) < 20) 0xFF2E7D32 else 0xFFFFC107 }
        assertEquals(0xFFFFC107.toInt(), fullTile(framed, side)!!.colour)
    }

    @Test
    fun `a disc, a figure, a sheet and a frame with nothing in it keep their outline, and lie on a plate`() {
        /** A colour that goes from red to blue: none of these is a tile of one colour. */
        fun shade(y: Float) = 0xFF000000 or ((90 - y).toLong() shl 16) or (y + 90).toLong()
        assertNull("nothing", fullTile(IntArray(side * side), side))
        assertNull("a disc", fullTile(icon { x, y -> if (disc(x, y) < 0) 0 else shade(y) }, side))
        assertNull("a ring", fullTile(icon { x, y -> if (abs(hypot(x, y) - 60) > 14) 0 else shade(y) }, side))
        assertNull("a sheet, narrow and high", fullTile(icon { x, y -> if (abs(x) < 65 && abs(y) < 75) shade(y) else 0 }, side))
        assertNull("half way between a tile and a disc", fullTile(icon { x, y -> if ((abs(x) / 75).pow(2.8f) + (abs(y) / 75).pow(2.8f) < 1) shade(y) else 0 }, side))
        assertNull("a sheet with a corner folded away", fullTile(icon { x, y -> if (maxOf(abs(x), abs(y)) < 75 && x - y < 112) shade(y) else 0 }, side))
        assertNull("a sign with eight sides", fullTile(icon { x, y -> if (maxOf(abs(x), abs(y), (abs(x) + abs(y)) * 0.707f) < 75) shade(y) else 0 }, side))
        assertNull("a stamp, with a notch in a side", fullTile(icon { x, y -> if (maxOf(abs(x), abs(y)) < 75 && !(x < -66 && abs(y) < 6)) shade(y) else 0 }, side))
        assertNull("a small one in the middle of nothing", fullTile(icon { x, y -> if (maxOf(abs(x), abs(y)) < 58) shade(y) else 0 }, side))
        assertNull("the frame of a photo", fullTile(shadowed { x, y -> if (maxOf(abs(x), abs(y)) < 40) 0 else shade(y) }, side))
        assertNull("a house, with its roof", fullTile(icon { x, y -> if (abs(y) < 75 && abs(x) < minOf(75f, y + 80)) shade(y) else 0 }, side))
        assertNull("a sheet with a tab, that is not there along all of its top", fullTile(icon { x, y -> if (maxOf(abs(x), abs(y)) < 75 && (y > -55 || x < 10)) shade(y) else 0 }, side))
        for (way in listOf(7, -7)) {
            val pile = icon { x, y -> if (maxOf(abs(x + way), abs(y + 7)) < 68 || maxOf(abs(x - way), abs(y - 7)) < 68) shade(y) else 0 }
            assertNull("two sheets, one a little past the other", fullTile(pile, side))
        }
        // A line that goes past a tile is no part of its box, or that would be no square.
        val past = shadowed { _, y -> shade(y) }.also { for (x in 0 until side) for (y in 80..81) it[y * side + x] = 0xFFFFFFFF.toInt() }
        assertEquals(13 to 155, fullTile(past, side)!!.let { (it.left * side).roundToInt() to (it.right * side).roundToInt() })
    }

    @Test
    fun `on glass a tile of many colours, or a disc, is its drawing alone where its ground goes along its edge`() {
        fun shade(y: Float) = 0xFF400000 or ((y + 90).toLong() shl 8)
        fun ring(x: Float, y: Float) = abs(hypot(x, y) - 30) < 8
        val round = icon { x, y -> if (disc(x, y) < 0) 0 else if (ring(x, y)) 0xFFFFFFFF else 0xFF2E7D32 }
        for ((what, pixels) in listOf("a tile with a line along its edge" to shadowed { x, y -> if (tile(x, y) < 4 || ring(x, y)) 0xFFFFFFFF else shade(y) }, "a disc" to round)) {
            offGround(pixels, side, onGround(pixels, side)!!)
            for (i in pixels.indices) {
                val far = abs(hypot(i % side - middle, i / side - middle) - 30)
                // Where the ring ends a crumb of a point could go.
                if (far < 7) assertEquals("$what: $far from its ring", 255, pixels[i] ushr 24) else if (far > 9) assertEquals("$what: $far from its ring", 0, pixels[i] ushr 24)
            }
        }
        for ((what, drawn) in listOf<Pair<String, (Float, Float) -> Long>>(
            "nothing on it" to { _, _ -> 0xFF2E7D32 },
            "half of one colour and half of another" to { _, y -> if (y < -4) 0xFF2E7D32 else 0xFFFFFFFF },
            "a thin line" to { x, y -> if (hypot(x, y) < 60 && abs(y) < 4) 0xFFFFFFFF else shade(y) },
            "a picture of nine squares" to { x, y -> 0xFF000000 or listOf(0x000000L, 0xD50000L, 0x00C853L, 0x2962FFL, 0x00B8D4L, 0xFFD600L, 0xAA00FFL, 0xFFFFFFL, 0x795548L)[(x + 75).toInt() / 50 + (y + 75).toInt() / 50 * 3] },
        )) {
            assertNull(what, onGround(shadowed(drawn), side))
        }
        assertNull("nothing at all", onGround(IntArray(side * side), side))
    }

    @Test
    fun `a tile is even when its drawing leaves the four sides alone, and they are no frame of thin lines`() {
        fun even(colour: (Float, Float) -> Long) = fullTile(shadowed(colour), side)!!.even
        fun shade(y: Float) = 0xFF400000 or ((y + 90).toLong() shl 8)
        assertTrue("a ring on a shade", even { x, y -> if (abs(hypot(x, y) - 40) < 6) 0xFFFFFFFF else shade(y) })
        assertTrue("one with a line along its edge", even { x, y -> if (tile(x, y) < 3) 0xFFFFFFFF else shade(y) })
        assertTrue("one in a wide frame", even { x, y -> if (tile(x, y) < 14) 0xFFFFFFFF else shade(y) })
        assertTrue("the sea and the sky", even { _, y -> if (y < 0) 0xFF4FC3F7 else 0xFF1565C0 })
        for ((what, bar) in listOf<Pair<String, (Float, Float) -> Float>>("left" to { x, _ -> x }, "top" to { _, y -> y }, "right" to { x, _ -> -x }, "bottom" to { _, y -> -y })) {
            assertFalse("a letter that comes to the $what", even { x, y -> if (bar(x, y) < 0 && abs(if (what in listOf("left", "right")) y else x) < 8) 0xFFFFFFFF else shade(y) })
        }
        assertFalse("three thin lines, one in the other", even { x, y -> if (tile(x, y) < 5) 0xFF00A859 else if (tile(x, y) < 8) 0xFFFFCB05 else if (tile(x, y) < 12) 0xFF2E3192 else 0xFFFFFFFF })
    }

    @Test
    fun `what a tile has at its sides goes on past them, and no drawing is drawn out`() {
        val side = 100
        /** A tile from 10 to 90 that shades from its top down, with a black line along its edge, on nothing. */
        fun small(drawn: (Int, Int) -> Boolean = { _, _ -> false }): IntArray {
            val pixels = IntArray(side * side) {
                val x = it % side
                val y = it / side
                val edge = minOf(x - 10, y - 10, minOf(89 - x, 89 - y))
                if (edge < 0) 0 else if (edge == 0 || drawn(x, y)) 0xFF000000.toInt() else 0xFF800000.toInt() or (y * 2 shl 8)
            }
            return goneOn(pixels, side, 10, 10, 90, 90)
        }
        fun shade(y: Int) = 0xFF800000.toInt() or (y * 2 shl 8)
        val gone = small()
        for (y in listOf(20, 50, 80)) for (x in listOf(0, 5, 10, 11, 50, 89, 95, 99)) assertEquals("at $x, $y", shade(y), gone[y * side + x])
        assertEquals("above it, all as its first row past the line", List(4) { shade(13) }, listOf(0, 5, 10, 12).map { gone[it * side + 50] })
        assertEquals("and below it", List(3) { shade(86) }, listOf(87, 89, 99).map { gone[it * side + 50] })
        // A bar that goes to the left side: there what is past it stays as it was, and the line is still there.
        val drawn = small { x, y -> x < 40 && y in 45..54 }
        assertEquals(listOf(0, 0xFF000000.toInt(), shade(30)), listOf(5, 10, 14).map { drawn[30 * side + it] })
        assertEquals("the other sides go on", shade(50) to shade(13), drawn[50 * side + 95] to drawn[5 * side + 50])
    }

    @Test
    fun `a round corner of a tile goes on from its curve, and nothing is left of its line`() {
        val side = 100
        val line = 0xFF000000.toInt()
        /** How far a point is inside a tile from 10 to 90 whose corners are a quarter of it. */
        fun inside(x: Int, y: Int) = 20 - hypot(maxOf(abs(x - 49.5f) - 20, 0f), maxOf(abs(y - 49.5f) - 20, 0f))
        fun tile(drawn: (Int, Int) -> Boolean = { _, _ -> false }) = IntArray(side * side) {
            val x = it % side
            val y = it / side
            if (inside(x, y) < 0) 0 else if (inside(x, y) < 1.5f || drawn(x, y)) line else 0xFF800000.toInt() or (y * 2 shl 8)
        }
        val gone = goneOn(tile(), side, 10, 10, 90, 90)
        // It shades from its top down: as far out as it goes, no point is of another colour than what is near it.
        for (at in gone.indices) {
            val green = gone[at] shr 8 and 0xFF
            assertEquals("at ${at % side}, ${at / side}", 0xFF80 to 0, (gone[at] ushr 16) to (gone[at] and 0xFF))
            assertTrue("at ${at % side}, ${at / side}: $green", green in 26..172 && abs(green - (at / side).coerceIn(13, 86) * 2) < 14)
        }
        // Where a drawing comes to one of its two sides it stays as it was.
        val drawn = tile { x, y -> x < 40 && y in 45..54 }
        val stays = goneOn(drawn, side, 10, 10, 90, 90)
        assertEquals(listOf(0, 0, line), listOf(0 to 13, 12 to 13, 14 to 17).map { (x, y) -> stays[y * side + x] })
        assertEquals("on the other side it goes on", 0xFF, stays[side - 1] ushr 24)
    }

    @Test
    fun `a tile of two or three bands goes on with them, and a drawing that comes to its side does not`() {
        val side = 100
        val red = 0xFFB71C1C.toInt()
        val sand = 0xFFFFCA28.toInt()
        val blue = 0xFF1565C0.toInt()
        /** What is past the left side of a tile from 10 to 90, at three heights: it is of one colour along each of its rows, with a line along its edge. */
        fun past(row: (Int) -> Int): List<Int> {
            val pixels = IntArray(side * side) {
                val edge = minOf(it % side - 10, it / side - 10, minOf(89 - it % side, 89 - it / side))
                if (edge < 0) 0 else if (edge == 0) 0xFF000000.toInt() else row(it / side)
            }
            return goneOn(pixels, side, 10, 10, 90, 90).let { gone -> listOf(30, 50, 70).map { gone[it * side + 5] } }
        }
        assertEquals("the sea and the sky", listOf(red, red, blue), past { if (it < 60) red else blue })
        assertEquals("a band between two", listOf(red, sand, blue), past { if (it < 45) red else if (it < 55) sand else blue })
        val nothing = listOf(0, 0, 0)
        assertEquals("a bar of a letter: the same before it and after", nothing, past { if (it in 45..54) sand else red })
        assertEquals("two bars", nothing, past { if (it in 35..40 || it in 60..65) sand else red })
        assertEquals("more bands than a tile is made of", nothing, past { listOf(red, sand, blue, red)[(it - 10) / 20] })
        assertEquals("something soft, that ends little by little", nothing, past { 0xFF000000.toInt() or (((it - 40) * 10).coerceIn(0, 200) shl 8) })
    }

    @Test
    fun `the notch of a ticket is of the colour beside it, and nothing else of it changes`() {
        val side = 160
        val blue = 0xFF1E88E5.toInt()
        val pink = 0xFFE91E63.toInt()
        val shadow = 0xFF104070.toInt()
        /** A tile from 10 to 150, pink on the right, and at its left side a notch so wide, with a line around it. */
        fun ticket(notch: Float, thin: Int = 0): IntArray = IntArray(side * side) {
            val x = it % side
            val y = it / side
            val far = hypot(x - 10f, y - 60f)
            if (x !in 10..149 || y !in 10..149) 0 else if (far < notch) thin else if (far < notch + 1) shadow else if (x > 110) pink else blue
        }
        val ticket = ticket(8f)
        val whole = closed(ticket, side)
        for (at in whole.indices) {
            val far = hypot(at % side - 10f, at / side - 60f)
            if (at % side >= 10 && far < 8) assertEquals("in the notch, at ${at % side}, ${at / side}", blue, whole[at])
            if (at % side < 10 || far >= 12) assertEquals("at ${at % side}, ${at / side}", ticket[at], whole[at])
        }
        val cut = ticket(0f).also { for (at in it.indices) if (at % side in 40..42 && at / side in 40..79) it[at] = 0 }
        assertTrue("a long cut is a part of the drawing", cut.contentEquals(closed(cut, side)))
        val thinner = ticket(8f, 0xC8104070.toInt())
        assertTrue("and so is what is only thinner", thinner.contentEquals(closed(thinner, side)))
        for (small in 1..24) IntArray(small * small) { if (it % 3 == 0) 0 else blue }.let { assertEquals(it.size, closed(it, small).size) }
    }

    @Test
    fun `a tile of a point or two goes on as well as it can, whatever its size`() {
        val colour = 0xFF204060.toInt()
        for (side in 1..24) for (size in 0..side) {
            val from = (side - size) / 2
            fun there(at: Int) = at % side in from until from + size && at / side in from until from + size
            val gone = goneOn(IntArray(side * side) { if (there(it)) colour else 0 }, side, from, from, from + size, from + size)
            // One of three points has one within its line, and that one goes on.
            for (at in gone.indices) assertEquals("$size of $side, at $at", if (size > 2 || there(at)) colour else 0, gone[at])
        }
    }
}
