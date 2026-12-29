package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.DayWord
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Every
import io.github.sirionero.myglass.events.Reading
import io.github.sirionero.myglass.events.Said
import io.github.sirionero.myglass.events.ahead
import io.github.sirionero.myglass.events.byTime
import io.github.sirionero.myglass.events.fills
import io.github.sirionero.myglass.events.firstByTime
import io.github.sirionero.myglass.events.going
import io.github.sirionero.myglass.events.monotonic
import io.github.sirionero.myglass.events.ofDay
import io.github.sirionero.myglass.events.said
import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.Diary
import io.github.sirionero.myglass.search.EventsPiece
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.InDiary
import io.github.sirionero.myglass.search.Maps
import io.github.sirionero.myglass.search.MOST_EVENTS
import io.github.sirionero.myglass.search.PAST_FEW
import io.github.sirionero.myglass.search.Planner
import io.github.sirionero.myglass.search.SHOW
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.When
import io.github.sirionero.myglass.search.Way
import io.github.sirionero.myglass.search.YEAR
import io.github.sirionero.myglass.search.byGo
import io.github.sirionero.myglass.search.day
import io.github.sirionero.myglass.search.dayAsked
import io.github.sirionero.myglass.search.eventsPieces
import io.github.sirionero.myglass.search.few
import io.github.sirionero.myglass.search.find
import io.github.sirionero.myglass.search.finding
import io.github.sirionero.myglass.search.nothing
import io.github.sirionero.myglass.search.offers
import io.github.sirionero.myglass.search.placeWay
import io.github.sirionero.myglass.search.whenIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** The events in the search: the words that ask for a time, what is found and in what order, who turns them on, and when the calendar is read. */
class SearchEventsTest {
    private val rome = ZoneId.of("Europe/Rome")

    /** Wednesday 23 December 2026, at nine in the morning. */
    private val now = at("2026-12-23T09:00")
    private val today = LocalDate.parse("2026-12-23")

    private fun at(time: String) = LocalDateTime.parse(time).atZone(rome).toInstant().toEpochMilli()

    private var ids = 0L

    private fun event(title: String?, begin: String, end: String, place: String? = null, series: Long? = null) =
        (++ids).let { Event(it, series ?: it, at(begin), at(end), false, title, place, null, if (series != null) Every.Week else null) }

    private val dentist = event("Dentista", "2026-12-24T12:30", "2026-12-24T13:00", "Studio Rossi")
    private val coffee = event("Caffè con Elena", "2026-12-23T08:30", "2026-12-23T10:15", "Bar Centrale")
    private val dinner = event("Cena della vigilia", "2026-12-24T20:30", "2026-12-24T23:00", "Via dei Mille 8")
    private val gym = event("Allenamento", "2026-12-26T10:00", "2026-12-26T11:30", "Palestra Delta")
    private val lastDentist = event("Dentista", "2026-11-15T18:00", "2026-11-15T18:30")
    private val monday = event("Riunione", "2026-12-28T09:00", "2026-12-28T10:00")
    private val tennis = listOf("2026-12-19", "2026-12-26", "2027-01-02").map { day -> event("Tennis", "${day}T18:00", "${day}T19:00", "Circolo Tennis Lame", series = 900) }
    private val diary = Diary(listOf(lastDentist, coffee, dentist, dinner, gym, monday) + tennis)

    private fun found(typed: String, most: Int = 20) = diary.find(Wanted(typed), now, rome, most)
    private fun titles(typed: String) = found(typed).map { it.event.title }

    @Test
    fun `only these words ask for a time, written whole, in Italian or in English`() {
        assertEquals(When.Coming, whenIn("impegni"))
        assertEquals(When.Coming, whenIn("Agenda"))
        assertEquals(When.Coming, whenIn(" appuntamenti "))
        assertEquals(When.Coming, whenIn("events"))
        assertEquals(When.Coming, whenIn("appointments"))
        assertEquals(When.In(0), whenIn("oggi"))
        assertEquals(When.In(0), whenIn("Today"))
        assertEquals(When.In(1), whenIn("domani"))
        assertEquals(When.In(1), whenIn("tomorrow"))
        assertEquals(When.In(2), whenIn("dopodomani"))
        assertEquals(When.In(2), whenIn("the day after tomorrow"))
        assertEquals(When.On(DayOfWeek.MONDAY), whenIn("lunedì"))
        assertEquals(When.On(DayOfWeek.MONDAY), whenIn("LUNEDI"))
        assertEquals(When.On(DayOfWeek.FRIDAY), whenIn("venerdì"))
        assertEquals(When.On(DayOfWeek.SUNDAY), whenIn("Sunday"))
        for (other in listOf("", "dom", "doman", "domani dentista", "impegno", "lunedi 28", "calendar", "agende")) assertNull(other, whenIn(other))
    }

    @Test
    fun `a day of the week is the next one, today if it is that`() {
        assertEquals(today, When.In(0).day(today))
        assertEquals(today.plusDays(2), When.In(2).day(today))
        assertEquals(LocalDate.parse("2026-12-28"), When.On(DayOfWeek.MONDAY).day(today))
        assertEquals(today, When.On(DayOfWeek.WEDNESDAY).day(today))
        assertEquals(LocalDate.parse("2026-12-29"), When.On(DayOfWeek.TUESDAY).day(today))
        assertNull(When.Coming.day(today))
        assertEquals(LocalDate.parse("2026-12-24"), dayAsked("domani", today))
        assertNull(dayAsked("dentista", today))
        assertNull(dayAsked("impegni", today))
    }

    @Test
    fun `the words of a day ask for one, and those of what comes do not, and for a day no app to download is looked for`() {
        for (typed in listOf("oggi", "domani", "dopodomani", "lunedì", "Sabato", "today", "tomorrow", "Sunday")) assertTrue(typed, dayAsked(typed, today) != null)
        // There an app for a calendar may be what somebody is after; and a word near one of a day is not one.
        for (typed in listOf("impegni", "agenda", "appuntamenti", "events", "domain", "domani dentista", "oggetti")) assertNull(typed, dayAsked(typed, today))
    }

    @Test
    fun `by a word of the title or of the place, the next first and then the last that is over`() {
        assertEquals(listOf("Dentista", "Dentista"), titles("dentista"))
        assertEquals(listOf(dentist, lastDentist), found("dent").map { it.event })
        assertEquals(listOf(false, false), found("dentista").map { it.byPlace })
        // Only in its place: its row says that too.
        assertEquals(listOf(InDiary(gym, byPlace = true)), found("palestra"))
        assertEquals(listOf(InDiary(dinner, byPlace = true)), found("via dei mille"))
        assertEquals(listOf(InDiary(coffee, byPlace = false)), found("elena"))
        // Never by what is not its title or its place.
        assertTrue(found("studio rossi").isNotEmpty())
        assertTrue(found("zebra").isEmpty())
        assertTrue(found("").isEmpty())
        // At most so many of those to come, and all those over, which are under a row of their own.
        assertEquals(listOf(dentist, lastDentist), found("dentista", most = 1).map { it.event })
    }

    @Test
    fun `of one that repeats, the next time, and among those over the last one`() {
        assertEquals(listOf(tennis[1], tennis[0]), found("tennis").map { it.event })
        assertEquals(listOf(tennis[1], tennis[0]), found("circolo").map { it.event })
    }

    @Test
    fun `the words of a time give those to come, or all those of that day`() {
        val coming = found("impegni").map { it.event }
        assertEquals(coffee, coming.first())
        assertFalse(lastDentist in coming)
        assertEquals(coming.sortedBy { it.begin }, coming)
        assertEquals(listOf(dentist, dinner), found("domani").map { it.event })
        assertEquals(listOf(false, false), found("domani").map { it.byPlace })
        assertEquals(listOf(coffee), found("oggi").map { it.event })
        assertEquals(listOf(monday), found("lunedì").map { it.event })
        assertTrue(found("martedì").isEmpty())
    }

    @Test
    fun `a full day is said whole, as many as sixty, the last of the evening too`() {
        // As on a real server: 21 events tomorrow, from eight in the morning to the party at half past ten, under a congress of
        // three days that is on tomorrow too.
        val congress = event("Convegno", "2026-12-23T09:00", "2026-12-25T18:00", "Fiera")
        val day = (0 until 21).map { n -> event("Impegno $n", "2026-12-24T%02d:%02d".format(8 + n * 2 / 3, n * 2 % 3 * 20), "2026-12-24T%02d:%02d".format(8 + n * 2 / 3, n * 2 % 3 * 20 + 15)) }
        val full = Diary(day.shuffled(java.util.Random(7)) + congress).find(Wanted("domani"), now, rome, MOST_EVENTS).map { it.event }
        assertEquals(22, full.size)
        assertEquals(day.last(), full.last())
        assertTrue(congress in full)
        // More than sixty: the first sixty, by time.
        val crowded = (0 until 70).map { n -> event("Turno $n", "2026-12-24T%02d:%02d".format(n / 6 + 7, n % 6 * 10), "2026-12-24T%02d:%02d".format(n / 6 + 7, n % 6 * 10 + 5)) }
        assertEquals(crowded.take(60), Diary(crowded.reversed()).find(Wanted("domani"), now, rome, MOST_EVENTS).map { it.event })
        assertEquals(60, Diary(crowded).find(Wanted("turno"), now, rome, MOST_EVENTS).size)
    }

    @Test
    fun `how many the sixty leave out is said, of a day, of those to come, and of the open ones for some words`() {
        val crowded = (0 until 75).map { n -> event("Turno $n", "2026-12-24T%02d:%02d".format(n / 6 + 7, n % 6 * 10), "2026-12-24T%02d:%02d".format(n / 6 + 7, n % 6 * 10 + 5)) }
        val over = (0 until 30).map { n -> event("Turno di ieri $n", "2026-12-22T%02d:00".format(n % 12 + 8), "2026-12-22T%02d:30".format(n % 12 + 8)) }
        val diary = Diary(crowded.shuffled(java.util.Random(3)) + over)
        fun left(typed: String) = diary.finding(Wanted(typed), now, rome, MOST_EVENTS).let { it.found.size to it.left }
        assertEquals(60 to 15, left("domani"))
        assertEquals(60 to 15, left("impegni"))
        // For words, those over are all there, under their row: only the open ones are counted.
        assertEquals(60 + 30 to 15, left("turno"))
        assertEquals(crowded.take(60), diary.finding(Wanted("turno"), now, rome, MOST_EVENTS).found.take(60).map { it.event })
        // Where all are there, nothing is left out.
        assertEquals(5 to 0, Diary(crowded.take(5)).finding(Wanted("turno"), now, rome, MOST_EVENTS).let { it.found.size to it.left })
        assertEquals(60 to 0, Diary(crowded.take(60)).finding(Wanted("domani"), now, rome, MOST_EVENTS).let { it.found.size to it.left })
        assertEquals(0 to 0, left("lunedì"))
        assertEquals(0 to 0, left(""))
        assertEquals(diary.find(Wanted("domani"), now, rome, MOST_EVENTS), diary.finding(Wanted("domani"), now, rome, MOST_EVENTS).found)
    }

    /** All day, as Android writes it: from the midnight in UTC of the first day to that after the last one. */
    private fun allDay(title: String, first: String, last: String) =
        (++ids).let { Event(it, it, utc(first), utc(last) + DAY, true, title, null, null, null) }

    private fun utc(day: String) = LocalDate.parse(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /** The last evening of the year, a Thursday, and what comes after it. */
    private val dinnerOfTheYear = event("Cenone", "2026-12-31T20:30", "2027-01-01T02:00", "Piazza Grande 3")
    private val lunch = event("Pranzo di Capodanno", "2027-01-01T13:00", "2027-01-01T15:00", "Trattoria del Ponte")
    private val shift = event("Turno di notte", "2027-01-01T22:00", "2027-01-02T06:00", "Ospedale Maggiore")
    private val flight = event("Volo per Lisbona", "2027-01-02T23:50", "2027-01-03T06:30")
    private val congress = event("Congresso", "2027-01-04T09:00", "2027-01-06T18:00", "Palazzo dei Congressi")
    private val holidays = allDay("Vacanze", "2027-01-02", "2027-01-06")
    private val newYear = Diary(listOf(dinnerOfTheYear, lunch, shift, flight, congress, holidays))

    private fun foundAt(typed: String, time: String) = newYear.find(Wanted(typed), at(time), rome, 20).map { it.event }

    @Test
    fun `an evening that goes on into the night is of the day it begins on, but today has what goes on`() {
        // The afternoon of the 31st: tomorrow is the lunch, as the first, and the dinner of tonight is of tonight.
        assertEquals(listOf(lunch, shift), foundAt("domani", "2026-12-31T16:00"))
        assertEquals(Said.Hours(DayWord.Tomorrow, lunch.begin, lunch.end), lunch.said(at("2026-12-31T16:00"), rome))
        assertEquals(listOf(dinnerOfTheYear), foundAt("oggi", "2026-12-31T16:00"))
        assertEquals(Said.From(DayWord.Today, dinnerOfTheYear.begin), dinnerOfTheYear.said(at("2026-12-31T16:00"), rome))
        // With only that dinner, tomorrow has nothing planned.
        assertTrue(Diary(listOf(dinnerOfTheYear)).find(Wanted("domani"), at("2026-12-31T16:00"), rome, 20).isEmpty())
        // While it goes on, it is now, and still not tomorrow.
        assertEquals(listOf(dinnerOfTheYear), foundAt("oggi", "2026-12-31T22:00"))
        assertEquals(listOf(lunch, shift), foundAt("domani", "2026-12-31T22:00"))
        // At one in the night it goes on: today has it first, «Adesso, fino alle 02:00», and so the name of today, Friday.
        for (typed in listOf("oggi", "venerdì", "today")) assertEquals(typed, listOf(dinnerOfTheYear, lunch, shift), foundAt(typed, "2027-01-01T01:00"))
        assertEquals(Said.Now(dinnerOfTheYear.end), dinnerOfTheYear.said(at("2027-01-01T01:00"), rome))
        // Tomorrow then is the 2nd: the holidays and the flight of that evening, and not the shift of the night before.
        assertEquals(listOf(holidays, flight), foundAt("domani", "2027-01-01T01:00"))
        // Over, it is of the evening it was.
        assertEquals(listOf(lunch, shift), foundAt("oggi", "2027-01-01T03:00"))
        // At four in the morning of the 2nd the shift goes on: it is the first of the day, under the line of the holidays.
        assertEquals(listOf(holidays, shift, flight), foundAt("oggi", "2027-01-02T04:00"))
        assertEquals(listOf(holidays, flight), foundAt("sabato", "2027-01-01T16:00"))
    }

    @Test
    fun `what is on more days is on each of them`() {
        // From the 31st: Sunday the 3rd has the holidays, and not the flight that lands; Monday to Wednesday the congress too.
        assertEquals(listOf(holidays), foundAt("domenica", "2026-12-31T16:00"))
        for (typed in listOf("lunedì", "martedì", "mercoledì")) assertEquals(typed, listOf(holidays, congress), foundAt(typed, "2026-12-31T16:00"))
        assertEquals(listOf(holidays, congress), foundAt("oggi", "2027-01-05T12:00"))
        assertEquals(Said.Until(DayWord.Tomorrow), congress.said(at("2027-01-05T12:00"), rome))
        // In the air at three in the morning the flight is of today too, after the holidays, which began before it; landed, it is not.
        assertEquals(listOf(holidays, flight), foundAt("oggi", "2027-01-03T03:00"))
        assertEquals(listOf(holidays), foundAt("oggi", "2027-01-03T09:00"))
    }

    @Test
    fun `of the events, what is over never mixes with what is to come`() {
        val shown = listOf(Group.Apps, Group.Events)
        // Under its own row: where nothing is to come, the last of it is the card, alone.
        assertEquals(1, shown.few(Group.Events, coming = 0, over = true))
        assertEquals(1, shown.few(Group.Events, coming = 1, over = true))
        assertEquals(2, shown.few(Group.Events, coming = 2, over = true))
        assertEquals(3, shown.few(Group.Events, coming = 7, over = true))
        // Where nothing is over, as in every group.
        assertEquals(3, shown.few(Group.Events, coming = 0))
        assertEquals(1, shown.few(Group.Events, coming = 1))
        assertEquals(3, shown.few(Group.Events, coming = 7))
    }

    @Test
    fun `who asks for a day is offered the events first, and else they come after the others`() {
        assertEquals(listOf(Group.Events, Group.House), offers("domani") { true })
        assertEquals(listOf(Group.Events, Group.People), offers("impegni") { it != Group.House })
        assertEquals(listOf(Group.House, Group.People), offers("dentista") { true })
        assertEquals(listOf(Group.Notices, Group.Events), offers("dentista") { it == Group.Notices || it == Group.Events })
        assertEquals(listOf(Group.House, Group.People), offers("domani") { it != Group.Events })
    }

    @Test
    fun `one yes to the calendar is for both, but what somebody said here stays`() {
        assertFalse(Group.Events in Choices())
        assertTrue(Group.Events in Choices().given(Group.Events))
        assertFalse(Group.Events in Choices().with(Group.Events, false).given(Group.Events))
        assertTrue(Group.Events in Choices().with(Group.Events, true).given(Group.Events))
        val other = Choices().with(Group.People, true)
        assertEquals(other.groups + ("Events" to true), other.given(Group.Events).groups)
    }

    /** A phone with these maps: the one that opens a place by itself, if any. */
    private class Phone(override val first: String?, override val any: Boolean) : Maps {
        override fun takes(app: String, action: String, address: String) = false
    }

    @Test
    fun `the arrow shows the place on the map, with only the words of the calendar, and there is none without a map`() {
        assertEquals(Way(SHOW, "geo:0,0?q=Via%20dei%20Mille%208", "org.maps"), placeWay("Via dei Mille 8", Phone("org.maps", true)))
        assertEquals(Way(SHOW, "geo:0,0?q=Bar%20%28Centrale%29%26x%3D1", null), placeWay("Bar (Centrale)&x=1", Phone(null, true)))
        assertNull(placeWay("Via dei Mille 8", Phone(null, false)))
    }

    @Test(timeout = 20_000)
    fun `while the events are off the calendar is never read nor watched, and while they are kept a change reads them again`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val asked = CopyOnWriteArrayList<Pair<Long, Long>>()
        val changed = AtomicInteger()
        val calendar = MutableSharedFlow<Unit>()
        var there = listOf(dentist)
        val planner = Planner(scope, { from, to, _ -> asked += from to to; there }, { calendar }, clock = { now }) { changed.incrementAndGet() }
        try {
            planner.turn(false)
            assertTrue(planner.now().events.isEmpty())
            delay(50)
            assertTrue(asked.isEmpty())
            assertEquals(0, calendar.subscriptionCount.value)
            // On, it reads nothing until somebody types.
            planner.turn(true)
            delay(50)
            assertTrue(asked.isEmpty())
            planner.refresh()
            assertEquals(listOf(dentist), planner.now().events)
            assertEquals(listOf(now - YEAR to now + YEAR), asked.toList())
            withTimeout(5_000) { calendar.subscriptionCount.first { it == 1 } }
            there = listOf(dentist, dinner)
            calendar.emit(Unit)
            withTimeout(5_000) { while (changed.get() == 0) delay(10) }
            assertEquals(listOf(dentist, dinner), planner.now().events)
            assertEquals(2, asked.size)
            // Let go after the search: not watched any more, and read again the next time.
            planner.drop()
            withTimeout(5_000) { calendar.subscriptionCount.first { it == 0 } }
            planner.refresh()
            assertEquals(listOf(dentist, dinner), planner.now().events)
            assertEquals(3, asked.size)
            // Turned off: nothing is kept, nothing watched.
            planner.turn(false)
            withTimeout(5_000) { calendar.subscriptionCount.first { it == 0 } }
            assertTrue(planner.now().events.isEmpty())
            assertEquals(3, asked.size)
        } finally {
            scope.cancel()
        }
    }

    @Test(timeout = 20_000)
    fun `a change of the calendar that leaves the events as they were makes nobody look again`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val asked = AtomicInteger()
        val changed = AtomicInteger()
        val calendar = MutableSharedFlow<Unit>()
        // Each time new events with the same words, as Android gives them.
        var there = listOf(dentist)
        val planner = Planner(scope, { _, _, _ -> asked.incrementAndGet(); there.map { it.copy() } }, { calendar }, clock = { now }) { changed.incrementAndGet() }
        try {
            planner.refresh()
            assertEquals(listOf(dentist), planner.now().events)
            withTimeout(5_000) { calendar.subscriptionCount.first { it == 1 } }
            // A reminder that rings, or a calendar of another colour: Android says that the calendar changed, and the events are the same.
            calendar.emit(Unit)
            withTimeout(5_000) { while (asked.get() < 2) delay(10) }
            delay(300)
            assertEquals(0, changed.get())
            // One that is not as it was is told.
            there = listOf(dentist.copy(title = "Dentista Bianchi"))
            calendar.emit(Unit)
            withTimeout(5_000) { while (changed.get() == 0) delay(10) }
            assertEquals(listOf("Dentista Bianchi"), planner.now().events.map { it.title })
            // And the same again, once that was given, is not.
            calendar.emit(Unit)
            withTimeout(5_000) { while (asked.get() < 4) delay(10) }
            delay(300)
            assertEquals(1, changed.get())
            // A calendar that could not be read and an empty one don't say the same: the second says that nothing is planned. Nor does
            // a phone with no calendar to read.
            assertFalse(Diary(emptyList(), Reading.Unread).sameAs(Diary(emptyList())))
            assertFalse(Diary(emptyList(), Reading.NoCalendar).sameAs(Diary(emptyList())))
            assertFalse(Diary(emptyList()).sameAs(null))
        } finally {
            scope.cancel()
        }
    }

    /** An app that syncs, as DAVx5 does, writes its rows one after the other, and Android says that the calendar changed for each. */
    @Test(timeout = 30_000)
    fun `a calendar that changes many times in a row is read again once, when it is still`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val asked = AtomicInteger()
        val changed = AtomicInteger()
        val calendar = MutableSharedFlow<Unit>()
        var there = listOf(dentist)
        val planner = Planner(scope, { _, _, _ -> asked.incrementAndGet(); there }, { calendar }, clock = { now }) { changed.incrementAndGet() }
        try {
            planner.refresh()
            assertEquals(listOf(dentist), planner.now().events)
            withTimeout(5_000) { calendar.subscriptionCount.first { it == 1 } }
            // Twenty writes a tenth of a second apart, the last of which brings the dinner: read once more, and not twenty times.
            repeat(20) {
                if (it == 19) there = listOf(dentist, dinner)
                calendar.emit(Unit)
                delay(100)
            }
            withTimeout(10_000) { while (changed.get() == 0) delay(10) }
            assertEquals(2, asked.get())
            assertEquals(listOf(dentist, dinner), planner.now().events)
        } finally {
            scope.cancel()
        }
    }

    /**
     * What was found changes by itself as one of them begins or ends, and at midnight (nextChange): whoever typed is told then, and
     * finds it again, as after a change of the calendar. «DOMANI» was kept over the rows of today across midnight, and a line went on
     * having what was over. Here on a clock that goes as the real one does, from 300 ms before.
     */
    @Test(timeout = 20_000)
    fun `what was found is found again by itself as one of them ends, and at midnight, while it is watched`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val changed = AtomicInteger()
        var from = now
        var started = System.currentTimeMillis()
        val clock = { from + System.currentTimeMillis() - started }
        fun from(time: Long) {
            from = time
            started = System.currentTimeMillis()
        }
        val brief = Event(990, 990, now - 3_600_000, now + 300, false, "Caffè con Elena", null, null, null)
        val planner = Planner(scope, { _, _, _ -> listOf(brief, dentist) }, { MutableSharedFlow() }, clock = clock) { changed.incrementAndGet() }
        try {
            planner.refresh()
            // Words that find none of them: nothing of what is shown changes, and nobody is told.
            from(now)
            assertTrue(planner.find(Wanted("zanzibar"), clock(), rome, MOST_EVENTS).second.found.isEmpty())
            delay(600)
            assertEquals(0, changed.get())
            // The coffee ends in 300 ms: then whoever typed is told, once; found again, the next change is at midnight, hours away.
            from(now)
            assertEquals(listOf(brief), planner.find(Wanted("caffè"), clock(), rome, MOST_EVENTS).second.found.map { it.event })
            withTimeout(5_000) { while (changed.get() == 0) delay(10) }
            assertTrue(clock() >= brief.end)
            planner.find(Wanted("caffè"), clock(), rome, MOST_EVENTS)
            delay(600)
            assertEquals(1, changed.get())
            // At midnight, also of a day that has nothing: «domani» on Thursday at 23:59:59.7 is of another day 300 ms later.
            from(at("2026-12-24T23:59:59.700"))
            assertTrue(planner.find(Wanted("domani"), clock(), rome, MOST_EVENTS).second.found.isEmpty())
            withTimeout(5_000) { while (changed.get() == 1) delay(10) }
            assertEquals(2, changed.get())
            // Let go after the search, or turned off: nobody is told any more.
            from(now)
            planner.find(Wanted("caffè"), clock(), rome, MOST_EVENTS)
            planner.drop()
            delay(600)
            planner.refresh()
            from(now)
            planner.find(Wanted("caffè"), clock(), rome, MOST_EVENTS)
            planner.turn(false)
            delay(600)
            assertEquals(2, changed.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a calendar that can't be read finds nothing, and is not one in which nothing is planned`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val planner = Planner(scope, { _, _, _ -> null }, { MutableSharedFlow() }, clock = { now }) {}
            planner.refresh()
            val unread = planner.now()
            assertTrue(unread.events.isEmpty())
            assertTrue(unread.find(Wanted("domani"), now, rome, 20).isEmpty())
            // Of a day typed it says nothing, as with the events off: «Niente in programma» is for one that was read.
            assertEquals(Reading.Unread, unread.reading)
            val empty = Planner(scope, { _, _, _ -> emptyList() }, { MutableSharedFlow() }, clock = { now }) {}
            empty.refresh()
            assertEquals(Reading.Read, empty.now().reading)
            assertEquals(Reading.Read, diary.reading)
        } finally {
            scope.cancel()
        }
    }

    /**
     * A phone with no calendar, as one with Fossify Calendar and no account: Android reads nothing, as from an empty calendar. Where
     * two years have nothing the calendars are counted, and with none a day typed says that there is no calendar to read.
     */
    @Test(timeout = 20_000)
    fun `where two years have nothing the calendars are counted, and a calendar that comes is told`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val counted = AtomicInteger()
        val changed = AtomicInteger()
        val calendar = MutableSharedFlow<Unit>()
        var calendars = 0
        var there = emptyList<Event>()
        val planner = Planner(scope, { _, _, _ -> there }, { calendar }, clock = { now }, calendars = { counted.incrementAndGet(); calendars }) { changed.incrementAndGet() }
        try {
            planner.refresh()
            assertEquals(Reading.NoCalendar, planner.now().reading)
            assertEquals(1, counted.get())
            withTimeout(5_000) { calendar.subscriptionCount.first { it == 1 } }
            // A calendar comes, with nothing in it: the events are the same, and whoever typed is told, for «Niente in programma».
            calendars = 1
            calendar.emit(Unit)
            withTimeout(5_000) { while (changed.get() == 0) delay(10) }
            assertEquals(Reading.Read, planner.now().reading)
            assertEquals(2, counted.get())
            // With something in it they are not counted.
            there = listOf(dentist)
            calendar.emit(Unit)
            withTimeout(5_000) { while (changed.get() < 2) delay(10) }
            assertEquals(listOf(dentist), planner.now().events)
            assertEquals(2, counted.get())
        } finally {
            scope.cancel()
        }
    }

    private fun rows(found: List<InDiary>) =
        found.mapIndexed { at, one -> Found.Event(one.event, one.event.said(now, rome), one.event.ahead(now, rome), null, one.byPlace, card = at == 0) }

    /**
     * Words that find some open events in the year and none over (or none open and only the one over that is the card), and that have
     * some over from one to five years back: what is further back is waited for in the time of the letter, so the row of those over is
     * in the first answer, and does not come under the card a moment after it, pushing all that is under it down. Later than that, the
     * year goes alone, as before, and whoever had it is told once.
     */
    @Test(timeout = 20_000)
    fun `the row of those over comes with the first answer where further back is read in the time of the letter`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val next = event("Dentista", "2027-01-12T15:00", "2027-01-12T15:30")
            val last = event("Dentista", "2026-11-15T18:00", "2026-11-15T18:30")
            val long = event("Dentista", "2023-11-10T17:30", "2023-11-10T18:00")
            // Further back comes 100 ms after Android has served the year, as on Android 15, which serves one at a time.
            val told = AtomicInteger()
            val planner = Planner(scope, { _, _, said -> said(); listOf(next) }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> Thread.sleep(100); listOf(long) }) { told.incrementAndGet() }
            planner.refresh()
            val (diary, found) = planner.find(Wanted("dentista"), now, rome, MOST_EVENTS, until = monotonic() + 500)
            assertEquals(listOf(next, long), found.found.map { it.event })
            assertEquals(listOf(next, long), diary.events)
            val first = rows(found.found)
            assertEquals(listOf(EventsPiece.Row(first[0]), EventsPiece.Past(1, open = false, others = false)), eventsPieces(first, 3, all = false, open = false, past = PAST_FEW))
            // Whoever had it has all of it: nobody is told to look again.
            delay(200)
            assertEquals(0, told.get())
            // None open, and only the one over that is the card: the row of the others comes in time as well.
            val card = Planner(scope, { _, _, said -> said(); listOf(last) }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> Thread.sleep(100); listOf(long) }) {}
            card.refresh()
            val over = rows(card.find(Wanted("dentista"), now, rome, MOST_EVENTS, until = monotonic() + 500).second.found)
            assertEquals(listOf(last, long), over.map { it.event })
            assertEquals(listOf(EventsPiece.Row(over[0]), EventsPiece.Past(1, open = false, others = true)), eventsPieces(over, 3, all = false, open = false, past = PAST_FEW))
            // Where the year has that row already nothing is waited for, however long the letter may wait.
            val held = CountDownLatch(1)
            val both = Planner(scope, { _, _, said -> said(); listOf(last, next) }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> held.await(10, TimeUnit.SECONDS); listOf(long) }) {}
            both.refresh()
            assertEquals(listOf(next, last), withTimeout(1_000) { both.find(Wanted("dentista"), now, rome, MOST_EVENTS, until = monotonic() + 5_000) }.second.found.map { it.event })
            held.countDown()
            // Further back that comes after the time of the letter: the year goes alone, at that time and not later, and whoever had it
            // is told once, when it comes; then it has all of it.
            val late = CountDownLatch(1)
            val after = AtomicInteger()
            val slow = Planner(scope, { _, _, said -> said(); listOf(next) }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> late.await(10, TimeUnit.SECONDS); listOf(long) }) { after.incrementAndGet() }
            slow.refresh()
            val asked = monotonic()
            val alone = slow.find(Wanted("dentista"), now, rome, MOST_EVENTS, until = asked + 150).second
            val took = monotonic() - asked
            assertEquals(listOf(next), alone.found.map { it.event })
            assertTrue("$took ms", took in 140L..1_000L)
            late.countDown()
            withTimeout(5_000) { while (after.get() == 0) delay(10) }
            delay(100)
            assertEquals(1, after.get())
            assertEquals(listOf(next, long), slow.find(Wanted("dentista"), now, rome, MOST_EVENTS, until = monotonic() + 150).second.found.map { it.event })
            // Without a time, as before: the year at once.
            val none = CountDownLatch(1)
            val untimed = Planner(scope, { _, _, said -> said(); listOf(next) }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> none.await(10, TimeUnit.SECONDS); listOf(long) }) {}
            untimed.refresh()
            assertEquals(listOf(next), withTimeout(1_000) { untimed.find(Wanted("dentista"), now, rome, MOST_EVENTS) }.second.found.map { it.event })
            none.countDown()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `with no calendar to read a day typed and those to come say so, and other words nothing`() {
        val tomorrow = today.plusDays(1)
        val none = Diary(emptyList(), Reading.NoCalendar)
        assertEquals(Found.NoCalendar(tomorrow), none.nothing("domani", tomorrow))
        for (typed in listOf("impegni", "appuntamenti", "agenda", "events", "appointments")) assertEquals(typed, Found.NoCalendar(null), none.nothing(typed, null))
        assertNull(none.nothing("dentista", null))
        assertFalse("its why is only for a finger", Found.NoCalendar(tomorrow).byGo)
        // With a calendar in which nothing is planned, that, under the day; and only there: those to come say nothing, as before.
        assertEquals(Found.Free(tomorrow), Diary(emptyList()).nothing("domani", tomorrow))
        assertNull(Diary(emptyList()).nothing("impegni", null))
        assertNull(Diary(emptyList()).nothing("dentista", null))
        // Of one that could not be read nothing is known, of any day.
        assertNull(Diary(emptyList(), Reading.Unread).nothing("domani", tomorrow))
        assertNull(Diary(emptyList(), Reading.Unread).nothing("impegni", null))
    }

    @Test
    fun `a year back and a year ahead`() {
        assertEquals(365 * DAY, YEAR)
    }

    /** All day, as Android writes it: from the midnight of the first day in UTC to that of the day after the last one. */
    private fun allDay(title: String, first: LocalDate, last: LocalDate = first) = (++ids).let {
        Event(it, it, first.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), last.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), true, title, null, null, null)
    }

    /**
     * A year of a full calendar, 6,600 times as one kept in sync with a server has them: seventeen a day with their hours, a birthday
     * every three days, a convention of four days every two weeks, five that repeat every week. What a day, those to come and some
     * words find there, with what is under the title of the events, takes this long at most, on a machine of GitHub, which is not a
     * phone: the search does it away from the main thread, and it was so before a day had its line.
     */
    @Test
    fun `a year of 6600 events is found and laid out in a few milliseconds`() {
        val random = java.util.Random(11)
        val titles = listOf(
            "Dentista", "Riunione di reparto", "Spesa al mercato", "Piscina", "Telefonata alla nonna", "Cena con Paolo", "Corso di inglese",
            "Revisione dell'auto", "Allenamento", "Colazione con Marta", "Call con il cliente", "Pranzo con i colleghi",
        )
        val places = listOf("Studio Rossi", "Palestra Delta", "Via dei Mille 8", null, null)
        val first = LocalDate.parse("2026-06-23")
        val year = buildList {
            for (n in 0 until 365) {
                val day = first.plusDays(n.toLong())
                repeat(17) { at ->
                    val hour = 7 + at * 15 / 17
                    val minute = random.nextInt(4) * 15
                    add(event(titles[random.nextInt(titles.size)], "${day}T%02d:%02d".format(hour, minute), "${day}T%02d:%02d".format(hour, minute + 10), places[random.nextInt(places.size)]))
                }
                if (n % 3 == 0) add(allDay("Compleanno di Giulia", day))
                if (n % 14 == 0) add(allDay("Convegno a Milano", day, day.plusDays(3)))
                if (n % 7 == 0) for (series in 0 until 5) add(event("Tennis $series", "${day}T%02d:00".format(18 + series % 3), "${day}T%02d:45".format(18 + series % 3), series = 5_000L + series))
            }
        }.take(6_600)
        assertEquals(6_600, year.size)
        val diary = Diary(year.shuffled(java.util.Random(5)))
        val typed = listOf("oggi", "domani", "dopodomani", "lunedì", "impegni", "dentista", "d", "de", "riunione di", "via dei mille")
        fun laid(text: String): Int {
            val finding = diary.finding(Wanted(text), now, rome, MOST_EVENTS)
            return eventsPieces(rows(finding.found), 3, all = false, open = false, past = PAST_FEW, left = finding.left).size
        }
        repeat(10) { typed.forEach(::laid) }
        val times = typed.associateWith { text ->
            List(5) {
                val start = System.nanoTime()
                laid(text)
                (System.nanoTime() - start) / 1e6
            }.min()
        }
        println("search: a year of 6,600 events: " + times.entries.joinToString { (text, ms) -> "«$text» %.2f ms".format(java.util.Locale.ROOT, ms) })
        // Some 2 ms here at the most, and a tenth of a millisecond for a day; ten times as long would be something else.
        val most = times.values.max()
        assertTrue("$most ms", most < 25)
        // And in the same run, the short ways against the long ones that they stand for, which the search took before the line: a
        // day by the moments of each first (ofDay), and of those to come only the first sixty put in order (firstByTime). Here a
        // day eleven times as fast, the sixty twice and a half (0.06 against 0.69 ms, 0.10 against 0.24): with the long ways again
        // they would be as fast as those.
        fun fastest(work: () -> Any): Double {
            repeat(20) { work() }
            return List(15) {
                val start = System.nanoTime()
                work()
                (System.nanoTime() - start) / 1e6
            }.min()
        }
        val coming = year.filter { it.ahead(now, rome) }
        val day = fastest { year.ofDay(today, now, rome) }
        val dayLong = fastest { year.filter { it.fills(today, rome) || it.going(now, rome) } }
        val sixty = fastest { coming.firstByTime(rome, MOST_EVENTS) }
        val sixtyLong = fastest { coming.byTime(rome).take(MOST_EVENTS) }
        println("search: the short ways: a day %.2f ms, the long way %.2f; the first sixty %.2f ms, the long way %.2f".format(java.util.Locale.ROOT, day, dayLong, sixty, sixtyLong))
        assertEquals(year.filter { it.fills(today, rome) || it.going(now, rome) }, year.ofDay(today, now, rome))
        assertTrue("a day $day ms, the long way $dayLong", day * 3 < dayLong)
        assertTrue("the first sixty $sixty ms, the long way $sixtyLong", sixty * 1.2 < sixtyLong)
    }
}
