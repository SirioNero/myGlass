package io.github.sirionero.myglass.home

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** How many of the last things done can be undone, one after the other. */
const val UNDOES = 20

/**
 * The [home] as it was before something that a hand did to it, and what it was done to, [at] this id, which is where to look
 * once it is undone. Null for what came from nowhere on it, as an action out of a menu.
 */
data class Past(val home: HomeLayout, val at: String? = null)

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
            if (!home.looks(now)) return Undone(home, all[index].at, if (index == 0) Steps() else Steps(all.take(index), home))
        }
        return null
    }
}

/** A [home] of before, that is the one there is again; what to look for on it, [at] this id; and the steps that are [left]. */
class Undone(val home: HomeLayout, val at: String?, val left: Steps)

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
 * @param change changes that, as [io.github.sirionero.myglass.SettingsStore.changeHome] does: what it is given may be asked
 * more than once, when someone else changes the Home in the same moment, and its last answer is the one that counts
 */
class Undo(private val home: () -> HomeLayout, private val change: ((HomeLayout) -> HomeLayout) -> Unit) {
    private val kept = MutableStateFlow(Steps())
    val steps: StateFlow<Steps> get() = kept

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

    /** Puts back the Home there was before the last step, as [Steps.undone] says. Null when there is nothing to undo: then nothing changes. */
    @Synchronized
    fun undo(able: (HomeLayout) -> HomeLayout = { it }): Undone? {
        var undone: Undone? = null
        change { home ->
            undone = kept.value.undone(home, able)
            undone?.home ?: home
        }
        kept.value = undone?.left ?: Steps()
        return undone
    }

    /** Nothing can be put back any more: the Home is no longer being changed, or has left the screen. */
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
