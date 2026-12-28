package io.github.sirionero.myglass.widget

import io.github.sirionero.myglass.home.HomeLayout

/**
 * Whether a Home that is there already gets the ready-made widgets as they are now, where it has them as they were
 * published and nobody changed them. The one switch for that: with false they stay as they were, until the glass of
 * one is taken away from its menu.
 */
const val RENEWS = true

/** The [names] of the ready-made files in the order that they are in: by the number that each begins with, and the tenth is after the ninth. */
fun inOrder(names: List<String>): List<String> = names.sortedWith(compareBy({ it.substringBefore('-').toIntOrNull() ?: Int.MAX_VALUE }, { it }))

/** Those of the ready-made widgets that a new Home begins with: the time, the battery and the day. The cards of the themes are drawings of that Home. */
fun List<WidgetSpec>.atFirst(): List<WidgetSpec> = take(3)

/**
 * The file in assets/widgets that one kept in assets/widgets/before was published as: the one of its name, or of what its name has
 * before the first dot, where more than one age of it is kept. "5-month.0.7.0.json" is the month as 0.7.0 had it, and
 * "5-month.json" there the one of the version before.
 */
fun keptOf(name: String): String = name.substringBefore('.') + ".json"

/** A ready-made widget that is no longer as it was published: as it [was], kept in assets/widgets/before, and as its file there is [now] ([keptOf]). */
class Renewed(val was: WidgetSpec, val now: WidgetSpec) {
    /**
     * What takes the place of a copy of it on a Home, in the language that copy was made in ([WidgetSpec.spoken]), or
     * null: for a copy of something else, and for one that somebody changed, however little. Its size alone is not such a
     * change, as a finger on the Home gives it another: the new one has it too.
     */
    fun instead(copy: WidgetSpec): WidgetSpec? {
        fun WidgetSpec.sized() = if (copy.w == was.w && copy.h == was.h) this else copy(w = copy.w, h = copy.h)
        return (listOf("") + was.texts.keys).firstOrNull { was.spoken(it).sized() == copy }?.let { now.spoken(it).sized() }
    }
}

/**
 * The Home with the ready-made widgets of now in place of those that are on it as they were published: all of them, or
 * [only] the one of a tile. Where each is, the cells it takes and what was chosen for its pane stay.
 */
fun HomeLayout.renewed(stock: List<Renewed>, only: String? = null): HomeLayout {
    var changed = false
    val now = tiles.map { tile ->
        val copy = tile.widget?.takeIf { only == null || tile.id == only } ?: return@map tile
        val instead = stock.firstNotNullOfOrNull { it.instead(copy) }?.takeIf { it != copy } ?: return@map tile
        changed = true
        tile.copy(widget = instead)
    }
    return if (changed) copy(tiles = now) else this
}
