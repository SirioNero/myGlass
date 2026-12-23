package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.widget.Live
import io.github.sirionero.myglass.widget.Measure
import io.github.sirionero.myglass.widget.PLACEHOLDERS
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.daysUntil
import io.github.sirionero.myglass.widget.fill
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
    fun `somebody else's widget is brought within limits`() {
        val wild = WidgetSpec(w = 99, h = 0, parts = List(500) { Part(PartKind.Text, colour = "x", weight = 5000, photo = "../../secret") }).safe()
        assertEquals(4 to 1, wild.w to wild.h)
        assertEquals(WidgetSpec.MAX_PARTS, wild.parts.size)
        assertTrue(wild.parts.all { it.colour == "ink" && it.weight == 900 && it.photo.isEmpty() })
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
