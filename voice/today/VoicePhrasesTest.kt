package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.Named
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Things
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.find
import io.github.sirionero.myglass.search.people
import io.github.sirionero.myglass.search.shown
import io.github.sirionero.myglass.search.writtenIn
import org.junit.Test
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/**
 * Not a test of myGlass: what the search of the 0.9.0 makes of the phrases that would be said to it, as they would be written
 * by a recognizer, and of what is left of them without the words of who speaks. It writes, and checks nothing.
 */
class VoicePhrasesTest {
    @Test
    fun phrases() {
        val zone = ZoneId.of("Europe/Rome")
        val now = ZonedDateTime.of(2026, 12, 28, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val house = listOf(
            Thing("light.luce_cucina", "Luce cucina", ThingKind.Light, room = "Cucina", roomId = "cucina", how = How.Off),
            Thing("light.plafoniera", "Plafoniera", ThingKind.Light, room = "Cucina", roomId = "cucina", how = How.Off),
            Thing("person.caterina", "Caterina", ThingKind.Person, how = How.Home),
        )
        val things = Things(house)
        val names = listOf(
            Named("the app Orologio", "Orologio", listOf("Clock")),
            Named("its action Nuova sveglia", "Nuova sveglia", listOf("New alarm")),
            Named("its action Avvia timer", "Avvia timer", listOf("Start timer")),
            Named("the contact Caterina Bianchi", "Caterina Bianchi"),
        )
        val phrases = listOf(
            "attiva un timer di dieci minuti", "dov'è Caterina", "accendi la luce in cucina", "dentista martedì alle quindici",
            "metti la sveglia alle sette", "Attiva un timer di dieci minuti.", "Dov'è Caterina?", "Accendi la luce in cucina.",
            "Dentista martedì alle 15.", "Metti la sveglia alle 7.",
            "Caterina", "luce in cucina", "la luce in cucina", "timer", "sveglia",
        )
        val lines = phrases.map { phrase ->
            val wanted = Wanted(phrase)
            val written = writtenIn(phrase, now, zone, Locale.ITALY)
            val plan = written?.let { "«${it.title}» ${it.first} ${it.begin ?: "all day"} by ${it.by}, card ${if (it.shown) "shown" else "not shown"}" }
            "«$phrase»: house ${things.find(wanted, 5).map { it.title }}, people ${house.people(wanted).map { it.title }}, " +
                "names ${names.find(wanted)}, written ${plan ?: "nothing"}"
        }
        File(System.getenv("VOICE_OUT") ?: "voice-phrases.txt").writeText(lines.joinToString("\n") + "\n")
    }
}
