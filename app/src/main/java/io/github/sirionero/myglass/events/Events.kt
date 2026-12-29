package io.github.sirionero.myglass.events

import androidx.compose.runtime.Immutable
import io.github.sirionero.myglass.ui.standingOut
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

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
 * often, where its rule says it plainly, and every how many of those it is ([times]: «Ogni 2 settimane»); the search shows one time
 * of it ([once]).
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
    val times: Int = 1,
) {
    val repeats: Boolean get() = every != null
}

/** How often one repeats: every day, week, month or year, or else in another way, which is only said to be one that repeats. */
enum class Every { Day, Week, Month, Year, Other }

/** The parts of a [rule] (`RRULE`, RFC 5545) by their names, as it writes them: «FREQ» to «WEEKLY». */
private fun partsOf(rule: String): Map<String, String> =
    rule.split(';').mapNotNull { part -> part.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0].trim().uppercase() to it[1].trim().uppercase() } }.toMap()

/**
 * How often one with this [rule] repeats (`RRULE`, RFC 5545): a day, a week, a month or a year, where it says that, every so many of
 * them at a time ([timesOf]); [Every.Other] for any other rule. Null without a rule: then it repeats only if Android says so otherwise.
 */
fun everyOf(rule: String?): Every? {
    if (rule.isNullOrBlank()) return null
    val parts = partsOf(rule)
    if (parts["INTERVAL"]?.let { it.toIntOrNull()?.takeIf { times -> times >= 1 } == null } == true) return Every.Other
    return when (parts["FREQ"]) {
        "DAILY" -> Every.Day
        "WEEKLY" -> Every.Week
        "MONTHLY" -> Every.Month
        "YEARLY" -> Every.Year
        else -> Every.Other
    }
}

/** Every how many days, weeks, months or years one with this [rule] repeats, as the same rule says it ([everyOf]): 1 where it says nothing more. */
fun timesOf(rule: String?): Int {
    if (everyOf(rule).let { it == null || it == Every.Other }) return 1
    return partsOf(rule.orEmpty())["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
}

/** How much the line beside an event stands out from the glass it lies on, at the least: as much as a sign has to. */
const val LINE_SEEN = 3.0

private const val OPAQUE = 0xFF000000.toInt()

/**
 * The colour of the line beside an event: that of its calendar ([Event.colour]), made as dark or as light as it has to be, with its
 * hue, to stand out by 3 to 1 from the [ground] it lies on (ui/Lamp.kt). Worked out when the events come, and never while they are
 * drawn. One that has no colour has [none].
 */
fun Event.line(ground: Int, none: Int): Int = colour?.let { standingOut(it or OPAQUE, ground, LINE_SEEN) } ?: none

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

/**
 * Whether it is on more days: all day on more than one, or with hours on more than two. One that ends the day after it begins is
 * an evening that goes on into the night, and is of the day it begins on.
 */
fun Event.onMoreDays(zone: ZoneId): Boolean {
    val first = firstDay(zone)
    val last = lastDay(zone)
    return if (allDay) last != first else last.isAfter(first.plusDays(1))
}

/**
 * Whether it is of that [day]: one on more days ([onMoreDays]) of each of them, any other of the day it begins on. A dinner from
 * 20:30 to 02:00 is of its evening: under the day after it was the first, and «Dalle 20:30» there read as the evening of that day.
 */
fun Event.isOn(day: LocalDate, zone: ZoneId): Boolean {
    val first = firstDay(zone)
    return day == first || onMoreDays(zone) && day.isAfter(first) && !day.isAfter(lastDay(zone))
}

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
 * What a reading of the calendar says, the same for the search and for the widget: what is in it, also where that is nothing
 * ([Read]); that the phone has no calendar that the person sees, so that nothing can be in one ([NoCalendar]); or nothing at all,
 * where it could not be read ([Unread]).
 */
enum class Reading {
    /** What was read is what there is: where that is nothing, nothing is planned. */
    Read,

    /**
     * Android has no calendar that the person sees: nothing can be planned in one, and saying that nothing is planned would be false.
     * A calendar app may keep its events to itself, as Fossify Calendar does until it is told to sync with one of Android's.
     */
    NoCalendar,

    /** It could not be read: nothing is known, which is not that nothing is there. */
    Unread,
}

/**
 * What a reading says of what was [read], null where it could not be. Where that is nothing, and only there, it asks how many
 * [calendars] the person sees: with none there is no calendar to read. Where they can't be counted (null) what was read is what
 * there is.
 */
fun reading(read: List<Event>?, calendars: () -> Int?): Reading = when {
    read == null -> Reading.Unread
    read.isEmpty() && calendars() == 0 -> Reading.NoCalendar
    else -> Reading.Read
}

/**
 * The app that is named where there is no calendar to read, as the one that may keep the events to itself, and whose page the card
 * of a new event opens: of the [apps] that open a new event, by package, the one that Android opens for it ([chosen]), or else the
 * only one. Null where more do and none of them is that one, or where none does: then no app is named.
 */
fun keeperOf(apps: List<String>, chosen: String?): String? = chosen?.takeIf { it in apps } ?: apps.distinct().singleOrNull()

/**
 * By when they begin on the clock of the phone: of those that begin together, those all day first, as on a page of a diary;
 * then the one that ends first.
 */
fun List<Event>.byTime(zone: ZoneId): List<Event> =
    map { it to it.from(zone) }.sortedWith(compareBy<Pair<Event, Long>>({ it.second }, { !it.first.allDay }, { it.first.until(zone) }, { it.first.id })).map { it.first }

/**
 * The first [most] of these as [byTime] has them, without putting all the others in order: of a year to come, thousands, the search
 * shows sixty. Which may be among them is known by when each begins alone; only those are put in order.
 */
fun List<Event>.firstByTime(zone: ZoneId, most: Int): List<Event> {
    if (size <= most) return byTime(zone)
    if (most <= 0) return emptyList()
    val begins = LongArray(size) { this[it].from(zone) }
    val last = begins.copyOf().also { it.sort() }[most - 1]
    return filterIndexed { at, _ -> begins[at] <= last }.byTime(zone).take(most)
}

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

/** How a day is said beside an event, from today: the same in the search and in the widget. */
sealed interface DayWord {
    data object Today : DayWord
    data object Tomorrow : DayWord
    data object Yesterday : DayWord

    /** Up to six days ahead or back: its name and its number, «Sabato 26». */
    data class Weekday(val day: LocalDate) : DayWord

    /** Further: «12 gennaio», and with its [year] where it is more than six months away. */
    data class Date(val day: LocalDate, val year: Boolean) : DayWord
}

/** How [day] is said, [today]. */
fun dayWord(day: LocalDate, today: LocalDate): DayWord {
    val apart = ChronoUnit.DAYS.between(today, day)
    return when {
        apart == 0L -> DayWord.Today
        apart == 1L -> DayWord.Tomorrow
        apart == -1L -> DayWord.Yesterday
        apart in -6L..6L -> DayWord.Weekday(day)
        else -> DayWord.Date(day, year = day.isAfter(today.plusMonths(6)) || day.isBefore(today.minusMonths(6)))
    }
}

/** When an event is, as it is said at a moment: how the day goes with the hours, or with the other days. */
sealed interface Said {
    /** Going on, and over at [end], today or in the night after: «Adesso, fino alle 10:15». */
    data class Now(val end: Long) : Said

    /** All of one [day]: «Domani, tutto il giorno». */
    data class AllDay(val day: DayWord) : Said

    /** On [day], from [begin] to [end]: «Oggi, 16:30 – 17:15». */
    data class Hours(val day: DayWord, val begin: Long, val end: Long) : Said

    /** On [day] from [begin], and over on the day after: «Sabato 26, dalle 22:00». */
    data class From(val day: DayWord, val begin: Long) : Said

    /** On more days, from [first] to [last]: «Da venerdì 25 a domenica 27». */
    data class Days(val first: DayWord, val last: DayWord) : Said

    /** On more days, begun already, and on until [last], which is within six days: «Fino a domenica 27». */
    data class Until(val last: DayWord) : Said
}

/**
 * When it is, as it is said at [now] on the clock of the phone. On more days is what [onMoreDays] says: one that ends the day after
 * it begins is an evening that goes on into the night. Of one on more days that has begun, and ends further than six days away,
 * all of it is said. One with its hours that lasts a day or more ([long]) and goes on beyond today is said until its last day, as
 * under the name of a day ([saidInDay]): on Tuesday at 10:00 the seminar until Wednesday at 18:00 said «Adesso, fino alle 18:00».
 */
fun Event.said(now: Long, zone: ZoneId): Said {
    val today = dateIn(now, zone)
    val first = firstDay(zone)
    val last = lastDay(zone)
    val more = onMoreDays(zone)
    return when {
        going(now, zone) && (more || last.isAfter(today) && long(zone)) && dayWord(last, today) !is DayWord.Date -> Said.Until(dayWord(last, today))
        going(now, zone) && !more && !allDay -> Said.Now(until(zone))
        allDay && !more -> Said.AllDay(dayWord(first, today))
        more -> Said.Days(dayWord(first, today), dayWord(last, today))
        last != first -> Said.From(dayWord(first, today), begin)
        else -> Said.Hours(dayWord(first, today), begin, maxOf(begin, end))
    }
}

/**
 * The words that say when an event is, in one language: those of its strings as they are written in the middle of a sentence
 * ("oggi", "fino alle %1$s"), and the names of the days and of the months in the same language ([locale]). The hours as the phone
 * writes them, of [hours24] or of 12. The widget of the events says its days with these, as the search does. Every so many days,
 * weeks, months or years ([everyTimes]), «ogni 2 settimane»; and until an hour in few letters ([untilShort]), «fino 10:45», where
 * «fino alle 10:45» has no room: where these are missing, the others.
 */
class Words(
    val today: String,
    val tomorrow: String,
    val yesterday: String,
    val now: String,
    val untilHour: String,
    val allDay: String,
    val fromHour: String,
    val days: String,
    val untilDay: String,
    val hoursSpoken: String,
    val every: Map<Every, String>,
    val untitled: String,
    val locale: Locale,
    val hours24: Boolean,
    val everyTimes: Map<Every, String> = emptyMap(),
    val untilShort: String = untilHour,
)

/** As it is written where it begins a sentence: «Oggi», «Sabato 26». */
fun Words.first(words: String): String = words.replaceFirstChar { it.titlecase(locale) }

/** How [word] is written in the middle of a sentence: «oggi», «sabato 26», «12 gennaio», «12 gennaio 2028». */
fun Words.day(word: DayWord): String = when (word) {
    DayWord.Today -> today
    DayWord.Tomorrow -> tomorrow
    DayWord.Yesterday -> yesterday
    is DayWord.Weekday -> "${word.day.dayOfWeek.getDisplayName(TextStyle.FULL, locale)} ${word.day.dayOfMonth}"
    is DayWord.Date -> DateTimeFormatter.ofPattern(if (word.year) "d MMMM y" else "d MMMM", locale).format(word.day)
}

/** The same with the short names of the days and of the months, where a line has no room for the others: «mer 30», «6 gen». */
fun Words.dayShort(word: DayWord): String = when (word) {
    is DayWord.Weekday -> "${word.day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)} ${word.day.dayOfMonth}"
    is DayWord.Date -> DateTimeFormatter.ofPattern(if (word.year) "d MMM y" else "d MMM", locale).format(word.day)
    else -> day(word)
}

/**
 * The day of a new event, where it begins a sentence: as that of an event found ([dayWord]), always with the name of the day, after
 * «Oggi» and «Domani» and before a date. «Martedì 29», «Domani, lunedì 28», «Martedì 12 gennaio», «Venerdì 3 dicembre 2027».
 */
fun Words.planned(date: LocalDate, today: LocalDate): String = first(plannedPieces(date, today).joinToString(", "))

/** The same in the middle of a sentence, in the pieces that a line may break between: «domani», «lunedì 28»; «sabato 16 gennaio». */
fun Words.plannedPieces(date: LocalDate, today: LocalDate): List<String> = when (val word = dayWord(date, today)) {
    is DayWord.Weekday -> listOf(day(word))
    is DayWord.Date -> listOf("${date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)} ${day(word)}")
    else -> listOf(day(word), day(DayWord.Weekday(date)))
}

/** The day of a new event, whole, as it is read aloud: «domani, venerdì 1 gennaio», «martedì 29 dicembre», «Tuesday 29 December». */
fun Words.plannedAloud(date: LocalDate, today: LocalDate): String {
    val word = dayWord(date, today)
    val far = date.isAfter(today.plusMonths(6)) || date.isBefore(today.minusMonths(6))
    val whole = DateTimeFormatter.ofPattern(if (far) "EEEE d MMMM y" else "EEEE d MMMM", locale).format(date)
    return if (word == DayWord.Today || word == DayWord.Tomorrow || word == DayWord.Yesterday) "${day(word)}, $whole" else whole
}

/** The day as the title of what is on it: «Domani · giovedì 24 dicembre», «Lunedì 28 dicembre». */
fun Words.dayTitle(day: LocalDate, today: LocalDate): String {
    val word = dayWord(day, today)
    val far = day.isAfter(today.plusMonths(6)) || day.isBefore(today.minusMonths(6))
    val whole = DateTimeFormatter.ofPattern(if (far) "EEEE d MMMM y" else "EEEE d MMMM", locale).format(day)
    return first(if (word == DayWord.Today || word == DayWord.Tomorrow || word == DayWord.Yesterday) "${day(word)} · $whole" else whole)
}

/** An hour as the phone writes it: «16:30», or «4:30 PM». */
fun Words.hour(at: Long, zone: ZoneId): String {
    val time = Instant.ofEpochMilli(at).atZone(zone)
    return if (hours24) clock(time) else "${clock(time)} ${half(time)}"
}

/**
 * The hours as wide as any hour of a day may be, as the phone writes them, with digits all as wide («tnum»): «22:59», and with the
 * hours of 12 one of the morning and one of the evening, «10:59 AM» and «10:59 PM», since their halves are not as wide: in the
 * letters of myGlass «AM» is wider than «PM», and a column as wide as «10:59 PM» cut «10:00 AM». The column of the hours of a day
 * is as wide as the widest of them (HourRow, in the search).
 */
fun Words.widestHours(): List<String> =
    listOf(10, 22).map { hour(LocalDate.of(2026, 12, 28).atTime(it, 59).toInstant(ZoneOffset.UTC).toEpochMilli(), ZoneOffset.UTC) }.distinct()

/** From an hour to another of the same day: «16:30 – 17:15», «4:30 – 5:15 PM», «11:30 AM – 12:15 PM». A moment is its hour. */
fun Words.hours(begin: Long, end: Long, zone: ZoneId): String {
    if (end <= begin) return hour(begin, zone)
    val from = Instant.ofEpochMilli(begin).atZone(zone)
    val to = Instant.ofEpochMilli(end).atZone(zone)
    return when {
        hours24 -> "${clock(from)} – ${clock(to)}"
        (from.hour < 12) == (to.hour < 12) -> "${clock(from)} – ${clock(to)} ${half(to)}"
        else -> "${clock(from)} ${half(from)} – ${clock(to)} ${half(to)}"
    }
}

private fun Words.clock(time: ZonedDateTime): String =
    if (hours24) "%02d:%02d".format(Locale.ROOT, time.hour, time.minute) else "%d:%02d".format(Locale.ROOT, (time.hour + 11) % 12 + 1, time.minute)

private fun Words.half(time: ZonedDateTime): String = DateTimeFormatter.ofPattern("a", locale).format(time)

/**
 * When it is, in one piece or two: the day, and what is said of it, the hours. A card writes the second after a comma, and a row
 * after a dot, «Sabato 26 · 10:00 – 11:30». [withDay] false where the day is said over them already, as the title of a day: there
 * what goes on is only until when, «Fino alle 10:45», since «fino» says it goes on already, and at 200% «Adesso,» was left alone on
 * a line of the card; elsewhere «Adesso, fino alle 10:45». The hours alone are written from the left ([fromTheLeft]); after the day
 * they go as its words do. [short] for where those have no room: the days by their short names ([dayShort]), «Fino a mer 30».
 */
fun Words.pieces(said: Said, zone: ZoneId, withDay: Boolean = true, short: Boolean = false): List<String> = when (said) {
    is Said.Now -> untilHour.format(hour(said.end, zone)).let { if (withDay) listOf(first(now), it) else listOf(first(it)) }
    is Said.AllDay -> if (withDay) listOf(first(day(said.day, short)), allDay) else listOf(first(allDay))
    is Said.Hours -> hours(said.begin, said.end, zone).let { if (withDay) listOf(first(day(said.day, short)), it) else listOf(fromTheLeft(it)) }
    is Said.From -> fromHour.format(hour(said.begin, zone)).let { if (withDay) listOf(first(day(said.day, short)), it) else listOf(first(it)) }
    is Said.Days -> listOf(first(days.format(shortFirst(said.first, said.last, short), day(said.last, short))))
    is Said.Until -> listOf(first(untilDay.format(day(said.last, short))))
}

private fun Words.day(word: DayWord, short: Boolean): String = if (short) dayShort(word) else day(word)

/** Of two dates of the same month the first is its number: «2 – 6 gennaio». */
private fun Words.shortFirst(first: DayWord, last: DayWord, short: Boolean): String =
    if (first is DayWord.Date && last is DayWord.Date && first.day.month == last.day.month && first.day.year == last.day.year) "${first.day.dayOfMonth}" else day(first, short)

/** As it is read aloud: «Domani, dalle 20:30 alle 23:00», «Domani, 12:00». */
fun Words.spoken(said: Said, zone: ZoneId, withDay: Boolean = true): String = when (said) {
    is Said.Hours -> {
        val hours = if (said.end > said.begin) hoursSpoken.format(hour(said.begin, zone), hour(said.end, zone)) else hour(said.begin, zone)
        if (withDay) "${first(day(said.day))}, $hours" else first(hours)
    }
    else -> pieces(said, zone, withDay).joinToString(", ")
}

/**
 * [hours] as they are written alone on a line that may be laid out from the right: from the left, kept apart from what is around
 * them. With no letter to say which way the line is read they would be read backwards there, «13:00 – 12:30». Not after the day:
 * there they read as its words do, and kept apart from them the comma of the day would go to its other side, «,Tomorrow»
 * (events-themes-right-to-left-card.png, 28 December 2026). The marks are not seen, and are not in what is read aloud.
 */
internal fun fromTheLeft(hours: String): String = "\u2066$hours\u2069"

/** How often it repeats, as its calendar says it: «ogni settimana», and every so many, «ogni 2 settimane». Null for one that doesn't. */
fun Words.often(event: Event): String? {
    val kind = event.every ?: return null
    return everyTimes[kind]?.takeIf { event.times > 1 }?.format(locale, event.times) ?: every[kind]
}

/** What is said under it beside the place: how often it repeats, «Ogni settimana · Circolo Tennis Lame», or the place alone. */
fun Words.place(event: Event): String? = placePieces(event).takeIf { it.isNotEmpty() }?.joinToString(" · ")

/**
 * The same in its pieces, how often and where, for where letters are large and they take two lines: with a dot only between two
 * on the same one, and never at the end of a line, «Ogni settimana ·» (Pieces, in the search).
 */
fun Words.placePieces(event: Event): List<String> = listOfNotNull(often(event)?.let(::first), event.place)
