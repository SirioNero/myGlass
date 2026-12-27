package io.github.sirionero.myglass.apps

import kotlin.math.roundToInt

/**
 * The sign of a profile, as Android draws it on the icons of its apps, the way an icon of glass has it: one drawing of one colour,
 * white. Its ground, a disc of white for the work profile, is as opaque as it was, and its drawing, the case in another colour, is a
 * hole in it. Where there is no other colour on it, all of it is the ground. [pixels] are ARGB, as Android gives them, and are left as
 * they are.
 */
internal fun holed(pixels: IntArray): IntArray {
    val seen = pixels.filter { it ushr 24 >= SEEN }
    if (seen.isEmpty()) return IntArray(pixels.size) { pixels[it] or 0xFFFFFF }
    val ground = commonest(seen)
    val drawn = seen.filter { apart(it, ground) > SAME }
    // How far the drawing is from its ground, where it is all drawing: a point at its edge is half of each, and half a hole.
    val whole = if (drawn.isEmpty()) null else apart(commonest(drawn), ground).coerceAtLeast(SAME + 1)
    return IntArray(pixels.size) { at ->
        val left = if (whole == null) 1f else 1f - (apart(pixels[at], ground) / whole.toFloat()).coerceAtMost(1f)
        ((pixels[at] ushr 24) * left).roundToInt() shl 24 or 0xFFFFFF
    }
}
