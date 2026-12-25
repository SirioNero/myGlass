package io.github.sirionero.myglass.theme

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** "#RRGGBB" or "#AARRGGBB" as an ARGB int, or null when it is neither. */
fun hexToArgb(hex: String): Int? {
    val digits = hex.trim().removePrefix("#")
    if (digits.length != 6 && digits.length != 8) return null
    if (digits.any { it.digitToIntOrNull(16) == null }) return null
    val value = digits.toLong(16)
    return (if (digits.length == 6) value or 0xFF000000L else value).toInt()
}

fun argbToHex(argb: Int): String = "#" + (argb and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')

/** Perceived brightness of a colour, 0 (black) to 1 (white). */
fun luminance(argb: Int): Float {
    val r = (argb shr 16 and 0xFF) / 255f
    val g = (argb shr 8 and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    return 0.2126f * r + 0.7152f * g + 0.0722f * b
}

private const val NEARLY_BLACK = 0xFF14181D.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

/**
 * What is read best on a button filled with this colour: nearly black or white, the one that stands out more from it.
 * Told by how much they do, and not by how bright the colour is: on a coral that isn't bright white is at 2.8 to 1.
 */
fun writingOn(argb: Int): Int = if (contrast(NEARLY_BLACK, argb) > contrast(WHITE, argb)) NEARLY_BLACK else WHITE

/** How much light each step of a channel gives, from 0 to 1. Worked out once: a picture is looked at point by point. */
private val LIGHT = DoubleArray(256) { step -> (step / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) } }

/** How much two colours stand out from each other, from 1 to 21, as WCAG counts it. */
internal fun contrast(one: Int, other: Int): Double {
    fun light(argb: Int) = 0.2126 * LIGHT[argb shr 16 and 0xFF] + 0.7152 * LIGHT[argb shr 8 and 0xFF] + 0.0722 * LIGHT[argb and 0xFF]
    val a = light(one) + 0.05
    val b = light(other) + 0.05
    return max(a, b) / min(a, b)
}
