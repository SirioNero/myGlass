package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.FolderKind
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.LONGEST_NAME
import io.github.sirionero.myglass.home.Landing
import io.github.sirionero.myglass.home.Origin
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Spot
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.asName
import io.github.sirionero.myglass.search.AppKind
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The measure of the Home when nobody has chosen another. */
private val COLS = Shape().cols
private val DOCK = Shape().dock
private val ROWS = Shape().rows

/** What happens to the folders of the Home, and to the apps in them. */
class FolderTest {
    private fun key(name: String) = "app.$name/.Main#0"
    private fun keys(names: String) = names.map { key("$it") }
    private fun app(id: String) = Tile(id = id, app = key(id))
    private fun folder(id: String, names: String) = Tile(id = id, folder = Folder(keys(names)))

    /** Three apps along the top, and a folder with three others under them. */
    private val home = HomeLayout().add(app("a")).add(app("b")).add(app("c")).put(folder("f", "xyz"), 0, 1, 1)

    private fun HomeLayout.apps(id: String): List<String>? = tile(id)?.folder?.apps
    private fun HomeLayout.at(app: String): Spot? = tiles.firstOrNull { it.app == key(app) }?.let { Spot(it.page, it.col, it.row) }

    private fun HomeLayout.places(names: String): List<Spot?> = names.map { at(it.toString()) }

    private fun check(home: HomeLayout) {
        for (tile in home.tiles) {
            assertTrue("$tile is off the page", tile.col >= 0 && tile.row >= 0 && tile.col + tile.w <= COLS && tile.row + tile.h <= ROWS)
            assertTrue("$tile overlaps", home.tiles.none { it.id != tile.id && it.covers(tile.page, tile.col, tile.row, tile.w, tile.h) })
        }
        assertEquals("no empty page in between", home.tiles.map { it.page }.toSet().size.coerceAtLeast(1), home.pages)
        val all = home.tiles + home.docked
        assertEquals("one id each", all.size, all.map { it.id }.toSet().size)
        for (tile in all) tile.folder?.apps?.let { assertTrue("$tile", it.size >= 2 && it.toSet().size == it.size) }
        for (tile in home.docked) assertEquals("in the dock everything is as small as an icon", 1 to 1, tile.w to tile.h)
        assertEquals("nothing in the dock that isn't seen", home.dock.size, home.docked.size)
        assertEquals("nor kept for nothing", home.docked.count { it.folder != null }, home.dockFolders.size)
        assertTrue(home.dock.size <= DOCK)
    }

    @Test
    fun `an app put on another makes a folder of the two, in its place`() {
        val made = home.landed(home.tile("a")!!, Origin.Page, Landing.Into("c"), "new")
        check(made)
        assertEquals(keys("ca"), made.apps("c"))
        assertEquals("nothing else moves", listOf(home.tile("b"), home.tile("f")), made.tiles.filter { it.id in listOf("b", "f") })
        assertEquals(Spot(0, 2, 0), made.tile("c")!!.let { Spot(it.page, it.col, it.row) })
        assertEquals("not yet called anything", Folder(keys("ca")), made.tile("c")!!.folder)
    }

    @Test
    fun `an app put on a folder goes in after the others, and once`() {
        val more = home.landed(home.tile("a")!!, Origin.Page, Landing.Into("f"), "new")
        check(more)
        assertEquals(keys("xyza"), more.apps("f"))
        assertNull(more.tile("a"))
        // The same app was on the Home too.
        val twice = more.add(app("a")).landed(app("a"), Origin.Page, Landing.Into("f"), "new")
        assertEquals(more, twice)
    }

    @Test
    fun `what can't go in changes nothing`() {
        val widget = Tile("w", widget = WidgetSpec(w = 2, h = 2), w = 2, h = 2)
        val with = home.add(widget)
        assertEquals("a widget", with, with.landed(with.tile("w")!!, Origin.Page, Landing.Into("f"), "new"))
        assertEquals("an app on a widget", with, with.landed(app("a"), Origin.Page, Landing.Into("w"), "new"))
        assertEquals("a folder in another", home, home.landed(home.tile("f")!!, Origin.Page, Landing.Into("a"), "new"))
        assertEquals("one on itself", home, home.landed(app("a"), Origin.Page, Landing.Into("a"), "new"))
        assertEquals("one that isn't there any more", home, home.landed(app("gone"), Origin.Page, Landing.Into("a"), "new"))
        assertEquals("on one that isn't there any more", home, home.landed(app("a"), Origin.Page, Landing.Into("gone"), "new"))
        assertEquals("out of one it isn't in", home, home.landed(app("a"), Origin.In("f"), Landing.On(Spot(0, 3, 3)), "new"))
        assertEquals("back in its own", home, home.landed(app("x"), Origin.In("f"), Landing.Into("f"), "new"))
    }

    @Test
    fun `an app goes out of a folder to wherever it is put`() {
        val out = home.landed(app("y"), Origin.In("f"), Landing.On(Spot(0, 3, 5)), "new")
        check(out)
        assertEquals(keys("xz") to Spot(0, 3, 5), out.apps("f") to out.at("y"))
        assertEquals("new", out.tiles.first { it.app == key("y") }.id)
        val dock = home.landed(app("y"), Origin.In("f"), Landing.InDock(0), "new")
        check(dock)
        assertEquals(keys("xz") to keys("y"), dock.apps("f") to dock.dock)
        val other = home.landed(app("y"), Origin.In("f"), Landing.Into("b"), "new")
        check(other)
        assertEquals(keys("xz") to keys("by"), other.apps("f") to other.apps("b"))
    }

    @Test
    fun `a folder left with one app is that app, in the same place, and with none it isn't there`() {
        val one = home.without { it == key("x") || it == key("z") }
        check(one)
        assertEquals(Tile(id = "f", app = key("y"), col = 1, row = 1), one.tile("f"))
        assertEquals(home.remove("f"), home.without { it in keys("xyz") })
        // Large, it takes one cell again.
        val large = home.resized("f", 2, 2)
        assertEquals(Tile(id = "f", app = key("y"), col = 1, row = 1), large.without { it == key("x") || it == key("z") }.tile("f"))
        // The last but one is put on the last: it is where it was, and there is no folder in a folder.
        val two = HomeLayout().add(folder("f", "xy"))
        val same = two.landed(app("x"), Origin.In("f"), Landing.On(Spot(0, 1, 0)), "new")
        check(same)
        assertEquals(listOf(key("y"), key("x")), same.tiles.map { it.app })
        // Of a page that had nothing else.
        assertEquals(HomeLayout(), two.without { true })
    }

    @Test
    fun `a folder can be in the dock, be made there and leave it`() {
        val dock = HomeLayout(dock = keys("pqrs")).add(app("a")).add(app("b"))
        val full = dock.landed(app("a"), Origin.Page, Landing.InDock(1), "new")
        assertEquals("there is no room", dock, full)
        val made = dock.landed(app("a"), Origin.Page, Landing.Into(dock.docked[1].id), "new")
        check(made)
        assertEquals("but on one of its apps there is", keys("qa"), made.apps("new"))
        assertEquals(listOf(key("p"), "folder:new", key("r"), key("s")), made.dock)
        val more = made.landed(app("b"), Origin.Page, Landing.Into("new"), "other")
        check(more)
        assertEquals(keys("qab"), more.apps("new"))
        val moved = more.landed(more.docked[1], Origin.Dock, Landing.InDock(3), "other")
        check(moved)
        assertEquals(listOf(key("p"), key("r"), key("s"), "folder:new"), moved.dock)
        val out = moved.landed(moved.docked[3], Origin.Dock, Landing.On(Spot(0, 2, 2)), "other")
        check(out)
        assertEquals(keys("prs") to keys("qab"), out.dock to out.apps("new"))
        assertEquals(HomeLayout(dock = keys("prs")).put(folder("new", "qab"), 0, 2, 2), out)
        val back = out.landed(out.tile("new")!!, Origin.Page, Landing.InDock(0), "other")
        check(back)
        assertEquals(listOf("folder:new") + keys("prs"), back.dock)
        // Emptied there it is an app of the dock, as those that were always there.
        assertEquals(HomeLayout(dock = keys("bprs")), back.without { it in keys("qa") })
        assertEquals(HomeLayout(dock = keys("prs")), back.without { it in keys("qab") })
        assertEquals(HomeLayout(dock = keys("prs")), back.fromDock("folder:new"))
    }

    @Test
    fun `an app of the dock put on a page is another tile than the one it was`() {
        val dock = HomeLayout(dock = keys("pq"))
        val out = dock.landed(dock.docked[0], Origin.Dock, Landing.On(Spot(0, 0, 0)), "new")
        assertEquals(HomeLayout(dock = keys("q")).add(Tile("new", app = key("p"))), out)
        // It can go back to the dock while the other one stays.
        check(out.toDock(key("p"), 0))
    }

    @Test
    fun `an app is followed into a folder, and in it is there once`() {
        val old = home.add(Tile("w", widget = WidgetSpec())).landed(app("a"), Origin.Page, Landing.InDock(0), "new")
            .landed(app("b"), Origin.Page, Landing.Into(home.toDock(key("a"), 0).docked[0].id), "g")
        check(old)
        val there = keys("cxy") + listOf("app.z/.New#0", "app.a/.New#0", key("b"))
        val now = old.following(there)
        check(now)
        assertEquals(keys("xy") + "app.z/.New#0", now.apps("f"))
        assertEquals(listOf("app.a/.New#0", key("b")), now.apps("g"))
        assertEquals(now, now.following(there))
        assertEquals("nobody gone", now, now.without { it !in there })
        // Two icons of one app, that has only one now.
        val both = HomeLayout().add(Tile("f", folder = Folder(listOf("app.x/.One#0", "app.x/.Two#0"))))
        assertEquals(listOf(Tile("f", app = "app.x/.New#0")), both.following(listOf("app.x/.New#0")).tiles)
    }

    @Test
    fun `every app of the Home is told, wherever it is`() {
        val all = home.toDock(folder("d", "pq"), 0).toDock(key("r"), 1).add(Tile("w", widget = WidgetSpec()))
        assertEquals(keys("pqrabcxyz"), all.apps)
        assertEquals(listOf("f", "d", null), listOf("f", "d", "gone").map { all.tile(it)?.id })
    }

    @Test
    fun `an app taken out of a folder goes as near to it as there is room`() {
        val out = home.takenOut("f", key("y"), 0, "new")
        check(out)
        assertEquals(keys("xz") to Spot(0, 0, 1), out.apps("f") to out.at("y"))
        assertEquals("not one of its own", home, home.takenOut("f", key("a"), 0, "new"))
        assertEquals("nor a folder", home, home.takenOut("a", key("a"), 0, "new"))
        // On a full page there is no room but on the next one.
        var full = HomeLayout().put(folder("f", "xy"), 0, 0, 0)
        repeat(COLS * ROWS - 1) { full = full.add(app("$it")) }
        val next = full.takenOut("f", key("x"), 0, "new")
        check(next)
        assertEquals(key("y") to Spot(1, 0, 0), next.tile("f")!!.app to next.at("x"))
        // From the dock, to the page in view.
        val dock = full.add(app("last")).toDock(folder("d", "pqr"), 0).takenOut("d", key("q"), 1, "new")
        check(dock)
        assertEquals(keys("pr") to Spot(1, 1, 0), dock.apps("d") to dock.at("q"))
    }

    @Test
    fun `a folder taken apart leaves its apps from its place on`() {
        var next = 0
        val apart = home.split("f", 0) { "new${next++}" }
        check(apart)
        assertEquals(listOf(Spot(0, 1, 1), Spot(0, 2, 1), Spot(0, 3, 1)), apart.places("xyz"))
        assertEquals(6, apart.tiles.size)
        val large = home.resized("f", 2, 2).split("f", 0) { "new${next++}" }
        check(large)
        assertEquals("the place it leaves is free too", listOf(Spot(0, 1, 1), Spot(0, 2, 1), Spot(0, 3, 1)), large.places("xyz"))
        // Not before it, where there would be room, and on the page after when it is full.
        val end = HomeLayout().add(app("a")).put(folder("f", "xyz"), 0, 3, 5).split("f", 0) { "new${next++}" }
        check(end)
        assertEquals(listOf(Spot(0, 3, 5), Spot(1, 0, 0), Spot(1, 1, 0)), end.places("xyz"))
        // In the dock there is room for one, and the others go where the user is.
        val dock = HomeLayout(dock = keys("pqr")).toDock(folder("d", "xyz"), 1).add(app("a")).split("d", 0) { "new${next++}" }
        check(dock)
        assertEquals(keys("pxqr"), dock.dock)
        assertEquals(listOf(Spot(0, 1, 0), Spot(0, 2, 0)), dock.places("yz"))
        assertEquals("an app is no folder", home, home.split("a", 0) { "new" })
    }

    @Test
    fun `what a full page has no room for is on another one, and the Home is told which`() {
        var next = 0
        fun fresh() = "new${next++}"
        assertNull("there is room", home.takenOut("f", key("y"), 0, fresh()).beyond(0, home))
        assertNull(home.split("f", 0, ::fresh).beyond(0, home))
        var full = HomeLayout().put(folder("f", "xyz"), 0, 1, 1)
        repeat(COLS * ROWS - 1) { full = full.add(app("$it")) }
        val out = full.takenOut("f", key("y"), 0, "out")
        assertEquals("out" to 1, out.beyond(0, full)?.let { it.id to it.page })
        val apart = full.split("f", 0, ::fresh)
        assertEquals(key("y") to 1, apart.beyond(0, full)?.let { it.app to it.page })
        // Room after it for one of the two that come out: the Home goes where the other is.
        val less = full.remove("20")
        assertEquals(key("z") to 1, less.split("f", 0, ::fresh).beyond(0, less)?.let { it.app to it.page })
        // Out of the dock they go to the page in view, whichever it is, or after it.
        val dock = full.add(app("last")).toDock(folder("d", "pqr"), 0)
        assertNull(dock.split("d", 1, ::fresh).beyond(1, dock))
        assertEquals(1, dock.split("d", 0, ::fresh).beyond(0, dock)?.page)
    }

    @Test
    fun `a folder can be large, and what it comes to cover makes room`() {
        fun HomeLayout.cells(id: String) = tile(id)!!.run { Spot(page, col, row) to (w to h) }
        val large = home.grown("f", true)
        check(large)
        assertEquals(Spot(0, 1, 1) to (2 to 2), large.cells("f"))
        assertTrue(large.tile("f")!!.large && !home.tile("f")!!.large)
        assertEquals("and small again it is as it was", home, large.grown("f", false))
        // By the last cell of a page there is room for it on the other side.
        val end = HomeLayout().add(app("a")).put(folder("f", "xyz"), 0, 3, 5).grown("f", true)
        check(end)
        assertEquals(Spot(0, 2, 4) to (2 to 2), end.cells("f"))
        // Among others: they go near, and on a full page to the next one.
        var full = HomeLayout().put(folder("f", "xyz"), 0, 0, 0)
        repeat(COLS * ROWS - 1) { full = full.add(app("$it")) }
        val pushed = full.grown("f", true)
        check(pushed)
        assertEquals(Spot(0, 0, 0) to (2 to 2), pushed.cells("f"))
        assertEquals("three of them", 3, pushed.tiles.count { it.page == 1 })
        assertEquals(full.apps.sorted(), pushed.apps.sorted())
        assertEquals("an app stays an app", home, home.grown("a", true))
        // What goes into it doesn't change it; in the dock it is as the others there.
        val more = large.landed(app("a"), Origin.Page, Landing.Into("f"), "new")
        assertEquals(large.cells("f"), more.cells("f"))
        val dock = large.landed(large.tile("f")!!, Origin.Page, Landing.InDock(0), "new")
        check(dock)
        assertEquals(dock, dock.grown("f", true))
        val back = dock.landed(dock.docked[0], Origin.Dock, Landing.On(Spot(0, 1, 1)), "new")
        assertEquals(home.cells("f"), back.cells("f"))
    }

    @Test
    fun `a folder has one of its two sizes, whatever is in the file`() {
        fun sound(tile: Tile) = HomeLayout(tiles = listOf(tile)).folded().tiles.single().run { w to h }
        for ((w, h) in listOf(1 to 1, 2 to 1, 1 to 3, 0 to 0)) assertEquals("$w $h", 1 to 1, sound(folder("f", "xyz").copy(w = w, h = h)))
        for ((w, h) in listOf(2 to 2, 4 to 3)) assertEquals("$w $h", 2 to 2, sound(folder("f", "xyz").copy(w = w, h = h)))
        assertEquals("a widget is as large as it is", 4 to 1, sound(Tile("w", widget = WidgetSpec(w = 4, h = 1), w = 4, h = 1)))
    }

    @Test
    fun `the apps of a folder change places in it`() {
        fun order(app: String, to: Int) = home.arranged("f", key(app), to).apps("f")
        assertEquals(keys("yxz"), order("x", 1))
        assertEquals(keys("yzx"), order("x", 2))
        assertEquals(keys("zxy"), order("z", 0))
        assertEquals("no farther than the end", keys("yzx"), order("x", 99))
        assertEquals("one of its own", keys("xyz"), order("a", 0))
        assertEquals(home, home.arranged("a", key("a"), 0))
    }

    @Test
    fun `an app takes its place among those that are seen, and the others don't count`() {
        // In capitals those of a profile that is locked.
        fun order(names: String, app: Char, to: Int): String {
            val home = HomeLayout().add(folder("f", names))
            val now = home.arranged("f", key("$app"), to) { key -> key.removePrefix("app.").first().isLowerCase() }.apps("f")!!
            assertEquals("nobody is lost", home.apps("f")!!.toSet(), now.toSet())
            return now.joinToString("") { it.removePrefix("app.").take(1) }
        }
        assertEquals("the last of those seen is the last", "bPa", order("abP", 'a', 1))
        assertEquals("Pba", order("aPb", 'a', 1))
        assertEquals("the first is before the first", "Pcab", order("Pabc", 'c', 0))
        assertEquals("aPcbQ", order("aPbQc", 'c', 1))
        for ((names, app, to) in listOf(Triple("aPbQc", 'a', 0), Triple("aPbQc", 'b', 1), Triple("aPbQc", 'c', 2), Triple("PaQ", 'a', 0))) {
            assertEquals("where it was already, nothing moves", names, order(names, app, to))
        }
        // One by one from one end to the other, and back: it is seen in each of the places, whatever is between them.
        var names = "PaQbRSc"
        for (to in listOf(1, 2, 1, 0)) {
            names = order(names, 'a', to)
            assertEquals(to, names.filter { it.isLowerCase() }.indexOf('a'))
        }
    }

    @Test
    fun `a folder has the name that the user writes, until they take it away`() {
        val games = home.kind("f", FolderKind.Games)
        val mine = games.named("f", "  Mine  ")
        assertEquals("Mine" to FolderKind.Games, mine.tile("f")!!.folder!!.let { it.name to it.kind })
        assertEquals(games, mine.named("f", "   "))
        assertEquals(games, mine.named("f", null))
        assertEquals("n".repeat(LONGEST_NAME), home.named("f", "n".repeat(500)).tile("f")!!.folder!!.name)
        val dock = HomeLayout().toDock(folder("d", "xy"), 0)
        assertEquals("Mine", dock.named("d", "Mine").docked.single().folder!!.name)
        // It goes with the folder, and with what is in it.
        assertEquals(mine.tile("f")!!.folder!!.copy(apps = keys("xyza")), mine.landed(app("a"), Origin.Page, Landing.Into("f"), "new").tile("f")!!.folder)
        assertEquals("an app has its own", home, home.named("a", "Mine"))
    }

    @Test
    fun `a name that is pasted is cut where it is too long, and is on one line`() {
        fun kept(text: String) = home.named("f", text).tile("f")!!.folder!!.name
        assertEquals("Bills and letters", kept("\nBills\nand letters\r\n"))
        assertEquals("A tab is a space too", kept("A tab\tis a\u2028space too"))
        assertEquals("the first of it, to the last place", "n".repeat(LONGEST_NAME - 1) + "m", asName("n".repeat(LONGEST_NAME - 1) + "mo"))
        // An emoji takes two places: the first of them alone is no sign at all.
        val car = "\uD83D\uDE97"
        assertEquals("n".repeat(LONGEST_NAME - 1), asName("n".repeat(LONGEST_NAME - 1) + car))
        assertEquals("n".repeat(LONGEST_NAME - 2) + car, asName("n".repeat(LONGEST_NAME - 2) + car + "n"))
        // In the field nothing else moves: each sign is where it was, for the place of the cursor to be right.
        assertEquals("  two spaces, and  a line ", asName("  two spaces, and\r\na line\n"))
        assertEquals("", asName(""))
    }

    @Test
    fun `a folder is called after what all its apps are for`() {
        fun of(vararg apps: Set<AppKind>) = FolderKind.of(apps.toList())
        assertEquals(FolderKind.Games, of(setOf(AppKind.Game), setOf(AppKind.Game)))
        assertEquals("by what they share, not by all they do", FolderKind.Music, of(setOf(AppKind.Audio, AppKind.Files), setOf(AppKind.Video, AppKind.Audio)))
        assertEquals("a camera and a gallery", FolderKind.Photos, of(setOf(AppKind.Camera), setOf(AppKind.Image)))
        assertEquals("a dialer that reads messages too, and the messages", FolderKind.Messages, of(setOf(AppKind.Phone, AppKind.Messages), setOf(AppKind.Messages)))
        assertEquals("the phone and the contacts", FolderKind.People, of(setOf(AppKind.Phone), setOf(AppKind.Contacts)))
        assertEquals("two that are only useful", FolderKind.Tools, of(setOf(AppKind.Clock), setOf(AppKind.Calculator)))
        assertNull("nothing in common", of(setOf(AppKind.Game), setOf(AppKind.Mail)))
        assertNull("nothing known of one", of(setOf(AppKind.Game), emptySet()))
        assertNull(of())
        // Alone, every kind of app has a word: two that do the same are always called something.
        for (kind in AppKind.entries) assertTrue("$kind", of(setOf(kind), setOf(kind)) != null)
    }

    @Test
    fun `whatever is done with folders, no app is lost and none is there twice`() {
        val chance = Random(11)
        var ids = 0
        fun fresh() = "new${ids++}"
        var home = HomeLayout(dock = keys("pqr"))
        val names = (0 until 30).map { "n$it" }
        for (name in names) home = home.add(app(name))
        home = home.put(Tile("w", widget = WidgetSpec(w = 4, h = 2), w = 4, h = 2), 0, 0, 0)
        val all = home.apps.sorted()
        repeat(6000) { turn ->
            val here = home.tiles + home.docked
            val folders = here.filter { it.folder != null }
            val page = chance.nextInt(home.pages + 1)
            val before = home
            when (chance.nextInt(10)) {
                0 -> folders.randomOrNull(chance)?.let { home = home.split(it.id, page, ::fresh) }
                1 -> folders.randomOrNull(chance)?.let { home = home.takenOut(it.id, it.apps.random(chance), page, fresh()) }
                2 -> folders.randomOrNull(chance)?.let { home = home.arranged(it.id, it.apps.random(chance), chance.nextInt(5)) }
                3 -> folders.randomOrNull(chance)?.takeIf { one -> home.tiles.any { it.id == one.id } }?.let { home = home.grown(it.id, chance.nextBoolean()) }
                else -> {
                    val held = here.random(chance)
                    val within = held.folder != null && chance.nextBoolean()
                    val from = if (within) Origin.In(held.id) else if (home.tiles.any { it.id == held.id }) Origin.Page else Origin.Dock
                    val tile = if (within) Tile("held", app = held.apps.random(chance)) else held
                    val to = when (chance.nextInt(5)) {
                        0 -> Landing.On(Spot(page, chance.nextInt(-1, 5), chance.nextInt(-1, 7)))
                        1 -> Landing.InDock(chance.nextInt(-1, 6))
                        else -> Landing.Into(here.random(chance).id)
                    }
                    home = home.landed(tile, from, to, fresh())
                }
            }
            check(home)
            assertEquals("turn $turn, from $before", all, home.apps.sorted())
            assertTrue(home.tiles.any { it.id == "w" })
        }
        assertTrue("there were some", home.tiles.any { it.folder != null })
    }
}
