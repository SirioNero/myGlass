package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.home.Beside
import io.github.sirionero.myglass.home.CELL_ROOM
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.Grid
import io.github.sirionero.myglass.home.ICON_SIZES
import io.github.sirionero.myglass.home.Lettering
import io.github.sirionero.myglass.home.MENU_APART
import io.github.sirionero.myglass.home.NAME_GAP
import io.github.sirionero.myglass.home.NAME_HIGH
import io.github.sirionero.myglass.home.PAGE_SIDE
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.beside
import io.github.sirionero.myglass.home.cells
import io.github.sirionero.myglass.home.docked
import io.github.sirionero.myglass.home.fit
import io.github.sirionero.myglass.home.largest
import io.github.sirionero.myglass.home.seen
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The menu of what is held lies beside what is seen of it, and not across the icons of the next row or the dock. */
class BesideTest {
    /** A phone, in dp, with the bars of Android as high as in the pictures. */
    private val width = 411.4f
    private val high = 914.3f
    private val status = 51.8f
    private val navigation = 24f

    /** The Home of a [shape] there, with icons of this [size] or as large as it can have them, and names so many [times] as large. */
    private fun home(shape: Shape = Shape(), size: Float = 1f, times: Float = 1f): Grid {
        val name = 12f * times * NAME_HIGH
        val most = largest(width, high, status, navigation, shape, name).size
        val fit = fit(width, high, status, navigation, shape, minOf(size, most), name)
        return Grid(PAGE_SIDE, fit.top, fit.cellW, fit.cellH, fit.dockTop, fit.dockH, fit.icon, CELL_ROOM, shape.cols, fit.dockW, NAME_GAP + name)
    }

    /** Where a menu with so many [rows] is, of what is seen [there] on a page, or elsewhere without a [floor]. */
    private fun menu(there: Rect, rows: Int, floor: Float?): Pair<Beside, Rect> {
        val tall = rows * 48f + 12f
        val at = beside(there, tall, MENU_APART, 40f, high - 40f, floor)
        return at to Rect(Offset(14f, at.top), Size(256f, tall))
    }

    private fun app(row: Int, col: Int = 0) = Tile("a$row$col", app = "a$row$col/.A#0", col = col, row = row)

    @Test
    fun `what is seen of a tile ends with its name, and of a widget with its pane`() {
        val grid = Grid(left = 50f, top = 120f, cellW = 245f, cellH = 270f, dockTop = 1960f, dockH = 240f, icon = 166f, room = 18f, cols = 4, dockW = 245f, under = 55f)
        fun seen(tile: Tile, named: Boolean = true) = grid.seen(tile, grid.cells(tile), named)
        val icon = Rect(Offset(89.5f, 408f), Size(166f, 166f))
        assertEquals("over its name", icon.copy(bottom = icon.bottom + 55f), seen(app(1)))
        assertEquals("alone in the middle of its cell", Rect(Offset(89.5f, 442f), Size(166f, 166f)), seen(app(1), named = false))
        val folder = Tile("f", folder = Folder(listOf("x/x#0", "y/y#0")), row = 1)
        assertEquals("as an icon", seen(app(1)), seen(folder))
        // A large one has its name on the line of those beside it, and goes down to there.
        val large = folder.copy(w = 2, h = 2)
        assertEquals(Rect(68f, 408f, 522f, seen(app(2)).bottom), seen(large))
        assertEquals("without a name it is as a widget", grid.cells(large).deflate(18f), seen(large, named = false))
        for (tile in listOf(Tile("w", widget = WidgetSpec(w = 2, h = 2), row = 1, w = 2, h = 2), Tile("g", guest = Guest(7, "x/.W"), row = 1, w = 2, h = 2))) {
            for (named in listOf(true, false)) assertEquals("a widget has no name", grid.cells(tile).deflate(18f), seen(tile, named))
        }
    }

    @Test
    fun `under an icon it begins after the name and before the icons of the next row, however close they are`() {
        var least = Float.MAX_VALUE
        for (cols in Shape.COLS) for (rows in Shape.ROWS) for (size in listOf(ICON_SIZES.start, 1f, ICON_SIZES.endInclusive)) for (letters in Lettering.entries) for (named in listOf(true, false)) {
            val shape = Shape(cols, rows, 4)
            val which = "$shape at $size, $letters, names $named"
            val grid = home(shape, size, letters.times)
            for (row in 0 until rows - 1) {
                val there = grid.seen(app(row), grid.cells(app(row)), named)
                val next = grid.seen(app(row + 1), grid.cells(app(row + 1)), named)
                val (at, menu) = menu(there, rows = 1, grid.dockTop)
                if (!at.below) continue
                assertEquals(which, there.bottom + MENU_APART, menu.top, 0.01f)
                assertTrue("$which: it begins at ${menu.top}, and the icons after it at ${next.top}", menu.top < next.top)
                least = minOf(least, next.top - menu.top)
            }
        }
        // There is a Home where the rows are as close as that, or this has tried nothing.
        assertTrue("$least", least < 2f)
    }

    @Test
    fun `of what is on a page it doesn't lie across the dock, and goes over what was held when there is no room`() {
        val grid = home()
        val sides = (0 until 6).map { row ->
            val there = grid.seen(app(row), grid.cells(app(row)), true)
            val (at, menu) = menu(there, rows = 4, grid.dockTop)
            assertTrue("row $row: $menu", menu.bottom <= grid.dockTop - MENU_APART + 0.01f)
            assertFalse("row $row: $menu is over $there", menu.top < there.bottom && menu.bottom > there.top)
            assertEquals("row $row", if (at.below) there.bottom + MENU_APART else there.top - MENU_APART, if (at.below) menu.top else menu.bottom, 0.01f)
            at.below
        }
        assertEquals(listOf(true, true, true, true, false, false), sides)
        // Where it was, the screen was its only end: that of the last row but one came down to the middle of the dock.
        val fifth = grid.seen(app(4), grid.cells(app(4)), true)
        assertTrue(menu(fifth, rows = 4, floor = null).second.bottom > grid.dockTop)
    }

    @Test
    fun `of what is in the dock it is over all of the dock`() {
        val grid = home()
        for (rows in 1..9) {
            val place = grid.docked(1, 4)
            for (floor in listOf(null, grid.dockTop)) {
                val (at, menu) = menu(place, rows, floor)
                assertFalse(at.below)
                assertEquals(grid.dockTop - MENU_APART, menu.bottom, 0.01f)
            }
        }
    }

    @Test
    fun `one that is too long for both sides is rather over the dock than over what was held`() {
        val grid = home()
        val third = grid.seen(app(2), grid.cells(app(2)), true)
        val (at, menu) = menu(third, rows = 9, grid.dockTop)
        assertTrue(at.below)
        assertEquals(third.bottom + MENU_APART, menu.top, 0.01f)
        assertTrue(menu.bottom > grid.dockTop && menu.bottom <= high - 40f)
        // Nowhere beside a widget as large as the page.
        val whole = Tile("w", widget = WidgetSpec(w = 4, h = 6), w = 4, h = 6)
        assertEquals(Beside(40f, below = false), menu(grid.seen(whole, grid.cells(whole), true), rows = 7, grid.dockTop).first)
    }
}
