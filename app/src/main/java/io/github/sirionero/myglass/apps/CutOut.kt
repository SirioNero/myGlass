package io.github.sirionero.myglass.apps

import kotlin.math.abs

/**
 * How the drawing of an icon is told from the rest of it, see [cutOut]: by its [colour], that of its ground where it is [filled], or what it
 * has most of where it lies on nothing; and what there is [on] that outline, or on the one full block that a drawing can be, if anything.
 */
internal class Found(val filled: Boolean, val colour: Int, val on: On?)

/**
 * What is drawn on something: what stands out from its [colour] or, where nearly all of it does, the other part of it: that is [turned].
 * Where that is little, [few] points as the eyes of a robot are, the drawing is what they are on, and they are holes in it.
 */
internal class On(val colour: Int, val turned: Boolean, val few: Boolean = false)

/** How the drawing of an icon is told from the rest of it. What each number is, [cutOut] says. */
internal fun find(pixels: IntArray, side: Int, behind: IntArray? = null): Found {
    // The background is what the icon has most of along a frame a little inside its edge.
    val ground = most(frameOf(pixels, side))
    val filled = behind != null || ground ushr 24 >= 0x80
    val colour = if (filled) ground else most(pixels.filter { it ushr 24 >= 0x80 })
    fun there(at: Int) = pixels[at] ushr 24 >= 0x80
    val apart = IntArray(pixels.size) { apart(pixels[it], if (behind != null) behind[it] else colour) }
    if (!filled) return Found(false, colour, whatIsOn(colour, apart, side, 96, ::there))
    val up = standingOut(apart, side, 96, ::there)
    return Found(true, colour, findOnBlock(pixels, side) { there(it) && up[it] > 0.5f })
}

/**
 * Turns an icon that has no drawing of its own into one: white pixels, as opaque as they stand out.
 *
 * On a filled background what stands out is what differs from it. On nothing, it is the icon's outline: if
 * there are details inside, the outline goes faint and the details stay bright, or they are holes in it if they are
 * few. Those are two levels, with little between them: in one colour on glass a drawing of many greys is a smear.
 * [pixels] is a square of [side] by [side] ARGB pixels, changed in place. Where what is [behind] the drawing is
 * known, each point is compared with that: a background can go from one colour to another, and a corner of it is no
 * part of the drawing. What was [found] in another size counts here too, or an icon would be a drawing on the Home
 * and a blot in a folder.
 */
internal fun cutOut(pixels: IntArray, side: Int, behind: IntArray? = null, found: Found = find(pixels, side, behind)) {
    fun there(at: Int) = pixels[at] ushr 24 >= 0x80
    val apart = IntArray(pixels.size) { apart(pixels[it], if (behind != null) behind[it] else found.colour) }
    // On nothing all of it is there, and there can be something on it. On a background what stands out is the drawing.
    val bright = if (!found.filled) found.on?.let { details(apart, side, 96, it, ::there) } else {
        val up = standingOut(apart, side, 96, ::there)
        found.on?.let { onBlock(pixels, side, it) { at -> there(at) && up[at] > 0.5f } }?.let { on -> FloatArray(up.size) { up[it] * on[it] } } ?: up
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
internal fun OwnTile.cutOut(side: Int, found: Found = find(side)) = cutOut(pixels, side, IntArray(pixels.size) { colour }, found)

/** How that drawing is told from the tile, see [Found]. */
internal fun OwnTile.find(side: Int) = find(pixels, side, IntArray(pixels.size) { colour })

/**
 * What is on the ground of an old icon that is a tile of more than one colour, or a disc: with that ground it would be a tile on the glass
 * of another. Null where the ground is not along most of its edge, as in a picture that is half of one colour and half of another, and
 * where so little is on it, a line or two pins on a map, that alone it would say nothing.
 */
internal fun onGround(pixels: IntArray, side: Int): On? {
    val inside = offEdge(pixels, side)
    val all = pixels.indices.filter { inside[it] }
    if (all.isEmpty()) return null
    val colour = commonest(all.map { pixels[it] })
    val on = whatIsOn(colour, IntArray(pixels.size) { apart(pixels[it], colour) }, side, 96) { inside[it] } ?: return null
    val drawn = standing(pixels, side, on, inside)
    val edge = all.filter { !inside[it - 1] || !inside[it + 1] || !inside[it - side] || !inside[it + side] }
    // What it has most of is its drawing, on a ground that shades, only if it stays away from the edge: of a picture it is any part.
    val free = if (on.turned) 0.97f else 0.65f
    return on.takeIf { edge.count { drawn[it] < 0.5f } >= edge.size * free && all.count { drawn[it] >= 0.5f } >= all.size * 0.095f }
}

/** Makes of an old icon that is one of those the drawing that was found [on] its ground, alone. */
internal fun offGround(pixels: IntArray, side: Int, on: On) {
    val drawn = standing(pixels, side, on, offEdge(pixels, side))
    for (i in pixels.indices) pixels[i] = (((pixels[i] ushr 24) * drawn[i]).toInt() shl 24) or 0xFFFFFF
}

/** The points of it without the line that it has along its edge, and its shadow. */
private fun offEdge(pixels: IntArray, side: Int) = inside(pixels, side, side * 3 / 100 + 1)

/** How much each of the points [inside] it is of what is [on] its ground: nearly all of it, or nothing. */
private fun standing(pixels: IntArray, side: Int, on: On, inside: BooleanArray): FloatArray {
    val out = standingOut(IntArray(pixels.size) { apart(pixels[it], on.colour) }, side, 96) { inside[it] }
    return FloatArray(pixels.size) { if (!inside[it]) 0f else if (on.turned) 1f - out[it] else out[it] }
}

/** How much each point stands out that is so far [apart] from what it is on: nearly all of it, or nothing. The farthest counts as at [least] so much. */
private fun standingOut(apart: IntArray, side: Int, least: Int, there: (Int) -> Boolean): FloatArray {
    val stands = cleared(apart, side, least, there)
    val farthest = farthest(stands, least, there)
    return FloatArray(stands.size) { rise(stands[it] / farthest.toFloat()) }
}

/**
 * What is drawn on what is [there]; null for nothing. Each point is so far [apart] from the [colour] that there is most of, and the
 * farthest counts as at [least] so much.
 */
private fun whatIsOn(colour: Int, apart: IntArray, side: Int, least: Int, there: (Int) -> Boolean): On? {
    val seen = apart.indices.count(there)
    val out = standOut(apart, least, there).count { it }
    // Where nearly all of it stands out, the colour it has most of is that of the drawing, on a ground of many: the drawing is the
    // other part, or the whole tile would be bright, with nothing in it.
    val nearlyAll = out > seen * 70 / 100
    val drawn = if (nearlyAll) seen - out else out
    if (drawn < seen * 5 / 100) {
        val left = standOut(cleared(apart, side, least, there), least, there)
        if (!isDrawing(BooleanArray(left.size) { there(it) && left[it] != nearlyAll }, side, there)) return null
    }
    // On a tile they are its drawing, however few: a full one would be a white square on the glass.
    return On(colour, nearlyAll, drawn < seen * 0.235f && !isTile(side, there))
}

/**
 * How bright each point is of an outline with something [on] it: the outline faint and the details bright, or the outline full, and holes
 * in it where they are.
 */
private fun details(apart: IntArray, side: Int, least: Int, on: On, there: (Int) -> Boolean): FloatArray {
    val out = standingOut(apart, side, least, there)
    return FloatArray(out.size) {
        val drawn = if (on.turned) 1f - out[it] else out[it]
        if (on.few) 1f - drawn else FAINT + (1f - FAINT) * drawn
    }
}

/** Whether what is [there] is a tile: as high as it is wide, and full but for its corners. */
private fun isTile(side: Int, there: (Int) -> Boolean): Boolean {
    val all = (0 until side * side).filter(there)
    if (all.isEmpty()) return false
    val wide = all.maxOf { it % side } - all.minOf { it % side } + 1
    val high = all.last() / side - all.first() / side + 1
    return abs(wide - high) <= maxOf(wide, high) * 0.08f && all.size >= wide * high * 0.90f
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
 * What is on a drawing that is one full [block] of a colour on its background, as a sheet with lines on it or a camera is: all white it
 * would have nothing in it. It is looked for as on an icon that lies on nothing, see [whatIsOn]. Null for a drawing with an outline that says
 * what it is, for a block that shades and for one with nothing on it.
 */
private fun findOnBlock(pixels: IntArray, side: Int, block: (Int) -> Boolean): On? {
    if (!isFull(side, block)) return null
    val inside = within(side, block)
    val all = pixels.indices.filter { inside[it] }
    if (all.isEmpty()) return null
    val colour = commonest(all.map { pixels[it] })
    if (all.count { apart(pixels[it], colour) <= 8 } < all.size * 0.55f) return null
    // On one colour a grey that is near to it is a line too, as on a white sheet.
    return whatIsOn(colour, IntArray(pixels.size) { apart(pixels[it], colour) }, side, 48) { inside[it] }
}

/** How bright each point is of a [block] with what was found [on] it, see [findOnBlock]. */
private fun onBlock(pixels: IntArray, side: Int, on: On, block: (Int) -> Boolean): FloatArray {
    val inside = within(side, block)
    val bright = details(IntArray(pixels.size) { apart(pixels[it], on.colour) }, side, 48, on) { inside[it] }
    return FloatArray(pixels.size) { if (inside[it]) bright[it] else if (on.few) 1f else FAINT }
}

/** The points of a [block] that are a little in from where it ends: there its colour is half that of the background. */
private fun within(side: Int, block: (Int) -> Boolean): BooleanArray {
    val edge = (side * 2 + 167) / 168
    return BooleanArray(side * side) {
        val x = it % side
        val y = it / side
        block(it) && x >= edge && x < side - edge && y >= edge && y < side - edge &&
            block(it - edge) && block(it + edge) && block(it - edge * side) && block(it + edge * side)
    }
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
