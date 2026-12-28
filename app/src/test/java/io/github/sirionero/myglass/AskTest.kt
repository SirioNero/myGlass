package io.github.sirionero.myglass

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.sirionero.myglass.ui.answersAt
import io.github.sirionero.myglass.ui.stacked
import org.junit.Assert.assertEquals
import org.junit.Test

/** The two answers of a question: side by side where they have room, else the one that isn't a no on top. */
class AskTest {
    private val no = IntSize(220, 126)
    private val yes = IntSize(300, 126)

    @Test
    fun `side by side the no is first, and both are on the right`() {
        for (room in listOf(546, 600, 1000)) {
            val (all, noAt, yesAt) = answersAt(no, yes, 26, room)
            assertEquals("$room", IntSize(546, 126), all)
            assertEquals("$room", IntOffset(0, 0), noAt)
            assertEquals("$room", IntOffset(246, 0), yesAt)
        }
        // Of two heights, the lower one in the middle of the other.
        assertEquals(IntOffset(0, 10), answersAt(IntSize(220, 106), yes, 26, 600).second)
    }

    @Test
    fun `where they have no room the one that isn't a no is on top, and the no under it, both on the right`() {
        for (room in listOf(545, 400, 300)) {
            val (all, noAt, yesAt) = answersAt(no, yes, 26, room)
            assertEquals("$room", IntSize(300, 278), all)
            assertEquals("$room", IntOffset(0, 0), yesAt)
            assertEquals("$room", IntOffset(80, 152), noAt)
        }
        // So also where the no is the longer of the two.
        val (all, noAt, yesAt) = answersAt(IntSize(320, 126), yes, 26, 500)
        assertEquals(IntSize(320, 278), all)
        assertEquals(IntOffset(20, 0), yesAt)
        assertEquals(IntOffset(0, 152), noAt)
    }

    @Test
    fun `one under the other they are both as wide as all of it, and one is right over the other`() {
        assertEquals(listOf(false, false, true, true), listOf(1000, 546, 545, 300).map { stacked(no.width, yes.width, 26, it) })
        // So they are measured where they have no room side by side: as wide as that room.
        for (room in listOf(545, 400)) {
            val (all, noAt, yesAt) = answersAt(IntSize(room, 126), IntSize(room, 126), 26, room)
            assertEquals("$room", IntSize(room, 278), all)
            assertEquals("$room", IntOffset(0, 0), yesAt)
            assertEquals("$room", IntOffset(0, 152), noAt)
        }
    }
}
