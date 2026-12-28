package io.github.sirionero.myglass.ui

import io.github.sirionero.myglass.apps.Dots

/*
 * What the choice of the dots of the notifications says under it, as the rest of the app asks for an access: a line before
 * it is asked, a line after a no, and what Android may have refused by itself only after a no said there. DotsChoice.kt
 * draws it.
 */

/** What is under the choice of the dots. */
enum class DotsLine {
    /** Nothing: there is nothing to say. */
    Quiet,

    /** None chosen, and no access: where it is given, and what myGlass does with the notifications. */
    Allow,

    /** A dot chosen, and no access: the line of the two widgets, which asks again with a touch. */
    Ask,

    /** The same after a no said here, and under it what to do if Android said no without asking, with the way there. */
    Stuck,

    /** With the access, Android has its own dots off for the whole phone, which turns these off too. */
    AndroidOff,

    /** With the access, and Android doesn't let it be read whether it has them on: these follow it too. */
    AndroidToo,
}

/**
 * What is said under the [chosen] dots: [allowed] is whether Android gives the notifications to myGlass, [refused] whether it
 * was told no from here ([refusedHere]), and [android] whether Android has its own dots on, null where it can't be read.
 */
fun dotsLine(chosen: Dots, allowed: Boolean, refused: Boolean, android: Boolean?): DotsLine = when {
    chosen == Dots.None -> if (allowed) DotsLine.Quiet else DotsLine.Allow
    !allowed -> if (refused) DotsLine.Stuck else DotsLine.Ask
    android == false -> DotsLine.AndroidOff
    android == null -> DotsLine.AndroidToo
    else -> DotsLine.Quiet
}

/**
 * Whether Android was told no from here, once myGlass is back on the screen: its page for the access was opened from here
 * ([asked]) and left without it, or it was so [before] and is not [allowed] yet. Android taking it back by itself, or a copy
 * that brings a dot, is no no said here.
 */
fun refusedHere(asked: Boolean, before: Boolean, allowed: Boolean): Boolean = !allowed && (asked || before)
