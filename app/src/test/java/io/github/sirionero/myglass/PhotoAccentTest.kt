package io.github.sirionero.myglass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.theme.FROM_PHOTO
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.tuned
import io.github.sirionero.myglass.ui.Theme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The accent that the Home takes from its photo, for who chooses so: the colour of the photo, read on the glass of that Home,
 * and of the Home alone. Who doesn't choose it has the Home of before, and so has one without a photo.
 */
class PhotoAccentTest {
    private val themes = File("src/main/assets/themes").listFiles().orEmpty()
        .filter { it.extension == "json" }
        .map { GlassJson.decodeFromString<GlassTheme>(it.readText()) }

    /** The light of a sunset on the sky, as the most vivid colour of the photo of the Preview is: an orange. */
    private val orange = 0xFFDDAD89.toInt()

    /** Photos, how light each is in all and from how dark to how bright it goes: a dusk, a night, a day. */
    private val photos = listOf(0.42f to 0.12f..0.86f, 0.18f to 0.05f..0.4f, 0.74f to 0.45f..0.95f)

    private fun contrast(one: Int, other: Int): Double {
        fun light(argb: Int): Double {
            fun linear(shift: Int) = ((argb shr shift and 0xFF) / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
            return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
        }
        val a = light(one) + 0.05
        val b = light(other) + 0.05
        return maxOf(a, b) / minOf(a, b)
    }

    private fun hue(argb: Int): Float {
        val r = (argb shr 16 and 0xFF) / 255f
        val g = (argb shr 8 and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val most = maxOf(r, g, b)
        val apart = most - minOf(r, g, b)
        if (apart == 0f) return 0f
        val sixth = when (most) {
            r -> (g - b) / apart
            g -> 2 + (b - r) / apart
            else -> 4 + (r - g) / apart
        }
        return (sixth * 60 + 360) % 360
    }

    /** As a grey, the glass of a Home where it lies on a photo as light as [behind]. */
    private fun pane(home: Theme, behind: Float): Int {
        val glass = home.look.glass
        val tint = brightness(hexToArgb(glass.tint)!!)
        val grey = ((behind + (tint - behind) * glass.cover).coerceIn(0f, 1f) * 255).roundToInt()
        return (0xFF shl 24) or (grey shl 16) or (grey shl 8) or grey
    }

    @Test
    fun `chosen, the accent of the Home is the colour of the photo, read on its glass, and nothing that covers the Home has it`() {
        for (theme in themes) for ((light, picture) in photos) {
            val said = "${theme.id} over a photo $light light"
            val drawn = Theme(theme, light, picture, photo = orange, fromPhoto = true)
            assertNotNull(said, drawn.photoAccent)
            val accent = drawn.photoAccent!!.toArgb()
            assertEquals(said, drawn.photoAccent, drawn.litBy)
            val home = drawn.home
            assertEquals(said, accent, home.accent.toArgb())
            assertEquals(said, drawn.litBy, home.litBy)
            // Its hue, lighter or darker as the glass of that Home asks.
            assertTrue("$said: ${hue(accent)} is not the hue of the photo", abs(hue(accent) - hue(orange)) < 8f)
            assertTrue("$said: it stands out by ${contrast(accent, pane(home, light))}", contrast(accent, pane(home, light)) >= 4.49)
            // And a ring in it is seen wherever it is on the photo, where that is brightest and where it is darkest.
            for (behind in listOf(picture.start, picture.endInclusive)) {
                assertTrue("$said: where the photo is $behind it stands out by ${contrast(accent, pane(home, behind))}", contrast(accent, pane(home, behind)) >= 2.99)
            }
            // The theme stays as it is, for the pages, the menus and the questions over the Home.
            assertEquals(said, Color(hexToArgb(theme.accent)!!), drawn.accent)
            assertSame(said, drawn, home.own)
            assertSame(said, home, home.home)
            assertEquals(said, Color(hexToArgb(theme.accent)!!), home.own.accent)
            // The one thing to do on the Home, «Fine» on its bar, is in that accent too: on a page, the theme's.
            assertEquals(said, home.accent, home.main)
            assertEquals(said, home.onAccent, home.onMain)
            assertEquals(said, drawn.accent, drawn.main)
            assertEquals(said, drawn.onAccent, drawn.onMain)
        }
    }

    @Test
    fun `not chosen, the Home is as it was, and the colour is only there to be chosen`() {
        for (theme in themes) for ((light, picture) in photos) {
            val said = "${theme.id} over a photo $light light"
            val before = Theme(theme, light, picture)
            val drawn = Theme(theme, light, picture, photo = orange)
            assertNotNull(said, drawn.photoAccent)
            assertNull(said, drawn.litBy)
            assertEquals(said, before.home.accent, drawn.home.accent)
            assertEquals(said, before.home.look, drawn.home.look)
            // «Fine» too, in the accent of the theme as it was drawn, on a turned Home as well.
            assertEquals(said, Color(hexToArgb(theme.accent)!!), drawn.home.main)
            assertEquals(said, before.home.onMain, drawn.home.onMain)
            // Where the Home has the glass of the theme it is drawn with the very same theme: not a pixel more.
            if (before.home === before) assertSame(said, drawn, drawn.home)
        }
    }

    @Test
    fun `without a photo, or with one that has no colour, the accent is the theme's though the photo was chosen`() {
        for (theme in themes) {
            val own = Theme(theme, photo = orange, fromPhoto = true)
            assertNull(theme.id, own.photoAccent)
            assertNull(theme.id, own.litBy)
            assertSame(theme.id, own, own.home)
            val grey = Theme(theme, 0.42f, 0.12f..0.86f, photo = null, fromPhoto = true)
            assertNull(theme.id, grey.litBy)
            assertEquals(theme.id, Theme(theme, 0.42f, 0.12f..0.86f).home.accent, grey.home.accent)
        }
    }

    @Test
    fun `the choice of the photo is no colour, so the theme keeps its accent and a turned Home its own`() {
        for (theme in themes) {
            val chosen = theme.tuned(Tuning(accent = FROM_PHOTO))
            assertEquals(theme.id, theme.accent, chosen.accent)
            assertEquals(theme.id, theme.turnedAccent, chosen.turnedAccent)
        }
    }
}
