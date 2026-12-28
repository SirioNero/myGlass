package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.isPin
import io.github.sirionero.myglass.apps.lostPins
import io.github.sirionero.myglass.apps.owner
import io.github.sirionero.myglass.apps.pinKey
import io.github.sirionero.myglass.apps.sparedPins
import io.github.sirionero.myglass.apps.takenPins
import io.github.sirionero.myglass.apps.toPin
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.guest.leftover
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.FolderKind
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Landing
import io.github.sirionero.myglass.home.Origin
import io.github.sirionero.myglass.home.Place
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Spot
import io.github.sirionero.myglass.home.Steps
import io.github.sirionero.myglass.home.TWICE
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.UNDOES
import io.github.sirionero.myglass.home.Undo
import io.github.sirionero.myglass.home.lookedFor
import io.github.sirionero.myglass.home.place
import io.github.sirionero.myglass.home.shows
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.random.Random

/** What a hand did on a Home that is being changed, and its way back: what comes back is what there was, and nothing else is touched. */
class UndoTest {
    private val clock = "org.clock/.Main#0"
    private val mail = "org.mail/.Main#0"
    private val maps = "org.maps/.Main#0"
    private val site = pinKey("org.web", "site-1", 0)
    private val person = pinKey("org.people", "contact/7", 0)
    private val weather = Tile(id = "w", guest = Guest(7, "org.weather/.Widget#0", Panel.On), w = 2, h = 2)

    private val home = HomeLayout(dock = listOf(mail))
        .add(Tile(id = "c", app = clock))
        .add(Tile(id = "s", app = site))
        .add(weather)
        .add(Tile(id = "o", widget = WidgetSpec(w = 2, h = 2), w = 2, h = 2))
        .add(Tile(id = "m", app = maps), from = 1)

    /** A Home in memory, and its steps. */
    private class Kept(home: HomeLayout, clock: () -> Long = System::nanoTime) {
        private val state = MutableStateFlow(home)
        val home: HomeLayout get() = state.value
        val undo = Undo({ state.value }, clock) { how -> state.update(how) }

        /** Somebody else changes it. */
        fun others(how: (HomeLayout) -> HomeLayout) = state.update(how)
    }

    /** What is on a page. */
    private fun HomeLayout.on(page: Int) = tiles.filter { it.page == page }.toSet()

    /** All that is seen of a Home: not in which order it is saved, nor where another grid had something. */
    private fun seen(home: HomeLayout) = home.copy(tiles = home.tiles.sortedBy { it.id }, was = emptyMap(), wasOut = emptyMap())

    @Test
    fun `one thing at a time, from the last, until it is the Home there was`() {
        val kept = Kept(home)
        assertFalse(kept.undo.steps.value.any)
        assertNull(kept.undo.undo())
        assertEquals("nothing to undo, nothing changed", home, kept.home)
        val was = mutableListOf(home)
        fun hand(at: String?, how: (HomeLayout) -> HomeLayout) {
            kept.undo.step(at, how)
            was += kept.home
        }
        hand("c") { it.remove("c") }
        hand("w") { it.remove("w") }
        hand("s") { it.landed(it.tile("s")!!, Origin.Page, Landing.Into("m"), "new") }
        hand("o") { it.stretched("o", it.tile("o")!!.place.copy(w = 3))!! }
        hand(null) { it.fromDock(mail) }
        assertEquals(was.dropLast(1), kept.undo.steps.value.all.map { it.home })
        for ((at, before) in listOf(null, "o", "s", "w", "c").zip(was.dropLast(1).reversed())) {
            val undone = kept.undo.undo()!!
            assertEquals(at, undone.at)
            assertEquals(before, undone.home)
            assertEquals(before, kept.home)
        }
        assertEquals("with the choices it had: its pane, its size, its place", weather.copy(col = 2), kept.home.tile("w"))
        assertEquals(Steps(), kept.undo.steps.value)
        assertNull(kept.undo.undo())
        // And again from there.
        hand("c") { it.remove("c") }
        assertEquals(home, kept.undo.undo()?.home)
    }

    @Test
    fun `a widget that was added goes, one made over is as it was, and what was taken away before them comes back`() {
        val kept = Kept(home)
        val made = WidgetSpec(w = 2, h = 2, base = Base(Ground.None), parts = listOf(Part(PartKind.Text, text = "{time}")))
        kept.undo.step("s") { it.remove("s") }
        // What the page of the widgets and the editor of one do, over a Home that is being changed.
        kept.undo.step("new") { it.add(Tile(id = "new", widget = made, w = 2, h = 2)) }
        assertEquals(made, kept.home.tile("new")?.widget)
        kept.undo.step("o") { it.replace("o", made) }
        assertEquals(made, kept.home.tile("o")?.widget)
        assertEquals(3, kept.undo.steps.value.all.size)
        assertEquals("the one of before, and where it was", home.tile("o"), kept.undo.undo()?.home?.tile("o"))
        assertEquals(home.remove("s"), kept.undo.undo()?.home)
        assertEquals(home, kept.undo.undo()?.home)
        // Saved as it was: there is nothing to undo.
        kept.undo.step("o") { it.replace("o", it.tile("o")!!.toEdit!!) }
        assertFalse(kept.undo.steps.value.any)
    }

    @Test
    fun `who touches it twice in a hurry undoes one thing, and not the one before it`() {
        var time = 40 * TWICE
        // A folder is made and called, and then an app is taken away by mistake.
        val made = home.landed(home.tile("s")!!, Origin.Page, Landing.Into("m"), "new")
        val called = made.named("m", "Weekend")
        val kept = Kept(home) { time }

        /** A finger that comes down so many milliseconds [after] the last one has left, and leaves: what it undoes. */
        fun tap(after: Long): HomeLayout? {
            time += after * 1_000_000
            val came = time
            time += 80 * 1_000_000
            return kept.undo.undo(came)?.home
        }
        kept.undo.step("s") { made }
        kept.undo.step("m") { called }
        kept.undo.step("c") { it.remove("c") }
        assertEquals(called, tap(after = 5_000))
        assertNull("the second of two", tap(after = 150))
        assertEquals("the folder has its name", called, kept.home)
        assertEquals("which can still be undone", 2, kept.undo.steps.value.all.size)
        assertEquals("a finger that comes back later means it", made, tap(after = 120))
        assertNull(tap(after = 299))
        assertEquals(home, tap(after = 300))
        // Without a finger, as a screen reader asks for it: that of the last touch, from before all this, says nothing.
        repeat(2) { kept.undo.step("c") { home -> home.move("c", 0, 0, 4 + it) } }
        assertEquals(home.move("c", 0, 0, 4), kept.undo.undo(came = 7)?.home)
        assertEquals(home, kept.undo.undo(came = 7)?.home)
        repeat(2) { kept.undo.step("c") { home -> home.move("c", 0, 0, 4 + it) } }
        repeat(2) { kept.undo.undo() }
        assertEquals(home, kept.home)
    }

    @Test
    fun `the Home goes to the page where it is again, or to the one that it goes from`() {
        fun page(home: HomeLayout, at: String, how: (HomeLayout) -> HomeLayout): Int? {
            val kept = Kept(home)
            kept.undo.step(at, how)
            assertTrue("$at: it does something", kept.undo.steps.value.any)
            return kept.undo.undo()!!.page
        }
        fun landed(home: HomeLayout, tile: Tile, from: Origin, to: Landing) = page(home, lookedFor(tile, from, to, "new")) { it.landed(tile, from, to, "new") }
        assertEquals("taken away", 1, page(home, "m") { it.remove("m") })
        assertEquals("on another page now", 1, page(home, "m") { it.move("m", 0, 0, 5) })
        val widget = Tile(id = "new", widget = WidgetSpec(w = 4, h = 6), w = 4, h = 6)
        assertEquals("added, on a page that there was", 1, page(home, "new") { it.add(widget.copy(w = 2, h = 2), from = 1) })
        assertEquals("and on one of its own, which goes with it", 2, page(home, "new") { it.add(widget) })
        assertEquals("in the dock now", 0, landed(home, home.tile("c")!!, Origin.Page, Landing.InDock(0)))
        assertNull("in the dock again: it is under every page", landed(home, home.docked[0], Origin.Dock, Landing.On(Spot(1, 2, 2))))
        // An action of an app, that was nowhere: as a tile of its own, and in a folder with what was there.
        val action = Tile(id = "hand", app = person)
        assertEquals(1, landed(home, action, Origin.Menu, Landing.On(Spot(1, 2, 2))))
        assertEquals(1, landed(home, action, Origin.Menu, Landing.Into("m")))
        assertNull(landed(home, action, Origin.Menu, Landing.InDock(1)))
        // Out of a folder on the other page, whatever is left of it.
        val folder = home.landed(home.tile("s")!!, Origin.Page, Landing.Into("m"), "new")
        assertEquals(1, landed(folder, Tile(id = "in", app = site), Origin.In("m"), Landing.On(Spot(0, 0, 5))))
        assertEquals(1, page(folder, "m") { it.split("m", 0) { "one" } })
    }

    @Test
    fun `so many and no more`() {
        val kept = Kept(home)
        val was = mutableListOf(home)
        repeat(UNDOES + 7) { step ->
            kept.undo.step("c") { it.move("c", 0, step % 2, 5) }
            was += kept.home
        }
        assertEquals(UNDOES, kept.undo.steps.value.all.size)
        repeat(UNDOES) { assertEquals(was[was.size - 2 - it], kept.undo.undo()?.home) }
        assertNull(kept.undo.undo())
        assertEquals("as far back as it goes", was[7], kept.home)
    }

    @Test
    fun `what nobody sees is no step`() {
        val kept = Kept(home)
        kept.undo.step("c") { it }
        // Put down where it was: it is the last of those that are saved now, and at the same place.
        kept.undo.step("c") { it.move("c", 0, 0, 0) }
        assertEquals("c", kept.home.tiles.last().id)
        assertFalse(kept.undo.steps.value.any)
        kept.undo.step("s") { it.remove("s") }
        val gone = kept.home
        // Neither after something: that one is still what is undone.
        kept.undo.step("m") { it.move("m", 1, 0, 0) }
        kept.undo.step("w") { it.move("w", 0, 2, 0) }
        assertFalse("another order", gone == kept.home)
        assertEquals("s", kept.undo.undo()?.at)
        assertEquals(site, kept.home.tile("s")?.app)
        // Alone on the last page and carried to a new one after it, it is again where it was: the page that it left closes up. Only
        // where another grid had it is forgotten, which nobody sees either, and comes back with what is seen.
        val far = home.move("m", 1, 0, 5).reshaped(Shape(4, 4, 4))
        val there = Kept(far)
        there.undo.step("s") { it.remove("s") }
        val alone = there.home
        there.undo.step("m") { it.move("m", 2, 0, 3) }
        assertEquals(seen(alone), seen(there.home))
        assertEquals(listOf(Place(1, 0, 5), null), listOf(alone.was["m"], there.home.was["m"]))
        assertEquals("s", there.undo.undo()?.at)
        assertEquals(far, there.home)
        assertNull(there.undo.undo())
    }

    @Test
    fun `once somebody else has changed the Home nothing is put back`() {
        val asked = Tile(id = "asked", app = person)
        val changes = listOf<(HomeLayout) -> HomeLayout>(
            // What an app asked for, an app that is gone, another measure, another order of the pages, a copy, a widget that Android has no more.
            { it.add(asked) },
            { it.without { app -> app == maps } },
            { it.reshaped(Shape(5, 7, 5)) },
            { it.withPage().pageMoved(0, 1) },
            { HomeLayout(dock = listOf(clock)) },
            { it.unbound { guest -> guest.id == 7 } },
        )
        for ((index, change) in changes.withIndex()) {
            val kept = Kept(home)
            kept.undo.step("c") { it.remove("c") }
            kept.undo.step("s") { it.remove("s") }
            kept.others(change)
            val now = kept.home
            assertEquals("$index: nothing is held for what can't come back", emptySet<String>(), kept.undo.seen().steps.apps)
            assertNull("$index", kept.undo.undo())
            assertEquals("$index", now, kept.home)
            assertFalse("$index", kept.undo.steps.value.any)
        }
        // Also with something done by a hand after it: that is undone, and nothing before.
        val kept = Kept(home)
        kept.undo.step("c") { it.remove("c") }
        kept.others { it.add(asked) }
        val then = kept.home
        kept.undo.step("s") { it.remove("s") }
        assertEquals(then, kept.undo.undo()?.home)
        assertEquals(person, kept.home.tile("asked")?.app)
        assertNull(kept.undo.undo())
        // It is told before anybody asks: the sign in the bar goes out.
        val told = Kept(home)
        told.undo.step("c") { it.remove("c") }
        told.undo.look()
        assertTrue("it was a hand", told.undo.steps.value.any)
        told.others { it.add(asked) }
        told.undo.look()
        assertFalse(told.undo.steps.value.any)
        // Somebody who says again what there is changes nothing.
        kept.undo.step("s") { it.remove("s") }
        kept.others { it.without { false } }
        kept.undo.look()
        assertEquals("s", kept.undo.undo()?.at)
    }

    @Test
    fun `a folder that is born and then gets its word is one thing`() {
        val kept = Kept(home)
        kept.undo.step("s") { it.landed(it.tile("s")!!, Origin.Page, Landing.Into("m"), "new") }
        val word = { home: HomeLayout -> if (home.tile("m")?.folder?.kind == null) home.kind("m", FolderKind.Maps) else home }
        kept.undo.amend(word)
        assertEquals(FolderKind.Maps, kept.home.tile("m")?.folder?.kind)
        assertEquals(1, kept.undo.steps.value.all.size)
        assertEquals(home, kept.undo.undo()?.home)
        // The word comes late, when the folder is no more: undone, it has its word.
        kept.undo.step("s") { it.landed(it.tile("s")!!, Origin.Page, Landing.Into("m"), "new") }
        kept.undo.step("m") { it.remove("m") }
        kept.undo.amend(word)
        assertNull(kept.home.tile("m"))
        assertEquals(Folder(listOf(maps, site), kind = FolderKind.Maps), kept.undo.undo()?.home?.tile("m")?.folder)
        assertEquals(home, kept.undo.undo()?.home)
        // And when it was undone already: the app is that app.
        kept.undo.step("s") { it.landed(it.tile("s")!!, Origin.Page, Landing.Into("m"), "new") }
        kept.undo.undo()
        kept.undo.amend(word)
        assertEquals(home, kept.home)
        // Of a Home that somebody else has changed since, it is said all the same, and nothing is undone.
        kept.undo.step("s") { it.landed(it.tile("s")!!, Origin.Page, Landing.Into("m"), "new") }
        kept.others { it.add(Tile(id = "asked", app = person)) }
        kept.undo.amend(word)
        assertEquals(FolderKind.Maps, kept.home.tile("m")?.folder?.kind)
        assertNull(kept.undo.undo())
    }

    @Test
    fun `an app that is gone from the phone doesn't come back, and what came with it does`() {
        // As all that is left on the phone: the shortcuts are not among its apps, and nobody takes them for gone.
        val able = { home: HomeLayout -> home.withoutGone(setOf(mail, maps)) }
        val kept = Kept(home)
        kept.undo.step("s") { it.remove("s") }
        kept.undo.step("c") { it.remove("c") }
        // Uninstalled now, from nowhere on the Home: nobody has touched it, and that step has nothing to give back.
        assertEquals("s", kept.undo.undo(able = able)?.at)
        assertEquals(home.without { it == clock }, kept.home)
        assertNull(kept.undo.undo(able = able))
        // Only that one was to be put back: there is nothing to undo, and the sign says so.
        kept.undo.step("m") { it.add(Tile(id = "again", app = clock)) }
        kept.undo.step("again") { it.remove("again") }
        assertNull(Kept(home).undo.undo(able = able))
        assertNull("the Home there was without it is the one there is", kept.undo.undo(able = able))
        assertFalse(kept.undo.steps.value.any)
    }

    @Test
    fun `an app that is changing its icon stays where nobody has touched it`() {
        val old = "org.chat/.Old#0"
        val new = "org.chat/.New#0"
        val folder = Tile("f", folder = Folder(listOf(old, mail), name = "Work"))
        val home = HomeLayout().add(folder).add(Tile("c", app = clock)).add(Tile("s", app = pinKey("org.chat", "you", 0)))
        val kept = Kept(home)
        kept.undo.step("c") { it.remove("c") }
        // The old icon is off, and the new one is not on yet: the list of the phone has neither.
        val between = setOf(mail, clock)
        kept.others { it.following(between) }
        assertEquals(home, kept.undo.undo { it.back(kept.home, between) }?.home)
        // Then it is on, and what the Home always does with the apps of the phone finds the folder whole.
        val there = between + new
        kept.others { it.following(there) }
        kept.others { it.withoutGone(there) }
        assertEquals(listOf(new, mail), kept.home.tile("f")?.folder?.apps)
        assertEquals("Work", kept.home.tile("f")?.folder?.name)
        // Taken away and then changed, it comes back as it is now; gone from the phone, it doesn't; a shortcut of its own never takes its place.
        val less = home.remove("f")
        assertEquals(listOf(new, mail), home.back(less, there).tile("f")?.folder?.apps)
        assertEquals(mail, home.back(less, between).tile("f")?.app)
        // Those of a profile that is locked are not on the phone for now, whichever of them is on the Home: they come back all the same.
        val work = HomeLayout(dock = listOf(clock)).add(Tile("x", app = "org.x/.A#10")).add(Tile("y", app = "org.y/.A#10"))
        assertEquals(work, work.back(work.remove("y"), there))
    }

    /** Android, the files and the memory of myGlass, as what they do when a shortcut or the widget of another app comes and goes. */
    private inner class Phone(var home: HomeLayout) {
        private val state = MutableStateFlow(home)
        var undo = Undo({ state.value }) { how -> state.update(how) }
        val pinned = home.apps.filterTo(LinkedHashSet(), ::isPin)
        val bound = home.guests.toMutableSet()

        /** pins.json: whether each one that is there is spared, and whether a hand has taken it. */
        var file = pinned.associateWith { false to false }
        var records = file
        private var settled = true
        val now: HomeLayout get() = state.value

        fun others(how: (HomeLayout) -> HomeLayout) = state.update(how)

        /** As Pins.settle does, in its order. */
        fun settle(profiles: Set<String> = setOf("0")) {
            val (home, steps) = undo.seen()
            val held = home.apps.filter(::isPin)
            val taken = takenPins(steps.apps, held)
            val spared = sparedPins(records.mapValues { it.value.first }, held, first = !settled, taken + records.filterValues { it.second }.keys)
            for ((whose, ids) in toPin(held, pinned, profiles, spared + taken)) {
                pinned.removeAll { owner(it) == whose }
                pinned += ids.map { pinKey(whose.substringBeforeLast('#'), it, whose.substringAfterLast('#').toLong()) }
            }
            assertEquals(emptySet<String>(), lostPins(held, pinned, profiles))
            records = (held + taken).associateWith { false to (it in taken) } + spared.associateWith { true to false }
            file = records
            settled = true
        }

        /** As Guests.tidy does. */
        fun tidy() {
            val (home, steps) = undo.seen()
            bound.removeAll(leftover(bound, home.guests + steps.guests, emptySet()).toSet())
        }

        /** myGlass ends, with what was last saved in its two files, and starts again with this [home]. */
        fun ends(home: HomeLayout) {
            state.value = home
            undo = Undo({ state.value }) { how -> state.update(how) }
            records = file
            settled = false
        }
    }

    @Test
    fun `a shortcut that a hand has taken away is Android's until it can't be put back`() {
        val home = home.toDock(person, 0)
        val phone = Phone(home)
        phone.undo.step("s") { it.remove("s") }
        phone.settle()
        assertEquals("Android still holds it", setOf(person, site), phone.pinned)
        assertEquals("and its line says that a hand has it", mapOf(person to (false to false), site to (false to true)), phone.records)
        phone.undo.undo()
        phone.settle()
        assertEquals(home, phone.now)
        assertEquals(setOf(person, site), phone.pinned)
        assertEquals(false to false, phone.records[site])
        // Taken away again, and the Home is no longer changed: Android lets go of it, and nothing of it is kept.
        phone.undo.step("s") { it.remove("s") }
        phone.settle()
        phone.undo.forget()
        phone.settle()
        assertEquals(setOf(person), phone.pinned)
        assertEquals(setOf(person), phone.records.keys)
        // In a folder that goes with all it has, and out of the dock.
        val more = Phone(home.landed(home.tile("s")!!, Origin.Page, Landing.Into("m"), "new"))
        more.undo.step("m") { it.remove("m") }
        more.undo.step(null) { it.fromDock(person) }
        more.settle()
        assertEquals(setOf(person, site), more.pinned)
        more.undo.undo()
        more.undo.undo()
        more.settle()
        assertEquals(listOf(person, mail, clock, maps, site), more.now.apps)
        assertEquals(setOf(person, site), more.pinned)
        assertTrue(more.records.values.none { it.second })
    }

    @Test
    fun `if myGlass ends while it could be put back, it is let go the next time, and not spared for good`() {
        val phone = Phone(home)
        phone.undo.step("s") { it.remove("s") }
        phone.settle()
        assertEquals(setOf(site), phone.pinned)
        phone.ends(phone.now)
        phone.settle()
        assertEquals("a hand had taken it", emptySet<String>(), phone.pinned)
        assertEquals(emptySet<String>(), phone.records.keys)
        // The file of the settings is the one of before: it is on the Home, as Android has it, and nobody has taken it.
        val before = Phone(home)
        before.undo.step("s") { it.remove("s") }
        before.settle()
        before.ends(home)
        before.settle()
        assertEquals(setOf(site), before.pinned)
        assertEquals(mapOf(site to (false to false)), before.records)
        // One that went with a file that can't be read is another thing: it is spared, as it always was.
        val lost = Phone(home)
        lost.ends(HomeLayout())
        lost.settle()
        assertEquals(setOf(site), lost.pinned)
        assertEquals(mapOf(site to (true to false)), lost.records)
        lost.settle()
        assertEquals(setOf(site), lost.pinned)
    }

    @Test
    fun `the widget of another app is Android's until it can't be put back`() {
        val phone = Phone(home)
        phone.undo.step("w") { it.remove("w") }
        phone.tidy()
        assertEquals(setOf(7), phone.bound)
        phone.undo.undo()
        phone.tidy()
        assertEquals(home, phone.now)
        assertEquals(setOf(7), phone.bound)
        phone.undo.step("w") { it.remove("w") }
        phone.undo.forget()
        phone.tidy()
        assertEquals(emptySet<Int>(), phone.bound)
        val ended = Phone(home)
        ended.undo.step("w") { it.remove("w") }
        ended.tidy()
        ended.ends(ended.now)
        ended.tidy()
        assertEquals(emptySet<Int>(), ended.bound)
    }

    @Test
    fun `the last song and the events are kept while a widget on the Home shows them, or can be put back there`() {
        val playing = Tile(id = "p", widget = WidgetSpec(w = 4, h = 2, parts = listOf(Part(PartKind.Playing))), w = 4, h = 2)
        val agenda = Tile(id = "a", widget = WidgetSpec(w = 4, h = 2, parts = listOf(Part(PartKind.Text), Part(PartKind.Agenda))), w = 4, h = 2)
        val kept = Kept(home.add(playing, from = 2).add(agenda, from = 3))
        assertTrue(kept.undo.seen().shows(PartKind.Playing))
        assertTrue(kept.undo.seen().shows(PartKind.Agenda))
        // The other widget of myGlass shows neither.
        assertFalse(Kept(home).undo.seen().shows(PartKind.Playing) || Kept(home).undo.seen().shows(PartKind.Agenda))
        // Taken away while the Home is being changed, «Annulla» can put it back: kept, or it would come back empty, and then fill.
        kept.undo.step("p") { it.remove("p") }
        assertTrue(kept.undo.seen().shows(PartKind.Playing))
        kept.undo.undo()
        assertTrue(kept.undo.seen().shows(PartKind.Playing))
        kept.undo.step("p") { it.remove("p") }
        kept.undo.forget()
        assertFalse(kept.undo.seen().shows(PartKind.Playing))
        assertTrue(kept.undo.seen().shows(PartKind.Agenda))
        // Changed in its editor, without the events: the same tile, which shows them no more.
        kept.undo.step("a") { it.replace("a", agenda.widget!!.copy(parts = listOf(Part(PartKind.Text)))) }
        assertTrue(kept.undo.seen().shows(PartKind.Agenda))
        kept.undo.forget()
        assertFalse(kept.undo.seen().shows(PartKind.Agenda))
        // Whoever else changes the Home, as a copy that is put back, leaves nothing that a hand can put back.
        val other = Kept(home.add(playing, from = 2))
        other.undo.step("c") { it.remove("c") }
        other.others { it.remove("p") }
        assertFalse(other.undo.seen().shows(PartKind.Playing))
    }

    private var made = 0
    private fun fresh() = "id${made++}"

    private val all = (0 until 24).map { "p$it/.A#0" }
    private val pins = (0 until 10).map { pinKey("w${it % 3}", "s$it", 0) }

    /** A Home with something of everything. */
    private fun any(r: Random): HomeLayout {
        var home = HomeLayout(shape = Shape(r.nextInt(3, 7), r.nextInt(4, 9), r.nextInt(3, 7)))
        for (app in (all.shuffled(r).take(r.nextInt(4, 16)) + pins.shuffled(r).take(r.nextInt(1, 8))).shuffled(r)) {
            home = when (r.nextInt(4)) {
                0 -> home.toDock(app, r.nextInt(6))
                else -> home.add(Tile(id = fresh(), app = app), r.nextInt(0, 3))
            }
        }
        repeat(r.nextInt(0, 4)) { home = home.add(Tile(id = fresh(), guest = Guest(100 + made, "g/.W#0"), w = r.nextInt(1, 3), h = r.nextInt(1, 3)), r.nextInt(0, 3)) }
        repeat(r.nextInt(0, 3)) { home = home.add(Tile(id = fresh(), widget = WidgetSpec(w = 2, h = 2), w = 2, h = 2), r.nextInt(0, 3)) }
        return home.remove("nothing")
    }

    /** Something that a hand does, whatever comes of it, with where to look when it is undone. */
    private fun hand(home: HomeLayout, r: Random): Pair<String?, (HomeLayout) -> HomeLayout>? {
        val tiles = home.tiles + home.docked
        val folders = tiles.filter { it.folder != null }
        when (r.nextInt(12)) {
            in 0..4 -> {
                val folder = folders.randomOrNull(r)
                val (tile, from) = when (r.nextInt(5)) {
                    0 -> Tile(id = "hand", app = (all + pins).random(r)) to Origin.Menu
                    1 -> (home.docked.randomOrNull(r) ?: return null) to Origin.Dock
                    2 -> folder?.let { Tile(id = "in", app = it.apps.random(r)) to Origin.In(it.id) } ?: return null
                    else -> (home.tiles.randomOrNull(r) ?: return null) to Origin.Page
                }
                val to = when (r.nextInt(4)) {
                    0 -> Landing.InDock(r.nextInt(-1, 7))
                    1 -> Landing.On(Spot(r.nextInt(0, home.pages + 1), r.nextInt(-1, 7), r.nextInt(-1, 9)))
                    else -> Landing.Into((tiles.randomOrNull(r) ?: return null).id)
                }
                val new = fresh()
                return lookedFor(tile, from, to, new) to { it.landed(tile, from, to, new) }
            }
            in 5..7 -> {
                val tile = tiles.randomOrNull(r) ?: return null
                return tile.id to { if (it.docked.any { one -> one.id == tile.id }) it.fromDock(tile.entry) else it.remove(tile.id) }
            }
            8 -> {
                val folder = folders.randomOrNull(r) ?: return null
                val app = folder.apps.random(r)
                val page = r.nextInt(home.pages)
                val new = fresh()
                return folder.id to { it.takenOut(folder.id, app, page, new) }
            }
            9 -> {
                val folder = folders.randomOrNull(r) ?: return null
                val page = r.nextInt(home.pages)
                return folder.id to { it.split(folder.id, page, ::fresh) }
            }
            10 -> {
                val folder = folders.randomOrNull(r) ?: return null
                val app = folder.apps.random(r)
                val at = r.nextInt(-1, 5)
                val large = r.nextBoolean()
                return folder.id to if (r.nextBoolean()) { it -> it.arranged(folder.id, app, at) } else { it -> it.grown(folder.id, large) }
            }
            else -> {
                val tile = home.tiles.filter { it.widget != null || it.guest != null }.randomOrNull(r) ?: return null
                val to = Place(tile.page, r.nextInt(0, 3), r.nextInt(0, 4), r.nextInt(1, 4), r.nextInt(1, 4))
                return tile.id to if (r.nextBoolean()) { it -> it.stretched(tile.id, to) ?: it } else { it -> it.panelled(tile.id, Panel.entries.random(r)) }
            }
        }
    }

    /** Something that is not done by a hand on that Home. */
    private fun other(home: HomeLayout, r: Random): (HomeLayout) -> HomeLayout {
        val new = fresh()
        val app = (home.apps + all + pins).random(r)
        val shape = Shape(r.nextInt(3, 7), r.nextInt(4, 9), r.nextInt(3, 7))
        val pages = home.pages
        val to = r.nextInt(pages)
        val id = 1000 + made
        return when (r.nextInt(6)) {
            0 -> { it -> it.add(Tile(id = new, app = app)) }
            1 -> { it -> it.without { one -> one == app } }
            2 -> { it -> it.reshaped(shape) }
            3 -> { it -> it.withPage() }
            4 -> { it -> it.pageMoved(0, to) }
            else -> { it -> it.add(Tile(id = new, guest = Guest(id, "g/.W#0"), w = 2, h = 1)) }
        }
    }

    @Test
    fun `whatever is done and undone, every Home that comes back is the one there was`() {
        var steps = 0
        var undone = 0
        repeat(1_500) { seed ->
            val r = Random(seed)
            val kept = Kept(any(r))
            // The Homes of before, as somebody who watches writes them down.
            val was = ArrayDeque<Pair<HomeLayout, String?>>()
            repeat(60) { turn ->
                val what = "seed $seed turn $turn"
                val before = kept.home
                when (r.nextInt(10)) {
                    in 0..5 -> {
                        val (at, how) = hand(before, r) ?: return@repeat
                        kept.undo.step(at, how)
                        if (kept.undo.steps.value.all.lastOrNull()?.home === before) {
                            was.addLast(before to at)
                            steps++
                        } else {
                            assertEquals("$what: only the order is another", seen(before), seen(kept.home))
                        }
                        if (was.size > UNDOES) was.removeFirst()
                    }
                    in 6..8 -> {
                        val undo = kept.undo.undo()
                        val last = was.removeLastOrNull()
                        assertEquals(what, last?.first, undo?.home)
                        assertEquals(what, last?.second, undo?.at)
                        assertEquals("$what: nothing else changes", last?.first ?: before, kept.home)
                        if (undo != null) {
                            // Where the Home goes there is something to see; and where it stays, that is in the dock.
                            val now = undo.home
                            val page = undo.page
                            if (page != null) assertFalse("$what: page $page is as it was", now.on(page) == before.on(page))
                            else assertFalse("$what: nothing is seen", now.docked == before.docked)
                            undone++
                        }
                    }
                    else -> {
                        kept.others(other(before, r))
                        kept.undo.look()
                        if (kept.home != before) was.clear()
                    }
                }
                assertEquals(what, was.map { it.first }, kept.undo.seen().steps.all.map { it.home })
            }
        }
        assertTrue("it happened: $steps done, $undone undone", steps > 20_000 && undone > 10_000)
    }

    @Test
    fun `whatever happens, nothing is lost, nothing is held for nobody, and what came after stays`() {
        var kept = 0
        var ended = 0
        repeat(1_500) { seed ->
            val r = Random(seed)
            val phone = Phone(any(r))
            // Of every Home that a hand has changed, the shortcuts that Android held then.
            val had = IdentityHashMap<HomeLayout, Set<String>>()
            fun hand(home: HomeLayout) = this.hand(home, r)?.let { (at, how) ->
                had[home] = home.apps.filterTo(HashSet()) { it in phone.pinned }
                phone.undo.step(at, how)
            }
            /** Android and the Home are made to agree, and they do. */
            fun agree(what: String) {
                val before = phone.pinned.toSet()
                val (home, steps) = phone.undo.seen()
                val own = home.apps.filterTo(HashSet(), ::isPin)
                val taken = takenPins(steps.apps, home.apps)
                phone.settle()
                phone.tidy()
                val spared = phone.records.filterValues { it.first }.keys
                // One that was on the Home for less than a moment Android has never heard of: it isn't asked for one that isn't there.
                assertEquals("$what: Android holds what is on the Home, and what it had of what can be put back or is spared", own + (taken + spared).filter { it in before }, phone.pinned.toSet())
                assertEquals("$what: and so its widgets", home.guests + steps.guests, phone.bound.toSet())
                assertEquals("$what: only what can be put back is said to be taken", taken, phone.records.filterValues { it.second }.keys)
                kept += taken.size
            }
            repeat(50) { turn ->
                val what = "seed $seed turn $turn"
                val before = phone.now
                when (r.nextInt(20)) {
                    in 0..9 -> hand(before)
                    in 10..12 -> {
                        val steps = phone.undo.seen().steps
                        val undone = phone.undo.undo()
                        assertEquals(what, steps.all.lastOrNull()?.home ?: before, phone.now)
                        // All that Android held for it then is there for it now, and so are its widgets.
                        if (undone != null) {
                            assertEquals("$what: shortcuts that Android has no more", emptyList<String>(), had.getValue(undone.home).filter { it !in phone.pinned })
                            assertEquals("$what: widgets that Android has no more", emptyList<Int>(), undone.home.guests.filter { it !in phone.bound })
                        }
                    }
                    13 -> {
                        val how = other(before, r)
                        phone.others(how)
                        phone.bound += phone.now.guests
                        val now = phone.now
                        // It is there, whatever is undone after it: at once, or after something else that a hand does.
                        if (now != before) {
                            if (r.nextBoolean()) hand(now)
                            repeat(3) { phone.undo.undo() }
                            assertEquals("$what: something that came after was taken away", seen(now), seen(phone.now))
                        }
                    }
                    14 -> phone.undo.forget()
                    in 15..18 -> agree(what)
                    else -> {
                        // It ends in the middle, and starts again from its files. A widget that Android has no more waits to be put back.
                        agree("$what, at the end")
                        val now = phone.now
                        val taken = phone.records.filterValues { it.second }.keys
                        phone.ends(now)
                        agree("$what, started again")
                        assertEquals("$what: a hand took them, and nobody can put them back", emptyList<String>(), taken.filter { it in phone.pinned })
                        assertEquals("$what: all that the Home has is there", now.apps.filterTo(HashSet(), ::isPin), phone.pinned.toSet() - phone.records.filterValues { it.first }.keys)
                        ended++
                    }
                }
            }
        }
        assertTrue("it happened: $kept kept for later, $ended ends", kept > 2_000 && ended > 2_000)
    }

    @Test
    fun `who looks from another thread finds it on the Home or among the steps, always`() {
        val kept = Kept(home)
        val gone = AtomicReference<String?>()
        val goes = AtomicBoolean(true)
        val looks = thread {
            var times = 0
            while (goes.get()) {
                val (home, steps) = kept.undo.seen()
                times++
                if (site !in home.apps && site !in steps.apps) gone.compareAndSet(null, "the shortcut, at the ${times}th look")
                if (7 !in home.guests && 7 !in steps.guests) gone.compareAndSet(null, "the widget, at the ${times}th look")
            }
        }
        // Others change the Home too, and give it back as it was: nothing that is on it goes meanwhile.
        val others = thread { while (goes.get()) kept.others { it.without { false } } }
        repeat(30_000) {
            kept.undo.step("s") { it.remove("s") }
            kept.undo.step("w") { it.remove("w") }
            kept.undo.undo()
            kept.undo.undo()
        }
        goes.set(false)
        looks.join()
        others.join()
        assertNull(gone.get())
        assertEquals(home, kept.home)
    }
}
