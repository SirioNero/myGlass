package io.github.sirionero.myglass.home

import androidx.compose.ui.geometry.Rect

/**
 * Where the icon of an app is in its [cell], as AppWithName lays it out: a square of [side] in the middle from side to
 * side, [top] under the top of the cell when its name is under it, or in the middle with null, when it is alone. An
 * app opens from there, and not from the whole cell, which has the name and the room around in it.
 */
fun iconBox(cell: Rect, side: Float, top: Float?): Rect {
    val left = cell.left + (cell.width - side) / 2
    val above = cell.top + (top ?: ((cell.height - side) / 2))
    return Rect(left, above, left + side, above + side)
}
