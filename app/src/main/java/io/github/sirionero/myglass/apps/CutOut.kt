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
    fun farthest(values: IntArray) = values.indices.maxOf { if (there(it)) values[it] else 0 }.coerceAtLeast(96)
    fun details(values: IntArray): Int {
        val least = farthest(values) * 0.45f
        return values.indices.count { there(it) && values[it] > least }
    }
    val apart = IntArray(pixels.size) { apart(pixels[it], if (behind != null) behind[it] else from) }
    val details = details(apart)
    // Where more than an eighth of the details would go with the crumbs, the drawing is of lines that thin: words on a sheet, a web.
    val stands = settled(apart, side) { there(it) }.takeIf { details(it) >= details * 0.875f } ?: apart
    val farthest = farthest(stands)

    if (!filled) {
        val seen = pixels.count { it ushr 24 >= 0x80 }.coerceAtLeast(1)
        val hasDetails = details >= seen * 5 / 100
        // Where nearly all of it stands out, the colour it has most of is that of the drawing, on a ground of many: the drawing
        // is the other part, or the whole tile would be bright, with nothing in it.
        val drawing = details > seen * 70 / 100
        for (i in pixels.indices) {
            val opacity = pixels[i] ushr 24
            val up = rise(stands[i] / farthest.toFloat())
            val bright = if (hasDetails) FAINT + (1f - FAINT) * (if (drawing) 1f - up else up) else 1f
            pixels[i] = ((opacity * bright).toInt().coerceIn(0, 255) shl 24) or 0xFFFFFF
        }
        return
    }
    for (i in pixels.indices) {
        val opacity = pixels[i] ushr 24
        pixels[i] = ((opacity * rise(stands[i] / farthest.toFloat())).toInt().coerceIn(0, 255) shl 24) or 0xFFFFFF
    }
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
