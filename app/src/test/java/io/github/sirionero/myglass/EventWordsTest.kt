package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Every
import io.github.sirionero.myglass.events.Words
import io.github.sirionero.myglass.events.dayTitle
import io.github.sirionero.myglass.events.hour
import io.github.sirionero.myglass.events.pieces
import io.github.sirionero.myglass.events.place
import io.github.sirionero.myglass.events.placePieces
import io.github.sirionero.myglass.events.said
import io.github.sirionero.myglass.events.spoken
import io.github.sirionero.myglass.events.widestHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

/** How the days and the hours of an event are said, with the texts of both languages: as the design of its card writes them. */
class EventWordsTest {
    private fun texts(folder: String) = Regex("""<string name="(\w+)">(.*?)</string>""").findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    /** As events/Calendar.kt makes them from the strings: the days and the months in the language that their file says. */
    private fun words(folder: String, hours24: Boolean): Words {
        val texts = texts(folder)
        fun of(name: String) = texts.getValue("events_$name")
        return Words(
            of("today"), of("tomorrow"), of("yesterday"), of("now"), of("until_hour"), of("all_day"), of("from_hour"), of("days"),
            of("until_day"), of("hours_spoken"),
            mapOf(Every.Day to of("every_day"), Every.Week to of("every_week"), Every.Month to of("every_month"), Every.Year to of("every_year"), Every.Other to of("repeats")),
            of("untitled"), Locale.forLanguageTag(of("language")), hours24,
            mapOf(Every.Day to of("every_days"), Every.Week to of("every_weeks"), Every.Month to of("every_months"), Every.Year to of("every_years")),
        )
    }

    private val italian = words("values-it", hours24 = true)
    private val english = words("values", hours24 = false)
    private val rome = ZoneId.of("Europe/Rome")

    /** Wednesday 23 December 2026, at nine in the morning in Rome. */
    private val nine = at("2026-12-23T09:00")

    private fun at(time: String) = LocalDateTime.parse(time).atZone(rome).toInstant().toEpochMilli()

    private fun timed(begin: String, end: String, place: String? = null, every: Every? = null) =
        Event(1, 1, at(begin), at(end), false, "Cena", place, null, every)

    private fun allDay(first: String, last: String = first) =
        Event(2, 2, LocalDate.parse(first).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), LocalDate.parse(last).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() + DAY, true, "Ferie", null, null, null)

    private fun Words.card(one: Event, withDay: Boolean = true) = pieces(one.said(nine, rome), rome, withDay).joinToString(", ")
    private fun Words.row(one: Event, withDay: Boolean = true) = pieces(one.said(nine, rome), rome, withDay).joinToString(" · ")

    /** Hours as they are written: from the left, kept apart from what is around them, whichever way the line is laid out. */
    private fun left(hours: String) = "\u2066$hours\u2069"

    @Test
    fun `the days and the months are in the language that the file of the texts says, and not in the first one of the phone`() {
        // Whichever of the languages of the phone Android takes the texts by, the days come from the same file: «Domani · Monday
        // 28 December» would be two languages in one line.
        assertEquals("it", texts("values-it").getValue("events_language"))
        assertEquals("en", texts("values").getValue("events_language"))
        assertEquals(Locale.ITALIAN, italian.locale)
        assertEquals(Locale.ENGLISH, english.locale)
    }

    @Test
    fun `the day and the hours, in a card after a comma and in a row after a dot`() {
        val dinner = timed("2026-12-24T20:30", "2026-12-24T23:00")
        assertEquals("Domani, 20:30 – 23:00", italian.card(dinner))
        assertEquals("Domani · 20:30 – 23:00", italian.row(dinner))
        assertEquals("Tomorrow, 8:30 – 11:00 PM", english.card(dinner))
        assertEquals("Oggi, 16:30 – 17:15", italian.card(timed("2026-12-23T16:30", "2026-12-23T17:15")))
        assertEquals("Today, 4:30 – 5:15 PM", english.card(timed("2026-12-23T16:30", "2026-12-23T17:15")))
        assertEquals("Today, 11:30 AM – 12:15 PM", english.card(timed("2026-12-23T11:30", "2026-12-23T12:15")))
        assertEquals("Sabato 26 · 10:00 – 11:30", italian.row(timed("2026-12-26T10:00", "2026-12-26T11:30")))
        assertEquals("Saturday 26 · 10:00 – 11:30 AM", english.row(timed("2026-12-26T10:00", "2026-12-26T11:30")))
        assertEquals("12 gennaio, 09:00 – 10:00", italian.card(timed("2027-01-12T09:00", "2027-01-12T10:00")))
        assertEquals("12 January, 9:00 – 10:00 AM", english.card(timed("2027-01-12T09:00", "2027-01-12T10:00")))
        assertEquals("Ieri, 18:00 – 18:30", italian.card(timed("2026-12-22T18:00", "2026-12-22T18:30")))
        assertEquals("Lunedì 21, 18:00 – 18:30", italian.card(timed("2026-12-21T18:00", "2026-12-21T18:30")))
        assertEquals("15 novembre, 18:00 – 18:30", italian.card(timed("2026-11-15T18:00", "2026-11-15T18:30")))
        // More than six months away it has its year.
        assertEquals("24 giugno 2027, 18:00 – 18:30", italian.card(timed("2027-06-24T18:00", "2027-06-24T18:30")))
        // A moment is its hour.
        assertEquals("Domani, 12:00", italian.card(timed("2026-12-24T12:00", "2026-12-24T12:00")))
    }

    @Test
    fun `now, all day, on more days, and into the night`() {
        assertEquals("Adesso, fino alle 10:15", italian.card(timed("2026-12-23T08:30", "2026-12-23T10:15")))
        assertEquals("Now, until 10:15 AM", english.card(timed("2026-12-23T08:30", "2026-12-23T10:15")))
        assertEquals("Venerdì 25, tutto il giorno", italian.card(allDay("2026-12-25")))
        assertEquals("Friday 25, all day", english.card(allDay("2026-12-25")))
        assertEquals("Venerdì 25 – domenica 27", italian.card(allDay("2026-12-25", "2026-12-27")))
        assertEquals("Friday 25 – Sunday 27", english.card(allDay("2026-12-25", "2026-12-27")))
        assertEquals("2 – 6 gennaio", italian.card(allDay("2027-01-02", "2027-01-06")))
        assertEquals("2 – 6 January", english.card(allDay("2027-01-02", "2027-01-06")))
        assertEquals("30 dicembre – 2 gennaio", italian.card(allDay("2026-12-30", "2027-01-02")))
        assertEquals("Fino a domenica 27", italian.card(allDay("2026-12-20", "2026-12-27")))
        assertEquals("Until Sunday 27", english.card(allDay("2026-12-20", "2026-12-27")))
        assertEquals("Fino a domani", italian.card(allDay("2026-12-20", "2026-12-24")))
        // Begun, and on for more than six days still: all of it.
        assertEquals("Domenica 20 – 6 gennaio", italian.card(allDay("2026-12-20", "2027-01-06")))
        assertEquals("15 dicembre – 6 gennaio", italian.card(allDay("2026-12-15", "2027-01-06")))
        assertEquals("31 dicembre, dalle 22:00", italian.card(timed("2026-12-31T22:00", "2027-01-01T02:00")))
        assertEquals("31 December, from 10:00 PM", english.card(timed("2026-12-31T22:00", "2027-01-01T02:00")))
    }

    @Test
    fun `under the title of a day the rows do not say it again`() {
        assertEquals(left("12:30 – 13:00"), italian.row(timed("2026-12-24T12:30", "2026-12-24T13:00"), withDay = false))
        assertEquals("Tutto il giorno", italian.row(allDay("2026-12-24"), withDay = false))
        assertEquals("All day", english.row(allDay("2026-12-24"), withDay = false))
        assertEquals("Dalle 22:00", italian.row(timed("2026-12-24T22:00", "2026-12-25T01:00"), withDay = false))
        // What goes on is only until when: «fino» says it goes on already. Elsewhere «Adesso», as the day.
        assertEquals("Fino alle 10:15", italian.row(timed("2026-12-23T08:30", "2026-12-23T10:15"), withDay = false))
        assertEquals("Until 10:15 AM", english.row(timed("2026-12-23T08:30", "2026-12-23T10:15"), withDay = false))
        assertEquals("Adesso · fino alle 10:15", italian.row(timed("2026-12-23T08:30", "2026-12-23T10:15")))
        assertEquals("Domani · giovedì 24 dicembre", italian.dayTitle(LocalDate.parse("2026-12-24"), LocalDate.parse("2026-12-23")))
        assertEquals("Tomorrow · Thursday 24 December", english.dayTitle(LocalDate.parse("2026-12-24"), LocalDate.parse("2026-12-23")))
        assertEquals("Oggi · mercoledì 23 dicembre", italian.dayTitle(LocalDate.parse("2026-12-23"), LocalDate.parse("2026-12-23")))
        assertEquals("Lunedì 28 dicembre", italian.dayTitle(LocalDate.parse("2026-12-28"), LocalDate.parse("2026-12-23")))
        assertEquals("Monday 28 December", english.dayTitle(LocalDate.parse("2026-12-28"), LocalDate.parse("2026-12-23")))
    }

    @Test
    fun `the hours alone are written from the left also on a line laid out from the right, after the day as its words are, and nothing of that is read aloud`() {
        // Alone under the title of a day, with no letter to say which way it is read, a line from the right would read «13:00 – 12:30».
        val lunch = timed("2026-12-24T12:30", "2026-12-24T13:00").said(nine, rome)
        val alone = italian.pieces(lunch, rome, withDay = false).single()
        assertEquals('\u2066', alone.first())
        assertEquals('\u2069', alone.last())
        assertEquals("12:30 – 13:00", alone.drop(1).dropLast(1))
        // What is read aloud has none of it, nor has a moment.
        for (said in listOf(lunch, timed("2026-12-24T12:00", "2026-12-24T12:00").said(nine, rome))) {
            for (spoken in listOf(italian.spoken(said, rome), english.spoken(said, rome), italian.spoken(said, rome, withDay = false))) {
                assertTrue(spoken, spoken.none { it == '\u2066' || it == '\u2069' })
            }
        }
        assertEquals("Domani, 12:00", italian.spoken(timed("2026-12-24T12:00", "2026-12-24T12:00").said(nine, rome), rome))
        assertEquals("12:00", italian.spoken(timed("2026-12-24T12:00", "2026-12-24T12:00").said(nine, rome), rome, withDay = false))
        // After the day they go as its words do: kept apart from them, the comma of the day would go to its other side, «,Tomorrow».
        assertEquals(listOf("Domani", "12:30 – 13:00"), italian.pieces(lunch, rome))
        assertEquals(listOf("Tomorrow", "12:30 – 1:00 PM"), english.pieces(lunch, rome))
    }

    @Test
    fun `read aloud, the hours are from and to`() {
        val dinner = timed("2026-12-24T20:30", "2026-12-24T23:00")
        assertEquals("Domani, dalle 20:30 alle 23:00", italian.spoken(dinner.said(nine, rome), rome))
        assertEquals("Tomorrow, from 8:30 PM to 11:00 PM", english.spoken(dinner.said(nine, rome), rome))
        assertEquals("Dalle 20:30 alle 23:00", italian.spoken(dinner.said(nine, rome), rome, withDay = false))
        assertEquals("Adesso, fino alle 10:15", italian.spoken(timed("2026-12-23T08:30", "2026-12-23T10:15").said(nine, rome), rome))
    }

    @Test
    fun `under the title of a day the card says until when what goes on, and with large letters «Adesso,» is not alone on a line`() {
        // As the drawing writes it, and as the widget does for the same event: one piece, with nothing after a comma.
        val coffee = timed("2026-12-23T08:30", "2026-12-23T10:15")
        assertEquals(listOf("Fino alle 10:15"), italian.pieces(coffee.said(nine, rome), rome, withDay = false))
        assertEquals("Fino alle 10:15", italian.card(coffee, withDay = false))
        assertEquals("Fino alle 10:15", italian.spoken(coffee.said(nine, rome), rome, withDay = false))
        assertEquals("Adesso, fino alle 10:15", italian.card(coffee))
    }

    @Test
    fun `how often and where are two pieces, with the dot only between them`() {
        val tennis = timed("2026-12-26T10:00", "2026-12-26T11:30", "Circolo Tennis Lame", Every.Week)
        assertEquals(listOf("Ogni settimana", "Circolo Tennis Lame"), italian.placePieces(tennis))
        assertEquals(listOf("Palestra"), italian.placePieces(timed("2026-12-26T10:00", "2026-12-26T11:30", "Palestra")))
        assertEquals(listOf("Ogni giorno"), italian.placePieces(timed("2026-12-26T10:00", "2026-12-26T11:30", every = Every.Day)))
        assertTrue(italian.placePieces(timed("2026-12-26T10:00", "2026-12-26T11:30")).isEmpty())
        assertEquals(italian.place(tennis), italian.placePieces(tennis).joinToString(" · "))
    }

    /**
     * The column of the hours of a day is as wide as the widest hour, with the letters of myGlass as they are drawn and each digit as
     * wide as the others ("tnum"): of the hours of 12 «AM» is wider than «PM», and a column as wide as «10:59 PM» cut «10:00 AM».
     */
    @Test
    fun `the column of the hours is as wide as the widest of the morning and of the evening, and cuts none`() {
        val font = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, File("src/main/res/font/text_medium.otf")).deriveFont(
            mapOf(java.awt.font.TextAttribute.SIZE to 1000f, java.awt.font.TextAttribute.KERNING to java.awt.font.TextAttribute.KERNING_ON),
        )
        val drawn = java.awt.font.FontRenderContext(null, true, true)
        fun wide(hour: String) = java.awt.font.TextLayout(hour.replace(Regex("[0-9]"), "0"), font, drawn).advance
        assertEquals(listOf("10:59 AM", "10:59 PM"), english.widestHours())
        assertEquals(listOf("10:59", "22:59"), italian.widestHours())
        assertTrue("«AM» is the wider", wide("10:00 AM") > wide("10:59 PM"))
        for (words in listOf(english, italian)) {
            val column = words.widestHours().maxOf(::wide)
            for (minute in 0 until 24 * 60) {
                val hour = words.hour(LocalDateTime.of(2026, 12, 28, minute / 60, minute % 60).toInstant(ZoneOffset.UTC).toEpochMilli(), ZoneOffset.UTC)
                assertTrue(hour, wide(hour) <= column)
            }
        }
    }

    @Test
    fun `one that repeats says how often before its place, or alone`() {
        assertEquals("Ogni settimana · Circolo Tennis Lame", italian.place(timed("2026-12-26T10:00", "2026-12-26T11:30", "Circolo Tennis Lame", Every.Week)))
        assertEquals("Every week · Circolo Tennis Lame", english.place(timed("2026-12-26T10:00", "2026-12-26T11:30", "Circolo Tennis Lame", Every.Week)))
        assertEquals("Ogni giorno", italian.place(timed("2026-12-26T10:00", "2026-12-26T11:30", every = Every.Day)))
        assertEquals("Si ripete · Palestra", italian.place(timed("2026-12-26T10:00", "2026-12-26T11:30", "Palestra", Every.Other)))
        assertEquals("Ogni anno", italian.place(timed("2026-12-26T10:00", "2026-12-26T11:30", every = Every.Year)))
        assertEquals("Palestra", italian.place(timed("2026-12-26T10:00", "2026-12-26T11:30", "Palestra")))
        assertEquals(null, italian.place(timed("2026-12-26T10:00", "2026-12-26T11:30")))
    }

    @Test
    fun `why there is no calendar is the same with the name of the calendar app and without`() {
        // events/NoCalendar.kt names the app that may keep the events to itself where it can tell which one, and says «an app» where
        // it can't: one explanation, which no change of its words is to leave true in one of the two and not in the other.
        for ((folder, any) in listOf("values-it" to "un’app", "values" to "an app")) {
            val texts = texts(folder)
            assertEquals(folder, texts.getValue("events_none_detail_any"), texts.getValue("events_none_detail").replace("%1\$s", any))
        }
    }

    @Test
    fun `every two weeks, as the rule of the calendar says it, and every week as before`() {
        val tennis = Event(3, 3, at("2026-12-26T18:00"), at("2026-12-26T19:00"), false, "Tennis", "Circolo Tennis Lame", null, Every.Week, times = 2)
        assertEquals("Ogni 2 settimane · Circolo Tennis Lame", italian.place(tennis))
        assertEquals("Every 2 weeks · Circolo Tennis Lame", english.place(tennis))
        assertEquals("Ogni settimana · Circolo Tennis Lame", italian.place(tennis.copy(times = 1)))
        assertEquals("Ogni 3 mesi", italian.place(tennis.copy(place = null, every = Every.Month, times = 3)))
        assertEquals("Every 2 years", english.place(tennis.copy(place = null, every = Every.Year, times = 2)))
        assertEquals("Si ripete", italian.place(tennis.copy(place = null, every = Every.Other, times = 2)))
    }
}
