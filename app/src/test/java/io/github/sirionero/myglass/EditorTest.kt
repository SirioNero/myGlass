package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.brings
import io.github.sirionero.myglass.widget.newPart
import io.github.sirionero.myglass.widget.roundIn
import io.github.sirionero.myglass.widget.roundedBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the editor of a widget does with it: where a part comes, how round it is, and what is asked for when it is saved. */
class EditorTest {
    private fun place(part: Part) = listOf(part.x, part.y, part.w, part.h)

    /** The parts that lay themselves out in the room they have. */
    private val laid = listOf(PartKind.Playing, PartKind.Agenda, PartKind.Date)

    @Test
    fun `what plays, the events and the day take all of a widget that has nothing else`() {
        for (kind in laid) for ((w, h) in listOf(2 to 2, 4 to 1, 1 to 1, 4 to 2)) {
            assertEquals("$kind in $w by $h", listOf(0f, 0f, 1f, 1f), place(newPart(kind, WidgetSpec(w = w, h = h))))
        }
    }

    @Test
    fun `beside what there is they come under it, or on its right where it is one row high, and never over all of it`() {
        val clock = Part(PartKind.Text, text = "{time}")
        for (kind in laid) {
            for ((w, h) in listOf(2 to 2, 4 to 2, 2 to 3, 4 to 4)) {
                val part = newPart(kind, WidgetSpec(w = w, h = h, parts = listOf(clock)))
                assertEquals("$kind in $w by $h", listOf(0f, 0.55f, 1f, 0.45f), place(part))
            }
            for (w in listOf(1, 2, 4)) {
                val part = newPart(kind, WidgetSpec(w = w, h = 1, parts = listOf(clock)))
                assertEquals("$kind in $w by 1", listOf(0.5f, 0f, 0.5f, 1f), place(part))
            }
            // In the colour of the accent, as the name of the app and today are; and on the widget, as every part.
            val part = newPart(kind, WidgetSpec(parts = listOf(clock)))
            assertEquals("accent", part.colour)
            assertEquals(part, part.inside())
        }
    }

    @Test
    fun `the other parts come where they always did, whatever is there`() {
        for (kind in PartKind.entries - laid) {
            val alone = newPart(kind, WidgetSpec())
            assertEquals("$kind", alone, newPart(kind, WidgetSpec(w = 4, h = 1, parts = listOf(Part(PartKind.Ring)))))
            assertTrue("$kind", place(alone) != listOf(0f, 0f, 1f, 1f))
        }
    }

    @Test
    fun `saved, a widget asks for what plays and the events only where it brings them`() {
        val clock = Part(PartKind.Text, text = "{time}")
        for (kind in listOf(PartKind.Playing, PartKind.Agenda)) {
            val with = WidgetSpec(parts = listOf(clock, newPart(kind, WidgetSpec())))
            val without = WidgetSpec(parts = listOf(clock))
            assertTrue("$kind: a new widget had nothing before", with.brings(kind, null))
            assertTrue("$kind: added in the editor", with.brings(kind, without))
            // Saved again, whatever was changed meanwhile: who said «Not now» when it came is not asked again.
            assertFalse("$kind: it was there", with.copy(w = 4, parts = with.parts.reversed()).brings(kind, with))
            assertFalse("$kind: taken away", without.brings(kind, with))
            assertFalse("$kind: never there", without.brings(kind, without))
            assertFalse("$kind: a new widget without it", without.brings(kind, null))
        }
        // The one is not the other.
        val playing = WidgetSpec(parts = listOf(newPart(PartKind.Playing, WidgetSpec())))
        val both = WidgetSpec(parts = playing.parts + newPart(PartKind.Agenda, playing))
        assertTrue(both.brings(PartKind.Agenda, playing))
        assertFalse(both.brings(PartKind.Playing, playing))
    }

    @Test
    fun `the corners are shown as round as they are seen, and stay as a finger chose them`() {
        // A cell of the usual grid, and two.
        val one = 72f
        val two = 158f
        val plain = Base()
        assertEquals("seen on one cell", 18f, plain.roundIn(one), 0f)
        assertEquals("seen on two", 30f, plain.roundIn(two), 0f)
        for (hand in listOf(0f, 12f, 18f, 29.5f, 30f, 45f, 60f)) {
            val chosen = plain.roundedBy(hand)
            assertEquals("$hand, as it is said", hand, chosen.radius, 0.0001f)
            for (wide in listOf(one, two, 48f)) assertEquals("$hand on $wide", hand, chosen.roundIn(wide), 0.0001f)
            // And so it is in the file, and once it is read again.
            val again = GlassJson.decodeFromString(Base.serializer(), GlassJson.encodeToString(Base.serializer(), chosen))
            assertEquals("$hand read again", hand, again.roundIn(one), 0.0001f)
        }
        // Chosen again where they are, they are what is seen.
        assertEquals(plain.roundIn(one), plain.roundedBy(plain.roundIn(one)).roundIn(one), 0f)
    }
}
