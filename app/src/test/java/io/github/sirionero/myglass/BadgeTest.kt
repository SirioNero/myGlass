package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.asideOf
import io.github.sirionero.myglass.apps.badge
import io.github.sirionero.myglass.apps.hairAround
import io.github.sirionero.myglass.theme.contrast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.roundToInt

/** The badge on the icon of a shortcut, which says whose it is: where it is, for every shape of the icons. */
class BadgeTest {
    /** Whether a point is inside an outline, given as x, y, x, y, ... */
    private fun FloatArray.holds(x: Float, y: Float): Boolean {
        var inside = false
        var j = size - 2
        for (i in indices step 2) {
            val ax = this[i]
            val ay = this[i + 1]
            val bx = this[j]
            val by = this[j + 1]
            if ((ay > y) != (by > y) && x < (bx - ax) * (y - ay) / (by - ay) + ax) inside = !inside
            j = i
        }
        return inside
    }

    /** How far a point is from the nearest one of an outline. */
    private fun FloatArray.from(x: Float, y: Float): Float = (indices step 2).minOf { i ->
        val j = (i + 2) % size
        val dx = this[j] - this[i]
        val dy = this[j + 1] - this[i + 1]
        val long = dx * dx + dy * dy
        val part = if (long == 0f) 0f else (((x - this[i]) * dx + (y - this[i + 1]) * dy) / long).coerceIn(0f, 1f)
        hypot(x - this[i] - dx * part, y - this[i + 1] - dy * part)
    }

    /** The outline of the badge on an icon of side 1, with the [room] around it or without. */
    private fun outline(shape: IconShape, glass: Boolean, room: Boolean): FloatArray {
        val spot = shape.badge(glass)
        val side = spot.size + if (room) 2 * spot.gap else 0f
        val from = spot.middle - side / 2
        val points = (if (glass) shape.onGlass else shape).points(side)
        return FloatArray(points.size) { points[it] + from }
    }

    @Test
    fun `on glass it stays inside the pane, with the room around it`() {
        for (shape in IconShape.entries) {
            // The drawing on a pane ends where the glass takes the light: so does the badge, which is a drawing beside it.
            // The room around it, where there is nothing to see, has the whole pane.
            val lit = shape.onGlass.points(1f, IconArt.RIM)
            val pane = shape.onGlass.points(1f)
            for ((edge, room) in listOf(lit to false, pane to true)) {
                val badge = outline(shape, glass = true, room)
                for (i in badge.indices step 2) assertTrue("$shape: the badge comes to ${badge[i]}, ${badge[i + 1]}", edge.holds(badge[i], badge[i + 1]))
            }
        }
    }

    @Test
    fun `on a picture it is all inside the icon, by its corner, and nothing is taken away for it`() {
        for (shape in IconShape.entries) {
            val icon = shape.points(1f)
            val badge = outline(shape, glass = false, room = false)
            // The icon of a shortcut has the outline of the others: nothing of the badge is past it.
            for (i in badge.indices step 2) assertTrue("$shape: the badge comes to ${badge[i]}, ${badge[i + 1]}", icon.holds(badge[i], badge[i + 1]))
            // As far from the edge in every shape, where it comes nearest: 2 dp and a little, on an icon of 64.
            val least = (badge.indices step 2).minOf { icon.from(badge[it], badge[it + 1]) }
            assertTrue("$shape: the badge is $least from the edge", least in 0.035f..0.045f)
            assertEquals("$shape", 0f, shape.badge(glass = false).gap)
        }
    }

    @Test
    fun `the line around it is seen on a picture of its own colour`() {
        /** What there is where a colour that lets some through lies on a [ground]. */
        fun Int.on(ground: Int): Int {
            val covers = (this ushr 24) / 255f
            return listOf(16, 8, 0).fold(0xFF) { all, shift -> all shl 8 or ((this shr shift and 0xFF) * covers + (ground shr shift and 0xFF) * (1 - covers)).roundToInt() }
        }
        for (step in 0..255 step 5) for (colour in listOf(step * 0x010101, step shl 16, step shl 8, step * 0x010100 or 0x30, 0x4CAF50, 0xFF9800, 0xFFC107)) {
            val ground = 0xFF000000.toInt() or colour
            val line = hairAround(List(40) { ground }).on(ground)
            assertTrue("on %06x it is %06x".format(colour, line and 0xFFFFFF), contrast(line, ground) > 1.25)
        }
        // What the picture has there in place of its colour, a line or a letter, doesn't change it.
        assertEquals(hairAround(List(40) { 0xFF106B1E.toInt() }), hairAround(List(40) { if (it < 8) -1 else 0xFF106B1E.toInt() }))
    }

    @Test
    fun `the sign of an action is beside it, whole, and as large as those of the other actions`() {
        val side = 168
        /** Where a sign ends, left, top, right and bottom, that fills this much of its icon: as it was, and beside its badge. Null where it stays. */
        fun ends(left: Float, top: Float, right: Float, bottom: Float): List<Float>? {
            val sign = IntArray(side * side) { if (it % side in (left * side).roundToInt() until (right * side).roundToInt() && it / side in (top * side).roundToInt() until (bottom * side).roundToInt()) -1 else 0 }
            return asideOf(sign, side)?.let { listOf(it.x + left * it.part, it.y + top * it.part, it.x + right * it.part, it.y + bottom * it.part) }
        }
        // As the actions of real apps are: most are a third of the icon, some are more than half of it, high or wide, and not in its middle.
        val signs = listOf(listOf(0.33f, 0.33f, 0.67f, 0.67f), listOf(0.23f, 0.23f, 0.77f, 0.77f), listOf(0.23f, 0.34f, 0.77f, 0.66f), listOf(0.34f, 0.23f, 0.76f, 0.77f), listOf(0.29f, 0.21f, 0.79f, 0.71f), listOf(0.40f, 0.40f, 0.60f, 0.58f))
        for ((left, top, right, bottom) in signs) {
            val (l, t, r, b) = ends(left, top, right, bottom)!!
            val was = maxOf(right - left, bottom - top)
            assertEquals("as large as it was, or as there is room for", minOf(was, 0.38f), maxOf(r - l, b - t), 0.006f)
            assertEquals("of the same form", (right - left) / (bottom - top), (r - l) / (b - t), 0.03f)
            for (shape in IconShape.entries) for (glass in listOf(true, false)) {
                val pane = (if (glass) shape.onGlass else shape).points(1f, IconArt.RIM)
                for ((x, y) in listOf(l to t, r to t, l to b, r to b)) assertTrue("$shape, $glass: $x, $y", pane.holds(x, y))
                // The badge has round corners, and so has nearly every sign: a hair less of it is what comes nearest.
                assertTrue("$shape, $glass: the badge is on it, $r, $b", !outline(shape, glass, room = true).holds(r - 0.01f, b - 0.01f))
            }
        }
        assertNull("the mark of a site, as large as its icon nearly", ends(0.15f, 0.2f, 0.85f, 0.8f))
        assertNull("nothing", asideOf(IntArray(side * side), side))
    }

    @Test
    fun `it leaves the picture of the shortcut alone`() {
        for (shape in IconShape.entries) for (glass in listOf(true, false)) {
            val spot = shape.badge(glass)
            // A ninth of the icon at most, and with its room never as far as the middle.
            assertTrue("$shape", spot.size * spot.size < 1f / 9)
            assertTrue("$shape", spot.middle - spot.size / 2 - spot.gap > 0.55f)
        }
    }
}
