package io.github.sirionero.myglass.search

import io.github.sirionero.myglass.events.BACK
import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.ahead
import io.github.sirionero.myglass.events.monotonic
import io.github.sirionero.myglass.events.nextChange
import io.github.sirionero.myglass.events.reading
import io.github.sirionero.myglass.events.stillAfter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZoneId
import java.util.concurrent.CompletableFuture

/** How far ahead the search looks among the events, and back among their times: a year. Further back only what is over ([BACK]). */
internal const val YEAR = 365 * DAY

/** What was found is found again a little after one of them begins or ends, so that by then it surely has, as the widget does. */
private const val CHANGED_AFTER = 50L

/**
 * The events of the search, as the contacts are: read when somebody begins to type and the source is on, kept in the memory for
 * the letters after that, never on disk, and let go a minute after the search ([Memory]). While they are kept, what changes in the
 * calendar is read again once it is still ([stillAfter]: an app that syncs writes thousands of rows, and Android says so of each),
 * and whoever typed is told ([changed]) where that is not what was given: so that what is shown is what is there, and the rest
 * stays as it is.
 *
 * [read] reads them from [from] to [to] (null when that can't be done: then the diary is one that was not read, [Diary.reading]), and
 * says when Android has served what it asked for ([io.github.sirionero.myglass.events.PhoneCalendar.read]); [changes] says when the
 * calendar changes. Where two years have nothing, [calendars] says how many there are to read: with none it is a diary of no
 * calendar. What was found changes by itself as one of them begins or ends, and at midnight ([nextChange]): then too whoever typed is
 * told, as the widget reads again then, and finds it again at that moment.
 *
 * What is over from further back, up to [BACK], [before] reads beside the year, on a thread of its own, and the first answer does not
 * wait for it beyond the time of a letter: where it is there when the year is, it comes with it; where not, the year goes alone, and
 * whoever was given it is told once all is there. Android 15 serves one at a time what is asked of the calendar: with 2,930 events
 * further back these came 44 to 76 ms after the year, and asked with it they were served first now and then, and the year waited for
 * them (impegni.md). So they are asked once Android has served what the year asked for. Words that the year has none of wait for them
 * ([find]): they had nothing to say before. Those that have some, but not yet the row of those over, wait for them in the time of the
 * letter, or that row would come a moment after the first answer and push down all that is under it. Where they can't be read, the
 * year is all there is. As long as the source is off none of them is ever called, not even when myGlass starts.
 */
internal class Planner(
    private val scope: CoroutineScope,
    private val read: (from: Long, to: Long, served: () -> Unit) -> List<Event>?,
    private val changes: () -> Flow<Unit>,
    private val clock: () -> Long = System::currentTimeMillis,
    private val calendars: () -> Int? = { null },
    private val before: (from: Long, to: Long) -> List<Event>? = { _, _ -> emptyList() },
    private val changed: () -> Unit,
) : Memory {
    /** What was read: the [year], and [all] of it with what is over further back, once that is read too. */
    private class Kept(val year: Diary, val all: CompletableFuture<Diary> = CompletableFuture.completedFuture(year))

    private val shelf = Shelf(scope, { Any() }, Kept(Diary(emptyList()))) {
        val now = clock()
        var further: CompletableFuture<List<Event>?>? = null
        fun ask() = further ?: CompletableFuture.supplyAsync({ before(now - BACK, now - YEAR) }, Dispatchers.IO.asExecutor())
            .also { further = it }
        // Further back is asked as soon as the year has been served ([read] says when), and is read beside it: asked with it,
        // Android 15 served it first now and then, and the year waited for it.
        val year = read(now - YEAR, now + YEAR) { ask() }
        fun diary(found: List<Event>?) = Diary(found.orEmpty(), reading(found, calendars))
        val back = year?.let { ask() }
        when {
            year == null || back == null -> Kept(diary(null))
            back.isDone -> Kept(diary(year + runCatching { back.get() }.getOrNull().orEmpty()))
            else -> {
                val first = diary(year)
                val all = back.handle { more, _ -> if (more.isNullOrEmpty()) first else diary(year + more) }
                // Whoever was given the year alone is told, once: what they ask then has all of it.
                all.thenAccept { whole -> if (whole !== first && synchronized(this@Planner) { given === first }) changed() }
                Kept(first, all)
            }
        }
    }
    private var watching: Job? = null

    /** What whoever typed was given the last time: a change of the calendar that leaves it as it was is told to nobody. */
    @Volatile
    private var given: Diary? = null

    /** When what whoever typed was shown last changes by itself, on the clock of the phone ([nextChange]); null where nothing does. */
    private val next = MutableStateFlow<Long?>(null)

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

    /** The events, as soon as the year is read: with what is over further back where that is there already. */
    suspend fun now(): Diary {
        val kept = shelf.now()
        return synchronized(this) { (kept.all.getNow(null) ?: kept.year).also { given = it } }
    }

    /** The events with what is over further back, once that is read too. */
    suspend fun whole(): Diary {
        val kept = shelf.now()
        val all = runInterruptible(Dispatchers.IO) { kept.all.get() }
        return synchronized(this) { all.also { given = it } }
    }

    /**
     * What [wanted] finds among the events at [at], with how many the [most] left out ([Diary.finding]), and in which of them: those
     * that are there as soon as the year is ([now]). Where the year has none for these words, what is over further back may have
     * some: then they wait for it ([whole]). Where it has some, but not the row of those over (none over, or none open and only the one
     * over that is the card), they wait for it [until] that moment on the clock that no hand moves ([monotonic]), the time of the
     * letter: in that time the row comes with the first answer, and not a moment after it, pushing down all that is under it; after
     * it the year goes alone, as where none says until when. Not the words of a time, which never ask for what is over.
     */
    suspend fun find(wanted: Wanted, at: Long, zone: ZoneId, most: Int, until: Long? = null): Pair<Diary, Finding> {
        val (diary, found) = found(wanted, at, zone, most, until)
        // What shows some of them, or a day, changes by itself (watch); where the words find none, nothing does. Not where they were
        // typed over already, and their search was let go.
        if (currentCoroutineContext().isActive) {
            next.value = if (found.found.isEmpty() && whenIn(wanted.typed) == null) null else found.found.map { it.event }.nextChange(at, zone)
        }
        return diary to found
    }

    private suspend fun found(wanted: Wanted, at: Long, zone: ZoneId, most: Int, until: Long?): Pair<Diary, Finding> {
        val kept = shelf.now()
        val first = synchronized(this) { (kept.all.getNow(null) ?: kept.year).also { given = it } }
        val found = first.finding(wanted, at, zone, most)
        if (kept.all.isDone || wanted.isEmpty || whenIn(wanted.typed) != null) return first to found
        val wait = when {
            found.found.isEmpty() -> null
            until == null || found.found.overRow(at, zone) -> return first to found
            else -> until - monotonic()
        }
        // Who waits is given what comes, or the year alone: until then nobody is told that all is there, or it would ask again for
        // what it is about to have.
        synchronized(this) { given = null }
        suspend fun allRead() = runInterruptible(Dispatchers.IO) { kept.all.get() }
        val came = if (wait == null) allRead() else withTimeoutOrNull(wait) { allRead() }
        val all = synchronized(this) { (came ?: kept.all.getNow(null)).also { given = it ?: first } }
        return if (all == null || all === first) first to found else all to all.finding(wanted, at, zone, most)
    }

    @Synchronized
    private fun watch() {
        if (watching?.isActive == true) return
        watching = scope.launch {
            val again = Channel<Unit>(Channel.CONFLATED)
            launch { changes().collect { again.trySend(Unit) } }
            // What was shown changes by itself at its next beginning or end, or at midnight: whoever typed is told then, as of a change,
            // and finds it again at that moment. «DOMANI» is «OGGI» after midnight, what ended is over, the line has what began. The
            // search shows what it found when the words were typed, and «impegni» open across midnight kept «DOMANI» over today.
            launch {
                next.collectLatest { at ->
                    at ?: return@collectLatest
                    delay(at - clock() + CHANGED_AFTER)
                    changed()
                }
            }
            while (true) {
                again.receive()
                // Read once, when the calendar is still: a year back and a year ahead, and five years further back, cost up to a second.
                again.stillAfter(monotonic())
                // Android says so of any of its writes, also of a reminder that rings or of the colour of a calendar. Each time all
                // the slow sources would be asked again, and one that is late that time would go under all the rest.
                val fresh = shelf.fresh()
                if (!runInterruptible(Dispatchers.IO) { fresh.all.get() }.sameAs(given)) changed()
            }
        }
    }

    @Synchronized
    private fun unwatch() {
        watching?.cancel()
        watching = null
        given = null
        next.value = null
    }
}

/** Whether these events, found at [now], have the row of those over: some over under the open ones, or two over where none is open. */
private fun List<InDiary>.overRow(now: Long, zone: ZoneId): Boolean {
    val over = count { !it.event.ahead(now, zone) }
    return over > if (over == size) 1 else 0
}
