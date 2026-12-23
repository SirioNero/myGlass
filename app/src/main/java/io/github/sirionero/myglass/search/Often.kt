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

    private companion object {
        const val WEEK = 7 * 24 * 3600 * 1000.0
    }
}

/** How many apps are remembered: those opened less are forgotten. */
private const val KEPT = 300

fun Map<String, Often>.opened(key: String, time: Long): Map<String, Often> {
    val all = this + (key to Often((this[key]?.now(time) ?: 0.0) + 1, time))
    return if (all.size <= KEPT) all else all.entries.sortedByDescending { it.value.now(time) }.take(KEPT).associate { it.toPair() }
}

/** The [count] keys opened more, among those that are still [there]. */
fun Map<String, Often>.most(count: Int, time: Long, there: (String) -> Boolean): List<String> =
    entries.filter { there(it.key) }.sortedByDescending { it.value.now(time) }.take(count).map { it.key }
