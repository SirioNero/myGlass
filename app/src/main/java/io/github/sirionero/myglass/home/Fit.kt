package io.github.sirionero.myglass.home

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How large the icons can be made: so much of what myGlass would choose for them. */
val ICON_SIZES = 0.7f..1.3f

/** The names under the icons, in the three sizes they can have: so many times the usual one. */
@Serializable
enum class Lettering(val times: Float) {
    @SerialName("small") Small(0.86f),
    @SerialName("usual") Usual(1f),
    @SerialName("large") Large(1.16f),
}

/** The room at the sides of the pages, the dock as high as it always was, and the largest icon myGlass chooses: in dp, as all here. */
const val PAGE_SIDE = 18f
private const val DOCK_HIGH = 92f
private const val LARGEST = 66f

/** What a cell leaves around what is drawn in it, what there is between an icon and its name, and the least between two icons. */
const val CELL_ROOM = 7f
const val NAME_GAP = 6f
private const val BETWEEN = 8f

/** How high a name is, of the size of its letters: one line of them. */
const val NAME_HIGH = 1.25f

/** An icon is not made smaller than this for its name: on a screen so low it is the name that has less room, as it always had. */
private const val SMALLEST = 28f

/**
 * Where everything on the Home lies for a measure of it, on a screen: all in dp.
 *
 * @param icon the side of an icon, on the pages and in the dock
 * @param dockW how wide a place of the dock is: as wide as a cell, or less where the places are more than the columns
 */
data class Fit(val top: Float, val cellW: Float, val cellH: Float, val icon: Float, val searchTop: Float, val dockTop: Float, val dockH: Float, val dockW: Float)

/**
 * The Home of this [shape] on a screen so wide and so high, between the bars of Android.
 *
 * An icon is as large as myGlass would choose, which is what it always was, times [size]; but never so large that two
 * of them touch, on a page or in the dock, nor that the [name] under it has no room left: then it is as large as it can be.
 *
 * @param name how high the name under an icon is, or 0 where there are none
 * @param dockNames whether the icons of the dock have theirs: then the dock is higher by as much
 */
fun fit(width: Float, height: Float, statusBar: Float, navigation: Float, shape: Shape, size: Float = 1f, name: Float = 0f, dockNames: Boolean = false): Fit {
    val wide = width - PAGE_SIDE * 2
    val cellW = wide / shape.cols
    val dockW = minOf(cellW, wide / shape.dock)
    val times = size.coerceIn(ICON_SIZES.start, ICON_SIZES.endInclusive)
    val under = if (name > 0f) NAME_GAP + name else 0f
    // As wide as an icon can ever be here: the dock is as high as that one needs.
    val widest = minOf(minOf(cellW * 0.68f, LARGEST) * times, cellW - BETWEEN, dockW - BETWEEN).coerceAtLeast(1f)
    val dockH = maxOf(DOCK_HIGH, widest + if (dockNames && under > 0f) under + CELL_ROOM * 2 else DOCK_HIGH - LARGEST)
    val dockTop = height - maxOf(navigation - 6f, 12f) - dockH
    val searchTop = dockTop - 46f
    val top = statusBar + 10f
    val cellH = (searchTop - 6f - top) / shape.rows
    val chosen = minOf(cellW * 0.68f, cellH * 0.66f, LARGEST)
    // With a name the icon begins a little under the top of its cell; alone it is in the middle of it.
    val high = if (under > 0f) cellH - CELL_ROOM - under else cellH - BETWEEN
    val icon = minOf(chosen * times, widest, high.coerceAtLeast(minOf(chosen * times, SMALLEST)))
    return Fit(top, cellW, cellH, icon.coerceAtLeast(1f), searchTop, dockTop, dockH, dockW)
}
