package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.Mark
import io.github.sirionero.myglass.glass.ON_DARK
import io.github.sirionero.myglass.glass.ON_LIGHT
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.widget.Asked
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.INSET
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.Stand
import io.github.sirionero.myglass.widget.inset
import io.github.sirionero.myglass.widget.mark
import io.github.sirionero.myglass.widget.stands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StandTest {
    private val orange = hexToArgb("#FF9A5C")!!
    private val text = hexToArgb("#F4F7FA")!!

    /** A wallpaper that white is read on, one that neither colour is, and one that only the dark colour is. */
    private val dark = 0f..0.15f
    private val busy = 0.1f..0.9f
    private val pale = 0.85f..0.95f

    private fun writing(under: ClosedFloatingPointRange<Float>) = Mark(Mark.Kind.Writing, under, body = 15f)
    private fun label(under: ClosedFloatingPointRange<Float>, soft: ClosedFloatingPointRange<Float> = under) =
        Mark(Mark.Kind.Writing, under, orange, accent = true, body = 15f, soft = soft)

    private fun asked(ground: Ground, vararg marks: Mark, panel: Panel = Panel.Auto, had: Boolean = false, id: String = "one", cover: Float = 0.3f) =
        Asked(id, Base(ground = ground), panel, marks.toList(), had, tint = 0.2f, cover = cover)

    private fun stand(ground: Ground, vararg marks: Mark, panel: Panel = Panel.Auto, had: Boolean = false, names: Int = ON_DARK) =
        stands(listOf(asked(ground, *marks, panel = panel, had = had)), names, text).getValue("one")

    @Test
    fun `glass only where it is needed`() {
        val read = stand(Ground.Auto, writing(dark))
        assertFalse(read.came)
        assertFalse(read.lost)
        assertFalse(read.paned(Base(ground = Ground.Auto)))
        assertEquals(listOf<Int?>(ON_DARK), read.colours)

        val lostThere = stand(Ground.Auto, writing(busy))
        assertTrue(lostThere.came)
        assertTrue(lostThere.lost)
        assertTrue(lostThere.paned(Base(ground = Ground.Auto)))
        assertEquals(0.3f, lostThere.cover)
        // On its pane it is drawn as its file says: in the colour of the text of the theme.
        assertEquals(listOf<Int?>(null), lostThere.colours)
    }

    @Test
    fun `the pane of the theme is 16 dp from what it has come under, and a ground of its own is where it was drawn`() {
        assertEquals(16f, INSET)
        for (ground in Ground.entries) {
            val own = ground == Ground.Glass || ground == Ground.Colour
            assertEquals("$ground", if (own) 0f else INSET, Base(ground = ground).inset(framed = true))
            assertEquals("$ground", 0f, Base(ground = ground).inset(framed = false))
        }
    }

    @Test
    fun `what the user chose from the menu wins, but on a colour`() {
        // Glass of its own, taken away: the text in the colour that is read there.
        val off = stand(Ground.Glass, writing(pale), panel = Panel.Off)
        assertTrue(off.bare)
        assertFalse(off.came)
        assertTrue(off.lost)
        assertFalse(off.paned(Base()))
        assertEquals(listOf<Int?>(ON_LIGHT), off.colours)
        assertEquals(Stand(lost = true, colours = listOf(null)), stand(Ground.Glass, writing(pale)))
        assertEquals(Stand(lost = true, colours = listOf(null)), stand(Ground.Glass, writing(pale), panel = Panel.On))

        // None, and a pane put under it.
        assertEquals(Stand(colours = listOf(ON_DARK)), stand(Ground.None, writing(busy)))
        val on = stand(Ground.None, writing(busy), panel = Panel.On)
        assertTrue(on.came)
        assertFalse(on.lost)
        assertEquals(listOf<Int?>(null), on.colours)

        // Only where needed: forced both ways.
        assertTrue(stand(Ground.Auto, writing(dark), panel = Panel.On).came)
        assertFalse(stand(Ground.Auto, writing(dark), panel = Panel.On).lost)
        val bare = stand(Ground.Auto, writing(busy), panel = Panel.Off)
        assertFalse(bare.came)
        assertFalse(bare.bare)
        assertTrue(bare.lost)

        // A colour is the widget: nothing takes it away.
        val colour = stand(Ground.Colour, writing(dark), panel = Panel.Off)
        assertFalse(colour.bare)
        assertTrue(colour.paned(Base(ground = Ground.Colour)))
    }

    @Test
    fun `a choice that is what the Home does by itself goes back to none`() {
        // What the menu does with what it is told: see GuestTest for the rule.
        val glass = stand(Ground.Glass, writing(dark))
        assertEquals(Panel.Off, Panel.Auto.turned(glass.lost))
        assertEquals(Panel.Auto, Panel.Off.turned(glass.lost))
        val none = stand(Ground.None, writing(dark))
        assertEquals(Panel.On, Panel.Auto.turned(none.lost))
        assertEquals(Panel.Auto, Panel.On.turned(none.lost))
        val needed = stand(Ground.Auto, writing(busy))
        assertEquals(Panel.Off, Panel.Auto.turned(needed.lost))
        assertEquals(Panel.Auto, Panel.Off.turned(needed.lost))
        val read = stand(Ground.Auto, writing(dark))
        assertEquals(Panel.On, Panel.Auto.turned(read.lost))
        assertEquals(Panel.Auto, Panel.On.turned(read.lost))
    }

    @Test
    fun `a pane that came stays until the widget is read with a tenth to spare`() {
        // Just read: 4.5 to 1 is passed, by less than a tenth.
        val just = 0.44f..0.44f
        assertFalse(stand(Ground.Auto, writing(just)).came)
        assertTrue(stand(Ground.Auto, writing(just), had = true).came)
        assertFalse(stand(Ground.Auto, writing(dark), had = true).came)
    }

    @Test
    fun `writing in the accent is the same on all the Home`() {
        val clock = asked(Ground.Auto, label(dark), writing(dark), id = "clock")
        val today = asked(Ground.Glass, label(dark), writing(dark), id = "today")
        val all = stands(listOf(clock, today), ON_DARK, text)
        // Read on both: as the files say.
        assertEquals(listOf<Int?>(null, ON_DARK), all.getValue("clock").colours)
        assertEquals(listOf<Int?>(null, null), all.getValue("today").colours)

        // The one on glass over something bright is not: both in the colour of the text, each in its own.
        val bright = asked(Ground.Glass, label(dark, soft = 0.7f..0.9f), writing(dark), id = "today")
        val turned = stands(listOf(clock, bright), ON_DARK, text)
        assertEquals(listOf<Int?>(ON_DARK, ON_DARK), turned.getValue("clock").colours)
        assertEquals(listOf<Int?>(text, null), turned.getValue("today").colours)

        // With the glass taken away it is the wallpaper that counts, as it is seen.
        val away = asked(Ground.Glass, label(dark, soft = 0.7f..0.9f), writing(dark), panel = Panel.Off, id = "today")
        assertNull(stands(listOf(clock, away), ON_DARK, text).getValue("today").colours[0])
        // And under a pane that came, how much that covers: a sheet hides what a glass lets through.
        val thin = asked(Ground.Auto, label(busy, soft = 0.7f..0.9f), writing(busy), id = "clock")
        val sheet = asked(Ground.Auto, label(busy, soft = 0.7f..0.9f), writing(busy), id = "clock", cover = 0.92f)
        assertEquals(listOf<Int?>(text, null), stands(listOf(thin), ON_DARK, text).getValue("clock").colours)
        assertEquals(listOf<Int?>(null, null), stands(listOf(sheet), ON_DARK, text).getValue("clock").colours)
    }

    @Test
    fun `a ring keeps its colour bare where it is seen, and takes that of the text where it isn't`() {
        val ring = { under: ClosedFloatingPointRange<Float> -> Mark(Mark.Kind.Sign, under, orange, accent = true) }
        assertEquals(listOf<Int?>(null, ON_DARK), stand(Ground.Glass, ring(dark), writing(dark), panel = Panel.Off).colours)
        assertEquals(listOf<Int?>(ON_DARK, ON_DARK), stand(Ground.Glass, ring(0.3f..0.4f), writing(0.3f..0.4f), panel = Panel.Off).colours)
        // What isn't read at all is drawn as its file says.
        assertEquals(listOf<Int?>(null), stand(Ground.None, Mark(Mark.Kind.Aside, busy)).colours)
    }

    @Test
    fun `a Home with no widgets has nothing to say`() {
        assertTrue(stands(emptyList(), ON_DARK, text).isEmpty())
    }

    @Test
    fun `before the wallpaper is looked at a widget is as its file and its menu say, with no glass that is only needed`() {
        for (panel in Panel.entries) {
            assertEquals("$panel", Stand(came = panel == Panel.On), Stand.before(Base(ground = Ground.Auto), panel))
            assertEquals("$panel", Stand(came = panel == Panel.On), Stand.before(Base(ground = Ground.None), panel))
            assertEquals("$panel", Stand(bare = panel == Panel.Off, lost = true), Stand.before(Base(ground = Ground.Glass), panel))
            assertEquals("$panel", Stand(lost = true), Stand.before(Base(ground = Ground.Colour), panel))
        }
    }

    @Test
    fun `the page of the widgets shows one with glass where it is needed on its glass, and the others as they are`() {
        for (ground in Ground.entries) assertEquals("$ground", Stand(came = ground == Ground.Auto), Stand.shown(Base(ground = ground)))
    }

    @Test
    fun `every kind of part there is says what it is to who reads it`() {
        for (kind in PartKind.entries) assertTrue("$kind", kind.mark != Mark.Kind.Unknown)
        assertEquals(Mark.Kind.Writing, PartKind.Text.mark)
        assertEquals(Mark.Kind.Writing, PartKind.Month.mark)
        for (kind in listOf(PartKind.Ring, PartKind.Bar, PartKind.Dial, PartKind.Shape)) assertEquals(Mark.Kind.Sign, kind.mark)
        for (kind in listOf(PartKind.App, PartKind.Photo, PartKind.Pane)) assertEquals(Mark.Kind.Aside, kind.mark)
    }
}
