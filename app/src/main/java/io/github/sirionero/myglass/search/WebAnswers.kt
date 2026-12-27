package io.github.sirionero.myglass.search

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

/** From the touch, what comes within this is shown, its pictures too; what has not come by then is let go. */
internal const val WEB_WAIT = 5_000L

/** At the most, in bytes: the titles that Wikipedia suggests, its pages, a picture. */
internal const val SUGGESTIONS_MOST = 16 * 1024
internal const val PAGES_MOST = 64 * 1024
internal const val PICTURE_MOST = 512 * 1024

/** How large a picture is drawn, in dp: on the card, and at the start of a row. */
internal const val CARD_PICTURE = 72
internal const val ROW_PICTURE = 40

/** A touch counts on the row that asks only when it has been as it is, where it is, for so long. */
private const val STILL = 500L

/** What went wrong with a request. Its kind is all that is known of it, and all that the log says. */
internal enum class WebTrouble {
    /** There is no way to the network: no connection, airplane mode, or GrapheneOS's permission Network off for myGlass. */
    NoWay,

    /** It took too long. */
    Late,

    /** Something else came than what was asked for: another code, somewhere else to go. */
    Answer,

    /** More than may be read. */
    TooLarge,

    /** It was not asked at all: an address that is not one of [WebPlaces], or a store of cookies that somebody set. */
    Refused,

    /** Anything else. */
    Broken,
}

/** What went wrong, and of an answer that was not the one asked for the [code] that it had, which says why. */
internal class WebFailure(val trouble: WebTrouble, val code: Int? = null) : Exception(trouble.name)

/** What asks the web for myGlass: what there is at [url], [most] bytes at the most, or a [WebFailure]. */
internal fun interface WebDoor {
    suspend fun get(url: String, most: Int): ByteArray
}

/** How it goes with the results from the web, for the [words] that were typed. */
internal sealed interface WebNow {
    val words: String?

    /** Nobody asked for them: the row asks. */
    data object Unasked : WebNow {
        override val words: String? get() = null
    }

    data class Asking(override val words: String) : WebNow

    data class Shown(override val words: String, val found: WebFound) : WebNow

    /** Both answered, with nothing. */
    data class Empty(override val words: String) : WebNow

    /** Not all of them answered, and what came is nothing. Without a [way] to the network none of them did. */
    data class Silent(override val words: String, val way: Boolean) : WebNow
}

/**
 * The results from the web for the words in the field, which are asked for only when somebody touches the row that asks
 * ([ask]): never by themselves, at a letter or when the search opens. Two at once, both to Wikipedia in the language of the
 * phone ([wiki]): for its first pages, and for the titles that begin as the words do; then the [pictures] of what is shown,
 * three at the most. What has come within [within] of the touch is shown, and the rest let go.
 *
 * Nothing of it goes to a disk: it is here while the search is there, and only for the words that are in the field. Other words
 * ([keep]), the search closed, the source turned off, a minute of rest ([drop]): it is all let go, what is still being asked too.
 */
internal class WebAnswers<P : Any>(
    private val scope: CoroutineScope,
    private val door: WebDoor,
    private val wiki: () -> String,
    private val clock: () -> Long,
    private val within: Long = WEB_WAIT,
    /** Where it says how many of the pictures came ([picturesSaid]): numbers, and never an address. */
    private val said: (String) -> Unit = {},
    /** What a picture is, drawn as large as it is shown: so many dp a side. Null if it is none. */
    private val picture: (bytes: ByteArray, side: Int) -> P?,
) : Memory {
    private val state = MutableStateFlow<WebNow>(WebNow.Unasked)
    val now: StateFlow<WebNow> get() = state

    private val seen = MutableStateFlow<Map<String, P?>>(emptyMap())

    /** The pictures of what is shown, by their addresses: null for one that did not come. */
    val pictures: StateFlow<Map<String, P?>> get() = seen

    private var job: Job? = null

    /** Another each time something else is asked for, or nothing: what comes for one before goes nowhere. */
    private var turn = 0

    /**
     * Somebody touched the row for what is [typed]: it is asked for, once. Again only when it did not all come, with "Try again".
     * What goes is the [words][WebPlaces.words] of it.
     */
    @Synchronized
    fun ask(typed: String) {
        val words = WebPlaces.words(typed) ?: return
        val was = state.value
        if (was.words == words && was !is WebNow.Silent) return
        val mine = start(WebNow.Asking(words))
        job = scope.launch { look(words, mine) }
    }

    /** What is [typed] now: what came for other words goes, and what is still asked for them is let go. */
    @Synchronized
    fun keep(typed: String) {
        val was = state.value.words ?: return
        if (was != WebPlaces.words(typed)) start(WebNow.Unasked)
    }

    override fun refresh() {}

    @Synchronized
    override fun drop() {
        if (state.value != WebNow.Unasked || job?.isActive == true) start(WebNow.Unasked)
    }

    override fun turn(on: Boolean) {
        if (!on) drop()
    }

    private fun start(next: WebNow): Int {
        job?.cancel()
        job = null
        turn++
        state.value = next
        seen.value = emptyMap()
        return turn
    }

    private suspend fun look(words: String, mine: Int) = coroutineScope {
        val began = clock()
        val language = wiki()
        val suggested = async { came { readTitles(door.get(WebPlaces.suggestions(words, language), SUGGESTIONS_MOST)) ?: unread() } }
        val paged = async { came { readPages(door.get(WebPlaces.pages(words, language), PAGES_MOST)) ?: unread() } }
        withTimeoutOrNull(within) { listOf(suggested, paged).joinAll() }
        val suggestions = suggested.result()
        val pages = paged.result()
        val found = webFound(suggestions.value, pages.value)
        val all = listOf(suggestions, pages)
        val end = when {
            !found.nothing -> WebNow.Shown(words, found)
            all.all { it is Came.Got } -> WebNow.Empty(words)
            else -> WebNow.Silent(words, way = !all.all { (it as? Came.Failed)?.trouble == WebTrouble.NoWay })
        }
        if (!settle(mine, end) || end !is WebNow.Shown) return@coroutineScope
        val wanted = found.pictures
        val card = found.card?.picture
        val arrived = AtomicInteger()
        val missed = AtomicInteger()
        withTimeoutOrNull((within - (clock() - began)).coerceAtLeast(0)) {
            wanted.map { url ->
                launch {
                    val got = came { picture(door.get(url, PICTURE_MOST), if (url == card) CARD_PICTURE else ROW_PICTURE) }
                    (if (got.value != null) arrived else missed).incrementAndGet()
                    shown(mine, url, got.value)
                }
            }.joinAll()
        }
        // What has not come by now is not waited for any more.
        for (url in wanted) shown(mine, url, null, over = false)
        if (still(mine)) said(picturesSaid(wanted.size, arrived.get(), missed.get()))
    }

    /** Whether a turn is still this one. */
    @Synchronized
    private fun still(mine: Int) = mine == turn

    /** What came for a turn, if that is still this one. */
    @Synchronized
    private fun settle(mine: Int, end: WebNow): Boolean {
        if (mine != turn) return false
        state.value = end
        return true
    }

    @Synchronized
    private fun shown(mine: Int, url: String, one: P?, over: Boolean = true) {
        if (mine == turn && (over || url !in seen.value)) seen.value = seen.value + (url to one)
    }
}

/** What a request gave: what was read of it, or what went wrong. */
private sealed interface Came<out T> {
    class Got<out T>(val it: T) : Came<T>

    class Failed(val trouble: WebTrouble) : Came<Nothing>
}

private val <T> Came<T>.value: T? get() = (this as? Came.Got)?.it

private suspend fun <T> came(ask: suspend () -> T): Came<T> = try {
    Came.Got(ask())
} catch (e: WebFailure) {
    Came.Failed(e.trouble)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    // An answer that can't be read, or a picture that is none.
    Came.Failed(WebTrouble.Broken)
}

/** What came is not what was asked for: as if it had not come. */
private fun unread(): Nothing = throw WebFailure(WebTrouble.Answer)

/**
 * How many of the pictures of what came were [wanted], how many [came] and how many did [not] (nothing, or not a picture), and
 * so how many came too late: what the log says of them. Why one did not come the network says for itself (`Web.kt`).
 */
internal fun picturesSaid(wanted: Int, came: Int, not: Int): String {
    if (wanted == 0) return "what came has no pictures"
    val late = wanted - came - not
    return "$came of $wanted pictures came" + (if (not > 0) ", $not did not" else "") + (if (late > 0) ", $late too late" else "")
}

/** What it gave, if it has come: one that has not is let go. */
private suspend fun <T> Deferred<Came<T>>.result(): Came<T> {
    if (isCompleted) return await()
    cancel()
    return Came.Failed(WebTrouble.Late)
}

/**
 * The row that asks the web, as touches come on it. What a touch there does can't be taken back, as what is written would be
 * out of the phone: one counts only when the row has said the same words, in the same place, for half a second, and nothing has
 * changed around it meanwhile ([Calm]). A finger that was already on its way was for something else, and so is the second of two
 * quick touches that sent away a menu that was over it. All the times are those of the clock of the touches.
 */
internal class Knock(private val calm: Calm) {
    private var words: String? = null
    private var place = Float.NaN
    private var side = Float.NaN
    private var since = 0L
    private var counts = false

    /** From [now] on it says these [words]. */
    fun says(words: String, now: Long) {
        if (words == this.words) return
        this.words = words
        since = now
    }

    /** It is at this height on the screen. A little up or down is nothing: it takes more to come under a finger. */
    fun lies(at: Float, slight: Float, now: Long) {
        if (abs(place - at) <= slight) return
        place = at
        since = now
    }

    /**
     * It is at this place on the screen, [x] from its side and [y] from its top, as a name in a row of others: when one before it
     * goes, it comes to the side where that was, at the same height, under a finger that was for that one. A little to a side is
     * nothing, as a little up or down.
     */
    fun lies(x: Float, y: Float, slight: Float, now: Long) {
        if (abs(side - x) <= slight && abs(place - y) <= slight) return
        side = x
        place = y
        since = now
    }

    fun down(now: Long) {
        counts = words != null && calm.at(now) && now - since >= STILL
    }

    /** The finger that came down is up again, still on it: whether that was a touch on it. */
    fun up(): Boolean = counts.also { counts = false }

    /** The finger went away from it, or to scroll. */
    fun lost() {
        counts = false
    }

    /** Without a finger, all at once: for who has the screen read, or uses a keyboard. */
    fun click(now: Long): Boolean {
        down(now)
        return up()
    }
}
