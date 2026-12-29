package io.github.sirionero.myglass.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How many of things so [wide] go on each row of a flow [room] wide, with [gap] between two: on as many rows as they need, and those
 * as full as each other. First the rows that are needed, r; then at most ⌈n/r⌉ on each, or one more, until r rows are enough; and with
 * that many at the most, the emptiest row as full as it can be, the first rows the fuller. So four that went three and one go two and
 * two, seven that went three, three and one go three, two and two, and none is alone on its row where it need not be. One wider than
 * the room is alone on its own.
 */
internal fun evenRows(wide: List<Int>, room: Int, gap: Int): List<Int> {
    if (wide.isEmpty()) return emptyList()
    val needed = filled(wide, room, gap, wide.size).size
    // Filling each row as it comes takes the fewest rows there can be with that many at the most on each.
    val most = ((wide.size + needed - 1) / needed until wide.size).firstOrNull { filled(wide, room, gap, it).size <= needed } ?: wide.size
    return evenly(wide, room, gap, needed, most)
}

/**
 * The things so [wide] on [rows] rows of at most [most] each, which are enough ([filled] says so): of the ways they go, each row with
 * room for its things or with one alone, the one whose emptiest row has the most, and of those the one with the fuller rows first.
 */
private fun evenly(wide: List<Int>, room: Int, gap: Int, rows: Int, most: Int): List<Int> {
    val n = wide.size
    val upTo = wide.runningFold(0, Int::plus)
    fun fits(from: Int, count: Int) = count == 1 || upTo[from + count] - upTo[from] + gap * (count - 1) <= room
    // Of the things from one on, on so many rows: as many as the emptiest row can have at the most, 0 where they don't go. Past
    // the last one no row is left, and that is no row too empty.
    val least = Array(n + 1) { IntArray(rows + 1) }
    least[n][0] = n
    for (from in n - 1 downTo 0) for (left in 1..rows) {
        for (count in 1..minOf(most, n - from)) {
            if (fits(from, count)) least[from][left] = maxOf(least[from][left], minOf(count, least[from + count][left - 1]))
        }
    }
    val floor = least[0][rows].coerceAtLeast(1)
    var from = 0
    return (rows downTo 1).map { left ->
        (minOf(most, n - from) downTo floor).first { fits(from, it) && least[from + it][left - 1] >= floor }.also { from += it }
    }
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
