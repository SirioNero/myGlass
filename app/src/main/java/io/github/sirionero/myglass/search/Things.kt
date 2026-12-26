package io.github.sirionero.myglass.search

/**
 * The things of a house as they are looked for: by their name, by the room they are in, by the other words that their source
 * has for them, and by what they are. Among those that are found as well as each other the order is that of the source.
 */
internal class Things(all: List<Thing>) {
    /** One of them, [at] that place of the list, with [all] the words of its source in one text. */
    private class Known(val at: Int, val thing: Thing, val all: Name)

    // Somebody is not one of the things: who lives in the house is found among the people (HousePeople.kt), and opens nothing.
    private val known = all.filter { it.kind != ThingKind.Person }
        .mapIndexed { at, one -> Known(at, one, Name(listOfNotNull(one.title, one.place, one.room, one.words).joinToString(" "))) }
    private val named = known.map { Named(it, it.thing.title, listOfNotNull(it.thing.place, it.thing.room, it.thing.words), it.thing.kind.words) }

    /** As they were when the list was read. */
    val by: Map<String, Thing> = all.associateBy { it.id }

    /** Its rooms, as they were then: worked out the first time that somebody looks for one. */
    val rooms: List<HouseRoom> by lazy { roomsOf(by.values) }

    fun find(wanted: Wanted, most: Int): List<Thing> {
        val found = named.find(wanted) { -it.at.toDouble() }
        val telling = wanted.telling
        // Of more words each may be somewhere else: "luci cucina" are the lamps of a room, whatever they are called.
        val apart = if (telling.words.size < 2) emptyList() else known.filter { one -> telling.starts.all { start -> start in one.all || one.thing.kind.words.any { start in it } } }
        if (apart.isEmpty()) return found.take(most).map { it.thing }
        // Here everything that was typed is in each of them: one that was found only but for a mistake is none of them.
        val whole = apart.toHashSet()
        return (found.filter { it in whole } + apart).distinct().take(most).map { it.thing }
    }
}
