package io.github.sirionero.myglass.glass

import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.hexToArgb
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** How much the text of a theme has to stand out from its glass, as WCAG counts it: from 1, not at all, to 21, black on white. */
private const val TEXT = 4.5f

/** The same for its accent: as little as the themes of myGlass get to over the wallpapers they were drawn with. */
private const val ACCENT = 2.1f

/** A colour that hardly stands out from the glass alone, one the user chose maybe, has to keep only so much of that. */
private const val KEPT = 0.6f

/**
 * A light glass, with dark text on it, is still a light one over a dark picture if, where the picture is darkest, it
 * has this much of the brightness of its own colour. It can be read on long before, and there it is a grey: milk in
 * water.
 */
private const val LIGHT = 0.8f

/** A picture is a dark one from here down, */
private const val DARK = 0.2f

/** and not at all from here up: over one in between the glass has that much less to keep. */
private const val MIDDLE = 0.5f

/**
 * Where the slider of the transparency ([Tuning.clear]) is for the glass of this theme over a picture that goes from so
 * dark to so bright ([lights]): one of two places, and none between them. In the middle, the theme as it was drawn, as
 * long as its glass is glass of its own colour there, with words that can be read on it, where the picture is farthest
 * from that colour. Else at its end, where a pane is a sheet that hides all but a hint of the picture
 * ([io.github.sirionero.myglass.theme.GlassLook.PLANE]): glass that covers as much as it just takes to be read on is a
 * grey halfway, neither glass nor its colour.
 */
fun GlassTheme.clearOver(picture: ClosedFloatingPointRange<Float>): Float {
    val tint = brightness(hexToArgb(glass.tint) ?: 0)

    /** How bright a pane is, as the theme was drawn, with this behind it. */
    fun pane(behind: Float) = behind + (tint - behind) * glass.cover
    fun reads(colour: String, enough: Float): Boolean {
        val writing = brightness(hexToArgb(colour) ?: 0)
        // Where it is lost first: a dark one where the picture is dark, a light one where it is bright.
        val behind = if (writing < tint) picture.start else picture.endInclusive
        return contrast(pane(behind), writing) >= min(enough, contrast(tint, writing) * KEPT)
    }
    val text = brightness(hexToArgb(ink) ?: 0)
    val own = when {
        // Pale text on a pale glass, or dark on dark: there is no light glass to keep, nor a dark one.
        contrast(tint, text) < TEXT -> true
        // A light glass is one with dark text, that is read on it as such: seen where the picture is darkest.
        tint > text -> pane(picture.start) >= least(tint, picture.start)
        // A dark one is the same thing in a mirror: seen where the picture is brightest.
        else -> 1f - pane(picture.endInclusive) >= least(1f - tint, 1f - picture.endInclusive)
    }
    return if (own && reads(ink, TEXT) && reads(accent, ACCENT)) Tuning().clear else 0f
}

/**
 * How bright a light glass of this colour is at least, where the picture behind it is [darkest], to be still a light
 * glass: [LIGHT] of its colour over a dark picture, less and less up to one that isn't dark at all, which asks only
 * that it is no darker for the glass. And never more than its colour: over a picture lighter than the glass, which
 * can only be as light as it is, that would be asked in vain.
 */
private fun least(tint: Float, darkest: Float): Float =
    min(tint, darkest + (tint * LIGHT - darkest) * ((MIDDLE - darkest) / (MIDDLE - DARK)).coerceIn(0f, 1f))

/** From how dark to how bright a picture is ([brightness]), but for a tenth of it at each end: a lamp or a shadow isn't the picture. */
fun lights(pixels: IntArray): ClosedFloatingPointRange<Float> {
    val sorted = FloatArray(pixels.size) { brightness(pixels[it]) }.apply { sort() }
    val out = sorted.size / 10
    return sorted[out]..sorted[sorted.size - 1 - out]
}

/** What a picture has in it is about this root of the light it gives. */
private const val GAMMA = 2.2f

/** How bright a colour is, from 0 to 1: the grey that gives as much light, a number like those that the glass mixes. */
fun brightness(argb: Int): Float {
    fun light(shift: Int) = ((argb shr shift and 0xFF) / 255f).pow(GAMMA)
    return (0.2126f * light(16) + 0.7152f * light(8) + 0.0722f * light(0)).pow(1 / GAMMA)
}

/** How much two greys stand out from each other, from 1 to 21. */
fun contrast(one: Float, other: Float): Float {
    val a = one.pow(GAMMA) + 0.05f
    val b = other.pow(GAMMA) + 0.05f
    return max(a, b) / min(a, b)
}
