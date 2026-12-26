package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.home.ABREAST
import io.github.sirionero.myglass.home.Beside
import io.github.sirionero.myglass.home.CELL_ROOM
import io.github.sirionero.myglass.home.Columns
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.Grid
import io.github.sirionero.myglass.home.ICON_SIZES
import io.github.sirionero.myglass.home.Lettering
import io.github.sirionero.myglass.home.MENU_APART
import io.github.sirionero.myglass.home.MENU_WIDE
import io.github.sirionero.myglass.home.NAME_GAP
import io.github.sirionero.myglass.home.NAME_HIGH
import io.github.sirionero.myglass.home.PAGE_SIDE
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.beside
import io.github.sirionero.myglass.home.cells
import io.github.sirionero.myglass.home.docked
import io.github.sirionero.myglass.home.drawn
import io.github.sirionero.myglass.home.fit
import io.github.sirionero.myglass.home.largest
import io.github.sirionero.myglass.home.seen
import io.github.sirionero.myglass.home.span
import io.github.sirionero.myglass.home.under
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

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

    @Test
    fun `one that would end right at the dock ends a little before it`() {
        val grid = home()
        // A large folder that goes down to the fourth row, and the six rows of its menu: that ended half a dp into the dock.
        val large = Tile("f", folder = Folder(listOf("x/x#0", "y/y#0")), row = 2, w = 2, h = 2)
        val there = grid.seen(large, grid.cells(large), true)
        val menu = menu(there, rows = 6, grid.dockTop).second
        assertEquals(0.57f, there.bottom + MENU_APART + menu.height - grid.dockTop, 0.01f)
        assertEquals(grid.dockTop - 4f, menu.bottom, 0.01f)
        assertTrue("$menu is over $there", menu.top > there.bottom + 1f)
        // Wherever one would end, a quarter of a dp at a time: from well before the dock to well across it.
        for (step in -80..80) for (below in listOf(null, true)) {
            val held = Rect(20f, 60f, 200f, grid.dockTop + step / 4f - 300f - MENU_APART)
            val at = beside(held, 300f, MENU_APART, 40f, high - 40f, grid.dockTop, below)
            val which = "to end ${step / 4f} from the dock, $below: $at"
            assertTrue(which, at.below)
            if (step in -16..4) {
                assertEquals(which, grid.dockTop - 4f, at.top + 300f, 0.01f)
                assertTrue("$which is over what it is of", at.top > held.bottom + 0.99f)
            } else {
                assertEquals(which, held.bottom + MENU_APART, at.top, 0.01f)
            }
        }
    }

    @Test
    fun `a menu that gets more rows stays on the side where it is`() {
        val grid = home()
        for (row in 0 until 6) for (rows in 1..6) for (more in 1..5) {
            val which = "row $row, $rows rows and then $more more"
            val there = grid.seen(app(row), grid.cells(app(row)), true)
            val (first) = menu(there, rows, grid.dockTop)
            val tall = (rows + more) * 48f + 12f
            val then = beside(there, tall, MENU_APART, 40f, high - 40f, grid.dockTop, first.below)
            assertEquals(which, first.below, then.below)
            assertTrue("$which: on the screen", then.top >= 40f && then.top + tall <= high - 40f + 0.01f)
            // Where it has room on that side it is beside what it is of, as one that had all its rows at once: also off the dock.
            val end = there.bottom + MENU_APART + tall
            val off = if (end in grid.dockTop - 4f..grid.dockTop + 1f) end - (grid.dockTop - 4f) else 0f
            if (then.below && end <= high - 40f) assertEquals(which, there.bottom + MENU_APART - off, then.top, 0.01f)
            if (!then.below && there.top - MENU_APART - tall >= 40f) assertEquals(which, there.top - MENU_APART - tall, then.top, 0.01f)
        }
        // It would have gone to the other side: the fourth row has room for four rows under it, and for eight only over it.
        val fourth = grid.seen(app(3), grid.cells(app(3)), true)
        assertTrue(menu(fourth, 4, grid.dockTop).first.below)
        assertFalse(menu(fourth, 8, grid.dockTop).first.below)
    }

    /** The columns of a page with so many of them, on a screen this [wide]. */
    private fun page(cols: Int, wide: Float = width) = Columns(PAGE_SIDE, (wide - 2 * PAGE_SIDE) / cols, cols)

    private val ClosedFloatingPointRange<Float>.wide: Float get() = endInclusive - start

    @Test
    fun `its sides are on the lines between the columns, with what it is of as near to its middle as can be`() {
        for (wide in listOf(360f, width)) for (cols in Shape.COLS) for (letters in listOf(0.85f, 1f, 1.15f, 1.3f, 1.75f, 2f)) {
            val page = page(cols, wide)
            val least = MENU_WIDE * letters
            // Of an icon in each column, of what lies across two or more of them, and of what is in a dock with other places.
            for (at in (0..4 * cols).map { page.left + it * page.wide / 4 }) for (rtl in listOf(false, true)) {
                val which = "$cols columns on $wide, letters $letters, at $at, $rtl"
                val menu = page.span(at, least, rtl)
                val first = (menu.start - page.left) / page.wide
                val many = menu.wide / page.wide
                assertEquals("$which: a line on one side", first.roundToInt().toFloat(), first, 0.001f)
                assertEquals("$which: and on the other", many.roundToInt().toFloat(), many, 0.001f)
                assertTrue("$which: on the page", first > -0.01f && first + many < cols + 0.01f)
                assertTrue("$which: over what it is of", menu.start <= at + 0.01f && menu.endInclusive >= at - 0.01f)
                assertTrue("$which: ${menu.wide} is less than its words want", menu.wide >= least - 0.5f || many.roundToInt() == cols)
                assertTrue("$which: a column less would do", (many - 1f) * page.wide < least)
                val far = abs((menu.start + menu.endInclusive) / 2 - at)
                for (other in 0..cols - many.roundToInt()) {
                    val its = abs(page.left + (other + many / 2) * page.wide - at)
                    assertTrue("$which: from column $other it would be nearer", its > far - 0.02f * page.wide)
                }
            }
        }
        fun size(cols: Int, wide: Float) = page(cols, wide).span(wide / 2, MENU_WIDE).wide.roundToInt()
        assertEquals("on a phone as most are", listOf(250, 282, 300, 250), listOf(3, 4, 5, 6).map { size(it, width) })
        assertEquals("on a narrow one", 243, size(4, 360f))
    }

    @Test
    fun `when two choices are as good as each other it is on the side from which one reads`() {
        // A widget as wide as the page, over four columns: the menu takes three of them.
        val page = page(4)
        val middle = width / 2
        assertEquals(PAGE_SIDE, page.span(middle, MENU_WIDE).start, 0.01f)
        assertEquals(width - PAGE_SIDE, page.span(middle, MENU_WIDE, rtl = true).endInclusive, 0.01f)
        // Otherwise the way one reads changes nothing: the first of four icons has its menu on its side in every language.
        for (rtl in listOf(false, true)) assertEquals(PAGE_SIDE, page.span(page.left + page.wide / 2, MENU_WIDE, rtl).start, 0.01f)
    }

    @Test
    fun `in an open folder it covers all its columns, and is no narrower for them`() {
        for (wide in listOf(360f, width)) for (cols in Shape.COLS) for (letters in listOf(1f, 1.3f, 2f)) {
            val which = "$cols columns on $wide, letters $letters"
            val page = page(cols, wide)
            val most = page.wide * cols
            val panel = Columns((wide - ABREAST * page.wide) / 2, page.wide, ABREAST, most)
            for (col in 0 until ABREAST) {
                val menu = panel.span(panel.left + (col + 0.5f) * panel.wide, MENU_WIDE * letters)
                assertTrue("$which: ${menu.wide}", menu.wide >= minOf(MENU_WIDE * letters, most) - 0.5f)
                assertTrue("$which: on the page", menu.start >= PAGE_SIDE - 0.01f && menu.endInclusive <= wide - PAGE_SIDE + 0.01f)
                // The panel can have a column more than the menu wants. If not there is as much of it on one side as on the other.
                if (menu.wide > 2.01f * panel.wide) assertEquals(which, wide / 2, (menu.start + menu.endInclusive) / 2, 0.01f)
            }
        }
    }

    @Test
    fun `what stays as it is behind a menu is where it is drawn, pixel by pixel`() {
        val grid = Grid(left = 47.25f, top = 120f, cellW = 246.4f, cellH = 271.3f, dockTop = 1960f, dockH = 240f, icon = 157.6f, room = 18.4f, cols = 4, dockW = 246.4f, under = 55f)
        // A cell is laid out where it falls, rounded.
        val cells = Rect(Offset(294f, 391f), Size(246f, 271f))
        // 158 wide, 44 from the left and 18 from the top.
        assertEquals(Rect(Offset(338f, 409f), Size(158f, 158f)), grid.drawn(app(1, 1), cells, named = true))
        assertEquals("alone: 56 and a half from the top", Rect(Offset(338f, 448f), Size(158f, 158f)), grid.drawn(app(1, 1), cells, named = false))
        val widget = Tile("w", widget = WidgetSpec(w = 2, h = 2), w = 2, h = 2)
        assertEquals(Rect(Offset(65f, 138f), Size(457f, 507f)), grid.drawn(widget, Rect(Offset(47f, 120f), Size(493f, 543f)), named = true))
        for (tile in listOf(app(1, 1), widget)) for (named in listOf(true, false)) {
            val drawn = grid.drawn(tile, cells, named)
            val seen = grid.seen(tile, cells, named)
            assertTrue("$drawn is not in $seen", abs(drawn.left - seen.left) <= 1f && abs(drawn.top - seen.top) <= 1f && abs(drawn.right - seen.right) <= 1f)
        }
    }

    @Test
    fun `an app that the list has taken up behind its field stays as it is only where it is seen`() {
        val icon = Rect(Offset(64f, 240f), Size(158f, 158f))
        assertEquals("half of it", Rect(64f, 319f, 222f, 398f), icon.under(319f))
        assertEquals("all of it is still under the field", icon, icon.under(240f))
        assertEquals("and what is on the Home is behind nothing", icon, icon.under(0f))
        assertTrue("only its name is seen", icon.under(398f).isEmpty)
    }
}
