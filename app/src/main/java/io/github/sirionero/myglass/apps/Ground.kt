package io.github.sirionero.myglass.apps

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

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

/** The colour of an icon of [side] by [side] ARGB [pixels] that is a tile or a disc of one; null for one that isn't. */
internal fun ownColour(pixels: IntArray, side: Int): Int? = groundOf(pixels, side)?.takeIf { it.own && noHoles(pixels, side) }?.colour

/** The icon of [side] by [side] ARGB [pixels] as an [OwnTile] of this [colour]; null for one that has none. */
internal fun ownTile(pixels: IntArray, side: Int, colour: Int? = ownColour(pixels, side)): OwnTile? {
    colour ?: return null
    // What is all there, and at a little distance from what isn't: 2 points for an icon of 168.
    val whole = IntArray(pixels.size) { ((pixels[it] ushr 24) - WHOLE).coerceAtLeast(0) * 255 / (255 - WHOLE) }
    val by = (side * 2 + 167) / 168
    val inside = leastAround(leastAround(whole, side, 1, by), side, side, by)
    return OwnTile(colour, IntArray(pixels.size) { (inside[it] shl 24) or (pixels[it] and 0xFFFFFF) })
}

/**
 * How large the icon of [side] by [side] ARGB [pixels], a tile of this [colour], is made in a round shape with this [outline], as a part
 * of the side of that, which is 1. As [LARGE] as in a square one, or less where the shape would cut a piece of its drawing away: the
 * tail of a kangaroo, a letter in a corner. Where it does that at any size there is nothing to gain.
 */
internal fun largestIn(outline: FloatArray, pixels: IntArray, side: Int, colour: Int): Float {
    // Neither the line along its edge nor a shadow in it is its drawing.
    val inside = inside(pixels, side, side * 45 / 1000)
    val drawing = pixels.indices.filter { inside[it] && apart(pixels[it], colour) > 90 }
    fun lost(size: Float) = drawing.count {
        val x = ((it % side + 0.5f) / side - 0.5f) * size
        val y = ((it / side + 0.5f) / side - 0.5f) * size
        // Every shape has this much around its middle.
        hypot(x, y) > 0.43f && !holds(outline, x + 0.5f, y + 0.5f)
    }
    if (lost(LARGE) <= drawing.size * 0.004f) return LARGE
    return listOf(1.1f, 1f).firstOrNull { lost(it) <= drawing.size * 0.002f } ?: LARGE
}

/** How large an old icon that is a tile of one colour is, as a part of the side of its shape: the line along its edge is past that. */
internal const val LARGE = 1.2f

/** Whether a point is inside an [outline]: x, y, x, y, ... */
private fun holds(outline: FloatArray, x: Float, y: Float): Boolean {
    var inside = false
    var j = outline.size - 2
    for (i in outline.indices step 2) {
        val ay = outline[i + 1]
        val by = outline[j + 1]
        if ((ay > y) != (by > y) && x < (outline[j] - outline[i]) * (y - ay) / (by - ay) + outline[i]) inside = !inside
        j = i
    }
    return inside
}

/**
 * An old icon that is a tile already, and of more than one colour along its edge: it shades, or has a frame, or is a picture. No
 * colour of it can go on in place of a plate, and on one it would be a tile on a tile: it is made as large as the shape it is cut
 * to. It is from [left] and [top] to [right] and [bottom], in parts of the side of the icon and without its shadow, and
 * [colour] is what there is most of along its edge. It is [even] when nothing of its drawing comes to any of its sides, see
 * [evenSides].
 */
internal class FullTile(val left: Float, val top: Float, val right: Float, val bottom: Float, val colour: Int, val even: Boolean)

/**
 * The icon of [side] by [side] ARGB [pixels] as a [FullTile]; null for one that isn't. A tile is square, or nearly, takes most of
 * the icon, and all of it is there along its sides and in it. Its corners can be round, but not so much that what is around them
 * would be seen in those of the shape: a disc has nothing there, and a figure, a sheet and a letter have an outline of their own. And
 * so has a pile of sheets, one a little past the other: two of its corners are missing, across from each other.
 */
internal fun fullTile(pixels: IntArray, side: Int): FullTile? {
    fun whole(x: Int, y: Int) = pixels[y * side + x] ushr 24 >= WHOLE
    // Of a drawing that goes a little past its tile some points lie outside: a row has as many as this, or it is none of the tile.
    val some = side / 32
    val rows = (0 until side).filter { y -> (0 until side).count { whole(it, y) } >= some }
    val columns = (0 until side).filter { x -> (0 until side).count { whole(x, it) } >= some }
    if (rows.isEmpty() || columns.isEmpty()) return null
    val left = columns.first()
    val top = rows.first()
    val right = columns.last()
    val bottom = rows.last()
    val wide = right - left + 1
    val high = bottom - top + 1
    if (minOf(wide, high) < side * 0.72f || abs(wide - high) > side * 0.06f) return null
    val tenth = wide / 10
    for (x in listOf(left + tenth, right - tenth)) for (y in listOf(top + tenth, bottom - tenth)) if (!whole(x, y)) return null
    fun free(x: Int, y: Int, right: Int, down: Int) = (0..tenth).first { whole(x + it * right, y + it * down) }
    val falling = listOf(free(left, top, 1, 1), free(right, bottom, -1, -1))
    val rising = listOf(free(left, bottom, 1, -1), free(right, top, -1, 1))
    if (maxOf(falling.min() - rising.max(), rising.min() - falling.max()) > wide / 20) return null
    // Along each side, so far in from it, and as far from the corners as they can be round.
    val round = wide / 4
    fun along(far: Int) = (left + round..right - round).flatMap { listOf(pixels[(top + far) * side + it], pixels[(bottom - far) * side + it]) } +
        (top + round..bottom - round).flatMap { listOf(pixels[it * side + left + far], pixels[it * side + right - far]) }
    val thin = maxOf(wide * 3 / 100, 1)
    val edge = along(thin)
    if (edge.count { it ushr 24 >= WHOLE } < edge.size * 0.995f) return null
    // And with no hole in it, which a frame has.
    var missing = 0
    for (y in top + thin..bottom - thin) for (x in left + thin..right - thin) {
        val corner = (x < left + round || x > right - round) && (y < top + round || y > bottom - round)
        if (!corner && pixels[y * side + x] ushr 24 < SEEN) missing++
    }
    if (missing > wide * high * 0.01f) return null
    fun part(at: Int) = at / side.toFloat()
    // What would go on is the same a little further in: of a frame of thin lines it could be the last of one.
    val line = lineOf(left, right + 1)
    val same = along(line).zip(along(line + 2)).count { (a, b) -> apart(a, b) <= SAME }
    val even = same >= edge.size * 0.9f && evenSides(pixels, side, left, top, right + 1, bottom + 1).all { it }
    return FullTile(part(left), part(top), part(right + 1), part(bottom + 1), commonest(edge), even)
}

/** How far in from the edge of a tile from [left] to [right] its line ends, and its shadow. */
private fun lineOf(left: Int, right: Int) = (right - left) * 3 / 100 + 1

/**
 * The sides of a tile that go on, see [goneOn]: the left one, the top, the right one and the bottom. Nothing of the drawing comes to
 * them. A tile can shade along a side, and be of two or three bands, one beside the other: those go on. What a letter interrupts is
 * the same before it and after. The corners don't count: they can be round.
 */
private fun evenSides(pixels: IntArray, side: Int, left: Int, top: Int, right: Int, bottom: Int): BooleanArray {
    val thin = lineOf(left, right)
    val wide = left + thin until right - thin
    val high = top + thin until bottom - thin
    fun even(along: IntRange, at: (Int) -> Int): Boolean {
        val round = (along.last - along.first) * 15 / 100
        val near = (along.last - along.first) / 32 + 1
        val last = along.last - round - near
        fun same(i: Int) = apart(pixels[at(i)], pixels[at(i + near)]) <= SAME
        var i = along.first + round
        var steps = 0
        var before = 0
        var after = 0
        while (i <= last) {
            if (same(i)) {
                i++
                continue
            }
            // Where one colour ends and another begins. What takes longer for that is something soft, and no band.
            val step = i
            while (i <= last && !same(i)) i++
            if (i - step > 2 * near + 2) return false
            if (steps++ == 0) before = pixels[at(step)]
            after = pixels[at(i - 1 + near)]
        }
        return steps < 2 || steps == 2 && apart(before, after) > 2 * SAME
    }
    return booleanArrayOf(
        even(high) { it * side + wide.first },
        even(wide) { high.first * side + it },
        even(high) { it * side + wide.last },
        even(wide) { high.last * side + it },
    )
}

/**
 * The [pixels] of a tile, in a square of [side] by [side], without the small holes that it can have, as the notch of a ticket: what is
 * over each goes on into it, and what is under it, from past the line that can be around it. Filled with what there is most of along
 * the edge of the tile it could be a spot of another part of it.
 */
internal fun closed(pixels: IntArray, side: Int): IntArray {
    val out = pixels.copyOf()
    val line = side / 80
    for (x in 0 until side) {
        var over = side
        var hole = false
        for (y in 0 until side) {
            val there = pixels[y * side + x] ushr 24
            // Where two parts of a drawing meet it can be a little thin, and that is no hole.
            if (there < 0xC0) hole = true
            if (there < WHOLE) continue
            if (hole && y - over in 1..side / 6) for (at in over + 1 - line until y + line) {
                val from = if (at - over < y - at) over - line else y + line
                if (from in 0 until side) out[at * side + x] = pixels[from * side + x]
            }
            over = y
            hole = false
        }
    }
    return out
}

/**
 * The [pixels] of a square of [side] by [side] with a tile in the middle of it, from [left] and [top] to [right] and [bottom], and the
 * tile gone on to the edges of the square. Past each side of it, and past the line and the shadow that it has there, every point is
 * as the nearest one in it: one that shades goes on shading, and a round corner goes on from its curve. Where a drawing comes to
 * that side it would be drawn out in stripes: there what is past it stays as it was. Of a tile that is known to be [even] all goes on.
 */
internal fun goneOn(pixels: IntArray, side: Int, left: Int, top: Int, right: Int, bottom: Int, even: Boolean = false): IntArray {
    val thin = lineOf(left, right)
    // Of a point or two there is nothing past the line that it has: in a window with hardly any room an icon is as small as that.
    if (minOf(right - left, bottom - top) <= 2 * thin) return pixels
    val (atLeft, atTop, atRight, atBottom) = if (even) BooleanArray(4) { true } else evenSides(pixels, side, left, top, right, bottom)
    val across = (if (atLeft) left + thin else 0)..(if (atRight) right - thin - 1 else side - 1)
    val down = (if (atTop) top + thin else 0)..(if (atBottom) bottom - thin - 1 else side - 1)
    /** How round is a corner between two sides that go on: that says its first point that is all there, on the way from it to the middle. */
    fun round(on: Boolean, x: Int, y: Int, right: Int, down: Int): Float {
        val free = if (on) (0..across.count() / 8).firstOrNull { pixels[(y + it * down) * side + x + it * right] ushr 24 >= WHOLE } ?: 0 else 0
        // From the corner of a square to the circle in it. One that is hardly round has nothing past the line.
        return (free * 3.414f).takeIf { it > 2 * thin } ?: 0f
    }
    val rounds = floatArrayOf(
        round(atLeft && atTop, left, top, 1, 1),
        round(atRight && atTop, right - 1, top, -1, 1),
        round(atLeft && atBottom, left, bottom - 1, 1, -1),
        round(atRight && atBottom, right - 1, bottom - 1, -1, -1),
    )
    return IntArray(pixels.size) {
        val x = (it % side).coerceIn(across)
        val y = (it / side).coerceIn(down)
        val round = rounds[(if (2 * x > left + right) 1 else 0) + if (2 * y > top + bottom) 2 else 0]
        // From the middle of its circle, where it has one.
        val dx = x - x.toFloat().coerceIn(left + round, right - 1 - round)
        val dy = y - y.toFloat().coerceIn(top + round, bottom - 1 - round)
        val past = if (round == 0f || dx == 0f || dy == 0f) 0f else 1f - (round - thin) / hypot(dx, dy)
        if (past <= 0f) pixels[y * side + x] else pixels[(y - dy * past).roundToInt() * side + (x - dx * past).roundToInt()]
    }
}

/**
 * An old icon that is a disc: on a plate it would be a disc on a tile. Its middle is at [x] and [y] and it is [wide], in parts of the
 * side of the icon and without its shadow. [colour] is what there is most of along its rim, and it is [even] when hardly anything
 * else is there: then that can go on past it. What is beside the disc, as a small robot, goes [past] it. It is [ringed] when that
 * is a thin white ring around a disc of another colour, as the dial of a clock: gone on past it, the ring would be a white tile.
 */
internal class Disc(val x: Float, val y: Float, val wide: Float, val colour: Int, val even: Boolean, val past: Boolean, val ringed: Boolean = false)

/**
 * The icon of [side] by [side] ARGB [pixels] as a [Disc]; null for one that isn't. A disc is as wide as high, all there, and there is
 * next to nothing around it.
 */
internal fun discOf(pixels: IntArray, side: Int): Disc? {
    fun whole(at: Int) = pixels[at] ushr 24 >= WHOLE
    var left = side
    var top = side
    var right = -1
    var bottom = -1
    for (at in pixels.indices) if (whole(at)) {
        left = minOf(left, at % side)
        right = maxOf(right, at % side)
        top = minOf(top, at / side)
        bottom = at / side
    }
    val wide = right - left + 1
    val high = bottom - top + 1
    if (minOf(wide, high) < side * 0.6f || abs(wide - high) > side * 0.06f) return null
    val x = (left + right) / 2f
    val y = (top + bottom) / 2f
    val radius = (wide + high) / 4f
    var inside = 0
    var missing = 0
    var outside = 0
    var past = 0
    val rim = ArrayList<Int>()
    val within = ArrayList<Int>()
    for (at in pixels.indices) {
        val dx = at % side - x
        val dy = at / side - y
        val far = sqrt(dx * dx + dy * dy) / radius
        if (far < 0.95f) {
            inside++
            if (!whole(at)) missing++
        } else if (far > 1.06f) {
            outside++
            if (whole(at)) past++
        }
        // A little in from its edge, that can have a line along it.
        if (far > 0.90f && far < 0.955f) rim += pixels[at]
        // And past a ring that is thin, an eighth of the radius at the most.
        if (far > 0.83f && far < 0.87f) within += pixels[at]
    }
    if (missing > inside * 0.015f || past > outside * 0.04f) return null
    val colour = commonest(rim)
    val even = rim.count { apart(it, colour) <= SAME } >= rim.size * 0.64f
    val ringed = isWhite(colour) && within.count { apart(it, colour) > RINGED } >= within.size * 0.75f
    return Disc((x + 0.5f) / side, (y + 0.5f) / side, 2 * radius / side, colour, even, past > outside * 0.02f, ringed)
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

/**
 * Which points of an icon of [side] by [side] ARGB [pixels] are there and so far, [by], in from where it ends, along their row and along
 * their column: past the line that a tile has along its edge, and past its shadow. Next to a small hole in it they are too.
 */
internal fun inside(pixels: IntArray, side: Int, by: Int): BooleanArray {
    /** From where to where a row or a column of it goes. */
    fun ends(at: (Int) -> Int): IntRange {
        val first = (0 until side).firstOrNull { pixels[at(it)] ushr 24 >= WHOLE } ?: return IntRange.EMPTY
        val last = (side - 1 downTo first).first { pixels[at(it)] ushr 24 >= WHOLE }
        return first + by..last - by
    }
    val rows = List(side) { y -> ends { y * side + it } }
    val columns = List(side) { x -> ends { it * side + x } }
    return BooleanArray(pixels.size) { pixels[it] ushr 24 >= SEEN && it % side in rows[it / side] && it / side in columns[it % side] }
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

/** From this opacity on it is all there, and no shadow. */
private const val WHOLE = 230

/** So near, two colours are the same one. */
internal const val SAME = 24

/** So far from its ring, of 255, is the disc that a thin ring is around. */
private const val RINGED = 60

private const val ALIKE = 0xFFF0F0F0.toInt()
