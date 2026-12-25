package io.github.sirionero.myglass.apps

/**
 * The drawing of an icon that is a sign, alone: white pixels, as opaque as there is of it in each. It is a sign when it has
 * one colour, on a ground of one that is white or grey, as Android asks of the actions of an app: then what it shows is in
 * its outline, and it can be drawn in any colour, beside other signs. Null for one that is a picture, as a face or a letter on
 * the colour of a contact, and for one that may be. [pixels] is a square of [side] by [side] ARGB pixels.
 */
internal fun signOf(pixels: IntArray, side: Int): IntArray? {
    val ground = groundOf(pixels, side) ?: return null
    if (ground.covered < 0.60f || ground.even < 0.90f || !isGrey(ground.colour)) return null
    fun drawn(at: Int) = pixels[at] ushr 24 >= SEEN && apart(pixels[at], ground.colour) > SAME
    // Where a drawing ends a point is half of it and half of its ground. What colour it has, those farther in say.
    val inside = ArrayList<Int>()
    for (y in EDGE until side - EDGE) for (x in EDGE until side - EDGE) {
        val at = y * side + x
        if (drawn(at) && drawn(at - EDGE) && drawn(at + EDGE) && drawn(at - EDGE * side) && drawn(at + EDGE * side)) inside += pixels[at]
    }
    if (inside.isEmpty()) return null
    val ink = commonest(inside)
    if (inside.count { apart(it, ink) <= ONE_COLOUR } < inside.size * 0.85f) return null
    val whole = apart(ink, ground.colour)
    return IntArray(pixels.size) { at ->
        val opacity = if (pixels[at] ushr 24 >= SEEN) (apart(pixels[at], ground.colour) * 255 / whole).coerceAtMost(255) else 0
        (opacity shl 24) or 0xFFFFFF
    }
}

/** Where there is something to see in a square of [side] by [side] [pixels]: from left and top to right and bottom, both past the last one. Null when there is nothing. */
internal fun boxOf(pixels: IntArray, side: Int): IntArray? {
    var left = side
    var top = side
    var right = 0
    var bottom = 0
    for (y in 0 until side) for (x in 0 until side) {
        if (pixels[y * side + x] ushr 24 < FAINTEST) continue
        left = minOf(left, x)
        top = minOf(top, y)
        right = maxOf(right, x + 1)
        bottom = maxOf(bottom, y + 1)
    }
    return if (right > left) intArrayOf(left, top, right, bottom) else null
}

private fun isGrey(colour: Int): Boolean {
    val parts = listOf(colour shr 16 and 0xFF, colour shr 8 and 0xFF, colour and 0xFF)
    return parts.max() - parts.min() <= SAME
}

/** How far the edge of a drawing goes, in pixels: what is smoothed there, and smoothed again when an old icon is drawn at another size. */
private const val EDGE = 2

/** How far from each other the points of a drawing of one colour can be: more than the ground, as many have a second tone. */
private const val ONE_COLOUR = 48

/** Less opaque than this, what is left of a drawing at its edge doesn't count for how large it is. */
private const val FAINTEST = 0x40
