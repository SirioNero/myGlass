package io.github.sirionero.myglass

import androidx.compose.ui.graphics.toArgb
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.search.Writer
import io.github.sirionero.myglass.search.colourFor
import io.github.sirionero.myglass.search.tintOf
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.isGrey
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.seenOver
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    @Test
    fun `on the veil of a Home over a photo the disc is worked out on that veil as it is seen, and not on its colour alone`() {
        val light = Json { ignoreUnknownKeys = true }.decodeFromString<GlassTheme>(File("src/main/assets/themes/light.json").readText())
        // As the theme was drawn, what is found lies on what floats over the Home.
        assertEquals(Theme(light).floating, Theme(light).foundOn)
        // Light over a night: the Home is turned, and its veil, of the colour of the text, lets a little of the photo through.
        val home = Theme(light, 0.2f, 0.1f..0.35f).home
        val veil = home.floating.toArgb()
        val seen = home.foundOn.toArgb()
        assertTrue(brightness(seen) > brightness(veil) && brightness(seen) < 0.2f)
        for (colour in light.palette.mapNotNull(::hexToArgb)) {
            val disc = tintOf(colour, seen).disc
            assertTrue("%08X".format(colour), contrast(disc, seen) > contrast(tintOf(colour, veil).disc, seen))
        }
        // What is seen of a colour over a picture, as bright as it is on the whole.
        assertEquals(0xFF808080.toInt(), seenOver(0xFF000000.toInt(), 0.5f, 1f))
        assertEquals(0xFF0E1A26.toInt(), seenOver(0xFF0E1A26.toInt(), 1f, 0.6f))
        assertEquals(0xFF333333.toInt(), seenOver(0xFF0E1A26.toInt(), 0f, 0.2f))
    }
}
