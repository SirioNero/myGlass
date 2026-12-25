package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.Grid
import io.github.sirionero.myglass.home.Landing
import io.github.sirionero.myglass.home.Spot
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.Under
import io.github.sirionero.myglass.home.cells
import io.github.sirionero.myglass.home.docked
import io.github.sirionero.myglass.home.landing
import io.github.sirionero.myglass.home.lifted
import io.github.sirionero.myglass.home.picture
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where an app that is carried goes when it is let go: into a folder, to the place of another, into the dock. */
class LandingTest {
    /** As on a phone 1080 wide, in pixels. */
    private val grid = Grid(left = 50f, top = 120f, cellW = 245f, cellH = 270f, dockTop = 1960f, dockH = 240f, icon = 166f, room = 18f, cols = 4, dockW = 245f)

    private fun app(id: String, col: Int = 0, row: Int = 0, page: Int = 0) = Tile(id, app = "app.$id/.Main#0", page = page, col = col, row = row)
    private val held = app("held")
    private val on = app("on", col = 1, row = 2)
    private val folder = Tile("folder", folder = Folder(listOf("x/x#0", "y/y#0")), col = 3, row = 2)
    private val widget = Tile("widget", widget = WidgetSpec(w = 2, h = 2), col = 0, row = 3, w = 2, h = 2)
    private val dock = listOf(app("p"), app("q"), Tile("d", folder = Folder(listOf("x/x#0", "z/z#0"))))
    private val page = Under(0, listOf(held, on, folder, widget, app("behind", col = 2, row = 5, page = 1)), dock)

    /** Let go with its cell this far from that of a place on the page. */
    private fun over(col: Int, row: Int, x: Float = 0f, y: Float = 0f, tile: Tile = held, under: Under = page, now: String? = null, names: Boolean = true): Landing =
        grid.landing(tile, grid.cells(Tile("", col = col, row = row)).topLeft + Offset(x, y), grid.size(tile.w, tile.h), names, names, under, now)

    @Test
    fun `an app over the middle of another goes into a folder with it`() {
        assertEquals(Landing.Into("on"), over(1, 2))
        assertEquals("and into one that is there", Landing.Into("folder"), over(3, 2))
        // A finger that isn't precise, by almost half an icon.
        for ((x, y) in listOf(80f to 0f, -80f to 0f, 0f to 80f, 0f to -80f, 55f to 55f, -55f to 55f)) assertEquals("$x $y", Landing.Into("on"), over(1, 2, x, y))
    }

    @Test
    fun `towards the edge it takes the place, as a widget and a folder always do`() {
        for ((x, y) in listOf(90f to 0f, -90f to 0f, 0f to 90f, 0f to -90f, 65f to 65f)) assertEquals("$x $y", Landing.On(Spot(0, 1, 2)), over(1, 2, x, y))
        assertEquals(Landing.On(Spot(0, 1, 2)), over(1, 2, tile = widget))
        assertEquals(Landing.On(Spot(0, 1, 2)), over(1, 2, tile = folder))
        assertEquals("on a widget there is no folder to make", Landing.On(Spot(0, 0, 3)), over(0, 3, 30f, 30f))
        // Halfway between two of them there is no doubt.
        assertEquals(Landing.On(Spot(0, 2, 2)), over(2, 2))
    }

    @Test
    fun `out of a folder it lands where it is seen, also when its cell was narrower there`() {
        // Around its icon, which is in the middle: a quarter of a cell less.
        val narrow = Size(grid.cellW * 0.75f, grid.cellH)
        fun out(col: Int, x: Float): Landing {
            val middle = grid.cells(Tile("", col = col, row = 4)).center.x + x
            return grid.landing(held, Offset(middle - narrow.width / 2, grid.top + 4 * grid.cellH), narrow, names = true, named = true, page)
        }
        for (col in 0 until 4) for (x in listOf(-120f, -60f, 0f, 60f, 120f)) assertEquals("$col, by $x", Landing.On(Spot(0, col, 4)), out(col, x))
        assertEquals("over the next one", Landing.On(Spot(0, 2, 4)), out(1, 125f))
        assertEquals("and over the one before", Landing.On(Spot(0, 0, 4)), out(1, -125f))
    }

    @Test
    fun `a finger that trembles there stays there`() {
        assertEquals(Landing.On(Spot(0, 1, 2)), over(1, 2, 100f))
        assertEquals(Landing.Into("on"), over(1, 2, 100f, now = "on"))
        assertEquals("of another", Landing.On(Spot(0, 1, 2)), over(1, 2, 100f, now = "folder"))
        assertEquals("not as far as that", Landing.On(Spot(0, 1, 2)), over(1, 2, 115f, now = "on"))
    }

    @Test
    fun `an app makes no folder with itself, nor with what isn't in view`() {
        assertEquals("where it was", Landing.On(Spot(0, 0, 0)), over(0, 0, 10f, 10f))
        val twice = Under(0, listOf(held, on.copy(app = held.app)), emptyList())
        assertEquals("the same app twice", Landing.On(Spot(0, 1, 2)), over(1, 2, under = twice))
        assertEquals("on another page", Landing.On(Spot(0, 2, 5)), over(2, 5))
        assertEquals(Landing.Into("behind"), over(2, 5, under = Under(1, page.tiles, dock)))
        assertEquals("the page has turned, and what was there is behind", Landing.On(Spot(1, 1, 2)), over(1, 2, under = Under(1, page.tiles, dock)))
    }

    @Test
    fun `over the dock it goes into it, or into a folder there`() {
        // Its icon, not its cell, which in a dock is lower and has no name.
        fun at(x: Float, y: Float, tile: Tile = held, names: Boolean = true): Landing {
            val size = grid.size(tile.w, tile.h)
            val icon = if (names) 18f + 83f else size.height / 2
            return grid.landing(tile, Offset(x - size.width / 2, y - icon), size, names, names, page)
        }
        val (p, q, d) = (0 until 3).map { grid.docked(it, 3).center }
        for (names in listOf(true, false)) {
            assertEquals(Landing.Into("p"), at(p.x, p.y, names = names))
            assertEquals(Landing.Into("d"), at(d.x + 40f, d.y - 40f, names = names))
            assertEquals(Landing.InDock(0), at(p.x - 120f, p.y, names = names))
            assertEquals(Landing.InDock(1), at((p.x + q.x) / 2, p.y, names = names))
        }
        assertEquals("a folder doesn't go into anything", Landing.InDock(0), at(p.x, p.y, folder))
        assertEquals("a widget doesn't stay there", 0, (at(p.x, p.y, widget) as Landing.On).spot.page)
    }

    @Test
    fun `a dock with more places than the page has columns has them narrower`() {
        // Three columns on the same screen, and six places in the dock: each is half a cell wide.
        val narrow = grid.copy(cellW = 980f / 3, cols = 3, dockW = 980f / 6)
        val six = (0 until 6).map { narrow.docked(it, 6) }
        assertEquals(50f, six.first().left, 0.01f)
        assertEquals(1030f, six.last().right, 0.01f)
        for ((one, next) in six.zipWithNext()) assertEquals("side by side, none over another", one.right, next.left, 0.01f)
        // Four of them are as far from each other as from the edges of the page.
        val four = (0 until 4).map { narrow.docked(it, 4) }
        val gap = four.first().left - 50f
        assertTrue(gap > 1f)
        for ((one, next) in four.zipWithNext()) assertEquals(gap, next.left - one.right, 0.01f)
        assertEquals(gap, 1030f - four.last().right, 0.01f)
    }

    @Test
    fun `let go over the dock, it is where it was let go`() {
        val narrow = grid.copy(cellW = 980f / 3, cols = 3, dockW = 980f / 6)
        val size = narrow.size(1, 1)
        // A folder, which goes into nothing, with its middle there.
        fun at(x: Float, dock: List<Tile>, tile: Tile = folder): Landing =
            narrow.landing(tile, Offset(x - size.width / 2, narrow.dockTop + 10f), size, true, true, Under(0, emptyList(), dock))
        // Five in a dock of six: with it there are six, side by side, and it is in the place it is over.
        val five = (0 until 5).map { app("in$it") }
        for (place in 0 until 6) assertEquals(Landing.InDock(place), at(narrow.docked(place, 6).center.x, five))
        // Two, far apart: between them it is between them, and not after both as by the width of a place.
        val two = five.take(2)
        val (first, second) = (0 until 2).map { narrow.docked(it, 2).center.x }
        assertEquals(Landing.InDock(1), at((first + second) / 2, two))
        assertEquals(Landing.InDock(0), at(first - 60f, two))
        assertEquals(Landing.InDock(2), at(second + 60f, two))
        assertEquals("in an empty dock there is one place", Landing.InDock(0), at(900f, emptyList()))
        // One of the dock, carried along it: the others are those it is counted among.
        val own = Tile("own", folder = Folder(listOf("x/x#0", "z/z#0")))
        val three = listOf(five[0], own, five[1])
        val places = (0 until 3).map { narrow.docked(it, 3).center.x }
        for (place in 0 until 3) assertEquals(Landing.InDock(place), at(places[place], three, own))
    }

    @Test
    fun `taken out of the dock, an icon is still where it was`() {
        // What is carried is as large as a cell of a page: wider than a place of this dock, and higher.
        val narrow = grid.copy(cellW = 980f / 3, cellH = 405f, cols = 3, dockW = 980f / 6, icon = 140f)
        for (home in listOf(grid, narrow, narrow.copy(cellH = 200f))) for (named in listOf(false, true)) for (index in 0 until 6) {
            val place = home.docked(index, 6)
            val cells = home.lifted(place, named)
            val what = "$home $named $index"
            assertEquals(what, home.cellW, cells.width, 0.01f)
            assertEquals(what, home.cellH, cells.height, 0.01f)
            val (was, now) = home.picture(held, place, named) to home.picture(held, cells, named)
            for ((one, other) in listOf(was.left to now.left, was.top to now.top, was.right to now.right, was.bottom to now.bottom)) assertEquals(what, one, other, 0.01f)
        }
        // Under the corner of its place, as it was before, the icon went down with half of what a cell is higher than the dock.
        val place = narrow.docked(0, 6)
        assertEquals((405f - 240f) / 2, narrow.picture(held, Rect(place.topLeft, narrow.size(1, 1)), false).top - narrow.picture(held, place, false).top, 0.01f)
        assertEquals((980f / 3 - 980f / 6) / 2, narrow.picture(held, Rect(place.topLeft, narrow.size(1, 1)), true).left - narrow.picture(held, place, true).left, 0.01f)
    }

    @Test
    fun `what is in the dock is where Android puts it`() {
        val width = 4 * grid.cellW
        for (count in 1..4) {
            val cells = (0 until count).map { grid.docked(it, count) }
            val gaps = (listOf(Rect(0f, 0f, 50f, 0f)) + cells).zip(cells + Rect(50f + width, 0f, 0f, 0f)) { one, next -> next.left - one.right }
            for (gap in gaps) assertEquals("$count: $gaps", (width - count * grid.cellW) / (count + 1), gap, 0.01f)
            for (cell in cells) {
                assertEquals(grid.dockTop, cell.top, 0.01f)
                assertEquals(grid.dockH, cell.height, 0.01f)
                assertEquals(grid.cellW, cell.width, 0.01f)
            }
        }
    }

    @Test
    fun `a large folder takes an app all over`() {
        val large = Under(0, listOf(held, folder.copy(col = 2, row = 2, w = 2, h = 2)), emptyList())
        for ((col, row) in listOf(2 to 2, 3 to 2, 2 to 3, 3 to 3)) assertEquals("$col $row", Landing.Into("folder"), over(col, row, under = large))
        assertEquals("in the middle of its four cells", Landing.Into("folder"), over(2, 2, 122f, 135f, under = large))
        assertEquals("beside it", Landing.On(Spot(0, 1, 2)), over(1, 2, under = large))
        assertEquals(Landing.On(Spot(0, 2, 2)), over(2, 2, -110f, under = large))
    }

    @Test
    fun `of two that are near, the nearest`() {
        // Closer than they are on any screen: icons that are larger than their cells.
        val tight = grid.copy(cellW = 120f)
        val two = Under(0, listOf(app("a", 0, 0), app("b", 1, 0)), emptyList())
        for ((x, who) in listOf(20f to "a", 59f to "a", 61f to "b", 100f to "b")) {
            assertEquals("$x", Landing.Into(who), tight.landing(held, Offset(50f + x, 120f), tight.size(1, 1), names = false, named = false, under = two))
        }
    }
}
