package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.iconLooks
import io.github.sirionero.myglass.apps.ofOtherLooks
import io.github.sirionero.myglass.apps.ofOtherShapes
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import org.junit.Assert.assertEquals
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

    /** What an icon is kept under with this shape chosen, 180 pixels wide: on glass it is cut as the glass is. */
    private fun worn(of: String, look: IconLook, shape: IconShape) = "$of|$look|180|${if (look == IconLook.Glass) shape.onGlass else shape}"

    @Test
    fun `back to the first shape the icons of the shape that was left go`() {
        val names = listOf("$phone|Colour|180|Circle", "$phone|Glass|180|Circle", "$notes|Colour|126|Drop", "$notes|Glass|74|Circle|bare")
        assertEquals(names, ofOtherShapes(names, IconShape.Squircle))
    }

    @Test
    fun `a circle, a drop and a hexagon have the same icons on glass, and they stay`() {
        val circles = listOf("$phone|Glass|180|Circle", "$notes|Glass|126|Circle", "$phone|Glass|74|Circle|bare", "$notes/pin#0|77|Glass|180|Circle")
        for (chosen in listOf(IconShape.Circle, IconShape.Drop, IconShape.Hexagon)) assertEquals(emptyList<String>(), ofOtherShapes(circles, chosen))
        // A square is another shape on glass too.
        assertEquals(circles, ofOtherShapes(circles, IconShape.Square))
    }

    @Test
    fun `the icons that are pictures go with their shape, also from a drop to a hexagon`() {
        val drops = listOf("$phone|Colour|180|Drop", "$notes|Colour|126|Drop", "$phone|Colour|74|Drop|bare", "$notes/pin#0|77|Colour|180|Drop")
        assertEquals(emptyList<String>(), ofOtherShapes(drops, IconShape.Drop))
        assertEquals(drops, ofOtherShapes(drops, IconShape.Hexagon))
        // By day they are pictures and by night on glass: each kind by its own shape.
        assertEquals(drops, ofOtherShapes(drops + "$phone|Glass|180|Circle", IconShape.Hexagon))
        // The circle of a picture is not the one of the glass under a drop.
        assertEquals(listOf("$phone|Colour|180|Circle"), ofOtherShapes(listOf("$phone|Colour|180|Circle", "$phone|Glass|180|Circle"), IconShape.Drop))
    }

    @Test
    fun `from any shape to any other the icons that go are those that are not asked for again`() {
        for (was in IconShape.entries) for (chosen in IconShape.entries) {
            val names = IconLook.entries.map { worn(phone, it, was) }
            val asked = IconLook.entries.map { worn(phone, it, chosen) }
            assertEquals("$was, then $chosen", names - asked.toSet(), ofOtherShapes(names, chosen))
        }
    }

    @Test
    fun `with no icons kept in a shape there are none to let go`() {
        for (chosen in IconShape.entries) assertEquals(emptyList<String>(), ofOtherShapes(emptyList(), chosen))
    }
}
