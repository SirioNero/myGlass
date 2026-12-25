package io.github.sirionero.myglass.ui

/**
 * The row of the pages in "Pages and grid", which scrolls sideways: where it goes for one [page] of the [pages] to be
 * whole in sight, [from] where it stands. Nowhere, if it already is. Every measure is in pixels.
 *
 * A page that comes into sight keeps the [edge] between itself and the side it came from, as the first and the last have
 * it: the line that says where a page in the fingers would go is drawn there for the first place and for the last.
 *
 * @param row the width in sight
 * @param wide how wide a page is drawn, and [gap] how far it is from the next
 * @param edge the empty space before the first page and after the last
 */
fun pageInSight(page: Int, pages: Int, from: Int, row: Int, wide: Int, gap: Int, edge: Int): Int {
    val end = (2 * edge + pages * wide + (pages - 1).coerceAtLeast(0) * gap - row).coerceAtLeast(0)
    val left = page.coerceIn(0, (pages - 1).coerceAtLeast(0)) * (wide + gap)
    val to = when {
        left < from -> left
        left + wide + 2 * edge > from + row -> left + wide + 2 * edge - row
        else -> from
    }
    return to.coerceIn(0, end)
}
