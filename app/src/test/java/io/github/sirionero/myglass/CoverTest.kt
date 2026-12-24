package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.glass.clearOver
import io.github.sirionero.myglass.glass.contrast
import io.github.sirionero.myglass.glass.lights
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.tuned
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class CoverTest {
    private val themes = File("src/main/assets/themes").listFiles().orEmpty()
        .filter { it.extension == "json" }
        .map { GlassJson.decodeFromString<GlassTheme>(it.readText()) }

    private fun theme(id: String) = themes.first { it.id == id }

    /** With a photo behind that theme. */
    private fun photo(id: String) = Settings(photoOf = mapOf(id to "a.jpg"))

    /** From how dark to how bright, every picture there can be. */
    private val pictures = (0..10).flatMap { from -> (from..10).map { to -> from / 10f..to / 10f } }

    /** The wallpapers the themes were drawn with, as [lights] reads the copy of each that the glass has on a screen of 1080 by 2400. */
    private val drawnWith = mapOf(
        "amber" to 0f..0.052f,
        "dark" to 0.078f..0.215f,
        "dune" to 0.570f..0.874f,
        "lagoon" to 0.051f..0.411f,
        "light" to 0.691f..0.955f,
        "monokai" to 0.119f..0.538f,
        "paper" to 0.903f..0.974f,
        "sunrise" to 0.625f..0.890f,
        "velvet" to 0.150f..0.379f,
    )

    private fun linear(v: Double) = if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    private fun channels(hex: String) = hexToArgb(hex)!!.let { argb -> listOf(16, 8, 0).map { (argb shr it and 0xFF) / 255.0 } }
    private fun luminance(c: List<Double>) = 0.2126 * linear(c[0]) + 0.7152 * linear(c[1]) + 0.0722 * linear(c[2])

    /** The light that the glass of a theme gives with a grey behind it, mixed as the shader does. */
    private fun GlassTheme.lightOver(behind: Float): Double = luminance(channels(glass.tint).map { behind + (it - behind) * glass.cover })

    /** What WCAG says of a colour on the glass of a theme with a grey behind it. */
    private fun GlassTheme.stands(colour: String, behind: Float): Double {
        val pane = lightOver(behind)
        val writing = luminance(channels(colour))
        return (max(pane, writing) + 0.05) / (min(pane, writing) + 0.05)
    }

    /** How bright that glass is, as the grey that gives as much light, for each 1 of what its colour alone would be. */
    private fun GlassTheme.keeps(behind: Float): Double {
        fun grey(light: Double) = if (light <= 0.0031308) light * 12.92 else 1.055 * light.pow(1 / 2.4) - 0.055
        return grey(lightOver(behind)) / grey(luminance(channels(glass.tint)))
    }

    private fun GlassTheme.canBeRead(over: ClosedFloatingPointRange<Float>) =
        listOf(over.start, over.endInclusive).all { stands(ink, it) >= 4.4 && stands(accent, it) >= 2.0 }

    @Test
    fun `a theme with the wallpaper it was drawn with is as it was drawn`() {
        assertTrue(themes.size >= drawnWith.size)
        for (theme in themes) for (picture in pictures) assertSame(theme.id, theme, Settings().readable(theme, picture))
    }

    @Test
    fun `a photo as dark and as bright as that wallpaper leaves the theme as it was drawn too`() {
        for ((id, picture) in drawnWith) assertSame(id, theme(id), photo(id).readable(theme(id), picture))
    }

    @Test
    fun `over a dark photo the glass of a light theme covers until it is a light glass again, and no more`() {
        val picture = 0.08f..0.35f
        for (id in listOf("light", "dune", "sunrise", "paper")) {
            val drawn = theme(id)
            val seen = photo(id).readable(drawn, picture)
            assertFalse("$id can be read as it was drawn", drawn.canBeRead(picture))
            assertTrue("$id covers by ${seen.glass.cover}", seen.glass.cover in 0.75f..0.82f)
            assertTrue("$id can't be read", seen.canBeRead(picture))
            // It could be read with less, and there it was the grey of milk in water: now it is four fifths as bright as its colour.
            assertTrue("$id keeps ${seen.keeps(picture.start)}", seen.keeps(picture.start) >= 0.79)
            val less = drawn.tuned(Tuning(clear = drawn.clearOver(picture) + 0.04f))
            assertTrue("$id would be light with less: ${less.glass.cover}", less.keeps(picture.start) < 0.8)
            assertEquals(id, drawn.copy(glass = drawn.glass.copy(cover = seen.glass.cover, rim = seen.glass.rim)), seen)
        }
    }

    @Test
    fun `the less dark a photo is, the less a light glass has to make up`() {
        for (id in listOf("light", "dune", "sunrise", "paper")) {
            val drawn = theme(id)
            val covers = (5..60 step 5).map { photo(id).readable(drawn, it / 100f..0.9f).glass.cover }
            for ((darker, lighter) in covers.zipWithNext()) assertTrue("$id: $covers", lighter <= darker + 0.0001f)
            // Over one that is dark all of it stays light, and over one that isn't dark it has only to be read.
            for (start in listOf(0.05f, 0.12f, 0.2f)) assertTrue("$id over $start", photo(id).readable(drawn, start..0.9f).keeps(start) >= 0.79)
            val read = drawn.copy(glass = drawn.glass.copy(tint = "#FFFFFF"), ink = "#000000", accent = "#000000")
            assertSame(id, read, photo(id).readable(read, 0.5f..0.9f))
        }
    }

    @Test
    fun `over a bright photo so does the glass of a dark theme`() {
        for (id in listOf("dark", "lagoon", "monokai")) check(id, 0.7f..0.95f, 0.6f..0.75f)
        // Nothing makes it darker than black does.
        assertEquals(theme("amber").glass.cover, photo("amber").readable(theme("amber"), 0.7f..0.95f).glass.cover, 0.04f)
    }

    private fun check(id: String, picture: ClosedFloatingPointRange<Float>, cover: ClosedFloatingPointRange<Float>) {
        val drawn = theme(id)
        val seen = photo(id).readable(drawn, picture)
        assertFalse("$id can be read as it was drawn", drawn.canBeRead(picture))
        assertTrue("$id covers by ${seen.glass.cover}", seen.glass.cover in cover)
        assertTrue("$id can't be read: ${seen.stands(seen.ink, picture.start)} ${seen.stands(seen.accent, picture.start)}", seen.canBeRead(picture))
        val less = drawn.tuned(Tuning(clear = drawn.clearOver(picture) + 0.04f))
        assertFalse("$id could be read with less: ${less.glass.cover}", less.canBeRead(picture))
        // Only that changes.
        assertEquals(id, drawn.copy(glass = drawn.glass.copy(cover = seen.glass.cover, rim = seen.glass.rim)), seen)
        assertEquals(id, drawn.glass.rim, seen.glass.rim, 0.0001f)
    }

    @Test
    fun `a wallpaper of myGlass made darker is like a photo`() {
        val dimmed = Settings(lays = mapOf("light" to Lay(dark = 0.9f)))
        assertTrue(dimmed.readable(theme("light"), 0.2f..0.27f).glass.cover > 0.5f)
    }

    @Test
    fun `where the user moved the slider the glass is as they want it`() {
        val drawn = theme("light")
        for (clear in listOf(0f, 0.3f, 0.501f, 0.8f, 1f)) {
            val settings = photo("light").copy(tunings = mapOf("light" to Tuning(clear = clear)))
            val look = drawn.tuned(settings.tunings.getValue("light"))
            assertSame(look, settings.readable(look, 0.05f..0.2f))
        }
        // The others say nothing of how much the glass covers.
        val frosted = photo("light").copy(tunings = mapOf("light" to Tuning(frost = 0.8f, relief = 0.2f)))
        val look = drawn.tuned(frosted.tunings.getValue("light"))
        assertTrue(frosted.readable(look, 0.05f..0.2f).glass.cover > 0.5f)
        assertEquals(look.glass.frost, frosted.readable(look, 0.05f..0.2f).glass.frost, 0.0001f)
    }

    @Test
    fun `the theme on screen is known whatever its glass covers, and is taken for no other`() {
        for (one in themes) for (picture in listOf(0.05f..0.2f, 0.8f..0.95f)) {
            val settings = photo(one.id).copy(theme = one.id, tunings = mapOf(one.id to Tuning(relief = 0.9f)))
            val onScreen = settings.readable(settings.current(themes, dark = true), picture)
            assertTrue(one.id, settings.shows(onScreen, themes, dark = true))
            for (next in themes - one) assertFalse("${one.id} for ${next.id}", settings.copy(theme = next.id).shows(onScreen, themes, dark = true))
            // The same theme with other icons is another too.
            val icons = IconLook.entries.first { it != one.icons }
            assertFalse(one.id, settings.copy(icons = icons).shows(onScreen, themes, dark = true))
        }
    }

    @Test
    fun `whatever is behind it, a glass that covers as much as the slider goes leaves more than half of the contrast`() {
        val colours = (0..10).map { it * 255 / 10 }.map { "#%02X%02X%02X".format(it, it, it) } + themes.map { it.accent } + themes.map { it.glass.tint }
        for (tint in colours) for (ink in colours) {
            fun covering(by: Float) = theme("light").let { it.copy(ink = ink, accent = ink, glass = it.glass.copy(tint = tint, cover = by)) }
            val most = covering(0.3f).tuned(Tuning(clear = 0f))
            val alone = covering(1f).stands(ink, 0f)
            for (behind in listOf(0f, 0.5f, 1f)) assertTrue("$ink on $tint over $behind", most.stands(ink, behind) >= min(4.4, alone * 0.55))
        }
    }

    @Test
    fun `a colour that can't be read on the glass alone doesn't make it cover all`() {
        val picture = 0.08f..0.35f
        val drawn = theme("light")
        // Pale yellow on white glass: what it takes is what the text takes.
        val pale = drawn.copy(accent = "#FFF3A0")
        assertEquals(drawn.copy(accent = drawn.ink).clearOver(picture), pale.clearOver(picture), 0.0001f)
        // Nor does a theme somebody made whose text is like its glass: there is nothing that covering it would do.
        val blank = pale.copy(ink = "#F4F4F4")
        assertSame(blank, photo("light").readable(blank, picture))
    }

    @Test
    fun `a lamp in a dark photo doesn't make it a bright one`() {
        val pixels = IntArray(100) { if (it < 5) -0x1 else if (it < 10) 0xFF000000.toInt() else (0xFF shl 24) or (0x010101 * (50 + it)) }
        val lights = lights(pixels)
        assertEquals(65 / 255f, lights.start, 0.01f)
        assertEquals(144 / 255f, lights.endInclusive, 0.01f)
        assertEquals(0.5f, lights(intArrayOf(0xFF808080.toInt())).start, 0.01f)
    }

    @Test
    fun `the rulers measure right`() {
        assertEquals(0f, brightness(0xFF000000.toInt()), 0.001f)
        assertEquals(1f, brightness(-0x1), 0.001f)
        assertEquals(0.2f, brightness(0xFF333333.toInt()), 0.001f)
        // A full red gives a fifth of the light of white, as a grey in the middle does.
        assertEquals(0.495f, brightness(0xFFFF0000.toInt()), 0.001f)
        assertEquals(21f, contrast(0f, 1f), 0.01f)
        assertEquals(1f, contrast(0.4f, 0.4f), 0.001f)
        assertEquals(contrast(0.2f, 0.7f), contrast(0.7f, 0.2f), 0.001f)
    }
}
