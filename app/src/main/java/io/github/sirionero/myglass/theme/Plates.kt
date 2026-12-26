package io.github.sirionero.myglass.theme

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * What an old icon lies on. It is a picture with an outline of its own, which can't be cut to the shape of the others: it is
 * drawn a little smaller on a plate of that shape. The plate is one colour, and hides what is under it: the [usual] one of
 * its theme or, for a drawing that would be lost there, the [other].
 */
data class Plates(val usual: Int, val other: Int) {
    /** How the name that an icon is kept with says the usual one alone: what lies on it is the same in every theme that has it. */
    val first = "$SAID${argbToHex(usual)}"
    private val both = "$first or ${argbToHex(other)}"

    /**
     * The plate for a drawing of these [pixels], as they are with nothing under them: the usual one, unless too little of
     * the drawing stands out from it. A black one isn't seen on the plate of a dark theme, nor a white one on a white plate.
     * On a dark plate only what is lighter counts: black is at nearly 2 to 1 from a dark grey, and it is dark on dark. And it
     * takes more there: the reds, blues and greens that white is read on are not lost on it, but they are dull. On a light one
     * a few lines are enough: a pale sheet is a sheet by what is written on it, and by its shadow.
     */
    fun under(pixels: IntArray): Int {
        val plate = luminance(usual)
        val light = isLight(usual)
        val by = if (light) APART else APART_FROM_DARK
        var drawn = 0
        var apart = 0
        for (pixel in pixels) {
            if (pixel ushr 24 < 0x80) continue
            drawn++
            if (contrast(pixel, usual) >= by && (luminance(pixel) < plate) == light) apart++
        }
        return if (apart < drawn * if (light) ENOUGH else ENOUGH_ON_DARK) other else usual
    }

    /** The two of them in the name of an icon that lies on the other: that it is there, and not on the usual one, is of both. */
    override fun toString() = both

    companion object {
        /** How that name begins to say a plate. */
        const val SAID = "on "

        /** A point of a drawing stands out from its plate by this much, from a dark one by more. */
        private const val APART = 1.5
        private const val APART_FROM_DARK = 2.0

        /**
         * How much of the drawing has to, on a light plate and on a dark one. Of the clock of Android, a dark dial in a light ring,
         * it is from 0.31 to 0.34 as it is drawn large or small: the second is far enough from that for one plate at every size.
         */
        private const val ENOUGH = 0.06
        private const val ENOUGH_ON_DARK = 0.25
    }
}

/** A plate that nobody chose: the hue of the glass that the theme has, a step lighter than its dock, and never a strong colour. */
private const val DUSK = 0.22f

/**
 * Over a photo it is lighter still, and nearly grey: any colour in it would be one that the photo hasn't. A little darker it
 * would be as bright as the dock there, and nothing but its edge would be seen.
 */
private const val ON_PHOTO = 0.28f
private const val NEARLY_GREY = 0.06f

private const val WHITE = 0xFFFFFFFF.toInt()

/** The plates of the old icons in this theme: what its file says, or white in a light theme and a dark tone of its glass in a dark one. */
val GlassTheme.iconPlates: Plates
    get() = platesOf(iconPlate?.let(::hexToArgb)?.let { it or 0xFF000000.toInt() } ?: if (dark) dusk(glass.tint) else WHITE, glass.tint)

/**
 * What the file of this theme would say of its plate if it were drawn for a photo ([overPhoto][io.github.sirionero.myglass.glass.overPhoto]):
 * the one of a dark theme was chosen beside its own wallpaper, and over a photo of another colour its slate is seen as such.
 * There it is as that of a light theme on a Home that is turned: under Dark the very one of Light, and with one of them by day
 * and the other by night the old icons are the same pictures. The white one of a light theme is white over any photo.
 */
val GlassTheme.photoPlate: String?
    get() = if (dark) argbToHex(toned(hexToArgb(glass.tint) ?: 0, ON_PHOTO, NEARLY_GREY)) else iconPlate

/** The same on a Home that is turned, where all that lies there is of the colour of the text of this theme ([veiled][io.github.sirionero.myglass.glass.veiled]). */
val GlassTheme.turnedPlates: Plates
    get() {
        val text = hexToArgb(ink) ?: 0
        return platesOf(if (isLight(text)) WHITE else toned(text, ON_PHOTO, NEARLY_GREY), ink)
    }

private fun platesOf(usual: Int, glass: String) = Plates(usual, if (isLight(usual)) dusk(glass) else WHITE)

private fun dusk(glass: String) = toned(hexToArgb(glass) ?: 0, DUSK, DUSK)

private fun isLight(argb: Int) = luminance(argb) > 0.5f

/** A colour of the hue of this one, so [light] and at the most so [strong], from 0 to 1 as HSL counts the two. */
fun toned(argb: Int, light: Float, strong: Float): Int {
    val parts = FloatArray(3) { (argb shr (16 - 8 * it) and 0xFF) / 255f }
    val middle = (parts.max() + parts.min()) / 2
    // How far its strongest part is from its weakest: with the same hue the three come nearer or go farther together.
    val apart = parts.max() - parts.min()
    val by = if (apart == 0f) 0f else minOf(apart / (1f - abs(2 * middle - 1f)), strong) * (1f - abs(2 * light - 1f)) / apart
    return parts.fold(0xFF) { sum, part -> sum shl 8 or ((light + (part - middle) * by) * 255).roundToInt().coerceIn(0, 255) }
}
