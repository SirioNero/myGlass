package io.github.sirionero.myglass.glass

import androidx.compose.ui.geometry.Offset

/**
 * Whether a pane whose corners ended up at [a], [b], [c] and [d] shows anywhere in a window of [width] by
 * [height]. The corners are where the screen has them, after all that moves, turns or scales the pane, so what
 * is asked is the upright box around them.
 */
internal fun inSight(a: Offset, b: Offset, c: Offset, d: Offset, width: Float, height: Float): Boolean {
    val left = minOf(minOf(a.x, b.x), minOf(c.x, d.x))
    val right = maxOf(maxOf(a.x, b.x), maxOf(c.x, d.x))
    val top = minOf(minOf(a.y, b.y), minOf(c.y, d.y))
    val bottom = maxOf(maxOf(a.y, b.y), maxOf(c.y, d.y))
    // A corner that is not a number says nothing, and the pane stays in sight: of the two mistakes, the one
    // that doesn't show.
    if ((left + right + top + bottom).isNaN()) return true
    return right > 0f && left < width && bottom > 0f && top < height
}
