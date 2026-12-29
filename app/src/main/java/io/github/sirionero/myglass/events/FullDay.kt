package io.github.sirionero.myglass.events

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.TreeSet

/*
 * A full day, as the search and the widget of the events show it (design-full-days.md, 1): what lasts all of it, or began on another
 * day and goes on, in one line, «Tutto il giorno»; under it the first that has its hours and is not over, which has the card of the
 * search and the first row of the widget; then the others, by their hours. Pure, with tests (FullDayTest). Who shows it decides only
 * how: here is what is where.
 */

/** Whether it lasts a whole day or more: all day, on more days ([onMoreDays]), or with its hours for 24 of them at least. */
fun Event.long(zone: ZoneId): Boolean = allDay || onMoreDays(zone) || until(zone) - from(zone) >= DAY

/**
 * The last of the days that a full day has it on: of one that lasts a day or more ([long]) the last that it is on, of any other the
 * one it begins on ([isOn]). A seminar from Tuesday at 09:00 to Wednesday at 18:00 is of Wednesday too, whoever looks at Wednesday;
 * a shift of the night of eight hours is of its evening alone, as a dinner that goes into the night is.
 */
fun Event.lastOfDays(zone: ZoneId): LocalDate = if (long(zone)) lastDay(zone) else firstDay(zone)

/** Whether a full day has it on [day] ([lastOfDays]): what [isOn] says, and one with its hours of a day or more on each of its days. */
fun Event.fills(day: LocalDate, zone: ZoneId): Boolean = !day.isBefore(firstDay(zone)) && !day.isAfter(lastOfDays(zone))

/**
 * Those of these that are of [day] at [now], on the clock of the phone ([zone]): of that day ([fills]), and today what goes on too.
 * What is further than a day from its midnights is left out by its moments alone, before its days are worked out: what is all day
 * is written from a midnight of UTC, which no clock has more than a day from its own. Of a year of 6,600 only some twenty are left.
 */
fun List<Event>.ofDay(day: LocalDate, now: Long, zone: ZoneId): List<Event> {
    val today = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)
    val after = startOf(day, zone) - DAY
    val before = startOf(day.plusDays(1), zone) + DAY
    return filter { it.begin < before && maxOf(it.begin, it.end) > after && (it.fills(day, zone) || day == today && it.going(now, zone)) }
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
    val (lined, timed) = filter { it.ahead(now, zone) }.partition { it.allDay || it.long(zone) && it.begun(day, now, zone) }
    val first = timed.byTime(zone).firstOrNull() ?: return FullDay(emptyList(), null)
    val (one, more) = lined.partition { it.allDay && it.firstDay(zone) == it.lastDay(zone) }
    return FullDay(one.byTime(zone) + more.sortedWith(compareBy<Event>({ it.until(zone) }, { it.from(zone) }, { it.id })), first)
}

/** Whether it has begun for [day] at [now]: on a day before it, or by then. What lasts a day or more is in the line of that day from then. */
private fun Event.begun(day: LocalDate, now: Long, zone: ZoneId): Boolean = from(zone).let { it < startOf(day, zone) || it <= now }

/** One of the days of [byDays]: its [line] where it has a [first], and its [own], in the order they came, each once. */
class OneDay(val day: LocalDate, val line: List<Event>, val own: List<Event>, val first: Event?)

/**
 * These, all to come at [now], by days from [today], as «impegni» and the widget list them: today and each day that one of them
 * begins on. A day with a first ([fullDay]) has its line, in which what lasts a day or more is again on each of its days that has
 * one ([lastOfDays]), then its own, in the order of these, each the first time only. A day without is as it was before the line: what was not on a day
 * over it yet, what is all day too. A day with nothing new is not there. Each event is looked at once for the days it is on, and
 * not once for each day: «impegni» is as fast with the lines as without them (SearchEventsTest).
 */
fun List<Event>.byDays(today: LocalDate, now: Long, zone: ZoneId): List<OneDay> {
    val days = TreeSet<LocalDate>()
    for (one in this) days += maxOf(one.firstDay(zone), today)
    // Of each day, as ofDay has them: those that are on it, and today what goes on too, though it began on another day: at 03:00
    // the shift of the night from 22:00, which is of its evening.
    val of = HashMap<LocalDate, MutableList<Event>>(days.size * 2)
    for (one in this) {
        val on = days.subSet(one.firstDay(zone), true, one.lastOfDays(zone), true)
        for (day in on) of.getOrPut(day) { ArrayList() } += one
        if (today !in on && one.going(now, zone)) of.getOrPut(today) { ArrayList() } += one
    }
    val shown = HashSet<Event>()
    val all = ArrayList<OneDay>(days.size)
    for (day in days) {
        val events = of[day] ?: continue
        val full = events.fullDay(day, now, zone)
        val own = if (full.first == null) emptyList() else events.filter { it !in full && it !in shown }
        if (own.isNotEmpty()) {
            shown += full.line
            shown += own
            all += OneDay(day, full.line, own, full.first)
        } else {
            val rows = events.filter { shown.add(it) }
            if (rows.isNotEmpty()) all += OneDay(day, emptyList(), rows, null)
        }
    }
    return all
}

/**
 * When it is, as it is said under the name of its [day], in the search and in the widget, where the day has a row of its own: as
 * anywhere else ([said]), but for these. One that lasts a day or more ([long]) and has begun, on a day before or by [now], is said
 * from that day to its end: on its last day all of it, or until an hour of it, «Fino alle 18:00», and not «Fino a oggi»; on a day
 * before, until its last, «Fino a domani», «Fino a mercoledì 30», even where it has its hours and is on two days only: under
 * «Oggi» the seminar of 33 hours said «Fino alle 18:00» of tomorrow. One of more days with its hours that is still to come is said
 * from when it begins, «Dalle 15:00», as the first that it may be.
 */
fun Event.saidInDay(day: LocalDate, now: Long, zone: ZoneId): Said {
    if (long(zone) && ahead(now, zone) && begun(day, now, zone)) {
        val today = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)
        val last = lastDay(zone)
        return when {
            !last.isAfter(day) -> if (allDay) Said.AllDay(dayWord(day, today)) else Said.Now(until(zone))
            dayWord(last, today) !is DayWord.Date -> Said.Until(dayWord(last, today))
            else -> Said.Days(dayWord(firstDay(zone), today), dayWord(last, today))
        }
    }
    val said = said(now, zone)
    return if (said is Said.Days && !allDay && !going(now, zone)) Said.From(said.first, begin) else said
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
