package io.github.sirionero.myglass

import androidx.compose.ui.graphics.toArgb
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.TRACK
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.laidOver
import io.github.sirionero.myglass.ui.lampOf
import io.github.sirionero.myglass.ui.onLampOf
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The gold that a theme is drawn with, worked out once for it and its wallpaper: from its file, or from its colours. */
class LampThemeTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val themes = File("src/main/assets/themes").listFiles().orEmpty().filter { it.extension == "json" }
        .associate { it.nameWithoutExtension to json.decodeFromString<GlassTheme>(it.readText()) }
    private val night = 0.1f..0.35f
    private val day = 0.6f..0.9f

    private fun Theme.standsOut(name: String) {
        val ground = laidOver(ink.toArgb(), TRACK, floating.toArgb())
        assertTrue("$name: ${argbToHex(lamp.toArgb())} on ${argbToHex(ground)}", contrast(lamp.toArgb(), ground) >= 3.0)
        assertTrue("$name: ${argbToHex(onLamp.toArgb())} on ${argbToHex(lamp.toArgb())}", contrast(onLamp.toArgb(), lamp.toArgb()) >= 4.5)
    }

    @Test
    fun `a theme whose file says no gold is drawn with that of its colours, over what is found`() {
        assertEquals(9, themes.size)
        for ((name, theme) in themes) {
            val ink = hexToArgb(theme.ink)!!
            val lamp = lampOf(null, theme.palette.mapNotNull(::hexToArgb), hexToArgb(theme.accent)!!, ink, theme.floating)
            val drawn = Theme(theme)
            assertEquals(name, argbToHex(lamp), argbToHex(drawn.lamp.toArgb()))
            assertEquals(name, argbToHex(onLampOf(lamp, ink, theme.floating)), argbToHex(drawn.onLamp.toArgb()))
            drawn.standsOut(name)
        }
    }

    @Test
    fun `one whose file says it has that one, if it stands out there, and else one of its hue that does`() {
        assertEquals("#FFAA00", argbToHex(Theme(themes.getValue("dark").copy(lamp = "#FFAA00")).lamp.toArgb()))
        // A cream on white would look like a light that is off: the same hue, darker.
        val light = Theme(themes.getValue("light").copy(lamp = "#FFE08A"))
        light.standsOut("light")
        val (r, g, b) = listOf(16, 8, 0).map { light.lamp.toArgb() shr it and 0xFF }
        assertTrue(argbToHex(light.lamp.toArgb()), r > g && g > b && r < 0xE0)
    }

    @Test
    fun `on the veil of a Home over a photo it stands out from that veil`() {
        for ((name, theme) in themes) {
            for (drawn in listOf(Theme(theme, 0.75f, day), Theme(theme, 0.2f, night))) {
                drawn.standsOut(name)
                drawn.home.standsOut("$name, on its Home")
            }
        }
    }
}
