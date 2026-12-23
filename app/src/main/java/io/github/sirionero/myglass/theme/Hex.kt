package io.github.sirionero.myglass.theme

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
