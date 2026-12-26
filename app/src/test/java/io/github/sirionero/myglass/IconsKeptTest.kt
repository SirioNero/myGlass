package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconName
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.IconSides
import io.github.sirionero.myglass.apps.Plated
import io.github.sirionero.myglass.apps.Sides
import io.github.sirionero.myglass.apps.iconLooks
import io.github.sirionero.myglass.apps.iconPlates
import io.github.sirionero.myglass.apps.ofOldPins
import io.github.sirionero.myglass.apps.ofOtherLooks
import io.github.sirionero.myglass.apps.ofOtherPlates
import io.github.sirionero.myglass.apps.ofOtherShapes
import io.github.sirionero.myglass.apps.ofOtherSides
import io.github.sirionero.myglass.apps.pinArt
import io.github.sirionero.myglass.apps.pinKey
import io.github.sirionero.myglass.glass.ON_DARK
import io.github.sirionero.myglass.glass.ON_LIGHT
import io.github.sirionero.myglass.glass.overPhoto
import io.github.sirionero.myglass.glass.veilOver
import io.github.sirionero.myglass.glass.veiled
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Plates
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.iconPlates
import io.github.sirionero.myglass.theme.turnedPlates
import org.junit.Assert.assertEquals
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
    fun `off the screen the icons of a size that the Home has not go`() {
        val site = pinArt(pinKey("org.web", "a|b#1", 0), 77)
        val home = listOf("$phone|Colour|158", "$phone|Glass|158|Circle", "$notes|Colour|189", "$site|Colour|158", "$site|Glass|158|Drop")
        // Tried in Aspetto, drawn there in small, in a list of another page, bare in a menu.
        val others = listOf("$phone|Colour|205", "$phone|Glass|205|Circle", "$notes|Colour|79", "$phone|Colour|116|Drop", "$site|Glass|74|bare", "$site|Glass|74|Circle|bare")
        assertEquals(others, ofOtherSides(home + others, setOf(158, 189)))
        // The number in the name of a shortcut, or in its picture's, is not a size.
        assertEquals(listOf("$site|Colour|158"), ofOtherSides(listOf("$site|Colour|158"), setOf(77)))
    }

    @Test
    fun `before there has been a Home no size is of another`() {
        assertEquals(emptyList<String>(), ofOtherSides(listOf("$phone|Colour|158", "$phone|Glass|205|Circle"), IconSides().now))
    }

    @Test
    fun `a size that was tried is no longer one of the Home`() {
        val sides = IconSides()
        sides.seen(setOf(158, 189), "4 by 6")
        assertEquals(setOf(158, 189), sides.now)
        sides.seen(setOf(205, 189), "4 by 6, larger icons")
        sides.seen(setOf(110, 189), "4 by 6, smaller icons")
        assertEquals(setOf(110, 189), sides.now)
        // Said again at every turn, it is one and the same.
        sides.seen(setOf(158, 189), "4 by 6")
        sides.seen(setOf(158, 189), "4 by 6")
        assertEquals(setOf(158, 189), sides.now)
    }

    @Test
    fun `a phone that folds has the icons of its two screens, and of no third one`() {
        val sides = IconSides()
        sides.seen(setOf(158, 189), "4 by 6")
        sides.seen(setOf(173, 189), "4 by 6")
        assertEquals(setOf(158, 173, 189), sides.now)
        sides.seen(setOf(158, 189), "4 by 6")
        assertEquals(setOf(158, 173, 189), sides.now)
        sides.seen(setOf(140, 189), "4 by 6")
        assertEquals(setOf(140, 158, 189), sides.now)
        // Another measure, on whichever of them: those of the one before are of no use on either.
        sides.seen(setOf(120, 189), "5 by 7")
        assertEquals(setOf(120, 189), sides.now)
    }

    @Test
    fun `the icons of a shortcut go with the picture they were drawn from, and those of the apps are not looked at`() {
        val site = pinKey("org.web", "a|b#1", 0)
        val action = pinKey("org.notes", "new", 0)
        val shown = listOf("${pinArt(site, 77)}|Glass|158", "${pinArt(site, 77)}|Glass|189|Drop", "$notes|Glass|158", "$phone|Colour|158|Circle")
        // Of the picture before this one, or of an action whose menu has gone.
        val gone = listOf("${pinArt(site, 7)}|Glass|158", "${pinArt(site, 771)}|Glass|158", "${pinArt(action, 78)}|Glass|74|bare", "${pinArt(action, 78)}|Glass|158|Drop")
        assertEquals(gone, ofOldPins(shown + gone, setOf(pinArt(site, 77))))
        assertEquals(shown.take(2) + gone, ofOldPins(shown + gone, emptySet()))
        assertEquals(emptyList<String>(), ofOldPins(shown + gone, setOf(pinArt(site, 7), pinArt(site, 77), pinArt(site, 771), pinArt(action, 78))))
    }

    /** The names that an icon may have once it is drawn: with no plate in it, on its light one, and on its dark one. */
    private fun names(art: String, plates: Plates, drawn: String) = IconName(art, plates, drawn, Sides()).let { name -> Plated.entries.map(name::of) }

    /** Of a light theme, and of a dark one. */
    private val light = themes[0].iconPlates
    private val dark = themes[1].iconPlates

    @Test
    fun `an old icon has the same names in every theme, light or dark, and on one of its plates it is the same picture`() {
        assertTrue(light.light)
        assertTrue(!dark.light)
        val warm = themes[0].copy(id = "warm", glass = GlassLook(tint = "#FFD090")).iconPlates
        assertEquals(listOf("$phone|Colour|180", "$phone|on light|Colour|180", "$phone|on dark|Colour|180"), names(phone, light, "Colour|180"))
        assertEquals(names(phone, light, "Colour|180"), names(phone, dark, "Colour|180"))
        assertEquals(names(phone, light, "Colour|180"), names(phone, warm, "Colour|180"))
        assertEquals("$phone|on dark|Colour|74|Circle|bare", names(phone, warm, "Colour|74|Circle|bare").last())
    }

    @Test
    fun `an icon is looked for with no plate, on the side of the theme, and on the other only once it is known to lie there`() {
        val sides = Sides()
        val (plain, onLight, onDark) = names(phone, light, "Colour|180")
        val inLight = IconName(phone, light, "Colour|180", sides)
        val inDark = IconName(phone, dark, "Colour|180", sides)
        assertEquals(listOf(plain, onLight), inLight.tried())
        assertEquals(listOf(plain, onDark), inDark.tried())
        // Lost on its light plate, under a light theme it lies on the dark one: from then on it is found there.
        inLight.drawn(Plated.Dark)
        assertEquals(listOf(plain, onLight, onDark), inLight.tried())
        // Under a dark theme it is on the dark one in any case. Nor does it say anything of another size, or of another icon.
        assertEquals(listOf(plain, onDark), inDark.tried())
        assertEquals(2, IconName(phone, light, "Colour|126", sides).tried().size)
        assertEquals(2, IconName(notes, light, "Colour|180", sides).tried().size)
        // Drawn again where it is seen, it is looked for on the side of the theme alone.
        inLight.drawn(Plated.Light)
        assertEquals(listOf(plain, onLight), inLight.tried())
        inDark.drawn(Plated.Light)
        assertEquals(listOf(plain, onDark, onLight), inDark.tried())
        inDark.drawn(Plated.No)
        assertEquals(listOf(plain, onDark), inDark.tried())
    }

    @Test
    fun `an app that changes, or a private space that closes, takes with it what is known of the plates of its icons`() {
        val sides = Sides()
        val mine = IconName(phone, light, "Colour|180", sides)
        val other = IconName(notes, light, "Colour|180|Circle", sides)
        mine.drawn(Plated.Dark)
        other.drawn(Plated.Dark)
        sides.forget(listOf("org.phone/"))
        assertEquals(2, mine.tried().size)
        assertEquals(3, other.tried().size)
        sides.forget(listOf("$notes|"))
        assertEquals(2, other.tried().size)
    }

    @Test
    fun `off the screen an old icon stays on the side that a theme in use tries first, and on the other only where it lies under one`() {
        val site = pinArt(pinKey("org.web", "a|b|on #1", 0), 77)
        val shapes = listOf("Colour|180", "Colour|180|Drop", "Colour|74|bare", "Colour|74|Circle|bare")
        val all = listOf(phone, site).flatMap { art -> shapes.flatMap { names(art, light, it) } }
        fun on(side: String) = all.filter { "|$side|" in it }
        val sides = Sides()
        assertEquals(on("on dark"), ofOtherPlates(all, setOf(light), sides))
        assertEquals(on("on light"), ofOtherPlates(all, setOf(dark), sides))
        assertEquals(emptyList<String>(), ofOtherPlates(all, setOf(light, dark), sides))
        // Lost on its light plate, an icon lies on the dark one under a light theme too: there it stays, but not in a menu,
        // which is of the side of its theme. Nor does it keep another size, or another icon.
        IconName(phone, light, "Colour|180", sides).drawn(Plated.Dark)
        IconName(site, light, "Colour|180|Drop", sides).drawn(Plated.Dark)
        val kept = listOf("$phone|on dark|Colour|180", "$site|on dark|Colour|180|Drop")
        assertEquals(on("on dark") - kept.toSet(), ofOtherPlates(all, setOf(light), sides))
        assertEquals(on("on light"), ofOtherPlates(all, setOf(dark), sides))
        // Those of before, which said the colour of their plate, go in any case.
        val before = listOf("$phone|on #FFFFFF|Colour|180", "$phone|on #FFFFFF or #383838|Colour|180", "$site|on #2E3643|Colour|74|bare")
        assertEquals(before, ofOtherPlates(before + all, setOf(light, dark), sides))
        assertEquals(emptyList<String>(), ofOtherPlates(listOf("180", ""), setOf(light), sides))
    }

    @Test
    fun `the plate in the name of an old icon changes nothing for whoever reads its look, its size, its shape or its picture`() {
        val site = pinArt(pinKey("org.web", "a|b#1", 0), 77)
        val drawn = names(site, themes[0].iconPlates, "Colour|158|Circle").zip(names(phone, themes[0].iconPlates, "Colour|74|bare"))
        for ((circle, bare) in drawn.drop(1)) {
            assertEquals(emptyList<String>(), ofOtherLooks(listOf(circle, bare), colour))
            assertEquals(listOf(circle, bare), ofOtherLooks(listOf(circle, bare), glass))
            assertEquals(listOf(bare), ofOtherSides(listOf(circle, bare), setOf(158)))
            assertEquals(listOf(circle), ofOtherSides(listOf(circle, bare), setOf(74, 77)))
            assertEquals(listOf(bare), ofOtherShapes(listOf(circle, bare), IconShape.Circle))
            assertEquals(emptyList<String>(), ofOldPins(listOf(circle, bare), setOf(site)))
            assertEquals(listOf(circle), ofOldPins(listOf(circle, bare), emptySet()))
            // An app that changes takes its own with it by how they begin.
            assertTrue(bare.startsWith("org.phone/"))
        }
    }

    @Test
    fun `the plates in use are those of the themes of the day and of the night, over a photo and on a Home that it turns too`() {
        val (day, night, other) = themes
        fun GlassTheme.all() = setOf(iconPlates, overPhoto().iconPlates, turnedPlates)
        assertTrue("a dark theme has another one over a photo", night.overPhoto().iconPlates !in setOf(night.iconPlates, night.turnedPlates))
        assertEquals(day.all(), Settings(theme = "day").iconPlates(themes))
        assertEquals(night.all(), Settings(theme = "night").iconPlates(themes))
        assertEquals(day.all(), Settings(theme = "day", day = "day", night = "night").iconPlates(themes))
        val followed = Settings(theme = "other", follow = true, day = "day", night = "night")
        assertEquals(day.all() + night.all(), followed.iconPlates(themes))
        assertEquals(other.all(), Settings(theme = "other").iconPlates(themes))
        // The sliders make another glass of a theme, and leave it its plates.
        assertEquals(day.all(), Settings(theme = "day", tunings = mapOf("day" to Tuning(clear = 0f, accent = "#FF0000"))).iconPlates(themes))
        // Those of a Home are always among them, whatever the photo and its names: or its old icons would be drawn again at every return.
        for (theme in themes) for (names in listOf(ON_LIGHT, ON_DARK)) for (photo in listOf(0f..0.05f, 0f..1f, 0.9f..1f)) {
            val there = Settings(theme = theme.id, shared = "photo").readable(theme, photo)
            val turned = there.veilOver(photo, names)?.takeIf { it.turned }
            val shown = (turned?.let { there.veiled(photo, names, it) } ?: there).iconPlates
            assertTrue("${theme.id} over $photo: $shown", shown in theme.all())
        }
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
