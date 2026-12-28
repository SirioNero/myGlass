package io.github.sirionero.myglass.widget

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.ui.DisplayFont
import io.github.sirionero.myglass.ui.TextFont
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * A [part] that shows today, or its month, laid out in a widget whose parts have so much [room], in dp, as it [stand]s there: where
 * the events would be, and as large ([agenda]), for the two are laid out alike, on the same lines. What is under the number rests
 * on the bottom where the box of the widget is seen, on a pane or in the window of a page, and right under the number where it
 * isn't ([DayLayout.paned]). The one place that says so, for who draws it and for who looks at the wallpaper behind it.
 *
 * @param names how wide its names are ([dayNames])
 * @param weeks how many weeks the month of today takes, where it shows that
 */
fun Base.day(part: Part, room: Size, stand: Stand, phone: Float, names: DayNames, framed: Boolean = false, weeks: Int = DayLayout.WEEKS): DayLaid =
    agenda(part, room, stand, phone, framed).let {
        DayLaid(it.at, DayLayout(it.layout.wide, it.layout.high, it.layout.letters, names, part.measure == Measure.Month, weeks, paned = stand.paned(this) || framed))
    }

/** The parts that show the date, by where they are among all of them. */
fun WidgetSpec.days(): List<Int> = parts.indices.filter { parts[it].kind == PartKind.Date }

/** How many marks there are of such a part after those of all the parts, of what plays and of the events ([marks]): its name, in the colour of the part. */
internal const val DAY_MARKS = 1

/** Where that is among the colours that a widget is drawn in ([Stand.colours]): null for a part that has none. */
fun WidgetSpec.dayLabel(at: Int): Int? = days().indexOf(at).takeIf { it >= 0 }?.let { parts.size + playing().size * MORE_MARKS + agenda().size * AGENDA_MARKS + it * DAY_MARKS }

/** The colours it is drawn in: what is in that of the text, the name in that of the part, and the disc of today with its digits. */
internal class DayInks(val ink: Color, val label: Color, val disc: Color, val onDisc: Color)

/** The names of each language in each year, measured once: they are as wide wherever they are written ([dayNames]). */
private val measured = ConcurrentHashMap<Pair<Locale, Int>, DayNames>()

/** How wide the names of a date are in [locale] in [year], measured in the letters of myGlass: once, for all the widgets. */
internal fun TextMeasurer.dayNames(density: Density, locale: Locale, year: Int): DayNames = measured.getOrPut(locale to year) {
    val large = with(density) { MEASURED.dp.toSp() }
    val px = with(density) { MEASURED.dp.toPx() }
    dayNames(locale, year) { text, weight ->
        val laid = measure(text, TextStyle(fontFamily = TextFont, fontWeight = FontWeight(weight), fontSize = large), softWrap = false, maxLines = 1, density = density)
        (laid.getLineRight(0) - laid.getLineLeft(0)) / px
    }
}

/** So large the names are measured, in dp: as wide as that for each of it. */
private const val MEASURED = 100f

/** How heavy the large number of today is, in the thin letters of large numbers. */
private const val NUMBER_WEIGHT = 300

/**
 * Today, or its month, in a part [laid] out in the widget that this canvas is of: on the [date] of now, with the weeks beginning on
 * [first], in the words of [locale]. Nothing in it moves by itself.
 */
internal fun DrawScope.drawDay(date: LocalDate, first: DayOfWeek, laid: DayLaid, inks: DayInks, measurer: TextMeasurer, locale: Locale) {
    translate(laid.at.x.dp.toPx(), laid.at.y.dp.toPx()) {
        val layout = laid.layout
        fun write(text: String, large: Float, weight: Int, font: FontFamily = TextFont): TextLayoutResult =
            measurer.measure(text, TextStyle(fontFamily = font, fontWeight = FontWeight(weight), fontSize = large.dp.toSp()), softWrap = false, maxLines = 1)
        fun put(text: TextLayoutResult, x: Float, base: Float, colour: Color) = drawText(text, colour, Offset(x.dp.toPx(), base.dp.toPx() - text.firstBaseline))
        fun centred(text: TextLayoutResult, middle: Float, base: Float, colour: Color) =
            drawText(text, colour, Offset(middle.dp.toPx() - text.size.width / 2f, base.dp.toPx() - text.firstBaseline))
        val name = layout.name
        val label = layout.label
        if (label != null && name != null) {
            val text = if (layout.month) DayWords.month(date.month, name, locale) else DayWords.day(date.dayOfWeek, name, locale)
            put(write(text, label.size, LABEL_WEIGHT), label.x, label.base, inks.label)
        }
        layout.number?.let { put(write("${date.dayOfMonth}", it.size, NUMBER_WEIGHT, DisplayFont), it.x, it.base, inks.ink) }
        val foot = layout.foot
        val under = layout.under
        if (foot != null && under != null) put(write(DayWords.foot(date, foot, locale), under.size, FOOT_WEIGHT), under.x, under.base, inks.ink)
        if (layout.form != DayLayout.Form.Grid && layout.form != DayLayout.Form.Week) return@translate
        // The initials of the days of the week, fainter, and under them the days: of all the month, or of this week in a line.
        val month = MonthDays(date, first)
        val faint = inks.ink.copy(alpha = inks.ink.alpha * 0.5f)
        for (i in 0 until 7) centred(write(DayWords.initial(first.plus(i.toLong()), locale), layout.digits, LABEL_WEIGHT), layout.column(i), layout.initials, faint)
        val shown = if (layout.form == DayLayout.Form.Week) month.weekOf(date.dayOfMonth).filterNotNull() else (1..month.days).toList()
        for (one in shown) {
            val x = layout.column(month.column(one))
            val base = layout.week(month.row(one))
            val today = one == date.dayOfMonth
            if (today) drawCircle(inks.disc, layout.radius.dp.toPx(), Offset(x.dp.toPx(), layout.disc(base).dp.toPx()))
            centred(write("$one", layout.digits, if (today) LABEL_WEIGHT else FOOT_WEIGHT), x, base, if (today) inks.onDisc else inks.ink)
        }
    }
}
