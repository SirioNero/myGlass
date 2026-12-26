package io.github.sirionero.myglass.apps

/**
 * Whether the colour of a tile, or of the rim of a disc, is white: so light, and so little of a colour, that an old icon on it is a white
 * stamp, on the pale plate of another and on the list of a light theme as on anything else.
 */
internal fun isWhite(colour: Int): Boolean {
    val parts = IntArray(3) { colour shr (16 - 8 * it) and 0xFF }
    return parts.max() + parts.min() >= WHITE_LIGHT * 2 * 255 && parts.max() - parts.min() <= WHITE_STRONG * 255
}

/**
 * The drawing alone of an old icon that is a white tile, as the glass has it ([cutOut]), but in its own colours: what stands out from
 * the white, and nothing of the white. In a square of [side] by [side], as the tile is ([ownTile]). Null where nothing is left of it.
 */
internal fun OwnTile.drawingAlone(side: Int): IntArray? = keptWhere(pixels) { cutOut(it, side, IntArray(it.size) { colour }, Found(true, colour, null)) }

/** The same for a disc, whose ground was found [on] it ([onGround]): the line along its rim, and its shadow, go with the ground. */
internal fun drawingOff(pixels: IntArray, side: Int, on: On): IntArray? = keptWhere(pixels) { offGround(it, side, on) }

/** These [pixels] as opaque as a copy of them is where [what] has left it, in their own colours. */
private fun keptWhere(pixels: IntArray, what: (IntArray) -> Unit): IntArray? {
    val left = pixels.copyOf().also(what)
    if (left.none { it ushr 24 >= 0x80 }) return null
    return IntArray(pixels.size) { (left[it] ushr 24 shl 24) or (pixels[it] and 0xFFFFFF) }
}

/** White is at least so light, from 0 to 1 as HSL counts it, and its strongest part at most so far from its weakest. */
private const val WHITE_LIGHT = 0.94
private const val WHITE_STRONG = 0.06
