package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.contrast
import io.github.sirionero.myglass.guest.Backing
import io.github.sirionero.myglass.guest.Bounds
import io.github.sirionero.myglass.guest.Cells
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Looks
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.guest.Tone
import io.github.sirionero.myglass.guest.Wants
import io.github.sirionero.myglass.guest.backing
import io.github.sirionero.myglass.guest.groundIn
import io.github.sirionero.myglass.guest.guestRound
import io.github.sirionero.myglass.guest.leastSaid
import io.github.sirionero.myglass.guest.leftover
import io.github.sirionero.myglass.guest.lost
import io.github.sirionero.myglass.guest.providerKey
import io.github.sirionero.myglass.guest.toneOf
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.sizes
import io.github.sirionero.myglass.home.stretches
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.luminance
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.roundIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The measure of the Home when nobody has chosen another. */
private val COLS = Shape().cols
private val ROWS = Shape().rows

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
    fun `one of a single cell is as round as the torch beside it, and a larger one as any other pane`() {
        fun round(w: Int, h: Int) = guestRound(grid.width(w), grid.height(h))
        val torch = GlassJson.decodeFromString<WidgetSpec>(File("src/main/assets/widgets/9-torch.json").readText())
        assertEquals(torch.base.roundIn(grid.width(1)), round(1, 1), 0f)
        assertEquals(30f, round(2, 2), 0f)
        assertEquals(30f, round(4, 2), 0f)
        assertEquals("a quarter of its height", 24f, round(4, 1), 0f)
        // In the densest grid one cell is 48 dp wide: it is still a tile, and not a disc.
        assertEquals(12f, guestRound(48f, 72f), 0f)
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
    fun `one that can be as low as anyone likes goes down to a cell`() {
        // As a player that says so, with 0 dp, on a phone of 420: it was held at two cells, as if it had said nothing.
        val player = Wants(180f, 100f, resize = 3, minResizeW = leastSaid(473, 2.625f), minResizeH = leastSaid(0, 2.625f))
        assertEquals(Cells(3, 2), player.first(grid))
        assertEquals(1..ROWS, player.heights(2, grid))
        assertEquals("its width stays as it says", 3..COLS, player.widths(3, grid))
        assertEquals("nothing said", 2..ROWS, player.copy(minResizeH = 0f).heights(2, grid))
        // One cell is then a size that it can ask to begin with too.
        assertEquals(Cells(4, 1), player.copy(cellsW = 4, cellsH = 1).first(grid))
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
        fun Wants?.resizable(w: Int, h: Int): Boolean {
            val tile = Tile("g", guest = Guest(7, "a.widgets/.Clock"), w = w, h = h)
            val sizes = tile.sizes(grid, this) ?: return false
            return HomeLayout(listOf(tile)).stretches(tile, sizes)
        }
        assertFalse("it says nothing of it", Wants(110f, 40f).resizable(2, 1))
        assertTrue(Wants(110f, 40f, resize = 1).resizable(2, 1))
        val small = Wants(110f, 40f, resize = 3, maxResizeW = 120f, maxResizeH = 50f)
        assertFalse("what it allows makes no other cell here", small.resizable(2, 1))
        assertTrue("saved larger, it can come back", small.resizable(4, 1))
        assertFalse("nothing is known of it now", null.resizable(2, 1))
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

    /** The tone of a widget drawn here with letters: White, blacK, Yellow, Orange, Grey, a dark Navy, and dots for air. */
    private fun drawn(vararg rows: String): Tone {
        val colours = mapOf(
            '.' to 0, 'w' to 0xFFFFFFFF.toInt(), 'k' to 0xFF1B1B1F.toInt(), 'y' to 0xFFFFC529.toInt(),
            'o' to 0xFFE07020.toInt(), 'g' to 0xFF8C8C8C.toInt(), 'n' to 0xFF20304A.toInt(),
        )
        return toneOf(rows.joinToString("").map { colours.getValue(it) }.toIntArray(), rows[0].length)
    }

    private val whiteLines = drawn(
        "................",
        ".ww..w...ww.www.",
        "..w..w..w.w.w...",
        "..w.....www.ww..",
        "..w..w....w...w.",
        "..w..w....w.ww..",
        "................",
        "................",
    )
    private val blackLines = drawn(
        "................",
        ".kk..k...kk.kkk.",
        "..k..k..k.k.k...",
        "..k.....kkk.kk..",
        "..k..k....k...k.",
        "..k..k....k.kk..",
        "................",
        "................",
    )

    @Test
    fun `white lines are lost on a light wallpaper, and black ones on a dark one`() {
        for (light in listOf(0.6f, 0.75f, 1f)) {
            assertTrue("white on $light", whiteLines.lostOver(light, has = false))
            assertFalse("black on $light", blackLines.lostOver(light, has = false))
        }
        for (dark in listOf(0f, 0.15f, 0.4f)) {
            assertTrue("black on $dark", blackLines.lostOver(dark, has = false))
            assertFalse("white on $dark", whiteLines.lostOver(dark, has = false))
        }
        // In between both are read, as they are on any launcher.
        for (between in listOf(0.45f, 0.55f)) {
            assertFalse("white on $between", whiteLines.lostOver(between, has = false))
            assertFalse("black on $between", blackLines.lostOver(between, has = false))
        }
    }

    @Test
    fun `it is the writing that has to be read, whatever the icon beside it`() {
        val sun = drawn(
            "....................",
            "..yyyy..k.k.k.k.k.k.",
            ".yyyyyy.k.k.k.k.k.k.",
            ".yyyyyy.k.k.k.k.k.k.",
            ".yyyyyy.............",
            ".yyyyyy.............",
            "..yyyy..............",
            "....................",
        )
        assertTrue("there is more sun than writing: ${sun.light}", sun.light > 0.5f)
        assertTrue(sun.lostOver(0.1f, has = false))
        assertFalse(sun.lostOver(0.95f, has = false))
        val cloud = drawn(
            "....................",
            "..nnnn..w.w.w.w.w.w.",
            ".nnnnnn.w.w.w.w.w.w.",
            ".nnnnnn.w.w.w.w.w.w.",
            ".nnnnnn.............",
            ".nnnnnn.............",
            "..nnnn..............",
            "....................",
        )
        assertTrue("and here more cloud: ${cloud.light}", cloud.light < 0.6f)
        assertTrue(cloud.lostOver(0.95f, has = false))
        assertFalse(cloud.lostOver(0.1f, has = false))
        // The shadow around white writing has outlines too, but soft ones.
        val shadowed = toneOf(IntArray(64) { if (it % 8 == 3) 0xFFFFFFFF.toInt() else if (it % 8 in 2..4) 0x40000000 else 0 }, 8)
        assertTrue("they are ${shadowed.lines}", shadowed.lostOver(0.95f, has = false))
    }

    @Test
    fun `a widget with a ground of its own is lost on no wallpaper, and neither is one in a colour or an empty one`() {
        val card = toneOf(picture(90, 0xFFFFFFFF.toInt()))
        val orange = drawn("........", ".oo..oo.", ".oo..oo.", "........")
        val grey = drawn("........", ".gg..gg.", ".gg..gg.", "........")
        val nothing = toneOf(IntArray(64), 8)
        for (ground in listOf(0f, 0.3f, 0.6f, 1f)) for (has in listOf(true, false)) {
            assertFalse("a white card on $ground", card.lostOver(ground, has))
            assertFalse("orange on $ground", orange.lostOver(ground, has))
            assertFalse("grey on $ground", grey.lostOver(ground, has))
            assertFalse("nothing on $ground", nothing.lostOver(ground, has))
        }
    }

    @Test
    fun `a pane that is there stays, though in the room inside it the widget is fuller`() {
        // Half of it is there: too much for a pane to come, not enough for the one that is there to go.
        val half = toneOf(picture(50, 0xFFFFFFFF.toInt()))
        assertFalse(half.lostOver(0.95f, has = false))
        assertTrue(half.lostOver(0.95f, has = true))
        assertFalse("not where it would be seen without", half.lostOver(0.2f, has = true))
        assertFalse("nor with a ground of its own", toneOf(picture(70, 0xFFFFFFFF.toInt())).lostOver(0.95f, has = true))
    }

    @Test
    fun `white lines get the darker of the two colours of a theme, and black ones the lighter`() {
        // A light theme writes in black on white glass, and a dark one in white on black glass.
        assertTrue(backing(whiteLines, ground = 0.9f, glass = 1f, ink = 0.1f, thin = 0.3f).inked)
        assertFalse(backing(blackLines, ground = 0.9f, glass = 1f, ink = 0.1f, thin = 0.3f).inked)
        assertFalse(backing(whiteLines, ground = 0.1f, glass = 0.2f, ink = 0.97f, thin = 0.3f).inked)
        assertTrue(backing(blackLines, ground = 0.1f, glass = 0.2f, ink = 0.97f, thin = 0.3f).inked)
    }

    @Test
    fun `a pane hides more of the wallpaper than the others only where the widget would be lost`() {
        for (step in 0..20) {
            val ground = step / 20f
            for (lines in listOf(whiteLines, blackLines)) for ((glass, ink) in listOf(1f to 0.1f, 0.27f to 0.97f)) {
                val cover = backing(lines, ground, glass, ink, thin = 0.3f).cover
                if (lines.lostOver(ground, has = true)) assertTrue("$cover on $ground", cover > 0.7f && cover < 0.9f)
                else assertEquals("on $ground", 0.3f, cover, 0f)
            }
        }
        assertEquals("a theme that hides still more", 0.95f, backing(whiteLines, 1f, 0.2f, 0.97f, thin = 0.95f).cover, 0f)
    }

    @Test
    fun `under white lines a pane covers no more than it takes to read them on the whitest wallpaper`() {
        fun cover(dark: Float) = backing(whiteLines, ground = 1f, glass = 1f, ink = dark, thin = 0.2f).cover
        // The darker the pane, the less: black asks for the least there is, and a grey for all of it.
        assertEquals(0.72f, cover(0f), 0f)
        assertEquals(0.85f, cover(0.4f), 0f)
        val covers = (0..8).map { cover(it / 20f) }
        assertEquals(covers.sorted(), covers)
        for (dark in listOf(0f, 0.1f, 0.2f, 0.25f)) assertTrue("$dark", contrast(1f, 1f - (1f - dark) * cover(dark)) >= 6f)
    }

    @Test
    fun `a pane put by hand behind a widget that is seen as it is is the theme's`() {
        val theme = Backing(inked = false, cover = 0.3f)
        val card = toneOf(picture(90, 0xFFFFFFFF.toInt()))
        val orange = drawn("........", ".oo..oo.", ".oo..oo.", "........")
        for (ground in listOf(0f, 0.5f, 1f)) for ((glass, ink) in listOf(1f to 0.1f, 0.2f to 0.97f)) {
            assertEquals(theme, backing(card, ground, glass, ink, 0.3f))
            assertEquals(theme, backing(orange, ground, glass, ink, 0.3f))
            assertEquals("one that can't be looked at", theme, backing(null, ground, glass, ink, 0.3f))
        }
        assertEquals("white lines on a dark theme", theme, backing(whiteLines, 0.2f, 0.2f, 0.97f, 0.3f))
        assertEquals("black lines on a light one", theme, backing(blackLines, 0.9f, 1f, 0.1f, 0.3f))
    }

    @Test
    fun `on a turned Home a pane put by hand is the veil that all that is glass there is`() {
        // A light theme over a dark photo: its own glass has become a sheet, and its veil is dark.
        fun pane(lines: Tone?, ground: Float = 0.2f) = backing(lines, ground, glass = 1f, ink = 0.1f, thin = 0.92f, veil = 0.35f)
        val veil = Backing(inked = true, cover = 0.35f)
        assertEquals(veil, pane(whiteLines))
        assertEquals("a widget with a ground of its own", veil, pane(toneOf(picture(90, 0xFFFFFFFF.toInt()))))
        assertEquals("one that can't be looked at", veil, pane(null))
        // Black lines are lost there, and only the glass of the theme shows them.
        assertEquals(Backing(inked = false, cover = 0.92f), pane(blackLines))
        // Under one that is lost the veil covers as much as it always did there.
        assertEquals(backing(whiteLines, 0.9f, 1f, 0.1f, thin = 0.3f), pane(whiteLines, ground = 0.9f))
    }

    @Test
    fun `on every theme the pane makes a widget seen that was lost, on any wallpaper`() {
        val files = File("src/main/assets/themes").listFiles().orEmpty().filter { it.extension == "json" }
        assertTrue(files.isNotEmpty())
        for (file in files) {
            val theme = GlassJson.decodeFromString(GlassTheme.serializer(), file.readText())
            val glass = luminance(hexToArgb(theme.glass.tint)!!)
            val ink = luminance(hexToArgb(theme.ink)!!)
            for (lines in listOf(whiteLines, blackLines)) for (step in 0..20) {
                val ground = step / 20f
                if (!lines.lostOver(ground, has = false)) continue
                val pane = backing(lines, ground, glass, ink, theme.glass.cover)
                val under = ground + ((if (pane.inked) ink else glass) - ground) * pane.cover
                val what = "${theme.id}: lines of ${lines.lines} on $ground, and on $under with the pane"
                assertFalse(what, lines.lostOver(under, has = true))
                // As far as black writing is from white glass, or nearly: seen is not enough, it has to be read.
                assertTrue(what, kotlin.math.abs(lines.lines - under) > 0.55f)
            }
        }
    }

    /** The tone of a widget this [high], painted point by point on as many of them as a real one is looked at in. */
    private fun painted(high: Float, colour: (Int, Int) -> Int) = toneOf(IntArray(144 * 96) { colour(it % 144, it / 144) }, 144, high)

    /**
     * An agenda of four cells by two with all its rows full: its date is in [ink] on nothing, thin letters between two points, and
     * the rows under it, written in grey, have this [ground]. The last points of the first 40 dp are already of the first row.
     */
    private fun agenda(ink: Int, ground: Int, along: IntRange = 3..60, letters: (Int) -> Boolean = { it % 3 == 0 }) = painted(216f) { x, y ->
        when {
            y >= 14 -> if ((y - 14) % 10 in 3..6 && x in 20..80 && x % 3 == 0) 0xFF606060.toInt() else ground
            y in 4..8 && x in along && letters(x) -> ink
            else -> 0
        }
    }

    private val halfWhite = 0x80FFFFFF.toInt()
    private val halfBlack = 0x80101010.toInt()

    @Test
    fun `a header on nothing is lost, whatever the ground of the rows under it`() {
        for (ground in listOf(0xFFFFFFFF, 0xFF6A6E74, 0xFF101010).map { it.toInt() }) {
            val white = agenda(halfWhite, ground)
            assertTrue("taken as a whole it has a ground of its own: ${white.cover}", white.cover > 0.65f)
            assertTrue("white on a light wallpaper", white.lostOver(0.87f, has = false))
            assertFalse("and on a dark one", white.lostOver(0.12f, has = false))
            val black = agenda(halfBlack, ground)
            assertTrue("black on a dark one", black.lostOver(0.12f, has = false))
            assertFalse("and on a light one", black.lostOver(0.87f, has = false))
        }
    }

    @Test
    fun `in the list too a header on nothing is enough to be lost, on a page as light as it is`() {
        for (ground in listOf(0xFFFFFFFF, 0xFF6A6E74, 0x99303030).map { it.toInt() }) {
            val white = agenda(0xFFFFFFFF.toInt(), ground)
            assertTrue("white on a light page", white.lostOn(darkPanels = false))
            assertFalse("and on a dark one", white.lostOn(darkPanels = true))
            val black = agenda(0xFF101010.toInt(), ground)
            assertTrue("black on a dark one", black.lostOn(darkPanels = true))
            assertFalse("and on a light one", black.lostOn(darkPanels = false))
        }
        // The ends of a disc, and the margin of a card with its shadow in it, are not something to read.
        val disc = painted(101f) { x, y -> if (kotlin.math.hypot((x - 71.5) * 80 / 144, (y - 47.5) * 101 / 96) < 40) 0xFFFFFFFF.toInt() else 0 }
        val card = painted(216f) { x, y -> if (x in 4..139 && y in 4..84) 0xFFFFFFFF.toInt() else if (y in 85..88) 0x26000000 else 0 }
        for ((what, tone) in listOf("a disc" to disc, "a card" to card)) for (dark in listOf(true, false)) assertFalse(what, tone.lostOn(dark))
    }

    @Test
    fun `the pane of a widget lost in part is the one that shows that part`() {
        val white = agenda(halfWhite, 0xFFFFFFFF.toInt())
        // A light theme: its own pane would be white, under white writing.
        val pane = backing(white, ground = 0.87f, glass = 1f, ink = 0.1f, thin = 0.3f)
        assertTrue(pane.inked)
        assertTrue("it hides ${pane.cover}", pane.cover > 0.7f)
        assertEquals("as behind one that is all white lines", backing(whiteLines, 0.87f, 1f, 0.1f, 0.3f), pane)
        // A dark one, over a photo of the day: there it is the glass that is dark.
        assertFalse(backing(white, 0.87f, glass = 0.2f, ink = 0.97f, thin = 0.3f).inked)
        // Where nothing of it is lost a pane put by hand is as it was, that of the theme.
        assertEquals(Backing(inked = false, cover = 0.3f), backing(white, 0.12f, 0.2f, 0.97f, 0.3f))
        assertTrue(backing(agenda(halfBlack, 0xFF101010.toInt()), 0.12f, glass = 0.2f, ink = 0.97f, thin = 0.3f).inked)
    }

    @Test
    fun `the pane that has come for a header stays when there is less of its lines to see`() {
        // In the room inside the pane the same letters are drawn smaller: here some are one with the next.
        val white = agenda(halfWhite, 0xFFFFFFFF.toInt()) { it % 12 < 9 }
        assertFalse("no pane comes for it", white.lostOver(0.87f, has = false))
        assertTrue("and one that is there doesn't go", white.lostOver(0.87f, has = true))
        assertTrue("nor does it change colour", backing(white, 0.87f, 1f, 0.1f, 0.3f).inked)
        assertFalse("where it would be seen without it goes", white.lostOver(0.12f, has = true))
    }

    @Test
    fun `rows that begin halfway through a row of points take nothing from the header over them`() {
        // An agenda as high as a page: a row of points is 7 dp of it, its letters are a quarter there, and half of the sixth is grey.
        val high = painted(677f) { x, y -> if (y >= 5) if (y == 5) 0x4D303030 else 0x99303030.toInt() else if (y in 1..3 && x in 3..60 && x % 3 == 0) 0x40FFFFFF else 0 }
        assertTrue("white on a light wallpaper", high.lostOver(0.87f, has = false))
        assertFalse("and on a dark one", high.lostOver(0.12f, has = false))
    }

    @Test
    fun `a header in capitals from side to side is written, and is not a ground`() {
        // Half of its rows of points is there, as of a ground: of thick letters, and of a few thicker still.
        for (thick in 1..3) {
            val wide = agenda(0xFFFFFFFF.toInt(), 0xFF303030.toInt(), 1..142) { it % (2 * thick) < thick }
            assertTrue("white on a light wallpaper", wide.lostOver(0.87f, has = false))
            assertFalse("and on a dark one", wide.lostOver(0.12f, has = false))
            assertTrue("nor is it one in the list", wide.lostOn(darkPanels = false))
        }
        val veil = agenda(0x99FFFFFF.toInt(), 0xFF303030.toInt(), 1..142) { true }
        assertFalse("one that is a veil under nothing has nothing to read", veil.lostOver(0.87f, has = false))
    }

    @Test
    fun `a white header over a few dark rows is white, though the ends of the rows are most of its outlines`() {
        for (rows in 1..6) {
            val dark = painted(446f) { x, y ->
                if (y in 2..4 && x in 3..60 && x % 3 == 0) 0xFFFFFFFF.toInt() else if (y >= 9 && (y - 9) / 9 < rows && (y - 9) % 9 < 7) 0xFF1B1B1F.toInt() else 0
            }
            for (has in listOf(true, false)) {
                assertFalse("$rows rows, on a dark wallpaper", dark.lostOver(0.12f, has))
                assertTrue("$rows rows, on a light one", dark.lostOver(0.87f, has))
            }
            // Put by hand the pane is the one it is read on: the glass of a dark theme, and the veil that a light one has there.
            assertEquals(Backing(inked = false, cover = 0.3f), backing(dark, 0.12f, glass = 0.2f, ink = 0.97f, thin = 0.3f))
            assertEquals(Backing(inked = true, cover = 0.35f), backing(dark, 0.12f, glass = 1f, ink = 0.1f, thin = 0.92f, veil = 0.35f))
            assertTrue(backing(dark, 0.87f, glass = 1f, ink = 0.1f, thin = 0.3f).inked)
        }
    }

    @Test
    fun `where a ground ends there is nothing to read`() {
        // A white disc in a cell, and a card with its shadow under it, higher than the card needs.
        val disc = painted(101f) { x, y -> if (kotlin.math.hypot((x - 71.5) * 80 / 144, (y - 47.5) * 101 / 96) < 37.5) 0xFFFFFFFF.toInt() else 0 }
        val card = painted(216f) { x, y -> if (x !in 4..139 || y < 4) 0 else if (y < 60) 0xFFFFFFFF.toInt() else (listOf(0x4D, 0x26, 0x0D).getOrNull(y - 60) ?: 0) shl 24 }
        val high = painted(907f) { x, y -> if (x in 4..139 && y in 1..60) 0xFF101010.toInt() else 0 }
        for (ground in listOf(0f, 0.12f, 0.3f, 0.6f, 0.87f, 1f)) for ((what, tone) in listOf("a disc" to disc, "a card" to card, "a dark one" to high)) {
            assertFalse("$what on $ground", tone.lostOver(ground, has = false))
        }
        assertFalse("a pane put by hand behind the disc is not for its ends", disc.lostOver(0.12f, has = true))
    }

    @Test
    fun `a widget that is a card by itself goes as far as its pane does, whatever it leaves empty`() {
        for (ground in listOf(0xFFFFFFFF, 0xFF6A6E74, 0x99303030).map { it.toInt() }) {
            assertTrue("an agenda with all its rows full", agenda(halfWhite, ground).card(isOne = false))
            // As high as a page, a row of points is 7 dp of it: from a day with one appointment, and nothing under it, to a full one.
            for (rows in 6..90 step 6) {
                val some = painted(677f) { x, y -> if (y in 5 until 5 + rows) ground else if (y in 1..3 && x in 3..60 && x % 3 == 0) halfWhite else 0 }
                assertTrue("$rows rows of points of 96", some.card(isOne = false))
            }
        }
        // With a margin of its own, as the widgets of an older Android have it, and with round corners.
        val inside = painted(216f) { x, y -> if (x in 4..139 && y in 4..91) 0xFFFFFFFF.toInt() else 0 }
        assertTrue(inside.card(isOne = false))
        // What is written on nothing needs room around it on a pane, and so do an icon with its name and a disc.
        val clock = painted(216f) { x, y -> if (y in 20..60 && x in 10..130 && x % 6 < 3) 0xFFFFFFFF.toInt() else 0 }
        val icon = painted(101f) { x, y -> if (y in 10..60 && x in 30..110 || y in 74..84 && x in 10..134 && x % 3 == 0) 0xFFFFFFFF.toInt() else 0 }
        val disc = painted(101f) { x, y -> if (kotlin.math.hypot((x - 71.5) * 80 / 144, (y - 47.5) * 101 / 96) < 37.5) 0xFFFFFFFF.toInt() else 0 }
        val line = painted(216f) { x, y -> if (y == 50 || y in 20..40 && x in 10..90 && x % 3 == 0) 0xFFFFFFFF.toInt() else 0 }
        for ((what, tone) in listOf("a clock" to clock, "an icon" to icon, "a disc" to disc, "a text over a thin line" to line, "nothing" to painted(216f) { _, _ -> 0 })) {
            assertFalse(what, tone.card(isOne = false))
            assertFalse("$what, with a pane", tone.card(isOne = true))
        }
        assertFalse("one that isn't a widget", toneOf(picture(90, 0xFFFFFFFF.toInt())).card(isOne = false))
    }

    /** A picture [across] points wide, painted point by point. */
    private fun points(across: Int, down: Int, colour: (Int, Int) -> Int) = IntArray(across * down) { colour(it % across, it / across) }

    @Test
    fun `the corners of a picture are those of the ground in it`() {
        val white = 0xFFFFFFFF.toInt()
        assertEquals("all of it", Bounds(0, 0, 60, 40), groundIn(points(60, 40) { _, _ -> white }, 60))
        // A bar at the bottom of a picture that is empty over it, and one with a margin all round and a shadow under it.
        assertEquals(Bounds(0, 28, 60, 40), groundIn(points(60, 40) { _, y -> if (y >= 28) white else 0 }, 60))
        assertEquals(Bounds(2, 3, 58, 30), groundIn(points(60, 40) { x, y -> if (x in 2..57 && y in 3..29) white else if (y in 30..33) 0x30000000 else 0 }, 60))
        // What is written over the rows of a list, or under them, is not of their ground; nor is a gap between two of them a hole in it.
        val list = points(60, 40) { x, y -> if (y in 12..20 || y in 23..35) 0x99303030.toInt() else if (y in 2..8 && x in 4..30 && x % 3 == 0 || y == 38 && x % 4 == 0) white else 0 }
        assertEquals(Bounds(0, 12, 60, 36), groundIn(list, 60))
        // Where a card has round corners of its own its first rows are shorter, and are of it.
        val round = points(60, 40) { x, y ->
            val beyond = kotlin.math.hypot((12 - minOf(x + 0.5, 59.5 - x)).coerceAtLeast(0.0), (12 - minOf(y + 0.5, 39.5 - y)).coerceAtLeast(0.0))
            if (beyond <= 12) white else 0
        }
        assertEquals(Bounds(0, 0, 60, 40), groundIn(round, 60))
        assertNull("lines have none", groundIn(points(60, 40) { x, y -> if (y in 10..20 && x % 3 == 0) white else 0 }, 60))
        assertNull(groundIn(points(60, 40) { _, _ -> 0 }, 60))
    }

    @Test
    fun `a widget doesn't go from the edge of its pane to 8 dp in from it, and back`() {
        // In 16 dp less what it writes on nothing is as high as it was, and so is the ground under that, as far as there is room.
        for (high in listOf(54, 62, 84, 101, 216, 677)) for (writing in 4..high / 2 step 6) for (ground in 4..high step 6) {
            fun card(high: Int, isOne: Boolean) = painted(high.toFloat()) { x, y ->
                val down = y * high / 96
                if (down < writing) (if (x in 20..100 && x % 3 == 0) halfWhite else 0) else if (down < writing + ground) 0xFFFFFFFF.toInt() else 0
            }.card(isOne)
            if (card(high - 16, isOne = false) && !card(high, isOne = false)) assertTrue("$high dp high, $writing of writing and $ground of ground", card(high, isOne = true))
        }
    }

    /** When a widget is looked at, in milliseconds, if something in it changes at each of these times. */
    private fun looks(changes: Iterable<Long>): List<Long> {
        val looks = Looks()
        val seen = mutableListOf<Long>()
        for (at in changes) {
            // One look is on its way already: it will see this change too.
            if (seen.isNotEmpty() && seen.last() > at) continue
            val look = at + looks.wait(at)
            looks.looked(look)
            seen += look
        }
        return seen
    }

    @Test
    fun `a widget is looked at often while it is new, and then seldom`() {
        val start = 1_000_000L
        // It changes at every frame for ten seconds: a list that fills, or something that moves.
        val new = looks((0L..10_000L step 16).map { start + it }).map { it - start }
        assertEquals("at once", 0L, new.first())
        assertTrue("$new", new.size in 4..6 && new[1] <= 516 && new[2] <= 1532)
        // A clock changes every minute: in a day it is looked at less than every other time.
        val minutes = 24 * 60L
        val clock = looks((0 until minutes).map { start + it * 60_000 })
        assertTrue("${clock.size} looks", clock.size < minutes / 2 + 10)
        assertTrue("${clock.takeLast(3)}", clock.zipWithNext { a, b -> b - a }.takeLast(100).all { it >= 120_000 })
    }

    @Test
    fun `after a long quiet a widget that changes twice in a row is seen as it is in the end`() {
        val start = 1_000_000L
        val before = (0 until 60L).map { start + it * 60_000 }
        val later = before.last() + 600_000
        // A song starts: first the buttons, and then its cover.
        val looks = looks(before + listOf(later, later + 300)).filter { it >= later }
        assertEquals(listOf(later, later + 500), looks)
        // On a phone that has just been turned on too.
        assertEquals(listOf(0L, 500L), looks(listOf(0L, 300L)))
    }

    @Test
    fun `a widget that looks another way each time its pane comes or goes does not make it blink`() {
        // Each look changes the room it has, and that is a change in it.
        val looks = Looks()
        var now = 1_000_000L
        var blinks = 0
        val end = now + 3_600_000
        while (now < end) {
            now += looks.wait(now)
            looks.looked(now)
            now += 16
            blinks++
        }
        assertTrue("$blinks in an hour", blinks < 40)
    }

    @Test
    fun `the menu adds the pane or takes it away, and what the Home would do is left to the Home`() {
        // Where the widget is lost the Home has put a pane behind it.
        assertTrue(Panel.Auto.shows(lost = true))
        assertEquals(Panel.Off, Panel.Auto.turned(lost = true))
        assertEquals(Panel.Auto, Panel.Off.turned(lost = true))
        // Where it is seen there is none.
        assertFalse(Panel.Auto.shows(lost = false))
        assertEquals(Panel.On, Panel.Auto.turned(lost = false))
        assertEquals(Panel.Auto, Panel.On.turned(lost = false))
        for (lost in listOf(true, false)) {
            assertTrue(Panel.On.shows(lost))
            assertFalse(Panel.Off.shows(lost))
            for (panel in Panel.entries) {
                assertEquals("a touch always does what it says", !panel.shows(lost), panel.turned(lost).shows(lost))
            }
        }
    }

    @Test
    fun `the menu speaks of a pane where it is of use, and wherever there is one or somebody has chosen`() {
        fun covering(cover: Float) = Tone(cover, 0.9f, 0.9f)
        // Of 17 widgets of real apps these are the two that leave most of their tile free, and two with a ground of their own.
        for (cover in listOf(0.54f, 0.63f)) assertTrue("$cover", Panel.Auto.offered(false, covering(cover)))
        for (cover in listOf(0.66f, 0.99f)) {
            assertFalse("$cover", Panel.Auto.offered(false, covering(cover)))
            assertTrue("$cover: the Home has put it there by itself", Panel.Auto.offered(true, covering(cover)))
            assertTrue("$cover: it is there, and can be taken away", Panel.On.offered(false, covering(cover)))
            assertTrue("$cover: it was taken away, and can come back", Panel.Off.offered(false, covering(cover)))
        }
        assertTrue("nobody knows what it is like", Panel.Auto.offered(false, null))
    }

    @Test
    fun `the pane is chosen for one widget, and stays with it`() {
        val layout = HomeLayout().add(guest("g", 12)).add(guest("h", 13)).add(app("a"))
        val now = layout.panelled("h", Panel.On)
        assertEquals(listOf(Panel.Auto, Panel.On, null), now.tiles.map { it.guest?.panel })
        assertEquals(layout, now.panelled("h", Panel.Auto))
        assertEquals("an app has none", layout, layout.panelled("a", Panel.On))
        assertEquals(layout, layout.panelled("nobody", Panel.On))
        // Android gives another id to a widget put back: the choice is of the tile.
        assertEquals(Panel.On, now.rebound("h", 21).tiles[1].guest?.panel)
        assertEquals(Panel.On, now.resized("h", 3, 2).tiles.first { it.id == "h" }.guest?.panel)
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
    fun `a widget is read as it was written before it could have a pane, and the choice as it is written now`() {
        val old = """{"home":{"tiles":[{"id":"g","guest":{"id":12,"provider":"$clock"},"w":2}]},"ready":true}"""
        val before = readSettings(old)
        assertTrue(before.whole)
        assertEquals(Guest(12, clock, Panel.Auto), before.settings.home.tiles[0].guest)
        fun written(settings: Settings) = GlassJson.encodeToString(Settings.serializer(), settings)
        assertFalse("what is left to the Home is not written", "panel" in written(before.settings))
        for (panel in Panel.entries) {
            val settings = before.settings.copy(home = before.settings.home.panelled("g", panel))
            val reading = readSettings(written(settings))
            assertTrue(reading.whole)
            assertEquals(settings, reading.settings)
        }
        // A word that a later myGlass may write: the widget is there, and the pane is left to the Home.
        val later = readSettings(old.replace("\"provider\"", "\"panel\":\"frosted\",\"provider\""))
        assertEquals(Guest(12, clock, Panel.Auto), later.settings.home.tiles[0].guest)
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
