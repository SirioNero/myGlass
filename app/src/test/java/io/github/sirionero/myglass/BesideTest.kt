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
import io.github.sirionero.myglass.home.LITTLE
import io.github.sirionero.myglass.home.Lettering
import io.github.sirionero.myglass.home.MENU_APART
import io.github.sirionero.myglass.home.MENU_WIDE
import io.github.sirionero.myglass.home.NAME_GAP
import io.github.sirionero.myglass.home.NAME_HIGH
import io.github.sirionero.myglass.home.PAGE_SIDE
import io.github.sirionero.myglass.home.SEEN_APART
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.beside
import io.github.sirionero.myglass.home.cells
import io.github.sirionero.myglass.home.docked
import io.github.sirionero.myglass.home.drawn
import io.github.sirionero.myglass.home.fit
import io.github.sirionero.myglass.home.largest
import io.github.sirionero.myglass.home.openedOf
import io.github.sirionero.myglass.home.scaled
import io.github.sirionero.myglass.home.seen
import io.github.sirionero.myglass.home.sides
import io.github.sirionero.myglass.home.span
import io.github.sirionero.myglass.home.under
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/** The menu of what is held lies beside what is seen of it over the slab, and not across the dock. */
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

    /**
     * What is seen of a [tile] over the slab while its menu is there, which the menu is [SEEN_APART] from, as `MenuCard` has it:
     * of an icon or a folder its copy, as large as it gets and without its name, which is under the slab; a widget as it is.
     */
    private fun Grid.held(tile: Tile, named: Boolean = true, cells: Rect = cells(tile)): Rect =
        drawn(tile, cells, named).let { if (tile.widget != null || tile.guest != null) it else it.scaled(Motion.HELD) }

    /** Where a menu with so many [rows] is, of what is [held] on a page, or elsewhere without a [floor]: as `MenuCard` asks [beside]. */
    private fun menu(held: Rect, rows: Int, floor: Float?): Pair<Beside, Rect> {
        val tall = rows * 48f + 12f
        val at = beside(held.inflate(SEEN_APART - MENU_APART), tall, MENU_APART, 40f, high - 40f, floor)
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
    fun `under an icon it begins 12 dp under its copy, and before the icons of the next row, however close they are`() {
        var least = Float.MAX_VALUE
        for (cols in Shape.COLS) for (rows in Shape.ROWS) for (size in listOf(ICON_SIZES.start, 1f, ICON_SIZES.endInclusive)) for (letters in Lettering.entries) for (named in listOf(true, false)) {
            val shape = Shape(cols, rows, 4)
            val which = "$shape at $size, $letters, names $named"
            val grid = home(shape, size, letters.times)
            for (row in 0 until rows - 1) {
                val there = grid.held(app(row), named)
                val next = grid.drawn(app(row + 1), grid.cells(app(row + 1)), named)
                val (at, menu) = menu(there, rows = 1, grid.dockTop)
                if (!at.below) continue
                // Over its name, which is under the slab.
                assertEquals(which, there.bottom + SEEN_APART, menu.top, 0.01f)
                // It covers the icons of the next row from their top, and doesn't leave a strip of them over it.
                assertTrue("$which: it begins at ${menu.top}, and the icons after it at ${next.top}", menu.top < next.top)
                least = minOf(least, next.top - menu.top)
            }
        }
        // There is a Home where the rows are as close as that, 10 dp from the top of those icons, or this has tried nothing.
        assertTrue("$least", least < 11f)
    }

    @Test
    fun `of what is on a page it doesn't lie across the dock, and goes over what was held when there is no room`() {
        val grid = home()
        val sides = (0 until 6).map { row ->
            val there = grid.held(app(row))
            val (at, menu) = menu(there, rows = 4, grid.dockTop)
            assertTrue("row $row: $menu", menu.bottom <= grid.dockTop - MENU_APART + 0.01f)
            assertFalse("row $row: $menu is over $there", menu.top < there.bottom && menu.bottom > there.top)
            assertEquals("row $row", if (at.below) there.bottom + SEEN_APART else there.top - SEEN_APART, if (at.below) menu.top else menu.bottom, 0.01f)
            at.below
        }
        assertEquals(listOf(true, true, true, true, false, false), sides)
        // Where it was, the screen was its only end: that of the last row but one came down into the dock.
        val fifth = grid.held(app(4))
        assertTrue(menu(fifth, rows = 4, floor = null).second.bottom > grid.dockTop)
    }

    @Test
    fun `of what is in the dock it is over it, 12 dp from its copy`() {
        val grid = home()
        // Nothing is its floor: there is nothing under the dock that it could lie across.
        for (rows in 1..9) for (index in 0 until 4) {
            val copy = grid.held(app(0), named = false, cells = grid.docked(index, 4))
            val (at, menu) = menu(copy, rows, floor = null)
            assertFalse(at.below)
            assertEquals("$rows rows, place $index", copy.top - SEEN_APART, menu.bottom, 0.01f)
        }
    }

    @Test
    fun `one that is too long for both sides is rather over the dock than over what was held`() {
        val grid = home()
        val third = grid.held(app(2))
        val (at, menu) = menu(third, rows = 9, grid.dockTop)
        assertTrue(at.below)
        assertEquals(third.bottom + SEEN_APART, menu.top, 0.01f)
        assertTrue(menu.bottom > grid.dockTop && menu.bottom <= high - 40f)
        // Nowhere beside a widget as large as the page.
        val whole = Tile("w", widget = WidgetSpec(w = 4, h = 6), w = 4, h = 6)
        assertEquals(Beside(40f, below = false), menu(grid.held(whole), rows = 7, grid.dockTop).first)
    }

    @Test
    fun `one that would end right at the dock ends a little before it`() {
        // On a Home of 3 by 6 with small icons, an icon of the third row and the nine rows of its menu: that would end 1.7 dp
        // before the dock, and there is no room for them over the icon.
        val grid = home(Shape(3, 6, 3), size = 0.7f)
        val there = grid.held(app(2))
        val menu = menu(there, rows = 9, grid.dockTop).second
        assertEquals(-1.69f, there.bottom + SEEN_APART + menu.height - grid.dockTop, 0.01f)
        assertEquals(grid.dockTop - 4f, menu.bottom, 0.01f)
        assertTrue("$menu is over $there", menu.top > there.bottom + SEEN_APART - 5f)
        // Wherever one would end, a quarter of a dp at a time: from well before the dock to well across it.
        for (step in -80..80) for (below in listOf(null, true)) {
            val held = Rect(20f, 60f, 200f, grid.dockTop + step / 4f - 300f - SEEN_APART)
            val at = beside(held.inflate(SEEN_APART - MENU_APART), 300f, MENU_APART, 40f, high - 40f, grid.dockTop, below)
            val which = "to end ${step / 4f} from the dock, $below: $at"
            assertTrue(which, at.below)
            if (step in -16..4) {
                assertEquals(which, grid.dockTop - 4f, at.top + 300f, 0.01f)
                // Nearer to what it is of by 5 dp at the most, which leaves 7 between them.
                assertTrue("$which is over what it is of", at.top >= held.bottom + SEEN_APART - 5.01f)
            } else {
                assertEquals(which, held.bottom + SEEN_APART, at.top, 0.01f)
            }
        }
    }

    @Test
    fun `a menu that gets more rows stays on the side where it is`() {
        val grid = home()
        for (row in 0 until 6) for (rows in 1..6) for (more in 1..5) {
            val which = "row $row, $rows rows and then $more more"
            val there = grid.held(app(row))
            val (first) = menu(there, rows, grid.dockTop)
            val tall = (rows + more) * 48f + 12f
            val then = beside(there.inflate(SEEN_APART - MENU_APART), tall, MENU_APART, 40f, high - 40f, grid.dockTop, first.below)
            assertEquals(which, first.below, then.below)
            assertTrue("$which: on the screen", then.top >= 40f && then.top + tall <= high - 40f + 0.01f)
            // Where it has room on that side it is beside what it is of, as one that had all its rows at once: also off the dock.
            val end = there.bottom + SEEN_APART + tall
            val off = if (end in grid.dockTop - 4f..grid.dockTop + 1f) end - (grid.dockTop - 4f) else 0f
            if (then.below && end <= high - 40f) assertEquals(which, there.bottom + SEEN_APART - off, then.top, 0.01f)
            if (!then.below && there.top - SEEN_APART - tall >= 40f) assertEquals(which, there.top - SEEN_APART - tall, then.top, 0.01f)
        }
        // It would have gone to the other side: the fourth row has room for four rows under it, and for eight only over it.
        val fourth = grid.held(app(3))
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

    /** So many pixels in a dp, as on the phone of the pictures. */
    private val px = 2.625f

    /** Screens, in dp, wide by high: a narrow phone, a usual one, the one of the pictures, that one on its side, and a tablet on its side. */
    private val screens = listOf(320f to 640f, 360f to 780f, width to high, high to width, 1280f to 800f)

    /** Letters as large as a phone can have them, from small to twice the usual. */
    private val letterings = listOf(0.85f, 1f, 1.15f, 1.3f, 1.5f, 1.75f, 2f)

    /** The Home of a [shape] on a screen [wide] by [tall] dp, in pixels, with icons of this [size] and names [times] as large. */
    private fun pixels(shape: Shape, wide: Float, tall: Float, size: Float = 1f, times: Float = 1f): Grid {
        val name = 12f * times * NAME_HIGH
        val most = largest(wide, tall, status, navigation, shape, name).size
        val fit = fit(wide, tall, status, navigation, shape, minOf(size, most), name)
        return Grid(PAGE_SIDE * px, fit.top * px, fit.cellW * px, fit.cellH * px, fit.dockTop * px, fit.dockH * px, fit.icon * px, CELL_ROOM * px, shape.cols, fit.dockW * px, (NAME_GAP + name) * px)
    }

    private val Rect.across: ClosedFloatingPointRange<Float> get() = left..right
    private val ClosedFloatingPointRange<Float>.middle: Float get() = (start + endInclusive) / 2
    private val ClosedFloatingPointRange<Float>.inDp: String get() = "${(start / px * 10).roundToInt() / 10f}..${(endInclusive / px * 10).roundToInt() / 10f} dp"

    /** Less than so many dp apart, two sides are read as one that is broken: twice what there is between a menu and what it is of. */
    private val little = 24f

    /**
     * The menu of what is [seen] there, on [columns] of a screen [wide] px wide, with letters so large: it is in the margins, and
     * it and what it is of are read as one thing, a side of one on a side of the other, or the one in the middle of the other,
     * wherever there is room for that; and never a little apart. An icon has it as wide as before, a [pane] as wide as itself if
     * it is as wide as the words want.
     */
    private fun assertMenu(which: String, columns: Columns, seen: ClosedFloatingPointRange<Float>, wide: Float, letters: Float, pane: Boolean, rtl: Boolean) {
        val least = MENU_WIDE * letters * px
        val margins = PAGE_SIDE * px..wide - PAGE_SIDE * px
        val sides = columns.sides(seen, least, pane, margins, LITTLE * px, rtl)
        val before = columns.span(seen.middle, least, rtl)
        val now = before.wide
        val narrowest = minOf(least, now)
        val what = "$which: the menu ${sides.inDp} and what it is of ${seen.inDp}"
        assertTrue("$what: out of the margins", sides.start >= minOf(margins.start, seen.start) - 0.5f && sides.endInclusive <= maxOf(margins.endInclusive, seen.endInclusive) + 0.5f)
        val left = abs(sides.start - seen.start)
        val right = abs(sides.endInclusive - seen.endInclusive)
        val apart = abs(sides.middle - seen.middle)
        for (side in listOf(left, right)) assertTrue("$what: ${side / px} dp apart", side < 0.5f || side > little * px)
        // Where there is room for it, as wide as its words want, in the middle of what it is of or from one of its sides.
        val room = 2 * minOf(seen.middle - margins.start, margins.endInclusive - seen.middle) >= narrowest - 0.5f ||
            seen.start + narrowest <= margins.endInclusive + 0.5f || seen.endInclusive - narrowest >= margins.start - 0.5f
        if (room) assertTrue("$what: not one thing", minOf(left, right, apart) < 0.5f)
        val whole = pane && seen.wide >= least - 0.5f
        when {
            whole -> assertEquals("$which: the sides of what it is of", seen, sides)
            // A pane a little narrower than the words want, rather than a side a little past it.
            pane && left < 0.5f && right < 0.5f -> assertTrue("$what: ${seen.wide / px} dp", now - seen.wide <= 2 * little * px)
            room -> assertTrue("$what: ${sides.wide / px} dp is less than the words want, ${narrowest / px}", sides.wide >= narrowest - 0.5f)
            // As before, over all of its columns, but for the side that is on that of what it is of.
            else -> assertTrue("$what: before it was ${before.inDp}", sides.wide >= now - little * px && sides.wide <= now + 0.5f)
        }
        if (!pane) assertTrue("$what: wider than before, ${now / px} dp", sides.wide <= now + 0.5f)
    }

    @Test
    fun `the menu of an icon has it in its middle, or a side on its side, on a page, in the dock and in a folder`() {
        for ((wide, tall) in screens) for (cols in Shape.COLS) for (size in listOf(ICON_SIZES.start, 1f, ICON_SIZES.endInclusive)) for (letters in letterings) for (rtl in listOf(false, true)) {
            val shape = Shape(cols, 6, cols)
            val grid = pixels(shape, wide, tall, size, letters)
            val page = Columns(grid.left, grid.cellW, grid.cols)
            val which = "$cols columns on $wide by $tall, icons $size, letters $letters, rtl $rtl"
            for (col in 0 until cols) {
                val tile = app(1, col)
                assertMenu("$which, column $col", page, grid.drawn(tile, grid.cells(tile), named = true).scaled(Motion.HELD).across, wide * px, letters, pane = false, rtl)
            }
            for (dock in Shape.DOCK) for (count in 1..dock) for (index in 0 until count) {
                val there = pixels(Shape(cols, 6, dock), wide, tall, size, letters)
                val picture = there.drawn(app(0), there.docked(index, count), named = false)
                assertMenu("$which, place $index of $count in a dock of $dock", page, picture.scaled(Motion.HELD).across, wide * px, letters, pane = false, rtl)
            }
            val free = Rect(0f, status * px, wide * px, (tall - navigation) * px)
            val opened = grid.openedOf(9, free, (56f + 16f * 0.7275f) * px, 28f * px, 8f * px)
            val panel = Columns(opened.view.left, opened.cell.width, ABREAST, most = grid.cellW * grid.cols)
            for (place in 0 until ABREAST) {
                val cell = Rect(opened.panel.topLeft + Offset(opened.edge, opened.title) + opened.corner(place), opened.cell)
                assertMenu("$which, place $place of an open folder", panel, grid.drawn(app(0), cell, named = true).scaled(Motion.HELD).across, wide * px, letters, pane = false, rtl)
            }
        }
    }

    @Test
    fun `wherever an icon is, on a collection, in the list or in the private space, its menu is with it`() {
        for ((wide, tall) in screens) for (cols in Shape.COLS) for (letters in letterings) for (rtl in listOf(false, true)) {
            val grid = pixels(Shape(cols, 6, cols), wide, tall, times = letters)
            val page = Columns(grid.left, grid.cellW, grid.cols)
            val copy = grid.icon * Motion.HELD
            // From a little out of the margin, as on a collection, which is as wide as the field, to as much out of the other.
            var at = (PAGE_SIDE - 8f) * px
            while (at + copy <= (wide - PAGE_SIDE + 8f) * px) {
                assertMenu("$cols columns on $wide by $tall, letters $letters, rtl $rtl, at ${at / px} dp", page, at..at + copy, wide * px, letters, pane = false, rtl)
                at += px
            }
        }
    }

    @Test
    fun `the menu of a widget or a large folder has its sides, or begins at the one nearer to an edge of the screen`() {
        for ((wide, tall) in screens) for (cols in Shape.COLS) for (letters in letterings) for (rtl in listOf(false, true)) {
            val grid = pixels(Shape(cols, 6, cols), wide, tall, times = letters)
            val page = Columns(grid.left, grid.cellW, grid.cols)
            val which = "$cols columns on $wide by $tall, letters $letters, rtl $rtl"
            for (w in 1..cols) for (col in 0..cols - w) {
                // Of myGlass, on a pane or bare, or of another app: the menu is beside its place, which the slab has a hole for.
                for (tile in listOf(Tile("w", widget = WidgetSpec(w = w, h = 2), col = col, row = 1, w = w, h = 2), Tile("g", guest = Guest(7, "x/.W"), col = col, row = 1, w = w, h = 2))) {
                    assertMenu("$which, ${tile.id} $w wide from column $col", page, grid.drawn(tile, grid.cells(tile), named = true).across, wide * px, letters, pane = true, rtl)
                }
            }
            for (col in 0..cols - 2) for (named in listOf(true, false)) {
                val large = Tile("f", folder = Folder(listOf("x/x#0", "y/y#0")), col = col, row = 1, w = 2, h = 2)
                val copy = grid.drawn(large, grid.cells(large), named).scaled(Motion.HELD)
                assertMenu("$which, a large folder from column $col, named $named", page, copy.across, wide * px, letters, pane = true, rtl)
            }
        }
    }

    @Test
    fun `where the menus missed what they were of by a little, they have its sides`() {
        val grid = pixels(Shape(), width, high)
        val page = Columns(grid.left, grid.cellW, grid.cols)
        val margins = PAGE_SIDE * px..(width - PAGE_SIDE) * px
        val least = MENU_WIDE * px
        // Under a battery of two by two, bare on a dark photo: the menu began 7 dp before it.
        val battery = Tile("w", widget = WidgetSpec(w = 2, h = 2), col = 0, row = 2, w = 2, h = 2)
        val place = grid.drawn(battery, grid.cells(battery), named = true).across
        assertEquals(7f, (place.start - page.span(place.middle, least).start) / px, 0.5f)
        val under = page.sides(place, least, pane = true, margins, LITTLE * px)
        assertEquals(place.start, under.start, 0f)
        assertEquals("as wide as before", page.span(place.middle, least).wide, under.wide, 0.01f)
        // Over the first icon of a row, 13 dp before its copy.
        val first = grid.drawn(app(3, 0), grid.cells(app(3, 0)), named = true).scaled(Motion.HELD).across
        assertEquals(13f, (first.start - page.span(first.middle, least).start) / px, 1f)
        assertEquals(first.start, page.sides(first, least, pane = false, margins, LITTLE * px).start, 0f)
        // The second has it in its middle, the third too, and the last ends where it does.
        for (col in 1..2) {
            val copy = grid.drawn(app(3, col), grid.cells(app(3, col)), named = true).scaled(Motion.HELD).across
            assertEquals("column $col", copy.middle, page.sides(copy, least, pane = false, margins, LITTLE * px).middle, 0.01f)
        }
        val last = grid.drawn(app(3, 3), grid.cells(app(3, 3)), named = true).scaled(Motion.HELD).across
        assertEquals(last.endInclusive, page.sides(last, least, pane = false, margins, LITTLE * px).endInclusive, 0f)
        // A widget as wide as three columns: the menu, which was as wide as them, has its sides.
        val wide = Tile("w", widget = WidgetSpec(w = 3, h = 2), col = 1, row = 2, w = 3, h = 2)
        val pane = grid.drawn(wide, grid.cells(wide), named = true).across
        assertEquals(pane, page.sides(pane, least, pane = true, margins, LITTLE * px))
        // In the middle of a page of four columns, one of two has the menu in its middle; in either language.
        val middle = Tile("w", widget = WidgetSpec(w = 2, h = 2), col = 1, row = 2, w = 2, h = 2)
        val centred = grid.drawn(middle, grid.cells(middle), named = true).across
        for (rtl in listOf(false, true)) assertEquals(centred.middle, page.sides(centred, least, pane = true, margins, LITTLE * px, rtl).middle, 0.01f)
    }

    @Test
    fun `the menu of nothing, of a locked Home held where there is nothing, is on the columns wherever the finger is`() {
        for ((wide, tall) in screens) for (cols in Shape.COLS) for (letters in letterings) for (rtl in listOf(false, true)) {
            val grid = pixels(Shape(cols, 6, cols), wide, tall, times = letters)
            val page = Columns(grid.left, grid.cellW, grid.cols)
            val least = MENU_WIDE * letters * px
            val margins = PAGE_SIDE * px..(wide - PAGE_SIDE) * px
            // What MenuCard has of it: where the finger was, and nothing more.
            var at = 0f
            while (at <= wide * px) {
                val which = "$cols columns on $wide by $tall, letters $letters, rtl $rtl, at ${at / px} dp"
                assertEquals(which, page.span(at, least, rtl), page.sides(at..at, least, pane = false, margins, LITTLE * px, rtl))
                at += px
            }
        }
        // In the picture the finger was 57 dp from the left, and the menu went from there to 338 dp: on the columns it is from 18 to
        // 299, as before. With the finger in the first or the last 18 dp it went out of the margin, as far as that.
        val grid = pixels(Shape(), width, high)
        val page = Columns(grid.left, grid.cellW, grid.cols)
        val margins = PAGE_SIDE * px..(width - PAGE_SIDE) * px
        val held = page.sides(57f * px..57f * px, MENU_WIDE * px, pane = false, margins, LITTLE * px)
        assertEquals(18f, held.start / px, 0.01f)
        assertEquals(299.5f, held.endInclusive / px, 0.1f)
        for (at in listOf(0f, 5f, 17f, width - 17f, width - 5f, width)) {
            val near = page.sides(at * px..at * px, MENU_WIDE * px, pane = false, margins, LITTLE * px)
            assertTrue("at $at dp: ${near.inDp}", near.start >= margins.start - 0.5f && near.endInclusive <= margins.endInclusive + 0.5f)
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
