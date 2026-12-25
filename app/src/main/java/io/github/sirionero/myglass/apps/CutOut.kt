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
    fun stands(at: Int) = apart(pixels[at], if (behind != null) behind[at] else from)
    val farthest = pixels.indices.maxOf { if (pixels[it] ushr 24 >= 0x80) stands(it) else 0 }.coerceAtLeast(96)

    if (!filled) {
        val seen = pixels.count { it ushr 24 >= 0x80 }.coerceAtLeast(1)
        val details = pixels.indices.count { pixels[it] ushr 24 >= 0x80 && stands(it) > farthest * 0.45f }
        val hasDetails = details in seen * 5 / 100..seen * 70 / 100
        for (i in pixels.indices) {
            val opacity = pixels[i] ushr 24
            val bright = if (hasDetails) FAINT + (1f - FAINT) * rise(stands(i) / farthest.toFloat()) else 1f
            pixels[i] = ((opacity * bright).toInt().coerceIn(0, 255) shl 24) or 0xFFFFFF
        }
        return
    }
    for (i in pixels.indices) {
        val opacity = pixels[i] ushr 24
        pixels[i] = ((opacity * rise(stands(i) / farthest.toFloat())).toInt().coerceIn(0, 255) shl 24) or 0xFFFFFF
    }
}

/**
 * What is behind each point of the drawing of an icon in two layers, for [cutOut]: the layer at the [back]. Null when it can't
 * be told from that: the one in [front] covers nearly all of it, as a picture with a ground of its own does, or there are
 * holes in it. Both are ARGB pixels.
 */
internal fun groundBehind(back: IntArray, front: IntArray): IntArray? =
    back.takeIf { front.count { it ushr 24 >= SEEN } <= front.size * 0.85f && back.all { it ushr 24 == 0xFF } }

/** How opaque an outline is under its details. Fainter, a drawing with a few of them would be lost on a light glass. */
private const val FAINT = 0.30f

/** Drops faint shadows and fills in what is clearly there. */
private fun rise(part: Float): Float = ((part - 0.30f) / 0.20f).coerceIn(0f, 1f)
