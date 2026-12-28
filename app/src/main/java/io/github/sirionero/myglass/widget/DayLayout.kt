package io.github.sirionero.myglass.widget

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.DIGITS_HIGH
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.DIGITS_WIDE
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.IN
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.LABEL
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.LINE
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.NAMED
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.NUMBER_GAP
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.NUMBER_IN
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.SMALL
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.STEP
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.STRIP_NUMBER
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.TAIL
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.TODAY_BASE
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * How wide the names of a date are, for each dp of how large they are written: of each kind the longest in a language, in a year.
 * Laid out with them, a widget has the same form on every day of the year, whatever the name of the day ([dayNames]).
 *
 * @param days the name of a day of the week, in capitals as a label is; [shortDays] its short form
 * @param months the name of a month, in capitals as its label is; [shortMonths] its short form
 * @param dated a month with the year after it, as it is under the number of the day; [named] the month alone there
 * @param year the year alone, as it is under the number of a month that has no room for its days
 */
@Immutable
data class DayNames(val days: Float, val shortDays: Float, val months: Float, val shortMonths: Float, val dated: Float, val named: Float, val year: Float)

/** Something written so large, from so far across, resting on the line [base]: in dp, from the corner of its part. */
@Immutable
data class Rests(val size: Float, val x: Float, val base: Float)

/** What of the wallpaper is behind what is written in the colour of the text, and how large the smallest of that is; and behind the name, in the colour of the part. */
class DayGrounds(val words: Rect?, val body: Float, val label: Rect?)

/**
 * Where everything is in a part of a widget that shows today, or its month, so [wide] and [high]: the one place that says so, for
 * who draws it and for who looks at the wallpaper behind it. All in dp, from its top left corner. It lays itself out as the events
 * do, on their lines: the name of the day over its number, as large as there is room for, and the month and the year under it
 * where the number keeps most of its size with them, at the bottom of a pane, right under the number where there is none; in a
 * line the number beside both. A month has its days where they have room;
 * where they don't it is today, with the name of the month over it and the year under it. What has no room is not there, and
 * nothing is smaller than it is read: what a name has room for is what the longest of its kind has room for ([DayNames]), so it
 * is the same on every day, and changes only with the size.
 *
 * @param letters how large it is written, of the usual size
 * @param month whether it shows the month, or today
 * @param weeks how many weeks the month takes, from 4 to 6: its days are as large as they have room for in so many, but whether
 * they are there at all is as for the months that take the most, and the form doesn't change from one month to the next
 * @param paned whether its box is seen, as a pane, or the window of a page around it, is: what is under the number rests on the
 * bottom of it then, on the line of the last of what plays beside it. Right on the wallpaper nothing says where that is, and the
 * month hung halfway between the number and the icons under the widget, as if it were their label
 */
class DayLayout(val wide: Float, val high: Float, val letters: Float = 1f, private val names: DayNames, val month: Boolean = false, val weeks: Int = WEEKS, val paned: Boolean = true) {
    /** Today in a line, its name over the number, the number alone; the days of the month, or those of this week in a line. */
    enum class Form { Strip, Named, Alone, Grid, Week }

    /** Of a name, all of it or its short form. */
    enum class Name { Full, Short }

    /** What is under the number: the month and the year, the month alone, or the year of a month. */
    enum class Foot { Dated, Month, Year }

    private val laid: Laid = lay()

    val form: Form get() = laid.form

    /** The name over the number, or over the days of the month: which of it, and where it rests. Null where it has no room. */
    val name: Name? get() = laid.name
    val label: Rests? get() = laid.label

    /** The number of today, where it is there. */
    val number: Rests? get() = laid.number

    /** What there is under the number, and where it rests. */
    val foot: Foot? get() = laid.foot
    val under: Rests? get() = laid.under

    /** How large the days of the month are written, and where the initials of the days of the week rest over them. */
    val digits: Float get() = laid.digits
    val initials: Float get() = laid.initials

    /**
     * Where across the middle of the column of the [day]th day of the week is, from the first: two digits begin where the name
     * over them does, and the last two end where the part does.
     */
    fun column(day: Int): Float = EDGE * laid.across + columnWide * day

    /** Where the days of the [row]th week rest; in a line, those of this one. */
    fun week(row: Int): Float = if (form == Form.Week) laid.last else laid.initials + rowHigh * (row + 1)

    /** How large the disc of today is, around the middle of its digits ([disc]). */
    val radius: Float get() = if (form == Form.Week) min(columnWide, LINE * letters) * WEEK_DISC else min(columnWide, rowHigh) * DISC

    /** Where the middle of that disc is, for digits that rest on [base]. */
    fun disc(base: Float): Float = base - CAP_HIGH * digits / 2

    private val columnWide: Float get() = (wide - 2 * EDGE * laid.across) / 6

    private val rowHigh: Float get() = (laid.last - laid.initials) / weeks.coerceIn(MIN_WEEKS, WEEKS)

    /** What of the wallpaper is behind what is written, whatever day it is: as far as the longest of each kind of name goes. */
    fun grounds(): DayGrounds {
        val l = letters
        val label = laid.label?.let { put ->
            val long = when {
                month -> if (laid.name == Name.Full) names.months else names.shortMonths
                else -> if (laid.name == Name.Full) names.days else names.shortDays
            }
            Rect(put.x, put.base - CAP_HIGH * put.size, min(wide, put.x + long * put.size), put.base + TAIL / LABEL * put.size)
        }
        val number = laid.number?.let { Rect(it.x, it.base - DIGITS_HIGH * it.size, min(wide, it.x + DIGITS_WIDE * it.size), it.base) }
        val under = laid.under?.let { put ->
            val long = when (laid.foot) {
                Foot.Dated -> names.dated
                Foot.Month -> names.named
                else -> names.year
            }
            Rect(put.x, put.base - CAP_HIGH * put.size, min(wide, put.x + long * put.size), put.base + TAIL * l)
        }
        val days = if (form == Form.Grid || form == Form.Week) Rect(0f, laid.initials - CAP_HIGH * laid.digits, wide, laid.last + TAIL * l) else null
        val words = listOfNotNull(number, under, days).reduceOrNull { a, b -> Rect(min(a.left, b.left), min(a.top, b.top), max(a.right, b.right), max(a.bottom, b.bottom)) }
        val body = when {
            days != null -> laid.digits
            under != null -> SMALL * l
            else -> laid.number?.size ?: 0f
        }
        return DayGrounds(words, body, label)
    }

    private class Laid(
        val form: Form,
        val name: Name? = null,
        val label: Rests? = null,
        val number: Rests? = null,
        val foot: Foot? = null,
        val under: Rests? = null,
        val digits: Float = 0f,
        val initials: Float = 0f,
        val last: Float = 0f,
        val across: Float = 0f,
    )

    private fun lay(): Laid {
        val l = letters
        if (month) days()?.let { return it }
        // Today in a line: the number, with its name beside the top of it and the month resting where it does, where both have room,
        // and the month is a line of the events under the name at least.
        if (!month && high < STRIP * l) {
            val size = min(STRIP_NUMBER * l, high / DIGITS_HIGH)
            val beside = (DIGITS_WIDE - NUMBER_IN) * size + IN * l
            val named = nameIn(wide - beside, shrinks = false)
            val foot = footIn(wide - beside)
            if (named != null && foot != null && size * DIGITS_HIGH - CAP_HIGH * named.second >= LINE * l) {
                val top = (high - size * DIGITS_HIGH) / 2
                val base = top + size * DIGITS_HIGH
                val (name, large) = named
                return Laid(Form.Strip, name, Rests(large, beside, top + CAP_HIGH * large), Rests(size, -NUMBER_IN * size, base), foot, Rests(SMALL * l, beside, base))
            }
        }
        // Its name over it, as the events have today; and the rest under it where the number keeps two thirds of the size that it has
        // without: on a pane at the bottom, on the line of the last of what plays, and right on the wallpaper as far under the number
        // as the name is over it, from the top of its capitals, or nearer the bottom where that is higher.
        val named = nameIn(wide, shrinks = true)
        val top = (TODAY_BASE + NUMBER_GAP) * l
        val whole = min(MOST * l, wide / DIGITS_WIDE)
        val bottom = high - TAIL * l
        val withFoot = min(whole, (bottom - (CAP_HIGH * SMALL + NUMBER_GAP) * l - top) / DIGITS_HIGH)
        val foot = footIn(wide)?.takeIf { withFoot >= KEEPS * whole }
        val size = if (foot != null) withFoot else min(whole, (high - top) / DIGITS_HIGH)
        if (named == null || size < NAMED * l) {
            val alone = min(MOST * l, min(wide / DIGITS_WIDE, high / DIGITS_HIGH)).coerceAtLeast(1f)
            return Laid(Form.Alone, number = Rests(alone, -NUMBER_IN * alone, alone * DIGITS_HIGH))
        }
        val (name, large) = named
        val base = top + size * DIGITS_HIGH
        val under = if (paned) bottom else min(bottom, base + (CAP_HIGH * SMALL + NUMBER_GAP) * l)
        return Laid(Form.Named, name, Rests(large, 0f, TODAY_BASE * l), Rests(size, -NUMBER_IN * size, base), foot, foot?.let { Rests(SMALL * l, 0f, under) })
    }

    /**
     * The days of the month, where a seventh of it has room for two digits large enough, and a sixth of what is under its name for
     * a week, whichever month it is: in a line its name, the initials of the days of the week and the days of this one, in the
     * middle of it, and without the name where all three have no room. Null where they don't fit: it is today then.
     */
    private fun days(): Laid? {
        val l = letters
        val across = min(SMALL * l, wide / 7 / COLUMN)
        if (across < DIGITS_LEAST) return null
        if (high >= STRIP * l) {
            val initials = (TODAY_BASE + STEP) * l
            val last = high - TAIL * l
            if (min(across, (last - initials) / WEEKS * ROW) < DIGITS_LEAST) return null
            val digits = min(across, (last - initials) / weeks.coerceIn(MIN_WEEKS, WEEKS) * ROW)
            val named = nameIn(wide, shrinks = false)
            return Laid(Form.Grid, named?.first, named?.let { Rests(it.second, 0f, TODAY_BASE * l) }, digits = digits, initials = initials, last = last, across = across)
        }
        val step = LINE * l
        val named = nameIn(wide, shrinks = false)?.takeIf { (CAP_HIGH * LABEL + 2 * LINE) * l <= high + SPILLS }
        if (named != null) {
            val base = (high - (CAP_HIGH * LABEL + 2 * LINE) * l) / 2 + CAP_HIGH * named.second
            return Laid(Form.Week, named.first, Rests(named.second, 0f, base), digits = across, initials = base + step, last = base + 2 * step, across = across)
        }
        if (CAP_HIGH * across + step > high + SPILLS) return null
        val initials = (high - CAP_HIGH * across - step) / 2 + CAP_HIGH * across
        return Laid(Form.Week, digits = across, initials = initials, last = initials + step, across = across)
    }

    /**
     * Which of the name has room in so much, and how large: all of it, or its short form, as large as a label; where neither has
     * room and it [shrinks], the short form smaller, down to [LABEL_LEAST], as over a number one cell wide.
     */
    private fun nameIn(room: Float, shrinks: Boolean): Pair<Name, Float>? {
        val large = LABEL * letters
        val full = if (month) names.months else names.days
        val short = if (month) names.shortMonths else names.shortDays
        return when {
            full * large <= room -> Name.Full to large
            short * large <= room -> Name.Short to large
            shrinks && short > 0f && room / short >= LABEL_LEAST -> Name.Short to room / short
            else -> null
        }
    }

    /** What of the month and the year has room in so much, or the year of a month. */
    private fun footIn(room: Float): Foot? {
        val large = SMALL * letters
        return when {
            month -> Foot.Year.takeIf { names.year * large <= room }
            names.dated * large <= room -> Foot.Dated
            names.named * large <= room -> Foot.Month
            else -> null
        }
    }

    companion object {
        /** Lower than this it is a line, as the events. */
        private const val STRIP = 100f

        /** How large the number is at the most: as in two cells. */
        const val MOST = 92f

        /** How high capitals are of how large they are written. */
        const val CAP_HIGH = 0.728f

        /** A name over a number one cell wide may be smaller than a label, but never smaller than this, in dp whatever the letters. */
        const val LABEL_LEAST = 11f

        /** With what is under it the number keeps so much of the size that it would have without, or what is under it isn't there. */
        const val KEEPS = 2f / 3f

        /** How large the days of a month are written at the least, of how wide a column is, and of how high a week. */
        const val DIGITS_LEAST = 10f
        private const val COLUMN = 1.65f
        private const val ROW = 0.68f

        /** As many weeks as a month may take, and as few: the days are there where all of the most have room, whichever month it is. */
        const val WEEKS = 6
        private const val MIN_WEEKS = 4

        /** Where the middle of the first column is, of how large the days are: two digits begin at the edge. */
        private const val EDGE = 0.64f

        /** How large the disc of today is of a column, or of a week; in a line, where a week is lower. */
        private const val DISC = 0.49f
        private const val WEEK_DISC = 0.55f

        /** What a line may go out of the part, over and under together, as the words of what plays: there the widget goes on. */
        private const val SPILLS = 4.5f
    }
}

/** The part laid out [at] this point of the widget, in dp. */
class DayLaid(val at: Offset, val layout: DayLayout)

/**
 * The days of the month of [today] in weeks that begin on [first]: how many go before the first of them in its first week, how
 * many it has, and how many weeks they take.
 */
class MonthDays(today: LocalDate, first: DayOfWeek) {
    val blank: Int = (today.withDayOfMonth(1).dayOfWeek.value - first.value + 7) % 7
    val days: Int = today.lengthOfMonth()
    val weeks: Int = (blank + days + 6) / 7

    /** The day of the week of a [day] of it, from the first of them, and its week. */
    fun column(day: Int): Int = (blank + day - 1) % 7
    fun row(day: Int): Int = (blank + day - 1) / 7

    /** The days of the week that [day] is in, from its first: null where they are of another month. */
    fun weekOf(day: Int): List<Int?> = (day - column(day)).let { from -> List(7) { (from + it).takeIf { one -> one in 1..days } } }
}

/** What is written of a date, in a language: the very words that [dayNames] measures, and what TalkBack says of it. */
object DayWords {
    fun day(day: DayOfWeek, name: DayLayout.Name, locale: Locale): String =
        day.getDisplayName(if (name == DayLayout.Name.Full) TextStyle.FULL else TextStyle.SHORT, locale).uppercase(locale)

    /** The name of a month alone, as over its days: as it is said by itself, which in some languages is not as in a date. */
    fun month(month: Month, name: DayLayout.Name, locale: Locale): String =
        month.getDisplayName(if (name == DayLayout.Name.Full) TextStyle.FULL_STANDALONE else TextStyle.SHORT_STANDALONE, locale).uppercase(locale)

    fun foot(date: LocalDate, foot: DayLayout.Foot, locale: Locale): String = when (foot) {
        DayLayout.Foot.Dated -> "${date.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)} ${date.year}"
        DayLayout.Foot.Month -> date.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)
        DayLayout.Foot.Year -> "${date.year}"
    }

    /** The initial of a day of the week, over its column. */
    fun initial(day: DayOfWeek, locale: Locale): String = day.getDisplayName(TextStyle.NARROW_STANDALONE, locale).uppercase(locale)

    /** All of the date, as TalkBack says it wherever only the number is seen: «mercoledì 23 settembre 2026». */
    fun spoken(date: LocalDate, locale: Locale): String = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale))
}

/**
 * How wide the names of [locale] are in [year], by how wide [wide] says a text is in letters so heavy, for each dp of how large:
 * the longest of each kind, in the weight that it is written in.
 */
fun dayNames(locale: Locale, year: Int, wide: (String, Int) -> Float): DayNames {
    fun longest(texts: List<String>, weight: Int) = texts.maxOf { wide(it, weight) }
    val days = DayOfWeek.entries
    val months = Month.entries
    val first = LocalDate.of(year, 1, 1)
    return DayNames(
        longest(days.map { DayWords.day(it, DayLayout.Name.Full, locale) }, LABEL_WEIGHT),
        longest(days.map { DayWords.day(it, DayLayout.Name.Short, locale) }, LABEL_WEIGHT),
        longest(months.map { DayWords.month(it, DayLayout.Name.Full, locale) }, LABEL_WEIGHT),
        longest(months.map { DayWords.month(it, DayLayout.Name.Short, locale) }, LABEL_WEIGHT),
        longest(months.map { DayWords.foot(first.withMonth(it.value), DayLayout.Foot.Dated, locale) }, FOOT_WEIGHT),
        longest(months.map { DayWords.foot(first.withMonth(it.value), DayLayout.Foot.Month, locale) }, FOOT_WEIGHT),
        wide(DayWords.foot(first, DayLayout.Foot.Year, locale), FOOT_WEIGHT),
    )
}

/** How heavy the name is, in the colour of the part, and what is under the number, as the label and the words of the events. */
const val LABEL_WEIGHT = 600
const val FOOT_WEIGHT = 500
