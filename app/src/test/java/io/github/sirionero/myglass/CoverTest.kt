package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.glass.clearOver
import io.github.sirionero.myglass.glass.contrast
import io.github.sirionero.myglass.glass.lights
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassLook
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
import kotlin.math.roundToInt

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
        "dark" to 0.078f..0.223f,
        "dune" to 0.570f..0.874f,
        "lagoon" to 0.051f..0.411f,
        "light" to 0.687f..0.953f,
        "monokai" to 0.119f..0.556f,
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

    /** The colour of that glass, as it is written in a theme. */
    private fun GlassTheme.colourOver(behind: Float): String =
        channels(glass.tint).joinToString("", "#") { "%02X".format(((behind + (it - behind) * glass.cover) * 255).roundToInt()) }

    /** How many levels apart two colours are, where they are most. */
    private fun apart(one: String, other: String) = channels(one).zip(channels(other)).maxOf { (a, b) -> kotlin.math.abs(a - b) * 255 }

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
    fun `over a dark photo the glass of a light theme is a sheet of its colour`() {
        val picture = 0.08f..0.35f
        for (id in listOf("light", "dune", "sunrise", "paper")) {
            val drawn = theme(id)
            val seen = photo(id).readable(drawn, picture)
            assertFalse("$id can be read as it was drawn", drawn.canBeRead(picture))
            assertEquals(id, GlassLook.PLANE, seen.glass.cover, 0.0001f)
            assertTrue("$id can't be read", seen.canBeRead(picture))
            // With as much as it takes to be read on it was the grey of milk in water: now it is its colour, all but a breath.
            assertTrue("$id keeps ${seen.keeps(picture.start)}", seen.keeps(picture.start) >= 0.9)
            // Only that changes.
            assertEquals(id, drawn.copy(glass = drawn.glass.copy(cover = seen.glass.cover, rim = seen.glass.rim)), seen)
            assertEquals(id, drawn.glass.rim, seen.glass.rim, 0.0001f)
        }
        assertEquals("#ECECEC", photo("light").readable(theme("light"), picture).colourOver(picture.start))
    }

    @Test
    fun `over a bright photo the glass of a dark theme is a sheet of its colour`() {
        val picture = 0.7f..0.95f
        for (id in listOf("dark", "lagoon", "monokai", "velvet", "amber")) {
            val drawn = theme(id)
            val seen = photo(id).readable(drawn, picture)
            assertFalse("$id can be read as it was drawn", drawn.canBeRead(picture))
            assertEquals(id, GlassLook.PLANE, seen.glass.cover, 0.0001f)
            assertTrue("$id can't be read: ${seen.stands(seen.ink, picture.endInclusive)} ${seen.stands(seen.accent, picture.endInclusive)}", seen.canBeRead(picture))
            assertEquals(id, drawn.copy(glass = drawn.glass.copy(cover = seen.glass.cover, rim = seen.glass.rim)), seen)
            assertEquals(id, drawn.glass.rim, seen.glass.rim, 0.0001f)
        }
        val sheet = photo("dark").readable(theme("dark"), picture).colourOver(picture.endInclusive)
        assertTrue(sheet, apart("#495564", sheet) <= 3)
    }

    @Test
    fun `it is the glass that was drawn or a sheet, with nothing in between`() {
        for (drawn in themes) for (picture in pictures) {
            val seen = photo(drawn.id).readable(drawn, picture)
            if (seen !== drawn) assertEquals("${drawn.id} over $picture", GlassLook.PLANE, seen.glass.cover, 0.0001f)
        }
        // A glass that hides more than a sheet does is left to.
        val thick = theme("light").let { it.copy(glass = it.glass.copy(cover = 0.97f)) }
        assertEquals(0.97f, photo("light").readable(thick, 0f..0.1f).glass.cover, 0.0001f)
    }

    @Test
    fun `the less dark a photo is, the less it takes for a light glass to stay glass`() {
        for (id in listOf("light", "dune", "sunrise", "paper")) {
            val drawn = theme(id)
            val covers = (5..90 step 5).map { photo(id).readable(drawn, it / 100f..0.95f).glass.cover }
            // A sheet over the dark ones, glass from one of them on, and never a sheet again.
            for ((darker, lighter) in covers.zipWithNext()) assertTrue("$id: $covers", lighter <= darker + 0.0001f)
            assertEquals("$id: $covers", GlassLook.PLANE, covers.first(), 0.0001f)
            assertEquals("$id: $covers", drawn.glass.cover, covers.last(), 0.0001f)
            // Over one that isn't dark it has only to be read.
            val read = drawn.copy(glass = drawn.glass.copy(tint = "#FFFFFF"), ink = "#000000", accent = "#000000")
            assertSame(id, read, photo(id).readable(read, 0.5f..0.9f))
        }
    }

    @Test
    fun `and the less bright, the less it takes for a dark one`() {
        for (id in listOf("dark", "lagoon", "monokai", "velvet", "amber")) {
            val drawn = theme(id)
            val covers = (95 downTo 5 step 5).map { photo(id).readable(drawn, 0.02f..it / 100f).glass.cover }
            for ((brighter, darker) in covers.zipWithNext()) assertTrue("$id: $covers", darker <= brighter + 0.0001f)
            assertEquals("$id: $covers", GlassLook.PLANE, covers.first(), 0.0001f)
            assertEquals("$id: $covers", drawn.glass.cover, covers.last(), 0.0001f)
            val read = drawn.copy(glass = drawn.glass.copy(tint = "#000000"), ink = "#FFFFFF", accent = "#FFFFFF")
            assertSame(id, read, photo(id).readable(read, 0.1f..0.5f))
        }
    }

    @Test
    fun `a photo lighter than a light glass asks nothing of it, nor one darker than a dark glass`() {
        // Dune has the colour of sand: a sheet of paper, a wall, the snow are lighter than its glass.
        assertSame(theme("dune"), photo("dune").readable(theme("dune"), 0.93f..0.99f))
        // A grey one with black words on it, under any light photo.
        val grey = theme("light").let { it.copy(glass = it.glass.copy(tint = "#A0A0A0"), ink = "#000000", accent = "#000000") }
        for (picture in listOf(0.687f..0.953f, 0.7f..1f, 0.95f..1f)) assertSame("$picture", grey, photo("light").readable(grey, picture))
        for (id in listOf("dark", "lagoon", "monokai", "velvet")) assertSame(id, theme(id), photo(id).readable(theme(id), 0f..0.05f))
    }

    @Test
    fun `a wallpaper of myGlass made darker is like a photo`() {
        val dimmed = Settings(lays = mapOf("light" to Lay(dark = 0.9f)))
        assertEquals(GlassLook.PLANE, dimmed.readable(theme("light"), 0.2f..0.27f).glass.cover, 0.0001f)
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
        assertEquals(GlassLook.PLANE, frosted.readable(look, 0.05f..0.2f).glass.cover, 0.0001f)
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
    fun `a colour that can't be read on the glass alone doesn't make it a sheet`() {
        val drawn = theme("light")
        // Pale yellow on white glass, over a photo like the wallpaper of that theme: it asks what the text asks, and stays glass.
        val pale = drawn.copy(accent = "#FFF3A0")
        assertFalse(pale.stands(pale.accent, drawnWith.getValue("light").start) >= 2.0)
        assertSame(pale, photo("light").readable(pale, drawnWith.getValue("light")))
        assertEquals(drawn.copy(accent = drawn.ink).clearOver(0.08f..0.35f), pale.clearOver(0.08f..0.35f), 0.0001f)
        // Nor does a theme somebody made whose text is like its glass: there is nothing that covering it would do.
        val blank = pale.copy(ink = "#F4F4F4")
        assertSame(blank, photo("light").readable(blank, 0.08f..0.35f))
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
