package io.github.sirionero.myglass.search

/**
 * Something that can be found: by its name, by the [others] it has (in English, on a phone that speaks another
 * language), and by the [common] words for what it does, as "music" for a player. For what is [inside] something
 * else, as a chat is in an app, the name of that helps: "mum whatsapp". What it says [about] itself, in a line, helps when
 * more words are typed.
 */
class Named<out T>(
    val it: T,
    name: String,
    others: List<String> = emptyList(),
    internal val common: List<Name> = emptyList(),
    inside: String? = null,
    about: String = "",
) {
    internal val name = Name(name)
    internal val others = others.map(::Name)

    /** In every language that is known. */
    internal val names = listOf(this.name) + this.others
    internal val inside = inside?.let(::Name)
    internal val about = wordsOf(about)

    /** Whether its name or what it says of itself has a word that starts so, and ends as it may. */
    internal fun says(start: String, end: End): Boolean = hasWord(about, start, end) || names.any { it.has(start, end) }

    /** The words of [wanted] that are nowhere in all that is known of it. */
    internal fun missing(wanted: Wanted): List<String> = wanted.missing { word, end -> says(word, end) || common.any { it.has(word, end) } }
}

private class Hit<T>(val it: T, val rank: Int, val weight: Double, val fit: Fit, val length: Int)

/**
 * Those that [wanted] finds, the best first. Among those found as well as each other, first the ones with more
 * [weight], as an app that is opened more; then shorter names, and then as they were. When nothing else is found the
 * little words that were typed don't count, and then a letter may be wrong.
 *
 * Among the apps of the phone, which are few and somebody knows them, it can [guess]: by the first letters of more words,
 * by some in the middle of one, by a start with a mistake. In a longer list something always looks like what was
 * typed, and nothing at all is better than any of it.
 */
fun <T> List<Named<T>>.find(wanted: Wanted, guess: Boolean = false, weight: (T) -> Double = { 0.0 }): List<T> {
    if (wanted.isEmpty) return emptyList()
    fun hits(how: (Named<T>) -> Pair<Int, Fit>?) =
        mapNotNull { one -> how(one)?.let { (rank, fit) -> Hit(one.it, rank, weight(one.it), fit, one.name.words.length) } }
    val telling = if (guess) wanted.telling.without(ANY_APP) else wanted.telling
    return hits { it.fit(wanted, guess) }
        .ifEmpty { if (telling === wanted) emptyList() else hits { it.fit(telling, guess) } }
        .ifEmpty { hits { one -> (Fit.Almost.rank to Fit.Almost).takeIf { if (guess) one.almost(telling) else one.nearly(telling) } } }
        .sortedWith(compareBy<Hit<T>> { it.rank }.thenByDescending { it.weight }.thenBy { it.fit }.thenBy { it.length })
        .map { it.it }
}

/** After its own name, and before a name with a mistake. */
private const val OTHER = 4
private const val COMMON = 5

private fun <T> Named<T>.fit(wanted: Wanted, guess: Boolean): Pair<Int, Fit>? {
    fun Name.fit() = if (guess) find(wanted) else starts(wanted, sure = true)
    name.fit()?.let { return it.rank to it }
    others.firstNotNullOfOrNull { it.fit() }?.let { return OTHER to it }
    if (inside != null && wanted.words.size > 1) {
        val (here, rest) = wanted.starts.partition { it in name.words }
        if (here.isNotEmpty() && rest.all { it in inside.words }) return OTHER to Fit.Word
    }
    // Of a word that says what it does, its start: but two letters, that are the start of too many, only as in "tv".
    val enough = if (wanted.whole.length < 3) Fit.Whole else Fit.Word
    common.mapNotNull { it.starts(wanted, sure = true) }.minOrNull()?.takeIf { it <= enough }?.let { return COMMON to it }
    return if (guess && known(wanted)) COMMON to Fit.Inside else null
}

/**
 * Whether all the words are in what is known of it, or what they are in English. But one has to be in its name or in what
 * it does: in what an app says of itself there is a bit of everything.
 */
private fun Named<*>.known(wanted: Wanted): Boolean = missing(wanted).isEmpty() &&
    wanted.missing { word, end -> names.any { it.has(word, end) } || common.any { it.has(word, end) } }.size < wanted.words.size

private fun Named<*>.almost(wanted: Wanted): Boolean = names.any { it.find(wanted, forgiving = true) != null }

private fun Named<*>.nearly(wanted: Wanted): Boolean = nearly(wanted.starts.filter { start -> names.none { start in it } })

/** Whether only one word is [missing] in it, and that is one of its name but for a mistake. */
internal fun Named<*>.nearly(missing: List<String>): Boolean = names.nearly(missing)

internal fun List<Name>.nearly(missing: List<String>): Boolean = missing.size == 1 && any { it.nearly(missing[0].trim(), FORGIVING) }

/** From how many letters one of them may be wrong. */
private const val FORGIVING = 5
