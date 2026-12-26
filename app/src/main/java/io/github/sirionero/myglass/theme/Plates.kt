package io.github.sirionero.myglass.theme

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * What an old icon lies on. It is a picture with an outline of its own, which can't be cut to the shape of the others: it is
 * drawn a little smaller on a plate of that shape. The plate is the icon's own: it has two, a light one and a dark one, of the
 * colour of its drawing ([OwnPlates]). These, of a theme, say only which of the two is tried first: the light one where the
 * [usual] plate of the theme is light, the dark one where it is dark. [other] is that of the other side.
 */
data class Plates(val usual: Int, val other: Int) {
    /** How the name that an icon is kept with says the usual one alone: what lies on it is the same in every theme that has it. */
    val first = "$SAID${argbToHex(usual)}"
    private val both = "$first or ${argbToHex(other)}"

    /** Whether an old icon tries its light plate first under these. */
    val light = isLight(usual)

    /** The plate of a drawing of these [pixels], as they are with nothing under them: see [plateOf]. */
    fun under(pixels: IntArray): Plate = plateOf(pixels, light)

    /** The two of them in the name of an icon that lies on the other: that it is there, and not on the usual one, is of both. */
    override fun toString() = both

    companion object {
        /** How that name begins to say a plate. */
        const val SAID = "on "
    }
}

/** Where an old icon lies: on [colour], one of its own two plates, the [light] one or the dark one. */
data class Plate(val colour: Int, val light: Boolean)

/**
 * The two plates of an old icon, of the colour of its drawing: [light], to lie under a dark drawing, and [dark], under a light one.
 * Neither is ever white: on a white plate an icon is a white stamp, and the list of the apps of a light theme a sheet of them.
 */
data class OwnPlates(val light: Int, val dark: Int)

/**
 * The plates of a drawing of these [pixels], as they are with nothing under them: of its colour ([colourOf]), pale or deep, and far
 * from as strong as a colour can be, or they would be louder than what is drawn on them; grey for one that has none.
 */
fun ownPlates(pixels: IntArray): OwnPlates = colourOf(pixels)?.let { OwnPlates(toned(it, PALE, PALE_STRONG), toned(it, DEEP, DEEP_STRONG)) } ?: GREY

/**
 * The colour of a drawing of these [pixels]: what its points of colour have most of, a few hues near each other, as their mean. Null
 * where so few of them have one that it is a drawing in black, white or grey with a speck of colour, and where none of its colours
 * wins: of three as much as the others, the plate would be of one of them.
 */
fun colourOf(pixels: IntArray): Int? {
    var drawn = 0
    var coloured = 0
    val weights = DoubleArray(HUES)
    for (pixel in pixels) {
        if (pixel ushr 24 < 0x80) continue
        drawn++
        val hue = hueOf(pixel)
        if (hue < 0) continue
        coloured++
        weights[hue] += strengthOf(pixel)
    }
    if (coloured == 0 || coloured < drawn * FEW) return null
    fun around(hue: Int) = (0 until WINDOW).sumOf { weights[(hue + it) % HUES] }
    val from = (0 until HUES).maxBy(::around)
    if (around(from) < weights.sum() * WINS) return null
    // The hue of each point is worked out again, and not kept: this is asked at every size an icon is drawn in, and an
    // array as large as the picture, or three numbers for each point, would be a heap for the collector of the memory each time.
    var red = 0.0
    var green = 0.0
    var blue = 0.0
    var all = 0.0
    for (pixel in pixels) {
        if (pixel ushr 24 < 0x80) continue
        val hue = hueOf(pixel)
        if (hue < 0 || (hue - from).mod(HUES) >= WINDOW) continue
        val r = pixel shr 16 and 0xFF
        val g = pixel shr 8 and 0xFF
        val b = pixel and 0xFF
        val strong = (maxOf(r, g, b) - minOf(r, g, b)) / 255.0
        red += r * strong
        green += g * strong
        blue += b * strong
        all += strong
    }
    return doubleArrayOf(red, green, blue).fold(0xFF) { sum, part -> sum shl 8 or (part / all).roundToInt().coerceIn(0, 255) }
}

/** How strong the colour of a point is, from 0 for a grey to 1. */
private fun strengthOf(pixel: Int): Double {
    val r = (pixel shr 16 and 0xFF) / 255.0
    val g = (pixel shr 8 and 0xFF) / 255.0
    val b = (pixel and 0xFF) / 255.0
    return maxOf(r, g, b) - minOf(r, g, b)
}

/** Which of the [HUES] slices the colour of a point is in, or -1 for one that is no colour: black, white, a grey, what is nearly white. */
private fun hueOf(pixel: Int): Int {
    val r = (pixel shr 16 and 0xFF) / 255.0
    val g = (pixel shr 8 and 0xFF) / 255.0
    val b = (pixel and 0xFF) / 255.0
    val most = maxOf(r, g, b)
    val least = minOf(r, g, b)
    // How strong it is, and how light.
    val strong = most - least
    val light = (most + least) / 2
    if (strong < CHROMA || light < DARKEST || light > PALEST) return -1
    val hue = when (most) {
        r -> ((g - b) / strong).mod(6.0)
        g -> (b - r) / strong + 2
        else -> (r - g) / strong + 4
    }
    return (hue * HUES / 6).toInt().coerceAtMost(HUES - 1)
}

/**
 * Which of its own plates a drawing of these [pixels] lies on: the one that is tried first, [light] or dark, unless too little of the
 * drawing stands out from it; then the other, unless it is lost there too; and then the one that it is lost on less, for what it would
 * need there. A black one isn't seen on a dark plate, nor a white one on a light plate, nor a yellow one on its pale yellow.
 */
fun plateOf(pixels: IntArray, light: Boolean): Plate {
    val own = ownPlates(pixels)
    val onLight = StandsOut.on(pixels, own.light, light = true)
    val onDark = StandsOut.on(pixels, own.dark, light = false)
    val (tried, then) = if (light) onLight to onDark else onDark to onLight
    val first = tried.enough || !then.enough && tried.part >= then.part
    return if (first == light) Plate(own.light, true) else Plate(own.dark, false)
}

/**
 * How much of a drawing stands out from a plate: [enough], or so short of it, as a [part] of what would be. On a dark plate only what is
 * lighter counts: black is at nearly 2 to 1 from a dark grey, and it is dark on dark. And it takes more there: the reds, blues and greens
 * that white is read on are not lost on it, but they are dull. On a light one a few lines are enough: a pale sheet is a sheet by what is
 * written on it, and by its shadow.
 */
private class StandsOut(val enough: Boolean, val part: Double) {
    companion object {
        fun on(pixels: IntArray, plate: Int, light: Boolean): StandsOut {
            val bright = luminance(plate)
            val by = if (light) APART else APART_FROM_DARK
            val needed = if (light) ENOUGH else ENOUGH_ON_DARK
            var drawn = 0
            var apart = 0
            for (pixel in pixels) {
                if (pixel ushr 24 < 0x80) continue
                drawn++
                if (contrast(pixel, plate) >= by && (luminance(pixel) < bright) == light) apart++
            }
            return StandsOut(apart >= drawn * needed, if (drawn == 0) 1.0 else apart / (drawn * needed))
        }
    }
}

/** A point of a drawing stands out from its plate by this much, from a dark one by more. */
private const val APART = 1.5
private const val APART_FROM_DARK = 2.0

/**
 * How much of the drawing has to, on a light plate and on a dark one. Of the clock of Android, a dark dial in a light ring,
 * it is from 0.31 to 0.34 as it is drawn large or small: the second is far enough from that for one plate at every size.
 */
private const val ENOUGH = 0.06
private const val ENOUGH_ON_DARK = 0.25

/** How light the two plates of an icon are, and how strong at the most, from 0 to 1 as HSL counts them. */
private const val PALE = 0.91f
private const val PALE_STRONG = 0.50f
private const val DEEP = 0.24f
private const val DEEP_STRONG = 0.40f

/** Those of a drawing with no colour, both a step lighter than the others: a grey as light as a colour looks dimmer than it. */
private val GREY = OwnPlates(toned(0, 0.93f, 0f), toned(0, 0.26f, 0f))

/** A point is of a colour from this strength, as far as its strongest part is from its weakest, and between these lights. */
private const val CHROMA = 0.15
private const val DARKEST = 0.12
private const val PALEST = 0.90

/** Under this part of a drawing its points of colour are a speck: it is grey. */
private const val FEW = 0.04

/** The hues are counted in so many slices of 15°, and those of a colour are so many side by side: 45°, a blue from its sky to its navy. */
private const val HUES = 24
private const val WINDOW = 3

/** How much of the weight of all the points of colour those hues have to have, for one colour to win. */
private const val WINS = 0.45

/** A plate that nobody chose: the hue of the glass that the theme has, a step lighter than its dock, and never a strong colour. */
private const val DUSK = 0.22f

/**
 * Over a photo it is lighter still, and nearly grey: any colour in it would be one that the photo hasn't. A little darker it
 * would be as bright as the dock there, and nothing but its edge would be seen.
 */
private const val ON_PHOTO = 0.28f
private const val NEARLY_GREY = 0.06f

private const val WHITE = 0xFFFFFFFF.toInt()

/**
 * The plates of the old icons in this theme: white in a light theme and a dark tone of its glass in a dark one, or what its file says.
 * What an icon lies on is its own: of these only their side counts there ([Plates.light]), the side of the plate that it tries first.
 */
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
