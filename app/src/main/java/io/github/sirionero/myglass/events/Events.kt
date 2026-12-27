package io.github.sirionero.myglass.events

import androidx.compose.runtime.Immutable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/*
 * The calendar of the phone, as myGlass reads it: only to show it, in the search and in the widget of the events, and never to
 * change it. What an event is, on which days it is, which of them count and in what order, and when what is shown of them
 * changes by itself: here, with no Android, and with tests (EventsTest). Who reads them from Android is Calendar.kt.
 *
 * Nothing of an event goes into the log, on disk, in a copy or to another app.
 */

/** A day, in milliseconds. */
const val DAY = 24 * 60 * 60 * 1000L

/**
 * One time that something in the calendar happens, as Android has it among its instances: of one that repeats each time is one
 * of these, with the same [series]. [id] is the event, which opens it in its calendar. [begin] and [end] are moments, in
 * milliseconds; but of one that is [allDay] they are the midnights in UTC of its first day and of the day after its last one,
 * whatever the time zone of the phone: what they say is dates (see [firstDay]). What its calendar app wrote, the [title], the
 * [place] and the [colour] (the event's own, or that of its calendar), can be missing. Of one that repeats, [every] says how
 * often, where its rule says it plainly; the search shows one time of it ([once]).
 */
@Immutable
data class Event(
    val id: Long,
    val series: Long,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val title: String?,
    val place: String?,
    val colour: Int?,
    val every: Every?,
) {
    val repeats: Boolean get() = every != null
}

/** How often one repeats: every day, week, month or year, or else in another way, which is only said to be one that repeats. */
enum class Every { Day, Week, Month, Year, Other }

/**
 * How often one with this [rule] repeats (`RRULE`, RFC 5545): a day, a week, a month or a year, where it says that and no more
 * than one at a time; [Every.Other] for any other rule. Null without a rule: then it repeats only if Android says so otherwise.
 */
fun everyOf(rule: String?): Every? {
    if (rule.isNullOrBlank()) return null
    val parts = rule.split(';').mapNotNull { part -> part.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0].trim().uppercase() to it[1].trim().uppercase() } }.toMap()
    if (parts["INTERVAL"]?.let { it != "1" } == true) return Every.Other
    return when (parts["FREQ"]) {
        "DAILY" -> Every.Day
        "WEEKLY" -> Every.Week
        "MONTHLY" -> Every.Month
        "YEARLY" -> Every.Year
        else -> Every.Other
    }
}

/** The date of a moment in UTC: that of one that is all day. */
private fun dateInUtc(at: Long): LocalDate = Instant.ofEpochMilli(at).atOffset(ZoneOffset.UTC).toLocalDate()

private fun dateIn(at: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

/** The midnight that begins [day] in [zone]: where the clock jumps over it, the first moment of that day. */
fun startOf(day: LocalDate, zone: ZoneId): Long = day.atStartOfDay(zone).toInstant().toEpochMilli()

/**
 * The day on which it begins, on the clock of the phone ([zone]). Of one that is all day it is the date that its calendar wrote,
 * whatever the zone: read as a moment, a birthday would begin the day before in New York, and in Rome it would go on into the
 * next one.
 */
fun Event.firstDay(zone: ZoneId): LocalDate = if (allDay) dateInUtc(begin) else dateIn(begin, zone)

/** The last day on which it is. What ends at midnight ends the day before; what ends as it begins, or before, is on one day. */
fun Event.lastDay(zone: ZoneId): LocalDate {
    val first = firstDay(zone)
    if (end <= begin) return first
    val last = if (allDay) dateInUtc(end - 1) else dateIn(end - 1, zone)
    return if (last.isBefore(first)) first else last
}

/** When it begins, on the clock of the phone: one that is all day at the midnight that begins its first day there. */
fun Event.from(zone: ZoneId): Long = if (allDay) startOf(firstDay(zone), zone) else begin

/** When it is over there: one that is all day at the midnight after its last day. */
fun Event.until(zone: ZoneId): Long = if (allDay) startOf(lastDay(zone).plusDays(1), zone) else maxOf(begin, end)

/** Whether it is on that [day]. */
fun Event.isOn(day: LocalDate, zone: ZoneId): Boolean = !day.isBefore(firstDay(zone)) && !day.isAfter(lastDay(zone))

/** Whether at [now] it is going on, or still to come. */
fun Event.ahead(now: Long, zone: ZoneId): Boolean = until(zone) > now

/** Whether it is going on at [now]. */
fun Event.going(now: Long, zone: ZoneId): Boolean = from(zone) <= now && now < until(zone)

/**
 * Whether it counts: not what was cancelled ([status] as Android writes it in the event), nor what the person said no to
 * ([answer], theirs among the guests). Either may not be written.
 */
fun counts(status: Int?, answer: Int?): Boolean = status != CANCELLED && answer != DECLINED

/** As Android writes them: `Events.STATUS_CANCELED` and `Attendees.ATTENDEE_STATUS_DECLINED`. */
const val CANCELLED = 2
const val DECLINED = 2

/**
 * Those of these that are, on the clock of the phone, at some moment from [from] to [to]. Android is asked a day more on each
 * side (see [asked]): it reads one that is all day as moments in UTC.
 */
fun List<Event>.between(from: Long, to: Long, zone: ZoneId): List<Event> = filter { it.until(zone) > from && it.from(zone) < to }

/** What Android is asked for, for what is from [from] to [to] on the clock of the phone: a day more on each side. */
fun asked(from: Long, to: Long): LongRange = (from - DAY)..(to + DAY)

/**
 * By when they begin on the clock of the phone: of those that begin together, those all day first, as on a page of a diary;
 * then the one that ends first.
 */
fun List<Event>.byTime(zone: ZoneId): List<Event> =
    map { it to it.from(zone) }.sortedWith(compareBy<Pair<Event, Long>>({ it.second }, { !it.first.allDay }, { it.first.until(zone) }, { it.first.id })).map { it.first }

/**
 * Of each one that repeats, a time only: the one that is going on at [now], or the next; when none is to come, the last one
 * that was. The others are all there.
 */
fun List<Event>.once(now: Long, zone: ZoneId): List<Event> {
    val (repeating, single) = partition { it.repeats }
    val chosen = repeating.groupBy { it.series }.values.map { times ->
        times.filter { it.ahead(now, zone) }.minByOrNull { it.from(zone) } ?: times.maxBy { it.until(zone) }
    }
    return single + chosen
}

/**
 * In the order in which the search shows them: what is going on and what comes, by when it begins; then what is over, the last
 * one first.
 */
fun List<Event>.nextFirst(now: Long, zone: ZoneId): List<Event> {
    val (coming, over) = partition { it.ahead(now, zone) }
    return coming.byTime(zone) + over.sortedWith(compareByDescending<Event> { it.until(zone) }.thenByDescending { it.from(zone) })
}

/**
 * When what is shown of these [events] at [now] changes by itself: as the next of them begins or ends, or at midnight, when today
 * is another day. What changes in the calendar Android says (see Calendar.changes).
 */
fun List<Event>.nextChange(now: Long, zone: ZoneId): Long {
    var next = startOf(dateIn(now, zone).plusDays(1), zone)
    for (one in this) {
        val begins = one.from(zone)
        val ends = one.until(zone)
        if (begins in (now + 1) until next) next = begins
        if (ends in (now + 1) until next) next = ends
    }
    return next
}

