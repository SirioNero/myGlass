package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.CANCELLED
import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.DECLINED
import io.github.sirionero.myglass.events.DayWord
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Every
import io.github.sirionero.myglass.events.Reading
import io.github.sirionero.myglass.events.Said
import io.github.sirionero.myglass.events.ahead
import io.github.sirionero.myglass.events.asked
import io.github.sirionero.myglass.events.between
import io.github.sirionero.myglass.events.byTime
import io.github.sirionero.myglass.events.counts
import io.github.sirionero.myglass.events.dayWord
import io.github.sirionero.myglass.events.everyOf
import io.github.sirionero.myglass.events.firstDay
import io.github.sirionero.myglass.events.from
import io.github.sirionero.myglass.events.going
import io.github.sirionero.myglass.events.isOn
import io.github.sirionero.myglass.events.keeperOf
import io.github.sirionero.myglass.events.lastDay
import io.github.sirionero.myglass.events.nextChange
import io.github.sirionero.myglass.events.nextFirst
import io.github.sirionero.myglass.events.onMoreDays
import io.github.sirionero.myglass.events.once
import io.github.sirionero.myglass.events.reading
import io.github.sirionero.myglass.events.said
import io.github.sirionero.myglass.events.startOf
import io.github.sirionero.myglass.events.until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.random.Random

/** The calendar as myGlass reads it: on which days an event is, which count, in what order, and when that changes. Nobody here is anybody. */
class EventsTest {
    private val rome = ZoneId.of("Europe/Rome")
    private val newYork = ZoneId.of("America/New_York")

    private fun at(text: String, zone: ZoneId): Long = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private fun day(text: String): LocalDate = LocalDate.parse(text)
    private fun utcMidnight(text: String): Long = day(text).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private var ids = 0L

    private fun timed(begin: Long, end: Long, title: String = "Dentista", series: Long? = null) =
        (++ids).let { Event(it, series ?: it, begin, end, false, title, null, null, if (series != null) Every.Week else null) }

    /** All day, as Android writes it: from the midnight of the first day in UTC to that of the day after the last one. */
    private fun allDay(first: String, last: String = first, title: String = "Compleanno") =
        (++ids).let { Event(it, it, utcMidnight(first), utcMidnight(last) + DAY, true, title, null, null, null) }

    @Test
    fun `one that is all day is on the date its calendar wrote, in Rome and in New York`() {
        val birthday = allDay("2026-12-25")
        for (zone in listOf(rome, newYork, ZoneOffset.UTC, ZoneId.of("Pacific/Kiritimati"), ZoneId.of("Pacific/Pago_Pago"))) {
            assertEquals("$zone", day("2026-12-25"), birthday.firstDay(zone))
            assertEquals("$zone", day("2026-12-25"), birthday.lastDay(zone))
            assertTrue("$zone", birthday.isOn(day("2026-12-25"), zone))
            assertFalse("$zone", birthday.isOn(day("2026-12-24"), zone))
            assertFalse("$zone", birthday.isOn(day("2026-12-26"), zone))
        }
        // On the clock of the phone it is from its midnight to the next one, there: not from that of Greenwich.
        assertEquals(at("2026-12-25T00:00", rome), birthday.from(rome))
        assertEquals(at("2026-12-26T00:00", rome), birthday.until(rome))
        assertEquals(at("2026-12-25T00:00", newYork), birthday.from(newYork))
        assertEquals(at("2026-12-26T00:00", newYork), birthday.until(newYork))
        // In New York at nine in the evening of the 25th it is still going on, though in UTC it is the 26th.
        assertTrue(birthday.going(at("2026-12-25T21:00", newYork), newYork))
        // In Rome at half past eleven in the evening of the 24th it has not begun, though in UTC it has.
        assertFalse(birthday.going(at("2026-12-24T23:30", rome), rome))
    }

    @Test
    fun `one of more days is on each of them, and what ends at midnight ends the day before`() {
        val holidays = allDay("2026-12-24", "2026-12-27")
        assertEquals(day("2026-12-24"), holidays.firstDay(rome))
        assertEquals(day("2026-12-27"), holidays.lastDay(rome))
        for (date in listOf("2026-12-24", "2026-12-25", "2026-12-26", "2026-12-27")) assertTrue(date, holidays.isOn(day(date), newYork))
        assertFalse(holidays.isOn(day("2026-12-28"), newYork))
        val night = timed(at("2026-12-24T20:00", rome), at("2026-12-26T10:00", rome))
        assertEquals(day("2026-12-24"), night.firstDay(rome))
        assertEquals(day("2026-12-26"), night.lastDay(rome))
        assertTrue(night.isOn(day("2026-12-25"), rome))
        // In New York the same moments are another afternoon and another dawn.
        assertEquals(day("2026-12-24"), night.firstDay(newYork))
        assertEquals(day("2026-12-26"), night.lastDay(newYork))
        val dinner = timed(at("2026-12-24T20:00", rome), at("2026-12-25T00:00", rome))
        assertEquals(day("2026-12-24"), dinner.lastDay(rome))
        // One that ends as it begins, or before because somebody wrote it so, is on its day.
        val moment = timed(at("2026-12-24T09:00", rome), at("2026-12-24T09:00", rome))
        val wrong = timed(at("2026-12-24T09:00", rome), at("2026-12-23T09:00", rome))
        for (one in listOf(moment, wrong)) {
            assertEquals(day("2026-12-24"), one.lastDay(rome))
            assertTrue(one.until(rome) >= one.from(rome))
        }
    }

    @Test
    fun `an evening that goes on into the night is of the day it begins on, and one on more days of each of them`() {
        // A flight and a night shift, as the dinner of the last evening of the year: of their first day, and of no other.
        val flight = timed(at("2026-12-31T23:50", rome), at("2027-01-01T06:30", rome))
        val shift = timed(at("2026-12-28T22:00", rome), at("2026-12-29T06:00", rome))
        val dinner = timed(at("2026-12-31T20:30", rome), at("2027-01-01T02:00", rome))
        for (one in listOf(flight, shift, dinner)) {
            assertEquals("$one", one.firstDay(rome).plusDays(1), one.lastDay(rome))
            assertFalse("$one", one.onMoreDays(rome))
            assertTrue("$one", one.isOn(one.firstDay(rome), rome))
            assertFalse("$one", one.isOn(one.lastDay(rome), rome))
            assertFalse("$one", one.isOn(one.firstDay(rome).minusDays(1), rome))
        }
        // In New York the same shift is an afternoon that ends at midnight: of that one day.
        assertEquals(shift.firstDay(newYork), shift.lastDay(newYork))
        assertTrue(shift.isOn(day("2026-12-28"), newYork))
        // Three days of a congress, with hours, and holidays all day, also of two days only: of each of them, and of no other.
        val congress = timed(at("2027-01-04T09:00", rome), at("2027-01-06T18:00", rome))
        val holidays = allDay("2027-01-02", "2027-01-06")
        val weekend = allDay("2027-01-02", "2027-01-03")
        // With hours, on three days even by an hour.
        val late = timed(at("2026-12-30T23:00", rome), at("2027-01-01T01:00", rome))
        for (one in listOf(congress, holidays, weekend, late)) {
            assertTrue("$one", one.onMoreDays(rome))
            val days = generateSequence(one.firstDay(rome)) { it.plusDays(1) }.takeWhile { !it.isAfter(one.lastDay(rome)) }.toList()
            assertTrue("$one", days.size >= 2 && days.all { one.isOn(it, rome) })
            assertFalse("$one", one.isOn(one.firstDay(rome).minusDays(1), rome) || one.isOn(one.lastDay(rome).plusDays(1), rome))
        }
        // One day, all of it or some hours of it, and what ends at its midnight.
        val birthday = allDay("2026-12-25")
        val evening = timed(at("2026-12-24T20:00", rome), at("2026-12-25T00:00", rome))
        for (one in listOf(birthday, evening)) {
            assertFalse("$one", one.onMoreDays(rome))
            assertTrue("$one", one.isOn(one.firstDay(rome), rome))
            assertFalse("$one", one.isOn(one.firstDay(rome).plusDays(1), rome))
        }
    }

    @Test
    fun `the change of the hour moves neither a day nor the next midnight`() {
        // In Rome the clock goes from two to three on the 29th of March, and from three to two on the 25th of October.
        val spring = allDay("2026-03-29")
        assertEquals(at("2026-03-29T00:00", rome), spring.from(rome))
        assertEquals(at("2026-03-30T00:00", rome), spring.until(rome))
        assertEquals(23 * 60 * 60 * 1000L, spring.until(rome) - spring.from(rome))
        val autumn = allDay("2026-10-25")
        assertEquals(25 * 60 * 60 * 1000L, autumn.until(rome) - autumn.from(rome))
        // Over the hour that is not there.
        val early = timed(at("2026-03-29T01:30", rome), at("2026-03-29T03:30", rome))
        assertEquals(day("2026-03-29"), early.firstDay(rome))
        assertEquals(day("2026-03-29"), early.lastDay(rome))
        assertEquals(60 * 60 * 1000L, early.until(rome) - early.from(rome))
        // Midnight comes when the clock says so, also on those days, and in New York on its own (8th of March, 1st of November).
        assertEquals(at("2026-03-30T00:00", rome), emptyList<Event>().nextChange(at("2026-03-29T12:00", rome), rome))
        assertEquals(at("2026-10-26T00:00", rome), emptyList<Event>().nextChange(at("2026-10-25T12:00", rome), rome))
        assertEquals(at("2026-03-09T00:00", newYork), emptyList<Event>().nextChange(at("2026-03-08T01:00", newYork), newYork))
        assertEquals(at("2026-11-02T00:00", newYork), emptyList<Event>().nextChange(at("2026-11-01T23:30", newYork), newYork))
        val fall = allDay("2026-11-01")
        assertTrue(fall.going(at("2026-11-01T23:30", newYork), newYork))
        assertEquals(25 * 60 * 60 * 1000L, fall.until(newYork) - fall.from(newYork))
    }

    @Test
    fun `what was cancelled or said no to does not count`() {
        assertTrue(counts(null, null))
        assertTrue(counts(0, 0))
        // Tentative and confirmed, invited, accepted, maybe.
        assertTrue(counts(1, 1))
        assertTrue(counts(0, 4))
        assertFalse(counts(CANCELLED, null))
        assertFalse(counts(null, DECLINED))
        assertFalse(counts(1, DECLINED))
    }

    /**
     * A phone with no calendar, as one with Fossify Calendar and no account: Android reads nothing, as from an empty calendar, and
     * «Niente in programma» would be false. How many calendars there are is asked only then.
     */
    @Test
    fun `with nothing read the calendars are counted, and with none there is no calendar to read`() {
        var asked = 0
        val none = { asked++; 0 }
        assertEquals(Reading.NoCalendar, reading(emptyList(), none))
        assertEquals(1, asked)
        // Something read, or nothing that could be: they are not asked.
        assertEquals(Reading.Read, reading(listOf(timed(at("2026-12-24T12:30", rome), at("2026-12-24T13:00", rome))), none))
        assertEquals(Reading.Unread, reading(null, none))
        assertEquals(1, asked)
        // A calendar with nothing in it, or two: nothing is planned. Where they can't be counted, what was read is what there is.
        for (calendars in listOf(1, 2, null)) assertEquals("$calendars", Reading.Read, reading(emptyList()) { calendars })
    }

    /** Fossify Calendar alone; with Etar, and one of them that Android opens for a new event, or none; and no calendar app. */
    @Test
    fun `where there is no calendar to read the app named is the one that Android opens for a new event, or the only one`() {
        val fossify = "org.fossify.calendar"
        val etar = "ws.xsoh.etar"
        assertEquals(fossify, keeperOf(listOf(fossify), null))
        assertEquals("an app with two pages for it", fossify, keeperOf(listOf(fossify, fossify), null))
        assertEquals(etar, keeperOf(listOf(fossify, etar), etar))
        assertNull("more, and none chosen: Android asks which", keeperOf(listOf(fossify, etar), null))
        assertNull(keeperOf(emptyList(), null))
        // What Android would open, where it isn't among those: Android asks.
        assertNull(keeperOf(listOf(fossify, etar), "android"))
    }

    @Test
    fun `one that repeats is there once, the time that goes on or comes next, or else the last one`() {
        val now = at("2026-12-27T09:00", rome)
        val coffee = (0..9).map { timed(at("2026-12-2${it}T08:30", rome), at("2026-12-2${it}T10:15", rome), "Caffè con Elena", series = 100) }
        val gym = (0..4).map { timed(at("2026-12-1${it}T18:30", rome), at("2026-12-1${it}T19:30", rome), "Palestra", series = 200) }
        val dentist = timed(at("2026-12-28T12:30", rome), at("2026-12-28T13:00", rome))
        val old = timed(at("2026-11-02T12:30", rome), at("2026-11-02T13:00", rome))
        val shown = (coffee + gym + listOf(dentist, old)).shuffled(Random(1)).once(now, rome)
        // The coffee of today is going on: it is that one, and not that of tomorrow; the gym is over, and was last on the 14th.
        assertEquals(setOf(coffee[7], gym[4], dentist, old), shown.toSet())
        assertEquals(4, shown.size)
        val later = at("2026-12-27T10:30", rome)
        assertEquals(coffee[8], (coffee + gym).once(later, rome).single { it.series == 100L })
    }

    @Test
    fun `the search shows what goes on and what comes, by time, then what is over, the last first`() {
        val now = at("2026-12-27T09:00", rome)
        val coffee = timed(at("2026-12-27T08:30", rome), at("2026-12-27T10:15", rome), "Caffè con Elena")
        val dentist = timed(at("2026-12-28T12:30", rome), at("2026-12-28T13:00", rome))
        val today = allDay("2026-12-27", title = "Compleanno di Nonna")
        val dinner = timed(at("2026-12-24T20:00", rome), at("2026-12-24T23:00", rome), "Cena della vigilia")
        val lunch = timed(at("2026-12-25T13:00", rome), at("2026-12-25T15:00", rome), "Pranzo")
        val order = listOf(dinner, dentist, lunch, coffee, today).nextFirst(now, rome)
        assertEquals(listOf(today, coffee, dentist, lunch, dinner), order)
        assertTrue(order.take(3).all { it.ahead(now, rome) })
        assertFalse(lunch.ahead(now, rome))
    }

    @Test
    fun `on a day those all day come first, then by the hour, and of two at the same hour the shorter`() {
        val nine = timed(at("2026-12-28T09:00", rome), at("2026-12-28T11:00", rome), "Lungo")
        val short = timed(at("2026-12-28T09:00", rome), at("2026-12-28T09:30", rome), "Breve")
        val midnight = timed(at("2026-12-28T00:00", rome), at("2026-12-28T00:30", rome), "Mezzanotte")
        val birthday = allDay("2026-12-28")
        assertEquals(listOf(birthday, midnight, short, nine), listOf(nine, short, midnight, birthday).byTime(rome))
    }

    @Test
    fun `what is asked of Android has a day more on each side, and what is shown is what there is on the clock of the phone`() {
        val from = at("2026-12-25T21:00", newYork)
        val to = from + 7 * DAY
        assertEquals((from - DAY)..(to + DAY), asked(from, to))
        val today = allDay("2026-12-25")
        val yesterday = allDay("2026-12-24")
        val later = allDay("2027-01-01")
        val beyond = allDay("2027-01-02")
        // At nine in the evening the birthday of today is still there; that of the week after, from its midnight there.
        assertEquals(listOf(today, later), listOf(yesterday, today, later, beyond).between(from, to, newYork))
        val ended = timed(from - 60_000, from)
        val goes = timed(from - 60_000, from + 1)
        assertEquals(listOf(goes), listOf(ended, goes).between(from, to, newYork))
    }

    @Test
    fun `what is shown changes as the next one begins or ends, or at midnight`() {
        val now = at("2026-12-27T09:00", rome)
        val coffee = timed(at("2026-12-27T08:30", rome), at("2026-12-27T10:15", rome))
        val dentist = timed(at("2026-12-27T12:30", rome), at("2026-12-27T13:00", rome))
        val tomorrow = timed(at("2026-12-28T12:30", rome), at("2026-12-28T13:00", rome))
        assertEquals(coffee.until(rome), listOf(dentist, coffee, tomorrow).nextChange(now, rome))
        assertEquals(dentist.from(rome), listOf(dentist, coffee, tomorrow).nextChange(at("2026-12-27T10:15", rome), rome))
        assertEquals(dentist.until(rome), listOf(dentist, coffee, tomorrow).nextChange(at("2026-12-27T12:30", rome), rome))
        assertEquals(at("2026-12-28T00:00", rome), listOf(dentist, coffee, tomorrow).nextChange(at("2026-12-27T13:00", rome), rome))
        // One of all day ends at midnight, as the day does.
        assertEquals(at("2026-12-28T00:00", rome), listOf(allDay("2026-12-27")).nextChange(now, rome))
    }

    @Test
    fun `how often one repeats is said where its rule says it plainly`() {
        assertEquals(null, everyOf(null))
        assertEquals(null, everyOf(""))
        assertEquals(Every.Day, everyOf("FREQ=DAILY"))
        assertEquals(Every.Week, everyOf("FREQ=WEEKLY;WKST=MO;BYDAY=SA"))
        assertEquals(Every.Week, everyOf("freq=weekly;interval=1;byday=sa"))
        assertEquals(Every.Month, everyOf("FREQ=MONTHLY;BYMONTHDAY=12;COUNT=10"))
        assertEquals(Every.Year, everyOf("FREQ=YEARLY;UNTIL=20301231T000000Z"))
        // Every other week is of the weeks, two at a time (timesOf); and what is not understood is only one that repeats.
        assertEquals(Every.Week, everyOf("FREQ=WEEKLY;INTERVAL=2"))
        assertEquals(Every.Other, everyOf("FREQ=HOURLY"))
        assertEquals(Every.Other, everyOf("anything at all"))
    }

    @Test
    fun `a day is today, tomorrow or yesterday, its name up to six days away, and else its date, with the year past six months`() {
        val today = day("2026-12-23")
        assertEquals(DayWord.Today, dayWord(today, today))
        assertEquals(DayWord.Tomorrow, dayWord(day("2026-12-24"), today))
        assertEquals(DayWord.Yesterday, dayWord(day("2026-12-22"), today))
        assertEquals(DayWord.Weekday(day("2026-12-26")), dayWord(day("2026-12-26"), today))
        assertEquals(DayWord.Weekday(day("2026-12-29")), dayWord(day("2026-12-29"), today))
        assertEquals(DayWord.Date(day("2026-12-30"), year = false), dayWord(day("2026-12-30"), today))
        assertEquals(DayWord.Weekday(day("2026-12-17")), dayWord(day("2026-12-17"), today))
        assertEquals(DayWord.Date(day("2026-12-16"), year = false), dayWord(day("2026-12-16"), today))
        assertEquals(DayWord.Date(day("2027-01-12"), year = false), dayWord(day("2027-01-12"), today))
        assertEquals(DayWord.Date(day("2027-06-23"), year = false), dayWord(day("2027-06-23"), today))
        assertEquals(DayWord.Date(day("2027-06-24"), year = true), dayWord(day("2027-06-24"), today))
        assertEquals(DayWord.Date(day("2026-06-22"), year = true), dayWord(day("2026-06-22"), today))
    }

    @Test
    fun `when it is goes with the hours, or with the days, as it is at the moment`() {
        val now = at("2026-12-23T09:00", rome)
        fun said(one: Event) = one.said(now, rome)
        val coffee = timed(at("2026-12-23T08:30", rome), at("2026-12-23T10:15", rome))
        assertEquals(Said.Now(at("2026-12-23T10:15", rome)), said(coffee))
        val dentist = timed(at("2026-12-24T12:30", rome), at("2026-12-24T13:00", rome))
        assertEquals(Said.Hours(DayWord.Tomorrow, dentist.begin, dentist.end), said(dentist))
        val dinner = timed(at("2026-12-22T20:30", rome), at("2026-12-22T23:00", rome))
        assertEquals(Said.Hours(DayWord.Yesterday, dinner.begin, dinner.end), said(dinner))
        assertEquals(Said.AllDay(DayWord.Weekday(day("2026-12-25"))), said(allDay("2026-12-25")))
        // All day today is going on, and is still all of today.
        assertEquals(Said.AllDay(DayWord.Today), said(allDay("2026-12-23")))
        assertEquals(Said.Days(DayWord.Weekday(day("2026-12-25")), DayWord.Weekday(day("2026-12-27"))), said(allDay("2026-12-25", "2026-12-27")))
        assertEquals(Said.Until(DayWord.Weekday(day("2026-12-27"))), said(allDay("2026-12-22", "2026-12-27")))
        val week = timed(at("2027-01-02T09:00", rome), at("2027-01-06T18:00", rome))
        assertEquals(Said.Days(DayWord.Date(day("2027-01-02"), false), DayWord.Date(day("2027-01-06"), false)), said(week))
        // An evening that goes on into the night is of the day it begins, from its hour; going on, it is now.
        val party = timed(at("2026-12-26T22:00", rome), at("2026-12-27T02:00", rome))
        assertEquals(Said.From(DayWord.Weekday(day("2026-12-26")), party.begin), said(party))
        assertEquals(Said.Now(party.end), party.said(at("2026-12-26T23:30", rome), rome))
        val long = timed(at("2026-12-21T22:00", rome), at("2026-12-25T02:00", rome))
        assertEquals(Said.Until(DayWord.Weekday(day("2026-12-25"))), said(long))
        // One that ends before it begins, because somebody wrote it so, is a moment.
        val wrong = timed(at("2026-12-24T09:00", rome), at("2026-12-24T08:00", rome))
        assertEquals(Said.Hours(DayWord.Tomorrow, wrong.begin, wrong.begin), said(wrong))
    }

    /** Thousands of events at random, in zones at random: what has to be true of each of them is. */
    @Test
    fun `whatever the event and the zone, its days and its moments agree`() {
        val random = Random(27)
        val zones = listOf(rome, newYork, ZoneOffset.UTC, ZoneId.of("Asia/Kolkata"), ZoneId.of("Pacific/Kiritimati"), ZoneId.of("Pacific/Pago_Pago"), ZoneId.of("Australia/Lord_Howe"))
        val start = at("2026-01-01T00:00", ZoneOffset.UTC)
        repeat(20) { round ->
            val zone = zones[round % zones.size]
            val events = List(200) {
                if (random.nextInt(4) == 0) {
                    val first = LocalDate.of(2026, 1, 1).plusDays(random.nextLong(700))
                    allDay("$first", "${first.plusDays(random.nextLong(5))}")
                } else {
                    val begin = start + random.nextLong(700 * DAY)
                    val series = if (random.nextInt(3) == 0) random.nextLong(1, 20) else null
                    timed(begin, begin + random.nextLong(-DAY, 4 * DAY), series = series?.let { it + 1000L * round })
                }
            }
            val now = start + random.nextLong(700 * DAY)
            for (one in events) {
                assertFalse("$one in $zone", one.lastDay(zone).isBefore(one.firstDay(zone)))
                assertTrue("$one in $zone", one.from(zone) <= one.until(zone))
                // Each is of the day it begins on, and of its last one too where it is on more days, or on that one alone.
                assertTrue("$one in $zone", one.isOn(one.firstDay(zone), zone))
                assertEquals("$one in $zone", one.onMoreDays(zone) || one.lastDay(zone) == one.firstDay(zone), one.isOn(one.lastDay(zone), zone))
                assertFalse("$one in $zone", one.isOn(one.firstDay(zone).minusDays(1), zone) || one.isOn(one.lastDay(zone).plusDays(1), zone))
                // What is on more days is what is said to be.
                val said = one.said(now, zone)
                assertEquals("$one in $zone", one.onMoreDays(zone), said is Said.Days || said is Said.Until)
                if (one.allDay) {
                    assertEquals(startOf(one.firstDay(zone), zone), one.from(zone))
                    assertEquals(one.firstDay(ZoneOffset.UTC), one.firstDay(zone))
                }
            }
            val ordered = events.nextFirst(now, zone)
            assertEquals(events.toSet(), ordered.toSet())
            val coming = ordered.takeWhile { it.ahead(now, zone) }
            assertTrue(ordered.drop(coming.size).none { it.ahead(now, zone) })
            assertEquals(coming.map { it.from(zone) }.sorted(), coming.map { it.from(zone) })
            val once = events.once(now, zone)
            assertEquals(events.filter { it.repeats }.map { it.series }.toSet().size + events.count { !it.repeats }, once.size)
            assertTrue(events.toSet().containsAll(once))
            val next = events.nextChange(now, zone)
            assertTrue(next > now)
            assertTrue(next <= startOf(LocalDate.ofInstant(java.time.Instant.ofEpochMilli(now), zone).plusDays(1), zone))
            assertTrue(events.none { it.from(zone) in (now + 1) until next || it.until(zone) in (now + 1) until next })
        }
    }
}
