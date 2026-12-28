package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.DOCKED
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Landing
import io.github.sirionero.myglass.home.Origin
import io.github.sirionero.myglass.home.Place
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Spot
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.place
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The Home in another measure: where everything goes, and how it comes back. And its pages, added, moved and taken away. */
class HomeShapeTest {
    private var made = 0
    private fun fresh() = "id${made++}"
    private fun key(name: String) = "app.$name/.Main#0"
    private fun app(id: String) = Tile(id = id, app = key(id))
    private fun widget(id: String, w: Int, h: Int) = Tile(id = id, widget = WidgetSpec(w = w, h = h), w = w, h = h)
    private fun folder(id: String, names: String) = Tile(id = id, folder = Folder(names.map { key("$id$it") }))
    private fun HomeLayout.at(id: String): Place? = tiles.firstOrNull { it.id == id }?.place
    private fun HomeLayout.places(): Map<String, Place> = tiles.associate { it.id to it.place }

    /** What is on the pages, and where, as it is seen: the tile of an app may be another one when it has come out of the dock again. */
    private fun HomeLayout.seen(): List<Pair<String, Place>> = tiles.map { (it.app ?: it.id) to it.place }.sortedBy { "$it" }

    /** Whether a page is one that a measure added: no hand keeps it, and nothing on it was there before. In a Home as a measure leaves it. */
    private fun HomeLayout.added(page: Int): Boolean = page !in kept && tiles.none { it.page == page && (was[it.id]?.page ?: page) == page }

    /** Every measure that can be chosen. */
    private val all = Shape.COLS.flatMap { cols -> Shape.ROWS.flatMap { rows -> Shape.DOCK.map { dock -> Shape(cols, rows, dock) } } }

    /** All that a Home has, wherever it is: each app as many times as it has an icon, and each widget and folder. */
    private fun HomeLayout.things(): List<String> =
        (tiles + docked).flatMap { tile -> tile.apps + listOfNotNull(tile.widget?.let { "widget ${tile.id}" }, tile.guest?.let { "guest ${tile.id}" }, tile.folder?.let { "folder ${tile.id}" }) }.sorted()

    /**
     * Where [home], which no measure has touched yet, has to have what its dock has no more place for in [other]: in its turn,
     * from the page that the Home opens on, each in the first place that is free once everything else is where it goes.
     */
    private fun checkOut(home: HomeLayout, other: HomeLayout, what: String) {
        val (out, rest) = other.tiles.partition { other.was[it.id]?.page == DOCKED }
        val turns = out.sortedBy { other.was.getValue(it.id).col }
        assertEquals(what, home.dock.drop(other.shape.dock), turns.map { it.entry })
        val opens = (0 until other.pages).filter { !other.added(it) }[home.first]
        val cells = (0 until other.shape.rows).flatMap { row -> (0 until other.shape.cols).map { col -> col to row } }
        val there = rest.toMutableList()
        for (tile in turns) {
            val free = generateSequence(opens) { it + 1 }.flatMap { page -> cells.map { (col, row) -> Place(page, col, row) } }
            assertEquals("$what: $tile", free.first { (page, col, row) -> there.none { it.covers(page, col, row, 1, 1) } }, tile.place)
            there += tile
        }
    }

    private fun check(home: HomeLayout, what: String = "") {
        val cells = HashSet<Triple<Int, Int, Int>>()
        for (tile in home.tiles) {
            assertTrue("$what: $tile is off the page of ${home.shape}", tile.place.fits(home.shape))
            for (col in tile.col until tile.col + tile.w) for (row in tile.row until tile.row + tile.h) {
                assertTrue("$what: two on $col,$row of page ${tile.page}", cells.add(Triple(tile.page, col, row)))
            }
            assertEquals("$what: $tile is one thing", 1, listOfNotNull(tile.app, tile.widget, tile.guest, tile.folder).size)
            if (tile.app != null) assertEquals("$what: an app is as large as an icon", 1 to 1, tile.w to tile.h)
        }
        val everything = home.tiles + home.docked
        assertEquals("$what: one id each", everything.size, everything.map { it.id }.toSet().size)
        for (tile in everything) tile.folder?.apps?.let { assertTrue("$what: $tile", it.size >= 2 && it.toSet().size == it.size) }
        assertTrue("$what: ${home.dock.size} in a dock of ${home.shape.dock}", home.dock.size <= home.shape.dock)
        assertEquals("$what: nothing in the dock that isn't seen", home.dock.size, home.docked.size)
        assertEquals("$what: nor kept for nothing", home.docked.count { it.folder != null }, home.dockFolders.size)
        val used = home.tiles.map { it.page }.toSet() + home.kept
        if (used.isNotEmpty()) assertEquals("$what: no page is empty but those that a hand added", (0 until home.pages).toSet(), used)
        assertTrue("$what: the Home opens on page ${home.first} of ${home.pages}", home.first in 0 until home.pages)
        assertEquals("$what: a measure that there is", home.shape.sound(), home.shape)
        assertEquals("$what: as its file gives it back", home, GlassJson.decodeFromString(HomeLayout.serializer(), GlassJson.encodeToString(HomeLayout.serializer(), home)))
    }

    /**
     * A Home with something on every cell of two pages, and a third one begun: widgets as large as fit, folders small and
     * large, apps everywhere else; a dock with no place left, one of them a folder; and a page that is not the first to open.
     */
    private fun full(shape: Shape, random: Random): HomeLayout {
        var home = HomeLayout(shape = shape)
        repeat(4) { home = home.put(widget(fresh(), random.nextInt(1, shape.cols + 1), random.nextInt(1, 4)), random.nextInt(2), random.nextInt(shape.cols), random.nextInt(shape.rows)) }
        repeat(2) { home = home.put(folder(fresh(), "abc").copy(w = 2, h = 2), random.nextInt(2), random.nextInt(shape.cols), random.nextInt(shape.rows)) }
        repeat(3) { home = home.add(folder(fresh(), "xy"), random.nextInt(2)) }
        while (home.pages < 3) home = home.add(app(fresh()))
        repeat(random.nextInt(4)) { home = home.add(app(fresh()), 2) }
        repeat(shape.dock - 1) { home = home.toDock(key(fresh()), it) }
        return home.toDock(folder(fresh(), "pq"), random.nextInt(shape.dock)).opening(random.nextInt(3))
    }

    @Test
    fun `a file says nothing of the measure the Home always had, and another one comes back from it`() {
        val home = HomeLayout().add(app("a"))
        assertEquals(Shape(4, 6, 4), home.shape)
        val text = GlassJson.encodeToString(HomeLayout.serializer(), home)
        for (word in listOf("shape", "kept", "first", "was", "wasOut")) assertFalse("$word in $text", "\"$word\"" in text)
        val other = home.reshaped(Shape(5, 7, 5)).withPage().opening(1)
        assertEquals(other, GlassJson.decodeFromString(HomeLayout.serializer(), GlassJson.encodeToString(HomeLayout.serializer(), other)))
        assertEquals(Shape(5, 7, 5), other.shape)
    }

    @Test
    fun `a measure that there isn't is the nearest that there is`() {
        assertEquals(Shape(3, 8, 6), Shape(0, 99, 7).sound())
        assertEquals(Shape(6, 4, 3), Shape(60, -1, 0).sound())
        assertEquals(Shape(6, 4, 3), HomeLayout().reshaped(Shape(60, -1, 0)).shape)
        for (shape in all) assertEquals(shape, shape.sound())
        assertEquals(4 * 5 * 4, all.size)
    }

    @Test
    fun `a Home that its file has outside its measure is brought into it`() {
        val good = full(Shape(5, 7, 5), Random(3))
        assertTrue(good.fitted() === good)
        assertTrue(HomeLayout().fitted().let { it == HomeLayout() })
        // A measure that can't be: the nearest one, and what was beyond it comes in.
        val wild = HomeLayout(
            listOf(app("a").copy(col = 7, row = 2), app("b").copy(col = 2, row = 30), widget("w", 9, 1).copy(page = 4), app("c").copy(col = 7, row = 2), app("d").copy(page = 4, w = 0)),
            "pqrstuvw".map { key("$it") },
            shape = Shape(9, 2, 0),
            kept = setOf(70),
            first = 12,
            was = mapOf("a" to Place(3, 3, 3)),
        )
        val tame = wild.fitted()
        check(tame)
        assertEquals(Shape(6, 4, 3), tame.shape)
        assertEquals(wild.things(), tame.things())
        assertEquals("the pages that had something, and the one that was kept", 3, tame.pages)
        assertEquals(setOf(2), tame.kept)
        assertEquals(mapOf("a" to Place(0, 5, 2), "b" to Place(0, 2, 3), "c" to Place(0, 4, 2), "w" to Place(1, 0, 0, 6, 1), "d" to Place(1, 0, 1)), tame.places().filterKeys { it.length == 1 })
        assertEquals("pqr".map { key("$it") }, tame.dock)
        assertEquals("five more on the first page", 5 + 3, tame.tiles.count { it.page == 0 })
        assertEquals(emptyMap<String, Place>() to emptyMap<String, Place>(), tame.was to tame.wasOut)
        assertTrue(tame.fitted() === tame)
        // As it is, but for one thing only: that one is put right, and the rest stays.
        assertEquals(good.copy(first = 0), good.copy(first = 9).fitted())
        assertEquals(good.things(), good.copy(shape = Shape(5, 7, 3)).fitted().things())
        check(good.copy(shape = Shape(5, 7, 3)).fitted())
    }

    @Test
    fun `in a larger measure nothing moves`() {
        val home = full(Shape(), Random(1))
        for (shape in all.filter { it.cols >= 4 && it.rows >= 6 && it.dock >= 4 }) {
            val larger = home.reshaped(shape)
            assertEquals(home.copy(shape = shape), larger)
            assertEquals(home, larger.reshaped(Shape()))
        }
    }

    @Test
    fun `what has no room goes as near as can be on its page`() {
        val home = HomeLayout().put(app("a"), 0, 0, 0).put(app("b"), 0, 3, 0).put(app("c"), 0, 3, 5).put(app("d"), 0, 0, 5).put(app("e"), 0, 1, 1)
        val small = home.reshaped(Shape(3, 4, 4))
        check(small)
        assertEquals(Place(0, 0, 0), small.at("a"))
        assertEquals(Place(0, 1, 1), small.at("e"))
        assertEquals("one column to the left", Place(0, 2, 0), small.at("b"))
        assertEquals("the corner", Place(0, 2, 3), small.at("c"))
        assertEquals("two rows up", Place(0, 0, 3), small.at("d"))
        assertEquals("only what moved is remembered, where it was", mapOf("b" to Place(0, 3, 0), "c" to Place(0, 3, 5), "d" to Place(0, 0, 5)), small.was)
        assertEquals(1, small.pages)
        // A place that is taken: the one beside it.
        val taken = home.put(app("f"), 0, 2, 0).reshaped(Shape(3, 6, 4))
        assertEquals(Place(0, 2, 0), taken.at("f"))
        assertEquals(Place(0, 1, 0), taken.at("b"))
    }

    @Test
    fun `and then on a page of its own, right after it`() {
        var home = HomeLayout()
        repeat(24) { home = home.add(app("a$it")) }
        home = home.add(app("z"), 1).add(app("y"), 1).opening(1)
        val small = home.reshaped(Shape(3, 4, 4))
        check(small)
        assertEquals(home.things(), small.things())
        assertEquals("twelve stay, and twelve are on the new page", listOf(12, 12, 2), (0..2).map { page -> small.tiles.count { it.page == page } })
        assertEquals("nothing goes into the room of another page", listOf(Place(2, 0, 0), Place(2, 1, 0)), listOf(small.at("z"), small.at("y")))
        assertEquals("the Home opens on the same page, which comes later now", 2, small.first)
        assertEquals(home, small.reshaped(Shape()))
        // As many pages as it takes.
        var large = HomeLayout(shape = Shape(6, 8, 4))
        repeat(48) { large = large.add(app("b$it")) }
        val four = large.add(app("z"), 1).reshaped(Shape(3, 4, 4))
        check(four)
        assertEquals(listOf(12, 12, 12, 12, 1), (0..4).map { page -> four.tiles.count { it.page == page } })
        // A page added by hand afterwards, and the pages in another order: everything still goes back.
        val later = small.withPage().pageMoved(3, 0)
        check(later)
        assertEquals(home.withPage().pageMoved(2, 0), later.reshaped(Shape()))
    }

    @Test
    fun `a widget wider than the page is as wide as the page, and comes back as it was`() {
        val home = HomeLayout().put(widget("wide", 4, 2), 0, 0, 1).put(widget("tall", 2, 6), 1, 2, 0).put(app("a"), 0, 0, 0)
        val small = home.reshaped(Shape(3, 4, 4))
        check(small)
        assertEquals(Place(0, 0, 1, 3, 2), small.at("wide"))
        assertEquals(Place(1, 1, 0, 2, 4), small.at("tall"))
        assertEquals(home, small.reshaped(Shape(4, 8, 4)).reshaped(Shape()))
        assertEquals("back to its width as soon as there is room", Place(0, 0, 1, 4, 2), small.reshaped(Shape(5, 4, 4)).at("wide"))
        assertEquals("and not to its height", Place(1, 2, 0, 2, 4), small.reshaped(Shape(5, 4, 4)).at("tall"))
    }

    @Test
    fun `the measure of before gives the Home of before`() {
        for (from in all) {
            val home = full(from, Random(from.hashCode()))
            check(home, "$from")
            for (to in all) {
                val other = home.reshaped(to)
                assertEquals("$from to $to and back", home, other.reshaped(from))
            }
        }
    }

    @Test
    fun `what a published version had moved for a measure goes back where it was`() {
        val moved = published().mapValues { (_, saved) -> readSettings(saved).settings.home }.filterValues { it.was.isNotEmpty() }
        assertTrue("0.4.0" in moved)
        for ((version, home) in moved) {
            // The largest measure there is: saved.sh makes the Home in that one, and then in a smaller.
            val before = home.reshaped(Shape(6, 8, 6))
            // The pages that the smaller one added are gone with it: those after them have the number they had.
            val pages = ((home.tiles.map { (home.was[it.id] ?: it.place).page } + home.kept).distinct() - DOCKED).sorted()
            for ((id, place) in home.was) {
                if (place.page == DOCKED) assertEquals("$version $id", home.tile(id)?.entry, before.dock[place.col])
                else assertEquals("$version $id", place.copy(page = pages.indexOf(place.page)), before.at(id))
            }
            assertEquals(version, emptyMap<String, Place>() to emptyMap<String, Place>(), before.was to before.wasOut)
            assertEquals(version, home, before.reshaped(home.shape))
        }
    }

    @Test
    fun `whatever came in between, a measure gives the same Home`() {
        val random = Random(7)
        repeat(400) {
            val home = full(all.random(random), random)
            val (one, two, three) = List(3) { all.random(random) }
            val what = "${home.shape}, then $one, $two, $three"
            assertEquals(what, home.reshaped(three), home.reshaped(one).reshaped(three))
            assertEquals(what, home.reshaped(three), home.reshaped(one).reshaped(two).reshaped(three))
            assertEquals(what, home, home.reshaped(one).reshaped(two).reshaped(three).reshaped(home.shape))
        }
    }

    @Test
    fun `with every measure nothing is lost, nothing is over anything, nothing is off the page`() {
        for (from in all) {
            val home = full(from, Random(from.hashCode() + 1))
            for (to in all) {
                val other = home.reshaped(to)
                check(other, "$from to $to")
                assertEquals("$from to $to", home.things(), other.things())
                assertEquals(to, other.shape)
                assertEquals("the pages that were there are there", home.pages, other.pages.coerceAtMost(home.pages))
            }
        }
    }

    @Test
    fun `what a hand has moved since stays where the hand put it`() {
        val home = HomeLayout().put(app("a"), 0, 0, 0).put(app("b"), 0, 3, 5).put(app("c"), 0, 1, 1).put(app("d"), 0, 0, 5)
        val small = home.reshaped(Shape(3, 4, 4))
        assertEquals(Place(0, 2, 3), small.at("b"))
        assertEquals(Place(0, 0, 3), small.at("d"))
        // Taken up and put down where it was: nothing has changed.
        assertEquals(home.places(), small.move("c", 0, 1, 1).reshaped(Shape()).places())
        // Something else moved, added or taken away: what the measure moved goes back all the same.
        assertEquals(home.places() + ("c" to Place(0, 2, 2)), small.move("c", 0, 2, 2).reshaped(Shape()).places())
        assertEquals(Place(0, 3, 5), small.add(app("new")).reshaped(Shape()).at("b"))
        assertEquals(Place(0, 3, 5), small.remove("a").reshaped(Shape()).at("b"))
        // What the measure moved, moved again by a hand: that one stays, and the other goes back.
        val touched = small.move("b", 0, 1, 2).reshaped(Shape())
        check(touched)
        assertEquals(Place(0, 1, 2), touched.at("b"))
        assertEquals(Place(0, 0, 5), touched.at("d"))
        assertEquals(emptyMap<String, Place>(), touched.was)
        // And from there on that is the Home that comes back.
        assertEquals(touched, touched.reshaped(Shape(3, 4, 4)).reshaped(Shape(6, 8, 6)).reshaped(Shape()))
    }

    @Test
    fun `what has something else where it was stays where it is`() {
        val home = HomeLayout().put(widget("w", 2, 2), 0, 2, 0).put(app("p"), 0, 1, 0).put(app("q"), 0, 1, 1)
        val three = home.reshaped(Shape(3, 6, 4))
        assertEquals("under the two apps, which have not moved", Place(0, 1, 2, 2, 2), three.at("w"))
        assertEquals(home, three.reshaped(Shape()))
        val back = three.put(app("t"), 0, 2, 0).reshaped(Shape())
        check(back)
        assertEquals(Place(0, 1, 2, 2, 2), back.at("w"))
        assertEquals(Place(0, 2, 0), back.at("t"))
        assertEquals(emptyMap<String, Place>(), back.was)
    }

    @Test
    fun `what the dock has no place for goes on the pages, and comes back in its turn`() {
        val start = HomeLayout(shape = Shape(4, 6, 6)).put(app("x"), 0, 0, 0).put(app("y"), 1, 0, 0).opening(1)
        val home = "abcd".fold(start) { home, name -> home.toDock(key("$name"), 9) }.toDock(folder("f", "pq"), 4).toDock(key("e"), 5)
        assertEquals(listOf(key("a"), key("b"), key("c"), key("d"), "folder:f", key("e")), home.dock)
        val small = home.reshaped(Shape(4, 6, 3))
        check(small)
        assertEquals(home.things(), small.things())
        assertEquals(listOf(key("a"), key("b"), key("c")), small.dock)
        val out = small.tiles.filter { it.id !in listOf("x", "y") }
        assertEquals("on the page that the Home opens, after what is there, in their turn", listOf(Place(1, 1, 0), Place(1, 2, 0), Place(1, 3, 0)), out.map { it.place })
        assertEquals(listOf(key("d"), null, key("e")), out.map { it.app })
        assertEquals("the folder is the same one", "f", out[1].id)
        assertEquals(listOf(Place(DOCKED, 3), Place(DOCKED, 4), Place(DOCKED, 5)), out.map { small.was[it.id] })
        // Two places more: two of them are back, and the last one waits where it is.
        val five = small.reshaped(Shape(4, 6, 5))
        check(five)
        assertEquals(listOf(key("a"), key("b"), key("c"), key("d"), "folder:f"), five.dock)
        assertEquals(listOf(key("e")), five.tiles.filter { it.id !in listOf("x", "y") }.map { it.app })
        assertEquals(home, five.reshaped(Shape(4, 6, 6)))
        assertEquals(home, small.reshaped(Shape(3, 4, 3)).reshaped(Shape(4, 6, 6)))
        // An app put in the dock by hand meanwhile: what came out of it stays out.
        val other = small.fromDock(key("a")).reshaped(Shape(4, 6, 6))
        check(other)
        assertEquals(listOf(key("b"), key("c")), other.dock)
        assertEquals(3, other.tiles.count { it.id !in listOf("x", "y") })
        // Another page chosen for the Home button since: they come back into the dock all the same,
        val chosen = small.opening(0)
        val six = chosen.reshaped(Shape(4, 6, 6))
        assertEquals(home.opening(0), six.copy(wasOut = emptyMap()))
        assertEquals("with the page that they were by", List(3) { Place(1, 0) }, six.docked.drop(3).map { six.wasOut[it.id] })
        assertEquals(six, chosen.reshaped(Shape(3, 4, 3)).reshaped(Shape(4, 6, 6)))
        // and in another measure they stay by the page they went to: also when the dock had them all in between.
        assertEquals(small.places(), chosen.reshaped(Shape(5, 7, 3)).places())
        assertEquals(chosen, chosen.reshaped(Shape(5, 7, 3)).reshaped(Shape(4, 6, 3)))
        assertEquals(chosen, six.reshaped(Shape(4, 6, 3)))
        assertEquals(chosen, chosen.reshaped(Shape(3, 4, 5)).reshaped(Shape(6, 8, 6)).reshaped(Shape(4, 6, 3)))
        // That page goes, and a new one comes in its turn: they come out by the one that the Home opens, as those that were never out.
        val gone = six.remove("y").add(app("n"), 1).reshaped(Shape(4, 6, 3))
        check(gone)
        assertEquals(listOf(Place(0, 1, 0), Place(0, 2, 0), Place(0, 3, 0)), gone.tiles.filter { it.id !in listOf("x", "n") }.map { it.place })
    }

    @Test
    fun `what the dock has no more place for goes from the page that opens on, in its turn, after everything else`() {
        for (from in all) {
            val home = full(from, Random(from.hashCode() + 2))
            for (to in all.filter { it.dock < from.dock }) checkOut(home, home.reshaped(to), "$from to $to")
        }
    }

    @Test
    fun `what comes out of the dock again goes where it was, also when something else was put beside it`() {
        // The page that opens is full, and there is another one. Two of six have no place in a dock of four: on a page between the two.
        var home = HomeLayout(shape = Shape(4, 6, 6))
        repeat(24) { home = home.add(app("a$it")) }
        home = "abcdef".fold(home.add(app("z"), 1)) { dock, name -> dock.toDock(key("$name"), 9) }
        val four = home.reshaped(Shape(4, 6, 4))
        assertEquals(listOf(Place(1, 0, 0), Place(1, 1, 0)), "ef".map { name -> four.tiles.single { it.app == key("$name") }.place })
        assertEquals(Place(2, 0, 0), four.at("z"))
        // An app from the list, while that page is in front: right after them. Without them it has the page for itself.
        val more = four.add(app("new"), 1)
        assertEquals(Place(1, 2, 0), more.at("new"))
        for (between in listOf(Shape(4, 6, 6), Shape(4, 6, 5), Shape(5, 7, 6), Shape(3, 4, 6), Shape(5, 7, 4))) {
            val back = more.reshaped(between).reshaped(Shape(4, 6, 4))
            check(back, "$between")
            assertEquals("$between and back", more.seen(), back.seen())
            assertEquals("$between and back", more.dock, back.dock)
        }
        // What had come out with nothing beside it, and nothing chosen since, has nothing to remember.
        assertEquals(home, four.reshaped(Shape(4, 6, 6)))
    }

    @Test
    fun `what came out of the dock and a hand has moved stays where the hand put it, wherever that is`() {
        val start = HomeLayout(shape = Shape(4, 6, 5)).put(app("x"), 0, 0, 0).put(app("y"), 1, 0, 0)
        val home = "abcde".fold(start) { home, name -> home.toDock(key("$name"), 9) }
        val four = home.reshaped(Shape(4, 6, 4))
        val out = four.tiles.single { it.app == key("e") }.id
        assertEquals(Place(0, 1, 0), four.at(out))
        // The first free place of the other page is one that a measure would give it there; and so is any other.
        for (place in listOf(Place(1, 1, 0), Place(1, 0, 1), Place(1, 3, 5), Place(0, 2, 0))) {
            val moved = four.move(out, place.page, place.col, place.row)
            val five = moved.reshaped(Shape(4, 6, 5))
            check(five, "$place")
            assertEquals("$place", place, five.at(out))
            assertEquals("$place", "abcd".map { key("$it") }, five.dock)
            assertEquals("$place", moved.seen(), five.reshaped(Shape(4, 6, 4)).seen())
        }
        // Also when everything before it is taken since, and a measure would give it that place now.
        val behind = four.move(out, 0, 2, 0).add(app("n"))
        assertEquals(Place(0, 1, 0), behind.at("n"))
        assertEquals(Place(0, 2, 0), behind.reshaped(Shape(4, 6, 5)).at(out))
        // Put back where it was, it is as if nobody had touched it.
        assertEquals(home.dock, four.move(out, 1, 1, 0).move(out, 0, 1, 0).reshaped(Shape(4, 6, 5)).dock)
        // Of two that came out, the one that was not moved is in the dock again.
        val three = home.reshaped(Shape(4, 6, 3))
        val one = three.move(three.tiles.single { it.app == key("e") }.id, 1, 1, 0).reshaped(Shape(4, 6, 5))
        check(one)
        assertEquals("abcd".map { key("$it") }, one.dock)
        assertEquals(Place(1, 1, 0), one.tiles.single { it.app == key("e") }.place)
    }

    @Test
    fun `two that come out of the dock together are two tiles`() {
        // The last of the dock comes out of it, and its tile has the id that is made for that app there.
        val full = "abcde".foldIndexed(HomeLayout(shape = Shape(4, 6, 5))) { at, home, name -> home.toDock(key("$name"), at) }
        val four = full.reshaped(Shape(4, 6, 4))
        val out = four.tiles.single()
        assertEquals(key("e") to Place(0, 0, 0), out.app to out.place)
        // Another app is left on it, and the two are a folder: the same tile. Then the first one goes back to the dock, which
        // has a place again, and the tile is the other app alone, where the measure had put the first.
        val folder = four.add(app("g")).let { it.landed(it.tiles.single { one -> one.id == "g" }, Origin.Page, Landing.Into(out.id), fresh()) }
        assertEquals(listOf(key("e"), key("g")), folder.tiles.single().folder?.apps)
        val home = folder.fromDock(key("d")).landed(Tile(id = "in the fingers", app = key("e")), Origin.In(out.id), Landing.InDock(3), fresh())
        check(home)
        assertEquals(listOf(key("a"), key("b"), key("c"), key("e")), home.dock)
        assertEquals(listOf(Tile(id = out.id, app = key("g"))), home.tiles)
        // A place less in the dock: both come out, the first one for the second time. It is not given the id it had then.
        val three = home.reshaped(Shape(4, 6, 3))
        check(three)
        assertEquals(home.things(), three.things())
        assertEquals(listOf(key("a"), key("b"), key("c")), three.dock)
        assertEquals(setOf(key("e"), key("g")), three.tiles.map { it.app }.toSet())
        assertEquals("the tile that was there is the same one", key("g"), three.tiles.single { it.id == out.id }.app)
        assertEquals(home, three.reshaped(Shape(4, 6, 4)))
        // Out of a dock that had a place for both they come as any two apps do, to the same places.
        val again = three.reshaped(Shape(6, 8, 6)).reshaped(Shape(4, 6, 3))
        check(again)
        assertEquals(three.tiles.map { it.app to it.place }, again.tiles.map { it.app to it.place })
    }

    @Test
    fun `a page added by hand stays, empty as it is`() {
        val one = HomeLayout().add(app("a")).withPage()
        check(one)
        assertEquals(2, one.pages)
        assertEquals(setOf(1), one.kept)
        // Whatever else happens on the Home.
        val busy = one.add(app("b")).move("b", 1, 0, 0).move("b", 0, 2, 2).remove("b").reshaped(Shape(3, 4, 3)).reshaped(Shape())
        check(busy)
        assertEquals(2, busy.pages)
        // A page that nobody added goes as soon as it is empty, as it always did.
        val gone = one.add(app("b"), 2).remove("b")
        assertEquals(2, gone.pages)
        // On a Home with nothing at all both pages are there, and stay.
        val none = HomeLayout().withPage()
        check(none)
        assertEquals(2, none.pages)
        assertEquals(2, none.add(app("a"), 1).remove("a").pages)
        assertEquals(3, none.withPage().pages)
    }

    @Test
    fun `a page moves among the others with all that is on it`() {
        val home = HomeLayout().put(app("a"), 0, 1, 1).put(app("b"), 1, 2, 2).put(widget("w", 2, 2), 2, 0, 3).withPage().opening(2)
        val moved = home.pageMoved(2, 0)
        check(moved)
        assertEquals(mapOf("w" to Place(0, 0, 3, 2, 2), "a" to Place(1, 1, 1), "b" to Place(2, 2, 2)), moved.places())
        assertEquals("the Home opens on the same page, where it is now", 0, moved.first)
        assertEquals("and the empty one is still the last", setOf(3), moved.kept)
        assertEquals(home, moved.pageMoved(0, 2))
        val last = home.pageMoved(3, 1)
        check(last)
        assertEquals(setOf(1), last.kept)
        assertEquals(mapOf("a" to Place(0, 1, 1), "b" to Place(2, 2, 2), "w" to Place(3, 0, 3, 2, 2)), last.places())
        assertEquals(3, last.first)
        for (pair in listOf(0 to 0, -1 to 2, 1 to 4, 9 to 0)) assertTrue("$pair", home.pageMoved(pair.first, pair.second) === home)
    }

    @Test
    fun `a page taken away leaves what it had to the others, or stays`() {
        var home = HomeLayout().put(app("a"), 0, 0, 0).put(app("b"), 1, 3, 5).put(widget("w", 2, 2), 1, 0, 0).put(app("c"), 2, 0, 0).opening(2)
        // To the page before it, each thing where it was, or as near as there is room.
        val without = home.withoutPage(1)!!
        check(without)
        assertEquals(home.things(), without.things())
        assertEquals(mapOf("a" to Place(0, 0, 0), "w" to Place(0, 1, 0, 2, 2), "b" to Place(0, 3, 5), "c" to Place(1, 0, 0)), without.places())
        // On an empty page it is all as it was: the page is the same one, a place earlier.
        val moved = home.withPage().pageMoved(3, 1)
        assertEquals(listOf(1), moved.takers(2))
        assertEquals(home.places(), moved.withoutPage(2)!!.places())
        assertEquals(listOf(0), home.takers(1))
        assertEquals("the page that opens is the same one", 1, without.first)
        // The first one, to the one after it; and then the Home opens on the first that is left.
        assertEquals(listOf(1), home.takers(0))
        assertEquals("beside the widget that is there", Place(0, 2, 0), home.withoutPage(0)!!.at("a"))
        assertEquals(0, home.opening(1).withoutPage(1)!!.first)
        // An empty one goes at once, and nothing else changes.
        val spare = home.withPage()
        assertEquals(home, spare.withoutPage(3))
        assertEquals(emptyList<Int>(), spare.takers(3))
        // Nor what another measure remembers: the measure of before gives the Home of before, as if that page had never been.
        var wide = HomeLayout().put(widget("wide", 4, 2), 0, 0, 0).put(folder("f", "abc").copy(w = 2, h = 2), 0, 0, 2)
        repeat(20) { wide = wide.add(app("a$it")) }
        val tight = wide.reshaped(Shape(3, 4, 4))
        assertTrue(tight.was.isNotEmpty())
        assertEquals(tight, tight.withPage().let { it.withoutPage(it.pages - 1) })
        assertEquals(wide, tight.withPage().let { it.withoutPage(it.pages - 1)!! }.reshaped(Shape()))
        val six = "abcdef".fold(HomeLayout(shape = Shape(4, 6, 6)).put(app("x"), 0, 0, 0)) { dock, name -> dock.toDock(key("$name"), 9) }
        assertEquals("what came out of the dock is in it again", six, six.reshaped(Shape(4, 6, 3)).withPage().let { it.withoutPage(it.pages - 1)!! }.reshaped(Shape(4, 6, 6)))
        // An empty page that was there before, between two others, and is taken away in the other measure: it is the only thing that is missing.
        val between = wide.put(app("z"), 1, 3, 5).withPage().pageMoved(2, 1)
        val narrow = between.reshaped(Shape(3, 4, 4))
        val empty = (0 until narrow.pages).single { page -> narrow.tiles.none { it.page == page } }
        assertEquals(between.withoutPage(1), narrow.withoutPage(empty)!!.reshaped(Shape()))
        // With something on it, that is where no measure has put it: from then on the Home is as it is.
        val fewer = narrow.withoutPage(narrow.pages - 1)!!
        check(fewer)
        assertEquals(between.things(), fewer.things())
        assertEquals(emptyMap<String, Place>(), fewer.was)
        // Where the others have no room for all of it, the page stays.
        repeat(22) { home = home.add(app("p$it"), 0) }
        check(home)
        assertEquals("the one place of the first page, and the page after", listOf(0, 2), home.takers(1))
        home = home.add(app("last"), 0)
        repeat(23) { home = home.add(app("q$it"), 2) }
        check(home)
        assertEquals(3, home.pages)
        assertNull(home.withoutPage(1))
        assertNull(home.takers(1))
        // The only page there is can't go, nor one that there isn't.
        assertNull(HomeLayout().add(app("a")).withoutPage(0))
        assertNull(home.withoutPage(3))
    }

    @Test
    fun `the Home button opens the page that was chosen, while it is there`() {
        val home = HomeLayout().put(app("a"), 0, 0, 0).put(app("b"), 1, 0, 0).put(app("c"), 2, 0, 0)
        assertEquals(0, home.first)
        assertEquals(2, home.opening(2).first)
        assertTrue(home.opening(3) === home)
        assertEquals("the page before it is gone", 1, home.opening(2).remove("b").first)
        assertEquals("it is gone itself: the first one", 0, home.opening(1).remove("b").first)
        assertEquals(0, home.opening(2).remove("c").first)
    }

    @Test
    fun `another page for the Home button takes nothing from what comes back`() {
        var home = HomeLayout().put(widget("w", 4, 2), 0, 0, 0)
        repeat(20) { home = home.add(app("a$it")) }
        home = home.add(app("z"), 1)
        val small = home.reshaped(Shape(3, 4, 4))
        assertEquals("the first page, the one that the measure added after it, and the second", 3, small.pages)
        assertEquals(listOf(false, true, false), (0..2).map { small.added(it) })
        // The page that the measure added: with the measure of before it is no more, and the Home opens the page it was added after.
        val added = small.opening(1)
        assertEquals(home, added.reshaped(Shape()))
        // While another measure adds such a page the Home opens that one, and the same again here.
        assertEquals(1, added.reshaped(Shape(4, 4, 4)).first)
        assertEquals(added, added.reshaped(Shape(4, 4, 4)).reshaped(Shape(3, 4, 4)))
        assertEquals(added, added.reshaped(Shape(4, 4, 6)).reshaped(Shape(5, 4, 3)).reshaped(Shape(3, 4, 4)))
        // Where it doesn't, the page it was added after: and that one it stays.
        assertEquals(0, added.reshaped(Shape(3, 8, 4)).first)
        assertEquals(small, added.reshaped(Shape(3, 8, 4)).reshaped(Shape(3, 4, 4)))
        assertEquals(small, added.reshaped(Shape(4, 4, 6)).reshaped(Shape(6, 5, 3)).reshaped(Shape(3, 4, 4)))
        // A page that was there before is the same one in every measure.
        val old = small.opening(2)
        assertEquals(home.opening(1), old.reshaped(Shape()))
        assertEquals(old, old.reshaped(Shape()).reshaped(Shape(3, 4, 4)))
        assertEquals(old, old.reshaped(Shape(3, 8, 4)).reshaped(Shape(3, 4, 4)))
    }

    @Test
    fun `whatever is done to it the Home can be drawn, and a measure and back leaves it as it was`() {
        var reshapes = 0
        var outs = 0
        repeat(100) { seed ->
            val random = Random(seed)
            var home = full(all.random(random), random)
            repeat(30) { step ->
                val before = home
                val what: String
                when (random.nextInt(12)) {
                    in 0..3 -> {
                        val from = if (random.nextInt(4) == 0 && home.docked.isNotEmpty()) Origin.Dock else Origin.Page
                        val tile = (if (from == Origin.Dock) home.docked else home.tiles).randomOrNull(random) ?: return@repeat
                        val to = when (random.nextInt(3)) {
                            0 -> Landing.InDock(random.nextInt(-1, 7))
                            1 -> Landing.Into((home.tiles + home.docked).random(random).id)
                            else -> Landing.On(Spot(random.nextInt(0, home.pages + 1), random.nextInt(-1, home.shape.cols + 1), random.nextInt(-1, home.shape.rows + 1)))
                        }
                        what = "seed $seed step $step: $tile from $from to $to"
                        home = home.landed(tile, from, to, fresh())
                        assertEquals(what, before.apps.toSet(), home.apps.toSet())
                    }
                    4 -> {
                        what = "seed $seed step $step: something new"
                        home = if (random.nextBoolean()) home.add(app(fresh()), random.nextInt(home.pages + 1)).remove("nothing") else home.put(widget(fresh(), random.nextInt(1, 5), random.nextInt(1, 4)), random.nextInt(home.pages), random.nextInt(6), random.nextInt(8))
                    }
                    5 -> {
                        val tile = home.tiles.randomOrNull(random) ?: return@repeat
                        what = "seed $seed step $step: without $tile"
                        home = home.remove(tile.id)
                    }
                    6 -> {
                        what = "seed $seed step $step: a page more"
                        home = if (home.pages < 6) home.withPage() else home
                        assertEquals(what, before.things(), home.things())
                    }
                    7 -> {
                        val (from, to) = random.nextInt(-1, home.pages + 1) to random.nextInt(-1, home.pages + 1)
                        what = "seed $seed step $step: page $from to $to"
                        home = home.pageMoved(from, to)
                        assertEquals(what, before.things(), home.things())
                        assertEquals(what, before.pages, home.pages)
                    }
                    8 -> {
                        val page = random.nextInt(-1, home.pages + 1)
                        what = "seed $seed step $step: without page $page"
                        val takers = home.takers(page)
                        home = home.withoutPage(page) ?: home
                        assertEquals(what, before.things(), home.things())
                        assertEquals(what, takers == null, home === before)
                        if (takers != null) {
                            assertEquals(what, before.pages - 1, home.pages)
                            assertTrue("$what: to $takers", takers.all { it in 0 until before.pages && it != page })
                            assertEquals("$what: to $takers", before.tiles.any { it.page == page }, takers.isNotEmpty())
                        }
                    }
                    9 -> {
                        what = "seed $seed step $step: the page that opens"
                        home = home.opening(random.nextInt(-1, home.pages + 1))
                    }
                    else -> {
                        val to = all.random(random)
                        what = "seed $seed step $step: ${home.shape} to $to"
                        home = home.reshaped(to)
                        assertEquals(what, before.things(), home.things())
                        reshapes++
                    }
                }
                check(home, what)
                // Another measure and back, from wherever the Home has come to.
                val other = all.random(random)
                val away = home.reshaped(other)
                check(away, "$what, then $other")
                if (home.was.isEmpty() && home.wasOut.isEmpty() && home.dock.size > other.dock) {
                    checkOut(home, away, "$what, then $other")
                    outs++
                }
                // Everything is where it was, what the dock has no place for here too: also when the other measure had it all in the dock.
                val back = away.reshaped(home.shape)
                assertEquals("$what, then $other and back", home.seen(), back.seen())
                assertEquals("$what, then $other and back", listOf(home.dock, home.kept, home.shape), listOf(back.dock, back.kept, back.shape))
                // The page that opens is the same one. One that a measure added goes with the page before it: where the other
                // measure adds fewer of them it is the last one that there is, and that one it stays.
                val own = (home.first downTo 0).firstOrNull { !back.added(it) }
                val opens = if (own == null) home.first else {
                    val there = (0 until away.pages).filter { !away.added(it) }[(0 until own).count { !back.added(it) }]
                    minOf(home.first, own + (there + 1 until away.pages).takeWhile { away.added(it) }.size)
                }
                assertEquals("$what, then $other and back: the page that opens", opens, back.first)
                assertEquals("$what, then $other and back", home.copy(tiles = back.tiles, was = back.was, wasOut = back.wasOut, first = back.first), back)
                assertEquals("$what, then $other and another", home.reshaped(all[step]).seen(), away.reshaped(all[step]).seen())
            }
        }
        assertTrue("$reshapes, $outs", reshapes > 300 && outs > 100)
    }
}
