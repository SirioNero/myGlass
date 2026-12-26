package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.MOST_THINGS
import io.github.sirionero.myglass.search.Outcome
import io.github.sirionero.myglass.search.PACT
import io.github.sirionero.myglass.search.Said
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Verb
import io.github.sirionero.myglass.search.greeting
import io.github.sirionero.myglass.search.now
import io.github.sirionero.myglass.search.thingOf
import io.github.sirionero.myglass.search.thingsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What crosses between myGlass and an app that has the things of a house: docs/SOURCES.md, and everything that isn't in it. */
class HousePactTest {
    private val light = mapOf(
        "id" to "light.kitchen", "title" to "Kitchen light", "place" to "Kitchen", "words" to "ceiling", "kind" to "light",
        "state" to "off", "verb" to "on", "opens" to 1L, "at" to 1_000L,
    )

    private fun row(vararg cells: Pair<String, Any?>) = thingOf((light + cells)::get)

    @Test
    fun `a row is a thing, with all that it says`() {
        assertEquals(Thing("light.kitchen", "Kitchen light", ThingKind.Light, "Kitchen", "ceiling", How.Off, verb = Verb.On, opens = true, at = 1_000), row())
        val sensor = thingOf(mapOf("id" to "s", "title" to "Study", "kind" to "sensor", "number" to 21.5, "unit" to "°C", "opens" to 0L, "at" to 7L)::get)
        assertEquals(Thing("s", "Study", ThingKind.Sensor, number = 21.5, unit = "°C", at = 7), sensor)
        // As a database gives them: a whole number may be a small one.
        assertTrue(row("opens" to 1)!!.opens)
        assertEquals(20.0, row("number" to 20)!!.number!!, 0.0)
    }

    @Test
    fun `a row without what it is known by is left out`() {
        for (one in listOf("id", "title", "kind")) for (none in listOf(null, "", " \n\t ")) assertNull("$one is '$none'", row(one to none))
        for (one in listOf("place", "words", "state", "number", "unit", "value", "verb", "opens", "at")) assertNotNull(one, row(one to null))
    }

    @Test
    fun `a text is cut where the pact says, and is on one line`() {
        val long = "x".repeat(1_000_000)
        val thing = row("title" to long, "place" to long, "words" to long, "unit" to long, "value" to long)!!
        assertEquals(listOf(100, 60, 200, 12, 24), listOf(thing.title, thing.place!!, thing.words!!, thing.unit!!, thing.value!!).map { it.length })
        assertEquals("Kitchen light", row("title" to "  Kitchen \n\t light ")!!.title)
        // Never half of a sign that takes two places.
        val signs = row("value" to "x" + "\uD83D\uDCA1".repeat(20))!!.value!!
        assertEquals("x" + "\uD83D\uDCA1".repeat(11), signs)
        // The id of a thing that is cut would be that of something else.
        assertEquals("a".repeat(200), row("id" to "a".repeat(200))!!.id)
        assertNull(row("id" to "a".repeat(201)))
        assertEquals("not touched, as it goes back to the source", " a\tb ", row("id" to " a\tb ")!!.id)
    }

    @Test
    fun `what myGlass does not know is not shown, and nothing falls for it`() {
        val thing = row("kind" to "door_of_the_neighbours", "state" to "exploded", "verb" to "on")!!
        assertEquals(ThingKind.Other, thing.kind)
        assertNull(thing.how)
        assertNull(thing.verb)
        assertNull(row("verb" to "toggle")!!.verb)
        // Not the kind of value that was asked for, wherever it is.
        val strange = listOf<Any?>(byteArrayOf(1), listOf("a"), 1.5, Long.MIN_VALUE, Double.NaN, Double.POSITIVE_INFINITY, true, StringBuilder("text"), "", "off", null)
        for (key in light.keys + listOf("number", "unit", "value")) for (one in strange) row(key to one)
        for (one in listOf(Double.NaN, Double.POSITIVE_INFINITY, "21.5", null)) assertNull("$one", row("number" to one)!!.number)
        for (one in listOf(0L, 2L, "1", null, true)) assertFalse("$one", row("opens" to one)!!.opens)
    }

    @Test
    fun `no more rows are read than the pact says, and none twice`() {
        var read = 0
        val rows = generateSequence(0) { it + 1 }.map { i -> read = maxOf(read, i + 1); (light + ("id" to "light.$i"))::get }
        assertEquals(MOST_THINGS, thingsOf(rows).size)
        assertEquals(MOST_THINGS, read)
        val twice = listOf(light, light + ("title" to "Again"), light + ("id" to "b"), light + ("id" to null)).map { it::get }
        assertEquals(listOf("light.kitchen" to "Kitchen light", "b" to "Kitchen light"), thingsOf(twice.asSequence()).map { it.id to it.title })
    }

    /** The table of the pact, as it is written there: what may have a button, for which verbs, and after how many touches. */
    private fun table(): Map<String, Pair<Set<String>, Int>> {
        val lines = File("../docs/SOURCES.md").readLines()
        val from = lines.indexOf("| Kind | Verbs | Touches |")
        return lines.drop(from + 2).takeWhile { it.startsWith("|") }.flatMap { line ->
            val (kinds, verbs, touches) = line.trim('|').split("|").map { it.trim() }
            fun codes(cell: String) = Regex("`([a-z_]+)`").findAll(cell).map { it.groupValues[1] }.toList()
            codes(kinds).map { it to (codes(verbs).toSet() to listOf("one", "two").indexOf(touches) + 1) }
        }.toMap()
    }

    @Test
    fun `only the kinds and the verbs of the table have a button, whatever the source says`() {
        val table = table()
        assertEquals(10, table.size)
        for (kind in ThingKind.entries) for (verb in Verb.entries) {
            val touches = table[kind.code]?.takeIf { verb.code in it.first }?.second ?: 0
            val thing = row("kind" to kind.code, "verb" to verb.code)!!
            assertEquals("${kind.code} ${verb.code}", touches, thing.touches)
            assertEquals("${kind.code} ${verb.code}", if (touches == 0) null else verb, thing.verb)
        }
        // What lets somebody in, by name: these are not to be found by reading a table.
        for (kind in listOf("door", "gate", "garage", "lock", "alarm", "sensor", "other", "GATE", "light_or_gate")) {
            for (verb in Verb.entries) assertEquals("$kind ${verb.code}", 0, row("kind" to kind, "verb" to verb.code)!!.touches)
        }
    }

    @Test
    fun `every word of the pact is known here, and none that is not there`() {
        val text = File("../docs/SOURCES.md").readText()
        fun codes(from: String): Set<String> {
            val at = text.indexOf(from)
            assertTrue(from, at >= 0)
            return Regex("`([a-z_]+)`").findAll(text.substring(at + from.length).substringBefore(". ")).map { it.groupValues[1] }.toSet()
        }
        assertEquals(codes("Kinds of `home`:"), ThingKind.entries.map { it.code }.toSet())
        assertEquals(codes("\nStates:"), How.entries.map { it.code }.toSet())
        assertEquals(codes("\nVerbs:"), Verb.entries.map { it.code }.toSet())
        // The results are the first cells of a table.
        val from = text.indexOf("| `result` | |")
        val results = text.substring(from).lines().drop(2).takeWhile { it.startsWith("|") }.flatMap { line -> Regex("`([a-z_]+)`").findAll(line.split("|")[1]).map { it.groupValues[1] } }
        assertEquals(results.toSet() + "ok", Outcome.entries.mapNotNull { it.code }.toSet())
        assertEquals("| `it.plancia.ha` |", text.lines().first { it.startsWith("| `it.") }.take(19))
    }

    @Test
    fun `how a thing is after an action is read as a row is, and only what the source knows`() {
        val off = row("number" to 3.0, "value" to "old")!!
        val on = off.now(mapOf("result" to "done", "state" to "on", "verb" to "off", "at" to 2_000L)::get)
        assertEquals(off.copy(how = How.On, number = null, value = null, verb = Verb.Off, at = 2_000), on)
        // A verb that is not for what it is has no button here either.
        assertNull(off.now(mapOf("verb" to "open", "at" to 2_000L)::get).verb)
        // Without the time the source knows nothing of it.
        assertEquals(off, off.now(mapOf("result" to "no_network", "state" to "on")::get))
    }

    @Test
    fun `every result has its meaning, and what is not one is not done`() {
        for (one in Outcome.entries) if (one.code != null) assertEquals(one, Outcome.of(one.code))
        assertEquals(Outcome.Silent, Outcome.of(null))
        for (one in listOf("", "DONE", "Done", "done ", "ok!", 1L, true, byteArrayOf(1))) assertEquals("$one", Outcome.Unknown, Outcome.of(one))
    }

    @Test
    fun `a hello says what there is to expect`() {
        val ready = mapOf("version" to 1, "state" to "ready", "what" to "home", "count" to 38, "stamp" to 7L)
        fun said(vararg other: Pair<String, Any?>) = greeting((ready + other)::get)
        val whole = said()!!
        assertEquals(listOf(Said.Ready, 38, 7L), listOf(whole.said, whole.count, whole.stamp))
        assertEquals(Said.Off, said("state" to "off")!!.said)
        for (state in listOf("not_set_up", "asleep", "", null, 3)) assertEquals("$state", Said.NotSetUp, said("state" to state)!!.said)
        assertEquals("which of the two has to be updated", listOf(Said.Older, Said.Newer), listOf(said("version" to PACT - 1)!!.said, said("version" to PACT + 1)!!.said))
        assertEquals("an old source is not asked for more", Said.Older, said("version" to 0, "state" to "off")!!.said)
        assertEquals(Said.Newer, said("what" to "garden")!!.said)
        for (version in listOf(null, "1", "one")) assertNull("$version", said("version" to version))
        assertNull(greeting { null })
        // Numbers that are none.
        for (count in listOf(null, "38", -3)) assertEquals("$count", 0, said("count" to count)!!.count)
        assertEquals(Int.MAX_VALUE, said("count" to Long.MAX_VALUE)!!.count)
        assertNull(said("stamp" to "seven")!!.stamp)
    }

    @Test
    fun `nothing stays of a source that gives nothing`() {
        assertEquals(setOf(Said.Nothing, Said.Ready, Said.Silent), Said.entries.filter { it.gives }.toSet())
    }
}
