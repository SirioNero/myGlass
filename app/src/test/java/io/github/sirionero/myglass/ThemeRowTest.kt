package io.github.sirionero.myglass

import io.github.sirionero.myglass.ui.ThemeRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class ThemeRowTest {
    /** A screen so many dp wide, as the emulator's and most phones are dense: 2.625 pixels to a dp. */
    private fun px(dp: Float) = (dp * 2.625f).roundToInt()

    private fun row(screen: Float, count: Int = 9) = ThemeRow(px(screen), px(19f), px(14f), px(126f), count)

    /** Where a card is on the screen: its left and right edge. */
    private fun ThemeRow.card(index: Int, at: Int): IntRange {
        val left = px(19f) + index * (wide + px(14f)) - at
        return left..left + wide
    }

    @Test
    fun `on no screen do the cards come out even`() {
        var screen = 300f
        while (screen <= 1000f) {
            val row = row(screen)
            // The card after the last whole one shows two fifths of itself, cut by the edge of the screen.
            val next = row.card(row.whole, 0)
            val shown = (px(screen) - next.first) / row.wide.toFloat()
            assertEquals("$screen dp", ThemeRow.PEEK, shown, 0.03f)
            assertTrue("$screen dp: ${row.wide}", row.wide <= px(126f))
            assertTrue("$screen dp: ${row.wide}", row.wide >= px(83f))
            screen += 0.5f
        }
    }

    @Test
    fun `on the phones there are, three cards are whole and the fourth is cut`() {
        var screen = 360f
        while (screen <= 430f) {
            val row = row(screen)
            assertEquals("$screen dp", 3, row.whole)
            for (index in 0..2) {
                val card = row.card(index, 0)
                assertTrue("$screen dp", card.first >= 0 && card.last <= px(screen))
            }
            val fourth = row.card(3, 0)
            assertTrue("$screen dp", fourth.first < px(screen) && fourth.last > px(screen))
            screen += 0.5f
        }
        // The emulator of the Preview, which the first run is photographed on.
        assertEquals(3, row(411.43f).whole)
    }

    @Test
    fun `the row opens where the chosen card is whole in sight`() {
        for (screen in listOf(360f, 393f, 411.43f, 430f, 600f, 840f)) {
            for (count in listOf(3, 4, 9, 10, 25)) {
                val row = row(screen, count)
                for (index in 0 until count) {
                    val at = row.toShow(index, 0)
                    val card = row.card(index, at)
                    assertTrue("$screen dp, $index of $count", at in 0..row.end)
                    assertTrue("$screen dp, $index of $count", card.first >= 0 && card.last <= px(screen))
                    // One of the first, which are in sight anyway, leaves the row where it starts.
                    if (index < row.whole) assertEquals(0, at)
                }
            }
        }
    }

    @Test
    fun `a card cut by the end comes in as the last whole one, and the next shows after it`() {
        val screen = 411.43f
        val row = row(screen)
        val step = row.wide + px(14f)
        assertEquals(step, row.toShow(3, 0))
        assertEquals(px(19f), row.card(1, step).first)
        val next = row.card(4, step)
        assertTrue(next.first < px(screen) && next.last > px(screen))
        // And again from there, one card at a time.
        assertEquals(2 * step, row.toShow(4, step))
        // The last one stops where the row ends, as far from the edge as the first is from its own.
        assertEquals(row.end, row.toShow(8, 0))
        assertEquals(px(screen) - px(19f), row.card(8, row.end).last)
    }

    @Test
    fun `a card cut by the start comes in as the first whole one`() {
        val screen = 411.43f
        val row = row(screen)
        val step = row.wide + px(14f)
        assertEquals(4 * step, row.toShow(4, row.end))
        assertEquals(px(19f), row.card(4, 4 * step).first)
        assertEquals(0, row.toShow(0, row.end))
        // Cut by a hair is cut.
        assertEquals(2 * step, row.toShow(2, 2 * step + px(19f) + 1))
    }

    @Test
    fun `a card that is whole in sight leaves the row where it is`() {
        val screen = 411.43f
        val row = row(screen)
        val step = row.wide + px(14f)
        for (at in listOf(0, 7, step, step + 40, row.end)) {
            for (index in 0 until 9) {
                val card = row.card(index, at)
                if (card.first >= 0 && card.last <= px(screen)) assertEquals("$index at $at", at, row.toShow(index, at))
            }
        }
    }

    @Test
    fun `few cards stay where they are`() {
        val row = row(411.43f, 3)
        assertEquals(0, row.end)
        for (index in 0..2) assertEquals(0, row.toShow(index, 0))
    }

    @Test
    fun `a row with no room still has cards`() {
        for (wide in listOf(0, 1, 30, 100)) {
            val row = ThemeRow(wide, px(19f), px(14f), px(126f), 9)
            assertTrue(row.wide >= 1 && row.whole >= 1)
            assertTrue(row.toShow(8, 0) in 0..row.end)
        }
        assertTrue(ThemeRow(1080, 50, 37, 0, 9).wide >= 1)
    }
}
