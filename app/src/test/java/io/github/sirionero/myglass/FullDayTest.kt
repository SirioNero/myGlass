package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.DayWord
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Every
import io.github.sirionero.myglass.events.Said
import io.github.sirionero.myglass.events.byDays
import io.github.sirionero.myglass.events.byTime
import io.github.sirionero.myglass.events.everyOf
import io.github.sirionero.myglass.events.fills
import io.github.sirionero.myglass.events.firstByTime
import io.github.sirionero.myglass.events.fullDay
import io.github.sirionero.myglass.events.going
import io.github.sirionero.myglass.events.isOn
import io.github.sirionero.myglass.events.long
import io.github.sirionero.myglass.events.nextChange
import io.github.sirionero.myglass.events.ofDay
import io.github.sirionero.myglass.events.said
import io.github.sirionero.myglass.events.saidInDay
import io.github.sirionero.myglass.events.timesOf
import io.github.sirionero.myglass.events.wholeNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The full days (design-full-days.md, 1): which is the first of a day, what is in its line «Tutto il giorno» and in what order, and
 * how that goes with what begins or ends that day, with a night, with a seminar of 33 hours and with the clocks that change. Monday
 * 28 December 2026 in Rome, at 10:41, as in the drawings. Nobody here is anybody.
 */
class FullDayTest {
    private val rome = ZoneId.of("Europe/Rome")

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(rome).toInstant().toEpochMilli()
    private fun day(text: String): LocalDate = LocalDate.parse(text)
    private fun utcMidnight(day: LocalDate): Long = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private var ids = 0L

    private fun timed(title: String, begin: String, end: String) = (++ids).let { Event(it, it, at(begin), at(end), false, title, null, null, null) }

    private fun allDay(title: String, first: String, last: String = first) =
        (++ids).let { Event(it, it, utcMidnight(day(first)), utcMidnight(day(last)) + DAY, true, title, null, null, null) }

    private val now = at("2026-12-28T10:41")
    private val today = day("2026-12-28")
    private val tomorrow = day("2026-12-29")

    private val convention = allDay("Convegno a Milano", "2026-12-27", "2026-12-30")
    private val giulia = allDay("Compleanno di Giulia", "2026-12-28")
    private val analysis = timed("Analisi dei requisiti", "2026-12-28T09:15", "2026-12-28T10:45")
    private val market = timed("Spesa al mercato", "2026-12-28T11:00", "2026-12-28T11:45")
    private val meeting = timed("Riunione di reparto", "2026-12-28T15:00", "2026-12-28T16:00")
    private val ecology = allDay("Giornata ecologica", "2026-12-29")
    private val matteo = allDay("Compleanno di Matteo", "2026-12-29")
    private val walk = timed("Passeggiata col cane", "2026-12-29T07:15", "2026-12-29T07:45")
    private val breakfast = timed("Colazione con Marta", "2026-12-29T08:00", "2026-12-29T08:30")
    private val week = listOf(convention, giulia, analysis, market, meeting, ecology, matteo, walk, breakfast)

    private fun List<Event>.full(day: LocalDate, at: Long = now) = ofDay(day, at, rome).fullDay(day, at, rome)

    @Test
    fun `the first of a day is the first with its hours that is not over, and not what lasts all of it`() {
        val monday = week.full(today)
        assertEquals(analysis, monday.first)
        // At 10:45 the analysis is over: the market is the first.
        assertEquals(market, week.full(today, at("2026-12-28T10:45")).first)
        // «domani» of the 29th: the walk, not the convention that goes on.
        val tuesday = week.full(tomorrow)
        assertEquals(walk, tuesday.first)
        assertFalse(convention == tuesday.first)
    }

    @Test
    fun `in the line, what is all day and what began on another day and goes on, those of one day first, then who ends first`() {
        assertEquals(listOf(giulia, convention), week.full(today).line)
        assertEquals(listOf(ecology, matteo, convention), week.full(tomorrow).line)
        // Those of one day by time, then by their ids; those of more days, who ends first first, whatever their ids say.
        val longer = allDay("Ferie", "2026-12-26", "2027-01-06")
        val shorter = allDay("Mostra in centro", "2026-12-20", "2026-12-29")
        assertEquals(listOf(giulia, shorter, convention, longer), (week + longer + shorter).full(today).line)
        // The line has the colour of its first: the first that is there.
        assertEquals(giulia, week.full(today).line.first())
        assertTrue(giulia in week.full(today))
        assertFalse(analysis in week.full(today))
    }

    @Test
    fun `with no first there is no line, and the day is as it was`() {
        // Only what is all day.
        val none = listOf(convention, giulia).full(today)
        assertNull(none.first)
        assertEquals(emptyList<Event>(), none.line)
        // At night, when all with their hours are over.
        val late = week.full(today, at("2026-12-28T23:00"))
        assertNull(late.first)
        assertEquals(emptyList<Event>(), late.line)
    }

    @Test
    fun `what is over is in neither, and the line changes by itself as one begins or ends`() {
        val evening = at("2026-12-28T16:30")
        assertNull(week.full(today, evening).first)
        val dinner = timed("Cena con Paolo", "2026-12-28T20:30", "2026-12-28T22:30")
        assertEquals(dinner, (week + dinner).full(today, evening).first)
        assertEquals(listOf(giulia, convention), (week + dinner).full(today, evening).line)
        // What changes it is what nextChange gives: the end of the analysis, then the beginning of the market.
        assertEquals(at("2026-12-28T10:45"), week.nextChange(now, rome))
        assertEquals(at("2026-12-28T11:00"), week.nextChange(at("2026-12-28T10:45"), rome))
    }

    @Test
    fun `on more days, it begins today at 15 as one with its hours, and is in the line from then`() {
        val trip = timed("Trasferta a Torino", "2026-12-28T15:00", "2026-12-30T12:00")
        val events = listOf(giulia, trip)
        assertTrue(trip.long(rome))
        val before = events.full(today)
        assertEquals(trip, before.first)
        assertEquals(listOf(giulia), before.line)
        // As the first it says when it begins, «Dalle 15:00»: under the name of the day that is all.
        assertEquals(Said.From(DayWord.Today, trip.begin), trip.saidInDay(today, now, rome))
        // From the moment it begins, which is when what is shown changes.
        val after = (events + timed("Cena", "2026-12-28T20:30", "2026-12-28T22:00")).full(today, at("2026-12-28T15:00"))
        assertEquals(listOf(giulia, trip), after.line)
        assertEquals(trip.begin, events.nextChange(at("2026-12-28T14:30"), rome))
        // Tomorrow it is in the line from the morning.
        assertEquals(listOf(trip), (events + walk).full(tomorrow).line)
    }

    @Test
    fun `on more days, it ends today at 15, in the line until then, which it says, and then over`() {
        val fair = timed("Fiera del libro", "2026-12-26T09:00", "2026-12-28T15:00")
        val events = listOf(fair, market, meeting)
        assertTrue(fair in events.full(today))
        assertEquals(Said.Now(fair.end), fair.saidInDay(today, now, rome))
        val after = events.full(today, at("2026-12-28T15:00"))
        assertFalse(fair in after)
        assertEquals(meeting, after.first)
        // What is all day and ends today is all of today.
        assertEquals(Said.AllDay(DayWord.Today), allDay("Vacanza", "2026-12-24", "2026-12-28").saidInDay(today, now, rome))
        // The others as they are said anywhere else.
        assertEquals(market.saidInDay(today, now, rome), Said.Hours(DayWord.Today, market.begin, market.end))
        assertEquals(Said.Until(DayWord.Weekday(day("2026-12-30"))), convention.saidInDay(today, now, rome))
        // Under a day of its own after today, as on it: tomorrow until Wednesday, and on Wednesday, its last, all of it.
        assertEquals(Said.Until(DayWord.Weekday(day("2026-12-30"))), convention.saidInDay(tomorrow, now, rome))
        assertEquals(Said.AllDay(DayWord.Weekday(day("2026-12-30"))), convention.saidInDay(day("2026-12-30"), now, rome))
    }

    @Test
    fun `a night shift is of its evening, and the next morning the first of today, never in the line`() {
        val shift = timed("Turno di notte", "2026-12-29T22:00", "2026-12-30T06:00")
        assertFalse(shift.long(rome))
        assertFalse(shift.fills(day("2026-12-30"), rome))
        val tuesday = listOf(shift).full(tomorrow)
        assertEquals(shift, tuesday.first)
        assertEquals(emptyList<Event>(), tuesday.line)
        val night = at("2026-12-30T03:00")
        val stairs = timed("Pulizie scale", "2026-12-30T19:00", "2026-12-30T20:00")
        val wednesday = listOf(shift, convention, stairs).full(day("2026-12-30"), night)
        assertEquals(shift, wednesday.first)
        assertEquals(listOf(convention), wednesday.line)
        // So «impegni» and the widget have it at 03:00, by days: among those of today, though it began yesterday, and the first.
        val days = listOf(shift, convention, stairs).byTime(rome).byDays(day("2026-12-30"), night, rome)
        assertEquals(listOf(day("2026-12-30")), days.map { it.day })
        assertEquals(shift, days[0].first)
        assertEquals(listOf(shift, stairs), days[0].own)
        assertEquals(listOf(convention), days[0].line)
        // Once it is over, at 06:00, it is of yesterday only.
        assertEquals(listOf(stairs), listOf(shift, convention, stairs).byTime(rome).byDays(day("2026-12-30"), at("2026-12-30T06:00"), rome).single().own)
    }

    @Test
    fun `a seminar of 33 hours is in the line on Tuesday from its beginning, and on Wednesday until its end`() {
        val seminar = timed("Seminario a Bologna Fiere", "2026-12-29T09:00", "2026-12-30T18:00")
        assertTrue(seminar.long(rome))
        val cinema = timed("Cinema", "2026-12-30T21:00", "2026-12-30T23:00")
        val walks = listOf(seminar, walk, timed("Cena", "2026-12-29T20:00", "2026-12-29T22:00"), cinema)
        // From Monday, «domani»: at 09:00, one with its hours.
        assertEquals(listOf(walk, seminar), walks.ofDay(tomorrow, now, rome).byTime(rome).take(2))
        assertFalse(seminar in walks.full(tomorrow))
        // On Tuesday from 09:00 in the line, until tomorrow: «Fino alle 18:00» read as today.
        val tuesday = at("2026-12-29T10:00")
        assertTrue(seminar in walks.full(tomorrow, at("2026-12-29T09:00")))
        assertEquals(Said.Until(DayWord.Tomorrow), seminar.saidInDay(tomorrow, tuesday, rome))
        // Found by its words, as anywhere else: on Tuesday until tomorrow too, and not «Adesso, fino alle 18:00», which are those of
        // Wednesday; on Wednesday until its hour. A shift of the night, shorter than a day, is still until its hour of tomorrow.
        assertEquals(Said.Until(DayWord.Tomorrow), seminar.said(tuesday, rome))
        assertEquals(Said.Now(seminar.end), seminar.said(at("2026-12-30T10:00"), rome))
        val shift = timed("Turno di notte", "2026-12-29T22:00", "2026-12-30T06:00")
        assertEquals(Said.Now(shift.end), shift.said(at("2026-12-29T23:00"), rome))
        // On Wednesday until 18:00 in its line, also for who looks from before, which says until when; then over.
        val wednesday = day("2026-12-30")
        assertTrue(seminar.fills(wednesday, rome))
        assertTrue(seminar in walks.full(wednesday))
        assertTrue(seminar in walks.full(wednesday, tuesday))
        assertTrue(seminar in walks.full(wednesday, at("2026-12-30T10:00")))
        assertEquals(Said.Now(seminar.end), seminar.saidInDay(wednesday, now, rome))
        assertEquals(Said.Now(seminar.end), seminar.saidInDay(wednesday, at("2026-12-30T10:00"), rome))
        assertFalse(seminar in walks.full(wednesday, at("2026-12-30T18:00")))
        // By days, from Monday: on Tuesday at 09:00 one of its own, on Wednesday in the line over the cinema.
        val days = walks.byTime(rome).byDays(today, now, rome)
        assertEquals(listOf(tomorrow, wednesday), days.map { it.day })
        assertTrue(seminar in days[0].own)
        assertEquals(listOf(seminar), days[1].line)
        assertEquals(listOf(cinema), days[1].own)
        // On Wednesday morning, by days of today.
        assertEquals(listOf(seminar), walks.byTime(rome).byDays(wednesday, at("2026-12-30T10:00"), rome).single().line)
    }

    @Test
    fun `when the clocks go back, 02 45 of summer time comes before 02 15 of winter time`() {
        val autumn = day("2027-10-31")
        val summer = (++ids).let { Event(it, it, OffsetDateTime.parse("2027-10-31T02:45+02:00").toInstant().toEpochMilli(), OffsetDateTime.parse("2027-10-31T02:55+02:00").toInstant().toEpochMilli(), false, "Prima", null, null, null) }
        val winter = (++ids).let { Event(it, it, OffsetDateTime.parse("2027-10-31T02:15+01:00").toInstant().toEpochMilli(), OffsetDateTime.parse("2027-10-31T02:25+01:00").toInstant().toEpochMilli(), false, "Dopo", null, null, null) }
        val late = timed("Ultima", "2027-10-31T23:30", "2027-10-31T23:50")
        val night = OffsetDateTime.parse("2027-10-31T01:00+02:00").toInstant().toEpochMilli()
        val sunday = listOf(late, winter, summer, allDay("Ora solare", "2027-10-31"))
        assertEquals(listOf(summer, winter, late), sunday.ofDay(autumn, night, rome).filter { !it.allDay }.byTime(rome))
        assertEquals(summer, sunday.full(autumn, night).first)
        // Its 25 hours are all of it: at 23:00 the last one is still of the day, the line with it.
        val evening = at("2027-10-31T23:00")
        assertEquals(late, sunday.full(autumn, evening).first)
        assertEquals(1, sunday.full(autumn, evening).line.size)
    }

    @Test
    fun `when the clocks go forward the day has 23 hours and keeps its event`() {
        val spring = day("2027-03-28")
        val birthday = allDay("Compleanno di Luca", "2027-03-28")
        val party = timed("Festa", "2027-03-28T22:00", "2027-03-28T23:45")
        val after = timed("Colazione", "2027-03-29T00:30", "2027-03-29T01:00")
        val events = listOf(birthday, party, after)
        assertEquals(DAY - 3_600_000, at("2027-03-29T00:00") - at("2027-03-28T00:00"))
        // At 23:00 the birthday is still of it, in its line over the party; what is after midnight is not of it.
        val evening = at("2027-03-28T23:00")
        val full = events.full(spring, evening)
        assertEquals(party, full.first)
        assertEquals(listOf(birthday), full.line)
        assertFalse(after.isOn(spring, rome))
        assertFalse(birthday.isOn(day("2027-03-29"), rome))
    }

    @Test
    fun `every week and every two weeks, only as the rule of the calendar says it`() {
        assertEquals(Every.Week, everyOf("FREQ=WEEKLY;INTERVAL=2;BYDAY=TU"))
        assertEquals(2, timesOf("FREQ=WEEKLY;INTERVAL=2;BYDAY=TU"))
        assertEquals(1, timesOf("FREQ=WEEKLY"))
        assertEquals(3, timesOf("FREQ=MONTHLY;INTERVAL=3"))
        // What is not understood says only that it repeats, and how many times means nothing there.
        assertEquals(Every.Other, everyOf("FREQ=WEEKLY;INTERVAL=0"))
        assertEquals(Every.Other, everyOf("FREQ=WEEKLY;INTERVAL=two"))
        assertEquals(1, timesOf("FREQ=HOURLY;INTERVAL=2"))
        assertEquals(1, timesOf(null))
    }

    @Test
    fun `in a line of the widget, names whole as many as have room, then how many are not there, and the first cut if it must`() {
        val names = listOf("Compleanno di Giulia", "Convegno a Milano", "Giornata ecologica")
        // Room for 30 letters, a name and its «+N» as they are written.
        fun room(letters: Int) = { whole: Int, left: Int -> names.take(whole).joinToString(", ").length + (if (left > 0) " +$left".length else 0) <= letters }
        assertEquals(3, wholeNames(names, room(80)))
        assertEquals(2, wholeNames(names, room(45)))
        assertEquals(1, wholeNames(names, room(30)))
        // Not even the first with its «+2»: the first, which is cut.
        assertEquals(1, wholeNames(names, room(10)))
        assertEquals(0, wholeNames(emptyList(), room(10)))
    }

    /**
     * A day by its moments alone, before its days are worked out, and the first sixty by when they begin alone: what they give is
     * what the long way gave, every day of two weeks and on the clocks furthest from UTC, with what is all day, what goes past
     * midnight, what ends as it begins or before, and many that begin together.
     */
    @Test
    fun `the short ways give what the long ones gave, on any clock`() {
        val random = java.util.Random(28)
        val first = day("2026-12-21")
        val all = buildList {
            for (n in 0 until 400) {
                val on = first.plusDays(random.nextInt(14).toLong())
                val begin = utcMidnight(on) + random.nextInt(48) * 30 * 60_000L - 12 * 3_600_000L
                when (random.nextInt(6)) {
                    0 -> add(allDay("Tutto $n", "$on", "${on.plusDays(random.nextInt(3).toLong())}"))
                    1 -> add(Event(++ids, ids, begin, begin - random.nextInt(2) * 60_000L, false, "Niente $n", null, null, null))
                    else -> add(Event(++ids, ids, begin, begin + (1 + random.nextInt(60)) * 30 * 60_000L, false, "Con le ore $n", null, null, null))
                }
            }
        }.shuffled(random)
        for (zone in listOf(rome, ZoneId.of("Pacific/Kiritimati"), ZoneId.of("Pacific/Pago_Pago"), ZoneOffset.UTC)) {
            for (n in 0 until 14) {
                val day = first.plusDays(n.toLong())
                for (now in listOf(day.atStartOfDay(zone).toInstant().toEpochMilli() + 10 * 3_600_000L, at("2026-12-28T10:41"))) {
                    val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
                    val long = all.filter { it.fills(day, zone) || day == today && it.going(now, zone) }
                    assertEquals("$zone $day", long, all.ofDay(day, now, zone))
                }
            }
            for (most in listOf(0, 1, 60, 399, 400, 500)) assertEquals("$zone $most", all.byTime(zone).take(most), all.firstByTime(zone, most))
        }
    }
}
