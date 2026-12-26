package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.Lapse
import io.github.sirionero.myglass.search.Numbers
import io.github.sirionero.myglass.search.Position
import io.github.sirionero.myglass.search.Span
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Verb
import io.github.sirionero.myglass.search.Whereabouts
import io.github.sirionero.myglass.search.arrow
import io.github.sirionero.myglass.search.lapseOf
import io.github.sirionero.myglass.search.line
import io.github.sirionero.myglass.search.theOnly
import io.github.sirionero.myglass.search.whereabouts
import io.github.sirionero.myglass.search.wordsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.util.Locale

/** The row of somebody of the house: where they are, since when, the arrow, and the contact that is them. */
class HouseWhereTest {
    private val names = R.string::class.java.fields.filter { it.type == Int::class.java }.associate { it.getInt(null) to it.name }
    private fun texts(folder: String) = Regex("""<string name="(\w+)">(.*?)</string>""").findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }
    private val english = texts("values")
    private val italian = texts("values-it")
    private fun Map<String, String>.of(id: Int) = getValue(names.getValue(id))

    private val manyNames = R.plurals::class.java.fields.filter { it.type == Int::class.java }.associate { it.getInt(null) to it.name }
    private fun plurals(folder: String) = Regex("""<plurals name="(\w+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL).findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { many -> many.groupValues[1] to Regex("""<item quantity="(\w+)">(.*?)</item>""").findAll(many.groupValues[2]).associate { it.groupValues[1] to it.groupValues[2] } }
    private val englishMany = plurals("values")
    private val italianMany = plurals("values-it")
    private fun Map<String, Map<String, String>>.of(id: Int, count: Int) = getValue(manyNames.getValue(id)).let { it[if (count == 1) "one" else "other"] ?: it.getValue("other") }

    private val numbers = Numbers(Locale.ITALY)
    private val text: (Int) -> String = { italian.of(it) }
    private val plural: (Int, Int) -> String = { id, count -> italianMany.of(id, count) }

    private fun light(id: String, how: How?, level: Int? = null, verb: Verb? = Verb.Off.takeIf { how == How.On } ?: Verb.On) =
        Thing(id, "Luce $id", ThingKind.Light, how = how, level = level, verb = verb, room = "Cucina", roomId = "k")

    private val now = 1_000_000_000_000L
    private fun person(how: How?, zone: String? = null, since: Long? = null, position: Position? = null) =
        Thing("p", "Giulia", ThingKind.Person, how = how, value = zone, since = since, position = position)

    @Test
    fun `how long, in minutes, hours and days`() {
        assertEquals(Lapse(Span.Minutes, 1), lapseOf(0))
        assertEquals(Lapse(Span.Minutes, 1), lapseOf(90_000))
        assertEquals(Lapse(Span.Minutes, 59), lapseOf(3_599_999))
        assertEquals(Lapse(Span.Hours, 1), lapseOf(3_600_000))
        assertEquals(Lapse(Span.Hours, 23), lapseOf(86_399_999))
        assertEquals(Lapse(Span.Days, 1), lapseOf(86_400_000))
        assertEquals(Lapse(Span.Days, 40), lapseOf(40 * 86_400_000L))
    }

    @Test
    fun `where somebody is, only from a source that says it`() {
        val away = person(How.Away, "Palestra", since = now - 20 * 60_000, position = Position(45.07, 7.69, now - 3 * 3_600_000))
        assertEquals(Whereabouts.Untold, away.whereabouts(told = false, now))
        assertNull("and without that no arrow, whatever a row has", away.arrow(told = false))
        assertEquals(Whereabouts.At(false, "Palestra", Lapse(Span.Minutes, 20), Lapse(Span.Hours, 3)), away.whereabouts(told = true, now))
        assertEquals(Position(45.07, 7.69, now - 3 * 3_600_000), away.arrow(told = true))
        val home = person(How.Home, since = now - 2 * 3_600_000, position = Position(45.0, 7.0, now - 60_000))
        assertEquals("what was heard a minute ago is not old", Whereabouts.At(true, null, Lapse(Span.Hours, 2), null), home.whereabouts(true, now))
        assertEquals(Whereabouts.At(false, null, null, null), person(How.Away).whereabouts(true, now))
        assertEquals(Whereabouts.Unknown, person(How.Unavailable).whereabouts(true, now))
        assertEquals(Whereabouts.Unknown, person(null).whereabouts(true, now))
        assertNull(person(How.Home).arrow(told = true))
        assertNull("a light has no place", light("a", How.On).copy(position = Position(1.0, 2.0)).arrow(told = true))
    }

    @Test
    fun `the line of somebody says where, since when, and how old that is`() {
        fun line(one: Thing, told: Boolean = true) = one.whereabouts(told, now).line("Plancia", numbers, text, plural).run { listOf(home, place, rest) }
        assertEquals(listOf(true, "In casa", "da 2 ore"), line(person(How.Home, since = now - 2 * 3_600_000)))
        assertEquals(listOf(false, "Fuori casa", "da 20 min"), line(person(How.Away, since = now - 20 * 60_000)))
        assertEquals(listOf(false, "Palestra", "da 1 giorno · aggiornata 3 ore fa"),
            line(person(How.Away, "Palestra", since = now - 30 * 3_600_000, position = Position(1.0, 2.0, now - 3 * 3_600_000))))
        assertEquals(listOf(true, "In casa", null), line(person(How.Home)))
        assertEquals(listOf(null, "Plancia non dice dove si trova", null), line(person(How.Home, since = now), told = false))
        assertEquals(listOf(null, "Posizione non nota", null), line(person(How.Unavailable)))
        val english = person(How.Away, "Gym", since = now - 3_600_000, position = Position(1.0, 2.0, now - 2 * 86_400_000)).whereabouts(true, now)
            .line("Plancia", Numbers(Locale.UK), { this.english.of(it) }, { id, count -> englishMany.of(id, count) })
        assertEquals(listOf(false, "Gym", "for 1 hour · updated 2 days ago"), listOf(english.home, english.place, english.rest))
        assertEquals("Plancia doesn’t say where they are", Whereabouts.Untold.line("Plancia", Numbers(Locale.UK), { this.english.of(it) }, { id, count -> englishMany.of(id, count) }).place)
    }

    @Test
    fun `the contact of somebody is the only one that has all the words of their name`() {
        val book = listOf("Giulia Rossi", "Giulia Bianchi", "Marco Neri", "Anna Maria Verdi", "Ottavio")
        fun of(name: String) = theOnly(name, book) { wordsOf(it) }
        assertNull("two have it", of("Giulia"))
        assertEquals("Giulia Rossi", of("Giulia Rossi"))
        assertEquals("Giulia Rossi", of("giulia ROSSI"))
        assertEquals("Marco Neri", of("Marco"))
        assertEquals("Anna Maria Verdi", of("Anna Verdi"))
        assertEquals("Ottavio", of("Ottàvio"))
        assertNull("a word is a whole word, not the start of one", of("Marc"))
        assertNull(of("Luca"))
        assertNull(of("  "))
    }
}
