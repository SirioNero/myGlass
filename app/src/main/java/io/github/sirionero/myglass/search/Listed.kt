package io.github.sirionero.myglass.search

/**
 * An app of F-Droid, from the list that tools/fdroid/make_list.py makes: its package, its name, and what it is in a
 * line. It is at [place] in the list, which has first the apps that more people know.
 */
class Listed(val id: String, val name: String, val about: String, val place: Int, internal val words: String)

/**
 * Reads the list, in Italian where it can be and [italian] is wanted. An app is found by its name in both languages
 * and by its categories, as "weather". Those that need an Android after [android] are left out.
 */
fun readListed(lines: Sequence<String>, italian: Boolean, android: Int): List<Named<Listed>> {
    val rows = lines.iterator()
    if (!rows.hasNext() || !rows.next().startsWith("F-Droid\t")) return emptyList()
    val kinds = ArrayList<List<String>>()
    while (rows.hasNext()) kinds += rows.next().ifEmpty { break }.split('\t')
    return buildList(6000) {
        while (rows.hasNext()) {
            val fields = rows.next().split('\t')
            fun field(at: Int) = fields.getOrNull(at).orEmpty()
            val names = listOf(field(1), field(2)).filter { it.isNotEmpty() }
            if (names.isEmpty() || (field(6).toIntOrNull() ?: 0) > android) continue
            val name = if (italian) names.last() else names.first()
            val about = if (italian) field(4).ifEmpty { field(3) } else field(3)
            val of = field(5).split(',').mapNotNull { it.toIntOrNull() }.flatMap { kinds.getOrNull(it).orEmpty() }
            add(Named(Listed(field(0), name, about, size, wordsOf(field(3) + " " + field(4))), name, names - name, of))
        }
    }
}

/**
 * The first [most] apps to download that [wanted] finds, without those that are [here]: by their name or their kind,
 * and then by what they say of themselves, as "podcast".
 */
fun List<Named<Listed>>.downloads(wanted: Wanted, most: Int, here: (String) -> Boolean): List<Listed> {
    if (wanted.whole.length < 3) return emptyList()
    val said = filter { one -> wanted.starts.all { it in one.it.words } && !here(one.it.id) }.map { it.it }
    // With a letter wrong only if nobody says it either.
    val named = find(wanted, forgiving = said.isEmpty()) { -it.place.toDouble() }.filterNot { here(it.id) }
    return (named + said).distinct().take(most)
}
