package io.github.sirionero.myglass.theme

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sqrt

private const val OPAQUE = 0xFF000000.toInt()

/** Below this chroma Android takes a colour for a grey, and builds no palette from it. */
const val GREY_CHROMA = 5.0

/** Ways to move a colour, in levels of its red and of its blue, the shortest first. The green stays: the eye sees it most. */
private val MOVES = (-15..15).flatMap { blue -> (-15..15).map { red -> red to blue } }.sortedBy { (red, blue) -> red * red + blue * blue }

/**
 * The colours myGlass's wallpaper gives Android, which builds the palette of the whole phone from the first one.
 * The others are only further choices in "Wallpaper & style".
 *
 * The first one is what the user chose last and most on purpose: the [accent] picked by hand, or else the most
 * present colour of the [photo] set as wallpaper, or else the first of the [theme]'s own `system` colours. A grey
 * is skipped, because Android would throw it away and put its own blue in its place.
 *
 * Android keeps the colour it has for as long as it is still among the ones it is given, in any place, and tells no
 * app which one it has. So only the first is told as it is, and the others a hair off, which no eye sees: none of
 * them is ever, to the last bit, a colour that came first before or may come first later. Whatever Android had, the
 * colour that comes first now takes its place.
 *
 * Android also writes them down, and when the phone starts it reads them again in an order of its own ([place]). So
 * the others are as far off as it takes to come after the first there too: a level of red or blue three times out of
 * four, and never more than four, or than eight where the red or the blue is next to the end of its range.
 *
 * With nothing but greys they are told as they are, and Android uses its own blue.
 */
fun systemColours(accent: Int?, photo: List<Int>, theme: List<Int>): List<Int> {
    val all = (listOfNotNull(accent) + photo + theme).map { it or OPAQUE }.distinct()
    // Two that differ in the last bit of their blue are one: the second would only take the place of another.
    val vivid = all.filterNot(::isGrey).distinctBy { it or 1 }
    val first = vivid.firstOrNull() ?: return all.take(3)
    val others = vivid.drop(1).take(2).mapNotNull { other -> moved(other) { it !in all && place(it) >= place(first) } }
    return (listOf(first) + others).distinct()
}

/**
 * Where a colour comes among the others once Android has written them down and read them again. They are the keys of a
 * HashMap there, which gives them back by this number, and the ones that share it in the order they were put in. When
 * nobody said how many pixels each of them has, as here, Android takes them as they come.
 */
private fun place(argb: Int): Int = (argb xor (argb ushr 16)) and 15

/** The colour closest to this one that [fits]. */
private fun moved(argb: Int, fits: (Int) -> Boolean): Int? = MOVES.firstNotNullOfOrNull { (red, blue) ->
    val inRange = (argb shr 16 and 0xFF) + red in 0..255 && (argb and 0xFF) + blue in 0..255
    (argb + (red shl 16) + blue).takeIf { inRange && fits(it) }
}

/** Whether Android would throw this colour away when it looks for one to build its palette from. */
fun isGrey(argb: Int): Boolean = seen(argb).chroma < GREY_CHROMA

/** A colour as Android weighs it: its hue, in degrees from 0 to 360, and how far it is from grey. */
class Seen(val hue: Double, val chroma: Double)

/** How far two hues are from each other, in degrees: 0 to 180. */
fun huesApart(one: Double, other: Double): Double = abs((one - other + 540.0) % 360.0 - 180.0)

/**
 * CAM16 in Android's default viewing conditions, as in its `Cam.fromInt`: the same numbers Android's test for
 * greys works on.
 */
fun seen(argb: Int): Seen {
    val xyz = TO_XYZ * doubleArrayOf(linear(argb shr 16 and 0xFF), linear(argb shr 8 and 0xFF), linear(argb and 0xFF))
    val cones = (TO_CONES * xyz).also { for (i in it.indices) it[i] = adapted(DISCOUNT[i] * it[i]) }
    val redGreen = (11.0 * cones[0] - 12.0 * cones[1] + cones[2]) / 11.0
    val yellowBlue = (cones[0] + cones[1] - 2.0 * cones[2]) / 9.0
    val u = (20.0 * cones[0] + 20.0 * cones[1] + 21.0 * cones[2]) / 20.0
    val p2 = (40.0 * cones[0] + 20.0 * cones[1] + cones[2]) / 20.0
    val hue = (Math.toDegrees(atan2(yellowBlue, redGreen)) + 360.0) % 360.0
    val lightness = if (p2 > 0.0) 100.0 * (p2 * NBB / WHITE_RESPONSE).pow(SURROUND * Z) else 0.0
    val eccentricity = 0.25 * (cos(Math.toRadians(if (hue < 20.14) hue + 360.0 else hue) + 2.0) + 3.8)
    val t = 50000.0 / 13.0 * eccentricity * NBB * hypot(redGreen, yellowBlue) / (u + 0.305)
    val alpha = t.pow(0.9) * (1.64 - 0.29.pow(BACKGROUND)).pow(0.73)
    return Seen(hue, alpha * sqrt(lightness / 100.0))
}

private val TO_XYZ = arrayOf(
    doubleArrayOf(0.41233895, 0.35762064, 0.18051042),
    doubleArrayOf(0.2126, 0.7152, 0.0722),
    doubleArrayOf(0.01932141, 0.11916382, 0.95034478),
)
private val TO_CONES = arrayOf(
    doubleArrayOf(0.401288, 0.650173, -0.051461),
    doubleArrayOf(-0.250268, 1.204414, 0.045854),
    doubleArrayOf(-0.002079, 0.048952, 0.953127),
)
private val WHITE = doubleArrayOf(95.047, 100.0, 108.883)

/** A mid grey, L* 50, is behind the colour and lights it. */
private const val MID_GREY = 18.418651851244416
private const val ADAPTING = 200.0 / PI * MID_GREY / 100.0
private const val BACKGROUND = MID_GREY / 100.0
private const val SURROUND = 0.69
private val Z = 1.48 + sqrt(BACKGROUND)
private val NBB = 0.725 / BACKGROUND.pow(0.2)
private val WHITE_CONES = TO_CONES * WHITE
private val DISCOUNT = (1.0 - 1.0 / 3.6 * exp((-ADAPTING - 42.0) / 92.0)).coerceIn(0.0, 1.0).let { d ->
    DoubleArray(3) { i -> d * (100.0 / WHITE_CONES[i]) + 1.0 - d }
}
private val FL = (1.0 / (5.0 * ADAPTING + 1.0)).pow(4).let { k4 ->
    0.2 * k4 * (5.0 * ADAPTING) + 0.1 * (1.0 - k4) * (1.0 - k4) * cbrt(5.0 * ADAPTING)
}
private val WHITE_RESPONSE = (2.0 * adapted(DISCOUNT[0] * WHITE_CONES[0]) + adapted(DISCOUNT[1] * WHITE_CONES[1]) + 0.05 * adapted(DISCOUNT[2] * WHITE_CONES[2])) * NBB

private operator fun Array<DoubleArray>.times(v: DoubleArray) = DoubleArray(3) { i -> this[i][0] * v[0] + this[i][1] * v[1] + this[i][2] * v[2] }

private fun adapted(cone: Double): Double {
    val f = (FL * abs(cone) / 100.0).pow(0.42)
    return sign(cone) * 400.0 * f / (f + 27.13)
}

private fun linear(channel: Int): Double {
    val c = channel / 255.0
    return (if (c <= 0.040449936) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)) * 100.0
}
