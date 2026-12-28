package io.github.sirionero.myglass.search

import io.github.sirionero.myglass.events.BACK
import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.reading
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.util.concurrent.CompletableFuture

/** How far ahead the search looks among the events, and back among their times: a year. Further back only what is over ([BACK]). */
internal const val YEAR = 365 * DAY

/** A moment after the calendar says that it changed: an app that writes an event writes it in more steps. */
private const val SETTLES = 1_000L

/**
 * The events of the search, as the contacts are: read when somebody begins to type and the source is on, kept in the memory for
 * the letters after that, never on disk, and let go a minute after the search ([Memory]). While they are kept, what changes in the
 * calendar is read again, and whoever typed is told ([changed]) where that is not what was given: so that what is shown is what is
 * there, and the rest stays as it is.
 *
 * [read] reads them from [from] to [to] (null when that can't be done: then the diary is one that was not read, [Diary.reading]), and
 * [changes] says when the calendar changes. Where two years have nothing, [calendars] says how many there are to read: with none it
 * is a diary of no calendar. What is over from further back, up to [BACK], [before] reads at the same time, on a thread of its own:
 * the first answer waits for the longer of the two, and not for both one after the other. Where that can't be read, the year is all
 * there is. As long as the source is off none of them is ever called, not even when myGlass starts.
 */
internal class Planner(
    private val scope: CoroutineScope,
    private val read: (from: Long, to: Long) -> List<Event>?,
    private val changes: () -> Flow<Unit>,
    private val clock: () -> Long = System::currentTimeMillis,
    private val calendars: () -> Int? = { null },
    private val before: (from: Long, to: Long) -> List<Event>? = { _, _ -> emptyList() },
    private val changed: () -> Unit,
) : Memory {
    private val shelf = Shelf(scope, { Any() }, Diary(emptyList())) {
        val now = clock()
        val further = CompletableFuture.supplyAsync({ before(now - BACK, now - YEAR) }, Dispatchers.IO.asExecutor())
        val year = read(now - YEAR, now + YEAR)
        val found = year?.let { it + runCatching { further.get() }.getOrNull().orEmpty() }
        Diary(found.orEmpty(), reading(found, calendars))
    }
    private var watching: Job? = null

    /** What whoever typed was given the last time: a change of the calendar that leaves it as it was is told to nobody. */
    @Volatile
    private var given: Diary? = null

    override val there: Boolean get() = shelf.there

    override fun refresh() {
        shelf.refresh()
        watch()
    }

    override fun drop() {
        unwatch()
        shelf.drop()
    }

    override fun turn(on: Boolean) {
        if (!on) unwatch()
        shelf.turn(on)
    }

    /** The events, as soon as they are read. */
    suspend fun now(): Diary = shelf.now().also { given = it }

    @Synchronized
    private fun watch() {
        if (watching?.isActive == true) return
        watching = scope.launch {
            changes().collect {
                delay(SETTLES)
                // Android says so of any of its writes, also of a reminder that rings or of the colour of a calendar. Each time all
                // the slow sources would be asked again, and one that is late that time would go under all the rest.
                if (!shelf.fresh().sameAs(given)) changed()
            }
        }
    }

    @Synchronized
    private fun unwatch() {
        watching?.cancel()
        watching = null
        given = null
    }
}
