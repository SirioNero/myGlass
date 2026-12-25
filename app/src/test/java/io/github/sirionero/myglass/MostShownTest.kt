package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.mostShown
import org.junit.Assert.assertEquals
import org.junit.Test

/** What the search shows of the apps opened more, by their first letters. */
class MostShownTest {
    private fun shown(before: String, now: String, looking: Boolean = true, gone: String = "") =
        mostShown(before.toList(), now.toList(), looking) { it !in gone }.joinToString("")

    @Test
    fun `while nobody looks they are what they are now`() {
        assertEquals("abcd", shown("", "abcd", looking = false))
        assertEquals("bacd", shown("abcd", "bacd", looking = false))
        assertEquals("eabc", shown("abcd", "eabc", looking = false))
        assertEquals("", shown("abcd", "", looking = false))
    }

    @Test
    fun `for whom looks they stay where they are, whatever is opened`() {
        assertEquals("abcd", shown("abcd", "dabc"))
        assertEquals("abcd", shown("abcd", "eabc"))
        assertEquals("ab", shown("ab", "cab"))
    }

    @Test
    fun `whoever opens the search before they are known finds them a moment later`() {
        assertEquals("abcd", shown("", "abcd"))
        assertEquals("", shown("", ""))
    }

    @Test
    fun `one that is taken off the phone goes, and the others stay in their order`() {
        // Another one would take its place in the row, and comes in the next time.
        assertEquals("acd", shown("abcd", "dace", gone = "b"))
        // The row of a phone where only that one was ever opened.
        assertEquals("", shown("b", "", gone = "b"))
    }

    @Test
    fun `once they are forgotten there are none, also under the eyes of who asked for it`() {
        assertEquals("", shown("abcd", ""))
        // And those that are opened from then on come in as after a start.
        assertEquals("c", shown("", "c"))
    }
}
