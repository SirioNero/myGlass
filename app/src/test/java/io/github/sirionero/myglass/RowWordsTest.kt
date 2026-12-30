package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Asks
import io.github.sirionero.myglass.search.Filed
import io.github.sirionero.myglass.search.Folder
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.Person
import io.github.sirionero.myglass.search.PhonePage
import io.github.sirionero.myglass.search.Store
import io.github.sirionero.myglass.search.Tags
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.WebSearch
import io.github.sirionero.myglass.search.numbersHeld
import io.github.sirionero.myglass.search.offerLines
import io.github.sirionero.myglass.search.quoted
import io.github.sirionero.myglass.search.saysWhatItDoes
import io.github.sirionero.myglass.search.short
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rows whose words say what a touch on them does: with the largest letters too, those are never cut. */
class RowWordsTest {
    private val download = Folder("external_primary", "Download/")

    @Test
    fun `what myGlass says it does is never cut, and the names of people, files and pages are`() {
        val store = Store("org.fdroid.fdroid", "F-Droid", Asks.Yes, pages = true)
        val doing = listOf(
            Found.Web("monte bianco"),
            Found.Web("monte bianco", WebSearch("org.mozilla.firefox", "Firefox", asks = true)),
            Found.FromWeb("monte bianco"),
            Found.InStore("monte bianco", store),
            Found.Call("333 1234567"),
            Found.Sum("12×12", "144", "144"),
            Found.Space,
            Found.NoCalendar(null),
        )
        for (one in doing) assertTrue("$one", one.saysWhatItDoes)
        val song = Tags().song("monte.mp3", download, "Monte bianco", "Zufoli", null)
        val named = listOf(
            Found.Document(Filed(1, "Monte bianco.pdf", download, "application/pdf", 0)),
            Found.Tune(Filed(2, "monte.mp3", download, "audio/mpeg", 0, 2, song), song),
            Found.Page(PhonePage.Wifi),
            Found.Human(Person(3, "key", "Bianca Monti", null, null, listOf("333 1234567"), null)),
            Found.OfHouse(Thing("light.monte", "Luce monte", ThingKind.Light, how = How.On)),
            Found.Somebody(Thing("person.bianca", "Bianca", ThingKind.Person, how = How.Home), null),
        )
        for (one in named) assertFalse("$one", one.saysWhatItDoes)
    }

    @Test
    fun `what a row says back of what was written is cut between two words, with the «…» on the last one`() {
        // As the voice brings them: whole sentences, longer than the room between the quotes. Cut where the room ended, «set me a
        // timer for 10 m…» read as metres.
        assertEquals("set me a timer for 10…", "set me a timer for 10 minutes".short())
        assertEquals("lavare bene il tappeto…", "lavare bene il tappeto del salotto".short())
        // One word longer than the room, or after a short one, is cut where the room ends: by its spaces nothing would be left.
        assertEquals("supercalifragilistiches…", "supercalifragilistichespiralidoso".short())
        assertEquals("canta supercalifragilis…", "canta supercalifragilistichespiralidoso".short())
        // What has room is as it was written.
        assertEquals("dentista domani alle 15", "dentista domani alle 15".short())
        for (said in listOf("set me a timer for 10 minutes", "accendi la luce della veranda", "lavare bene il tappeto del salotto").map { it.short() }) {
            assertTrue(said, said.length <= 24 && said.endsWith("…") && !said.dropLast(1).last().isWhitespace())
        }
    }

    @Test
    fun `nor is it cut after a little word, while enough is left`() {
        // «Accendi la luce della…», «Mettimi un timer di un…», «Attiva un timer di…», «Sveglia alle sette e…»: sentences left halfway,
        // and at 100% «Cerca “Accendi la / luce della…” sul web» went on to a second line.
        assertEquals("Accendi la luce…", "Accendi la luce della veranda".short())
        assertEquals("Mettimi un timer…", "Mettimi un timer di un quarto d'ora".short())
        assertEquals("Attiva un timer…", "Attiva un timer di cinque minuti".short())
        assertEquals("Sveglia alle sette…", "Sveglia alle sette e trenta".short())
        assertEquals("Turn on the light…", "Turn on the light of the porch".short())
        // A number stays: «alle 15» would lose its hour.
        assertEquals("set me a timer for 10…", "set me a timer for 10 minutes".short())
        assertEquals("sveglia alle 7 e 30…", "sveglia alle 7 e 30 domani mattina".short())
        // Where less than 12 signs would be left, it is cut as it was.
        assertEquals("Apri la tv del…", "Apri la tv del soggiorno grande".short())
    }

    @Test
    fun `a cut never leaves half of a sign, nor two stops`() {
        // An emoji is two of the signs of a string: cut between them, what was left of the last one was a broken sign.
        assertEquals("ciao${"😀".repeat(9)}…", "ciao${"😀".repeat(10)} mondo".short())
        // What ends with its own «…», or with a stop, has only the one of the cut.
        assertEquals("aspetta… aspetta…", "aspetta… aspetta… aspetta… sì".short())
        assertEquals("aspetta... aspetta…", "aspetta... aspetta... aspetta... sì".short())
        assertEquals("Accendi la luce rossa…", "Accendi la luce rossa, poi la tv".short())
    }

    @Test
    fun `between the quotes a number goes on to the next line with the word after it`() {
        // At 200% «Cerca “timer 10 / minuti” sul web» and «“timer 1 / ora e 30”».
        assertEquals("timer 10\u00A0minuti", "timer 10 minuti".quoted())
        assertEquals("timer 1\u00A0ora e 30", "timer 1 ora e 30".quoted())
        assertEquals("a timer for 5\u00A0minutes", "a timer for 5 minutes".quoted())
        // Cut first, where a word ends: what is held is what is said.
        assertEquals("sveglia alle 7\u00A0e 30…", "sveglia alle 7 e 30 domani mattina".quoted())
        assertEquals("set me a timer for 10…", "set me a timer for 10 minutes".quoted())
        assertEquals("dentista domani alle 15", "dentista domani alle 15".quoted())
        assertEquals("monte bianco", "monte bianco".quoted())
        // Never to another number: «“055 123 4567”», held, was wider than a row at 200%, and Android broke it inside a number.
        assertEquals("055 123 4567", "055 123 4567".quoted())
        assertEquals("chiama 055 123 4567\u00A0domani", "chiama 055 123 4567 domani".numbersHeld())
        // Only one of four digits at the most, as an hour, an amount or a year: «“3331234567 domani”», held, was wider than a row too.
        assertEquals("chiama 3331234567 domani", "chiama 3331234567 domani".quoted())
        assertEquals("15:00\u00A0domani", "15:00 domani".quoted())
        assertEquals("1500\u00A0euro", "1500 euro".quoted())
        // All its digits are counted, and the end of a word is no number: held from the last dash, «“555-123-4567 tomorrow”» was one
        // piece of 351 dp at 200%, and Android broke it inside the number or the word. Five digits are more than four; a minus is its own.
        assertEquals("555-123-4567 tomorrow", "555-123-4567 tomorrow".quoted())
        assertEquals("COVID-19 sintomi", "COVID-19 sintomi".quoted())
        assertEquals("12345 abitanti", "12345 abitanti".quoted())
        assertEquals("ore 7.30\u00A0sveglia", "ore 7.30 sveglia".quoted())
        assertEquals("€1.250\u00A0affitto", "€1.250 affitto".quoted())
        assertEquals("il 2-3\u00A0maggio", "il 2-3 maggio".quoted())
        assertEquals("meteo -5\u00A0gradi", "meteo -5 gradi".quoted())
        // After a letter and an apostrophe one digit only: «dell'11» is one piece for Android, as «COVID-19» is, and held «“dell'11
        // settembre”» was 242 dp at 200%, wider than a row of a phone 360 dp wide.
        assertEquals("dell'11 settembre", "dell'11 settembre".quoted())
        assertEquals("nell’800 musicisti", "nell’800 musicisti".quoted())
        assertEquals("festa dell'8\u00A0marzo", "festa dell'8 marzo".quoted())
        assertEquals("l’8\u00A0dicembre", "l’8 dicembre".quoted())
        assertEquals("anni '80\u00A0musica", "anni '80 musica".quoted())
        // Only to a word of ten letters at the most, and where number, space and word are 13 signs at the most: held, «17
        // aggiornamento”» was 247 dp at 200% and «“2026 compleanno”» 264, wider than a row of a phone 360 dp wide, and Android broke
        // them inside the word.
        assertEquals("android 17 aggiornamento", "android 17 aggiornamento".quoted())
        assertEquals("Windows 11 aggiornamento", "Windows 11 aggiornamento".quoted())
        assertEquals("treno 18:40 prenotazione", "treno 18:40 prenotazione".quoted())
        assertEquals("15:00 appuntamento", "15:00 appuntamento".quoted())
        assertEquals("2026 compleanno", "2026 compleanno".quoted())
        assertEquals("1/1/26 capodanno", "1/1/26 capodanno".quoted())
        assertEquals("300 chilometri", "300 chilometri".quoted())
        assertEquals("corsa 10\u00A0chilometri", "corsa 10 chilometri".quoted())
        assertEquals("2026\u00A0dentista", "2026 dentista".quoted())
    }

    @Test
    fun `between the quotes a number goes on to the next line with the sign of its unit`() {
        // Apart, at 200% «Cerca “affitto 750 / € al mese” sul web» began a line with «€» on a phone 411 dp wide. A long number too.
        assertEquals("affitto 750\u00A0€ al mese", "affitto 750 € al mese".quoted())
        assertEquals("sconto 20\u00A0% scarpe", "sconto 20 % scarpe".quoted())
        assertEquals("forno 180\u00A0°C", "forno 180 °C".quoted())
        assertEquals("mutuo 150.000\u00A0€ tasso", "mutuo 150.000 € tasso".quoted())
        // A sign of money before it goes with it, and then it is not held to the word after it: held to that word, at 200% «Cerca “cena
        // € / 50 stasera” sul web» ended a line with «€».
        assertEquals("cena €\u00A050 stasera", "cena € 50 stasera".quoted())
        assertEquals("biglietto €\u00A035 treno", "biglietto € 35 treno".quoted())
        assertEquals("affitto €\u00A0750 al mese", "affitto € 750 al mese".quoted())
    }

    private fun texts(folder: String) = Regex("""<string name="(\w+)">(.*?)</string>""").findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2].replace("\\'", "'") }

    @Test
    fun `under an offer what Android does is on a line, and what myGlass does on the next`() {
        val english = texts("values")
        val italian = texts("values-it")
        // Left to break where the row ends, the last word of the first one was alone under the others.
        assertEquals("Android dice “inviare”:\nmyGlass li legge e basta", offerLines(italian.getValue("find_allow_sms")))
        assertEquals("Android says “send”:\nmyGlass just reads them", offerLines(english.getValue("find_allow_sms")))
        assertEquals("Lo permetti nella pagina di Android:\nmyGlass le legge e basta", offerLines(italian.getValue("find_allow_notices")))
        assertEquals("Allow it on Android’s page:\nmyGlass only reads them", offerLines(english.getValue("find_allow_notices")))
        assertEquals("Android non lo permette ancora:\ntocca per vedere cosa puoi fare", offerLines(italian.getValue("find_stuck")))
        assertEquals("Android does not allow it yet:\ntap to see what you can do", offerLines(english.getValue("find_stuck")))
        // All that goes under an offer: what has no colon is left as it is, and in two lines the words are the same ones.
        val under = listOf(
            "find_allow_sms", "find_allow_window", "find_allow_page", "find_allow_notices", "find_allow_app", "find_stuck",
            "find_jot_offer_where", "find_also_players_where",
        )
        for (said in under.flatMap { listOf(english.getValue(it), italian.getValue(it)) }) {
            val lines = offerLines(said)
            assertTrue(lines, lines.lines().size <= 2)
            assertEquals(said, lines.replace("\n", " "))
            if (": " !in said) assertEquals(said, lines)
        }
    }

    @Test
    fun `under a service of myCar «in» stays with the name after it`() {
        val english = texts("values")
        val italian = texts("values-it")
        // At 200% «Tutti i risultati in» was a line, and «SoundCloud» the next; at 100% «… si fa in myCar, in» left «Musica» alone.
        assertEquals("All the results in\\u00A0%1\$s", english.getValue("find_car_all"))
        assertEquals("Tutti i risultati in\\u00A0%1\$s", italian.getValue("find_car_all"))
        assertEquals("%1\$s asks you to sign in: do it in\\u00A0%2\$s, under\\u00A0Music", english.getValue("find_car_sign_in"))
        assertEquals("%1\$s chiede l’accesso: si fa in\\u00A0%2\$s, in\\u00A0Musica", italian.getValue("find_car_sign_in"))
        // While it is asked the row says who is, myCar, and its name is not alone on the last line.
        for (said in listOf(english.getValue("find_car_asking"), italian.getValue("find_car_asking"))) assertTrue(said, "\\u00A0%2\$s" in said)
        // Where its door found no answer, myCar says so, and «in» stays with the name of the service.
        for (said in listOf(english.getValue("find_car_no_answer"), italian.getValue("find_car_no_answer"))) {
            assertTrue(said, said.startsWith("%1\$s ") && said.endsWith(" in\\u00A0%2\$s"))
        }
    }
}
