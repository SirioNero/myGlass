package io.github.sirionero.myglass.search

import java.util.Locale

/*
 * The people of a house, as its source says them (docs/SOURCES.md, "People"): when a name that is typed is one of theirs, and
 * what the arrow beside one opens. That is the only thing that myGlass opens outside the source, and it makes it of two numbers
 * and the name: nothing that the source writes can become something else to open.
 */

/** Fewer letters than these, which are not a whole name, are the start of too many: as for a room. */
private const val LEAST = 3

/**
 * The people of [things] whose name is what is typed, or starts so, or of whose name each word typed starts a word: the best
 * first, and then as the source has them. Never by a mistake, nor by the little words.
 */
internal fun List<Thing>.people(wanted: Wanted): List<Thing> {
    val telling = wanted.telling
    if (telling.isEmpty || telling.little) return emptyList()
    return filter { it.kind == ThingKind.Person }
        .mapNotNull { one -> Name(one.title).starts(telling, sure = true)?.let { fit -> one to fit } }
        .filter { (_, fit) -> fit == Fit.Whole || telling.whole.length >= LEAST }
        .sortedBy { it.second }
        .map { it.first }
}

/** The action that shows a place, and the one that asks for the way there, as Android calls them. */
internal const val SHOW = "android.intent.action.VIEW"
internal const val NAVIGATE = "android.intent.action.NAVIGATE"

/** What the arrow of somebody opens: an intent with this [action] and this [address], to this [app] if one is chosen. */
internal data class Way(val action: String, val address: String, val app: String?)

/** What the maps of the phone take, as Android says it. */
internal interface Maps {
    /** The app that opens a place without asking with which: null if there is none, or Android asks. */
    val first: String?

    /** Whether there is any app that opens a place. */
    val any: Boolean

    /** Whether [app] takes an intent with this [action] and this [address]. */
    fun takes(app: String, action: String, address: String): Boolean
}

/**
 * What the arrow of somebody who is at [position] opens, with their [name]: the way there, if the map that opens places by
 * itself gives it, or else that place on whatever map there is. Null when the phone has none.
 *
 * The way is asked as the maps of GrapheneOS take it, read in their code: `google.navigation:` with the place, as Vela Maps and
 * OsmAnd do; or the action to navigate with `geo:`, as Organic Maps does. All of them, and CoMaps, show a place of `geo:` with a
 * name beside it. A map that takes neither of the first two shows the place, and the way is one touch away there.
 */
internal fun wayTo(position: Position, name: String, maps: Maps): Way? {
    val at = "%.6f,%.6f".format(Locale.ROOT, position.lat, position.lon)
    val app = maps.first
    if (app != null) {
        val road = "google.navigation:q=$at"
        if (maps.takes(app, SHOW, road)) return Way(SHOW, road, app)
        val place = "geo:$at"
        if (maps.takes(app, NAVIGATE, place)) return Way(NAVIGATE, place, app)
    }
    if (!maps.any) return null
    return Way(SHOW, "geo:$at?q=$at(${geoLabel(name)})", app)
}

/**
 * The [way] to somebody, and the name of the [app] that opens it, with the place and the name that it was made of ([from],
 * [name]). What Android says of the maps comes when it comes, and meanwhile the person may have moved: the way [leadsTo] only
 * the place where they are still, with that name. When the source heard it last is no part of the place.
 */
internal class WayFrom(private val from: Position, private val name: String, val way: Way, val app: String?) {
    fun leadsTo(position: Position?, name: String): Boolean =
        position != null && position.lat == from.lat && position.lon == from.lon && name == this.name
}

/**
 * A name, as it may stand in a `geo:` address: whatever is not a plain letter, a digit or one of a few signs is written by its
 * bytes. So a bracket or a space in a name does not end it, nor does anything in it become part of the address.
 */
internal fun geoLabel(name: String): String = buildString {
    for (byte in name.toByteArray(Charsets.UTF_8)) {
        val c = byte.toInt() and 0xFF
        if (c in 'a'.code..'z'.code || c in 'A'.code..'Z'.code || c in '0'.code..'9'.code || c == '-'.code || c == '_'.code || c == '.'.code || c == '~'.code) {
            append(c.toChar())
        } else {
            append('%').append("0123456789ABCDEF"[c shr 4]).append("0123456789ABCDEF"[c and 15])
        }
    }
}

/** A minute, an hour and a day, in milliseconds. */
private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE
private const val DAY = 24 * HOUR

/** What a while is counted in, on a row. */
internal enum class Span { Minutes, Hours, Days }

/** So long, as a row says it: [count] of its [span]. */
internal data class Lapse(val span: Span, val count: Int)

/** So long, [ms], as a row says it: in minutes under an hour (one at the least), in hours under a day, and then in days. */
internal fun lapseOf(ms: Long): Lapse = when {
    ms < HOUR -> Lapse(Span.Minutes, (ms / MINUTE).toInt().coerceAtLeast(1))
    ms < DAY -> Lapse(Span.Hours, (ms / HOUR).toInt())
    else -> Lapse(Span.Days, (ms / DAY).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
}

/** Where somebody of the house is, as their row says it. */
internal sealed interface Whereabouts {
    /** The source does not say where the people are: its switch for that is off. Then a row has only their name. */
    data object Untold : Whereabouts

    /** It says, and does not know it of this one. */
    data object Unknown : Whereabouts

    /**
     * At [home], or out: in the place that the source has a name for, [zone], if it is one. For so long, [since], if the source
     * says since when; and its last word on where they are was so long ago, [heard], once that is more than an hour.
     */
    data class At(val home: Boolean, val zone: String?, val since: Lapse?, val heard: Lapse?) : Whereabouts
}

/** Where this person is, as their row says it [now], from a source that [told] where the people are, or not. */
internal fun Thing.whereabouts(told: Boolean, now: Long): Whereabouts {
    if (!told) return Whereabouts.Untold
    val home = when (how) {
        How.Home -> true
        How.Away -> false
        else -> return Whereabouts.Unknown
    }
    val heard = position?.at?.let { now - it }?.takeIf { it > HOUR }
    return Whereabouts.At(home, value.takeUnless { home }, since?.let { lapseOf((now - it).coerceAtLeast(0)) }, heard?.let(::lapseOf))
}

/** Where the arrow of this person leads: only where the source has said where they are, and that it says it. */
internal fun Thing.arrow(told: Boolean): Position? = position?.takeIf { told && kind == ThingKind.Person }

/**
 * The contact that is this person: the only one of [contacts] whose name has all the words of [name], as "Giulia Rossi" has
 * "Giulia". With two, or none, nobody: the face or the card of somebody else would be worse than none. [words] gives the words
 * of a contact as they are compared ([wordsOf]).
 */
internal fun <T> theOnly(name: String, contacts: List<T>, words: (T) -> String): T? {
    val wanted = wordsOf(name).split(' ').filter { it.isNotEmpty() }.distinct().ifEmpty { return null }
    var found: T? = null
    for (one in contacts) {
        val all = words(one) + " "
        if (wanted.any { !all.contains(" $it ") }) continue
        if (found != null) return null
        found = one
    }
    return found
}
