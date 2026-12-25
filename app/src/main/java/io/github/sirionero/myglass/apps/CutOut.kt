package io.github.sirionero.myglass.apps

/**
 * Turns an icon that has no drawing of its own into one: white pixels, as opaque as they stand out.
 *
 * On a filled background what stands out is what differs from it. On nothing, it is the icon's outline: if
 * there are details inside, the outline goes faint and the details stay bright. Those are two levels, with little
 * between them: in one colour on glass a drawing of many greys is a smear. [pixels] is a square of [side] by [side]
 * ARGB pixels, changed in place.
 */
fun cutOut(pixels: IntArray, side: Int) {
    // The background is what the icon has most of along a frame a little inside its edge.
    val ground = most(frameOf(pixels, side))
    val filled = ground ushr 24 >= 0x80
    val from = if (filled) ground else most(pixels.filter { it ushr 24 >= 0x80 })
    val farthest = pixels.maxOf { if (it ushr 24 >= 0x80) apart(it, from) else 0 }.coerceAtLeast(96)

    if (!filled) {
        val seen = pixels.count { it ushr 24 >= 0x80 }.coerceAtLeast(1)
        val details = pixels.count { it ushr 24 >= 0x80 && apart(it, from) > farthest * 0.45f }
        val hasDetails = details in seen * 5 / 100..seen * 70 / 100
        for (i in pixels.indices) {
            val opacity = pixels[i] ushr 24
            val bright = if (hasDetails) FAINT + (1f - FAINT) * rise(apart(pixels[i], from) / farthest.toFloat()) else 1f
            pixels[i] = ((opacity * bright).toInt().coerceIn(0, 255) shl 24) or 0xFFFFFF
        }
        return
    }
    for (i in pixels.indices) {
        val opacity = pixels[i] ushr 24
        pixels[i] = ((opacity * rise(apart(pixels[i], from) / farthest.toFloat())).toInt().coerceIn(0, 255) shl 24) or 0xFFFFFF
    }
}

/** How opaque an outline is under its details. Fainter, a drawing with a few of them would be lost on a light glass. */
private const val FAINT = 0.30f

/** Drops faint shadows and fills in what is clearly there. */
private fun rise(part: Float): Float = ((part - 0.30f) / 0.20f).coerceIn(0f, 1f)
