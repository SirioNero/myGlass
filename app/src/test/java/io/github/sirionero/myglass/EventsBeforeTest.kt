package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.BACK
import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.Entry
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Every
import io.github.sirionero.myglass.events.Reading
import io.github.sirionero.myglass.events.between
import io.github.sirionero.myglass.events.lengthOf
import io.github.sirionero.myglass.events.over
import io.github.sirionero.myglass.events.time
import io.github.sirionero.myglass.events.until
import io.github.sirionero.myglass.search.Planner
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.YEAR
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

/** What the search reads of the events from further back than a year, from the table of the events. Nobody here is anybody. */
class EventsBeforeTest {
    private val rome = ZoneId.of("Europe/Rome")
    private val now = at("2026-12-23T09:00")

    private fun at(time: String) = LocalDateTime.parse(time).atZone(rome).toInstant().toEpochMilli()

    private fun row(id: Long, start: Long, end: Long?, length: String? = null, last: Long? = end, original: Long? = null, rule: String? = null, allDay: Boolean = false) =
        Entry(id, start, end, length, last, allDay, "Dentista", null, null, original, rule, null)

    @Test
    fun `how long one that repeats lasts each time, as Android writes it`() {
        assertEquals(3_600_000L, lengthOf("P3600S"))
        assertEquals(3_600_000L, lengthOf("PT1H"))
        assertEquals(5_400_000L, lengthOf("PT1H30M"))
        assertEquals(DAY, lengthOf("P1D"))
        assertEquals(14 * DAY, lengthOf("P2W"))
        assertEquals(DAY + 2 * 3_600_000L, lengthOf("p1dt2h"))
        assertEquals(1_800_000L, lengthOf("-PT30M"))
        for (wrong in listOf(null, "", "P", "PT", "1H", "P1Y", "PxD", "P1.5H")) assertNull("$wrong", lengthOf(wrong))
    }

    @Test
    fun `of a row that does not repeat its time, of one that repeats and is over its last time, and none for one that never ends`() {
        val single = row(1, at("2021-03-02T10:00"), at("2021-03-02T10:30")).time()!!
        assertEquals(listOf(at("2021-03-02T10:00"), at("2021-03-02T10:30")), listOf(single.begin, single.end))
        assertFalse(single.repeats)
        // One time changed of one that repeats is of that one's series.
        val changed = row(2, at("2021-03-09T11:00"), at("2021-03-09T11:30"), original = 7).time()!!
        assertEquals(7L, changed.series)
        assertEquals(Every.Other, changed.every)
        val ended = row(3, at("2020-01-07T18:00"), null, "P3600S", at("2021-06-29T19:00"), rule = "FREQ=WEEKLY;UNTIL=20210629T170000Z").time()!!
        assertEquals(listOf(at("2021-06-29T18:00"), at("2021-06-29T19:00")), listOf(ended.begin, ended.end))
        assertEquals(Every.Week, ended.every)
        assertEquals(3L, ended.series)
        assertNull(row(4, at("2020-01-07T18:00"), null, "P3600S", null, rule = "FREQ=WEEKLY").time())
        assertNull(row(5, at("2020-01-07T18:00"), null, "P1Y", at("2021-06-29T19:00"), rule = "FREQ=WEEKLY;COUNT=3").time())
        // Without its end, what Android says of its last moment.
        assertEquals(at("2021-03-02T11:00"), row(6, at("2021-03-02T10:00"), null, last = at("2021-03-02T11:00")).time()!!.end)
    }

    @Test
    fun `what is read from further back and what the year gives are never the same, and leave nothing between them`() {
        val random = Random(28)
        val from = now - BACK
        val to = now - YEAR
        val all = (1..3000).map { id ->
            val begin = from - 10 * DAY + random.nextLong(BACK + 20 * DAY)
            if (random.nextInt(5) == 0) {
                val day = LocalDate.ofInstant(Instant.ofEpochMilli(begin), ZoneOffset.UTC).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                row(id.toLong(), day, day + DAY * (1 + random.nextInt(3)), allDay = true)
            } else {
                row(id.toLong(), begin, begin + random.nextLong(4 * 3_600_000L))
            }
        }
        val times = all.mapNotNull { it.time() }
        val further = all.over(from, to, rome).map { it.id }.toSet()
        val year = times.between(to, now + YEAR, rome).map { it.id }.toSet()
        assertTrue(further.isNotEmpty())
        assertTrue(further.intersect(year).isEmpty())
        for (one in times) assertEquals("${one.id}", one.until(rome) > from, one.id in further || one.id in year)
    }

    private val year = listOf(Event(1, 1, at("2026-11-18T18:00"), at("2026-11-18T18:30"), false, "Dentista", null, null, null))
    private val back = listOf(Event(2, 2, at("2023-11-10T17:30"), at("2023-11-10T18:00"), false, "Dentista", null, null, null))

    @Test(timeout = 20_000)
    fun `what is over from further back is read with the year, at the same time, and where it can't be the year is all there is`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            // Further back is asked once Android has what the year asked for, not before: then each waits until the other has begun,
            // and one after the other the first would wait in vain. Further back is read first here, and comes with the year.
            val both = CountDownLatch(2)
            val read = CountDownLatch(1)
            val together = CopyOnWriteArrayList<Boolean>()
            val asked = CopyOnWriteArrayList<Pair<Long, Long>>()
            val first = CopyOnWriteArrayList<Boolean>()
            fun meet() {
                both.countDown()
                together += both.await(5, TimeUnit.SECONDS)
            }
            val told = AtomicInteger()
            val planner = Planner(scope, { _, _, said ->
                Thread.sleep(50)
                first += asked.isEmpty()
                said()
                meet()
                read.await(5, TimeUnit.SECONDS)
                Thread.sleep(100)
                year
            }, { MutableSharedFlow() }, clock = { now }, before = { from, to ->
                asked += from to to
                meet()
                read.countDown()
                back
            }) { told.incrementAndGet() }
            planner.turn(false)
            assertTrue(planner.now().events.isEmpty())
            delay(50)
            assertTrue(asked.isEmpty())
            planner.turn(true)
            planner.refresh()
            assertEquals(year + back, planner.now().events)
            assertEquals(listOf(true, true), together.toList())
            assertEquals(listOf(true), first.toList())
            assertEquals(listOf(now - BACK to now - YEAR), asked.toList())
            // Nobody is told of what they were given already.
            delay(100)
            assertEquals(0, told.get())
            // Further back can't be read: the year is all there is, and it was read.
            val alone = Planner(scope, { _, _, _ -> year }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> null }) {}
            alone.refresh()
            assertEquals(year, alone.now().events)
            assertEquals(Reading.Read, alone.now().reading)
            // The year can't be read: nothing was, whatever is further back.
            val none = Planner(scope, { _, _, _ -> null }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> back }) {}
            none.refresh()
            assertTrue(none.now().events.isEmpty())
            assertEquals(Reading.Unread, none.now().reading)
        } finally {
            scope.cancel()
        }
    }

    private val accountant = listOf(Event(3, 3, at("2024-03-04T10:00"), at("2024-03-04T11:00"), false, "Commercialista", null, null, null))

    /** Waits until [done], as long as a test may: what comes on another thread, as Android 15 gives what is further back after the year. */
    private suspend fun until(done: () -> Boolean) {
        repeat(500) { if (done()) return else delay(10) }
        assertTrue("it did not come", done())
    }

    @Test(timeout = 20_000)
    fun `the first answer does not wait for what is further back, which comes once, and then all have it`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val late = CountDownLatch(1)
            val told = AtomicInteger()
            val planner = Planner(scope, { _, _, said -> said(); year }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> late.await(10, TimeUnit.SECONDS); back }) { told.incrementAndGet() }
            planner.refresh()
            // The year alone, at once: further back is still being read.
            assertEquals(year, planner.now().events)
            assertEquals(year, planner.now().events)
            assertEquals(0, told.get())
            late.countDown()
            // Who was given the year alone is told, once; then what is asked has all of it.
            until { told.get() == 1 }
            assertEquals(year + back, planner.now().events)
            assertEquals(year + back, planner.whole().events)
            delay(100)
            assertEquals(1, told.get())
            // Nobody asked before it came: nobody is told, and the first answer has all.
            val after = CountDownLatch(1)
            val quiet = AtomicInteger()
            val other = Planner(scope, { _, _, _ -> year }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> after.await(10, TimeUnit.SECONDS); back }) { quiet.incrementAndGet() }
            other.refresh()
            after.countDown()
            assertEquals(year + back, other.whole().events)
            assertEquals(year + back, other.now().events)
            delay(100)
            assertEquals(0, quiet.get())
            // Further back has nothing, or can't be read: the year is all there is, and nobody is told.
            for (nothing in listOf(emptyList<Event>(), null)) {
                val empty = CountDownLatch(1)
                val none = AtomicInteger()
                val alone = Planner(scope, { _, _, _ -> year }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> empty.await(10, TimeUnit.SECONDS); nothing }) { none.incrementAndGet() }
                alone.refresh()
                assertEquals(year, alone.now().events)
                empty.countDown()
                assertEquals(year, alone.whole().events)
                delay(100)
                assertEquals(0, none.get())
            }
        } finally {
            scope.cancel()
        }
    }

    @Test(timeout = 20_000)
    fun `words that the year has none of wait for what is further back, and no other words do`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val late = CountDownLatch(1)
            val planner = Planner(scope, { _, _, said -> said(); year }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> late.await(10, TimeUnit.SECONDS); back + accountant }) {}
            planner.refresh()
            // Words that the year has: at once, with what is there.
            val (_, dentist) = withTimeout(2_000) { planner.find(Wanted("dentista"), now, rome, 60) }
            assertEquals(year, dentist.found.map { it.event })
            // The words of a time never look further back, nor do no words: what they find is there at once, also nothing.
            assertTrue(withTimeout(2_000) { planner.find(Wanted("domani"), now, rome, 60) }.second.found.isEmpty())
            assertTrue(withTimeout(2_000) { planner.find(Wanted(" "), now, rome, 60) }.second.found.isEmpty())
            // Words that only what is over further back has: they wait for it, and find it.
            val accounts = async { planner.find(Wanted("commercialista"), now, rome, 60) }
            delay(200)
            assertFalse(accounts.isCompleted)
            late.countDown()
            val (diary, found) = accounts.await()
            assertEquals(accountant, found.found.map { it.event })
            assertEquals(year + back + accountant, diary.events)
        } finally {
            scope.cancel()
        }
    }
}
