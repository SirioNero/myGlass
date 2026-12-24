package io.github.sirionero.myglass

import io.github.sirionero.myglass.ui.pageInSight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

/** The row of the pages in "Pages and grid": where it goes for the page that is chosen to be in sight. */
class PagesRowTest {
    /** As on the emulator and on most phones: 2.625 pixels to a dp. The card is 379 dp wide, a page 84, 12 from the next, 18 from the edges. */
    private fun px(dp: Float) = (dp * 2.625f).roundToInt()
    private val row = px(379f)
    private val wide = px(84f)
    private val gap = px(12f)
    private val edge = px(18f)

    private fun show(page: Int, pages: Int, from: Int = 0, row: Int = this.row) = pageInSight(page, pages, from, row, wide, gap, edge)

    /** Where a page is in what is seen of the row: its left and its right. */
    private fun at(page: Int, scrolled: Int) = (edge + page * (wide + gap) - scrolled).let { it..it + wide }

    @Test
    fun `the pages that are whole in sight leave the row where it is`() {
        // Three pages are whole in a card of 379 dp, and the fourth is cut.
        for (pages in 1..9) for (page in 0 until minOf(pages, 3)) assertEquals("$page of $pages", 0, show(page, pages))
        assertTrue(at(3, 0).last > row)
        // Also from where the row was left, as long as the page is whole there.
        val from = show(4, 9)
        for (page in 2..4) assertEquals("$page", from, show(page, 9, from))
    }

    @Test
    fun `a page that is cut, or out of sight, comes in whole`() {
        for (pages in 1..9) for (page in 0 until pages) for (from in listOf(0, show(pages - 1, pages), show(pages / 2, pages))) {
            val to = show(page, pages, from)
            val seen = at(page, to)
            val what = "$page of $pages from $from: $to"
            assertTrue(what, seen.first >= 0 && seen.last <= row)
            // With the room that the row has at its ends between the page and the side it came from, where the row fades.
            if (to > from) assertEquals(what, row - edge, seen.last)
            if (to < from) assertEquals(what, edge, seen.first)
        }
    }

    @Test
    fun `the row never goes beyond its ends`() {
        for (pages in 1..9) {
            val end = maxOf(0, 2 * edge + pages * wide + (pages - 1) * gap - row)
            for (page in 0 until pages) for (from in listOf(0, end / 2, end, end + 500)) {
                assertTrue("$page of $pages from $from", show(page, pages, from) in 0..end)
            }
            // The last page ends the row, and the first begins it.
            assertEquals(end, show(pages - 1, pages, 0))
            assertEquals(0, show(0, pages, end))
        }
        // A page that is no more, as the one that was chosen when the last was taken away: the last one there is.
        assertEquals(show(4, 5), show(7, 5))
        // A row with no width yet, as one that is measured for the first time, and one with no pages.
        assertEquals(0, show(0, 0))
        assertTrue(show(2, 5, row = 0) >= 0)
    }
}
