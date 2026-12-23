package io.github.sirionero.myglass.glass

/** Three passes of a box blur, which is close to a Gaussian one. Works on opaque ARGB pixels, in place. */
fun softenPixels(pixels: IntArray, width: Int, height: Int, radius: Int) {
    val other = IntArray(pixels.size)
    repeat(3) {
        // Each call also swaps rows and columns, so two of them blur both ways and turn it back.
        boxAcross(pixels, other, width, height, radius)
        boxAcross(other, pixels, height, width, radius)
    }
}

private fun boxAcross(from: IntArray, to: IntArray, width: Int, height: Int, radius: Int) {
    val span = radius * 2 + 1
    for (y in 0 until height) {
        val start = y * width
        var r = 0
        var g = 0
        var b = 0
        for (i in -radius..radius) {
            val p = from[start + i.coerceIn(0, width - 1)]
            r += p shr 16 and 0xFF
            g += p shr 8 and 0xFF
            b += p and 0xFF
        }
        for (x in 0 until width) {
            to[x * height + y] = (0xFF shl 24) or
                ((r + radius) / span shl 16) or ((g + radius) / span shl 8) or ((b + radius) / span)
            val out = from[start + (x - radius).coerceAtLeast(0)]
            val new = from[start + (x + radius + 1).coerceAtMost(width - 1)]
            r += (new shr 16 and 0xFF) - (out shr 16 and 0xFF)
            g += (new shr 8 and 0xFF) - (out shr 8 and 0xFF)
            b += (new and 0xFF) - (out and 0xFF)
        }
    }
}
