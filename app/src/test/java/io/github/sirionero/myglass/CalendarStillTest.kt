package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.STILL
import io.github.sirionero.myglass.events.STILL_MOST
import io.github.sirionero.myglass.events.monotonic
import io.github.sirionero.myglass.events.readAgainAt
import io.github.sirionero.myglass.events.stillAfter
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When the calendar is read again after Android says that it changed: once it is still for two seconds, and while it goes on
 * changing every ten at the most. The first sync of a calendar of eight years on a server (Baïkal, with DAVx5) was read 209 times
 * in 103 seconds by the search, and 200 times in two minutes by the widget.
 */
class CalendarStillTest {
    /**
     * When it is read, for changes that come at these moments, each reading taking so long ([reading]): as [readAgainAt] says, from
     * the first change after the last reading was over, or from when it was over for one that came while it was read.
     */
    private fun reads(changes: List<Long>, reading: Long = 0L): List<Long> {
        val read = mutableListOf<Long>()
        var next = 0
        var free = Long.MIN_VALUE
        while (next < changes.size) {
            val first = maxOf(changes[next], free)
            var due = readAgainAt(first, first)
            while (next < changes.size && changes[next] < due) due = readAgainAt(first, maxOf(changes[next++], first))
            read += due
            free = due + reading
        }
        return read
    }

    @Test
    fun `two seconds after the last change, and while it goes on every ten at the most`() {
        assertEquals(2_000L, STILL)
        assertEquals(10_000L, STILL_MOST)
        // One change: two seconds later.
        assertEquals(2_000L, readAgainAt(0L, 0L))
        // Another one a second later begins those two seconds again.
        assertEquals(3_000L, readAgainAt(0L, 1_000L))
        // And so on, but no later than ten seconds after the first one.
        assertEquals(10_000L, readAgainAt(0L, 9_000L))
        assertEquals(10_000L, readAgainAt(0L, 30_000L))
    }

    /** DAVx5 writes the rows of a sync one after the other, and Android says that the calendar changed for each of them. */
    @Test
    fun `a sync of thousands of rows is read a few times, and not at each of them`() {
        // 6,639 rows in 41 seconds, a change every 6 ms: a reading every ten seconds or so while it goes on, the last one once it is
        // over, and not a hundred.
        val sync = List(6_639) { it * 41_000L / 6_639 }
        val read = reads(sync, reading = 850L)
        assertTrue("$read", read.size <= 5)
        assertTrue("$read", read.last() in sync.last()..sync.last() + STILL)
        // Each one ten seconds after the first change it waited for.
        assertTrue("$read", read.zipWithNext().all { (one, next) -> next - one <= STILL_MOST + 850L + 10L })
        // A change alone, as the title of an event changed by hand: two seconds after it.
        assertEquals(listOf(62_000L), reads(listOf(60_000L)))
        // Two writes of the same event, a moment apart: one reading.
        assertEquals(listOf(60_300L + STILL), reads(listOf(60_000L, 60_300L)))
        // And two that are further apart than that, two.
        assertEquals(listOf(62_000L, 65_000L + STILL), reads(listOf(60_000L, 65_000L)))
    }

    @Test(timeout = 20_000)
    fun `the wait ends once the changes stop, or when it is too long`() = runBlocking {
        val changes = Channel<Unit>(Channel.CONFLATED)
        // One change, and nothing after it: as long as it is to be still.
        var began = monotonic()
        changes.stillAfter(began, still = 200L, most = 1_000L)
        var waited = monotonic() - began
        assertTrue("$waited", waited in 190L..900L)
        // Changes every 50 ms for three seconds: it reads once the most has gone by, and not after all of them.
        val writer = launch {
            repeat(60) {
                changes.trySend(Unit)
                delay(50L)
            }
        }
        began = monotonic()
        changes.stillAfter(began, still = 200L, most = 1_000L)
        waited = monotonic() - began
        assertTrue("$waited", waited in 990L..2_000L)
        writer.cancel()
        // A change half way in moves it on.
        began = monotonic()
        launch {
            delay(150L)
            changes.trySend(Unit)
        }
        changes.stillAfter(began, still = 200L, most = 1_000L)
        waited = monotonic() - began
        assertTrue("$waited", waited in 340L..990L)
    }
}
