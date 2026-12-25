package io.github.sirionero.myglass.search

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What is found, by what it is: in this order on the screen. */
enum class Group { Sums, Apps, Actions, Pages, People, Files, Downloads, Web, Stores }

/** The rows of a [group], the best first. */
class Section<out T>(val group: Group, val rows: List<T>)

/**
 * What arrived goes under what is there already, in the order of the groups: nothing that somebody may be about to
 * touch moves. A group is there once, and never empty.
 */
fun <T> List<Section<T>>.then(arrived: List<Section<T>>): List<Section<T>> =
    this + arrived.filter { one -> one.rows.isNotEmpty() && none { it.group == one.group } }.sortedBy { it.group }

/** How many rows of a group are there before somebody asks for the others. */
private const val FEW = 3

/**
 * How many rows [of] a group are there before somebody asks for the others, with these groups on the screen from the top down.
 * What the phone has comes before what could be installed: under something that it has found itself, an app or a page or a
 * file, there is one app to download, and there are three only where nothing like that is. A group that came in late, under
 * them, doesn't count: with fewer rows here it would move, maybe under a finger.
 */
fun List<Group>.few(of: Group): Int = if (of == Group.Downloads && takeWhile { it != of }.any { it < of }) 1 else FEW

/**
 * The best of what was found: the first of what is there at once, that is [now]; if nothing is, the first of what came
 * [later], by the order of the groups and not by who came first. Until [all] have answered that is not known: somebody of
 * the address book may still be on the way, and the row of the web is there already.
 */
fun <T> firstOf(now: List<Section<T>>, later: List<Section<T>>, all: Boolean): T? =
    now.firstOrNull()?.rows?.first() ?: if (all) later.minByOrNull { it.group }?.rows?.first() else null

/**
 * "Go" on the keyboard, that has to [open] the best of what was found for the words that are [typed]: at once, or as soon
 * as it is known which one it is. The best for other words is not it: pressed right after a letter, it comes before what
 * that letter finds.
 */
class Go<T : Any>(private val typed: () -> String, private val open: (T) -> Unit) {
    private var best: T? = null

    /** The words that [best] was found for, and those that it was pressed for in vain. */
    private var known: String? = null
    private var waits: String? = null

    fun press() {
        val words = typed()
        if (words == known) best?.let(open) else waits = words
    }

    /** The best for these [words] is [one]; null if nothing was found, or if it is not [known] yet. */
    fun found(words: String, one: T?, known: Boolean) {
        best = one
        this.known = words.takeIf { known }
        val waited = waits == words
        // Another letter: what was pressed for those before it is for nothing.
        if (known || !waited) waits = null
        if (known && waited) one?.let(open)
    }

    /** Something else was opened, or the search was left: nothing is to open by itself any more. */
    fun stop() {
        waits = null
    }

    /** Nothing is looked for any more. */
    fun forget() {
        stop()
        best = null
        known = null
    }
}

/**
 * Asks the slow sources all at once, and shows what they found together with the [last] rows, which are always
 * there. Who has not answered within [patience] is not waited for: what it finds goes under the rest when it comes.
 * Each time [show] has all there is until then. One that fails has found nothing.
 */
suspend fun <T> gather(asked: List<suspend () -> Section<T>>, last: List<Section<T>>, patience: Long, show: (List<Section<T>>) -> Unit) = coroutineScope {
    val answers = asked.map { ask ->
        async {
            try {
                ask()
            } catch (_: Exception) {
                // Another letter was typed, and then nobody waits for this one; or it failed by itself.
                currentCoroutineContext().ensureActive()
                null
            }
        }
    }
    withTimeoutOrNull(patience) { answers.awaitAll() }
    val (early, late) = answers.partition { it.isCompleted }
    var shown = emptyList<Section<T>>().then(early.mapNotNull { it.await() } + last)
    show(shown)
    for (answer in late) launch {
        val more = shown.then(listOfNotNull(answer.await()))
        if (more.size > shown.size) {
            shown = more
            show(shown)
        }
    }
}
