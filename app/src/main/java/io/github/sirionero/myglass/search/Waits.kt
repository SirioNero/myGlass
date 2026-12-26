package io.github.sirionero.myglass.search

/**
 * When something may be asked for again: not before [least] after the last time; and when it did not work, as long after that
 * as [failed] says, longer each time in a row. The times are those of a clock that only goes on, in milliseconds.
 */
internal class Waits(private val least: Long, private val failed: List<Long>) {
    private var last: Long? = null
    private var fails = 0

    /** How long it is from [now], or zero when it may be asked for at once. */
    fun until(now: Long): Long {
        val last = last ?: return 0
        return (last + (if (fails == 0) least else failed[minOf(fails, failed.size) - 1]) - now).coerceAtLeast(0)
    }

    /** It was asked for, and the answer came [now]: it went [well], or not. */
    fun answered(now: Long, well: Boolean) {
        last = now
        fails = if (well) 0 else fails + 1
    }

    /** It would work now, by all signs: it is only [least] after the last time. */
    fun works() {
        fails = 0
    }

    /** Somebody has done something about it: it may be asked for at once. */
    fun forget() {
        last = null
        fails = 0
    }
}
