package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.ahead
import io.github.sirionero.myglass.events.said
import io.github.sirionero.myglass.search.Diary
import io.github.sirionero.myglass.search.EventsPiece
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.InDiary
import io.github.sirionero.myglass.search.LINE_OVER_CARD
import io.github.sirionero.myglass.search.MOST_EVENTS
import io.github.sirionero.myglass.search.PAST_FEW
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.arrivals
import io.github.sirionero.myglass.search.byGo
import io.github.sirionero.myglass.search.dayOf
import io.github.sirionero.myglass.search.eventsFew
import io.github.sirionero.myglass.search.eventsPieces
import io.github.sirionero.myglass.search.finding
import io.github.sirionero.myglass.search.firstOf
import io.github.sirionero.myglass.search.key
import io.github.sirionero.myglass.search.lead
import io.github.sirionero.myglass.search.ofWritten
import io.github.sirionero.myglass.search.writtenIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

/**
 * The full days in the search (design-full-days.md, 2 and 3): a day that is typed, with its line and its first; «impegni» by days,
 * each under its name; what the group shows closed and open, and how many it says are not seen. Monday 28 December 2026 in Rome, at
 * 10:41, as in the drawings. Nobody here is anybody.
 */
class SearchDaysTest {
    private val rome = ZoneId.of("Europe/Rome")

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(rome).toInstant().toEpochMilli()
    private fun day(text: String): LocalDate = LocalDate.parse(text)

    private var ids = 0L

    private fun timed(title: String, begin: String, end: String) = (++ids).let { Event(it, it, at(begin), at(end), false, title, null, null, null) }

    private fun allDay(title: String, first: String, last: String = first) = (++ids).let {
        Event(it, it, day(first).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), day(last).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + DAY, true, title, null, null, null)
    }

    private val now = at("2026-12-28T10:41")
    private val today = day("2026-12-28")
    private val tomorrow = day("2026-12-29")

    private val convention = allDay("Convegno a Milano", "2026-12-27", "2026-12-30")
    private val giulia = allDay("Compleanno di Giulia", "2026-12-28")
    private val coffee = timed("Caffè", "2026-12-28T08:00", "2026-12-28T08:30")
    private val analysis = timed("Analisi dei requisiti", "2026-12-28T09:15", "2026-12-28T10:45")
    private val market = timed("Spesa al mercato", "2026-12-28T11:00", "2026-12-28T11:45")
    private val meeting = timed("Riunione di reparto", "2026-12-28T15:00", "2026-12-28T16:00")
    private val swim = timed("Piscina", "2026-12-28T16:15", "2026-12-28T17:00")
    private val ecology = allDay("Giornata ecologica", "2026-12-29")
    private val matteo = allDay("Compleanno di Matteo", "2026-12-29")
    private val walk = timed("Passeggiata col cane", "2026-12-29T07:15", "2026-12-29T07:45")
    private val dentist = timed("Dentista", "2026-12-29T09:30", "2026-12-29T10:00")
    private val seminar = timed("Seminario a Bologna Fiere", "2026-12-29T09:00", "2026-12-30T18:00")
    private val boiler = timed("Revisione della caldaia", "2026-12-30T09:00", "2026-12-30T10:00")
    private val newYear = allDay("Capodanno", "2026-12-31")
    private val lunch = timed("Pranzo", "2027-01-01T13:00", "2027-01-01T15:00")
    private val diary = Diary(
        listOf(convention, giulia, coffee, analysis, market, meeting, swim, ecology, matteo, walk, dentist, seminar, boiler, newYear, lunch).shuffled(java.util.Random(4)),
    )

    private fun finding(typed: String, at: Long = now, of: Diary = diary) = of.finding(Wanted(typed), at, rome, MOST_EVENTS)

    /** As the search makes its rows of them (Search.planned): under the day typed, or under their own. */
    private fun rows(typed: String, asked: LocalDate?, at: Long = now, of: Diary = diary) = finding(typed, at, of).let { found ->
        found.found.mapIndexed { number, one ->
            Found.Event(one.event, one.event.said(at, rome), one.event.ahead(at, rome), asked ?: one.under, false, card = number == found.card, under = one.under, lined = one.lined, hour = one.hour)
        }
    }

    @Test
    fun `a day typed has its line first, then its first, which has the card, then the others with their hours, and those over at the end`() {
        val monday = finding("oggi")
        assertEquals(listOf(giulia, convention, analysis, market, meeting, swim, coffee), monday.found.map { it.event })
        assertEquals(listOf(true, true, false, false, false, false, false), monday.found.map { it.lined })
        assertEquals(2, monday.card)
        assertEquals(listOf(false, false, true, true, true, true, true), monday.found.map { it.hour })
        // «domani» of the 29th: the walk is the card, not the convention; the seminar of two days with its hour, as it begins then.
        val tuesday = finding("domani")
        assertEquals(listOf(ecology, matteo, convention, walk, seminar, dentist), tuesday.found.map { it.event })
        assertEquals(3, tuesday.card)
        assertEquals(walk, tuesday.found[tuesday.card].event)
        assertTrue(tuesday.found.drop(3).all { it.hour })
        // A day with no first is as it was: the first is the card, and no line.
        val thursday = diary.finding(Wanted("giovedì"), now, rome, MOST_EVENTS)
        assertEquals(listOf(InDiary(newYear, byPlace = false)), thursday.found)
        assertEquals(0, thursday.card)
    }

    @Test
    fun `those to come are by days, each under its name, with its line where it has a first, and the card is the first of the first`() {
        val coming = finding("impegni")
        val shown = coming.found.map { Triple(it.under, it.event, it.lined) }
        assertEquals(
            listOf(
                Triple(today, giulia, true), Triple(today, convention, true), Triple(today, analysis, false), Triple(today, market, false),
                Triple(today, meeting, false), Triple(today, swim, false),
                Triple(tomorrow, ecology, true), Triple(tomorrow, matteo, true), Triple(tomorrow, convention, true),
                Triple(tomorrow, walk, false), Triple(tomorrow, seminar, false), Triple(tomorrow, dentist, false),
                // Wednesday: in its line the seminar until 18:00, which began on Tuesday, then the convention to its end.
                Triple(day("2026-12-30"), seminar, true), Triple(day("2026-12-30"), convention, true), Triple(day("2026-12-30"), boiler, false),
                // New Year's Eve has only what is all day: as before, a row, and no line.
                Triple(day("2026-12-31"), newYear, false),
                Triple(day("2027-01-01"), lunch, false),
            ),
            shown,
        )
        assertEquals(2, coming.card)
        assertFalse(coming.found.any { it.event == coffee })
        // Each the same row only once, but in a line on each day: three times the convention, twice the seminar, each with a key of its own.
        val ids = rows("impegni", null).map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        // Under the title «Impegni», and not that of the day of the first: each day has its name under it. A day typed has its title.
        assertEquals(null, dayOf(Section<Found>(Group.Events, rows("impegni", null))))
        assertEquals(tomorrow, dayOf(Section<Found>(Group.Events, rows("domani", tomorrow))))
    }

    @Test
    fun `Go opens the card, and not what the line has over it, hidden or open`() {
        fun go(rows: List<Found>) = firstOf(listOf(Section(Group.Events, rows)), emptyList(), all = true, lead = { it.lead() }) { it.byGo }
        for ((typed, asked) in listOf("domani" to tomorrow, "impegni" to null, "oggi" to today)) {
            val rows = rows(typed, asked)
            assertTrue(typed, rows.first().lined)
            assertEquals(typed, rows.first { it.card }, go(rows))
        }
        // At 18:00 today has nothing with its hours left, and no line: what is all day is first, rows as they were, and the card is
        // tomorrow's first, under its line. Go opens the card, and not the convention of today.
        val evening = rows("impegni", null, at("2026-12-28T18:00"))
        assertEquals(listOf(convention, giulia), evening.takeWhile { it.under == today }.map { it.event })
        assertFalse(evening.first().lined)
        assertEquals(walk, evening.first { it.card }.event)
        assertEquals(evening.first { it.card }, go(evening))
        // A day with no line is as it was: its first.
        val thursday = rows("giovedì", day("2026-12-31"))
        assertEquals(thursday.first(), go(thursday))
        // Where nothing has a card, as under that of a new event, the first that is not in a line.
        val uncarded = rows("domani", tomorrow).map { it.copy(card = false) }
        assertEquals(uncarded.first { !it.lined }, go(uncarded))
    }

    @Test
    fun `Go opens the card where it is seen, and where it is behind Mostra altri the first that is seen`() {
        // At 20:00 today has nothing with its hours left and three things all day, rows as before the line: closed, those three fill
        // what is seen, and the card, the walk of tomorrow, is behind «Mostra altri». Go opens the first that is seen, which it marks,
        // and not what is not on the screen.
        val ecologyToday = allDay("Giornata ecologica", "2026-12-28")
        val evening = rows("impegni", null, at("2026-12-28T20:00"), Diary(listOf(convention, giulia, ecologyToday, market, walk, dentist)))
        val seen = eventsPieces(evening, eventsFew(evening), all = false, open = false, past = PAST_FEW).filterIsInstance<EventsPiece.Row>().map { it.found as Found.Event }
        assertEquals(listOf(convention, giulia, ecologyToday), seen.map { it.event })
        assertEquals(walk, evening.first { it.card }.event)
        fun go(all: Boolean) = firstOf(listOf(Section<Found>(Group.Events, evening)), emptyList(), all = true, lead = { it.lead(all) }) { it.byGo }
        assertEquals(seen.first(), go(all = false))
        // Once «Mostra altri» has shown the others the card is seen, and Go opens it.
        assertEquals(evening.first { it.card }, go(all = true))
        // With two of them all day the card is seen, under its day, and Go opens it at once (above).
        val two = rows("impegni", null, at("2026-12-28T20:00"), Diary(listOf(convention, giulia, market, walk, dentist)))
        assertEquals(two.first { it.card }, firstOf(listOf(Section<Found>(Group.Events, two)), emptyList(), all = true, lead = { it.lead() }) { it.byGo })
    }

    @Test
    fun `closed, the line, the card and two more, and how many are not seen, which counts what is in a line that is seen as seen`() {
        val tuesday = rows("domani", tomorrow)
        val closed = eventsPieces(tuesday, 3, all = false, open = false, past = PAST_FEW)
        assertTrue(LINE_OVER_CARD)
        assertEquals(
            listOf(EventsPiece.Line(tomorrow, tuesday.take(3), open = false), EventsPiece.Row(tuesday[3]), EventsPiece.Row(tuesday[4]), EventsPiece.Row(tuesday[5])),
            closed,
        )
        // Opened, what is in it is under it, each a row of its own; the rest as it was.
        val open = eventsPieces(tuesday, 3, all = false, open = false, past = PAST_FEW, lines = setOf(tomorrow))
        assertEquals(listOf(EventsPiece.Line(tomorrow, tuesday.take(3), open = true)) + tuesday.map { EventsPiece.Row(it) }, open)
        // «impegni»: the name of today, its line, the card and two more; «Mostra altri» says those not seen, the convention not again.
        val coming = rows("impegni", null)
        val pieces = eventsPieces(coming, 3, all = false, open = false, past = PAST_FEW)
        assertEquals(EventsPiece.Day(today), pieces[0])
        assertEquals(EventsPiece.Line(today, coming.take(2), open = false), pieces[1])
        assertEquals(listOf(analysis, market, meeting), pieces.filterIsInstance<EventsPiece.Row>().map { (it.found as Found.Event).event })
        val distinct = coming.map { it.event }.distinct().size
        assertEquals(EventsPiece.More(distinct - 5), pieces.last())
        // All: each day under its name, in its order.
        val all = eventsPieces(coming, 3, all = true, open = false, past = PAST_FEW)
        assertEquals(listOf(today, tomorrow, day("2026-12-30"), day("2026-12-31"), day("2027-01-01")), all.filterIsInstance<EventsPiece.Day>().map { it.day })
        assertEquals(3, all.count { it is EventsPiece.Line })
        // Each has a key of its own in the list and among what a touch counts on.
        val keys = all.map { it.key }
        assertEquals(keys.size, keys.distinct().size)
        val came = all.arrivals { it.id }
        assertEquals(came.size, came.distinct().size)
    }

    @Test
    fun `more than sixty to come say so, «57+», and once all are there how many more the calendar has, from the last`() {
        val crowded = (0 until 200).map { n -> timed("Turno $n", "2026-12-29T%02d:%02d".format(7 + n / 12, n % 12 * 5), "2026-12-29T%02d:%02d".format(7 + n / 12, n % 12 * 5 + 4)) }
        val full = Diary(crowded + giulia + analysis).finding(Wanted("domani"), now, rome, MOST_EVENTS)
        assertEquals(60, full.found.size)
        assertEquals(140, full.left)
        val rows = full.found.mapIndexed { number, one -> Found.Event(one.event, one.event.said(now, rome), true, tomorrow, false, card = number == full.card, hour = one.hour) }
        assertEquals(EventsPiece.More(57, plus = true), eventsPieces(rows, 3, all = false, open = false, past = PAST_FEW, left = full.left).last())
        assertEquals(EventsPiece.Beyond(140, rows.last()), eventsPieces(rows, 3, all = true, open = false, past = PAST_FEW, left = full.left).last())
    }

    @Test
    fun `under the card of a new event, those of its day with its title, each with its hour, and no card`() {
        val written = writtenIn("dentista domani alle 15", now, rome, Locale.ITALIAN)!!
        val found = diary.ofWritten(written, now, rome, MOST_EVENTS)
        assertEquals(listOf(InDiary(dentist, byPlace = false, hour = true)), found.found)
        assertEquals(-1, found.card)
        // Not those of other days, nor of other titles.
        assertTrue(diary.ofWritten(writtenIn("dentista giovedì alle 15", now, rome, Locale.ITALIAN)!!, now, rome, MOST_EVENTS).found.isEmpty())
        assertTrue(diary.ofWritten(writtenIn("parrucchiere domani alle 15", now, rome, Locale.ITALIAN)!!, now, rome, MOST_EVENTS).found.isEmpty())
    }
}
