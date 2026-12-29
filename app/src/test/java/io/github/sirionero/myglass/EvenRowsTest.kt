package io.github.sirionero.myglass

import io.github.sirionero.myglass.ui.evenRows
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

/** The chips of a page, and the services on the card that found myCar: on as many rows as they need, and those as full as each other. */
class EvenRowsTest {
    @Test
    fun `four that would go three and one go two and two`() {
        assertEquals(listOf(2, 2), evenRows(listOf(100, 100, 100, 100), 330, 8))
        // Today «Tieni la ricerca» at 200%: «No», «1 minuto», «5 minuti» and «1 ora» alone on its row.
        assertEquals(listOf(2, 2), evenRows(listOf(60, 130, 130, 90), 340, 8))
    }

    @Test
    fun `on one row where they have room, and never on more rows than they need`() {
        assertEquals(listOf(4), evenRows(listOf(50, 50, 50, 50), 400, 8))
        assertEquals(listOf(3, 3, 3), evenRows(List(9) { 100 }, 330, 8))
        assertEquals(listOf(3, 2), evenRows(List(5) { 100 }, 330, 8))
        assertEquals(listOf(2, 2, 1), evenRows(List(5) { 100 }, 220, 8))
        // Seven that go 4 and 3: ⌈7/2⌉ is 4.
        assertEquals(listOf(4, 3), evenRows(List(7) { 70 }, 400, 8))
    }

    @Test
    fun `on the rows that are needed, the emptiest has as many as it can`() {
        // Seven that went three, three and one: three, two and two are on three rows too.
        assertEquals(listOf(3, 2, 2), evenRows(List(7) { 100 }, 330, 8))
        // The seven measures of a ring in the editor, at 130% on a phone 411 dp wide: «Anno» was alone on its row.
        assertEquals(listOf(3, 2, 2), evenRows(listOf(94, 103, 58, 85, 113, 75, 73), 343, 8))
        assertEquals(listOf(4, 3, 3, 3), evenRows(List(13) { 100 }, 430, 8))
        assertEquals(listOf(4, 3, 3), evenRows(List(10) { 100 }, 430, 8))
    }

    @Test
    fun `no way to lay them has fewer rows, fewer on the fullest, more on the emptiest, or the fuller rows before`() {
        val random = Random(71)
        repeat(3000) {
            val wide = List(random.nextInt(1, 10)) { random.nextInt(20, 220) }
            val room = random.nextInt(120, 520)
            val rows = evenRows(wide, room, 8)
            // Every way to lay them in their order, each row with room for its things or with one alone.
            val ways = ways(wide.size).filter { counts ->
                var from = 0
                counts.all { count -> (count == 1 || wide.subList(from, from + count).sum() + 8 * (count - 1) <= room).also { from += count } }
            }
            val fewest = ways.filter { it.size == ways.minOf { way -> way.size } }
            val most = fewest.filter { it.max() == fewest.minOf { way -> way.max() } }
            val fullest = most.filter { it.min() == most.maxOf { way -> way.min() } }
            val first = fullest.maxWith { a, b -> a.zip(b).map { (x, y) -> x.compareTo(y) }.firstOrNull { it != 0 } ?: 0 }
            assertEquals("$wide in $room", first, rows)
        }
    }

    /** Every way to put [n] things on rows, in their order: how many on each. */
    private fun ways(n: Int): List<List<Int>> = if (n == 0) listOf(emptyList()) else (1..n).flatMap { first -> ways(n - first).map { listOf(first) + it } }

    @Test
    fun `where the even rows have no room, one more on each until the rows that are needed are enough`() {
        // ⌈5/2⌉ is 3, and with three at the most on a row the wide one makes them three rows: with four, two are enough.
        assertEquals(listOf(1, 4), evenRows(listOf(300, 60, 60, 60, 60), 300, 8))
        assertEquals(listOf(4, 1), evenRows(listOf(60, 60, 60, 60, 300), 300, 8))
    }

    @Test
    fun `one wider than the room is alone, and none is no rows`() {
        assertEquals(listOf(1), evenRows(listOf(500), 300, 8))
        assertEquals(listOf(1, 1), evenRows(listOf(500, 500), 300, 8))
        assertEquals(emptyList<Int>(), evenRows(emptyList(), 300, 8))
    }
}
