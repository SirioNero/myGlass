package io.github.sirionero.myglass.search

import kotlinx.serialization.Serializable
import kotlin.math.pow

/**
 * How much an app is opened: every time counts one, and what was counted is worth half after a week. So an app of
 * today comes before one that was opened more, but last summer. [at] is when [score] was worth that.
 */
@Serializable
data class Often(val score: Double = 0.0, val at: Long = 0) {
    /** A clock that was put back does not make it worth more. */
    fun now(time: Long): Double = score * 0.5.pow((time - at).coerceAtLeast(0) / WEEK)
}

private const val WEEK = 7 * 24 * 3600 * 1000.0

/** How many apps are remembered: those opened less are forgotten. */
private const val KEPT = 300

fun Map<String, Often>.opened(key: String, time: Long): Map<String, Often> {
    val all = this + (key to Often((this[key]?.now(time) ?: 0.0) + 1, time))
    return if (all.size <= KEPT) all else all.entries.sortedByDescending { it.value.now(time) }.take(KEPT).associate { it.toPair() }
}

/** The [count] keys opened more, among those that are still [there]. */
fun Map<String, Often>.most(count: Int, time: Long, there: (String) -> Boolean): List<String> =
    entries.filter { there(it.key) }.sortedByDescending { it.value.now(time) }.take(count).map { it.key }

/**
 * The apps opened more that a row shows: it had [before], and they are [now]. For whom is [looking] at it they keep their
 * places, and no other one comes in, not even for an app that is just being opened: the row only loses those that are no
 * longer [there], and all of them once they are forgotten. A row that had none takes what comes: whoever opens the search
 * as soon as myGlass has started finds them a moment later, and not the next time.
 */
fun <T> mostShown(before: List<T>, now: List<T>, looking: Boolean, there: (T) -> Boolean): List<T> =
    if (!looking || before.isEmpty() || now.isEmpty()) now else before.filter(there)
