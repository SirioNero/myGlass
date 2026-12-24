package io.github.sirionero.myglass.glass

import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.tuned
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
 * A light glass, with dark text on it, stays a light one over a dark picture: where the picture is darkest it has this
 * much of the brightness of its own colour. A white one can be read on long before, and there it is a grey: milk in
 * water.
 */
private const val LIGHT = 0.8f

/** A picture is a dark one from here down, */
private const val DARK = 0.2f

/** and not at all from here up: over one in between the glass has that much less to make up. */
private const val MIDDLE = 0.5f

/**
 * Where the slider of the transparency ([Tuning.clear]) has to be for what is on the glass of this theme to be read over
 * a picture that goes from so dark to so bright ([lights]). In the middle, the theme as it was drawn, if that is enough;
 * else as far toward a glass that covers more as it takes, and no further: its end is always enough. A dark glass is
 * then the lightest that can be read on, which over a bright picture is far from black; a light one is [LIGHT] too.
 */
fun GlassTheme.clearOver(picture: ClosedFloatingPointRange<Float>): Float {
    val tint = brightness(hexToArgb(glass.tint) ?: 0)
    fun reads(colour: String, enough: Float, cover: Float): Boolean {
        val writing = brightness(hexToArgb(colour) ?: 0)
        // Where it is lost first: a dark one where the picture is dark, a light one where it is bright.
        val behind = if (writing < tint) picture.start else picture.endInclusive
        return contrast(behind + (tint - behind) * cover, writing) >= min(enough, contrast(tint, writing) * KEPT)
    }
    val darkest = picture.start
    val text = brightness(hexToArgb(ink) ?: 0)
    // A light glass is one with dark text, that is read on it as such: pale text on a pale glass asks for nothing.
    val least = if (tint > text && contrast(tint, text) >= TEXT) {
        darkest + (tint * LIGHT - darkest) * ((MIDDLE - darkest) / (MIDDLE - DARK)).coerceIn(0f, 1f)
    } else {
        0f
    }
    for (step in 50 downTo 1) {
        val clear = step / 100f
        val cover = tuned(Tuning(clear = clear)).glass.cover
        if (reads(ink, TEXT, cover) && reads(accent, ACCENT, cover) && darkest + (tint - darkest) * cover >= least) return clear
    }
    return 0f
}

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
