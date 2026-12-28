package io.github.sirionero.myglass

import io.github.sirionero.myglass.widget.AgendaLayout
import io.github.sirionero.myglass.widget.DayLayout
import io.github.sirionero.myglass.widget.DayLayout.Foot
import io.github.sirionero.myglass.widget.DayLayout.Form
import io.github.sirionero.myglass.widget.DayLayout.Name
import io.github.sirionero.myglass.widget.DayNames
import io.github.sirionero.myglass.widget.DayWords
import io.github.sirionero.myglass.widget.FOOT_WEIGHT
import io.github.sirionero.myglass.widget.LABEL_WEIGHT
import io.github.sirionero.myglass.widget.MonthDays
import io.github.sirionero.myglass.widget.dayNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Font
import java.awt.font.FontRenderContext
import java.awt.font.TextAttribute
import java.awt.font.TextLayout
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.util.Locale

/** How Oggi and Mese lay themselves out at every size, with the letters of myGlass as they are drawn. */
class DayLayoutTest {
    /** The letters of myGlass, kerned as Compose draws them: so wide is a text for each dp of how large. */
    private val fonts = mapOf(FOOT_WEIGHT to "text_medium", LABEL_WEIGHT to "text_semibold").mapValues { (_, file) ->
        Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/$file.otf"))
            .deriveFont(mapOf(TextAttribute.SIZE to 1000f, TextAttribute.KERNING to TextAttribute.KERNING_ON, TextAttribute.LIGATURES to TextAttribute.LIGATURES_ON))
    }
    private val drawn = FontRenderContext(null, true, true)
    private fun wide(text: String, weight: Int): Float = TextLayout(text, fonts.getValue(weight), drawn).advance / 1000f

    private val italian = dayNames(Locale.ITALY, 2026, ::wide)
    private val english = dayNames(Locale.US, 2026, ::wide)
    private val bare = 215f / 183f

    /** Wednesday 23 September 2026: the longest name of a day and of a month, in both languages. */
    private val day = LocalDate.of(2026, 9, 23)

    /**
     * Where a widget so many [w] and [h] cells large lays its parts out on a screen 411 dp wide, in a grid of so many [columns] and
     * [rows]: as in the drawing, 16 in from the edge of a pane, and right on the wallpaper 8, with letters a sixth larger; and
     * [large] times larger, as with the largest letters of the phone.
     */
    private fun layout(columns: Int, rows: Int, w: Int, h: Int, paned: Boolean, names: DayNames, month: Boolean = false, weeks: Int = 5, large: Float = 1f): DayLayout {
        val cell = (411.43f - 36f) / columns
        val high = (758.3f - 6f - 61.1f) / rows
        val edge = if (paned) 16f else 8f
        return DayLayout(w * cell - 14f - 2 * edge, h * high - 14f - 2 * edge, large * if (paned) 1f else bare, names, month, weeks, paned)
    }

    private fun DayLayout.said(): String {
        val label = label?.let { if (month) DayWords.month(Month.SEPTEMBER, name!!, Locale.ITALY) else DayWords.day(DayOfWeek.WEDNESDAY, name!!, Locale.ITALY) }
        return listOfNotNull(label, number?.let { "23" }, foot?.let { DayWords.foot(day, it, Locale.ITALY) }).joinToString(" ")
    }

    @Test
    fun `the longest names are those of Wednesday and of September, in the weight that each is written in`() {
        assertEquals(wide("MERCOLEDÌ", LABEL_WEIGHT), italian.days, 0.001f)
        assertEquals(wide("WEDNESDAY", LABEL_WEIGHT), english.days, 0.001f)
        assertEquals(wide("SETTEMBRE", LABEL_WEIGHT), italian.months, 0.001f)
        assertEquals(wide("settembre 2026", FOOT_WEIGHT), italian.dated, 0.001f)
        assertEquals(wide("September 2026", FOOT_WEIGHT), english.dated, 0.001f)
        assertEquals(wide("settembre", FOOT_WEIGHT), italian.named, 0.001f)
        assertEquals(wide("2026", FOOT_WEIGHT), italian.year, 0.001f)
        // As the drawing measured them.
        assertEquals(5.855f, italian.days, 0.005f)
        assertEquals(6.409f, english.days, 0.005f)
        assertEquals(7.592f, italian.dated, 0.005f)
    }

    @Test
    fun `the words are those of the language of the phone`() {
        assertEquals("MERCOLEDÌ", DayWords.day(DayOfWeek.WEDNESDAY, Name.Full, Locale.ITALY))
        assertEquals("MER", DayWords.day(DayOfWeek.WEDNESDAY, Name.Short, Locale.ITALY))
        assertEquals("WED", DayWords.day(DayOfWeek.WEDNESDAY, Name.Short, Locale.US))
        assertEquals("SETTEMBRE", DayWords.month(Month.SEPTEMBER, Name.Full, Locale.ITALY))
        assertEquals("settembre 2026", DayWords.foot(day, Foot.Dated, Locale.ITALY))
        assertEquals("September", DayWords.foot(day, Foot.Month, Locale.US))
        assertEquals("2026", DayWords.foot(day, Foot.Year, Locale.ITALY))
        assertEquals("L", DayWords.initial(DayOfWeek.MONDAY, Locale.ITALY))
        // TalkBack says all of it, wherever only the number is seen.
        assertEquals("mercoledì 23 settembre 2026", DayWords.spoken(day, Locale.ITALY))
        assertEquals("Wednesday, September 23, 2026", DayWords.spoken(day, Locale.US))
    }

    /** What the drawing of Oggi says of a screen 411 wide, in Italian: the size of the number right on the wallpaper, and on a pane. */
    @Test
    fun `Oggi in a grid of 4 by 6`() {
        // One cell: the short name over the number, as large as the cell is wide.
        layout(4, 6, 1, 1, false, italian).run {
            assertEquals(Form.Named, form)
            assertEquals("MER 23", said())
            assertEquals(58.1f, number!!.size, 0.1f)
        }
        assertEquals(43.5f, layout(4, 6, 1, 1, true, italian).number!!.size, 0.1f)
        assertEquals("MER 23", layout(4, 6, 1, 2, true, italian).said())
        // Two across, one down: a line, the number beside its name and the month.
        layout(4, 6, 2, 1, false, italian).run {
            assertEquals(Form.Strip, form)
            assertEquals("MERCOLEDÌ 23 settembre", said())
            assertEquals(51.7f, number!!.size, 0.1f)
        }
        assertEquals(44f, layout(4, 6, 2, 1, true, italian).number!!.size, 0.01f)
        // Two cells and more: all of it, the number as large as in the drawing.
        for (w in 2..4) {
            assertEquals("MERCOLEDÌ 23 settembre 2026", layout(4, 6, w, 2, false, italian).said())
            assertEquals(108.1f, layout(4, 6, w, 2, false, italian).number!!.size, 0.1f)
            assertEquals(92f, layout(4, 6, w, 2, true, italian).number!!.size, 0.01f)
        }
        // A line four cells wide has the year too.
        layout(4, 6, 4, 1, true, italian).run {
            assertEquals(Form.Strip, form)
            assertEquals("MERCOLEDÌ 23 settembre 2026", said())
        }
    }

    @Test
    fun `Oggi in a grid of 5 by 7 and of 6 by 8`() {
        assertEquals("MER 23", layout(5, 7, 1, 1, false, italian).said())
        assertEquals(41f, layout(5, 7, 1, 1, false, italian).number!!.size, 0.1f)
        assertEquals(26.4f, layout(5, 7, 1, 1, true, italian).number!!.size, 0.1f)
        // Two across have no room for the month beside the number, nor under it: the name over it.
        layout(5, 7, 2, 1, false, italian).run {
            assertEquals(Form.Named, form)
            assertEquals("MERCOLEDÌ 23", said())
            assertEquals(50.8f, number!!.size, 0.1f)
        }
        assertEquals(35.5f, layout(5, 7, 2, 1, true, italian).number!!.size, 0.1f)
        assertEquals("MERCOLEDÌ 23 settembre", layout(5, 7, 2, 2, false, italian).said())
        assertEquals("MERCOLEDÌ 23 settembre 2026", layout(5, 7, 2, 2, true, italian).said())
        // 6 by 8: right on the wallpaper the short name smaller than a label, and the number as wide as the cell.
        layout(6, 8, 1, 1, false, italian).run {
            assertEquals("MER 23", said())
            assertEquals(13.5f, label!!.size, 0.1f)
            assertEquals(29.6f, number!!.size, 0.1f)
        }
        assertEquals("MERCOLEDÌ 23", layout(6, 8, 2, 1, false, italian).said())
        assertEquals(34.1f, layout(6, 8, 2, 1, false, italian).number!!.size, 0.1f)
        assertEquals("MERCOLEDÌ 23 settembre", layout(6, 8, 2, 2, false, italian).said())
        assertEquals(86.5f, layout(6, 8, 2, 2, false, italian).number!!.size, 0.1f)
        assertEquals(71.9f, layout(6, 8, 2, 2, true, italian).number!!.size, 0.1f)
        assertEquals(104.2f, layout(6, 8, 3, 2, false, italian).number!!.size, 0.1f)
        assertEquals("MERCOLEDÌ 23 settembre 2026", layout(6, 8, 4, 2, true, italian).said())
        assertEquals(Form.Strip, layout(6, 8, 4, 1, false, italian).form)
        // On a pane one cell is 16.6 wide: the number alone, 15 large (Base.inset, in difetti.md).
        layout(6, 8, 1, 1, true, italian).run {
            assertEquals(Form.Alone, form)
            assertEquals("23", said())
            assertEquals(15.1f, number!!.size, 0.1f)
        }
    }

    @Test
    fun `in English it is the same, but for the line of two cells right on the wallpaper`() {
        layout(4, 6, 2, 1, false, english).run {
            assertEquals(Form.Strip, form)
            assertEquals(Name.Short, name)
        }
        assertEquals(Name.Full, layout(4, 6, 2, 1, true, english).name)
        for ((columns, rows) in listOf(4 to 6, 5 to 7, 6 to 8)) for (paned in listOf(false, true)) for ((w, h) in listOf(1 to 1, 1 to 2, 2 to 2, 3 to 2, 4 to 2, 4 to 1)) {
            val it = layout(columns, rows, w, h, paned, italian)
            val en = layout(columns, rows, w, h, paned, english)
            assertEquals("$columns×$rows $w×$h $paned", it.form, en.form)
            assertEquals("$columns×$rows $w×$h $paned", it.number!!.size, en.number!!.size, 0.01f)
        }
    }

    @Test
    fun `Mese has its days where they have room, and today where they don't`() {
        // 4 by 6: the days in two cells, as large as a seventh of the width allows.
        layout(4, 6, 2, 2, false, italian, month = true).run {
            assertEquals(Form.Grid, form)
            assertEquals(13.7f, digits, 0.1f)
            assertEquals("SETTEMBRE", DayWords.month(Month.SEPTEMBER, name!!, Locale.ITALY))
        }
        assertEquals(12.3f, layout(4, 6, 2, 2, true, italian, month = true).digits, 0.1f)
        assertEquals(15.9f, layout(4, 6, 3, 2, false, italian, month = true).digits, 0.1f)
        assertEquals(13.5f, layout(4, 6, 4, 2, true, italian, month = true).digits, 0.1f)
        // In a line this week, under the initials of the days.
        assertEquals(Form.Week, layout(4, 6, 2, 1, true, italian, month = true).form)
        // 5 by 7: two cells right on the wallpaper still have the days, on a pane it is today, with the month over it and the year.
        assertEquals(10.4f, layout(5, 7, 2, 2, false, italian, month = true).digits, 0.1f)
        layout(5, 7, 2, 2, true, italian, month = true).run {
            assertEquals(Form.Named, form)
            assertEquals("SETTEMBRE 23 2026", said())
        }
        // 6 by 8: two cells are today; from three on the days, 13.7 and 12.3 large.
        assertEquals(Form.Named, layout(6, 8, 2, 2, false, italian, month = true).form)
        assertEquals(13.7f, layout(6, 8, 3, 2, false, italian, month = true).digits, 0.1f)
        assertEquals(12.3f, layout(6, 8, 3, 2, true, italian, month = true).digits, 0.1f)
        // One cell: today, with the short name of the month, and the year where it has room.
        assertEquals("SET 23", layout(4, 6, 1, 1, true, italian, month = true).said())
        assertEquals("SET 23 2026", layout(4, 6, 1, 2, false, italian, month = true).said())
        assertEquals("never wider than the part", "SET 23", layout(6, 8, 1, 2, false, italian, month = true).said())
    }

    /** A month of six weeks has its days smaller, but not another form: whether they are there is as for the month with the most. */
    @Test
    fun `the days of a month are there or not whichever month it is`() {
        for (w in 100..420 step 3) for (h in 60..420 step 3) for (letters in listOf(1f, bare, 1.3f, 1.3f * bare)) {
            val forms = (4..6).map { DayLayout(w.toFloat(), h.toFloat(), letters, italian, month = true, weeks = it) }
            assertEquals("$w × $h at $letters", 1, forms.map { it.form }.distinct().size)
            if (forms[0].form == Form.Grid) assertTrue("$w × $h at $letters", forms[0].digits >= forms[2].digits)
        }
        // 6 by 8, three cells on a pane: as large as five weeks have room for in September, and in August, which takes six, smaller.
        assertEquals(12.3f, layout(6, 8, 3, 2, true, italian, month = true, weeks = 5).digits, 0.1f)
        assertEquals(10.4f, layout(6, 8, 3, 2, true, italian, month = true, weeks = 6).digits, 0.1f)
    }

    /** What is in the colour of the part is never smaller than 11 dp, and the days of a month never smaller than 10: smaller they were not read. */
    @Test
    fun `nothing is smaller than it is read, nor goes out of the part`() {
        for (w in 10..420 step 2) for (h in 10..420 step 3) for (letters in listOf(1f, bare, 1.3f, 1.3f * bare)) for (month in listOf(false, true)) {
            val layout = DayLayout(w.toFloat(), h.toFloat(), letters, italian, month)
            val size = "$w × $h at $letters, ${if (month) "month" else "day"}"
            layout.label?.let { assertTrue(size, it.size >= DayLayout.LABEL_LEAST - 0.001f) }
            if (layout.form == Form.Grid || layout.form == Form.Week) assertTrue(size, layout.digits >= DayLayout.DIGITS_LEAST - 0.001f)
            val grounds = layout.grounds()
            for (one in listOfNotNull(grounds.words, grounds.label)) {
                assertTrue("$size: $one", one.right <= w + 0.01f)
            }
            // The number is never larger than the part, and where it has a name over it, twice as large as a label at least; in a line
            // the month is a line of the events under the name.
            layout.number?.let { number ->
                assertTrue(size, number.size * AgendaLayout.DIGITS_WIDE <= w + 0.01f && number.base <= h + 0.01f)
                if (layout.form == Form.Named) assertTrue(size, number.size >= AgendaLayout.NAMED * letters - 0.01f)
                if (layout.form == Form.Strip) assertTrue(size, layout.under!!.base - layout.label!!.base >= AgendaLayout.LINE * letters - 0.01f)
            }
            // A week in a line goes out of it no more than the words of what plays, from the top of what is over it to where it rests.
            if (layout.form == Form.Week) {
                val top = layout.label?.let { it.base - DayLayout.CAP_HIGH * it.size } ?: (layout.initials - DayLayout.CAP_HIGH * layout.digits)
                assertTrue(size, layout.week(0) - top <= h + 4.51f)
                assertEquals(size, h / 2f, (top + layout.week(0)) / 2, 0.01f)
            }
        }
    }

    /** Beside what plays and the events, on the same rows, it is written on their lines: the month on a pane, where its box is seen. */
    @Test
    fun `the name rests on the line of today in the events, and the month on that of the last line of what plays`() {
        for ((w, h) in listOf(141.7f to 183f, 329.4f to 183f, 157.7f to 199f)) for (letters in listOf(1f, bare)) {
            val oggi = DayLayout(w, h, letters, italian)
            assertEquals(Form.Named, oggi.form)
            assertEquals(AgendaLayout(w, h, letters).today, oggi.label!!.base, 0.001f)
            assertEquals(h - AgendaLayout.TAIL * letters, oggi.under!!.base, 0.001f)
            // Right on the wallpaper the name is on the same line, and the number as large as on a pane.
            val bare = DayLayout(w, h, letters, italian, paned = false)
            assertEquals(oggi.label!!.base, bare.label!!.base, 0f)
            assertEquals(oggi.number!!.size, bare.number!!.size, 0f)
            // The number a little to the left, as that of the events: its digits begin in line with the name.
            assertEquals(-AgendaLayout.NUMBER_IN * oggi.number!!.size, oggi.number!!.x, 0.001f)
            val mese = DayLayout(w, h, letters, italian, month = true)
            assertEquals(Form.Grid, mese.form)
            assertEquals(AgendaLayout(w, h, letters).today, mese.label!!.base, 0.001f)
            assertEquals(h - AgendaLayout.TAIL * letters, mese.week(mese.weeks - 1), 0.001f)
        }
        // In a line the name begins at the top of the number, and the month rests where it does.
        DayLayout(329.4f, 69f, 1f, italian).run {
            assertEquals(Form.Strip, form)
            val number = number!!
            assertEquals(number.base - number.size * AgendaLayout.DIGITS_HIGH, label!!.base - DayLayout.CAP_HIGH * label!!.size, 0.001f)
            assertEquals(number.base, under!!.base, 0.001f)
            assertEquals(69f / 2, number.base - number.size * AgendaLayout.DIGITS_HIGH / 2, 0.001f)
        }
    }

    /**
     * Right on the wallpaper nothing says where the bottom of the widget is: there the month is under the number, its capitals as far
     * from its digits as the name is over them, and not halfway to the icons under the widget, as if it were their label. Where the
     * month already makes the number smaller it is where it was, at the bottom. On a pane it rests on the bottom, where the box ends.
     */
    @Test
    fun `right on the wallpaper the month is right under the number, and on a pane on the bottom`() {
        val gap = DayLayout.CAP_HIGH * AgendaLayout.SMALL + AgendaLayout.NUMBER_GAP
        assertEquals(25.8f, gap, 0.05f)
        for ((columns, rows) in listOf(4 to 6, 5 to 7, 6 to 8)) for (large in listOf(1f, 1.3f)) for ((w, h) in listOf(1 to 2, 2 to 2, 3 to 2, 4 to 2, 2 to 3, 4 to 4)) {
            for (month in listOf(false, true)) {
                val size = "$columns×$rows $w×$h at $large, ${if (month) "month" else "day"}"
                val bare = layout(columns, rows, w, h, false, italian, month, large = large)
                val paned = layout(columns, rows, w, h, true, italian, month, large = large)
                // In a line the month is beside the number, on its line, with a pane or without.
                if (paned.form == Form.Named) paned.under?.let { assertEquals(size, paned.high - AgendaLayout.TAIL * paned.letters, it.base, 0.001f) }
                if (bare.form != Form.Named) continue
                val under = bare.under ?: continue
                val number = checkNotNull(bare.number)
                val bottom = bare.high - AgendaLayout.TAIL * bare.letters
                assertEquals(size, minOf(bottom, number.base + gap * bare.letters), under.base, 0.001f)
                // Nothing else moves: in the same box on a pane the form, the number and what is under it are the same.
                val same = DayLayout(bare.wide, bare.high, bare.letters, italian, month, 5, paned = true)
                assertEquals(size, same.form, bare.form)
                assertEquals(size, same.foot, bare.foot)
                assertEquals(size, same.number!!.size, number.size, 0f)
                assertEquals(size, same.number!!.base, number.base, 0f)
                // Between the digits and the capitals of the month there is at least the air over them.
                assertTrue(size, under.base - DayLayout.CAP_HIGH * under.size - number.base >= AgendaLayout.NUMBER_GAP * bare.letters - 0.001f)
            }
        }
        // Today two cells large right on the wallpaper, in the grids of the phone and with the largest letters: under the number, well
        // over the bottom.
        for ((columns, rows, large) in listOf(Triple(4, 6, 1f), Triple(5, 7, 1f), Triple(6, 8, 1f), Triple(4, 6, 1.3f))) {
            val oggi = layout(columns, rows, 2, 2, false, italian, large = large)
            val size = "$columns×$rows at $large"
            assertEquals(size, Form.Named, oggi.form)
            assertEquals(size, oggi.number!!.base + gap * oggi.letters, oggi.under!!.base, 0.001f)
            assertTrue(size, oggi.under!!.base < oggi.high - AgendaLayout.TAIL * oggi.letters - 10f)
        }
        // Two cells in 4 by 6: the digits end 111.1 from the top of the part, and the month rests 30.3 under them, not 54.7 lower.
        layout(4, 6, 2, 2, false, italian).run {
            assertEquals(111.1f, number!!.base, 0.1f)
            assertEquals(141.5f, under!!.base, 0.1f)
            assertEquals(18.8f, under!!.base - DayLayout.CAP_HIGH * under!!.size - number!!.base, 0.05f)
        }
        // The narrow Month that has no room for its days has its year under the number too.
        layout(4, 6, 1, 2, false, italian, month = true).run {
            assertEquals("SET 23 2026", said())
            assertEquals(number!!.base + gap * letters, under!!.base, 0.001f)
        }
        // Where the number is as large as the month and the year let it be they are where they were, at the bottom.
        DayLayout(141.7f, 120f, 1f, italian, paned = false).run {
            assertNotNull(foot)
            assertEquals(120f - AgendaLayout.TAIL, under!!.base, 0.001f)
        }
    }

    @Test
    fun `the month and the year stay only where the number keeps two thirds of its size with them`() {
        for (h in 120..300) {
            val layout = DayLayout(141.7f, h.toFloat(), 1f, italian)
            if (layout.foot == null) continue
            val without = minOf(DayLayout.MOST, 141.7f / AgendaLayout.DIGITS_WIDE, (h - (AgendaLayout.TODAY_BASE + AgendaLayout.NUMBER_GAP)) / AgendaLayout.DIGITS_HIGH)
            assertTrue("$h", layout.number!!.size >= DayLayout.KEEPS * without - 0.01f)
        }
        // With nothing more under it there is no room for it.
        assertNull(DayLayout(141.7f, 100f, 1f, italian).foot)
        assertNotNull(DayLayout(141.7f, 183f, 1f, italian).foot)
    }

    @Test
    fun `the columns of the days go from edge to edge, and their rows to the line of the bottom`() {
        val mese = DayLayout(141.7f, 183f, 1f, italian, month = true, weeks = 5)
        assertEquals(Form.Grid, mese.form)
        val across = minOf(AgendaLayout.SMALL, 141.7f / 7 / 1.65f)
        assertEquals(0.64f * across, mese.column(0), 0.001f)
        assertEquals(141.7f - 0.64f * across, mese.column(6), 0.001f)
        assertEquals((AgendaLayout.TODAY_BASE + AgendaLayout.STEP), mese.initials, 0.001f)
        assertEquals(183f - AgendaLayout.TAIL, mese.week(4), 0.001f)
        // The disc of today is around the middle of its digits, and never wider than a column.
        assertEquals(mese.week(2) - DayLayout.CAP_HIGH * mese.digits / 2, mese.disc(mese.week(2)), 0.001f)
        assertTrue(mese.radius * 2 <= mese.column(1) - mese.column(0))
        // A line: the name, the initials and this week, all of it in the middle of it.
        DayLayout(329.4f, 69f, 1f, italian, month = true).run {
            assertEquals(Form.Week, form)
            val top = label!!.base - DayLayout.CAP_HIGH * label!!.size
            assertEquals(69f / 2, (top + week(0)) / 2, 0.001f)
            assertEquals(AgendaLayout.LINE, initials - label!!.base, 0.001f)
            assertEquals(AgendaLayout.LINE, week(0) - initials, 0.001f)
        }
    }

    @Test
    fun `the days of a month are in their weeks, from the first day of the week of the phone`() {
        // September 2026 begins on a Tuesday: in Italy one blank before it, in the United States two, and five weeks either way.
        MonthDays(day, DayOfWeek.MONDAY).run {
            assertEquals(1, blank)
            assertEquals(30, days)
            assertEquals(5, weeks)
            assertEquals(2, column(23))
            assertEquals(3, row(23))
            assertEquals(listOf<Int?>(21, 22, 23, 24, 25, 26, 27), weekOf(23))
            assertEquals(listOf<Int?>(28, 29, 30, null, null, null, null), weekOf(30))
        }
        assertEquals(2, MonthDays(day, DayOfWeek.SUNDAY).blank)
        // February 2026 begins on a Sunday: four weeks from Sunday, five from Monday; August 2026, six from Monday.
        assertEquals(4, MonthDays(LocalDate.of(2026, 2, 10), DayOfWeek.SUNDAY).weeks)
        assertEquals(5, MonthDays(LocalDate.of(2026, 2, 10), DayOfWeek.MONDAY).weeks)
        assertEquals(6, MonthDays(LocalDate.of(2026, 8, 10), DayOfWeek.MONDAY).weeks)
        assertEquals(listOf<Int?>(null, null, null, null, null, 1, 2), MonthDays(LocalDate.of(2026, 8, 1), DayOfWeek.MONDAY).weekOf(1))
    }

    @Test
    fun `what is behind its words is where they are, whatever the day`() {
        DayLayout(141.7f, 183f, 1f, italian).grounds().run {
            val label = checkNotNull(label)
            assertEquals(0f, label.left, 0f)
            assertEquals(italian.days * AgendaLayout.LABEL, label.width, 0.01f)
            assertEquals(AgendaLayout.SMALL, body, 0f)
            assertTrue(checkNotNull(words).bottom >= 183f - AgendaLayout.TAIL)
        }
        // Without the month under it, what is in the colour of the text is the number alone, large.
        DayLayout(47.9f, 69.2f, 1f, italian).grounds().run { assertEquals(43.5f, body, 0.1f) }
        DayLayout(141.7f, 183f, 1f, italian, month = true).grounds().run { assertEquals(12.27f, body, 0.01f) }
        assertFalse(DayLayout(16.6f, 40.4f, 1f, italian).grounds().label != null)
    }
}
