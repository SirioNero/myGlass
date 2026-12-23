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

/** The least a colour can change: the last bit of its blue. */
private const val HAIR = 1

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
 * With nothing but greys they are told as they are, and Android uses its own blue.
 */
fun systemColours(accent: Int?, photo: List<Int>, theme: List<Int>): List<Int> {
    val all = listOf(listOfNotNull(accent), photo, theme).map { group -> group.map { it or OPAQUE }.distinct() }
    val vivid = all.map { group -> group.filterNot(::isGrey) }
    val from = vivid.indexOfFirst { it.isNotEmpty() }
    if (from < 0) return all.flatten().distinct().take(3)
    val first = vivid[from].first()
    val known = all.flatten().toSet()
    val others = vivid.drop(from).flatten().distinct().filter { it != first }.map { it xor HAIR }.filter { it !in known }
    return listOf(first) + others.take(2)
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
