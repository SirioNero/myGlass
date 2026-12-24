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
