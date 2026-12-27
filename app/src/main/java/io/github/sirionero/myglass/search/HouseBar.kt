package io.github.sirionero.myglass.search

import kotlin.math.abs
import kotlin.math.roundToInt

/** A bar counts only once it has been as it is for so long, as a button does: a finger that was already on its way was for something else. */
private const val STILL = 500L

/** How far one step goes, for who sets a bar without a finger. */
internal const val STEP = 5

/** How long after the last step of who sets a bar without a finger its value goes: they may be going further. */
internal const val STEPPED = 600L

/** Whether a finger that has gone [across] and [down] goes along the bar: one that goes more up or down scrolls the list. */
internal fun along(across: Float, down: Float): Boolean = abs(across) > abs(down)

/**
 * The bar of a light, a player or the lights of a room, which sets how far it is turned up (docs/SOURCES.md, "Which rows get a
 * bar"): what it shows, since when it is so, and what the finger on it does. As with a button ([Press]) nothing happens by a
 * finger that somebody did not mean:
 *
 * - one that comes less than half a second after the bar came, showed another level or went to another place, or after there
 *   was a change around it ([Calm]), moves nothing and sets nothing;
 * - one that goes more up or down than sideways is the list's, and leaves the bar as it was;
 * - while a finger counts the bar goes as far as it goes, from where it was, not to where it came down; and only where it is
 *   lifted is the level asked for: once, and not if that is what the bar showed already.
 *
 * Who has the screen read sets it by steps, or to a value: the bar shows it, and it is asked for when they have stopped for a
 * moment ([due]). All the times are those of the clock of the touches, in milliseconds.
 */
internal class Slide(private val calm: Calm) {
    private var level: Int? = null
    private var since = 0L
    private var place = Float.NaN
    private var held: Held? = null
    private var told: Told? = null

    /** A finger on it, whether it [counts], the level [from] which it went, and the one that it would leave there. */
    private class Held(val counts: Boolean, val from: Int) {
        var at = from
    }

    /** A level set without a finger, [at] that time. */
    private class Told(val level: Int, val at: Long)

    /** What the bar shows now: under a finger that counts, where that is; what was set without a finger; or else its level. Null for no bar. */
    val showing: Int? get() = showing(level)

    /** The same, once it is told that it shows this [level] ([shows]): for what is written before that, as the bar is composed. */
    fun showing(level: Int?): Int? = held?.takeIf { it.counts }?.at ?: told?.level?.takeIf { level == this.level } ?: level

    /** The bar shows [level] from [now] on: that which the source says, or which is on its way. Null when there is no bar. */
    fun shows(level: Int?, now: Long) {
        if (level == this.level) return
        this.level = level
        since = now
        // What was set from another level would be another thing now.
        told = null
    }

    /** It is at this height on the screen. A little up or down is nothing: it takes more to come under a finger. */
    fun lies(at: Float, slight: Float, now: Long) {
        if (abs(place - at) <= slight) return
        place = at
        since = now
    }

    /** A finger has come down on it. */
    fun down(now: Long) {
        held = Held(level != null && told == null && calm.at(now) && now - since >= STILL, level ?: LEVEL_RANGE.first)
    }

    /**
     * The finger has gone [by] along the bar, which is [long], since it came down. Brought to the start the level is none; a
     * little way from there it is the least that there is, so that a light that was off is not left off by a finger that moved.
     */
    fun moved(by: Float, long: Float) {
        val held = held ?: return
        if (long <= 0f || by.isNaN()) return
        val to = held.from + by / long * LEVEL_RANGE.last
        held.at = when {
            to <= LEVEL_RANGE.first -> LEVEL_RANGE.first
            to < LEVEL_RANGE.first + 1 -> LEVEL_RANGE.first + 1
            else -> to.roundToInt().coerceAtMost(LEVEL_RANGE.last)
        }
    }

    /** The finger has gone up or down, to scroll, or was taken away: the bar is as it was. */
    fun lost() {
        held = null
    }

    /** The finger is lifted: the level to ask for, if any. */
    fun up(now: Long): Int? {
        val finger = held ?: return null
        held = null
        val level = level ?: return null
        if (!finger.counts || finger.at == level) return null
        this.level = finger.at
        since = now
        return finger.at
    }

    /** One step [higher], or lower, for who has the screen read: whether the bar went. */
    fun step(higher: Boolean, now: Long): Boolean = showing?.let { set(it + if (higher) STEP else -STEP, now) } ?: false

    /** Set to [to] by who has the screen read: whether the bar went there. It is asked for a moment after the last ([due]). */
    fun set(to: Int, now: Long): Boolean {
        val level = level ?: return false
        if (held != null || !calm.at(now) || told == null && now - since < STILL) return false
        val next = to.coerceIn(LEVEL_RANGE.first, LEVEL_RANGE.last)
        if (next == (told?.level ?: level)) return false
        told = Told(next, now)
        return true
    }

    /** What was set without a finger, once nothing more has been for a moment: the level to ask for, if any. */
    fun due(now: Long): Int? {
        val told = told ?: return null
        if (now - told.at < STEPPED) return null
        this.told = null
        if (told.level == level) return null
        level = told.level
        since = now
        return told.level
    }
}
