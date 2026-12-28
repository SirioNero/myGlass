package io.github.sirionero.myglass.search

import androidx.compose.foundation.lazy.LazyListState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The search alone that was closed without reaching anything ([Left]), to be found again for so many [minutes] after: one, and in the
 * memory only, on the [clock] that counts the time since the phone started. With it stays what the web and the music apps said for its
 * words, which is not asked again; and once it is not kept any more that is let go ([letGo]), unless the results show it. What the
 * phone found is not kept: it is looked for again. What is still on its way when the results go is let go then ([pause]): nobody is
 * there to wait for it.
 */
internal class Keeping(
    private val scope: CoroutineScope,
    private val minutes: () -> Int,
    private val clock: () -> Long,
    private val pause: () -> Unit = {},
    private val letGo: () -> Unit,
) {
    private var left: Left? = null
    private var ending: Job? = null

    /** How many results are on the screen now, one for each Home that shows some. */
    private var shown = 0

    /** Whether a search is kept, and with it what came for its words. */
    val keeps: Boolean
        @Synchronized get() = left != null

    /** The search alone was closed, and leaves [one]: null when it leaves nothing, as one that reached something. */
    @Synchronized
    fun leave(one: Left?) {
        ending?.cancel()
        ending = null
        left = one?.takeIf { it.alive(clock(), minutes()) }
        val kept = left ?: return letGoUnseen()
        ending = scope.launch {
            // The clock of a delay stops while the phone sleeps: it may only come later than that, and then it is over all the same.
            while (true) {
                val rest = kept.closed + minutes() * 60_000L - clock()
                if (rest <= 0) break
                delay(rest)
            }
            synchronized(this@Keeping) {
                if (left === kept) {
                    left = null
                    ending = null
                    letGoUnseen()
                }
            }
        }
    }

    /** The search alone opens by its door: what it left, if it is still to be found. Either way it is not kept any more. */
    @Synchronized
    fun take(): Left? {
        val one = left ?: return null
        left = null
        ending?.cancel()
        ending = null
        val alive = one.takeIf { it.alive(clock(), minutes()) }
        if (alive == null) letGoUnseen()
        return alive
    }

    /**
     * A line of these [words] was written once their search was closed, as its answer comes late: the search reached somewhere, and is not
     * to be found again. One kept for other words stays.
     */
    @Synchronized
    fun spent(words: String) {
        if (left?.words?.trim() == words.trim()) leave(null)
    }

    /** It is not to be found again: "No" was chosen on the page of the search. */
    @Synchronized
    fun forget() = leave(null)

    /** Other minutes were chosen on the page: from now on it is kept as long as they say, from when it was closed. */
    @Synchronized
    fun chosen() = leave(left)

    /** The results of a search come on the screen ([on]) or go: there what the web and the music apps said is in front of somebody. */
    @Synchronized
    fun shows(on: Boolean) {
        shown += if (on) 1 else -1
        if (!on && left == null) letGoUnseen()
        if (!on && left != null && shown <= 0) pause()
    }

    private fun letGoUnseen() {
        if (shown <= 0) letGo()
    }
}

/**
 * What the results show, for when the search alone is left: the groups whose other rows were asked for ([opened]), where their list is,
 * the row of the events over if it is open ([past]), the music apps whose songs are all shown ([songs]), and when the words were
 * written ([written]).
 */
internal class Showing(
    val opened: Set<Group>,
    val at: Scrolled?,
    val past: Fold? = null,
    val songs: Set<String> = emptySet(),
    val written: Long? = null,
)

/** Where a [list] is now, by the key of its row at the top; null at the top itself, where it is anyway. */
internal fun scrolledOf(list: LazyListState): Scrolled? {
    val index = list.firstVisibleItemIndex
    val offset = list.firstVisibleItemScrollOffset
    if (index == 0 && offset == 0) return null
    val key = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.key ?: return null
    return Scrolled(key, offset)
}

/**
 * The list of a search that is back, brought once to where it was ([at]): as soon as the row that was at its top is there again, and
 * only within [WAITS] of its coming ([since]) and while nobody has scrolled it. After that somebody has begun to look somewhere else,
 * and that stays.
 */
internal class Return(private var at: Scrolled?, private val since: Long) {
    /** Whether it may still be brought there. */
    val waits: Boolean get() = at != null

    /** The rows of the list are those with these [keys], from the top, [now]. */
    fun bring(list: LazyListState, keys: List<Any>, now: Long) {
        val to = at ?: return
        if (now - since > WAITS || list.firstVisibleItemIndex != 0 || list.firstVisibleItemScrollOffset != 0) {
            at = null
            return
        }
        val index = keys.indexOf(to.key)
        if (index < 0) return
        list.requestScrollToItem(index, to.offset)
        at = null
    }

    private companion object {
        /** The rows of the slow sources come within this as a rule, when what they read is still in the memory. */
        const val WAITS = 400L
    }
}

/** The key that a piece of the pane has in its list (SearchResults): there is a row of the list for each of them. */
internal val Piece<*>.key: Any
    get() = when (this) {
        is Piece.Rows -> section.group
        is Piece.Offers -> "offers"
    }

/** A finger on a button of a thing of the house, or on its bar: it does what that says, and so the words have reached something. */
internal fun Searching.touch(id: String, kind: ThingKind, verb: Verb, level: Int? = null) {
    search.house.touch(id, kind, verb, level)
    reached(Reached(Reached.HOUSE, kind.code))
}

/** And on the bar of the lights of a room. */
internal fun Searching.touchLights(room: String, verb: Verb, level: Int? = null) {
    search.house.touchLights(room, verb, level)
    reached(Reached(Reached.ROOM))
}
