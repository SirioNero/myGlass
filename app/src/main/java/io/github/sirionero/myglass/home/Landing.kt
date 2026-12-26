package io.github.sirionero.myglass.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.ui.Motion
import kotlin.math.abs
import kotlin.math.roundToInt

/** Where the tile in the user's fingers was taken from. */
sealed interface Origin {
    data object Page : Origin
    data object Dock : Origin

    /** An app, out of the folder with this id. */
    data class In(val folder: String) : Origin

    /** An action of an app, out of its menu: until it is put down it is nowhere on the Home. */
    data object Menu : Origin
}

/** Where the tile in the user's fingers goes if they let it go. */
sealed interface Landing {
    /** On a page, from this cell on: what is there makes room. */
    data class On(val spot: Spot) : Landing

    /** In the dock, after [at] of the others. */
    data class InDock(val at: Int) : Landing

    /** Into the folder with this id, or with the app that has it: the two of them make one. */
    data class Into(val id: String) : Landing
}

/** What a tile in the user's fingers can be over: the tiles of the [page] in view, among [tiles], and the [dock], with or without names. Only those that are seen. */
class Under(val page: Int, val tiles: List<Tile>, val dock: List<Tile>, val dockNames: Boolean = false)

/** The cells of a [tile], on its page. */
fun Grid.cells(tile: Tile): Rect = Rect(Offset(left + tile.col * cellW, top + tile.row * cellH), size(tile.w, tile.h))

/** The cell of the one at [index] in a dock with [count] in it: they are spread evenly, over the width of a page. */
fun Grid.docked(index: Int, count: Int): Rect {
    val gap = (cols * cellW - count * dockW) / (count + 1)
    return Rect(Offset(left + gap * (index + 1) + dockW * index, dockTop), Size(dockW, dockH))
}

/** Where the picture of an app or of a folder is in its [cells]: over its name, if it is [named]. That of a large folder goes from the top of the icons beside it to the bottom of those of its last row. */
fun Grid.picture(tile: Tile, cells: Rect, named: Boolean): Rect = when {
    !tile.large -> iconBox(cells, icon, room.takeIf { named })
    named -> Rect(cells.left + room, cells.top + room, cells.right - room, cells.bottom - cellH + room + icon)
    else -> cells.deflate(room)
}

/**
 * The cells of what a finger takes out of the dock, from its [place] there: in the fingers it is as large as a cell of a
 * page, which a place of the dock is not, and its picture is where it was. With its name under it that is as far from
 * the top as it was; alone, in the middle of both.
 */
fun Grid.lifted(place: Rect, named: Boolean): Rect {
    val cell = size(1, 1)
    return Rect(Offset(place.center.x - cell.width / 2, if (named) place.top else place.center.y - cell.height / 2), cell)
}

/**
 * Where a [tile] would land if it was let go now, with the corner of its cells [at] this point. This is the one place that
 * says when a folder is made: an app goes into what it is over when the middle of its icon is near that of the other, by
 * less than [Motion.FOLDER_TAKES] of an icon. Farther out it takes that place, and what is there moves away, as it always
 * does for a widget and for a folder. The one that it would go into already, [now], keeps it a little farther: a finger
 * that trembles there doesn't change what will happen.
 *
 * @param size how large it is in the fingers
 * @param names whether the icons on the pages have their names under them; and [named], whether this one has
 */
fun Grid.landing(tile: Tile, at: Offset, size: Size, names: Boolean, named: Boolean, under: Under, now: String? = null): Landing {
    if (tile.app != null) {
        val middle = iconBox(Rect(at, size), icon, room.takeIf { named }).center
        fun far(one: Tile, cells: Rect, named: Boolean): Pair<String, Float>? {
            if (one.id == tile.id || one.folder == null && (one.app == null || one.app == tile.app)) return null
            val far = middle.distanceTo(picture(one, cells, named).deflate(icon / 2)) / icon
            return (one.id to far).takeIf { far < if (one.id == now) Motion.FOLDER_KEEPS else Motion.FOLDER_TAKES }
        }
        val near = under.tiles.filter { it.page == under.page }.mapNotNull { far(it, cells(it), names) } +
            under.dock.mapIndexedNotNull { index, one -> far(one, docked(index, under.dock.size), under.dockNames) }
        near.minByOrNull { it.second }?.let { return Landing.Into(it.first) }
    }
    val centre = Rect(at, size).center
    if ((tile.app != null || tile.folder != null) && centre.y > dockTop) return Landing.InDock(place(centre.x, under.dock.count { it.entry != tile.entry }))
    // From side to side by its middle: one out of a folder can be in cells that are narrower than those of the page.
    return Landing.On(Spot(under.page, ((centre.x - left) / cellW - tile.w / 2f).roundToInt(), ((at.y - top) / cellH).roundToInt()))
}

/**
 * After how many of the [others] in the dock a tile is, let go with its middle at [x]: the nearest of the places that the
 * dock has with one more in it. A dock that isn't full has its icons apart, and not where its places are counted from.
 */
private fun Grid.place(x: Float, others: Int): Int = (0..others).minBy { abs(docked(it, others + 1).center.x - x) }

/** Of an icon the middle alone is left, without half an icon around; of something larger, all that an icon can be in the middle of. */
private fun Offset.distanceTo(rect: Rect): Float =
    (this - Offset(x.coerceIn(rect.left, maxOf(rect.left, rect.right)), y.coerceIn(rect.top, maxOf(rect.top, rect.bottom)))).getDistance()
