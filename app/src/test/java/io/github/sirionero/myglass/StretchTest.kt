package io.github.sirionero.myglass

import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Wants
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.Grip
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Nudge
import io.github.sirionero.myglass.home.Place
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Sizes
import io.github.sirionero.myglass.home.Step
import io.github.sirionero.myglass.home.Stretch
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.arc
import io.github.sirionero.myglass.home.grips
import io.github.sirionero.myglass.home.nudged
import io.github.sirionero.myglass.home.place
import io.github.sirionero.myglass.home.stretches
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/** The size of a widget, changed by a finger on its sides and its corners. */
class StretchTest {
    private fun app(id: String, col: Int, row: Int, page: Int = 0) = Tile(id = id, app = "app.$id/.Main#0", page = page, col = col, row = row)
    private fun widget(id: String, col: Int, row: Int, w: Int, h: Int, page: Int = 0) =
        Tile(id = id, widget = WidgetSpec(w = w, h = h), page = page, col = col, row = row, w = w, h = h)

    private fun HomeLayout.at(id: String): Place? = tiles.firstOrNull { it.id == id }?.place
    private val HomeLayout.any: Sizes get() = Sizes(1..shape.cols, 1..shape.rows)

    /** A finger on [grip] of a tile, on cells of 100 by 120. */
    private fun HomeLayout.held(id: String, grip: Grip, sizes: Sizes = any) = Stretch(this, tiles.first { it.id == id }, grip, sizes, 100f, 120f)

    /** What the Home is where that finger has gone [x] to the right and [y] down, all in one go. */
    private fun Stretch.left(x: Float, y: Float): HomeLayout = home(follow(x, y))!!

    /** A page with a widget of 2 by 2 in the middle of the empty rest. */
    private val alone = HomeLayout(listOf(widget("w", 1, 2, 2, 2)))

    @Test
    fun `a side takes a cell when the finger is past the middle of it, and leaves it on the way back`() {
        val held = alone.held("w", Grip.Right)
        assertEquals(Step(0, 0), held.follow(46f, 0f))
        assertEquals(Step(1, 0), held.follow(54f, 0f))
        assertEquals(Step(1, 0), held.follow(54f, 0f, Step(1, 0)))
        assertEquals(Step(0, 0), held.follow(46f, 0f, Step(1, 0)))
        assertEquals(Step(-1, 0), held.follow(-54f, 0f))
        // Where the finger goes along the side makes no difference to it.
        assertEquals(Step(1, 0), held.follow(60f, 700f))
        assertEquals(Place(0, 1, 2, 3, 2), held.left(60f, 700f).at("w"))
    }

    @Test
    fun `a finger that trembles over the middle of a cell doesn't change its mind`() {
        val held = alone.held("w", Grip.Bottom)
        for (y in listOf(58f, 60f, 62f, 59f, 61f)) {
            assertEquals(Step(0, 0), held.follow(0f, y, Step(0, 0)))
            assertEquals(Step(0, 1), held.follow(0f, y, Step(0, 1)))
        }
    }

    @Test
    fun `the side across from the finger stays where it is`() {
        assertEquals(Place(0, 0, 2, 3, 2), alone.held("w", Grip.Left).left(-90f, 0f).at("w"))
        assertEquals(Place(0, 2, 2, 1, 2), alone.held("w", Grip.Left).left(90f, 0f).at("w"))
        assertEquals(Place(0, 1, 0, 2, 4), alone.held("w", Grip.Top).left(0f, -230f).at("w"))
        assertEquals(Place(0, 1, 2, 2, 1), alone.held("w", Grip.Bottom).left(0f, -110f).at("w"))
    }

    @Test
    fun `a corner changes the width and the height together`() {
        assertEquals(Place(0, 1, 2, 3, 4), alone.held("w", Grip.BottomRight).left(110f, 250f).at("w"))
        assertEquals(Place(0, 0, 1, 3, 3), alone.held("w", Grip.TopLeft).left(-110f, -110f).at("w"))
        assertEquals(Place(0, 1, 1, 1, 3), alone.held("w", Grip.TopRight).left(-90f, -100f).at("w"))
        assertEquals(Place(0, 2, 2, 1, 1), alone.held("w", Grip.BottomLeft).left(100f, -120f).at("w"))
    }

    @Test
    fun `it is never less than a cell, nor more than the page`() {
        for (shape in listOf(Shape(3, 4, 3), Shape(4, 6, 4), Shape(6, 8, 6))) {
            val home = HomeLayout(listOf(widget("w", 1, 1, 2, 2)), shape = shape)
            assertEquals(Place(0, 0, 0, 3, 3), home.held("w", Grip.TopLeft).left(-2000f, -2000f).at("w"))
            assertEquals(Place(0, 2, 2, 1, 1), home.held("w", Grip.TopLeft).left(2000f, 2000f).at("w"))
            assertEquals(Place(0, 1, 1, shape.cols - 1, shape.rows - 1), home.held("w", Grip.BottomRight).left(2000f, 2000f).at("w"))
            assertEquals(Place(0, 1, 1, 1, 1), home.held("w", Grip.BottomRight).left(-2000f, -2000f).at("w"))
        }
    }

    @Test
    fun `what another app allows holds from every side`() {
        val home = HomeLayout(listOf(Tile(id = "w", guest = Guest(7, "clock/.Widget#0"), col = 1, row = 2, w = 2, h = 2)))
        // From two to three cells wide, and no other height: as it says itself, in dp.
        val wants = Wants(minW = 170f, minH = 170f, resize = 1, maxResizeW = 270f)
        val grid = CellGrid(100f, 100f, 7f, 4, 6)
        val sizes = Sizes(wants.widths(2, grid), wants.heights(2, grid))
        assertEquals(Sizes(2..3, 2..2), sizes)
        assertEquals(Place(0, 0, 2, 3, 2), home.held("w", Grip.Left, sizes).left(-300f, 0f).at("w"))
        assertEquals(Place(0, 1, 2, 2, 2), home.held("w", Grip.Left, sizes).left(300f, 0f).at("w"))
        assertEquals(Place(0, 1, 2, 3, 2), home.held("w", Grip.BottomRight, sizes).left(300f, 300f).at("w"))
        assertSame(home, home.held("w", Grip.TopLeft, sizes).left(300f, 300f))
        // Its height stays: there is nothing to take in the middle of the top or of the bottom.
        assertEquals(setOf(Grip.TopLeft, Grip.Left, Grip.BottomLeft, Grip.TopRight, Grip.Right, Grip.BottomRight), home.grips(home.tiles.single(), sizes))
    }

    @Test
    fun `what is around makes room, as near as it can`() {
        val home = HomeLayout(listOf(widget("w", 0, 0, 2, 2), app("a", 2, 0), app("b", 2, 1), app("c", 0, 2)))
        val wide = home.held("w", Grip.Right).left(100f, 0f)
        assertEquals(Place(0, 0, 0, 3, 2), wide.at("w"))
        assertEquals(Place(0, 3, 0), wide.at("a"))
        assertEquals(Place(0, 3, 1), wide.at("b"))
        // As when it is put there.
        val put = home.put(home.tiles.first().copy(w = 3), 0, 0, 0)
        assertEquals(put.tiles.associate { it.id to it.place }, wide.tiles.associate { it.id to it.place })
        // Whatever doesn't move is the very same, and all is in its turn: nobody has to look at it again.
        assertEquals(listOf("w", "a", "b", "c"), wide.tiles.map { it.id })
        assertSame(home.tiles.last(), wide.tiles.last())
    }

    @Test
    fun `nothing is ever sent to another page, and the side stops before`() {
        // On a page of 3 by 4 there are two cells free, and a widget that fits nowhere else.
        val home = HomeLayout(
            listOf(widget("w", 0, 0, 1, 1), widget("x", 0, 1, 3, 1), app("a", 1, 0), app("b", 0, 2), app("c", 1, 2), app("d", 2, 2), app("e", 0, 3), app("f", 1, 3), app("z", 0, 0, page = 1)),
            shape = Shape(3, 4, 3),
        )
        // To the right there is one free cell, and one below for who is in the way.
        val wide = home.held("w", Grip.Right).left(250f, 0f)
        assertEquals(Place(0, 0, 0, 3, 1), wide.at("w"))
        assertEquals(Place(0, 2, 3), wide.at("a"))
        assertEquals(setOf("z"), wide.tiles.filter { it.page == 1 }.map { it.id }.toSet())
        // Down there is the wide one, that has no other row to go to: the side doesn't go past it either, wherever the finger is.
        for (y in listOf(70f, 130f, 260f, 400f)) assertSame(home, home.held("w", Grip.Bottom).left(0f, y))
        assertNull(home.stretched("w", Place(0, 0, 0, 1, 2)))
        // By the corner it still gets wider.
        assertEquals(Place(0, 0, 0, 3, 1), home.held("w", Grip.BottomRight).left(250f, 260f).at("w"))
    }

    @Test
    fun `a finger that goes back finds the Home as it was`() {
        val home = HomeLayout(listOf(app("a", 2, 0), widget("w", 0, 0, 2, 2), app("b", 3, 0), app("c", 2, 1), app("d", 0, 2)))
        val held = home.held("w", Grip.BottomRight)
        var now = Step(0, 0)
        for ((x, y) in listOf(60f to 0f, 190f to 100f, 30f to 260f, 210f to 20f, -120f to -130f, 3f to -4f)) now = held.follow(x, y, now)
        assertEquals(Step(0, 0), now)
        assertSame(home, held.home(now))
    }

    @Test
    fun `past the end the side gives a little, less and less`() {
        val held = alone.held("w", Grip.Right)
        // One cell is all there is on that side.
        assertEquals(37f, held.across(37f, Step(0, 0), 20f), 0f)
        assertEquals(88f, held.across(88f, Step(1, 0), 20f), 0f)
        val seen = listOf(100f, 104f, 120f, 160f, 300f, 2000f).map { held.across(it, Step(1, 0), 20f) }
        assertEquals(100f, seen.first(), 0f)
        assertEquals(seen.sorted(), seen)
        assertTrue("$seen", seen[1] > 103f && seen.last() <= 120f)
        // A step further is always less than the one before.
        assertTrue("$seen", seen[2] - seen[1] < 16f && seen[3] - seen[2] < 20f)
        // The other way there is as much to go as there are cells, and then the same.
        assertEquals(-90f, held.across(-90f, Step(-1, 0), 20f), 0f)
        assertTrue(held.across(-900f, Step(-1, 0), 20f) in -120f..-100f)
        // Up and down it doesn't go at all: only so much as it gives.
        assertTrue(held.along(500f, Step(0, 0), 20f) in 0f..20f)
        assertEquals(0f, held.along(0f, Step(0, 0), 20f), 0f)
    }

    @Test
    fun `what can't go anywhere isn't there`() {
        val corners = setOf(Grip.TopLeft, Grip.TopRight, Grip.BottomLeft, Grip.BottomRight)
        assertEquals(Grip.entries.toSet(), alone.grips(alone.tiles.single(), alone.any))
        // On a side of one cell there are only its corners.
        fun of(tile: Tile, vararg others: Tile, shape: Shape = Shape(), sizes: Sizes = Sizes(1..shape.cols, 1..shape.rows)) = HomeLayout(listOf(tile, *others), shape = shape).grips(tile, sizes)
        assertEquals(corners, of(widget("w", 1, 2, 1, 1)))
        assertEquals(corners + Grip.Top + Grip.Bottom, of(widget("w", 0, 2, 4, 1)))
        assertEquals(corners + Grip.Left + Grip.Right, of(widget("w", 1, 2, 1, 3)))
        // In the corner of the page a widget of one cell goes only the other two ways.
        assertEquals(setOf(Grip.TopRight, Grip.BottomRight, Grip.BottomLeft), of(widget("w", 0, 0, 1, 1)))
        assertEquals(setOf(Grip.TopRight, Grip.TopLeft, Grip.BottomLeft), of(widget("w", 3, 5, 1, 1)))
        // One that fills the page can only get smaller, and that from every side.
        assertEquals(Grip.entries.toSet(), of(widget("w", 0, 0, 4, 6)))
        // And one that has a single size has nothing to take.
        assertEquals(emptySet<Grip>(), of(widget("w", 1, 1, 2, 2), sizes = Sizes(2..2, 2..2)))
        assertFalse(alone.stretches(alone.tiles.single(), Sizes(2..2, 2..2)))
        assertTrue(alone.stretches(alone.tiles.single(), Sizes(2..2, 1..2)))
    }

    @Test
    fun `the arc is in a corner that goes somewhere, and that is the one below on the right if it does`() {
        fun arc(tile: Tile, sizes: Sizes = Sizes(1..4, 1..6)) = HomeLayout(listOf(tile)).arc(tile, sizes)
        assertEquals(Grip.BottomRight, arc(widget("w", 1, 2, 2, 2)))
        assertEquals("at the end of the page it gets larger from the other side", Grip.BottomLeft, arc(widget("w", 3, 5, 1, 1)))
        assertEquals("as one of another app there, as small as it can be", Grip.BottomLeft, arc(widget("w", 2, 4, 2, 2), Sizes(2..4, 2..6)))
        assertEquals("a bar in the last row that can only be higher", Grip.TopRight, arc(widget("w", 0, 5, 4, 1), Sizes(4..4, 1..3)))
        assertEquals("and in the first one", Grip.BottomRight, arc(widget("w", 0, 0, 4, 1), Sizes(4..4, 1..3)))
        // Wherever it is, however large, whatever it can have: there is an arc if there is another size, and it does something.
        for (sizes in listOf(Sizes(1..4, 1..6), Sizes(2..3, 1..2), Sizes(4..4, 1..6), Sizes(1..4, 1..1), Sizes(2..2, 2..2))) {
            for (w in sizes.wide) for (h in sizes.tall) for (col in 0..4 - w) for (row in 0..6 - h) {
                val tile = widget("w", col, row, w, h)
                val home = HomeLayout(listOf(tile))
                val arc = home.arc(tile, sizes)
                assertEquals("$tile, $sizes", home.stretches(tile, sizes), arc != null)
                if (arc == null) continue
                val held = home.held("w", arc, sizes)
                assertTrue("$tile, $sizes, $arc", listOf(Step(1, 0), Step(-1, 0), Step(0, 1), Step(0, -1)).any(held::reaches))
                assertTrue("over the button that takes it away", arc != Grip.TopLeft)
            }
        }
    }

    @Test
    fun `on a full page a widget of one cell has no other size, and a larger one can only get smaller`() {
        val shape = Shape(3, 4, 3)
        val apps = (0 until 12).map { app("a$it", it % 3, it / 3) }
        val full = HomeLayout(listOf(widget("w", 1, 1, 1, 1)) + apps.filter { it.col != 1 || it.row != 1 }, shape = shape)
        assertEquals(emptySet<Grip>(), full.grips(full.tiles.first(), full.any))
        assertFalse(full.stretches(full.tiles.first(), full.any))
        assertNull("and no arc", full.arc(full.tiles.first(), full.any))
        val large = HomeLayout(listOf(widget("w", 0, 0, 2, 2)) + apps.filter { it.col > 1 || it.row > 1 }, shape = shape)
        assertEquals(Grip.entries.toSet(), large.grips(large.tiles.first(), large.any))
        assertSame(large, large.held("w", Grip.Right).left(300f, 0f))
        assertEquals(Place(0, 0, 0, 1, 2), large.held("w", Grip.Right).left(-300f, 0f).at("w"))
        // By a corner it can also give a column for a row: who was below has the room that it leaves.
        val turned = large.held("w", Grip.BottomRight).left(-100f, 120f)
        assertEquals(Place(0, 0, 0, 1, 3), turned.at("w"))
        assertEquals(large.tiles.size, turned.tiles.size)
        assertTrue(turned.tiles.all { it.page == 0 })
    }

    @Test
    fun `a widget of myGlass has its size in its file too, and the editor leaves it as it is`() {
        val after = alone.stretched("w", Place(0, 0, 2, 3, 1))!!
        val spec = after.tiles.single().widget!!
        assertEquals(3 to 1, spec.w to spec.h)
        assertEquals(Place(0, 0, 2, 3, 1), after.replace("w", spec.copy(name = mapOf("it" to "Mio"))).at("w"))
    }

    @Test
    fun `without a finger it gets a cell more or less, and only where it can`() {
        val tile = alone.tiles.single()
        assertEquals(Place(0, 1, 2, 3, 2), alone.nudged(tile, Nudge.Wider, alone.any))
        assertEquals(Place(0, 1, 2, 1, 2), alone.nudged(tile, Nudge.Narrower, alone.any))
        assertEquals(Place(0, 1, 2, 2, 3), alone.nudged(tile, Nudge.Taller, alone.any))
        assertEquals(Place(0, 1, 2, 2, 1), alone.nudged(tile, Nudge.Shorter, alone.any))
        // At the edge of the page it gets wider and taller from the other side.
        val corner = HomeLayout(listOf(widget("w", 3, 5, 1, 1)))
        assertEquals(Place(0, 2, 5, 2, 1), corner.nudged(corner.tiles.single(), Nudge.Wider, corner.any))
        assertEquals(Place(0, 3, 4, 1, 2), corner.nudged(corner.tiles.single(), Nudge.Taller, corner.any))
        assertNull(corner.nudged(corner.tiles.single(), Nudge.Narrower, corner.any))
        assertNull(corner.nudged(corner.tiles.single(), Nudge.Shorter, corner.any))
        // All that there is one after the other: as wide as the page, whatever side it began from.
        var home = HomeLayout(listOf(widget("w", 2, 1, 1, 1)))
        while (true) home = home.nudged(home.tiles.single(), Nudge.Wider, home.any)?.let { home.stretched("w", it) } ?: break
        assertEquals(Place(0, 0, 1, 4, 1), home.at("w"))
    }

    @Test
    fun `an app and a folder have no size to change, and neither has what isn't there`() {
        val home = HomeLayout(listOf(app("a", 0, 0), Tile(id = "f", folder = Folder(listOf("x/.A#0", "y/.A#0")), col = 1)))
        assertNull(home.stretched("a", Place(0, 0, 0, 2, 1)))
        assertNull(home.stretched("f", Place(0, 1, 0, 2, 2)))
        assertNull(home.stretched("gone", Place(0, 0, 0, 2, 1)))
        assertNull(alone.stretched("w", Place(1, 1, 2, 3, 2)))
        assertNull(alone.stretched("w", Place(0, 2, 2, 3, 2)))
    }

    @Test
    fun `in another measure of the Home a new size stays, and so does what made room for it`() {
        // Five columns make four, and the wide widget with them; the hand then makes it narrower still.
        val home = HomeLayout(listOf(widget("w", 0, 0, 5, 1), app("a", 0, 1), app("b", 4, 2)), shape = Shape(5, 6, 4))
        val small = home.reshaped(Shape(4, 6, 4))
        assertEquals(Place(0, 0, 0, 4, 1), small.at("w"))
        assertEquals(home.at("w"), small.reshaped(home.shape).at("w"))
        val narrow = small.stretched("w", Place(0, 0, 0, 2, 1))!!
        val back = narrow.reshaped(home.shape)
        assertEquals(Place(0, 0, 0, 2, 1), back.at("w"))
        // What the measure had moved, and the hand hasn't, goes back as ever.
        assertEquals(home.at("b"), back.at("b"))
        // And what a hand's widget has pushed aside is where it was pushed.
        val tall = small.stretched("w", Place(0, 0, 0, 4, 2))!!
        assertEquals(Place(0, 0, 2), tall.at("a"))
        assertEquals(Place(0, 0, 2), tall.reshaped(home.shape).at("a"))
        assertEquals(Place(0, 0, 0, 4, 2), tall.reshaped(home.shape).at("w"))
    }

    /** A Home in any measure, nearly full, with widgets of any size and folders of both. */
    private fun random(r: Random): HomeLayout {
        var made = 0
        var home = HomeLayout(shape = Shape(Shape.COLS.random(r), Shape.ROWS.random(r), Shape.DOCK.random(r)))
        val pages = r.nextInt(1, 4)
        for (page in 0 until pages) {
            val cells = home.shape.cols * home.shape.rows
            var left = cells - r.nextInt(0, cells / 2)
            for (attempt in 0 until 60) {
                val w = if (r.nextInt(4) == 0) r.nextInt(1, home.shape.cols + 1) else 1
                val h = if (r.nextInt(4) == 0) r.nextInt(1, home.shape.rows + 1) else 1
                if (w * h > left) continue
                val id = "id${made++}"
                val tile = when {
                    w * h == 1 && r.nextInt(8) > 0 -> app(id, 0, 0)
                    r.nextInt(6) == 0 -> Tile(id = id, folder = Folder(listOf("$id.x/.A#0", "$id.y/.A#0")), w = if (w * h == 1) 1 else 2, h = if (w * h == 1) 1 else 2)
                    r.nextBoolean() -> Tile(id = id, guest = Guest(made, "$id/.Widget#0"), w = w, h = h)
                    else -> widget(id, 0, 0, w, h)
                }
                val spots = (0..home.shape.rows - tile.h).flatMap { row -> (0..home.shape.cols - tile.w).map { it to row } }
                val (col, row) = spots.filter { (col, row) -> home.tiles.none { it.covers(page, col, row, tile.w, tile.h) } }.randomOrNull(r) ?: continue
                home = home.copy(tiles = home.tiles + tile.copy(page = page, col = col, row = row))
                left -= tile.w * tile.h
                if (left <= 0) break
            }
        }
        return home.copy(tiles = home.tiles.shuffled(r))
    }

    /** Whatever a finger does to a widget, from whatever side: thousands of them, on Homes of every measure. */
    @Test
    fun `however the sides are dragged nothing is lost, nothing is over anything, and it all comes back`() {
        var steps = 0
        var pushed = 0
        var stopped = 0
        for (seed in 0 until 3000) {
            val r = Random(seed)
            val home = random(r)
            val tile = home.tiles.filter { it.widget != null || it.guest != null }.randomOrNull(r) ?: continue
            val any = home.any
            fun around(now: Int, all: IntRange) = if (r.nextBoolean()) all else r.nextInt(all.first, now + 1)..r.nextInt(now, all.last + 1)
            val sizes = if (tile.widget != null) any else Sizes(around(tile.w, any.wide), around(tile.h, any.tall))
            val there = home.grips(tile, sizes)
            val grip = Grip.entries.random(r)
            val cellW = 60f + r.nextInt(80)
            val cellH = 70f + r.nextInt(70)
            val held = Stretch(home, tile, grip, sizes, cellW, cellH)
            var x = 0f
            var y = 0f
            var now = Step(0, 0)
            val what = { "seed $seed, $grip of ${tile.place} in ${home.shape}, a finger at $x,$y on cells of $cellW by $cellH, $sizes" }
            repeat(12) {
                x = (r.nextFloat() * 2 - 1) * cellW * home.shape.cols
                y = (r.nextFloat() * 2 - 1) * cellH * home.shape.rows
                now = held.follow(x, y, now)
                assertTrue(what(), held.reaches(now))
                val after = held.home(now)
                assertNotNull(what(), after)
                val place = held.place(now)
                assertEquals(what(), place, after!!.at(tile.id))
                // The sides that the finger doesn't hold are where they were.
                if (grip.right <= 0) assertEquals(what(), tile.col + tile.w, place.col + place.w)
                if (grip.right >= 0) assertEquals(what(), tile.col, place.col)
                if (grip.down <= 0) assertEquals(what(), tile.row + tile.h, place.row + place.h)
                if (grip.down >= 0) assertEquals(what(), tile.row, place.row)
                assertTrue(what(), place.w in sizes.wide && place.h in sizes.tall)
                check(home, after, tile, what)
                // Nothing that it can have is nearer to the finger, but for a hair.
                fun far(step: Step) = Math.hypot(if (grip.right == 0) 0.0 else (x - step.right * cellW).toDouble(), if (grip.down == 0) 0.0 else (y - step.down * cellH).toDouble())
                for (right in -6..6) for (down in -8..8) Step(right, down).let {
                    if (held.reaches(it)) assertTrue("${what()}: $it is nearer than $now", far(it) > far(now) - 0.07 * minOf(cellW, cellH))
                }
                // What is seen of the side is the finger, or where the side ends and a little more.
                val seenX = held.across(x, now, 20f)
                val seenY = held.along(y, now, 20f)
                assertTrue(what(), seenX == x || abs(seenX - now.right * cellW) <= 20f)
                assertTrue(what(), seenY == y || abs(seenY - now.down * cellH) <= 20f)
                if (grip.right != 0 && seenX != x) stopped++
                steps++
                if (after.tiles.any { it.id != tile.id && it.place != home.at(it.id) }) pushed++
                // What isn't there to take doesn't go anywhere. In the middle of a side of one cell it isn't, and yet it goes.
                if (grip !in there && (grip.right != 0 && grip.down != 0)) assertSame(what(), home, after)
                // Saved, and read again, it is a Home as any other.
                assertEquals(what(), after.tiles.toSet(), after.fitted().tiles.toSet())
            }
            now = held.follow(0f, 0f, now)
            assertEquals(what(), Step(0, 0), now)
            assertSame(what(), home, held.home(now))
        }
        // It was worth it: there was nearly always something in the way, and often no room for it.
        assertTrue("$steps steps, $pushed with something pushed aside, $stopped at the end", steps > 25_000 && pushed > steps / 5 && stopped > steps / 5)
    }

    private fun check(before: HomeLayout, after: HomeLayout, tile: Tile, what: () -> String) {
        assertEquals(what(), before.tiles.map { it.id }, after.tiles.map { it.id })
        assertEquals(what(), before.copy(tiles = emptyList()), after.copy(tiles = emptyList()))
        val taken = mutableSetOf<Triple<Int, Int, Int>>()
        for ((old, new) in before.tiles.zip(after.tiles)) {
            assertTrue("${what()}: $new is off the page", new.place.fits(after.shape))
            for (col in new.col until new.col + new.w) for (row in new.row until new.row + new.h) assertTrue("${what()}: $new is over something else", taken.add(Triple(new.page, col, row)))
            assertEquals("${what()}: $old", old.page, new.page)
            if (old.id == tile.id) continue
            // The others are what they were, wherever they are now; and who wasn't in the way didn't move.
            assertEquals("${what()}: $old", old, new.copy(col = old.col, row = old.row))
            val now = after.at(tile.id)!!
            if (!old.covers(now.page, now.col, now.row, now.w, now.h)) assertSame("${what()}: $old", old, new)
        }
    }
}
