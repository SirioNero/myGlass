package io.github.sirionero.myglass

import io.github.sirionero.myglass.system.PhoneStyle
import io.github.sirionero.myglass.system.Place
import io.github.sirionero.myglass.system.Reach
import io.github.sirionero.myglass.system.allSet
import io.github.sirionero.myglass.system.faint
import io.github.sirionero.myglass.system.reach
import io.github.sirionero.myglass.system.readPhoneStyle
import io.github.sirionero.myglass.system.toDo
import io.github.sirionero.myglass.system.toSee
import io.github.sirionero.myglass.theme.hexToArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReachTest {
    private fun colour(hex: String) = hexToArgb(hex)!!

    private val orange = colour("#FF8A4C")
    private val deep = colour("#20618D")
    private val given = listOf(orange, deep, colour("#5AB4F0"))

    /** Colours of a palette built from the orange: the accent has its hue, the neutral is a little off it. */
    private val orangeAccent = colour("#B3683D")
    private val orangeNeutral = colour("#8E7F72")

    /** An accent some ways of building a palette turn far from the colour it comes from. */
    private val turned = colour("#6F58C9")

    /** Colours of the palette Android comes with. */
    private val stockAccent = colour("#3B73D6")
    private val stockNeutral = colour("#70777F")
    private val grey = colour("#757575")

    private val fromWallpaper = PhoneStyle(fromWallpaper = true, fromLock = false, style = null, seed = null)
    private val key = "android.theme.customization."

    @Test
    fun `the setting is read as Android writes it`() {
        // Android 13 to 15, after a wallpaper has given its colours.
        assertEquals(
            fromWallpaper,
            readPhoneStyle("""{"${key}color_source":"home_wallpaper","${key}color_both":"1","_applied_timestamp":1766000000000}"""),
        )
        // The theme service that came after: it writes everything, always.
        assertEquals(
            PhoneStyle(true, false, "EXPRESSIVE", colour("#B1611C")),
            readPhoneStyle(
                """{"${key}system_palette":"B1611C","${key}accent_color":"B1611C","${key}seed_color_list":["B1611C","20618D"],""" +
                    """"${key}color_source":"home_wallpaper","${key}theme_style":"EXPRESSIVE","_applied_timestamp":1766000000000}""",
            ),
        )
        assertEquals(PhoneStyle(false, false, "TONAL_SPOT", colour("#1B6EF3")), readPhoneStyle("""{"${key}color_source":"preset","${key}theme_style":"tonal_spot","${key}system_palette":"#ff1b6ef3"}"""))
        assertEquals(PhoneStyle(true, true, null, null), readPhoneStyle("""{"${key}color_source":"lock_wallpaper"}"""))
        // What isn't understood isn't said.
        assertEquals(PhoneStyle(null, false, "VIBRANT", null), readPhoneStyle("""{"${key}color_source":"something new","${key}theme_style":"VIBRANT","${key}system_palette":"no colour"}"""))
        assertEquals(PhoneStyle(null, false, null, null), readPhoneStyle("""{"${key}color_source":7,"${key}theme_style":null,"${key}system_palette":{"a":1},"${key}color_index":"2"}"""))
    }

    @Test
    fun `a setting that isn't the expected one says nothing`() {
        for (odd in listOf(null, "", "  ", "null", "[]", "12", "{}", "{", "not json", """{"other":"thing"}""", """{"_applied_timestamp":1}""", """["${key}color_source"]""")) {
            assertNull(odd, readPhoneStyle(odd))
        }
    }

    @Test
    fun `in use when the palette has the hue of the first colour`() {
        assertEquals(Reach.InUse, reach(Place.Both, given, fromWallpaper, orangeAccent, orangeNeutral))
        assertEquals(Reach.InUse, reach(Place.Home, given, null, orangeAccent, grey))
        // The accent turned away, the neutral still tells.
        assertEquals(Reach.InUse, reach(Place.Both, given, fromWallpaper, turned, orangeNeutral))
        // On Android 13 to 15 the lock screen's wallpaper can be the one that gives them.
        assertEquals(Reach.InUse, reach(Place.Lock, given, fromWallpaper.copy(fromLock = true), orangeAccent, orangeNeutral))
    }

    @Test
    fun `almost the ones Android comes with`() {
        val light = listOf(colour("#1F7AE0"), colour("#FF9170"), colour("#62AEE6"))
        assertEquals(Reach.AlmostStock, reach(Place.Both, light, fromWallpaper, stockAccent, stockNeutral))
        assertEquals(Reach.AlmostStock, reach(Place.Both, light, null, stockAccent, stockNeutral))
        // A blue of another kind is not.
        assertEquals(Reach.InUse, reach(Place.Both, listOf(deep), fromWallpaper, colour("#4A6FB0"), stockNeutral))
    }

    @Test
    fun `arriving when the palette is still another one`() {
        assertEquals(Reach.Arriving, reach(Place.Both, given, fromWallpaper, stockAccent, stockNeutral))
        assertEquals(Reach.Arriving, reach(Place.Home, given, fromWallpaper.copy(style = "VIBRANT"), stockAccent, grey))
        // The colour Android holds is the one given before, and is not given any more: it goes.
        assertEquals(Reach.Arriving, reach(Place.Both, given, fromWallpaper.copy(seed = colour("#A6E22E")), colour("#7C8F45"), colour("#777A6C")))
        // Where Android takes its colours from can't be read: it is said with less certainty.
        assertEquals(Reach.Unsure, reach(Place.Both, given, null, stockAccent, stockNeutral))
    }

    @Test
    fun `another colour is chosen in the phone's settings`() {
        assertEquals(Reach.Other, reach(Place.Both, given, fromWallpaper.copy(fromWallpaper = false), stockAccent, stockNeutral))
        // One of the other colours given: Android keeps it for as long as it is given.
        assertEquals(Reach.Other, reach(Place.Both, given, fromWallpaper.copy(seed = deep and 0xFFFFFF), colour("#4A6FB0"), stockNeutral))
        // Chosen there, and nothing in the palette tells of what.
        assertEquals(Reach.Other, reach(Place.Both, given, fromWallpaper.copy(fromWallpaper = false), grey, grey))
        assertEquals(Reach.Other, reach(Place.Home, given, fromWallpaper.copy(fromWallpaper = false), null, null))
    }

    @Test
    fun `the lock screen's wallpaper gives the colours`() {
        val lock = fromWallpaper.copy(fromLock = true)
        assertEquals(Reach.FromLock, reach(Place.Home, given, lock, stockAccent, stockNeutral))
        assertEquals(Reach.Arriving, reach(Place.Both, given, lock, stockAccent, stockNeutral))
    }

    @Test
    fun `nothing is said when nothing can be told`() {
        assertNull(reach(Place.None, given, fromWallpaper, orangeAccent, orangeNeutral))
        assertNull(reach(Place.Both, emptyList(), fromWallpaper, orangeAccent, orangeNeutral))
        // A palette with no colour in it, or one that can't be read.
        assertNull(reach(Place.Both, given, fromWallpaper.copy(style = "MONOCHROMATIC"), grey, grey))
        assertNull(reach(Place.Both, given, fromWallpaper, null, null))
        assertNull(reach(Place.Both, given, null, null, null))
        // Only on the lock screen: where the Home's wallpaper gives the colours they never come.
        assertNull(reach(Place.Lock, given, fromWallpaper, stockAccent, stockNeutral))
    }

    @Test
    fun `a grey gives Android nothing to build from`() {
        assertEquals(Reach.Grey, reach(Place.Both, listOf(colour("#808080"), colour("#FFFFFF")), fromWallpaper, stockAccent, stockNeutral))
        assertEquals(Reach.Grey, reach(Place.Home, listOf(colour("#1C1C1E")), null, null, null))
    }

    @Test
    fun `what is left to do is counted, and what Android does by itself isn't`() {
        // As on a phone where myGlass has just been installed: there is nothing to say of the colours yet.
        assertEquals(2, toDo(false, Place.None, null))
        assertEquals(1, toDo(true, Place.None, null))
        assertEquals(1, toDo(false, Place.Both, Reach.InUse))
        for (place in listOf(Place.Both, Place.Home)) {
            for (done in listOf(Reach.InUse, Reach.AlmostStock, Reach.Arriving, Reach.Unsure, Reach.Grey, null)) assertEquals("$place, $done", 0, toDo(true, place, done))
            for (left in listOf(Reach.Other, Reach.FromLock)) assertEquals("$place, $left", 1, toDo(true, place, left))
        }
        // Behind the lock screen alone it isn't behind the Home.
        assertEquals(1, toDo(true, Place.Lock, Reach.InUse))
        assertEquals(3, toDo(false, Place.Lock, Reach.Other))
    }

    @Test
    fun `all is in place only once the phone has told what became of the colours`() {
        for (place in listOf(Place.Both, Place.Home)) {
            for (told in listOf(Reach.InUse, Reach.AlmostStock, Reach.Arriving, Reach.Grey)) {
                assertTrue("$place, $told", allSet(true, place, told))
                assertFalse("$place, $told", toSee(true, place, told))
            }
            // The phone doesn't say where it takes its colours from: nobody has anything to do, and nobody can say that it is done.
            assertEquals(0, toDo(true, place, Reach.Unsure))
            assertFalse("$place", allSet(true, place, Reach.Unsure))
            assertTrue("$place", toSee(true, place, Reach.Unsure))
            // Nothing can be told of them, as in a palette with no colour in it: there is nothing to see to either.
            assertEquals(0, toDo(true, place, null))
            assertFalse("$place", allSet(true, place, null))
            assertFalse("$place", toSee(true, place, null))
        }
        // With something left to do it is not, whatever the phone says of the rest.
        for ((home, place, reach) in listOf(Triple(false, Place.Both, Reach.InUse), Triple(true, Place.Lock, Reach.InUse), Triple(true, Place.None, null), Triple(true, Place.Both, Reach.Other), Triple(true, Place.Home, Reach.FromLock))) {
            assertFalse("$home, $place, $reach", allSet(home, place, reach))
            assertTrue("$home, $place, $reach", toSee(home, place, reach))
        }
    }

    @Test
    fun `colours that hardly show`() {
        for (style in listOf(null, "TONAL_SPOT", "SPRITZ", "MONOCHROMATIC")) {
            val read = fromWallpaper.copy(style = style)
            assertTrue("$style", faint(Place.Both, read, Reach.InUse))
            assertTrue("$style", faint(Place.Home, read, Reach.Arriving))
            assertTrue("$style", faint(Place.Both, read, null))
            assertFalse("$style", faint(Place.Lock, read, Reach.InUse))
            assertFalse("$style", faint(Place.None, read, null))
            for (not in listOf(Reach.Other, Reach.FromLock, Reach.Grey)) assertFalse("$style", faint(Place.Both, read, not))
            assertFalse("$style", faint(Place.Both, read.copy(fromWallpaper = false), null))
        }
        for (style in listOf("VIBRANT", "EXPRESSIVE", "RAINBOW", "FRUIT_SALAD", "CONTENT", "SOMETHING_NEW")) {
            assertFalse(style, faint(Place.Both, fromWallpaper.copy(style = style), Reach.InUse))
        }
        // Not read, not said.
        assertFalse(faint(Place.Both, null, Reach.InUse))
    }
}
