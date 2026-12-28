package io.github.sirionero.myglass

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.Key
import io.github.sirionero.myglass.glass.squirclePoints
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Wants
import io.github.sirionero.myglass.home.CELL_ROOM
import io.github.sirionero.myglass.home.Glide
import io.github.sirionero.myglass.home.Grid
import io.github.sirionero.myglass.home.Grip
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.HomeState
import io.github.sirionero.myglass.home.Minus
import io.github.sirionero.myglass.home.Nudge
import io.github.sirionero.myglass.home.Origin
import io.github.sirionero.myglass.home.PAGE_SIDE
import io.github.sirionero.myglass.home.Place
import io.github.sirionero.myglass.home.Screen
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.SizeFrame
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.arcAt
import io.github.sirionero.myglass.home.atEdges
import io.github.sirionero.myglass.home.cells
import io.github.sirionero.myglass.home.dotAt
import io.github.sirionero.myglass.home.fit
import io.github.sirionero.myglass.home.gripGestures
import io.github.sirionero.myglass.home.nearest
import io.github.sirionero.myglass.home.place
import io.github.sirionero.myglass.home.roughly
import io.github.sirionero.myglass.home.roundIn
import io.github.sirionero.myglass.home.sizes
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.roundIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The frame around a widget, from the finger that takes a side of it to the Home that is saved. */
class SizeFrameTest {
    /** A widget of two cells by two in the corner of a page, and an app beside it. A cell is 100 by 100, and a dp is a pixel. */
    private var saved = HomeLayout(listOf(Tile("w", widget = WidgetSpec(w = 2, h = 2), w = 2, h = 2), Tile("a", app = "a/.A#0", col = 2)))
    private var saves = 0
    private var ticks = 0
    private var page: Int? = 0
    private var locked = false
    private var time = 1_000_000_000L
    private val frames = BroadcastFrameClock()
    private val state = HomeState()
    private val grid = Grid(0f, 100f, 100f, 100f, 1000f, 100f, 60f, 7f, 4, 100f)
    private val cells = CellGrid(100f, 100f, 7f, 4, 6)
    private val frame = SizeFrame(
        state,
        CoroutineScope(Dispatchers.Unconfined + frames),
        saved,
        sizes = { tile, cells -> tile.sizes(cells, null) },
        save = { _, how -> saved = how(saved); saves++ },
        page = { page },
        tick = { ticks++ },
        clock = { time },
    )

    /** What the Home does each time it is composed. */
    private fun compose() {
        val home = state.trial ?: saved
        frame.measured(saved, locked, grid, cells, 1f, 2f)
        frame.arcs(state.editing)
        frame.around(state.sizing?.let { id -> home.tiles.firstOrNull { it.id == id } }, home)
    }

    private fun edit() {
        state.editing = true
        compose()
    }

    /** The Home on the screen after as many frames, 8 milliseconds apart. */
    private fun pass(count: Int = 200) = repeat(count) {
        time += 8_000_000
        frames.sendFrame(time)
    }

    private val widget get() = saved.tiles.first { it.id == "w" }
    private val app get() = saved.tiles.first { it.id == "a" }
    private val tried get() = state.trial?.tiles?.first { it.id == "w" }

    /** The corner of the widget below on the right, where its arc is: its box is from 7 to 193, and the arc 2 farther out. */
    private val arc = dotAt(Rect(5f, 105f, 195f, 295f), Grip.BottomRight, 32f, 2f)

    @Test
    fun `a dot is in the middle of its side, or on the curve of its corner`() {
        val box = Rect(100f, 200f, 300f, 300f)
        assertEquals(Offset(200f, 200f), dotAt(box, Grip.Top, 30f, 2f))
        assertEquals(Offset(100f, 250f), dotAt(box, Grip.Left, 30f, 2f))
        // With 2 the corner is a quarter of a circle.
        val corner = dotAt(box, Grip.BottomRight, 30f, 2f)
        assertEquals(30f, (corner - Offset(270f, 270f)).getDistance(), 0.01f)
        assertEquals("as far from one side as from the other", 300f - corner.x, 300f - corner.y, 0.01f)
    }

    @Test
    fun `an arc is along the corner that a finger takes there, and long enough to be seen on one that is hardly round`() {
        fun List<Offset>.long() = zipWithNext { one, next -> (next - one).getDistance() }.sum()
        for (size in listOf(Size(44f, 44f), Size(44f, 63f), Size(370f, 197f))) for (radius in listOf(2f, 6f, 12f, 22f, 32f, 62f)) {
            val outline = squirclePoints(size.width, size.height, radius, 2.6f, 200).toList().chunked(2) { (x, y) -> Offset(x, y) }.let { it + it.first() }
            for (grip in listOf(Grip.TopLeft, Grip.TopRight, Grip.BottomLeft, Grip.BottomRight)) {
                val arc = arcAt(size, grip, radius, 2.6f, 11f)
                val which = "$grip of $size, $radius round"
                val middle = arc[arc.size / 2]
                assertEquals(which, 0f, (middle - dotAt(Rect(Offset.Zero, size), grip, radius, 2.6f)).getDistance(), 0.1f)
                assertEquals("$which: as long on one side as on the other", arc.take(arc.size / 2 + 1).long(), arc.drop(arc.size / 2).long(), 0.1f)
                assertTrue("$which: ${arc.long()} long", arc.long() > 21.9f)
                // Every point of it is on the edge.
                for (point in arc) {
                    val far = outline.zipWithNext { from, to ->
                        val way = to - from
                        val part = if (way == Offset.Zero) 0f else (((point - from).x * way.x + (point - from).y * way.y) / way.getDistanceSquared()).coerceIn(0f, 1f)
                        (from + way * part - point).getDistance()
                    }.min()
                    assertEquals("$which: $point", 0f, far, 0.1f)
                }
            }
        }
        // On one that is round it ends before the sides begin, and is as long as the curve lets it be.
        val round = arcAt(Size(370f, 197f), Grip.BottomRight, 32f, 2.6f, 11f)
        assertEquals(30f, round.long(), 1f)
        assertTrue(round.all { it.x < 370f && it.y < 197f })
    }

    @Test
    fun `a widget of myGlass one cell wide is as round as the torch beside it, and one that has its own curve keeps it`() {
        val cells = CellGrid(94f, 110f, 7f, 4, 6)
        val torch = GlassJson.decodeFromString<WidgetSpec>(File("src/main/assets/widgets/9-torch.json").readText())
        val plain = Base()
        // The torch has the curve of every pane, and so in one cell of the usual grid it is 20, as it said in its file before.
        assertEquals(plain.radius, torch.base.radius, 0f)
        assertEquals(20f, torch.base.roundIn(cells.width(1)), 0f)
        assertEquals(plain.roundIn(cells.width(1)), torch.base.roundIn(cells.width(1)), 0f)
        assertEquals(30f, plain.roundIn(cells.width(2)), 0f)
        // Only its width counts: a strip four cells wide is as round as any other pane, and what plays in it parallel to its own.
        assertEquals(30f, plain.roundIn(cells.width(4)), 0f)
        // Six columns on a phone 411 dp wide leave a cell 48 dp across: a tile, and not a disc.
        assertEquals(12f, plain.roundIn(48f), 0f)
        for (own in listOf(60f, 29f, 12f, 0f)) assertEquals(own, plain.copy(radius = own).roundIn(cells.width(1)), 0f)
        // So for all that follows its edge: of another app it is still its shorter side.
        val one = Tile("w", widget = WidgetSpec(w = 1, h = 1))
        assertEquals(20f, one.roundIn(cells.width(1), cells.height(1)).value, 0f)
        assertEquals(30f, one.roundIn(cells.width(4), cells.height(1)).value, 0f)
        assertEquals(24f, Tile("g", guest = Guest(7, "a.clock/.W#0")).roundIn(cells.width(4), cells.height(1)).value, 0f)
    }

    @Test
    fun `around a widget of another app the frame and the arc are as round as that is in the cells it has`() {
        val clock = Tile("w", guest = Guest(7, "a.clock/.W#0"))
        val frame = SizeFrame(state, CoroutineScope(Dispatchers.Unconfined + frames), saved, { tile, cells -> tile.sizes(cells, Wants(40f, 40f, resize = 3)) }, { _, _ -> }, { 0 }, { }, { time })
        fun corner(home: HomeLayout, framed: String? = null) = frame.there(0, home, framed, mapOf("w" to Grip.BottomRight)).filterKeys { (_, grip) -> grip == Grip.BottomRight }.values.single()
        fun compose() {
            val home = state.trial ?: HomeLayout(listOf(clock))
            frame.measured(HomeLayout(listOf(clock)), false, grid, cells, 1f, 2f)
            frame.arcs(true)
            frame.around(state.sizing?.let { id -> home.tiles.first { it.id == id } }, home)
        }
        state.editing = true
        compose()
        // Of a cell of 100 it has 86, and a quarter of that is its corner. The arc is 2 farther out, and the line of the frame 4.
        assertEquals(dotAt(Rect(5f, 105f, 95f, 195f), Grip.BottomRight, 23.5f, 2f), corner(HomeLayout(listOf(clock))))
        assertEquals("and the dot on it", dotAt(Rect(3f, 103f, 97f, 197f), Grip.BottomRight, 25.5f, 2f), corner(HomeLayout(listOf(clock)), framed = "w"))
        assertEquals("one of two cells by two as any other pane", dotAt(Rect(5f, 105f, 195f, 295f), Grip.BottomRight, 32f, 2f), corner(HomeLayout(listOf(clock.copy(w = 2, h = 2)))))
        assertTrue(frame.take(corner(HomeLayout(listOf(clock)))))
        assertEquals(25.5f, frame.round, 0f)
        frame.pull(Offset(80f, 80f))
        assertEquals("with the finger still there", 34f, frame.round, 0f)
        compose()
        frame.pull(Offset(10f, 10f))
        assertEquals("and back", 25.5f, frame.round, 0f)
        frame.giveUp()
        assertEquals(25.5f, frame.round, 0f)
    }

    @Test
    fun `a finger takes the nearest of what it can reach`() {
        val dots = mapOf("a" to Offset(100f, 100f), "b" to Offset(130f, 100f))
        assertEquals("a", nearest(Offset(110f, 110f), dots, 24f))
        assertEquals("b", nearest(Offset(120f, 110f), dots, 24f))
        assertNull(nearest(Offset(100f, 125f), dots, 24f))
        assertNull(nearest(Offset(100f, 100f), emptyMap<String, Offset>(), 24f))
    }

    @Test
    fun `from the arc of a widget its corner goes with the finger, and is saved where the finger leaves it`() {
        assertFalse("there is no arc while the Home is only used", frame.take(arc))
        edit()
        assertTrue(frame.take(arc))
        assertEquals("the frame is around it", "w", state.sizing)
        assertSame("and nothing has changed", saved, state.trial)
        compose()
        val from = frame.edge
        assertEquals("the line is 4 out of its pane", Rect(3f, 103f, 197f, 297f), from)

        frame.pull(Offset(30f, 0f))
        assertEquals("point by point", from.copy(right = from.right + 30f), frame.edge)
        assertEquals(2, tried?.w)
        assertEquals(0, ticks)
        frame.pull(Offset(60f, 0f))
        assertEquals("past half a cell it has that one", 3, tried?.w)
        assertEquals("and what is in it, too", 3, tried?.widget?.w)
        assertEquals("the finger feels it", 1, ticks)
        compose()
        assertEquals("the side is still under the finger", from.copy(right = from.right + 60f), frame.edge)
        assertEquals("the app has made room", 3 to 0, state.trial!!.tiles.first { it.id == "a" }.let { it.col to it.row })
        assertEquals("nothing is saved on the way", 0, saves)

        frame.pull(Offset(20f, 0f))
        assertSame("a finger that goes back finds everything as it was", saved, state.trial)
        frame.pull(Offset(70f, 0f))
        frame.leave(Offset.Zero)
        assertEquals(1, saves)
        assertNull(state.trial)
        assertEquals(Place(0, 0, 0, 3, 2), widget.place)
        assertEquals(3, app.col)
        compose()
        assertEquals("from where the finger left it", from.right + 70f, frame.edge.right, 0.01f)
        pass()
        assertEquals("to its cells", from.copy(right = from.right + 100f), frame.edge)
        assertEquals("the frame stays, for the other sides", "w", state.sizing)
    }

    /** The pane of the widget on the screen, for one that [glide] takes there: composed, and then placed. */
    private fun seen(glide: Glide): Rect {
        compose()
        val home = state.trial ?: saved
        val cells = grid.cells(home.tiles.first { it.id == "w" })
        glide.to(cells, frame.glides, state.sizing == "w")
        val off = glide.here()
        return cells.deflate(7f).run { Rect(left + off.left, top + off.top, right + off.right, bottom + off.bottom) }
    }

    @Test
    fun `the widget goes with the finger as its frame does, whatever cells it has by then`() {
        val glide = frame.glide("w")
        edit()
        val from = seen(glide)
        assertEquals(Rect(7f, 107f, 193f, 293f), from)
        frame.take(arc)
        val sizes = mutableListOf<Int>()
        for (way in (0..190) + (190 downTo 70)) {
            frame.pull(Offset(way.toFloat(), way / 10f))
            val pane = seen(glide)
            assertEquals("$way", Rect(7f, 107f, 193f + way, 293f + way / 10f), pane)
            assertEquals("the line is around it", frame.edge.deflate(4f), pane)
            if (tried!!.w != sizes.lastOrNull()) sizes += tried!!.w
        }
        assertEquals("past two cells, and back", listOf(2, 3, 4, 3), sizes)
        frame.leave(Offset(300f, 0f))
        var last = seen(glide)
        assertEquals("from where the finger left it", from.right + 70f, last.right, 0.01f)
        repeat(200) {
            pass(1)
            val now = seen(glide)
            assertTrue("$last, then $now", now.right - last.right in -4f..8f)
            assertEquals("with the line around it", frame.edge.deflate(4f), now)
            last = now
        }
        assertEquals("to its cells", from.copy(right = from.right + 100f), last)
    }

    @Test
    fun `a widget that the frame leaves goes on by itself, from where the finger had it`() {
        val glide = frame.glide("w")

        /** From where it was [last] seen to where its place is, with no jump on the way. */
        fun goes(last: Float, to: Float) {
            assertTrue("the frame is not around it any more", state.sizing != "w")
            var right = seen(glide).right
            assertEquals(last, right, 0.01f)
            repeat(200) {
                pass(1)
                val now = seen(glide).right
                assertTrue("$right, then $now", now - right in -8f..8f)
                right = now
            }
            assertEquals(to, right, 0f)
        }
        // Android takes the finger back, or the user goes Home: back to the cells it had.
        for (ends in listOf<() -> Unit>({ frame.giveUp() }, { state.home() })) {
            edit()
            assertEquals(193f, seen(glide).right, 0f)
            assertTrue(frame.take(arc))
            frame.pull(Offset(80f, 0f))
            assertEquals(273f, seen(glide).right, 0.01f)
            ends()
            goes(273f, 193f)
        }
        // Left there, and another widget chosen before it has got to its new ones: the frame is around that one.
        saved = HomeLayout(saved.tiles + Tile("other", widget = WidgetSpec(w = 2, h = 2), col = 2, row = 4, w = 2, h = 2))
        edit()
        frame.take(arc)
        frame.pull(Offset(60f, 0f))
        seen(glide)
        frame.leave(Offset.Zero)
        seen(glide)
        pass(3)
        val last = seen(glide).right
        assertTrue("$last", last in 254f..292f)
        assertTrue(frame.choose(saved.tiles.first { it.id == "other" }))
        goes(last, 293f)
    }

    @Test
    fun `a frame has only its own widget with it`() {
        edit()
        frame.take(arc)
        compose()
        frame.pull(Offset(30f, 0f))
        // One that hasn't heard yet that the frame has left it for this one.
        val other = frame.glide("other")
        other.to(Rect(200f, 500f, 400f, 700f), goes = false, led = true)
        assertEquals(Rect.Zero, other.here())
    }

    @Test
    fun `a side that can go no farther gives in a little, and comes back`() {
        edit()
        frame.take(arc)
        compose()
        val from = frame.edge
        // The page ends two cells from there.
        frame.pull(Offset(900f, 0f))
        compose()
        val far = frame.edge.right - from.right - 200f
        assertTrue("$far", far > 10f && far <= 20f)
        frame.leave(Offset(5000f, 0f))
        compose()
        pass()
        assertEquals(from.right + 200f, frame.edge.right, 0.01f)
        assertEquals(4, widget.w)
    }

    @Test
    fun `a corner that has to leave one side for the other doesn't jump there`() {
        // Three cells are free: there is room for a column more, or for a row more, and not for both.
        val apps = (0 until 21).filter { it / 4 > 1 || it % 4 > 1 }.map { Tile("a$it", app = "a$it/.A#0", col = it % 4, row = it / 4) }
        saved = HomeLayout(apps + widget)
        edit()
        frame.take(arc)
        compose()
        var last = frame.edge
        val sizes = mutableListOf(2 to 2)
        val way = List(60) { Offset(it + 1f, 0f) } + List(90) { Offset(60f, it + 1f) }
        for (at in way) {
            frame.pull(at)
            compose()
            val now = frame.edge
            assertTrue("at $at from $last to $now", now.right - last.right in -1.1f..1.1f && now.bottom - last.bottom in -1.1f..1.1f)
            val size = tried!!.run { w to h }
            if (size != sizes.last()) sizes += size
            pass(1)
            last = frame.edge
        }
        assertEquals(listOf(2 to 2, 3 to 2, 2 to 3), sizes)
        pass()
        val gone = frame.edge.right - 197f
        assertTrue("the side that it left gives in a little: $gone", gone in 10f..20f)
        assertEquals("the other is with the finger", 297f + 90f, frame.edge.bottom, 0.01f)
    }

    @Test
    fun `it goes on as fast as the finger that leaves it`() {
        edit()
        frame.take(arc)
        compose()
        frame.pull(Offset(80f, 0f))
        compose()
        val from = frame.edge.right
        frame.leave(Offset(800f, 0f))
        compose()
        pass(1)
        // At 800 pixels a second, 8 milliseconds are 6: the spring slows it, and doesn't stop it.
        assertTrue("${frame.edge.right - from}", frame.edge.right - from in 3f..7f)
        pass()
        assertEquals(297f, frame.edge.right, 0.01f)
    }

    @Test
    fun `a touch that is taken away leaves everything as it was`() {
        val before = saved
        edit()
        frame.take(arc)
        frame.pull(Offset(100f, 100f))
        assertEquals(3, tried?.h)
        frame.giveUp()
        assertNull(state.trial)
        assertNull("it had no frame before", state.sizing)
        assertSame(before, saved)
        assertEquals(0, saves)

        frame.choose(widget)
        compose()
        frame.take(arc)
        frame.pull(Offset(100f, 100f))
        frame.giveUp()
        assertEquals("it had one", "w", state.sizing)
        assertSame(before, saved)
    }

    @Test
    fun `the Home that goes back takes it out of the finger's hands`() {
        for (goes in listOf<() -> Unit>({ frame.giveUp() }, { state.home() })) {
            state.editing = true
            compose()
            frame.take(arc)
            frame.pull(Offset(100f, 0f))
            goes()
            // The finger is still there, and has nothing any more.
            frame.pull(Offset(200f, 0f))
            assertNull(state.trial)
            frame.leave(Offset.Zero)
            assertNull(state.trial)
            assertEquals(0, saves)
            assertEquals(2, widget.w)
        }
    }

    @Test
    fun `a tap puts the frame around a widget, and the next one opens it`() {
        edit()
        assertTrue(frame.choose(widget))
        assertEquals("w", state.sizing)
        assertFalse("then it is for the widget", frame.choose(widget))
        assertFalse("an app has no size to choose", frame.choose(app))
        compose()
        assertEquals(setOf(Grip.Top, Grip.TopLeft, Grip.TopRight, Grip.Left, Grip.Right, Grip.BottomLeft, Grip.Bottom, Grip.BottomRight), frame.there(0, saved, "w", emptyMap()).keys.map { it.second }.toSet())

        // Only touched, a dot is nothing but a dot; beside it, on the widget, the touch is for that.
        frame.take(arc)
        frame.tap()
        assertNull(state.screen)
        assertNull(state.trial)
        assertEquals("w", state.sizing)
        frame.take(arc - Offset(18f, 0f))
        frame.tap()
        assertEquals(Screen.Editor(widget.widget!!, "w"), state.screen)
        assertNull(state.sizing)
        assertEquals(0, saves)
    }

    @Test
    fun `a tap beside the frame closes it`() {
        edit()
        frame.choose(widget)
        assertFalse("on the widget it is for the widget", frame.aside(Offset(100f, 200f)))
        assertEquals("w", state.sizing)
        assertFalse("while the Home is changed it is also for what is there", frame.aside(Offset(350f, 150f)))
        assertNull(state.sizing)
        state.editing = false
        frame.choose(widget)
        assertTrue("and while it is only used it does nothing else", frame.aside(Offset(350f, 150f)))
        assertNull(state.sizing)
        assertFalse(frame.aside(Offset(350f, 150f)))
    }

    @Test
    fun `there is nothing to take on a page that turns, under the last row, or on a Home that is locked`() {
        edit()
        page = null
        assertFalse(frame.take(arc))
        page = 1
        assertFalse(frame.take(arc))
        page = 0
        saved = HomeLayout(listOf(widget.copy(row = 4)))
        compose()
        assertTrue(frame.take(arc + Offset(0f, 400f)))
        frame.giveUp()
        assertFalse("the buttons of a Home that is changed are there", frame.take(arc + Offset(0f, 420f)))
        assertTrue(frame.unlocked)
        locked = true
        compose()
        assertFalse(frame.take(arc + Offset(0f, 400f)))
        assertFalse(frame.choose(widget))
        assertEquals(emptyList<Nudge>(), frame.nudges(widget))
        assertFalse("and by a name nothing goes away", frame.unlocked)
    }

    @Test
    fun `in the last row a finger that is on a dot has it, though the buttons begin there`() {
        saved = HomeLayout(listOf(widget.copy(row = 4)))
        edit()
        assertTrue(frame.choose(widget))
        // The rows end at 700. The line of the frame is at 697, and the middle of the lowest dot on it.
        for ((under, taken) in mapOf(-26f to false, -23f to true, 0f to true, 4f to true, 9f to true, 13f to true, 15f to false, 23f to false)) {
            compose()
            assertEquals("$under under its middle", taken, frame.take(Offset(100f, 697f + under)))
            frame.giveUp()
        }
    }

    @Test
    fun `the dots keep off what is in their widget, off what is beside it and off the sides of the screen`() {
        // With their rims they are 6 from their middles.
        val dot = 6f
        for ((shape, wide, high) in listOf(Triple(Shape(4, 6), 411f, 891f), Triple(Shape(3, 4), 320f, 640f), Triple(Shape(6, 8), 411f, 891f), Triple(Shape(6, 8), 360f, 780f))) {
            val cells = shape.roughly(wide, high)
            val grid = Grid(PAGE_SIDE, 38f, cells.cellW, cells.cellH, high, 92f, 40f, CELL_ROOM, shape.cols, cells.cellW)
            fun pane(tile: Tile) = grid.cells(tile).deflate(CELL_ROOM)
            fun far(at: Offset, from: Rect) = (at - Offset(at.x.coerceIn(from.left, from.right), at.y.coerceIn(from.top, from.bottom))).getDistance()
            for (one in listOf(Tile("w", widget = WidgetSpec(w = 2, h = 2), row = 1, w = 2, h = 2), Tile("w", widget = WidgetSpec(w = shape.cols, h = 1), row = 1, w = shape.cols, h = 1))) {
                val below = Tile("b", widget = WidgetSpec(w = one.w, h = 1), row = one.row + one.h, w = one.w, h = 1)
                val beside = Tile("a", widget = WidgetSpec(w = 1, h = 1), col = 2, row = 1).takeIf { one.w == 2 }
                val home = HomeLayout(listOfNotNull(one, below, beside), shape = shape)
                frame.measured(home, false, grid, cells, 1f, 2.6f)
                val dots = frame.there(0, home, "w", emptyMap()).filterKeys { it.first.id == "w" }.mapKeys { it.key.second }
                val which = "$shape on $wide, ${one.w} by ${one.h}"
                assertTrue("$which: $dots", dots.size > 2)
                for ((grip, at) in dots) {
                    // What a widget with nothing behind it writes can begin at its edge: from a side a dot is over 2 of it, and no more.
                    if (grip.right == 0 || grip.down == 0) assertEquals("$which, $grip", 4f, far(at, pane(one)), 0.01f)
                    for (other in home.tiles - one) assertTrue("$which, $grip: over ${other.id}", far(at, pane(other)) > dot + 3.9f)
                    assertTrue("$which, $grip: $at is cut by the screen", at.x - dot > 10f && at.x + dot < wide - 10f)
                }
                // The arc is nearer: it has only its own corner to say.
                val arc = frame.there(0, home, null, mapOf("w" to Grip.TopRight)).values.single()
                val corner = dots[Grip.TopRight] ?: continue
                assertTrue("$which: $arc is inside of $corner", arc.x < corner.x && arc.y > corner.y)
                assertTrue("$which: and the frame comes under the finger that took it", (arc - corner).getDistance() < 3f)
            }
        }
    }

    @Test
    fun `the lowest dots of a frame end over the bar of a Home that is being changed, and that before the dock`() {
        for (cols in Shape.COLS) for (rows in Shape.ROWS) for ((wide, high) in listOf(411.4f to 914.3f, 360f to 640f)) {
            val shape = Shape(cols, rows, 4)
            val fit = fit(wide, high, 51.8f, 24f, shape)
            val grid = Grid(PAGE_SIDE, fit.top, fit.cellW, fit.cellH, fit.dockTop, fit.dockH, fit.icon, CELL_ROOM, cols, fit.dockW)
            val home = HomeLayout(listOf(Tile("w", widget = WidgetSpec(w = 2, h = 2), row = rows - 2, w = 2, h = 2)), shape = shape)
            frame.measured(home, false, grid, CellGrid(fit.cellW, fit.cellH, CELL_ROOM, cols, rows), 1f, 2.6f)
            val lowest = frame.there(0, home, "w", emptyMap()).values.maxOf { it.y } + 6f
            assertTrue("$shape on $wide: $lowest is past ${fit.barTop}", lowest in fit.barTop - 1.1f..fit.barTop - 0.9f)
            assertEquals("$shape on $wide", fit.dockTop - 8f, fit.barTop + 40f, 0.01f)
        }
    }

    @Test
    fun `near a side of the screen the frame has the touch before the arcs do`() {
        // Under one another on the right: the frame is around the highest, and Android counts from the lowest.
        val home = HomeLayout(List(3) { Tile("w$it", widget = WidgetSpec(w = 2, h = 2), col = 2, row = 2 * it, w = 2, h = 2) })
        frame.measured(home, false, grid, cells, 1f, 2f)
        val arcs = List(3) { "w$it" to Grip.BottomRight }.toMap()
        fun asked(framed: String?) = atEdges(frame.there(0, home, framed, arcs), framed, 30f..370f, 24f).keys.map { (tile, grip) -> tile.id to grip }.toSet()
        assertEquals("each arc", arcs.toList().toSet(), asked(null))
        // On the left there is nothing near enough: two columns are between that side and the widget.
        val dots = setOf("w0" to Grip.TopRight, "w0" to Grip.Right, "w0" to Grip.BottomRight)
        assertEquals("the dots, and as many arcs as there is still room for", dots + ("w1" to Grip.BottomRight), asked("w0"))
        // As wide as the page it has them on both.
        val across = HomeLayout(listOf(Tile("w", widget = WidgetSpec(w = 4, h = 2), w = 4, h = 2)))
        frame.measured(across, false, grid, cells, 1f, 2f)
        assertEquals(6, atEdges(frame.there(0, across, "w", emptyMap()), "w", 30f..370f, 24f).size)
    }

    @Test
    fun `at the end of the page the arc is where the widget can go from, and there a finger has it`() {
        saved = HomeLayout(listOf(Tile("w", widget = WidgetSpec(w = 1, h = 1), col = 3, row = 5)))
        edit()
        assertEquals(mapOf("w" to Grip.BottomLeft), frame.arcs(true))
        // Its cell is from (300, 600) to (400, 700), and there an arc lies on a line from 305 to 395, as round as a quarter of
        // the 86 of its pane and 2 more.
        assertFalse(frame.take(dotAt(Rect(305f, 605f, 395f, 695f), Grip.BottomRight, 23.5f, 2f)))
        assertTrue(frame.take(dotAt(Rect(305f, 605f, 395f, 695f), Grip.BottomLeft, 23.5f, 2f)))
        frame.pull(Offset(-80f, 0f))
        frame.leave(Offset.Zero)
        assertEquals(Place(0, 2, 5, 2, 1), widget.place)
    }

    @Test
    fun `a finger that is nearer to the button that takes a tile away wants that`() {
        edit()
        frame.minuses = { listOf(Minus(app, Origin.Page, arc + Offset(20f, 0f), Offset(250f, 150f))) }
        assertFalse(frame.take(arc + Offset(12f, 0f)))
        assertTrue(frame.take(arc + Offset(8f, 0f)))
        frame.giveUp()
        state.editing = false
        frame.choose(widget)
        assertTrue("it has none when the Home is only used", frame.take(arc + Offset(12f, 0f)))
    }

    @Test
    fun `in a dense grid a finger in the middle of a small widget is for the widget, and one on its arc is for the arc`() {
        val around = listOf(Offset.Zero) + List(8) { (it * PI / 4).toFloat().let { way -> Offset(cos(way), sin(way)) } }
        for ((shape, wide, high) in listOf(Triple(Shape(6, 8), 411f, 891f), Triple(Shape(5, 7), 360f, 780f), Triple(Shape(6, 8), 360f, 780f))) {
            val cells = shape.roughly(wide, high)
            val grid = Grid(PAGE_SIDE, 38f, cells.cellW, cells.cellH, high, 92f, 40f, CELL_ROOM, shape.cols, cells.cellW)
            // A widget with others like it all around.
            val home = HomeLayout(List(9) { Tile("w$it", widget = WidgetSpec(w = 1, h = 1), col = 1 + it % 3, row = 2 + it / 3) }, shape = shape)
            frame.measured(home, false, grid, cells, 1f, 2.6f)
            state.editing = true
            for ((held, arc) in frame.there(0, home, null, frame.arcs(true))) {
                val middle = grid.cells(held.first).center
                for (way in around) {
                    assertFalse("$shape on $wide: 12 dp from the middle, by $way", frame.take(middle + way * 12f))
                    assertTrue("$shape on $wide: 12 dp from the arc, by $way", frame.take(arc + way * 12f))
                    assertEquals(held.first.id, state.sizing)
                    frame.giveUp()
                }
            }
        }
    }

    @Test
    fun `by a name it gets a cell more, and it is said`() {
        compose()
        assertEquals("there is nothing above it and nothing on its left", Nudge.entries, frame.nudges(widget))
        assertFalse(frame.says(widget))
        assertTrue(frame.nudge(widget, Nudge.Wider))
        assertEquals(3 to 2, widget.run { w to h })
        assertEquals("what is around makes room as for a finger", 3, app.col)
        assertTrue(frame.says(widget))
        compose()
        assertTrue("and goes there before the eyes", frame.glides)
        compose()
        assertFalse(frame.glides)
        // And so a Home that is put back as it was, once.
        frame.goes()
        compose()
        assertTrue(frame.glides)
        compose()
        assertFalse(frame.glides)
        assertTrue(frame.nudge(widget, Nudge.Wider))
        compose()
        assertFalse("all of the page", frame.nudge(widget, Nudge.Wider))
        assertEquals(listOf(Nudge.Narrower, Nudge.Taller, Nudge.Shorter), frame.nudges(widget))
        edit()
        frame.take(arc + Offset(200f, 0f))
        assertTrue("and as long as the frame is around it", frame.says(widget))
        frame.leave(Offset.Zero)
        compose()
        assertTrue(frame.says(widget))
        state.unframe()
        assertFalse("then it is a widget as the others", frame.says(widget))
        assertTrue(frame.choose(widget))
        assertTrue("the frame has come: what size it has now", frame.says(widget))
    }

    @Test
    fun `the arrows of a keyboard are for the widget in the frame, as far as it can go`() {
        fun pushed(key: Key) {
            assertTrue(frame.arrow(key))
            compose()
        }
        edit()
        assertFalse("there is no frame", frame.arrow(Key.DirectionRight))
        state.sizing = "w"
        compose()
        pushed(Key.DirectionRight)
        assertEquals(3 to 2, widget.run { w to h })
        listOf(Key.DirectionDown, Key.DirectionLeft, Key.DirectionLeft).forEach(::pushed)
        assertEquals(1 to 3, widget.run { w to h })
        saves = 0
        pushed(Key.DirectionLeft)
        assertEquals("no less than a cell", 1 to 3, widget.run { w to h })
        assertEquals(0, saves)
        pushed(Key.DirectionUp)
        assertEquals(1 to 2, widget.run { w to h })
        assertFalse("another key is for something else", frame.arrow(Key.Enter))
        // While a finger has a side of it they do nothing, and nothing else hears of them.
        assertTrue(frame.take(frame.there(0, saved, "w", emptyMap()).entries.first { it.key.second == Grip.BottomRight }.value))
        pushed(Key.DirectionRight)
        assertEquals(1 to 2, widget.run { w to h })
    }

    /** What the frame does with the fingers that Compose tells of. */
    private fun touched(how: Fingers.() -> Unit) = Fingers { gripGestures(frame) }.how()

    @Test
    fun `nothing else hears of a finger that has a side, nor of any other`() {
        edit()
        touched {
            down(arc.x, arc.y)
            assertFalse(left)
            move(55f, 0f)
            assertFalse(left)
            assertEquals(3, tried?.w)
            down(350f, 450f, finger = 2)
            assertFalse(left)
            move(0f, 30f, finger = 2)
            assertFalse(left)
            up(finger = 2)
            assertFalse(left)
            up()
            assertFalse(left)
        }
        assertEquals(3, widget.w)
        assertEquals(1, saves)
    }

    @Test
    fun `a finger that rests on the screen is not in the way of the one that takes a side`() {
        edit()
        touched {
            down(350f, 450f)
            move(0f, 5f, after = 600)
            assertTrue("it is for what is there", left)
            down(arc.x, arc.y, finger = 2)
            assertFalse(left)
            move(55f, 0f, finger = 2)
            assertFalse(left)
            assertEquals(3, tried?.w)
            move(0f, 40f)
            assertFalse(left)
            assertEquals("the side is not in its hands", 3 to 2, tried?.run { w to h })
            up(finger = 2)
            assertFalse(left)
            assertEquals(3, widget.w)
            move(0f, 40f)
            assertFalse("nothing under it hears of it any more", left)
            compose()
            // And the one that goes back to the frame has it again.
            down(arc.x + 100f, arc.y, finger = 2)
            move(-60f, 0f, finger = 2)
            assertEquals(2, tried?.w)
            up(finger = 2)
            up()
            assertFalse(left)
        }
        assertEquals(2 to 2, saves to widget.w)
    }

    @Test
    fun `one that stays when the side is left does nothing to what is there, until it has gone too`() {
        edit()
        Fingers { gripGestures(frame) }.run {
            down(arc.x, arc.y)
            down(350f, 450f, finger = 2)
            move(55f, 0f)
            up()
            assertEquals(3, widget.w)
            move(-90f, 0f, finger = 2)
            assertFalse("the page would turn by all that it has gone since it came", left)
            up(finger = 2)
            assertFalse(left)
            down(350f, 450f)
            assertTrue("then a finger is for what is there again", left)
            up()
            assertTrue(left)
        }
        assertEquals(1, saves)
    }

    @Test
    fun `any other finger is for what is there`() {
        edit()
        touched {
            down(350f, 450f)
            assertTrue(left)
            move(0f, 30f)
            assertTrue(left)
            up()
            assertTrue(left)
        }
        frame.choose(widget)
        // One that goes on turns the page or opens the list: those take the frame away by themselves.
        touched { down(350f, 450f); move(30f, 0f); up() }
        assertEquals("w", state.sizing)
        touched { down(350f, 450f); up(); assertTrue(left) }
        assertNull(state.sizing)
        state.editing = false
        frame.choose(widget)
        touched { down(350f, 450f); assertTrue(left); up(after = 600); assertTrue("held, it is not a tap", left) }
        assertEquals("w", state.sizing)
        touched { down(350f, 450f); up(); assertFalse("only for the frame", left) }
        assertNull(state.sizing)
    }

    @Test
    fun `Android can take the finger back at any moment`() {
        val before = saved
        edit()
        touched { down(arc.x, arc.y); move(80f, 80f); assertEquals(3, tried?.h); cancel() }
        assertNull(state.trial)
        assertSame(before, saved)
        assertEquals(0, saves)
        frame.choose(widget)
        // Not even a tap.
        touched { down(arc.x - 18f, arc.y); cancel() }
        assertNull(state.screen)
        touched { down(350f, 450f); cancel() }
        assertEquals("w", state.sizing)
        compose()
        pass()
        assertEquals(197f, frame.edge.right, 0.01f)
    }
}
