package io.github.sirionero.myglass.search

/**
 * Something that can be found: by its name, by the [others] it has (in English, on a phone that speaks another
 * language), and by the [common] words for what it does, as "music" for a player. For what is [inside] something
 * else, as a chat is in an app, the name of that helps: "mum whatsapp".
 */
class Named<out T>(val it: T, name: String, others: List<String> = emptyList(), internal val common: List<Name> = emptyList(), inside: String? = null) {
    internal val name = Name(name)
    internal val others = others.map(::Name)

    /** In every language that is known. */
    internal val names = listOf(this.name) + this.others
    internal val inside = inside?.let(::Name)
}

private class Hit<T>(val it: T, val rank: Int, val weight: Double, val fit: Fit, val length: Int)

/**
 * Those that [wanted] finds, the best first. Among those found as well as each other, first the ones with more
 * [weight], as an app that is opened more; then shorter names, and then as they were. When nothing else is found a
 * letter may be wrong, if it is a search that is [forgiving].
 */
fun <T> List<Named<T>>.find(wanted: Wanted, forgiving: Boolean = true, weight: (T) -> Double = { 0.0 }): List<T> {
    if (wanted.isEmpty) return emptyList()
    var hits = mapNotNull { one -> one.fit(wanted)?.let { (rank, fit) -> Hit(one.it, rank, weight(one.it), fit, one.name.words.length) } }
    if (hits.isEmpty() && forgiving) {
        hits = mapNotNull { one ->
            val fit = one.name.find(wanted, forgiving = true) ?: one.others.firstNotNullOfOrNull { it.find(wanted, forgiving = true) }
            fit?.let { Hit(one.it, it.rank, weight(one.it), it, one.name.words.length) }
        }
    }
    return hits.sortedWith(compareBy<Hit<T>> { it.rank }.thenByDescending { it.weight }.thenBy { it.fit }.thenBy { it.length }).map { it.it }
}

/** After its own name, and before a name with a mistake. */
private const val OTHER = 4
private const val COMMON = 5

private fun <T> Named<T>.fit(wanted: Wanted): Pair<Int, Fit>? {
    name.find(wanted)?.let { return it.rank to it }
    others.firstNotNullOfOrNull { it.find(wanted) }?.let { return OTHER to it }
    if (inside != null && wanted.words.size > 1) {
        val (here, rest) = wanted.starts.partition { it in name.words }
        if (here.isNotEmpty() && rest.all { it in inside.words }) return OTHER to Fit.Word
    }
    // Of a word that says what it does, its start: but two letters, that are the start of too many, only as in "tv".
    val enough = if (wanted.whole.length < 3) Fit.Whole else Fit.Word
    return common.mapNotNull { it.find(wanted) }.minOrNull()?.takeIf { it <= enough }?.let { COMMON to it }
}
