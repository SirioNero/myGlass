package io.github.sirionero.myglass.home

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.glass.panePoints
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * What is seen of a [tile] in its [cells]: an icon or a folder, down to the end of its name if it is [named], or the pane of a
 * widget. The cells go on farther, under a name most of all. Its menu grows from here, and lies beside less: beside what is
 * seen of it over the slab, the copy of an icon without its name, or a widget in its hole, [SEEN_APART] from that.
 */
fun Grid.seen(tile: Tile, cells: Rect, named: Boolean): Rect {
    if (tile.app == null && tile.folder == null) return cells.deflate(room)
    val picture = picture(tile, cells, named)
    return if (named) picture.copy(bottom = picture.bottom + under) else picture
}

/** Where the picture of a [tile] is drawn in its [cells], or the pane of a widget: on whole pixels, as all that is laid out is. */
fun Grid.drawn(tile: Tile, cells: Rect, named: Boolean): Rect {
    fun whole(at: Float) = at.roundToInt().toFloat()
    val grid = copy(icon = whole(icon), room = whole(room))
    val there = if (tile.app == null && tile.folder == null) cells.deflate(grid.room) else grid.picture(tile, cells, named)
    return Rect(Offset(whole(there.left), whole(there.top)), Size(whole(there.width), whole(there.height)))
}

/** What is seen of a picture that has gone up behind something, which ends at this [edge]. */
fun Rect.under(edge: Float): Rect = copy(top = maxOf(top, edge))

/** How much there is to be seen between a menu and what it is of, in dp, over it as under it: as much for an icon as for a widget. */
const val SEEN_APART = 12f

/**
 * How far a menu is from what [beside] is given, in dp, and from the dock that it doesn't lie across. What it is given is what
 * is seen of what the menu is of, with the rest of [SEEN_APART] around it.
 */
const val MENU_APART = 6f

/** And how far from the dock one ends that would touch it, or as good as: over it by a [HAIR] at the most. */
private const val DOCK_APART = 4f
private const val HAIR = 1f

/** Where a menu begins, from the top of the screen, and whether that is [below] what it is of, or above it. */
data class Beside(val top: Float, val below: Boolean)

/**
 * Where a menu so [high] lies, [apart] from [there]: from what is seen of what it is of, with as much around it as makes
 * [SEEN_APART]. Under that, if it ends as far over the [floor], and if not above it. The floor is what no menu lies across:
 * the dock, for what is on a page.
 *
 * One that is too long for both sides goes on under what it is of as far as there is screen, down to the [bottom]: rather
 * over the dock than over that. Only the longest are over that too, from the [top] on. One that would end right at the dock
 * comes up from it a little, nearer to what it is of: two edges that touch look like one that is broken.
 *
 * With its side said already, [below] or not, it stays there also when it is higher than it was: a menu that has been seen on one
 * side doesn't jump to the other for the rows that come to it.
 */
fun beside(there: Rect, high: Float, apart: Float, top: Float, bottom: Float, floor: Float?, below: Boolean? = null): Beside {
    val dp = apart / MENU_APART
    val under = (there.bottom + apart).let { if (floor != null && it + high <= floor + HAIR * dp) minOf(it, floor - DOCK_APART * dp - high) else it }
    val over = there.top - apart - high
    return when {
        below == true -> Beside(under.coerceAtMost(maxOf(bottom - high, top)), below = true)
        below == false -> Beside(maxOf(over, top), below = false)
        under + high <= if (floor == null) bottom else minOf(floor - apart, bottom) -> Beside(under, below = true)
        over >= top -> Beside(over, below = false)
        under + high <= bottom -> Beside(under, below = true)
        else -> Beside(top, below = false)
    }
}

/** Columns side by side: where the first begins, how [wide] each of them is, and how many there are. What lies over them all can be so wide at the [most]. */
data class Columns(val left: Float, val wide: Float, val count: Int, val most: Float = wide * count)

/** How wide a menu is at the least, in dp, with letters of the usual size: its words want as much. */
const val MENU_WIDE = 232f

/**
 * From where to where, from side to side, a menu lies that is of something with its middle [at] this point. Its sides are on
 * the lines between the columns, so that beside it there is no strip of the icons that it covers, nor half a name: it takes as
 * few columns as make it [least] wide, those that have what it is of nearest to their middle. Of two choices as good as each
 * other it is the one on the side from which one reads: the left or, with [rtl], the right.
 *
 * All the columns there are can be less than that, in a folder that is open in a Home with many of them: there the menu goes
 * out as far as it needs, as much on one side as on the other, and covers them all.
 */
fun Columns.span(at: Float, least: Float, rtl: Boolean = false): ClosedFloatingPointRange<Float> {
    val many = ceil(least / wide - 0.001f).toInt().coerceIn(1, count)
    if (many * wide < least) {
        val middle = left + count * wide / 2
        val half = minOf(least, most) / 2
        return middle - half..middle + half
    }
    // Nearer by a hundredth of a column is not nearer.
    fun far(first: Int) = (abs(left + (first + many / 2f) * wide - at) / wide * 100).roundToInt()
    val first = (0..count - many).let { if (rtl) it.reversed() else it }.minBy(::far)
    return left + first * wide..left + (first + many) * wide
}

/**
 * From where to where, from side to side, the menu lies of what is [seen] there, from its left to its right: so that the two are
 * read as one thing, their sides on each other's or the one in the middle of the other, and never a little apart. It is as wide
 * as [span] makes it, and in the [margins] of the screen, or as far out as what it is of. Its sides need not be on the lines
 * between the columns: all that is beside it is under the slab, and no strip of an icon is seen there.
 *
 * Of an icon, or of a small folder, it has that in its middle; where that would take it out of the margins it begins, or ends,
 * where that does, and is as wide as the margin lets it, if that is as wide as its words want ([least]); or else, where there
 * is room for that, it is less wide around the middle of it. Of a [pane], a widget or a large folder, it has the sides of that,
 * if that is as wide as its words want; if not it begins at the side of that nearer to an edge of the screen, or else at the
 * other one, in the same way, or else it is around its middle as an icon. One in the middle of the screen, but for less than
 * half a column, has it in its middle.
 *
 * Where none of that can be, as with letters so large that it is as wide as all the columns, it lies as [span] says. There,
 * and around a pane, a side of it that would be past one of what it is of by [little] or less is on that one: so near, the two
 * would be read as one side that is broken.
 *
 * So does the menu of nothing that is seen, as that of a Home that is locked, held where there is nothing: what it is of is
 * only where the finger was, and has no sides to be on. From there it would begin at the finger, and near an edge of the
 * screen come out of the margin as far as that.
 */
fun Columns.sides(seen: ClosedFloatingPointRange<Float>, least: Float, pane: Boolean, margins: ClosedFloatingPointRange<Float>, little: Float, rtl: Boolean = false): ClosedFloatingPointRange<Float> {
    val middle = (seen.start + seen.endInclusive) / 2
    val columns = span(middle, least, rtl)
    if (seen.endInclusive <= seen.start) return columns
    val menu = columns.endInclusive - columns.start
    // As far out as what it is of, where that is out of the margins.
    val first = minOf(margins.start, seen.start)
    val last = maxOf(margins.endInclusive, seen.endInclusive)
    val centred = middle - menu / 2..middle + menu / 2
    val fits = centred.start >= first - SLACK && centred.endInclusive <= last + SLACK
    fun near(one: Float, other: Float) = abs(one - other) <= little
    // A side of it on one of what it is of, where that is near; of an icon only one, or it would be no wider than that.
    fun ClosedFloatingPointRange<Float>.onto(both: Boolean): ClosedFloatingPointRange<Float> {
        val left = near(start, seen.start)
        val right = near(endInclusive, seen.endInclusive)
        val nearer = abs(start - seen.start) <= abs(endInclusive - seen.endInclusive)
        return (if (left && (both || nearer)) seen.start else start)..(if (right && (both || !nearer)) seen.endInclusive else endInclusive)
    }
    // From a side of what it is of, the other way: as wide as it is, where the margin lets it, and anyway as its words want.
    fun from(left: Boolean): ClosedFloatingPointRange<Float>? {
        val sides = if (left) seen.start..minOf(seen.start + menu, last) else maxOf(seen.endInclusive - menu, first)..seen.endInclusive
        return sides.takeIf { it.endInclusive - it.start >= minOf(least, menu) - SLACK }
    }
    // Less wide around the middle of what it is of, as far as the margins let it, and anyway as its words want.
    val half = minOf(middle - first, last - middle, menu / 2)
    val around = (middle - half..middle + half).takeIf { 2 * half >= minOf(least, menu) - SLACK }
    if (!pane) {
        if (fits) return centred
        return from(left = centred.start < first) ?: around ?: columns.onto(both = false)
    }
    if (seen.endInclusive - seen.start >= least - SLACK) return seen
    val left = seen.start - margins.start
    val right = margins.endInclusive - seen.endInclusive
    if (abs(left - right) < wide / 2 && fits) return centred.onto(both = true)
    return (listOf(true, false).let { if (left < right) it else it.reversed() }.firstNotNullOfOrNull(::from) ?: around ?: columns).onto(both = true)
}

/** What the sums can leave between two sides that are one: half a pixel, or half a dp. */
private const val SLACK = 0.5f

/** Two sides so many dp apart or less, in dp, are read as one that is broken: twice what is seen between a menu and what it is of. */
const val LITTLE = 24f

/**
 * What the slab over the Home covers at the corners of the [hole] that it has for a widget on a pane, which is cut to this
 * [radius] and [corner] as the glass draws it (`panePoints`): in each, the corner of the hole and then the curve of the pane,
 * x, y, x, y... The pane has a shadow, which there would be seen in a square, and nowhere else. The bottom right first, as the
 * pane goes round.
 */
fun holeCorners(hole: Rect, radius: Float, corner: Float): List<FloatArray> {
    val curve = panePoints(hole.width, hole.height, radius, corner)
    val quarter = curve.size / 4
    return listOf(hole.bottomRight, hole.bottomLeft, hole.topLeft, hole.topRight).mapIndexed { at, end ->
        FloatArray(quarter + 2).also { piece ->
            piece[0] = end.x
            piece[1] = end.y
            for (i in 0 until quarter step 2) {
                piece[i + 2] = hole.left + curve[at * quarter + i]
                piece[i + 3] = hole.top + curve[at * quarter + i + 1]
            }
        }
    }
}
