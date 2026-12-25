package io.github.sirionero.myglass

import androidx.compose.ui.graphics.toArgb
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.Under
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The ground of the pages: the colour of the glass of a theme, over all but a hint of the wallpaper. A page has no pane
 * to make up for a wallpaper that is too dark or too bright, so what is written on the plane has to be read over any.
 */
class PlaneTest {
    private val themes = File("src/main/assets/themes").listFiles().orEmpty()
        .filter { it.extension == "json" }
        .map { GlassJson.decodeFromString<GlassTheme>(it.readText()) }

    /** One colour over another, covering so much of it: as the screen mixes them, each of red, green and blue by itself. */
    private fun over(top: Int, under: Int, cover: Float): Int {
        fun part(shift: Int) = ((top shr shift and 0xFF) * cover + (under shr shift and 0xFF) * (1 - cover)).roundToInt()
        return (0xFF shl 24) or (part(16) shl 16) or (part(8) shl 8) or part(0)
    }

    /** How much two colours stand out from each other, as WCAG counts it: from 1 to 21. */
    private fun contrast(one: Int, other: Int): Double {
        fun light(argb: Int): Double {
            fun linear(shift: Int): Double {
                val v = (argb shr shift and 0xFF) / 255.0
                return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
        }
        val a = light(one) + 0.05
        val b = light(other) + 0.05
        return maxOf(a, b) / minOf(a, b)
    }

    @Test
    fun `on the plane of every theme the text can be read, and what says less too, whatever the wallpaper`() {
        assertTrue(themes.size >= 9)
        for (theme in themes) {
            val drawn = Theme(theme)
            assertEquals(theme.id, GlassLook.PLANE, drawn.plane.alpha, 0.005f)
            val tint = hexToArgb(theme.glass.tint)!!
            val ink = hexToArgb(theme.ink)!!
            // The worst there can be behind it: all black behind a light one, all white behind a dark one, and the other way.
            for (wallpaper in listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt())) {
                val plane = over(tint, wallpaper, GlassLook.PLANE)
                val text = contrast(ink, plane)
                assertTrue("${theme.id}: the text is at $text over a plane that is ${plane.toUInt().toString(16)}", text >= SMALL_TEXT)
                // With 66% of the ink, as it was, the dark theme over a bright photo is at 4.1.
                val soft = contrast(over(ink, plane, drawn.soft.alpha), plane)
                assertTrue("${theme.id}: what says less is at $soft over a plane that is ${plane.toUInt().toString(16)}", soft >= SMALL_TEXT)
            }
        }
    }

    @Test
    fun `what Android draws over the plane of a light theme is dark, and over that of a dark one light`() {
        for (theme in themes) assertEquals(theme.id, !theme.dark, Theme(theme).planeIsLight)
    }

    @Test
    fun `a dark theme with white glass, as one that says nothing of its glass has it, has a dark plane that its text is read on`() {
        val dark = themes.first { it.id == "monokai" }
        for (glass in listOf(GlassLook(), GlassLook(tint = "#FFFFFF", cover = 0.12f))) {
            val drawn = Theme(dark.copy(glass = glass))
            assertTrue(!drawn.planeIsLight)
            assertEquals(GlassLook.PLANE, drawn.plane.alpha, 0.005f)
            for (wallpaper in listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt())) {
                val plane = over(drawn.sheet.toArgb(), wallpaper, GlassLook.PLANE)
                val text = contrast(hexToArgb(dark.ink)!!, plane)
                assertTrue("the text is at $text over a plane that is ${plane.toUInt().toString(16)}", text >= SMALL_TEXT)
                val soft = contrast(over(drawn.ink.toArgb(), plane, drawn.soft.alpha), plane)
                assertTrue("what says less is at $soft", soft >= SMALL_TEXT)
            }
        }
        // And a light one with dark glass a light one.
        assertTrue(Theme(themes.first { it.id == "light" }.copy(glass = GlassLook(tint = "#101010"))).planeIsLight)
    }

    @Test
    fun `on a plane and on a pane the titles are in the colour of the text, on the wallpaper in the one that is read there`() {
        val light = themes.first { it.id == "light" }
        // A dark photo behind a light theme: the names of the apps are white, and so is a title written on the wallpaper.
        val drawn = Theme(light, wallpaperLight = 0.1f)
        assertEquals(drawn.onWallpaper, drawn.on(Under.Wallpaper))
        assertTrue(drawn.on(Under.Wallpaper) != drawn.ink)
        assertEquals(drawn.ink, drawn.on(Under.Plane))
        assertEquals(drawn.ink, drawn.on(Under.Glass))
        assertEquals(drawn.soft, drawn.softOn(Under.Plane))
    }

    private companion object {
        /** What small text needs to be read, as WCAG counts it. */
        const val SMALL_TEXT = 4.5
    }
}
