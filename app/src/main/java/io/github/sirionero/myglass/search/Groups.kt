package io.github.sirionero.myglass.search

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What is found, by what it is: in this order on the screen. */
enum class Group { Sums, Apps, Actions, Chats, Pages, People, House, Music, Sms, Notices, Files, Downloads, Web, Stores, FromWeb }

/** The rows of a [group], the best first. */
class Section<out T>(val group: Group, val rows: List<T>)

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
 * file, there is one app to download, and there are three only where nothing like that is. A group that came in late, under
 * them, doesn't count: with fewer rows here it would move, maybe under a finger. Of the web there is the browser of the phone,
 * and the others are for who asks for them.
 */
fun List<Group>.few(of: Group, together: Int = size): Int = when (of) {
    Group.Downloads -> if (takeWhile { it != of }.any { it < of }) 1 else FEW
    Group.Web -> 1
    in MESSAGES -> if (first() != of || take(together).any { it != of }) FEW_MESSAGES else FEW
    else -> FEW
}

/**
 * What the slow sources have found until now. The [first] of it was shown all together, with the rows that are always
 * there; the rest came [late], when that was on the screen already.
 */
class Answers<out T>(val first: List<Section<T>>, val late: List<Section<T>> = emptyList()) {
    val all: List<Section<T>> get() = first + late

    /**
     * What "Go" opens the best of. Nobody waits for the things of a house, which another app has to send: when they come under
     * the rest, what was marked for that key stays so, or it would open something else than a moment before.
     */
    val waited: List<Section<T>> get() = first + late.filter { it.group != Group.House }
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

/** What is on the pane, one thing under the other. */
sealed interface Piece<out T> {
    class Rows<out T>(val section: Section<T>) : Piece<T>

    /** The places where the search does not look yet, and could. */
    class Offers(val groups: List<Group>) : Piece<Nothing>
}

/**
 * All that is on the pane, from its top: what there is [now], in the same frame as the letter, what the slow sources
 * [found] in time, what is offered at the end of it, and only then what came late, in the order it came. So nothing that is on
 * the screen moves, however long a source takes to answer.
 */
fun <T> pieces(now: List<Section<T>>, found: Answers<T>, offers: List<Group>): List<Piece<T>> = buildList {
    for (section in now + found.first) add(Piece.Rows(section))
    if (offers.isNotEmpty()) add(Piece.Offers(offers))
    for (section in found.late) add(Piece.Rows(section))
}

/** The places that are offered, in this order, and how many of them at the same time. */
private val OFFERED = listOf(Group.House, Group.People, Group.Files, Group.Sms, Group.Notices)
private const val OFFERS = 2

/** What is offered at the end of what was found for [typed], of what [may] still be: nothing before there are three letters. */
fun offers(typed: String, may: (Group) -> Boolean): List<Group> = if (typed.trim().length < 3) emptyList() else OFFERED.filter(may).take(OFFERS)

/**
 * The best of what was found, which "Go" opens and which is marked for that: the first row of all, by the order of the groups
 * and not by who came first. What is there [now] comes before what came [later], and when there is none it is not known until
 * [all] have answered: somebody of the address book may still be on the way, and the row of the web is there already. When
 * it is a row that ["Go" may not open][may] there is no best: whoever sees that one at the top is after it, and not after
 * what is under it.
 */
fun <T : Any> firstOf(now: List<Section<T>>, later: List<Section<T>>, all: Boolean, may: (T) -> Boolean): T? {
    fun List<Section<T>>.first() = firstNotNullOfOrNull { it.rows.firstOrNull() }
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
 * Asks the slow sources all at once, and shows what they found together with the [last] rows, which are always
 * there. Who has not answered within [patience] is not waited for: what it finds goes under the rest when it comes, or to
 * its place if the rows are not [seen] then. Each time [show] has all there is until then. One that fails has found nothing.
 *
 * Those that are asked [aside] may take as long as they like, or never answer: they are not waited for at all, neither with
 * patience nor to say that [all] have answered.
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
    val answers = (asked + aside).map { ask ->
        async {
            try {
                ask()
            } catch (_: Exception) {
                // Another letter was typed, and then nobody waits for this one; or it failed by itself.
                currentCoroutineContext().ensureActive()
                null
            }
        }
    }
    val waited = answers.take(asked.size)
    withTimeoutOrNull(patience) { waited.awaitAll() }
    val (early, late) = answers.partition { it.isCompleted }
    var shown = Answers(emptyList<Section<T>>().then(early.mapNotNull { it.await() } + last))
    show(shown)
    val coming = late.associateWith { answer ->
        launch {
            // Before what is shown is looked at: meanwhile another one may have come late too.
            val came = listOfNotNull(answer.await())
            val more = if (seen()) shown.then(came) else shown.among(came)
            if (more.all.size > shown.all.size) {
                shown = more
                show(shown)
            }
        }
    }
    for (answer in waited) coming[answer]?.join()
    all()
}
