package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Calm
import io.github.sirionero.myglass.search.STEPPED
import io.github.sirionero.myglass.search.Slide
import io.github.sirionero.myglass.search.along
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The bar of a light, a player or a room: what a finger on it does, and what it does not. */
class HouseBarTest {
    private val calm = Calm().apply { sees(Unit, 0) }

    /** A bar that showed [level] since the start, half a minute ago by [now]. */
    private fun bar(level: Int? = 40) = Slide(calm).apply { shows(level, 0) }

    private val now = 30_000L

    @Test
    fun `the level goes when the finger is lifted, once, from where the bar was`() {
        val bar = bar()
        bar.down(now)
        // The bar goes as far as the finger, not to where it came down.
        bar.moved(50f, 200f)
        assertEquals(65, bar.showing)
        bar.moved(-20f, 200f)
        assertEquals(30, bar.showing)
        assertEquals(30, bar.up(now + 400))
        assertEquals(30, bar.showing)
        // Once: lifted again it is nothing.
        assertNull(bar.up(now + 500))
        // Where it was: nothing.
        bar.shows(30, now + 600)
        bar.down(now + 2_000)
        bar.moved(0.2f, 200f)
        assertNull(bar.up(now + 2_100))
    }

    @Test
    fun `to the start it is none, and a little way from there the least there is`() {
        val bar = bar(0)
        bar.down(now)
        bar.moved(0.5f, 200f)
        assertEquals(1, bar.showing)
        bar.moved(-30f, 200f)
        assertEquals(0, bar.showing)
        bar.moved(1_000f, 200f)
        assertEquals(100, bar.showing)
        assertEquals(100, bar.up(now))
        val down = bar(60)
        down.down(now)
        down.moved(-1_000f, 200f)
        assertEquals(0, down.up(now))
    }

    @Test
    fun `a finger too soon after the bar came, changed or moved, or after a change around it, sets nothing`() {
        val soon = Slide(calm).apply { shows(40, now - 499) }
        soon.down(now)
        soon.moved(50f, 200f)
        assertEquals(40, soon.showing)
        assertNull(soon.up(now))
        val moved = bar()
        moved.lies(100f, 4f, now - 1_000)
        moved.lies(103f, 4f, now - 200)
        moved.down(now)
        moved.moved(50f, 200f)
        assertEquals("a little up or down is nothing", 65, moved.up(now))
        val went = bar()
        went.lies(100f, 4f, now - 1_000)
        went.lies(160f, 4f, now - 200)
        went.down(now)
        went.moved(50f, 200f)
        assertNull(went.up(now))
        val around = Calm().apply { sees(Unit, 0); sees("menu gone", now - 100) }
        val bar = Slide(around).apply { shows(40, 0) }
        bar.down(now)
        bar.moved(50f, 200f)
        assertNull(bar.up(now))
        // With something over it, nothing at all.
        val over = Slide(Calm()).apply { shows(40, 0) }
        over.down(now)
        over.moved(50f, 200f)
        assertNull(over.up(now))
    }

    @Test
    fun `a finger that goes up or down scrolls, and the bar stays as it was`() {
        assertTrue(along(10f, 3f))
        assertFalse(along(3f, 10f))
        assertFalse(along(5f, 5f))
        val bar = bar()
        bar.down(now)
        bar.moved(50f, 200f)
        bar.lost()
        assertEquals(40, bar.showing)
        assertNull(bar.up(now))
    }

    @Test
    fun `no bar, nothing to set`() {
        val bar = bar(null)
        bar.down(now)
        bar.moved(50f, 200f)
        assertNull(bar.showing)
        assertNull(bar.up(now))
        assertFalse(bar.step(true, now))
        assertNull(bar.due(now + STEPPED))
    }

    @Test
    fun `what is written on it before it is told its level is that level already`() {
        val new = Slide(calm)
        assertNull(new.showing)
        assertEquals(60, new.showing(60))
        // The source says another one: not the one of before.
        val bar = bar()
        assertEquals(30, bar.showing(30))
        assertNull(bar.showing(null))
        // What was set without a finger stays, until the source says another level.
        assertTrue(bar.set(80, now))
        assertEquals(80, bar.showing(40))
        assertEquals(30, bar.showing(30))
        bar.shows(30, now + 100)
        assertEquals(30, bar.showing)
        // Under a finger it is where that is.
        bar.down(now + 2_000)
        bar.moved(50f, 200f)
        assertEquals(55, bar.showing(30))
        assertEquals(55, bar.showing(70))
    }

    @Test
    fun `who has the screen read sets it by fives, and it goes a moment after the last step`() {
        val bar = bar()
        assertTrue(bar.step(true, now))
        assertTrue(bar.step(true, now + 300))
        assertEquals(50, bar.showing)
        assertNull(bar.due(now + 300 + STEPPED - 1))
        assertEquals(50, bar.due(now + 300 + STEPPED))
        assertNull(bar.due(now + 2_000))
        // Not beyond the ends; to a value too.
        assertTrue(bar.set(98, now + 5_000))
        assertTrue(bar.step(true, now + 5_100))
        assertFalse(bar.step(true, now + 5_200))
        assertEquals(100, bar.due(now + 6_000))
        // Back where it was: nothing goes.
        assertTrue(bar.step(false, now + 7_000))
        assertTrue(bar.step(true, now + 7_100))
        assertNull(bar.due(now + 8_000))
        // Too soon after the bar changed, or with a finger on it, nothing.
        bar.shows(20, now + 9_000)
        assertFalse(bar.step(true, now + 9_100))
        bar.down(now + 10_000)
        assertFalse(bar.step(true, now + 10_100))
        bar.lost()
        // What the source says meanwhile is another thing: what was set goes away.
        assertTrue(bar.step(true, now + 11_000))
        bar.shows(70, now + 11_100)
        assertEquals(70, bar.showing)
        assertNull(bar.due(now + 12_000))
    }
}
