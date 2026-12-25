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
    val stands = settled(IntArray(pixels.size) { apart(pixels[it], if (behind != null) behind[it] else from) }, side) { pixels[it] ushr 24 >= 0x80 }
    val farthest = pixels.indices.maxOf { if (pixels[it] ushr 24 >= 0x80) stands[it] else 0 }.coerceAtLeast(96)

    fun there(at: Int) = pixels[at] ushr 24 >= 0x80
    // On a background what stands out is the drawing. On nothing all of it is, and there can be something on it.
    val up = FloatArray(pixels.size) { if (filled) rise(stands[it] / farthest.toFloat()) else 1f }
    val bright = if (filled) onBlock(pixels, side) { there(it) && up[it] > 0.5f } else details(stands, side, farthest, ::there)
    for (i in pixels.indices) {
        val opacity = pixels[i] ushr 24
        pixels[i] = ((opacity * up[i] * (bright?.get(i) ?: 1f)).toInt().coerceIn(0, 255) shl 24) or 0xFFFFFF
    }
}

/**
 * How bright each point is of an outline with something on it, from how far it [stands] from the colour the outline has most of,
 * and the [farthest] of them: the outline faint, and the details bright. Null when there is nothing on what is [there].
 */
private fun details(stands: IntArray, side: Int, farthest: Int, there: (Int) -> Boolean): FloatArray? {
    val seen = stands.indices.count(there).coerceAtLeast(1)
    // Where nearly all of it stands out, the colour it has most of is that of the drawing, on a ground of many: the drawing
    // is the other part, or the whole tile would be bright, with nothing in it.
    fun out(at: Int) = stands[at] > farthest * 0.45f
    val nearlyAll = stands.indices.count { there(it) && out(it) } > seen * 70 / 100
    val drawing = BooleanArray(stands.size) { there(it) && out(it) != nearlyAll }
    // The eyes of a robot, or a word on a card, are no more than a few points in a hundred. So are the crumbs of an old icon.
    val count = drawing.count { it }
    if (count < seen * 2 / 100 || count < seen * 5 / 100 && !together(drawing, side)) return null
    return FloatArray(stands.size) {
        val up = rise(stands[it] / farthest.toFloat())
        FAINT + (1f - FAINT) * (if (nearlyAll) 1f - up else up)
    }
}

/**
 * Whether [points] of a square lie together, as those of a drawing do: one in ten has another on each of its four sides. In a
 * small icon a drawing has none like that, and what is there is taken as it is.
 */
private fun together(points: BooleanArray, side: Int): Boolean {
    if (side < 100) return true
    var within = 0
    for (y in 1 until side - 1) for (x in 1 until side - 1) {
        val at = y * side + x
        if (points[at] && points[at - 1] && points[at + 1] && points[at - side] && points[at + side]) within++
    }
    return within >= points.count { it } * 0.10f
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
    val stands = settled(IntArray(pixels.size) { apart(pixels[it], colour) }, side) { inside[it] }
    // On one colour a grey that is near to it is a line too, as on a white sheet.
    val bright = details(stands, side, all.maxOf { stands[it] }.coerceAtLeast(48)) { inside[it] } ?: return null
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

/** How opaque an outline is under its details. Fainter, a drawing with a few of them would be lost on a light glass. */
internal const val FAINT = 0.30f

/** Drops faint shadows and fills in what is clearly there. */
private fun rise(part: Float): Float = ((part - 0.30f) / 0.20f).coerceIn(0f, 1f)
