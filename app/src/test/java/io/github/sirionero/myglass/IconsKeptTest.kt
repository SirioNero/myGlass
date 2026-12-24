package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.iconLooks
import io.github.sirionero.myglass.apps.ofOtherLooks
import io.github.sirionero.myglass.apps.shapeLeft
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IconsKeptTest {
    private val phone = "org.phone/org.phone.Main#0"
    private val notes = "org.notes/org.notes.Start#0"
    private val glass = setOf(IconLook.Glass)
    private val colour = setOf(IconLook.Colour)

    @Test
    fun `off the screen only the icons of the look in use stay`() {
        val names = listOf("$phone|Colour|180", "$phone|Glass|180", "$notes|Glass|126", "$notes|Colour|126")
        assertEquals(listOf("$phone|Colour|180", "$notes|Colour|126"), ofOtherLooks(names, glass))
        assertEquals(listOf("$phone|Glass|180", "$notes|Glass|126"), ofOtherLooks(names, colour))
    }

    @Test
    fun `an icon cut to another shape says its look one place earlier`() {
        val names = listOf("$phone|Colour|180|Circle", "$phone|Glass|180|Circle", "$notes|Glass|126|Drop")
        assertEquals(listOf("$phone|Colour|180|Circle"), ofOtherLooks(names, glass))
    }

    @Test
    fun `with one look in use nothing goes`() {
        val names = listOf("$phone|Glass|180", "$notes|Glass|126", "$notes|Glass|180")
        assertEquals(emptyList<String>(), ofOtherLooks(names, glass))
    }

    @Test
    fun `a name that says no look goes`() {
        assertEquals(listOf("180"), ofOtherLooks(listOf("180", "$phone|Glass|180"), glass))
    }

    @Test
    fun `with two looks in use the icons of both stay`() {
        val names = listOf("$phone|Colour|180", "$phone|Glass|180", "$notes|Glass|126|Circle", "$notes|Colour|126|Drop")
        assertEquals(emptyList<String>(), ofOtherLooks(names, setOf(IconLook.Colour, IconLook.Glass)))
    }

    @Test
    fun `a name says its look wherever it is, with more said before it and after it`() {
        // As a shortcut that an app asked to have on the Home is kept: a part more for its picture, and one for the icon
        // without the sign of its app.
        val names = listOf("$phone|Glass|126|bare", "$phone|Glass|126|Circle|bare", "$notes/pin#0|77|Glass|180", "$notes/pin#0|77|Glass|180|Drop|bare")
        assertEquals(emptyList<String>(), ofOtherLooks(names, glass))
        assertEquals(names, ofOtherLooks(names, colour))
    }

    private fun theme(id: String, icons: IconLook) =
        GlassTheme(id, mapOf("en" to id), dark = id == "night", wallpaper = "$id.webp", ink = "#FFFFFF", accent = "#00FF00", icons = icons)

    private val themes = listOf(theme("day", IconLook.Colour), theme("night", IconLook.Glass), theme("other", IconLook.Glass))

    @Test
    fun `the icons have the look of the theme in use`() {
        assertEquals(colour, Settings(theme = "day").iconLooks(themes))
        assertEquals(glass, Settings(theme = "night").iconLooks(themes))
        // The two themes for the day and the night are of no account until the phone is followed.
        assertEquals(colour, Settings(theme = "day", day = "day", night = "night").iconLooks(themes))
    }

    @Test
    fun `with a theme by day and another by night the icons have the looks of both`() {
        val followed = Settings(theme = "other", follow = true, day = "day", night = "night")
        assertEquals(setOf(IconLook.Colour, IconLook.Glass), followed.iconLooks(themes))
        // Two themes whose icons are drawn in the same way have one look.
        assertEquals(glass, followed.copy(day = "other").iconLooks(themes))
    }

    @Test
    fun `a look chosen by hand is the one of every theme`() {
        val followed = Settings(follow = true, day = "day", night = "night", icons = IconLook.Colour)
        assertEquals(colour, followed.iconLooks(themes))
    }

    @Test
    fun `back to the first shape the icons of the shape that was left go`() {
        assertTrue(shapeLeft(kept = IconShape.Circle, chosen = IconShape.Squircle))
        assertTrue(shapeLeft(kept = IconShape.Circle, chosen = IconShape.Drop))
        assertFalse(shapeLeft(kept = IconShape.Circle, chosen = IconShape.Circle))
    }

    @Test
    fun `with no icons kept in a shape there are none to let go`() {
        assertFalse(shapeLeft(kept = null, chosen = IconShape.Squircle))
        assertFalse(shapeLeft(kept = null, chosen = IconShape.Circle))
    }
}
