package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.Dot
import io.github.sirionero.myglass.apps.DotKey
import io.github.sirionero.myglass.apps.DotShape
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.dotFrom
import io.github.sirionero.myglass.apps.dotOf
import io.github.sirionero.myglass.apps.dotOn
import io.github.sirionero.myglass.apps.folderDotFrom
import io.github.sirionero.myglass.apps.pinKey
import io.github.sirionero.myglass.apps.writtenWide
import io.github.sirionero.myglass.home.Minis
import io.github.sirionero.myglass.home.minisSpots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.max

/** Where the dot of the notifications is on an icon, how large, and what it says: for every shape of the icons. */
class DotTest {
    /** Where the diagonal from the top right corner of a square of side 1 to its middle crosses an [outline], as far from the corner across as down. */
    private fun crossing(outline: FloatArray): Float {
        var best = Float.NaN
        for (i in outline.indices step 2) {
            val ax = outline[i]
            val ay = outline[i + 1]
            val bx = outline[(i + 2) % outline.size]
            val by = outline[(i + 3) % outline.size]
            // The diagonal is x = 1 - t, y = t: where the side from a to b has x + y = 1.
            val sa = ax + ay - 1f
            val sb = bx + by - 1f
            if (sa == sb || sa * sb > 0f) continue
            val part = sa / (sa - sb)
            val y = ay + (by - ay) * part
            if (y < 0.5f && (best.isNaN() || y < best)) best = y
        }
        return best
    }

    /** The corners of the hexagon, before they are softened: so it was measured where the dots were drawn. */
    private val SIX = floatArrayOf(0.5f, 0f, 0.96f, 0.25f, 0.96f, 0.75f, 0.5f, 1f, 0.04f, 0.75f, 0.04f, 0.25f)

    @Test
    fun `its middle is on the diagonal, as far inside the outline of each shape as on the others`() {
        for (shape in IconShape.entries) {
            for (glass in listOf(false, true)) {
                val cut = if (glass) shape.onGlass else shape
                // The hexagon as it was drawn: there the diagonal was measured on its six corners, before they are softened.
                val outline = if (cut == IconShape.Hexagon) SIX else cut.points(1f)
                assertEquals("$shape${if (glass) " of glass" else ""}: ${shape.dotFrom(glass)}", Dot.INSIDE, shape.dotFrom(glass) - crossing(outline), 0.002f)
            }
        }
        val softened = IconShape.Hexagon.dotFrom() - crossing(IconShape.Hexagon.points(1f))
        assertEquals("on the hexagon as it is, further in by little", 0.011f, softened - Dot.INSIDE, 0.002f)
        assertEquals("an icon of glass of a shape that the glass can't have is round", IconShape.Circle.dotFrom(), IconShape.Hexagon.dotFrom(glass = true))
        assertEquals(IconShape.Circle.dotFrom(), IconShape.Drop.dotFrom(glass = true))
    }

    /** How far the bite of a dot as wide as [dot] is from the small icon at [place] of a closed folder: less than nothing where it takes a piece of it. */
    private fun apart(shape: IconShape, place: Int, dot: Float = Dot.DOT): Float {
        val round = (shape.onGlass.radius ?: 0.5f) > 0.4f
        val minis = Minis.on(round)
        val from = shape.folderDotFrom()
        val bite = dot / 2 + Dot.GAP
        val middle = minis.middle(place)
        val side = minis.side
        // The small icons are in the shape of the icons, those of glass in that of the pane.
        return listOf(shape, shape.onGlass).minOf { cut ->
            val outline = cut.points(side)
            (outline.indices step 2).minOf { i ->
                hypot(middle.x - side / 2 + outline[i] - (1f - from), middle.y - side / 2 + outline[i + 1] - from)
            } - bite
        }
    }

    @Test
    fun `on a closed folder the bite leaves the small icons whole`() {
        for (shape in IconShape.entries) {
            for (place in 0 until 9) {
                // A fifth of a pixel at most, on an icon of 64 dp of this screen: by the third one of a squircle it comes that near.
                assertTrue("$shape, small icon ${place + 1}: ${apart(shape, place)}", apart(shape, place) > -0.002f)
            }
        }
        // As the director of the drawings saw: wider, it took a piece of the third one.
        assertTrue(apart(IconShape.Squircle, 2, dot = 0.19f) < -0.005f)
    }

    @Test
    fun `on a closed folder a number would take a piece of the small icons, and so there it is a dot`() {
        for (shape in IconShape.entries) {
            // Even of one figure, a circle, more than a dp of the third one on an icon of 64: with more it is longer, to the left.
            assertTrue("$shape: ${apart(shape, 2, dot = Dot.NUMBER)}", apart(shape, 2, dot = Dot.NUMBER) < -1f / 64)
        }
    }

    @Test
    fun `a round folder has it on its outline`() {
        for (shape in listOf(IconShape.Circle, IconShape.Hexagon)) {
            assertEquals("$shape", crossing(IconShape.Circle.points(1f)), shape.folderDotFrom(), 0.001f)
        }
        // Where the third small icon has its corner by the dot, and wouldn't be whole.
        assertTrue("with drops a little further out", IconShape.Drop.folderDotFrom() < IconShape.Circle.folderDotFrom())
        assertTrue(apart(IconShape.Drop, 2) < apart(IconShape.Circle, 2))
        assertEquals("the others as their icons of glass", IconShape.Squircle.dotFrom(glass = true), IconShape.Squircle.folderDotFrom())
        assertEquals(IconShape.Square.dotFrom(glass = true), IconShape.Square.folderDotFrom())
    }

    @Test
    fun `it is 11 dp on an icon of 64, with a gap of 1,7 around it`() {
        val dot = dotOn(64f, IconShape.Squircle.dotFrom())
        assertEquals(10.88f, dot.high, 0.01f)
        assertEquals(dot.high, dot.wide)
        assertEquals(1.664f, dot.gap, 0.01f)
        assertEquals(64f * (1 - 0.095f), dot.x, 0.001f)
        assertEquals(64f * 0.095f, dot.y, 0.001f)
        assertEquals(11f, Dot.LETTERS * 64f, 0.001f)
    }

    @Test
    fun `a number is 17 dp high, a circle with one figure, and longer only to the left`() {
        val one = dotOn(64f, 0.095f, writtenWide("3") { 7f })
        assertEquals(16.96f, one.high, 0.01f)
        assertEquals("a circle", one.high, one.wide)
        val two = dotOn(64f, 0.095f, writtenWide("12") { 14f })
        assertEquals(14f + 64f * Dot.PAD, two.wide, 0.001f)
        val more = dotOn(64f, 0.095f, writtenWide("99+") { 21f })
        for (dot in listOf(two, more)) {
            assertEquals("its right end stays", one.right, dot.right, 0.001f)
            assertEquals(one.top, dot.top, 0.001f)
            assertEquals("its last half circle has the middle of the dot", dot.x, dot.right - dot.high / 2, 0.001f)
        }
        assertTrue(more.left < two.left)
        assertEquals("the same gap as a dot", dotOn(64f, 0.095f).gap, more.gap, 0.001f)
    }

    @Test
    fun `it says up to 99, and then that there are more`() {
        assertEquals("1", Dot.said(1))
        assertEquals("99", Dot.said(99))
        assertEquals("99+", Dot.said(100))
        assertEquals("99+", Dot.said(999))
    }

    @Test
    fun `on a small icon it is a dot never smaller than 6 dp, with its gap as large`() {
        val small = dotOn(24f, 0.095f, least = Dot.LEAST)
        assertEquals(Dot.LEAST, small.high)
        assertEquals(small.high, small.wide)
        assertEquals(Dot.LEAST * Dot.GAP / Dot.DOT, small.gap, 0.001f)
        assertEquals("where it is larger, as large as it is", 64f * Dot.DOT, dotOn(64f, 0.095f, least = Dot.LEAST).high, 0.001f)
    }

    @Test
    fun `it comes from nothing around the middle of its last half circle, bite and all`() {
        val dot = dotOn(64f, 0.095f, writtenWide("12") { 14f })
        val half = dot.grown(0.5f)
        assertEquals(dot.x, half.x)
        assertEquals(dot.y, half.y)
        assertEquals(dot.high / 2, half.high, 0.001f)
        assertEquals(dot.wide / 2, half.wide, 0.001f)
        assertEquals(dot.gap / 2, half.gap, 0.001f)
        val none: DotShape = dot.grown(0f)
        assertEquals(0f, max(none.wide, none.high + none.gap))
    }

    @Test
    fun `the dot of a folder counts all its apps, and no more than a dot does`() {
        assertEquals(0, Dot.together(emptyList()))
        assertEquals(15, Dot.together(listOf(3, 12, 0)))
        assertEquals(999, Dot.together(listOf(999, 999)))
    }

    @Test
    fun `a large folder has a dot on each small icon alone, and one for all those of its last place`() {
        val keys = (1..12).map { DotKey("org.example.app$it#0") }
        val nine = Minis.large(1f, 9)
        val alone = minisSpots(keys.take(9), nine)
        assertEquals(9, alone.size)
        alone.forEachIndexed { at, spot ->
            assertEquals(listOf(keys[at]), spot.keys)
            assertEquals(nine.side, spot.side, 0f)
            assertEquals("on its small icon", nine.middle(at).x - nine.side / 2, spot.x, 1e-6f)
            assertEquals(nine.middle(at).y - nine.side / 2, spot.y, 1e-6f)
        }
        // With more the last place is for all the others, also those that are not seen there.
        val more = Minis.large(1f, 12)
        val spots = minisSpots(keys, more)
        assertEquals(9, spots.size)
        assertEquals(keys.drop(8), spots.last().keys)
        assertEquals(more.middle(8).x - more.side / 2, spots.last().x, 1e-6f)
        // One that has no dot, as a site of a browser, has its place and nothing on it; in the last place it is left out.
        assertEquals(listOf(listOf(keys[0]), emptyList(), listOf(keys[2])), minisSpots(listOf(keys[0], null, keys[2]), Minis.large(1f, 3)).map { it.keys })
        assertEquals(listOf(keys[8], keys[10]), minisSpots(keys.take(9) + listOf(null, keys[10]), Minis.large(1f, 11)).last().keys)
    }

    @Test
    fun `an app has the dot of its package in its profile, whatever screen its icon opens`() {
        assertEquals(DotKey("org.example.chat#0"), dotOf("org.example.chat/.Main#0", emptySet()))
        assertEquals(DotKey("org.example.chat#0"), dotOf("org.example.chat/org.example.chat.Other#0", emptySet()))
        assertEquals("another profile, another dot", DotKey("org.example.chat#11"), dotOf("org.example.chat/.Main#11", emptySet()))
    }

    @Test
    fun `a shortcut counts only what carries its id, and a site of a browser nothing`() {
        assertEquals(DotKey("org.example.chat#0", "olmo"), dotOf(pinKey("org.example.chat", "olmo", 0), emptySet()))
        assertNull(dotOf(pinKey("org.example.browser", "https://example.org", 0), setOf("org.example.browser")))
        assertEquals("a browser itself has one", DotKey("org.example.browser#0"), dotOf("org.example.browser/.Main#0", setOf("org.example.browser")))
        assertNull("nor one whose key is not whole", dotOf("org.example.chat/shortcut:olmo", emptySet()))
    }
}
