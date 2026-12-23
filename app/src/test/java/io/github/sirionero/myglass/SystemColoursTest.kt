package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.huesApart
import io.github.sirionero.myglass.theme.isGrey
import io.github.sirionero.myglass.theme.seen
import io.github.sirionero.myglass.theme.systemColours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SystemColoursTest {
    private fun colour(hex: String) = hexToArgb(hex)!!

    private val orange = colour("#FF8A4C")
    private val deep = colour("#20618D")
    private val sky = colour("#5AB4F0")

    /** The dark theme's own: its third colour is also one of the accents it offers. */
    private val theme = listOf(orange, deep, sky)
    private val violet = colour("#C3A6FF")
    private val photo = listOf(colour("#2E7D32"), colour("#8D6E63"), colour("#FBC02D"))
    private val grey = colour("#808080")
    private val white = colour("#FFFFFF")
    private val black = colour("#000000")

    @Test
    fun `a theme alone gives its colours as they are written`() {
        assertEquals(theme, systemColours(null, emptyList(), theme))
        val builtIn = File("src/main/assets/themes").listFiles().orEmpty().filter { it.extension == "json" }
            .map { GlassJson.decodeFromString<GlassTheme>(it.readText()) }
        assertEquals(3, builtIn.size)
        for (one in builtIn) {
            val written = one.system.map(::colour)
            assertEquals(one.id, written, systemColours(null, emptyList(), written))
        }
    }

    @Test
    fun `the accent chosen by hand comes first, and the theme's first colour is not behind it`() {
        assertEquals(listOf(violet, deep, sky), systemColours(violet, emptyList(), theme))
    }

    @Test
    fun `a photo comes before the theme, and the accent before the photo`() {
        assertEquals(photo, systemColours(null, photo, theme))
        assertEquals(listOf(violet, photo[1], photo[2]), systemColours(violet, photo, theme))
    }

    @Test
    fun `a photo of few colours is filled with the theme's, but not with its first`() {
        assertEquals(listOf(photo[0], deep, sky), systemColours(null, listOf(photo[0]), theme))
        assertEquals(listOf(violet, deep, sky), systemColours(violet, listOf(photo[0]), theme))
    }

    @Test
    fun `a colour is given once`() {
        assertEquals(listOf(orange, deep), systemColours(null, emptyList(), listOf(orange, orange, deep, orange)))
        assertEquals(listOf(sky, deep), systemColours(sky, emptyList(), theme))
        assertEquals(listOf(orange, deep, sky), systemColours(orange, emptyList(), theme))
        val seeThrough = (orange and 0xFFFFFF) or (0x80 shl 24)
        assertEquals(listOf(orange), systemColours(null, emptyList(), listOf(seeThrough, orange)))
    }

    @Test
    fun `greys are skipped, because Android throws them away`() {
        for (one in listOf(grey, white, black, colour("#F4F4F2"), colour("#1C1C1E"))) assertTrue(isGrey(one))
        for (one in theme + violet + photo) assertFalse(isGrey(one))
        assertEquals(theme, systemColours(grey, emptyList(), theme))
        assertEquals(listOf(deep, sky), systemColours(null, listOf(grey, white), listOf(black, deep, sky)))
        assertEquals(listOf(photo[0], deep, sky), systemColours(black, listOf(white, photo[0]), listOf(grey, orange, deep, sky)))
    }

    @Test
    fun `nothing but greys is given as it is, and Android uses its own blue`() {
        assertEquals(listOf(grey, white), systemColours(null, emptyList(), listOf(grey, white)))
        assertEquals(listOf(black, grey, white), systemColours(black, listOf(grey), listOf(grey, white, black)))
        assertEquals(emptyList<Int>(), systemColours(null, emptyList(), emptyList()))
    }

    @Test
    fun `a theme with one colour`() {
        val one = listOf(colour("#C2185B"))
        assertEquals(one, systemColours(null, emptyList(), one))
        assertEquals(listOf(violet), systemColours(violet, emptyList(), one))
        assertEquals(photo, systemColours(null, photo, one))
    }

    @Test
    fun `never more than three`() {
        assertEquals(3, systemColours(violet, photo, theme).size)
        assertEquals(3, systemColours(null, photo + violet, theme).size)
    }

    @Test
    fun `a colour that came first before is never behind another`() {
        assertEquals(listOf(sky, deep), systemColours(sky, emptyList(), theme, setOf(orange)))
        assertEquals(listOf(violet, deep), systemColours(violet, emptyList(), theme, setOf(orange, sky)))
        assertEquals(listOf(orange, deep), systemColours(null, emptyList(), theme, setOf(orange, sky, violet)))
        // The same colour, however it was written.
        assertEquals(listOf(violet, deep), systemColours(violet, emptyList(), theme, setOf(sky and 0xFFFFFF)))
    }

    /** Android keeps the colour it has for as long as it is among the ones it is given. */
    @Test
    fun `whatever changes, the old first colour goes unless it stays first`() {
        val other = listOf(colour("#A6E22E"), sky, orange)
        val steps = listOf(
            Triple(null, emptyList(), theme),
            Triple(sky, emptyList(), theme),
            Triple(violet, emptyList(), theme),
            Triple(violet, photo, theme),
            Triple(null, photo, theme),
            Triple(null, listOf(deep, photo[0], orange), theme),
            Triple(null, emptyList(), theme),
            Triple(null, emptyList(), other),
            Triple(orange, emptyList(), other),
            Triple(deep, listOf(violet, sky), other),
            Triple(null, emptyList(), theme),
        )
        var before = emptySet<Int>()
        var last: List<Int>? = null
        for ((accent, picture, own) in steps) {
            val now = systemColours(accent, picture, own, before)
            val wanted = listOfNotNull(accent).plus(picture).plus(own).first()
            assertEquals(wanted, now.first())
            last?.let { old -> assertTrue("$old then $now", old.first() == now.first() || old.first() !in now) }
            // Told again, it is the same: what came first now doesn't change what is given now.
            assertEquals(now, systemColours(accent, picture, own, before + now.first()))
            before = before + now.first()
            last = now
        }
    }

    @Test
    fun `a colour is seen as Android sees it`() {
        // CAM16 in Android's default viewing conditions: the values of its own tests.
        val known = mapOf(0xFFFF0000.toInt() to (27.4 to 113.4), 0xFF00FF00.toInt() to (142.1 to 108.4), 0xFF0000FF.toInt() to (282.8 to 87.2))
        for ((argb, hueAndChroma) in known) {
            assertEquals(hueAndChroma.first, seen(argb).hue, 0.1)
            assertEquals(hueAndChroma.second, seen(argb).chroma, 0.1)
        }
        assertEquals(0.0, seen(black).chroma, 0.001)
        assertEquals(2.9, seen(white).chroma, 0.1)
        assertEquals(20.0, huesApart(350.0, 10.0), 1e-9)
        assertEquals(180.0, huesApart(90.0, 270.0), 1e-9)
        assertEquals(0.0, huesApart(123.0, 123.0), 1e-9)
    }
}
