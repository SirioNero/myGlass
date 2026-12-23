package io.github.sirionero.myglass.guest

import kotlinx.serialization.Serializable
import kotlin.math.ceil

/**
 * A widget of another app on the Home. [id] is the one Android gave it, and 0 when it has none: then the tile only
 * keeps its place, and asks to be put back. [provider] is written as the apps are: "package/class#profile".
 */
@Serializable
data class Guest(val id: Int = 0, val provider: String) {
    val bound: Boolean get() = id != 0
    val component: String get() = provider.substringBeforeLast('#')
    val pkg: String get() = component.substringBefore('/')
    val profile: String get() = provider.substringAfterLast('#', "")
}

fun providerKey(component: String, profile: Long): String = "$component#$profile"

/**
 * Whether a widget on the Home has lost its id. Android [has] the id for this provider, or for none: but it says
 * nothing also when it [mayStillSay], with the profile of the widget still closed or the phone in safe mode, and then
 * the widget is only not shown for now.
 */
fun Guest.lost(has: String?, mayStillSay: () -> Boolean): Boolean = if (has == null) !mayStillSay() else has != provider

data class Cells(val w: Int, val h: Int)

/**
 * What a widget says about its size, in dp, and 0 where it says nothing. [cellsW] and [cellsH] are the cells it would
 * like on a Home with a grid, [resize] the sides it lets the user change: 1 for the width, 2 for the height.
 */
data class Wants(
    val minW: Float,
    val minH: Float,
    val cellsW: Int = 0,
    val cellsH: Int = 0,
    val resize: Int = 0,
    val minResizeW: Float = 0f,
    val minResizeH: Float = 0f,
    val maxResizeW: Float = 0f,
    val maxResizeH: Float = 0f,
) {
    /** The size it gets when it is added. */
    fun first(grid: CellGrid): Cells {
        val w = grid.across(minW)
        val h = grid.down(minH)
        // Only together, as Android means them, and only if they fit the limits it gives for resizing.
        val wished = cellsW in least(w, grid.across(minResizeW), minResizeW)..most(w, grid.across(maxResizeW), maxResizeW, grid.cols) &&
            cellsH in least(h, grid.down(minResizeH), minResizeH)..most(h, grid.down(maxResizeH), maxResizeH, grid.rows)
        return if (wished) Cells(cellsW, cellsH) else Cells(w, h)
    }

    /** The widths the user can give it, now that it is [now] wide: never without that one. */
    fun widths(now: Int, grid: CellGrid): IntRange {
        if (resize and 1 == 0) return now..now
        val first = first(grid).w
        return minOf(now, least(first, grid.across(minResizeW), minResizeW))..maxOf(now, most(first, grid.across(maxResizeW), maxResizeW, grid.cols))
    }

    fun heights(now: Int, grid: CellGrid): IntRange {
        if (resize and 2 == 0) return now..now
        val first = first(grid).h
        return minOf(now, least(first, grid.down(minResizeH), minResizeH))..maxOf(now, most(first, grid.down(maxResizeH), maxResizeH, grid.rows))
    }

    /** Whether there is another size to give it than the one it has [now]: what it allows may make no other cell here. */
    fun resizable(now: Cells, grid: CellGrid): Boolean = widths(now.w, grid).run { first < last } || heights(now.h, grid).run { first < last }

    // A limit above the size it starts with, or below it, is not a limit: so Android describes them.
    private fun least(first: Int, limit: Int, said: Float) = if (said > 0f) minOf(first, limit) else first
    private fun most(first: Int, limit: Int, said: Float, all: Int) = if (said > 0f) maxOf(first, limit) else all
}

/** The cells of this screen, in dp. A tile leaves [room] dp around what it shows. */
class CellGrid(val cellW: Float, val cellH: Float, val room: Float, val cols: Int, val rows: Int) {
    /** The cells that something at least [dp] wide takes. */
    fun across(dp: Float) = cells(dp, cellW, cols)
    fun down(dp: Float) = cells(dp, cellH, rows)

    /** The room that a widget of this many cells has, in dp. */
    fun width(cells: Int) = (cellW * cells - 2 * room).coerceAtLeast(1f)
    fun height(cells: Int) = (cellH * cells - 2 * room).coerceAtLeast(1f)

    private fun cells(dp: Float, cell: Float, all: Int): Int =
        if (cell <= 0f || dp.isNaN()) 1 else ceil((dp + 2 * room) / cell).toInt().coerceIn(1, all)
}

/**
 * What a picture is like, for where it can be shown: how much of it is there, from 0 for nothing to 1 for all of it,
 * and how light that is, from 0 for black to 1 for white.
 */
class Tone(val cover: Float, val light: Float) {
    /**
     * Whether the picture would be lost on a panel of the theme: most of it is air, and what is there is light as the
     * panels of a light theme are, or dark as those of a dark one. The widgets made to lie on a wallpaper are drawn
     * so, in white.
     */
    fun lostOn(darkPanels: Boolean): Boolean = cover > 0.004f && cover < 0.5f && if (darkPanels) light < 0.35f else light > 0.65f
}

/** The tone of a picture, from its points as Android gives them: alpha, red, green and blue in one number. */
fun toneOf(points: IntArray): Tone {
    var there = 0f
    var solid = 0f
    var light = 0f
    for (point in points) {
        val alpha = (point ushr 24) / 255f
        // To the eye green is the lightest of the three, and blue the darkest.
        val luma = (0.2126f * (point shr 16 and 0xFF) + 0.7152f * (point shr 8 and 0xFF) + 0.0722f * (point and 0xFF)) / 255f
        there += alpha
        // The thin shadow around a line counts little beside the line.
        solid += alpha * alpha
        light += alpha * alpha * luma
    }
    return Tone(if (points.isEmpty()) 0f else there / points.size, if (solid > 0f) light / solid else 0f)
}

/** The ids that Android keeps for us and nothing uses: they are given back. [waiting] are those being added now. */
fun leftover(kept: Collection<Int>, used: Collection<Int>, waiting: Collection<Int>): List<Int> =
    kept.filter { it != 0 && it !in used && it !in waiting }
