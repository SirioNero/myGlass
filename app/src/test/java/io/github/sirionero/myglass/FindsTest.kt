package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.FindRow
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.StateWords
import io.github.sirionero.myglass.search.Switched
import io.github.sirionero.myglass.search.opensItself
import io.github.sirionero.myglass.search.rowOf
import io.github.sirionero.myglass.search.stateOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The groups of «What it finds» on the page of the search: which source is in which, what each says closed, and which opens by itself. */
class FindsTest {
    private val italian = StateWords("Tutto acceso", "Tutto spento", "%1\$s, non\u00A0%2\$s", "e", "né")
    private val english = StateWords("All on", "All off", "%1\$s, not\u00A0%2\$s", "and", "or")

    private fun on(vararg names: String) = names.map { Switched(it, true) }

    private fun off(vararg names: String) = names.map { Switched(it, false) }

    @Test
    fun `each source that has a switch is in one group, in the order of the page, and the others in none`() {
        val switched = FindRow.entries.flatMap { it.groups }
        assertEquals(switched.distinct(), switched)
        assertEquals(Group.entries.toSet() - setOf(Group.Apps, Group.Listen, Group.Watch, Group.Jot), switched.toSet())
        for (row in FindRow.entries) for (group in row.groups) assertEquals("$group", row, rowOf(group))
        assertEquals(FindRow.Notes, rowOf(Group.Jot))
        for (group in listOf(Group.Apps, Group.Listen, Group.Watch)) assertNull("$group", rowOf(group))
        assertEquals(listOf(Group.People, Group.Chats, Group.Sms, Group.Notices), FindRow.People.groups)
        assertEquals(listOf(Group.Events, Group.Plan, Group.Clock), FindRow.Time.groups)
    }

    @Test
    fun `closed, a group says those that are on first, then those that are not, with and and nor`() {
        // «non» and «né» go with what they say no to: at the end of a line, the line under them would read as what is found.
        assertEquals("Contatti e\u00A0conversazioni, non\u00A0SMS né\u00A0notifiche", stateOf(on("contatti", "conversazioni") + off("SMS", "notifiche"), italian))
        assertEquals(
            "Contacts and\u00A0conversations, not\u00A0text\u00A0messages or\u00A0notifications",
            stateOf(on("contacts", "conversations") + off("text\u00A0messages", "notifications"), english),
        )
        // In the order of the group, whichever is on.
        assertEquals("Conti e\u00A0impostazioni, non\u00A0azioni", stateOf(listOf(Switched("conti", true), Switched("azioni", false), Switched("impostazioni", true)), italian))
        assertEquals(
            "I tuoi impegni, non\u00A0nuovi impegni né\u00A0timer\u00A0e\u00A0sveglie",
            stateOf(on("i tuoi impegni") + off("nuovi impegni", "timer\u00A0e\u00A0sveglie"), italian),
        )
        assertEquals("App da scaricare, non\u00A0web, store né\u00A0Wikipedia", stateOf(on("app da scaricare") + off("web", "store", "Wikipedia"), italian))
        assertEquals("Text\u00A0messages, not\u00A0contacts", stateOf(off("contacts") + on("text\u00A0messages"), english))
        // A last name that has the word in it already: «e» is not said twice.
        assertEquals(
            "I tuoi impegni, timer\u00A0e\u00A0sveglie, non\u00A0nuovi impegni",
            stateOf(on("i tuoi impegni") + off("nuovi impegni") + on("timer\u00A0e\u00A0sveglie"), italian),
        )
    }

    /** The strings of [folder] by their names, with the spaces that hold words together as Android reads them. */
    private fun texts(folder: String) = Regex("""<string name="(\w+)">(.*?)</string>""").findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2].replace("\\u00A0", "\u00A0") }

    @Test
    fun `on a new phone the calendar and the clock say each thing once, and what is not found is said as such`() {
        // As the page says them, by the strings, with what is on from the start: new events and timers, not the events of the calendar.
        val short = mapOf(Group.Events to "search_short_events", Group.Plan to "search_short_plan", Group.Clock to "search_short_clock")
        for ((folder, said) in listOf(
            "values-it" to "Nuovi\u00A0impegni, timer\u00A0e\u00A0sveglie, non\u00A0i\u00A0tuoi\u00A0impegni",
            "values" to "New\u00A0events, timers\u00A0and\u00A0alarms, not\u00A0your\u00A0events",
        )) {
            val texts = texts(folder)
            val words = listOf("all_on", "all_off", "some", "and", "nor").map { texts.getValue("search_finds_$it") }
            val names = FindRow.Time.groups.map { Switched(texts.getValue(short.getValue(it)), it in Choices()) }
            assertEquals(folder, said, stateOf(names, StateWords(words[0], words[1], words[2], words[3], words[4])))
        }
    }

    @Test
    fun `text messages are one thing, as timers and alarms are, and a line does not end between their words`() {
        // With the largest letters the English pictures had «Conversations, / not contacts, text / messages or notifications».
        val texts = texts("values")
        val words = listOf("all_on", "all_off", "some", "and", "nor").map { texts.getValue("search_finds_$it") }
        val people = listOf("people" to false, "chats" to true, "sms" to false, "notices" to false).map { (name, on) -> Switched(texts.getValue("search_short_$name"), on) }
        assertEquals(
            "Conversations, not\u00A0contacts, text\u00A0messages or\u00A0notifications",
            stateOf(people, StateWords(words[0], words[1], words[2], words[3], words[4])),
        )
        for ((folder, names) in listOf("values" to listOf("sms", "clock"), "values-it" to listOf("clock"))) {
            for (name in names) assertFalse("$folder: $name", ' ' in texts(folder).getValue("search_short_$name"))
        }
    }

    @Test
    fun `the events, yours and the new ones, are one thing each, and a line does not end inside their names`() {
        // At 100% on a phone of 360 to 393 dp the row of the calendar went on as «I tuoi impegni e nuovi / impegni, non timer e sveglie».
        for ((folder, said) in listOf(
            "values-it" to "I\u00A0tuoi\u00A0impegni e\u00A0nuovi\u00A0impegni, non\u00A0timer\u00A0e\u00A0sveglie",
            "values" to "Your\u00A0events and\u00A0new\u00A0events, not\u00A0timers\u00A0and\u00A0alarms",
        )) {
            val texts = texts(folder)
            for (name in listOf("events", "plan")) assertFalse("$folder: $name", ' ' in texts.getValue("search_short_$name"))
            val words = listOf("all_on", "all_off", "some", "and", "nor").map { texts.getValue("search_finds_$it") }
            val time = listOf("events" to true, "plan" to true, "clock" to false).map { (name, on) -> Switched(texts.getValue("search_short_$name"), on) }
            assertEquals(folder, said, stateOf(time, StateWords(words[0], words[1], words[2], words[3], words[4])))
        }
    }

    @Test
    fun `all on and all off are said so, also for one alone, and a group with nothing says nothing`() {
        assertEquals("Tutto acceso", stateOf(on("conti", "azioni", "impostazioni"), italian))
        assertEquals("Tutto spento", stateOf(off("musica", "file"), italian))
        assertEquals("All on", stateOf(on("events"), english))
        assertEquals("All off", stateOf(off("events"), english))
        assertNull(stateOf(emptyList(), italian))
    }

    @Test
    fun `the name of an app keeps its letters, and the first word that is not one has a capital`() {
        val players = listOf(Switched("myCar", true, app = true), Switched("Xonos", true, app = true))
        assertEquals("myCar e\u00A0Xonos, non\u00A0musica né\u00A0file", stateOf(players + off("musica", "file"), italian))
        assertEquals("Musica, non\u00A0myCar né\u00A0file", stateOf(on("musica") + Switched("myCar", false, app = true) + off("file"), italian))
        assertEquals("SMS, non\u00A0notifiche", stateOf(on("SMS") + off("notifiche"), italian))
        assertEquals("Wikipedia, not\u00A0apps to download", stateOf(off("apps to download") + on("Wikipedia"), english))
    }

    @Test
    fun `the group of what the page is opened for opens by itself, and so does one where something waits for a finger`() {
        fun opened(about: Group? = null, players: Boolean = false, helped: Group? = null, calendarless: Boolean = false, waiting: Set<FindRow> = emptySet()) =
            FindRow.entries.filter { opensItself(it, about, players, helped, calendarless, waiting) }
        assertEquals(emptyList<FindRow>(), opened())
        assertEquals(listOf(FindRow.People), opened(about = Group.Sms))
        assertEquals(listOf(FindRow.Web), opened(about = Group.Web))
        assertEquals(listOf(FindRow.Notes), opened(about = Group.Jot))
        assertEquals(listOf(FindRow.Time), opened(about = Group.Clock))
        assertEquals(listOf(FindRow.Media), opened(players = true))
        // Android is to be told about the contacts, and the events have no calendar: both groups, with the one it is opened for.
        assertEquals(listOf(FindRow.People, FindRow.Time, FindRow.Web), opened(about = Group.Web, helped = Group.People, calendarless = true))
        assertEquals(listOf(FindRow.Media), opened(helped = Group.Files))
        // Opened for the apps, which have no switch, or for the house, which does not open: none.
        assertEquals(emptyList<FindRow>(), opened(about = Group.Apps))
        assertTrue(opensItself(FindRow.House, Group.House, false, null, false, emptySet()))
        assertFalse(opensItself(FindRow.Basics, Group.House, true, Group.Events, true, setOf(FindRow.Notes)))
        // Where notes go after a copy, or to a list that can't be written in now, and a music app that was on in a copy: what the row
        // does not say while it is closed.
        assertEquals(listOf(FindRow.Media, FindRow.Notes), opened(waiting = setOf(FindRow.Notes, FindRow.Media)))
        assertEquals(listOf(FindRow.People, FindRow.Notes), opened(about = Group.Chats, waiting = setOf(FindRow.Notes)))
    }
}
