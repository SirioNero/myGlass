package io.github.sirionero.myglass.apps

import kotlin.math.abs
import kotlin.math.hypot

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

/** Whether an icon has a ground of its own: along most of its frame, a disc leaves the corners free, and of one colour. */
internal val Ground.own: Boolean get() = covered >= 0.60f && even >= 0.90f

/**
 * An old icon that is a tile already, or a disc: on a plate it would be a tile on a tile. Its [colour] goes on to the edge of
 * any shape in place of the plate, and [pixels] is what lies there: the icon without the edge that the tile had, nor its shadow.
 */
internal class OwnTile(val colour: Int, val pixels: IntArray)

/** The icon of [side] by [side] ARGB [pixels] as an [OwnTile]; null for one that isn't. */
internal fun ownTile(pixels: IntArray, side: Int): OwnTile? {
    val ground = groundOf(pixels, side)?.takeIf { it.own && noHoles(pixels, side) } ?: return null
    // What is all there, and at a little distance from what isn't: 2 points for an icon of 168.
    val whole = IntArray(pixels.size) { ((pixels[it] ushr 24) - 230).coerceAtLeast(0) * 255 / 25 }
    val by = (side * 2 + 167) / 168
    val inside = leastAround(leastAround(whole, side, 1, by), side, side, by)
    return OwnTile(ground.colour, IntArray(pixels.size) { (inside[it] shl 24) or (pixels[it] and 0xFFFFFF) })
}

/**
 * Whether nothing is missing of the disc that touches the four lines of the frame from inside. A ring, the frame of a photo and
 * a disc that its drawing is cut out of have all of their frame in one colour too: as a tile they would be that colour, with
 * nothing on it. What has another outline is no tile, and lies on a plate.
 */
internal fun noHoles(pixels: IntArray, side: Int): Boolean {
    val middle = (side - 1) / 2f
    var all = 0
    var there = 0
    for (y in 0 until side) for (x in 0 until side) {
        if (hypot(x - middle, y - middle) > middle - side / 8) continue
        all++
        if (pixels[y * side + x] ushr 24 >= SEEN) there++
    }
    return there >= all * 0.995f
}

/** Each of the [values] of a square made as small as the least of those that are so far, [by], along its rows, or its columns when a [step] is a row. */
private fun leastAround(values: IntArray, side: Int, step: Int, by: Int) = IntArray(values.size) { at ->
    val place = at / step % side
    var least = values[at]
    for (other in maxOf(-by, -place)..minOf(by, side - 1 - place)) least = minOf(least, values[at + other * step])
    least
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
