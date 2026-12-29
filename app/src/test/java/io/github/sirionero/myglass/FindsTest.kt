package io.github.sirionero.myglass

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

/** The groups of «What it finds» on the page of the search: which source is in which, what each says closed, and which opens by itself. */
class FindsTest {
    private val italian = StateWords("Tutto acceso", "Tutto spento", "%1\$s, non %2\$s", "e", "né")
    private val english = StateWords("All on", "All off", "%1\$s, not %2\$s", "and", "or")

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
        assertEquals("Contatti e conversazioni, non SMS né notifiche", stateOf(on("contatti", "conversazioni") + off("SMS", "notifiche"), italian))
        assertEquals(
            "Contacts and conversations, not text messages or notifications",
            stateOf(on("contacts", "conversations") + off("text messages", "notifications"), english),
        )
        // In the order of the group, whichever is on.
        assertEquals("Conti e impostazioni, non azioni", stateOf(listOf(Switched("conti", true), Switched("azioni", false), Switched("impostazioni", true)), italian))
        assertEquals("Impegni, non nuovi impegni né timer e sveglie", stateOf(on("impegni") + off("nuovi impegni", "timer e sveglie"), italian))
        assertEquals("App da scaricare, non web, store né Wikipedia", stateOf(on("app da scaricare") + off("web", "store", "Wikipedia"), italian))
        assertEquals("Text messages, not contacts", stateOf(off("contacts") + on("text messages"), english))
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
        assertEquals("myCar e Xonos, non musica né file", stateOf(players + off("musica", "file"), italian))
        assertEquals("Musica, non myCar né file", stateOf(on("musica") + Switched("myCar", false, app = true) + off("file"), italian))
        assertEquals("SMS, non notifiche", stateOf(on("SMS") + off("notifiche"), italian))
        assertEquals("Wikipedia, not apps to download", stateOf(off("apps to download") + on("Wikipedia"), english))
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
