package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.luminance
import io.github.sirionero.myglass.theme.tuned
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ThemeTest {
    private val themes = File("src/main/assets/themes").listFiles().orEmpty()
        .filter { it.extension == "json" }
        .map { GlassJson.decodeFromString<GlassTheme>(it.readText()) }

    @Test
    fun `colours are read and written`() {
        assertEquals(0xFFA6E22E.toInt(), hexToArgb("#A6E22E"))
        assertEquals(0x80FFFFFF.toInt(), hexToArgb("80ffffff"))
        assertEquals("#0A0B0C", argbToHex(0xFF0A0B0C.toInt()))
        for (bad in listOf("", "#FFF", "#GGGGGG", "-12345", "red")) assertNull(bad, hexToArgb(bad))
    }

    @Test
    fun `the three themes are complete`() {
        assertEquals(setOf("light", "dark", "monokai"), themes.map { it.id }.toSet())
        for (theme in themes) {
            assertNull(theme.id, theme.problem())
            assertNotNull(theme.name["it"])
            assertEquals(theme.id, 3, theme.system.size)
            assertTrue(theme.id, File("src/main/assets/wallpapers/${theme.wallpaper}").exists())
        }
    }

    @Test
    fun `text can be read on the glass`() {
        for (theme in themes) {
            val ink = luminance(hexToArgb(theme.ink)!!)
            assertTrue(theme.id, if (theme.dark) ink > 0.85f else ink < 0.15f)
        }
    }

    @Test
    fun `sliders in the middle change nothing`() {
        for (theme in themes) {
            assertEquals(theme, theme.tuned(Tuning()))
            val back = theme.tuned(Tuning(accent = theme.accent))
            assertEquals(theme.glass.cover, back.glass.cover, 0.0001f)
            assertEquals(theme.glass.relief, back.glass.relief, 0.0001f)
        }
    }

    @Test
    fun `sliders at the ends go from opaque to clear`() {
        for (theme in themes) {
            assertTrue(theme.tuned(Tuning(clear = 0f)).glass.cover > 0.8f)
            assertEquals(0f, theme.tuned(Tuning(clear = 1f)).glass.cover, 0.0001f)
            assertEquals(0f, theme.tuned(Tuning(relief = 0f)).glass.relief, 0.0001f)
        }
    }
}
