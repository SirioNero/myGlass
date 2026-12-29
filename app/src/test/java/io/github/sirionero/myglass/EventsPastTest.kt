package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.DayWord
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Every
import io.github.sirionero.myglass.events.Said
import io.github.sirionero.myglass.events.lastDay
import io.github.sirionero.myglass.events.said
import io.github.sirionero.myglass.events.until
import io.github.sirionero.myglass.search.Ago
import io.github.sirionero.myglass.search.Answers
import io.github.sirionero.myglass.search.Diary
import io.github.sirionero.myglass.search.EventApp
import io.github.sirionero.myglass.search.EventsPiece
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.MOST_EVENTS
import io.github.sirionero.myglass.search.PAST_FEW
import io.github.sirionero.myglass.search.PAST_MORE
import io.github.sirionero.myglass.search.PastWords
import io.github.sirionero.myglass.search.Piece
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.agoOf
import io.github.sirionero.myglass.search.apart
import io.github.sirionero.myglass.search.arrivals
import io.github.sirionero.myglass.search.eventsPieces
import io.github.sirionero.myglass.search.few
import io.github.sirionero.myglass.search.find
import io.github.sirionero.myglass.search.folds
import io.github.sirionero.myglass.search.morePast
import io.github.sirionero.myglass.search.pastWords
import io.github.sirionero.myglass.search.underPlan
import io.github.sirionero.myglass.search.writtenIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.random.Random

/**
 * The events found for some words, open and over: which time of one that repeats is among each, how long ago one was over, and what is
 * under the title of the events. Nobody here is anybody.
 */
class EventsPastTest {
    private val rome = ZoneId.of("Europe/Rome")

    /** Wednesday 23 December 2026, at nine in the morning. */
    private val now = at("2026-12-23T09:00")
    private val today = LocalDate.parse("2026-12-23")

    private fun at(time: String) = LocalDateTime.parse(time).atZone(rome).toInstant().toEpochMilli()

    private var ids = 0L

    private fun event(title: String, begin: String, end: String, series: Long? = null) =
        (++ids).let { Event(it, series ?: it, at(begin), at(end), false, title, null, null, if (series != null) Every.Week else null) }

    private fun allDay(title: String, day: String) = (++ids).let {
        val first = LocalDate.parse(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        Event(it, it, first, first + DAY, true, title, null, null, null)
    }

    private val tomorrow = event("Dentista", "2026-12-24T12:30", "2026-12-24T13:00")
    private val november = event("Dentista", "2026-11-18T18:00", "2026-11-18T18:30")
    private val may = event("Dentista", "2026-05-12T09:00", "2026-05-12T09:30")
    private val lastYear = event("Dentista", "2025-11-10T17:30", "2025-11-10T18:00")
    private val training = listOf("2026-12-16", "2026-12-19", "2026-12-26", "2027-01-02").map { event("Allenamento", "${it}T18:30", "${it}T20:00", series = 900) }

    @Test
    fun `what is open comes by when it begins, and what is over after it, the last first`() {
        val split = listOf(lastYear, may, tomorrow, november).shuffled(Random(1)).apart(now, rome)
        assertEquals(listOf(tomorrow), split.open)
        assertEquals(listOf(november, may, lastYear), split.over)
        // What goes on is open: the coffee of now, before the dentist of tomorrow.
        val coffee = event("Caffè", "2026-12-23T08:30", "2026-12-23T10:15")
        assertEquals(listOf(coffee, tomorrow), listOf(tomorrow, coffee).apart(now, rome).open)
    }

    @Test
    fun `of one that repeats, the next time among those open, and only the last one among those over`() {
        val split = training.apart(now, rome)
        assertEquals(listOf(training[2]), split.open)
        assertEquals(listOf(training[1]), split.over)
        // Over altogether: its last time, and nothing open.
        val later = training.apart(at("2027-02-01T09:00"), rome)
        assertTrue(later.open.isEmpty())
        assertEquals(listOf(training[3]), later.over)
    }

    @Test
    fun `the words of an event find those open first, at most so many, and then all those over`() {
        val diary = Diary(listOf(lastYear, may, november, tomorrow) + training)
        assertEquals(listOf(tomorrow, november, may, lastYear), diary.find(Wanted("dentista"), now, rome, 20).map { it.event })
        assertEquals(listOf(training[2], training[1]), diary.find(Wanted("allenamento"), now, rome, 20).map { it.event })
        val more = Diary(listOf(tomorrow, event("Dentista", "2026-12-28T09:00", "2026-12-28T09:30"), november, may))
        assertEquals(listOf(tomorrow, november, may), more.find(Wanted("dentista"), now, rome, 1).map { it.event })
        // The words of a time give what they gave: those to come, or those of a day, one time of what repeats.
        assertFalse(november in diary.find(Wanted("impegni"), now, rome, 20).map { it.event })
    }

    @Test
    fun `how long ago is said from a week on, in weeks, months of thirty days and years`() {
        fun ago(days: Long) = agoOf(today.minusDays(days), today)
        for (days in 0L..6L) assertNull("$days", ago(days))
        assertEquals(Ago.Weeks(1), ago(7))
        assertEquals(Ago.Weeks(1), ago(13))
        assertEquals(Ago.Weeks(2), ago(14))
        assertEquals(Ago.Weeks(3), ago(21))
        assertEquals(Ago.Weeks(4), ago(29))
        assertEquals(Ago.Months(1), ago(30))
        assertEquals(Ago.Months(1), ago(59))
        assertEquals(Ago.Months(2), ago(60))
        assertEquals(Ago.Months(12), ago(364))
        assertEquals(Ago.Years(1), ago(365))
        assertEquals(Ago.Years(1), ago(729))
        assertEquals(Ago.Years(3), ago(1100))
        // The dentist of 18 November is three weeks ago on 9 December.
        assertEquals(Ago.Weeks(3), agoOf(november.lastDay(rome), LocalDate.parse("2026-12-09")))
    }

    @Test
    fun `one all day that ended yesterday is past, says yesterday, and no more`() {
        val yesterday = allDay("Ferie", "2026-12-22")
        assertTrue(listOf(yesterday).apart(now, rome).open.isEmpty())
        assertNull(agoOf(yesterday.lastDay(rome), today))
        assertEquals(Said.AllDay(DayWord.Yesterday), yesterday.said(now, rome))
    }

    private fun found(one: Event, card: Boolean = false, day: LocalDate? = null) =
        Found.Event(one, one.said(now, rome), one.until(rome) > now, day, false, card)

    private val tomorrowFound = found(tomorrow, card = true)
    private val pastFound = listOf(november, may, lastYear).map { found(it) }

    @Test
    fun `with one open, the card and the row of those over at the end, and open those over under it`() {
        val rows = listOf(tomorrowFound) + pastFound
        assertTrue(folds(rows))
        assertEquals(
            listOf(EventsPiece.Row(tomorrowFound), EventsPiece.Past(3, open = false, others = false)),
            eventsPieces(rows, few = 1, all = false, open = false, past = PAST_FEW),
        )
        assertEquals(
            listOf(EventsPiece.Row(tomorrowFound), EventsPiece.Past(3, open = true, others = false)) + pastFound.map { EventsPiece.Row(it) },
            eventsPieces(rows, few = 1, all = false, open = true, past = PAST_FEW),
        )
    }

    @Test
    fun `three open are all there, more are behind Mostra altri, and those over never among them`() {
        val open = (1..5).map { found(event("Riunione", "2026-12-2${3 + it}T09:00", "2026-12-2${3 + it}T10:00"), card = it == 1) }
        val past = found(november)
        val three = open.take(3) + past
        assertEquals(open.take(3).map { EventsPiece.Row(it) } + EventsPiece.Past(1, false, false), eventsPieces(three, 3, all = false, open = false, past = PAST_FEW))
        val five = open + past
        assertEquals(open.take(3).map { EventsPiece.Row(it) } + listOf(EventsPiece.More(2), EventsPiece.Past(1, false, false)), eventsPieces(five, 3, all = false, open = false, past = PAST_FEW))
        // Mostra altri shows the open ones, and those over stay under their row.
        assertEquals(open.map { EventsPiece.Row(it) } + EventsPiece.Past(1, false, false), eventsPieces(five, 3, all = true, open = false, past = PAST_FEW))
        // It says how many are not there, as the row of those over does: of sixty to come, a full day, 57.
        val sixty = (0 until MOST_EVENTS).map { found(event("Turno", "2026-12-24T%02d:%d0".format(8 + it / 6, it % 6), "2026-12-24T%02d:%d5".format(8 + it / 6, it % 6)), card = it == 0) }
        assertEquals(EventsPiece.More(57), eventsPieces(sixty + past, 3, all = false, open = false, past = PAST_FEW)[3])
        // Where the calendar has more than those sixty, once all of them are there, how many: under the last of the open ones, over
        // the row of those over. Not before: «Mostra altri» is there.
        val beyond = eventsPieces(sixty + past, 3, all = true, open = false, past = PAST_FEW, left = 140)
        assertEquals(sixty.map { EventsPiece.Row(it) } + EventsPiece.Beyond(140, sixty.last()) + EventsPiece.Past(1, false, false), beyond)
        // Before, «Mostra altri» says that there are more than those: «57+».
        assertEquals(EventsPiece.More(57, plus = true), eventsPieces(sixty + past, 3, all = false, open = false, past = PAST_FEW, left = 140)[3])
        assertFalse(eventsPieces(sixty + past, 3, all = true, open = false, past = PAST_FEW).any { it is EventsPiece.Beyond })
        // Under a day that was typed, with none over, too: at the end of the group.
        val day = sixty.map { found(it.event, card = it.card, day = LocalDate.of(2026, 12, 24)) }
        assertFalse(folds(day))
        assertEquals(EventsPiece.Beyond(15, day.last()), eventsPieces(day, 3, all = true, open = false, past = PAST_FEW, left = 15).last())
        assertEquals(EventsPiece.More(57, plus = true), eventsPieces(day, 3, all = false, open = false, past = PAST_FEW, left = 15).last())
        assertEquals(Group.Events to "beyond", beyond.arrivals { it.id }[MOST_EVENTS])
    }

    @Test
    fun `with none open the last that was over is the card, and the row has the others`() {
        val card = found(november, card = true)
        val rows = listOf(card) + listOf(may, lastYear).map { found(it) }
        assertEquals(listOf(EventsPiece.Row(card), EventsPiece.Past(2, open = false, others = true)), eventsPieces(rows, 1, all = false, open = false, past = PAST_FEW))
        // Alone, it has no row under it.
        assertEquals(listOf(EventsPiece.Row(card)), eventsPieces(listOf(card), 1, all = false, open = false, past = PAST_FEW))
        assertEquals(1, listOf(Group.Events).few(Group.Events, coming = 0, over = true))
    }

    @Test
    fun `closed the row shows those over, open it names them, and under a card that is over the others`() {
        assertEquals(PastWords.Show, pastWords(open = false, others = false))
        assertEquals(PastWords.Named, pastWords(open = true, others = false))
        assertEquals(PastWords.ShowOthers, pastWords(open = false, others = true))
        assertEquals(PastWords.NamedOthers, pastWords(open = true, others = true))
        // Each of the four is said by one state alone: the row turned says the other words of the same row.
        assertEquals(4, listOf(false, true).flatMap { open -> listOf(false, true).map { others -> pastWords(open, others) } }.toSet().size)
    }

    @Test
    fun `open, five of those over, then all of them, fifty more at a time`() {
        val card = found(tomorrow, card = true)
        val over = (1..60).map { found(event("Dentista", "2025-0${1 + it % 9}-1${it % 10}T09:00", "2025-0${1 + it % 9}-1${it % 10}T09:30")) }
        val rows = listOf(card) + over
        val five = eventsPieces(rows, 1, all = false, open = true, past = PAST_FEW)
        assertEquals(listOf(EventsPiece.Row(card), EventsPiece.Past(60, true, false)) + over.take(5).map { EventsPiece.Row(it) } + EventsPiece.MorePast(55), five)
        val more = eventsPieces(rows, 1, all = false, open = true, past = morePast(PAST_FEW))
        assertEquals(PAST_FEW + PAST_MORE, more.count { it is EventsPiece.Row } - 1)
        assertEquals(EventsPiece.MorePast(5), more.last())
        val all = eventsPieces(rows, 1, all = false, open = true, past = morePast(morePast(PAST_FEW)))
        assertEquals(61, all.count { it is EventsPiece.Row })
        assertFalse(all.any { it is EventsPiece.MorePast })
    }

    @Test
    fun `under the title of a day those over are at the end, under their row, as for words`() {
        val coffee = event("Caffè", "2026-12-23T07:30", "2026-12-23T08:15")
        val lunch = event("Pranzo", "2026-12-23T13:00", "2026-12-23T14:00")
        val rows = listOf(found(lunch, card = true, day = today), found(coffee, day = today))
        assertTrue(folds(rows))
        assertEquals(listOf(EventsPiece.Row(rows[0]), EventsPiece.Past(1, open = false, others = false)), eventsPieces(rows, few = 1, all = false, open = false, past = PAST_FEW))
        assertEquals(1, listOf(Group.Events).few(Group.Events, coming = 1, over = false))
        assertEquals(3, listOf(Group.Events).few(Group.Events, coming = 0, over = false))
        assertEquals(3, listOf(Group.Events).few(Group.Events, coming = 7, over = true))
        assertFalse(folds(listOf(tomorrowFound)))
    }

    @Test
    fun `each thing under the title has a key of its own, and the rows that open under the row come after it`() {
        val rows = listOf(tomorrowFound) + pastFound
        val keys = eventsPieces(rows, 1, all = false, open = true, past = PAST_FEW).arrivals { it.id }
        assertEquals(listOf(tomorrowFound.id, Group.Events to "past") + pastFound.map { it.id }, keys)
        assertEquals(keys.size, keys.distinct().size)
        // What is over the row is where it was when it was closed.
        assertEquals(keys.take(2), eventsPieces(rows, 1, all = false, open = false, past = PAST_FEW).arrivals { it.id })
        // On the pane the events have those keys, and the groups under them theirs, as they had.
        val pane = listOf(Piece.Rows(Section(Group.Events, rows)), Piece.Rows(Section(Group.Files, listOf(pastFound[0]))))
        val all = pane.arrivals({ it.id }, { 1 }, own = { section -> if (section.group == Group.Events) keys else null })
        assertEquals(keys + pastFound[0].id, all)
    }

    @Test
    fun `with the card of a new event over them, the first event to come is a row`() {
        val plan = Section(Group.Plan, listOf(Found.Plan(writtenIn("cena sabato alle 20", now, rome, Locale.ITALY)!!, EventApp())))
        val events = Section(Group.Events, listOf(tomorrowFound) + pastFound, left = 4)
        fun Answers<Found>.events() = all.first { it.group == Group.Events }
        val under = Answers(listOf(plan, events)).underPlan().events()
        assertEquals(listOf(tomorrowFound.copy(card = false)) + pastFound, under.rows)
        // Each where it was, by the same key, with how many more the calendar has.
        assertEquals((listOf(tomorrowFound) + pastFound).map { it.id }, under.rows.map { it.id })
        assertEquals(4, under.left)
        // And so where the events came late, under the rest.
        assertFalse((Answers(listOf(plan), listOf(events)).underPlan().events().rows.first() as Found.Event).card)
        // Without the card of a new event all is as it was: the first to come is the card.
        assertEquals(listOf(tomorrowFound) + pastFound, Answers(listOf(events)).underPlan().events().rows)
        // Where nothing is to come the card is the last that was over, and it stays a card under that of a new event.
        val over = Section(Group.Events, listOf(found(november, card = true)) + pastFound.drop(1))
        assertEquals(over.rows, Answers(listOf(plan, over)).underPlan().events().rows)
        // Under the title of a day that was typed, the first of that day is a row too.
        val saturday = LocalDate.parse("2026-12-26")
        val day = Section(Group.Events, listOf(found(training[2], card = true, day = saturday)))
        assertEquals(listOf(found(training[2], day = saturday)), Answers(listOf(plan, day)).underPlan().events().rows)
        // The others are untouched.
        assertEquals(listOf(plan), Answers(listOf(plan, events)).underPlan().first.filter { it.group == Group.Plan })
    }
}
