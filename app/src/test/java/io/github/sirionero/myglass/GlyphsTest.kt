package io.github.sirionero.myglass

import io.github.sirionero.myglass.ui.besideWords
import org.junit.Assert.assertEquals
import org.junit.Test

class GlyphsTest {
    @Test
    fun `a sign beside a word grows with the letters of the phone, but not as far, and never gets smaller than it was drawn`() {
        assertEquals("letters as they come", 1f, besideWords(1f), 0f)
        assertEquals("smaller ones", 1f, besideWords(0.85f), 0f)
        assertEquals("larger ones", 1.3f, besideWords(1.3f), 0f)
        assertEquals("the largest that Android has", 1.5f, besideWords(2f), 0f)
    }
}
