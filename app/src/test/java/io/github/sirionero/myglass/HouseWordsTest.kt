package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.Housed
import io.github.sirionero.myglass.search.Numbers
import io.github.sirionero.myglass.search.Outcome
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Verb
import io.github.sirionero.myglass.search.doing
import io.github.sirionero.myglass.search.line
import io.github.sirionero.myglass.search.says
import io.github.sirionero.myglass.search.title
import io.github.sirionero.myglass.search.why
import io.github.sirionero.myglass.search.word
import org.junit.Assert.assertEquals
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
            // These an action does not end with, or leaves nothing to say it of.
            Outcome.Ok to "Non riuscito", Outcome.NotSetUp to "Non riuscito", Outcome.Off to "Non riuscito",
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
}
