package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Arrivals
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Piece
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.rowKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** A row of what is found that comes under a finger, with a letter or late: the finger was on its way to something else. */
class LateRowTest {
    private fun rows(vararg keys: String, at: Long = 0) = Arrivals().apply { are(keys.toList(), at) }

    @Test
    fun `a row counts a touch half a second after it came, and not before`() {
        val pane = rows("contact Giulia", "file giulia.pdf")
        assertTrue(pane.counts("contact Giulia", 500))
        assertTrue(pane.counts("file giulia.pdf", 9_000))
        assertFalse(pane.counts("contact Giulia", 499))
        assertFalse("a finger that came down before it was there was for something else", pane.counts("contact Giulia", -200))
    }

    @Test
    fun `a notification that comes late under a finger on its way does not open, the rows that were there do`() {
        val pane = rows("contact Giulia", "file giulia.pdf")
        // Seconds later the notifications come, under all the rest.
        pane.are(listOf("contact Giulia", "file giulia.pdf", "notice 1", "notice 2"), 4_000)
        assertFalse(pane.counts("notice 1", 4_200))
        assertFalse(pane.counts("notice 2", 4_499))
        assertTrue(pane.counts("notice 2", 4_500))
        assertTrue("what was there has been there all the while", pane.counts("contact Giulia", 4_100))
        assertTrue(pane.counts("file giulia.pdf", 4_100))
    }

    @Test
    fun `a row that went somewhere else among them, or under one that came over it, is as one that came`() {
        val pane = rows("a", "b", "c")
        // What a slow source found for the letter before gives way to what it finds for this one: c is first now.
        pane.are(listOf("c", "a", "b"), 1_000)
        for (row in listOf("a", "b", "c")) assertFalse(row, pane.counts(row, 1_300))
        assertTrue(pane.counts("c", 1_500))
        // One more over them: those under it have gone down by a row.
        pane.are(listOf("new", "c", "a", "b"), 2_000)
        assertFalse(pane.counts("c", 2_100))
        assertTrue(pane.counts("c", 2_500))
        // And one less: those under it have come up.
        pane.are(listOf("c", "a", "b"), 3_000)
        assertFalse(pane.counts("a", 3_400))
        assertTrue(pane.counts("a", 3_500))
    }

    @Test
    fun `what the word that shows the others shows comes where it was, and the second of two quick touches opens nothing`() {
        // Over the rows of a group it is said whether it has others to show, as a row more: the word under the first three.
        val pane = rows("more files", "file 1", "file 2", "file 3", "file 4")
        pane.are(listOf("file 1", "file 2", "file 3", "file 4"), 1_000)
        assertFalse("the fourth is where the word was", pane.counts("file 4", 1_250))
        assertFalse(pane.counts("file 1", 1_250))
        assertTrue(pane.counts("file 4", 1_500))
    }

    @Test
    fun `what stays where it is keeps its time, as often as it is said, and while the list scrolls`() {
        val pane = rows("a", "b")
        repeat(20) { pane.are(listOf("a", "b"), 1_000L + it * 16) }
        assertTrue(pane.counts("a", 1_200))
        // A row more at the end moves nothing that is over it.
        pane.are(listOf("a", "b", "c"), 2_000)
        assertTrue(pane.counts("a", 2_000))
        assertTrue(pane.counts("b", 2_000))
        assertFalse(pane.counts("c", 2_000))
    }

    @Test
    fun `one that went and came back has come again, and one that is not there counts nothing`() {
        val pane = rows("a", "b")
        pane.are(listOf("a"), 1_000)
        assertFalse(pane.counts("b", 1_100))
        pane.are(listOf("a", "b"), 1_100)
        assertFalse(pane.counts("b", 1_500))
        assertTrue(pane.counts("b", 1_600))
        assertFalse(pane.counts("x", 9_000))
        // With no rows, as when the search goes, nothing is known of them any more.
        pane.are(emptyList(), 2_000)
        pane.are(listOf("a", "b"), 2_100)
        assertFalse(pane.counts("a", 2_300))
    }

    @Test
    fun `a place that is offered is a row too, and one that goes has moved what came late under it`() {
        val people = Section(Group.People, listOf("Giulia"))
        val late = Section(Group.Notices, listOf("notice 1"))
        fun keys(vararg offered: Group) = listOf(Piece.Rows(people), Piece.Offers(offered.toList()), Piece.Rows(late)).rowKeys({ false }) { it }
        val pane = Arrivals().apply { are(keys(Group.Files, Group.Sms), 0) }
        assertTrue(pane.counts("notice 1", 600))
        // Told not to ask again, the files are not offered any more: the notification has gone up where they were.
        pane.are(keys(Group.Sms), 1_000)
        assertFalse(pane.counts("notice 1", 1_200))
        assertTrue("what is over the places that are offered has not moved", pane.counts("Giulia", 1_200))
        assertTrue(pane.counts("notice 1", 1_500))
        // The same places, offered again in the next frame, are the same rows.
        pane.are(keys(Group.Sms), 2_000)
        assertTrue(pane.counts("notice 1", 2_000))
    }

    @Test
    fun `the word that shows the others of a group is over all of its rows, where it has others`() {
        val files = listOf(Piece.Rows(Section(Group.Files, listOf("file 1", "file 2", "file 3", "file 4"))))
        assertEquals(listOf(Group.Files, "file 1", "file 2", "file 3", "file 4"), files.rowKeys({ true }) { it })
        assertEquals(listOf("file 1", "file 2", "file 3", "file 4"), files.rowKeys({ false }) { it })
    }

    @Test
    fun `a touch counts exactly when the row has been where it is for half a second, whatever came and went`() {
        val random = Random(27)
        val pane = Arrivals()
        var since = emptyMap<String, Pair<Int, Long>>()
        var now = 0L
        repeat(2_000) {
            now += random.nextLong(0, 400)
            val rows = (0 until 12).map { "row $it" }.shuffled(random).take(random.nextInt(0, 8)).let { if (random.nextBoolean()) it.sorted() else it }
            pane.are(rows, now)
            since = rows.withIndex().associate { (at, row) -> row to (since[row]?.takeIf { it.first == at } ?: (at to now)) }
            val touched = now + random.nextLong(0, 700)
            for (row in (0 until 12).map { "row $it" }) {
                val came = since[row]?.second
                assertEquals("$row at $touched", came != null && touched - came >= 500, pane.counts(row, touched))
            }
        }
    }
}
