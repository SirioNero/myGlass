package io.github.sirionero.myglass.ui

import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.huesApart
import io.github.sirionero.myglass.theme.isGrey
import io.github.sirionero.myglass.theme.luminance
import io.github.sirionero.myglass.theme.toned
import kotlin.math.roundToInt

/*
 * The colour of a light that is on, which every theme has: its gold. In the things of a house colour comes from what is true,
 * and a light that is on is one of those things. And what is written over it. Worked out once for a theme and the pane it lies
 * on, as the Home is (Theme.home).
 */

/** How much of the ink the ground of a bar has, on every theme: what the light has to stand out from. */
const val TRACK = 0.09f

/** The hue of gold, in degrees, as HSL counts them. */
private const val GOLD_HUE = 45.0

/** A gold for a theme whose colours are all grey. */
private const val GOLD = 0xFFE0A100.toInt()

/** Lighter than this, as HSL counts it, a colour is a cream: as a light that is on it would look like one that is off. */
private const val PALE = 0.8f

/**
 * How much the light stands out from the ground of its bar, at the least, and what is written over it from the light. For the
 * first it takes no more: a gold made as dark as a sign has to be on a light glass is a brown, which looks like no light. That it
 * is on, and how far, is written there too.
 */
private const val SEEN = 1.8
private const val READ = 4.5

/** How far a colour is made lighter or darker at each step, until it stands out as it has to. */
internal const val STEP = 0.005f

/**
 * The light that is on, for a theme: the colour that its file says ([told]), or else that of its [palette] and its [accent]
 * whose hue is the nearest to gold. Then lighter or darker, with that hue, until it stands out by 1.8 to 1 from the ground of a
 * bar, which is the [ink] at 9% over the [pane] where it lies: the glass of the theme, or the veil of a Home. And what is
 * written over it has to be read there by 4.5 to 1: where neither the ink nor the pane would be, as on a dark gold of a theme
 * whose ink is a brown, it goes further from the pane, which is then what is written on it.
 */
fun lampOf(told: Int?, palette: List<Int>, accent: Int, ink: Int, pane: Int): Int {
    val lamp = standingOut(told ?: goldOf(palette + accent), laidOver(ink, TRACK, pane), SEEN)
    return if (maxOf(contrast(ink, lamp), contrast(pane, lamp)) >= READ) lamp else standingOut(lamp, pane, READ)
}

/** What is written over the light: the [ink], or the colour of the [pane], the one of the two that stands out from it more. */
fun onLampOf(lamp: Int, ink: Int, pane: Int): Int = if (contrast(ink, lamp) >= contrast(pane, lamp)) ink else pane

/**
 * Of these colours, the one whose hue is the nearest to gold: not a grey, which has no hue, nor a cream, while there is
 * another one. Of two as near, the first.
 */
internal fun goldOf(colours: List<Int>): Int {
    val coloured = colours.filterNot(::isGrey)
    if (coloured.isEmpty()) return GOLD
    return coloured.filter { lightness(it) <= PALE }.ifEmpty { coloured }.minBy { huesApart(hue(it), GOLD_HUE) }
}

/**
 * [colour], or the nearest one of the same hue that stands out by [ratio] from [ground]: darker on a light ground and lighter on
 * a dark one, or the way that [darker] says. Where none does, the one that stands out the most.
 */
internal fun standingOut(colour: Int, ground: Int, ratio: Double, darker: Boolean = luminance(ground) > 0.5f): Int {
    if (contrast(colour, ground) >= ratio) return colour
    var light = lightness(colour)
    var best = colour
    while (if (darker) light > 0f else light < 1f) {
        light = (if (darker) light - STEP else light + STEP).coerceIn(0f, 1f)
        best = toned(colour, light, 1f)
        if (contrast(best, ground) >= ratio) return best
    }
    return best
}

/** [top] with so much [alpha] over [bottom], which is all of one colour: what is seen there. */
internal fun laidOver(top: Int, alpha: Float, bottom: Int): Int {
    fun channel(shift: Int) = ((bottom shr shift and 0xFF) + ((top shr shift and 0xFF) - (bottom shr shift and 0xFF)) * alpha).roundToInt().coerceIn(0, 255)
    return (0xFF shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
}

/**
 * [top] with so much [alpha] over a picture as bright as [behind] on the whole, as [io.github.sirionero.myglass.glass.brightness]
 * tells it: what is seen there, as near as can be told without knowing its colours.
 */
internal fun seenOver(top: Int, alpha: Float, behind: Float): Int {
    val grey = (behind.coerceIn(0f, 1f) * 255).roundToInt()
    return laidOver(top, alpha, (0xFF shl 24) or (grey shl 16) or (grey shl 8) or grey)
}

/** How light a colour is, from 0 to 1, as HSL counts it. */
internal fun lightness(argb: Int): Float {
    val parts = intArrayOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF)
    return (parts.max() + parts.min()) / 510f
}

/** The hue of a colour, in degrees, as HSL counts it: 0 for a grey. */
private fun hue(argb: Int): Double {
    val r = argb shr 16 and 0xFF
    val g = argb shr 8 and 0xFF
    val b = argb and 0xFF
    val most = maxOf(r, g, b)
    val apart = (most - minOf(r, g, b)).toDouble()
    if (apart == 0.0) return 0.0
    val sixth = when (most) {
        r -> (g - b) / apart
        g -> 2.0 + (b - r) / apart
        else -> 4.0 + (r - g) / apart
    }
    return (sixth * 60.0 + 360.0) % 360.0
}
