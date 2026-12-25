package io.github.sirionero.myglass.home

import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.guest.Wants
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * How the size of a widget is changed: which of its sides and corners a finger can take, how far each goes, and the Home
 * that comes of it. Only the rules: what is seen of them is in SizeFrame.kt.
 */

/** A side of a widget, or a corner, which are two sides together: where it is from the middle, to the right and down. */
enum class Grip(val right: Int, val down: Int) {
    TopLeft(-1, -1),
    Top(0, -1),
    TopRight(1, -1),
    Left(-1, 0),
    Right(1, 0),
    BottomLeft(-1, 1),
    Bottom(0, 1),
    BottomRight(1, 1),
}

/** The sizes that a widget can have, in cells. */
data class Sizes(val wide: IntRange, val tall: IntRange)

/**
 * The sizes that this can have on a page of these [cells]: one of myGlass up to all of it, one of another app as that
 * [wants]. Null for what is not a widget, and for one of which nothing is known now.
 */
fun Tile.sizes(cells: CellGrid, wants: Wants?): Sizes? = when {
    widget != null -> Sizes(1..cells.cols, 1..cells.rows)
    guest != null && wants != null -> Sizes(wants.widths(w, cells), wants.heights(h, cells))
    else -> null
}

/** How far something has gone, in cells, to the right and down. */
data class Step(val right: Int, val down: Int)

private val STILL = Step(0, 0)

/**
 * How much farther than half a cell a side has to be to take it, or to leave it again, in cells: a finger that trembles
 * right there would have the whole Home come and go.
 */
private const val SURE = 0.03f

/**
 * A widget that a finger holds by [grip], from when it takes hold of it to when it lets go. The side that is held goes
 * with the finger, the one across from it stays where it is, and what is around makes room on its page, as it does for
 * what is put there ([HomeLayout.stretched]). Where one of those would have to leave the page, the side stops before.
 *
 * It all comes of [home], which is the Home there was when the finger came down, and never of what was tried on the way:
 * so a finger that goes back finds everything as it was. [cellW] and [cellH] are the sides of a cell, in any measure, and
 * the way of the finger is told in the same.
 */
class Stretch(private val home: HomeLayout, private val tile: Tile, val grip: Grip, private val sizes: Sizes, private val cellW: Float, private val cellH: Float) {
    private val homes = mutableMapOf<Step, HomeLayout?>(STILL to home)
    private val reached = mutableMapOf(STILL to true)

    /** What it takes when the side has gone by [step]. */
    fun place(step: Step): Place = Place(
        page = tile.page,
        col = if (grip.right < 0) tile.col + step.right else tile.col,
        row = if (grip.down < 0) tile.row + step.down else tile.row,
        w = tile.w + grip.right * step.right,
        h = tile.h + grip.down * step.down,
    )

    /** The Home with the widget there, or null where something around it would have no place left on the page. */
    fun home(step: Step): HomeLayout? {
        if (step !in homes) homes[step] = home.stretched(tile.id, place(step))
        return homes[step]
    }

    /** Whether the side gets there one cell at a time: it doesn't pass over a size that there is no room for. */
    fun reaches(step: Step): Boolean = reached.getOrPut(step) {
        val place = place(step)
        val moves = (step.right == 0 || grip.right != 0) && (step.down == 0 || grip.down != 0)
        moves && place.w in sizes.wide && place.h in sizes.tall &&
            (step.right != 0 && reaches(step.copy(right = step.right - step.right.sign)) || step.down != 0 && reaches(step.copy(down = step.down - step.down.sign))) &&
            home(step) != null
    }

    /**
     * How far the side has gone for a finger that has gone [x] to the right and [y] down: as near to it as it gets, so it
     * takes a cell when the finger is past the middle of it. [now] is where it is, and is left for something nearer.
     */
    fun follow(x: Float, y: Float, now: Step = STILL): Step {
        fun far(step: Step) = hypot(if (grip.right == 0) 0f else x - step.right * cellW, if (grip.down == 0) 0f else y - step.down * cellH)
        var best = Step(if (grip.right == 0) 0 else (x / cellW).roundToInt(), if (grip.down == 0) 0 else (y / cellH).roundToInt())
        // Nothing is nearer than that. Where the widget can't have it, it is the nearest of those that it can have.
        if (!reaches(best)) {
            best = now
            for (right in -home.shape.cols..home.shape.cols) for (down in -home.shape.rows..home.shape.rows) {
                val step = Step(right, down)
                if (far(step) < far(best) && reaches(step)) best = step
            }
        }
        return if (far(now) - far(best) > 2 * SURE * minOf(cellW, cellH)) best else now
    }

    /**
     * Where the side is seen, from where it was, for a finger that has gone [x] to the right when it is at [now]: with the
     * finger, and where it can't go any farther a little more than that, but never more than [give].
     */
    fun across(x: Float, now: Step, give: Float): Float = seen(x, now.right, cellW, give) { reaches(now.copy(right = it)) }

    /** The same for one that has gone [y] down. */
    fun along(y: Float, now: Step, give: Float): Float = seen(y, now.down, cellH, give) { reaches(now.copy(down = it)) }

    private inline fun seen(at: Float, now: Int, cell: Float, give: Float, goes: (Int) -> Boolean): Float {
        val past = at - now * cell
        return if (past == 0f || goes(now + past.sign.toInt())) at else now * cell + past.sign * give * (1f - exp(-abs(past) / give))
    }
}

/** The sides of [tile] that can go somewhere, as they are now on this Home: for the widget, for the page and for what is around. */
private fun HomeLayout.sides(tile: Tile, sizes: Sizes): Set<Grip> = listOf(Grip.Left, Grip.Top, Grip.Right, Grip.Bottom).filterTo(mutableSetOf()) { side ->
    val held = Stretch(this, tile, side, sizes, 1f, 1f)
    held.reaches(Step(side.right, side.down)) || held.reaches(Step(-side.right, -side.down))
}

/** Whether there is another size for [tile], the way things are around it. */
fun HomeLayout.stretches(tile: Tile, sizes: Sizes): Boolean = sides(tile, sizes).isNotEmpty()

/**
 * What of [tile] there is to take hold of: what can't go anywhere isn't there. A corner is there if one of its sides goes.
 * On a side of one cell there are only the corners, or the finger that wants one would find the other.
 */
fun HomeLayout.grips(tile: Tile, sizes: Sizes): Set<Grip> {
    val sides = sides(tile, sizes)
    return Grip.entries.filterTo(mutableSetOf()) { grip ->
        when {
            grip.right == 0 -> grip in sides && tile.w > 1
            grip.down == 0 -> grip in sides && tile.h > 1
            else -> sides.any { it.right == grip.right || it.down == grip.down }
        }
    }
}

/** Where an arc can be: not in the corner with the button that takes a tile away. A side that goes has one of these at an end. */
private val ARCS = listOf(Grip.BottomRight, Grip.BottomLeft, Grip.TopRight)

/**
 * The corner of [tile] with the arc that says that it can have another size, from which a finger gives it one: the one below
 * on the right, or where that can't go anywhere another one. Null where there is no other size.
 */
fun HomeLayout.arc(tile: Tile, sizes: Sizes): Grip? = grips(tile, sizes).let { there -> ARCS.firstOrNull { it in there } }

/** A cell more, or less, for who doesn't drag: by a name, from a screen reader or by voice, or with the arrows of a keyboard. */
enum class Nudge(val wide: Int, val tall: Int) { Wider(1, 0), Narrower(-1, 0), Taller(0, 1), Shorter(0, -1) }

/**
 * What [tile] takes after a [nudge], or null where it can't have it. It is its right side that goes, or the one below; at
 * the edge of the page, or where there is no room for what is around, it gets larger from the other.
 */
fun HomeLayout.nudged(tile: Tile, nudge: Nudge, sizes: Sizes): Place? {
    val grips = if (nudge.wide != 0) listOf(Grip.Right, Grip.Left) else listOf(Grip.Bottom, Grip.Top)
    return grips.firstNotNullOfOrNull { grip ->
        val step = Step(nudge.wide * grip.right, nudge.tall * grip.down)
        Stretch(this, tile, grip, sizes, 1f, 1f).run { if (reaches(step)) place(step) else null }
    }
}
