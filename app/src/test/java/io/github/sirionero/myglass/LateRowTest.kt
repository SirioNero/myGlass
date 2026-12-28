package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Answers
import io.github.sirionero.myglass.search.Arrivals
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Piece
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.arrivals
import io.github.sirionero.myglass.search.pieces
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
        // Under the first three rows of a group the word that shows the others, as a row more.
        val pane = rows("file 1", "file 2", "file 3", "more files")
        pane.are(listOf("file 1", "file 2", "file 3", "file 4", "file 5"), 1_000)
        assertFalse("the fourth is where the word was", pane.counts("file 4", 1_250))
        assertFalse(pane.counts("file 5", 1_250))
        assertTrue(pane.counts("file 4", 1_500))
        assertTrue("those over the word have not moved", pane.counts("file 1", 1_250))
        assertTrue(pane.counts("file 3", 1_250))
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
    fun `the songs of a music app move down what came late under them, and the row that sent the words moves it up as it goes`() {
        val files = Section(Group.Files, listOf("file"))
        val notices = Section(Group.Notices, listOf("notice 1", "notice 2", "notice 3"))
        var songs = emptyList<String>()
        // "Search … in:" with the one music app that is on, what it said once it was touched, and the notifications that came after it.
        fun pane(sends: Boolean) =
            pieces(listOf(files), Answers(emptyList()), emptyList(), sends, listOf(Piece.Asked("player"), Piece.Rows(notices)))
                .arrivals({ it }, { it.rows.size }, listOf("player")) { songs }
        val shown = Arrivals().apply { are(pane(sends = true), 0) }
        assertTrue(shown.counts("notice 3", 600))
        // It answers with twelve songs, over the notifications: the third of them is where nothing was.
        songs = (1..12).map { "song $it" }
        shown.are(pane(sends = true), 1_000)
        assertFalse(shown.counts("notice 3", 1_300))
        assertTrue(shown.counts("notice 3", 1_500))
        assertTrue("what is over them has not moved", shown.counts("file", 1_300))
        // Asked again it does not answer in time, and has no search of its own: its songs go, and so does the row with its name.
        songs = emptyList()
        shown.are(pane(sends = false), 2_000)
        assertFalse(shown.counts("notice 1", 2_300))
        assertTrue(shown.counts("file", 2_300))
    }

    @Test
    fun `an offer that goes moves up what is under the offers, and nothing that is over them`() {
        fun pane(offers: List<Group>) =
            pieces(listOf(Section(Group.Pages, listOf("page"))), Answers(emptyList(), listOf(Section(Group.Notices, listOf("notice")))), offers)
                .arrivals({ it }, { it.rows.size }, emptyList()) { emptyList() }
        val shown = Arrivals().apply { are(pane(listOf(Group.People, Group.Files)), 0) }
        // Silenced with its X.
        shown.are(pane(listOf(Group.People)), 1_000)
        assertFalse(shown.counts("notice", 1_200))
        assertTrue(shown.counts("page", 1_200))
        assertTrue(shown.counts("notice", 1_500))
    }

    @Test
    fun `the word that shows the others of a group is under the rows that it shows, and those behind it are not there`() {
        val files = listOf(Piece.Rows(Section(Group.Files, listOf("file 1", "file 2", "file 3", "file 4"))))
        assertEquals(listOf("file 1", "file 2", "file 3", Group.Files), files.arrivals({ it }, { 3 }, emptyList()) { emptyList() })
        assertEquals(listOf("file 1", "file 2", "file 3", "file 4"), files.arrivals({ it }, { 4 }, emptyList()) { emptyList() })
        assertEquals(listOf("file 1", Group.Files), files.arrivals({ it }, { 1 }, emptyList()) { emptyList() })
    }

    @Test
    fun `a row that comes or goes behind the word that shows the others moves nothing, and the word that comes under three rows moves none of them`() {
        val notices = Section(Group.Notices, listOf("notice"))
        fun pane(files: List<String>) =
            pieces(listOf(Section(Group.Files, files)), Answers(emptyList(), listOf(notices)), emptyList())
                .arrivals({ it }, { minOf(it.rows.size, 3) }, emptyList()) { emptyList() }
        val shown = Arrivals().apply { are(pane(listOf("file 1", "file 2", "file 3")), 0) }
        // A fourth file: the word comes under the third, and what is under the group goes down by a row.
        shown.are(pane(listOf("file 1", "file 2", "file 3", "file 4")), 1_000)
        for (row in listOf("file 1", "file 2", "file 3")) assertTrue(row, shown.counts(row, 1_100))
        assertFalse(shown.counts("notice", 1_100))
        // A fifth, and then a sixth, behind the word: on the screen nothing has moved.
        shown.are(pane(listOf("file 1", "file 2", "file 3", "file 4", "file 5")), 2_000)
        shown.are(pane(listOf("file 1", "file 2", "file 3", "file 5", "file 4", "file 6")), 2_200)
        assertTrue(shown.counts("notice", 2_300))
        assertTrue(shown.counts("file 3", 2_300))
        // And one of the three that were shown goes: one that was behind the word comes in its place, and is new there.
        shown.are(pane(listOf("file 1", "file 3", "file 5", "file 4")), 3_000)
        assertFalse(shown.counts("file 5", 3_100))
        assertFalse(shown.counts("file 3", 3_100))
        assertTrue(shown.counts("file 1", 3_100))
        assertTrue("under the word nothing has moved", shown.counts("notice", 3_100))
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
