package io.github.sirionero.myglass.search

import androidx.compose.runtime.Immutable
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.ahead
import io.github.sirionero.myglass.events.byTime
import io.github.sirionero.myglass.events.from
import io.github.sirionero.myglass.events.until
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/*
 * The events found for some words (Group.Events), open and over. Open is what is not over: going on, or to come. Over is what has
 * ended. What is over never mixes with what is open: under the open ones it has a row of its own, which opens it under itself; and
 * where nothing is open the last that was over is the card, with the others under that row. Under the card of a new event the
 * first of those open is a row (underPlan). Which time of one that repeats is among each, how long ago one was over, and what is
 * under the title of the events: here, pure, with tests (EventsPastTest).
 */

/** The events of some words: those [open], by when they begin, and those [over], the last first. */
class Apart(val open: List<Event>, val over: List<Event>)

/**
 * These, open and over at [now] on the clock of the phone ([zone]). Of one that repeats, among those open the time that goes on or
 * the next one, and among those over only the last time that was: of a weekly training the next and the last, and not the fifty of
 * a year.
 */
fun List<Event>.apart(now: Long, zone: ZoneId): Apart {
    val (open, over) = partition { it.ahead(now, zone) }
    fun List<Event>.once(pick: List<Event>.() -> Event): List<Event> {
        val (repeating, single) = partition { it.repeats }
        return single + repeating.groupBy { it.series }.values.map { it.pick() }
    }
    return Apart(
        open.once { minBy { it.from(zone) } }.byTime(zone),
        over.once { maxBy { it.until(zone) } }.sortedWith(compareByDescending<Event> { it.until(zone) }.thenByDescending { it.from(zone) }),
    )
}

/** How long ago something was over, said beside «Passato» from a week on: before that its day says it («Ieri», «lunedì»). */
@Immutable
sealed interface Ago {
    val count: Int

    data class Weeks(override val count: Int) : Ago

    data class Months(override val count: Int) : Ago

    data class Years(override val count: Int) : Ago
}

/**
 * How long ago what was over on its [last] day is, [today]: nothing within a week; a week up to 13 days, then weeks up to 29; then
 * months of 30 days up to 364; then years of 365. One all day that ended yesterday is «Ieri», and no more.
 */
fun agoOf(last: LocalDate, today: LocalDate): Ago? {
    val days = ChronoUnit.DAYS.between(last, today)
    return when {
        days < 7 -> null
        days < 30 -> Ago.Weeks((days / 7).toInt())
        days < 365 -> Ago.Months((days / 30).toInt())
        else -> Ago.Years((days / 365).toInt())
    }
}

/** How many of those over are there when their row is opened, and how many more each time that somebody asks for more. */
internal const val PAST_FEW = 5
internal const val PAST_MORE = 50

/** One thing under the title of the events, from the top. */
@Immutable
sealed interface EventsPiece {
    /** The card, or a row. */
    data class Row(val found: Found) : EventsPiece

    /** The word that shows the open ones that are not there, with how many they are ([left]): «Mostra altri 18», as in every group. */
    data class More(val left: Int) : EventsPiece

    /**
     * The row of those over, with how many they are ([count]), [open] or not: closed «Mostra gli impegni passati», open «Impegni
     * passati»; where the card is the last of them ([others]), «Mostra gli altri impegni passati» and «Altri impegni passati».
     */
    data class Past(val count: Int, val open: Boolean, val others: Boolean) : EventsPiece

    /** The word that shows more of those over, with how many of them are not there ([left]). */
    data class MorePast(val left: Int) : EventsPiece

    /** Under the last of those open, once all are there: how many more the calendar has, which the search does not give ([left]). */
    data class Beyond(val left: Int) : EventsPiece
}

/**
 * What the row of those over says, the words of the person who asked for it: closed it shows them, open it names them; under a card
 * that is over, the others ([others]).
 */
enum class PastWords { Show, ShowOthers, Named, NamedOthers }

internal fun pastWords(open: Boolean, others: Boolean): PastWords = when {
    open && others -> PastWords.NamedOthers
    open -> PastWords.Named
    others -> PastWords.ShowOthers
    else -> PastWords.Show
}

/** What a row of the events is when somebody touches it, for [Arrivals]: under the title of the events there is one of each. */
internal val EventsPiece.Past.arrival: Any get() = Group.Events to "past"
internal val EventsPiece.MorePast.arrival: Any get() = Group.Events to "more past"

/**
 * Whether those over among these [rows] of the events are under a row of their own: where some are over, and not under the title of a
 * day that was typed. There, as among those to come, the rows are as in every group: what is over is there only where nothing is to
 * come, as of today all that is over by now.
 */
internal fun folds(rows: List<Found>): Boolean = rows.any { it is Found.Event && !it.coming } && (rows.first() as? Found.Event)?.day == null

/**
 * What is under the title of the events found ([rows], those open first, then those over, as [Diary.find] gives them), from the top:
 * the card and the open ones, as many as [few] says unless somebody asked for [all], with the word that shows the others; then the
 * row of those over, at the end of the group, [open] or closed, and when it is open the first [past] of them, the last first, with the
 * word that shows more. Where nothing is open the card is the last that was over, and the row has the others, if there are any.
 * Where they don't [folds], what is shown is what [few] says, as in every group. Where the search gave the most that it gives and the
 * calendar has more ([left]), under the last of the open ones, once all of them are there, how many: so a full day doesn't look
 * like all of it.
 */
internal fun eventsPieces(rows: List<Found>, few: Int, all: Boolean, open: Boolean, past: Int, left: Int = 0): List<EventsPiece> = buildList {
    fun heads(those: List<Found>) {
        val some = if (all) those else those.take(few)
        some.mapTo(this) { EventsPiece.Row(it) }
        if (some.size < those.size) add(EventsPiece.More(those.size - some.size)) else if (left > 0) add(EventsPiece.Beyond(left))
    }
    if (!folds(rows)) return@buildList heads(rows)
    val (over, going) = rows.partition { it is Found.Event && !it.coming }
    val (first, under) = if (going.isEmpty()) listOf(over.first()) to over.drop(1) else going to over
    heads(first)
    if (under.isEmpty()) return@buildList
    add(EventsPiece.Past(under.size, open, others = going.isEmpty()))
    if (!open) return@buildList
    val some = under.take(past.coerceAtLeast(PAST_FEW))
    some.mapTo(this) { EventsPiece.Row(it) }
    if (some.size < under.size) add(EventsPiece.MorePast(under.size - some.size))
}

/**
 * These answers as their events are drawn under the card of a new event (Group.Plan), which is over them: there the first of those
 * found that is to come is a row, as tall as the others, or it would be a second card with the same large day right under the
 * first. The card of the last that was over, where nothing is to come, stays a card; and without the card of a new event all is as
 * it was. Decided with the rows, where that card comes or goes: the first event has the words and the place of a row from the
 * first frame, under the same key.
 */
internal fun Answers<Found>.underPlan(): Answers<Found> {
    if (all.none { it.group == Group.Plan }) return this
    fun Section<Found>.rowed(): Section<Found> {
        if (group != Group.Events || rows.none { it is Found.Event && it.card && it.coming }) return this
        return Section(group, rows.map { if (it is Found.Event && it.card && it.coming) it.copy(card = false) else it }, left, later)
    }
    return Answers(first.map { it.rowed() }, late.map { it.rowed() })
}

/** How many of those over a row shows after one more touch on the word that shows more: all of them, if not too many at a time. */
internal fun morePast(past: Int): Int = past.coerceAtLeast(PAST_FEW) + PAST_MORE

/** The row of those over as a search alone left it, open with so many of them shown: what comes back with the search (Left). */
internal data class Fold(val shown: Int)

/** Each thing under the title of the events, by a key of its own, from the top: see [arrivals]. A row by its own [key]. */
internal fun List<EventsPiece>.arrivals(key: (Found) -> Any): List<Any> = map { piece ->
    when (piece) {
        is EventsPiece.Row -> key(piece.found)
        is EventsPiece.More -> Group.Events
        is EventsPiece.Past -> piece.arrival
        is EventsPiece.MorePast -> piece.arrival
        is EventsPiece.Beyond -> Group.Events to "beyond"
    }
}
