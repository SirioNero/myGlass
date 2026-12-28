package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.HouseRoom
import io.github.sirionero.myglass.search.LightsBar
import io.github.sirionero.myglass.search.Look
import io.github.sirionero.myglass.search.MusicBar
import io.github.sirionero.myglass.search.Numbers
import io.github.sirionero.myglass.search.Tap
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Verb
import io.github.sirionero.myglass.search.atEnd
import io.github.sirionero.myglass.search.filledSpan
import io.github.sirionero.myglass.search.filledTo
import io.github.sirionero.myglass.search.holds
import io.github.sirionero.myglass.search.look
import io.github.sirionero.myglass.search.says
import io.github.sirionero.myglass.search.tap
import io.github.sirionero.myglass.search.turnedUp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/** The plancia of a room: its bars and its tiles, what they say and what a touch does. */
class HouseBoardTest {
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

    private fun player(how: How?, level: Int? = 30, detail: String? = null) =
        Thing("m", "Cassa cucina", ThingKind.Media, how = how, level = level, detail = detail, verb = Verb.Pause, room = "Cucina", roomId = "k")

    // The bar of the lights.

    @Test
    fun `the bar of the lights counts those that are on, and its button turns them all off or all on`() {
        val some = LightsBar(listOf(light("a", How.On, 80), light("b", How.On, 40), light("c", How.Off, 0), light("d", How.Off, 0)))
        assertEquals(2, some.on)
        assertEquals(Verb.Off, some.verb)
        assertTrue(some.dims)
        assertEquals("as bright as those that are on", 60, some.level)
        assertEquals(0.6f, some.filled, 0.0001f)
        assertEquals(listOf("Luci", "2 di 4 accese", "60%"), some.says(numbers, text, plural).run { listOf(title, detail, percent) })
        assertEquals("1 di 4 accesa", LightsBar(listOf(light("a", How.On, 80)) + List(3) { light("x$it", How.Off, 0) }).says(numbers, text, plural).detail)

        val none = LightsBar(listOf(light("a", How.Off, 0), light("b", How.Off, 0)))
        assertEquals(Verb.On, none.verb)
        assertEquals(0, none.level)
        assertEquals(0f, none.filled)
        assertEquals(listOf("Luci", "Tutte spente", null), none.says(numbers, text, plural).run { listOf(title, detail, percent) })

        val all = LightsBar(listOf(light("a", How.On, 100), light("b", How.On, null)))
        assertEquals("one that does not dim counts as all the way", 100, all.level)
        assertEquals("Tutte accese", all.says(numbers, text, plural).detail)
        assertEquals("All on", all.says(numbers, { english.of(it) }, { id, count -> englishMany.of(id, count) }).detail)
        assertEquals("2 of 4 on", some.says(Numbers(Locale.UK), { english.of(it) }, { id, count -> englishMany.of(id, count) }).detail)
    }

    @Test
    fun `where no light dims the bar is only its button, full while one is on`() {
        val plain = LightsBar(listOf(light("a", How.On), light("b", How.Off)))
        assertFalse(plain.dims)
        assertNull(plain.level)
        assertEquals(1f, plain.filled)
        assertNull(plain.says(numbers, text, plural).percent)
        assertEquals(0f, LightsBar(listOf(light("a", How.Off))).filled)
    }

    @Test
    fun `one light alone says its name, and lights that cannot be reached say so`() {
        val one = LightsBar(listOf(light("a", How.On, 70)))
        assertEquals(listOf("Luce a", "Accesa", "70%"), one.says(numbers, text, plural).run { listOf(title, detail, percent) })
        val gone = LightsBar(listOf(light("a", How.Unavailable), light("b", How.Unavailable)))
        assertFalse(gone.reached)
        assertEquals(listOf("Non disponibili", null), gone.says(numbers, text, plural).run { listOf(detail, percent) })
        assertTrue(LightsBar(listOf(light("a", How.Unavailable), light("b", How.Off, 0))).reached)
    }

    @Test
    fun `a room's brightness is that of its bar`() {
        val room = HouseRoom("k", "Cucina", listOf(light("a", How.On, 80), light("b", How.Off, 0)))
        assertEquals(LightsBar(room.bar).level, room.brightness)
        assertEquals(80, room.brightness)
    }

    @Test
    fun `the fill covers the button while something is on, and goes to the end`() {
        assertEquals(0f, filledTo(359f, 56f, 0f))
        assertEquals(56f, filledTo(359f, 56f, 0.0001f), 0.05f)
        assertEquals(56f + 0.6f * 303f, filledTo(359f, 56f, 0.6f), 0.01f)
        assertEquals(359f, filledTo(359f, 56f, 1f))
        assertEquals(359f, filledTo(359f, 56f, 3f))
        assertEquals(0f, filledTo(0f, 56f, 0.5f))
    }

    @Test
    fun `from the right the bar is filled from the right, where its button is, turned up to the left, and has its number on the left`() {
        assertEquals(0f..200f, filledSpan(359f, 200f, rtl = false))
        assertEquals(159f..359f, filledSpan(359f, 200f, rtl = true))
        assertEquals(0f..359f, filledSpan(359f, 400f, rtl = true))
        assertEquals(359f..359f, filledSpan(359f, 0f, rtl = true))
        assertEquals(0f..0f, filledSpan(359f, 0f, rtl = false))
        assertEquals(30f, turnedUp(-30f, rtl = true))
        assertEquals(-30f, turnedUp(-30f, rtl = false))
        assertEquals(303f, atEnd(359f, 40f, 16f, rtl = false))
        assertEquals(16f, atEnd(359f, 40f, 16f, rtl = true))
        assertEquals(0f, atEnd(200f, 40f, 0f, rtl = true))
    }

    // The bar of the music.

    @Test
    fun `the bar of the music says what plays, or how the player is, and how loud`() {
        assertEquals(listOf("Musica", "In riproduzione · Cassa cucina", "30%"), MusicBar(player(How.Playing)).says(numbers, text).run { listOf(title, detail, percent) })
        assertEquals("In riproduzione · Maree di vetro · Banda Nebbiolina", MusicBar(player(How.Playing, detail = "Maree di vetro · Banda Nebbiolina")).says(numbers, text).detail)
        assertEquals("In pausa", MusicBar(player(How.Paused)).says(numbers, text).detail)
        // Where the room has others, which one it is: also when it does not play.
        assertEquals("In pausa · Cassa cucina", MusicBar(player(How.Paused)).says(numbers, text, others = true).detail)
        assertEquals("Non disponibile · Cassa cucina", MusicBar(player(How.Unavailable)).says(numbers, text, others = true).detail)
        assertEquals("In riproduzione · Cassa cucina", MusicBar(player(How.Playing)).says(numbers, text, others = true).detail)
        assertEquals("Cassa cucina", MusicBar(player(null)).says(numbers, text, others = true).detail)
        assertEquals(listOf("Non disponibile", null), MusicBar(player(How.Unavailable)).says(numbers, text).run { listOf(detail, percent) })
        assertTrue(MusicBar(player(How.Playing)).playing)
        assertFalse(MusicBar(player(How.Paused)).playing)
        assertEquals(0.3f, MusicBar(player(How.Paused)).filled, 0.0001f)
        assertEquals(0f, MusicBar(player(How.Paused, level = null)).filled)
    }

    // The tiles.

    @Test
    fun `the disc of a tile has one colour for each meaning`() {
        fun one(kind: ThingKind, how: How?) = Thing("x", "X", kind, how = how).look
        assertEquals(Look.Lit, one(ThingKind.Light, How.On))
        assertEquals(Look.Rest, one(ThingKind.Light, How.Off))
        assertEquals(Look.Working, one(ThingKind.Fan, How.On))
        assertEquals(Look.Working, one(ThingKind.Media, How.Playing))
        assertEquals(Look.Rest, one(ThingKind.Media, How.Paused))
        assertEquals(Look.Working, one(ThingKind.Vacuum, How.Cleaning))
        assertEquals(Look.Rest, one(ThingKind.Vacuum, How.Docked))
        assertEquals(Look.Working, one(ThingKind.Blind, How.Closing))
        assertEquals(Look.Rest, one(ThingKind.Blind, How.Closed))
        assertEquals(Look.Rest, one(ThingKind.Blind, How.Open))
        assertEquals(Look.Working, one(ThingKind.Alarm, How.ArmedAway))
        assertEquals(Look.Watch, one(ThingKind.Alarm, How.Triggered))
        assertEquals(Look.Watch, one(ThingKind.Door, How.Open))
        assertEquals(Look.Rest, one(ThingKind.Door, How.Closed))
        assertEquals(Look.Watch, one(ThingKind.Lock, How.Unlocked))
        assertEquals(Look.Rest, one(ThingKind.Lock, How.Locked))
        assertEquals(Look.Watch, one(ThingKind.Vacuum, How.Error))
        assertEquals(Look.Rest, one(ThingKind.Sensor, null))
        assertEquals(Look.Rest, one(ThingKind.Light, How.Unavailable))
    }

    @Test
    fun `a touch on a tile does what its kind allows, and never more`() {
        assertEquals(Tap.Runs(Verb.Off, twice = false), light("a", How.On).tap)
        assertEquals(Tap.Runs(Verb.Open, twice = false), Thing("b", "Tapparella", ThingKind.Blind, how = How.Closed, verb = Verb.Open).tap)
        assertEquals(Tap.Runs(Verb.On, twice = true), Thing("s", "Presa", ThingKind.Switch, how = How.Off, verb = Verb.On).tap)
        assertEquals(Tap.Runs(Verb.Run, twice = true), Thing("c", "Cena", ThingKind.Scene, verb = Verb.Run).tap)
        // What lets somebody into the house never runs a verb, whatever its source says: it opens, or nothing.
        assertEquals(Tap.Opens, Thing("g", "Cancello", ThingKind.Gate, how = How.Closed, verb = Verb.Open, opens = true).tap)
        assertEquals(Tap.None, Thing("g", "Cancello", ThingKind.Gate, how = How.Closed, verb = Verb.Open).tap)
        assertEquals(Tap.None, Thing("l", "Serratura", ThingKind.Lock, how = How.Locked, verb = Verb.Open).tap)
        assertEquals(Tap.Opens, Thing("t", "Termometro", ThingKind.Sensor, number = 21.5, opens = true).tap)
        // A verb that is not of its kind is not its.
        assertEquals(Tap.None, Thing("f", "Ventilatore", ThingKind.Fan, how = How.Off, verb = Verb.Open).tap)
        // Out of reach, not even what a touch looks like.
        assertEquals(Tap.None, light("a", How.Unavailable).copy(opens = true).tap)
        assertEquals("without a button, its source", Tap.Opens, light("a", How.On, verb = null).copy(opens = true).tap)
    }

    @Test
    fun `holding a tile gives a bar of its own only to a light that dims and a player`() {
        assertTrue(light("a", How.On, 40).holds)
        assertTrue(light("a", How.Off, 0).holds)
        assertFalse(light("a", How.On).holds)
        assertFalse(light("a", How.Unavailable, 40).holds)
        assertTrue(player(How.Paused).holds)
        assertFalse(Thing("f", "Ventilatore", ThingKind.Fan, how = How.On, level = 40).holds)
    }
}
