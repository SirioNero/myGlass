package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.Gathered
import io.github.sirionero.myglass.apps.Gathering
import io.github.sirionero.myglass.apps.GatheringApp
import io.github.sirionero.myglass.apps.gather
import io.github.sirionero.myglass.apps.gathering
import io.github.sirionero.myglass.apps.indexShown
import io.github.sirionero.myglass.apps.letterOf
import io.github.sirionero.myglass.apps.lettered
import io.github.sirionero.myglass.search.AppKind
import io.github.sirionero.myglass.search.wordsOf
import org.junit.Assert.assertEquals
import org.junit.Test

class GatheringsTest {
    private val now = 1_800_000_000_000L
    private val day = 24 * 3600 * 1000L

    private fun app(
        name: String,
        kinds: Set<AppKind> = emptySet(),
        categories: List<String> = emptyList(),
        settings: Boolean = false,
        installed: Long? = null,
        opened: Double = 0.0,
    ) = GatheringApp(name, kinds, categories, settings, installed, opened)

    private fun List<Gathered<String>>.said() = map { "${it.gathering}: ${it.apps.joinToString()}" }

    @Test
    fun `an app is in the first collection of the table that takes it, the games before all`() {
        assertEquals(Gathering.Talk, app("Signal", setOf(AppKind.Messages)).gathering())
        // F-Droid calls it a messenger, and Android a social app: the table has the calls and the messages first.
        assertEquals(Gathering.Talk, app("Molly", setOf(AppKind.Social), listOf("Messaging")).gathering())
        assertEquals(Gathering.Games, app("Chess", setOf(AppKind.Audio), listOf("Board Game")).gathering())
        assertEquals(Gathering.Games, app("Shattered", categories = listOf("Role-playing Game")).gathering())
        assertEquals(Gathering.Tools, app("Firefox", setOf(AppKind.Browser), listOf("Browser")).gathering())
        assertEquals(Gathering.Security, app("KeePassDX", categories = listOf("Password & 2FA")).gathering())
        assertEquals(Gathering.Health, app("Loop", categories = listOf("Habit Tracker")).gathering())
        assertEquals(Gathering.Work, app("Etar", setOf(AppKind.Calendar), listOf("Calendar & Agenda")).gathering())
        assertEquals(Gathering.Tools, app("Impostazioni", settings = true).gathering())
        assertEquals(Gathering.Other, app("Something").gathering())
        assertEquals(Gathering.Other, app("Religious", categories = listOf("Religion")).gathering())
    }

    @Test
    fun `the categories of F-Droid are found however they are written`() {
        assertEquals(Gathering.Talk, app("A", categories = listOf("phone sms")).gathering())
        assertEquals(Gathering.Talk, app("B", categories = listOf(wordsOf("Phone & SMS"))).gathering())
        assertEquals(Gathering.Work, app("C", categories = listOf("CALENDAR & AGENDA")).gathering())
    }

    @Test
    fun `most used and new come first, then the others by how much they are opened, and the rest at the end`() {
        val apps = listOf(
            app("Alpha", setOf(AppKind.Messages), opened = 1.0),
            app("Beta", categories = listOf("Board Game"), opened = 5.0),
            app("Gamma"),
            app("Delta", setOf(AppKind.Clock), installed = now - 2 * day),
            app("Epsilon", setOf(AppKind.Maps), installed = now - 40 * day),
            app("Zeta", setOf(AppKind.Clock), installed = now - day, opened = 0.5),
            app("Eta", setOf(AppKind.Phone)),
            app("Theta", setOf(AppKind.Maps)),
            app("Iota", categories = listOf("Puzzle Game")),
        )
        assertEquals(
            listOf(
                "MostUsed: Beta, Alpha, Zeta",
                "New: Zeta, Delta",
                "Games: Beta, Iota",
                "Talk: Alpha, Eta",
                "Tools: Zeta, Delta",
                "Maps: Epsilon, Theta",
                "Other: Gamma",
            ),
            gather(apps, now).said(),
        )
    }

    @Test
    fun `most used has four apps at the most, and none without any opened`() {
        val opened = (1..6).map { app("App $it", opened = it.toDouble()) }
        assertEquals("MostUsed: App 6, App 5, App 4, App 3", gather(opened, now).said().first())
        assertEquals(listOf("Other: App 1, App 2"), gather((1..2).map { app("App $it") }, now).said())
    }

    @Test
    fun `an app is new for thirty days after it was installed, and one that came with the phone never is`() {
        val apps = listOf(
            app("Old", installed = now - 30 * day),
            app("Young", installed = now - 30 * day + 1),
            app("Born with it", installed = null),
            app("From a clock put back", installed = now + day),
        )
        assertEquals(listOf("New: Young", "Other: Old, Young, Born with it, From a clock put back"), gather(apps, now).said())
    }

    @Test
    fun `collections opened as much are in the order of the table`() {
        val apps = listOf("Map", "Phone", "Clock", "Atlas", "Dialer", "Alarm").zip(listOf(AppKind.Maps, AppKind.Phone, AppKind.Clock).let { it + it })
            .map { (name, kind) -> app(name, setOf(kind)) }
        assertEquals(listOf("Talk: Phone, Dialer", "Maps: Map, Atlas", "Tools: Clock, Alarm"), gather(apps, now).said())
    }

    @Test
    fun `a collection of a kind with one app alone is in the others, with them as much opened as it is`() {
        val apps = listOf(
            app("Signal", setOf(AppKind.Messages), opened = 2.0),
            app("Phone", setOf(AppKind.Phone)),
            app("Chess", categories = listOf("Board Game"), opened = 3.0),
            app("Clock", setOf(AppKind.Clock), installed = now - day),
            app("Something", opened = 1.0),
            app("Map", setOf(AppKind.Maps)),
        )
        assertEquals(
            listOf("MostUsed: Chess, Signal, Something", "New: Clock", "Talk: Signal, Phone", "Other: Chess, Something, Clock, Map"),
            gather(apps, now).said(),
        )
        // Alone in the others too, the others are there.
        assertEquals(listOf("Other: Map"), gather(listOf(app("Map", setOf(AppKind.Maps))), now).said())
    }

    @Test
    fun `in a collection the apps opened more come first, and the others as the list has them`() {
        val apps = listOf(
            app("A", setOf(AppKind.Clock)),
            app("B", setOf(AppKind.Clock), opened = 0.1),
            app("C", setOf(AppKind.Clock)),
            app("D", setOf(AppKind.Clock), opened = 3.0),
        )
        assertEquals("Tools: D, B, A, C", gather(apps, now).said().last())
    }

    @Test
    fun `every app is in one collection between the calls and the others, whatever it is`() {
        val kinds = AppKind.entries
        val apps = (0 until 200).map { i ->
            val categories = if (i % 3 == 0) listOf("Note") else emptyList()
            app("App $i", if (i % 5 == 0) emptySet() else setOf(kinds[i % kinds.size]), categories, opened = (i % 7).toDouble())
        }
        val gathered = gather(apps, now).filter { it.gathering != Gathering.MostUsed && it.gathering != Gathering.New }
        assertEquals(apps.map { it.app }.sorted(), gathered.flatMap { it.apps }.sorted())
        assertEquals(gathered.map { it.gathering }.distinct(), gathered.map { it.gathering })
        assertEquals(Gathering.Other, gathered.last().gathering)
    }

    @Test
    fun `an app is under the first letter of its name, without its accent, and one of no letter at the end`() {
        assertEquals('E', letterOf("éclair"))
        assertEquals('A', letterOf("  Ärzte"))
        assertEquals('V', letterOf("@Voice"))
        assertEquals('#', letterOf("1Password"))
        assertEquals('#', letterOf("Ελληνικά"))
        assertEquals('#', letterOf(""))
        val apps = listOf("beta", "Alpha", "1Password", "ärzte", "Zeta", "éclair", "Ω")
        assertEquals(
            listOf('A' to listOf("Alpha", "ärzte"), 'B' to listOf("beta"), 'E' to listOf("éclair"), 'Z' to listOf("Zeta"), '#' to listOf("1Password", "Ω")),
            lettered(apps) { it },
        )
    }

    @Test
    fun `an index without room for all its letters has one every two`() {
        assertEquals("ABCD#".toList(), indexShown("ABCD#".toList(), all = true))
        assertEquals("A•C•#".toList(), indexShown("ABCD#".toList(), all = false))
    }
}
