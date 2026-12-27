package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Every
import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.Diary
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.InDiary
import io.github.sirionero.myglass.search.Maps
import io.github.sirionero.myglass.search.Planner
import io.github.sirionero.myglass.search.SHOW
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.When
import io.github.sirionero.myglass.search.Way
import io.github.sirionero.myglass.search.YEAR
import io.github.sirionero.myglass.search.day
import io.github.sirionero.myglass.search.dayAsked
import io.github.sirionero.myglass.search.few
import io.github.sirionero.myglass.search.find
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
import java.util.concurrent.CopyOnWriteArrayList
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
    fun `the words of a day ask for one, and those of what comes do not, for with a day no app to download is looked for`() {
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
        assertEquals(1, found("dentista", most = 1).size)
    }

    @Test
    fun `of one that repeats, the next time`() {
        assertEquals(listOf(tennis[1]), found("tennis").map { it.event })
        assertEquals(listOf(tennis[1]), found("circolo").map { it.event })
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
    fun `of the events, what is over is there only where nothing is to come`() {
        val shown = listOf(Group.Apps, Group.Events)
        assertEquals(3, shown.few(Group.Events, coming = 0))
        assertEquals(1, shown.few(Group.Events, coming = 1))
        assertEquals(2, shown.few(Group.Events, coming = 2))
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
        val planner = Planner(scope, { from, to -> asked += from to to; there }, { calendar }, clock = { now }) { changed.incrementAndGet() }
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
        val planner = Planner(scope, { _, _ -> asked.incrementAndGet(); there.map { it.copy() } }, { calendar }, clock = { now }) { changed.incrementAndGet() }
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
            // A calendar that could not be read and an empty one don't say the same: the second says that nothing is planned.
            assertFalse(Diary(emptyList(), read = false).sameAs(Diary(emptyList())))
            assertFalse(Diary(emptyList()).sameAs(null))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a calendar that can't be read finds nothing, and is not one in which nothing is planned`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val planner = Planner(scope, { _, _ -> null }, { MutableSharedFlow() }, clock = { now }) {}
            planner.refresh()
            val unread = planner.now()
            assertTrue(unread.events.isEmpty())
            assertTrue(unread.find(Wanted("domani"), now, rome, 20).isEmpty())
            // Of a day typed it says nothing, as with the events off: «Niente in programma» is for one that was read.
            assertFalse(unread.read)
            val empty = Planner(scope, { _, _ -> emptyList() }, { MutableSharedFlow() }, clock = { now }) {}
            empty.refresh()
            assertTrue(empty.now().read)
            assertTrue(diary.read)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `a year back and a year ahead`() {
        assertEquals(365 * DAY, YEAR)
    }
}
