package io.github.sirionero.myglass.home

import io.github.sirionero.myglass.guest.CellGrid
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** How large the icons can be made: so much of what myGlass would choose for them. */
val ICON_SIZES = 0.7f..1.3f

/** Nearer than this to what myGlass would choose, a finger that chooses the size has that: it stops there by itself. */
const val NEARLY = 0.015f

/** The names under the icons, in the three sizes they can have: so many times the usual one. */
@Serializable
enum class Lettering(val times: Float) {
    @SerialName("small") Small(0.86f),
    @SerialName("usual") Usual(1f),
    @SerialName("large") Large(1.16f),
}

/** How far the names under the icons follow the letters of the phone, which all the rest follows to the end: larger, four or five letters fill a cell, and nearly every name is cut. */
const val NAMES_GROW = 1.3f

/** How large the names under the icons are, of the usual ones: as large as the [phone] has its letters, up to [NAMES_GROW], times what is [chosen] for them. */
fun nameScale(phone: Float, chosen: Float = 1f): Float = minOf(phone, NAMES_GROW) * chosen

/** The room at the sides of the pages, the dock as high as it always was, and the largest icon myGlass chooses: in dp, as all here. */
const val PAGE_SIDE = 18f
private const val DOCK_HIGH = 92f
private const val LARGEST = 66f

/**
 * The largest icon that a Home ever has, whatever its measure, its screen and the size chosen for them: who keeps a
 * picture to draw icons from keeps it as large.
 */
val LARGEST_ICON = LARGEST * ICON_SIZES.endInclusive

/** What a cell leaves around what is drawn in it, what there is between an icon and its name, and the least between two icons. */
const val CELL_ROOM = 7f
const val NAME_GAP = 6f
private const val BETWEEN = 8f

/** How high a name is, of the size of its letters: one line of them. */
const val NAME_HIGH = 1.25f

/** How far down in that its letters stand: under them there are only the tails of a few, and to the eye the name ends there. */
const val NAME_STANDS = 0.775f

/** An icon is not made smaller than this for its name: on a screen so low it is the name that has less room, as it always had. */
private const val SMALLEST = 28f

/**
 * Where everything on the Home lies for a measure of it, on a screen: all in dp.
 *
 * @param icon the side of an icon, on the pages and in the dock
 * @param dockW how wide a place of the dock is: as wide as a cell, or less where the places are more than the columns
 */
data class Fit(val top: Float, val cellW: Float, val cellH: Float, val icon: Float, val searchTop: Float, val dockTop: Float, val dockH: Float, val dockW: Float) {
    /**
     * Where the bar of a Home that is being changed begins, which is there in place of the pill, and is higher than that: the lowest
     * dot of a frame ends just over it, and it ends 8 before the dock.
     */
    val barTop: Float get() = searchTop - 2f
}

/**
 * The Home of this [shape] on a screen so wide and so high, between the bars of Android.
 *
 * An icon is as large as myGlass would choose, which is what it always was, times [size]; but never so large that two
 * of them touch, on a page or in the dock, nor that the [name] under it has no room left. Who draws a Home asks for no
 * more than the [largest] size it can have: for a larger one the dock is higher all the same, and the pages have less room.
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

/** The bars of Android, as high as they usually are: for a Home that is measured before it is seen. */
private const val USUAL_STATUS = 28f
private const val USUAL_NAVIGATION = 24f

/**
 * The cells of a Home of this measure that has not been on this screen yet, [width] by [height] dp: what [fit] gives
 * between the bars of Android as high as they usually are. They say how many cells something takes there, as what an
 * app asks to have on a Home that Android started only to ask; where it is, and how large, the Home says when it is seen.
 */
fun Shape.roughly(width: Float, height: Float): CellGrid =
    fit(width, height, USUAL_STATUS, USUAL_NAVIGATION, this).let { CellGrid(it.cellW, it.cellH, CELL_ROOM, cols, rows) }

/** Up to where the size of the icons can be chosen for a Home, and whether it is the [dock] that ends it there: see [largest]. */
data class Largest(val size: Float, val dock: Boolean)

/**
 * The size at which the icons of this Home are the largest they can be, in hundredths as it is chosen. It is
 * [ICON_SIZES]'s end where nothing is in the way. Where something is, two of them would touch on a page, or one would have
 * no room left over its name; or the dock has more places than a page has columns, and they are narrower than the icons
 * could be on the pages.
 *
 * Beyond it they don't grow, and where the rows are what is in the way they are smaller again: the dock goes on growing,
 * and takes that from the pages. So who chooses has nothing to choose beyond it; and a larger size that was chosen
 * before, in a Home with room for it, stays saved, and is drawn here as this one.
 */
fun largest(width: Float, height: Float, statusBar: Float, navigation: Float, shape: Shape, name: Float = 0f, dockNames: Boolean = false): Largest {
    val sizes = ((ICON_SIZES.start * 100).roundToInt()..(ICON_SIZES.endInclusive * 100).roundToInt()).map { it / 100f }
    val fits = sizes.map { fit(width, height, statusBar, navigation, shape, it, name, dockNames) }
    val most = fits.maxOf { it.icon }
    val first = fits.indexOfFirst { it.icon >= most - 0.01f }
    // One hundredth over what myGlass would choose a finger can't be: there the choice ends with that.
    val size = sizes[first].let { if (it > 1f && it - 1f < NEARLY) 1f else it }
    return Largest(size, fits[first].dockW < fits[first].cellW && fits[first].icon > fits[first].dockW - BETWEEN - 0.02f)
}
