package io.github.sirionero.myglass.search

/**
 * Somebody in the address book, with what is looked at to find them. [key] is how Android finds the card again. Of the first
 * number, what kind it is as Android keeps it ([kind], one of its types, and its [label] where that is written by hand).
 */
class Person(
    val id: Long,
    val key: String,
    val name: String,
    val nick: String?,
    val work: String?,
    val numbers: List<String>,
    val photo: String?,
    val kind: Int? = null,
    val label: String? = null,
) {
    /** The first number is the one Android would call. */
    val number: String? get() = numbers.firstOrNull()
}

fun List<Person>.named(): List<Named<Person>> = map { Named(it, it.name, listOfNotNull(it.nick, it.work)) }

/** The address book as it was read: its [people], and whose each number is, for who looks at the messages. */
internal class Book(val people: List<Named<Person>>) {
    val byNumber: ByNumber by lazy { ByNumber(people) }
}

/** The people that were typed, by name or by a piece of their number. */
fun List<Named<Person>>.people(wanted: Wanted, most: Int): List<Person> {
    val digits = numberIn(wanted.typed)?.filter { it.isDigit() }
    val called = if (digits == null) emptyList() else filter { one -> one.it.numbers.any { digits in it.filter(Char::isDigit) } }.map { it.it }
    return (find(wanted) + called).distinctBy { it.id }.take(most)
}

/** "24/12/2026" or "2026-12-24", also with its last digit still to come: as long as a number to call, and none. */
private val date = Regex("""(\d\d?[-/.]){2}(19|20)\d\d?|(19|20)\d\d([-/.]\d\d?){2}""")

/**
 * What was typed, if it can be called: three digits or more, as "112", and the signs that people write in a number only
 * where it is long enough not to be a sum or an amount.
 */
fun numberIn(typed: String): String? {
    val text = typed.trim()
    val digits = text.count { it in '0'..'9' }
    if (digits !in 3..17 || !text.all { it in '0'..'9' || it in " +-()/.*#" }) return null
    if (text.lastIndexOf('+') > 0 || (text[0] != '*' && text[0] != '#' && text.any { it in "*#" })) return null
    return text.takeIf { if (digits >= 7) !date.matches(text) else text.none { it in "-()/." } }
}
