package io.github.sirionero.myglass

import androidx.compose.ui.text.TextRange
import io.github.sirionero.myglass.ui.WordsLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The words of a field on one line, longer than it: the caret is always seen, and where they go on past an end a letter there
 * fades instead of being cut. At 200% «accendi luce veranda», written to its end, began with half a letter, «ıccendi».
 */
class FieldWordsTest {
    /** Pixels: as the search field on a phone 411 dp wide, at 200%, where a letter is 28 dp. */
    private val seen = 780
    private val thick = 5
    private val most = 0.75f * 73.5f

    private fun written(wide: Int) = WordsLine().apply { place(wide.toFloat(), 0f, wide.toFloat(), wide, seen, thick, most) }

    @Test
    fun `written to its end, the words fade where they go on before the field, and not after`() {
        val line = written(1200)
        assertEquals(420f, line.offset)
        assertEquals(most, line.before.floatValue)
        assertEquals(0f, line.after.floatValue)
    }

    @Test
    fun `they fade four times as far as is hidden, so that a letter does not fade all at once as the words begin to go on`() {
        // As far as was hidden, at 200% half of the «a» of «accendi luce veranda» was left, from 6% to 70%, and still read «ıccendi».
        for ((past, fade) in listOf(1 to 4f, 6 to 24f, 30 to most)) {
            val line = written(seen + past)
            assertEquals("$past px past the field", fade, line.before.floatValue)
        }
        // So after the field, with the caret at their start.
        val start = WordsLine().apply { place(0f, 0f, seen + 3f, seen + 3, seen, thick, most) }
        assertEquals(12f, start.after.floatValue)
        val fits = written(seen)
        assertEquals(0f, fits.offset)
        assertEquals(0f, fits.before.floatValue)
        assertEquals(0f, fits.after.floatValue)
    }

    @Test
    fun `with the caret taken to their start, they fade where they go on after the field`() {
        val line = written(1200)
        line.place(0f, 0f, 1200f, 1200, seen, thick, most)
        assertEquals(0f, line.offset)
        assertEquals(0f, line.before.floatValue)
        assertEquals(most, line.after.floatValue)
    }

    @Test
    fun `the caret is never in a fade, nor out of sight`() {
        val line = written(1200)
        // At the start of the field, where the words go on before it: the letters there are cut, and the caret seen.
        line.place(line.offset, 0f, 1200f, 1200, seen, thick, most)
        assertEquals(420f, line.offset)
        assertEquals(0f, line.before.floatValue)
        // A little after it, the fade ends before the caret.
        line.place(line.offset + 20f, 0f, 1200f, 1200, seen, thick, most)
        assertEquals(20f, line.before.floatValue)
        // Taken past the start, the words come with it, as in Compose's field.
        line.place(300f, 0f, 1200f, 1200, seen, thick, most)
        assertEquals(300f, line.offset)
        for (caret in listOf(0f, 150f, 400f, 777f, 1200f)) {
            line.place(caret, 0f, 1200f, 1200, seen, thick, most)
            assertTrue("the caret at $caret, the words moved by ${line.offset}", caret >= line.offset && caret + thick <= line.offset + seen + thick)
            assertTrue("the caret at $caret, a fade of ${line.before.floatValue}", caret - line.offset >= line.before.floatValue)
            // At the end of the words Compose draws it inside them.
            assertTrue("the caret at $caret, a fade of ${line.after.floatValue}", maxOf(0f, line.offset + seen - caret - thick) >= line.after.floatValue)
        }
    }

    @Test
    fun `the words follow the end of what is chosen that changed last`() {
        val line = WordsLine()
        // All chosen, as the search does when it opens again: before, nothing was, and the end changed.
        assertEquals(20, line.follow(TextRange(0, 20)))
        assertEquals("laid out again, the same end", 20, line.follow(TextRange(0, 20)))
        // The start taken back by its handle, and then the end.
        assertEquals(3, line.follow(TextRange(3, 20)))
        assertEquals("laid out again", 3, line.follow(TextRange(3, 20)))
        assertEquals(15, line.follow(TextRange(3, 15)))
        assertEquals(7, line.follow(TextRange(7)))
    }
}
