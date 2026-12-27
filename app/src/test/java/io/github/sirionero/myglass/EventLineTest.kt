package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.LINE_SEEN
import io.github.sirionero.myglass.events.line
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.hexToArgb
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The line beside an event, in the colour of its calendar: seen on every glass, by 3 to 1, and with the hue it has there. */
class EventLineTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val themes = File("src/main/assets/themes").listFiles().orEmpty().filter { it.extension == "json" }
        .associate { it.nameWithoutExtension to json.decodeFromString<GlassTheme>(it.readText()) }

    /** The colours that a calendar app gives its calendars and events, as Android has them in DISPLAY_COLOR. */
    private val colours = listOf(
        "#D50000", "#E67C73", "#F4511E", "#F6BF26", "#33B679", "#0B8043", "#039BE5", "#3F51B5", "#7986CB", "#8E24AA", "#616161",
        "#FFFFFF", "#000000",
    ).map { hexToArgb(it)!! }

    private fun of(colour: Int?) = Event(1, 1, 0, 0, false, "Dentista", null, colour, null)

    /** The red, green and blue of a colour, by how much each is of the strongest: two colours of the same hue have them alike. */
    private fun parts(argb: Int): List<Double> {
        val parts = listOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF).map { it.toDouble() }
        val most = parts.max().coerceAtLeast(1.0)
        return parts.map { it / most }
    }

    @Test
    fun `on the glass of every theme and on a veil, light or dark, it stands out by 3 to 1`() {
        assertEquals(9, themes.size)
        val grounds = themes.mapValues { it.value.floating } + mapOf("light veil" to 0xFFE9ECEF.toInt(), "dark veil" to 0xFF1E2329.toInt())
        for ((name, ground) in grounds) for (colour in colours) {
            val line = of(colour).line(ground, 0)
            assertTrue("$name: ${argbToHex(colour)} is ${argbToHex(line)}", contrast(line, ground) >= LINE_SEEN)
            // A grey stays a grey, and a colour keeps its hue: its parts are in the same order.
            val before = parts(colour)
            val after = parts(line)
            assertEquals("$name: ${argbToHex(colour)} is ${argbToHex(line)}", before.indices.sortedBy { before[it] }, after.indices.sortedBy { after[it] })
        }
    }

    @Test
    fun `one that stands out already is as its calendar says, and one without a colour has the one it is given`() {
        val light = themes.getValue("light").floating
        val dark = themes.getValue("dark").floating
        assertEquals("#3F51B5", argbToHex(of(hexToArgb("#3F51B5")).line(light, 0)))
        assertEquals("#F6BF26", argbToHex(of(hexToArgb("#F6BF26")).line(dark, 0)))
        // A banana on white is darker, a blueberry on a night lighter: as the design has them, more or less.
        val banana = of(hexToArgb("#F6BF26")).line(light, 0)
        assertTrue(argbToHex(banana), contrast(banana, hexToArgb("#B68808")!!) < 1.15)
        val blueberry = of(hexToArgb("#3F51B5")).line(0xFF1E2329.toInt(), 0)
        assertTrue(argbToHex(blueberry), contrast(blueberry, hexToArgb("#5465C4")!!) < 1.25)
        // Android may give it without its alpha: it is the same colour.
        assertEquals(argbToHex(banana), argbToHex(of(0xF6BF26).line(light, 0)))
        assertEquals(0x12345678, of(null).line(light, 0x12345678))
    }
}
