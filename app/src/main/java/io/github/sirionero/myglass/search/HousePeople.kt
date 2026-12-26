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
