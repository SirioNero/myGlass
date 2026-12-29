package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Calm
import io.github.sirionero.myglass.search.Does
import io.github.sirionero.myglass.search.Press
import io.github.sirionero.myglass.search.Turns
import io.github.sirionero.myglass.search.Verb
import io.github.sirionero.myglass.search.Waits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

/** What a touch does in a house: nothing at all, unless somebody meant it. */
class HousePressTest {
    private val slight = 12f

    /** Nothing has been over the rows for a while, and nothing has moved them. */
    private fun calm() = Calm().apply { sees("the search", 0) }

    /** The button of a row that has been there for a while: of a lamp, or [twice] of what has to be confirmed. */
    private fun button(verb: Verb? = Verb.On, twice: Boolean = false, calm: Calm = calm()) = Press(calm).apply {
        says(verb, twice, 0)
        lies(300f, slight, 0)
    }

    private fun Press.touch(from: Long, to: Long = from + 80): String {
        down(from)
        return said(up(to))
    }

    private fun said(does: Does) = when (does) {
        Does.Nothing -> "nothing"
        Does.Asks -> "asks"
        is Does.Runs -> does.verb.code
    }

    @Test
    fun `one touch turns a lamp on`() {
        assertEquals("on", button().touch(1_000))
        assertEquals("however long the finger stays", "on", button().touch(1_000, 9_000))
        assertEquals("on", said(button().click(1_000)))
    }

    @Test
    fun `what wants to be confirmed takes a second touch`() {
        val scene = button(Verb.Run, twice = true)
        assertFalse(scene.asks)
        assertEquals("asks", scene.touch(1_000))
        assertTrue(scene.asks)
        assertEquals("run", scene.touch(2_000))
        assertFalse(scene.asks)
        assertEquals("and again from the start", "asks", scene.touch(3_000))
    }

    @Test
    fun `a double touch does one thing, or none`() {
        val lamp = button()
        assertEquals(listOf("on", "nothing"), listOf(lamp.touch(1_000), lamp.touch(1_200)))
        val scene = button(Verb.Run, twice = true)
        assertEquals(listOf("asks", "nothing", "nothing"), listOf(scene.touch(1_000), scene.touch(1_250), scene.touch(1_400)))
        assertEquals("one that is meant is later", "run", scene.touch(2_000))
        val read = button(Verb.Run, twice = true)
        assertEquals("nor with the screen read", listOf("asks", "nothing"), listOf(said(read.click(1_000)), said(read.click(1_300))))
    }

    @Test
    fun `the second touch is over within three seconds of the first`() {
        fun second(from: Long, to: Long) = button(Verb.Press, twice = true).run {
            touch(1_000, 1_100)
            down(from)
            rest(from + 1)
            said(up(to))
        }
        assertEquals("press", second(4_000, 4_100))
        assertEquals("nothing", second(4_000, 4_101))
        assertEquals("nothing", second(4_101, 4_102))
        // Nobody came back: the button says what it said before, and that is another change.
        val scene = button(Verb.Press, twice = true)
        scene.touch(1_000, 1_100)
        scene.rest(4_099)
        assertTrue(scene.asks)
        scene.rest(4_100)
        assertFalse(scene.asks)
        assertEquals("nothing", scene.touch(4_300))
        assertEquals("asks", scene.touch(4_700))
        // Also while the finger was already down: it came for the word that is gone.
        scene.down(7_700)
        scene.rest(7_900)
        assertEquals("nothing", said(scene.up(7_950)))
        assertFalse(scene.asks)
    }

    @Test
    fun `a button that changed a moment ago does nothing`() {
        for (twice in listOf(true, false)) {
            val one = button(twice = twice)
            one.says(Verb.Off, twice, 5_000)
            assertEquals("nothing", one.touch(5_499))
            assertEquals(if (twice) "asks" else "off", one.touch(5_600))
        }
        // One that was not there, or that another letter has just brought.
        val fresh = Press(calm()).apply { says(Verb.On, false, 5_000) }
        assertEquals("nothing", fresh.touch(5_200))
        assertEquals("on", fresh.touch(5_500))
        // The same word again is no change.
        fresh.says(Verb.On, false, 9_000)
        assertEquals("on", fresh.touch(9_100))
    }

    @Test
    fun `a button that went away and came back has just come`() {
        // A plug asks for its second touch, then for a while it is not available: the row has no button. Back in the same place, with
        // the same word, for the press it had the button has not changed, and the touch that comes at once would be the second.
        val kept = button(Verb.Off, twice = true)
        assertEquals("asks", kept.touch(1_000))
        kept.says(Verb.Off, true, 2_500)
        kept.lies(300f, slight, 2_500)
        assertEquals("off", kept.touch(2_700))
        // So the row makes another one when its button comes (HouseRow): what was asked has gone with the button, «Tocca ancora» with
        // it, and the touch that comes at once is for what was there before.
        val back = Press(calm()).apply {
            says(Verb.Off, true, 2_500)
            lies(300f, slight, 2_500)
        }
        assertFalse(back.asks)
        assertEquals("nothing", back.touch(2_700))
        assertEquals("asks", back.touch(3_100))
        assertEquals("off", back.touch(4_000))
    }

    @Test
    fun `a button that comes under a finger from elsewhere does nothing`() {
        val one = button()
        one.lies(380f, slight, 5_000)
        assertEquals("nothing", one.touch(5_300))
        assertEquals("on", one.touch(5_800))
        // In small steps too, as while the list is scrolled.
        val moved = button()
        for (step in 1..40) moved.lies(300f + step * 2, slight, 5_000L + step * 16)
        assertEquals("nothing", moved.touch(5_000 + 40 * 16 + 300))
        // It trembles where it is, and that is nothing.
        val still = button()
        for (step in 1..40) still.lies(300f + step % 2, slight, 5_000L + step * 16)
        assertEquals("on", still.touch(5_700))
    }

    @Test
    fun `the touch that sends away what is over a button is not for it, nor is the next one that comes at once`() {
        for (twice in listOf(true, false)) {
            val calm = calm()
            val one = button(twice = twice, calm = calm)
            // A menu comes over the rows, and goes with a touch outside of it.
            calm.sees(null, 5_000)
            assertEquals("nothing", one.touch(5_100))
            assertEquals("however long it is there", "nothing", one.touch(20_000))
            calm.sees("the search", 20_100)
            assertEquals("nothing", one.touch(20_250))
            assertEquals("nothing", said(one.click(20_400)))
            assertEquals(if (twice) "asks" else "on", one.touch(20_600))
        }
        // The same all around is no change, and nobody has said yet what there is around a row that has just come.
        val calm = calm()
        calm.sees("the search", 5_000)
        assertEquals("on", button(calm = calm).touch(5_100))
        assertEquals("nothing", button(calm = Calm()).touch(5_100))
    }

    @Test
    fun `nothing is touched on what moves, until it has been still for a while`() {
        // The sheet springs back to its place, or the keyboard leaves, with all that was behind it.
        val calm = calm()
        val lamp = button(calm = calm)
        for (step in 0..20) {
            calm.sees(0.8f + step * 0.01f to 0, 5_000L + step * 16)
            assertEquals("nothing", lamp.touch(5_000L + step * 16 + 5, 5_000L + step * 16 + 10))
        }
        assertEquals("nothing", lamp.touch(5_800))
        assertEquals("on", lamp.touch(5_820))
        // A finger that was there before the rest began to move has touched what it meant to.
        lamp.down(9_000)
        calm.sees(null, 9_020)
        assertEquals("on", said(lamp.up(9_080)))
    }

    @Test
    fun `what runs is what was written when the finger came down`() {
        val lamp = button(Verb.On)
        lamp.down(5_000)
        lamp.says(Verb.Off, false, 5_030)
        assertEquals("on", said(lamp.up(5_080)))
        // Of what is confirmed nothing, whether the word changed before the first touch was over or before the second.
        val plug = button(Verb.On, twice = true)
        plug.down(5_000)
        plug.says(Verb.Off, true, 5_030)
        assertEquals("nothing", said(plug.up(5_080)))
        assertEquals("asks", plug.touch(6_000))
        plug.down(7_000)
        plug.says(Verb.On, true, 7_010)
        assertEquals("nothing", said(plug.up(7_050)))
        assertFalse(plug.asks)
    }

    @Test
    fun `a lamp that turns out to be something else does nothing with the touch that was for a lamp`() {
        val one = button(Verb.On)
        one.down(5_000)
        one.says(null, false, 5_030)
        assertEquals("a gate has no button", "nothing", said(one.up(5_080)))
        assertEquals("nothing", one.touch(9_000))
        val other = button(Verb.On)
        other.down(5_000)
        other.says(Verb.On, true, 5_030)
        assertEquals("and a switch asks first", "asks", said(other.up(5_080)))
    }

    @Test
    fun `a finger that goes away to scroll has touched nothing`() {
        for (twice in listOf(true, false)) {
            val one = button(twice = twice)
            one.down(5_000)
            one.lost()
            assertEquals("nothing", said(one.up(5_050)))
            assertFalse(one.asks)
            assertEquals(if (twice) "asks" else "on", one.touch(6_000))
        }
    }

    /**
     * Whatever happens, in any order: nothing runs that was not written there when the finger came down, for at least half a
     * second, in that place and with nothing over it; and what has to be confirmed was touched twice, the second time on
     * "Confirm", in time.
     */
    @Test
    fun `whatever happens, nothing runs that nobody meant`() {
        var runs = 0
        for (seed in 1..4_000) {
            val random = Random(seed)
            val calm = Calm()
            val press = Press(calm)
            var now = 0L
            // What a person sees: the word, since when it is so and there, and when it began to ask.
            var verb: Verb? = null
            var twice = false
            var since = 0L
            var asked: Long? = null
            var place = 0f
            var seat = Float.NaN
            var around: Int? = null
            var calmSince = 0L
            var down: List<Any?>? = null
            repeat(60) {
                now += listOf(5L, 40L, 200L, 450L, 700L, 1_600L).random(random)
                when (random.nextInt(10)) {
                    0 -> {
                        val to = listOf(null, Verb.On, Verb.Off, Verb.Run).random(random)
                        val two = random.nextInt(3) == 0
                        press.says(to, two, now)
                        if (to != verb || two != twice) { verb = to; twice = two; since = now; asked = null }
                    }
                    1 -> {
                        place += listOf(-90f, -8f, 8f, 90f).random(random)
                        press.lies(place, slight, now)
                        // As far as it may go without coming under another finger.
                        if (!(abs(place - seat) <= slight)) { seat = place; since = now }
                    }
                    2 -> {
                        // Something comes over it, or goes, or moves.
                        val to = listOf(null, 0, 0, 0, 700).random(random)
                        calm.sees(to, now)
                        if (to != around) { around = to; calmSince = now }
                    }
                    3, 4, 5 -> {
                        press.down(now)
                        down = listOf(verb, maxOf(since, calmSince), asked, now, around)
                    }
                    6, 7, 8 -> {
                        val does = press.up(now)
                        val seen = down
                        if (does is Does.Runs) {
                            runs++
                            val (was, from, ask, at, over) = seen!!
                            assertEquals("seed $seed", was, does.verb)
                            assertTrue("seed $seed: something was over it", over != null)
                            assertTrue("seed $seed: half a second", at as Long - from as Long >= 500)
                            if (twice) {
                                assertTrue("seed $seed: it asked", ask != null && ask == asked)
                                assertTrue("seed $seed: in time", now - ask as Long <= 3_000)
                            }
                            since = now
                            asked = null
                        } else if (does == Does.Asks) {
                            since = now
                            asked = now
                        }
                        down = null
                    }
                    else -> {
                        press.rest(now)
                        if (now - (asked ?: now) >= 3_000) { asked = null; since = now }
                    }
                }
                assertEquals("seed $seed", asked != null, press.asks)
            }
        }
        assertTrue("$runs", runs > 1_000)
    }

    @Test
    fun `three touches wait for their turn, and the fourth does not`() {
        val turns = Turns<Int>()
        assertTrue(turns.take(1))
        assertEquals(1, turns.next())
        assertEquals(listOf(true, true, true, false, false), (2..6).map(turns::take))
        assertEquals(2, turns.next())
        assertTrue("there is room again", turns.take(7))
        assertFalse(turns.take(8))
        assertEquals(listOf(3, 4, 7, null), List(4) { turns.next() })
        assertEquals("and from the start", listOf(true, 9, null), listOf(turns.take(9), turns.next(), turns.next()))
        repeat(3, turns::take)
        assertEquals(listOf(0, 1, 2), turns.clear())
        assertNull(turns.next())
    }

    @Test
    fun `after a failure it is asked again later each time`() {
        val waits = Waits(30, listOf(30, 300, 3_600))
        assertEquals(0, waits.until(1_000))
        waits.answered(1_000, well = true)
        assertEquals(listOf(30L, 1L, 0L, 0L), listOf(1_000L, 1_029L, 1_030L, 9_000L).map(waits::until))
        val after = listOf(30L, 300L, 3_600L, 3_600L, 3_600L)
        for ((i, wait) in after.withIndex()) {
            waits.answered(10_000L * (i + 1), well = false)
            assertEquals("$i", wait, waits.until(10_000L * (i + 1)))
        }
        // By all signs it works again: no more often than ever, all the same.
        waits.works()
        assertEquals(30, waits.until(50_000))
        waits.answered(60_000, well = false)
        assertEquals("the first in a row", 30, waits.until(60_000))
        waits.answered(70_000, well = false)
        waits.answered(80_000, well = true)
        waits.answered(90_000, well = false)
        assertEquals(30, waits.until(90_000))
        waits.forget()
        assertEquals(0, waits.until(90_000))
    }
}
