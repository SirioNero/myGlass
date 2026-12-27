package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.LINE_SEEN
import io.github.sirionero.myglass.events.line
import io.github.sirionero.myglass.search.lineGround
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.laidOver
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

    /** The glass that what is found is read on, and the ink written on it: of every theme, and of a light and a dark veil of a Home. */
    private val glasses = themes.mapValues { (_, theme) -> theme.floating to hexToArgb(theme.ink)!! } +
        mapOf("light veil" to (0xFFE9ECEF.toInt() to 0xFF0E1A26.toInt()), "dark veil" to (0xFF1E2329.toInt() to 0xFFF6F8FA.toInt()))

    /** What the line of an event in the search is worked out against, on that glass: the ink as it is under a finger. */
    private fun ground(name: String) = glasses.getValue(name).let { (glass, ink) -> lineGround(ink, glass) }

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
    fun `on the glass of every theme and on a veil, light or dark, it stands out by 3 to 1, under a finger too`() {
        assertEquals(9, themes.size)
        for ((name, glassAndInk) in glasses) for (colour in colours) {
            val (glass, ink) = glassAndInk
            val line = of(colour).line(ground(name), 0)
            // Under a finger, under what Go opens, and on the glass alone.
            for (under in listOf(0.14f, 0.10f, 0.06f, 0f)) {
                val there = laidOver(ink, under, glass)
                assertTrue("$name, ${under * 100}% of the ink: ${argbToHex(colour)} is ${argbToHex(line)}", contrast(line, there) >= LINE_SEEN)
            }
            // A grey stays a grey, and a colour keeps its hue: its parts are in the same order.
            val before = parts(colour)
            val after = parts(line)
            assertEquals("$name: ${argbToHex(colour)} is ${argbToHex(line)}", before.indices.sortedBy { before[it] }, after.indices.sortedBy { after[it] })
        }
    }

    @Test
    fun `the ground is the ink as it is under a finger, over the glass`() {
        for ((name, glassAndInk) in glasses) {
            val (glass, ink) = glassAndInk
            assertEquals(name, argbToHex(laidOver(ink, 0.14f, glass)), argbToHex(ground(name)))
        }
    }

    @Test
    fun `one that stands out already is as its calendar says, and one without a colour has the one it is given`() {
        val light = ground("light")
        val dark = ground("dark")
        assertEquals("#3F51B5", argbToHex(of(hexToArgb("#3F51B5")).line(light, 0)))
        assertEquals("#F6BF26", argbToHex(of(hexToArgb("#F6BF26")).line(dark, 0)))
        // A banana on white is darker, a blueberry on a night veil, a graphite in Monokai and a tomato in the dark theme lighter: as
        // the art director has them, more or less, from the grounds of the photos (27 December 2026).
        for ((colour, name, seen) in listOf(
            Triple("#F6BF26", "light", "#A07707"), Triple("#3F51B5", "dark veil", "#7482CF"), Triple("#616161", "monokai", "#939393"),
            Triple("#D50000", "dark", "#FF6060"),
        )) {
            val line = of(hexToArgb(colour)).line(ground(name), 0)
            assertTrue("$colour on $name is ${argbToHex(line)}", contrast(line, hexToArgb(seen)!!) < 1.1)
        }
        // Android may give it without its alpha: it is the same colour.
        val banana = of(hexToArgb("#F6BF26")).line(light, 0)
        assertEquals(argbToHex(banana), argbToHex(of(0xF6BF26).line(light, 0)))
        assertEquals(0x12345678, of(null).line(light, 0x12345678))
    }
}
