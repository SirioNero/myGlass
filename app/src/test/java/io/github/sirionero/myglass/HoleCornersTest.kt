package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Rect
import io.github.sirionero.myglass.glass.panePoints
import io.github.sirionero.myglass.home.holeCorners
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/** The slab over the Home at the corners of the hole of a widget on a pane: what the pane doesn't cover there, and nothing more. */
class HoleCornersTest {
    /** Widgets of two cells by two as on a phone, one so thin that its pane is a capsule, and one with corners that are as good as square. */
    private val holes = listOf(
        Rect(66f, 483f, 522f, 1050f) to 30f * 2.625f,
        Rect(10f, 20f, 210f, 120f) to 80f,
        Rect(0f, 0f, 300f, 240f) to 1f,
        Rect(0.5f, 7.25f, 180.5f, 400.25f) to 24f,
    )
    private val curves = listOf(2f, 2.6f, 4f)

    private fun pane(hole: Rect, radius: Float, corner: Float): FloatArray =
        panePoints(hole.width, hole.height, radius, corner).also { for (i in it.indices) it[i] += if (i % 2 == 0) hole.left else hole.top }

    @Test
    fun eachIsInItsCorner() {
        for ((hole, radius) in holes) for (corner in curves) {
            val r = min(radius, min(hole.width, hole.height) / 2)
            val ends = listOf(hole.bottomRight, hole.bottomLeft, hole.topLeft, hole.topRight)
            for ((at, piece) in holeCorners(hole, radius, corner).withIndex()) {
                assertEquals("$hole $radius $corner: from its corner", ends[at].x, piece[0], 0f)
                assertEquals(ends[at].y, piece[1], 0f)
                // The ends of the curve can be out by a few hundredths of a pixel: a cosine of a right angle isn't 0 in a float.
                for (i in piece.indices step 2) {
                    assertTrue("$hole $radius $corner: ${piece[i]}, ${piece[i + 1]} is out of corner $at", abs(piece[i] - ends[at].x) <= r + 0.05f && abs(piece[i + 1] - ends[at].y) <= r + 0.05f)
                    assertTrue(piece[i] in hole.left - 0.05f..hole.right + 0.05f && piece[i + 1] in hole.top - 0.05f..hole.bottom + 0.05f)
                }
            }
        }
    }

    @Test
    fun withThePaneTheyCoverTheHoleOnce() {
        for ((hole, radius) in holes) for (corner in curves) {
            val pane = pane(hole, radius, corner)
            val pieces = holeCorners(hole, radius, corner)
            var x = hole.left + 0.37f
            while (x < hole.right) {
                var y = hole.top + 0.61f
                while (y < hole.bottom) {
                    // On the curve itself either can have it.
                    if (near(pane, x, y) > 0.01f) {
                        val times = (if (inside(pane, x, y)) 1 else 0) + pieces.count { inside(it, x, y) }
                        assertEquals("$hole $radius $corner at $x, $y", 1, times)
                    }
                    y += 1.9f
                }
                x += 1.7f
            }
        }
    }

    @Test
    fun theyAreSmall() {
        for ((hole, radius) in holes) for (corner in curves) {
            val r = min(radius, min(hole.width, hole.height) / 2)
            for (piece in holeCorners(hole, radius, corner)) {
                val area = area(piece)
                // Less than a circle leaves, with what the straight lines between the points of the curve add; more than a curve of 4 leaves.
                assertTrue("$hole $radius $corner: $area of ${r * r}", area <= r * r * (1 - PI.toFloat() / 4 + 0.01f))
                assertTrue("$hole $radius $corner: $area of ${r * r}", area >= r * r * 0.06f)
            }
        }
    }

    /** Whether a point is in a polygon of these points, x, y, x, y...: a line from it to the right crosses its edges an odd number of times. */
    private fun inside(points: FloatArray, x: Float, y: Float): Boolean {
        var odd = false
        val n = points.size / 2
        var j = n - 1
        for (i in 0 until n) {
            val xi = points[i * 2]
            val yi = points[i * 2 + 1]
            val xj = points[j * 2]
            val yj = points[j * 2 + 1]
            if ((yi > y) != (yj > y) && x < xi + (y - yi) * (xj - xi) / (yj - yi)) odd = !odd
            j = i
        }
        return odd
    }

    /** How far a point is from the outline of a polygon. */
    private fun near(points: FloatArray, x: Float, y: Float): Float {
        val n = points.size / 2
        var least = Float.MAX_VALUE
        for (i in 0 until n) {
            val ax = points[i * 2]
            val ay = points[i * 2 + 1]
            val bx = points[(i + 1) % n * 2]
            val by = points[(i + 1) % n * 2 + 1]
            val long = (bx - ax) * (bx - ax) + (by - ay) * (by - ay)
            val t = if (long == 0f) 0f else (((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / long).coerceIn(0f, 1f)
            least = minOf(least, hypot(x - ax - t * (bx - ax), y - ay - t * (by - ay)))
        }
        return least
    }

    private fun area(points: FloatArray): Float {
        val n = points.size / 2
        var twice = 0f
        for (i in 0 until n) twice += points[i * 2] * points[(i + 1) % n * 2 + 1] - points[(i + 1) % n * 2] * points[i * 2 + 1]
        return abs(twice) / 2
    }
}
