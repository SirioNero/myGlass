package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.HomeList
import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.LONGEST_NOTE
import io.github.sirionero.myglass.search.MOST_LISTS
import io.github.sirionero.myglass.search.MOST_THINGS
import io.github.sirionero.myglass.search.Noted
import io.github.sirionero.myglass.search.Notes
import io.github.sirionero.myglass.search.Outcome
import io.github.sirionero.myglass.search.PACT
import io.github.sirionero.myglass.search.Position
import io.github.sirionero.myglass.search.Said
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Verb
import io.github.sirionero.myglass.search.greeting
import io.github.sirionero.myglass.search.listsOf
import io.github.sirionero.myglass.search.notedOf
import io.github.sirionero.myglass.search.now
import io.github.sirionero.myglass.search.reached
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
        for (one in listOf("place", "words", "state", "number", "unit", "value", "verb", "opens", "at", "room", "room_id", "room_opens", "level", "detail", "since", "lat", "lon", "updated")) {
            assertNotNull(one, row(one to null))
        }
    }

    @Test
    fun `a text is cut where the pact says, and is on one line`() {
        val long = "x".repeat(1_000_000)
        val thing = row("title" to long, "place" to long, "words" to long, "unit" to long, "value" to long)!!
        assertEquals(listOf(100, 60, 200, 12, 24), listOf(thing.title, thing.place!!, thing.words!!, thing.unit!!, thing.value!!).map { it.length })
        val more = row("room" to long, "room_id" to "kitchen", "kind" to "media", "detail" to long)!!
        assertEquals(listOf(60, 100), listOf(more.room!!, more.detail!!).map { it.length })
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
        for (key in light.keys + listOf("number", "unit", "value", "room", "room_id", "room_opens", "level", "detail", "since", "lat", "lon", "updated")) {
            for (one in strange) row(key to one)
        }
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
        // The results are the first cells of the tables of the actions and of the notes.
        val tables = Regex(Regex.escape("| `result` | |")).findAll(text).map { it.range.first }.toList()
        assertEquals(3, tables.size)
        val results = tables.flatMap { from ->
            text.substring(from).lines().drop(2).takeWhile { it.startsWith("|") }.flatMap { line -> Regex("`([a-z_]+)`").findAll(line.split("|")[1]).map { it.groupValues[1] } }
        }
        assertEquals(results.toSet() + "ok", Outcome.entries.mapNotNull { it.code }.toSet())
        assertEquals("| `it.plancia.ha` |", text.lines().first { it.startsWith("| `it.") }.take(19))
    }

    /** A person, as a source gives one with the switch for where they are turned on. */
    private val anna = mapOf(
        "id" to "person.anna", "title" to "Anna", "kind" to "person", "state" to "away", "value" to "Palestra", "since" to 5_000L,
        "lat" to 45.464203, "lon" to 9.189982, "updated" to 8_000L, "opens" to 0L, "at" to 9_000L,
    )

    private fun person(vararg cells: Pair<String, Any?>) = thingOf((anna + cells)::get)!!

    @Test
    fun `a thing is in its room, by the id and the name of the room, or in none`() {
        val thing = row("room" to "  Cucina \n", "room_id" to "kitchen", "room_opens" to 1L)!!
        assertEquals(listOf("Cucina", "kitchen", true), listOf(thing.room, thing.roomId, thing.roomOpens))
        assertEquals(60, row("room" to "x".repeat(1_000), "room_id" to "kitchen")!!.room!!.length)
        // The two go together, and an id is never cut.
        for (half in listOf("room" to "Cucina", "room_id" to "kitchen")) assertEquals(listOf(null, null, false), row(half, "room_opens" to 1L)!!.let { listOf(it.room, it.roomId, it.roomOpens) })
        for (id in listOf(" ", "", "k".repeat(201), 7L)) assertNull("$id", row("room" to "Cucina", "room_id" to id)!!.room)
        assertEquals("k".repeat(200), row("room" to "Cucina", "room_id" to "k".repeat(200))!!.roomId)
        // A person is in no room.
        assertNull(person("room" to "Cucina", "room_id" to "kitchen").room)
        // The row says where it is, or else its room.
        assertEquals("Kitchen", row("room" to "Cucina", "room_id" to "kitchen")!!.where)
        assertEquals("Cucina", row("place" to null, "room" to "Cucina", "room_id" to "kitchen")!!.where)
    }

    @Test
    fun `only a light and a player have a bar, from none to all, and only a player says what it has on`() {
        val text = File("../docs/SOURCES.md").readText()
        val rule = text.substringAfter("**Which rows get a bar.**").substringBefore(" with a `level`")
        assertEquals(Regex("`([a-z_]+)`").findAll(rule).map { it.groupValues[1] }.toSet(), ThingKind.entries.filter { it.levels }.map { it.code }.toSet())
        for (kind in ThingKind.entries) {
            val thing = row("kind" to kind.code, "level" to 40L, "detail" to "Song · Singer")!!
            assertEquals(kind.code, if (kind.levels) 40 else null, thing.level)
            assertEquals(kind.code, if (kind == ThingKind.Media) "Song · Singer" else null, thing.detail)
        }
        // A level is a whole number from 0 to 100: nothing else is one.
        for (one in listOf(0L, 100L, 7, 7.toShort())) assertNotNull("$one", row("level" to one)!!.level)
        for (one in listOf(-1L, 101L, 50.5, Double.NaN, "50", true, Long.MAX_VALUE, null)) assertNull("$one", row("level" to one)!!.level)
        assertEquals(100, thingOf((light + ("kind" to "media") + ("detail" to "x".repeat(1_000)))::get)!!.detail!!.length)
        // The bar has no button of its own.
        assertNull(row("verb" to "level", "level" to 40L)!!.verb)
        // After an action, as a row.
        val dims = row("level" to 0L)!!
        val on = dims.now(mapOf("result" to "done", "state" to "on", "verb" to "off", "level" to 60L, "at" to 2_000L)::get)
        assertEquals(listOf(How.On, Verb.Off, 60), listOf(on.how, on.verb, on.level))
    }

    @Test
    fun `a light is where the lights of its room were brought, as far as that is known`() {
        val answer = mapOf("result" to "done", "at" to 2_000L)::get
        val dims = row("level" to 0L)!!
        val plain = row()!!
        assertEquals(listOf(How.On, Verb.Off, 0, 2_000L), dims.reached(Verb.On, null, answer).let { listOf(it.how, it.verb, it.level, it.at) })
        assertEquals(listOf(How.On, Verb.Off, 30), dims.reached(Verb.Level, 30, answer).let { listOf(it.how, it.verb, it.level) })
        assertEquals(listOf(How.On, Verb.Off, null), plain.reached(Verb.Level, 30, answer).let { listOf(it.how, it.verb, it.level) })
        val on = dims.reached(Verb.Level, 30, answer)
        assertEquals(listOf(How.Off, Verb.On, 0), on.reached(Verb.Off, null, answer).let { listOf(it.how, it.verb, it.level) })
        assertEquals(listOf(How.Off, Verb.On, 0), on.reached(Verb.Level, 0, answer).let { listOf(it.how, it.verb, it.level) })
        assertEquals("one that came on is as bright as it was", 30, on.reached(Verb.On, null, answer).level)
        // One without a button keeps having none; and without the time nothing is known.
        assertNull(row("verb" to null)!!.reached(Verb.On, null, answer).verb)
        assertEquals(dims, dims.reached(Verb.On, null, mapOf("result" to "done")::get))
    }

    @Test
    fun `where a person is is read only of a person, both numbers or neither, in degrees`() {
        val one = person()
        assertEquals(listOf(How.Away, "Palestra", 5_000L), listOf(one.how, one.value, one.since))
        assertEquals(Position(45.464203, 9.189982, 8_000L), one.position)
        assertEquals(listOf(null, null, null), listOf(one.verb, one.level, one.room))
        for (half in listOf("lat", "lon")) for (none in listOf(null, Double.NaN, Double.POSITIVE_INFINITY, "45.46", true)) {
            assertNull("$half $none", person(half to none).position)
        }
        assertNull(person("lat" to 90.5).position)
        assertNull(person("lon" to -180.5).position)
        assertEquals(Position(-90.0, 180.0, 8_000L), person("lat" to -90, "lon" to 180L).position)
        assertNull("when it was heard, only if it says", person("updated" to null).position!!.at)
        for (none in listOf(0L, -5L, Double.NaN, "5000", null)) assertNull("$none", person("since" to none).since)
        // Nothing of it for what is not a person.
        val lamp = row("lat" to 45.46, "lon" to 9.19, "since" to 5_000L, "updated" to 8_000L)!!
        assertEquals(listOf(null, null), listOf(lamp.position, lamp.since))
        // Nor a verb, a level or a room for a person, whatever the source says.
        assertEquals(listOf(null, null, null), person("verb" to "on", "level" to 40L, "room" to "Cucina", "room_id" to "k").let { listOf(it.verb, it.level, it.room) })
        assertEquals(0, person("verb" to "on").touches)
        assertEquals(How.Home, person("state" to "home").how)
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
        // Whether it says where the people are: only by a 1.
        assertEquals(listOf(true, false, false, false), listOf(1, 0, "1", null).map { said("where" to it)!!.where })
    }

    @Test
    fun `nothing stays of a source that gives nothing`() {
        assertEquals(setOf(Said.Nothing, Said.Ready, Said.Silent), Said.entries.filter { it.gives }.toSet())
    }

    @Test
    fun `a hello says whether the source writes notes, and one that says nothing of them writes none`() {
        fun notes(value: Any?) = greeting(mapOf("version" to 1L, "state" to "ready", "what" to "home", "count" to 3L, "notes" to value)::get)!!.notes
        assertEquals(Notes.On, notes("on"))
        assertEquals(Notes.Off, notes("off"))
        for (one in listOf(null, "", "ON", "yes", " on", 1L, true, arrayOf("on"))) assertEquals("$one", Notes.None, notes(one))
        assertEquals(Said.Off, greeting(mapOf("version" to 1L, "state" to "off", "notes" to "on")::get)!!.said)
    }

    private val lists = mapOf(
        "result" to "ok", "ids" to arrayOf("todo.shopping", "todo.chores"), "titles" to arrayOf("Shopping", "Chores"), "keeps" to intArrayOf(0, 2), "longest" to 200,
    )

    private fun lists(vararg cells: Pair<String, Any?>) = listsOf((lists + cells)::get)

    @Test
    fun `the lists are as the source gives them, in its order, with how long a line may be`() {
        val read = lists()
        assertEquals(Outcome.Ok, read.outcome)
        assertEquals(listOf(HomeList("todo.shopping", "Shopping"), HomeList("todo.chores", "Chores")), read.lists)
        assertEquals(200, read.longest)
        // What else a list keeps is of no use to a note, which has nothing else: whatever is there, it is not read.
        for (keeps in listOf(null, intArrayOf(), "1", arrayOf(1, 2, 3))) assertEquals("$keeps", read.lists, lists("keeps" to keeps).lists)
        assertEquals("not touched, as they go back to the source", HomeList(" a\tb ", " Spesa  di casa "), lists("ids" to arrayOf(" a\tb "), "titles" to arrayOf(" Spesa  di casa ")).lists.single())
        assertEquals("no line longer than myGlass sends", LONGEST_NOTE, lists("longest" to Int.MAX_VALUE).longest)
        assertEquals(1, lists("longest" to 1).longest)
    }

    @Test
    fun `lists that are not as the pact has them are a failure that says nothing`() {
        val wrong = listOf(
            "ids" to null, "titles" to null, "longest" to null, "ids" to arrayOf("a"), "titles" to arrayOf("a", "b", "c"), "ids" to "todo.shopping",
            "titles" to listOf("Shopping", "Chores"), "ids" to intArrayOf(1, 2), "longest" to 0, "longest" to -5, "longest" to 200L, "longest" to 2.5,
            "longest" to "200", "longest" to intArrayOf(200),
        )
        for (cells in wrong) {
            val read = lists(cells)
            assertEquals("$cells", Outcome.Unknown, read.outcome)
            assertEquals("$cells", emptyList<HomeList>(), read.lists)
        }
        assertEquals(Outcome.NotAllowed, lists("result" to "not_allowed").outcome)
        assertEquals(emptyList<HomeList>(), lists("result" to "not_allowed").lists)
        assertEquals(Outcome.Silent, lists("result" to null).outcome)
        for (one in listOf("OK", 1)) assertEquals("$one", Outcome.Unknown, lists("result" to one).outcome)
        assertEquals(emptyList<HomeList>(), lists("result" to "done").lists)
    }

    @Test
    fun `a list that can't go back as it came is left out, and so is the second with the same id, and those after the hundredth`() {
        val read = lists(
            "ids" to arrayOf<Any?>("a", "", " ", "x".repeat(201), "b", "a", null, 5, "c", "y".repeat(200), "d"),
            "titles" to arrayOf("A", "B", "C", "D", "", "A again", "E", "F", "t".repeat(101), "Long", "t".repeat(100)),
        )
        assertEquals(listOf(HomeList("a", "A"), HomeList("y".repeat(200), "Long"), HomeList("d", "t".repeat(100))), read.lists)
        // Two with the same name are two lists, which the page tells apart.
        assertEquals(2, lists("titles" to arrayOf("Shopping", "Shopping")).lists.size)
        val many = lists("ids" to Array(MOST_LISTS + 50) { "todo.$it" }, "titles" to Array(MOST_LISTS + 50) { "List $it" })
        assertEquals((0 until MOST_LISTS).map { "todo.$it" }, many.lists.map { it.id })
    }

    @Test
    fun `only a line that the source has seen in the list can be taken back`() {
        assertEquals(Noted(Outcome.Done, "u1"), notedOf(mapOf("result" to "done", "undo" to "u1")::get))
        assertEquals(Noted(Outcome.Done), notedOf(mapOf("result" to "done")::get))
        for (undo in listOf("", " ", "u".repeat(201), 5, arrayOf("u1"), null)) assertEquals("$undo", Noted(Outcome.Done), notedOf(mapOf("result" to "done", "undo" to undo)::get))
        assertEquals("u".repeat(200), notedOf(mapOf("result" to "done", "undo" to "u".repeat(200))::get).undo)
        for (result in listOf("sent", "busy", "changed", "late", null, "DONE")) assertNull("$result", notedOf(mapOf("result" to result, "undo" to "u1")::get).undo)
        assertEquals(Outcome.Late, notedOf(mapOf("result" to "late")::get).outcome)
        assertEquals(Outcome.Silent, notedOf(emptyMap<String, Any?>()::get).outcome)
    }
}
