package io.github.sirionero.myglass.widget

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.events.DayWord
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Said
import io.github.sirionero.myglass.events.Words
import io.github.sirionero.myglass.events.ahead
import io.github.sirionero.myglass.events.byDays
import io.github.sirionero.myglass.events.byTime
import io.github.sirionero.myglass.events.day
import io.github.sirionero.myglass.events.dayWord
import io.github.sirionero.myglass.events.first
import io.github.sirionero.myglass.events.from
import io.github.sirionero.myglass.events.fromTheLeft
import io.github.sirionero.myglass.events.going
import io.github.sirionero.myglass.events.hour
import io.github.sirionero.myglass.events.isOn
import io.github.sirionero.myglass.events.nextChange
import io.github.sirionero.myglass.events.pieces
import io.github.sirionero.myglass.events.saidInDay
import io.github.sirionero.myglass.events.startOf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/*
 * The widget of the events, «Agenda» (design-0.8.md, piece 4): today large on one side, what comes on the other. Which events it
 * shows at a moment, under which days, how each is said, how many have room in a part so large and where each thing lies in it:
 * here, with no Android, and with tests (AgendaTest). Who reads the calendar for it is AgendaSource.kt, and who draws it
 * AgendaPart.kt. What an event is, and on which days, is in events/Events.kt, the same as for the search.
 *
 * Nothing of an event goes into the log, on disk, in a copy or to another app.
 */

/** No further than this many days: today and the six after it. */
const val AGENDA_DAYS = 7L

/**
 * No more events than these are kept: as many as the search gives (MOST_EVENTS). How many more today has is counted all the same
 * ([Agenda.Known.beyond]): «Altri N oggi» says a full day whole ([Listed.Others]).
 */
const val AGENDA_MOST = 60

/** What the widget knows of the calendar. */
@Immutable
sealed interface Agenda {
    /** Android doesn't let myGlass read it: nobody has allowed it, or it was taken back. */
    data object Refused : Agenda

    /**
     * What there is from the moment [at] until the seventh day is over, on the clock of the phone ([zone]), by when each begins
     * ([byTime]); at most [AGENDA_MOST], and how many of today's still to come the calendar has after them ([beyond]), which
     * «Altri N oggi» counts too ([agendaOf]). The hours are written as the phone writes them, of 24 ([hours24]) or of 12.
     */
    data class Known(val events: List<Event>, val at: Long, val zone: ZoneId, val hours24: Boolean, val beyond: Int = 0) : Agenda {
        val today: LocalDate get() = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

        /**
         * Whether [later], read after this, shows all that this shows, in the same way: the same events, each as it was, on the same
         * clock, and none of them began or ended between the two moments, nor did a day ([nextChange]). Then nothing is drawn again:
         * while an app syncs, Android says that the calendar changed for each row it writes, and most are not in these seven days.
         */
        fun sameAs(later: Known): Boolean =
            events == later.events && beyond == later.beyond && zone == later.zone && hours24 == later.hours24 && later.at in at until events.nextChange(at, zone)
    }

    /**
     * Android has no calendar that the person sees ([io.github.sirionero.myglass.events.Reading.NoCalendar]), at the moment [at]
     * on the clock of the phone ([zone]): nothing can be planned in one, and that is what is said, never that nothing is planned.
     */
    data class NoCalendar(val at: Long, val zone: ZoneId) : Agenda {
        val today: LocalDate get() = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    }
}

/** When what is shown from [at] is over: as the seventh day ends, on the clock of the phone. What Android is asked for. */
fun agendaEnd(at: Long, zone: ZoneId): Long = startOf(Instant.ofEpochMilli(at).atZone(zone).toLocalDate().plusDays(AGENDA_DAYS), zone)

/**
 * What the widget keeps of all that the calendar has from [at] ([read], by time): the first [AGENDA_MOST], and of the others how
 * many are of today and still to come, which «Altri N oggi» counts. From the same read: nothing else is asked of Android, and
 * nothing of the others is kept.
 */
fun agendaOf(read: List<Event>, at: Long, zone: ZoneId, hours24: Boolean): Agenda.Known {
    if (read.size <= AGENDA_MOST) return Agenda.Known(read, at, zone, hours24)
    val today = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    var beyond = 0
    for (index in AGENDA_MOST until read.size) read[index].let { if (it.isOn(today, zone) && it.ahead(at, zone)) beyond++ }
    return Agenda.Known(read.subList(0, AGENDA_MOST).toList(), at, zone, hours24, beyond)
}

/** One thing the widget lists, one under the other: a day that isn't today, the line of a day, or an event, with how it is said. */
@Immutable
sealed interface Listed {
    data class Day(val day: LocalDate) : Listed

    /** What lasts all of [day], or began on another day and goes on ([fullDay]), in one line over its first: «Compleanno di Giulia +1». */
    data class Line(val day: LocalDate, val events: List<Event>) : Listed

    data class Planned(val event: Event, val said: Said) : Listed

    /** How many of today's events have no room ([count]): «Altri 12 oggi». Never among all that is listed: only where it is laid out ([AgendaLayout.lines]). */
    data class Others(val count: Int) : Listed
}

/**
 * All it would list, if it had room: what is going on and what comes, until the seventh day is over, by days as the search lists
 * those to come ([byDays]). Each under the day that it begins on, or under today if it began before; over the first of a day that
 * isn't today, that day. A day with a first has its line over it, and then its own by time; one without is as it was, what is all
 * day a row of its own. One that repeats is there each time: in a diary each time is a thing to do.
 */
fun Agenda.Known.listed(): List<Listed> {
    val first = today
    val end = agendaEnd(at, zone)
    return buildList {
        for (one in events.filter { it.ahead(at, zone) && it.from(zone) < end }.byTime(zone).byDays(first, at, zone)) {
            if (one.day != first) add(Listed.Day(one.day))
            if (one.line.isNotEmpty()) add(Listed.Line(one.day, one.line))
            one.own.mapTo(this) { Listed.Planned(it, it.inAgenda(one.day, at, zone)) }
        }
    }
}

/** How many of today's events, of [all] that is listed, are not among [shown], and of those the calendar has after the first ones ([Agenda.Known.beyond]). */
private fun Agenda.Known.unseen(all: List<Listed>, shown: List<Listed>): Int {
    fun List<Listed>.todays() = asSequence().takeWhile { it !is Listed.Day }.count { it is Listed.Planned }
    return all.todays() - shown.todays() + beyond
}

/**
 * When it is, as the widget says it under the title, under [day] at [now]: the hours of a day, «Tutto il giorno», «Dalle 20:00» for
 * one that begins on a day and ends on another, «Fino alle 10:15» while it goes on, and «Fino a venerdì 25» for one of more days
 * that is going on. The day itself is said by the row over it. As the search says it under the name of a day ([saidInDay]), and one
 * all day still to come until when it lasts, «Fino a giovedì 31»: there is no room for more.
 */
fun Event.inAgenda(day: LocalDate, now: Long, zone: ZoneId): Said {
    val said = saidInDay(day, now, zone)
    return if (said is Said.Days && !going(now, zone) && said.last !is DayWord.Date) Said.Until(said.last) else said
}

/** How it says when an event is, under its title: «12:30 – 13:00», «Fino alle 10:15»; with its day before the hours where that has no row of its own ([withDay]). */
fun Words.agendaHours(said: Said, zone: ZoneId, withDay: Boolean = false): String = when (said) {
    is Said.Now -> first(untilHour.format(hour(said.end, zone)))
    else -> pieces(said, zone, withDay).joinToString(" · ")
}

/**
 * And shorter, for where those have no room, as in the narrow widget, or with larger letters, from the longest to the shortest: the
 * days by their short names, «Fino a mer 30» / "Until Wed 30", «Sab 26 – 6 gen», «Ven 25 · 18:00 – 18:30»; what goes on until an
 * hour of today in fewer letters, «Fino 10:45»; and of hours the one it begins at, «12:30», «Ven 25 · 18:00». None where there is
 * no shorter way of saying it, as for «Tutto il giorno». An hour is never cut: where none of these has room either, nothing is
 * written. TalkBack says them as [agendaSpoken] does, whole.
 */
fun Words.agendaShorter(said: Said, zone: ZoneId, withDay: Boolean = false): List<String> {
    val all = when (said) {
        is Said.Now -> listOf(first(untilShort.format(hour(said.end, zone))))
        is Said.Hours -> pieces(said, zone, withDay, short = true).let { short ->
            // After the day the hour reads as the day does; alone, from the left, as the others.
            val begins = hour(said.begin, zone).let { if (withDay) it else fromTheLeft(it) }
            listOf(short.joinToString(" · "), (short.dropLast(1) + begins).joinToString(" · "))
        }
        else -> listOf(pieces(said, zone, withDay, short = true).joinToString(" · "))
    }
    val long = agendaHours(said, zone, withDay)
    return all.distinct().filter { it != long }
}

/** And as it is read aloud, in the middle of a sentence: «dalle 12:30 alle 13:00», «fino alle 10:15», «tutto il giorno». */
fun Words.agendaSpoken(said: Said, zone: ZoneId): String = when (said) {
    is Said.Now -> untilHour.format(hour(said.end, zone))
    is Said.Hours -> if (said.end > said.begin) hoursSpoken.format(hour(said.begin, zone), hour(said.end, zone)) else hour(said.begin, zone)
    is Said.AllDay -> allDay
    is Said.From -> fromHour.format(hour(said.begin, zone))
    is Said.Until -> untilDay.format(day(said.last))
    is Said.Days -> days.format(day(said.first), day(said.last))
}

/** Whether these words are read from the right: whether the first of their letters that has a way of its own does. */
fun String.readFromTheRight(): Boolean {
    for (sign in this) when (Character.getDirectionality(sign)) {
        Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return true
        Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return false
    }
    return false
}

/**
 * What TalkBack reads of it, which is what is [shown]: today, its line where it has one, shown or not ([line]: «Tutto il giorno:
 * Compleanno di Giulia, Convegno a Milano»), and then a sentence for each event, with its day before the first of each day that
 * isn't today, or before its line. «Mercoledì 23. Caffè con Elena, fino alle 10:15. Domani: Cena della vigilia, dalle 20:00 alle
 * 23:00.» Where it has no room for any, the first that comes; where there is nothing, [nothing]. Where some of today's have no
 * room, at the end how many ([others]), as it is written, and where it isn't, as in a line: «… Palestra, dalle 18:30 alle 19:30.
 * Altri 12 oggi.»
 */
fun Agenda.Known.told(shown: List<AgendaLine>, words: Words, nothing: String, others: (Int) -> String, line: (String) -> String): String {
    val all = listed()
    val title = words.first(words.day(DayWord.Weekday(today)))
    val rows = shown.map { it.listed }.takeIf { rows -> rows.any { it is Listed.Planned } }
        ?: all.indexOfFirst { it is Listed.Planned }.takeIf { it >= 0 }?.let { at -> all.subList(0, at).takeLastWhile { it !is Listed.Planned } + all[at] }
        ?: return "$title. $nothing"
    fun said(of: Listed.Line) = line(of.events.joinToString(", ") { it.title ?: words.untitled })
    val sentences = mutableListOf(title)
    // The line of today is said after it also where it has no room.
    (all.first() as? Listed.Line)?.takeIf { it != rows.first() }?.let { sentences += said(it) }
    var day: String? = null
    for (row in rows) when (row) {
        is Listed.Day -> day = words.first(words.day(dayWord(row.day, today)))
        is Listed.Line -> {
            day?.let { sentences += it }
            day = null
            sentences += said(row)
        }
        is Listed.Planned -> {
            val one = "${row.event.title ?: words.untitled}, ${words.agendaSpoken(row.said, zone)}"
            sentences += if (day != null) "$day: $one" else one
            day = null
        }
        is Listed.Others -> sentences += others(row.count)
    }
    if (rows.none { it is Listed.Others }) unseen(all, rows).takeIf { it > 0 }?.let { sentences += others(it) }
    return sentences.joinToString(". ", postfix = ".")
}

/** And where there is no calendar to read: today, that, and what a touch tells. «Lunedì 28. Nessun calendario. Tocca per sapere perché» */
fun Agenda.NoCalendar.told(words: Words, none: String, why: String): String = "${words.first(words.day(DayWord.Weekday(today)))}. $none. $why"

/**
 * One of what is listed, where it lies in the part: its top, in dp from that of the part, and how high it is where it isn't a row
 * ([high]), as an event under the number in a widget with nothing else ([AgendaLayout.dayBlocks]). How many of today's have no room
 * ([Listed.Others]) lies where [lies] says.
 */
@Immutable
data class AgendaLine(val listed: Listed, val top: Float, val lies: Lies = Lies.Row, val high: Float = 0f)

/** Where how many of today's have no room is written: in a row under the others, under the number resting as the hours of the last, or at the end of today written over what comes. */
enum class Lies { Row, Number, Today }

/**
 * Where everything is in a part of a widget that shows the events, so [wide] and [high]: the one place that says so, for who draws
 * it, for who asks what a finger is on, and for who looks at the wallpaper behind it. All in dp, from its top left corner. It lays
 * itself out: a long title ends with dots and never takes a second line, and with larger letters there are fewer rows.
 *
 * @param letters how large it is written, of the usual size: rows and what is between them grow with it
 */
class AgendaLayout(val wide: Float, val high: Float, val letters: Float = 1f) {
    /** The day alone, a line with the next event, today on the left of what comes, or today over it. */
    enum class Form { Day, Strip, Wide, Narrow }

    val form: Form = when {
        wide < (IN + TITLE_LEAST) * letters -> Form.Day
        high < STRIP -> Form.Strip
        wide >= (COLUMN + IN + TITLE_WIDE) * letters -> Form.Wide
        else -> Form.Narrow
    }

    /** Whether today has its number on the left: where it has, what comes is in a column beside it. */
    val numbered: Boolean = form == Form.Wide || form == Form.Strip && wide >= (COLUMN + IN + TITLE_LEAST) * letters

    /** Where the column of what comes begins, across. */
    val left: Float = if (numbered) COLUMN * letters else 0f

    /** And where its first row is: under today, where today is over it. */
    val top: Float = if (form == Form.Narrow) HEADER * letters else 0f

    /** Where a title and what is under it begin, across. */
    val words: Float get() = left + IN * letters

    /** How high a row is, and from the top of one to that of the next: a finger has that much of it. */
    val row: Float get() = ROW * letters
    val pitch: Float get() = PITCH * letters
    val day: Float get() = DAY * letters

    /**
     * Those of [all] that have room, one under the other: as many events as fit, with the day over the first of each day that
     * isn't today, and its line over that where it has one, neither ever the last of them; and where some of today's have none,
     * how many ([withOthers]), also of those the calendar has after the first ones ([beyond]). The line of today gives way to its
     * first and to how many: where with it the first has no room, or how many is not said where without it it is, it isn't there,
     * and TalkBack says it all the same ([told]); where neither says how many, it stays, as over the first in a line. With letters
     * twice as large, a 4×2 at the bottom of a screen 320 dp wide had the line and nothing under it, and today looked empty. A line
     * has the next one alone, and over it its day where there is room for both, or else the line of today; where there isn't, the
     * day is said beside the hours ([dayBeside]). A widget with nothing else has today's first ones under its number ([dayBlocks]),
     * and one too small for them none.
     */
    fun lines(all: List<Listed>, beyond: Int = 0): List<AgendaLine> {
        if (form == Form.Day) return dayBlocks(all).map { AgendaLine(it.planned, it.top, high = it.high) }
        if (form == Form.Strip) {
            val at = all.indexOfFirst { it is Listed.Planned }
            if (at < 0) return emptyList()
            val one = all[at]
            val line = all.getOrNull(at - 1) as? Listed.Line
            // The day of the next one where it isn't today, and only where there is no day, the line: there is room for one of them.
            val over = all.getOrNull(if (line != null) at - 2 else at - 1) as? Listed.Day ?: line
            if (over != null && !dayBeside) {
                val begins = (high - day - row) / 2
                return listOf(AgendaLine(over, begins), AgendaLine(one, begins + day))
            }
            return listOf(AgendaLine(one, (high - row) / 2))
        }
        val lined = column(all, beyond)
        if (all.firstOrNull() !is Listed.Line) return lined
        val bare = column(all.subList(1, all.size), beyond)
        fun List<AgendaLine>.hasFirst() = any { it.listed === all[1] }
        fun List<AgendaLine>.counts() = any { it.listed is Listed.Others }
        return if (!lined.hasFirst() && bare.hasFirst() || lined.hasFirst() && !lined.counts() && bare.counts()) bare else lined
    }

    /** Those of [all] that have room, in a column, with how many of today's have none ([lines]). */
    private fun column(all: List<Listed>, beyond: Int): List<AgendaLine> {
        val placed = mutableListOf<AgendaLine>()
        var y = top
        for ((at, one) in all.withIndex()) {
            when (one) {
                is Listed.Day -> {
                    // Never over nothing: there has to be room for its line too, where it has one, and for its first event.
                    val lined = all.getOrNull(at + 1) is Listed.Line
                    if (all.getOrNull(at + if (lined) 2 else 1) !is Listed.Planned || y + day * (if (lined) 2 else 1) + row > high + SPILLS) break
                    placed += AgendaLine(one, y)
                    y += day
                }
                // As high as the row of a day, and as that never over nothing.
                is Listed.Line -> {
                    if (all.getOrNull(at + 1) !is Listed.Planned || y + day + row > high + SPILLS) break
                    placed += AgendaLine(one, y)
                    y += day
                }
                is Listed.Planned -> {
                    if (y + row > high + SPILLS) break
                    placed += AgendaLine(one, y)
                    y += pitch
                }
                is Listed.Others -> Unit
            }
        }
        return placed.withOthers(all, beyond)
    }

    /**
     * These, the first of [all], and where some of today's events have no room, how many, [beyond] those of the calendar that are
     * not even listed: under the last, a row as high as that of a day, where the next would begin, its words resting as a day's
     * name does ([dayName]). Where that has no room, beside today on the left, under the number, resting as the hours of the last
     * do; over what comes it takes the place of the last event, where two at least are there, and else it is at the end of the
     * name of today, «LUNEDÌ 28 +5». So a widget with a full day doesn't look like all of it, and «DOMANI» doesn't come before
     * today is over.
     */
    private fun List<AgendaLine>.withOthers(all: List<Listed>, beyond: Int): List<AgendaLine> {
        val last = lastOrNull() ?: return this
        // These are the first of all; today's are those before the first day that isn't today.
        val today = all.indexOfFirst { it is Listed.Day }.let { if (it < 0) all.size else it }
        val shown = all.subList(0, min(size, today)).count { it is Listed.Planned }
        val out = all.subList(0, today).count { it is Listed.Planned } - shown + beyond
        return when {
            out <= 0 -> this
            last.top + pitch + day <= high + SPILLS -> this + AgendaLine(Listed.Others(out), last.top + pitch)
            // Under the number only where its words are all under it.
            form == Form.Wide && hours(last.top) - SMALL * letters >= number -> this + AgendaLine(Listed.Others(out), last.top, Lies.Number)
            shown >= 2 -> dropLast(1) + AgendaLine(Listed.Others(out + 1), last.top)
            form == Form.Narrow -> this + AgendaLine(Listed.Others(out), 0f, Lies.Today)
            else -> this
        }
    }

    /**
     * In a widget with nothing else, under the number of today: the first of today's events that have their hours, each beside a
     * line of colour as high as it is. Its hour in letters as large as a title at the most, and as large as «10:45» has room for
     * across ([hourSize]), «Fino» over the hour where it goes on; and its title on two lines under it, where they have room. As many
     * as have room for their hour: never cut, and nothing of another day, which would need its name.
     */
    fun dayBlocks(all: List<Listed>): List<DayBlock> {
        if (form != Form.Day) return emptyList()
        val small = SMALL_LINE * letters
        val blocks = mutableListOf<DayBlock>()
        var y = number + NUMBER_UNDER * letters
        for (one in all) {
            if (one is Listed.Day) break
            if (one !is Listed.Planned || one.said !is Said.Now && one.said !is Said.Hours && one.said !is Said.From) continue
            val until = one.said is Said.Now
            val block = (if (until) small else 0f) + hourSize * HOUR_HIGH
            if (high + SPILLS - y < block) break
            val titled = high + SPILLS - y >= block + 2 * small + TITLE_OVER * letters
            val tall = block + if (titled) 2 * small else 0f
            blocks += DayBlock(one, y, tall, until, titled, this)
            y += tall + BLOCK_GAP * letters
        }
        return blocks
    }

    /** How large the hour of an event is there: as a title at the most, and as large as «10:45» has room for. Who draws it makes a longer one smaller, as "10:45 AM". */
    val hourSize: Float get() = min(TITLE * letters, (wide - BLOCK_IN * letters) / HOUR_WIDE)

    /** Whether, in a line, the day of an event that isn't today is said beside its hours, there being no room for it over them. */
    val dayBeside: Boolean get() = form == Form.Strip && day + row > high + SPILLS

    /** The line of the colour of its calendar beside an event whose row is at [top]: thin, with round ends. */
    fun stroke(top: Float): Rect = Rect(left, top + STROKE_TOP * letters, left + STROKE * letters, top + (STROKE_TOP + STROKE_LONG) * letters)

    /** And beside the line of a day at [top], of the colour of the first in it: as long as its letters are high. */
    fun lineStroke(top: Float): Rect = Rect(left, top, left + STROKE * letters, top + LINE_LONG * letters)

    /** Where the names in the line of a day at [top] rest: in the widget that has today on the left, on the line of its name. */
    fun lineBase(top: Float): Float = top + LINE_BASE * letters

    /** Where the title of an event whose row is at [top] rests, and what is under it. */
    fun title(top: Float): Float = top + TITLE_BASE * letters
    fun hours(top: Float): Float = top + HOURS_BASE * letters

    /** And the name of a day, in its row at [top]. */
    fun dayName(top: Float): Float = top + DAY_BASE * letters

    /** Where today rests: its name over the number on the left, or written over what comes. */
    val today: Float get() = TODAY_BASE * letters

    /** As large as the number can be in a widget with nothing else, so far under its top. */
    private fun alone(under: Float): Float = min(NUMBER * letters, min((high - under) / DIGITS_HIGH, wide / DIGITS_WIDE)).coerceAtLeast(1f)

    /**
     * Whether today's name is over its number: in a widget with nothing else, only where that leaves the number twice as large as
     * the name at least. Where it doesn't the number is alone, and larger.
     */
    val named: Boolean = form != Form.Day || alone((TODAY_BASE + NUMBER_GAP) * letters) >= NAMED * letters

    /** How large the number of today is: on the left, smaller in a line, and as large as there is room for in a widget with nothing else. */
    val numberSize: Float = when {
        form == Form.Strip -> STRIP_NUMBER * letters
        form == Form.Day -> alone(if (named) (TODAY_BASE + NUMBER_GAP) * letters else 0f)
        else -> NUMBER * letters
    }

    /** And where it rests: under the name of today, at the top where it is alone, or in the middle of a line. */
    val number: Float = when {
        form == Form.Strip -> (high + numberSize * DIGITS_HIGH) / 2
        !named -> numberSize * DIGITS_HIGH
        else -> (TODAY_BASE + NUMBER_GAP) * letters + numberSize * DIGITS_HIGH
    }

    /**
     * Where it is written across: a little to the left of where the rest begins, as the digits begin a little in from where they
     * are written, and the eye takes large ones as further in still. So they are in line with the name over them, as in the drawing.
     */
    val numberX: Float get() = -NUMBER_IN * numberSize

    /**
     * What is written where there is nothing to list, or nothing can be: from where to where it goes across, and where its first
     * line rests at the earliest. Where there is little room it is in the middle of the line, and the drawing lays it there.
     */
    val across: ClosedFloatingPointRange<Float> get() = (if (form == Form.Narrow || form == Form.Day) 0f else left)..wide

    /**
     * Where there is no calendar to read it is said where nothing for seven days would be, and laid out as that is: a title of
     * [titles] lines, and under it what a touch tells, its first line a [STEP] under the last of the title and each other one a
     * [LINE] under that. How many lines that has room for, the last resting [TAIL] over the bottom as the second of nothing does: two
     * at the most, one in a line, none where there is less than one. The drawing writes it only where all of it has room in them.
     */
    fun noneLines(titles: Int): Int {
        val under = high + NOTHING_SPILLS - (if (form == Form.Strip) 0f else top) - (TITLE_BASE + STEP * (titles - 1) + STEP + TAIL) * letters
        return if (under < 0f) 0 else (floor(under / (LINE * letters)).toInt() + 1).coerceAtMost(if (form == Form.Strip) 1 else 2)
    }

    /** And where its title rests over so many [lines] of what a touch tells: under the top, and in a line in the middle of what is written. */
    fun noneFirst(lines: Int): Float {
        if (form != Form.Strip) return top + TITLE_BASE * letters
        val tall = (TITLE_BASE + TAIL + if (lines == 0) 0f else STEP + LINE * (lines - 1)) * letters
        return (high - tall) / 2 + TITLE_BASE * letters
    }

    /**
     * The event whose row a finger [at] this point is on, of those [shown]; null beside all of them. A row has its whole step, half
     * of what is between it and the next on each side, and all the width of the column, 48 dp at the least as a finger has. The
     * line of a day has as much as its own row, as high as the name of a day, which is less than a finger: there, as anywhere else,
     * a touch opens the calendar, also where it has one alone, and is never on the event under it. TalkBack opens each in it.
     */
    fun at(point: Offset, shown: List<AgendaLine>): Event? {
        if (point.x < left - (PITCH - ROW) / 2 * letters || point.x > wide + SPILLS) return null
        val gap = if (form == Form.Day) BLOCK_GAP / 2 * letters else (pitch - row) / 2
        fun AgendaLine.bottom() = top + if (listed is Listed.Line) day - gap else (if (high > 0f) high else row) + gap
        val on = shown.firstOrNull { it.lies == Lies.Row && (it.listed is Listed.Planned || it.listed is Listed.Line) && point.y >= it.top - gap && point.y < it.bottom() }
        return (on?.listed as? Listed.Planned)?.event
    }

    /**
     * Where it is said that the calendar may not be read, as what plays says it without a song: the sign of a calendar in the place
     * of today, [SIGN] large and [SIGN_IN] out of its corner, and the name of the widget with what to do under it, from the left,
     * the last line resting [TAIL] over the bottom; in a line beside the sign, all of them in the middle of it. From where across
     * they are written, how many lines what to do has room for, and where the name rests over so many of them. Over the name there
     * is as much room as its capitals take ([CAPS]), as over the words of what plays: with more, two of them side by side, as high
     * as each other, said it in another way.
     */
    val refusedFrom: Float get() = if (form == Form.Strip) SIGN - SIGN_IN + IN * letters else 0f
    val refusedLines: Int get() = if (form == Form.Strip) linesBeside() else linesBelow(SIGN - SIGN_IN + 8f)

    /** As many where the sign isn't drawn, and the words have its place too: in a line, where it is beside them, they are as many. */
    val unsignedLines: Int get() = if (form == Form.Strip) linesBeside() else linesBelow(0f)

    /** How many lines what to do has room for under the name, with so much [over] it: none where there is less than one. */
    private fun linesBelow(over: Float): Int {
        val under = high - (TAIL + CAPS) * letters - over
        return (floor((under - STEP * letters) / (LINE * letters)).toInt() + 1).coerceIn(0, 4)
    }

    /** And beside the sign in a line, from the top of the name to the end of the last of them, which may go out of it as far as in what plays ([STRIP_SPILLS]). */
    private fun linesBeside(): Int = (4 downTo 0).first { lines -> lines == 0 || (CAPS + refusedBelow(lines) + TAIL) * letters <= high + STRIP_SPILLS }

    /** From where the name rests to where the last of so many [lines] under it does, in letters of the usual size. */
    private fun refusedBelow(lines: Int): Float = if (lines == 0) 0f else STEP + LINE * (lines - 1)

    fun refusedFirst(lines: Int): Float = when (form) {
        // From the top of the name to where the last line rests, in the middle: as the words of what plays in a strip.
        Form.Strip -> high / 2 + (CAPS - refusedBelow(lines)) / 2 * letters
        else -> high - (TAIL + refusedBelow(lines)) * letters
    }

    /**
     * What of the wallpaper is behind what is written, whatever there is in the calendar: all of the part where there is
     * something to read; behind today in its own colour; and behind the lines of the calendars, which take a colour that stands
     * out from that ([behind]). None of it is a matter of what is in the calendar.
     */
    fun grounds(): AgendaGrounds = AgendaGrounds(
        Rect(0f, 0f, wide, high),
        when (form) {
            Form.Narrow -> Rect(0f, 0f, wide, HEADER * letters)
            Form.Wide, Form.Day -> if (named) Rect(0f, 0f, min(wide, COLUMN * letters), HEADER * letters) else null
            Form.Strip -> null
        },
        if (form != Form.Day) Rect(left, top, left + STROKE * letters + IN * letters, high) else (number + NUMBER_UNDER * letters).takeIf { it < high }?.let { Rect(0f, it, (STROKE + IN) * letters, high) },
    )

    companion object {
        /** Lower than this it is a line. */
        private const val STRIP = 100f

        /** The column of today, with what is between it and what comes, and from a line of colour to its title. */
        const val COLUMN = 100f
        const val IN = 12f

        /** Where a title would have less room than this there is none. */
        private const val TITLE_LEAST = 90f

        /**
         * And beside today it has this much at the least, or today is over what comes: «Cena della vigilia» is so wide, and a title
         * of three words was cut in three cells. Only there: a [TITLE_LEAST] as large would leave two cells of a grid of five
         * columns, right on the wallpaper, with today alone.
         */
        private const val TITLE_WIDE = 131f

        /** Today written over what comes. */
        const val HEADER = 27f

        /** A row, and from one to the next; that of a day, whose name is nearer to its first event than to what is over it. */
        const val ROW = 37f
        const val PITCH = 48f
        const val DAY = 23f

        /** The line of colour: so wide and so long, so far under the top of its row. */
        const val STROKE = 3f
        const val STROKE_LONG = 33f
        const val STROKE_TOP = 2f

        /** Where, under the top of a row, the title rests, and its hours; and the name of a day under the top of its own. */
        const val TITLE_BASE = 14f
        const val HOURS_BASE = 32.5f
        const val DAY_BASE = 14.5f

        /** The line of a day, as high as the row of a day: where its names rest under its top, and how long its line of colour is from there. */
        const val LINE_BASE = 10.5f
        const val LINE_LONG = 13.5f

        /**
         * In a widget with nothing else: how far under the number the first event begins, how far from the left its words are and
         * how far apart two are; how high the hour is of how large it is written, and how wide «10:45» in its letters; a line of
         * what is under it, and how much more room two lines of a title want than they take.
         */
        const val NUMBER_UNDER = 16f
        const val BLOCK_IN = 9f
        const val BLOCK_GAP = 12f
        const val HOUR_HIGH = 1.2f
        const val HOUR_WIDE = 2.75f
        const val SMALL_LINE = 16.875f
        const val TITLE_OVER = 4f

        /** Where today's name rests, under the top. */
        const val TODAY_BASE = 10.5f

        /** How large the number of today is on the left, how far its digits begin under the name of the day, and how large it is in a line. */
        const val NUMBER = 60f
        const val NUMBER_GAP = 16f
        const val STRIP_NUMBER = 44f

        /** The sign of a calendar where it may not be read is so large, and begins so far in from its square, more or less: it goes out by that. */
        const val SIGN = 40f
        const val SIGN_IN = 4f

        /** What goes under the line that a word rests on, and how high the capitals of a title are over it. */
        const val TAIL = 3.6f
        const val CAPS = 11.6f

        /** How high the digits are of how large they are written, and how wide two of them, more or less. */
        const val DIGITS_HIGH = 0.74f
        const val DIGITS_WIDE = 1.1f

        /** How large the letters are: a title, the hours and the rest, and the name of a day. */
        const val TITLE = 16f
        const val SMALL = 13.5f
        const val LABEL = 12f

        /** How large the number has to be at least for the name to be over it, and how far it is written to the left of what it is as large as. */
        const val NAMED = 2 * LABEL
        const val NUMBER_IN = 0.05f

        /** From the base of a line to that of the next, after one of a title and after one of what is under it. */
        const val STEP = 20.5f
        const val LINE = 17.5f

        /** What a row may go beyond the part: no more than what is lost in counting. */
        private const val SPILLS = 0.5f

        /** And what goes under the last line of what is said where there is nothing, as much as the drawing lets that of nothing go. */
        private const val NOTHING_SPILLS = 2f

        /** The lines of what is said in a strip may go out of it by so much, over and under together, as those of what plays: there the pane still goes on. */
        private const val STRIP_SPILLS = 4.5f
    }
}

/**
 * One of today's first events in a widget with nothing else, under the number ([AgendaLayout.dayBlocks]): where it begins, how high it
 * is with its title or without ([titled]), and whether «Fino» is over its hour ([until]). Where each thing of it is, in dp.
 */
class DayBlock(val planned: Listed.Planned, val top: Float, val high: Float, val until: Boolean, val titled: Boolean, private val layout: AgendaLayout) {
    private val letters get() = layout.letters

    /** Its line of colour, from a little under its top to its end. */
    val stroke: Rect get() = Rect(0f, top + AgendaLayout.STROKE_TOP * letters, AgendaLayout.STROKE * letters, top + high)

    /** Where its words begin across, and how large its hour is. */
    val x: Float get() = AgendaLayout.BLOCK_IN * letters
    val hour: Float get() = layout.hourSize

    /** Where «Fino» rests, the hour under it, and the first line of the title under that. */
    val untilBase: Float get() = top + AgendaLayout.SMALL * letters
    val hourBase: Float get() = if (until) untilBase + hour * UNTIL_STEP else top + hour * HOUR_CAPS
    val titleBase: Float get() = hourBase + AgendaLayout.SMALL_LINE * letters

    private companion object {
        /** From «Fino» to the hour under it, and from the top to where an hour alone rests, of how large the hour is. */
        const val UNTIL_STEP = 1.05f
        const val HOUR_CAPS = 0.92f
    }
}

/** What is behind what is written, behind today in its own colour, and behind the lines of the calendars; null where it isn't there. */
class AgendaGrounds(val words: Rect, val label: Rect?, val lines: Rect?)

/** The part laid out [at] this point of the widget, in dp. */
class AgendaLaid(val at: Offset, val layout: AgendaLayout)

/**
 * The part laid out in its [box] of a widget whose parts have so much [room], all in dp: never nearer than [edge] to where the
 * widget ends, where it would touch the edge of a pane, or go beyond the line of the icons.
 */
fun agendaLaid(box: Rect, room: Size, edge: Float, letters: Float): AgendaLaid {
    val left = max(box.left, edge)
    val top = max(box.top, edge)
    val right = max(min(box.right, room.width - edge), left)
    val bottom = max(min(box.bottom, room.height - edge), top)
    return AgendaLaid(Offset(left, top), AgendaLayout(right - left, bottom - top, letters))
}
