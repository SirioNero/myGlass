package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.CREATE_NOTE
import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.Grants
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.HOUSE_LIST
import io.github.sirionero.myglass.search.HomeList
import io.github.sirionero.myglass.search.HouseLine
import io.github.sirionero.myglass.search.Lists
import io.github.sirionero.myglass.search.NoteHouse
import io.github.sirionero.myglass.search.Notes
import io.github.sirionero.myglass.search.NotesApp
import io.github.sirionero.myglass.search.NotesSays
import io.github.sirionero.myglass.search.NotesTo
import io.github.sirionero.myglass.search.Outcome
import io.github.sirionero.myglass.search.Place
import io.github.sirionero.myglass.search.Signed
import io.github.sirionero.myglass.search.Taker
import io.github.sirionero.myglass.search.choosable
import io.github.sirionero.myglass.search.copiedNotes
import io.github.sirionero.myglass.search.copiedTo
import io.github.sirionero.myglass.search.keptNotes
import io.github.sirionero.myglass.search.listChips
import io.github.sirionero.myglass.search.namesOf
import io.github.sirionero.myglass.search.noteHouse
import io.github.sirionero.myglass.search.notesApps
import io.github.sirionero.myglass.search.notesSays
import io.github.sirionero.myglass.search.notesWait
import io.github.sirionero.myglass.search.opensHouse
import io.github.sirionero.myglass.search.placeOf
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Where a note goes: which apps are apps of notes, what a copy brings and what it does not, and the names of the lists. */
class NoteDoorTest {
    private val send = "android.intent.action.SEND"
    private val me = "io.github.sirionero.myglass"

    @Test
    fun `an app of notes is one that makes notes, or one that F-Droid has among them and takes a text, and never myGlass`() {
        val created = listOf(Taker("org.keep", "Make", CREATE_NOTE), Taker("org.both", "Make", CREATE_NOTE), Taker(me, "Note", CREATE_NOTE))
        val sent = listOf(
            Taker("org.messages", "Share", send), Taker("org.fossify.notes", "Share", send), Taker("org.fossify.notes", "Other", send),
            Taker("org.both", "Share", send), Taker(me, "Share", send),
        )
        val notes = setOf("org.fossify.notes", me)
        assertEquals(
            listOf(Taker("org.fossify.notes", "Share", send), Taker("org.both", "Share", send), Taker("org.keep", "Make", CREATE_NOTE)),
            notesApps(created, sent, notes::contains, me),
        )
        // An app that only takes a text, as one of messages, is not one; nor is any where F-Droid's list is not there.
        assertEquals(emptyList<Taker>(), notesApps(emptyList(), sent, { false }, me))
    }

    private val house = Signed("it.plancia.ha", "c1")
    private val notesApp = NotesApp(Signed("org.fossify.notes", "c2"), "Notes", "Share", send)
    private val list = NotesTo(house, "todo.shopping", "Shopping", "Shopping", 200)
    private val onHouse = Choices(groups = mapOf(Group.House.name to true), notes = HOUSE_LIST)

    @Test
    fun `notes go where they were chosen with a finger here, and only while that is there as it was`() {
        assertEquals(Place.Listed(HomeList("todo.shopping", "Shopping"), "Shopping", 200), placeOf(onHouse, Grants(house, notes = list), null))
        // The house off, or allowed for another app, has no list.
        assertNull(placeOf(onHouse.with(Group.House, false), Grants(house, notes = list), null))
        assertNull(placeOf(onHouse, Grants(Signed("it.plancia.ha", "other"), notes = list), null))
        assertNull(placeOf(onHouse, Grants(null, notes = list), null))
        // As a copy brings it: chosen, and nothing allowed.
        assertNull(placeOf(onHouse, Grants(house), null))
        assertNull(placeOf(Choices(notes = "org.fossify.notes"), Grants(), listOf(notesApp)))
        val app = Choices(notes = "org.fossify.notes")
        val toApp = Grants(notes = NotesTo(notesApp.signed))
        assertEquals(Place.App(notesApp), placeOf(app, toApp, listOf(notesApp)))
        assertNull("the apps are not known yet", placeOf(app, toApp, null))
        assertNull("signed by somebody else", placeOf(app, toApp, listOf(notesApp.copy(signed = Signed("org.fossify.notes", "c3")))))
        assertNull(placeOf(app.copy(notes = ""), toApp, listOf(notesApp)))
        assertNull(placeOf(app.copy(notes = null), toApp, listOf(notesApp)))
        // A line is never longer than myGlass sends, nor shorter than a letter, whatever was kept.
        assertEquals(1000, (placeOf(onHouse, Grants(house, notes = list.copy(longest = 5000)), null) as Place.Listed).longest)
        assertEquals(1, (placeOf(onHouse, Grants(house, notes = list.copy(longest = 0)), null) as Place.Listed).longest)
    }

    @Test
    fun `what is left of a choice is what still holds, and a copy brings the choice alone`() {
        val apps = listOf(notesApp.signed)
        val toApp = NotesTo(notesApp.signed)
        assertEquals(HOUSE_LIST to list, keptNotes(HOUSE_LIST, list, house = true, apps))
        // The house was turned off, or its app is gone: nothing is left of either.
        assertEquals("" to null, keptNotes(HOUSE_LIST, list, house = false, apps))
        // Another choice came, by a copy: what was allowed goes, and the choice of the copy stays, to be made again here.
        assertEquals("org.fossify.notes" to null, keptNotes("org.fossify.notes", list, house = true, apps))
        assertEquals(HOUSE_LIST to null, keptNotes(HOUSE_LIST, toApp, house = true, apps))
        assertEquals(HOUSE_LIST to null, keptNotes(HOUSE_LIST, null, house = false, apps))
        assertEquals(null to null, keptNotes(null, null, house = false, null))
        assertEquals("org.fossify.notes" to toApp, keptNotes("org.fossify.notes", toApp, house = false, apps))
        assertEquals("org.fossify.notes" to toApp, keptNotes("org.fossify.notes", toApp, house = false, null))
        // The app is gone, or came back signed by somebody else.
        assertEquals("" to null, keptNotes("org.fossify.notes", toApp, house = true, emptyList()))
        assertEquals("" to null, keptNotes("org.fossify.notes", toApp, house = true, listOf(Signed("org.fossify.notes", "c3"))))
        assertEquals("" to null, keptNotes("", toApp, house = true, apps))
    }

    @Test
    fun `a copy has where notes go, and nothing of the list nor of who was allowed`() {
        val copy = Json.encodeToString(Choices.serializer(), onHouse)
        assertEquals("""{"groups":{"House":true},"notes":"house"}""", copy)
        assertEquals(onHouse, Json.decodeFromString(Choices.serializer(), copy))
        // Before notes there was nothing of them: that is nobody has chosen.
        assertNull(Json.decodeFromString(Choices.serializer(), """{"groups":{"House":true}}""").notes)
        val granted = Grants(house, notes = list)
        assertEquals(granted, Json.decodeFromString(Grants.serializer(), Json.encodeToString(Grants.serializer(), granted)))
        assertEquals(Grants(house), Json.decodeFromString(Grants.serializer(), """{"house":{"app":"it.plancia.ha","by":"c1"}}"""))
    }

    @Test
    fun `two lists called the same are told apart by a number, in their order`() {
        val lists = listOf(HomeList("a", "Spesa"), HomeList("b", "Casa"), HomeList("c", "spesa"), HomeList("d", " Spesa \n"), HomeList("e", "Spesa (2)"))
        assertEquals(listOf("Spesa", "Casa", "spesa (2)", "Spesa (3)", "Spesa (2) (2)"), namesOf(lists))
        assertEquals(listOf("x".repeat(40)), namesOf(listOf(HomeList("a", "x".repeat(100)))))
    }

    @Test
    fun `the page says of the lists of the house only while the house is on`() {
        val some = Lists(Outcome.Ok, listOf(HomeList("todo.spesa", "Spesa")), 120)
        for (line in HouseLine.entries - HouseLine.On - HouseLine.Shut) assertEquals("$line", NoteHouse.None, noteHouse(line, Notes.On, some))
        assertEquals(NoteHouse.Lists, noteHouse(HouseLine.On, Notes.On, some))
        assertEquals("before it says, its lists are asked", NoteHouse.Lists, noteHouse(HouseLine.On, null, null))
        assertEquals(NoteHouse.Shut, noteHouse(HouseLine.On, Notes.Off, null))
        assertEquals("one that said yes and then no to the lists", NoteHouse.Shut, noteHouse(HouseLine.On, Notes.On, Lists(Outcome.NotAllowed)))
        assertEquals("one that does not let myGlass in, or is not ready", NoteHouse.Closed, noteHouse(HouseLine.Shut, null, null))
        for (notes in listOf(Notes.On, Notes.Off, null)) assertEquals("$notes", NoteHouse.Closed, noteHouse(HouseLine.Shut, notes, some))
        assertEquals("one from before notes", NoteHouse.Update, noteHouse(HouseLine.On, Notes.None, null))
        assertEquals("a list that did not come is still a list", NoteHouse.Lists, noteHouse(HouseLine.On, Notes.On, Lists(Outcome.Silent)))
    }

    @Test
    fun `a choice that only a copy brought is said where it can be made here`() {
        val app = Signed("org.notes", "b0")
        assertFalse(copiedNotes(null, null, NoteHouse.Lists, listOf("org.notes")))
        assertFalse(copiedNotes("", null, NoteHouse.Lists, listOf("org.notes")))
        assertTrue(copiedNotes(HOUSE_LIST, null, NoteHouse.Lists, emptyList()))
        assertTrue(copiedNotes(HOUSE_LIST, null, NoteHouse.Shut, emptyList()))
        assertFalse("nor while the house does not let myGlass in: its lists are not there to choose", copiedNotes(HOUSE_LIST, null, NoteHouse.Closed, emptyList()))
        assertTrue(copiedNotes("org.notes", null, NoteHouse.Closed, listOf("org.notes")))
        assertFalse("without the lists of a house there is nothing to choose", copiedNotes(HOUSE_LIST, null, NoteHouse.None, emptyList()))
        assertFalse(copiedNotes(HOUSE_LIST, null, NoteHouse.Update, emptyList()))
        assertFalse("chosen here", copiedNotes(HOUSE_LIST, NotesTo(app, "todo.spesa", "Spesa"), NoteHouse.Lists, emptyList()))
        assertTrue(copiedNotes("org.notes", null, NoteHouse.None, listOf("org.notes")))
        assertFalse("an app that is not here", copiedNotes("org.notes", null, NoteHouse.None, listOf("org.other")))
        assertFalse("nor while the apps are not known", copiedNotes("org.notes", null, NoteHouse.None, null))
        assertFalse(copiedNotes("org.notes", NotesTo(app), NoteHouse.None, listOf("org.notes")))
        // It says where they went: a list at home, or the app by its name.
        val notes = NotesApp(app, "Notes", "org.notes.New", CREATE_NOTE)
        assertEquals("a list at home", copiedTo(HOUSE_LIST, listOf(notes), "a list at home"))
        assertEquals("Notes", copiedTo("org.notes", listOf(notes), "a list at home"))
        assertNull(copiedTo("org.other", listOf(notes), "a list at home"))
        assertNull(copiedTo("org.notes", null, "a list at home"))
    }

    @Test
    fun `where the house does not let the chosen list be written in, its chip stays lit and one sentence says where that changes`() {
        val note = Place.Listed(HomeList("todo.note", "Note"), "Note", 30)
        val spesa = Place.Listed(HomeList("todo.spesa", "Spesa"), "Spesa", 30)
        val app = Place.App(NotesApp(Signed("org.notes", "b0"), "Notes", "org.notes.New", CREATE_NOTE))
        // Where it lets them, the lists that came; where they did not come, the chosen one.
        assertEquals(listOf(note, spesa), listChips(NoteHouse.Lists, listOf(note, spesa), spesa))
        assertEquals(listOf(note), listChips(NoteHouse.Lists, listOf(note), null))
        for (house in listOf(NoteHouse.Shut, NoteHouse.Update, NoteHouse.None, NoteHouse.Closed)) {
            assertEquals("$house", listOf(spesa), listChips(house, listOf(note, spesa), spesa))
            assertEquals("$house", emptyList<Place.Listed>(), listChips(house, listOf(note, spesa), null))
            assertEquals("$house", emptyList<Place.Listed>(), listChips(house, listOf(note, spesa), app))
        }
        // "A list at home" opens the house only where nothing tells where else that is done.
        assertTrue(opensHouse(NoteHouse.Shut, null))
        assertTrue(opensHouse(NoteHouse.Shut, app))
        assertFalse(opensHouse(NoteHouse.Shut, note))
        for (house in NoteHouse.entries - NoteHouse.Shut) assertFalse("$house", opensHouse(house, null))
        // One sentence for where notes go.
        assertEquals(listOf(NotesSays.ListShut), notesSays(note, NoteHouse.Shut, copied = false))
        assertEquals(listOf(NotesSays.ListUpdate), notesSays(note, NoteHouse.Update, copied = false))
        assertEquals(listOf(NotesSays.List), notesSays(note, NoteHouse.Lists, copied = false))
        assertEquals(listOf(NotesSays.List), notesSays(note, NoteHouse.None, copied = false))
        assertEquals(listOf(NotesSays.App, NotesSays.Shut), notesSays(app, NoteHouse.Shut, copied = false))
        assertEquals(listOf(NotesSays.App), notesSays(app, NoteHouse.Lists, copied = false))
        // The first time: nothing chosen, and the house does not allow its lists yet.
        assertEquals(listOf(NotesSays.Shut), notesSays(null, NoteHouse.Shut, copied = false))
        assertEquals(listOf(NotesSays.Update), notesSays(null, NoteHouse.Update, copied = false))
        assertEquals(listOf(NotesSays.Nowhere), notesSays(null, NoteHouse.Lists, copied = false))
        // The house gave its lists, and has none: that one is made there, where nothing chosen was to say why there is none.
        assertEquals(listOf(NotesSays.NoLists), notesSays(null, NoteHouse.Lists, copied = false, listless = true))
        assertEquals(listOf(NotesSays.App), notesSays(app, NoteHouse.Lists, copied = false, listless = true))
        assertEquals(listOf(NotesSays.Copied), notesSays(null, NoteHouse.Lists, copied = true, listless = true))
        assertEquals(listOf(NotesSays.Nowhere), notesSays(null, NoteHouse.None, copied = false, listless = true))
        assertEquals(listOf(NotesSays.Copied, NotesSays.Shut), notesSays(null, NoteHouse.Shut, copied = true))
        assertEquals(listOf(NotesSays.Copied), notesSays(null, NoteHouse.Lists, copied = true))
        // The house does not let myGlass in, or is not ready: nothing of a switch for notes, which is not what is to change first.
        assertEquals(listOf(NotesSays.ListClosed), notesSays(note, NoteHouse.Closed, copied = false))
        assertEquals(listOf(NotesSays.App), notesSays(app, NoteHouse.Closed, copied = false))
        assertEquals(listOf(NotesSays.Nowhere), notesSays(null, NoteHouse.Closed, copied = false))
        assertEquals(listOf(NotesSays.Copied, NotesSays.App), notesSays(app, NoteHouse.Closed, copied = true))
    }

    @Test
    fun `where notes go waits for a finger after a copy, and where the list chosen can't be written in now, not where nothing is chosen`() {
        val spesa = Place.Listed(HomeList("todo.spesa", "Spesa"), "Spesa", 30)
        val app = Place.App(NotesApp(Signed("org.notes", "b0"), "Notes", "org.notes.New", CREATE_NOTE))
        // Casa off or shut, the switch of notes off in the house, a house to be updated: «Spesa» under the title, and it is not so.
        for (house in listOf(NoteHouse.Closed, NoteHouse.Shut, NoteHouse.Update)) assertTrue("$house", notesWait(spesa, house, copied = false))
        for (house in listOf(NoteHouse.Lists, NoteHouse.None)) assertFalse("$house", notesWait(spesa, house, copied = false))
        for (house in NoteHouse.entries) {
            // For who writes in no list, a house that does not allow them is as it is.
            assertFalse("$house", notesWait(null, house, copied = false))
            assertFalse("$house", notesWait(app, house, copied = false))
            assertTrue("$house", notesWait(null, house, copied = true))
        }
    }

    @Test
    fun `somebody is offered to choose where notes go only where there is somewhere`() {
        assertFalse(choosable(0, NoteHouse.None))
        assertFalse("one from before notes is to be updated first", choosable(0, NoteHouse.Update))
        assertTrue(choosable(1, NoteHouse.None))
        assertTrue(choosable(0, NoteHouse.Lists))
        assertTrue("where its app does not allow them yet, the page says how", choosable(0, NoteHouse.Shut))
        assertFalse("where it does not let myGlass in, its own line says what to do", choosable(0, NoteHouse.Closed))
        assertTrue(choosable(1, NoteHouse.Closed))
    }
}
