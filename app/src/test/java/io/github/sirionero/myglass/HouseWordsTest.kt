package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.BETWEEN
import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.Housed
import io.github.sirionero.myglass.search.Numbers
import io.github.sirionero.myglass.search.Outcome
import io.github.sirionero.myglass.search.RoomSays
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Verb
import io.github.sirionero.myglass.search.doing
import io.github.sirionero.myglass.search.line
import io.github.sirionero.myglass.search.oneLine
import io.github.sirionero.myglass.search.says
import io.github.sirionero.myglass.search.states
import io.github.sirionero.myglass.search.title
import io.github.sirionero.myglass.search.why
import io.github.sirionero.myglass.search.word
import io.github.sirionero.myglass.search.words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/** What the row of a thing says, in both languages. */
class HouseWordsTest {
    private val names = R.string::class.java.fields.filter { it.type == Int::class.java }.associate { it.getInt(null) to it.name }
    private fun texts(folder: String) = Regex("""<string name="(\w+)">(.*?)</string>""").findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }
    private val english = texts("values")
    private val italian = texts("values-it")
    private fun Map<String, String>.of(id: Int) = getValue(names.getValue(id))

    /** The texts for so many of something, by how many: in both languages one is "one", and any other number "other". */
    private val manyNames = R.plurals::class.java.fields.filter { it.type == Int::class.java }.associate { it.getInt(null) to it.name }
    private fun plurals(folder: String) = Regex("""<plurals name="(\w+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL).findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { many -> many.groupValues[1] to Regex("""<item quantity="(\w+)">(.*?)</item>""").findAll(many.groupValues[2]).associate { it.groupValues[1] to it.groupValues[2] } }
    private fun Map<String, Map<String, String>>.of(id: Int, count: Int) = getValue(manyNames.getValue(id)).let { it[if (count == 1) "one" else "other"] ?: it.getValue("other") }

    private fun thing(kind: ThingKind, how: How? = null, place: String? = null, number: Double? = null, unit: String? = null, value: String? = null) =
        Thing("one", "One", kind, place, how = how, number = number, unit = unit, value = value)

    private fun Housed.said(thing: Thing, texts: Map<String, String> = italian, locale: Locale = Locale.ITALY) = line(thing, "Plancia", Numbers(locale)) { texts.of(it) }.toString()
    private fun said(thing: Thing) = Housed().said(thing)

    @Test
    fun `there is a text for every kind with every state, and in Italian it agrees with the thing`() {
        for (texts in listOf(english, italian)) for (kind in ThingKind.entries) {
            assertTrue("$kind", texts.of(kind.title).isNotBlank())
            for (how in How.entries) assertTrue("$kind $how", texts.of(kind.says(how)).isNotBlank())
        }
        val she = ThingKind.entries.filter { italian.of(it.title).endsWith("a") && it != ThingKind.Climate || it == ThingKind.Light }
        assertEquals(setOf(ThingKind.Light, ThingKind.Blind, ThingKind.Door, ThingKind.Lock, ThingKind.Scene, ThingKind.Person), she.toSet() - ThingKind.Other)
        for (kind in ThingKind.entries - ThingKind.Other) for (how in listOf(How.On, How.Off, How.Open, How.Closed, How.Locked, How.Unlocked, How.Jammed, How.Idle)) {
            // "In esecuzione" is of nobody, and so is what a sensor and a script are.
            val word = italian.of(kind.says(how)).removeSuffix(" a chiave")
            if (kind != ThingKind.Sensor && kind != ThingKind.Script && kind != ThingKind.Button) assertEquals("$kind $how: $word", kind in she, word.endsWith("a"))
        }
        // The two sides of a state are never the same word.
        for (texts in listOf(english, italian)) for (kind in ThingKind.entries) for ((one, other) in listOf(
            How.On to How.Off, How.Open to How.Closed, How.Opening to How.Closing, How.Locked to How.Unlocked, How.Locking to How.Unlocking, How.Playing to How.Paused,
            How.Home to How.Away, How.Cleaning to How.Docked, How.Arming to How.Disarming, How.Armed to How.Disarmed, How.Pending to How.Triggered,
        )) assertNotEquals("$kind $one", texts.of(kind.says(one)), texts.of(kind.says(other)))
    }

    @Test
    fun `a row says where a thing is and how`() {
        assertEquals("Cucina · Spenta", said(thing(ThingKind.Light, How.Off, "Cucina")))
        assertEquals("Chiusa", said(thing(ThingKind.Blind, How.Closed)))
        assertEquals("Salotto · 21,5 °C", said(thing(ThingKind.Sensor, place = "Salotto", number = 21.5, unit = "°C")))
        assertEquals("45%", said(thing(ThingKind.Sensor, number = 45.0, unit = "%")))
        assertEquals("30°", said(thing(ThingKind.Sensor, number = 30.0, unit = "°")))
        assertEquals("12.345,7 kWh", said(thing(ThingKind.Sensor, number = 12345.678, unit = "kWh")))
        assertEquals("−3", said(thing(ThingKind.Sensor, number = -3.0)))
        assertEquals("0,3", said(thing(ThingKind.Sensor, number = 0.1 + 0.2)))
        assertEquals("Ingresso · Aperto · Non si comanda da qui", said(thing(ThingKind.Switch, How.Open, "Ingresso", value = "Non si comanda da qui")))
        assertEquals("a vacuum and a player can both be so", "In pausa", said(thing(ThingKind.Vacuum, How.Paused)))
        assertEquals("Inserito, fuori casa", said(thing(ThingKind.Alarm, How.ArmedAway)))
        assertEquals("the same for every kind", setOf("Ha un problema"), ThingKind.entries.map { said(thing(it, How.Error)) }.toSet())
        assertEquals("one that says nothing says what it is", "Scena", said(thing(ThingKind.Scene)))
        assertEquals("Salotto", said(thing(ThingKind.Scene, place = "Salotto")))
        assertEquals("Kitchen · 21.5 °C", Housed().said(thing(ThingKind.Sensor, place = "Kitchen", number = 21.5, unit = "°C"), english, Locale.UK))
        // A sign that means something to who puts the texts together is only a sign.
        assertEquals("100%s · %d", said(thing(ThingKind.Other, place = "100%s", value = "%d")))
    }

    @Test
    fun `a switch, which may as well be a plug, is on or off in words that have no gender`() {
        // "Presa acquario · Acceso": a plug is "she" and a switch is not, and nobody can tell which of the two it is.
        val plug = thing(ThingKind.Switch, How.On, "Soppalco")
        assertEquals("Soppalco · Con corrente", said(plug))
        assertEquals("Soppalco · Senza corrente", said(plug.copy(how = How.Off)))
        assertEquals("Loft · On", Housed().said(plug.copy(place = "Loft"), english, Locale.UK))
        assertEquals("Loft · Off", Housed().said(plug.copy(place = "Loft", how = How.Off), english, Locale.UK))
        // And so on its tile, and for who has the screen read, which say what the row says.
        assertEquals(listOf("Con corrente"), plug.states(Numbers(Locale.ITALY)) { italian.of(it) })
    }

    @Test
    fun `where there is no room for all of it, what gives way is where the thing is`() {
        fun Housed.parts(thing: Thing) = line(thing, "Plancia", Numbers(Locale.ITALY)) { italian.of(it) }.let { it.where to it.rest }
        val lamp = thing(ThingKind.Light, How.Off, "Camera degli ospiti")
        assertEquals("Camera degli ospiti" to "Spenta", Housed().parts(lamp))
        assertEquals("Camera degli ospiti" to "Accendo…", Housed(doing = mapOf("one" to Verb.On)).parts(lamp))
        assertEquals("Salotto" to "21,5 °C · Riscalda", Housed().parts(thing(ThingKind.Climate, place = "Salotto", number = 21.5, unit = "°C", value = "Riscalda")))
        assertEquals("how it ended is all there is", null to "Non disponibile", Housed(after = mapOf("one" to (Outcome.Unavailable to 0L))).parts(lamp))
        assertEquals("and so is where it is, if it says no more", null to "Salotto", Housed().parts(thing(ThingKind.Scene, place = "Salotto")))
        assertEquals(null to "Scena", Housed().parts(thing(ThingKind.Scene)))
    }

    @Test
    fun `it says what is being done, and then how that ended`() {
        val lamp = thing(ThingKind.Light, How.Off, "Cucina")
        assertEquals("Cucina · Accendo…", Housed(doing = mapOf("one" to Verb.On)).said(lamp))
        for (texts in listOf(english, italian)) for (verb in Verb.entries) {
            assertTrue("$verb", texts.of(verb.doing).endsWith("…"))
            assertTrue("$verb", texts.of(verb.word).length in 2..12)
        }
        fun after(outcome: Outcome, thing: Thing = lamp) = Housed(after = mapOf("one" to (outcome to 0L))).said(thing)
        val said = mapOf(
            Outcome.Sent to "Inviato, nessuna conferma", Outcome.Unavailable to "Non disponibile", Outcome.NotAllowed to "Non da qui", Outcome.Changed to "È cambiata: riprova",
            Outcome.Busy to "Un momento", Outcome.NoNetwork to "Nessuna rete per la casa", Outcome.NoAnswer to "Casa non risponde",
            Outcome.Refused to "Plancia deve ricollegarsi a Home Assistant", Outcome.Silent to "Plancia non risponde", Outcome.Unknown to "Non riuscito",
            // These an action does not end with, or leaves nothing to say it of; nor with the one of a note taken back too late.
            Outcome.Ok to "Non riuscito", Outcome.NotSetUp to "Non riuscito", Outcome.Off to "Non riuscito", Outcome.Late to "Non riuscito",
        )
        assertEquals(Outcome.entries.toSet() - Outcome.Done, said.keys)
        for ((outcome, text) in said) assertEquals("$outcome", text, after(outcome))
        // The lamp says itself that it is done; a scene can't.
        assertEquals("Cucina · Spenta", after(Outcome.Done))
        assertEquals("Fatto", after(Outcome.Done, thing(ThingKind.Scene, place = "Salotto")))
        // Never that word for anything else.
        for (texts in listOf(english, italian)) for (outcome in Outcome.entries - Outcome.Done) assertNotEquals(texts.of(Outcome.Done.word), texts.of(outcome.word))
    }

    @Test
    fun `why the states are old is said only when there is something to say`() {
        assertEquals(setOf(Outcome.NoNetwork, Outcome.NoAnswer, Outcome.Refused, Outcome.Silent), Outcome.entries.filter { it.why != null }.toSet())
    }

    @Test
    fun `every text of the house is in both languages, with the same places for a name`() {
        val house = english.keys.filter { it.startsWith("house_") || it.startsWith("search_house") || it == "find_also_house" || it == "find_allow_app" }
        assertTrue("${house.size}", house.size > 80)
        fun places(text: String) = Regex("""%\d?\$?\w""").findAll(text).map { it.value }.sorted().toList()
        for (name in house) assertEquals(name, places(english.getValue(name)), places(italian.getValue(name)))
    }

    @Test
    fun `a person says where they are, a player what it has on, and a row without a place its room`() {
        assertEquals("Fuori casa · Palestra", said(thing(ThingKind.Person, How.Away, value = "Palestra")))
        assertEquals("In casa", said(thing(ThingKind.Person, How.Home)))
        val player = Thing("one", "Cassa", ThingKind.Media, room = "Cucina", roomId = "kitchen", how = How.Playing, detail = "Maree di vetro · Banda Nebbiolina")
        assertEquals("Cucina · In riproduzione · Maree di vetro · Banda Nebbiolina", said(player))
        assertEquals("Ingresso · In riproduzione · Maree di vetro · Banda Nebbiolina", said(player.copy(place = "Ingresso")))
    }

    @Test
    fun `a room says its lights, how warm it is and its music, or how many things it has`() {
        val italianMany = plurals("values-it")
        val englishMany = plurals("values")
        assertEquals(italianMany.keys, englishMany.keys)
        fun RoomSays.said(short: Boolean = false, texts: Map<String, String> = italian, many: Map<String, Map<String, String>> = italianMany, locale: Locale = Locale.ITALY) =
            words(Numbers(locale), { texts.of(it) }, { id, count -> many.of(id, count) }, short).joinToString(" · ")
        fun says(on: Int, lights: Int, warm: Double? = null, music: How? = null, count: Int = 4, reached: Boolean = true) = RoomSays(on, lights, warm, "°C", music, count, reached)
        assertEquals("2 luci accese · 21,5 °C · Musica in pausa", says(2, 4, 21.5, How.Paused).said())
        assertEquals("2 lights on · 21.5 °C · Music paused", says(2, 4, 21.5, How.Paused).said(texts = english, many = englishMany, locale = Locale.UK))
        assertEquals("1 luce accesa", says(1, 1).said())
        assertEquals("1 light on", says(1, 3).said(texts = english, many = englishMany, locale = Locale.UK))
        assertEquals("Luci spente · Musica in riproduzione", says(0, 3, music = How.Playing).said())
        assertEquals("Luce spenta", says(0, 1).said())
        assertEquals("21,5 °C", says(0, 0, 21.5).said())
        assertEquals("", says(0, 0).said())
        assertEquals("2 luci accese · 4 cose", says(2, 4, 21.5, How.Paused).said(short = true))
        assertEquals("1 cosa", says(0, 0, count = 1).said(short = true))
        assertEquals("2 things", says(0, 0, count = 2).said(short = true, texts = english, many = englishMany, locale = Locale.UK))
        assertEquals("Niente di raggiungibile ora", says(2, 4, 21.5, reached = false).said())
        assertEquals("Nothing reachable right now", says(2, 4, reached = false).said(short = true, texts = english, many = englishMany, locale = Locale.UK))
        // So many: the same places in both languages.
        for ((name, items) in englishMany) for ((quantity, text) in items) {
            assertEquals("$name $quantity", Regex("""%\d\$\w""").findAll(text).count(), Regex("""%\d\$\w""").findAll(italianMany.getValue(name).getValue(quantity)).count())
        }
    }

    @Test
    fun `what is said in parts is on one line only if all of it is there, and then one part to a line, with no dot at the end of one`() {
        assertTrue(oneLine(listOf(120, 80), 200))
        assertFalse("a pixel more", oneLine(listOf(120, 81), 200))
        assertTrue(oneLine(listOf(200), 200))
        assertFalse(oneLine(listOf(201), 200))
        // Where a room says more than its line has room for, each part of it is on a line: none begins or ends with what is between two.
        for ((texts, many, locale) in listOf(Triple(italian, plurals("values-it"), Locale.ITALY), Triple(english, plurals("values"), Locale.UK))) {
            for (on in 0..3) for (lights in on..3) for (warm in listOf(null, 21.5)) for (music in listOf(null, How.Playing, How.Paused)) for (reached in listOf(true, false)) {
                val parts = RoomSays(on, lights, warm, "°C", music, 4, reached).words(Numbers(locale), { texts.of(it) }, { id, count -> many.of(id, count) })
                for (part in parts) {
                    assertTrue("$locale: $parts", part.isNotBlank() && part == part.trim())
                    assertFalse("$locale: $parts", part.startsWith(BETWEEN.trim()) || part.endsWith(BETWEEN.trim()) || BETWEEN in part)
                }
            }
        }
    }
}
