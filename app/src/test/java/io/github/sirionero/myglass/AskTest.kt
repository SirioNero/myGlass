package io.github.sirionero.myglass

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.sirionero.myglass.ui.answersAt
import io.github.sirionero.myglass.ui.answersWide
import org.junit.Assert.assertEquals
import org.junit.Test

/** The two answers of a question: side by side where they have room, else the one that isn't a no on top, both as wide as the column. */
class AskTest {
    private val no = IntSize(220, 126)
    private val yes = IntSize(300, 126)

    /** Where the answers go that are [no] and [yes] wide by themselves, as the question measures them: so wide at the least. */
    private fun laid(no: IntSize, yes: IntSize, gap: Int, room: Int): Triple<IntSize, IntOffset, IntOffset> {
        val least = answersWide(no.width, yes.width, gap, room)
        return answersAt(IntSize(maxOf(no.width, least).coerceAtMost(room), no.height), IntSize(maxOf(yes.width, least).coerceAtMost(room), yes.height), gap, room)
    }

    @Test
    fun `side by side the no is first, and both are on the right`() {
        for (room in listOf(546, 600, 1000)) {
            assertEquals("$room: as they are", 0, answersWide(no.width, yes.width, 26, room))
            val (all, noAt, yesAt) = laid(no, yes, 26, room)
            assertEquals("$room", IntSize(546, 126), all)
            assertEquals("$room", IntOffset(0, 0), noAt)
            assertEquals("$room", IntOffset(246, 0), yesAt)
        }
        // Of two heights, the lower one in the middle of the other.
        assertEquals(IntOffset(0, 10), laid(IntSize(220, 106), yes, 26, 600).second)
    }

    @Test
    fun `where they have no room the one that isn't a no is on top, and the no under it, both as wide as the column`() {
        for (room in listOf(545, 400, 300, 280)) {
            assertEquals("$room: as the column", room, answersWide(no.width, yes.width, 26, room))
            val (all, noAt, yesAt) = laid(no, yes, 26, room)
            assertEquals("$room", IntSize(room, 278), all)
            assertEquals("$room", IntOffset(0, 0), yesAt)
            assertEquals("$room", IntOffset(0, 152), noAt)
        }
        // So also where the no is the longer of the two.
        val (all, noAt, yesAt) = laid(IntSize(320, 126), yes, 26, 500)
        assertEquals(IntSize(500, 278), all)
        assertEquals(IntOffset(0, 0), yesAt)
        assertEquals(IntOffset(0, 152), noAt)
    }
    }
}
