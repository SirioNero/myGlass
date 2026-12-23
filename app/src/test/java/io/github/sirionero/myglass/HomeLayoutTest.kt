package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.COLS
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.ROWS
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HomeLayoutTest {
    private fun app(id: String) = Tile(id = id, app = "app.$id/.Main#0")
    private fun widget(id: String, w: Int, h: Int) = Tile(id = id, widget = WidgetSpec(w = w, h = h), w = w, h = h)

    private fun check(layout: HomeLayout) {
        for (tile in layout.tiles) {
            assertTrue("$tile is off the page", tile.col >= 0 && tile.row >= 0 && tile.col + tile.w <= COLS && tile.row + tile.h <= ROWS)
            assertTrue("$tile overlaps", layout.tiles.none { it.id != tile.id && it.covers(tile.page, tile.col, tile.row, tile.w, tile.h) })
        }
        assertEquals(layout.tiles.size, layout.tiles.map { it.id }.toSet().size)
        assertEquals("no empty page in between", layout.tiles.map { it.page }.toSet().size.coerceAtLeast(1), layout.pages)
    }

    @Test
    fun `a full page goes on to the next one`() {
        var layout = HomeLayout()
        repeat(COLS * ROWS + 1) { layout = layout.add(app("a$it")) }
        check(layout)
        assertEquals(2, layout.pages)
    }

    @Test
    fun `what is under a dropped widget moves to the closest cells`() {
        var layout = HomeLayout()
        repeat(4) { layout = layout.add(app("a$it")) }
        layout = layout.put(widget("w", 4, 2), 0, 0, 0)
        check(layout)
        assertEquals(setOf(2), layout.tiles.filter { it.app != null }.map { it.row }.toSet())
    }

    @Test
    fun `two apps swap`() {
        var layout = HomeLayout()
        repeat(COLS * ROWS) { layout = layout.add(app("a$it")) }
        layout = layout.move("a0", 0, 3, 5)
        check(layout)
        val byId = layout.tiles.associateBy { it.id }
        assertEquals(3 to 5, byId.getValue("a0").let { it.col to it.row })
        assertEquals(0 to 0, byId.getValue("a23").let { it.col to it.row })
    }

    @Test
    fun `an edited widget that grew makes room`() {
        val layout = HomeLayout().add(widget("w", 2, 2)).add(app("a")).add(app("b")).add(widget("v", 4, 2))
        val grown = layout.replace("w", WidgetSpec(w = 4, h = 3))
        check(grown)
        assertEquals(4, grown.tiles.first { it.id == "w" }.w)
        assertEquals(4, grown.tiles.size)
    }

    @Test
    fun `a page left empty closes`() {
        val layout = HomeLayout().add(app("a")).put(app("b"), 1, 0, 0).put(app("c"), 2, 0, 0)
        assertEquals(3, layout.pages)
        val less = layout.remove("b")
        check(less)
        assertEquals(2, less.pages)
    }

    @Test
    fun `the dock holds four`() {
        var layout = HomeLayout()
        listOf("a", "b", "c", "d", "e").forEach { layout = layout.toDock(it, 9) }
        assertEquals(listOf("a", "b", "c", "d"), layout.dock)
        assertEquals(listOf("d", "a", "b", "c"), layout.toDock("d", 0).dock)
    }

    @Test
    fun `whatever is dropped wherever, no two tiles share a cell`() {
        val random = Random(7)
        var layout = HomeLayout()
        repeat(12) { layout = layout.add(app("a$it")) }
        repeat(4) { layout = layout.add(widget("w$it", 1 + random.nextInt(4), 1 + random.nextInt(3))) }
        repeat(2000) {
            val tile = layout.tiles.random(random)
            layout = layout.move(tile.id, random.nextInt(layout.pages + 1), random.nextInt(-2, 7), random.nextInt(-2, 9))
            check(layout)
            assertEquals(16, layout.tiles.size)
        }
    }
}
