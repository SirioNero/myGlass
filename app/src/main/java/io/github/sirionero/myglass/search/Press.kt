package io.github.sirionero.myglass.search

import kotlin.math.abs

/** A touch counts only on a button that has been as it is for so long: a finger that was already on its way was for something else. */
private const val STILL = 500L

/** How long a button that wants a second touch waits for it. */
internal const val ASKS = 3000L

/** What a touch on the button of a thing does. */
internal sealed interface Does {
    /** It came too soon after something changed, or too late: nobody can tell what it was for. */
    data object Nothing : Does

    /** From now on the button says "Confirm". */
    data object Asks : Does

    class Runs(val verb: Verb) : Does
}

/**
 * What there is around the rows of what is found, for all their buttons at once. What is over them goes at once, as a menu
 * does, and the second of two quick touches that sent it away would fall on a button that has been under it all the time. And
 * what moves as it is drawn tells no button that it is somewhere else.
 */
internal class Calm {
    private var around: Any? = null
    private var since = 0L

    /** From [now] on there is this [around] them, whatever it is: each change is one. Null as long as something is over them. */
    fun sees(around: Any?, now: Long) {
        if (around == this.around) return
        this.around = around
        since = now
    }

    /** Whether a finger that comes [now] can be for what is there. */
    fun at(now: Long): Boolean = around != null && now - since >= STILL
}

/**
 * The button of a row, which commands something in a house: what is written on it, since when it is so, and what the touches
 * that come do. Nothing happens by a touch that somebody did not mean:
 *
 * - one that comes less than half a second after the button came, changed its word or went to another place, or after there was
 *   a change around it ([Calm]). So the second of two quick touches does nothing, whatever the first has done;
 * - of what wants two of them, a first one alone, or a second that is not over within the three seconds in which it is asked
 *   for.
 *
 * What it runs is what was written when the finger came down, and not what has come under it meanwhile. All the times are
 * those of the clock of the touches, in milliseconds. Another letter that is typed makes other rows, and each has another of these.
 */
internal class Press(private val calm: Calm) {
    private var verb: Verb? = null
    private var twice = false

    /** Since when it is as it is, where it is. */
    private var since = 0L
    private var place = Float.NaN
    private var asked: Long? = null
    private var held: Held? = null

    /** A finger on it: what was written there when it came, and whether it [counts]. */
    private class Held(val verb: Verb, val asked: Long?, val counts: Boolean)

    /** Whether the next touch is the one that counts. */
    val asks: Boolean get() = asked != null

    /** The button says [verb] from [now] on, or nothing. */
    fun says(verb: Verb?, twice: Boolean, now: Long) {
        if (verb == this.verb && twice == this.twice) return
        this.verb = verb
        this.twice = twice
        asked = null
        since = now
    }

    /** It is at this height on the screen. A little up or down is nothing: it takes more to come under a finger. */
    fun lies(at: Float, slight: Float, now: Long) {
        if (abs(place - at) <= slight) return
        place = at
        since = now
    }

    fun down(now: Long) {
        val asked = asked
        held = verb?.let { Held(it, asked, calm.at(now) && now - since >= STILL && (asked == null || now - asked <= ASKS)) }
    }

    /** The finger that came down is up again, still on it. */
    fun up(now: Long): Does {
        val touch = held ?: return Does.Nothing
        held = null
        // What it can't do any more, it doesn't do.
        if (!touch.counts || verb == null) return Does.Nothing
        if (!twice) return runs(touch.verb, now)
        if (touch.verb != verb || touch.asked != asked) return Does.Nothing
        if (touch.asked == null) {
            asked = now
            since = now
            return Does.Asks
        }
        return if (now - touch.asked <= ASKS) runs(touch.verb, now) else Does.Nothing
    }

    private fun runs(verb: Verb, now: Long): Does {
        asked = null
        since = now
        return Does.Runs(verb)
    }

    /** The finger went away from it, or to scroll. */
    fun lost() {
        held = null
    }

    /** Without a finger, all at once: for who has the screen read, or uses a keyboard. */
    fun click(now: Long): Does {
        down(now)
        return up(now)
    }

    /** Nobody has touched it a second time: it says again what it said, if the time for that is over. */
    fun rest(now: Long) {
        val since = asked ?: return
        if (now - since < ASKS) return
        asked = null
        this.since = now
    }
}

/** The touches that wait while one is being done, each for its turn: no more than [most]. */
internal class Turns<T>(private val most: Int = 3) {
    private val waiting = ArrayDeque<T>()
    private var going = false

    /** Whether there is a turn for [one]: at once, or after those that came before it. */
    fun take(one: T): Boolean {
        if (waiting.size + (if (going) 1 else 0) > most) return false
        waiting.addLast(one)
        return true
    }

    /** The one whose turn it is, when that before it is over. */
    fun next(): T? = waiting.removeFirstOrNull().also { going = it != null }

    /** Those that were waiting: they get no turn any more. */
    fun clear(): List<T> = waiting.toList().also { waiting.clear() }
}

/**
 * Since when each row of what is found is where it is, among the others: as on a button of the house, a touch counts on one only
 * half a second after that. Some rows come in the frame of a letter, others late, the notifications even seconds after, and
 * then a finger that was already on its way was for something else. A row is known by its [are] key, and it stays where it is
 * while the list is scrolled: what moves with the finger has not moved. One that went and came back has come again.
 */
internal class Arrivals {
    /** Where a row is in the order of all of them, and since when. */
    private class Came(val at: Int, val since: Long)

    private var rows = HashMap<Any, Came>()

    /** From [now] on these are the rows, from the top, each by a key of its own. */
    fun are(rows: List<Any>, now: Long) {
        val before = this.rows
        if (rows.size == before.size && rows.withIndex().all { (at, key) -> before[key]?.at == at }) return
        val next = HashMap<Any, Came>(rows.size * 2)
        for ((at, key) in rows.withIndex()) next[key] = before[key]?.takeIf { it.at == at } ?: Came(at, now)
        this.rows = next
    }

    /** Whether a finger that came down [now] on the row [key] was for it. On one that is not among them it was not. */
    fun counts(key: Any, now: Long): Boolean = rows[key]?.let { now - it.since >= STILL } == true
}

/**
 * The keys of the rows of the pane, from its top, as [Arrivals] wants them: each row by its [key]; over those of a group that has
 * [more] to show, the word that shows them, which is a row too; and the places that are offered, one each. One of those that goes
 * moves what is under it as much as a row that comes. A piece of another kind would move the rows under it unseen: it has to
 * say its own rows here.
 */
internal fun <T> List<Piece<T>>.rowKeys(more: (Section<T>) -> Boolean, key: (T) -> Any): List<Any> = flatMap { piece ->
    if (piece is Piece.Offers) piece.groups.map(::Offered)
    else if (piece is Piece.Rows) listOfNotNull<Any>(piece.section.group.takeIf { more(piece.section) }) + piece.section.rows.map(key)
    else emptyList()
}

/** A place that is offered at the end of what was found, among the rows: it says where it is by its [group]. */
private data class Offered(val group: Group)
