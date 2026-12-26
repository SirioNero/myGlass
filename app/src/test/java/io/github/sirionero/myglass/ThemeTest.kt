package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.luminance
import io.github.sirionero.myglass.theme.tuned
import io.github.sirionero.myglass.theme.writingOn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.pow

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
    fun `the themes are complete`() {
        assertTrue(themes.map { it.id }.containsAll(listOf("light", "dark", "monokai")))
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
    fun `what is there to be read on is of the colour of the glass, or of one that the text is read on`() {
        for (theme in themes) assertEquals(theme.id, theme.glass.tint, argbToHex(theme.sheet))
        fun of(ink: String, glass: GlassLook) = argbToHex(themes.first().copy(ink = ink, glass = glass).sheet)
        // A dark theme that says nothing of its glass, which is white then, or says that it is white and hardly there.
        assertEquals("#14181D", of("#F8F8F2", GlassLook()))
        assertEquals("#14181D", of("#FFFFFF", GlassLook(tint = "#FFFFFF", cover = 0.12f)))
        // The same in a mirror, and a text halfway on a glass halfway: the one it stands out from more.
        assertEquals("#FFFFFF", of("#101820", GlassLook(tint = "#101010")))
        assertEquals("#14181D", of("#9A9A9A", GlassLook(tint = "#808080")))
        assertEquals("#FFFFFF", of("#606060", GlassLook(tint = "#808080")))
        // A light theme that says nothing of its glass has white glass, and keeps it.
        assertEquals("#FFFFFF", of("#101820", GlassLook()))
    }

    @Test
    fun `a page lies on the colour that its theme gives it, if the text is read there, and else on that of the glass`() {
        val theme = themes.first { it.id == "monokai" }
        assertEquals("#1B1C17", argbToHex(theme.page))
        // The glass, and so a menu, keeps its own.
        assertEquals("#3A3B33", argbToHex(theme.sheet))
        for (none in listOf(null, "", "black", "#FFFFFF", "#8A8B83")) assertEquals("$none", theme.sheet, theme.copy(plane = none).page)
        // Somebody who shares a theme is told of a colour that is none; one that nothing can be read on is no mistake of the file.
        assertEquals("black is not a colour", theme.copy(plane = "black").problem())
        assertNull(theme.copy(plane = "#FFFFFF").problem())
        // A theme that was made before it could say so reads, and is written, as it was.
        val before = theme.copy(plane = null)
        assertTrue("plane" !in GlassJson.encodeToString(before))
        assertEquals(before, GlassJson.decodeFromString<GlassTheme>(GlassJson.encodeToString(before)))
        assertEquals(theme, GlassJson.decodeFromString<GlassTheme>(GlassJson.encodeToString(theme)))
    }

    @Test
    fun `writing on a colour of any palette is the one of the two that is read better there`() {
        fun light(argb: Int) = listOf(16, 8, 0).map { (argb shr it and 0xFF) / 255.0 }
            .map { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
            .let { (r, g, b) -> 0.2126 * r + 0.7152 * g + 0.0722 * b } + 0.05
        val colours = themes.flatMap { it.palette + it.accent }.distinct()
        assertTrue(colours.size > 40)
        for (colour in colours) {
            val under = light(hexToArgb(colour)!!)
            val (dark, white) = listOf("#14181D", "#FFFFFF").map { light(hexToArgb(it)!!) }.map { maxOf(it, under) / minOf(it, under) }
            assertEquals("$colour: $dark, $white", if (dark > white) "#14181D" else "#FFFFFF", argbToHex(writingOn(hexToArgb(colour)!!)))
            // The least of them all is a rose in the middle, 4.26 with white.
            assertTrue("$colour: $dark, $white", maxOf(dark, white) >= 4.2)
        }
        // A coral that isn't bright, and still white is lost on it; and the ends.
        for ((colour, writing) in listOf("#FF6F4A" to "#14181D", "#0F62C8" to "#FFFFFF", "#FFFFFF" to "#14181D", "#000000" to "#FFFFFF")) {
            assertEquals(colour, writing, argbToHex(writingOn(hexToArgb(colour)!!)))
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
    fun `an accent that the user has chosen is theirs on a turned Home too`() {
        val light = themes.first { it.id == "light" }
        assertNotNull(light.turnedAccent)
        assertEquals(light.turnedAccent, light.tuned(Tuning(clear = 0.2f)).turnedAccent)
        assertEquals(light.turnedAccent, light.tuned(Tuning(clear = 0.2f, accent = "what is this")).turnedAccent)
        assertNull(light.tuned(Tuning(accent = "#FF6F4A")).turnedAccent)
        assertEquals("azure is not a colour", light.copy(turnedAccent = "azure").problem())
    }

    @Test
    fun `sliders at the ends go from opaque to clear`() {
        for (theme in themes) {
            assertEquals(maxOf(GlassLook.PLANE, theme.glass.cover), theme.tuned(Tuning(clear = 0f)).glass.cover, 0.0001f)
            assertEquals(0f, theme.tuned(Tuning(clear = 1f)).glass.cover, 0.0001f)
            assertEquals(0f, theme.tuned(Tuning(relief = 0f)).glass.relief, 0.0001f)
        }
    }

    @Test
    fun `the themes of myGlass are sheets of glass, and so is one that says nothing of its glass`() {
        for (glass in themes.map { it.glass } + GlassLook()) {
            assertTrue("$glass", glass.relief < GlassLook.DEEP / 2)
            assertTrue("$glass", glass.outline in 0f..1f)
        }
    }

    @Test
    fun `the slider of the relief makes a deep pane of any of them, step by step`() {
        for (theme in themes) {
            val steps = (0..10).map { theme.tuned(Tuning(relief = it / 10f)).glass }
            assertTrue(theme.id, steps.last().relief >= GlassLook.DEEP)
            for ((less, more) in steps.zipWithNext()) {
                assertTrue(theme.id, less.relief <= more.relief && less.rim <= more.rim && less.bend <= more.bend)
            }
            // A flat sheet, which all of them are more or less, is told from the next step up.
            assertTrue(theme.id, steps[6].relief - steps[5].relief > 0.2f)
            // How much of the thread of light there is all around is the theme's, wherever the slider is.
            for (step in steps) assertEquals(theme.id, theme.glass.outline, step.outline, 0f)
        }
    }
}
