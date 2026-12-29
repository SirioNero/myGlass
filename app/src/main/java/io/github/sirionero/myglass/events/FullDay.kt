package io.github.sirionero.myglass.events

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * A full day, as the search and the widget of the events show it (design-full-days.md, 1): what lasts all of it, or began on another
 * day and goes on, in one line, «Tutto il giorno»; under it the first that has its hours and is not over, which has the card of the
 * search and the first row of the widget; then the others, by their hours. Pure, with tests (FullDayTest). Who shows it decides only
 * how: here is what is where.
 */

/** Whether it lasts a whole day or more: all day, on more days ([onMoreDays]), or with its hours for 24 of them at least. */
fun Event.long(zone: ZoneId): Boolean = allDay || onMoreDays(zone) || until(zone) - from(zone) >= DAY

/** Those of these that are of [day] at [now], on the clock of the phone ([zone]): of that day ([isOn]), and today what goes on too. */
fun List<Event>.ofDay(day: LocalDate, now: Long, zone: ZoneId): List<Event> {
    val today = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)
    return filter { it.isOn(day, zone) || day == today && it.going(now, zone) }
}

/**
 * A day at a moment, as it is shown: the events of its [line] «Tutto il giorno», in their order, and the [first] that has its hours
 * and is not over. Where there is no first there is no line: the day is as it was before the line, what is all day a row of its own.
 */
class FullDay(val line: List<Event>, val first: Event?) {
    /** Whether [event] is in the line. */
    operator fun contains(event: Event): Boolean = line.any { it === event }
}

/**
 * These, the events of [day] ([ofDay]), at [now] on the clock of the phone ([zone]). In the line: those all day, and those that last a
 * day or more ([long]) and have begun, before the day or by [now]: `from < max(now, startOf(day))`, and from the very moment that one
 * begins, when what is shown changes ([nextChange]). First those of one day, by time ([byTime]), then those of more days, who ends
 * first first. The first is the first by time of the others, which have their hours and last less, or have not begun yet. Nothing
 * that is over is in either: a convention that ends today at 15:00 is in the line until then, and then among those over. All by
 * moments: on the day the clocks go back 02:45 of summer time comes before 02:15 of winter time, and what is all day is by its date.
 */
fun List<Event>.fullDay(day: LocalDate, now: Long, zone: ZoneId): FullDay {
    val dawn = startOf(day, zone)
    fun Event.begun() = from(zone).let { it < dawn || it <= now }
    val (lined, timed) = filter { it.ahead(now, zone) }.partition { it.allDay || it.long(zone) && it.begun() }
    val first = timed.byTime(zone).firstOrNull() ?: return FullDay(emptyList(), null)
    val (one, more) = lined.partition { it.allDay && it.firstDay(zone) == it.lastDay(zone) }
    return FullDay(one.byTime(zone) + more.sortedWith(compareBy<Event>({ it.until(zone) }, { it.from(zone) }, { it.id })), first)
}

/**
 * When it is, as it is said under the name of its day, in the search and in the widget, where the day has a row of its own: as
 * anywhere else ([said]), but for these. One of more days that ends today is all of today, or until an hour of it, «Fino alle 15:00»,
 * and not «Fino a oggi»; one of more days still to come is said from when it begins, «Dalle 15:00», as the first that it may be, or
 * until when it lasts if it is all day, «Fino a giovedì 31».
 */
fun Event.saidInDay(now: Long, zone: ZoneId): Said {
    val said = said(now, zone)
    val going = going(now, zone)
    return when {
        said is Said.Until && said.last == DayWord.Today -> if (allDay) Said.AllDay(DayWord.Today) else Said.Now(until(zone))
        said is Said.Days && !going && !allDay -> Said.From(said.first, begin)
        said is Said.Days && !going && said.last !is DayWord.Date -> Said.Until(said.last)
        else -> said
    }
}

/**
 * Of the [names] in a line that has room for so much ([fits]: whether so many whole, and after them how many are not there, have
 * room), how many are whole: as many as have room, and at least the first, which is cut where nothing else has room with it. The
 * widget writes them so, «Compleanno di Giulia +1»; TalkBack says all of them.
 */
fun wholeNames(names: List<String>, fits: (whole: Int, left: Int) -> Boolean): Int {
    if (names.isEmpty()) return 0
    return (names.size downTo 1).firstOrNull { fits(it, names.size - it) } ?: 1
}

/**
 * When one in the line of a day is, as its row says it once the line is open, under the name of the day: «Tutto il giorno», «Fino a
 * mercoledì 30», and of one that ends that day at an hour, «Fino alle 15:00».
 */
fun Words.inLine(said: Said, zone: ZoneId): List<String> =
    if (said is Said.Now) listOf(first(untilHour.format(hour(said.end, zone)))) else pieces(said, zone, withDay = false)
