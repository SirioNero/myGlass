package io.github.sirionero.myglass.search

/*
 * The rows that write what is typed somewhere else: a new event in the calendar app of the phone, a note. They are made of the words
 * alone, as the row of the web is (Search.last), and what is typed leaves only with a touch on one of them, which says where it goes:
 * "Go" never opens them. Pure, with tests (WritesTest).
 */

/**
 * Whether a row that writes what is [typed] somewhere may be under what is found [now], in the same frame as the letter: only for two
 * words at least, and never where an app, a sum or a timer or an alarm is at the top. Who looks for an app, works something out, or
 * sets a clock, sees no row more.
 */
fun writes(typed: String, now: List<Section<*>>): Boolean =
    words(typed) >= 2 && now.none { (it.group == Group.Apps || it.group == Group.Sums || it.group == Group.Clock) && it.rows.isNotEmpty() }

/** How many words there are in [typed], whatever is between them: no more than two are counted. */
private fun words(typed: String): Int {
    var words = 0
    var apart = true
    for (c in typed) {
        if (c.isWhitespace()) {
            apart = true
        } else if (apart) {
            if (++words == 2) return words
            apart = false
        }
    }
    return words
}
