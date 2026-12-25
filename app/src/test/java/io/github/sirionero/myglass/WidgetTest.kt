package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.widget.Live
import io.github.sirionero.myglass.widget.Measure
import io.github.sirionero.myglass.widget.PLACEHOLDERS
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartAlign
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.daysUntil
import io.github.sirionero.myglass.widget.fill
import io.github.sirionero.myglass.widget.longest
import io.github.sirionero.myglass.widget.measure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class WidgetTest {
    private val live = Live(
        now = ZonedDateTime.of(2026, 12, 23, 9, 5, 7, 0, ZoneId.of("Europe/Rome")),
        battery = 78,
        locale = Locale.ITALY,
        storage = 0.421f,
    )

    @Test
    fun `placeholders write the moment`() {
        assertEquals("09:05", fill("{time}", live))
        assertEquals("mercoledì 23 dicembre", fill("{weekday} {date}", live))
        assertEquals("MERCOLEDÌ", fill("{WEEKDAY}", live))
        // What the big clock has over the time.
        assertEquals("MERCOLEDÌ 23 DICEMBRE", fill("{WEEKDAY} {DATE}", live))
        assertEquals("mer", fill("{weekday:3}", live))
        assertEquals("Natale tra 2 giorni", fill("Natale tra {until:12-25} giorni", live))
        assertEquals("78% 42%", fill("{battery} {storage}", live))
        assertEquals("–", fill("{alarm}", live))
        assertEquals("9:05", fill("{time}", live.copy(hours24 = false)))
        assertEquals("December 23", fill("{date}", live.copy(locale = Locale.US)))
    }

    @Test
    fun `a placeholder that does not exist stays as written`() {
        assertEquals("{tempo} {until:boh} {", fill("{tempo} {until:boh} {", live))
    }

    @Test
    fun `every placeholder of the editor works`() {
        for (one in PLACEHOLDERS) assertTrue(one, "{$one}" != fill("{$one}", live))
    }

    @Test
    fun `a text at its longest is as long as on any day and at any hour`() {
        assertEquals("Batteria", longest("Batteria", live))
        assertTrue(longest("{WEEKDAY} {DATE}", live).matches(Regex("MERCOLEDÌ 2\\d SETTEMBRE")))
        assertEquals("settembre 2026", longest("{month} {year}", live))
        assertEquals("100% 100%", longest("{battery} {storage}", live))
        // An alarm that isn't set yet, and a clock of 12 hours, where 9:05 is a digit shorter.
        assertEquals("00:00", longest("{alarm}", live))
        assertEquals("12:00", longest("{time}", live.copy(hours24 = false)))
        assertEquals(3, longest("{until:12-25}", live).length)
        val days = (0L..400L).map { live.copy(now = live.now.plusDays(it).plusHours(it), battery = (it % 101).toInt(), alarm = live.now) }
        val written = PLACEHOLDERS.map { "{$it}" } + PLACEHOLDERS.map { "{${it.uppercase(Locale.ROOT)}}" } +
            listOf("{weekday:3} {day} {month:3}", "{WEEKDAY} {DATE}", "{date}, {time}", "Natale tra {until:12-25} giorni", "{month} {weekday} {week}")
        for (locale in listOf(Locale.ITALY, Locale.US, Locale.GERMANY)) for (hours24 in listOf(true, false)) for (text in written) {
            val longest = longest(text, live.copy(locale = locale, hours24 = hours24))
            for (day in days) {
                val that = fill(text, day.copy(locale = locale, hours24 = hours24))
                assertTrue("$that is longer than $longest", that.length <= longest.length)
            }
        }
    }

    @Test
    fun `what is narrower than its box begins where its side says`() {
        assertEquals(0f, PartAlign.Start.from(100f, 40f), 0f)
        assertEquals(30f, PartAlign.Centre.from(100f, 40f), 0f)
        assertEquals(60f, PartAlign.End.from(100f, 40f), 0f)
        for (side in PartAlign.entries) assertEquals(0f, side.from(100f, 100f), 0f)
    }

    @Test
    fun `days until a date go on to next year`() {
        val today = LocalDate.of(2026, 12, 26)
        assertEquals(364L, daysUntil(today, "12-25"))
        assertEquals(0L, daysUntil(today, "12-26"))
        assertEquals(5L, daysUntil(today, "2026-12-31"))
        assertEquals(null, daysUntil(today, "02-31"))
    }

    @Test
    fun `measures stay between empty and full`() {
        for (what in Measure.entries) for (day in 0L..400L) {
            val value = measure(what, live.copy(now = live.now.plusDays(day).plusHours(day)))
            assertTrue("$what $value", value in 0f..1f)
        }
        assertEquals(0.78f, measure(Measure.Battery, live), 0.001f)
    }

    @Test
    fun `a part stays on the widget`() {
        val part = Part(PartKind.Text, x = 0.9f, y = -1f, w = 0.5f, h = 0f).inside()
        assertTrue(part.x + part.w <= 1.0001f && part.y == 0f && part.h == Part.MIN)
    }

    @Test
    fun `a part at the edge can be pulled`() {
        // 1 - 0.98 is less than 0.02 in a Float.
        val corner = Part(PartKind.Shape, x = 0.98f, y = 0.98f, w = 0.02f, h = 0.02f)
        assertEquals(corner, corner.stretched(0.5f, -1f))
        for (i in 0..1000) {
            val part = Part(PartKind.Shape, x = i / 1000f, y = 1f - i / 1000f, w = Part.MIN, h = Part.MIN).inside()
            for (to in listOf(-1f, 0f, Part.MIN, 0.4f, 1f, 9f)) {
                val pulled = part.stretched(to, to)
                assertTrue("$pulled", pulled.w >= Part.MIN && pulled.x + pulled.w <= 1.0001f && pulled.h >= Part.MIN && pulled.y + pulled.h <= 1.0001f)
            }
        }
        val free = Part(PartKind.Shape, x = 0.1f, y = 0.1f, w = 0.2f, h = 0.2f).stretched(0.5f, 0.6f)
        assertEquals(0.5f to 0.6f, free.w to free.h)
    }

    @Test
    fun `somebody else's widget is brought within limits`() {
        val wild = WidgetSpec(w = 99, h = 0, parts = List(500) { Part(PartKind.Text, colour = "x", weight = 5000, photo = "../../secret") }).safe()
        assertEquals(6 to 1, wild.w to wild.h)
        assertEquals(WidgetSpec.MAX_PARTS, wild.parts.size)
        assertTrue(wild.parts.all { it.colour == "ink" && it.weight == 900 && it.photo.isEmpty() })
    }

    @Test
    fun `a widget can be as large as a page of the largest Home`() {
        assertEquals(Shape.COLS.last to Shape.ROWS.last, WidgetSpec.WIDEST to WidgetSpec.TALLEST)
        // One made for six columns by eight rows is not made smaller by being shared, or by a copy of everything.
        val whole = WidgetSpec(w = 6, h = 8)
        assertEquals(whole, whole.safe())
        assertEquals(6 to 8, WidgetSpec(w = 7, h = 9).safe().let { it.w to it.h })
        assertEquals(1 to 1, WidgetSpec(w = 0, h = -3).safe().let { it.w to it.h })
    }

    @Test
    fun `somebody else's translations are kept short too`() {
        val long = "x".repeat(5000)
        val wild = WidgetSpec(parts = listOf(Part(PartKind.Text, text = "hi"), Part(PartKind.Text, text = long)), texts = mapOf("it" to mapOf("hi" to long, long to "ciao"))).safe()
        assertEquals(listOf(long.take(WidgetSpec.MAX_TEXT), "ciao"), wild.spoken("it").parts.map { it.text })
        assertEquals(listOf("hi", long.take(WidgetSpec.MAX_TEXT)), wild.spoken("fr").parts.map { it.text })
    }

    @Test
    fun `fixed texts are translated once`() {
        val spec = GlassJson.decodeFromString<WidgetSpec>(File("src/main/assets/widgets/8-phone.json").readText())
        assertEquals("Batteria", spec.spoken("it").parts.first().text)
        assertEquals("Battery", spec.spoken("fr").parts.first().text)
        assertTrue(spec.spoken("it").texts.isEmpty())
    }

    @Test
    fun `the ready-made widgets can be read and written back`() {
        val files = File("src/main/assets/widgets").listFiles().orEmpty().filter { it.extension == "json" }
        assertTrue(files.size >= 9)
        for (file in files) {
            val spec = GlassJson.decodeFromString<WidgetSpec>(file.readText())
            assertEquals(file.name, spec, spec.safe())
            assertTrue(file.name, spec.label("it").isNotEmpty() && spec.parts.isNotEmpty())
            assertEquals(file.name, spec, GlassJson.decodeFromString<WidgetSpec>(GlassJson.encodeToString(WidgetSpec.serializer(), spec)))
        }
    }
}
