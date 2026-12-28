package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.GLEAM
import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.glass.Mark
import io.github.sirionero.myglass.glass.ON_DARK
import io.github.sirionero.myglass.glass.ON_LIGHT
import io.github.sirionero.myglass.glass.PALER
import io.github.sirionero.myglass.glass.Veil
import io.github.sirionero.myglass.glass.accentLines
import io.github.sirionero.myglass.glass.accentReads
import io.github.sirionero.myglass.glass.bare
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.glass.clearOver
import io.github.sirionero.myglass.glass.contrast
import io.github.sirionero.myglass.glass.coverOver
import io.github.sirionero.myglass.glass.darkBehind
import io.github.sirionero.myglass.glass.inked
import io.github.sirionero.myglass.glass.isLight
import io.github.sirionero.myglass.glass.lightAround
import io.github.sirionero.myglass.glass.lights
import io.github.sirionero.myglass.glass.lightsOf
import io.github.sirionero.myglass.glass.lineOn
import io.github.sirionero.myglass.glass.overPhoto
import io.github.sirionero.myglass.glass.veilOver
import io.github.sirionero.myglass.glass.veiled
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.iconPlates
import io.github.sirionero.myglass.theme.photoPlate
import io.github.sirionero.myglass.theme.tuned
import io.github.sirionero.myglass.theme.turnedPlates
import io.github.sirionero.myglass.theme.writingOn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        "dark" to 0.081f..0.168f,
        "dune" to 0.570f..0.874f,
        "lagoon" to 0.051f..0.411f,
        "light" to 0.687f..0.953f,
        "monokai" to 0.158f..0.371f,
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

    /** This theme as it was drawn, over a picture that isn't its own: with nothing else to change, its shadow is black there, and faint, and its old icons are on another plate. */
    private fun GlassTheme.onPhoto() = copy(iconPlate = photoPlate, glass = glass.copy(shadow = "#000000", shade = min(glass.shade, 0.12f)))

    /** How many levels apart two colours are, where they are most. */
    private fun apart(one: String, other: String) = channels(one).zip(channels(other)).maxOf { (a, b) -> kotlin.math.abs(a - b) * 255 }

    @Test
    fun `a theme with the wallpaper it was drawn with is as it was drawn`() {
        assertTrue(themes.size >= drawnWith.size)
        for (theme in themes) for (picture in pictures) assertSame(theme.id, theme, Settings().readable(theme, picture))
    }

    @Test
    fun `a photo as dark and as bright as that wallpaper leaves the theme as it was drawn too`() {
        for ((id, picture) in drawnWith) assertEquals(id, theme(id).onPhoto(), photo(id).readable(theme(id), picture))
    }

    @Test
    fun `over a picture that isn't the one of the theme its shadow is black, and no deeper than that of the light one`() {
        assertEquals("the light one casts blue on its own", "#3C5A80", theme("light").glass.shadow)
        // The dark ones have it deep enough to be seen on a wallpaper that is nearly black: over the same photo in the evening
        // there would be two or three times the shadow that there is by day.
        assertEquals(0.12f, theme("light").glass.shade, 0f)
        for (id in listOf("dark", "monokai", "lagoon", "velvet")) assertTrue(id, theme(id).glass.shade in 0.28f..0.34f)
        for (drawn in themes) for (picture in pictures) for (clear in listOf(Tuning().clear, 0.2f, 0.8f)) {
            val tuned = mapOf(drawn.id to Tuning(clear = clear))
            val look = drawn.tuned(tuned.getValue(drawn.id))
            assertSame(drawn.id, look, Settings(tunings = tuned).readable(look, picture))
            for (settings in listOf(photo(drawn.id), Settings(lays = mapOf(drawn.id to Lay(dark = 0.4f))))) {
                val seen = settings.copy(tunings = tuned).readable(look, picture)
                assertEquals(drawn.id, "#000000", seen.glass.shadow)
                assertEquals(drawn.id, min(drawn.glass.shade, 0.12f), seen.glass.shade, 0f)
                // On a turned Home it is that one.
                assertEquals(drawn.id, "#000000", seen.veiled(picture, seen.turned(), seen.turnedVeil(0.4f)).glass.shadow)
                // Said once for whoever asks, and the same for a theme that is there already: where the photo is moved.
                assertEquals(drawn.id, look.overPhoto().glass.shade, seen.glass.shade, 0f)
                assertEquals(drawn.id, seen, seen.overPhoto())
            }
        }
        // One with none, on its own wallpaper that is black, has none there either.
        assertEquals(0f, theme("amber").overPhoto().glass.shade, 0f)
    }

    @Test
    fun `over a dark photo the glass of a light theme is a sheet of its colour`() {
        val picture = 0.08f..0.35f
        for (id in listOf("light", "dune", "sunrise", "paper")) {
            val drawn = theme(id).onPhoto()
            val seen = photo(id).readable(theme(id), picture)
            // As they were drawn three of them can't be read there. Paper covers enough for that, and would be a grey.
            assertEquals("$id can be read as it was drawn", id == "paper", drawn.canBeRead(picture))
            assertTrue("$id keeps ${drawn.keeps(picture.start)} as it was drawn", drawn.keeps(picture.start) < 0.85)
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
            val drawn = theme(id).onPhoto()
            val seen = photo(id).readable(theme(id), picture)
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
            if (seen != drawn.onPhoto()) assertEquals("${drawn.id} over $picture", GlassLook.PLANE, seen.glass.cover, 0.0001f)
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
            assertEquals(id, read.onPhoto(), photo(id).readable(read, 0.5f..0.9f))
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
            assertEquals(id, read.onPhoto(), photo(id).readable(read, 0.1f..0.5f))
        }
    }

    @Test
    fun `a photo lighter than a light glass asks nothing of it, nor one darker than a dark glass`() {
        // Dune has the colour of sand: a sheet of paper, a wall, the snow are lighter than its glass.
        assertEquals(theme("dune").onPhoto(), photo("dune").readable(theme("dune"), 0.93f..0.99f))
        // A grey one with black words on it, under any light photo.
        val grey = theme("light").let { it.copy(glass = it.glass.copy(tint = "#A0A0A0"), ink = "#000000", accent = "#000000") }
        for (picture in listOf(0.687f..0.953f, 0.7f..1f, 0.95f..1f)) assertEquals("$picture", grey.onPhoto(), photo("light").readable(grey, picture))
        for (id in listOf("dark", "lagoon", "monokai", "velvet")) assertEquals(id, theme(id).onPhoto(), photo(id).readable(theme(id), 0f..0.05f))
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
            assertEquals(look.onPhoto(), settings.readable(look, 0.05f..0.2f))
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
        assertEquals(pale.onPhoto(), photo("light").readable(pale, drawnWith.getValue("light")))
        assertEquals(drawn.copy(accent = drawn.ink).clearOver(0.08f..0.35f), pale.clearOver(0.08f..0.35f), 0.0001f)
        // Nor does a theme somebody made whose text is like its glass: there is nothing that covering it would do.
        val blank = pale.copy(ink = "#F4F4F4")
        assertEquals(blank.onPhoto(), photo("light").readable(blank, 0.08f..0.35f))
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

    /** A grey that stands out this much from a darker one, as the rule counts it. */
    private fun lighterBy(times: Float, than: Float) = ((than.pow(2.2f) + 0.05f) * times - 0.05f).pow(1 / 2.2f)

    private fun grey(light: Float) = (light * 255).roundToInt().let { 0xFF shl 24 or (it shl 16) or (it shl 8) or it }

    private fun argb(hex: String) = hexToArgb(hex)!!

    /** The big clock as the first Home has it, with the wallpaper so dark and so bright under its date and under its digits. */
    private fun clock(of: String, date: ClosedFloatingPointRange<Float>, digits: ClosedFloatingPointRange<Float>) = listOf(
        Mark(Mark.Kind.Writing, date, argb(theme(of).accent), accent = true, body = 19f, weight = 600),
        Mark(Mark.Kind.Writing, digits, body = 121.5f, weight = 300),
    )

    @Test
    fun `small writing has to stand out more than large writing and signs`() {
        val black = 0f..0f
        for ((by, small, rest) in listOf(Triple(4.6f, true, true), Triple(4.4f, false, true), Triple(3.1f, false, true), Triple(2.9f, false, false))) {
            val ink = grey(lighterBy(by, 0f))
            // In that grey, and not in the other colour, which is read on black whatever it is asked.
            fun reads(mark: Mark) = bare(listOf(mark), ink).let { it.reads && it.ink == ink }
            assertEquals("$by", small, reads(Mark(Mark.Kind.Writing, black, body = 15f, weight = 600)))
            assertEquals("$by", small, reads(Mark(Mark.Kind.Writing, black, body = 23.9f, weight = 600)))
            assertEquals("$by", small, reads(Mark(Mark.Kind.Writing, black, body = 18.9f, weight = 700)))
            assertEquals("$by", rest, reads(Mark(Mark.Kind.Writing, black, body = 24f, weight = 300)))
            assertEquals("$by", rest, reads(Mark(Mark.Kind.Writing, black, body = 19f, weight = 700)))
            assertEquals("$by", rest, reads(Mark(Mark.Kind.Sign, black)))
        }
    }

    @Test
    fun `the text takes the colour of the names of the apps where it is read, and the other one only where that isn't`() {
        val writing = { under: ClosedFloatingPointRange<Float> -> listOf(Mark(Mark.Kind.Writing, under, body = 15f)) }
        // Read in both: in a grey, even one that isn't either of the two.
        val names = grey(0.95f)
        assertEquals(names, bare(writing(0f..0.1f), names).ink)
        assertTrue(bare(writing(0f..0.1f), names).reads)
        // Light names over something light: the dark one.
        assertEquals(ON_LIGHT, bare(writing(0.85f..0.95f), names).ink)
        assertTrue(bare(writing(0.85f..0.95f), names).reads)
        assertEquals(ON_DARK, bare(writing(0f..0.1f), ON_LIGHT).ink)
        // Read in neither: the one that comes nearer, and a pane.
        val neither = bare(writing(0.2f..0.9f), ON_LIGHT)
        assertFalse(neither.reads)
        assertEquals(ON_LIGHT, neither.ink)
        assertEquals(ON_DARK, bare(writing(0.1f..0.6f), ON_LIGHT).ink)
        // And one colour for all of it: two parts that each ask for another one can't both be read.
        val two = bare(writing(0f..0.1f) + writing(0.9f..1f), ON_DARK)
        assertFalse(two.reads)
        assertEquals(ON_DARK, two.ink)
    }

    @Test
    fun `a part with a colour of its own keeps it where it is read, and takes that of the text where it isn't`() {
        val orange = argb("#FF9A5C")
        val ring = { under: ClosedFloatingPointRange<Float> -> bare(listOf(Mark(Mark.Kind.Sign, under, orange)), ON_DARK) }
        assertEquals(listOf(true), ring(0f..0.2f).kept)
        assertTrue(ring(0f..0.2f).reads)
        // Lost on a wallpaper of its colour, where white is read: it is drawn in white, and needs no pane.
        assertEquals(listOf(false), ring(0.4f..0.6f).kept)
        assertTrue(ring(0.4f..0.5f).reads)
        assertEquals(ON_DARK, ring(0.4f..0.5f).ink)
        // Read as it is where the text of the widget wouldn't be: it stays, and that is enough.
        val light = bare(listOf(Mark(Mark.Kind.Sign, 0.95f..1f, orange)), ON_DARK)
        assertEquals(ON_LIGHT, light.ink)
        // The colour of the text has no colour of its own to keep.
        assertEquals(listOf(false), bare(listOf(Mark(Mark.Kind.Writing, 0f..0.1f)), ON_DARK).kept)
    }

    @Test
    fun `colours that tell one thing from another stay, and each is to be read as it is`() {
        fun rings(under: ClosedFloatingPointRange<Float>, vararg colours: String) =
            bare(colours.map { Mark(Mark.Kind.Sign, under, argb(it)) } + Mark(Mark.Kind.Writing, under, body = 15f), ON_LIGHT)
        // On white the coral ring is lost, and in the colour of the text it would be taken for the blue one.
        val lost = rings(0.93f..0.95f, "#0F62C8", "#FF6F4A", "#12A28C")
        assertFalse(lost.reads)
        assertEquals(listOf(true, true, true, false), lost.kept)
        // All three are seen on black.
        assertTrue(rings(0f..0.05f, "#0F62C8", "#FF6F4A", "#12A28C").reads)
        // Of one colour alone nothing else is told: it can be that of the text, also said twice, or with an accent written beside.
        for (one in listOf(arrayOf("#FF6F4A"), arrayOf("#FF6F4A", "#FF6F4A"))) {
            assertTrue(rings(0.93f..0.95f, *one).reads)
            assertFalse(rings(0.93f..0.95f, *one).kept[0])
        }
        val named = listOf(
            Mark(Mark.Kind.Sign, 0.93f..0.95f, argb("#FF6F4A"), accent = true),
            Mark(Mark.Kind.Writing, 0.93f..0.95f, argb("#1F7AE0"), accent = true, body = 15f),
        )
        assertTrue(bare(named, ON_LIGHT).reads)
    }

    @Test
    fun `writing in the accent is to be read in the colour of the text too, which it may have to take`() {
        // A date in a dark colour over a light patch, and digits in the colour of the text over a dark one.
        fun date(accent: Boolean) = Mark(Mark.Kind.Writing, 0.9f..0.95f, ON_LIGHT, accent = accent, body = 15f)
        val digits = Mark(Mark.Kind.Writing, 0f..0.1f, body = 15f)
        // A colour like any other stays where it is read, and the text is white.
        val own = bare(listOf(date(accent = false), digits), ON_DARK)
        assertTrue(own.reads)
        assertEquals(ON_DARK, own.ink)
        assertEquals(listOf(true, false), own.kept)
        // The accent may be turned white by another widget, and white isn't read there.
        assertFalse(bare(listOf(date(accent = true), digits), ON_DARK).reads)
    }

    @Test
    fun `what is drawn fainter is read less`() {
        val white = bare(listOf(Mark(Mark.Kind.Writing, 0.3f..0.3f, body = 15f)), ON_DARK)
        val faint = bare(listOf(Mark(Mark.Kind.Writing, 0.3f..0.3f, alpha = 0.5f, body = 15f)), ON_DARK)
        assertTrue(white.reads)
        assertFalse(faint.reads)
    }

    @Test
    fun `photos, icons and inner glass ask for nothing, and what nobody can tell asks for the pane`() {
        val over = 0.4f..0.6f
        assertTrue(bare(emptyList(), ON_DARK).reads)
        assertTrue(bare(listOf(Mark(Mark.Kind.Aside, over)), ON_DARK).reads)
        assertFalse(bare(listOf(Mark(Mark.Kind.Unknown, 0f..0f)), ON_DARK).reads)
        assertFalse(bare(listOf(Mark(Mark.Kind.Writing, 0f..0f, body = 15f), Mark(Mark.Kind.Unknown, 0f..0f)), ON_DARK).reads)
    }

    @Test
    fun `writing has to stand out by 4 and a half to 1, what is seen at a glance by 3`() {
        fun reads(by: Float, kind: Mark.Kind = Mark.Kind.Writing) =
            grey(lighterBy(by, 0.1f)).let { ink -> bare(listOf(Mark(kind, 0.1f..0.1f, body = 15f)), ink).let { it.reads && it.ink == ink } }
        assertTrue(reads(4.6f))
        assertFalse(reads(4.4f))
        assertTrue(reads(3.1f, Mark.Kind.Sign))
        assertFalse(reads(2.9f, Mark.Kind.Sign))
    }

    /**
     * The wallpapers of some themes under what the big clock writes, as [lights] reads them with a fiftieth left out on a
     * screen of 1080 by 2400, where the first Home puts it and some rows further down: there Monokai has its ribbons, and
     * Laguna its light water.
     */
    @Test
    fun `the big clock is bare on the wallpapers it was drawn for, and has its pane further down`() {
        fun reads(of: String, date: ClosedFloatingPointRange<Float>, digits: ClosedFloatingPointRange<Float>) =
            bare(clock(of, date, digits), argb(theme(of).ink)).let { it.reads && it.ink == argb(theme(of).ink) && it.kept[0] }
        assertTrue(reads("dark", 0.022f..0.178f, 0.047f..0.186f))
        assertTrue(reads("lagoon", 0.048f..0.051f, 0.038f..0.268f))
        assertTrue(reads("monokai", 0.108f..0.293f, 0.112f..0.307f))
        // Three rows down.
        assertFalse(bare(clock("monokai", 0.178f..0.594f, 0.162f..0.547f), argb(theme("monokai").ink)).reads)
        assertFalse(bare(clock("lagoon", 0.408f..0.474f, 0.289f..0.665f), argb(theme("lagoon").ink)).reads)
        // Velluto has a light streak where the box of the date goes on and the date is over: under it the clock would
        // ask for its pane, and it isn't. The date on its longest day comes near to it, as large as it is.
        assertFalse(bare(clock("velvet", 0.247f..0.958f, 0.251f..0.488f), argb(theme("velvet").ink)).reads)
        assertTrue(bare(clock("velvet", 0.247f..0.421f, 0.251f..0.488f), argb(theme("velvet").ink)).reads)
        // On a light wallpaper the digits are read, and the date in the colour of the text: the blue alone isn't enough.
        val light = bare(clock("light", 0.858f..0.973f, 0.842f..0.961f), argb(theme("light").ink))
        assertTrue(light.reads)
        assertEquals(listOf(false, false), light.kept)
    }

    @Test
    fun `under one part a fiftieth of the wallpaper is left out at each end, and not a tenth`() {
        val pixels = IntArray(100) { grey(it / 100f) }
        assertEquals(brightness(grey(0.10f)), lights(pixels).start, 0.001f)
        assertEquals(brightness(grey(0.89f)), lights(pixels).endInclusive, 0.001f)
        assertEquals(brightness(grey(0.02f)), lights(pixels, 50).start, 0.001f)
        assertEquals(brightness(grey(0.97f)), lights(pixels, 50).endInclusive, 0.001f)
        // A star in a night sky is one point in a thousand: it isn't what the writing lies on.
        val night = IntArray(1000) { if (it == 500) grey(1f) else grey(0.05f) }
        assertEquals(lights(night, 50).start, lights(night, 50).endInclusive, 0f)
    }

    @Test
    fun `writing in the accent stays in the accent where it stands out as small text has to`() {
        val orange = argb("#FF9A5C")
        fun label(under: ClosedFloatingPointRange<Float>, soft: ClosedFloatingPointRange<Float> = under, body: Float = 15f) =
            listOf(Mark(Mark.Kind.Writing, under, orange, accent = true, body = body, soft = soft))
        // On the wallpaper alone.
        assertTrue(accentReads(label(0f..0.2f), 0f, null))
        assertFalse(accentReads(label(0f..0.5f), 0f, null))
        // Large or small, it is 4.5 to 1: it is the same on all the Home.
        val by = contrast(brightness(orange), 0.3f)
        assertTrue("$by", by > 3f && by < 4.5f)
        assertFalse(accentReads(label(0.3f..0.3f, body = 60f), 0f, null))
        // On a pane what counts is the pane, with the blurred wallpaper showing through as much as it lets it.
        val dark = 0.15f
        assertTrue(accentReads(label(0f..1f, soft = 0f..0.3f), dark, 0.3f))
        assertFalse(accentReads(label(0f..0.1f, soft = 0f..0.8f), dark, 0.3f))
        assertTrue(accentReads(label(0f..0.1f, soft = 0f..0.8f), dark, 0.92f))
        // Blue on a white glass is not: whatever is behind.
        val blue = listOf(Mark(Mark.Kind.Writing, 0.9f..0.9f, argb("#1F7AE0"), accent = true, body = 15f))
        assertFalse(accentReads(blue, 1f, 0.3f))
        // A ring in the accent is not writing, and the text of the widget is not in the accent.
        assertTrue(accentReads(listOf(Mark(Mark.Kind.Sign, 0.5f..0.5f, orange, accent = true), Mark(Mark.Kind.Writing, 0.5f..0.5f, body = 15f)), 0f, null))
    }

    @Test
    fun `over any photo of the other side what is written is read on a pane of the colour of the text of any theme`() {
        for (theme in themes) {
            val text = argb(theme.ink)
            val ink = if (isLight(text)) ON_LIGHT else ON_DARK
            var last = 0f
            for (far in 0..20) {
                // From black to brighter and brighter, or from white to darker and darker.
                val photo = if (isLight(text)) 1f - far / 20f..1f else 0f..far / 20f
                val mark = Mark(Mark.Kind.Writing, photo, body = 15f)
                val cover = inked(listOf(mark), ink, brightness(text), from = 0.3f)
                assertTrue("${theme.id}, $photo: $cover", cover != null && cover in 0.3f..0.85f && cover >= last)
                last = cover!!
                val by = min(contrast(brightness(ink), mark.on(brightness(text), cover).under.start), contrast(brightness(ink), mark.on(brightness(text), cover).under.endInclusive))
                assertTrue("${theme.id}, $photo: $by at $cover", by >= 4.5f * 1.1f)
            }
            // Its own text isn't: that is what the glass of the theme is for.
            assertEquals(theme.id, null, inked(listOf(Mark(Mark.Kind.Writing, 0.4f..0.6f, body = 15f)), text, brightness(text), from = 0.3f))
        }
    }

    /** The colour of the names of the apps on the other side than the text of a theme, and that on the same one. */
    private fun GlassTheme.turned() = if (isLight(argb(ink))) ON_LIGHT else ON_DARK
    private fun GlassTheme.straight() = if (isLight(argb(ink))) ON_DARK else ON_LIGHT

    /** The veil of a turned Home, where it covers so much. */
    private fun GlassTheme.turnedVeil(cover: Float) = Veil(argb(ink), cover, turned = true)

    /** By how much the writing of the [names] stands out on a veil where that is hardest, paler as what says less is. */
    private fun Veil.reads(names: Int, picture: ClosedFloatingPointRange<Float>, cover: Float = this.cover): Float {
        val under = Mark(Mark.Kind.Writing, picture).on(brightness(tint), cover).under
        return listOf(under.start, under.endInclusive).minOf { contrast(it + (brightness(names) - it) * PALER, it) }
    }

    @Test
    fun `a Home has a veil where the names of the apps are of the other side than the text, and where the glass of the theme is not read`() {
        for (theme in themes) for (picture in pictures) {
            val turned = theme.veilOver(picture, theme.turned())!!
            assertTrue("${theme.id}, $picture", turned.turned)
            assertEquals("${theme.id}, $picture", argb(theme.ink), turned.tint)
            for (names in listOf(theme.straight(), argb(theme.ink))) {
                // With the names on the side of the text the glass of the theme stays wherever it is glass that can be read on.
                val veil = theme.veilOver(picture, names)
                assertEquals("${theme.id}, $picture", theme.clearOver(picture) > 0f, veil == null)
                if (veil == null) continue
                assertFalse("${theme.id}, $picture", veil.turned)
                assertEquals("${theme.id}, $picture", theme.page, veil.tint)
            }
        }
    }

    @Test
    fun `a glass that is read over all of a picture is read over any part of it`() {
        // So a Home that has no veil has the glass of its theme as it was drawn: that is asked of less of the same picture.
        for (theme in themes) for (all in pictures) if (theme.clearOver(all) > 0f) {
            for (part in pictures) if (part.start >= all.start && part.endInclusive <= all.endInclusive) assertTrue("${theme.id}: $part of $all", theme.clearOver(part) > 0f)
        }
    }

    @Test
    fun `the veil of a turned Home covers as little as it takes to read small writing on it, and never less than three tenths`() {
        for (theme in themes) for (picture in pictures) {
            val names = theme.turned()
            val veil = theme.veilOver(picture, names)!!
            assertTrue("${theme.id}, $picture: $veil", veil.cover in 0.3f..0.85f)
            assertTrue("${theme.id}, $picture: ${veil.reads(names, picture)} on $veil", veil.reads(names, picture) >= 4.5f)
            val less = veil.reads(names, picture, veil.cover - 0.05f)
            if (veil.cover > 0.3f) assertTrue("${theme.id}, $picture: $less on less than $veil", less < 4.5f * 1.1f)
        }
    }

    @Test
    fun `and so does one in the place of the glass of the theme, which it covers no less than`() {
        for (theme in themes) for (picture in pictures) {
            val names = theme.straight()
            val veil = theme.veilOver(picture, names) ?: continue
            val most = max(0.3f, theme.glass.cover)
            assertTrue("${theme.id}, $picture: $veil", veil.cover in most..0.85f)
            assertTrue("${theme.id}, $picture: ${veil.reads(names, picture)} on $veil", veil.reads(names, picture) >= 4.5f)
            val less = veil.reads(names, picture, veil.cover - 0.05f)
            if (veil.cover > most) assertTrue("${theme.id}, $picture: $less on less than $veil", less < 4.5f * 1.1f)
        }
    }

    @Test
    fun `over a dark photo with a light in it a dark theme has a veil and no sheets, and over one with none its own glass`() {
        // The photo of the Preview made a third darker, as it comes, with a lamp behind «Cerca», and nearly black.
        val dusk = listOf(0.161f..0.579f, 0.214f..0.764f, 0.12f..0.85f, 0.083f..0.304f)
        fun covers(id: String) = dusk.map { theme(id).veilOver(it, ON_DARK)?.cover }
        assertEquals(listOf(0.45f, 0.6f, 0.65f, null), covers("dark"))
        assertEquals(listOf(null, 0.6f, 0.65f, null), covers("monokai"))
        assertEquals(listOf(null, 0.55f, 0.6f, null), covers("amber"))
        assertEquals(listOf(0.45f, 0.6f, 0.65f, null), covers("lagoon"))
        assertEquals(listOf(null, 0.6f, 0.65f, null), covers("velvet"))
        for (theme in themes.filter { it.dark }) for (photo in dusk) {
            val veil = theme.veilOver(photo, ON_DARK) ?: continue
            // What the sheet that was there hid of the photo, for one: more than half of it is seen again through most of these.
            assertTrue("${theme.id}, $photo: $veil", veil.cover < GlassLook.PLANE - 0.2f)
            // The ring of a battery is in the accent there, as on the wallpaper of the theme.
            assertEquals("${theme.id}, $photo", theme.accent, theme.veiled(photo, ON_DARK, veil).accent)
        }
        // A light theme over a light photo with a dark wood in it is the same thing in a mirror, and paper is as much paper as ever.
        assertEquals(Veil(argb("#FFFFFF"), 0.5f, turned = false), theme("light").veilOver(0.18f..0.96f, ON_LIGHT))
        assertEquals(Veil(argb("#FFFFFF"), 0.8f, turned = false), theme("paper").veilOver(0.18f..0.96f, ON_LIGHT))
    }

    @Test
    fun `a theme that says nothing of its pages has a veil of the colour of its glass, or nearly black if its text isn't read on that`() {
        val photo = 0.161f..0.579f
        val dark = theme("dark")
        // Lighter than the pages of that theme it covers more, and is still no sheet.
        val slate = dark.copy(plane = null).veilOver(photo, ON_DARK)!!
        assertEquals(argb(dark.glass.tint), slate.tint)
        assertTrue("$slate", slate.cover > dark.veilOver(photo, ON_DARK)!!.cover && slate.cover < GlassLook.PLANE)
        assertTrue("$slate", slate.reads(ON_DARK, photo) >= 4.5f)
        // White glass under white text, as one that says nothing of its glass has it.
        val bare = dark.copy(plane = null, glass = GlassLook()).veilOver(photo, ON_DARK)!!
        assertEquals(writingOn(argb(dark.ink)), bare.tint)
        assertTrue("$bare", bare.reads(ON_DARK, photo) >= 4.5f)
        // A grey that white is hardly read on: where no veil of it is enough there is a sheet.
        val grey = dark.copy(plane = null, glass = dark.glass.copy(tint = "#6E6E6E"))
        assertEquals(Veil(argb("#6E6E6E"), GlassLook.PLANE, turned = false), grey.veilOver(0.2f..1f, ON_DARK))
    }

    @Test
    fun `the darker a photo is under a light theme the thinner its veil, and the other way under a dark one`() {
        for (theme in themes) {
            val light = !isLight(argb(theme.ink))
            val covers = (0..9).map { if (light) it / 20f..0.2f + it / 12f else 0.8f - it / 12f..1f - it / 20f }.map { theme.veilOver(it, theme.turned())!!.cover }
            assertEquals("${theme.id}: $covers", covers.sorted(), covers)
            assertEquals("${theme.id}: $covers", 0.3f, covers.first(), 0f)
        }
        // The photo of the Preview behind the light theme, as it comes, with a third of it darkened, and with most of it.
        assertEquals(0.6f, theme("light").veilOver(0.214f..0.764f, ON_DARK)!!.cover, 0f)
        assertEquals(0.45f, theme("light").veilOver(0.161f..0.579f, ON_DARK)!!.cover, 0f)
        assertEquals(0.3f, theme("light").veilOver(0.083f..0.304f, ON_DARK)!!.cover, 0f)
    }

    @Test
    fun `on a turned Home small writing is read also right on a lamp, which is no part of how dark the photo is`() {
        for (theme in themes) {
            val names = theme.turned()
            val text = argb(theme.ink)
            // Three points in a hundred are of a lamp in a dark photo, or of a tree in a light one.
            val night = names == ON_DARK
            val spot = if (night) 0.9f else 0.12f
            val pixels = IntArray(1000) { grey(if (it < 30) spot else (if (night) 0.08f else 0.8f) + it / 10000f) }
            fun by(cover: Float): Float {
                val pane = spot + (brightness(text) - spot) * cover
                return contrast(pane + (brightness(names) - pane) * PALER, pane)
            }
            val cover = theme.veilOver(lights(pixels, GLEAM), names)!!.cover
            assertTrue("${theme.id}: ${by(cover)} at $cover", by(cover) >= 4.5f)
            // Told as the glass of the theme is told, which only asks what the photo is, the veil would be the thinnest there is.
            val before = theme.veilOver(lights(pixels), names)!!.cover
            assertEquals(theme.id, 0.3f, before, 0f)
            assertTrue("${theme.id}: ${by(before)} at $before", by(before) < 3f)
        }
    }

    @Test
    fun `on a turned Home the glass of a theme is of the colour of its text, and what is on it of that of the names`() {
        for (theme in themes) {
            val names = theme.turned()
            val picture = if (names == ON_DARK) 0.1f..0.5f else 0.6f..0.95f
            val veiled = theme.veiled(picture, names, theme.turnedVeil(0.4f))
            assertEquals(theme.id, argb(theme.ink), argb(veiled.glass.tint))
            assertEquals(theme.id, names, argb(veiled.ink))
            assertEquals(theme.id, 0.4f, veiled.glass.cover, 0f)
            assertEquals(theme.id, 1f, veiled.glass.frost, 0f)
            assertEquals(theme.id, names == ON_DARK, veiled.dark)
            // What the text of a theme is on is the colour of its glass, and that holds here too.
            assertEquals(theme.id, argb(theme.ink), veiled.sheet)
            // The old icons lie on a plate for that Home, and those that are lost on it on the other: the icons are kept by the two.
            assertEquals(theme.id, theme.turnedPlates, veiled.iconPlates)
            assertEquals("${theme.id}: the rest is the theme's", theme.copy(dark = veiled.dark, ink = veiled.ink, accent = veiled.accent, iconPlate = veiled.iconPlate, glass = veiled.glass), veiled)
            // Black it is already, as over any picture that isn't the theme's own ([Settings.readable]).
            assertEquals(theme.id, theme.glass.shadow, veiled.glass.shadow)
            // On a light photo it isn't as dark as a theme of the night has it on its own wallpaper.
            if (names == ON_DARK) assertEquals(theme.id, theme.glass.shade, veiled.glass.shade, 0f) else assertEquals(theme.id, min(theme.glass.shade, 0.08f), veiled.glass.shade, 0f)
        }
    }

    @Test
    fun `where it isn't turned the veil has nothing of the theme's glass but its edge and its shadow, and the old icons keep their plates`() {
        for (theme in themes) {
            val names = theme.straight()
            val picture = if (names == ON_DARK) 0.1f..0.5f else 0.4f..0.95f
            val veiled = theme.veiled(picture, names, Veil(theme.page, 0.5f, turned = false))
            assertEquals(theme.id, theme.page, argb(veiled.glass.tint))
            assertEquals(theme.id, 0.5f, veiled.glass.cover, 0f)
            assertEquals("${theme.id}: no line of a photo is seen through it", 1f, veiled.glass.frost, 0f)
            // One colour for all that is read there, on it or right on the photo; and one for a page, a menu and what floats.
            assertEquals(theme.id, names, argb(veiled.ink))
            assertEquals(theme.id, setOf(theme.page), setOf(veiled.page, veiled.sheet, veiled.floating))
            assertEquals(theme.id, theme.iconPlate, veiled.iconPlate)
            assertEquals("${theme.id}: the rest is the theme's", theme.copy(dark = veiled.dark, ink = veiled.ink, accent = veiled.accent, glass = veiled.glass), veiled)
            assertEquals("${theme.id}: and so is its edge", theme.glass.copy(tint = veiled.glass.tint, cover = 0.5f, frost = 1f, outline = veiled.glass.outline, shade = veiled.glass.shade), veiled.glass)
        }
    }

    @Test
    fun `on a dark Home as much of the line of a veil is seen all around in every theme, and on a light one what the theme says`() {
        for (theme in themes) for (says in listOf(null, 0f, 0.29f, 0.31f, 1f)) for (rim in listOf(null, 0f, 0.2f, 1f)) {
            val drawn = theme.copy(glass = theme.glass.copy(outline = says ?: theme.glass.outline, rim = rim ?: theme.glass.rim))
            for ((names, veil) in listOf(theme.turned() to theme.turnedVeil(0.3f), theme.straight() to Veil(theme.page, 0.3f, turned = false))) {
                val veiled = drawn.veiled(if (names == ON_DARK) 0f..0.1f else 0.8f..1f, names, veil).glass
                val which = "${theme.id}, which says ${drawn.glass.outline} of ${drawn.glass.rim}"
                assertEquals(which, drawn.glass.rim, veiled.rim, 0f)
                if (names != ON_DARK) {
                    assertEquals(which, drawn.glass.outline, veiled.outline, 0f)
                    continue
                }
                // Three tenths of its thread at the least, and more of a fainter one: up to all of it, which is as much as there is.
                assertTrue(which, veiled.outline >= max(drawn.glass.outline, 0.3f) && veiled.outline <= 1f)
                assertTrue(which, veiled.outline == 1f || veiled.outline * veiled.rim >= 0.2549f)
            }
        }
        fun lined(id: String) = theme(id).run { veiled(0f..0.1f, ON_DARK, if (dark) Veil(page, 0.3f, turned = false) else turnedVeil(0.3f)) }.glass
        // The light one says a tenth, enough on a glass lighter than what is behind it, and has three. Over the same photo the dark
        // one has as much of a line in the evening: its thread is fainter, and with three tenths of it there was half as much.
        val outlines = mapOf("light" to 0.3f, "dune" to 0.3f, "sunrise" to 0.3f, "paper" to 0.51f, "dark" to 0.51f, "monokai" to 0.51f, "lagoon" to 0.425f, "velvet" to 0.6375f, "amber" to 0.45f)
        for ((id, outline) in outlines) assertEquals(id, outline, lined(id).outline, 0.0001f)
        for (id in listOf("light", "paper", "dark", "monokai", "lagoon", "velvet")) assertEquals(id, 0.255f, lined(id).run { outline * rim }, 0.0001f)
    }

    @Test
    fun `the accent stays on that veil where a sign in it is seen, and else has the colour of the names`() {
        val light = theme("light")
        fun accent(colour: String, over: ClosedFloatingPointRange<Float>) = light.copy(accent = colour, turnedAccent = null).veiled(over, ON_DARK, light.turnedVeil(0.4f)).accent
        // The blue of the light theme is lost on a dark veil; an orange is seen there, and no longer over a photo in half light.
        assertEquals("#F6F8FA", accent(light.accent, 0.1f..0.3f))
        assertEquals("#FF9A5C", accent("#FF9A5C", 0.1f..0.3f))
        assertEquals("#F6F8FA", accent("#FF9A5C", 0.1f..0.9f))
    }

    @Test
    fun `the accent that a theme has for a turned Home is seen on its veil, whatever the photo, and is only of that Home`() {
        val some = themes.filter { it.turnedAccent != null }
        assertEquals("every theme of myGlass has one", themes.map { it.id }, some.map { it.id })
        // A light one for the dark veil of a light theme, a dark one for the light veil of a dark theme: as light as the others,
        // or as dark.
        val azure = brightness(hexToArgb(theme("light").turnedAccent!!)!!)
        val rust = brightness(hexToArgb(theme("dark").turnedAccent!!)!!)
        for (theme in some) assertEquals("${theme.id}: as light as that of the others", if (theme.dark) rust else azure, brightness(hexToArgb(theme.turnedAccent!!)!!), 0.005f)
        for (theme in some) for (picture in pictures) {
            val names = theme.turned()
            val veil = theme.veilOver(picture, names)!!
            assertEquals("${theme.id}, $picture", theme.turnedAccent, theme.veiled(picture, names, veil).accent)
            // Where the user has the glass much clearer it is judged as any accent: lost where the photo is bright, or dark.
            val lost = if (theme.dark) picture.start < 0.3f else picture.endInclusive > 0.7f
            if (lost) assertEquals("${theme.id}, $picture", argbToHex(names), theme.veiled(picture, names, veil.copy(cover = 0.1f)).accent)
            val straight = Veil(theme.page, 0.5f, turned = false)
            assertTrue("${theme.id}, $picture", theme.veiled(picture, theme.straight(), straight).accent != theme.turnedAccent)
        }
    }

    @Test
    fun `what is dark behind the search alone leaves its veil to be seen on more of a photo than the other black would`() {
        fun seen(grey: Float) = grey.toDouble().let { 116 * Math.cbrt(linear(it)) - 16 }
        // How many points of a photo are no longer told from what covers them.
        fun lost(photo: List<Float>, tint: Float, veil: Float, black: Float) = photo.count { grey ->
            kotlin.math.abs(seen(grey + (tint - grey) * veil) - seen(grey * (1 - black))) < 3
        }
        val even = (2..16).map { brightest -> List(101) { 0.05f + (brightest / 20f - 0.05f) * it / 100 } }
        // The moon, a lamp, some windows: what of a night is lit, from two points in a hundred to forty.
        val nights = listOf(2, 5, 10, 20, 40).map { lit -> List(100) { if (it < lit) 0.9f else 0.03f + 0.09f * it / 100 } }
        // On a turned Home, and on one that has the veil of the pages of a dark theme, where that has one.
        for (drawn in themes) {
            val found = (even + nights).mapNotNull { photo ->
                val (tint, veil) = drawn.veilOver(lightsOf(photo.toFloatArray(), GLEAM), ON_DARK) ?: return@mapNotNull null
                val half = lightsOf(photo.toFloatArray(), 2).start
                val black = darkBehind(light = false, half = half, veil = veil, tint = brightness(tint))
                val ours = lost(photo, brightness(tint), veil, black)
                val others = lost(photo, brightness(tint), veil, if (black == 0.34f) 0.12f else 0.34f)
                assertTrue("${drawn.id} over a photo up to ${photo.max()}, half of it up to $half, which a veil of $veil covers: $ours are lost with $black, and $others with the other", ours < others)
                veil to black
            }
            if (!drawn.dark) assertTrue("${drawn.id}: $found", found.any { it.second == 0.12f } && found.any { (veil, black) -> veil >= 0.5f && black == 0.34f })
        }
    }

    @Test
    fun `over a light wallpaper there is hardly any dark behind the search, and under the glass of a theme as much as there can be`() {
        for (veil in listOf(null, 0.3f, 0.5f, 0.92f)) assertEquals(0.08f, darkBehind(light = true, half = 0.8f, veil = veil, tint = 0.95f), 0f)
        assertEquals(0.34f, darkBehind(light = false, half = 0.4f, veil = null, tint = 0.1f), 0f)
    }

    @Test
    fun `a thin line on a photo is in one colour around all of a Home, the accent where that is seen, and the other only where that one is lost`() {
        val parts = (0..20).map { it / 20f }
        fun names(whole: Float) = if (whole > 0.58f) ON_LIGHT else ON_DARK
        for (theme in themes) {
            val accent = hexToArgb(theme.accent)!!
            for (whole in parts) for (under in parts) {
                val where = "${theme.id}: a photo of $whole, $under there"
                val inAccent = accentLines(accent, names(whole), whole, under)
                val first = contrast(brightness(accent), whole) >= 3f
                val seen = contrast(brightness(accent), under)
                val other = contrast(brightness(names(whole)), under)
                if ((if (first) seen else other) >= 2f) assertEquals(where, first, inAccent)
                // Never lost where one of the two isn't.
                assertTrue(where, (if (inAccent) seen else other) >= min(2f, max(seen, other)))
            }
        }
        // The blue of the light theme over a dark photo: white around all of its widgets, also where the blue would just do.
        val blue = hexToArgb(theme("light").accent)!!
        assertTrue(contrast(brightness(blue), 0.08f) > 3f)
        for (under in listOf(0.08f, 0.13f, 0.2f, 0.3f)) assertFalse("$under", accentLines(blue, ON_DARK, 0.13f, under))
        // Over the lamp that is in it white is lost, and the blue isn't.
        assertTrue(accentLines(blue, ON_DARK, 0.13f, 0.9f))
        // Over a light photo it is blue around all of them, also where that is a little darker and the blue is just under what a sign has.
        assertTrue(contrast(brightness(blue), 0.7f) < 3f)
        for (under in listOf(0.65f, 0.7f, 0.78f, 0.9f)) assertTrue("$under", accentLines(blue, ON_LIGHT, 0.78f, under))
    }

    @Test
    fun `a thin line on the pane of a widget is in the accent where that is seen, and else in the ink that is farther from it`() {
        val parts = (0..10).map { it / 10f }
        val panes = themes.flatMap { listOf(it.accent, it.ink, it.glass.tint) + it.palette }.distinct().map { hexToArgb(it)!! }
        for (theme in themes) {
            val accent = hexToArgb(theme.accent)!!
            for (pane in panes) for (cover in parts) for (under in parts) {
                val behind = under + (brightness(pane) - under) * cover
                fun seen(colour: Int) = contrast(brightness(colour), behind)
                val line = lineOn(pane, cover, under, accent)
                val where = "${theme.id}, on ${Integer.toHexString(pane)} covering $cover of $under"
                assertEquals(where, seen(accent) >= 3f, line == null)
                // Whatever the user made the pane of, the line on it is seen as a sign has to be.
                assertTrue(where, seen(line ?: accent) >= 3f)
            }
            // A pane of a colour is of the accent until another is chosen, and there a line in it would not be seen at all.
            for (under in parts) assertNotNull("${theme.id} over $under", lineOn(accent, 0.92f, under, accent))
            // On the glass of the theme, over the wallpaper that is drawn for it, it is as on the Home.
            val drawn = drawnWith.getValue(theme.id)
            for (under in listOf(drawn.start, drawn.endInclusive)) assertNull("${theme.id} over $under", lineOn(hexToArgb(theme.glass.tint)!!, theme.glass.cover, under, accent))
        }
    }

    @Test
    fun `the names of a light Home have more light around them only if they are not read by themselves where the photo is darkest`() {
        val hint = lightAround(ON_LIGHT, null)
        assertEquals(0.3f, hint, 0f)
        for (at in 0..100) {
            val alone = contrast(brightness(ON_LIGHT), at / 100f)
            assertEquals("the letters alone are at $alone over $at", if (alone >= 4.5f) hint else 0.8f, lightAround(ON_LIGHT, at / 100f), 0f)
        }
        // The light wallpapers of myGlass have nothing so dark in them, also where somebody has one as a photo.
        for (theme in themes) if (!theme.dark) assertEquals(theme.id, hint, lightAround(ON_LIGHT, drawnWith.getValue(theme.id).start), 0f)
    }

    @Test
    fun `the pane that comes under a widget is the glass of the theme, or a sheet where that would not be read`() {
        for (theme in themes) {
            assertEquals(theme.id, theme.glass.cover, theme.coverOver(drawnWith.getValue(theme.id)), 0f)
        }
        assertEquals(GlassLook.PLANE, theme("dark").coverOver(0.7f..0.95f), 0f)
        assertEquals(GlassLook.PLANE, theme("light").coverOver(0.08f..0.35f), 0f)
    }
}
