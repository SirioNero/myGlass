package io.github.sirionero.myglass.search

/** Somebody in the address book, with what is looked at to find them. [key] is how Android finds the card again. */
class Person(
    val id: Long,
    val key: String,
    val name: String,
    val nick: String?,
    val work: String?,
    val numbers: List<String>,
    val photo: String?,
) {
    /** The first number is the one Android would call. */
    val number: String? get() = numbers.firstOrNull()
}

fun List<Person>.named(): List<Named<Person>> = map { Named(it, it.name, listOfNotNull(it.nick, it.work)) }

/** The people that were typed, by name or by a piece of their number. */
fun List<Named<Person>>.people(wanted: Wanted, most: Int): List<Person> {
    val digits = numberIn(wanted.typed)?.filter { it.isDigit() }
    val called = if (digits == null) emptyList() else filter { one -> one.it.numbers.any { digits in it.filter(Char::isDigit) } }.map { it.it }
    return (find(wanted) + called).distinctBy { it.id }.take(most)
}

/**
 * What was typed, if it can be called: three digits or more, as "112", and the signs that people write in a number only
 * where it is long enough not to be a sum or an amount.
 */
fun numberIn(typed: String): String? {
    val text = typed.trim()
    val digits = text.count { it in '0'..'9' }
    if (digits !in 3..17 || !text.all { it in '0'..'9' || it in " +-()/.*#" }) return null
    if (text.lastIndexOf('+') > 0 || (text[0] != '*' && text[0] != '#' && text.any { it in "*#" })) return null
    return text.takeIf { digits >= 7 || text.none { it in "-()/." } }
}
