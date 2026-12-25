package io.github.sirionero.myglass.ui

/**
 * The row of the themes in Look, which scrolls sideways: how wide a card is, and where the row stands for one of
 * them to be in sight. Every measure is in pixels.
 *
 * Cards that come out even with the screen look like all there is. So a card is as wide as it takes for the one
 * after the last whole card to show [PEEK] of itself, cut by the edge: with as few whole cards in sight as leave
 * none wider than [most]. The pages of the Home in "Pages and grid" are as wide as this says, for the same reason.
 *
 * @param row the width in sight
 * @param edge the empty space before the first card and after the last
 * @param gap the space between two cards
 * @param count how many cards there are
 */
class ThemeRow(private val row: Int, private val edge: Int, private val gap: Int, most: Int, private val count: Int) {
    /** How many cards are whole in sight at a time. */
    val whole: Int

    /** How wide a card is. */
    val wide: Int

    init {
        var cards = 1
        fun fits() = ((row - edge - cards * gap) / (cards + PEEK)).toInt()
        while (most > 0 && fits() > most) cards++
        whole = cards
        // A row with no room for anything, as one being measured for the first time may be, still has cards.
        wide = fits().coerceAtLeast(1)
    }

    /** How far the row can go. */
    val end: Int get() = (2 * edge + count * wide + (count - 1).coerceAtLeast(0) * gap - row).coerceAtLeast(0)

    /**
     * Where the row goes for card [index] to be whole in sight, [from] where it stands: nowhere, if it already is.
     * A card cut by the end of the row becomes the last whole one, and the next shows after it; a card cut by the
     * start becomes the first.
     */
    fun toShow(index: Int, from: Int): Int {
        val left = edge + index * (wide + gap) - from
        val first = when {
            left < 0 -> index
            left + wide > row -> index - whole + 1
            else -> return from
        }
        return (first.coerceAtLeast(0) * (wide + gap)).coerceIn(0, end)
    }

    companion object {
        /** How much of itself the card after the last whole one shows. */
        const val PEEK = 0.4f
    }
}
