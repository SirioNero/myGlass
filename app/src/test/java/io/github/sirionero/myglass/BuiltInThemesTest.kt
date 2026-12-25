package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.iconPlates
import io.github.sirionero.myglass.theme.luminance
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Every file in assets/themes, read as whoever adds one tomorrow would want it read: it says which file is
 * wrong and why. A theme is a file of data, so nothing else in the app would notice a mistake in one.
 */
class BuiltInThemesTest {
    private val files = File("src/main/assets/themes").listFiles().orEmpty()
        .filter { it.extension == "json" }
        .sortedBy { it.name }

    /** The app reads a theme forgivingly; its own files are read strictly, so that a misspelt field is not lost. */
    private fun read(file: File): GlassTheme = try {
        Json.decodeFromString<GlassTheme>(file.readText())
    } catch (e: Exception) {
        throw AssertionError("${file.name} is not a theme: ${e.message}", e)
    }

    private val themes by lazy { files.map(::read) }

    /** The ones whose colours are colours: what is wrong with the others, the first test says. */
    private val sound by lazy { themes.filter { it.problem() == null } }

    @Test
    fun `every file is a theme that can be used`() {
        assertTrue("no themes in ${File("src/main/assets/themes").absolutePath}", files.isNotEmpty())
        for (file in files) {
            val theme = read(file)
            assertNull(file.name, theme.problem())
            assertTrue("${file.name}: an id is letters and digits", Regex("[A-Za-z0-9]+").matches(theme.id))
            for (language in listOf("en", "it")) {
                assertTrue("${file.name}: no name in '$language'", !theme.name[language].isNullOrBlank())
            }
            assertTrue("${file.name}: a palette has up to nine colours", theme.palette.size <= 9)
        }
    }

    @Test
    fun `no id is taken twice`() {
        val twice = themes.groupBy { it.id }.filterValues { it.size > 1 }.keys
        assertTrue("more than one theme is called $twice", twice.isEmpty())
    }

    @Test
    fun `every wallpaper is there and is small`() {
        for (theme in themes) {
            val picture = File("src/main/assets/wallpapers/${theme.wallpaper}")
            assertTrue("${theme.id}: there is no ${picture.path}", picture.isFile)
            assertTrue(
                "${theme.id}: ${picture.name} is ${picture.length() / 1024} KB, and a wallpaper stays under $WALLPAPER_KB KB",
                picture.length() <= WALLPAPER_KB * 1024,
            )
        }
    }

    /**
     * Android builds the colours of the whole phone from the first of the three: only its hue counts. One that is
     * nearly grey is thrown away (chroma under 5) and the phone turns to Android's own blue, as with no theme at all.
     */
    @Test
    fun `the first colour for the phone is a strong one`() {
        for (theme in sound) {
            assertEquals("${theme.id}: three colours for the whole phone", 3, theme.system.size)
            val first = theme.system.first()
            val strength = chroma(hexToArgb(first)!!)
            assertTrue(
                "${theme.id}: $first is too close to grey to colour the phone (chroma ${strength.toInt()}, at least $STRONG)",
                strength >= STRONG,
            )
        }
    }

    /** Two themes with a colour in common would look to Android like one that has not changed. */
    @Test
    fun `no two themes give the phone the same colour`() {
        val owners = mutableMapOf<Int, String>()
        for (theme in sound) {
            for (colour in theme.system.map { hexToArgb(it)!! }.distinct()) {
                val other = owners.put(colour, theme.id)
                if (other != null) fail("${theme.id} and $other both give the phone ${argbToHex(colour)}: change one")
            }
        }
    }

    /**
     * The plane of the pages, whatever the wallpaper that a hint of is seen through it: what is written there, and what can
     * be pushed there, which is a flat hint of the text over it. The nearer to black, the less of that hint is seen.
     */
    @Test
    fun `on the plane of every theme the text is read well and a flat button is seen`() {
        for (theme in sound) {
            val ink = hexToArgb(theme.ink)!!
            for (wallpaper in listOf(0xFF000000, 0xFF808080, 0xFFFFFFFF).map { it.toInt() }) {
                val plane = over(theme.page, wallpaper, GlassLook.PLANE)
                val text = contrast(ink, plane)
                assertTrue("${theme.id}: the text stands out from ${argbToHex(plane)} by $text, and on a page it takes $PAGE_TEXT", text >= PAGE_TEXT)
                val button = contrast(over(ink, plane, GlassLook.QUIET), plane)
                assertTrue("${theme.id}: a flat button stands out from ${argbToHex(plane)} by $button, and it takes $BUTTON", button >= BUTTON)
            }
        }
    }

    /** A page over a Home at night is nearly black, and one of a light theme is as light as its glass. */
    @Test
    fun `the plane of a dark theme is a night, and says so in its file where its glass is lighter`() {
        for (theme in sound) {
            if (theme.dark) assertTrue("${theme.id}: a plane that is ${argbToHex(theme.page)} is a grey beside its Home", luminance(theme.page) <= NIGHT)
            else assertEquals("${theme.id}: the plane of a light theme", theme.sheet, theme.page)
            theme.plane?.let { assertEquals("${theme.id}: its text is not read on the plane it asks for", hexToArgb(it), theme.page) }
        }
    }

    /**
     * What the old icons lie on, which can't be cut to the shape of the others. On a dark Home a white plate is the brightest
     * thing there is, and one as dark as the wallpaper is not seen; on a light one it is as white as the icons of most apps.
     * The pane of an open folder hides as much of a dark Home as a page: a plate of that colour leaves an old icon its thread alone.
     */
    @Test
    fun `the plate of the old icons is seen, and in a dark theme it doesn't shine`() {
        for (theme in sound) {
            val plate = theme.iconPlates.usual
            val asked = "${theme.id}: the plate of the old icons is ${argbToHex(plate)}"
            if (theme.dark) assertTrue("$asked, as bright as ${luminance(plate)}, and it takes $PLATE", luminance(plate) in PLATE)
            else assertTrue("$asked, and in a light theme it is white", luminance(plate) > 0.95f)
            val folder = over(theme.sheet, 0xFF000000.toInt(), GlassLook.PLANE)
            val apart = contrast(plate, folder)
            if (theme.dark) assertTrue("$asked, $apart to 1 from an open folder, ${argbToHex(folder)}, and it takes $TOLD", apart >= TOLD)
        }
    }

    /**
     * A light theme whose colour is near the blue Android has by itself would seem not to reach the phone at all.
     * Light is blue by choice: its wallpaper is, and it stays.
     */
    @Test
    fun `a light theme does not give the phone the blue it already has`() {
        for (theme in sound.filter { !it.dark && it.id !in BLUE_BY_CHOICE }) {
            val first = theme.system.firstOrNull() ?: continue
            val apart = hueApart(hue(hexToArgb(first)!!), hue(ANDROID_BLUE))
            assertTrue(
                "${theme.id}: $first is ${apart.toInt()} degrees from Android's own blue, and it takes more than $FAR_FROM_BLUE",
                apart > FAR_FROM_BLUE,
            )
        }
    }

    @Test
    fun `the rulers measure right`() {
        assertEquals(0.0, chroma(0xFF808080.toInt()), 0.5)
        assertTrue(chroma(0xFF9AA0A6.toInt()) < 5)
        assertEquals(104.6, chroma(0xFFFF0000.toInt()), 1.0)
        assertEquals(0f, hue(0xFFFF0000.toInt()), 0.5f)
        assertEquals(120f, hue(0xFF00FF00.toInt()), 0.5f)
        assertEquals(217f, hue(ANDROID_BLUE), 1f)
        assertEquals(20f, hueApart(350f, 10f), 0.01f)
    }

    private companion object {
        const val WALLPAPER_KB = 120

        /** What is written on a page stands out from it more than the 4.5 to 1 that small text needs: it is there to be read. */
        const val PAGE_TEXT = 7.0

        /** How much a flat button stands out from the plane: a hint, but one that is seen. */
        const val BUTTON = 1.15

        /** How light the plane of a dark theme can be, from 0 to 1. */
        const val NIGHT = 0.12f

        /** How bright the plate of the old icons is in a dark theme, from 0 to 1. */
        val PLATE = 0.12f..0.30f

        /** How much that plate stands out from the pane of an open folder: two tones that lie side by side, and nothing to read. */
        const val TOLD = 1.1

        /** One colour over another, covering so much of it, as the screen mixes them. */
        fun over(top: Int, under: Int, cover: Float): Int = listOf(16, 8, 0).fold(0xFF shl 24) { all, shift ->
            all or (((top shr shift and 0xFF) * cover + (under shr shift and 0xFF) * (1 - cover)).roundToInt() shl shift)
        }

        /** In CIELAB, where a grey is 0 and a full red about 100. */
        const val STRONG = 30

        /** The colour Android gives a phone whose wallpaper has none to offer. */
        const val ANDROID_BLUE = 0xFF1B6EF3.toInt()

        /** Degrees on the colour wheel. */
        const val FAR_FROM_BLUE = 30
        val BLUE_BY_CHOICE = setOf("light")

        /** How far a colour is from grey: CIELAB chroma. */
        fun chroma(argb: Int): Double {
            fun linear(channel: Int): Double {
                val v = channel / 255.0
                return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
            }

            fun curve(t: Double) = if (t > 216.0 / 24389.0) cbrt(t) else (24389.0 / 27.0 * t + 16.0) / 116.0
            val r = linear(argb shr 16 and 0xFF)
            val g = linear(argb shr 8 and 0xFF)
            val b = linear(argb and 0xFF)
            val x = curve((0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047)
            val y = curve(0.2126729 * r + 0.7151522 * g + 0.0721750 * b)
            val z = curve((0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883)
            return hypot(500.0 * (x - y), 200.0 * (y - z))
        }

        /** Where a colour is on the colour wheel, in degrees: red 0, green 120, blue 240. */
        fun hue(argb: Int): Float {
            val r = (argb shr 16 and 0xFF) / 255f
            val g = (argb shr 8 and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            val most = maxOf(r, g, b)
            val span = most - minOf(r, g, b)
            if (span == 0f) return 0f
            val sixth = when (most) {
                r -> (g - b) / span
                g -> 2f + (b - r) / span
                else -> 4f + (r - g) / span
            }
            return (sixth * 60f + 360f) % 360f
        }

        fun hueApart(a: Float, b: Float): Float = abs(a - b).let { minOf(it, 360f - it) }
    }
}
