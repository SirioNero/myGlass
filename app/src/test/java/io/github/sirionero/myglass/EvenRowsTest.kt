package io.github.sirionero.myglass

import io.github.sirionero.myglass.ui.evenRows
import org.junit.Assert.assertEquals
import org.junit.Test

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
