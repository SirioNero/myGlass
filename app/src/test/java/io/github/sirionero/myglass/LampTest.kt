package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.TRACK
import io.github.sirionero.myglass.ui.goldOf
import io.github.sirionero.myglass.ui.laidOver
import io.github.sirionero.myglass.ui.lampOf
import io.github.sirionero.myglass.ui.onLampOf
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The light that is on, in every theme of myGlass: its gold, which stands out from the ground of a bar, and what is written over it. */
class LampTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val themes = File("src/main/assets/themes").listFiles().orEmpty().filter { it.extension == "json" }
        .associate { it.nameWithoutExtension to json.decodeFromString<GlassTheme>(it.readText()) }

    private fun GlassTheme.colours() = (palette.mapNotNull(::hexToArgb) to hexToArgb(accent)!!)

    private fun GlassTheme.lit(told: Int? = null) = colours().let { (palette, accent) -> lampOf(told, palette, accent, hexToArgb(ink)!!, floating) }

    @Test
    fun `each theme has the gold of its palette`() {
        // As the direction of the 0.7 says them, theme by theme.
        val golds = mapOf(
            "light" to "#E0A100", "dark" to "#FFD166", "paper" to "#B7791F", "monokai" to "#E6DB74", "amber" to "#FFC24A",
            "lagoon" to "#FFD27A", "velvet" to "#FFE08A", "dune" to "#B07D12", "sunrise" to "#C98A0C",
        )
        assertEquals(golds.keys, themes.keys)
        for ((name, theme) in themes) {
            val (palette, accent) = theme.colours()
            assertEquals(name, golds[name], argbToHex(goldOf(palette + accent)))
        }
    }

    @Test
    fun `it stands out from the ground of a bar, and what is written on it from it`() {
        for ((name, theme) in themes) {
            val ink = hexToArgb(theme.ink)!!
            val lamp = theme.lit()
            val ground = laidOver(ink, TRACK, theme.floating)
            assertTrue("$name: ${argbToHex(lamp)} on ${argbToHex(ground)}", contrast(lamp, ground) >= 3.0)
            val on = onLampOf(lamp, ink, theme.floating)
            assertTrue("$name: ${argbToHex(on)} on ${argbToHex(lamp)}", contrast(on, lamp) >= 4.5)
        }
    }

    @Test
    fun `on white it is an ochre written in ink, and on a dark glass it stays as it is and has the glass on it`() {
        val light = themes.getValue("light")
        val lamp = light.lit()
        // About #B08000.
        val (r, g, b) = listOf(16, 8, 0).map { lamp shr it and 0xFF }
        assertTrue(argbToHex(lamp), r in 0xA0..0xBA && g in 0x70..0x88 && b < 0x10)
        assertEquals(hexToArgb(light.ink), onLampOf(lamp, hexToArgb(light.ink)!!, light.floating))
        val dark = themes.getValue("dark")
        assertEquals("#FFD166", argbToHex(dark.lit()))
        assertEquals(dark.floating, onLampOf(dark.lit(), hexToArgb(dark.ink)!!, dark.floating))
    }

    @Test
    fun `a gold that a theme says is the one, made to stand out where it lies`() {
        val dark = themes.getValue("dark")
        assertEquals("#FFAA00", argbToHex(dark.lit(told = hexToArgb("#FFAA00"))))
        // Under dark ink on white the same is darker, of its hue.
        val white = 0xFFFFFFFF.toInt()
        val ink = 0xFF0E1A26.toInt()
        val there = lampOf(hexToArgb("#FFAA00"), emptyList(), 0, ink, white)
        assertTrue(argbToHex(there), contrast(there, laidOver(ink, TRACK, white)) >= 3.0)
        assertTrue(argbToHex(there), (there shr 16 and 0xFF) > (there shr 8 and 0xFF) && (there shr 8 and 0xFF) > (there and 0xFF))
    }

    @Test
    fun `a gold in a file that is no colour is what is wrong with the theme, and one that is stays as it is written`() {
        val dark = themes.getValue("dark")
        assertEquals("gold is not a colour", dark.copy(lamp = "gold").problem())
        assertEquals(null, dark.copy(lamp = "#FFAA00").problem())
        val written = json.decodeFromString<GlassTheme>("""{"id":"x","name":{"en":"X"},"dark":true,"wallpaper":"dark.webp","ink":"#FFFFFF","accent":"#00FF00","lamp":"#FFAA00"}""")
        assertEquals("#FFAA00", written.lamp)
        // Without it a file is as it was, and a theme that doesn't say one doesn't write it.
        assertEquals(null, dark.lamp)
        assertTrue(GlassJson.encodeToString(GlassTheme.serializer(), dark).let { "\"lamp\"" !in it })
    }

    @Test
    fun `a theme of greys has a gold all the same, and a cream only when there is nothing else`() {
        assertEquals("#E0A100", argbToHex(goldOf(listOf(0xFF3C3C40.toInt(), 0xFF808080.toInt()))))
        assertEquals("#FFE2A6", argbToHex(goldOf(listOf(0xFFFFE2A6.toInt(), 0xFF3C3C40.toInt()))))
        assertEquals("#FFC24A", argbToHex(goldOf(listOf(0xFFFFE2A6.toInt(), 0xFFFFC24A.toInt()))))
        // A blue theme has the colour of its own that is nearest.
        assertEquals("#D8436B", argbToHex(goldOf(listOf(0xFF0F62C8.toInt(), 0xFFD8436B.toInt()))))
    }
}
