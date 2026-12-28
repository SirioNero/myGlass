package io.github.sirionero.myglass.home

import io.github.sirionero.myglass.widget.PartKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** How many of the last things done can be undone, one after the other. */
const val UNDOES = 20

/** A finger that is back so soon after one has left, in nanoseconds, is the second half of a double tap: as long as Android gives it. */
internal const val TWICE = 300_000_000L

/**
 * The [home] as it was before something that a hand did to it, and what it was done to, [at] this id, which is where to look
 * once it is undone.
 */
data class Past(val home: HomeLayout, val at: String? = null)

/**
 * That id, for a [tile] that a hand has [from] there and puts down [to] there: its own, or that of the folder it comes out of.
 * What comes out of a menu was nowhere on the Home: it is looked for where it goes, in a folder or with the [fresh] id of a new tile.
 */
internal fun lookedFor(tile: Tile, from: Origin, to: Landing, fresh: String): String = when (from) {
    is Origin.In -> from.folder
    Origin.Menu -> (to as? Landing.Into)?.id ?: fresh
    else -> tile.id
}

/**
 * What a hand has done while the Home was being changed, the last at the end, for that to be undone.
 *
 * A Home of before must never take away what came since. So the steps know the Home that the last of them left, [after]: while
 * that is the one there is, no one else has changed it. Once it is another, an app is gone or has put something there, a copy
 * was put back, it has another measure: then all of them are good for nothing ([on]), whoever it was.
 */
data class Steps(val all: List<Past> = emptyList(), val after: HomeLayout? = null) {
    val any: Boolean get() = all.isNotEmpty()

    /** Every app and every shortcut that has its icon on one of those Homes, and every widget of another app, by the id that Android gave it. */
    val apps: Set<String> get() = all.flatMapTo(LinkedHashSet()) { it.home.apps }
    val guests: Set<Int> get() = all.flatMapTo(LinkedHashSet()) { it.home.guests }

    /** Those that are good for the Home there is [now]: all of them, or none. */
    fun on(now: HomeLayout): Steps = if (all.isEmpty() || after == now) this else Steps()

    /** With one more: of the Home there [was] a hand has made the one there is [now]. If the two are seen to be the same, there is nothing to undo. */
    fun done(was: HomeLayout, now: HomeLayout, at: String?): Steps {
        val before = on(was).all
        val all = if (now.looks(was)) before else (before + Past(was, at)).takeLast(UNDOES)
        return if (all.isEmpty()) Steps() else Steps(all, now)
    }

    /**
     * With something more of what was done, that is known only later, as the word for a folder that was made ([how]): it is no
     * step of its own, and going back to a Home where that already was finds it said there too.
     */
    fun amended(how: (HomeLayout) -> HomeLayout): Steps = Steps(all.map { it.copy(home = how(it.home)) }, after?.let(how))

    /**
     * The Home there was before the last of them, as far as it is [able] to come back, with what is left to undo from there. One
     * that would be seen to be the Home there is [now] is passed over, for the one before it. Null where there is none.
     */
    fun undone(now: HomeLayout, able: (HomeLayout) -> HomeLayout): Undone? {
        val all = on(now).all
        for (index in all.indices.reversed()) {
            val home = able(all[index].home)
            if (home.looks(now)) continue
            val at = all[index].at
            val there = home.tiles.firstOrNull { it.id == at } ?: now.tiles.firstOrNull { it.id == at }
            return Undone(home, at, there?.page, if (index == 0) Steps() else Steps(all.take(index), home))
        }
        return null
    }
}

/**
 * A [home] of before, that is the one there is again; what to look for on it, [at] this id; and the steps that are [left].
 *
 * @param page the page on which that is seen: the one where it is again or, if it was nowhere on that Home, the one that it goes
 *  from. Null for what is in the dock, which is under all of them
 */
class Undone(val home: HomeLayout, val at: String?, val page: Int?, val left: Steps)

/** Whether the same things are seen at the same places: in which order they are saved, and where another measure had them, nobody sees. */
private fun HomeLayout.looks(other: HomeLayout): Boolean = this === other ||
    dock == other.dock && dockFolders == other.dockFolders && shape == other.shape && kept == other.kept && first == other.first && tiles.toSet() == other.tiles.toSet()

/**
 * The [Steps] of the Home. They are of all of myGlass, as the Home is, and not of one MainActivity: whoever keeps something for
 * the Home with Android, a widget of another app or a shortcut, keeps it also while it can be put back. Those look from threads
 * of their own, and what they find neither on the Home nor in a step they let go, for good: so the Home and its steps change
 * together here, and are [seen] together.
 *
 * @param home the Home there is
 * @param clock the time, in nanoseconds
 * @param change changes that, as [io.github.sirionero.myglass.SettingsStore.changeHome] does: what it is given may be asked
 * more than once, when someone else changes the Home in the same moment, and its last answer is the one that counts
 */
class Undo(private val home: () -> HomeLayout, private val clock: () -> Long = System::nanoTime, private val change: ((HomeLayout) -> HomeLayout) -> Unit) {
    private val kept = MutableStateFlow(Steps())
    val steps: StateFlow<Steps> get() = kept

    /** When something was last undone. */
    private var last: Long? = null

    /** The Home there is and the steps that are good for it, as they were in one moment. */
    @Synchronized
    fun seen(): Seen = home().let { Seen(it, kept.value.on(it)) }

    /** A hand changes the Home as [how] says, while it is being changed: from there it can be undone ([Past]). */
    @Synchronized
    fun step(at: String?, how: (HomeLayout) -> HomeLayout) {
        lateinit var was: HomeLayout
        lateinit var now: HomeLayout
        change { home ->
            was = home
            how(home).also { now = it }
        }
        kept.value = kept.value.done(was, now, at)
    }

    /** Says something more of what a hand did, on the Home there is and on those of before: see [Steps.amended]. */
    @Synchronized
    fun amend(how: (HomeLayout) -> HomeLayout) {
        lateinit var was: HomeLayout
        change { home ->
            was = home
            how(home)
        }
        kept.value = kept.value.on(was).amended(how)
    }

    /**
     * Puts back the Home there was before the last step, as [Steps.undone] says. Null when there is nothing to undo: then nothing
     * changes. Nor for a finger that [came] down again as soon as something was undone: who touches twice in a hurry means that
     * alone, and what was done before it nobody could do again.
     */
    @Synchronized
    fun undo(came: Long? = null, able: (HomeLayout) -> HomeLayout = { it }): Undone? {
        if (came != null && last?.let { came - it in 0 until TWICE } == true) return null
        var undone: Undone? = null
        change { home ->
            undone = kept.value.undone(home, able)
            undone?.home ?: home
        }
        kept.value = undone?.left ?: Steps()
        if (undone != null) last = clock()
        return undone
    }

    /** Nothing can be put back any more: the Home is no longer being changed. */
    @Synchronized
    fun forget() {
        kept.value = Steps()
    }

    /** The Home is another one: if it was not a hand that changed it, as here, nothing can be put back. */
    @Synchronized
    fun look() {
        kept.value = kept.value.on(home())
    }
}

/** See [Undo.seen]. */
data class Seen(val home: HomeLayout, val steps: Steps)

/**
 * Whether a widget of myGlass with a part of that [kind] is on the Home, or on one that a hand can still put back: what is kept for
 * that part while nobody looks at it, the last song with its cover or the events, is kept as long as this is so.
 */
fun Seen.shows(kind: PartKind): Boolean = (steps.all.map { it.home } + home).any { one -> one.tiles.any { tile -> tile.widget?.parts?.any { it.kind == kind } == true } }
