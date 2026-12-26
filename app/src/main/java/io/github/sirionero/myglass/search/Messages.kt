package io.github.sirionero.myglass.search

/** From how many letters on the messages are looked through: fewer than these begin a word in nearly all of them. */
private const val LETTERS = 3

/**
 * What of the words that were typed is looked for in what people write. The little ones don't count; and when there is nothing
 * else, the last is on its way to be another: "per" is the start of "permesso", and nobody is after each message that has "per".
 */
internal class InMessages(wanted: Wanted) {
    private val little = wanted.little
    val starts: List<String> = if (little) wanted.starts.takeLast(1) else wanted.telling.starts

    /** Whether enough was typed. Before that nobody reads the messages, not even to have them ready. */
    val enough: Boolean = starts.sumOf { it.length - 1 } >= LETTERS

    /** Whether one of these [words] begins as [start] says. */
    fun has(words: String, start: String): Boolean = if (little) hasWord(words, start, End.Open) else start in words
}

/** Whether enough was typed to look for it in what people write. */
internal val Wanted.inMessages: Boolean get() = InMessages(this).enough

/** As long as this what somebody writes is kept, to be looked through. */
internal const val WRITTEN = 1000

/** How many digits the numbers of a country have at the end that those of nobody else there have, whatever comes before them. */
private const val OWN = 9

/** From how many digits on a number that is typed is a piece of one, and not a year or an amount. */
private const val PIECE_OF_NUMBER = 6

/**
 * What tells a [number] from the others: with the prefix of its country or without, and whatever is written between its digits,
 * it is the same. So two are the same when all their digits are, or the last nine. The name of a bank, which may stand where the
 * number of who writes does, is only itself.
 */
internal fun numberKey(number: String): String {
    val digits = digitsOf(number)
    return if (digits.isEmpty() || number.any { it.isLetter() }) number.trim().lowercase() else digits.takeLast(OWN)
}

/** The digits of a [number], in whatever letters it is written. */
private fun digitsOf(number: String): String = buildString {
    for (sign in number) Character.digit(sign, 10).let { if (it >= 0) append('0' + it) }
}

/** Who wrote a message, or was written to: by the [number], or by the name of who has none. All the messages of one have the same. */
class Writer(val number: String) {
    internal val key = numberKey(number)
    internal val words = wordsOf(number)
    private val digits = if (number.any { it.isLetter() }) "" else digitsOf(number)

    /** Whether these are [some] of its digits; or all of them with the prefix of the country, which a number may be known without. */
    internal fun has(some: String): Boolean = some in digits || some.length > OWN && numberKey(some) == key
}

/** A text message: what is [said] in it, when it came, and whether it is [mine], written on this phone. */
class Message(val id: Long, val who: Writer, val said: String, val time: Long, val mine: Boolean) {
    internal val words = wordsOf(said)
}

/** The people of the address book by their numbers. Of two who share one, as in a family, the first of the book. */
internal class ByNumber(people: List<Named<Person>>) {
    private val by = HashMap<String, Named<Person>>()

    init {
        for (one in people) for (number in one.it.numbers) by.putIfAbsent(numberKey(number), one)
    }

    operator fun get(who: Writer): Named<Person>? = by[who.key]
}

/**
 * What the row of a message says, whichever app that came to: [who] wrote it, or to whom it was written when it is [mine], the
 * [piece] of it that has what was looked for, and when it came. It was found [byWho] when all that was typed is in that name or
 * number, and not only in what is written.
 */
class Quote(val who: String, val piece: String, val mine: Boolean, val time: Long, val byWho: Boolean)

/** A text [message] that was found, and the [person] who wrote it, if the address book has one with that number. */
class SaidIn(val message: Message, val person: Person?, val said: Quote)

/**
 * The first [most] of these messages that have what is [wanted], in the order they are in, which is from the newest: each of the
 * words that were typed begins one of what is written, or of the name or the number of who wrote it; or what was typed is a piece
 * of that number. No letter may be wrong: among ten thousand messages there is always one with something like it. The little words
 * don't count. A number without a name is [shown] as it is written here. With the time of [now] one that came with a code waits, see
 * [waits]; without, Android keeps them itself. [goOn] is called now and then, and stops the search by throwing.
 */
internal fun List<Message>.find(
    wanted: Wanted,
    most: Int,
    people: ByNumber? = null,
    shown: (String) -> String = { it },
    now: Long? = null,
    goOn: () -> Unit = {},
): List<SaidIn> {
    val looked = InMessages(wanted)
    if (!looked.enough) return emptyList()
    val number = numberIn(wanted.typed)?.let(::digitsOf)?.takeIf { it.length >= PIECE_OF_NUMBER }
    // They are few, and their names are looked at once: what is left to find in what each has written.
    val left = HashMap<Writer, List<String>>()
    val found = ArrayList<SaidIn>()
    for (i in indices) {
        if (found.size == most) break
        if (i % 512 == 0) goOn()
        val one = this[i]
        val rest = left.getOrPut(one.who) {
            val name = people?.get(one.who)?.name?.words
            if (number != null && one.who.has(number)) emptyList() else looked.starts.filterNot { looked.has(one.who.words, it) || name != null && looked.has(name, it) }
        }
        if (!rest.all { looked.has(one.words, it) }) continue
        if (now != null && waits(one.said, one.time, one.mine, now)) continue
        val person = people?.get(one.who)?.it
        found += SaidIn(one, person, Quote(person?.name ?: shown(one.who.number), pieceOf(one.said, looked), one.mine, one.time, byWho = rest.isEmpty()))
    }
    return found
}

/** As far as this from its start what a row says is in sight on every phone, also in large letters; and what is no longer than [WHOLE] is all there. */
private const val SEEN = 18
private const val WHOLE = 32

/**
 * What a row shows of what somebody has [said]: from its start; or, where the first word in it that was looked for would not be
 * seen there, from a few words before that one.
 */
internal fun pieceOf(said: String, looked: InMessages): String {
    val at = placeOf(said, looked)
    if (at <= SEEN || said.length <= WHOLE) return told(said).orEmpty()
    val from = (at - SEEN until at).firstOrNull { said[it].isLetterOrDigit() && !said[it - 1].isLetterOrDigit() } ?: at
    return "…" + told(said.substring(from)).orEmpty()
}

/** Where in [text] the first word is that was [looked] for, or -1. The words are those of [wordsOf]. */
private fun placeOf(text: String, looked: InMessages): Int {
    var at = 0
    while (at < text.length) {
        var end = at
        while (end < text.length && (text[end].isLetterOrDigit() || end > at && Character.getType(text[end]) == Character.NON_SPACING_MARK.toInt())) end++
        if (end > at && wordsOf(text.substring(at, end)).let { word -> looked.starts.any { looked.has(word, it) } }) return at
        at = maxOf(end, at + 1)
    }
    return -1
}
