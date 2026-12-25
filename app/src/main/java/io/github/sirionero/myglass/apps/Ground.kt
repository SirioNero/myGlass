package io.github.sirionero.myglass.apps

import kotlin.math.abs

/**
 * What an icon has along a frame a little inside its edge, which is where a ground of its own is seen.
 *
 * @param colour what there is most of, all of it opaque
 * @param covered how much of the frame has anything at all, from 0 to 1
 * @param even how much of that is this colour, or so near it that nobody tells the two apart
 */
internal class Ground(val colour: Int, val covered: Float, val even: Float)

/** The ground of an icon of [side] by [side] ARGB [pixels]; null when there is nothing along its frame. */
internal fun groundOf(pixels: IntArray, side: Int): Ground? {
    val frame = frameOf(pixels, side)
    val seen = frame.filter { it ushr 24 >= SEEN }
    if (seen.isEmpty()) return null
    val colour = commonest(seen)
    return Ground(colour, seen.size / frame.size.toFloat(), seen.count { apart(it, colour) <= SAME } / seen.size.toFloat())
}

/** The points along four lines, each an eighth of the side inside one edge. */
internal fun frameOf(pixels: IntArray, side: Int): List<Int> {
    val inset = side / 8
    val frame = ArrayList<Int>()
    for (i in inset until side - inset) {
        frame += pixels[inset * side + i]
        frame += pixels[(side - 1 - inset) * side + i]
        frame += pixels[i * side + inset]
        frame += pixels[i * side + side - 1 - inset]
    }
    return frame
}

/** The colour there is most of, taking close ones as the same. */
internal fun most(colours: List<Int>): Int = colours.groupingBy { it and ALIKE }.eachCount().maxByOrNull { it.value }?.key ?: 0

/** The colour there is most of, as it is and not as it was counted: the middle of those that were taken as the same. */
internal fun commonest(colours: List<Int>): Int {
    val most = most(colours)
    val same = colours.filter { it and ALIKE == most }
    if (same.isEmpty()) return most
    fun middle(shift: Int) = (same.sumOf { it ushr shift and 0xFF } + same.size / 2) / same.size
    return 0xFF000000.toInt() or (middle(16) shl 16) or (middle(8) shl 8) or middle(0)
}

/** How far two colours are from each other, from 0 to 255, where they are farthest. */
internal fun apart(a: Int, b: Int): Int = maxOf(
    abs((a shr 16 and 0xFF) - (b shr 16 and 0xFF)),
    abs((a shr 8 and 0xFF) - (b shr 8 and 0xFF)),
    abs((a and 0xFF) - (b and 0xFF)),
)

/** From this opacity on a point of an icon is there. */
internal const val SEEN = 0x80

/** So near, two colours are the same one. */
internal const val SAME = 24

private const val ALIKE = 0xFFF0F0F0.toInt()
