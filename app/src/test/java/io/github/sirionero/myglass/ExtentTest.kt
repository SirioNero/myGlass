package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Extent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtentTest {
    /** The pane begins 700 down, under apps that end at 670. There is room for 800 more, and it is never told less than 315. */
    private fun extent(rows: Int, more: Boolean = false, room: Int = 800) = Extent().apply {
        apps = 670
        top = 700
        holds(rows, more, room, least = 315)
    }

    @Test
    fun `the pane is as high as its rows`() {
        val few = extent(rows = 250)
        assertEquals(250, few.high)
        assertEquals(950, few.end)
    }

    @Test
    fun `it goes no farther than there is room for`() {
        assertEquals(800, extent(rows = 900).high)
        // The last of the rows in sight may end over that, when there are others after it.
        assertEquals(800, extent(rows = 640, more = true).high)
    }

    @Test
    fun `while its rows scroll it stays as it is`() {
        assertEquals(setOf(800), (640..900 step 20).map { extent(rows = it, more = true).high }.toSet())
    }

    @Test
    fun `where there is little room some of it is behind the keyboard`() {
        assertEquals(315, extent(rows = 640, more = true, room = 120).high)
        assertEquals(315, extent(rows = 640, more = true, room = -40).high)
        // But for a row alone it is as high as that.
        assertEquals(240, extent(rows = 240, room = 120).high)
    }

    @Test
    fun `rows that go on fade out there, along no more than what is out of sight`() {
        fun strips(gone: Int, rows: Int, more: Boolean = true) = extent(rows, more).run {
            fades(gone, rows, most = 74)
            over to under
        }
        assertEquals("from the first of them", 0 to 74, strips(gone = 0, rows = 1300))
        assertEquals("a little farther on", 20 to 74, strips(gone = 20, rows = 1280))
        assertEquals("in the middle", 74 to 74, strips(gone = 200, rows = 1100))
        assertEquals("near the last", 74 to 15, strips(gone = 485, rows = 815))
        assertEquals("at the last", 74 to 0, strips(gone = 500, rows = 800))
        assertEquals("where they are all in sight", 0 to 0, strips(gone = 0, rows = 250, more = false))
    }

    @Test
    fun `on a pane that is as low as it can be a third of it is still all there`() {
        val low = extent(rows = 640, more = true, room = 120).apply { fades(gone = 200, rows = 640, most = 116) }
        assertEquals(listOf(105, 315, 105), listOf(low.over, low.high, low.under))
    }

    @Test
    fun `with no rows there is no pane, and the apps are the last thing there is`() {
        val none = extent(rows = 0)
        assertEquals(0, none.high)
        assertEquals(670, none.end)
    }

    @Test
    fun `a row that went out of the pane can't be touched`() {
        val long = extent(rows = 640, more = true)
        assertTrue(long.hides(699f))
        assertFalse(long.hides(700f))
        assertFalse(long.hides(1500f))
        assertTrue(long.hides(1501f))
        // One that shows all of its rows has none out of it: what is there is for who scrolls, and for the wallpaper.
        assertFalse(extent(rows = 250).hides(1200f))
    }
}
