package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Answers
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Piece
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.errandIn
import io.github.sirionero.myglass.search.gather
import io.github.sirionero.myglass.search.mayJot
import io.github.sirionero.myglass.search.ofNow
import io.github.sirionero.myglass.search.offers
import io.github.sirionero.myglass.search.pieces
import io.github.sirionero.myglass.search.writes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale
import kotlin.random.Random

/** When the rows that write what is typed somewhere may be there, and how what is made of the words alone goes with a letter. */
class WritesTest {
    private fun section(group: Group, vararg rows: String) = Section(group, rows.toList())

    private fun Answers<String>.said() = "${first.joinToString(" ") { "${it.group}${it.rows}" }} | ${late.joinToString(" ") { "${it.group}${it.rows}" }}"

    private fun List<Piece<String>>.said() = joinToString(" ") { piece ->
        when (piece) {
            is Piece.Rows -> "${piece.section.group}${piece.section.rows}"
            is Piece.Offers -> "offers${piece.groups}"
            else -> "$piece"
        }
    }

    @Test
    fun `only two words or more write, with nothing else in the way`() {
        assertTrue(writes("dentista martedì alle 15", emptyList()))
        assertTrue(writes("cena domani", emptyList()))
        assertTrue("whatever is between them", writes("cena\u00A0domani", emptyList()))
        assertTrue(writes("  cena   domani  ", emptyList()))
        assertFalse(writes("dentista", emptyList()))
        assertFalse(writes("  dentista  ", emptyList()))
        assertFalse(writes("", emptyList()))
        assertFalse(writes("   ", emptyList()))
    }

    @Test
    fun `who looks for an app, or works something out, sees no row more`() {
        val typed = "dentista martedì alle 15"
        assertFalse(writes(typed, listOf(section(Group.Apps, "a"))))
        assertFalse(writes(typed, listOf(section(Group.Sums, "="), section(Group.Pages, "p"))))
        // Nor who sets a clock: the card of a timer or an alarm is as sure as a sum.
        assertFalse(writes("timer di 10 minuti", listOf(section(Group.Clock, "t"), section(Group.Pages, "p"))))
        assertTrue(writes("timer di 10 minuti", listOf(section(Group.Clock), section(Group.Pages, "p"))))
        assertFalse(writes(typed, listOf(section(Group.Pages, "p"), section(Group.Apps, "a"))))
        // What the phone finds besides the apps leaves room for them, under it.
        assertTrue(writes(typed, listOf(section(Group.Actions, "n"), section(Group.Chats, "c"), section(Group.Pages, "p"))))
        // A group with nothing in it is no app at the top.
        assertTrue(writes(typed, listOf(section(Group.Apps))))
    }

    @Test
    fun `a sentence of the house is no note, and a thing to do with its verb is one`() {
        val at = 1_798_491_600_000L
        val house = setOf(Group.House, Group.Jot)
        fun jots(typed: String, now: List<Section<String>> = emptyList(), on: Set<Group> = house) =
            mayJot(typed, now, errandIn(typed, at, ZoneId.of("Europe/Rome"), Locale.ITALY), on)
        // What the head of the voice understood as said to the house, as it is said and as it is asked: no row, as for a timer. So a
        // song that is said as one, with the house on (the art director, 29 December 2026).
        for (typed in listOf(
            "Ehi, mi accendi la luce della veranda?", "Accendi la luce della veranda.", "accendi la luce veranda", "spegni la lampada isola",
            "Puoi aprire il garage?", "chiudi la tenda", "Hey, can you turn on luce veranda?", "Turn on luce veranda.", "turn the porch light off",
            "Chiudi gli occhi",
        )) assertFalse(typed, jots(typed))
        // A thing to do, written as notes are, also after what a voice says first; and the rest of always, who is where too.
        for (typed in listOf(
            "aprire un conto in banca", "chiudere il gas prima di uscire", "accendere il forno alle 18", "comprare il latte", "dentista domani alle 15",
            "Ehi, aprire un conto", "Ok, chiudere il gas prima di uscire", "dov'è Anna", "Dov'è l'amore",
        )) assertTrue(typed, jots(typed))
        // Without the house no row of it comes, and a sentence taken so loses nothing.
        for (typed in listOf(
            "Chiudi gli occhi", "Chiudi la valigia", "Chiudi il gas prima di uscire", "Apri la posta", "Close the deal", "Accendi la luce della veranda.",
            "dov'è Anna",
        )) assertTrue(typed, jots(typed, on = setOf(Group.Jot)))
        // And as before, under an app, a sum, a clock, or for one word.
        assertFalse(jots("aprire un conto in banca", listOf(section(Group.Apps, "a"))))
        assertFalse(jots("timer di 10 minuti", listOf(section(Group.Clock, "t"))))
        assertFalse(jots("latte"))
    }

    @Test
    fun `what is made of the words alone has the words of now`() {
        val found = Answers(listOf(section(Group.People, "p"), section(Group.Web, "w"), section(Group.Stores, "s"), section(Group.FromWeb, "f")), listOf(section(Group.Downloads, "d")))
        val last = listOf(section(Group.Web, "w2"), section(Group.Stores, "s2"), section(Group.FromWeb, "f2"))
        val made = setOf(Group.Web, Group.Stores, Group.FromWeb)
        assertEquals("People[p] Web[w2] Stores[s2] FromWeb[f2] | Downloads[d]", found.ofNow(last, made).said())
    }

    @Test
    fun `one that is not there any more goes with the letter, and what the slow sources found stays`() {
        val found = Answers(listOf(section(Group.People, "p"), section(Group.Plan, "e"), section(Group.Web, "w"), section(Group.FromWeb, "f")), listOf(section(Group.Files, "late")))
        // The card of a new event was there with the letter before.
        val made = setOf(Group.Plan, Group.Web, Group.FromWeb)
        assertEquals("People[p] Web[w2] FromWeb[f2] | Files[late]", found.ofNow(listOf(section(Group.Web, "w2"), section(Group.FromWeb, "f2")), made).said())
        // Back with the next letter, it has its rows of now.
        assertEquals("People[p] Plan[e2] Web[w2] FromWeb[f2] | Files[late]", found.ofNow(listOf(section(Group.Plan, "e2"), section(Group.Web, "w2"), section(Group.FromWeb, "f2")), made).said())
        // What was not made so waits for its source, even where the words alone have nothing.
        assertEquals("People[p] Plan[e] Web[w] FromWeb[f] | Files[late]", found.ofNow(emptyList(), emptySet()).said())
        assertEquals("People[p] | Files[late]", found.ofNow(emptyList(), made).said())
    }

    @Test(timeout = 20_000)
    fun `one that was not there comes as every new row, with what the slow sources found in time`() = runBlocking {
        // The words before had no card: what was found for them, and the web.
        val found = Answers(listOf(section(Group.People, "p"), section(Group.Web, "w")), emptyList())
        val made = setOf(Group.Web)
        // A letter later they have one: until the slow sources answer it is not there, and the web has the words of now.
        val last = listOf(section(Group.Plan, "e"), section(Group.Web, "w2"))
        assertEquals("People[p] Web[w2] | ", found.ofNow(last, made).said())
        // It comes when they are shown, over the web, which goes down under it; and so where they take longer than they are waited for.
        val shown = ArrayList<String>()
        gather(listOf({ delay(30); section(Group.People, "p2") }), last, patience = 150) { shown += it.said() }
        assertEquals(listOf("People[p2] Plan[e] Web[w2] | "), shown)
        shown.clear()
        val late = CompletableDeferred<Unit>()
        gather(listOf({ late.await(); section(Group.Files, "f") }), last, patience = 20) {
            shown += it.said()
            late.complete(Unit)
        }
        assertEquals(listOf("Plan[e] Web[w2] | ", "Plan[e] Web[w2] | Files[f]"), shown)
    }

    @Test(timeout = 20_000)
    fun `the card is over the events found, which stay right under it, and under who is found`() = runBlocking {
        // «cena sabato» finds the suppers of the calendar, somebody, a message: the card that writes a new one is right over the suppers.
        val last = listOf(section(Group.Plan, "e"), section(Group.Web, "w"))
        val shown = ArrayList<String>()
        gather(listOf({ section(Group.Sms, "s") }, { section(Group.Events, "cena") }, { section(Group.People, "p") }), last, patience = 150) { shown += it.said() }
        assertEquals(listOf("People[p] Plan[e] Events[cena] Sms[s] Web[w] | "), shown)
        // Where the events come late they go under all the rest, as every late row: the card does not move.
        shown.clear()
        val late = CompletableDeferred<Unit>()
        gather(listOf({ late.await(); section(Group.Events, "cena") }), last, patience = 20) {
            shown += it.said()
            late.complete(Unit)
        }
        assertEquals(listOf("Plan[e] Web[w] | ", "Plan[e] Web[w] | Events[cena]"), shown)
    }

    @Test
    fun `for the web, the stores and the results from the web nothing changes`() {
        // They are there with any words: what was before is what is now, whatever else was found, and so is what is offered under them.
        val made = listOf(Group.Web, Group.Stores, Group.FromWeb)
        val slow = listOf(Group.People, Group.Events, Group.House, Group.Music, Group.Files, Group.Downloads)
        val random = Random(9)
        repeat(2_000) {
            val first = (slow.filter { random.nextBoolean() } + made.filter { random.nextBoolean() }).sorted().map { section(it, "${it}0") }
            val late = slow.filter { one -> random.nextInt(4) == 0 && first.none { it.group == one } }.map { section(it, "${it}late") }
            val there = made.filter { random.nextBoolean() }
            val last = there.map { section(it, "${it}1") }
            val found = Answers(first, late)
            val before = { old: Section<String> -> last.firstOrNull { it.group == old.group } ?: old }
            val was = Answers(found.first.map(before), found.late.map(before))
            val now = found.ofNow(last, there.toSet())
            assertEquals(was.said(), now.said())
            val offered = offers("dentista martedì") { it == Group.People }
            assertEquals(pieces(emptyList(), was, offered).said(), pieces(emptyList(), now, offered).said())
        }
    }
}
