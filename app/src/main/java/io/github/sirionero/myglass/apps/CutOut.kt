package io.github.sirionero.myglass.apps

/**
 * Turns an icon that has no drawing of its own into one: white pixels, as opaque as they stand out.
 *
 * On a filled background what stands out is what differs from it. On nothing, it is the icon's outline: if
 * there are details inside, the outline goes faint and the details stay bright. Those are two levels, with little
 * between them: in one colour on glass a drawing of many greys is a smear. [pixels] is a square of [side] by [side]
 * ARGB pixels, changed in place. Where what is [behind] the drawing is known, each point is compared with that: a
 * background can go from one colour to another, and a corner of it is no part of the drawing.
 */
fun cutOut(pixels: IntArray, side: Int, behind: IntArray? = null) {
    // The background is what the icon has most of along a frame a little inside its edge.
    val ground = most(frameOf(pixels, side))
    val filled = behind != null || ground ushr 24 >= 0x80
    val from = if (filled) ground else most(pixels.filter { it ushr 24 >= 0x80 })
    fun there(at: Int) = pixels[at] ushr 24 >= 0x80
    val apart = IntArray(pixels.size) { apart(pixels[it], if (behind != null) behind[it] else from) }
    // On nothing all of it is there, and there can be something on it. On a background what stands out is the drawing.
    val bright = if (!filled) details(apart, side, 96, ::there) else {
        val stands = cleared(apart, side, 96, ::there)
        val farthest = farthest(stands, 96, ::there)
        val up = FloatArray(pixels.size) { rise(stands[it] / farthest.toFloat()) }
        onBlock(pixels, side) { there(it) && up[it] > 0.5f }?.let { on -> FloatArray(up.size) { up[it] * on[it] } } ?: up
    }
    for (i in pixels.indices) {
        val opacity = pixels[i] ushr 24
        pixels[i] = ((opacity * (bright?.get(i) ?: 1f)).toInt().coerceIn(0, 255) shl 24) or 0xFFFFFF
    }
}

/**
 * Makes of a tile the drawing that is on it, alone, as [cutOut] does of an icon. Its colour is known. Looked for along the frame it
 * is not always there: what the tile had along its edge is gone, and in some sizes that is where the frame is.
 */
internal fun OwnTile.cutOut(side: Int) = cutOut(pixels, side, IntArray(pixels.size) { colour })

/**
 * How bright each point is of an outline with something on it: the outline faint, and the details bright. Each of them is so far
 * [apart] from the colour that the outline has most of, and the farthest counts as at [least] so much. Null when there is nothing
 * on what is [there].
 */
private fun details(apart: IntArray, side: Int, least: Int, there: (Int) -> Boolean): FloatArray? {
    val seen = apart.indices.count(there)
    val out = standOut(apart, least, there).count { it }
    // Where nearly all of it stands out, the colour it has most of is that of the drawing, on a ground of many: the drawing is the
    // other part, or the whole tile would be bright, with nothing in it.
    val nearlyAll = out > seen * 70 / 100
    val stands = cleared(apart, side, least, there)
    if ((if (nearlyAll) seen - out else out) < seen * 5 / 100) {
        val left = standOut(stands, least, there)
        if (!isDrawing(BooleanArray(left.size) { there(it) && left[it] != nearlyAll }, side, there)) return null
    }
    val farthest = farthest(stands, least, there)
    return FloatArray(stands.size) {
        val up = rise(stands[it] / farthest.toFloat())
        FAINT + (1f - FAINT) * (if (nearlyAll) 1f - up else up)
    }
}

/**
 * Whether so few [points] are drawn on what is [there], and are not the crumbs of an old icon: the eyes of a robot, or a word on a
 * card, are two in a hundred. Those of a drawing are inside its outline, where crumbs lie along it; and they lie together, one
 * in ten with another on each of its four sides, but for a small icon, where a drawing can have none like that.
 */
private fun isDrawing(points: BooleanArray, side: Int, there: (Int) -> Boolean): Boolean {
    /** How many of the points have one of these on each of their four sides. */
    fun within(these: (Int) -> Boolean) = points.indices.count {
        points[it] && it % side in 1 until side - 1 && it / side in 1 until side - 1 && these(it - 1) && these(it + 1) && these(it - side) && these(it + side)
    }
    val inside = within(there)
    return inside >= points.indices.count(there) * 2 / 100 && (side < 100 || within { points[it] } >= inside * 0.10f)
}

/**
 * How bright each point is of a drawing that is one full [block] of a colour on its background, as a sheet with lines on it or a
 * camera is: all white it would have nothing in it. What is on it is looked for as on an icon that lies on nothing, see [details].
 * Null for a drawing with an outline that says what it is, for a block that shades and for one with nothing on it.
 */
private fun onBlock(pixels: IntArray, side: Int, block: (Int) -> Boolean): FloatArray? {
    if (!isFull(side, block)) return null
    // Where it ends its colour is half that of the background: what is on it is a little farther in.
    val edge = (side * 2 + 167) / 168
    val inside = BooleanArray(pixels.size) {
        val x = it % side
        val y = it / side
        block(it) && x >= edge && x < side - edge && y >= edge && y < side - edge &&
            block(it - edge) && block(it + edge) && block(it - edge * side) && block(it + edge * side)
    }
    val all = pixels.indices.filter { inside[it] }
    if (all.isEmpty()) return null
    val colour = commonest(all.map { pixels[it] })
    if (all.count { apart(pixels[it], colour) <= 8 } < all.size * 0.55f) return null
    // On one colour a grey that is near to it is a line too, as on a white sheet.
    val bright = details(IntArray(pixels.size) { apart(pixels[it], colour) }, side, 48) { inside[it] } ?: return null
    return FloatArray(pixels.size) { if (inside[it]) bright[it] else FAINT }
}

/** Whether a [block] is one, and full: it takes most of the box around it, and hardly a row or a column of it has a gap. */
private fun isFull(side: Int, block: (Int) -> Boolean): Boolean {
    var points = 0
    var gaps = 0
    var rows = 0
    var columns = 0
    for (turned in listOf(false, true)) for (line in 0 until side) {
        var first = -1
        var last = -1
        var here = 0
        for (i in 0 until side) if (block(if (turned) i * side + line else line * side + i)) {
            if (first < 0) first = i
            last = i
            here++
        }
        if (first < 0) continue
        if (turned) columns++ else rows++
        points += here
        gaps += last - first + 1 - here
    }
    // Each point was counted twice, in its row and in its column. The rows and the columns that have some are as many as the box has.
    return points > 0 && gaps <= points * 0.08f && points / 2 >= rows * columns * 0.60f
}

/** The farthest of the points that are [there], from how far each [stands] from the colour that is taken as the ground: at [least] so much. */
private fun farthest(stands: IntArray, least: Int, there: (Int) -> Boolean): Int =
    stands.indices.maxOf { if (there(it)) stands[it] else 0 }.coerceAtLeast(least)

/** Which of the points that are [there] stand out: it takes a good part of the way to the [farthest] of them. */
private fun standOut(stands: IntArray, least: Int, there: (Int) -> Boolean): BooleanArray {
    val from = farthest(stands, least, there) * 0.45f
    return BooleanArray(stands.size) { there(it) && stands[it] > from }
}

/**
 * How far each point [stands], without the crumbs, see [settled]. Where more than an eighth of what stands out would go with them
 * the drawing is of lines that thin, words on a sheet or a web, and all of it stays.
 */
private fun cleared(stands: IntArray, side: Int, least: Int, there: (Int) -> Boolean): IntArray {
    val out = standOut(stands, least, there).count { it }
    return settled(stands, side, there).takeIf { values -> standOut(values, least, there).count { it } >= out * 0.875f } ?: stands
}

/**
 * Each of the [values] of a square made the middle one of those around it, among the points that are [there]: what is one
 * point wide goes, which in an old icon is its grain, or where two colours meet, and on glass would be a crumb. What is wider
 * keeps its edge where it was. In a small icon nothing goes: there the hands of a clock are as thin as that.
 */
private fun settled(values: IntArray, side: Int, there: (Int) -> Boolean): IntArray {
    if (side < 100) return values
    val around = IntArray(9)
    return IntArray(values.size) { at ->
        if (!there(at)) return@IntArray values[at]
        var count = 0
        for (y in maxOf(at / side - 1, 0)..minOf(at / side + 1, side - 1)) for (x in maxOf(at % side - 1, 0)..minOf(at % side + 1, side - 1)) {
            val next = y * side + x
            if (!there(next)) continue
            // In its place among those that came before it: there are nine at the most, and nearly always they are one value.
            var place = count++
            while (place > 0 && around[place - 1] > values[next]) {
                around[place] = around[place - 1]
                place--
            }
            around[place] = values[next]
        }
        around[count / 2]
    }
}

/**
 * What is behind each point of the drawing of an icon in two layers, for [cutOut]: the layer at the [back]. Null when it can't
 * be told from that: the one in [front] covers nearly all of it, as a picture with a ground of its own does, or there are
 * holes in it. Both are ARGB pixels.
 */
internal fun groundBehind(back: IntArray, front: IntArray): IntArray? =
    back.takeIf { front.count { it ushr 24 >= SEEN } <= front.size * 0.85f && back.all { it ushr 24 == 0xFF } }

/**
 * Whether a drawing goes on to the edges of its square of [side] by [side] ARGB [pixels], or nearly: it was made for its ground,
 * as a landscape is, and alone it would be cut in the middle of nothing. Another leaves a good part of it free all around.
 */
internal fun fills(pixels: IntArray, side: Int): Boolean {
    val (left, top, right, bottom) = boxOf(pixels, side) ?: return false
    return maxOf(right - left, bottom - top) > side * 0.80f
}

/**
 * What a drawing in a square of [side] by [side] ARGB [pixels] is scaled by to be no longer than [most] of them either way: 1 if
 * it isn't already.
 */
internal fun within(pixels: IntArray, side: Int, most: Float): Float {
    val (left, top, right, bottom) = boxOf(pixels, side) ?: return 1f
    return minOf(1f, most / maxOf(right - left, bottom - top))
}

/** How opaque an outline is under its details. Fainter, a drawing with a few of them would be lost on a light glass. */
internal const val FAINT = 0.30f

/** Drops faint shadows and fills in what is clearly there. */
private fun rise(part: Float): Float = ((part - 0.30f) / 0.20f).coerceIn(0f, 1f)
