package io.github.sirionero.myglass.events

import java.time.ZoneId

/*
 * The events from further back than the times that the search reads (a year back, in Instances): from the table of the events, one
 * row for each, with no time to work out of a rule. Of one that does not repeat that row is its time; of one that repeats and is over,
 * its last time, which is all of it that the search shows among what is over. Pure, with tests (EventsBeforeTest); who reads the rows
 * from Android is Calendar.kt.
 *
 * Nothing of an event goes into the log, on disk, in a copy or to another app.
 */

/** How far back the search looks for what is over: five years. Read from the table of the events, a year of them costs what it has. */
const val BACK = 5 * 365 * DAY

/**
 * One row of the table of the events, as Android has it: [start] and [end] (`DTSTART`, `DTEND`) of one that does not repeat; of one
 * that repeats how long each time lasts ([length], `DURATION`), and when the [last] of them is over (`LAST_DATE`, which Android works
 * out: null while it repeats for ever). [original] is the event that this changes one time of, and [rule] and [dates] say how it
 * repeats. What its calendar app wrote can be missing, and is told as the times are (Calendar.read).
 */
class Entry(
    val id: Long,
    val start: Long,
    val end: Long?,
    val length: String?,
    val last: Long?,
    val allDay: Boolean,
    val title: String?,
    val place: String?,
    val colour: Int?,
    val original: Long?,
    val rule: String?,
    val dates: String?,
)

/**
 * How long a time of one that repeats lasts, as Android writes it (`DURATION`, as RFC 5545 has it, with weeks, days, hours, minutes and
 * seconds): «P3600S», «PT1H30M», «P1D», «P2W». As Android reads it, the T may be missing, and a sign before it is ignored. Null for what
 * is not one.
 */
fun lengthOf(duration: String?): Long? {
    val parts = DURATION.matchEntire(duration?.trim()?.uppercase() ?: return null) ?: return null
    val numbers = parts.groupValues.drop(1)
    if (numbers.all { it.isEmpty() }) return null
    val (weeks, days, hours, minutes, seconds) = numbers.map { it.toLongOrNull() ?: 0L }
    return (((weeks * 7 + days) * 24 + hours) * 60 + minutes) * 60_000 + seconds * 1000
}

private val DURATION = Regex("""[+-]?P(?:(\d+)W)?(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""")

/**
 * The time of this row that the search shows among what is over: the row itself, of one that does not repeat (and of one time that
 * was changed of one that does, which is of that one's series); of one that repeats and is over, its last time, which ends when
 * Android says that the last one does. Null for one that repeats for ever, whose times are among those of the year, and for what
 * can't be told.
 */
fun Entry.time(): Event? {
    val repeats = !rule.isNullOrBlank() || !dates.isNullOrBlank()
    val every = everyOf(rule) ?: Every.Other.takeIf { original != null || !dates.isNullOrBlank() }
    if (!repeats) return Event(id, original ?: id, start, end ?: last ?: start, allDay, title, place, colour, every)
    val over = last ?: return null
    val lasts = lengthOf(length) ?: return null
    return Event(id, id, over - lasts, over, allDay, title, place, colour, every, timesOf(rule))
}

/**
 * Of these [rows], read from the table of the events, the times that are over from [from] to [to] on the clock of the phone ([zone]):
 * over after [from], and no later than [to], where those that the times of the year give begin ([between]). So none is twice.
 */
fun List<Entry>.over(from: Long, to: Long, zone: ZoneId): List<Event> = mapNotNull { it.time() }.filter { it.until(zone) in (from + 1)..to }
