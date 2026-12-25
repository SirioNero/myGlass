package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.glass.squirclePoints
import io.github.sirionero.myglass.theme.GlassJson
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.hypot

class IconShapeTest {
    private val side = 180f
    private val middle = side / 2

    private fun IconShape.corners(inset: Float = 0f): List<Pair<Float, Float>> =
        points(side, inset).toList().chunked(2).map { (x, y) -> x to y }

    private fun fromMiddle(point: Pair<Float, Float>) = hypot(point.first - middle, point.second - middle)

    /** How near the outline comes to the middle of the icon: along its sides too, not only at their ends. */
    private fun nearest(outline: List<Pair<Float, Float>>): Float = outline.indices.minOf { i ->
        val (ax, ay) = outline[i]
        val (bx, by) = outline[(i + 1) % outline.size]
        val long = (bx - ax) * (bx - ax) + (by - ay) * (by - ay)
        val along = if (long == 0f) 0f else (((middle - ax) * (bx - ax) + (middle - ay) * (by - ay)) / long).coerceIn(0f, 1f)
        hypot(ax + (bx - ax) * along - middle, ay + (by - ay) * along - middle)
    }

    @Test
    fun `the first shape is the one the icons always had`() {
        assertArrayEquals(squirclePoints(157f, 157f, 157f * IconArt.RADIUS, 2.6f), IconShape.Squircle.points(157f), 0f)
        assertArrayEquals(IconArt.outlinePoints(157f, 157f * IconArt.RIM), IconShape.Squircle.points(157f, 157f * IconArt.RIM), 0f)
        assertEquals(IconShape.Squircle, Settings().iconShape)
    }

    @Test
    fun `every shape stays inside the icon and reaches its top and its bottom`() {
        for (shape in IconShape.entries) {
            val outline = shape.corners()
            for ((x, y) in outline) assertTrue("$shape is at $x, $y", x in -0.01f..side + 0.01f && y in -0.01f..side + 0.01f)
            assertEquals("$shape, top", 0f, outline.minOf { it.second }, 0.01f)
            assertEquals("$shape, bottom", side, outline.maxOf { it.second }, 0.01f)
        }
    }

    @Test
    fun `no shape cuts into the middle of an icon`() {
        // Android asks an icon to keep its drawing in a circle of 33 of its 72 units around the middle: no shape
        // comes nearer than that. The six sides come nearest.
        for (shape in IconShape.entries) {
            val near = nearest(shape.corners()) / side
            assertTrue("$shape comes $near of the side near the middle", near >= 0.455f)
        }
        assertEquals(0.5f, nearest(IconShape.Circle.corners()) / side, 0.005f)
    }

    @Test
    fun `an outline drawn inside the edge is that far inside all round`() {
        val inset = side * IconArt.RIM
        for (shape in IconShape.entries) {
            val outline = shape.corners(inset)
            assertEquals("$shape, top", inset, outline.minOf { it.second }, 0.01f)
            assertEquals("$shape, bottom", side - inset, outline.maxOf { it.second }, 0.01f)
            assertTrue("$shape, left", outline.minOf { it.first } >= inset - 0.01f)
            assertTrue("$shape, right", outline.maxOf { it.first } <= side - inset + 0.01f)
        }
    }

    @Test
    fun `a circle is round`() {
        for (point in IconShape.Circle.corners()) assertEquals(middle, fromMiddle(point), 0.01f)
    }

    @Test
    fun `a square has smaller corners than the first shape`() {
        // Where the outline leaves the top edge: sooner, for a larger corner.
        fun leaves(shape: IconShape) = shape.corners().filter { it.second < 0.01f }.maxOf { it.first }
        assertTrue(leaves(IconShape.Square) > leaves(IconShape.Squircle) + side * 0.05f)
    }

    @Test
    fun `the drop is a circle that keeps its corner at the top right`() {
        val drop = IconShape.Drop.corners()
        val (x, y) = drop.maxBy(::fromMiddle)
        assertTrue("the corner is at $x, $y", x > middle && y < middle && fromMiddle(x to y) > side * 0.6f)
        for (point in drop) if (point.first <= middle || point.second >= middle) assertEquals(middle, fromMiddle(point), 0.01f)
    }

    @Test
    fun `the hexagon is the same from left to right and from top to bottom`() {
        val six = IconShape.Hexagon.corners()
        fun has(x: Float, y: Float) = six.any { abs(it.first - x) < 0.01f && abs(it.second - y) < 0.01f }
        for ((x, y) in six) {
            assertTrue("no point across from $x, $y", has(side - x, y))
            assertTrue("no point under $x, $y", has(x, side - y))
        }
        // Six corners, each softened into a few points.
        assertEquals(0, six.size % 6)
    }

    @Test
    fun `glass is cut to the shapes it can have`() {
        for (shape in IconShape.entries) {
            val glass = shape.onGlass
            val radius = glass.radius
            assertTrue("$shape on glass is $glass", radius != null && radius > 0f && radius <= 0.5f)
            if (shape.radius != null) assertEquals(shape, glass)
        }
        assertEquals(IconShape.Circle, IconShape.Drop.onGlass)
        assertEquals(IconShape.Circle, IconShape.Hexagon.onGlass)
    }

    @Test
    fun `a shape is kept by its name, and one that a newer version made is the first one here`() {
        val kept = GlassJson.encodeToString(Settings.serializer(), Settings(iconShape = IconShape.Hexagon))
        assertTrue(kept, "\"iconShape\": \"hexagon\"" in kept)
        assertEquals(IconShape.Hexagon, readSettings(kept).settings.iconShape)
        val newer = readSettings(kept.replace("hexagon", "star").replaceFirst("{", "{ \"theme\": \"light\","))
        assertEquals(IconShape.Squircle to "light", newer.settings.iconShape to newer.settings.theme)
    }

    /** What the published versions saved, which other tests read, has only three of these words: a Home has one shape. */
    @Test
    fun `each shape has the word that the phones have it saved by`() {
        val words = mapOf("squircle" to IconShape.Squircle, "circle" to IconShape.Circle, "square" to IconShape.Square, "drop" to IconShape.Drop, "hexagon" to IconShape.Hexagon)
        assertEquals("under another word it would be the first shape again", words, IconShape.entries.associateBy { GlassJson.encodeToJsonElement(IconShape.serializer(), it).jsonPrimitive.content })
    }
}
