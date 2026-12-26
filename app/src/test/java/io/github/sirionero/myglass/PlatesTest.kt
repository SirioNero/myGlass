package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.overPhoto
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.Plates
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.iconPlates
import io.github.sirionero.myglass.theme.toned
import io.github.sirionero.myglass.theme.turnedPlates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What the old icons lie on, which have an outline of their own: a plate of the colour of the theme, or its opposite. */
class PlatesTest {
    private val themes = File("src/main/assets/themes").listFiles().orEmpty()
        .filter { it.extension == "json" }
        .map { GlassJson.decodeFromString<GlassTheme>(it.readText()) }

    private fun theme(id: String) = themes.first { it.id == id }

    private fun argb(hex: String) = hexToArgb(hex)!!

    private fun Plates.hexes() = argbToHex(usual) to argbToHex(other)

    /** A drawing with so many points of each colour, and as many with nothing in them. */
    private fun drawing(vararg points: Pair<Int, Int>) = points.flatMap { (colour, count) -> List(count) { colour } }.let { (it + List(it.size) { 0 }).toIntArray() }

    @Test
    fun `every theme of myGlass has a plate of its own, and one for what is lost on it`() {
        val plates = mapOf(
            "light" to ("#FFFFFF" to "#383838"),
            "paper" to ("#FFFFFF" to "#383838"),
            "sunrise" to ("#FFFFFF" to "#383838"),
            "dune" to ("#FFFFFF" to "#443B2C"),
            "dark" to ("#3D4959" to "#FFFFFF"),
            "velvet" to ("#45305A" to "#FFFFFF"),
            "lagoon" to ("#1D4757" to "#FFFFFF"),
            "monokai" to ("#42433A" to "#FFFFFF"),
            "amber" to ("#28231B" to "#FFFFFF"),
        )
        assertEquals(plates, themes.associate { it.id to it.iconPlates.hexes() })
        // The light ones have the same: what lies on it is drawn once for the four of them.
        assertEquals(setOf("on #FFFFFF"), themes.filter { !it.dark }.map { it.iconPlates.first }.toSet())
    }

    @Test
    fun `over a photo that turns the Home the plate is nearly grey under a light theme, and white under a dark one`() {
        assertEquals("#43474C" to "#FFFFFF", theme("light").turnedPlates.hexes())
        assertEquals("#45454A" to "#FFFFFF", theme("paper").turnedPlates.hexes())
        assertEquals("#4C4743" to "#FFFFFF", theme("dune").turnedPlates.hexes())
        assertEquals("#47434C" to "#FFFFFF", theme("sunrise").turnedPlates.hexes())
        for (theme in themes) {
            val turned = theme.turnedPlates
            assertEquals(theme.id, theme.dark, turned.usual == WHITE)
            assertNotEquals("${theme.id}: turned, it has the other plates", theme.iconPlates, turned)
        }
    }

    @Test
    fun `over a photo the plate of a dark theme is nearly grey too, whatever its file says, and that of a light one is white`() {
        val plates = mapOf("dark" to "#43474C", "monokai" to "#4B4C43", "lagoon" to "#434A4C", "velvet" to "#48434C", "amber" to "#474747")
        for (theme in themes) {
            val there = theme.overPhoto()
            assertEquals(theme.id, (plates[theme.id] ?: "#FFFFFF") to theme.iconPlates.hexes().second, there.iconPlates.hexes())
            assertEquals(theme.id, there, there.overPhoto())
            // On its own wallpaper it has the one of its file.
            if (theme.dark) assertNotEquals(theme.id, theme.iconPlates, there.iconPlates) else assertEquals(theme.id, theme.iconPlates, there.iconPlates)
        }
        assertEquals("one that says none has it from its glass", "#43474C", theme("dark").copy(iconPlate = null).overPhoto().iconPlate)
        // With the light theme by day and the dark one by night over the same dark photo the old icons are the same pictures.
        assertEquals(theme("light").overPhoto().turnedPlates, theme("dark").overPhoto().iconPlates)
    }

    @Test
    fun `a theme that says nothing of it has a white plate if it is light, and else one of the hue of its glass`() {
        val dark = theme("dark").copy(iconPlate = null)
        assertEquals("#2E3643" to "#FFFFFF", dark.iconPlates.hexes())
        assertEquals("#383838" to "#FFFFFF", dark.copy(glass = GlassLook(tint = "#000000")).iconPlates.hexes())
        assertEquals("#383838" to "#FFFFFF", dark.copy(glass = GlassLook()).iconPlates.hexes())
        assertEquals("#FFFFFF" to "#2E3643", dark.copy(dark = false).iconPlates.hexes())
        // A light plate that a dark theme asks for has a dark one for what is lost on it. And a plate hides what is under it.
        assertEquals("#F0E4D0" to "#2E3643", dark.copy(iconPlate = "#80F0E4D0").iconPlates.hexes())
        assertEquals(0xFF, dark.copy(iconPlate = "#80F0E4D0").iconPlates.usual ushr 24)
        assertEquals("black is not a colour", dark.copy(iconPlate = "black").problem())
    }

    @Test
    fun `a drawing goes on the other plate when less than a quarter of it stands out from the usual one`() {
        val plates = theme("dark").iconPlates
        assertEquals("a white one", plates.usual, plates.under(drawing(WHITE to 100)))
        assertEquals("a black one", plates.other, plates.under(drawing(BLACK to 100)))
        assertEquals("a black one with a white part that is seen", plates.usual, plates.under(drawing(BLACK to 75, WHITE to 25)))
        assertEquals("and with one that is too small", plates.other, plates.under(drawing(BLACK to 76, WHITE to 24)))
        // Points that are hardly there, as those of a shadow, are of no account.
        assertEquals(plates.usual, plates.under(drawing(WHITE to 25, 0x7F000000 to 500)))
        assertEquals("nothing at all", plates.usual, plates.under(IntArray(64)))
        val light = theme("light").iconPlates
        assertEquals(light.usual, light.under(drawing(BLACK to 100)))
        assertEquals(light.other, light.under(drawing(WHITE to 100)))
        assertEquals("as yellow as a page is white", light.other, light.under(drawing(argb("#FFF3B0") to 100)))
    }

    @Test
    fun `on a white plate a few lines are enough for a pale drawing to be seen`() {
        for (theme in themes) for (plates in listOf(theme.iconPlates, theme.turnedPlates)) if (plates.usual == WHITE) {
            // A white card with a sign on it, and one that is paler still: with nothing dark in it, it would be a card on a dark tile.
            assertEquals(theme.id, WHITE, plates.under(drawing(WHITE to 94, argb("#F5B400") to 6)))
            assertEquals(theme.id, WHITE, plates.under(drawing(argb("#FFF59D") to 94, BLACK to 6)))
            assertEquals("${theme.id}: with less it is lost", plates.other, plates.under(drawing(WHITE to 95, BLACK to 5)))
        }
        // On a dark plate a few light lines are not: what is around them is dark on dark.
        assertEquals(WHITE, theme("light").turnedPlates.under(drawing(BLACK to 94, WHITE to 6)))
    }

    @Test
    fun `on a dark plate a colour is lighter than it by 2 to 1, or it goes on the white one`() {
        // The darker of the colours that Android suggests to apps: on the plate of these two they were at 1.4 to 1.9.
        val dull = listOf("#C62828", "#D32F2F", "#C2185B", "#1565C0", "#00796B", "#2E7D32", "#546E7A", "#795548", "#616161").map(::argb)
        for (plates in listOf(theme("dark").iconPlates, theme("dark").overPhoto().iconPlates, theme("light").turnedPlates)) for (colour in dull) {
            assertEquals(argbToHex(colour), WHITE, plates.under(drawing(colour to 100)))
            assertTrue(argbToHex(colour), contrast(colour, WHITE) > 4.5)
        }
        // The brighter ones stay, and so does a dark dial with a light ring and light hands, as the clock of Android has.
        for (theme in themes) for (plates in listOf(theme.iconPlates, theme.overPhoto().iconPlates, theme.turnedPlates)) if (plates.usual != WHITE) {
            for (colour in listOf("#388E3C", "#0288D1", "#E64A19", "#F57C00", "#03A9F4", "#BDBDBD")) {
                assertEquals("${theme.id}, $colour", plates.usual, plates.under(drawing(argb(colour) to 100)))
            }
            assertEquals(theme.id, plates.usual, plates.under(drawing(argb("#4A4A4A") to 69, argb("#E0E0E0") to 31)))
        }
        // On a white plate nothing changes: a pale card with a chip, as that of a SIM, is seen there as it always was.
        assertEquals(WHITE, theme("light").iconPlates.under(drawing(argb("#CFD8DC") to 60, argb("#FFB300") to 40)))
    }

    @Test
    fun `no drawing of one colour is lost on the plate it gets, in any theme and on any Home`() {
        val steps = 0..255 step 17
        for (theme in themes) for (plates in listOf(theme.iconPlates, theme.overPhoto().iconPlates, theme.turnedPlates)) {
            for (r in steps) for (g in steps) for (b in steps) {
                val colour = BLACK or (r shl 16) or (g shl 8) or b
                val plate = plates.under(intArrayOf(colour))
                val by = contrast(colour, plate)
                assertTrue("${theme.id}: ${argbToHex(colour)} stands out from its plate, ${argbToHex(plate)}, by $by", by >= if (plate == WHITE) 1.5 else 2.0)
                // And not as black does from a dark grey.
                assertTrue("${theme.id}: ${argbToHex(colour)} on ${argbToHex(plate)}", (contrast(colour, WHITE) < contrast(plate, WHITE)) == (plate != WHITE))
            }
        }
    }

    @Test
    fun `a colour keeps its hue, and is no stronger than it was`() {
        assertEquals("#2C3844", argbToHex(toned(argb("#0E1A26"), 0.22f, 0.22f)))
        assertEquals("#808080", argbToHex(toned(argb("#0E1A26"), 0.5f, 0f)))
        assertEquals("#383838", argbToHex(toned(WHITE, 0.22f, 0.22f)))
        assertEquals("#383838", argbToHex(toned(BLACK, 0.22f, 0.22f)))
        // Hardly a colour at all, it stays that. And the strongest there is at half its light is itself.
        assertEquals("#393838", argbToHex(toned(argb("#828080"), 0.22f, 0.22f)))
        assertEquals("#FF0000", argbToHex(toned(argb("#FF0000"), 0.5f, 1f)))
        assertEquals("#FFFFFF", argbToHex(toned(argb("#FF0000"), 1f, 1f)))
    }

    private companion object {
        const val WHITE = 0xFFFFFFFF.toInt()
        const val BLACK = 0xFF000000.toInt()
    }
}
