package io.github.sirionero.myglass.search

/** An app of F-Droid, from the list that tools/fdroid/make_list.py makes: its package, its name, and what it is in a line. */
class Listed(val id: String, val name: String, val about: String, internal val kinds: List<Category>)

/** A kind of apps, by its name in both languages, and the words that it is said with. */
class Category internal constructor(texts: List<String>) {
    internal val names = texts.map(::Name)
    internal val said = texts.flatMap { Wanted(it).telling.starts }
}

/**
 * Reads the list, in Italian where it can be and [italian] is wanted: first the apps that more people know. An app is
 * found by its name in both languages and by its categories, as "weather". Those that need an Android after [android]
 * are left out, and those that are not [wanted].
 */
fun readListed(lines: Sequence<String>, italian: Boolean, android: Int, wanted: (String) -> Boolean = { true }): List<Named<Listed>> {
    val rows = lines.iterator()
    if (!rows.hasNext() || !rows.next().startsWith("F-Droid\t")) return emptyList()
    val kinds = ArrayList<Category>()
    while (rows.hasNext()) kinds += Category(rows.next().ifEmpty { break }.split('\t'))
    return buildList(6000) {
        while (rows.hasNext()) {
            val row = rows.next()
            if (!wanted(row.substringBefore('\t'))) continue
            val fields = row.split('\t')
            fun field(at: Int) = fields.getOrNull(at).orEmpty()
            val names = listOf(field(1), field(2)).filter { it.isNotEmpty() }
            if (names.isEmpty() || (field(6).toIntOrNull() ?: 0) > android) continue
            val name = if (italian) names.last() else names.first()
            val about = if (italian) field(4).ifEmpty { field(3) } else field(3)
            val of = field(5).split(',').mapNotNull { at -> at.toIntOrNull()?.let(kinds::getOrNull) }
            add(Named(Listed(field(0), name, about, of), name, names - name, of.flatMap { it.names }, about = field(3) + " " + field(4)))
        }
    }
}

/**
 * The first [most] apps to download that [wanted] finds, without those that are [here]: by their name, by their kind,
 * and by what they say of themselves, as "podcast". An app that many people know is worth more than a word in the name
 * of another: who is found in a worse way only goes some places down from where the list has it. All the words that say
 * something have to be in the same app, and only when they are in none one of them may have a mistake.
 */
fun List<Named<Listed>>.downloads(wanted: Wanted, most: Int, here: (String) -> Boolean): List<Listed> {
    if (wanted.whole.length < 3) return emptyList()
    val telling = wanted.telling.without(ANY_APP)
    // Worked out once for all the apps of each kind.
    val kinds = asSequence().flatMap { it.it.kinds }.distinct().mapNotNull { kind -> kind.down(telling)?.let { kind to it } }.toMap()
    val found = ArrayList<Pair<Int, Listed>>()
    forEachIndexed { place, one -> if (!here(one.it.id)) one.down(wanted, telling, kinds)?.let { found += place + it to one.it } }
    if (found.isEmpty()) return asSequence().filter { it.nearly(it.missing(telling)) && !here(it.it.id) }.take(most).map { it.it }.toList()
    return found.sortedBy { it.first }.take(most).map { it.second }
}

/**
 * How many places down from its own this app goes for how it is found, or null if it is not. To be one of the [kinds]
 * that are wanted it has to say so itself: for F-Droid a safe for passwords is a keyboard.
 */
private fun Named<Listed>.down(wanted: Wanted, telling: Wanted, kinds: Map<Category, Int>): Int? {
    val fit = names.mapNotNull { it.starts(wanted, sure = true) ?: it.starts(telling, sure = true) }.minOrNull()
    if (fit != null) return if (fit == Fit.Whole) BY_ALL else BY_NAME
    val of = it.kinds.filter { it in kinds }
    return of.filter(::claims).minOfOrNull(kinds::getValue)
        ?: BY_MEANING.takeIf { names.any { telling.missing(has = it::has).isEmpty() } }
        ?: BY_WORDS.takeIf { of.isNotEmpty() || missing(telling).isEmpty() }
}

/** The same for all the apps of this kind. */
private fun Category.down(telling: Wanted): Int? = when {
    names.any { name -> telling.missing(last = End.Letter, name::has).isEmpty() } -> BY_KIND
    names.any { it.starts(telling, sure = true) != null } -> BY_STARTS
    else -> null
}

/** Whether it says itself to be of a [kind], and not only F-Droid. */
private fun Named<Listed>.claims(kind: Category): Boolean = kind.said.any { says(it, if (it.length <= Wanted.SHORT) End.Many else End.Open) }

/** Over all the others, when it is called just so. */
private const val BY_ALL = -100_000
private const val BY_NAME = 0
private const val BY_KIND = 200
private const val BY_STARTS = 300
private const val BY_MEANING = 300
private const val BY_WORDS = 600

/**
 * An [app] of the phone, found by its [name], by the one it has in [english], by the [kinds] it is of, and by what F-Droid
 * says of it if it was [told]: its name there often says what it does, "Etar - OpenSource Calendar".
 */
fun <T> installed(app: T, name: String, english: String?, kinds: Collection<AppKind>, told: Named<Listed>?): Named<T> {
    val common = kinds.flatMap { it.words } + told?.run { names + it.kinds.filter(::claims).flatMap { it.names } }.orEmpty()
    return Named(app, name, listOfNotNull(english), common.distinct(), about = told?.about.orEmpty())
}
