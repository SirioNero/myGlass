package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.PhotoLights
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconInk
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.Under
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The ground of the pages: a colour of the theme, over all but a hint of the wallpaper. A page has no pane
 * to make up for a wallpaper that is too dark or too bright, so what is written on the plane has to be read over any.
 * And the ink of what lies on the Home, where the wallpaper has turned it ([Theme.home]).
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
            val ink = hexToArgb(theme.ink)!!
            // The worst there can be behind it: all black behind a light one, all white behind a dark one, and the other way.
            for (wallpaper in listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt())) {
                val plane = over(drawn.plane.copy(alpha = 1f).toArgb(), wallpaper, GlassLook.PLANE)
                val text = contrast(ink, plane)
                assertTrue("${theme.id}: the text is at $text over a plane that is ${plane.toUInt().toString(16)}", text >= SMALL_TEXT)
                // With 66% of the ink, as it was, the dark theme over a bright photo is at 4.1.
                val soft = contrast(over(ink, plane, drawn.soft.alpha), plane)
                assertTrue("${theme.id}: what says less is at $soft over a plane that is ${plane.toUInt().toString(16)}", soft >= SMALL_TEXT)
            }
        }
    }

    @Test
    fun `a choice that is made can be read, and on a dark page it shines no more than the button of what there is to do`() {
        for (theme in themes) {
            val drawn = Theme(theme)
            val plane = drawn.plane.copy(alpha = 1f).toArgb()
            val picked = over(drawn.ink.toArgb(), plane, drawn.picked.alpha)
            val text = contrast(drawn.onInk.toArgb(), picked)
            assertTrue("${theme.id}: its text is at $text", text >= 7)
            val chosen = contrast(picked, plane)
            val button = contrast(drawn.accent.toArgb(), plane)
            assertTrue("${theme.id}: it is at $chosen over the page", chosen >= SMALL_TEXT)
            // As bright as the button it is less of a thing than that, which has a colour.
            if (theme.dark) assertTrue("${theme.id}: it is at $chosen over the page and the button at $button", chosen <= button * 1.1)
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
            val drawn = Theme(dark.copy(plane = null, glass = glass))
            assertTrue(!drawn.planeIsLight)
            assertEquals(GlassLook.PLANE, drawn.plane.alpha, 0.005f)
            for (wallpaper in listOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt())) {
                assertEquals(drawn.sheet, drawn.plane.copy(alpha = 1f))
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

    /** A dark photo, a light one, and how light each is in all. */
    private val night = 0.1f..0.35f
    private val day = 0.6f..0.9f

    @Test
    fun `as long as the names of the apps are of the side of the text the Home is drawn with the very same theme`() {
        for (theme in themes) {
            // Over the wallpaper it was drawn for, and over a photo of the same side.
            val same = if (theme.dark) Theme(theme, 0.2f, night) else Theme(theme, 0.75f, day)
            for (drawn in listOf(Theme(theme), Theme(theme, null, if (theme.dark) night else day), same)) {
                assertSame(theme.id, drawn, drawn.home)
                assertSame(theme.id, drawn, drawn.own)
                assertEquals(theme.id, null, drawn.veils)
                assertEquals(theme.id, Pane.READ, drawn.reads, 0f)
                assertEquals(theme.id, theme.glass, drawn.under(inked = true))
            }
        }
    }

    @Test
    fun `on a turned Home what lies on it has its ink, and what covers it that of the theme`() {
        for (theme in themes) {
            val drawn = if (theme.dark) Theme(theme, 0.75f, day) else Theme(theme, 0.2f, night)
            val home = drawn.home
            assertTrue(theme.id, home !== drawn)
            assertEquals(theme.id, drawn.onWallpaper, home.ink)
            assertEquals(theme.id, drawn.ink, home.sheet)
            assertEquals(theme.id, drawn.onWallpaper, home.onWallpaper)
            // The same on the wallpaper and on the glass: a title doesn't change colour with what is under it.
            assertEquals(theme.id, home.on(Under.Wallpaper), home.on(Under.Glass))
            // And the way back, for the icons of glass and for a page that is written in the list of the apps.
            assertSame(theme.id, drawn, home.own)
            assertSame(theme.id, home, home.home)
            assertEquals(theme.id, home.veils, drawn.veils)
            // A folder that opens is on as much glass as it was: where there is more to read there is no more of it.
            assertEquals(theme.id, home.look.glass.cover, home.reads, 0f)
            assertEquals(theme.id, home.look.glass, drawn.under(inked = true))
            assertEquals(theme.id, theme.glass, drawn.under(inked = false))
        }
    }

    @Test
    fun `where a photo is moved a theme is told in steps how light it is, and what lies there is as on the Home`() {
        /** A photo as the page has it, half as dark as this and half as bright as that. */
        fun told(photo: ClosedFloatingPointRange<Float>): ClosedFloatingPointRange<Float> {
            val pixels = IntArray(100) { (0xFF shl 24) or (0x010101 * ((if (it < 50) photo.start else photo.endInclusive) * 255).roundToInt()) }
            return PhotoLights(Size(10f, 10f), pixels, 10).lights(Rect(0f, 0f, 10f, 10f), 0f)
        }
        for (theme in themes) for (dark in 0..9) for (bright in dark..9) {
            val photo = dark / 9f..bright / 9f
            for (light in listOf(0f, 1f)) {
                val home = Theme(theme, light, photo).home
                val page = Theme(theme, light, told(photo)).home
                assertEquals("${theme.id} over $photo", home.iconPlates, page.iconPlates)
                assertEquals("${theme.id} over $photo", home.onWallpaper, page.onWallpaper)
                assertEquals("${theme.id} over $photo", home.icons.ink, page.icons.ink)
                assertEquals("${theme.id} over $photo", home.veils ?: -1f, page.veils ?: -1f, 0.051f)
            }
        }
    }

    @Test
    fun `an icon of glass that is drawn in the ink goes with a turned Home, and one in other colours keeps the glass they are for`() {
        for (theme in themes) for (ink in IconInk.entries) {
            val drawn = theme.copy(iconInk = ink).let { if (theme.dark) Theme(it, 0.75f, day) else Theme(it, 0.2f, night) }
            val home = drawn.home
            val icons = home.icons
            assertSame("${theme.id} in $ink", if (ink == IconInk.Ink) home else drawn, icons)
            // Where the Home isn't turned they are of the theme, whatever they are drawn in.
            assertSame("${theme.id} in $ink", drawn, drawn.icons)
            if (ink != IconInk.Ink) continue
            assertEquals(theme.id, drawn.onWallpaper, icons.iconInk("any"))
            assertEquals(theme.id, home.look.glass.tint, icons.small.tint)
            assertEquals(theme.id, home.ink.copy(alpha = GlassLook.QUIET), home.tile)
            // On that glass, and on its tile in the dock, the drawing is read as the names of the apps are.
            for (light in (if (theme.dark) day else night).run { listOf(start, endInclusive) }) {
                val photo = (light * 255).roundToInt().let { (0xFF shl 24) or (it shl 16) or (it shl 8) or it }
                val glass = over(drawn.ink.toArgb(), photo, home.look.glass.cover)
                for (under in listOf(glass, over(home.ink.toArgb(), glass, GlassLook.QUIET))) {
                    val seen = contrast(home.ink.toArgb(), under)
                    assertTrue("${theme.id}: at $seen over $light", seen >= ACCENT)
                }
            }
        }
    }

    @Test
    fun `an icon that has no glass of its own on a pane lies on a hint of the ink, and on a veil on what its drawing was made for`() {
        for (theme in themes) {
            val drawn = if (theme.dark) Theme(theme, 0.75f, day) else Theme(theme, 0.2f, night)
            assertEquals(theme.id, drawn.ink.copy(alpha = GlassLook.QUIET), drawn.tile)
            // On a dark veil a light one covers as the glass of an icon does, and shines no more than it. On a light one it is all there.
            val covers = if (theme.dark) 1f else maxOf(theme.glass.cover, Pane.READ)
            assertEquals(theme.id, drawn.sheet.copy(alpha = covers), drawn.plate)
            // One drawn in the ink is drawn in that of the veil there, and lies on a hint of it as everywhere.
            assertEquals(theme.id, if (theme.iconInk == IconInk.Ink) drawn.home.ink.copy(alpha = GlassLook.QUIET) else drawn.plate, drawn.home.tile)
            // The drawings, in the colours that glass icons have in that theme, are seen there: more than on the veil itself.
            val inks = if (theme.iconInk == IconInk.Palette) theme.palette else listOf(theme.accent)
            if (theme.icons == IconLook.Glass && theme.iconInk != IconInk.Ink) for (ink in inks) for (light in (if (theme.dark) day else night).run { listOf(start, endInclusive) }) {
                val photo = (light * 255).roundToInt().let { (0xFF shl 24) or (it shl 16) or (it shl 8) or it }
                val veil = over(drawn.ink.toArgb(), photo, drawn.veils!!)
                val seen = contrast(hexToArgb(ink)!!, over(drawn.sheet.toArgb(), veil, covers))
                assertTrue("${theme.id}: a drawing in $ink is at $seen on its tile", seen >= ACCENT)
            }
        }
    }

    @Test
    fun `the slider of the transparency moves the veil too, and what is to be read keeps the least it needs`() {
        val light = themes.first { it.id == "light" }
        val plain = Theme(light, 0.2f, night).home
        val thin = Theme(light, 0.2f, night, clear = 0.8f).home
        val thick = Theme(light, 0.2f, night, clear = 0.2f).home
        assertEquals(0.3f, plain.veils!!, 0f)
        assertTrue("${thin.veils}", thin.veils!! < 0.3f)
        assertTrue("${thick.veils}", thick.veils!! > 0.5f)
        assertEquals(0.3f, thin.reads, 0f)
        assertEquals(thick.veils, thick.reads, 0f)
        // At its ends, a sheet and no glass at all.
        assertEquals(GlassLook.PLANE, Theme(light, 0.2f, night, clear = 0f).veils!!, 0.001f)
        assertEquals(0f, Theme(light, 0.2f, night, clear = 1f).veils!!, 0.001f)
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

        /** What the accent of a theme needs to be seen on its glass ([io.github.sirionero.myglass.glass.clearOver]), and so the drawings of its icons. */
        const val ACCENT = 2.1
    }
}
