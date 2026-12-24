package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.Grid
import io.github.sirionero.myglass.home.Landing
import io.github.sirionero.myglass.home.Spot
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.Under
import io.github.sirionero.myglass.home.cells
import io.github.sirionero.myglass.home.docked
import io.github.sirionero.myglass.home.landing
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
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
