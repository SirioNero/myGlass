package io.github.sirionero.myglass.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How many of things so [wide] go on each row of a flow [room] wide, with [gap] between two: on as many rows as they need, and those
 * as full as each other. First the rows that are needed, r; then at most ⌈n/r⌉ on each, or one more, until r rows are enough. So four
 * that went three and one go two and two, and none is alone on its row where it need not be. One wider than the room is alone on its own.
 */
internal fun evenRows(wide: List<Int>, room: Int, gap: Int): List<Int> {
    if (wide.isEmpty()) return emptyList()
    val needed = filled(wide, room, gap, wide.size).size
    for (most in (wide.size + needed - 1) / needed until wide.size) {
        val rows = filled(wide, room, gap, most)
        if (rows.size <= needed) return rows
    }
    return filled(wide, room, gap, wide.size)
}

/** The rows of the flow as they fill up, each with as many as it has room for, and [most] at the most: how many on each. */
private fun filled(wide: List<Int>, room: Int, gap: Int, most: Int): List<Int> {
    val rows = mutableListOf<Int>()
    var count = 0
    var used = 0
    for (one in wide) {
        if (count > 0 && (count == most || used + gap + one > room)) {
            rows += count
            count = 0
        }
        used = if (count == 0) one else used + gap + one
        count++
    }
    rows += count
    return rows
}

/**
 * Things one beside the other, on more rows where they have no room, and those as full as each other ([evenRows]): [gap] between two
 * on a row and between two rows. Each row begins where the line does, or is in its middle ([centre]); on it they are at its top.
 */
@Composable
internal fun EvenRows(modifier: Modifier = Modifier, gap: Dp = 8.dp, centre: Boolean = false, content: @Composable () -> Unit) =
    Layout(content, modifier) { measurables, constraints ->
        val space = gap.roundToPx()
        val room = constraints.maxWidth
        val things = measurables.map { it.measure(Constraints(maxWidth = room)) }
        var from = 0
        val rows = evenRows(things.map { it.width }, room, space).map { count -> things.subList(from, from + count).also { from += count } }
        val wide = rows.maxOfOrNull { row -> row.sumOf { it.width } + space * (row.size - 1) } ?: 0
        val high = rows.sumOf { row -> row.maxOf { it.height } } + space * (rows.size - 1).coerceAtLeast(0)
        val width = if (constraints.hasFixedWidth) room else wide.coerceIn(constraints.minWidth, room)
        layout(width, high.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            var y = 0
            for (row in rows) {
                var x = if (centre) (width - (row.sumOf { it.width } + space * (row.size - 1))) / 2 else 0
                for (one in row) {
                    one.placeRelative(x, y)
                    x += one.width + space
                }
                y += row.maxOf { it.height } + space
            }
        }
    }
