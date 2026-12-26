package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.PictureBy
import io.github.sirionero.myglass.apps.Pin
import io.github.sirionero.myglass.apps.follow
import io.github.sirionero.myglass.apps.isIconOf
import io.github.sirionero.myglass.apps.isPin
import io.github.sirionero.myglass.apps.lostPins
import io.github.sirionero.myglass.apps.owner
import io.github.sirionero.myglass.apps.pictureBy
import io.github.sirionero.myglass.apps.pinKey
import io.github.sirionero.myglass.apps.pinLabel
import io.github.sirionero.myglass.apps.pinName
import io.github.sirionero.myglass.apps.pinOf
import io.github.sirionero.myglass.apps.pinOff
import io.github.sirionero.myglass.apps.pinTurned
import io.github.sirionero.myglass.apps.sparedPins
import io.github.sirionero.myglass.apps.takenPins
import io.github.sirionero.myglass.apps.toPin
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Landing
import io.github.sirionero.myglass.home.Origin
import io.github.sirionero.myglass.home.Place
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Spot
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** What an app asked to have on the Home: how it is written, where it can be, and what Android is told of it. */
class PinTest {
    private val browser = "org.web/org.web.Main#0"
    private val site = pinKey("org.web", "site-1", 0)
    private val other = pinKey("org.web", "site-2", 0)
    private val person = pinKey("org.people", "contact/7#home", 0)
    private val atWork = pinKey("org.web", "site-1", 10)

    @Test
    fun `it is written as an app is, and read back whatever its id has in it`() {
        assertEquals("org.web/shortcut:site-1#0", site)
        assertEquals(Pin("org.web", "site-1", 0), pinOf(site))
        // Slashes, hashes, the mark itself, nothing at all: an id is what its app made it.
        for (id in listOf("contact/7#home", "a#1", "#", "/", "shortcut:x", "", "https://example.org/a?b=1#c", "with space", "è/ü#ñ")) {
            for (profile in listOf(0L, 10L, 110L)) {
                val key = pinKey("org.people", id, profile)
                assertTrue(key, isPin(key))
                assertEquals(key, Pin("org.people", id, profile), pinOf(key))
                // Who knows nothing of shortcuts reads the app and the profile as it does for an icon.
                assertEquals(key, "org.people#$profile", owner(key))
                assertEquals(key, "org.people", key.substringBefore('/'))
                assertEquals(key, "$profile", key.substringAfterLast('#'))
                assertTrue(key, isIconOf(key, "org.people", profile))
            }
        }
    }

    @Test
    fun `an app, a folder and what is not a key are not one`() {
        for (key in listOf(browser, "org.web/.shortcut:x#0", "org.web/org.web.shortcut:x#0", "folder:1234", "shortcut:x#0", "/shortcut:x#0", "", "org.web", "org.web/")) {
            assertFalse(key, isPin(key))
            assertNull(key, pinOf(key))
        }
        // One with half a key is told for what it is, and read by nobody.
        assertTrue(isPin("org.web/shortcut:x"))
        assertNull(pinOf("org.web/shortcut:x"))
        assertNull(pinOf("org.web/shortcut:x#work"))
    }

    @Test
    fun `it is never followed to an icon of its app`() {
        // An app that changed its icon is followed to the new one. Its shortcuts are still themselves.
        val there = listOf("org.web/org.web.New#0", "org.people/.Main#0")
        assertEquals(mapOf(browser to "org.web/org.web.New#0"), follow(listOf(browser, site, person), there))
        val layout = HomeLayout(dock = listOf(browser, site))
            .add(Tile(id = "s", app = site))
            .add(Tile(id = "f", folder = Folder(listOf(person, browser, other))))
        val now = layout.following(there)
        assertEquals(listOf("org.web/org.web.New#0", site), now.dock)
        assertEquals(site, now.tile("s")?.app)
        assertEquals(listOf(person, "org.web/org.web.New#0", other), now.tile("f")?.folder?.apps)
        // Their app uninstalled: nothing else takes their place either.
        assertEquals(emptyMap<String, String>(), follow(listOf(site, person), listOf("org.other/.Main#0")))
        assertEquals(layout.copy(dock = listOf(browser, site)), layout.following(listOf(browser)))
    }

    @Test
    fun `it stands wherever an app does, and leaves like one`() {
        val home = HomeLayout().add(Tile(id = "a", app = browser)).add(Tile(id = "s", app = site)).add(Tile(id = "p", app = person))
        val folder = home.landed(home.tile("s")!!, Origin.Page, Landing.Into("p"), "new")
        assertEquals(listOf(person, site), folder.tile("p")?.folder?.apps)
        val dock = folder.landed(Tile(id = "x", app = site), Origin.In("p"), Landing.InDock(0), "new")
        assertEquals(listOf(site), dock.dock)
        assertEquals("the folder is the one that is left", person, dock.tile("p")?.app)
        assertEquals(listOf(site, browser, person), dock.apps)
        // Gone from Android: out of the dock, the pages and the folders, and what was beside them stays.
        val gone = folder.toDock(other, 0).without { it == site || it == other }
        assertEquals(listOf(browser, person), gone.apps)
        assertEquals(emptyList<String>(), gone.dock)
        assertEquals(home.tile("a"), gone.tile("a"))
    }

    @Test
    fun `an action out of a menu lands where it is put, and was nowhere before`() {
        val home = HomeLayout(dock = listOf(browser)).add(Tile(id = "a", app = browser)).add(Tile(id = "f", folder = Folder(listOf(person, browser))))
        val carried = Tile(id = "hand", app = site)
        val page = home.landed(carried, Origin.Menu, Landing.On(Spot(0, 2, 3)), "new")
        assertEquals(Tile(id = "new", app = site, col = 2, row = 3), page.tile("new"))
        assertEquals(home.tiles, page.tiles - page.tile("new")!!)
        val pushed = home.landed(carried, Origin.Menu, Landing.On(Spot(0, 0, 0)), "new")
        assertEquals("what was there makes room", Spot(0, 0, 0), pushed.tile("new")!!.let { Spot(it.page, it.col, it.row) })
        assertEquals(home.tiles.size + 1, pushed.tiles.size)
        assertEquals(listOf(person, browser, site), home.landed(carried, Origin.Menu, Landing.Into("f"), "new").tile("f")?.folder?.apps)
        assertEquals("with the app it is put on", listOf(browser, site), home.landed(carried, Origin.Menu, Landing.Into("a"), "new").tile("a")?.folder?.apps)
        // The same one put down twice is on the Home twice; in the dock and in a folder it is there once.
        val twice = page.landed(carried, Origin.Menu, Landing.On(Spot(0, 3, 3)), "more")
        assertEquals(listOf(site, site), twice.tiles.mapNotNull { it.app }.filter(::isPin))
        val docked = home.landed(carried, Origin.Menu, Landing.InDock(0), "new")
        assertEquals(listOf(site, browser), docked.dock)
        assertEquals("moved, and not twice", listOf(browser, site), docked.landed(carried, Origin.Menu, Landing.InDock(1), "more").dock)
        val inside = home.landed(carried, Origin.Menu, Landing.Into("f"), "new")
        assertEquals(inside, inside.landed(carried, Origin.Menu, Landing.Into("f"), "more"))
        // Where there is no room, or nothing to carry, nothing changes.
        val full = (1..3).fold(docked) { dock, i -> dock.toDock("app.$i/.Main#0", 9) }
        assertEquals(full, full.landed(Tile(id = "hand", app = other), Origin.Menu, Landing.InDock(0), "new"))
        assertEquals(home, home.landed(Tile(id = "hand"), Origin.Menu, Landing.On(Spot(0, 0, 0)), "new"))
        assertEquals(home, home.landed(carried, Origin.Menu, Landing.Into("gone"), "new"))
    }

    @Test
    fun `on a Home of another measure it has the places that an app has there`() {
        // Six columns, eight rows, and five things in a dock of six places. The Home opens on its second page, which has no
        // cell left; the third one a hand added, and nothing is on it.
        val wide = Shape(6, 8, 6)
        val full = (0 until 48).fold(HomeLayout(shape = wide).add(Tile(id = "a", app = browser))) { home, at -> home.add(Tile(id = "full$at", app = "app.$at/.Main#0"), 1) }
        val home = (0 until 5).fold(full) { home, at -> home.toDock("dock.$at/.Main#0", at) }.withPage().opening(1)
        assertEquals(listOf(3, setOf(2), 1), listOf(home.pages, home.kept, home.first))
        // What an app asks for goes in the first free place from the page in view on: that page is full, and the one after
        // it is the empty one. Nothing else is touched.
        val asked = home.add(Tile(id = "s", app = site), from = home.first)
        assertEquals(Tile(id = "s", app = site, page = 2), asked.tile("s"))
        assertEquals(home, asked.copy(tiles = asked.tiles - asked.tile("s")!!))
        // An action out of a menu takes the sixth place of the dock. A seventh thing has none, and nothing changes.
        val carried = Tile(id = "hand", app = other)
        val docked = asked.landed(carried, Origin.Menu, Landing.InDock(9), "new")
        assertEquals(listOf(6, other), listOf(docked.dock.size, docked.dock.last()))
        assertEquals(docked, docked.landed(Tile(id = "hand", app = person), Origin.Menu, Landing.InDock(0), "more"))
        // Let go on the last cell of the full page: what was there makes room on the page after it, and all is on the grid.
        val put = asked.landed(carried, Origin.Menu, Landing.On(Spot(1, 5, 7)), "new")
        assertEquals(Tile(id = "new", app = other, page = 1, col = 5, row = 7), put.tile("new"))
        assertEquals(Place(2, 1, 0), put.tile("full47")?.place)
        assertTrue(put.tiles.all { it.place.fits(wide) })
        // In a folder with an app, as on any Home.
        val folder = docked.landed(docked.tile("s")!!, Origin.Page, Landing.Into("a"), "new")
        assertEquals(listOf(browser, site), folder.tile("a")?.folder?.apps)
        assertEquals("the page that a hand added stays, empty again", listOf(3, setOf(2)), listOf(folder.pages, folder.kept))
        // A smaller measure loses none of them: the three that the dock has no place for are on the pages, the action too, and
        // the folder is whole. The measure of before is the Home of before.
        val small = folder.reshaped(Shape(3, 4, 3))
        assertEquals(folder.apps.sorted(), small.apps.sorted())
        assertEquals(3, small.dock.size)
        assertTrue(other in small.tiles.mapNotNull { it.app } && small.tiles.all { it.place.fits(small.shape) })
        assertEquals(listOf(browser, site), small.tile("a")?.folder?.apps)
        assertEquals(folder, small.reshaped(wide))
        // Android has the site no more: the folder is the app alone, and the rest comes back to the measure of before as it was.
        val lost = small.without { it == site }
        assertEquals(browser, lost.tile("a")?.app)
        assertEquals(folder.without { it == site }.apps.sorted(), lost.reshaped(wide).apps.sorted())
        assertEquals(listOf(6, other), lost.reshaped(wide).dock.let { listOf(it.size, it.last()) })
    }

    @Test
    fun `Android is told all those of an app, and only when it has them wrong`() {
        val asked = setOf("0", "10")
        assertEquals("nothing to say", emptyMap<String, List<String>>(), toPin(listOf(browser, site, person), listOf(person, site), asked))
        assertEquals("apps are not shortcuts", emptyMap<String, List<String>>(), toPin(listOf(browser), emptyList(), asked))
        // One more on the Home, an action carried there: every one of that app is told, and no other app.
        assertEquals(mapOf("org.web#0" to listOf(site, other).map { pinOf(it)!!.id }), toPin(listOf(site, person, other), listOf(site, person), asked))
        // The last icon of one has left the Home: the others are told again, or Android would keep it for good.
        assertEquals(mapOf("org.web#0" to listOf("site-2")), toPin(listOf(other, person), listOf(site, other, person), asked))
        assertEquals(mapOf("org.web#0" to emptyList<String>()), toPin(listOf(person), listOf(site, person), asked))
        // The same one twice on the Home is one for Android.
        assertEquals(emptyMap<String, List<String>>(), toPin(listOf(site, site), listOf(site), asked))
        assertEquals(mapOf("org.web#0" to listOf("site-1")), toPin(listOf(site, site), emptyList(), asked))
        // In another profile it is another app's.
        assertEquals(mapOf("org.web#10" to listOf("site-1")), toPin(listOf(site, atWork), listOf(site), asked))
    }

    @Test
    fun `of a profile that did not answer nothing is told and nothing is lost`() {
        val held = listOf(browser, site, atWork, person)
        assertEquals(emptyMap<String, List<String>>(), toPin(held, emptyList(), emptySet()))
        assertEquals(emptySet<String>(), lostPins(held, emptyList(), emptySet()))
        // The work profile is closed: its shortcut stays, and Android isn't told to forget it.
        assertEquals(mapOf("org.people#0" to listOf("contact/7#home")), toPin(held, listOf(site), setOf("0")))
        assertEquals(setOf(person), lostPins(held, listOf(site), setOf("0")))
        // Open again, without it.
        assertEquals(setOf(person, atWork), lostPins(held, listOf(site), setOf("0", "10")))
        assertEquals("an app is never lost this way", emptySet<String>(), lostPins(listOf(browser), emptyList(), setOf("0")))
        assertEquals("what Android has more is not on the Home to be lost", emptySet<String>(), lostPins(listOf(site), listOf(site, other), setOf("0")))
    }

    @Test
    fun `told once, Android has no more to hear and the Home nothing to lose`() {
        // Ids with every sign that a key is read by, the same ones in two apps and in two profiles.
        val ids = listOf("a", "a/b", "x#y", "shortcut:z", "#0", "a#0", "")
        val all = listOf("org.web", "org.people").flatMap { app -> listOf(0L, 10L).flatMap { profile -> ids.map { pinKey(app, it, profile) } } }
        repeat(2_000) { seed ->
            val random = Random(seed)
            val held = all.filter { random.nextInt(3) == 0 } + browser
            val pinned = all.filter { random.nextInt(3) == 0 }
            val asked = setOf("0", "10").filterTo(HashSet()) { random.nextInt(4) > 0 }
            val told = toPin(held, pinned, asked)
            assertTrue("seed $seed: told of a profile that did not answer", told.keys.all { it.substringAfterLast('#') in asked })
            // As Android does: of an app it is told of, it holds those and no other; of the others, what it held.
            val after = pinned.filter { owner(it) !in told } +
                told.flatMap { (whose, theirs) -> theirs.map { pinKey(whose.substringBeforeLast('#'), it, whose.substringAfterLast('#').toLong()) } }
            assertEquals("seed $seed", emptyMap<String, List<String>>(), toPin(held, after, asked))
            assertEquals("seed $seed", emptySet<String>(), lostPins(held, after, asked))
        }
    }

    @Test
    fun `under its icon is the short name, unless that is only the long one cut short`() {
        // An app's own short name for it is the one for a small place.
        assertEquals("Wiki", pinLabel("Wiki", "Wiki, the free encyclopedia"))
        assertEquals("Wiki, the free encyclopedia", pinName("Wiki", "Wiki, the free encyclopedia"))
        // The address book cuts the name of a person at twelve letters: the Home has room for more, and cuts where it hasn't.
        assertEquals("Calogero Prova", pinLabel("Calogero Pr…", "Calogero Prova"))
        assertEquals("Maria Rossi", pinLabel("Maria R.", "Maria Rossi"))
        assertEquals("Anna Bianchi", pinLabel("Anna...", "Anna Bianchi"))
        // Dots at the end are not always a cut.
        assertEquals("Chat…", pinLabel("Chat…", "Talk to the team"))
        assertEquals("…", pinLabel("…", "More"))
        assertEquals("the same, with nothing after what was cut", "Rai…", pinLabel("Rai…", "Rai"))
        // One alone is the name everywhere; spaces around it are nobody's, and a name of spaces is none.
        assertEquals("Note", pinLabel(" Note ", null))
        assertEquals("Note", pinName("Note", "  "))
        assertEquals("A long one alone", pinLabel(null, "A long one alone"))
        assertNull(pinLabel(" ", ""))
        assertNull(pinName(null, null))
    }

    @Test
    fun `what an app says of it is one line, and no longer than there is room for`() {
        // Android sets no limit to a name, and an app can send a book.
        assertEquals("a".repeat(60), pinLabel("a".repeat(500), null))
        assertEquals("b".repeat(60), pinLabel(null, "b".repeat(5_000)))
        assertEquals("c".repeat(200), pinName("short", "c".repeat(5_000)))
        assertEquals("d".repeat(200), pinName("d".repeat(5_000), null))
        assertEquals("e".repeat(200), pinOff("e".repeat(5_000)))
        // The long one that a short one was cut from is the name under the icon, as far as there is room.
        assertEquals("Mario " + "f".repeat(54), pinLabel("Mario fff…", "Mario " + "f".repeat(400)))
        assertEquals("what is not too long is all there", "g".repeat(60), pinLabel("g".repeat(60), "h".repeat(200)))
        assertEquals("h".repeat(200), pinName("g".repeat(60), "h".repeat(200)))
        // Cut at a space, it doesn't end with one.
        assertEquals("i".repeat(59), pinLabel("i".repeat(59) + " and more", null))
        // New lines, tabs and what is no letter at all are spaces: one line, wherever it is shown.
        assertEquals("Line one line two", pinLabel("Line one\nline two", null))
        assertEquals("A B C D E", pinLabel("\tA\u0000B\u2028C\u2029D\u0085E\r\n", null))
        assertEquals("Why not: gone", pinOff("\nWhy not:\ngone\n"))
        assertEquals("Wiki, the free encyclopedia", pinName("Wiki", "Wiki,\nthe free encyclopedia"))
        assertNull("nothing but new lines is no name", pinLabel("\n\n", "\u0000"))
        assertNull(pinName("\r\n", null))
        assertEquals("no words of its app", "", pinOff(null))
        assertEquals("", pinOff(" \n "))
        // A sign that takes two places, as most emoji do, is there whole or not at all.
        val face = "\uD83D\uDE00"
        assertEquals("j".repeat(58) + face, pinLabel("j".repeat(58) + face + "more", null))
        assertEquals("j".repeat(59), pinLabel("j".repeat(59) + face + "more", null))
        assertEquals("k".repeat(199), pinName(null, "k".repeat(199) + face + face))
        assertEquals(face.repeat(30), pinLabel(face.repeat(40), null))
        // And it is not read to its end to know how it begins.
        val endless = object : CharSequence {
            override val length = Int.MAX_VALUE
            override fun get(index: Int): Char = if (index < 1_000) 'z' else throw AssertionError("read as far as $index")
            override fun subSequence(startIndex: Int, endIndex: Int): CharSequence = throw AssertionError("copied")
        }
        assertEquals("z".repeat(60), pinLabel(endless, null))
        assertEquals("z".repeat(200), pinName(endless, endless))
        assertEquals("z".repeat(200), pinOff(endless))
    }

    @Test
    fun `one that its app turns off is drawn paler, and as before when it is turned on again`() {
        assertTrue(pinTurned(null, pinOff("The site is gone")))
        assertTrue("also when its app doesn't say why", pinTurned(null, pinOff(null)))
        assertTrue(pinTurned(pinOff(null), null))
        // As it was, whatever is said of it.
        assertFalse(pinTurned(null, null))
        assertFalse(pinTurned(pinOff(null), pinOff("The site is gone")))
        assertFalse(pinTurned("The site is gone", "The site has moved"))
    }

    @Test
    fun `what the Home lost while myGlass was not running is spared, and what a hand took away is not`() {
        val kept = mapOf(site to false, other to false, person to false)
        // The settings could not be read and the Home is a new one: Android is not told to forget what was on the old one.
        assertEquals(setOf(site, other, person), sparedPins(kept, listOf(browser), first = true))
        assertEquals("only what is missing", setOf(other), sparedPins(kept, listOf(browser, person, site), first = true))
        assertEquals(emptySet<String>(), sparedPins(kept, listOf(site, other, person), first = true))
        // While myGlass runs, what leaves the Home was taken away by a hand: that one Android is to let go.
        assertEquals(emptySet<String>(), sparedPins(kept, listOf(site), first = false))
        // One that was spared still is, the next time and when myGlass starts again, until it is on the Home.
        val later = mapOf(site to true, other to false, person to true)
        assertEquals(setOf(site, person), sparedPins(later, listOf(browser), first = false))
        assertEquals("put back from a copy", setOf(person), sparedPins(later, listOf(site), first = false))
        assertEquals(setOf(other, person), sparedPins(later, listOf(site), first = true))
        // What is no shortcut is nobody's to spare, and nothing kept is nothing spared.
        assertEquals(emptySet<String>(), sparedPins(mapOf(browser to true, "folder:1" to false), emptyList(), first = true))
        assertEquals(emptySet<String>(), sparedPins(emptyMap(), listOf(site), first = true))
    }

    @Test
    fun `one that a hand can put back is held as those that are spared, and is not one of them`() {
        val kept = mapOf(site to false, other to false, person to false)
        // Of all that the Home had before, only what it hasn't now: and no app, nor a folder.
        assertEquals(setOf(site), takenPins(listOf(browser, site, person, "folder:1"), listOf(browser, person)))
        assertEquals(emptySet<String>(), takenPins(emptyList(), listOf(site)))
        assertEquals("nothing is told", emptyMap<String, List<String>>(), toPin(listOf(other), listOf(site, other), setOf("0"), setOf(site)))
        assertEquals(emptySet<String>(), sparedPins(kept, listOf(other, person), first = false, taken = setOf(site)))
        // When myGlass starts again nobody can put it back: a hand took it away, and it is not among those that went by themselves.
        assertEquals(setOf(person), sparedPins(kept, listOf(other), first = true, taken = setOf(site)))
        // Not even one that was spared once: it was on the Home since, or no hand could have taken it.
        assertEquals(setOf(person), sparedPins(mapOf(site to true, person to true), listOf(other), first = true, taken = setOf(site)))
    }

    @Test
    fun `Android is not told to let go of one that is spared, nor asked for one it has no more`() {
        val asked = setOf("0", "10")
        // A new Home holds none: told as it is, Android would forget every one, and no copy could bring them back.
        assertEquals(mapOf("org.web#0" to emptyList<String>(), "org.people#0" to emptyList()), toPin(emptyList(), listOf(site, person), asked))
        assertEquals(emptyMap<String, List<String>>(), toPin(emptyList(), listOf(site, person), asked, listOf(site, person)))
        // With another of the same app on the Home, both are told: Android keeps only what it is told.
        assertEquals(emptyMap<String, List<String>>(), toPin(listOf(other), listOf(site, other), asked, listOf(site)))
        assertEquals(mapOf("org.web#0" to listOf("site-2", "site-1")), toPin(listOf(other), listOf(site), asked, listOf(site)))
        assertEquals("the one taken away goes, the spared one stays", mapOf("org.web#0" to listOf("site-1")), toPin(emptyList(), listOf(site, other), asked, listOf(site)))
        // One that Android has no more is not asked for: it would pin an action of that app, which nobody put on the Home.
        assertEquals(emptyMap<String, List<String>>(), toPin(emptyList(), emptyList(), asked, listOf(site)))
        assertEquals(mapOf("org.web#0" to listOf("site-2")), toPin(listOf(other), emptyList(), asked, listOf(site)))
        // Of a profile that is closed nothing is said, spared or not.
        assertEquals(emptyMap<String, List<String>>(), toPin(emptyList(), listOf(atWork), setOf("0"), listOf(atWork)))
        // On the Home again, it is told as the others are.
        assertEquals(emptyMap<String, List<String>>(), toPin(listOf(site), listOf(site), asked, sparedPins(mapOf(site to true), listOf(site), first = false)))
    }

    @Test
    fun `whatever the Home lost, Android still holds what is spared and has no more to hear`() {
        val ids = listOf("a", "a/b", "x#y", "shortcut:z", "#0", "a#0", "")
        val all = listOf("org.web", "org.people").flatMap { app -> listOf(0L, 10L).flatMap { profile -> ids.map { pinKey(app, it, profile) } } }
        var kept = 0
        repeat(2_000) { seed ->
            val random = Random(seed)
            val held = all.filter { random.nextInt(3) == 0 } + browser
            val pinned = all.filter { random.nextInt(2) == 0 }
            val saved = all.filter { random.nextInt(2) == 0 }.associateWith { random.nextInt(3) == 0 }
            val asked = setOf("0", "10").filterTo(HashSet()) { random.nextInt(4) > 0 }
            val first = random.nextBoolean()
            val spared = sparedPins(saved, held, first)
            assertTrue("seed $seed: spared and on the Home", spared.none { it in held })
            assertEquals("seed $seed", saved.filter { (key, before) -> key !in held && (first || before) }.keys, spared)
            val told = toPin(held, pinned, asked, spared)
            assertTrue("seed $seed: told of a profile that did not answer", told.keys.all { it.substringAfterLast('#') in asked })
            // As Android does: of an app it is told of, it holds those and no other; of the others, what it held.
            val after = pinned.filter { owner(it) !in told } +
                told.flatMap { (whose, theirs) -> theirs.map { pinKey(whose.substringBeforeLast('#'), it, whose.substringAfterLast('#').toLong()) } }
            val still = spared.filter { it in pinned }
            kept += still.size
            assertTrue("seed $seed: a spared one is gone from Android", after.containsAll(still))
            assertTrue("seed $seed: Android was made to hold what it had not, and the Home has not", after.all { it in held || it in pinned })
            assertEquals("seed $seed: only what a hand took away is gone", pinned.filter { it !in held && it !in spared && it.substringAfterLast('#') in asked }.toSet(), pinned.toSet() - after.toSet())
            assertEquals("seed $seed", emptyMap<String, List<String>>(), toPin(held, after, asked, spared))
            assertEquals("seed $seed", emptySet<String>(), lostPins(held, after, asked))
        }
        assertTrue("it happened: $kept", kept > 2_000)
    }

    @Test
    fun `a picture that is only an address is told from one that Android has`() {
        // As Android 15 and 17 write them. What an app writes of itself is there too, and is not looked at.
        fun by(signs: String, more: String = "", icon: String = "null") =
            pictureBy("ShortcutInfo {id=***, flags=0x2689 [$signs], packageName=com.example, shortLabel=***, categories=[$more], icon=$icon}")
        assertEquals(PictureBy.Itself, by("DynIc-fIc-aStrRetsLiv"))
        assertEquals(PictureBy.Itself, by("PinIc-fStrRets", more = "Ic-u"))
        assertEquals(PictureBy.Itself, by("ImManIc-rStrRets"))
        assertEquals(PictureBy.Address, by("DynIc-uStrRetsLiv"))
        assertEquals(PictureBy.Address, by("PinIc-uIc-aStrRetsLiv", more = "Ic-f"))
        // It has none; or its app is asking to have it on the Home, and it comes with the question.
        assertEquals(PictureBy.Unsaid, by("DynStrRetsLiv", more = "Ic-f"))
        assertEquals(PictureBy.Unsaid, by("Str", icon = "Icon(typ=ADAPTIVE_BITMAP size=216x216)"))
        // Written in a way that is not known.
        for (other in listOf("", "ShortcutInfo", "ShortcutInfo {id=***}")) assertEquals(PictureBy.Unsaid, pictureBy(other))
    }
}
