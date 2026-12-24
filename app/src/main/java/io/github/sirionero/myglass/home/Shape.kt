package io.github.sirionero.myglass.home

import kotlinx.serialization.Serializable

/**
 * The measure of the Home: the columns and the rows of a page, and the places of the dock. Without a choice it is the one
 * the Home always had, and a file that says nothing of it, as those of the versions before the choice, is read as that.
 */
@Serializable
data class Shape(val cols: Int = 4, val rows: Int = 6, val dock: Int = 4) {
    /** The nearest measure that there is, whatever a file says. */
    fun sound(): Shape = Shape(cols.coerceIn(COLS), rows.coerceIn(ROWS), dock.coerceIn(DOCK))

    companion object {
        /** What can be chosen. */
        val COLS = 3..6
        val ROWS = 4..8
        val DOCK = 3..6
    }
}

/** The page that a [Place] in the dock has: there its column is its turn among the others. */
const val DOCKED = -1

/** Where a tile is, and over how many cells. */
@Serializable
data class Place(val page: Int, val col: Int, val row: Int = 0, val w: Int = 1, val h: Int = 1) {
    fun fits(shape: Shape): Boolean = page >= 0 && col >= 0 && row >= 0 && w >= 1 && h >= 1 && col + w <= shape.cols && row + h <= shape.rows
}

val Tile.place: Place get() = Place(page, col, row, w, h)

fun Tile.at(place: Place): Tile = copy(page = place.page, col = place.col, row = place.row, w = place.w, h = place.h)

/**
 * What another measure of the Home did to a tile that had no room where it was: it took it [from] there [to] here. While
 * it still is here, it goes back there as soon as a measure lets it: see [HomeLayout.reshaped].
 */
@Serializable
data class Moved(val from: Place, val to: Place)
