package io.github.sirionero.myglass.search

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.ContinuationInterceptor

/** How long the source has for a hello or its list, for bringing that up to date, and for an action. */
private const val HELLO = 5_000L
private const val REFRESH = 8_000L
private const val ACT = 12_000L

/** A list is not asked for again before this, and is gone this long after the last search that used it. */
private const val KEPT = 600_000L

/** From when a state is old, which is also how often it is brought up to date at the most. */
internal const val OLD = 30_000L

/** How long to leave the source alone after it has failed, longer each time in a row. */
private val FAILED = listOf(30_000L, 300_000L, 3_600_000L)

/** What somebody wanted this long ago is not done any more: the phone may have stopped myGlass meanwhile, for hours. */
private const val LONG_AGO = 40_000L

/** How often it is looked at what of the house is on the screen. */
private const val LOOK = 1_000L

/** How long the words for how an action ended stay at least, for who reads them. */
private const val READ = 5_000L

/**
 * A source, as it can be asked. What goes wrong there is thrown here, and a call is over only when the source has answered: it
 * can't be taken back. What comes back is by its keys, or null when there is nothing.
 */
internal interface Door {
    /** Whether an action asked through here is still out there, also one that nobody waits for any more: until it is over, there is no other. */
    val busy: Boolean get() = false

    suspend fun hello(): Map<String, Any?>?
    suspend fun things(): Things?
    suspend fun refresh(): Map<String, Any?>?

    /** With the [level] that a bar asks for, only with [Verb.Level]. */
    suspend fun act(id: String, verb: Verb, level: Int? = null): Map<String, Any?>?

    /** The same for all the lights of the [room] with that id, as one action. */
    suspend fun lights(room: String, verb: Verb, level: Int? = null): Map<String, Any?>?

    /** The lists that notes may go to (docs/SOURCES.md, "Notes"); a source from before them has none. */
    suspend fun lists(): Map<String, Any?>? = null

    /** Writes [text] in the list with the id [list], whose title is [title]; and takes back the line that came with [undo]. */
    suspend fun note(list: String, title: String, text: String): Map<String, Any?>? = null
    suspend fun unnote(undo: String): Map<String, Any?>? = null
}

/**
 * Calls that go one at a time, whoever makes them: while one is still out there, however long ago it was made and whether or not
 * anybody still waits for it, the next one is not made, nor does it wait to be made after that. It is [busy] at once.
 */
internal class OneCall {
    private val out = AtomicBoolean()

    val busy: Boolean get() = out.get()

    /** What [call] gives; or, while another one is out there, [busy], and nothing is called. */
    suspend fun <T> make(busy: T, call: suspend () -> T): T {
        if (!out.compareAndSet(false, true)) return busy
        try {
            return call()
        } finally {
            // Not before: one that runs on a thread of its own is over for who made it only when it has come back, cancelled or not.
            out.set(false)
        }
    }
}

/** What time it is: [now] on a clock that only goes on, also while the phone sleeps, and [day] on that of the phone. */
internal interface Time {
    val now: Long
    val day: Long
    suspend fun pause(long: Long)
}

/** What is known of a house at a moment. */
internal data class Housed(
    /** Its list as it was read. Null when there is none. */
    val things: Things? = null,
    /** What was seen after that, when something was done: by their ids, those that are newer than in the list. */
    private val newer: Map<String, Thing> = emptyMap(),
    /** How many things the source has in all. */
    val count: Int = 0,
    val said: Said = Said.Nothing,
    /** Whether the source is being asked for them. */
    val reading: Boolean = false,
    /** What is being done, or waits for its turn. */
    val doing: Map<String, Verb> = emptyMap(),
    /** The levels that bars have asked for, while that is being done: what those bars show meanwhile. */
    val levels: Map<String, Int> = emptyMap(),
    /** How the last action on a thing ended, when that has to be said, and since when it is. */
    val after: Map<String, Pair<Outcome, Long>> = emptyMap(),
    /** Why they were not brought up to date. */
    val stale: Outcome? = null,
    /** Whether there is a source to ask at all. */
    val open: Boolean = false,
    /** Whether the source says where the people are: if not, nobody knows that of a person without a position. */
    val where: Boolean = false,
    /** Whether the source writes notes, as it last said: null until it has said hello through this door. */
    val notes: Notes? = null,
) {
    fun thing(id: String): Thing? = newer[id] ?: things?.by?.get(id)

    /** The lights of the room with this id that may be commanded one by one, as they are now: those of the bar of the room. */
    fun lights(room: String): List<Thing> = things?.by?.values.orEmpty()
        .filter { it.roomId == room && it.kind == ThingKind.Light }
        .mapNotNull { thing(it.id) }
        .filter { it.verb != null || it.level != null }

    /** Whether the lights of the room with this id may be asked for that [verb] at all: a [level] only by one of them that has a bar. */
    fun mayLights(room: String, verb: Verb, level: Int? = null): Boolean {
        val lights = lights(room)
        return when (verb) {
            Verb.On, Verb.Off -> level == null && lights.isNotEmpty()
            Verb.Level -> level != null && level in LEVEL_RANGE && lights.any { it.level != null }
            else -> false
        }
    }

    /**
     * Whether the thing with this [id] is of that [kind], and may be asked for that [verb] at all. A [level] goes only with
     * [Verb.Level], to a thing that has a bar now.
     */
    fun may(id: String, kind: ThingKind, verb: Verb, level: Int? = null): Boolean {
        val thing = thing(id)?.takeIf { it.kind == kind } ?: return false
        return if (verb == Verb.Level) kind.levels && thing.level != null && level != null && level in LEVEL_RANGE else verb in kind.verbs && level == null
    }

    /** With another list. What was seen of a thing after that was read stays. */
    fun with(things: Things): Housed =
        copy(things = things, newer = newer.mapNotNull { (id, seen) -> things.by[id]?.takeIf { it.at < seen.at }?.let { id to it.being(seen) } }.toMap())

    /** With one of its things as it is [now]. */
    fun with(id: String, now: (Thing) -> Thing): Housed = thing(id)?.let { copy(newer = newer + (id to now(it))) } ?: this
}

/**
 * The things of a house, kept while somebody looks for them, and what is done with them. It asks the source as little as it
 * can: for the list when somebody types, for the states when old ones are on the screen, and never what somebody types.
 *
 * All of it happens in [scope], where only one thing happens at a time; and there every call of this is made too.
 */
internal class House(private val scope: CoroutineScope, private val time: Time) {
    /** A touch for the thing with this [id], or for the [lights] of the room with this id. */
    private class Turn(val id: String, val kind: ThingKind, val verb: Verb, val level: Int?, val at: Long, val lights: List<String>? = null) {
        /** Those whose rows say what is done meanwhile, and how it ended. */
        val ids: List<String> get() = lights ?: listOf(id)
    }

    private val state = MutableStateFlow(Housed())
    val now: StateFlow<Housed> get() = state

    private var door: Door? = null

    /** What goes on with this door, and ends with it. */
    private var open: CoroutineScope? = null

    /** The hello, the list and the refresh, that go one at a time; and whether the list has to be read [again] after that. */
    private var reading: Job? = null
    private var again = false
    private var acting: Job? = null

    /** The action that is running takes longer than it may: until it is over there is no other. */
    private var late = false

    /** The call for a note that is out there, and who waits to hear how one ended: what goes on with this door. */
    private var noting: Job? = null
    private val listening = ArrayList<Ear>()

    /** Who waits to hear how a call for a note ended: told once, and what comes after that nobody hears. */
    private inner class Ear(private val heard: (Noted) -> Unit) {
        var told = false
            private set

        fun tell(noted: Noted) {
            if (told) return
            told = true
            listening -= this
            heard(noted)
        }
    }
    private var turns = Turns<Turn>()

    /** The number of the list that is there, when it was last that of the source, and when somebody last looked through it. */
    private var stamp: Long? = null
    private var known = 0L
    private var used = 0L

    /** There is nothing in the list only because the source could not look. */
    private var hollow = false
    private var keeping: Job? = null
    private val silent = Waits(0, FAILED)
    private val refreshes = Waits(OLD, FAILED)

    /** From now on it is asked through this [door], or not at all: nothing stays of what it had. */
    fun open(door: Door?) {
        if (door === this.door) return
        open?.coroutineContext?.get(Job)?.cancel()
        this.door = door
        open = door?.let { CoroutineScope(scope.coroutineContext + SupervisorJob(scope.coroutineContext[Job])) }
        reading = null
        again = false
        acting = null
        late = false
        noting = null
        // What a note that was out there came to nobody will hear from here: it may have gone.
        listening.toList().forEach { it.tell(Noted(Outcome.Silent)) }
        turns = Turns()
        silent.forget()
        refreshes.forget()
        forget()
        state.value = Housed(open = door != null)
    }

    /** Whether its list is here for who looks through it, or another app has to be asked for it first. */
    val there: Boolean get() = state.value.things != null && !hollow && time.now - used < KEPT

    /**
     * The list, for who looks through it: as soon as it is there, or null when the source gives none. The search hears that the
     * house is on while what allowed it is still being written, and its source is there only after that: it is waited for.
     */
    suspend fun things(): Things? = here {
        now.first { it.open }
        // What the source has when it could not look is nothing to go by, if it looks again now.
        val nothing = hollow
        begin()
        now.first { it.things != null && !nothing || !it.reading }.things
    }

    /** It may have been allowed a moment ago: the source is asked again at once, whatever it said last, and this is what it says now. */
    suspend fun knock(): Said = here {
        hurry()
        // Who turns it on is about to look for something there: what comes now is for that search too, and gone as long after.
        keep()
        forget()
        if (reading?.isActive != true) state.update { it.copy(said = Said.Nothing) }
        read(anew = true)
        now.first { it.said != Said.Nothing || door == null }.said
    }

    /** Somebody has done something about it there: however often it has failed, it is worth another try at once. */
    fun hurry() {
        silent.forget()
        refreshes.forget()
    }

    /**
     * As long as this goes on somebody may see some of the things, and those that are on the screen, by their ids, are what is
     * [shown] at that moment: they are kept up to date there.
     */
    suspend fun watch(shown: () -> Collection<String>): Unit = here {
        coroutineScope {
            // The list is in use, however long the source is left alone.
            launch {
                while (true) {
                    keep()
                    time.pause(KEPT / 2)
                }
            }
            while (true) {
                val before = reading
                if (before?.isActive == true) before.join()
                val ids = shown()
                when {
                    // They may be scrolled in, or the keyboard may leave them, and it takes nothing to look again.
                    door == null || ids.isEmpty() || until(ids) > 0 -> time.pause(LOOK)
                    state.value.things == null -> begin()
                    else -> refresh()
                }
            }
        }
    }

    /** How long the source is to be left alone, if these are on the screen. */
    private fun until(ids: Collection<String>): Long {
        val now = time.now
        if (state.value.things == null) return silent.until(now)
        // The oldest of those that have a state at all: how a scene is nobody has to know.
        val at = ids.mapNotNull(state.value::thing).filter { it.says }.minOfOrNull { it.at }
        val age = if (at == null) 0 else time.day - at
        return maxOf(refreshes.until(now), silent.until(now), if (age in 0 until OLD) OLD - age else 0)
    }

    /**
     * Somebody has touched the button of the thing with this [id], which said [verb] when the finger came down. How many
     * touches that takes was told by what [kind] of thing it was then: if it is another one by now that was not for it. Or a
     * finger has left its bar at a [level], with [Verb.Level].
     */
    fun touch(id: String, kind: ThingKind, verb: Verb, level: Int? = null) {
        val known = state.value
        if (!known.may(id, kind, verb, level) || id in known.doing) return
        take(Turn(id, kind, verb, level, time.now))
    }

    /**
     * Somebody has touched the bar of the lights of the room with this id, which said [verb] when the finger came down, or has
     * left it at a [level], with [Verb.Level]: that is one action, for those of its lights that may be commanded now.
     */
    fun touchLights(room: String, verb: Verb, level: Int? = null) {
        val known = state.value
        val lights = known.lights(room).map { it.id }
        if (!known.mayLights(room, verb, level) || lights.any { it in known.doing }) return
        take(Turn(room, ThingKind.Light, verb, level, time.now, lights))
    }

    private fun take(turn: Turn) {
        val door = door ?: return
        when {
            late -> ended(turn.ids, Outcome.Silent)
            // One asked before the house was turned off and on again may still be out there: after it this one would go off
            // whenever that is over, maybe hours later.
            door.busy -> ended(turn.ids, Outcome.Busy)
            !turns.take(turn) -> ended(turn.ids, Outcome.Busy)
            else -> {
                state.update { now ->
                    val levels = if (turn.level == null) now.levels else now.levels + turn.ids.associateWith { turn.level }
                    now.copy(doing = now.doing + turn.ids.associateWith { turn.verb }, levels = levels, after = now.after - turn.ids.toSet())
                }
                if (acting?.isActive != true) acting = open?.launch { act(door) }
            }
        }
    }

    /** Says hello to the source, as somebody comes back from it: what it says of itself, and of notes, may have changed there. */
    fun greet() = ask(false) { hello(it) }

    /**
     * The lists of the source in which notes can be written, for the page where somebody chooses one, and after a note came back
     * [Outcome.Changed]: never while somebody types. It says hello first, as the person may have just allowed notes there.
     */
    suspend fun lists(): Lists = here {
        val door = door ?: return@here Lists(Outcome.Unavailable)
        hello(door) ?: return@here Lists(Outcome.Silent)
        if (state.value.notes != Notes.On) return@here Lists(if (state.value.notes == Notes.Off) Outcome.NotAllowed else Outcome.Unknown)
        val lists = answer(REFRESH) { door.lists() }?.let { listsOf(it::get) } ?: return@here Lists(Outcome.Silent)
        when (lists.outcome) {
            Outcome.Off -> leave(Said.Off)
            Outcome.NotSetUp -> leave(Said.NotSetUp)
            Outcome.NotAllowed -> state.update { it.copy(notes = Notes.Off) }
            else -> {}
        }
        lists
    }

    /**
     * Has the source write [text] in [list], for one touch on its row, and tells [heard] how that ended, once: what the source
     * answered, or [Outcome.Silent] when it has not in time ([ACT]), or gave nothing; what it answers after that nobody hears.
     * Nothing goes while another action or note is still out there, nor to a source that has not said that it writes notes.
     */
    fun note(list: HomeList, text: String, heard: (Noted) -> Unit) = call(heard, notes = true) { door -> door.note(list.id, list.title, text) }

    /** Has the source take back the line that came with [undo], as [note] does. */
    fun unnote(undo: String, heard: (Noted) -> Unit) = call(heard, notes = false) { door -> door.unnote(undo) }

    /** A call for a note, made once: [notes] if it is to know first that the source writes them, which a hello says. */
    private fun call(heard: (Noted) -> Unit, notes: Boolean, what: suspend (Door) -> Map<String, Any?>?) {
        val door = door
        val open = open
        when {
            door == null || open == null -> return heard(Noted(Outcome.Unavailable))
            // One asked before, also before the house was turned off and on again, is still out there.
            door.busy || noting?.isActive == true -> return heard(Noted(Outcome.Busy))
        }
        val ear = Ear(heard).also { listening += it }
        noting = open.launch {
            // A touch is for the moment in which it was made: a hello that comes late sends nothing after it.
            if (notes && state.value.notes == null && hello(door) { ear.tell(Noted(Outcome.Unavailable)) } == null) return@launch ear.tell(unheard())
            if (ear.told) return@launch
            // Of one from before notes, and of one with them off as the hello of this touch says: nothing goes.
            if (notes && state.value.notes != Notes.On) return@launch ear.tell(Noted(Outcome.NotAllowed))
            val answer = answer(ACT, { ear.tell(Noted(Outcome.Silent)) }) { what(door) }
            val noted = answer?.let { notedOf(it::get) } ?: Noted(Outcome.Silent, refuses = state.value.said == Said.Refuses)
            if (!ear.told && (noted.outcome == Outcome.Off || noted.outcome == Outcome.NotSetUp)) leave(if (noted.outcome == Outcome.Off) Said.Off else Said.NotSetUp)
            // Notes were turned off there meanwhile: so it is known before the next touch, and a hello asks again who comes back from there.
            if (notes && noted.outcome == Outcome.NotAllowed) state.update { it.copy(notes = Notes.Off) }
            ear.tell(noted)
        }
    }

    /** What a note comes to when the hello before it went wrong: nothing has gone. */
    private fun unheard(): Noted = when (state.value.said) {
        Said.Off -> Noted(Outcome.Off)
        Said.NotSetUp -> Noted(Outcome.NotSetUp)
        Said.Refuses -> Noted(Outcome.Unavailable, refuses = true)
        else -> Noted(Outcome.Unavailable)
    }

    /** Nobody looks for anything any more: how the last actions ended is of no use to the next search. */
    fun rest() {
        state.update { it.copy(after = emptyMap()) }
        if (door != null) keep()
    }

    private suspend fun <T> here(what: suspend () -> T): T = withContext(scope.coroutineContext[ContinuationInterceptor]!!) { what() }

    /** Somebody types: the source is asked, unless its list is known, or it has just not answered. */
    fun begin() {
        if (door == null) return
        keep()
        val now = time.now
        if (silent.until(now) > 0) return
        if (state.value.things == null || now - known >= KEPT || hollow && refreshes.until(now) == 0L) read()
    }

    /** The list is in use: from now it stays for a while. */
    private fun keep() {
        val now = time.now
        if (now - used >= KEPT) forget()
        used = now
        keeping?.cancel()
        keeping = open?.launch {
            time.pause(KEPT)
            forget()
        }
    }

    private fun forget() {
        stamp = null
        hollow = false
        state.update { Housed(said = it.said, reading = it.reading, doing = it.doing, levels = it.levels, open = it.open, notes = it.notes) }
    }

    /**
     * The source gives nothing, by its own word: nothing stays of what it had. The person may allow it there at any time, and
     * for that it is never left alone for long; but one that doesn't know this myGlass will not know it by the next word.
     */
    private fun leave(said: Said) {
        turns.clear()
        if (said != Said.Refuses) silent.forget()
        silent.answered(time.now, well = false)
        forget()
        state.update { it.copy(said = said, doing = emptyMap(), levels = emptyMap()) }
    }

    private fun read(anew: Boolean = false) = ask(anew) { fill(it, anew) }

    private fun refresh() = ask(false) {
        if (!refreshed(it)) return@ask
        fill(it)
        // How things are is known again. What was said of an action goes, unless nobody has had the time to read it.
        state.update { now -> now.copy(after = now.after.filterValues { (_, since) -> time.now - since < READ }) }
    }

    /** One thing at a time: what comes while another goes on is not asked, but what has to be read [anew] is, after that. */
    private fun ask(anew: Boolean, what: suspend (Door) -> Unit) {
        val door = door ?: return
        if (reading?.isActive == true) {
            again = again || anew
            return
        }
        state.update { it.copy(reading = true) }
        reading = open?.launch {
            what(door)
            while (again) {
                again = false
                fill(door, anew = true)
            }
            state.update { it.copy(reading = false) }
        }
    }

    /** Says hello, and reads the list if it is not the one that is there, or if it is wanted [anew]. */
    private suspend fun fill(door: Door, anew: Boolean = false) {
        var greeting = hello(door) ?: return
        var blind = hollow
        // One that has just been allowed has nothing at all until it is asked to look: then that is asked, once.
        if (greeting.count == 0 && refreshes.until(time.now) == 0L) {
            blind = !refreshed(door)
            if (!state.value.said.gives) return
            greeting = hello(door) ?: return
        }
        if (anew || state.value.things == null || greeting.stamp == null || greeting.stamp != stamp) {
            val things = answer(HELLO) { door.things() } ?: return
            // It came when nobody was looking for it any more, and nobody would take it away again.
            if (time.now - used >= KEPT) return
            stamp = greeting.stamp
            state.update { it.with(things) }
        }
        known = time.now
        hollow = blind && greeting.count == 0
        state.update { it.copy(count = greeting.count) }
    }

    private suspend fun hello(door: Door, none: () -> Unit = {}): Greeting? {
        val greeting = answer(HELLO, none) { door.hello()?.let { greeting(it::get) } } ?: return null
        if (greeting.said != Said.Ready) {
            leave(greeting.said)
            return null
        }
        state.update { it.copy(said = Said.Ready, where = greeting.where, notes = greeting.notes) }
        return greeting
    }

    /** Asks the source to bring its things up to date, and says whether it did. */
    private suspend fun refreshed(door: Door): Boolean {
        val result = answer(REFRESH, { stale(Outcome.Silent) }) { door.refresh()?.let { Outcome.of(it["result"]) } } ?: return false
        when (result) {
            Outcome.Ok -> {
                refreshes.answered(time.now, well = true)
                state.update { it.copy(stale = null) }
            }
            Outcome.Off -> leave(Said.Off)
            Outcome.NotSetUp -> leave(Said.NotSetUp)
            else -> stale(result)
        }
        return result == Outcome.Ok
    }

    private fun stale(why: Outcome) {
        refreshes.answered(time.now, well = false)
        state.update { it.copy(stale = why) }
    }

    /** The touches, one at a time, each when it is its turn. */
    private suspend fun act(door: Door) {
        while (true) {
            val turn = turns.next() ?: return
            val known = state.value
            val still = if (turn.lights == null) known.may(turn.id, turn.kind, turn.verb, turn.level) else known.mayLights(turn.id, turn.verb, turn.level)
            if (!still || time.now - turn.at >= LONG_AGO) {
                ended(turn.ids, if (still) Outcome.Unknown else Outcome.Changed)
                continue
            }
            val none = {
                late = true
                // Those that were waiting would wait for a source that doesn't answer.
                for (one in listOf(turn) + turns.clear()) ended(one.ids, Outcome.Silent)
            }
            val answer = answer(ACT, none) {
                if (turn.lights == null) door.act(turn.id, turn.verb, turn.level) else door.lights(turn.id, turn.verb, turn.level)
            }
            // What it has said too late is not what the row says by now: how the thing is comes with the next refresh.
            if (late) late = false else if (answer != null) acted(turn, answer)
        }
    }

    private fun acted(turn: Turn, answer: Map<String, Any?>) {
        val outcome = Outcome.of(answer["result"])
        if (outcome == Outcome.Off || outcome == Outcome.NotSetUp) return leave(if (outcome == Outcome.Off) Said.Off else Said.NotSetUp)
        val lights = turn.lights
        if (lights == null) {
            state.update { it.with(turn.id) { thing -> thing.now(answer::get) } }
        } else if (outcome == Outcome.Done) {
            // Each of them is where the verb brings it: what else is new of them, as how bright one is that came on, the list says.
            state.update { lights.fold(it) { known, id -> known.with(id) { light -> light.reached(turn.verb, turn.level, answer::get) } } }
        }
        ended(turn.ids, outcome)
        if (outcome == Outcome.Changed || lights != null && (outcome == Outcome.Done || outcome == Outcome.Sent)) read(anew = true)
        // The source has reached the house: there is no need to wait an hour to know how the rest of it is.
        if (outcome == Outcome.Done || outcome == Outcome.Sent) refreshes.works()
    }

    /** That is over, and there is room for another: who was told to wait a moment has waited. */
    private fun ended(ids: List<String>, how: Outcome) = state.update { now ->
        val others = if (how == Outcome.Busy) now.after else now.after.filterValues { it.first != Outcome.Busy }
        now.copy(doing = now.doing - ids.toSet(), levels = now.levels - ids.toSet(), after = others + ids.associateWith { how to time.now })
    }

    /**
     * What a [call] to the source gives, whenever that is: it can't be taken back, and the next one of its sort waits for it.
     * When it has taken [long] the source is not answering, and there is [none] of what was asked; so it is when the source
     * throws something, or gives nothing.
     */
    private suspend fun <T : Any> answer(long: Long, none: () -> Unit = {}, call: suspend () -> T?): T? = coroutineScope {
        var waited = false
        fun nothing() {
            waited = true
            silent.answered(time.now, well = false)
            state.update { it.copy(said = Said.Silent) }
            none()
        }
        val watch = launch {
            time.pause(long)
            nothing()
        }
        val answer = try {
            call()
        } catch (e: CancellationException) {
            throw e
        } catch (_: SecurityException) {
            watch.cancel()
            leave(Said.Refuses)
            return@coroutineScope null
        } catch (_: Throwable) {
            null
        }
        watch.cancel()
        if (answer != null) {
            silent.forget()
            state.update { if (it.said == Said.Silent) it.copy(said = Said.Ready) else it }
        } else if (!waited) {
            nothing()
        }
        answer
    }
}
