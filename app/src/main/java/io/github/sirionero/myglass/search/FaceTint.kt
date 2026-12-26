package io.github.sirionero.myglass.search

import io.github.sirionero.myglass.theme.isGrey
import io.github.sirionero.myglass.theme.luminance
import io.github.sirionero.myglass.ui.laidOver
import io.github.sirionero.myglass.ui.standingOut

/*
 * The colour of somebody who has no photo. It is not a sign, which is in the colour of the text: it stands for a photo, and a
 * photo has its colours. Each person has one of their own, always the same.
 */

/** How much of their colour the disc of somebody has, on a light pane and on a dark one. */
private const val ON_LIGHT = 0.18f
private const val ON_DARK = 0.24f

/** How much the letters stand out from it, at the least. */
private const val LETTERS = 4.5

/** A grey, for a theme without colours: there is always one. */
private const val NO_COLOUR = 0xFF8E8E93.toInt()

/** What a face of initials is drawn with: the colour of its [disc], and that of its [letters]. */
internal class Tint(val disc: Int, val letters: Int)

/**
 * The colour of somebody: one of the [palette] of the theme, by their [key], so always the same one for the same person, and
 * never a grey while the palette has another colour.
 */
internal fun colourFor(key: String, palette: List<Int>): Int {
    val colours = palette.filterNot(::isGrey).ifEmpty { palette }.ifEmpty { return NO_COLOUR }
    return colours[Math.floorMod(key.hashCode(), colours.size)]
}

/**
 * The face of somebody of that [colour] on a [pane]: a disc of their colour over it, 18% of it on a light pane and 24% on a dark
 * one, and on it their letters, of the same colour, made lighter or darker until they stand out from it by 4.5 to 1.
 */
internal fun tintOf(colour: Int, pane: Int): Tint {
    val disc = laidOver(colour, if (luminance(pane) > 0.5f) ON_LIGHT else ON_DARK, pane)
    return Tint(disc, standingOut(colour, disc, LETTERS))
}
