package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.DayWord
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Every
import io.github.sirionero.myglass.events.Said
import io.github.sirionero.myglass.events.Words
import io.github.sirionero.myglass.events.firstDay
import io.github.sirionero.myglass.events.nextChange
import io.github.sirionero.myglass.events.startOf
import io.github.sirionero.myglass.playing.Art
import io.github.sirionero.myglass.playing.Keys
import io.github.sirionero.myglass.playing.PlayingLayout
import io.github.sirionero.myglass.widget.AGENDA_MOST
import io.github.sirionero.myglass.widget.Agenda
import io.github.sirionero.myglass.widget.AgendaLayout
import io.github.sirionero.myglass.widget.AgendaLayout.Form
import io.github.sirionero.myglass.widget.AgendaLine
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.Listed
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.Stand
import io.github.sirionero.myglass.widget.agenda
import io.github.sirionero.myglass.widget.agendaEnd
import io.github.sirionero.myglass.widget.agendaHours
import io.github.sirionero.myglass.widget.agendaLaid
import io.github.sirionero.myglass.widget.Lies
import io.github.sirionero.myglass.widget.agendaOf
import io.github.sirionero.myglass.widget.agendaShorter
import io.github.sirionero.myglass.widget.agendaSpoken
import io.github.sirionero.myglass.widget.inAgenda
import io.github.sirionero.myglass.widget.listed
import io.github.sirionero.myglass.widget.readFromTheRight
import io.github.sirionero.myglass.widget.told
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

/**
 * The widget of the events: which it lists at a moment and under which days, how it says when each is, how many have room in each
 * size and where a finger is. Nobody here is anybody, and none of these events is anybody's.
 */
class AgendaTest {
    private val rome = ZoneId.of("Europe/Rome")
    private val newYork = ZoneId.of("America/New_York")

    private fun at(text: String, zone: ZoneId = rome): Long = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private fun day(text: String): LocalDate = LocalDate.parse(text)
    private fun utcMidnight(text: String): Long = day(text).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private var ids = 0L

    private fun timed(begin: String, end: String, title: String? = "Dentista", zone: ZoneId = rome, series: Long? = null) =
        (++ids).let { Event(it, series ?: it, at(begin, zone), at(end, zone), false, title, null, 0xFF7CB7FF.toInt(), if (series != null) Every.Day else null) }

    /** All day, as Android writes it: from the midnight of the first day in UTC to that of the day after the last one. */
    private fun allDay(first: String, last: String = first, title: String = "Compleanno") =
        (++ids).let { Event(it, it, utcMidnight(first), utcMidnight(last) + DAY, true, title, null, null, null) }

    private fun known(at: Long, vararg events: Event, zone: ZoneId = rome) = Agenda.Known(events.toList(), at, zone, hours24 = true)

    /** When it is, as the widget says it under the day that it is listed under: the day it begins on, or today. */
    private fun Event.inAgenda(at: Long, zone: ZoneId): Said = inAgenda(maxOf(firstDay(zone), LocalDate.ofInstant(Instant.ofEpochMilli(at), zone)), at, zone)

    /** Wednesday 23 December 2026, at 9:41 in Rome. */
    private val now = at("2026-12-23T09:41")

    private fun texts(folder: String) = Regex("""<string name="(\w+)">(.*?)</string>""").findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    /** As events/Calendar.kt makes them from the strings. */
    private fun words(folder: String, locale: Locale, hours24: Boolean): Words {
        val texts = texts(folder)
        fun of(name: String) = texts.getValue("events_$name")
        return Words(
            of("today"), of("tomorrow"), of("yesterday"), of("now"), of("until_hour"), of("all_day"), of("from_hour"), of("days"),
            of("until_day"), of("hours_spoken"),
            mapOf(Every.Day to of("every_day"), Every.Week to of("every_week"), Every.Month to of("every_month"), Every.Year to of("every_year"), Every.Other to of("repeats")),
            of("untitled"), locale, hours24, untilShort = of("until_short"),
        )
    }

    private val italian = words("values-it", Locale.ITALIAN, hours24 = true)
    private val english = words("values", Locale.ENGLISH, hours24 = false)

    /** How many of today's have no room, as the strings say it ([Listed.Others]). */
    private fun others(folder: String): (Int) -> String {
        val items = Regex("""<plurals name="agenda_others">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL).find(File("src/main/res/$folder/strings.xml").readText())!!.groupValues[1]
        val said = Regex("""<item quantity="(\w+)">(.*?)</item>""").findAll(items).associate { it.groupValues[1] to it.groupValues[2] }
        return { count -> said.getValue(if (count == 1) "one" else "other").replace("%1\$d", "$count") }
    }
    private val italianOthers = others("values-it")
    private val englishOthers = others("values")

    /** What TalkBack says of the line of a day, as the strings say it. */
    private val italianLine = { names: String -> texts("values-it").getValue("events_line_spoken").replace("%1\$s", names) }

    /** What is listed, as it reads: a day by its date, an event by its title. */
    private fun Agenda.Known.titles(): List<String> = listed().map {
        when (it) {
            is Listed.Day -> "${it.day}"
            is Listed.Line -> it.events.joinToString(", ", "[", "]") { one -> one.title.orEmpty() }
            else -> (it as Listed.Planned).event.title.orEmpty()
        }
    }

    private fun planned(title: String?) = Listed.Planned(Event(++ids, ids, 0, 1, false, title, null, null, null), Said.Hours(DayWord.Today, 0, 1))
    private fun dayRow(text: String) = Listed.Day(day(text))

    @Test
    fun `what goes on and what comes is listed by time, each under the day it begins on, and today has no row, but its line`() {
        val coffee = timed("2026-12-23T09:00", "2026-12-23T10:15", "Caffè")
        val dentist = timed("2026-12-23T12:30", "2026-12-23T13:00", "Dentista")
        val birthday = allDay("2026-12-23", title = "Compleanno")
        val over = timed("2026-12-23T07:00", "2026-12-23T08:00", "Finito")
        val dinner = timed("2026-12-24T20:00", "2026-12-24T23:00", "Cena")
        val christmas = allDay("2026-12-25", title = "Natale")
        val holidays = allDay("2026-12-21", "2026-12-23", "Ferie")
        val last = timed("2026-12-29T23:30", "2026-12-29T23:45", "Ultimo")
        val beyond = timed("2026-12-30T00:30", "2026-12-30T01:00", "Oltre")
        val agenda = known(now, dinner, last, beyond, dentist, christmas, over, coffee, birthday, holidays)
        // Today has a first, the coffee: what is all day is in the line over it, those of one day first. Christmas has none: as before.
        assertEquals(
            listOf("[Compleanno, Ferie]", "Caffè", "Dentista", "2026-12-24", "Cena", "2026-12-25", "Natale", "2026-12-29", "Ultimo"),
            agenda.titles(),
        )
        // Seven days: today and the six after it, on the clock of the phone.
        assertEquals(at("2026-12-30T00:00"), agendaEnd(now, rome))
        // Today nothing, tomorrow yes: it begins at tomorrow, and says nothing of today.
        assertEquals(listOf("2026-12-24", "Cena"), known(now, dinner).titles())
        assertTrue(known(now, over, beyond).listed().isEmpty())
    }

    @Test
    fun `one that is all day is on the date its calendar wrote, in Rome and in New York`() {
        val birthday = allDay("2026-12-25")
        for (zone in listOf(rome, newYork, ZoneId.of("Pacific/Kiritimati"), ZoneId.of("Pacific/Pago_Pago"))) {
            val morning = at("2026-12-24T09:00", zone)
            assertEquals("$zone", listOf("2026-12-25", "Compleanno"), known(morning, birthday, zone = zone).titles())
            // Late on its day it is still today's, there, though in UTC it may be the next one.
            assertEquals("$zone", listOf("Compleanno"), known(at("2026-12-25T23:30", zone), birthday, zone = zone).titles())
            assertTrue("$zone", known(at("2026-12-26T00:30", zone), birthday, zone = zone).listed().isEmpty())
        }
    }

    @Test
    fun `when it is goes with the hours under the day, and with the days for one that lasts more`() {
        fun said(event: Event, at: Long = now) = italian.agendaHours(event.inAgenda(at, rome), rome)
        assertEquals("\u206612:30 – 13:00\u2069", said(timed("2026-12-23T12:30", "2026-12-23T13:00")))
        assertEquals("\u206612:30 – 1:00 PM\u2069", english.agendaHours(timed("2026-12-23T12:30", "2026-12-23T13:00").inAgenda(now, rome), rome))
        assertEquals("Tutto il giorno", said(allDay("2026-12-25")))
        // Going on, it says until when, and once it is over it isn't there.
        val coffee = timed("2026-12-23T09:00", "2026-12-23T10:15")
        assertEquals("Fino alle 10:15", said(coffee))
        assertEquals("Until 10:15 AM", english.agendaHours(coffee.inAgenda(now, rome), rome))
        assertTrue(known(at("2026-12-23T10:15"), coffee).listed().isEmpty())
        // It begins one evening and ends the next day.
        assertEquals("Dalle 22:00", said(timed("2026-12-26T22:00", "2026-12-27T02:00")))
        // Of more days: what goes on says until which day, or until which hour if that is today.
        assertEquals("Fino a venerdì 25", said(timed("2026-12-21T09:00", "2026-12-25T18:00")))
        assertEquals("Fino alle 18:00", said(timed("2026-12-20T09:00", "2026-12-23T18:00")))
        assertEquals("Tutto il giorno", said(allDay("2026-12-21", "2026-12-23")))
        assertEquals("Fino a domenica 27", said(allDay("2026-12-21", "2026-12-27")))
        // What is still to come says when it begins, and one all day until when it lasts.
        assertEquals("Dalle 10:00", said(timed("2026-12-25T10:00", "2026-12-28T12:00")))
        assertEquals("Fino a martedì 29", said(allDay("2026-12-27", "2026-12-29")))
        // A day that has no row of its own is said beside the hours.
        assertEquals("Domani · 20:00 – 23:00", italian.agendaHours(timed("2026-12-24T20:00", "2026-12-24T23:00").inAgenda(now, rome), rome, withDay = true))
    }

    @Test
    fun `where the hours have no room they are said shorter, with the short names of the days, and else not at all`() {
        fun shorter(event: Event, at: Long = now, words: Words = italian, withDay: Boolean = false) = words.agendaShorter(event.inAgenda(at, rome), rome, withDay)
        fun long(event: Event, at: Long = now, words: Words = italian, withDay: Boolean = false) = words.agendaHours(event.inAgenda(at, rome), rome, withDay)
        // Monday 28: the convention in Milan goes on until Wednesday, which the narrow widget had no room for (baikal-12-sizes-1.png).
        val monday = at("2026-12-28T09:41")
        val convention = timed("2026-12-27T09:00", "2026-12-30T18:00", "Convegno a Milano")
        assertEquals("Fino a mercoledì 30", long(convention, monday))
        assertEquals(listOf("Fino a mer 30"), shorter(convention, monday))
        assertEquals("Until Wednesday 30", long(convention, monday, english))
        assertEquals(listOf("Until Wed 30"), shorter(convention, monday, english))
        // TalkBack says it whole.
        assertEquals("fino a mercoledì 30", italian.agendaSpoken(convention.inAgenda(monday, rome), rome))
        // All day, still to come: until when it lasts.
        val holidays = allDay("2026-12-29", "2026-12-31", "Ferie")
        assertEquals("Fino a giovedì 31", long(holidays, monday))
        assertEquals(listOf("Fino a gio 31"), shorter(holidays, monday))
        assertEquals(listOf("Until Thu 31"), shorter(holidays, monday, english))
        // Going on until further than six days: the days and the months by their short names.
        val away = allDay("2026-12-26", "2027-01-06", "Vacanze")
        assertEquals("Sabato 26 – 6 gennaio", long(away, monday))
        assertEquals(listOf("Sab 26 – 6 gen"), shorter(away, monday))
        assertEquals(listOf("Sat 26 – 6 Jan"), shorter(away, monday, english))
        assertEquals(listOf("14 – 31 dic"), shorter(allDay("2026-12-14", "2026-12-31")))
        // In a line, the day beside the hours: shorter, and then only the hour it begins at, after the day as the day reads.
        val call = timed("2026-12-25T18:00", "2026-12-25T18:30", "Telefonata")
        assertEquals("Venerdì 25 · 18:00 – 18:30", long(call, withDay = true))
        assertEquals(listOf("Ven 25 · 18:00 – 18:30", "Ven 25 · 18:00"), shorter(call, withDay = true))
        assertEquals(listOf("Fri 25 · 6:00 – 6:30 PM", "Fri 25 · 6:00 PM"), shorter(call, words = english, withDay = true))
        // What goes on until an hour of today, in fewer letters: the hour is never cut (design-full-days.md, 4).
        val coffee = timed("2026-12-23T09:00", "2026-12-23T10:15", "Caffè")
        assertEquals("Fino alle 10:15", long(coffee))
        assertEquals(listOf("Fino 10:15"), shorter(coffee))
        // In English it is as short as it gets already: there is nothing else to try.
        assertEquals("Until 10:15 AM", long(coffee, words = english))
        assertTrue(shorter(coffee, words = english).isEmpty())
        assertEquals(listOf("Fino 02:00"), shorter(timed("2026-12-22T22:00", "2026-12-23T02:00", "Festa"), at("2026-12-23T01:00")))
        assertEquals(listOf("Fino 18:00"), shorter(timed("2026-12-20T09:00", "2026-12-23T18:00", "Convegno")))
        // Of hours, the one it begins at: «12:30 – 13:00» → «12:30», from the left as the others.
        assertEquals(listOf("\u206612:30\u2069"), shorter(timed("2026-12-23T12:30", "2026-12-23T13:00")))
        assertEquals(listOf("\u206612:30 PM\u2069"), shorter(timed("2026-12-23T12:30", "2026-12-23T13:00"), words = english))
        // Where nothing is shorter there is nothing else to try.
        assertTrue(shorter(allDay("2026-12-23")).isEmpty())
        assertTrue(shorter(timed("2026-12-26T22:00", "2026-12-27T02:00")).isEmpty())
        assertEquals("Fino a domani", long(allDay("2026-12-22", "2026-12-24")))
        assertTrue(shorter(allDay("2026-12-22", "2026-12-24")).isEmpty())
    }

    @Test
    fun `the change of the hour moves neither a day nor the end of the seventh`() {
        // The night that the clocks go forward, and the one that they go back.
        val spring = at("2026-03-28T12:00")
        val gap = timed("2026-03-29T01:30", "2026-03-29T03:30", "Notte")
        val sunday = allDay("2026-03-29", title = "Domenica")
        assertEquals(listOf("2026-03-29", "[Domenica]", "Notte"), known(spring, gap, sunday).titles())
        assertEquals("\u206601:30 – 03:30\u2069", italian.agendaHours(gap.inAgenda(spring, rome), rome))
        assertEquals(at("2026-04-04T00:00"), agendaEnd(spring, rome))
        assertEquals(at("2026-03-29T00:00"), emptyList<Event>().nextChange(spring, rome))
        val autumn = at("2026-10-25T23:30")
        val long = allDay("2026-10-25", title = "Lunga")
        assertEquals(listOf("Lunga"), known(autumn, long).titles())
        assertEquals(at("2026-10-26T00:00"), listOf(long).nextChange(autumn, rome))
    }

    @Test
    fun `at midnight tomorrow is today, and in another time zone the hours are those of there`() {
        val dinner = timed("2026-12-24T20:00", "2026-12-24T23:00", "Cena")
        assertEquals(listOf("2026-12-24", "Cena"), known(at("2026-12-23T23:59"), dinner).titles())
        assertEquals(listOf("Cena"), known(at("2026-12-24T00:01"), dinner).titles())
        // What is shown changes at midnight by itself.
        assertEquals(at("2026-12-24T00:00"), listOf(dinner).nextChange(at("2026-12-23T23:59"), rome))
        // Travelling: the same moment in New York is the morning of the same day, and the dinner is at two in the afternoon there.
        val trip = known(now, dinner, allDay("2026-12-25", title = "Natale"), zone = newYork)
        assertEquals(day("2026-12-23"), trip.today)
        assertEquals(listOf("2026-12-24", "Cena", "2026-12-25", "Natale"), trip.titles())
        assertEquals("\u20662:00 – 5:00 PM\u2069", english.agendaHours((trip.listed()[1] as Listed.Planned).said, newYork))
    }

    @Test
    fun `one that repeats is there each time, and an event that nobody named is said so`() {
        val walks = (23..26).map { timed("2026-12-${it}T18:00", "2026-12-${it}T19:00", "Passeggiata", series = 99) }
        assertEquals(listOf("Passeggiata", "2026-12-24", "Passeggiata", "2026-12-25", "Passeggiata", "2026-12-26", "Passeggiata"), known(now, *walks.toTypedArray()).titles())
        val nameless = known(now, timed("2026-12-23T12:00", "2026-12-23T13:00", title = null))
        assertEquals("Mercoledì 23. Senza titolo, dalle 12:00 alle 13:00.", nameless.told(AgendaLayout(329f, 183f).lines(nameless.listed()), italian, "x", italianOthers, italianLine))
    }

    @Test
    fun `each size lays out its own way`() {
        assertEquals(Form.Wide, AgendaLayout(329f, 183f).form)
        assertEquals(Form.Narrow, AgendaLayout(142f, 183f).form)
        assertEquals(Form.Strip, AgendaLayout(329f, 69f).form)
        assertEquals(Form.Day, AgendaLayout(53f, 53f).form)
        // In 4×2 the column of today is 88 with 12 before what comes, which begins at 100, and its titles at 112.
        AgendaLayout(329f, 183f).run {
            assertEquals(100f, left)
            assertEquals(112f, words)
            assertEquals(Rect(100f, 2f, 103f, 35f), stroke(0f))
            assertEquals(60f, numberSize)
        }
        // In 2×2 today is over what comes, 27 high, and a title has 130.
        AgendaLayout(142f, 183f).run {
            assertEquals(0f, left)
            assertEquals(27f, top)
            assertEquals(130f, wide - words)
        }
        // In 4×1 the number alone, 44 high, in the middle of the line, and the next one beside it.
        AgendaLayout(329f, 69f).run {
            assertTrue(numbered)
            assertEquals(44f, numberSize)
            assertEquals(100f, left)
        }
        assertFalse("two cells across have no room for the number in a line", AgendaLayout(142f, 69f).numbered)
        // Larger letters: what has today on the left with the usual ones has it over what comes with them.
        assertEquals(Form.Narrow, AgendaLayout(300f, 183f, letters = 1.3f).form)
        assertEquals(Form.Wide, AgendaLayout(300f, 183f).form)
    }

    /** Beside today a title has room for «Cena della vigilia», or today is over what comes: in three cells three words were cut. */
    @Test
    fun `today is on the left only where a title of three words has room beside it`() {
        val bare = 215f / 183f
        // 4×6 on a screen 411 wide, as in the Preview: 3×2 has today over what comes, on a pane and right on the wallpaper; 4×2 beside.
        assertEquals(Form.Narrow, AgendaLayout(235.6f, 183f).form)
        assertEquals(Form.Narrow, AgendaLayout(251.6f, 199f, bare).form)
        assertEquals(Form.Wide, AgendaLayout(329.4f, 183f).form)
        assertEquals(Form.Wide, AgendaLayout(345.4f, 199f, bare).form)
        // 5×7: 4×2 right on the wallpaper has it over them too, and 2×2 is still two cells, and not today alone.
        assertEquals(Form.Narrow, AgendaLayout(270f, 170f, bare).form)
        assertEquals(Form.Narrow, AgendaLayout(120.2f, 170f, bare).form)
        // Where it is beside them, the titles have 131 at the least.
        for (wide in 200..420) for (letters in listOf(1f, bare, 1.3f)) AgendaLayout(wide.toFloat(), 183f, letters).run {
            if (form == Form.Wide) assertTrue("$wide at $letters", this.wide - words >= 131f * letters - 0.01f)
        }
        // The number of a line goes on the left where a title of the usual 90 has room beside it, as before.
        assertTrue(AgendaLayout(240f, 69f).numbered)
    }

    /** Two events, a day and one more: 27 + 48 + 48 + 23 + 37 is what 2×2 on a pane has, where with a day of 26 the last one wasn't there. */
    @Test
    fun `the name of a day is nearer to its event than to the one over it`() {
        val narrow = AgendaLayout(141.7f, 183f)
        assertEquals(Form.Narrow, narrow.form)
        val all = listOf(planned("a"), planned("b"), dayRow("2026-12-24"), planned("c"))
        assertEquals(listOf(27f, 75f, 123f, 146f), narrow.lines(all).map { it.top })
        // From where the name of the day rests to where the title after it does, and from the hours over it.
        assertEquals(22.5f, narrow.title(146f) - narrow.dayName(123f), 0.01f)
        assertTrue(narrow.dayName(123f) - narrow.hours(75f) > narrow.title(146f) - narrow.dayName(123f))
    }

    /** What to do where the calendar may not be read has as many lines, and in the same place, as what plays says without a song: two of them side by side, as high, say it alike. */
    @Test
    fun `where it may not be read it chooses as what plays does`() {
        // Under the sign, where what plays has its words under the note: as many lines as there, that is, as many as they ask.
        for (letters in listOf(1f, 215f / 183f, 1.3f)) for (wide in listOf(142f, 236f, 329f)) for (high in 120..420 step 2) {
            val agenda = AgendaLayout(wide, high.toFloat(), letters)
            val playing = PlayingLayout(wide, high.toFloat(), letters)
            if (agenda.form != Form.Wide && agenda.form != Form.Narrow) continue
            if (playing.form == PlayingLayout.Form.Cover || playing.form == PlayingLayout.Form.Strip) continue
            val said = playing.write(Art.Note, Keys.None, label = false, { 1 }, { it })
            assertEquals("$wide × $high at $letters", said.unders, agenda.refusedLines)
            assertEquals("$wide × $high at $letters", said.title, agenda.refusedFirst(said.unders), 0.01f)
        }
        // And beside it in a line: what plays has three at the most there.
        for (letters in listOf(1f, 215f / 183f, 1.3f)) for (high in 40..99) {
            val agenda = AgendaLayout(329f, high.toFloat(), letters)
            val playing = PlayingLayout(329f, high.toFloat(), letters)
            if (agenda.form != Form.Strip || playing.form != PlayingLayout.Form.Strip) continue
            val said = playing.write(Art.Note, Keys.None, label = false, { 1 }, { it })
            assertEquals("329 × $high at $letters", said.unders, agenda.refusedLines.coerceAtMost(3))
            assertEquals("329 × $high at $letters", said.title, agenda.refusedFirst(said.unders), 0.01f)
        }
    }

    /** «Android non lo permette ancora» is said as what plays says it, and the wide one wrote it at the top of the column of the events. */
    @Test
    fun `where the calendar may not be read it is said under the sign as what plays says it, and in a line beside it`() {
        for (letters in listOf(1f, 215f / 183f, 1.3f)) for ((wide, high) in listOf(329f to 183f, 142f to 183f, 329f to 397f, 235f to 183f)) {
            val agenda = AgendaLayout(wide, high, letters)
            val playing = PlayingLayout(wide, high, letters)
            val size = "$wide × $high at $letters"
            assertTrue(size, agenda.form == Form.Wide || agenda.form == Form.Narrow)
            assertEquals(size, 0f, agenda.refusedFrom, 0f)
            assertTrue(size, agenda.refusedLines >= 1)
            // The last line rests as far over the bottom as in what plays without a song, whatever lines what to do takes.
            for (lines in 0..agenda.refusedLines) {
                val last = agenda.refusedFirst(lines) + if (lines == 0) 0f else (AgendaLayout.STEP + AgendaLayout.LINE * (lines - 1)) * letters
                val said = playing.write(Art.Note, Keys.None, label = false, { 1 }, { minOf(it, lines) })
                val end = if (said.unders == 0) said.title else said.under + PlayingLayout.LINE * (said.unders - 1) * letters
                assertEquals("$size, $lines lines", end, last, 0.01f)
            }
        }
        // In a line beside the sign, also where the number of today would be on the left, and in the middle of it: from the top of
        // the capitals of the name to where the last line rests, as the words of what plays in a strip.
        for ((wide, high) in listOf(329f to 69f, 142f to 69f)) {
            val strip = AgendaLayout(wide, high)
            assertEquals(Form.Strip, strip.form)
            assertEquals(AgendaLayout.SIGN - AgendaLayout.SIGN_IN + AgendaLayout.IN, strip.refusedFrom, 0f)
            for (lines in 0..strip.refusedLines) {
                val top = strip.refusedFirst(lines) - AgendaLayout.CAPS
                val last = strip.refusedFirst(lines) + if (lines == 0) 0f else AgendaLayout.STEP + AgendaLayout.LINE * (lines - 1)
                assertEquals("$wide × $high, $lines lines", high / 2, (top + last) / 2, 0.01f)
                // Out of it, over and under together, by no more than the lines of what plays in a strip.
                assertTrue("$wide × $high, $lines lines", last + AgendaLayout.TAIL - top <= high + 4.5f + 0.01f)
            }
        }
        // 4×1 on a pane has room for three, and «Android non lo permette ancora: tocca per chiederlo.» takes two there; right on the
        // wallpaper, 85 high, the two of it are 62.5. In 6×8, 56 high there, no more than one, and the words don't have room in it.
        assertEquals(3, AgendaLayout(329f, 69f).refusedLines)
        assertEquals(3, AgendaLayout(345.4f, 85.2f, 215f / 183f).refusedLines)
        assertEquals(62.5f, (AgendaLayout.CAPS + AgendaLayout.STEP + AgendaLayout.LINE + AgendaLayout.TAIL) * 215f / 183f, 0.05f)
        assertEquals(1, AgendaLayout(220f, 56.4f, 215f / 183f).refusedLines)
    }

    /** What to do is there whole or not at all: where it has no room under the sign it has the place of the sign too, which isn't drawn then. */
    @Test
    fun `where what to do has no room under the sign it has the place of the sign too, and never more than there is`() {
        // 4×2 right on the wallpaper of a screen 320 wide, with letters at 200%: two lines under the sign, and three in its place,
        // which is what «Android non lo permette ancora: tocca per chiederlo.» takes there.
        AgendaLayout(253f, 132f, 1.3f * 215f / 183f).run {
            assertEquals(Form.Narrow, form)
            assertEquals(2, refusedLines)
            assertEquals(3, unsignedLines)
        }
        val sign = AgendaLayout.SIGN - AgendaLayout.SIGN_IN + 8f
        for (w in 160..400 step 6) for (h in 100..480 step 3) for (letters in listOf(1f, 215f / 183f, 1.3f, 1.3f * 215f / 183f)) {
            val layout = AgendaLayout(w.toFloat(), h.toFloat(), letters)
            if (layout.form != Form.Wide && layout.form != Form.Narrow) continue
            val size = "$w × $h at $letters"
            // Where the capitals of the name begin over so many lines, and where the last of them ends: always at the bottom.
            fun top(lines: Int) = layout.refusedFirst(lines) - AgendaLayout.CAPS * letters
            fun end(lines: Int) = layout.refusedFirst(lines) + (if (lines == 0) 0f else AgendaLayout.STEP + AgendaLayout.LINE * (lines - 1)) * letters + AgendaLayout.TAIL * letters
            assertTrue(size, layout.unsignedLines >= layout.refusedLines)
            // Under the sign the name is 8 under it at least, and in its place never over the top; one line more would not have room.
            for (lines in 0..layout.refusedLines) assertTrue("$size, $lines lines", top(lines) >= sign - 0.01f)
            if (layout.refusedLines < 4) assertTrue(size, top(layout.refusedLines + 1) < sign)
            for (lines in 0..layout.unsignedLines) {
                assertTrue("$size, $lines lines", top(lines) >= -0.01f)
                assertEquals("$size, $lines lines", h.toFloat(), end(lines), 0.01f)
            }
            if (layout.unsignedLines < 4) assertTrue(size, top(layout.unsignedLines + 1) < 0f)
        }
        // In a line the sign is beside the words, and without it they would have no more lines.
        AgendaLayout(329f, 69f).run { assertEquals(refusedLines, unsignedLines) }
    }

    /**
     * Where there is no calendar to read, «Nessun calendario» is where «Niente in programma» would be, and what a touch tells where
     * «nei prossimi sette giorni» would be under it: two lines at the most, one in a line, and in a line both in its middle.
     */
    @Test
    fun `with no calendar to read it is said where nothing planned would be, and in a line in the middle of it`() {
        val title = AgendaLayout.TITLE_BASE
        // 4×2 on a pane, right on the wallpaper with the largest letters, and 2×2 under today.
        for (layout in listOf(AgendaLayout(329f, 183f), AgendaLayout(345f, 199f, 1.3f * 215f / 183f), AgendaLayout(142f, 183f, 1.3f))) {
            assertEquals("${layout.form}", layout.top + title * layout.letters, layout.noneFirst(2), 0.01f)
            assertEquals("${layout.form}", 2, layout.noneLines(2))
        }
        // 4×1: one line under the title, and both in the middle of the line, or the title alone where it is alone.
        val strip = AgendaLayout(329f, 69f)
        assertEquals(1, strip.noneLines(1))
        for (lines in 0..1) {
            val top = strip.noneFirst(lines) - title
            val bottom = strip.noneFirst(lines) + (if (lines == 0) 0f else AgendaLayout.STEP) + AgendaLayout.TAIL
            assertEquals("$lines", 69f / 2, (top + bottom) / 2, 0.01f)
        }
        // Where the second line of «Niente in programma» has no room, neither has the first of what a touch tells.
        for (letters in listOf(1f, 1.3f)) for (high in 20..120) for (titles in 1..2) {
            val layout = AgendaLayout(329f, high.toFloat(), letters)
            val nothing = (if (layout.form == Form.Strip) 0f else layout.top) + (title + AgendaLayout.STEP * titles + AgendaLayout.TAIL) * letters <= high + 2f
            assertEquals("$high at $letters, $titles", nothing, layout.noneLines(titles) > 0)
        }
    }

    @Test
    fun `today's number is alone where its name would leave it small, and is written a little to the left`() {
        // A cell on a pane: the name over the number, which is as wide as the room.
        AgendaLayout(33f, 54f).run {
            assertEquals(Form.Day, form)
            assertTrue(named)
            assertEquals(30f, numberSize, 0.01f)
        }
        // As low as a cell is with large letters on a large display: the number alone, as high as the room, and no ground for a name.
        AgendaLayout(80f, 22f, letters = 1.3f).run {
            assertEquals(Form.Day, form)
            assertFalse(named)
            assertEquals(22f / 0.74f, numberSize, 0.01f)
            assertEquals(22f, number, 0.01f)
            assertNull(grounds().label)
        }
        // So narrow that the number would be smaller than twice the name, which has no room either.
        AgendaLayout(29f, 100f, letters = 1.3f).run {
            assertFalse(named)
            assertEquals(29f / 1.1f, numberSize, 0.01f)
        }
        assertTrue("with what comes beside it, the name is always there", AgendaLayout(329f, 183f).named)
        // Its digits begin a little in from where it is written: in 4×2 it is written 3 to the left of the name, in 4×1 2.2.
        assertEquals(-3f, AgendaLayout(329f, 183f).numberX, 0.001f)
        assertEquals(-2.2f, AgendaLayout(329f, 69f).numberX, 0.001f)
    }

    @Test
    fun `words are read from the right as the first of their letters that has a way of its own`() {
        assertTrue("\u0627\u062c\u062a\u0645\u0627\u0639 \u0627\u0644\u0639\u0627\u0626\u0644\u0629".readFromTheRight())
        assertTrue("12:00 \u05e9\u05dc\u05d5\u05dd".readFromTheRight())
        assertFalse("Concerto di Natale".readFromTheRight())
        assertFalse("Cena \u0627\u062c\u062a\u0645\u0627\u0639".readFromTheRight())
        assertFalse("12:30 \u2013 13:00".readFromTheRight())
        assertFalse("".readFromTheRight())
    }

    @Test
    fun `as many as have room, and a day is never the last`() {
        val five = List(5) { planned("$it") }
        fun count(layout: AgendaLayout, all: List<Listed>) = layout.lines(all).let { lines -> lines.count { it.listed is Listed.Planned } to lines.count { it.listed is Listed.Day } }
        // 4×2: four, or three and a day.
        val wide = AgendaLayout(329f, 183f)
        assertEquals(4 to 0, count(wide, five))
        // And how many others, under the number, resting as the hours of the last (design-full-days.md, 4).
        assertEquals(listOf(0f, 48f, 96f, 144f, 144f), wide.lines(five).map { it.top })
        assertEquals(AgendaLine(Listed.Others(1), 144f, Lies.Number), wide.lines(five).last())
        val withDay = listOf(planned("a"), planned("b"), dayRow("2026-12-24"), planned("c"), planned("d"))
        assertEquals(3 to 1, count(wide, withDay))
        assertEquals(listOf(0f, 48f, 96f, 119f), wide.lines(withDay).map { it.top })
        // 2×2: three, also with a day among them; of five today two, and how many others in the place of the third.
        val narrow = AgendaLayout(142f, 183f)
        assertEquals(3 to 0, count(narrow, five.take(3)))
        assertEquals(2 to 0, count(narrow, five))
        assertEquals(AgendaLine(Listed.Others(3), 123f), narrow.lines(five).last())
        assertEquals(27f, narrow.lines(five).first().top)
        assertEquals(3 to 1, count(narrow, listOf(planned("a"), dayRow("2026-12-24"), planned("b"), planned("c"))))
        // A day with no room for its first event under it isn't there.
        val dayLast = listOf(planned("a"), planned("b"), planned("c"), dayRow("2026-12-24"), planned("d"))
        assertEquals(3 to 0, count(wide, dayLast))
        assertTrue(wide.lines(dayLast).last().listed is Listed.Planned)
        // Taller: as many as (H + 11 − 23 × days) / 48; of thirty today, and under them how many others where a row of 23 has
        // room, or under the number, resting as the hours of the last.
        for (high in listOf(183f, 250f, 322f, 400f, 474f)) {
            val today = List(30) { planned("$it") }
            val rows = ((high + 11) / 48).toInt()
            val under = rows * 48 + 23 <= high + 0.5f
            assertEquals("$high", 0 to rows, count(AgendaLayout(329f, high), today).let { it.second to it.first })
            val others = if (under) AgendaLine(Listed.Others(30 - rows), rows * 48f) else AgendaLine(Listed.Others(30 - rows), (rows - 1) * 48f, Lies.Number)
            assertEquals("$high", others, AgendaLayout(329f, high).lines(today).last())
            val tomorrow = listOf(planned("a"), dayRow("2026-12-24")) + today
            assertEquals("$high", 1 to ((high + 11 - 23) / 48).toInt(), count(AgendaLayout(329f, high), tomorrow).let { it.second to it.first })
        }
        // With larger letters rows and steps grow, and fewer have room: three of four, and of five, with the others under the number.
        assertEquals(3 to 0, count(AgendaLayout(329f, 183f, letters = 1.3f), five.take(4)))
        assertEquals(3 to 0, count(AgendaLayout(329f, 183f, letters = 1.3f), five))
        assertEquals(Lies.Number, AgendaLayout(329f, 183f, letters = 1.3f).lines(five).last().lies)
        // Without a pane the letters are 1.17 times larger, and so are the rows.
        assertEquals(3 to 0, count(AgendaLayout(345f, 199f, letters = 215f / 183f), five))
        // A line has one, the next, with its day over it where there is room, and beside its hours where there isn't.
        val line = AgendaLayout(329f, 69f)
        val tomorrow = listOf(dayRow("2026-12-24"), planned("a"), planned("b"))
        assertEquals(listOf(4.5f, 27.5f), line.lines(tomorrow).map { it.top })
        assertFalse(line.dayBeside)
        val larger = AgendaLayout(329f, 69f, letters = 1.3f)
        assertTrue(larger.dayBeside)
        assertEquals(1 to 0, count(larger, tomorrow))
        assertTrue("too small for anything but today", AgendaLayout(53f, 53f).lines(five).isEmpty())
    }

    /** With fifteen today, as on the phone with Baïkal: the 4×2 showed three, and nothing said that there were more. */
    @Test
    fun `where some of today's have no room it says how many, under the last or in its place`() {
        val fifteen = List(15) { planned("$it") }
        // 4×2 right on the wallpaper: three, and under them a row as high as a day's, where the next would begin.
        val bare = AgendaLayout(345.4f, 199f, 215f / 183f)
        val lines = bare.lines(fifteen)
        assertEquals(fifteen.take(3) + Listed.Others(12), lines.map { it.listed })
        assertEquals(lines[2].top + bare.pitch, lines.last().top, 0.001f)
        assertTrue(lines.last().top + bare.day <= bare.high + 0.5f)
        // On a pane four have room, and nothing under them: beside today, under its number, resting as the hours of the fourth.
        val pane = AgendaLayout(329f, 183f)
        assertEquals(listOf(AgendaLine(fifteen[0], 0f), AgendaLine(fifteen[1], 48f), AgendaLine(fifteen[2], 96f), AgendaLine(fifteen[3], 144f), AgendaLine(Listed.Others(11), 144f, Lies.Number)), pane.lines(fifteen))
        assertTrue(pane.hours(144f) - AgendaLayout.SMALL >= pane.number)
        // One left out too, «Un altro oggi»; with room under them, there.
        assertEquals(fifteen.take(4) + Listed.Others(1), pane.lines(fifteen.take(5)).map { it.listed })
        assertEquals(Listed.Others(1), bare.lines(fifteen.take(4)).last().listed)
        // Over what comes it takes the place of the last where two are there; where only one has room, at the end of today's name.
        val narrow = AgendaLayout(142f, 183f)
        assertEquals(fifteen.take(2) + Listed.Others(13), narrow.lines(fifteen).map { it.listed })
        assertEquals(listOf(AgendaLine(fifteen[0], 54f), AgendaLine(Listed.Others(14), 0f, Lies.Today)), AgendaLayout(300f, 183f, letters = 2f).lines(fifteen))
        // Only today's are counted: those of tomorrow that have no room are not.
        val tomorrow = fifteen.take(3) + dayRow("2026-12-24") + fifteen.drop(3)
        assertTrue(pane.lines(tomorrow).none { it.listed is Listed.Others })
        // Not in a line, nor in the day alone, where TalkBack says it; and a finger on it is on no event: it opens the calendar.
        assertTrue(AgendaLayout(329f, 69f).lines(fifteen).none { it.listed is Listed.Others })
        assertTrue(AgendaLayout(53f, 53f).lines(fifteen).isEmpty())
        assertNull(pane.at(Offset(40f, 176f), pane.lines(fifteen)))
        assertEquals("3", pane.at(Offset(200f, 150f), pane.lines(fifteen))?.title)
        assertEquals("2", pane.at(Offset(200f, 100f), pane.lines(fifteen))?.title)
        // TalkBack says it at the end, as it is written.
        val full = known(now, *Array(15) { timed("2026-12-23T%02d:%02d".format(10 + it / 2, it % 2 * 30), "2026-12-23T%02d:%02d".format(10 + it / 2, it % 2 * 30 + 20), "Turno $it") })
        val said = full.told(bare.lines(full.listed()), italian, "Niente", italianOthers, italianLine)
        assertEquals("Mercoledì 23. Turno 0, dalle 10:00 alle 10:20. Turno 1, dalle 10:30 alle 10:50. Turno 2, dalle 11:00 alle 11:20. Altri 12 oggi.", said)
        assertEquals("Un altro oggi", italianOthers(1))
        assertEquals("12 more today", englishOthers(12))
        assertEquals("1 more today", englishOthers(1))
    }

    @Test
    fun `a finger on a row opens its event, and anywhere else it is not on one`() {
        val events = List(4) { planned("$it") }
        val layout = AgendaLayout(329f, 183f)
        val lines = layout.lines(events)
        fun on(x: Float, y: Float) = layout.at(Offset(x, y), lines)?.title
        assertEquals("0", on(200f, 10f))
        assertEquals("the space between two is half of each", "0", on(200f, 42f))
        assertEquals("1", on(200f, 43f))
        assertEquals("1", on(100f, 60f))
        assertNull("today, on the left", on(40f, 60f))
        // The row of a day is no event.
        val withDay = listOf(planned("a"), dayRow("2026-12-24"), planned("b"))
        val shown = layout.lines(withDay)
        assertNull(layout.at(Offset(200f, 60f), shown))
        assertEquals("b", layout.at(Offset(200f, 80f), shown)?.title)
    }

    @Test
    fun `TalkBack reads today, then each event that is shown, with its day before the first of each`() {
        val agenda = known(
            now,
            timed("2026-12-23T09:00", "2026-12-23T10:15", "Caffè con Elena"),
            timed("2026-12-24T20:00", "2026-12-24T23:00", "Cena della vigilia"),
            allDay("2026-12-25", title = "Natale"),
        )
        val all = AgendaLayout(329f, 400f)
        assertEquals(
            "Mercoledì 23. Caffè con Elena, fino alle 10:15. Domani: Cena della vigilia, dalle 20:00 alle 23:00. Venerdì 25: Natale, tutto il giorno.",
            agenda.told(all.lines(agenda.listed()), italian, "Niente", italianOthers, italianLine),
        )
        // What isn't seen isn't read; where nothing has room the next one is.
        assertEquals("Mercoledì 23. Caffè con Elena, fino alle 10:15.", agenda.told(AgendaLayout(329f, 69f).lines(agenda.listed()), italian, "Niente", italianOthers, italianLine))
        assertEquals("Mercoledì 23. Caffè con Elena, fino alle 10:15.", agenda.told(emptyList(), italian, "Niente", italianOthers, italianLine))
        assertEquals("Mercoledì 23. Niente in programma nei prossimi sette giorni", known(now).told(emptyList(), italian, "Niente in programma nei prossimi sette giorni", italianOthers, italianLine))
    }

    /** While an app syncs, Android says that the calendar changed for each row it writes: what shows the same is not drawn again. */
    @Test
    fun `what is read again and shows the same is not drawn again`() {
        val coffee = timed("2026-12-23T09:00", "2026-12-23T10:15", "Caffè con Elena")
        val dinner = timed("2026-12-24T20:00", "2026-12-24T23:00", "Cena della vigilia")
        val first = known(now, coffee, dinner)
        // Read again a moment later, as new events with the same words, as Android gives them.
        assertTrue(first.sameAs(known(now + 5_000, coffee.copy(), dinner.copy())))
        // Not once the coffee is over, nor at midnight, nor with another title, one less, other hours or another zone.
        assertFalse(first.sameAs(known(at("2026-12-23T10:15"), coffee, dinner)))
        assertFalse(first.sameAs(known(at("2026-12-24T00:00"), coffee, dinner)))
        assertFalse(first.sameAs(known(now + 5_000, coffee, dinner.copy(title = "Cena"))))
        assertFalse(first.sameAs(known(now + 5_000, coffee).copy()))
        assertFalse(first.sameAs(known(now + 5_000, coffee, dinner).copy(hours24 = false)))
        assertFalse(first.sameAs(known(now + 5_000, coffee, dinner, zone = newYork)))
    }

    @Test
    fun `with no calendar to read TalkBack says today, that, and what a touch tells`() {
        val monday = Agenda.NoCalendar(at("2026-12-28T09:41"), rome)
        assertEquals(day("2026-12-28"), monday.today)
        assertEquals("Lunedì 28. Nessun calendario. Tocca per sapere perché", monday.told(italian, "Nessun calendario", "Tocca per sapere perché"))
        assertEquals("Monday 28. No calendar. Tap to see why", monday.told(english, "No calendar", "Tap to see why"))
    }

    @Test
    fun `at most so many are kept, whatever the calendar has`() {
        assertEquals(60, AGENDA_MOST)
        val many = List(200) { timed("2026-12-2${3 + it / 50}T${10 + it % 10}:00", "2026-12-2${3 + it / 50}T${10 + it % 10}:30", "$it") }
        assertTrue(known(now, *many.take(AGENDA_MOST).toTypedArray()).listed().count { it is Listed.Planned } <= AGENDA_MOST)
        // Laid out in its box, never nearer the edge of the widget than it may be.
        val laid = agendaLaid(Rect(0f, 0f, 345f, 199f), Size(345f, 199f), edge = 8f, letters = 1f)
        assertEquals(Offset(8f, 8f), laid.at)
        assertEquals(329f, laid.layout.wide)
        assertEquals(183f, laid.layout.high)
    }

    /** Four cells by two are 361 by 215, inside the room that there is around a widget, and 329 by 183 are left on a pane that comes. */
    @Test
    fun `on a pane it is laid out as it was drawn, on a glass of its own as far from its edge, and on the wallpaper larger`() {
        val all = Part(PartKind.Agenda, 0f, 0f, 1f, 1f)
        val pane = Base(ground = Ground.Auto).agenda(all, Size(329f, 183f), Stand(came = true), phone = 1f)
        assertEquals(Offset.Zero, pane.at)
        assertEquals(listOf(329f, 183f, 1f), pane.layout.run { listOf(wide, high, letters) })
        val bare = Base(ground = Ground.Auto).agenda(all, Size(361f, 215f), Stand(), phone = 1f)
        assertEquals("in line with the icons", Offset(8f, 8f), bare.at)
        assertEquals(listOf(345f, 199f, 215f / 183f), bare.layout.run { listOf(wide, high, letters) })
        val own = Base(ground = Ground.Glass)
        assertEquals(Offset(16f, 16f), own.agenda(all, Size(361f, 215f), Stand(), phone = 1f).at)
        // Over a photo that glass is made of the veil of the Home, which is a pane that came: it is as far from its edge as before.
        for (ground in listOf(Ground.Glass, Ground.Colour)) {
            val veiled = Base(ground = ground).agenda(all, Size(361f, 215f), Stand(came = true, inked = true), phone = 1f)
            assertEquals("$ground", Offset(16f, 16f), veiled.at)
            assertEquals("$ground", listOf(329f, 183f, 1f), veiled.layout.run { listOf(wide, high, letters) })
        }
        assertEquals(Offset(8f, 8f), own.agenda(all, Size(361f, 215f), Stand(bare = true), phone = 1f).at)
    }

    /**
     * The page of the widgets shows one with no pane through a window as large as it is on the Home, which moves its parts in as a
     * pane that comes does: there 4×2 is 362 by 218, and leaves 330 by 186.
     */
    @Test
    fun `in the window of the page of the widgets it is laid out as on a pane, with the events that it has on the Home`() {
        val all = Part(PartKind.Agenda, 0f, 0f, 1f, 1f)
        // The coffee, the dentist, and the dinner of tomorrow under its day.
        val sample = listOf(planned("Caffè con Elena"), planned("Dentista"), dayRow("2026-12-24"), planned("Cena della vigilia"))
        for (stand in listOf(Stand(), Stand(bare = true))) {
            val shown = Base(ground = Ground.Auto).agenda(all, Size(330f, 186f), stand, phone = 1f, framed = true)
            assertEquals("not as far in again", Offset.Zero, shown.at)
            assertEquals("nor larger", listOf(330f, 186f, 1f), shown.layout.run { listOf(wide, high, letters) })
            assertEquals(listOf(0f, 48f, 96f, 119f), shown.layout.lines(sample).map { it.top })
            assertEquals("the line of a calendar, 3 by 33", Rect(100f, 2f, 103f, 35f), shown.layout.stroke(0f))
        }
        // Laid out as right on the wallpaper in the same room, the dinner had no room.
        assertEquals(2, Base(ground = Ground.Auto).agenda(all, Size(330f, 186f), Stand(), phone = 1f).layout.lines(sample).count { it.listed is Listed.Planned })
    }

    @Test
    fun `the first moment of the seventh day after is where it ends, whatever the zone`() {
        for (zone in listOf(rome, newYork, ZoneOffset.UTC)) {
            val morning = at("2026-12-23T09:41", zone)
            assertEquals("$zone", startOf(day("2026-12-30"), zone), agendaEnd(morning, zone))
        }
    }

    /** Monday 28 December 2026 at 10:41, as in the drawings of the full days (design-full-days.md, 4): six today, two tomorrow. */
    private inner class Full {
        val monday = at("2026-12-28T10:41")
        val giulia = allDay("2026-12-28", title = "Compleanno di Giulia")
        val convention = allDay("2026-12-27", "2026-12-30", "Convegno a Milano")
        val analysis = timed("2026-12-28T09:15", "2026-12-28T10:45", "Analisi dei requisiti")
        val market = timed("2026-12-28T11:00", "2026-12-28T11:45", "Spesa al mercato")
        val meeting = timed("2026-12-28T15:00", "2026-12-28T16:00", "Riunione di reparto")
        val swim = timed("2026-12-28T16:15", "2026-12-28T17:00", "Piscina")
        val call = timed("2026-12-28T18:00", "2026-12-28T18:30", "Telefonata alla nonna")
        val dinner = timed("2026-12-28T20:30", "2026-12-28T22:30", "Cena con Paolo")
        val ecology = allDay("2026-12-29", title = "Giornata ecologica")
        val matteo = allDay("2026-12-29", title = "Compleanno di Matteo")
        val walk = timed("2026-12-29T07:15", "2026-12-29T07:45", "Passeggiata col cane")
        val breakfast = timed("2026-12-29T08:00", "2026-12-29T08:30", "Colazione con Marta")
        val agenda = known(monday, giulia, convention, analysis, market, meeting, swim, call, dinner, ecology, matteo, walk, breakfast)
        val all = agenda.listed()
    }

    /** The sizes of the drawings, right on the wallpaper, with the letters of the phone at 100% and at 200%: these are 1.3 times as large. */
    private val bare = 215f / 183f
    private val twice = 1.3f * bare
    private fun size(name: String, letters: Float) = when (name) {
        "4x2" -> AgendaLayout(345.4f, 200.4f, letters)
        "4x4" -> AgendaLayout(345.4f, 430.8f, letters)
        "2x2" -> AgendaLayout(157.7f, 200.4f, letters)
        "2x1" -> AgendaLayout(157.7f, 85.2f, letters)
        else -> AgendaLayout(63.9f, 200.4f, letters)
    }

    /** What is laid out, as it reads: a day by its date, a line by its names, an event by its title, how many others with where. */
    private fun AgendaLayout.shows(all: List<Listed>, beyond: Int = 0): List<String> = lines(all, beyond).map {
        when (val one = it.listed) {
            is Listed.Day -> "${one.day}"
            is Listed.Line -> one.events.joinToString(", ", "[", "]") { event -> event.title.orEmpty() }
            is Listed.Planned -> one.event.title.orEmpty()
            is Listed.Others -> "+${one.count} ${it.lies}"
        }
    }

    @Test
    fun `a full day has its line over its first, which is the first with its hours, and tomorrow its own`() {
        Full().run {
            assertEquals(
                listOf(
                    "[Compleanno di Giulia, Convegno a Milano]", "Analisi dei requisiti", "Spesa al mercato", "Riunione di reparto", "Piscina",
                    "Telefonata alla nonna", "Cena con Paolo", "2026-12-29", "[Giornata ecologica, Compleanno di Matteo, Convegno a Milano]",
                    "Passeggiata col cane", "Colazione con Marta",
                ),
                agenda.titles(),
            )
            // At 10:45 the analysis is over, and the market is the first: the line stays over it.
            assertEquals(listOf("[Compleanno di Giulia, Convegno a Milano]", "Spesa al mercato"), known(at("2026-12-28T10:45"), giulia, convention, analysis, market).titles())
            // Where nothing with its hours is left today, today is as it was: what is all day a row of its own, by time. Tomorrow has
            // a first, and the convention is in its line again.
            assertEquals(
                listOf("Convegno a Milano", "Compleanno di Giulia", "2026-12-29", "[Convegno a Milano]", "Passeggiata col cane"),
                known(at("2026-12-28T23:00"), giulia, convention, walk).titles(),
            )
        }
    }

    @Test
    fun `each size lays out the full day as it was drawn, at 100 and at 200 percent`() {
        Full().run {
            val line = "[Compleanno di Giulia, Convegno a Milano]"
            // 4×2: the line on the line of «LUNEDÌ», three, and «Altri 3 oggi» under the number; with larger letters over what comes.
            assertEquals(listOf(line, "Analisi dei requisiti", "Spesa al mercato", "Riunione di reparto", "+3 Number"), size("4x2", bare).shows(all))
            assertEquals(size("4x2", bare).today, size("4x2", bare).lineBase(0f), 0.001f)
            assertEquals(listOf(line, "Analisi dei requisiti", "+5 Row"), size("4x2", twice).shows(all))
            // 4×4: the line and all six; tomorrow has no room. Larger: four, and in the place of the fifth how many others.
            assertEquals(listOf(line, "Analisi dei requisiti", "Spesa al mercato", "Riunione di reparto", "Piscina", "Telefonata alla nonna", "Cena con Paolo"), size("4x4", bare).shows(all))
            assertEquals(listOf(line, "Analisi dei requisiti", "Spesa al mercato", "Riunione di reparto", "Piscina", "+2 Row"), size("4x4", twice).shows(all))
            // 2×2: the line, two, and how many others under them; larger, the first.
            assertEquals(listOf(line, "Analisi dei requisiti", "Spesa al mercato", "+4 Row"), size("2x2", bare).shows(all))
            assertEquals(listOf(line, "Analisi dei requisiti", "+5 Row"), size("2x2", twice).shows(all))
            // 2×1: the line over the first; larger, the first alone. How many others only TalkBack says.
            assertEquals(listOf(line, "Analisi dei requisiti"), size("2x1", bare).shows(all))
            assertEquals(listOf("Analisi dei requisiti"), size("2x1", twice).shows(all))
            // 1×2: under the number the first, «Fino» over its hour, and its title; larger, two hours and no title.
            size("1x2", bare).run {
                assertEquals(Form.Day, form)
                val blocks = dayBlocks(all)
                assertEquals(listOf(analysis), blocks.map { it.planned.event })
                assertTrue(blocks[0].until && blocks[0].titled)
                assertTrue("not half empty", blocks[0].top + blocks[0].high > high * 0.8f)
                assertEquals(18.8f, blocks[0].hour, 0.01f)
            }
            size("1x2", twice).run {
                val blocks = dayBlocks(all)
                assertEquals(listOf(analysis, market), blocks.map { it.planned.event })
                assertEquals(listOf(true, false), blocks.map { it.until })
                assertTrue(blocks.none { it.titled })
                assertTrue(blocks.last().top + blocks.last().high <= high + 0.5f)
                assertEquals(listOf("Analisi dei requisiti", "Spesa al mercato"), shows(all))
            }
            // Never one of another day there: it would want the name of that day.
            assertTrue(size("1x2", bare).dayBlocks(known(monday, walk).listed()).isEmpty())
        }
    }

    /**
     * Today's line gives way to its first and to how many others: with letters twice as large a 4×2 at the bottom of a screen 320 dp
     * wide had the line and nothing under it, and today looked empty; a low Wide had the line and its first, and nothing said that
     * five more were today.
     */
    @Test
    fun `the line of today gives way to its first and to how many others, which TalkBack says all the same`() {
        val four = known(now, allDay("2026-12-23", title = "Compleanno di Giulia"), timed("2026-12-23T12:30", "2026-12-23T13:00"),
            timed("2026-12-23T18:30", "2026-12-23T19:30", "Palestra"), timed("2026-12-23T20:30", "2026-12-23T22:30", "Cena"))
        val listed = four.listed()
        val low = AgendaLayout(253f, 132f, twice)
        assertEquals(Form.Narrow, low.form)
        assertEquals(listOf("Dentista", "+2 Today"), low.shows(listed))
        assertEquals("Mercoledì 23. Tutto il giorno: Compleanno di Giulia. Dentista, dalle 12:30 alle 13:00. Altri 2 oggi.", four.told(low.lines(listed), italian, "Niente", italianOthers, italianLine))
        // A little higher, both, as it was drawn.
        assertEquals(listOf("[Compleanno di Giulia]", "Dentista", "+2 Today"), AgendaLayout(253f, 140f, twice).shows(listed))
        Full().run {
            val line = "[Compleanno di Giulia, Convegno a Milano]"
            // A Wide two rows high: «Altri 5 oggi» under the first, and the line only where all three have room.
            assertEquals(listOf("Analisi dei requisiti", "+5 Row"), AgendaLayout(400f, 100f, bare).shows(all))
            assertEquals(listOf(line, "Analisi dei requisiti", "+5 Row"), AgendaLayout(400f, 110f, bare).shows(all))
            // Where neither says how many, the line stays over the first, as in a line, and TalkBack says how many.
            assertEquals(listOf(line, "Analisi dei requisiti"), AgendaLayout(400f, 100f, twice).shows(all))
            // At every height, with each size of the letters: today's first is there wherever it has room alone, and how many
            // others wherever that is said without the line.
            for (letters in listOf(bare, 1.3f, twice)) for (wide in listOf(253f, 400f)) for (quarter in 200..800) {
                val layout = AgendaLayout(wide, quarter / 4f, letters)
                if (layout.form != Form.Wide && layout.form != Form.Narrow) continue
                val with = layout.shows(all)
                val without = layout.shows(all.drop(1))
                val at = "${layout.form} ${layout.high} at $letters: $with, without the line $without"
                if ("Analisi dei requisiti" in without) assertTrue(at, "Analisi dei requisiti" in with)
                if (without.any { it.startsWith("+") }) assertTrue(at, with.any { it.startsWith("+") })
            }
        }
    }

    /** Of what goes on from another day: the shift of the night until 06:00, a seminar of 33 hours until 18:00 of its second day. */
    @Test
    fun `at three in the night the shift is the first of today, and the seminar of two days is in the line of its second`() {
        val shift = timed("2026-12-29T22:00", "2026-12-30T06:00", "Turno di notte")
        val seminar = timed("2026-12-29T09:00", "2026-12-30T18:00", "Seminario a Bologna Fiere")
        val stairs = timed("2026-12-30T19:00", "2026-12-30T20:00", "Pulizie scale")
        val night = known(at("2026-12-30T03:00"), shift, seminar, stairs)
        assertEquals(listOf("[Seminario a Bologna Fiere]", "Turno di notte", "Pulizie scale"), night.titles())
        assertEquals("Mercoledì 30. Tutto il giorno: Seminario a Bologna Fiere. Turno di notte, fino alle 06:00. Pulizie scale, dalle 19:00 alle 20:00.", night.told(AgendaLayout(345.4f, 430.8f, bare).lines(night.listed()), italian, "Niente", italianOthers, italianLine))
        // From Tuesday morning, before it begins, it is the first of tomorrow at 09:00; on Tuesday evening in the line of today and,
        // until 18:00, in that of Wednesday.
        assertEquals(listOf("Turno di notte", "2026-12-30", "Pulizie scale"), known(at("2026-12-29T10:00"), shift, stairs).titles())
        assertEquals(listOf("2026-12-29", "Seminario a Bologna Fiere", "Turno di notte"), known(at("2026-12-28T10:00"), shift, seminar).titles())
        assertEquals(
            listOf("[Seminario a Bologna Fiere]", "Turno di notte", "2026-12-30", "[Seminario a Bologna Fiere]", "Pulizie scale"),
            known(at("2026-12-29T20:00"), shift, seminar, stairs).titles(),
        )
    }

    @Test
    fun `how many of today are not seen counts those beyond the first sixty, read at the same time`() {
        val many = List(100) { timed("2026-12-23T%02d:%02d".format(10 + it / 12, it % 12 * 5), "2026-12-23T%02d:%02d".format(10 + it / 12, it % 12 * 5 + 4), "Turno $it") }
        val tomorrow = List(10) { timed("2026-12-24T%02d:00".format(8 + it), "2026-12-24T%02d:30".format(8 + it), "Domani $it") }
        val kept = agendaOf(many + tomorrow, now, rome, hours24 = true)
        assertEquals(AGENDA_MOST, kept.events.size)
        assertEquals(40, kept.beyond)
        assertEquals(listOf("Turno 0", "Turno 1", "Turno 2", "+97 Row"), AgendaLayout(345.4f, 199f, bare).shows(kept.listed(), kept.beyond))
        // As it is drawn, so TalkBack says it; and where it isn't drawn, at the end all the same.
        val strip = AgendaLayout(157.7f, 85.2f, bare)
        assertEquals("Mercoledì 23. Turno 0, dalle 10:00 alle 10:04. Altri 99 oggi.", kept.told(strip.lines(kept.listed(), kept.beyond), italian, "Niente", italianOthers, italianLine))
        // Read again with one more of today beyond them, it is drawn again.
        assertFalse(kept.sameAs(agendaOf(many + timed("2026-12-23T23:00", "2026-12-23T23:30", "Ultimo") + tomorrow, now + 1_000, rome, hours24 = true)))
        assertTrue(kept.sameAs(agendaOf(many + tomorrow, now + 1_000, rome, hours24 = true)))
        // With no more than sixty nothing is beyond.
        assertEquals(0, agendaOf(many.take(60), now, rome, hours24 = true).beyond)
    }

    @Test
    fun `TalkBack says the line after the day, also where it has no room, and how many others where they are not written`() {
        Full().run {
            val giuliaAndMilan = "Tutto il giorno: Compleanno di Giulia, Convegno a Milano"
            assertEquals(
                "Lunedì 28. $giuliaAndMilan. Analisi dei requisiti, fino alle 10:45. Spesa al mercato, dalle 11:00 alle 11:45. Riunione di reparto, dalle 15:00 alle 16:00. Altri 3 oggi.",
                agenda.told(size("4x2", bare).lines(all), italian, "Niente", italianOthers, italianLine),
            )
            assertEquals("Lunedì 28. $giuliaAndMilan. Analisi dei requisiti, fino alle 10:45. Altri 5 oggi.", agenda.told(size("2x1", twice).lines(all), italian, "Niente", italianOthers, italianLine))
            assertEquals(
                "Lunedì 28. $giuliaAndMilan. Analisi dei requisiti, fino alle 10:45. Spesa al mercato, dalle 11:00 alle 11:45. Altri 4 oggi.",
                agenda.told(size("1x2", twice).lines(all), italian, "Niente", italianOthers, italianLine),
            )
            // Tomorrow: its name, its line, then its own.
            val tall = AgendaLayout(345.4f, 700f, bare)
            assertTrue(agenda.told(tall.lines(all), italian, "Niente", italianOthers, italianLine).endsWith(
                "Cena con Paolo, dalle 20:30 alle 22:30. Domani. Tutto il giorno: Giornata ecologica, Compleanno di Matteo, Convegno a Milano. " +
                    "Passeggiata col cane, dalle 07:15 alle 07:45. Colazione con Marta, dalle 08:00 alle 08:30.",
            ))
        }
    }

    @Test
    fun `a finger on the line opens the calendar, also with one in it, which is less than a finger high, and the first under it its own`() {
        Full().run {
            val layout = size("4x2", bare)
            val lines = layout.lines(all)
            assertNull(layout.at(Offset(200f, 10f), lines))
            assertEquals(analysis, layout.at(Offset(200f, 40f), lines))
            val alone = known(monday, giulia, analysis)
            val one = layout.lines(alone.listed())
            assertTrue(layout.day < 48f)
            assertNull(layout.at(Offset(200f, 10f), one))
            assertNull(layout.at(Offset(200f, layout.day - (layout.pitch - layout.row) / 2 - 0.5f), one))
            assertEquals(analysis, layout.at(Offset(200f, layout.day - (layout.pitch - layout.row) / 2 + 0.5f), one))
            assertEquals(analysis, layout.at(Offset(200f, 40f), one))
            // Under the number, on its first event, a finger opens it: as on a row.
            val day = size("1x2", bare)
            val block = day.dayBlocks(all).single()
            assertEquals(analysis, day.at(Offset(30f, block.top + 10f), day.lines(all)))
            assertNull(day.at(Offset(30f, 20f), day.lines(all)))
        }
    }

    /** What is in the calendar is of who has it: none of these files writes it anywhere, nor says it to another app. */
    @Test
    fun `nothing of an event is written anywhere, nor goes to another app`() {
        val code = listOf("Agenda.kt", "AgendaPart.kt", "AgendaSource.kt").map { File("src/main/java/io/github/sirionero/myglass/widget/$it") }
        assertTrue(code.all { it.exists() })
        val words = Regex("""\bLog\.|SharedPreferences|getPreferences|\bstore\b|openFile|\bFile\(|Clipboard|@Serializable|saveable|sendBroadcast|putExtra|\bprint""")
        for (file in code) for ((at, line) in file.readLines().withIndex()) assertNull("${file.name}:${at + 1}: $line", words.find(line)?.value)
    }
}
