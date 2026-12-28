package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.adding
import io.github.sirionero.myglass.widget.brings
import io.github.sirionero.myglass.widget.newPart
import io.github.sirionero.myglass.widget.roundIn
import io.github.sirionero.myglass.widget.roundedBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import kotlin.random.Random

/** What the editor of a widget does with it: where a part comes, how round it is, and what is asked for when it is saved. */
class EditorTest {
    private fun place(part: Part) = listOf(part.x, part.y, part.w, part.h)

    /** The parts that lay themselves out in the room they have. */
    private val laid = listOf(PartKind.Playing, PartKind.Agenda, PartKind.Date)

    /** The ready widgets, by the name of their file, and those that versions before this one had, that may still be on a Home. */
    private fun widgets(folder: String) = File(folder).listFiles().orEmpty().filter { it.extension == "json" }
        .associate { it.name to GlassJson.decodeFromString<WidgetSpec>(it.readText()) }
    private val ready = widgets("src/main/assets/widgets")
    private val before = widgets("src/main/assets/widgets/before").mapKeys { "before/${it.key}" }

    /** How much of the widget two parts are both on. */
    private fun both(a: Part, b: Part): Float =
        maxOf(0f, minOf(a.x + a.w, b.x + b.w) - maxOf(a.x, b.x)) * maxOf(0f, minOf(a.y + a.h, b.y + b.h) - maxOf(a.y, b.y))

    private fun Part.onWidget() = x >= -0.0001f && y >= -0.0001f && x + w <= 1.0001f && y + h <= 1.0001f

    private fun assertPlace(said: String, expected: List<Float>, part: Part) =
        expected.zip(place(part)).forEach { (one, other) -> assertEquals("$said: ${place(part)}", one, other, 0.001f) }

    @Test
    fun `what plays, the events and the day take all of a widget that has nothing else`() {
        for (kind in laid) for ((w, h) in listOf(2 to 2, 4 to 1, 1 to 1, 4 to 2)) {
            assertEquals("$kind in $w by $h", listOf(0f, 0f, 1f, 1f), place(newPart(kind, WidgetSpec(w = w, h = h))))
        }
    }

    @Test
    fun `beside what there is they come under it, or on its right where it is one row high, and never over all of it`() {
        // A clock that ends at 0.4 leaves room under it: there it comes, and the clock stays where it is.
        val clock = Part(PartKind.Text, text = "{time}")
        val all = clock.copy(x = 0f, y = 0f, w = 1f, h = 1f)
        for (kind in laid) {
            for ((w, h) in listOf(2 to 2, 4 to 2, 2 to 3, 4 to 4)) {
                val under = WidgetSpec(w = w, h = h, parts = listOf(clock)).adding(kind)
                assertEquals("$kind in $w by $h", listOf(clock), under.parts.dropLast(1))
                assertPlace("$kind in $w by $h", listOf(0f, 0.4f, 1f, 0.6f), under.parts.last())
                // One that takes all of it ends higher, and the new one is a strip along the bottom.
                val strip = WidgetSpec(w = w, h = h, parts = listOf(all)).adding(kind)
                assertPlace("$kind under all in $w by $h", listOf(0f, 0f, 1f, 0.55f), strip.parts[0])
                assertPlace("$kind under all in $w by $h", listOf(0f, 0.55f, 1f, 0.45f), strip.parts[1])
            }
            for (w in listOf(1, 2, 4)) {
                // A row high, across: on the right of what ends at 0.45, else in the right half, what is there shorter from its end.
                val beside = WidgetSpec(w = w, h = 1, parts = listOf(clock.copy(w = 0.35f))).adding(kind)
                assertPlace("$kind in $w by 1", listOf(0.45f, 0f, 0.55f, 1f), beside.parts.last())
                val half = WidgetSpec(w = w, h = 1, parts = listOf(clock)).adding(kind)
                assertPlace("$kind in $w by 1", listOf(0.1f, 0.1f, 0.4f, 0.3f), half.parts[0])
                assertPlace("$kind in $w by 1", listOf(0.5f, 0f, 0.5f, 1f), half.parts[1])
            }
            // In the colour of the accent, as the name of the app and today are; and on the widget, as every part.
            val part = newPart(kind, WidgetSpec(parts = listOf(clock)))
            assertEquals("accent", part.colour)
            assertEquals(part, part.inside())
        }
    }

    /**
     * In every ready widget, and in those that versions before had, a new part that lays itself out is on none of the others, all
     * of them stay on the widget, and it has the room that each of its forms of its own wants: the widget doesn't grow in the
     * editor, which leaves it in the cells that it has on the Home.
     */
    @Test
    fun `in every ready widget a new part that lays itself out goes on none of the others`() {
        assertEquals(11, ready.size)
        for ((name, widget) in ready + before) for (kind in laid) {
            val said = "$kind in $name"
            val made = widget.adding(kind)
            assertEquals(said, widget.w to widget.h, made.w to made.h)
            assertEquals(said, widget.parts.size + 1, made.parts.size)
            val new = made.parts.last()
            assertEquals(said, kind, new.kind)
            for (part in made.parts) assertTrue("$said: ${place(part)}", part.onWidget())
            for (part in made.parts.dropLast(1)) assertTrue("$said: ${place(part)} and ${place(new)}", both(part, new) < 0.001f)
            if (widget.h >= 2) assertTrue("$said: ${place(new)}", new.w == 1f && new.h >= 0.45f - 0.0001f)
            else assertTrue("$said: ${place(new)}", new.h == 1f && new.w >= 0.5f - 0.0001f)
            // What was apart stays apart.
            for (i in widget.parts.indices) for (j in widget.parts.indices) {
                if (i < j && both(widget.parts[i], widget.parts[j]) == 0f) assertTrue("$said: $i and $j", both(made.parts[i], made.parts[j]) < 0.001f)
            }
        }
    }

    @Test
    fun `the clock keeps its date, the hour makes room, and what has no room goes into the top`() {
        for (kind in laid) {
            val clock = ready.getValue("1-clock.json")
            clock.adding(kind).parts.let { (label, hour, new) ->
                assertEquals("$kind: the date over the hour, as it was", clock.parts[0], label)
                assertPlace("$kind: the hour", listOf(0.008f, 0.255f, 0.89f, 0.295f), hour)
                assertPlace("$kind: the new one", listOf(0f, 0.55f, 1f, 0.45f), new)
            }
            // What plays, the events and the day, laid out by themselves, end higher.
            for (name in listOf("10-playing.json", "11-agenda.json", "3-date.json", "5-month.json")) {
                assertPlace("$kind in $name", listOf(0f, 0f, 1f, 0.55f), ready.getValue(name).adding(kind).parts[0])
            }
            // The day of 0.8.0: the number ends higher, and the month and the year under it go up as much.
            before.getValue("before/3-date.0.8.0.json").adding(kind).parts.let { (label, number, month) ->
                assertPlace("$kind: the name of the day", listOf(0.046f, 0.03f, 0.93f, 0.08f), label)
                assertPlace("$kind: the number", listOf(0.026f, 0.13f, 0.95f, 0.242f), number)
                assertPlace("$kind: the month", listOf(0.046f, 0.462f, 0.95f, 0.088f), month)
            }
            // The battery: the ring makes room, and the number in it goes with it.
            ready.getValue("2-battery.json").adding(kind).parts.let { (ring, number) ->
                assertPlace("$kind: the ring", listOf(0.15f, 0.15f, 0.7f, 0.4f), ring)
                assertPlace("$kind: its number", listOf(0.27f, 0.15f + 0.2725f * 0.4f / 0.7f, 0.46f, 0.155f * 0.4f / 0.7f), number)
            }
            // The rings, whose words would be under the new one, and the phone and the torch, a row high: all of it goes into the top, or the left half.
            for ((name, row) in listOf("6-rings.json" to false, "8-phone.json" to true, "9-torch.json" to true)) {
                val widget = ready.getValue(name)
                val made = widget.adding(kind)
                for ((was, now) in widget.parts.zip(made.parts)) {
                    val expected = if (row) listOf(was.x * 0.5f, was.y, was.w * 0.5f, was.h) else listOf(was.x, was.y * 0.55f, was.w, was.h * 0.55f)
                    assertPlace("$kind in $name", expected, now)
                }
                assertPlace("$kind in $name", if (row) listOf(0.5f, 0f, 0.5f, 1f) else listOf(0f, 0.55f, 1f, 0.45f), made.parts.last())
            }
        }
    }

    /** Thousands of widgets made at random, as anyone could have made them in the editor: what is said above holds for every one. */
    @Test
    fun `wherever the parts of a widget are, a new one that lays itself out goes on none of them`() {
        val random = Random(23)
        fun fraction(snapped: Boolean) = if (snapped) random.nextInt(0, 21) / 20f else random.nextFloat()
        repeat(20_000) { round ->
            val snapped = round % 2 == 0
            val parts = List(random.nextInt(1, 7)) {
                val w = maxOf(Part.MIN, fraction(snapped))
                val h = maxOf(Part.MIN, fraction(snapped))
                Part(PartKind.Text, x = fraction(snapped) * (1f - w), y = fraction(snapped) * (1f - h), w = w, h = h)
            }
            val widget = WidgetSpec(w = random.nextInt(1, 5), h = random.nextInt(1, 5), parts = parts)
            val made = widget.adding(laid[round % laid.size])
            fun holds(ok: Boolean) { if (!ok) fail("$round: ${widget.w}×${widget.h} ${parts.map { place(it) }} → ${made.parts.map { place(it) }}") }
            val new = made.parts.last()
            for (part in made.parts) holds(part.onWidget())
            for (part in made.parts.dropLast(1)) holds(both(part, new) < 0.001f)
            holds(if (widget.h >= 2) new.h >= 0.45f - 0.0001f else new.w >= 0.5f - 0.0001f)
            for (i in parts.indices) for (j in parts.indices) {
                if (i < j && both(parts[i], parts[j]) <= 0.0001f) holds(both(made.parts[i], made.parts[j]) < 0.001f)
            }
        }
    }

    @Test
    fun `the other parts come where they always did, whatever is there`() {
        for (kind in PartKind.entries - laid) {
            val alone = newPart(kind, WidgetSpec())
            assertEquals("$kind", alone, newPart(kind, WidgetSpec(w = 4, h = 1, parts = listOf(Part(PartKind.Ring)))))
            assertTrue("$kind", place(alone) != listOf(0f, 0f, 1f, 1f))
            // And what is there stays as it is.
            assertEquals("$kind", listOf(Part(PartKind.Ring)), WidgetSpec(parts = listOf(Part(PartKind.Ring))).adding(kind).parts.dropLast(1))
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
