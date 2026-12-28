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
import io.github.sirionero.myglass.search.YEAR
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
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
            // Each waits until the other has begun: one after the other, the first would wait in vain.
            val both = CountDownLatch(2)
            val together = CopyOnWriteArrayList<Boolean>()
            val asked = CopyOnWriteArrayList<Pair<Long, Long>>()
            fun meet() {
                both.countDown()
                together += both.await(5, TimeUnit.SECONDS)
            }
            val planner = Planner(scope, { _, _ -> meet(); year }, { MutableSharedFlow() }, clock = { now }, before = { from, to -> asked += from to to; meet(); back }) {}
            planner.turn(false)
            assertTrue(planner.now().events.isEmpty())
            delay(50)
            assertTrue(asked.isEmpty())
            planner.turn(true)
            planner.refresh()
            assertEquals(year + back, planner.now().events)
            assertEquals(listOf(true, true), together.toList())
            assertEquals(listOf(now - BACK to now - YEAR), asked.toList())
            // Further back can't be read: the year is all there is, and it was read.
            val alone = Planner(scope, { _, _ -> year }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> null }) {}
            alone.refresh()
            assertEquals(year, alone.now().events)
            assertEquals(Reading.Read, alone.now().reading)
            // The year can't be read: nothing was, whatever is further back.
            val none = Planner(scope, { _, _ -> null }, { MutableSharedFlow() }, clock = { now }, before = { _, _ -> back }) {}
            none.refresh()
            assertTrue(none.now().events.isEmpty())
            assertEquals(Reading.Unread, none.now().reading)
        } finally {
            scope.cancel()
        }
    }
}
