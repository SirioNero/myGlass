package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Every
import io.github.sirionero.myglass.events.Said
import io.github.sirionero.myglass.events.Words
import io.github.sirionero.myglass.events.planned
import io.github.sirionero.myglass.search.Clue
import io.github.sirionero.myglass.search.EVENT_ALL_DAY
import io.github.sirionero.myglass.search.EVENT_BEGIN
import io.github.sirionero.myglass.search.EVENT_END
import io.github.sirionero.myglass.search.EVENT_RULE
import io.github.sirionero.myglass.search.EVENT_TITLE
import io.github.sirionero.myglass.search.Filed
import io.github.sirionero.myglass.search.Folder
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Person
import io.github.sirionero.myglass.search.PlanWords
import io.github.sirionero.myglass.search.Repeat
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.Song
import io.github.sirionero.myglass.search.Tag
import io.github.sirionero.myglass.search.Written
import io.github.sirionero.myglass.search.aloud
import io.github.sirionero.myglass.search.extras
import io.github.sirionero.myglass.search.given
import io.github.sirionero.myglass.search.heading
import io.github.sirionero.myglass.search.namedIn
import io.github.sirionero.myglass.search.numbersKept
import io.github.sirionero.myglass.search.repeats
import io.github.sirionero.myglass.search.said
import io.github.sirionero.myglass.search.shown
import io.github.sirionero.myglass.search.wholeName
import io.github.sirionero.myglass.search.writtenIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * A new event written in the search (search/Plan.kt): whether it has its card, and what that says of when it is, with the texts of
 * both languages, as the design writes them (pezzo 9). Written on Sunday 27 December 2026, at 9:41 in the morning in Rome.
 */
class PlanTest {
    private fun texts(folder: String) = Regex("""<string name="(\w+)">(.*?)</string>""").findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    /** As events/Calendar.kt makes them from the strings, with the words of a new event beside them. */
    private fun words(folder: String, hours24: Boolean): PlanWords {
        val texts = texts(folder)
        fun of(name: String) = texts.getValue("events_$name")
        val words = Words(
            of("today"), of("tomorrow"), of("yesterday"), of("now"), of("until_hour"), of("all_day"), of("from_hour"), of("days"),
            of("until_day"), of("hours_spoken"),
            mapOf(Every.Day to of("every_day"), Every.Week to of("every_week"), Every.Month to of("every_month"), Every.Year to of("every_year"), Every.Other to of("repeats")),
            of("untitled"), Locale.forLanguageTag(of("language")), hours24,
        )
        return PlanWords(words, texts.getValue("find_plan_at"), texts.getValue("find_plan_every"), texts.getValue("find_plan_and"))
    }

    private val italian = words("values-it", hours24 = true)
    private val english = words("values", hours24 = false)
    private val rome = ZoneId.of("Europe/Rome")
    private val sunday = "2026-12-27T09:41"

    private fun written(typed: String, at: String = sunday): Written? =
        writtenIn(typed, LocalDateTime.parse(at).atZone(rome).toInstant().toEpochMilli(), rome, Locale.ITALY)

    /** The large letters of its card, the pieces one after the other as a line has them. */
    private fun PlanWords.card(typed: String, at: String = sunday): String {
        val one = written(typed, at)
        assertNotNull(typed, one)
        return said(one!!, LocalDate.parse(at.take(10)), rome).joinToString(" ")
    }

    private fun PlanWords.spoken(typed: String, at: String = sunday) = aloud(written(typed, at)!!, LocalDate.parse(at.take(10)), rome)

    @Test
    fun `an hour with its sign or a date with its month makes a card, and so does a day alone for what is always an event`() {
        for (typed in listOf(
            "dentista martedì alle 15", "riunione domani dalle 9 alle 10", "compleanno di Luca il 12 gennaio", "ferie dal 12 al 16 gennaio",
            "chiamare il commercialista alle 11", "palestra ogni martedì alle 18", "cena il 3 dicembre alle 20", "dentist on Tuesday at 3pm",
            "cena sabato 20:30", "12 gennaio ferie", "meeting tomorrow 9-10am",
            // A day alone, where the first word is always an event: an article before it does not count.
            "dentista giovedì", "cena domani", "dentista il 12", "la riunione domani", "dinner tomorrow", "l'esame lunedì",
            "Visita medica venerdì",
        )) assertTrue(typed, written(typed)?.shown == true)
    }

    @Test
    fun `the examples of the notes of the 0_9_0 have their card, and it says what they say`() {
        // docs/releases/v0.9.0.md promises these four in each language; on Sunday 27 December, Tuesday is the 29th.
        fun of(typed: String) = written(typed).also { assertTrue(typed, it?.shown == true) }!!
        for (typed in listOf("dentista martedì alle 15", "dentist on Tuesday at 3pm")) with(of(typed)) {
            assertEquals(typed, LocalDate.of(2026, 12, 29), first)
            assertEquals(typed, LocalTime.of(15, 0), begin)
        }
        for (typed in listOf("riunione domani dalle 9 alle 11", "meeting tomorrow 9-10am")) with(of(typed)) {
            assertEquals(typed, LocalDate.of(2026, 12, 28), first)
            assertEquals(typed, LocalTime.of(9, 0), begin)
            assertEquals(typed, LocalTime.of(if (typed.startsWith("riunione")) 11 else 10, 0), end)
        }
        for (typed in listOf("ferie dal 12 al 16 gennaio", "holidays 12-16 January")) with(of(typed)) {
            assertEquals(typed, LocalDate.of(2027, 1, 12) to LocalDate.of(2027, 1, 16), first to last)
            assertTrue(typed, allDay)
        }
        for (typed in listOf("palestra ogni martedì alle 18", "gym every Tuesday at 6pm")) with(of(typed)) {
            assertEquals(typed, "FREQ=WEEKLY;BYDAY=TU", every?.rule)
            assertEquals(typed, LocalTime.of(18, 0), begin)
        }
        assertEquals("Martedì 29, alle 15:00", italian.card("dentista martedì alle 15"))
        assertEquals("Tuesday 29, at 3:00 PM", english.card("dentist on Tuesday at 3pm"))
        // A day with no hour is enough for what is always an event; the weather stays a search.
        for (typed in listOf("cena domani", "dinner tomorrow")) assertTrue(typed, written(typed)?.shown == true)
        for (typed in listOf("meteo domani", "weather tomorrow")) assertFalse(typed, written(typed)?.shown == true)
    }

    @Test
    fun `what is looked for has none, as the column of the design says`() {
        for (typed in listOf(
            "venerdì 17", "Formula 1", "meteo domani", "farmacia aperta domenica", "ricetta pollo alle mandorle", "10:30",
            "orari treni domani", "treni per Milano domani", "cinema sabato", "festa domani", "Saturday in the Park",
            // How often alone says no day: «ogni mese» is not when.
            "riunione ogni mese", "bolletta il 5 di ogni mese",
        )) assertFalse(typed, written(typed)?.shown == true)
    }

    @Test
    fun `an alarm or a timer to be set is no event, and has no card, and what is to be done with one is`() {
        for (typed in listOf(
            "metti la sveglia alle sette", "Metti la sveglia alle 7.", "svegliami alle 7", "imposta un timer per le 8", "sveglia domani alle 6",
            "attiva un timer alle 15", "set an alarm for 7am", "alarm at 6:30", "wake me up at 7", "timer alle 15",
        )) assertFalse(typed, written(typed)?.shown == true)
        val day = LocalDate.of(2027, 1, 12)
        for (title in listOf("metti la sveglia", "Sveglia", "svegliami", "imposta un timer", "set an alarm", "wake me up", "start a timer"))
            assertFalse(title, Written(title, day, by = Clue.Hour, begin = LocalTime.of(7, 0)).shown)
        for (typed in listOf("comprare una sveglia domani alle 15", "riparare il timer del forno domani alle 10", "dentista alle 7"))
            assertTrue(typed, written(typed)?.shown == true)
        // Who is to be woken is an event: the card of a clock could not say that name. A little word after the alarm is no name.
        for (typed in listOf("sveglia Anna alle 7", "sveglia la nonna alle 7", "svegliami Luca alle 6", "timer forno alle 8"))
            assertTrue(typed, written(typed)?.shown == true)
        // Not where what sets it asks for an alarm: then nothing, as the clock could not say the name either.
        for (typed in listOf("set an alarm Anna at 7", "metti la sveglia ad Anna alle 7"))
            assertFalse(typed, written(typed)?.shown == true)
        for (typed in listOf("sveglia per la palestra alle 7", "metti la sveglia per le 7", "svegliami alle 7 per favore", "set an alarm for the gym at 7"))
            assertFalse(typed, written(typed)?.shown == true)
        // «presto» is nobody to wake: an alarm, with the card of the clock, and no new event.
        for (typed in listOf("sveglia presto domani alle 6", "svegliami presto domani alle 6", "set an alarm early tomorrow at 6"))
            assertFalse(typed, written(typed)?.shown == true)
        // Nor are «molto» and «prestissimo», nor what is said for kindness at the two ends, as a voice says it: with «Timer e sveglie»
        // off, or no clock, they are nothing, and no event called «Svegliami grazie».
        for (typed in listOf(
            "sveglia molto presto domani alle 6", "svegliami prestissimo domani alle 6", "svegliami alle 7 grazie", "metti la sveglia alle 7 grazie",
            "svegliami alle 7, thank you", "svegliami alle 7 grazie mille", "set an alarm at 7 thanks", "per favore metti la sveglia alle 7",
            "please set an alarm at 7",
        )) assertFalse(typed, written(typed)?.shown == true)
        for (typed in listOf("sveglia Anna alle 7 grazie", "per favore sveglia la nonna alle 7", "timer forno alle 8 grazie"))
            assertTrue(typed, written(typed)?.shown == true)
        // Nor who the alarm is for and whose, between what sets it and its word.
        for (typed in listOf(
            "set me an alarm for 7am", "set up an alarm at 7", "set me up an alarm at 7", "set my alarm at 7", "metti la mia sveglia alle 7",
            "set up alarms at 6",
        )) assertFalse(typed, written(typed)?.shown == true)
        assertEquals("Sveglia Anna", written("sveglia Anna alle 7")!!.heading())
        for (title in listOf("comprare una sveglia", "riparare il timer", "wake for grandpa", "set up the meeting"))
            assertTrue(title, Written(title, day, by = Clue.Hour, begin = LocalTime.of(15, 0)).shown)
        // A sentence that asks for an alarm is never an event, as it is asked, with what is said for kindness anywhere in it; and so
        // where the clock can't be told it, wherever its words are. What is to be done with one is.
        for (typed in listOf(
            "mi metti la sveglia alle 7?", "can you set an alarm at 7", "could you wake me up at 7", "metti per favore la sveglia alle 7",
            "ok svegliami alle 7", "grazie svegliami alle 7", "svegliami alle 7 ti prego", "would you set an alarm for 7am please",
            "mi imposti la sveglia alle 7", "puoi mettere la sveglia alle 7?", "mi puoi svegliare alle 7?", "perfavore svegliami alle 7",
            "metti subito la sveglia alle 7", "sveglia alle 7, me la metti?", "set the alarm clock at 7", "mi metti un timer alle 15?",
            // Nor where it is asked who wakes, or whom: «svegliarci», «mi svegli», «ci svegli», «can you wake», «mi fai la sveglia».
            "puoi svegliarci alle 7?", "potresti svegliarci alle 7?", "mi svegli alle 7?", "mi svegli tra 20 minuti?", "ci svegli alle 7?",
            "can you wake Anna at 7", "could you wake the kids at 7?", "puoi svegliare Anna alle 7?", "mi fai la sveglia alle 7?", "can you wake at 6",
        )) assertFalse(typed, written(typed)?.shown == true)
        for (typed in listOf(
            "ricordami di puntare la sveglia alle 22", "comprare una sveglia nuova alle 15", "can you come to the wake at 6", "svegliare Anna alle 7",
            "funeral wake at 6", "set up meeting about alarm system at 3", "svegliami Luca alle 6", "ti svegli alle 7?", "mi fai una torta alle 7?",
        )) assertTrue(typed, written(typed)?.shown == true)
    }

    @Test
    fun `an alarm asked as a voice asks it is no event, and what is to be done with one, or who is to be woken, is`() {
        for (typed in listOf(
            // With what a voice says before it and after it, and who it is said to.
            "Allora, svegliami alle 7.", "Ehi, svegliami alle 7.", "Senti, svegliami alle 7.", "Dai, svegliami alle 7.", "Va bene, svegliami alle 7.",
            "Mamma, svegliami alle 7.", "Svegliami alle 7, va bene?", "Svegliami alle 7 allora.", "Svegliami alle 7 che ho il treno.",
            "Svegliami alle 7 domani che ho il treno.", "Hey, wake me up at 7.", "So, wake me up at 7.", "Well, wake me up at 7.", "Mom, wake me up at 7.",
            "Ok allora svegliami alle 7.", "Perfetto, svegliami alle 7.", "Ehi Luca, svegliami alle 7.", "Senti Anna, svegliami alle 7.",
            "Ok Google, svegliami alle 7.", "Ok Google, wake me up at 7.", "Alexa, svegliami alle 7.",
            // Asked of who wakes, as it would be, with kind words in the middle, and with what it is for.
            "can you please wake Anna at 7?", "could you please wake the kids at 7?", "Mi metteresti la sveglia alle 7?", "Mi imposteresti una sveglia alle 7?",
            "Mi faresti la sveglia alle 7?", "Mi sveglieresti alle 7?", "Ci sveglieresti alle 6?", "Mi svegli per la riunione alle 7?",
            "Mi fai la sveglia per la palestra alle 7?", "Ci svegli per la cena alle 7?", "Mi svegli alle 7?", "Ci svegli alle 7?", "ci puoi svegliare alle 7?",
            // With another verb, new, or wanted.
            "Nuova sveglia alle 7.", "Crea una sveglia alle 7.", "Aggiungi una sveglia alle 7.", "Fissa la sveglia alle 7.", "Fammi la sveglia alle 7.",
            "Programmami la sveglia alle 7.", "New alarm at 7.", "Create an alarm for 7 a.m.", "Add an alarm at 7.", "Make an alarm for 7am.",
            "Vorrei una sveglia alle 7", "Mi serve una sveglia alle 7", "I need an alarm at 7", "I'd like an alarm at 7", "Can I get an alarm at 7?",
            "svegliarci alle 6", "Crea una nuova sveglia alle 7.", "Aggiungi una sveglia nuova alle 7.", "Make me an alarm for 7am.", "Add a new alarm at 7.",
            "Creami una sveglia alle 7.", "Crea una sveglia per la palestra alle 7.",
            // As it is asked, with «fai» and «faresti», of a new one.
            "Ci fai una sveglia nuova alle 6?", "Mi faresti una sveglia nuova alle 6?", "Ci faresti una sveglia nuova alle 6?",
            // Without a verb, after what a voice says before it, with a sign between.
            "Sì, sveglia alle 7", "No, sveglia alle 7", "Ok, sveglia alle 7", "Allora, la sveglia alle 7", "Hey, alarm at 7",
        )) assertFalse(typed, written(typed)?.shown == true)
        for (typed in listOf(
            "ti svegli alle 7?", "mi fai una torta alle 7?", "svegliami Luca alle 6", "sveglia Anna alle 7", "Comprare una sveglia nuova alle 15",
            "Riparare la sveglia domani alle 15", "Ricordami di puntare la sveglia alle 22", "Buy an alarm clock tomorrow at 3pm", "Luca, sveglia Anna alle 7",
            "Dentista, svegliami presto alle 7", "Ricordami di svegliarmi alle 7.", "Devo svegliarmi alle 7.", "I need to wake up at 7.",
            // The verbs that make other things too, of something else than an alarm.
            "Aggiungi le pile alla sveglia domani alle 15", "Crea la playlist della sveglia domani alle 10", "Fissa la sveglia rotta domani alle 15",
            "Add batteries to the alarm clock tomorrow at 3pm", "Make sure the alarm is on tomorrow at 7", "Create alarm schedule for the office tomorrow at 10",
            // What a voice says before an alarm, as a word of the sentence, with no sign after it.
            "Si sveglia alle 7", "Ecco la sveglia alle 7", "Senti la sveglia alle 7?",
        )) assertTrue(typed, written(typed)?.shown == true)
        // Nor does it begin where nothing asked for one, and nothing was written.
        for (typed in listOf("Mi metti in contatto con Anna", "Sai che ore sono?", "Ok Google", "Ehi", "Senti, dimmi tutto"))
            assertFalse(typed, written(typed)?.shown == true)
    }

    @Test
    fun `the clue decides, and of a day alone the first word of the title`() {
        val day = LocalDate.of(2027, 1, 12)
        assertTrue(Written("meteo", day, by = Clue.Hour, begin = LocalTime.of(9, 0)).shown)
        assertTrue(Written("meteo", day, by = Clue.Date).shown)
        for (by in listOf(Clue.Weekday, Clue.FromToday, Clue.DayNumber)) {
            assertFalse("$by", Written("meteo", day, by = by).shown)
            assertTrue("$by", Written("Dentista Rossi", day, by = by).shown)
            assertTrue("$by", Written("il Dentista", day, by = by).shown)
            assertFalse("$by", Written("il", day, by = by).shown)
        }
        assertFalse(Written("dentista", day, by = Clue.Often).shown)
    }

    @Test
    fun `the title has its capital`() {
        assertEquals("Dentista", Written("dentista", LocalDate.of(2027, 1, 12), by = Clue.Date).heading())
        assertEquals("Ferie in Val d'Aosta", Written("Ferie in Val d'Aosta", LocalDate.of(2027, 1, 12), by = Clue.Date).heading())
        assertEquals("Èvora", Written("èvora", LocalDate.of(2027, 1, 12), by = Clue.Date).heading())
        // A first word with a capital of its own keeps it as it is.
        assertEquals("iPhone da riparare", written("iPhone da riparare domani alle 15")!!.heading())
        assertEquals("eBay: vendere la bici", Written("eBay: vendere la bici", LocalDate.of(2027, 1, 12), by = Clue.Date).heading())
        assertEquals("IKEA con Luca", Written("IKEA con Luca", LocalDate.of(2027, 1, 12), by = Clue.Date).heading())
        // What is said for kindness at the two ends is not of it (WrittenTest).
        assertEquals("Sveglia Anna", written("sveglia Anna alle 7 grazie")!!.heading())
        assertEquals("Dentista", written("dentista martedì alle 15 per favore")!!.heading())
        assertEquals("Dinner with Sam", written("please dinner with Sam at 8")!!.heading())
        // With the sign that ends their sentence: the title has its capital, and no sign before it.
        assertEquals("Cena", written("per favore... cena alle 20")!!.heading())
        assertEquals("Riunione", written("Per favore. Riunione alle 15")!!.heading())
    }

    @Test
    fun `when it is, as the table of the design writes it`() {
        assertEquals("Martedì 29, alle 15:00", italian.card("dentista martedì alle 15"))
        assertEquals("Tuesday 29, at 3:00 PM", english.card("dentista martedì alle 15"))
        assertEquals("Domani, lunedì 28, 09:00 – 10:00", italian.card("riunione domani dalle 9 alle 10"))
        assertEquals("Tomorrow, Monday 28, 9:00 – 10:00 AM", english.card("riunione domani dalle 9 alle 10"))
        assertEquals("Martedì 12 gennaio, tutto il giorno", italian.card("compleanno di Luca il 12 gennaio"))
        assertEquals("Tuesday 12 January, all day", english.card("compleanno di Luca il 12 gennaio"))
        assertEquals("Martedì 12 – sabato 16 gennaio", italian.card("ferie dal 12 al 16 gennaio"))
        assertEquals("Tuesday 12 – Saturday 16 January", english.card("ferie dal 12 al 16 gennaio"))
        assertEquals("Oggi, domenica 27, alle 11:00", italian.card("chiamare il commercialista alle 11"))
        assertEquals("Domani, lunedì 28, alle 11:00", italian.card("chiamare il commercialista alle 11", at = "2026-12-27T12:00"))
        assertEquals("Ogni martedì, alle 18:00", italian.card("palestra ogni martedì alle 18"))
        assertEquals("Every Tuesday, at 6:00 PM", english.card("palestra ogni martedì alle 18"))
        assertEquals("Venerdì 3 dicembre 2027, alle 20:00", italian.card("cena il 3 dicembre alle 20"))
    }

    @Test
    fun `a piece of when that is wider than a line breaks between words, and a number stays with what comes after it`() {
        val pieces = { typed: String, words: PlanWords -> words.said(written(typed, sunday)!!, LocalDate.parse(sunday.take(10)), rome).map { it.numbersKept() } }
        val held = '\u00A0'
        assertEquals(listOf("Martedì 12$held–", "sabato 16${held}gennaio"), pieces("ferie dal 12 al 16 gennaio", italian))
        assertEquals(listOf("Domani,", "lunedì 28,", "09:00$held– 10:00"), pieces("riunione domani dalle 9 alle 10", italian))
        assertEquals(listOf("Tuesday 29,", "at 3:00${held}PM"), pieces("dentista martedì alle 15", english).map { it.replace('\u202F', held) })
        assertEquals(listOf("Venerdì 3${held}dicembre 2027,", "alle 20:00"), pieces("cena il 3 dicembre alle 20", italian))
        // A day with no number, and all day, break as they are.
        assertEquals(listOf("Ogni martedì,", "tutto il giorno"), italian.said(Written("x", LocalDate.of(2026, 12, 29), every = Repeat(ChronoUnit.WEEKS), by = Clue.Date), LocalDate.parse(sunday.take(10)), rome).map { it.numbersKept() })
    }

    @Test
    fun `what repeats is told apart, as some calendar apps open it once`() {
        assertTrue(written("palestra ogni martedì alle 18")!!.repeats)
        assertTrue(Written("riunione", LocalDate.of(2027, 1, 12), begin = LocalTime.of(9, 0), every = Repeat(ChronoUnit.MONTHS), by = Clue.Date).repeats)
        assertFalse(written("dentista martedì alle 15")!!.repeats)
        assertFalse(written("ferie dal 12 al 16 gennaio")!!.repeats)
    }

    @Test
    fun `the page of the search makes the promise of the card, with its words`() {
        // «Si apre in Calendario, già riempito» on the card is «Come …: si apre in Calendario, già riempito, solo se tocchi la riga» there;
        // a space that does not break the line is a space.
        fun spaced(text: String) = text.replace("\\u00A0", " ").replace('\u00A0', ' ')
        for (folder in listOf("values", "values-it")) {
            val texts = texts(folder)
            for ((card, page) in listOf("find_plan_opens" to "search_new_events_detail", "find_plan_opens_any" to "search_new_events_detail_any")) {
                val promise = spaced(texts.getValue(card)).replaceFirstChar { it.lowercase() }
                assertTrue("$folder: ${texts.getValue(page)}", ": $promise, " in spaced(texts.getValue(page)))
            }
        }
    }

    @Test
    fun `next friday, written on three days`() {
        assertEquals("Domani, venerdì 1, alle 15:00", italian.card("dentista venerdì prossimo alle 15", at = "2026-12-31T10:00"))
        assertEquals("Venerdì 1, alle 15:00", italian.card("dentista venerdì prossimo alle 15", at = "2026-12-30T10:00"))
        assertEquals("Venerdì 8 gennaio, alle 15:00", italian.card("dentista venerdì prossimo alle 15", at = "2027-01-01T10:00"))
    }

    @Test
    fun `more days, which may begin tomorrow and end in another month`() {
        assertEquals("Domani, lunedì 28 – mercoledì 6 gennaio", italian.card("ferie dal 28 dicembre al 6 gennaio"))
        assertEquals("Lunedì 4 – mercoledì 6 gennaio", italian.card("ferie dal 4 al 6 gennaio"))
        assertEquals("Domenica 31 gennaio – martedì 2 febbraio", italian.card("ferie dal 31 gennaio al 2 febbraio"))
        // Further than six months, with the year, once.
        assertEquals("Martedì 3 – giovedì 5 agosto 2027", italian.card("ferie dal 3 al 5 agosto", at = "2027-01-14T10:30"))
    }

    @Test
    fun `how often it repeats, where it is not every week or every day, comes last`() {
        val day = LocalDate.of(2027, 1, 12)
        val today = LocalDate.of(2026, 12, 27)
        fun card(every: Repeat, begin: LocalTime? = null) = italian.said(Written("x", day, begin = begin, every = every, by = Clue.Date), today, rome).joinToString(" ")
        assertEquals("Martedì 12 gennaio, tutto il giorno, ogni mese", card(Repeat(ChronoUnit.MONTHS)))
        assertEquals("Martedì 12 gennaio, alle 09:00, ogni anno", card(Repeat(ChronoUnit.YEARS), LocalTime.of(9, 0)))
        assertEquals("Martedì 12 gennaio, alle 09:00, si ripete", card(Repeat(ChronoUnit.WEEKS, times = 2), LocalTime.of(9, 0)))
        assertEquals("Ogni giorno, alle 07:00", card(Repeat(ChronoUnit.DAYS), LocalTime.of(7, 0)))
        assertEquals("Ogni lunedì e giovedì, alle 07:00", card(Repeat(ChronoUnit.WEEKS, days = setOf(DayOfWeek.THURSDAY, DayOfWeek.MONDAY)), LocalTime.of(7, 0)))
        assertEquals("Ogni lunedì, mercoledì e venerdì, tutto il giorno", card(Repeat(ChronoUnit.WEEKS, days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))))
        assertEquals("Ogni martedì, tutto il giorno", card(Repeat(ChronoUnit.WEEKS)))
        assertEquals("Every Monday and Thursday, at 7:00 AM", english.said(Written("x", day, begin = LocalTime.of(7, 0), every = Repeat(ChronoUnit.WEEKS, days = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)), by = Clue.Hour), today, rome).joinToString(" "))
    }

    @Test
    fun `the pieces break only between them, and each keeps what goes after it`() {
        val today = LocalDate.of(2026, 12, 27)
        assertEquals(listOf("Domani,", "lunedì 28,", "09:00 – 10:00"), italian.said(written("riunione domani dalle 9 alle 10")!!, today, rome))
        assertEquals(listOf("Martedì 12 –", "sabato 16 gennaio"), italian.said(written("ferie dal 12 al 16 gennaio")!!, today, rome))
        assertEquals(listOf("Ogni martedì,", "alle 18:00"), italian.said(written("palestra ogni martedì alle 18")!!, today, rome))
        // Into the night, with the hours of both days; and a day later than that with its day.
        assertEquals("Oggi, domenica 27, 20:30 – 02:00", italian.card("cenone dalle 20:30 alle 2"))
        val long = Written("x", LocalDate.of(2026, 12, 29), LocalDate.of(2026, 12, 31), LocalTime.of(9, 0), LocalTime.of(18, 0), by = Clue.Hour)
        assertEquals(listOf("Martedì 29,", "09:00 –", "giovedì 31,", "18:00"), italian.said(long, today, rome))
    }

    @Test
    fun `read aloud the date is whole, also where it is written short`() {
        assertEquals("martedì 29 dicembre, alle 15:00", italian.spoken("dentista martedì alle 15"))
        assertEquals("domani, venerdì 1 gennaio, alle 15:00", italian.spoken("dentista venerdì prossimo alle 15", at = "2026-12-31T10:00"))
        assertEquals("domani, lunedì 28 dicembre, dalle 09:00 alle 10:00", italian.spoken("riunione domani dalle 9 alle 10"))
        assertEquals("martedì 12 gennaio – sabato 16 gennaio", italian.spoken("ferie dal 12 al 16 gennaio"))
        assertEquals("martedì 12 gennaio, tutto il giorno", italian.spoken("compleanno di Luca il 12 gennaio"))
        assertEquals("ogni martedì, alle 18:00", italian.spoken("palestra ogni martedì alle 18"))
        assertEquals("venerdì 3 dicembre 2027, alle 20:00", italian.spoken("cena il 3 dicembre alle 20"))
        assertEquals("Tuesday 29 December, at 3:00 PM", english.spoken("dentista martedì alle 15"))
    }

    @Test
    fun `the day of a new event always has the name of the day`() {
        val today = LocalDate.of(2026, 12, 27)
        val words = italian.words
        assertEquals("Oggi, domenica 27", words.planned(today, today))
        assertEquals("Domani, lunedì 28", words.planned(today.plusDays(1), today))
        assertEquals("Venerdì 1", words.planned(LocalDate.of(2027, 1, 1), today))
        assertEquals("Lunedì 4 gennaio", words.planned(LocalDate.of(2027, 1, 4), today))
        assertEquals("Venerdì 3 dicembre 2027", words.planned(LocalDate.of(2027, 12, 3), today))
        assertEquals("Tomorrow, Monday 28", english.words.planned(today.plusDays(1), today))
    }

    @Test
    fun `what is typed whole as the name of something found is that, and no event`() {
        assertTrue(wholeName("Saturday in the Park", "Saturday In The Park"))
        assertTrue(wholeName("saturday in the park ", "Saturday in the Park"))
        assertTrue(wholeName("Caffè martedì", "caffe martedi"))
        assertTrue(wholeName("Mario Rossi", "Mario  Rossi"))
        assertFalse(wholeName("Saturday in the Park at 5", "Saturday in the Park"))
        assertFalse(wholeName("cena con Mario Rossi domani", "Mario Rossi"))
        assertFalse(wholeName("dentista", null))
        assertFalse(wholeName("  ", ""))
    }

    @Test
    fun `a song, somebody or a place that is typed whole leaves no card, and one that has only some of the words does`() {
        val song = Section<Found>(Group.Music, listOf(Found.Tune(Filed(1, "park.mp3", Folder("", "Music"), "audio/mpeg", 0), Song(Tag("Saturday in the Park"), null, null))))
        val person = Section<Found>(Group.People, listOf(Found.Human(Person(3, "key", "Cena Martedì", "Lunedì Sera", null, emptyList(), null))))
        val place = Section<Found>(Group.Events, listOf(Found.Event(Event(1, 1, 0, 1, false, "Prove", "Teatro domani alle 9", null, null), Said.Now(1), true, null, true, true)))
        assertTrue(namedIn("saturday in the park", listOf(song)))
        assertTrue(namedIn("cena martedi", listOf(place, person)))
        assertTrue(namedIn("lunedì sera", listOf(person)))
        assertTrue(namedIn("Teatro domani alle 9", listOf(place)))
        assertFalse(namedIn("Saturday in the Park alle 17", listOf(song, person, place)))
        assertFalse(namedIn("cena martedì alle 20", listOf(song, person, place)))
        assertFalse(namedIn("cena martedì", emptyList()))
    }

    @Test
    fun `the calendar is given the days of one all day as they are both in UTC and on the clock of the phone, at no midnight`() {
        val holiday = written("ferie dal 12 al 16 gennaio")!!
        val zones = listOf("Europe/Rome", "UTC", "America/New_York", "Pacific/Kiritimati", "Etc/GMT+12", "Asia/Kathmandu", "Pacific/Chatham")
        for (zone in zones.map(ZoneId::of)) {
            val given = holiday.given(zone)
            for ((key, day) in listOf(EVENT_BEGIN to "2027-01-12", EVENT_END to "2027-01-16")) {
                val at = Instant.ofEpochMilli(given.getValue(key) as Long)
                for (clock in listOf(ZoneOffset.UTC, zone)) {
                    assertEquals("$zone, $key in $clock", LocalDate.parse(day), at.atZone(clock).toLocalDate())
                    assertNotEquals("$zone, $key in $clock", LocalTime.MIDNIGHT, at.atZone(clock).toLocalTime())
                }
            }
            assertEquals(true, given[EVENT_ALL_DAY])
            assertEquals("Ferie", given[EVENT_TITLE])
        }
        // In Rome in winter, half an hour before noon in UTC and half an hour after it on the clock.
        assertEquals(Instant.parse("2027-01-12T11:30:00Z").toEpochMilli(), holiday.given(rome)[EVENT_BEGIN])
        assertEquals(Instant.parse("2027-01-16T11:30:00Z").toEpochMilli(), holiday.given(rome)[EVENT_END])
        // One of a day begins and ends on that day.
        val birthday = written("compleanno di Marco il 12 gennaio")!!.given(rome)
        assertEquals(Instant.parse("2027-01-12T11:30:00Z").toEpochMilli(), birthday[EVENT_BEGIN])
        assertEquals(birthday[EVENT_BEGIN], birthday[EVENT_END])
    }

    @Test
    fun `of one with its hours the calendar is given what was written, with the title of the card`() {
        for (typed in listOf("dentista martedì alle 15", "riunione domani dalle 9 alle 10", "palestra ogni martedì alle 18")) {
            val one = written(typed)!!
            assertEquals(typed, one.extras(rome) + (EVENT_TITLE to one.heading()), one.given(rome))
        }
        val dentist = written("dentista martedì alle 15")!!.given(rome)
        assertEquals("Dentista", dentist[EVENT_TITLE])
        assertEquals(false, dentist[EVENT_ALL_DAY])
        // The end that is not written is an hour after the begin.
        assertEquals(dentist.getValue(EVENT_BEGIN) as Long + 3_600_000L, dentist[EVENT_END])
        assertEquals("FREQ=WEEKLY;BYDAY=TU", written("palestra ogni martedì alle 18")!!.given(rome)[EVENT_RULE])
    }
}
