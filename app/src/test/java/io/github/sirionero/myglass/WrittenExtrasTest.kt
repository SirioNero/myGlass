package io.github.sirionero.myglass

import android.provider.CalendarContract
import io.github.sirionero.myglass.search.Clue
import io.github.sirionero.myglass.search.EVENT_ALL_DAY
import io.github.sirionero.myglass.search.EVENT_BEGIN
import io.github.sirionero.myglass.search.EVENT_END
import io.github.sirionero.myglass.search.EVENT_RULE
import io.github.sirionero.myglass.search.EVENT_TITLE
import io.github.sirionero.myglass.search.Repeat
import io.github.sirionero.myglass.search.Written
import io.github.sirionero.myglass.search.ends
import io.github.sirionero.myglass.search.extras
import io.github.sirionero.myglass.search.writtenIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Locale

/** What the page of a new event in the calendar of the phone is given for an event written in words (search/Written.kt). */
class WrittenExtrasTest {
    private val rome = ZoneId.of("Europe/Rome")
    private val hour = Duration.ofHours(1).toMillis()
    private val day = Duration.ofDays(1).toMillis()

    private fun ms(at: String, zone: ZoneId = rome) = LocalDateTime.parse(at).atZone(zone).toInstant().toEpochMilli()
    private fun utc(date: String) = LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private fun written(typed: String, at: String = WRITTEN_AT, zone: ZoneId = rome): Written {
        val found = writtenIn(typed, ms(at, zone), zone, Locale.ITALY)
        assertNotNull(typed, found)
        return found!!
    }
    private fun Written.length(zone: ZoneId = rome) = extras(zone).let { (it.getValue(EVENT_END) as Long) - (it.getValue(EVENT_BEGIN) as Long) }

    @Test
    fun `the names are those that Android reads`() {
        assertEquals(CalendarContract.Events.TITLE, EVENT_TITLE)
        assertEquals(CalendarContract.EXTRA_EVENT_BEGIN_TIME, EVENT_BEGIN)
        assertEquals(CalendarContract.EXTRA_EVENT_END_TIME, EVENT_END)
        assertEquals(CalendarContract.EXTRA_EVENT_ALL_DAY, EVENT_ALL_DAY)
        assertEquals(CalendarContract.Events.RRULE, EVENT_RULE)
    }

    @Test
    fun `an event with an hour is on the clock of the phone, and ends an hour later where no end is written`() {
        val dentist = written("dentista martedì alle 15")
        assertEquals(
            mapOf(EVENT_TITLE to "dentista", EVENT_ALL_DAY to false, EVENT_BEGIN to ms("2027-01-19T15:00"), EVENT_END to ms("2027-01-19T16:00")),
            dentist.extras(rome),
        )
        // The row says no end where none is written.
        assertEquals(null, dentist.ends(rome))
        assertEquals(hour, written("chiamare Luca fra due ore").length())
        val meeting = written("riunione domani dalle 9 alle 10").extras(rome)
        assertEquals(ms("2027-01-15T09:00"), meeting[EVENT_BEGIN])
        assertEquals(ms("2027-01-15T10:00"), meeting[EVENT_END])
        // In New York nine o'clock is another time.
        val there = ZoneId.of("America/New_York")
        assertEquals(ms("2027-01-15T09:00", there), written("riunione domani dalle 9 alle 10", zone = there).extras(there)[EVENT_BEGIN])
        assertEquals(8 * hour, written("turno dalle 22 alle 6").length())
        assertEquals(2 * hour, written("riunione alle 15 per due ore").length())
        assertEquals(ms("2027-01-14T12:30"), written("chiamare Luca fra due ore").extras(rome)[EVENT_BEGIN])
    }

    @Test
    fun `an event all day goes from the midnight in UTC of its first day to the one after its last`() {
        val zones = listOf(rome, ZoneId.of("America/New_York"), ZoneOffset.UTC, ZoneId.of("Pacific/Kiritimati"), ZoneId.of("Pacific/Pago_Pago"))
        for (zone in zones) {
            val holiday = written("ferie dal 3 al 10 agosto", zone = zone)
            assertEquals("$zone", mapOf(EVENT_TITLE to "ferie", EVENT_ALL_DAY to true, EVENT_BEGIN to utc("2027-08-03"), EVENT_END to utc("2027-08-11")), holiday.extras(zone))
            val birthday = written("compleanno di Marco il 12", zone = zone).extras(zone)
            assertEquals("$zone", utc("2027-02-12"), birthday[EVENT_BEGIN])
            assertEquals("$zone", utc("2027-02-13"), birthday[EVENT_END])
        }
    }

    @Test
    fun `where the clock goes forward an hour`() {
        // In Rome, on 28 March 2027 the clock goes from 2 to 3: from 1 to 4 is two hours.
        val night = written("riunione dalle 01:00 alle 04:00", at = "2027-03-28T00:10")
        assertEquals(ms("2027-03-28T01:00"), night.extras(rome)[EVENT_BEGIN])
        assertEquals(2 * hour, night.length())
        // Half past two is not on the clock that night: it is half past three.
        val gap = written("riunione alle 02:30", at = "2027-03-28T00:10")
        assertEquals(LocalTime.of(3, 30), gap.begin)
        assertEquals(ms("2027-03-28T03:30"), gap.extras(rome)[EVENT_BEGIN])
        // An hour that is not written is an hour too: from half past one to half past three on the clock.
        val alone = written("riunione alle 01:30", at = "2027-03-28T00:10")
        assertEquals(hour, alone.length())
        assertEquals(ms("2027-03-28T03:30"), alone.extras(rome)[EVENT_END])
        // Two hours are two hours.
        val lasting = written("riunione alle 01:30 per due ore", at = "2027-03-28T00:10")
        assertEquals(2 * hour, lasting.length())
        assertEquals(LocalTime.of(4, 30), lasting.end)
        // A day all day is as long as any other, in UTC.
        assertEquals(day, written("festa domenica", at = "2027-03-26T10:00").length())
    }

    @Test
    fun `where the clock goes back an hour`() {
        // In Rome, on 31 October 2027 the clock goes from 3 back to 2: from 1 to 4 is four hours.
        assertEquals(4 * hour, written("riunione dalle 01:00 alle 04:00", at = "2027-10-31T00:10").length())
        // An hour from the first half past two ends at the second one.
        val lasting = written("riunione alle 02:30 per un'ora", at = "2027-10-31T00:10")
        assertEquals(hour, lasting.length())
        assertEquals(LocalTime.of(2, 30), lasting.end)
        // An end that is not after the begin the first time is the second time.
        val second = Written("riunione", LocalDate.of(2027, 10, 31), begin = LocalTime.of(2, 40), end = LocalTime.of(2, 20), by = Clue.Hour)
        assertEquals(Duration.ofMinutes(40).toMillis(), second.length())
        assertEquals(day, written("festa domenica", at = "2027-10-29T10:00").length())
        // «tra due ore» typed at 01:50 that night is two hours of time later: the second 02:50, not the first.
        val now = ms("2027-10-31T01:50")
        val later = written("chiamare Luca tra due ore", at = "2027-10-31T01:50").extras(rome)
        assertEquals(now + 2 * hour, later[EVENT_BEGIN])
        assertEquals(now + 3 * hour, later[EVENT_END])
        assertEquals(now + 70 * 60_000L, written("chiamare Luca tra 70 minuti", at = "2027-10-31T01:50").extras(rome)[EVENT_BEGIN])
    }

    @Test
    fun `from now is so much time later, wherever the clock jumps`() {
        // Of each, the two jumps of 2027, and the three hours around them, every ten minutes; Lord Howe jumps half an hour.
        val zones = listOf("Europe/Rome", "America/New_York", "Australia/Lord_Howe", "Pacific/Chatham", "America/Santiago")
        for (name in zones) {
            val zone = ZoneId.of(name)
            var from = Instant.parse("2027-01-01T00:00:00Z")
            repeat(2) {
                val jump = zone.rules.nextTransition(from).instant
                for (step in -18..18) {
                    val now = jump.toEpochMilli() + step * 10 * 60_000L
                    for (minutes in listOf(10, 70, 120)) {
                        val found = writtenIn("chiamare Luca tra $minutes minuti", now, zone, Locale.ITALY)
                        assertEquals("$name ${Instant.ofEpochMilli(now)} +$minutes", now + minutes * 60_000L, found?.extras(zone)?.get(EVENT_BEGIN))
                    }
                }
                from = jump
            }
        }
    }

    @Test
    fun `how it repeats, as a calendar writes it`() {
        assertEquals("FREQ=WEEKLY;BYDAY=MO", written("yoga ogni lunedì").extras(rome)[EVENT_RULE])
        assertEquals("FREQ=WEEKLY;BYDAY=TU,TH", written("pilates il giovedì e il martedì").extras(rome)[EVENT_RULE])
        assertEquals("FREQ=MONTHLY", written("affitto il 5 di ogni mese").extras(rome)[EVENT_RULE])
        assertEquals("FREQ=YEARLY", written("compleanno di Anna ogni anno il 3 marzo").extras(rome)[EVENT_RULE])
        assertEquals("FREQ=DAILY;INTERVAL=3", written("piante ogni 3 giorni").extras(rome)[EVENT_RULE])
        assertEquals("FREQ=WEEKLY;INTERVAL=2", Repeat(ChronoUnit.WEEKS, 2).rule)
        assertEquals("FREQ=WEEKLY;BYDAY=MO,SU", Repeat(ChronoUnit.WEEKS, days = setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY)).rule)
        // An event all day that repeats is all day too.
        val weekly = written("palestra il lunedì").extras(rome)
        assertEquals(true, weekly[EVENT_ALL_DAY])
        assertEquals(utc("2027-01-18"), weekly[EVENT_BEGIN])
        // One that doesn't repeat says nothing of it.
        assertTrue(EVENT_RULE !in written("dentista martedì alle 15").extras(rome))
    }

    @Test
    fun `nothing but what the page of a new event reads`() {
        val names = setOf(EVENT_TITLE, EVENT_ALL_DAY, EVENT_BEGIN, EVENT_END, EVENT_RULE)
        for (typed in listOf("dentista martedì alle 15", "ferie dal 3 al 10 agosto", "yoga ogni lunedì alle 19", "riunione alle 15 per due ore")) {
            val extras = written(typed).extras(rome)
            assertTrue(typed, names.containsAll(extras.keys))
            assertTrue(typed, extras[EVENT_TITLE] is String && extras[EVENT_ALL_DAY] is Boolean && extras[EVENT_BEGIN] is Long)
        }
    }
}
