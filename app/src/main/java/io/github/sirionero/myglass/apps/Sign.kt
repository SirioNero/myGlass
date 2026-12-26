package io.github.sirionero.myglass.apps

/**
 * The drawing of an icon that is a sign, alone: white pixels, as opaque as there is of it in each. It is a sign when it has
 * one colour, on a ground of one that is white or grey, as Android asks of the actions of an app: then what it shows is in
 * its outline, and it can be drawn in any colour, beside other signs. One on no ground can be a sign too, see [onNothing]. Null
 * for one that is a picture, as a face or a letter on the colour of a contact, and for one that may be. [pixels] is a square of
 * [side] by [side] ARGB pixels.
 */
internal fun signOf(pixels: IntArray, side: Int): IntArray? {
    val ground = groundOf(pixels, side)?.takeIf { it.own } ?: return onNothing(pixels, side)
    if (!isGrey(ground.colour)) return null
    fun drawn(at: Int) = pixels[at] ushr 24 >= SEEN && apart(pixels[at], ground.colour) > SAME
    // Where a drawing ends a point is half of it and half of its ground. What colour it has, those farther in say.
    val inside = ArrayList<Int>()
    for (y in EDGE until side - EDGE) for (x in EDGE until side - EDGE) {
        val at = y * side + x
        if (drawn(at) && drawn(at - EDGE) && drawn(at + EDGE) && drawn(at - EDGE * side) && drawn(at + EDGE * side)) inside += pixels[at]
    }
    if (inside.isEmpty()) return onNothing(pixels, side)
    val ink = commonest(inside)
    if (inside.count { apart(it, ink) <= ONE_COLOUR } < inside.size * 0.85f) return null
    val whole = apart(ink, ground.colour)
    /** Whether a point is on the ground, and not where that ends: a disc has a shadow there, which would pass for drawing. */
    fun within(at: Int): Boolean {
        for (y in -EDGE..EDGE step EDGE) for (x in -EDGE..EDGE step EDGE) {
            val next = at + y * side + x
            if (at % side + x in 0 until side && next in pixels.indices && pixels[next] ushr 24 < SEEN) return false
        }
        return true
    }
    return IntArray(pixels.size) { at ->
        val opacity = if (within(at)) (apart(pixels[at], ground.colour) * 255 / whole).coerceAtMost(255) else 0
        (opacity shl 24) or 0xFFFFFF
    }
}

/**
 * The sign that lies on nothing, or null. All of one black, white or grey it shows what it is by its outline alone, and many apps
 * draw their actions like that; in a colour it may be a picture. A disc or a tile with nothing in it is none: it has no more
 * than its ground.
 */
private fun onNothing(pixels: IntArray, side: Int): IntArray? {
    val seen = pixels.filter { it ushr 24 >= SEEN }
    if (seen.isEmpty() || noHoles(pixels, side)) return null
    val ink = commonest(seen)
    if (!isGrey(ink) || seen.count { apart(it, ink) <= SAME } < seen.size * 0.98f) return null
    return IntArray(pixels.size) { pixels[it] or 0xFFFFFF }
}

/** Where an icon goes whose sign is beside its badge, see [asideOf]: drawn this [part] as large, from [x] and [y], all as parts of the side. */
internal class Aside(val part: Float, val x: Float, val y: Float)

/**
 * Where the icon of an action goes that has the badge of its app: what it shows is the outline of its sign, and the badge would lie on a
 * piece of it. The [sign], white on nothing in a square of [side] by [side], goes so far to the left and the top that it is whole, and is
 * no larger than there is room for. So does every one, or two actions of an app would have two sizes. Null for one that is larger than
 * a sign is on its ground, as the mark of a site: that one has its badge on it, as a picture has.
 */
internal fun asideOf(sign: IntArray, side: Int): Aside? {
    val (left, top, right, bottom) = boxOf(sign, side) ?: return null
    val long = maxOf(right - left, bottom - top) / side.toFloat()
    if (long > SIGN) return null
    val part = minOf(1f, ASIDE / long)
    return Aside(part, ASIDE_AT - (left + right) / 2f / side * part, ASIDE_AT - (top + bottom) / 2f / side * part)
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

/** How long the sign of an action is at the most, as a part of the side: Android asks for less than half, and some fill more. */
private const val SIGN = 0.58f

/** And beside its badge, where its middle is so far from the left and the top. The badge begins at 0.6 of the side, or a little after. */
private const val ASIDE = 0.38f
private const val ASIDE_AT = 0.415f

/** Less opaque than this, what is left of a drawing at its edge doesn't count for how large it is. */
private const val FAINTEST = 0x40
