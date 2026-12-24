package io.github.sirionero.myglass.search

/**
 * An app of F-Droid, from the list that tools/fdroid/make_list.py makes: its package, its name, and what it is in a
 * line, with the [words] of that in both languages.
 */
class Listed(val id: String, val name: String, val about: String, internal val words: String)

/**
 * Reads the list, in Italian where it can be and [italian] is wanted: first the apps that more people know. An app is
 * found by its name in both languages and by its categories, as "weather". Those that need an Android after [android]
 * are left out.
 */
fun readListed(lines: Sequence<String>, italian: Boolean, android: Int): List<Named<Listed>> {
    val rows = lines.iterator()
    if (!rows.hasNext() || !rows.next().startsWith("F-Droid\t")) return emptyList()
    val kinds = ArrayList<List<Name>>()
    while (rows.hasNext()) kinds += rows.next().ifEmpty { break }.split('\t').map(::Name)
    return buildList(6000) {
        while (rows.hasNext()) {
            val fields = rows.next().split('\t')
            fun field(at: Int) = fields.getOrNull(at).orEmpty()
            val names = listOf(field(1), field(2)).filter { it.isNotEmpty() }
            if (names.isEmpty() || (field(6).toIntOrNull() ?: 0) > android) continue
            val name = if (italian) names.last() else names.first()
            val about = if (italian) field(4).ifEmpty { field(3) } else field(3)
            val of = field(5).split(',').mapNotNull { it.toIntOrNull() }.flatMap { kinds.getOrNull(it).orEmpty() }
            add(Named(Listed(field(0), name, about, wordsOf(field(3) + " " + field(4))), name, names - name, of))
        }
    }
}

/**
 * The first [most] apps to download that [wanted] finds, without those that are [here]: by their name, by their kind,
 * and then by what they say of themselves, as "podcast". Those found as well as each other stay as they are in the list.
 *
 * Something in thousands of names always looks like what was typed, so here nothing is guessed as it is for the apps
 * of the phone: nothing at all is better than any app. All the words have to be in the same app, and a mistake is
 * looked for only when they are in none.
 */
fun List<Named<Listed>>.downloads(wanted: Wanted, most: Int, here: (String) -> Boolean): List<Listed> {
    if (wanted.whole.length < 3) return emptyList()
    val found = filter { !here(it.it.id) }.mapNotNull { one -> one.rank(wanted)?.let { it to one.it } }.sortedBy { it.first }
        .ifEmpty { filter { it.nearly(wanted) && !here(it.it.id) }.map { 0 to it.it } }
    return found.take(most).map { it.second }
}

/** How well [wanted] is found in this app, from 0, or null if it is not. */
private fun Named<Listed>.rank(wanted: Wanted): Int? {
    val fit = name.starts(wanted)
    val other = others.firstNotNullOfOrNull { it.starts(wanted) }
    return when {
        fit == Fit.Whole || other == Fit.Whole -> 0
        fit != null -> 1
        other != null -> 2
        common.any { it.starts(wanted) != null } -> 3
        wanted.missing(this).isEmpty() -> 4
        else -> null
    }
}

/**
 * The words that are nowhere in what is said of [app]. There a word has to be whole, or "rosa" finds a rosary; but the
 * last one may still be on its way, if there is enough of it to tell.
 */
private fun Wanted.missing(app: Named<Listed>): List<String> = starts.filterIndexed { i, start ->
    val whole = i < starts.lastIndex || start.length <= 4
    !hasWord(app.it.words, start, whole) && app.names.none { it.has(start, whole) } && app.common.none { it.has(start, whole) }
}

/** Whether only one word of [wanted] is not in this app, and it is one of its name but for a mistake. */
private fun Named<Listed>.nearly(wanted: Wanted): Boolean {
    val wrong = wanted.missing(this).singleOrNull() ?: return false
    return names.any { it.nearly(wrong.trim(), FORGIVING) }
}

/** From how many letters one of them may be wrong. */
private const val FORGIVING = 5
