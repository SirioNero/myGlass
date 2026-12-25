package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.badge
import org.junit.Assert.assertTrue
import org.junit.Test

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
            val pane = shape.onGlass.points(1f, IconArt.RIM)
            val badge = outline(shape, glass = true, room = true)
            for (i in badge.indices step 2) assertTrue("$shape: the badge comes to ${badge[i]}, ${badge[i + 1]}", pane.holds(badge[i], badge[i + 1]))
        }
    }

    @Test
    fun `on a picture it is over the corner of the icon, and all of it is drawn`() {
        for (shape in IconShape.entries) {
            val spot = shape.badge(glass = false)
            val badge = outline(shape, glass = false, room = false)
            // Nothing of it past the edge of the picture, where it would be cut.
            assertTrue("$shape", badge.all { it in 0f..1f })
            // It holds on to the icon with its middle, and goes past its outline: a thing put on it, not drawn in it.
            val icon = shape.points(1f)
            assertTrue("$shape", icon.holds(spot.middle, spot.middle))
            assertTrue("$shape", (badge.indices step 2).any { !icon.holds(badge[it], badge[it + 1]) })
        }
    }

    @Test
    fun `it leaves the picture of the shortcut alone`() {
        for (shape in IconShape.entries) for (glass in listOf(true, false)) {
            val spot = shape.badge(glass)
            // A seventh of the icon at most, and with its room never as far as the middle.
            assertTrue("$shape", spot.size * spot.size < 1f / 7)
            assertTrue("$shape", spot.middle - spot.size / 2 - spot.gap > 0.55f)
        }
    }
}
