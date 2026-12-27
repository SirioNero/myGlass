package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Writer
import io.github.sirionero.myglass.search.colourFor
import io.github.sirionero.myglass.search.tintOf
import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.isGrey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The colours of a face of somebody without a photo. */
class FaceTintTest {
    @Test
    fun `everybody has a colour of their own, always the same and never grey`() {
        val palette = listOf(0xFFD63A24.toInt(), 0xFF1F4E8C.toInt(), 0xFF1E7A52.toInt(), 0xFF3C3C40.toInt())
        val keys = (1..200).map { "key$it" }
        val colours = keys.map { colourFor(it, palette) }
        assertEquals(colours, keys.map { colourFor(it, palette) })
        assertTrue(colours.none(::isGrey))
        assertEquals("all of them are used", 3, colours.toSet().size)
        assertEquals("a grey theme has its grey", 0xFF3C3C40.toInt(), colourFor("x", listOf(0xFF3C3C40.toInt())))
        assertTrue(isGrey(colourFor("x", emptyList())))
    }

    @Test
    fun `who writes without being in the address book has the colour of their number, however a message writes it`() {
        val palette = listOf(0xFFD63A24.toInt(), 0xFF1F4E8C.toInt(), 0xFF1E7A52.toInt(), 0xFF3C3C40.toInt())
        val colour = colourFor(Writer("+39 333 123 4567").key, palette)
        for (same in listOf("3331234567", "+393331234567", "333 123 4567", "0039 333-123-4567")) assertEquals(same, colour, colourFor(Writer(same).key, palette))
        assertEquals("a bank has the colour of its name", colourFor(Writer("Banca Prova").key, palette), colourFor(Writer(" banca prova").key, palette))
    }

    @Test
    fun `the letters of a face stand out from its disc, on a light pane and on a dark one`() {
        val colours = listOf(0xFF0F62C8.toInt(), 0xFFE0A100.toInt(), 0xFF12A08C.toInt(), 0xFFFFD166.toInt(), 0xFFC3A6FF.toInt(), 0xFFA6E22E.toInt())
        for (pane in listOf(0xFFFFFFFF.toInt(), 0xFFF2F2F7.toInt(), 0xFF1C1C1E.toInt(), 0xFF000000.toInt(), 0xFF3B4656.toInt())) for (colour in colours) {
            val tint = tintOf(colour, pane)
            assertTrue("%08X on %08X".format(tint.letters, tint.disc), contrast(tint.letters, tint.disc) >= 4.5)
        }
        // On white the disc is the colour at 18%, on black at 24%.
        assertEquals(0xFFD4E3F5.toInt(), tintOf(0xFF0F62C8.toInt(), 0xFFFFFFFF.toInt()).disc)
        assertEquals(0xFF041830.toInt(), tintOf(0xFF0F62C8.toInt(), 0xFF000000.toInt()).disc)
    }
}
