package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.Mark
import io.github.sirionero.myglass.glass.ON_DARK
import io.github.sirionero.myglass.glass.ON_LIGHT
import io.github.sirionero.myglass.glass.Veil
import io.github.sirionero.myglass.glass.bare
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.widget.Asked
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Dated
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.INSET
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartAlign
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.Pieces
import io.github.sirionero.myglass.widget.Seen
import io.github.sirionero.myglass.widget.Spot
import io.github.sirionero.myglass.widget.Stand
import io.github.sirionero.myglass.widget.Standing
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.agenda
import io.github.sirionero.myglass.widget.agendaBehind
import io.github.sirionero.myglass.widget.agendaLabel
import io.github.sirionero.myglass.widget.beds
import io.github.sirionero.myglass.widget.inset
import io.github.sirionero.myglass.widget.label
import io.github.sirionero.myglass.widget.layered
import io.github.sirionero.myglass.widget.mark
import io.github.sirionero.myglass.widget.marks
import io.github.sirionero.myglass.widget.plain
import io.github.sirionero.myglass.widget.playing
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

    private fun asked(
        ground: Ground,
        vararg marks: Mark,
        panel: Panel = Panel.Auto,
        id: String = "one",
        cover: Float = 0.3f,
        spot: Spot = Spot(page = 0, col = 0, row = 0, w = 2, h = 2),
    ) = Asked(id, Base(ground = ground), spot, panel, marks.toList(), tint = 0.2f, cover = cover)

    private fun stand(ground: Ground, vararg marks: Mark, panel: Panel = Panel.Auto, names: Int = ON_DARK) =
        stands(listOf(asked(ground, *marks, panel = panel)), names, text).getValue("one")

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
    fun `what lies on the pane of a widget is told whether that is the glass of the theme, or of another colour`() {
        val auto = Base(ground = Ground.Auto)
        val glass = Base(ground = Ground.Glass)
        assertTrue(Stand(came = true).themed(auto))
        assertTrue(Stand(lost = true).themed(glass))
        assertTrue(Stand(lost = true).themed(glass.copy(clear = 0.4f)))
        // The veil of a turned Home, a colour that the file chose, and no pane at all.
        assertFalse(Stand(came = true, inked = true).themed(auto))
        assertFalse(Stand(lost = true).themed(glass.copy(colour = "p1")))
        assertFalse(Stand(lost = true).themed(Base(ground = Ground.Colour)))
        assertFalse(Stand().themed(auto))
        assertFalse(Stand(bare = true).themed(glass))
    }

    @Test
    fun `the icons in a widget go with a turned Home, but for those on a pane that isn't of that Home`() {
        val auto = Base(ground = Ground.Auto)
        val glass = Base(ground = Ground.Glass)
        // Right on the wallpaper, and on the veil.
        assertTrue(Stand().ofHome(auto))
        assertTrue(Stand(bare = true).ofHome(glass))
        assertTrue(Stand(came = true, inked = true).ofHome(auto))
        assertTrue(Stand(came = true, inked = true).ofHome(glass))
        // On the glass of the theme, and on a colour that the file chose.
        assertFalse(Stand(came = true).ofHome(auto))
        assertFalse(Stand(lost = true).ofHome(glass))
        assertFalse(Stand(lost = true).ofHome(glass.copy(colour = "p1")))
        assertFalse(Stand(lost = true).ofHome(Base(ground = Ground.Colour)))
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
    fun `a widget that is just read has no pane, and one that just isn't has it`() {
        // 4.5 to 1 is passed by a hair, and missed by one: what was there before is not asked.
        assertFalse(stand(Ground.Auto, writing(0.44f..0.44f)).came)
        assertTrue(stand(Ground.Auto, writing(0.46f..0.46f)).came)
    }

    /** One that is read where it is, at the left of two rows, and one that isn't, where [spot] says. */
    private fun pair(
        spot: Spot,
        reads: Panel = Panel.Auto,
        lost: Panel = Panel.Auto,
        ground: Ground = Ground.Auto,
        cover: Float = 0.3f,
    ) = stands(
        listOf(
            asked(Ground.Auto, writing(dark), panel = reads, id = "reads", spot = Spot(1, 0, 2, 2, 2)),
            asked(ground, writing(busy), panel = lost, id = "lost", cover = cover, spot = spot),
        ),
        ON_DARK,
        text,
    )

    @Test
    fun `two side by side are not told apart by a pane that only one needs`() {
        for (beside in listOf(Spot(1, 2, 2, 2, 2), Spot(1, 2, 2, 1, 2), Spot(1, -2, 2, 2, 2))) {
            val both = pair(beside, cover = 0.92f)
            assertTrue("$beside", both.getValue("reads").came && both.getValue("lost").came)
            assertTrue("$beside", both.getValue("reads").lost)
            // As much covered as each other, and drawn as on a pane.
            assertEquals("$beside", 0.92f, both.getValue("reads").cover)
            assertEquals("$beside", listOf<Int?>(null), both.getValue("reads").colours)
        }
        // On another page or on other rows, higher, with a cell between or one under the other: each for itself.
        for (apart in listOf(Spot(0, 2, 2, 2, 2), Spot(1, 2, 3, 2, 2), Spot(1, 2, 2, 2, 3), Spot(1, 3, 2, 2, 2), Spot(1, 0, 4, 2, 2))) {
            val each = pair(apart)
            assertFalse("$apart", each.getValue("reads").came)
            assertFalse("$apart", each.getValue("reads").lost)
            assertEquals("$apart", listOf<Int?>(ON_DARK), each.getValue("reads").colours)
            assertTrue("$apart", each.getValue("lost").came)
        }
    }

    @Test
    fun `as many as there are in a row have it, and it covers as much under each`() {
        fun row(vararg one: Pair<ClosedFloatingPointRange<Float>, Float>) = stands(
            one.mapIndexed { at, (under, cover) -> asked(Ground.Auto, writing(under), id = "$at", cover = cover, spot = Spot(0, at * 2, 0, 2, 2)) },
            ON_DARK,
            text,
        )
        val all = row(dark to 0.3f, dark to 0.5f, busy to 0.4f)
        assertEquals(listOf(true, true, true), all.values.map { it.came })
        assertEquals(listOf<Float?>(0.5f, 0.5f, 0.5f), all.values.map { it.cover })
        assertTrue(row(dark to 0.3f, dark to 0.5f, dark to 0.4f).values.none { it.came || it.lost })
    }

    @Test
    fun `one that the user has chosen for goes its own way, and asks nothing of the one beside it`() {
        val beside = Spot(1, 2, 2, 2, 2)
        // The glass taken away from the one that needs it: the other is read, and has none either.
        val off = pair(beside, lost = Panel.Off)
        assertFalse(off.getValue("lost").came)
        assertTrue(off.getValue("lost").lost)
        assertFalse(off.getValue("reads").came)
        // Taken away from the one that has it for the other: that one still needs it, and to put this one back is to
        // leave it to the Home again.
        val away = pair(beside, reads = Panel.Off)
        assertFalse(away.getValue("reads").came)
        assertTrue(away.getValue("reads").lost)
        assertEquals(Panel.Auto, Panel.Off.turned(away.getValue("reads").lost))
        assertTrue(away.getValue("lost").came)
        // Put under one that is read, it is not put under the other.
        val on = stands(
            listOf(
                asked(Ground.Auto, writing(dark), panel = Panel.On, id = "on", spot = Spot(0, 0, 0, 2, 2)),
                asked(Ground.Auto, writing(dark), id = "by", spot = Spot(0, 2, 0, 2, 2)),
            ),
            ON_DARK,
            text,
        )
        assertTrue(on.getValue("on").came)
        assertFalse(on.getValue("by").came)
        // And a glass that is the widget's own, or none, is no reason either.
        assertFalse(pair(beside, ground = Ground.Glass).getValue("reads").came)
        assertFalse(pair(beside, ground = Ground.None).getValue("reads").came)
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
    fun `on a page that shows it as it will be on the Home a widget is in the accent only where the Home is`() {
        val clock = asked(Ground.Auto, label(0.3f..0.4f), writing(dark), id = "clock")
        val home = Standing(stands(listOf(clock), ON_DARK, text))
        assertFalse(home.accented)
        // By itself it is read in the accent where it is on that page.
        val today = asked(Ground.Auto, label(dark), writing(dark))
        fun shown(accents: Boolean) = stands(listOf(today), ON_DARK, text, accents = accents).getValue("one").colours
        assertEquals(listOf<Int?>(null, ON_DARK), shown(true))
        assertEquals(listOf<Int?>(ON_DARK, ON_DARK), shown(home.accented))
        // Only what is written: a ring is in it wherever it is seen, on the Home too.
        val ring = asked(Ground.Auto, Mark(Mark.Kind.Sign, dark, orange, accent = true))
        assertEquals(listOf<Int?>(null), stands(listOf(ring), ON_DARK, text, accents = false).getValue("one").colours)

        // A Home where all of it is read, or with no widgets, has nothing against it.
        assertTrue(Standing(stands(listOf(today), ON_DARK, text)).accented)
        assertTrue(Standing().accented)
    }

    @Test
    fun `on a ground of a colour of its own the accent is as the user put it, and says nothing of the rest of the Home`() {
        val clock = asked(Ground.Auto, label(dark), writing(dark), id = "clock")
        val lost = asked(Ground.Auto, label(0.3f..0.4f), writing(dark), id = "lost", spot = Spot(2, 0, 0, 2, 2))
        for (base in listOf(Base(ground = Ground.Colour, colour = "#0A3D62"), Base(ground = Ground.Glass, colour = "p2"), Base(ground = Ground.Colour))) {
            fun mine(tint: Float) = Asked("mine", base, Spot(1, 0, 0, 2, 2), Panel.Auto, listOf(label(pale), writing(pale)), tint = tint, cover = 0.92f)
            // Where the accent is read it stays, also when another widget has it turned into the colour of the text.
            assertEquals("$base", listOf<Int?>(null, null), stands(listOf(mine(0.1f), lost), ON_DARK, text).getValue("mine").colours)
            assertEquals("$base", listOf<Int?>(ON_DARK, ON_DARK), stands(listOf(mine(0.1f), lost), ON_DARK, text).getValue("lost").colours)
            // Where it isn't, it was chosen so: the colour of the text may be read there even less. And the others keep theirs.
            val all = stands(listOf(mine(0.7f), clock), ON_DARK, text)
            assertEquals("$base", listOf<Int?>(null, null), all.getValue("mine").colours)
            assertEquals("$base", listOf<Int?>(null, ON_DARK), all.getValue("clock").colours)
        }
        // With that glass taken away from the menu it lies on the wallpaper, as the others do.
        val away = Asked("away", Base(ground = Ground.Glass, colour = "p2"), Spot(1, 0, 0, 2, 2), Panel.Off, listOf(label(pale)), tint = 0.1f, cover = 0.92f)
        assertEquals(listOf<Int?>(ON_DARK, ON_DARK), stands(listOf(away, clock), ON_DARK, text).getValue("clock").colours)
        // And glass of the colour of the theme is the glass of the theme.
        val same = asked(Ground.Glass, label(dark, soft = 0.7f..0.9f), id = "same", spot = Spot(1, 0, 0, 2, 2))
        assertEquals(listOf<Int?>(ON_DARK, ON_DARK), stands(listOf(same, clock), ON_DARK, text).getValue("clock").colours)
    }

    @Test
    fun `a ring keeps its colour bare where it is seen, and takes that of the text where it isn't`() {
        val ring = { under: ClosedFloatingPointRange<Float> -> Mark(Mark.Kind.Sign, under, orange, accent = true) }
        assertEquals(listOf<Int?>(null, ON_DARK), stand(Ground.Glass, ring(dark), writing(dark), panel = Panel.Off).colours)
        assertEquals(listOf<Int?>(ON_DARK, ON_DARK), stand(Ground.Glass, ring(0.3f..0.4f), writing(0.3f..0.4f), panel = Panel.Off).colours)
        // What isn't read at all is drawn as its file says.
        assertEquals(listOf<Int?>(null), stand(Ground.None, Mark(Mark.Kind.Aside, busy)).colours)
    }

    // What a widget draws one over the other. A light theme on a photo: its text is dark, and the names of the apps are white.
    private val navy = hexToArgb("#0E1A26")!!
    private val white = hexToArgb("#FFFFFF")!!
    private val named = mapOf("ink" to navy, "accent" to hexToArgb("#0F62C8")!!, "#FF9A5C" to orange, "#FFFFFF" to white, "#101418" to hexToArgb("#101418")!!)

    /** How a widget with these parts stands where all of it has this behind: on a photo, or on the wallpaper of the theme if that is its [own]. */
    private fun drawn(ground: Ground, over: ClosedFloatingPointRange<Float>, vararg parts: Part, panel: Panel = Panel.Auto, own: Boolean = false): Stand {
        val spec = WidgetSpec(base = Base(ground = ground), parts = parts.toList())
        val marks = spec.marks({ if (spec.parts[it].text.isBlank()) null else 1f }, named::getValue) { Seen(over, body = 15f) }
        return stands(listOf(Asked("one", spec.base, Spot(0, 0, 0, 2, 2), panel, marks, tint = 1f, cover = 0.92f)), ON_DARK, navy, drawn = own).getValue("one")
    }

    private fun shape(colour: String, alpha: Float = 1f) = Part(PartKind.Shape, 0.1f, 0.4f, 0.8f, 0.2f, colour = colour, alpha = alpha)
    private fun inner(colour: String = "ink", alpha: Float = 1f) = Part(PartKind.Pane, 0.1f, 0.4f, 0.8f, 0.2f, colour = colour, alpha = alpha)
    private fun said(colour: String = "ink") = Part(PartKind.Text, 0.15f, 0.42f, 0.7f, 0.16f, text = "{battery}", colour = colour)

    @Test
    fun `what is written on a shape of the widget and that shape are in the colours of the file, and never in the same one`() {
        // An orange shape is seen on a dark photo: nothing comes, and the dark writing on it stays dark, not white as the names are.
        for (ground in listOf(Ground.Auto, Ground.None)) {
            val seen = drawn(ground, dark, shape("#FF9A5C"), said())
            assertFalse("$ground", seen.came)
            assertEquals("$ground", listOf<Int?>(orange, navy), seen.colours)
        }
        // A blue one hardly is. It doesn't turn white, with what is written on it: where glass comes when it is needed, it does.
        val lost = drawn(Ground.Auto, dark, shape("accent"), said("#FFFFFF"))
        assertTrue(lost.came)
        assertEquals(listOf<Int?>(named.getValue("accent"), white), lost.colours)
        assertEquals(listOf<Int?>(named.getValue("accent"), white), drawn(Ground.None, dark, shape("accent"), said("#FFFFFF")).colours)
        assertEquals(listOf<Int?>(named.getValue("accent"), white), drawn(Ground.Glass, dark, shape("accent"), said("#FFFFFF"), panel = Panel.Off).colours)
        // One in the colour of the text is in that of the theme too, with the accent written on it.
        assertEquals(listOf<Int?>(navy, orange), drawn(Ground.None, dark, shape("ink"), said("#FF9A5C")).colours)
        // Anything else that is on it stays as well, and what is beside it has the colour that is read.
        val beside = Part(PartKind.Text, 0.1f, 0.8f, 0.8f, 0.15f, text = "{time}")
        assertEquals(listOf<Int?>(orange, navy, ON_DARK), drawn(Ground.Auto, dark, shape("#FF9A5C"), said().copy(kind = PartKind.Bar), beside).colours)
    }

    @Test
    fun `what is written on a glass of the widget's own, or on a photo of it, is in the colour of the file`() {
        for (ground in listOf(Ground.Auto, Ground.None)) {
            // A light glass, over a dark photo: white on it would not be read. And it asks nothing of the photo, whatever that is.
            assertEquals("$ground", Stand(colours = listOf(null, navy)), drawn(ground, busy, inner(), said()))
            assertEquals("$ground", Stand(colours = listOf(null, navy)), drawn(ground, busy, inner(alpha = 0.2f), said()))
            val photo = Part(PartKind.Photo, 0f, 0f, 1f, 1f, photo = "a.jpg")
            assertEquals("$ground", Stand(colours = listOf(null, white)), drawn(ground, busy, photo, said("#FFFFFF")))
        }
        assertEquals(listOf<Int?>(null, navy), drawn(Ground.Glass, dark, inner(), said(), panel = Panel.Off).colours)
        // A tint that hardly covers leaves the photo behind what is written, and so does a photo that isn't there.
        assertEquals(listOf<Int?>(null, ON_DARK), drawn(Ground.None, dark, inner("#FF9A5C", alpha = 0.2f), said()).colours)
        assertEquals(listOf<Int?>(null, ON_DARK), drawn(Ground.None, dark, Part(PartKind.Photo, 0f, 0f, 1f, 1f), said()).colours)
    }

    @Test
    fun `a part lies on the last one under half of it, and a text where its words are`() {
        val plate = Part(PartKind.Shape, 0f, 0.4f, 0.4f, 0.2f)
        fun bed(part: Part, written: Float = 0.5f) = listOf(plate, part).beds { written }[1]
        val wide = Part(PartKind.Text, 0.02f, 0.42f, 0.96f, 0.16f, text = "{day}")
        // As wide as the widget, with a short word in it: where that is depends on how it is aligned.
        assertEquals(0, bed(wide, written = 0.2f))
        assertNull(bed(wide.copy(align = PartAlign.Centre), written = 0.2f))
        assertNull(bed(wide.copy(align = PartAlign.End), written = 0.2f))
        assertNull(bed(wide, written = 1f))
        assertEquals(0, bed(wide.copy(w = 0.6f), written = 1f))
        // Beside it, over it, and a line under what is written.
        assertNull(bed(wide.copy(x = 0.4f, w = 0.5f)))
        assertNull(bed(wide.copy(y = 0.2f)))
        assertNull(listOf(plate.copy(y = 0.56f, h = 0.02f), wide).beds()[1])
        // Any other part has all of its box. What is drawn after doesn't count, nor what nothing can be written on.
        assertEquals(0, bed(Part(PartKind.Ring, 0.1f, 0.4f, 0.5f, 0.2f)))
        assertNull(bed(Part(PartKind.Ring, 0.3f, 0.4f, 0.5f, 0.2f)))
        assertEquals(listOf(null, null), listOf(wide.copy(w = 0.3f), plate).beds())
        assertEquals(listOf(null, null), listOf(plate.copy(kind = PartKind.Ring), wide.copy(w = 0.3f)).beds())
        assertEquals(listOf(null, null), listOf(plate.copy(alpha = 0.3f), wide.copy(w = 0.3f)).beds())
        // One over the other: each on the one right under it, and all of them stay as they are.
        val three = listOf(plate, plate.copy(x = 0.05f, w = 0.3f), wide.copy(x = 0.1f, w = 0.2f), wide.copy(y = 0.8f))
        assertEquals(listOf(null, 0, 1, null), three.beds())
        assertEquals(setOf(0, 1, 2), three.layered())
    }

    @Test
    fun `with no ground whatever the wallpaper what the user coloured stays so, and only the text has the colour that is read`() {
        val parts = arrayOf(said("#FF9A5C"), Part(PartKind.Text, 0.1f, 0.8f, 0.8f, 0.15f, text = "{time}"), Part(PartKind.Text, 0.1f, 0.1f, 0.8f, 0.15f, text = "{date}", colour = "accent"))
        for (over in listOf(dark, busy, pale)) {
            val ink = if (over == pale) ON_LIGHT else ON_DARK
            val none = drawn(Ground.None, over, *parts)
            assertEquals("$over", Stand(colours = listOf(orange, ink, named.getValue("accent"))), none)
        }
        // On a light wallpaper an orange writing isn't read: a widget that leaves its ground to the Home gives it that of the text.
        assertEquals(listOf<Int?>(ON_LIGHT), drawn(Ground.Auto, pale, said("#FF9A5C"), own = true).colours)
        // And what is written there in the accent has no say in how it is written on the rest of the Home.
        val clock = asked(Ground.Auto, label(dark), writing(dark), id = "clock")
        val spec = WidgetSpec(base = Base(ground = Ground.None), parts = listOf(said("accent")))
        val none = Asked("none", spec.base, Spot(1, 0, 0, 2, 2), Panel.Auto, spec.marks({ 1f }, { orange }) { Seen(pale, body = 15f) }, tint = 1f, cover = 0.3f)
        assertEquals(listOf<Int?>(null, ON_DARK), stands(listOf(clock, none), ON_DARK, text).getValue("clock").colours)
    }

    /** The veils of a light theme over a dark photo, of a dark one over a light photo, and of a dark one over a dark photo that its glass isn't read on. */
    private val byNight = Veil(navy, 0.3f, turned = true)
    private val byDay = Veil(text, 0.3f, turned = true)
    private val ofPage = Veil(hexToArgb("#12161C")!!, 0.3f, turned = false)

    /** These over a photo, on a Home with this [veil], under a theme with text of this colour and glass of the other one. */
    private fun photo(vararg widgets: Asked, veil: Veil? = byNight, text: Int = navy, names: Int = ON_DARK): Map<String, Stand> {
        val glass = if (text == navy) 0.97f else 0.2f
        return stands(widgets.map { Asked(it.id, it.base, it.spot, it.panel, it.marks, glass, it.cover, it.smaller) }, names, text, drawn = false, veils = veil)
    }

    @Test
    fun `over a photo the pane that comes is the veil of that Home, with what is on it in the ink of the names`() {
        // White is read on nearly all of a dark photo, and the pane is no more than a veil of the dark of a light theme.
        val light = photo(asked(Ground.Auto, writing(0f..0.6f))).getValue("one")
        assertEquals(Stand(came = true, cover = 0.4f, colours = listOf(ON_DARK), lost = true, inked = true), light)
        // The same in a mirror, where black on white takes less, and under a dark theme, whose pages are darker than that text.
        assertEquals(light.copy(cover = 0.3f, colours = listOf(ON_LIGHT)), photo(asked(Ground.Auto, writing(0.4f..1f)), veil = byDay, text = text, names = ON_LIGHT).getValue("one"))
        assertEquals(light.copy(cover = 0.35f), photo(asked(Ground.Auto, writing(0f..0.6f)), veil = ofPage, text = text).getValue("one"))
        // With more light behind it covers more, up to a point: all of it is hidden by then.
        for (veil in listOf(byNight, ofPage)) {
            val covers = listOf(0.45f, 0.6f, 0.7f, 0.8f, 0.9f, 1f).map { photo(asked(Ground.Auto, writing(0f..it)), veil = veil).getValue("one").cover!! }
            assertEquals(covers.sorted(), covers)
            assertTrue("$covers", covers.first() == 0.3f && covers.last() > 0.6f && covers.last() <= 0.85f)
        }

        // Where the glass of the theme stays on that Home it is what comes, as much of it as it has to be; and on its own wallpaper.
        val glass = Stand(came = true, cover = 0.92f, colours = listOf(null), lost = true)
        assertEquals(glass, photo(asked(Ground.Auto, writing(0f..0.6f), cover = 0.92f), veil = null, text = text).getValue("one"))
        assertEquals(glass, stands(listOf(asked(Ground.Auto, writing(0f..0.6f), cover = 0.92f)), ON_DARK, text).getValue("one"))
        // And where nothing is needed, nothing.
        assertFalse(photo(asked(Ground.Auto, writing(dark))).getValue("one").came)
    }

    @Test
    fun `over a photo there is one ink for all the Home, and what isn't read in it has a pane`() {
        // A clock over dark hills, and a battery over a piece of the sky, which the dark colour is read on.
        val sky = 0.6f..0.78f
        val clock = asked(Ground.Auto, writing(dark), id = "clock", spot = Spot(0, 0, 0, 4, 2))
        fun battery(ground: Ground = Ground.Auto, panel: Panel = Panel.Auto) = asked(ground, writing(sky), panel = panel, id = "battery", cover = 0.92f, spot = Spot(0, 0, 2, 2, 2))
        assertTrue(bare(listOf(writing(sky)), ON_DARK).let { it.reads && it.ink == ON_LIGHT })
        for ((veil, ink) in listOf(byNight to navy, ofPage to text, null to text)) {
            val all = photo(clock, battery(), veil = veil, text = ink)
            assertEquals("$veil", Stand(colours = listOf(ON_DARK)), all.getValue("clock"))
            // On the glass of the theme it is in the colour of its text, which is of the side of the names there.
            val under = all.getValue("battery")
            assertTrue("$veil", under.came && under.lost && under.inked == (veil != null))
            assertEquals("$veil", listOf(if (veil == null) null else ON_DARK), under.colours)
        }
        // On the wallpaper of the theme each is in the one that is read there, as the theme was drawn.
        val own = stands(listOf(clock, battery()), ON_DARK, text)
        assertEquals(Stand(colours = listOf(ON_LIGHT)), own.getValue("battery"))
        // One that is to have nothing under it, by its file or by its menu, has only to be read.
        assertEquals(listOf<Int?>(ON_LIGHT), photo(clock, battery(Ground.None)).getValue("battery").colours)
        assertEquals(Stand(colours = listOf(ON_LIGHT), lost = true), photo(clock, battery(panel = Panel.Off)).getValue("battery"))
    }

    @Test
    fun `a pane that the user puts under a widget over such a photo is the same, and a ground of a colour is as its file wants it`() {
        for (veil in listOf(byNight, ofPage)) {
            for (ground in listOf(Ground.Auto, Ground.None)) {
                val put = photo(asked(ground, writing(dark), panel = Panel.On), veil = veil).getValue("one")
                assertEquals("$ground", Stand(came = true, cover = 0.3f, colours = listOf(ON_DARK), inked = true), put)
            }
            assertEquals(Stand(lost = true, colours = listOf(null)), photo(asked(Ground.Colour, writing(0f..0.6f)), veil = veil).getValue("one"))
        }
    }

    @Test
    fun `the pane that comes covers as the veil of the Home does, and more only where it has to`() {
        fun covers(far: Float, veil: Float) = photo(asked(Ground.Auto, writing(0f..far)), veil = byNight.copy(cover = veil)).getValue("one")
        val veiled = covers(0.45f, veil = 0.3f)
        assertEquals(Stand(came = true, cover = 0.3f, colours = listOf(ON_DARK), lost = true, inked = true), veiled)
        // The user wants more of it, or less: as the dock has it, as long as it is read.
        assertEquals(0.6f, covers(0.45f, veil = 0.6f).cover)
        assertEquals(0.92f, covers(0.45f, veil = 0.92f).cover)
        val more = covers(0.9f, veil = 0.3f).cover!!
        assertTrue("$more", more > 0.45f && more <= 0.85f)
        // Where nothing is needed there is nothing there either.
        assertFalse(photo(asked(Ground.Auto, writing(dark))).getValue("one").came)
        // Where the photo is nearer to the dark writing, too: with the dock and the folders on that veil, no white sheet for one.
        val light = writing(0.45f..0.95f)
        assertEquals(ON_LIGHT, bare(listOf(light), ON_DARK).ink)
        val there = photo(asked(Ground.Auto, light), veil = byNight.copy(cover = 0.5f)).getValue("one")
        assertTrue("$there", there.came && there.inked && there.colours == listOf<Int?>(ON_DARK) && there.cover!! >= 0.5f)
    }

    @Test
    fun `a glass that its file gives a widget is that veil too, unless the file says of what colour it is or how clear`() {
        fun here(base: Base, vararg marks: Mark, panel: Panel = Panel.Auto, veil: Veil = byNight) =
            stands(listOf(Asked("one", base, Spot(0, 0, 0, 2, 2), panel, marks.toList(), tint = 1f, cover = 0.92f)), ON_DARK, navy, drawn = false, veils = veil).getValue("one")
        val glass = Base(ground = Ground.Glass)
        val own = Stand(lost = true, colours = listOf(null))
        for (veil in listOf(byNight, ofPage)) assertEquals(Stand(came = true, cover = 0.3f, colours = listOf(ON_DARK), lost = true, inked = true), here(glass, writing(0f..0.4f), veil = veil))
        assertEquals(own, here(glass.copy(colour = "p1"), writing(0f..0.4f)))
        assertEquals(own, here(glass.copy(clear = 0.5f), writing(0f..0.4f)))
        assertEquals(own, here(Base(ground = Ground.Colour), writing(0f..0.4f)))
        // Taken away by the user it is away, with the choice to have it back.
        assertEquals(Stand(bare = true, lost = true, colours = listOf(ON_DARK)), here(glass, writing(dark), panel = Panel.Off))
        // Colours that tell one thing from another were chosen for the glass of the theme: where one is lost on the veil, that stays.
        val rings = listOf("#0F62C8", "#FF6F4A", "#1F4E8C").map { Mark(Mark.Kind.Sign, 0f..0.4f, hexToArgb(it)) }
        assertEquals(Stand(lost = true, colours = listOf(null, null, null)), here(glass, *rings.toTypedArray()))
        // The room it has inside is that of its file, whichever glass it is on.
        assertEquals(0f, glass.inset(here(glass, writing(0f..0.4f)).came), 0f)
    }

    @Test
    fun `side by side they have one pane, of one colour, and it covers as much under each`() {
        val left = asked(Ground.Auto, writing(0f..0.6f), id = "left", cover = 0.92f)
        fun beside(vararg marks: Mark) = asked(Ground.Auto, *marks, id = "right", cover = 0.8f, spot = Spot(0, 2, 0, 2, 2))
        val both = photo(left, beside(writing(0f..0.9f)))
        assertTrue(both.values.all { it.inked && it.colours == listOf<Int?>(ON_DARK) })
        assertEquals(1, both.values.map { it.cover }.distinct().size)
        assertTrue(both.getValue("left").cover!! > photo(left).getValue("left").cover!!)
        // One that is read there has it for the other.
        assertTrue(photo(left, beside(writing(dark))).values.all { it.came && it.lost && it.cover == photo(left).getValue("left").cover })

        // Three rings are told by their colours, which were chosen for a white glass: where one isn't read on the dark one the
        // white one comes, under both.
        val rings = listOf("#0F62C8", "#FF6F4A", "#1F4E8C").map { Mark(Mark.Kind.Sign, 0f..0.6f, hexToArgb(it)) }
        val glass = photo(left, beside(*rings.toTypedArray()))
        assertTrue(glass.values.all { it.came && !it.inked && it.cover == 0.92f && it.colours.all { colour -> colour == null } })
        // Colours that are seen there stay on it.
        val seen = listOf("#FFD166", "#7FD8BE", "#FF9A5C").map { Mark(Mark.Kind.Sign, 0f..0.6f, hexToArgb(it)) }
        assertEquals(listOf<Int?>(null, null, null, ON_DARK), photo(left, beside(*seen.toTypedArray(), writing(0f..0.6f))).getValue("right").colours)
    }

    @Test
    fun `on the veil the accent is judged on that, and what is small is read as small`() {
        fun date(accent: String) = Mark(Mark.Kind.Writing, 0f..0.6f, hexToArgb(accent), accent = true, body = 15f)
        // The blue of a light theme is read on its white glass, and not on the dark one: white, and in the other widgets too.
        val blue = asked(Ground.Auto, date("#0F62C8"), writing(0f..0.6f), id = "blue")
        val by = Asked("by", Base(ground = Ground.Glass, clear = 0.08f), Spot(1, 0, 0, 2, 2), Panel.Auto, listOf(date("#0F62C8")), tint = 1f, cover = 0.92f)
        val all = photo(blue, by)
        assertTrue(all.getValue("blue").inked)
        assertEquals(listOf<Int?>(ON_DARK, ON_DARK), all.getValue("blue").colours)
        assertEquals(listOf<Int?>(navy), all.getValue("by").colours)
        // A pale one is, and stays.
        assertEquals(listOf<Int?>(null, ON_DARK), photo(asked(Ground.Auto, date("#FFF0C8"), writing(0f..0.6f))).getValue("one").colours)
        // A ring in the accent keeps it if it is seen there, or is in the colour of what is written.
        fun ring(accent: String) = Mark(Mark.Kind.Sign, 0f..0.6f, hexToArgb(accent), accent = true)
        for (veil in listOf(byNight, ofPage).map { it.copy(cover = 0.45f) }) {
            assertEquals(listOf<Int?>(ON_DARK, ON_DARK), photo(asked(Ground.Auto, ring("#1F4E8C"), writing(0f..0.6f)), veil = veil).getValue("one").colours)
            assertEquals(listOf<Int?>(null, ON_DARK), photo(asked(Ground.Auto, ring("#FF9A5C"), writing(0f..0.6f)), veil = veil).getValue("one").colours)
        }

        // Large writing needs less than small, and a pane that makes it smaller covers for what it is there.
        fun cover(smaller: Float) = photo(Asked("one", Base(ground = Ground.Auto), Spot(0, 0, 0, 2, 2), Panel.Auto, listOf(Mark(Mark.Kind.Writing, 0f..0.85f, body = 26f)), tint = 1f, cover = 0.92f, smaller = smaller)).getValue("one").cover!!
        assertEquals(0.45f, cover(1f))
        assertTrue(cover(0.8f) > 0.45f)
    }

    @Test
    fun `on a turned Home what is in the accent is in the one that the theme has for it, if that is seen there`() {
        val blue = named.getValue("accent")
        val azure = hexToArgb("#7CB7FF")!!
        fun ring(under: ClosedFloatingPointRange<Float>) = Mark(Mark.Kind.Sign, under, blue, accent = true)
        fun date(under: ClosedFloatingPointRange<Float>) = Mark(Mark.Kind.Writing, under, blue, accent = true, body = 15f)
        fun here(vararg widgets: Asked, accent: Int? = azure) = stands(widgets.toList(), ON_DARK, navy, drawn = false, veils = byNight, accent = accent)
        fun colours(vararg marks: Mark, accent: Int? = azure) = here(asked(Ground.Auto, *marks), accent = accent).getValue("one").colours

        // Right on the photo, and on the veil: where the blue of a light theme is lost there is some colour, and not only white.
        for (over in listOf(0.1f..0.25f, 0f..0.5f)) {
            assertEquals("$over", listOf<Int?>(ON_DARK, ON_DARK), colours(ring(over), writing(over), accent = null))
            assertEquals("$over", listOf<Int?>(azure, ON_DARK), colours(ring(over), writing(over)))
        }
        // It is judged as the accent is: writing asks for more than a ring, on all the Home; and what isn't seen is white.
        assertEquals(listOf<Int?>(azure, azure, ON_DARK), colours(ring(dark), date(dark), writing(dark)))
        assertEquals(listOf<Int?>(azure, ON_DARK, ON_DARK), colours(ring(0f..0.3f), date(0f..0.6f), writing(0f..0.3f)))
        val light = asked(Ground.None, writing(0.35f..0.4f), ring(0.35f..0.4f), panel = Panel.Off, spot = Spot(1, 0, 0, 2, 2))
        assertEquals(listOf<Int?>(ON_DARK, ON_DARK), here(light.let { Asked("one", Base(), it.spot, it.panel, it.marks, 1f, 0.3f) }).getValue("one").colours)

        // Beside other colours that tell one thing from another it is that one of them.
        val rings = listOf("#FFD166", "#7FD8BE").map { Mark(Mark.Kind.Sign, dark, hexToArgb(it)) }
        assertEquals(listOf<Int?>(null, null, azure), colours(*rings.toTypedArray(), ring(dark)))

        // On the glass of the theme and on a ground of a colour the accent is the theme's own, which goes with those.
        val glass = Asked("glass", Base(ground = Ground.Glass, clear = 0.08f), Spot(1, 0, 0, 2, 2), Panel.Auto, listOf(ring(dark), date(dark)), tint = 1f, cover = 0.92f)
        val coloured = Asked("coloured", Base(ground = Ground.Colour, colour = "#FFFFFF"), Spot(2, 0, 0, 2, 2), Panel.Auto, listOf(ring(dark), date(dark)), tint = 1f, cover = 0.92f)
        val all = here(glass, coloured, asked(Ground.Auto, date(dark)))
        for (id in listOf("glass", "coloured")) assertEquals(id, listOf<Int?>(null, null), all.getValue(id).colours)
        assertEquals(listOf<Int?>(azure), all.getValue("one").colours)

        // Two parts that go together stay as their file has them: white writing on a shape in the accent.
        val spec = WidgetSpec(base = Base(ground = Ground.Auto), parts = listOf(shape("accent"), said("#FFFFFF")))
        val marks = spec.marks({ if (spec.parts[it].text.isBlank()) null else 1f }, named::getValue) { Seen(0f..0.3f, body = 15f) }
        assertEquals(listOf<Int?>(blue, white), here(Asked("one", spec.base, Spot(0, 0, 0, 2, 2), Panel.Auto, marks, tint = 1f, cover = 0.92f)).getValue("one").colours)
    }

    @Test
    fun `on a Home with no veil the glass of the theme is the one of the Home, and on it what is in the accent has that of its photo`() {
        val peach = hexToArgb("#F5BC8B")!!
        fun here(vararg widgets: Asked, accent: Int? = peach, veil: Veil? = null) = stands(widgets.toList(), ON_DARK, text, drawn = false, veils = veil, accent = accent)
        // A torch, whose file gives it the glass of the theme: its shape in the accent has the one of the Home, its name the ink of the theme.
        val torch = asked(Ground.Glass, Mark(Mark.Kind.Sign, dark, orange, accent = true), writing(dark), id = "torch")
        assertEquals(Stand(lost = true, colours = listOf(peach, null)), here(torch).getValue("torch"))
        // Without an accent of the Home it is as its file says, in the theme's.
        assertEquals(listOf<Int?>(null, null), here(torch, accent = null).getValue("torch").colours)
        // A pane that comes, or that the user put there, is the same; what is written in the accent on it is in that if it is read so.
        val date = asked(Ground.Auto, label(busy, soft = dark), writing(busy), id = "date", spot = Spot(1, 0, 0, 2, 2))
        val put = asked(Ground.None, label(dark), writing(dark), panel = Panel.On, id = "put", spot = Spot(2, 0, 0, 2, 2))
        val all = here(date, put)
        assertTrue(all.getValue("date").let { it.came && !it.inked })
        for (id in listOf("date", "put")) assertEquals(id, listOf<Int?>(peach, null), all.getValue(id).colours)
        // It is judged on the pane in that colour, and not in the theme's: one that isn't read there is in the colour of the text, and
        // so is all that is written in the accent on the Home; a shape keeps it.
        val dusk = hexToArgb("#6B4A2E")!!
        val lost = here(torch, date, asked(Ground.Auto, label(dark), writing(dark), id = "clock", spot = Spot(3, 0, 0, 2, 2)), accent = dusk)
        assertEquals(listOf<Int?>(text, null), lost.getValue("date").colours)
        assertEquals(listOf<Int?>(ON_DARK, ON_DARK), lost.getValue("clock").colours)
        assertEquals(listOf<Int?>(dusk, null), lost.getValue("torch").colours)
        // On a ground of a colour of its own the accent is as the user put it.
        for (base in listOf(Base(ground = Ground.Colour, colour = "#0A3D62"), Base(ground = Ground.Glass, colour = "p2"))) {
            val mine = Asked("mine", base, Spot(4, 0, 0, 2, 2), Panel.Auto, listOf(label(dark), writing(dark)), tint = 0.1f, cover = 0.92f)
            assertEquals("$base", listOf<Int?>(null, null), here(mine, torch).getValue("mine").colours)
        }
        // Where the Home has a veil the accent of its photo was told for that: the glass of the theme left there keeps the theme's.
        val clear = Asked("clear", Base(ground = Ground.Glass, clear = 0.3f), Spot(5, 0, 0, 2, 2), Panel.Auto, listOf(label(dark), writing(dark)), tint = 0.2f, cover = 0.7f)
        val veiled = here(clear, torch, veil = ofPage)
        assertEquals(listOf<Int?>(null, null), veiled.getValue("clear").colours)
        assertTrue(veiled.getValue("torch").inked)
        assertEquals(peach, veiled.getValue("torch").colours[0])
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
    fun `with another theme what a widget has under it stays until it is said how it stands there, and no colour does`() {
        val veiled = Stand(came = true, cover = 0.6f, colours = listOf(ON_DARK, null), lost = true, inked = true)
        val bared = Stand(bare = true, colours = listOf(ON_DARK), lost = true)
        val home = Standing(mapOf("veiled" to veiled, "bared" to bared), listOf("dark", 1), setOf("bared"))
        assertEquals(home.all, home.on(listOf("dark", 1), byNight))
        val meanwhile = mapOf("veiled" to Stand(came = true, lost = true), "bared" to Stand(bare = true, lost = true))
        assertEquals(meanwhile, home.on(listOf("light", 1), veil = null))
        // Where that Home is all on a veil, so is a pane that is there: no less of it than there was, nor than the dock has.
        val there = meanwhile + ("veiled" to Stand(came = true, cover = 0.6f, lost = true, inked = true))
        for (veil in listOf(byNight, ofPage)) assertEquals("$veil", there, home.on(listOf("light", 1), veil))
        assertEquals(0.92f, home.on(listOf("light", 1), byNight.copy(cover = 0.92f)).getValue("veiled").cover)
        // One that nobody has spoken of yet isn't there on any.
        assertNull(home.on(listOf("light", 1), byNight)["new"])
    }

    @Test
    fun `from the theme of the day to that of the night over one photo, and back, no pane is anything but the veil of that Home`() {
        // As on the Home of who has a light theme by day and a dark one by night: a pane that came, one beside it, a lamp on
        // glass of its own, a clock with nothing under it, one whose glass was taken away, and two that are of a colour.
        val lamp = Base(ground = Ground.Glass)
        val widgets = listOf(
            asked(Ground.Auto, writing(0f..0.6f), id = "battery"),
            asked(Ground.Auto, writing(dark), id = "day", spot = Spot(0, 2, 0, 2, 2)),
            asked(Ground.Glass, writing(0f..0.3f), id = "lamp", spot = Spot(0, 0, 4, 2, 1)),
            asked(Ground.Auto, writing(dark), id = "clock", spot = Spot(0, 0, 2, 4, 2)),
            asked(Ground.Glass, writing(dark), panel = Panel.Off, id = "bared", spot = Spot(1, 0, 0, 2, 2)),
            asked(Ground.Colour, writing(dark), id = "coloured", spot = Spot(1, 2, 0, 2, 2)),
            Asked("tinted", lamp.copy(colour = "p1"), Spot(1, 0, 2, 2, 2), Panel.Auto, listOf(writing(dark)), tint = 0.2f, cover = 0.4f),
        )
        val plain = widgets.filter { it.base.plain }.map { it.id }.toSet()
        assertEquals(setOf("lamp", "bared"), plain)
        fun home(veil: Veil, ink: Int) = Standing(photo(*widgets.toTypedArray(), veil = veil, text = ink), veil, plain)
        val day = home(byNight, navy)
        val night = home(ofPage, text)
        for ((from, to, veil) in listOf(Triple(day, night, ofPage), Triple(night, day, byNight))) {
            val meanwhile = from.on(veil, veil)
            for ((id, last) in to.all) {
                // What is under it is what will be, near enough for the eye, and what is written on it goes with the Home.
                val first = meanwhile.getValue(id)
                assertEquals("$id", last.copy(cover = null, colours = emptyList()), first.copy(cover = null))
                assertEquals("$id", last.cover ?: 0f, first.cover ?: 0f, 0.06f)
            }
            assertEquals(setOf("battery", "day", "lamp"), meanwhile.filterValues { it.came && it.inked }.keys)
            assertEquals(setOf("clock", "bared", "battery", "day", "lamp"), meanwhile.filter { (id, stand) -> stand.ofHome(widgets.first { it.id == id }.base) }.keys)
        }

        // From a wallpaper that the theme was drawn for, or to it, the pane is what the Home that comes has: of the glass of the
        // theme there, and of the veil over the photo, before anyone has said how much of it is needed.
        val own = Standing(stands(widgets, ON_DARK, text), null, plain)
        val over = own.on(ofPage, ofPage)
        for (id in listOf("battery", "day", "lamp")) assertEquals(id, Stand(came = true, lost = true, inked = true), over.getValue(id))
        for ((id, stand) in day.on(null, veil = null)) assertFalse(id, stand.inked)
        // The lamp has the glass that its file gives it, whichever way that is said.
        assertTrue(day.on(null, veil = null).getValue("lamp").themed(lamp))
    }

    /** How the widget of what plays stands, with this behind its words, behind the name of the app, and behind its keys. */
    private fun plays(words: Seen?, label: Seen?, keys: Seen?, ground: Ground = Ground.Auto, colour: String = "accent", vararg before: Part): Stand {
        val spec = WidgetSpec(base = Base(ground = ground), parts = before.toList() + Part(PartKind.Playing, 0f, 0f, 1f, 1f, colour = colour))
        val marks = spec.marks({ 1f }, named::getValue, { Pieces(words, label, keys) }) { Seen(dark, body = 15f) }
        assertEquals("one for each part, and two more", spec.parts.size + 2, marks.size)
        return stands(listOf(Asked("one", spec.base, Spot(0, 0, 0, 4, 2), Panel.Auto, marks, tint = 1f, cover = 0.92f)), ON_DARK, navy, drawn = true).getValue("one")
    }

    @Test
    fun `what plays is written in the colour of the text, and the name of its app in that of its part`() {
        fun seen(under: ClosedFloatingPointRange<Float>) = Seen(under, body = 13.5f)
        val spec = WidgetSpec(parts = listOf(said(), Part(PartKind.Playing, 0f, 0f, 1f, 1f), said(), Part(PartKind.Playing, 0f, 0f, 1f, 1f)))
        assertEquals("after all the parts, two for each", listOf<Int?>(null, 4, null, 6), spec.parts.indices.map(spec::label))
        assertEquals(listOf(1, 3), spec.playing())

        // Over a dark wallpaper all of it is read: the name of the app has no colour told, so it has its own.
        val read = plays(seen(dark), seen(dark), seen(dark))
        assertFalse(read.came)
        assertEquals(ON_DARK, read.colours[0])
        assertEquals("the keys", ON_DARK, read.colours[2])
        // Where the accent isn't read it is in the colour of the text, as in any other widget.
        val pale = plays(seen(this.pale), seen(this.pale), seen(this.pale), colour = "#FFFFFF")
        assertEquals(pale.colours[0], pale.colours[1])
        // Over a wallpaper that nothing is read on it has a pane, whichever of the three it is that isn't.
        for (at in 0..2) {
            val pieces = List(3) { if (it == at) seen(busy) else seen(dark) }
            assertTrue("$at", plays(pieces[0], pieces[1], pieces[2]).came)
        }
        // What it has no room for asks for nothing.
        assertFalse(plays(null, null, null).came)
        assertFalse(plays(seen(dark), null, seen(dark)).came)
    }

    @Test
    fun `what plays on a pane or a photo of its widget is in the colours of the file`() {
        val all = Part(PartKind.Photo, 0f, 0f, 1f, 1f, photo = "a.jpg")
        val stand = plays(Seen(busy, body = 13.5f), Seen(busy, body = 12f), Seen(busy), Ground.Auto, "accent", all)
        assertFalse(stand.came)
        assertEquals(listOf<Int?>(null, navy, named.getValue("accent"), navy), stand.colours)
    }

    /** How the widget of the events stands, with this behind its words and behind today, and these colours behind its lines. */
    private fun dates(words: Seen?, label: Seen?, behind: Int? = shade, soft: Int? = mist, colour: String = "accent"): Stand {
        val spec = WidgetSpec(base = Base(ground = Ground.Auto), parts = listOf(Part(PartKind.Agenda, 0f, 0f, 1f, 1f, colour = colour)))
        val marks = spec.marks({ 1f }, named::getValue, agenda = { Dated(words, label, behind, soft) }) { Seen(dark, body = 15f) }
        assertEquals("one for each part, and three more", spec.parts.size + 3, marks.size)
        return stands(listOf(Asked("one", spec.base, Spot(0, 0, 0, 4, 2), Panel.Auto, marks, tint = 1f, cover = 0.92f)), ON_DARK, navy, drawn = true).getValue("one")
    }

    private val shade = hexToArgb("#203040")!!
    private val mist = hexToArgb("#8090A0")!!

    @Test
    fun `the events are in the colour of the text, today in that of its part, and their lines are told what is behind them`() {
        fun seen(under: ClosedFloatingPointRange<Float>) = Seen(under, body = 13.5f)
        val spec = WidgetSpec(parts = listOf(said(), Part(PartKind.Agenda, 0f, 0f, 1f, 1f), Part(PartKind.Playing, 0f, 0f, 1f, 1f), Part(PartKind.Agenda, 0f, 0f, 1f, 1f)))
        assertEquals("after the parts and what plays, three for each", listOf<Int?>(null, 6, null, 9), spec.parts.indices.map(spec::agendaLabel))
        assertEquals(listOf(1, 3), spec.agenda())
        assertEquals(listOf(7, 8), listOf(spec.agendaBehind(1, paned = false), spec.agendaBehind(1, paned = true)))
        assertNull(spec.agendaBehind(0, paned = false))

        // Over a dark wallpaper all of it is read, and what is behind the lines comes back as it was told, there and under a pane.
        val read = dates(seen(dark), seen(dark))
        assertFalse(read.came)
        assertEquals(ON_DARK, read.colours[0])
        assertEquals(listOf<Int?>(shade, mist), read.colours.drop(2))
        // Where the accent isn't read today is in the colour of the text, as in any other widget.
        val pale = dates(seen(this.pale), seen(this.pale), colour = "#FFFFFF")
        assertEquals(pale.colours[0], pale.colours[1])
        // Over a wallpaper where its words or today aren't read it has a pane.
        assertTrue(dates(seen(busy), seen(dark)).came)
        assertTrue(dates(seen(dark), seen(busy)).came)
        // The colours behind the lines are nothing to read: the lines stand out from them by themselves.
        assertFalse(dates(seen(dark), seen(dark), hexToArgb("#FFFFFF"), hexToArgb("#000000")).came)
        assertFalse("nothing is known of them yet", dates(seen(dark), seen(dark), null, null).came)
        assertFalse("what it has no room for asks for nothing", dates(null, null).came)
    }

    @Test
    fun `every kind of part there is says what it is to who reads it`() {
        for (kind in PartKind.entries) assertTrue("$kind", kind.mark != Mark.Kind.Unknown)
        assertEquals(Mark.Kind.Writing, PartKind.Text.mark)
        assertEquals(Mark.Kind.Writing, PartKind.Month.mark)
        assertEquals(Mark.Kind.Writing, PartKind.Playing.mark)
        assertEquals(Mark.Kind.Writing, PartKind.Agenda.mark)
        for (kind in listOf(PartKind.Ring, PartKind.Bar, PartKind.Dial, PartKind.Shape)) assertEquals(Mark.Kind.Sign, kind.mark)
        for (kind in listOf(PartKind.App, PartKind.Photo, PartKind.Pane)) assertEquals(Mark.Kind.Aside, kind.mark)
    }
}
