package io.github.sirionero.myglass

import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.home.LARGEST_ICON
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.fitOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The apps of the private space under the collections are where the icons of those are, from side to side. */
class ShelvesTest {
    /** How the list lies there, in dp: as wide as the field, 12 from the sides of the screen, and the collections 20 apart. */
    private val field = 12f
    private val apart = 20f

    @Test
    fun `the apps of the private space under the collections are in the middle of the columns of their icons`() {
        for (wide in listOf(320f, 360f, 411.4f, 914.3f, 1280f)) for (cols in Shape.COLS) for (drawn in listOf(36f, 48f, 60f, 66f, 80f)) {
            val which = "$cols columns on $wide, icons of $drawn"
            // Two of them in a row, or a column of the Home for each two.
            val across = maxOf(2, cols / 2)
            val content = wide - 2 * field
            val side = (content - apart * (across - 1)) / across
            val fit = fitOf(side.dp, drawn.dp)
            val pitch = fit.pitch.value
            for (shelf in 0 until across) {
                val left = shelf * (side + apart)
                // Where a collection has its two columns of icons: at the start of its places, and as large as they are.
                for (column in 0..1) {
                    val middle = left + fit.x(column).value + fit.icon.value / 2
                    assertEquals("$which: collection $shelf, column $column", middle, fit.middle(2 * shelf + column).value, 0.01f)
                }
                // As far from both sides of it.
                assertEquals(which, fit.middle(2 * shelf).value - left, left + side - fit.middle(2 * shelf + 1).value, 0.01f)
            }
            // Each of the apps is as wide as from one icon to the next in a collection: none over another, and all on the glass.
            for (at in 0 until 2 * across - 1) assertTrue(which, fit.middle(at + 1).value - fit.middle(at).value >= pitch - 0.01f)
            assertTrue(which, fit.middle(0).value - pitch / 2 >= -0.01f && fit.middle(2 * across - 1).value + pitch / 2 <= content + 0.01f)
        }
    }

    @Test
    fun `their icons are in their places, as large as those of the collections where those are smaller than in the list`() {
        for (wide in listOf(320f, 360f, 411.4f, 914.3f, 1280f)) for (cols in Shape.COLS) for (drawn in listOf(36f, 48f, 60f, 66f, 80f, LARGEST_ICON)) {
            val which = "$cols columns on $wide, icons of $drawn"
            val across = maxOf(2, cols / 2)
            val fit = fitOf(((wide - 2 * field - apart * (across - 1)) / across).dp, drawn.dp)
            // With room on both sides: one wider than its place would be cut to it, and drawn narrower than it is high.
            assertTrue("$which: an icon of ${fit.spaced} in a place of ${fit.pitch}", fit.spaced < fit.pitch)
            // Never larger than in the list, whose picture it is.
            assertEquals(which, minOf(fit.icon.value, drawn), fit.spaced.value, 0.001f)
        }
        // Three columns of the Home on a narrow phone, and the icons as large as they can be: in a place of 72 dp, or of 63, the
        // icon of the list was 86 dp high, and as narrow as the place.
        for ((wide, place) in listOf(360f to 71.8f, 320f to 62.7f)) {
            val fit = fitOf(((wide - 2 * field - apart) / 2).dp, LARGEST_ICON.dp)
            assertEquals("on $wide", place, fit.pitch.value, 0.05f)
            assertTrue("on $wide", LARGEST_ICON > fit.pitch.value)
            assertEquals("on $wide, as the icons of the collections", fit.icon.value, fit.spaced.value, 0f)
        }
    }

    @Test
    fun `the second and the third column were 14 dp out of line, and are not`() {
        val content = 411.4f - 2 * field
        val side = (content - apart) / 2
        val fit = fitOf(side.dp, 60.dp)
        // Four columns as wide as each other, 6 dp in from the glass on each side, as the list has them.
        val before = (0 until 4).map { 6f + (content - 12f) / 4 * (it + 0.5f) }
        val icons = listOf(0f, 0f, side + apart, side + apart).mapIndexed { at, left -> left + fit.x(at % 2).value + fit.icon.value / 2 }
        assertEquals(listOf(2, 14, 14, 2), before.zip(icons) { one, other -> Math.round(kotlin.math.abs(one - other)) })
        for (at in 0 until 4) assertEquals("column $at", icons[at], fit.middle(at).value, 0.01f)
    }
}
