package io.github.sirionero.myglass

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.home.CELL_ROOM
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.Grid
import io.github.sirionero.myglass.home.Grip
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.HomeState
import io.github.sirionero.myglass.home.ICON_SIZES
import io.github.sirionero.myglass.home.Minus
import io.github.sirionero.myglass.home.NAME_GAP
import io.github.sirionero.myglass.home.NAME_STANDS
import io.github.sirionero.myglass.home.Origin
import io.github.sirionero.myglass.home.PAGE_SIDE
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Shown
import io.github.sirionero.myglass.home.SizeFrame
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.cells
import io.github.sirionero.myglass.home.docked
import io.github.sirionero.myglass.home.fit
import io.github.sirionero.myglass.home.largest
import io.github.sirionero.myglass.home.minusesIn
import io.github.sirionero.myglass.home.minusesOn
import io.github.sirionero.myglass.home.openedOf
import io.github.sirionero.myglass.home.picture
import io.github.sirionero.myglass.home.sizes
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The button that takes a tile away from a Home that is being changed: where it is, and which finger means it. */
class MinusTest {
    private val state = HomeState().apply { editing = true }
    private var page: Int? = 0
    private var saved = HomeLayout()
    private var time = 0L
    private val frames = BroadcastFrameClock()

    /** The widgets, by the ids of their tiles, that have nothing behind them. */
    private var nude = emptySet<String>()
    private val frame = SizeFrame(
        state,
        CoroutineScope(Dispatchers.Unconfined + frames),
        saved,
        sizes = { tile, cells -> tile.sizes(cells, null) },
        save = { _, how -> saved = how(saved) },
        page = { page },
        tick = { },
        clock = { time },
    )

    /** All the ways to go from a point, one after another. */
    private val around = List(16) { (it * PI / 8).toFloat().let { way -> Offset(cos(way), sin(way)) } }

    private fun app(at: Int, cols: Int, id: String = "a$at") = Tile(id, app = "$id/.A#0", col = at % cols, row = at / cols)
    private fun widget(id: String, col: Int, row: Int, w: Int, h: Int) = Tile(id, widget = WidgetSpec(w = w, h = h), col = col, row = row, w = w, h = h)

    /** The Home on a screen so [wide] and so [high], where a dp is a pixel, with icons of this [size] and with their [names] or without. */
    private fun lay(home: HomeLayout, wide: Float = 411f, high: Float = 891f, size: Float = 1f, names: Boolean = true): Grid {
        val shape = home.shape
        val fit = fit(wide, high, 28f, 24f, shape, minOf(size, largest(wide, high, 28f, 24f, shape, 14f).size), 14f)
        val grid = Grid(PAGE_SIDE, fit.top, fit.cellW, fit.cellH, fit.dockTop, fit.dockH, fit.icon, CELL_ROOM, shape.cols, fit.dockW, NAME_GAP + 14f, NAME_GAP + 14f * NAME_STANDS)
        saved = home
        frame.measured(home, false, grid, CellGrid(fit.cellW, fit.cellH, CELL_ROOM, shape.cols, shape.rows), 1f, 2.6f)
        frame.arcs(state.editing)
        frame.around(null, home)
        frame.minuses = { grid.minusesOn(page, Shown(home.tiles, home.docked, names), Density(1f)) { it.id in nude } }
        return grid
    }

    /** The Home on the screen after as many frames, 8 milliseconds apart. */
    private fun pass(count: Int = 200) = repeat(count) {
        time += 8_000_000
        frames.sendFrame(time)
    }

    private fun minus(id: String): Minus = frame.minuses().first { it.tile.id == id }

    /** What a finger takes away that comes down [at] this point and stays there. */
    private fun gone(at: Offset): String? = frame.minusAt(at)?.tile?.id

    /** A finger that comes down [at] this point so many milliseconds [after] the last one, and leaves: whether it meant a button, and the app that it took away. */
    private fun tap(at: Offset, after: Long): Pair<Boolean, String?> {
        var gone: String? = null
        time += after * 1_000_000
        assertFalse(frame.take(at))
        assertEquals("who else asks when it came down is told so", time, frame.touched)
        time += 80 * 1_000_000
        return frame.press(at) { gone = it.tile.app } to gone
    }

    @Test
    fun `it is on the corner of what it takes away, whatever that is`() {
        val home = HomeLayout(
            listOf(app(0, 4), widget("w", 0, 1, 2, 2), Tile("f", folder = Folder(listOf("x/.A#0", "y/.A#0")), col = 2, w = 2, h = 2)),
            dock = listOf("d/.A#0", "e/.A#0"),
        )
        for (names in listOf(true, false)) for (size in listOf(0.7f, 1f, 1.3f)) for (bare in listOf(false, true)) {
            nude = if (bare) setOf("w") else emptySet()
            val grid = lay(home, size = size, names = names)
            assertEquals(5, frame.minuses().size)
            for (minus in frame.minuses()) {
                val tile = minus.tile
                val index = home.docked.indexOfFirst { it.id == tile.id }
                val picture = when {
                    tile.widget != null -> grid.cells(tile).deflate(CELL_ROOM)
                    index >= 0 -> grid.picture(tile, grid.docked(index, 2), named = false)
                    else -> grid.picture(tile, grid.cells(tile), names)
                }
                // A little inside that corner: the disc comes 7 dp out of it, as far as a cell leaves room for. On a widget with
                // nothing behind it right on the corner of its box, where there is no edge to lie on.
                val far = minus.at - picture.topLeft
                val inside = if (tile.id in nude) 0f else 4f
                assertEquals("${tile.id} at $size, nude $bare", inside, far.x, 0.01f)
                assertEquals("${tile.id} at $size, nude $bare", inside, far.y, 0.01f)
                assertEquals(if (index >= 0) Origin.Dock else Origin.Page, minus.from)
            }
        }
    }

    @Test
    fun `on a widget with nothing behind it the disc leaves its first letter alone, in every grid`() {
        for ((wide, high) in listOf(360f to 780f, 411f to 891f)) for (cols in Shape.COLS) for (rows in Shape.ROWS) {
            val home = HomeLayout(listOf(widget("one", 0, 0, 1, 1), widget("two", 1, 1, 2, 2), app(cols * 3 + 2, cols)), shape = Shape(cols, rows, 4))
            nude = setOf("one", "two")
            val grid = lay(home, wide, high)
            val which = "$cols by $rows on $wide"
            for (tile in home.tiles.filter { it.widget != null }) {
                val box = grid.cells(tile).deflate(CELL_ROOM)
                val minus = minus(tile.id)
                assertEquals("$which: ${tile.id}", 0f, (minus.at - box.topLeft).getDistance(), 0.01f)
                // The first letter of Oggi with nothing behind it begins 8.8 dp in from there and 9.7 down; the disc is 11 from its middle.
                val air = (box.topLeft + Offset(8.8f, 9.7f) - minus.at).getDistance() - 11f
                assertTrue("$which: ${tile.id} leaves $air dp to its first letter", air >= 2f)
                assertEquals("$which: a finger on it means it", tile.id, gone(minus.at))
                for (way in around) assertEquals("$which: 5 dp from the button of ${tile.id}", tile.id, gone(minus.at + way * 5f))
            }
        }
    }

    @Test
    fun `a finger means it from a little beside it, and not from farther away`() {
        val grid = lay(HomeLayout(listOf(widget("w", 1, 1, 2, 2))))
        val minus = minus("w")
        assertEquals(grid.cells(minus.tile).topLeft + Offset(11f, 11f), minus.at)
        for (way in around) {
            assertEquals("$way", "w", gone(minus.at + way * 23.9f))
            assertNull("$way", gone(minus.at + way * 24.1f))
            // It is for the finger that goes nowhere: the frame has nothing there, and one that goes on lifts the tile.
            assertFalse("$way", frame.take(minus.at + way * 10f))
        }
        state.editing = false
        assertNull("there is none on a Home that is only used", gone(minus.at))
    }

    @Test
    fun `of all that a finger can reach it means the nearest`() {
        // The arc of one is in the corner beside the button of the next one.
        val home = HomeLayout(listOf(widget("one", 0, 0, 1, 1), widget("two", 1, 1, 1, 1)), shape = Shape(6, 8))
        lay(home, 360f, 780f)
        val arc = frame.there(0, home, null, frame.arcs(true)).entries.first { it.key.first.id == "one" }
        assertEquals(Grip.BottomRight, arc.key.second)
        val minus = minus("two")
        for (part in 0..20) {
            val at = arc.value + (minus.at - arc.value) * (part / 20f)
            val taken = frame.take(at)
            if (taken) frame.giveUp()
            // Before the next finger the Home is composed again: without the frame that this one brought, and gave up.
            frame.around(null, home)
            assertEquals("$part of 20", if (part <= 10) null else "two", gone(at))
            assertEquals("$part of 20: never both", part <= 10, taken)
        }
    }

    @Test
    fun `however small the icons are, one in the middle of each is free, and every button is its own`() {
        for ((wide, high) in listOf(360f to 780f, 411f to 891f)) for (cols in Shape.COLS) for (rows in Shape.ROWS) for (size in listOf(ICON_SIZES.start, 1f, ICON_SIZES.endInclusive)) for (names in listOf(true, false)) {
            val shape = Shape(cols, rows, 4)
            val home = HomeLayout(List(cols * rows) { app(it, cols) }, dock = List(4) { "d$it/.A#0" }, shape = shape)
            val grid = lay(home, wide, high, size, names)
            val which = "$cols by $rows on $wide, icons at $size, names $names"
            assertEquals(cols * rows + 4, frame.minuses().size)
            for (minus in frame.minuses()) {
                assertEquals(which, minus.tile.id, gone(minus.at))
                assertNull(which, gone(minus.middle))
                for (way in around) {
                    assertNull("$which: 5 dp from the middle", gone(minus.middle + way * 5f))
                    assertEquals("$which: 5 dp from the button", minus.tile.id, gone(minus.at + way * 5f))
                }
            }
            // Those of the dock end where its glass does, or nearly: what is over them is the bar.
            val highest = frame.minuses().filter { it.from == Origin.Dock }.minOf { it.at.y } - 24f
            assertTrue("$which: $highest over the dock at ${grid.dockTop}", highest >= grid.dockTop - 8f)
        }
    }

    @Test
    fun `what the frame is around has none, and a tap that closes the frame takes nothing away`() {
        val home = HomeLayout(listOf(widget("w", 0, 0, 2, 2), app(6, 4)))
        lay(home)
        val at = minus("w").at
        val other = minus("a6").at
        assertTrue(frame.choose(home.tiles[0]))
        frame.around(home.tiles[0], home)
        assertNull(gone(at))
        // Beside it: the same touch closes the frame, and is asked for by what is under it.
        val beside = at - Offset(15f, 15f)
        assertFalse(frame.aside(beside))
        assertNull(state.sizing)
        assertNull(gone(beside))
        // On the button of another tile too, and beside it: the finger that closes the frame came down for that.
        assertNull(gone(other))
        assertNull(gone(other - Offset(20f, 0f)))
        // By the next touch the Home has been composed without the frame.
        frame.around(null, home)
        assertEquals("w", gone(beside))
        assertEquals("a6", gone(other))
        assertEquals("a6", gone(other - Offset(20f, 0f)))
    }

    @Test
    fun `while a frame is up no tile has a minus`() {
        // As on a new phone: right under the middle of a wide one another begins, or beside the middle of a high one. There the dots
        // of a frame lay on the button of the widget beside it.
        val under = listOf(widget("wide", 0, 0, 4, 2), widget("one", 0, 2, 2, 2), widget("two", 2, 2, 2, 2), app(16, 4))
        val beside = listOf(widget("high", 0, 0, 2, 4), widget("one", 2, 0, 2, 2), widget("two", 2, 2, 2, 2), app(16, 4))
        for (home in listOf(HomeLayout(under), HomeLayout(beside))) for ((wide, high) in listOf(411f to 891f, 360f to 780f)) for (bare in listOf(false, true)) {
            nude = if (bare) home.tiles.filter { it.widget != null }.mapTo(mutableSetOf()) { it.id } else emptySet()
            lay(home, wide, high)
            val which = "${home.tiles.first().id} on $wide, nude $bare"
            val buttons = frame.minuses()
            assertEquals(which, 1f, frame.buttons, 0f)
            var was: Tile? = null
            for (framed in home.tiles.filter { it.widget != null }) {
                state.sizing = framed.id
                frame.around(framed, home)
                // From one widget to the next they don't come back meanwhile.
                if (was != null) assertEquals("$which: from ${was.id} to ${framed.id}", 0f, frame.buttons, 0f)
                pass()
                assertEquals("$which: around ${framed.id}", 0f, frame.buttons, 0f)
                for (minus in buttons) for (way in listOf(Offset.Zero) + around) {
                    assertNull("$which: around ${framed.id}, the button of ${minus.tile.id}", frame.minusAt(minus.at + way * 5f))
                }
                was = framed
            }
            // They are back as the frame goes.
            state.sizing = null
            frame.around(null, home)
            pass()
            assertEquals(which, 1f, frame.buttons, 0f)
            for (minus in buttons) assertEquals(which, minus.tile.id, gone(minus.at))
        }
    }

    @Test
    fun `who touches one twice means it both times, and not the next, which is under the finger at once`() {
        for (places in 4..6) for (entry in listOf("d0/.A#0", "d${places - 1}/.A#0")) {
            val which = "$entry, of $places in the dock"
            val home = HomeLayout(listOf(app(9, 4)), dock = List(places) { "d$it/.A#0" }, shape = Shape(4, 6, places))
            lay(home)
            val at = frame.minuses().first { it.tile.app == entry }.at
            assertEquals(which, true to entry, tap(at, after = 1_000))
            // The others spread out in the dock, and the button of the one beside it is within reach of the same finger.
            lay(home.fromDock(entry))
            val next = frame.minusAt(at)?.tile?.app
            assertNotNull(which, next)
            assertEquals("$which: a double tap", true to null, tap(at + Offset(3f, 4f), after = 200))
            assertEquals("$which: later it is for that one", true to next, tap(at, after = 20))
            assertEquals("$which: and elsewhere for what is there, however soon", true to "a9/.A#0", tap(minus("a9").at, after = 50))
        }
        // In an open folder the next one comes to the very same place.
        val apps = List(6) { "x$it/.A#0" }
        val grid = lay(HomeLayout(listOf(Tile("f", folder = Folder(apps)))))
        val open = grid.openedOf(6, Rect(Offset(0f, 40f), Size(411f, 800f)), title = 67.6f, margin = 28f, least = 8f)
        page = null
        frame.minuses = { grid.minusesIn("f", open, apps, 0f, Density(1f)) }
        val at = frame.minuses().first().at
        assertEquals(true to "x0/.A#0", tap(at, after = 1_000))
        frame.minuses = { grid.minusesIn("f", open, apps.drop(1), 0f, Density(1f)) }
        assertEquals("x1/.A#0", frame.minusAt(at)?.tile?.app)
        assertEquals("a double tap in a folder", true to null, tap(at, after = 200))
    }

    @Test
    fun `none is on a page that turns, and the dock keeps its own`() {
        lay(HomeLayout(listOf(app(0, 4), app(1, 4, "b").copy(page = 1)), dock = listOf("d/.A#0")))
        val there = minus("a0").at
        assertEquals("a0", gone(there))
        page = null
        assertNull(gone(there))
        assertEquals(1, frame.minuses().size)
        assertSame(Origin.Dock, frame.minusAt(frame.minuses().single().at)?.from)
        page = 1
        assertNull(gone(there))
        assertNotNull(minus("b"))
    }

    @Test
    fun `in an open folder they are on its apps, but for those that have scrolled out of sight`() {
        val grid = lay(HomeLayout(listOf(Tile("f", folder = Folder(List(20) { "x$it/.A#0" })), app(5, 4))))
        val open = grid.openedOf(20, Rect(Offset(0f, 40f), Size(411f, 800f)), title = 67.6f, margin = 28f, least = 8f)
        val apps = List(20) { "x$it/.A#0" }
        // Behind it nothing of the Home is to be touched, and the frame knows no page.
        page = null
        frame.minuses = { grid.minusesIn("f", open, apps, 0f, Density(1f)) }
        val first = frame.minuses().first()
        assertEquals("x0/.A#0", first.tile.app)
        assertEquals(Origin.In("f"), first.from)
        val cell = Rect(open.view.topLeft, open.cell)
        assertEquals(grid.picture(first.tile, cell, named = true).topLeft + Offset(4f, 4f), first.at)
        assertSame(first.tile.app, frame.minusAt(first.at)?.tile?.app)
        assertNull(gone(first.middle))
        val last = frame.minuses().size
        assertTrue("$last of 20", last < 20)
        frame.minuses = { grid.minusesIn("f", open, apps, open.cell.height, Density(1f)) }
        assertEquals("a row farther", "x3/.A#0", frame.minuses().first().tile.app)
        assertEquals(first.at.x, frame.minuses().first().at.x, 0.01f)
        assertEquals(first.at.y, frame.minuses().first().at.y, 0.01f)
    }
}
