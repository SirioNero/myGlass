package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.overPhoto
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.OwnPlates
import io.github.sirionero.myglass.theme.Plate
import io.github.sirionero.myglass.theme.Plates
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.iconPlates
import io.github.sirionero.myglass.theme.luminance
import io.github.sirionero.myglass.theme.ownPlates
import io.github.sirionero.myglass.theme.plateOf
import io.github.sirionero.myglass.theme.toned
import io.github.sirionero.myglass.theme.turnedPlates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** What the old icons lie on, which have an outline of their own: a plate of the colour of the theme, or its opposite. */
class PlatesTest {
    private val themes = File("src/main/assets/themes").listFiles().orEmpty()
        .filter { it.extension == "json" }
        .map { GlassJson.decodeFromString<GlassTheme>(it.readText()) }

    private fun theme(id: String) = themes.first { it.id == id }

    private fun argb(hex: String) = hexToArgb(hex)!!

    private fun Plates.hexes() = argbToHex(usual) to argbToHex(other)

    private fun OwnPlates.hexes() = argbToHex(light) to argbToHex(dark)

    /** A drawing with so many points of each colour, and as many with nothing in them. */
    private fun drawing(vararg points: Pair<Int, Int>) = points.flatMap { (colour, count) -> List(count) { colour } }.let { (it + List(it.size) { 0 }).toIntArray() }

    @Test
    fun `every theme of myGlass has plates by its side, and says none in its file`() {
        val plates = mapOf(
            "light" to ("#FFFFFF" to "#383838"),
            "paper" to ("#FFFFFF" to "#383838"),
            "sunrise" to ("#FFFFFF" to "#383838"),
            "dune" to ("#FFFFFF" to "#443B2C"),
            "dark" to ("#2E3643" to "#FFFFFF"),
            "velvet" to ("#392C44" to "#FFFFFF"),
            "lagoon" to ("#2C3E44" to "#FFFFFF"),
            "monokai" to ("#3B3C34" to "#FFFFFF"),
            "amber" to ("#383838" to "#FFFFFF"),
        )
        assertEquals(plates, themes.associate { it.id to it.iconPlates.hexes() })
        assertEquals(emptyList<String>(), themes.mapNotNull { it.iconPlate })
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
    fun `an old icon has two plates of its own, of the colour of its drawing, and neither is white`() {
        val plates = mapOf("#2196F3" to ("#DDE9F4" to "#254056"), "#F44336" to ("#F4DEDD" to "#562825"), "#4CAF50" to ("#DFF1E0" to "#255527"), "#FFC107" to ("#F4EEDD" to "#564925"))
        for ((colour, two) in plates) assertEquals(colour, two, ownPlates(drawing(argb(colour) to 100)).hexes())
        // A drawing with a few colours near each other in hue has their mean: a sky with its navy is blue.
        assertEquals("#DDE7F4" to "#253C56", ownPlates(drawing(argb("#2196F3") to 50, argb("#1A237E") to 50)).hexes())
        // So has a red from both sides of where the hues begin again.
        assertEquals("#F4DEDD", argbToHex(ownPlates(drawing(argb("#FF1744") to 50, argb("#FF3D00") to 50)).light))
    }

    @Test
    fun `a drawing with no colour, a speck of one, or three as much as each other has grey plates`() {
        val grey = "#EDEDED" to "#424242"
        assertEquals("black, white and greys", grey, ownPlates(drawing(BLACK to 40, WHITE to 30, argb("#9E9E9E") to 30)).hexes())
        assertEquals("nothing at all", grey, ownPlates(IntArray(64)).hexes())
        assertEquals("a red point on a grey drawing", grey, ownPlates(drawing(argb("#757575") to 97, argb("#F44336") to 3)).hexes())
        assertEquals("with a little more it is red", "#F4DEDD" to "#562825", ownPlates(drawing(argb("#757575") to 96, argb("#F44336") to 4)).hexes())
        assertEquals("three colours", grey, ownPlates(drawing(argb("#F44336") to 34, argb("#4CAF50") to 33, argb("#2196F3") to 33)).hexes())
        assertEquals("one of them wins", "#DDE9F4" to "#254056", ownPlates(drawing(argb("#F44336") to 25, argb("#4CAF50") to 25, argb("#2196F3") to 50)).hexes())
        // Nearly white, nearly black, or hardly a colour: none of them is one.
        assertEquals(grey, ownPlates(drawing(argb("#FFF3F3") to 50, argb("#1A0505") to 25, argb("#8C7A7A") to 25)).hexes())
    }

    @Test
    fun `the theme says only which of its two plates an icon tries first`() {
        for (theme in themes) for (plates in listOf(theme.iconPlates, theme.overPhoto().iconPlates, theme.turnedPlates)) {
            val blue = plates.under(drawing(argb("#2196F3") to 100))
            assertEquals(theme.id, Plate(if (plates.light) argb("#DDE9F4") else argb("#254056"), plates.light), blue)
            assertEquals("${theme.id}: a black one is on the light one", Plate(argb("#EDEDED"), true), plates.under(drawing(BLACK to 100)))
            assertEquals("${theme.id}: a white one is on the dark one", Plate(argb("#424242"), false), plates.under(drawing(WHITE to 100)))
            assertEquals("${theme.id}: a yellow one is lost on its pale yellow", Plate(argb("#564925"), false), plates.under(drawing(argb("#FFC107") to 100)))
        }
        assertTrue(theme("light").iconPlates.light)
        assertFalse(theme("dark").iconPlates.light)
        assertFalse(theme("light").turnedPlates.light)
        assertTrue(theme("dark").turnedPlates.light)
        assertFalse(theme("dark").overPhoto().iconPlates.light)
    }

    @Test
    fun `on a light plate a few dark lines are enough, on a dark one it takes a quarter of light ones`() {
        // A white card with a sign on it: by the sign it is on its light plate, of the colour of the sign. With grey lines, grey.
        assertEquals(Plate(argb("#F4E8DD"), true), plateOf(drawing(WHITE to 94, argb("#F57C00") to 6), light = true))
        assertEquals(Plate(argb("#EDEDED"), true), plateOf(drawing(WHITE to 94, argb("#616161") to 6), light = true))
        assertEquals("with less it is lost there", Plate(argb("#424242"), false), plateOf(drawing(WHITE to 95, BLACK to 5), light = true))
        // A dark dial with a light ring and light hands, as the clock of Android has, stays on a dark plate; with a little less light, it doesn't.
        assertEquals(Plate(argb("#424242"), false), plateOf(drawing(argb("#303030") to 75, argb("#E0E0E0") to 25), light = false))
        assertEquals(Plate(argb("#EDEDED"), true), plateOf(drawing(argb("#303030") to 76, argb("#E0E0E0") to 24), light = false))
        // On a dark plate only what is lighter counts: black is at nearly 2 to 1 from a dark grey.
        assertEquals(Plate(argb("#EDEDED"), true), plateOf(drawing(BLACK to 100), light = false))
        // Points that are hardly there, as those of a shadow, are of no account.
        assertEquals(Plate(argb("#424242"), false), plateOf(drawing(WHITE to 25, 0x7F000000 to 500), light = false))
        assertEquals("nothing at all is on the one it tries first", Plate(argb("#424242"), false), plateOf(IntArray(64), light = false))
    }

    @Test
    fun `whatever an icon is drawn with, it stands out from the plate it gets, which is never white`() {
        val chance = Random(5)
        val steps = 0..255 step 17
        val colours = steps.flatMap { r -> steps.flatMap { g -> steps.map { b -> BLACK or (r shl 16) or (g shl 8) or b } } }
        val drawings = colours.map { drawing(it to 1) } + List(3000) {
            drawing(*Array(1 + chance.nextInt(3)) { colours.random(chance) to 1 + chance.nextInt(40) })
        }
        for (pixels in drawings) for (light in listOf(true, false)) {
            val plate = plateOf(pixels, light)
            val asked = pixels.filter { it != 0 }.distinct().joinToString { argbToHex(it) } + " on ${argbToHex(plate.colour)}"
            assertNotEquals(asked, WHITE, plate.colour)
            assertEquals(asked, plate.light, luminance(plate.colour) > 0.5f)
            val drawn = pixels.filter { it ushr 24 >= 0x80 }
            val apart = drawn.count { contrast(it, plate.colour) >= (if (plate.light) 1.5 else 2.0) && (luminance(it) < luminance(plate.colour)) == plate.light }
            assertTrue(asked, apart >= drawn.size * if (plate.light) 0.06 else 0.25)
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
