package io.github.sirionero.myglass.search

import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What is found, by what it is: in this order on the screen. A new event is over the events found: who writes a day and an hour wants
 * to write it down, and what the calendar has already is right under its card. Under the events found, with the card of one, two rows,
 * «Mostra altri» and the row of those over, it ended down by the keyboard. A timer or an alarm ([Clock]) is first after a sum, and in
 * the same frame as the letter: "Go" sees it before the apps, and opens nothing.
 */
enum class Group { Sums, Clock, Apps, Actions, Chats, Pages, People, Plan, Events, House, Music, Sms, Notices, Files, Listen, Watch, Downloads, Web, Stores, Jot, FromWeb }

/** The rows that look for the words inside the music and video apps that are on: made of the words alone, as the web, and found by none. */
internal val INSIDE = setOf(Group.Listen, Group.Watch)

/**
 * The rows of a [group], the best first. A source that is not there yet has none, and what it finds [later], once it is: nobody
 * waits for that. See [onceThere]. How many more it found that are not among its rows at all, [left] out by the most that it gives:
 * of the events, those beyond the sixty (MOST_EVENTS), which the group says under the last of them.
 */
class Section<out T>(val group: Group, val rows: List<T>, val left: Int = 0, val later: (suspend () -> List<T>)? = null)

/**
 * What arrived goes under what is there already, in the order of the groups: nothing that somebody may be about to
 * touch moves. A group is there once, and never empty.
 */
fun <T> List<Section<T>>.then(arrived: List<Section<T>>): List<Section<T>> =
    this + arrived.filter { one -> one.rows.isNotEmpty() && none { it.group == one.group } }.sortedBy { it.group }

/** How many rows of a group are there before somebody asks for the others. */
private const val FEW = 3

/** What somebody else wrote to the person. There is always some of it with a word: beside anything else it is not to fill the screen. */
internal val MESSAGES = setOf(Group.Sms, Group.Notices)
private const val FEW_MESSAGES = 2

/**
 * How many rows [of] a group are there before somebody asks for the others, with these groups on the screen from the top down,
 * of which the first came [together].
 * What the phone has comes before what could be installed: under something that it has found itself, an app or a page or a
 * file, there is one app to download, and there are three only where nothing like that is: the rows that look inside the music
 * and video apps, and the card of a new event, have found nothing. A group that came in late, under them, doesn't count: with fewer rows here it would move,
 * maybe under a finger. Of the web there is the browser of the phone, and the others are for who asks for them; of the apps of
 * videos, one. Of the events, which are [coming] first, what is [over] never mixes with them: it is under a row of its own, and
 * where nothing is to come the last of it is the card, alone over that row (Past.kt). Under the title of a day, which has no such
 * row, what is over is there only where nothing is to come.
 */
fun List<Group>.few(of: Group, together: Int = size, coming: Int = 0, over: Boolean = false): Int = when (of) {
    Group.Downloads -> if (takeWhile { it != of }.any { it < of && it !in INSIDE && it != Group.Plan }) 1 else FEW
    Group.Web, Group.Watch -> 1
    in MESSAGES -> if (first() != of || take(together).any { it != of }) FEW_MESSAGES else FEW
    Group.Events -> if (coming > 0) minOf(coming, FEW) else if (over) 1 else FEW
    else -> FEW
}

/**
 * What the slow sources have found until now. The [first] of it was shown all together, with the rows that are always
 * there; the rest came [late], when that was on the screen already.
 */
class Answers<out T>(val first: List<Section<T>>, val late: List<Section<T>> = emptyList()) {
    val all: List<Section<T>> get() = first + late

    /**
     * What "Go" opens the best of. Nobody waits for the things of a house, which another app has to send, nor for a source that was
     * not there: when they come under the rest, what was marked for that key stays so, or it would open something else than a
     * moment before.
     */
    val waited: List<Section<T>> get() = first + late.filter { it.group != Group.House && it.later == null }
}

/** What arrives now is late, and goes under what was late before it. */
fun <T> Answers<T>.then(arrived: List<Section<T>>): Answers<T> =
    Answers(first, late.then(arrived.filter { one -> first.none { it.group == one.group } }))

/** What arrives while nobody sees the rows moves nothing under a finger: it goes where it belongs, as what came in time. */
fun <T> Answers<T>.among(arrived: List<Section<T>>): Answers<T> =
    Answers(first.then(arrived.filter { one -> late.none { it.group == one.group } }).sortedBy { it.group }, late)

/** What is left of it when nobody looks any more in the places that are [off]: their rows go at once, and not with the next letter. */
fun <T> Answers<T>.without(off: Set<Group>): Answers<T> =
    if (off.isEmpty()) this else Answers(first.filter { it.group !in off }, late.filter { it.group !in off })

/**
 * What the slow sources found for the words before, until they answer for these, with the rows that are made of the words alone as
 * they are now ([last], as the web): one of the groups that were [made] so and is not there any more goes with the letter that took it
 * away, and does not wait for the slow sources. What they found stays as it was.
 */
fun <T> Answers<T>.ofNow(last: List<Section<T>>, made: Set<Group>): Answers<T> {
    fun now(old: Section<T>) = last.firstOrNull { it.group == old.group } ?: old.takeIf { it.group !in made }
    return Answers(first.mapNotNull(::now), late.mapNotNull(::now))
}

/** What is on the pane, one thing under the other. */
sealed interface Piece<out T> {
    class Rows<out T>(val section: Section<T>) : Piece<T>

    /** The places where the search does not look yet, and could; and after them the music apps, where they are offered ([players]). */
    class Offers(val groups: List<Group>, val players: Boolean = false) : Piece<Nothing>
}

/**
 * All that is on the pane, from its top: what there is [now], in the same frame as the letter, what the slow sources
 * [found] in time, with the rows made of the words alone, what is offered at the end of it, and after that the music apps where
 * they are offered ([players]), and only then what came [late], in the order it came. So nothing that is on the screen moves,
 * however long a source takes to answer.
 */
fun <T> pieces(
    now: List<Section<T>>,
    found: Answers<T>,
    offers: List<Group>,
    late: List<Piece<T>> = found.late.map { Piece.Rows(it) },
    players: Boolean = false,
): List<Piece<T>> = buildList {
    for (section in now + found.first) add(Piece.Rows(section))
    if (offers.isNotEmpty() || players) add(Piece.Offers(offers, players))
    addAll(late)
}

/**
 * Whether the row of the web is over what is [at] this place of the pane, with its title: which it has where it is not the
 * first there. What is offered under it is then as far from it as a group, or it would look like more of the web.
 */
fun <T> List<Piece<T>>.underTitledWeb(at: Int): Boolean = (1 until at.coerceAtMost(size)).any { (this[it] as? Piece.Rows)?.section?.group == Group.Web }

/**
 * All that is on the pane, from its top, each by a key of its own, for [Arrivals]: a row is where it is among all of these, so that
 * one that something over it pushed down, or let come up, has moved. The rows of a group that it [shows], by their [key], each with
 * what is [under] it (the songs that a music app found, under its row: as they come, all that is under them goes down), and under
 * them the word that shows the others, where there are others: those behind it are on no screen, and one that comes or goes there
 * moves nothing, nor does the word that comes under the rows that were there; and what is offered. A group that says itself what it
 * shows, with a row of its own that opens more under it, has its [own] keys.
 */
fun <T> List<Piece<T>>.arrivals(
    key: (T) -> Any,
    shows: (Section<T>) -> Int,
    own: (Section<T>) -> List<Any>? = { null },
    under: (T) -> List<Any> = { emptyList() },
): List<Any> =
    flatMap { piece ->
        when (piece) {
            // A group that says itself what it shows, as the events do with the row of those over (Past.kt).
            is Piece.Rows -> own(piece.section) ?: run {
                val rows = piece.section.rows
                val some = shows(piece.section).coerceIn(0, rows.size)
                rows.take(some).flatMap { listOf(key(it)) + under(it) } + listOfNotNull<Any>(piece.section.group.takeIf { some < rows.size })
            }
            is Piece.Offers -> piece.groups.map { "offer $it" } + listOfNotNull("offer players".takeIf { piece.players })
        }
    }

/** The places that are offered, in this order, and how many of them at the same time. */
private val OFFERED = listOf(Group.House, Group.People, Group.Jot, Group.Files, Group.Sms, Group.Notices, Group.Events)
private const val OFFERS = 2

/**
 * What is offered at the end of what was found for [typed], of what [may] still be: nothing before there are three letters. Who
 * asks for a day, or for what is to come ([whenIn]), is offered the events first. A place for notes is offered for three words at
 * least ([threeWords]): fewer are seldom one.
 */
fun offers(typed: String, may: (Group) -> Boolean): List<Group> {
    if (typed.trim().length < 3) return emptyList()
    val asked = if (whenIn(typed) != null) listOf(Group.Events) else emptyList()
    return (asked + OFFERED).distinct().filter { (it != Group.Jot || threeWords(typed)) && may(it) }.take(OFFERS)
}

/**
 * Whether the music apps are offered too, after the places that are [offered] for [typed]: last of all, so only where those leave
 * room, and they take it from none of them. And only where they [may] be: see the results.
 */
fun playersOffered(typed: String, offered: List<Group>, may: Boolean): Boolean = may && typed.trim().length >= 3 && offered.size < OFFERS

/**
 * The best of what was found, which "Go" opens and which is marked for that: the first row of all, by the order of the groups
 * and not by who came first. What is there [now] comes before what came [later], and when there is none it is not known until
 * [all] have answered: somebody of the address book may still be on the way, and the row of the web is there already. When
 * it is a row that ["Go" may not open][may] there is no best: whoever sees that one at the top is after it, and not after
 * what is under it. Of a group, the row that [lead]s it, its first where nothing else is said: of the events their card.
 */
fun <T : Any> firstOf(now: List<Section<T>>, later: List<Section<T>>, all: Boolean, lead: (List<T>) -> T? = { it.firstOrNull() }, may: (T) -> Boolean): T? {
    fun List<Section<T>>.first() = firstNotNullOfOrNull { section -> lead(section.rows) }
    return (now.first() ?: if (all) later.sortedBy { it.group }.first() else null)?.takeIf(may)
}

/**
 * "Go" on the keyboard, that has to [open] the best of what was found for the words that are [typed]: at once, or as soon
 * as it is known which one it is. The best for other words is not it: pressed right after a letter, it comes before what
 * that letter finds.
 */
class Go<T : Any>(private val typed: () -> String, private val open: (T) -> Unit) {
    private var best: T? = null

    /** The words that [best] was found for, and those that it was pressed for in vain. */
    private var known: String? = null
    private var waits: String? = null

    fun press() {
        val words = typed()
        if (words == known) best?.let(open) else waits = words
    }

    /** The best for these [words] is [one]; null if nothing was found, or if it is not [known] yet. */
    fun found(words: String, one: T?, known: Boolean) {
        best = one
        this.known = words.takeIf { known }
        val waited = waits == words
        // Another letter: what was pressed for those before it is for nothing.
        if (known || !waited) waits = null
        if (known && waited) one?.let(open)
    }

    /** Something else was opened, or the search was left: nothing is to open by itself any more. */
    fun stop() {
        waits = null
    }

    /** Nothing is looked for any more. */
    fun forget() {
        stop()
        best = null
        known = null
    }
}

/**
 * What [find] finds in a source that may not be there yet: null, as long as it is not. Then nothing is found, and whoever still
 * looks for the same has what it finds as soon as it [comes]. That is all that is asked again: not the other sources, nor this one
 * when it was there, or each time that something in it changes.
 */
suspend fun <T> onceThere(group: Group, comes: suspend () -> Unit, find: suspend () -> List<T>?): Section<T> {
    find()?.let { return Section(group, it) }
    return Section(group, emptyList()) {
        var found: List<T>? = null
        // It may have gone again before it was looked through.
        while (found == null) {
            comes()
            found = find()
        }
        found
    }
}

/** The slow sources are shown together: this is how long the first of them wait for the others, and for one whose long list is still to be read. */
private const val PATIENCE = 150L
private const val READING = 500L

/**
 * And for a place that somebody has just allowed for the words that are there, which is what they wait for: all that was found for
 * the same words stays meanwhile. The app that has it may still have to start, as the calendar of the phone, which counts all that
 * repeats in two years the first time that somebody asks: late, the day asked for would be under all the rest.
 */
private const val ALLOWED = 3_000L

/**
 * How long the slow sources are waited for: whether all of them have [read] their long lists, and if not whether one was just [allowed];
 * and as long as for that where the words are for the [house] and its source has still to be woken («accendi la luce», «dov'è Anna»).
 */
fun patience(read: Boolean, allowed: Boolean, house: Boolean = false): Long = if (house) ALLOWED else if (read) PATIENCE else if (allowed) ALLOWED else READING

/**
 * Asks the slow sources all at once, and shows what they found together with the [last] rows, which are always
 * there. Who has not answered within [patience] is not waited for: what it finds goes under the rest when it comes, or to
 * its place if the rows are not [seen] then. Each time [show] has all there is until then. One that fails has found nothing.
 *
 * Those that are asked [aside] may take as long as they like, or never answer: they are not waited for at all, neither with
 * patience nor to say that [all] have answered. Nor is one that says that it is not there yet, for what it finds
 * [later][Section.later].
 */
suspend fun <T> gather(
    asked: List<suspend () -> Section<T>>,
    last: List<Section<T>>,
    patience: Long,
    aside: List<suspend () -> Section<T>> = emptyList(),
    seen: () -> Boolean = { true },
    all: () -> Unit = {},
    show: (Answers<T>) -> Unit,
) = coroutineScope {
    fun ask(one: suspend () -> Section<T>) = async {
        try {
            one()
        } catch (_: Exception) {
            // Another letter was typed, and then nobody waits for this one; or it failed by itself.
            currentCoroutineContext().ensureActive()
            null
        }
    }
    val answers = (asked + aside).map(::ask)
    val waited = answers.take(asked.size)
    withTimeoutOrNull(patience) { waited.awaitAll() }
    val (early, late) = answers.partition { it.isCompleted }
    var shown = Answers(emptyList<Section<T>>().then(early.mapNotNull { it.await() } + last))
    show(shown)
    suspend fun add(answer: Deferred<Section<T>?>) {
        // Before what is shown is looked at: meanwhile another one may have come late too.
        val came = listOfNotNull(answer.await())
        val more = if (seen()) shown.then(came) else shown.among(came)
        if (more.all.size > shown.all.size) {
            shown = more
            show(shown)
        }
    }
    val coming = late.associateWith { answer -> launch { add(answer) } }
    for (answer in answers) launch {
        val one = answer.await()
        val later = one?.later ?: return@launch
        // It still says that nobody has waited for it: see [Answers.waited].
        add(ask { Section(one.group, later(), later = later) })
    }
    for (answer in waited) coming[answer]?.join()
    all()
}
