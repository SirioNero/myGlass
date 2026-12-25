package io.github.sirionero.myglass.home

import io.github.sirionero.myglass.ui.Motion

/**
 * Whether the keyboard has gone by itself, as it does with Android's way back: while it is up that one is for it. A search
 * with nothing written in it has nothing left to do then, and goes with it.
 *
 * It is something that happens, and not how things are: a keyboard that has not come yet has not gone. And a finger that
 * begins the gesture has the keyboard already: Android says at once that it is going, takes it down by a tenth at most, and
 * brings it back up when the finger thinks better of it. So it has gone only once a good part of it is out of the way.
 *
 * Nor has it gone when another one takes its place, as with the key for that or the one that listens: Android has none on
 * the screen for as long as the other needs to come. But it says which one is [chosen] before it takes the first away.
 */
class KeyboardGone(private val chosen: () -> String?) {
    /** How high it was as long as it was meant to be there, for somebody who writes; else zero. */
    private var stood = 0

    /** Which one it is, as Android had it when it came, and how high it was going to be. */
    private var which: String? = null
    private var high = 0

    /**
     * To be told each time that one of these changes: how high the keyboard is going to be, [to], how high it is [now], and
     * whether somebody is [writing], with the caret in the field and the window in front of the others. Who sends the
     * keyboard away for a reason of their own takes the caret away first, and then this says nothing.
     */
    fun look(to: Int, now: Int, writing: Boolean): Boolean {
        if (to > 0 && to != high) which = chosen()
        high = to
        if (!writing) {
            stood = 0
        } else if (to > 0) {
            stood = now
        } else if (now < stood * Motion.KEYBOARD_GONE) {
            stood = 0
            return chosen() == which
        }
        return false
    }
}

/** What a touch does that nothing in the search has taken. */
enum class Untaken { Nothing, Keyboard, Close }

/**
 * A touch at the height [at], on the search alone, whose last thing [ends] there, with a [strip] under it. Down to the end
 * of that strip, all across the screen, it was for something that it has missed by little, and does nothing. Farther down
 * there is only the veil: that closes the search, and what is written goes with it. So with the [keyboard] there, and
 * something [written], the first touch only sends the keyboard away, as Android's way back does.
 */
fun untaken(at: Float, ends: Float, strip: Float, written: Boolean, keyboard: Boolean): Untaken = when {
    at <= ends + strip -> Untaken.Nothing
    written && keyboard -> Untaken.Keyboard
    else -> Untaken.Close
}

/**
 * Whether a finger that came [down] then is the second touch of somebody who touched twice, [within] so long, what opens
 * the search or what closes it, which was [asked] for by the first. The second one was for the same thing, and not for what
 * has come under it meanwhile.
 */
fun twice(down: Long, asked: Long, within: Long): Boolean = down - asked < within
