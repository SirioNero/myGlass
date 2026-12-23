package io.github.sirionero.myglass

import io.github.sirionero.myglass.guest.Cells
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Wants
import io.github.sirionero.myglass.guest.leftover
import io.github.sirionero.myglass.guest.lost
import io.github.sirionero.myglass.guest.providerKey
import io.github.sirionero.myglass.guest.toneOf
import io.github.sirionero.myglass.home.COLS
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.ROWS
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestTest {
    /** A phone 411 dp wide: cells of 94 by 110 dp, and 7 dp around what a tile shows. */
    private val grid = CellGrid(94f, 110f, 7f, COLS, ROWS)
    private val clock = "com.example.clock/.DigitalWidget#0"

    private fun app(id: String) = Tile(id = id, app = "app.$id/.Main#0")
    private fun guest(id: String, widget: Int, w: Int = 2, h: Int = 1, provider: String = clock) =
        Tile(id = id, guest = Guest(widget, provider), w = w, h = h)

    @Test
    fun `a provider is written as an app is`() {
        val guest = Guest(7, providerKey("com.example.clock/.DigitalWidget", 10))
        assertEquals("com.example.clock/.DigitalWidget", guest.component)
        assertEquals("com.example.clock", guest.pkg)
        assertEquals("10", guest.profile)
        assertTrue(guest.bound)
        assertFalse(Guest(provider = clock).bound)
    }

    @Test
    fun `a widget takes the cells that its smallest size needs`() {
        assertEquals(Cells(1, 1), Wants(40f, 40f).first(grid))
        // 80 dp fit one cell of 94, the 81st does not: 7 dp stay free on each side.
        assertEquals(1, grid.across(80f))
        assertEquals(2, grid.across(81f))
        assertEquals(Cells(2, 1), Wants(110f, 40f).first(grid))
        assertEquals(Cells(3, 2), Wants(250f, 110f).first(grid))
        assertEquals("never more than the page", Cells(COLS, ROWS), Wants(2000f, 5000f).first(grid))
        assertEquals("nor less than a cell", Cells(1, 1), Wants(0f, -3f).first(grid))
        assertEquals(Cells(1, 1), Wants(Float.NaN, 40f).first(CellGrid(0f, 0f, 7f, COLS, ROWS)))
    }

    @Test
    fun `the cells it asks for are taken when it asks for both and they fit`() {
        assertEquals(Cells(4, 2), Wants(110f, 40f, cellsW = 4, cellsH = 2).first(grid))
        assertEquals("one alone says nothing", Cells(2, 1), Wants(110f, 40f, cellsW = 4).first(grid))
        assertEquals("more than this Home has", Cells(2, 1), Wants(110f, 40f, cellsW = 5, cellsH = 2).first(grid))
        assertEquals("more than it lets itself be stretched", Cells(2, 1), Wants(110f, 40f, cellsW = 4, cellsH = 1, maxResizeW = 200f).first(grid))
    }

    @Test
    fun `it has room for what it shows`() {
        assertEquals(174f, grid.width(2), 0.01f)
        assertEquals(96f, grid.height(1), 0.01f)
        assertTrue(CellGrid(5f, 5f, 7f, COLS, ROWS).width(1) > 0f)
    }

    @Test
    fun `it is resized only the ways it says, and within what it says`() {
        val fixed = Wants(110f, 40f)
        assertEquals(2..2, fixed.widths(2, grid))
        assertEquals(1..1, fixed.heights(1, grid))

        val wide = Wants(110f, 40f, resize = 1)
        assertEquals("down to what it starts with, up to the page", 2..COLS, wide.widths(2, grid))
        assertEquals(1..1, wide.heights(1, grid))

        val both = Wants(180f, 110f, resize = 3, minResizeW = 60f, minResizeH = 50f, maxResizeW = 250f, maxResizeH = 400f)
        assertEquals(Cells(3, 2), both.first(grid))
        assertEquals(1..3, both.widths(3, grid))
        assertEquals(1..4, both.heights(2, grid))
    }

    @Test
    fun `a limit on the wrong side of its first size is not a limit`() {
        val odd = Wants(110f, 40f, resize = 3, minResizeW = 300f, maxResizeH = 10f)
        assertEquals(2..COLS, odd.widths(2, grid))
        assertEquals(1..1, odd.heights(1, grid))
    }

    @Test
    fun `the size it has on the Home is always one of those it can have`() {
        val small = Wants(110f, 40f, resize = 3, maxResizeW = 120f, maxResizeH = 50f)
        assertEquals(2..2, small.widths(2, grid))
        assertEquals("saved larger by a Home with other cells", 2..4, small.widths(4, grid))
        assertEquals(1..3, small.heights(3, grid))
        val large = Wants(250f, 220f, resize = 3)
        assertEquals(1..COLS, large.widths(1, grid))
        assertEquals(1..ROWS, large.heights(1, grid))
    }

    @Test
    fun `resizing is offered only where there is another size to give`() {
        assertFalse("it says nothing of it", Wants(110f, 40f).resizable(Cells(2, 1), grid))
        assertTrue(Wants(110f, 40f, resize = 1).resizable(Cells(2, 1), grid))
        val small = Wants(110f, 40f, resize = 3, maxResizeW = 120f, maxResizeH = 50f)
        assertFalse("what it allows makes no other cell here", small.resizable(Cells(2, 1), grid))
        assertTrue("saved larger, it can come back", small.resizable(Cells(4, 1), grid))
    }

    @Test
    fun `the ids that nothing uses are given back`() {
        assertEquals(listOf(4, 9), leftover(kept = listOf(3, 4, 5, 9), used = setOf(3, 8), waiting = setOf(5)))
        assertEquals(emptyList<Int>(), leftover(emptyList(), setOf(1), emptySet()))
        assertEquals("0 is no widget", listOf(2), leftover(listOf(0, 2), emptySet(), emptySet()))
    }

    @Test
    fun `the Home knows the ids on it`() {
        val layout = HomeLayout().add(app("a")).add(guest("g", 12)).add(guest("h", 0)).add(guest("i", 15))
        assertEquals(setOf(12, 15), layout.guests)
        assertEquals(emptySet<Int>(), HomeLayout().guests)
    }

    @Test
    fun `a widget that Android no longer has keeps its place and waits`() {
        val layout = HomeLayout().add(app("a")).add(guest("g", 12)).add(guest("h", 13, w = 4, h = 2))
        val now = layout.unbound { it.id == 13 }
        assertEquals(layout.tiles.map { it.copy(guest = null) }, now.tiles.map { it.copy(guest = null) })
        assertEquals(Guest(12, clock), now.tiles[1].guest)
        assertEquals(Guest(0, clock), now.tiles[2].guest)
        assertSame("nothing lost, nothing written", layout, layout.unbound { false })
    }

    @Test
    fun `no two tiles show the same widget of Android`() {
        val layout = HomeLayout().add(guest("g", 12)).add(guest("h", 12)).unbound { false }
        assertEquals(listOf(12, 0), layout.tiles.map { it.guest?.id })
    }

    @Test
    fun `an id that Android has for another app is lost only by the tile that is wrong about it`() {
        // A Home restored from another phone: there 12 was the calendar, here it is the clock.
        val calendar = "com.example.calendar/.Month#0"
        val layout = HomeLayout().add(guest("old", 12, provider = calendar)).add(guest("g", 12)).add(guest("h", 13, provider = calendar))
        val now = layout.unbound { it.id == 12 && it.provider != clock }
        assertEquals(listOf(0, 12, 13), now.tiles.map { it.guest?.id })
        assertEquals("it still says what to put back", calendar, now.tiles[0].guest?.provider)
    }

    @Test
    fun `a widget is lost when Android has its id for nothing, or for another app`() {
        val guest = Guest(13, clock)
        assertFalse(guest.lost(clock) { false })
        assertTrue(guest.lost("com.example.notes/.Widget#0") { false })
        assertTrue(guest.lost(null) { false })
    }

    @Test
    fun `while Android may still say of it, a widget is not lost`() {
        // The profile it belongs to is still closed, or the phone is in safe mode.
        assertFalse(Guest(13, clock).lost(null) { true })
        // What Android does say counts, whatever else.
        assertTrue(Guest(13, clock).lost("com.example.notes/.Widget#0") { true })
        var asked = false
        assertFalse(Guest(13, clock).lost(clock) { asked = true; true })
        assertFalse(asked)
    }

    @Test
    fun `a widget put back takes the new id`() {
        val layout = HomeLayout().add(guest("g", 0)).add(guest("h", 0)).add(app("a"))
        val now = layout.rebound("h", 21)
        assertEquals(listOf(0, 21, null), now.tiles.map { it.guest?.id })
        assertEquals(layout, layout.rebound("a", 21))
        assertEquals(layout, layout.rebound("nobody", 21))
    }

    @Test
    fun `a resized widget stays where it is and makes room`() {
        var layout = HomeLayout().add(guest("g", 12))
        repeat(6) { layout = layout.add(app("a$it")) }
        val now = layout.resized("g", 4, 2)
        val tile = now.tiles.first { it.id == "g" }
        assertEquals(listOf(0, 0, 0, 4, 2), listOf(tile.page, tile.col, tile.row, tile.w, tile.h))
        for (one in now.tiles) {
            assertTrue("$one overlaps", now.tiles.none { it.id != one.id && it.covers(one.page, one.col, one.row, one.w, one.h) })
        }
        assertEquals(layout.tiles.size, now.tiles.size)
        assertEquals("larger than the page", COLS to ROWS, now.resized("g", 9, 9).tiles.first { it.id == "g" }.let { it.w to it.h })
        assertEquals("at the edge it moves in", 2, layout.put(tile.copy(w = 2, h = 1), 0, 2, 0).resized("g", 2, 2).tiles.first { it.id == "g" }.col)
        assertEquals(layout, layout.resized("nobody", 2, 2))
    }

    @Test
    fun `a waiting widget goes away with its app, and its page with it`() {
        val layout = HomeLayout(
            tiles = listOf(
                guest("g", 12).copy(page = 0),
                guest("h", 0, provider = "gone.app/.Widget#0").copy(page = 1),
                guest("i", 0).copy(page = 2),
                guest("j", 5, provider = "gone.app/.Widget#0").copy(page = 2, row = 2),
            ),
        )
        val now = layout.withoutGuests { it.pkg == "gone.app" }
        assertEquals("the one that Android still has stays: Android says when it goes", listOf("g", "i", "j"), now.tiles.map { it.id })
        assertEquals(listOf(0, 1, 1), now.tiles.map { it.page })
        assertSame(layout, layout.withoutGuests { false })
    }

    /** A picture of 100 points: [some] of them in a colour, the others air. */
    private fun picture(some: Int, colour: Int, others: Int = 0) = IntArray(100) { if (it < some) colour else others }

    @Test
    fun `a picture drawn in white is lost on a light panel, and one drawn in black on a dark one`() {
        val white = toneOf(picture(8, 0xFFFFFFFF.toInt()))
        assertEquals(0.08f, white.cover, 0.001f)
        assertEquals(1f, white.light, 0.001f)
        assertTrue(white.lostOn(darkPanels = false))
        assertFalse(white.lostOn(darkPanels = true))
        val black = toneOf(picture(8, 0xFF101010.toInt()))
        assertTrue(black.lostOn(darkPanels = true))
        assertFalse(black.lostOn(darkPanels = false))
        // A colour in between is seen on both.
        val orange = toneOf(picture(8, 0xFFE07020.toInt()))
        assertFalse(orange.lostOn(darkPanels = false))
        assertFalse(orange.lostOn(darkPanels = true))
    }

    @Test
    fun `a picture with a ground of its own is lost nowhere, and neither is an empty one`() {
        val card = toneOf(picture(90, 0xFFFFFFFF.toInt()))
        assertEquals(0.9f, card.cover, 0.001f)
        assertFalse(card.lostOn(darkPanels = false))
        assertFalse(card.lostOn(darkPanels = true))
        val nothing = toneOf(picture(0, 0))
        assertEquals(0f, nothing.cover, 0f)
        assertFalse(nothing.lostOn(darkPanels = false))
        assertFalse(nothing.lostOn(darkPanels = true))
        assertFalse(toneOf(IntArray(0)).lostOn(darkPanels = false))
    }

    @Test
    fun `the shadow around white lines doesn't make them dark, and a white veil is still white`() {
        // Lines on 6 points in a hundred, and a fifth of a black shadow on twice as many around them.
        val shadowed = toneOf(IntArray(100) { if (it < 6) 0xFFFFFFFF.toInt() else if (it < 18) 0x33000000 else 0 })
        assertEquals(0.084f, shadowed.cover, 0.001f)
        assertTrue("it is ${shadowed.light}", shadowed.light > 0.9f)
        assertTrue(shadowed.lostOn(darkPanels = false))
        val veil = toneOf(picture(100, 0x4DFFFFFF))
        assertEquals(0.3f, veil.cover, 0.01f)
        assertTrue(veil.lostOn(darkPanels = false))
        // White writing on a dark veil is seen on a light panel by its veil.
        val dark = toneOf(picture(5, 0xFFFFFFFF.toInt(), others = 0x66000000))
        assertFalse(dark.lostOn(darkPanels = false))
    }

    @Test
    fun `a widget of another app is not an app that went away`() {
        val layout = HomeLayout().add(app("a")).add(guest("g", 12)).add(Tile(id = "w", widget = WidgetSpec()))
        assertEquals(listOf("g", "w"), layout.without { true }.tiles.map { it.id })
        assertEquals(layout, layout.following(listOf("app.a/.Main#0")))
    }

    @Test
    fun `the Home is read as it was written before there were widgets of other apps`() {
        val old = """{"theme":"monokai","home":{"tiles":[{"id":"a","app":"app.a/.Main#0","col":1},{"id":"w","widget":{"w":2,"h":2},"page":1,"w":2,"h":2}],"dock":["app.b/.Main#0"]},"ready":true}"""
        val reading = readSettings(old)
        assertTrue(reading.whole)
        assertEquals(2, reading.settings.home.tiles.size)
        assertTrue(reading.settings.home.tiles.all { it.guest == null })
        assertEquals(emptySet<Int>(), reading.settings.home.guests)
        val text = GlassJson.encodeToString(Settings.serializer(), reading.settings)
        assertFalse("nothing new is written for them", "guest" in text)
    }

    @Test
    fun `a widget of another app is read as it was written`() {
        val settings = Settings(home = HomeLayout().add(guest("g", 12, w = 3, h = 2)).add(guest("h", 0)), ready = true)
        val reading = readSettings(GlassJson.encodeToString(Settings.serializer(), settings))
        assertTrue(reading.whole)
        assertEquals(settings, reading.settings)
    }

    @Test
    fun `a widget whose id can't be read waits to be put back, and one without its app is lost alone`() {
        val text = """{"home":{"tiles":[
            {"id":"a","app":"app.a/.Main#0"},
            {"id":"g","guest":{"id":"twelve","provider":"$clock"},"col":1,"w":2},
            {"id":"h","guest":{"id":13},"row":1},
            {"id":"i","guest":{"id":14,"provider":"$clock","new":{"x":1}},"row":2,"w":2}
        ]},"ready":true,"names":3}"""
        val reading = readSettings(text)
        assertFalse(reading.whole)
        val tiles = reading.settings.home.tiles
        assertEquals(listOf("a", "g", "i"), tiles.map { it.id })
        assertEquals(Guest(0, clock), tiles[1].guest)
        assertEquals(2, tiles[1].w)
        assertEquals(Guest(14, clock), tiles[2].guest)
        assertNull(tiles[0].guest)
        assertTrue(reading.settings.ready)
    }
}
