package io.github.sirionero.myglass.search

import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Reading
import io.github.sirionero.myglass.events.ahead
import io.github.sirionero.myglass.events.going
import io.github.sirionero.myglass.events.isOn
import io.github.sirionero.myglass.events.nextFirst
import io.github.sirionero.myglass.events.once
import io.github.sirionero.myglass.ui.laidOver
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/*
 * The events in the search (Group.Events): the words that ask for them by when they are, how they are found and in what order,
 * and what the arrow beside one with a place opens. Pure, with tests (SearchEventsTest). They are read from the calendar by
 * events/Calendar.kt, only while somebody looks for something (Planner.kt); what is typed never goes there.
 */

/**
 * The most events that the search gives, more than the rows of any other group: a day of somebody's calendar may have more than
 * twenty, and with one more those of the evening were missing, and nothing said so. They are shown three at first, and the others
 * for who asks for them.
 */
const val MOST_EVENTS = 60

/** When the events are that some words ask for. */
sealed interface When {
    /** Those that go on or are to come. */
    data object Coming : When

    /** Those of the day so many days [after] today: 0 is today. */
    data class In(val after: Int) : When

    /** Those of the next [day] of the week, today if it is that. */
    data class On(val day: DayOfWeek) : When
}

private val COMING = setOf("impegni", "appuntamenti", "agenda", "events", "appointments")

/** The days after today by their words, and the days of the week by their names: the same that write an event (Written.kt). */
internal val DAYS_AFTER = mapOf("oggi" to 0, "today" to 0, "domani" to 1, "tomorrow" to 1, "dopodomani" to 2, "day after tomorrow" to 2)

internal val WEEKDAYS = mapOf(
    "lunedi" to DayOfWeek.MONDAY, "martedi" to DayOfWeek.TUESDAY, "mercoledi" to DayOfWeek.WEDNESDAY, "giovedi" to DayOfWeek.THURSDAY,
    "venerdi" to DayOfWeek.FRIDAY, "sabato" to DayOfWeek.SATURDAY, "domenica" to DayOfWeek.SUNDAY,
    "monday" to DayOfWeek.MONDAY, "tuesday" to DayOfWeek.TUESDAY, "wednesday" to DayOfWeek.WEDNESDAY, "thursday" to DayOfWeek.THURSDAY,
    "friday" to DayOfWeek.FRIDAY, "saturday" to DayOfWeek.SATURDAY, "sunday" to DayOfWeek.SUNDAY,
)

/**
 * When the events are that [typed] asks for, if it is one of these words and nothing else, in Italian or in English, whatever the
 * language of the phone: "impegni", "appuntamenti" and "agenda" those to come; "oggi", "domani", "dopodomani" and the days of the
 * week those of that day. Null for anything else: it knows only these words, written whole, with or without accents and capitals.
 */
fun whenIn(typed: String): When? {
    val words = wordsOf(typed).trim().removePrefix("the ")
    if (words in COMING) return When.Coming
    DAYS_AFTER[words]?.let { return When.In(it) }
    return WEEKDAYS[words]?.let { When.On(it) }
}

/** The day that it says, from [today]; null for those to come. */
fun When.day(today: LocalDate): LocalDate? = when (this) {
    When.Coming -> null
    is When.In -> today.plusDays(after.toLong())
    is When.On -> today.with(TemporalAdjusters.nextOrSame(day))
}

/**
 * The events as they were read for the search, from a year ago to a year ahead, and what is over from further back, up to five years
 * ([io.github.sirionero.myglass.events.BACK]), with what each is found by: its title and its place.
 * Of a calendar that could not be read nothing is known, which is not that nothing is planned: a day typed then says nothing. Where
 * there is no calendar to read, neither is planned in one: that is what is said ([reading]).
 */
class Diary(val events: List<Event>, val reading: Reading = Reading.Read) {
    internal val named: List<Named<Event>> = events.map { Named(it, it.title.orEmpty(), listOfNotNull(it.place)) }

    /** Whether it says what [other] says: read as that was, with the same events, each as it was. */
    fun sameAs(other: Diary?): Boolean = other != null && reading == other.reading && events == other.events
}

/**
 * What a search for [typed] that finds no event says, under the [day] that it asks for, if it asks for one: that nothing is planned
 * then, where the calendar was read; where there is no calendar to read, that, under the day or among those to come, for whoever
 * asks for a time ([whenIn]). Nothing where it could not be read, which says nothing of any day, nor for other words.
 */
internal fun Diary.nothing(typed: String, day: LocalDate?): Found? = when (reading) {
    Reading.Read -> day?.let { Found.Free(it) }
    Reading.NoCalendar -> whenIn(typed)?.let { Found.NoCalendar(day) }
    Reading.Unread -> null
}

/** An [event] that was found, and whether it was [byPlace] alone: then its row says that place too. */
data class InDiary(val event: Event, val byPlace: Boolean)

/** The events [found] for some words ([finding]), and how many more of them the most that are given [left] out: they are only in the calendar. */
class Finding(val found: List<InDiary>, val left: Int)

/**
 * The events that are [wanted], at [now] on the clock of the phone ([zone]): by the words of their title or of their place, as
 * everything else is found ([find]), and never by what else is written in them; those open first, by date, at most [most] of them,
 * then all those over, the last first ([apart]): of one that repeats the next time and the last one. The words of [whenIn] ask for a
 * time instead: all those to come, or all those of a day ([isOn]), and today what goes on too: at one in the night the party of the
 * evening before. Of one that repeats there only one time ([once]), and in the order of [nextFirst]: what goes on and what comes, by
 * date, then what is over, the last first. At most [most].
 */
fun Diary.find(wanted: Wanted, now: Long, zone: ZoneId, most: Int): List<InDiary> = finding(wanted, now, zone, most).found

/**
 * The events that [find] gives, and how many it left out ([Finding.left]): of those open beyond the [most], where words ask, and of
 * all beyond them where a time does. Who looks for «impegni» with a full calendar, or for a day with more than sixty, is told so.
 */
fun Diary.finding(wanted: Wanted, now: Long, zone: ZoneId, most: Int): Finding {
    if (wanted.isEmpty) return Finding(emptyList(), left = 0)
    val today = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)
    val said = whenIn(wanted.typed)
    var left = 0
    val found = when (said) {
        null -> named.find(wanted).apart(now, zone).let { left = it.open.size - most; it.open.take(most) + it.over }
        When.Coming -> events.filter { it.ahead(now, zone) }
        else -> said.day(today)?.let { day -> events.filter { it.isOn(day, zone) || day == today && it.going(now, zone) } }.orEmpty()
    }
    val chosen = if (said == null) found else found.once(now, zone).nextFirst(now, zone).also { left = it.size - most }.take(most)
    val rows = chosen.map { one ->
        InDiary(one, byPlace = one.place != null && listOf(Named(one, one.title.orEmpty())).find(wanted).isEmpty() && said == null)
    }
    return Finding(rows, left.coerceAtLeast(0))
}

/** The day that [typed] asks for, if it asks for one, [today]: then its events are under its name, and their rows don't say it. */
fun dayAsked(typed: String, today: LocalDate): LocalDate? = whenIn(typed)?.day(today)

/** How much of the ink an event in the search has under a finger: the most that its line ever lies on. */
internal const val PRESSED = 0.14f

/**
 * What the line beside an event in the search is made to stand out from ([io.github.sirionero.myglass.events.line]): the [ink] under
 * a finger over the [glass] that it is read on. Under what Go opens there is less of the ink, and elsewhere none: there the line
 * stands out more. Against the glass alone, which is the tint without the wallpaper under it, it stood out by 2 to 1 on the first
 * card, and on the dark glasses. The widget says the ground that it has.
 */
internal fun lineGround(ink: Int, glass: Int): Int = laidOver(ink, PRESSED, glass)

/**
 * What the arrow beside an event with a [place] opens: that place on the map of the phone that opens places by itself, or on the
 * one that Android asks for; null where the phone has none. Only the words that its calendar wrote go, as words to look for in a
 * `geo:` address ([geoLabel]): nothing in them can become something else to open.
 */
internal fun placeWay(place: String, maps: Maps): Way? = if (maps.any) Way(SHOW, "geo:0,0?q=${geoLabel(place)}", maps.first) else null
