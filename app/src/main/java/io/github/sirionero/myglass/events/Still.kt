package io.github.sirionero.myglass.events

import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.withTimeoutOrNull

/*
 * When whoever shows the events reads the calendar again after Android says that it changed: once it has been still for a moment,
 * each change beginning that moment again, and never later than so long after the first one. An app that syncs a calendar with a
 * server, as DAVx5 does, writes its rows one after the other, and Android says so of each: read at each of them, the first sync of
 * a calendar of eight years (Baïkal, 6,639 rows) was read 209 times in 103 seconds by the search, and the widget read and drew it
 * 200 times in two minutes. Pure, with tests (CalendarStillTest): the search (search/Planner.kt) and the widget (AgendaSource.kt)
 * wait in the same way.
 */

/** How long the calendar is to be still before it is read again; and how long it is waited for at most, from the first change. */
const val STILL = 2_000L
const val STILL_MOST = 10_000L

/** When it is read again, the first change having come at [first] and the last one at [last]: as long as changes come, at most every [most]. */
fun readAgainAt(first: Long, last: Long, still: Long = STILL, most: Long = STILL_MOST): Long = minOf(last + still, first + most)

/**
 * Waits until the calendar is to be read again ([readAgainAt]), the first change having come at [first] on the [clock], and those
 * after it on this channel, each of which moves that on. Nothing else is done meanwhile.
 */
suspend fun ReceiveChannel<Unit>.stillAfter(first: Long, clock: () -> Long = ::monotonic, still: Long = STILL, most: Long = STILL_MOST) {
    var last = first
    while (true) {
        val left = readAgainAt(first, last, still, most) - clock()
        if (left <= 0L) return
        if (withTimeoutOrNull(left) { receive() } != null) last = clock()
    }
}

/** A clock that nobody moves, in milliseconds. */
fun monotonic(): Long = System.nanoTime() / 1_000_000L
