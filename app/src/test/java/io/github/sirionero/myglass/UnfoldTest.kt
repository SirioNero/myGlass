package io.github.sirionero.myglass

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.home.ABREAST
import io.github.sirionero.myglass.home.CELL_ROOM
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.Grid
import io.github.sirionero.myglass.home.ICON_SIZES
import io.github.sirionero.myglass.home.Lettering
import io.github.sirionero.myglass.home.Minis
import io.github.sirionero.myglass.home.NAME_GAP
import io.github.sirionero.myglass.home.NAME_HIGH
import io.github.sirionero.myglass.home.NAME_STANDS
import io.github.sirionero.myglass.home.Opened
import io.github.sirionero.myglass.home.PAGE_SIDE
import io.github.sirionero.myglass.home.PEEK
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.Unfold
import io.github.sirionero.myglass.home.Way
import io.github.sirionero.myglass.home.asMuch
import io.github.sirionero.myglass.home.cells
import io.github.sirionero.myglass.home.fit
import io.github.sirionero.myglass.home.largest
import io.github.sirionero.myglass.home.on
import io.github.sirionero.myglass.home.openedOf
import io.github.sirionero.myglass.home.picture
import io.github.sirionero.myglass.home.placeOf
import io.github.sirionero.myglass.home.scaled
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.CoroutineContext
import kotlin.math.abs

/** A folder opens from its place on the Home and goes back there, and can be sent back at any moment. */
class UnfoldTest {
    private val frames = BroadcastFrameClock()
    private var time = 1_000_000_000L
    private val unfold = Unfold(CoroutineScope(Dispatchers.Unconfined + frames)) { time }

    /** How open it is at each of the next frames, 8 milliseconds apart. */
    private fun frames(count: Int) = List(count) {
        time += 8_000_000
        frames.sendFrame(time)
        unfold.open
    }

    private fun assertSmooth(from: Float, seen: List<Float>) {
        var last = from
        for (now in seen) {
            assertTrue("a jump from $last to $now", abs(now - last) < 0.09f)
            last = now
        }
    }

    @Test
    fun `it opens from the first frame, and is there in a third of a second`() {
        unfold.open("a")
        assertEquals("a", unfold.folder)
        assertTrue("its touches are its own at once", unfold.wanted)
        val seen = frames(120)
        assertTrue("already on its way: ${seen[0]}", seen[0] > 0f)
        assertTrue("nearly there: ${seen[40]}", seen[40] > 0.97f)
        assertTrue("a little past it, and no more: ${seen.max()}", seen.max() in 1f..1.03f)
        assertEquals(1f, seen.last(), 0f)
        assertSmooth(0f, seen)
    }

    @Test
    fun `closed there is nothing left of it, and it never goes under that`() {
        unfold.open("a")
        frames(120)
        unfold.gap = 2
        unfold.close()
        assertFalse("the Home has the touches from now on", unfold.wanted)
        assertEquals("but it is still seen", "a", unfold.folder)
        val seen = frames(120)
        assertTrue(seen.min() >= 0f)
        assertSmooth(1f, seen)
        assertEquals(0f, unfold.open, 0f)
        assertNull(unfold.folder)
        assertEquals(-1, unfold.gap)
        assertFalse("and it asks for no more frames", frames.hasAwaiters)
    }

    @Test
    fun `it is seen until the Home has it back`() {
        // As on the main thread of a phone: what waited for a frame goes on once that frame has been drawn.
        val then = ArrayDeque<Runnable>()
        val later = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = then.addLast(block)
        }
        val unfold = Unfold(CoroutineScope(later + frames)) { time }
        fun drawn(): Float {
            while (then.isNotEmpty()) then.removeFirst().run()
            time += 8_000_000
            frames.sendFrame(time)
            return unfold.open
        }
        assertFalse(unfold.away)
        unfold.open("a")
        assertTrue("before the first frame", unfold.away)
        repeat(120) { drawn() }
        unfold.close()
        val last = generateSequence { drawn() }.take(200).indexOfFirst { it == 0f }
        assertTrue("it arrives: $last", last > 0)
        assertTrue("in its place, in the frame in which it gets there", unfold.away)
        drawn()
        assertFalse("and then it is the Home's again", unfold.away)
    }

    @Test
    fun `sent back halfway it turns where it is`() {
        unfold.open("a")
        val opening = frames(12)
        unfold.close()
        val closing = frames(4)
        assertSmooth(opening.last(), closing)
        assertTrue("it had a speed, and goes on for a moment", closing.first() > opening.last() - 0.02f)
        unfold.open("a")
        assertSmooth(closing.last(), frames(120))
        assertEquals(1f, unfold.open, 0f)
    }

    @Test
    fun `another folder begins from its own place`() {
        unfold.open("a")
        frames(120)
        unfold.close()
        frames(10)
        unfold.open("b", naming = true)
        assertEquals("b", unfold.folder)
        assertTrue(unfold.naming)
        assertTrue("closed: ${unfold.open}", unfold.open < 0.05f)
        frames(120)
        assertEquals(1f, unfold.open, 0f)
        unfold.close()
        assertFalse("nobody writes in what closes", unfold.naming)
    }

    @Test
    fun `to close what isn't open does nothing`() {
        unfold.close()
        assertFalse(frames.hasAwaiters)
        assertNull(unfold.folder)
        unfold.open("a")
        frames(5)
        unfold.shut()
        assertNull(unfold.folder)
        assertEquals(0f, unfold.open, 0f)
        assertFalse(frames.hasAwaiters)
    }

    // As on a phone 1080 wide, in pixels.
    private val grid = Grid(left = 50f, top = 120f, cellW = 245f, cellH = 270f, dockTop = 1960f, dockH = 240f, icon = 166f, room = 18f, cols = 4, dockW = 245f, under = 55f, letters = 46f)
    private val free = Rect(0f, 150f, 1080f, 2150f)
    private fun opened(count: Int, free: Rect = this.free) = grid.openedOf(count, free, title = 180f, margin = 73f, least = 21f)

    @Test
    fun `nine small icons are on the slab, as far from one edge as from the other`() {
        for (round in listOf(false, true)) {
            val minis = Minis.on(round)
            val first = minis.middle(0)
            val last = minis.middle(PEEK - 1)
            assertEquals(1f, first.x + last.x, 1e-6f)
            assertEquals(1f, first.y + last.y, 1e-6f)
            assertEquals("in the middle", 0.5f, minis.middle(4).x, 1e-6f)
            assertTrue("they don't touch", minis.pitch.x > minis.side && minis.pitch.y > minis.side)
            // The farthest corner of the first is on the slab, also on one that has no corners.
            val corner = first - Offset(minis.side / 2, minis.side / 2)
            if (round) assertTrue("${(corner - Offset(0.5f, 0.5f)).getDistance()}", (corner - Offset(0.5f, 0.5f)).getDistance() < 0.45f) else assertTrue(corner.x > 0.1f)
        }
    }

    @Test
    fun `the panel is in the middle of what is free, with the cells of the Home`() {
        for (count in 1..9) {
            val opened = opened(count)
            assertEquals(free.center, opened.panel.center)
            assertEquals("${opened.rows} rows", (count + 2) / 3, opened.rows)
            assertEquals(grid.cellW, opened.cell.width, 0f)
            assertEquals(3 * grid.cellW, opened.view.width, 0.01f)
            assertEquals("all of them are in view", opened.rows * grid.cellH, opened.view.height, 0.01f)
        }
        val narrow = opened(4, Rect(0f, 0f, 700f, 2000f))
        assertTrue("it never sticks out: ${narrow.panel}", narrow.panel.left >= -0.01f && narrow.panel.right <= 700.01f)
    }

    @Test
    fun `what is around the apps is the same on every side, in every Home`() {
        val margin = 28f
        val least = 8f
        var nearer = 0
        for ((wide, high) in listOf(360f to 780f, 411.4f to 914.3f)) for (cols in Shape.COLS) for (rows in Shape.ROWS) for (size in listOf(ICON_SIZES.start, 1f, ICON_SIZES.endInclusive)) for (letters in Lettering.entries) {
            val shape = Shape(cols, rows, 4)
            val which = "$shape on $wide, icons at $size, $letters"
            val name = 12f * letters.times * NAME_HIGH
            val fit = fit(wide, high, 28f, 24f, shape, minOf(size, largest(wide, high, 28f, 24f, shape, name).size), name)
            val grid = Grid(PAGE_SIDE, fit.top, fit.cellW, fit.cellH, fit.dockTop, fit.dockH, fit.icon, CELL_ROOM, cols, fit.dockW, NAME_GAP + name, NAME_GAP + name * NAME_STANDS)
            val free = Rect(0f, 28f, wide, high - 24f)
            for (count in listOf(2, 9, 20)) {
                val opened = grid.openedOf(count, free, title = 67.6f, margin, least)
                val panel = opened.panel
                fun icon(index: Int) = Rect(opened.view.topLeft + opened.corner(index) + opened.middle, grid.icon / 2)
                assertEquals("$which: on the left", margin, icon(0).left - panel.left, 0.01f)
                assertEquals("$which: on the right", margin, panel.right - icon(ABREAST - 1).right, 0.01f)
                // When there are more than are seen at once, the last ones are there once they have scrolled up.
                val scrolls = opened.tall - opened.view.height
                if (scrolls < 0.01f) assertEquals("$which: all of them are seen", 0f, scrolls, 0.01f) else assertTrue("$which: cut by ${opened.foot}", opened.foot > margin / 2 - 0.01f)
                assertEquals("$which: under the last names", margin, panel.bottom - (icon(count - 1).bottom + grid.letters - scrolls), 0.01f)
                assertTrue("$which: names keep off the sides, by ${opened.edge}", opened.edge > least - 0.01f)
                assertTrue("$which: no cell goes on under the edge, by ${opened.foot}", opened.foot > -0.01f)
                assertTrue("$which: on the screen, $panel", panel.left > 0f && panel.right < wide && panel.top > free.top && panel.bottom < free.bottom)
                assertTrue("$which: icons ${grid.icon} wide in cells of ${opened.cell.width}", opened.cell.width > grid.icon + 5f)
                assertTrue("$which: names over each other", opened.cell.height > CELL_ROOM + grid.icon + grid.letters)
                assertTrue("$which: farther from each other than on the Home", opened.cell.width < grid.cellW + 0.01f && opened.cell.height < grid.cellH + 0.01f)
                if (opened.cell != Size(grid.cellW, grid.cellH)) nearer++ else if (count == 2) assertEquals(which, 3 * grid.cellW, opened.view.width, 0.01f)
            }
            if (shape == Shape() && size == 1f) grid.openedOf(2, free, 67.6f, margin, least).cell.let { cell ->
                assertEquals("$which: as it comes they are as far from each other as on the Home", grid.cellW, cell.width, 0.01f)
                assertEquals("$which: and so are their rows, to the eye", grid.cellH, cell.height, 5f)
            }
        }
        assertTrue("there are Homes with much room around the icons, or this has not tried them", nearer > 20)
    }

    @Test
    fun `of more apps than there is room for, half a row says so`() {
        assertEquals(3.5f, opened(20).view.height / grid.cellH, 0.01f)
        assertEquals("on a low screen", 1.5f, opened(9, Rect(0f, 0f, 1080f, 800f)).view.height / grid.cellH, 0.01f)
        assertEquals("four are the most", 4f, opened(12).view.height / grid.cellH, 0.01f)
    }

    @Test
    fun `an app that is carried is over the place its middle is in`() {
        val opened = opened(8)
        fun middle(place: Int) = opened.view.topLeft + opened.corner(place) + Offset(opened.cell.width / 2, opened.cell.height / 2)
        for (place in 0 until 8) assertEquals(place, opened.place(middle(place), 0f))
        assertEquals("after the last there is only the last", 7, opened.place(middle(8), 0f))
        assertEquals(0, opened.place(opened.panel.topLeft, 0f))
        assertEquals(7, opened.place(opened.panel.bottomRight, 0f))
        assertEquals("they have scrolled by a row", 4, opened.place(middle(1), opened.cell.height))
    }

    /** Where the middle of the app at [index] is seen, and how large. */
    private fun Way.seen(opened: Opened, index: Int): Rect {
        val middle = opened.corner(index) + opened.middle
        val at = corner + Offset(middle.x * wide, (middle.y + lower) * high)
        val size = Offset(grid.icon * iconWide * wide / 2, grid.icon * iconHigh * high / 2)
        return Rect(at - size, at + size)
    }

    private fun assertAt(what: String, middle: Offset, side: Float, seen: Rect) {
        assertEquals("$what, x", middle.x, seen.center.x, 0.02f)
        assertEquals("$what, y", middle.y, seen.center.y, 0.02f)
        assertEquals("$what, width", side, seen.width, 0.02f)
        assertEquals("$what, height", side, seen.height, 0.02f)
    }

    @Test
    fun `each app goes from its small icon to its place, and is a square all the way`() {
        val opened = opened(9)
        val from = Rect(Offset(90f, 700f), Size(grid.icon, grid.icon))
        val minis = Minis.on(round = false)
        fun way(open: Float) = Way(from, minis, opened, opened.panel, grid.icon, open)
        for (index in 0 until 9) {
            assertAt("closed", from.topLeft + minis.middle(index) * from.width, minis.side * from.width, way(0f).seen(opened, index))
            assertAt("open", opened.view.topLeft + opened.corner(index) + opened.middle, grid.icon, way(1f).seen(opened, index))
            val half = way(0.5f).seen(opened, index)
            assertAt("halfway", (way(0f).seen(opened, index).center + way(1f).seen(opened, index).center) / 2f, half.width, half)
        }
    }

    /** A large folder over two cells by two, with the names of the apps under them or without. */
    private fun large(names: Boolean): Rect {
        val tile = Tile("f", folder = Folder(listOf("a", "b")), col = 1, row = 2, w = 2, h = 2)
        return grid.picture(tile, grid.cells(tile), names)
    }

    @Test
    fun `on a large folder a small icon is a square too, and as far from one side as from the other`() {
        for (names in listOf(true, false)) {
            val slab = large(names)
            val minis = Minis.large(slab.height / slab.width, 9)
            fun at(index: Int) = minis.square(index).let { Rect(slab.topLeft + it.topLeft * slab.width, slab.topLeft + it.bottomRight * slab.width) }
            assertEquals("from side to side", at(0).left - slab.left, slab.right - at(8).right, 0.01f)
            assertEquals("from top to bottom", at(0).top - slab.top, slab.bottom - at(8).bottom, 0.01f)
            assertEquals("a square", at(4).width, at(4).height, 0.01f)
            assertEquals("in the middle", 0f, (slab.center - at(4).center).getDistance(), 0.01f)
            assertTrue("a finger finds one and not the next: ${at(1).left - at(0).left}", at(1).left - at(0).left > slab.width * 0.28f)
            assertTrue(at(0).right < at(1).left && at(0).bottom < at(3).top && at(0).left > slab.left && at(0).top > slab.top)
        }
    }

    @Test
    fun `a finger on a large folder means the app that is there, and by its edge the folder`() {
        val slab = large(names = true)
        val high = slab.height / slab.width
        val minis = Minis.large(high, 9)
        for (index in 0 until PEEK) {
            val its = minis.square(index)
            for (at in listOf(its.center, its.topLeft, its.bottomRight, its.center + Offset(minis.pitch.x * 0.49f, -minis.pitch.y * 0.49f))) assertEquals("$index at $at", index, minis.place(at))
        }
        for (at in listOf(Offset.Zero, Offset(0.5f, 0.01f), Offset(0.99f, high / 2), Offset(0.5f, high * 1.1f))) assertNull("$at", minis.place(at))
    }

    @Test
    fun `with more apps than places the last place is for all the others`() {
        assertEquals(PEEK, Minis.large(1f, PEEK).alone)
        val more = Minis.large(1f, PEEK + 1)
        assertEquals(PEEK - 1, more.alone)
        assertEquals("nine of them are seen there, in smaller still", PEEK - 1 + PEEK, more.seen)
        assertEquals(more.side, more.square(PEEK - 2).width, 1e-6f)
        for (index in listOf(PEEK - 1, PEEK, PEEK + 5)) assertEquals("$index", Rect(more.middle(PEEK - 1), 0f), more.square(index))
        assertEquals("a small folder has none of this", PEEK, Minis.on(round = true).seen)
    }

    @Test
    fun `from a large folder each app goes to its place as from a small one`() {
        val opened = opened(9)
        for (names in listOf(true, false)) {
            val from = large(names)
            val minis = Minis.large(from.height / from.width, 9)
            for (index in 0 until 9) {
                assertAt("closed", from.topLeft + minis.middle(index) * from.width, minis.side * from.width, Way(from, minis, opened, opened.panel, grid.icon, 0f).seen(opened, index))
                val half = Way(from, minis, opened, opened.panel, grid.icon, 0.5f)
                assertAt("a square halfway", half.seen(opened, index).center, half.seen(opened, index).width, half.seen(opened, index))
                assertAt("as it is said", half.seen(opened, index).center, half.seen(opened, index).width, half.seen(index))
                assertAt("open", opened.view.topLeft + opened.corner(index) + opened.middle, grid.icon, Way(from, minis, opened, opened.panel, grid.icon, 1f).seen(opened, index))
            }
        }
    }

    @Test
    fun `nothing of an icon is ever outside of the view of the apps, which would cut it off`() {
        val icon = Rect(Offset(90f, 700f), Size(grid.icon, grid.icon))
        val folders = listOf(Minis.on(round = false), Minis.on(round = true), Minis.One).map { icon to it } +
            listOf(true, false).map(::large).map { it to Minis.large(it.height / it.width, 9) }
        for (count in listOf(1, 9)) for ((from, minis) in folders) for (step in 0..100) {
            val opened = opened(count)
            val way = Way(from, minis, opened, opened.panel, grid.icon, step / 100f)
            val half = grid.icon * way.iconHigh / 2
            val top = opened.middle.y + way.lower - half
            val bottom = opened.corner(count - 1).y + opened.middle.y + way.lower + half
            assertTrue("$count from $from, at $step: $top", top > -0.01f)
            assertTrue("$count from $from, at $step: $bottom of ${opened.view.height}", bottom < opened.view.height + 0.01f)
        }
    }

    @Test
    fun `something large grows and gives way by as much as an icon does`() {
        assertEquals(1.22f, asMuch(1.22f, 1f), 1e-6f)
        // An icon of 60 that gives way by a tenth is 6 smaller; and so is something three times as wide.
        assertEquals(6f, 180f - 180f * asMuch(0.9f, 3f), 1e-3f)
    }

    @Test
    fun `with one app left it closes into that app`() {
        val opened = opened(1)
        val from = Rect(Offset(90f, 700f), Size(grid.icon, grid.icon))
        assertAt("closed", from.center, grid.icon, Way(from, Minis.One, opened, opened.panel, grid.icon, 0f).seen(opened, 0))
    }

    @Test
    fun `the others make room as they will be when it is let go`() {
        val folder = Folder(List(6) { "app$it" })
        for (lifted in 0 until 6) for (gap in 0 until 6) {
            val after = folder.moved(folder.apps[lifted], gap).apps
            for (index in 0 until 6) assertEquals("$lifted to $gap", folder.apps[index], after[placeOf(index, lifted, gap)])
        }
        assertEquals("nothing is lifted", 3, placeOf(3, -1, 2))
        assertEquals("nor is over anything", 3, placeOf(3, 1, -1))
    }

    @Test
    fun `what goes into a folder sets off from where it was let go`() {
        val carried = Rect(Offset(130f, 655f), Size(grid.icon, grid.icon)).scaled(1.07f)
        for (slab in listOf(Rect(Offset(90f, 700f), Size(grid.icon, grid.icon)), large(names = true), large(names = false))) for (large in listOf(1f, 1.22f)) {
            val on = carried.on(slab, large)
            // As the closed folder draws it: what is on the slab grows with it, around its middle.
            val seen = Rect(slab.topLeft + on.topLeft * slab.width, slab.topLeft + on.bottomRight * slab.width).scaled(large, slab.center)
            assertAt("$large times as large", carried.center, carried.width, seen)
        }
    }

    @Test
    fun `after the ninth an app goes to a point under the last one that is seen`() {
        val minis = Minis.on(round = false)
        assertEquals(minis.side, minis.square(PEEK - 1).width, 1e-6f)
        assertEquals(minis.middle(PEEK - 1), minis.square(PEEK - 1).center)
        assertEquals(0f, minis.square(PEEK).width, 0f)
        assertEquals(minis.middle(PEEK - 1), minis.square(PEEK + 3).center)
    }
}
