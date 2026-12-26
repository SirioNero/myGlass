package io.github.sirionero.myglass.search

import java.text.Normalizer

/**
 * " google maps": the words of a text as they are compared, without accents, capitals and signs, and each with a
 * space before it. So a word that starts with something is that something after a space, and thousands of names are
 * looked through without cutting any of them into words again.
 */
fun wordsOf(text: String): String {
    val plain = if (text.all { it.code < 128 }) text else Normalizer.normalize(text, Normalizer.Form.NFD)
    val words = StringBuilder(plain.length + 1)
    var apart = true
    for (c in plain) {
        when {
            c.isLetterOrDigit() -> {
                if (apart) words.append(' ')
                apart = false
                words.append(c.lowercaseChar())
            }
            // An accent, by itself after the letter it was on.
            Character.getType(c) == Character.NON_SPACING_MARK.toInt() -> {}
            else -> apart = true
        }
    }
    return words.toString()
}

/**
 * Two letters for who has no photo, those that the first word of a [name] and the last one begin with. A number has none, nor
 * has an emoji: of "Zoe, Ines, +39 333 123" they are Z and I, and of "+39 333 123" there is nothing.
 */
fun initials(name: String): String =
    wordsOf(name).split(' ').filter { it.isNotEmpty() && it[0].isLetter() }.let { it.take(1) + it.drop(1).takeLast(1) }.joinToString("") { it.take(1).uppercase() }

/** The words that only keep others together, in English and in Italian: nobody looks for them by themselves. */
private val LITTLE = (
    "a an and at by for from in of on or the to with " +
        "ad ai al all alla alle allo con d da dai dal dall dalla dalle de degli dei del dell della delle dello di e ed " +
        "gli i il l la le lo nel nell nella nelle o per su sul sull sulla sulle tra un una"
    ).split(' ').toHashSet()

/** What people type to find an app and is true of all of them: "free games", "app per dormire". */
internal val ANY_APP = (
    "app application applications applicazione applicazioni apps best free gratis gratuita gratuite gratuiti gratuito " +
        "miglior migliore migliori"
    ).split(' ').toHashSet()

/** No name is so long: a longer text was pasted, and to compare all of its words takes many frames. */
private const val LONGEST = 200

/** What somebody is looking for, as it is compared. Made once for each letter that is typed. */
class Wanted(val typed: String) {
    val words: List<String> = wordsOf(typed.take(LONGEST)).split(' ').filter { it.isNotEmpty() }

    /** Without spaces: "you tube" finds YouTube, and "whatsapp" finds Whats App. */
    val whole: String = words.joinToString("")

    /** For a name that has it at the start of a word, which is a space there. */
    val starts: List<String> = words.map { " $it" }
    val isEmpty: Boolean get() = whole.isEmpty()

    /**
     * The same without the little words: who has a "list for groceries" has a "list of groceries" too. The last word
     * always counts, as it may still be on its way to be another: "de" to "desk".
     */
    val telling: Wanted by lazy {
        val rest = words.filterIndexed { i, word -> i == words.lastIndex || word !in LITTLE }
        if (rest.size == words.size || rest.all { it in LITTLE }) this else Wanted(rest.joinToString(" "))
    }

    /** Whether there is nothing but little words, of which the last may still be on its way to be another. */
    internal val little: Boolean get() = words.all { it in LITTLE }

    /** The same without [these] words, if any other is left. */
    fun without(these: Set<String>): Wanted {
        val rest = words.filter { it !in these }
        return if (rest.size == words.size || rest.isEmpty()) this else Wanted(rest.joinToString(" "))
    }

    /** What each of the words is in English, if it is one of our table in Italian. */
    internal val meant: List<List<String>> by lazy { words.map(::meaning) }

    /** Whether it is enough for the apps that nobody knows yet. Two letters are the start of too many, but "qr" says something. */
    val tells: Boolean get() = whole.length > 2 || meant.any { it.isNotEmpty() }

    /**
     * The words that [has] does not find, neither as they were typed nor as what they are in English. In a text of more
     * words than a name each has to be whole, or "rosa" finds a rosary; but the [last] one may still be on its way, if
     * there is enough of it to tell.
     */
    internal inline fun missing(last: End = if (words.last().length < SHORT) End.Many else End.Open, has: (start: String, end: End) -> Boolean): List<String> =
        starts.filterIndexed { i, start ->
            val end = if (i == starts.lastIndex) last else if (words[i].length < SHORT) End.Many else End.Letter
            !has(start, end) && meant[i].none { has(it, End.Many) }
        }

    internal companion object {
        /** Shorter words than this are another word with one letter more. */
        const val SHORT = 4
    }
}

/** How a word may go on after the letters that are looked for. */
enum class End {
    /** With anything: they are only its start. */
    Open,

    /** With one more letter, as that of many. */
    Letter,

    /** Only with the s of many in English. */
    Many,
}

/** How a name was found, from the best. What has the same [rank] is as good: then what is opened more comes first. */
enum class Fit(val rank: Int) {
    /** It is that name. */
    Whole(0),

    /** The name starts so. */
    Start(1),

    /** Another of its words does, or all the words that were typed start some word. */
    Word(1),

    /** The starts of words that follow one another: "gm" and "gmaps" are Google Maps. */
    Initials(2),

    /** Somewhere inside, from three letters up: two are in too many names. */
    Inside(3),

    /** But for one mistake. */
    Almost(6),
}

/** A name that can be found. What comparing it takes is worked out once. */
class Name(text: String) {
    val words: String = wordsOf(text)

    /** Its words cut also where a capital follows a small letter, " you tube". */
    private val pieces: String? = if (text.zipWithNext().any { (a, b) -> a.isLowerCase() && b.isUpperCase() }) wordsOf(apart(text)) else null

    /**
     * How [wanted] is found in this name, or null if it is not. A name with one mistake is found from four letters up,
     * and only [forgiving]: that is for whom nothing else was found, so that "calc" does not bring the calendar too.
     */
    fun find(wanted: Wanted, forgiving: Boolean = false): Fit? = starts(wanted) ?: when {
        wanted.isEmpty || words.isEmpty() -> null
        wanted.whole.length < 2 -> null
        initials(pieces ?: words, wanted.whole) -> Fit.Initials
        wanted.whole.length < 3 -> null
        wanted.words.all { it in words } -> Fit.Inside
        forgiving && almost(wanted) -> Fit.Almost
        else -> null
    }

    /** As [find], but only by the starts of its words. To be [sure] they have to say something: "The" is in too many names. */
    fun starts(wanted: Wanted, sure: Boolean = false): Fit? = when {
        wanted.isEmpty || words.isEmpty() -> null
        startsAt(words, 1, wanted.whole) -> if (lettersFrom(words, 1) == wanted.whole.length) Fit.Whole else Fit.Start
        wanted.words.size > 1 && wanted.starts.all { it in this } -> Fit.Word
        startsIn(words, wanted.whole, sure) || pieces != null && startsIn(pieces, wanted.whole, sure) -> Fit.Word
        else -> null
    }

    /** Whether one of its words starts with that of [start], which has a space before it. */
    operator fun contains(start: String): Boolean = start in words || pieces != null && start in pieces

    /** As [hasWord], of its words. */
    fun has(start: String, end: End): Boolean = hasWord(words, start, end) || pieces != null && hasWord(pieces, start, end)

    /** Whether one of its words is [word], but for one mistake after the first letter. Both have [least] letters. */
    fun nearly(word: String, least: Int): Boolean =
        word.length >= least && anyWord(words) { wordEnd(words, it) - it >= least && slip(words, it, word) && !little(words, it) }

    private fun almost(wanted: Wanted): Boolean {
        if (wanted.whole.length >= FORGIVING && anyWord(words) { almostAt(words, it, wanted.whole) }) return true
        if (wanted.words.size < 2) return false
        // Of more words one may have a mistake, wherever it is.
        val wrong = wanted.words.filter { " $it" !in words }
        return wrong.size == 1 && wrong[0].length >= FORGIVING && anyWord(words) { almostAt(words, it, wrong[0]) }
    }

    private fun apart(text: String) = buildString(text.length + 4) {
        for (c in text) {
            if (c.isUpperCase() && lastOrNull()?.isLowerCase() == true) append(' ')
            append(c)
        }
    }

    private companion object {
        /** From how many letters one of them may be wrong. */
        const val FORGIVING = 4
    }
}

/**
 * Whether one of [words] starts with that of [start], which has a space before it, and is not a little one. After that
 * it has no more than what its [end] may be.
 */
fun hasWord(words: String, start: String, end: End): Boolean {
    var at = words.indexOf(start)
    while (at >= 0 && (!endsSo(words, at + start.length, end) || little(words, at + 1))) at = words.indexOf(start, at + 1)
    return at >= 0
}

private fun endsSo(words: String, from: Int, end: End): Boolean = end == End.Open || when (wordEnd(words, from) - from) {
    0 -> true
    1 -> end == End.Letter || words[from] == 's'
    else -> false
}

/** Where the word that starts at [start] ends. */
private fun wordEnd(words: String, start: Int): Int = words.indexOf(' ', start).let { if (it < 0) words.length else it }

/** Whether the word of [words] that starts at [start] is one of the [LITTLE] ones. */
private fun little(words: String, start: Int): Boolean = wordEnd(words, start).let { it - start <= 5 && words.substring(start, it) in LITTLE }

private fun lettersFrom(words: String, start: Int): Int = (start until words.length).count { words[it] != ' ' }

/** Whether [test] is true for one of the words: it is given where each of them starts. */
private inline fun anyWord(words: String, test: (Int) -> Boolean): Boolean {
    var space = 0
    while (space >= 0 && space < words.length) {
        if (test(space + 1)) return true
        space = words.indexOf(' ', space + 1)
    }
    return false
}

/** Whether [words] go on with [whole] from the start of one of them: to be [sure], of one that says something. */
private fun startsIn(words: String, whole: String, sure: Boolean): Boolean =
    anyWord(words) { startsAt(words, it, whole) && !(sure && little(words, it)) }

/** Whether [words] go on with [whole] from [start]. The spaces of the name don't count. */
private fun startsAt(words: String, start: Int, whole: String, from: Int = 0): Boolean {
    var at = start
    for (i in from until whole.length) {
        if (at < words.length && words[at] == ' ') at++
        if (at >= words.length || words[at] != whole[i]) return false
        at++
    }
    return true
}

/** As [startsAt], but for one mistake: a letter that is wrong, missing or too many, or two that changed places. */
private fun almostAt(words: String, start: Int, whole: String): Boolean {
    var at = start
    var i = 0
    while (i < whole.length) {
        if (at < words.length && words[at] == ' ') at++
        if (at >= words.length || words[at] != whole[i]) break
        at++
        i++
    }
    if (i == whole.length) return true
    // A short word that does not even begin well is another word.
    if (i == 0 && whole.length < 5) return false
    if (startsAt(words, at, whole, i + 1)) return true
    if (at >= words.length) return false
    val after = if (at + 1 < words.length && words[at + 1] == ' ') at + 2 else at + 1
    return startsAt(words, after, whole, i + 1) || startsAt(words, after, whole, i) ||
        i + 1 < whole.length && after < words.length && words[after] == whole[i] && words[at] == whole[i + 1] && startsAt(words, after + 1, whole, i + 2)
}

/** Whether the word of [words] that starts at [start] is [word], but for one mistake as those of [almostAt]. */
private fun slip(words: String, start: Int, word: String): Boolean {
    val end = wordEnd(words, start)
    // How many letters more than there.
    val more = word.length - (end - start)
    if (more !in -1..1 || words[start] != word[0]) return false
    var same = 1
    while (same < word.length && start + same < end && words[start + same] == word[same]) same++
    val at = start + same
    val rest = word.length - same
    return when {
        more > 0 -> words.regionMatches(at, word, same + 1, rest - 1)
        more < 0 -> words.regionMatches(at + 1, word, same, rest)
        rest < 2 || words.regionMatches(at + 1, word, same + 1, rest - 1) -> true
        else -> words[at] == word[same + 1] && words[at + 1] == word[same] && words.regionMatches(at + 2, word, same + 2, rest - 2)
    }
}

/** Whether [whole] is made of the starts of two words or more that follow one another. */
private fun initials(words: String, whole: String): Boolean = anyWord(words) { goesOn(words, it, whole, 0) }

private fun goesOn(words: String, start: Int, whole: String, from: Int): Boolean {
    val next = words.indexOf(' ', start) + 1
    if (next == 0) return from > 0 && startsAt(words, start, whole, from) && whole.length - from <= words.length - start
    var at = start
    var i = from
    while (at < next - 1 && i < whole.length && words[at] == whole[i]) {
        at++
        i++
        if (i < whole.length && goesOn(words, next, whole, i)) return true
    }
    return from > 0 && i == whole.length && at > start
}
