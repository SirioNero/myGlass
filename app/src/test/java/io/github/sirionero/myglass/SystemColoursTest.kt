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
import kotlin.math.abs

class SystemColoursTest {
    private fun colour(hex: String) = hexToArgb(hex)!!

    /** How a colour is told when it isn't the first: a hair off, in the last bit of its blue. */
    private fun off(argb: Int) = argb xor 1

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

    /**
     * The themes that come with the app, however many they are: one added tomorrow is tried here too. What is
     * wrong with the colours of a file BuiltInThemesTest says; here, what Android is told of them.
     */
    private val builtIn = File("src/main/assets/themes").listFiles().orEmpty().filter { it.extension == "json" }
        .map { GlassJson.decodeFromString<GlassTheme>(it.readText()) }.filter { it.problem() == null }

    @Test
    fun `a theme alone gives its first colour as it is written, and the others a hair off`() {
        assertEquals(listOf(orange, off(deep), off(sky)), systemColours(null, emptyList(), theme))
        assertTrue("no theme of the app was read", builtIn.isNotEmpty())
        for (one in builtIn) {
            val written = one.system.map(::colour)
            val told = systemColours(null, emptyList(), written)
            val strong = written.filterNot(::isGrey)
            if (strong.isEmpty()) {
                assertEquals(one.id, written.distinct().take(3), told)
                continue
            }
            assertEquals(one.id, strong.first(), told.first())
            assertEquals(one.id, minOf(3, strong.distinct().size), told.size)
            assertTrue("${one.id}: $told", told.drop(1).all { off(it) in strong && it !in written })
        }
    }

    @Test
    fun `a hair off is nothing an eye sees`() {
        for (one in theme + violet + photo) {
            assertEquals(one and 0xFFFFFF00.toInt(), off(one) and 0xFFFFFF00.toInt())
            assertEquals(1, abs((one and 0xFF) - (off(one) and 0xFF)))
            // As Android weighs colours, far less than what it takes for two of them to be different: 15 degrees of hue.
            assertEquals(seen(one).hue, seen(off(one)).hue, 3.0)
            assertEquals(seen(one).chroma, seen(off(one)).chroma, 1.0)
        }
    }

    @Test
    fun `the accent chosen by hand comes first`() {
        assertEquals(listOf(violet, off(orange), off(deep)), systemColours(violet, emptyList(), theme))
    }

    @Test
    fun `a photo comes before the theme, and the accent before the photo`() {
        assertEquals(listOf(photo[0], off(photo[1]), off(photo[2])), systemColours(null, photo, theme))
        assertEquals(listOf(violet, off(photo[0]), off(photo[1])), systemColours(violet, photo, theme))
    }

    @Test
    fun `a photo of few colours is filled with the theme's`() {
        assertEquals(listOf(photo[0], off(orange), off(deep)), systemColours(null, listOf(photo[0]), theme))
        assertEquals(listOf(violet, off(photo[0]), off(orange)), systemColours(violet, listOf(photo[0]), theme))
    }

    @Test
    fun `a colour is given once`() {
        assertEquals(listOf(orange, off(deep)), systemColours(null, emptyList(), listOf(orange, orange, deep, orange)))
        assertEquals(listOf(sky, off(orange), off(deep)), systemColours(sky, emptyList(), theme))
        assertEquals(listOf(orange, off(deep), off(sky)), systemColours(orange, emptyList(), theme))
        val seeThrough = (orange and 0xFFFFFF) or (0x80 shl 24)
        assertEquals(listOf(orange), systemColours(null, emptyList(), listOf(seeThrough, orange)))
    }

    @Test
    fun `greys are skipped, because Android throws them away`() {
        for (one in listOf(grey, white, black, colour("#F4F4F2"), colour("#1C1C1E"))) assertTrue(isGrey(one))
        for (one in theme + violet + photo) assertFalse(isGrey(one))
        assertEquals(listOf(orange, off(deep), off(sky)), systemColours(grey, emptyList(), theme))
        assertEquals(listOf(deep, off(sky)), systemColours(null, listOf(grey, white), listOf(black, deep, sky)))
        assertEquals(listOf(photo[0], off(orange), off(deep)), systemColours(black, listOf(white, photo[0]), listOf(grey, orange, deep, sky)))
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
        assertEquals(listOf(violet, off(one[0])), systemColours(violet, emptyList(), one))
        assertEquals(listOf(photo[0], off(photo[1]), off(photo[2])), systemColours(null, photo, one))
    }

    @Test
    fun `never more than three`() {
        assertEquals(3, systemColours(violet, photo, theme).size)
        assertEquals(3, systemColours(null, photo + violet, theme).size)
    }

    @Test
    fun `a colour that is a hair off another one is not told behind it`() {
        assertEquals(listOf(orange, off(deep)), systemColours(null, emptyList(), listOf(orange, off(orange), deep)))
        assertEquals(listOf(off(orange), off(deep)), systemColours(off(orange), emptyList(), listOf(orange, deep)))
        assertEquals(listOf(orange), systemColours(null, emptyList(), listOf(orange, off(orange))))
    }

    /**
     * What Android does with the colours of a wallpaper, where it remembers the one it took: it keeps the colour it
     * has for as long as it is among the ones it is given.
     */
    private fun android(has: Int, given: List<Int>) = if (has in given) has else given.first()

    @Test
    fun `whatever was chosen before, Android takes the colour that comes first now`() {
        val other = listOf(colour("#A6E22E"), sky, orange)
        val choices = buildList {
            for (own in listOf(theme, other, listOf(colour("#C2185B")), listOf(grey, deep, violet)))
                for (picture in listOf(emptyList(), photo, listOf(deep, photo[0], orange), listOf(photo[0]), listOf(white, sky)))
                    for (accent in listOf(null, sky, violet, orange, deep, photo[1], grey)) add(Triple(accent, picture, own))
        }
        for ((accent, picture, own) in choices) {
            val before = systemColours(accent, picture, own)
            val wanted = (listOfNotNull(accent) + picture + own).first { !isGrey(it) }
            assertEquals(wanted, before.first())
            // None of the others is, as it is written, a colour that these same choices could put first.
            assertTrue("$before", before.drop(1).none { it in listOfNotNull(accent) + picture + own })
            for ((nextAccent, nextPicture, nextOwn) in choices) {
                val now = systemColours(nextAccent, nextPicture, nextOwn)
                assertEquals("$before then $now", now.first(), android(before.first(), now))
            }
        }
    }

    /**
     * The same on the themes that come with the app, as their files are: from each to each, with nothing chosen by
     * hand, with every colour a theme offers as the accent, with and without a photo.
     */
    @Test
    fun `from a theme of the app to another, Android takes the colour that comes first now`() {
        val choices = builtIn.flatMap { one ->
            val own = one.system.map(::colour)
            val accents = listOf(null) + (one.palette + one.accent).map(::colour).distinct()
            accents.flatMap { accent ->
                listOf(emptyList(), photo).map { picture ->
                    "${one.id} ${accent?.let(Integer::toHexString)} ${picture.size}" to systemColours(accent, picture, own)
                }
            }
        }.filter { (_, told) -> told.isNotEmpty() }
        assertTrue(choices.size >= builtIn.size)
        for ((from, before) in choices) {
            for ((to, now) in choices) assertEquals("$from, then $to", now.first(), android(before.first(), now))
        }
        // A colour that a theme offers, chosen by hand, is the one that comes first, whatever the photo.
        for (one in builtIn) {
            for (accent in (one.palette + one.accent).map(::colour).filterNot(::isGrey)) {
                assertEquals(one.id, accent, systemColours(accent, emptyList(), one.system.map(::colour)).first())
                assertEquals(one.id, accent, systemColours(accent, photo, one.system.map(::colour)).first())
            }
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
