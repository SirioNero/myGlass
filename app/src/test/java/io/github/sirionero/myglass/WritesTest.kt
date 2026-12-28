package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Answers
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Piece
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.ofNow
import io.github.sirionero.myglass.search.offers
import io.github.sirionero.myglass.search.pieces
import io.github.sirionero.myglass.search.writes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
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
        assertFalse(writes(typed, listOf(section(Group.Pages, "p"), section(Group.Apps, "a"))))
        // What the phone finds besides the apps leaves room for them, under it.
        assertTrue(writes(typed, listOf(section(Group.Actions, "n"), section(Group.Chats, "c"), section(Group.Pages, "p"))))
        // A group with nothing in it is no app at the top.
        assertTrue(writes(typed, listOf(section(Group.Apps))))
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
        val found = Answers(listOf(section(Group.People, "p"), section(Group.Events, "e"), section(Group.Web, "w"), section(Group.FromWeb, "f")), listOf(section(Group.Files, "late")))
        // A row that writes was there with the letter before: Group.Events stands for it here, as one that is made of the words alone.
        val made = setOf(Group.Events, Group.Web, Group.FromWeb)
        assertEquals("People[p] Web[w2] FromWeb[f2] | Files[late]", found.ofNow(listOf(section(Group.Web, "w2"), section(Group.FromWeb, "f2")), made).said())
        // Back with the next letter, it has its rows of now.
        assertEquals("People[p] Events[e2] Web[w2] FromWeb[f2] | Files[late]", found.ofNow(listOf(section(Group.Events, "e2"), section(Group.Web, "w2"), section(Group.FromWeb, "f2")), made).said())
        // What was not made so waits for its source, even where the words alone have nothing.
        assertEquals("People[p] Events[e] Web[w] FromWeb[f] | Files[late]", found.ofNow(emptyList(), emptySet()).said())
        assertEquals("People[p] | Files[late]", found.ofNow(emptyList(), made).said())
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
