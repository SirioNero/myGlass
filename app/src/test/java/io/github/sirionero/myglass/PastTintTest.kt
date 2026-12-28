package io.github.sirionero.myglass

import androidx.compose.ui.graphics.toArgb
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.PAST_GROUND
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.laidOver
import io.github.sirionero.myglass.ui.pastOf
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The orange of what is over, among the events found: worked out once for a theme, read on the capsule over the card that Go opens. */
class PastTintTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val themes = File("src/main/assets/themes").listFiles().orEmpty().filter { it.extension == "json" }
        .associate { it.nameWithoutExtension to json.decodeFromString<GlassTheme>(it.readText()) }
    private val night = 0.1f..0.35f
    private val day = 0.6f..0.9f

    private fun hex(text: String) = hexToArgb(text)!!

    /** Its word on the capsule, which is of it at 16% over the card. */
    private fun read(colour: Int, ground: Int) = contrast(colour, laidOver(colour, PAST_GROUND, ground))

    @Test
    fun `zz print`() {
        val grounds = listOf("#3A3B3E", "#E9ECF0", "#3A414B", "#EFEFEE", "#000000", "#F1F1F2")
        val out = grounds.joinToString(" ") { g -> val p = pastOf(null, hex(g)); "$g->${argbToHex(p)}(${"%.3f".format(read(p, hex(g)))})" }
        val themesOut = themes.entries.sortedBy { it.key }.joinToString(" ") { (name, theme) ->
            val drawn = Theme(theme)
            val card = laidOver(drawn.ink.toArgb(), drawn.marked.alpha, drawn.foundOn.toArgb())
            "$name:${argbToHex(drawn.past.toArgb())}@${argbToHex(card)}(${"%.3f".format(read(drawn.past.toArgb(), card))})"
        }
        assertEquals("", "$out || $themesOut")
    }

    @Test
    fun `an orange, lighter on a dark card and darker on a light one, until its word is read by 4 and a half to 1`() {
        // The cards that Go opens, as they were measured on the themes: Chiaro on a photo, Chiaro, Scuro, Carta.
        val measured = mapOf("#3A3B3E" to "#FFB16E", "#E9ECF0" to "#944500", "#3A414B" to "#FFBE85", "#EFEFEE" to "#964600")
        for ((ground, orange) in measured) {
            val past = pastOf(null, hex(ground))
            assertTrue("$ground: ${argbToHex(past)}", read(past, hex(ground)) >= 4.5)
            // One step of 0.005 more or less than the drawing: where it starts counts them a little apart.
            assertTrue("$ground: ${argbToHex(past)} and not $orange", (0..2).all { channel -> Math.abs((past shr 8 * channel and 0xFF) - (hex(orange) shr 8 * channel and 0xFF)) <= 3 })
        }
        // Where it is read as it is, as on black, it stays that orange.
        assertEquals("#FF871F", argbToHex(pastOf(null, hex("#000000"))))
    }

    @Test
    fun `the colour that the file of a theme says, of its hue, as light or dark as it has to be`() {
        assertEquals("#FFC266", argbToHex(Theme(themes.getValue("dark").copy(past = "#FFC266")).past.toArgb()))
        // Too dark to be read there: the same hue, lighter.
        val gold = Theme(themes.getValue("dark").copy(past = "#FFAA00")).past.toArgb()
        assertTrue(argbToHex(gold), (gold shr 8 and 0xFF) > 0xAA)
        val red = pastOf(hex("#FF3B30"), hex("#F1F1F2"))
        assertTrue(argbToHex(red), read(red, hex("#F1F1F2")) >= 4.5)
        assertTrue(argbToHex(red), (red shr 16 and 0xFF) > 3 * (red shr 8 and 0xFF))
        assertNull(themes.getValue("light").copy(past = "#FF871F").problem())
        assertEquals("orange is not a colour", themes.getValue("light").copy(past = "orange").problem())
    }

    @Test
    fun `every theme reads it on the card that Go opens, on its own glass and on the veil of a Home over a photo`() {
        assertEquals(9, themes.size)
        for ((name, theme) in themes) {
            for (drawn in listOf(Theme(theme), Theme(theme, 0.75f, day), Theme(theme, 0.2f, night), Theme(theme, 0.2f, night).home, Theme(theme, 0.75f, day).home)) {
                val card = laidOver(drawn.ink.toArgb(), drawn.marked.alpha, drawn.foundOn.toArgb())
                val past = drawn.past.toArgb()
                assertTrue("$name: ${argbToHex(past)} on ${argbToHex(card)}", read(past, card) >= 4.5)
                // On the pane, where the card is not lit, it is read all the more.
                assertTrue("$name: ${argbToHex(past)} on ${argbToHex(drawn.foundOn.toArgb())}", read(past, drawn.foundOn.toArgb()) >= 4.5)
            }
        }
    }
}
