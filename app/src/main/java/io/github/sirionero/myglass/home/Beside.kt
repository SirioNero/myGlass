package io.github.sirionero.myglass.home

import androidx.compose.ui.geometry.Rect

/**
 * What is seen of a [tile] in its [cells]: an icon or a folder, down to the end of its name if it is [named], or the pane of a
 * widget. The cells go on farther, under a name most of all: what comes out beside a tile is beside this, or it would begin
 * among the icons of the next row.
 */
fun Grid.seen(tile: Tile, cells: Rect, named: Boolean): Rect {
    if (tile.app == null && tile.folder == null) return cells.deflate(room)
    val picture = picture(tile, cells, named)
    return if (named) picture.copy(bottom = picture.bottom + under) else picture
}

/**
 * How far a menu is from what it is of, in dp: less than the icons of the next row are from the end of a name, however close
 * the rows are. It covers those icons from their top, and doesn't leave a strip of them over it.
 */
const val MENU_APART = 6f

/** Where a menu begins, from the top of the screen, and whether that is [below] what it is of, or above it. */
data class Beside(val top: Float, val below: Boolean)

/**
 * Where a menu so [high] lies, [apart] from what it is of, which is seen [there]: under that, if it ends as far over the
 * [floor], and if not above it. The floor is what no menu lies across: the dock, for what is on a page.
 *
 * One that is too long for both sides goes on under what it is of as far as there is screen, down to the [bottom]: rather
 * over the dock than over that. Only the longest are over that too, from the [top] on.
 */
fun beside(there: Rect, high: Float, apart: Float, top: Float, bottom: Float, floor: Float?): Beside {
    val under = there.bottom + apart
    val over = there.top - apart - high
    return when {
        under + high <= if (floor == null) bottom else minOf(floor - apart, bottom) -> Beside(under, below = true)
        over >= top -> Beside(over, below = false)
        under + high <= bottom -> Beside(under, below = true)
        else -> Beside(top, below = false)
    }
}
