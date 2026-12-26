package io.github.sirionero.myglass

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.MotionDurationScale
import io.github.sirionero.myglass.home.Growth
import io.github.sirionero.myglass.ui.Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.math.abs

/**
 * A menu comes with a slab over the Home and a copy of what it is of, lifted over that: the copy grows from the size it had under
 * the finger, and going it is back to the size of what is under it before the menu goes.
 */
class GrowthTest {
    private val frames = BroadcastFrameClock()
    private var time = 1_000_000_000L
    private val growth = Growth()

    /** What a finger held: an icon, which gave way under it. */
    private val held = Motion.ICON_GIVES

    /** Where the animations run: on the frames sent here, and with "Remove animations" of Android [still]. */
    private fun scope(still: Boolean = false) = CoroutineScope(Dispatchers.Unconfined + frames + (if (still) NoMotion else EmptyCoroutineContext))

    private object NoMotion : MotionDurationScale {
        override val scaleFactor = 0f
    }

    private class Seen(val lifted: Float, val shade: Float, val seen: Float, val risen: Float)

    /** How things are at each of the next frames, 8 milliseconds apart, for something held [from] so large. */
    private fun frames(count: Int, from: Float = held, of: Growth = growth) = List(count) {
        time += 8_000_000
        frames.sendFrame(time)
        Seen(of.lifted(from), of.shade, of.seen, of.risen)
    }

    private fun assertSmooth(from: Float, seen: List<Float>, most: Float) {
        var last = from
        for (now in seen) {
            assertTrue("a jump from $last to $now", abs(now - last) < most)
            last = now
        }
    }

    @Test
    fun `the copy grows from where the finger left it, a little past what is carried, and stays there`() {
        assertEquals("at first it is as large as what is under it", held, growth.lifted(held), 1e-6f)
        assertEquals(0f, growth.shade, 0f)
        val coming = scope().launch { growth.comes() }
        val seen = frames(120)
        val large = seen.map { it.lifted }
        assertTrue("a little past what is carried: ${large.max()}", large.max() in 1.08f..1.10f)
        assertEquals(Motion.HELD, large.last(), 1e-5f)
        assertSmooth(held, large, 0.035f)
        assertTrue("its shadow is never more than all of it", seen.all { it.risen <= 1f })
        assertEquals(1f, seen.last().risen, 0f)
        assertEquals(1f, seen.last().shade, 0f)
        assertEquals(1f, seen.last().seen, 0f)
        assertTrue(coming.isCompleted)
    }

    @Test
    fun `going the copy is back to the size of what is under it to the last bit, and only then is it over`() {
        scope().launch { growth.comes() }
        frames(120)
        growth.leave()
        assertTrue(growth.leaving)
        val going = scope().launch { growth.goes(held) }
        val seen = mutableListOf<Seen>()
        while (!going.isCompleted && seen.size < 200) seen += frames(1)
        assertTrue("over in about half a second: ${seen.size} frames", seen.size <= 75)
        assertEquals(1f, seen.last().lifted, 0f)
        assertEquals(0f, seen.last().shade, 0f)
        assertEquals(0f, seen.last().seen, 0f)
        assertEquals(0f, seen.last().risen, 0f)
        assertTrue("never smaller than what is under it: ${seen.minOf { it.lifted }}", seen.all { it.lifted > 0.999f })
        assertSmooth(Motion.HELD, seen.map { it.lifted }, 0.01f)
        // Nothing moves once it is over: what is under it is the same, and it can go.
        assertTrue(frames(10).all { it.lifted == 1f && it.shade == 0f && it.risen == 0f })
    }

    @Test
    fun `with TalkBack, that holds nothing, it grows from its own size and goes back to it`() {
        assertEquals(1f, growth.lifted(1f), 0f)
        scope().launch { growth.comes() }
        val large = frames(120, from = 1f).map { it.lifted }
        assertTrue("a little past what is carried: ${large.max()}", large.max() in 1.075f..1.09f)
        assertEquals(Motion.HELD, large.last(), 1e-5f)
        growth.leave()
        val going = scope().launch { growth.goes(1f) }
        var last = 0f
        var count = 0
        while (!going.isCompleted && count++ < 200) last = frames(1, from = 1f).last().lifted
        assertTrue(going.isCompleted)
        assertEquals(1f, last, 0f)
    }

    @Test
    fun `a way out while it comes turns everything around where it is`() {
        val coming = scope().launch { growth.comes() }
        val before = frames(5)
        growth.leave()
        val going = scope().launch { growth.goes(held) }
        val seen = mutableListOf<Seen>()
        while (!going.isCompleted && seen.size < 200) seen += frames(1)
        assertTrue("the coming is over too", coming.isCompleted)
        assertSmooth(before.last().lifted, seen.map { it.lifted }, 0.035f)
        assertSmooth(before.last().shade, seen.map { it.shade }, 0.2f)
        assertEquals(1f, seen.last().lifted, 0f)
        assertEquals(0f, seen.last().shade, 0f)
    }

    @Test
    fun `with nothing lifted, the menu and the slab only fade`() {
        scope().launch { growth.comes() }
        frames(120)
        val going = scope().launch { growth.goes(null) }
        var count = 0
        while (!going.isCompleted && count < 200) {
            frames(1)
            count++
        }
        assertTrue("as soon as they are gone: $count frames", count <= 50)
        assertEquals(0f, growth.shade, 0f)
        assertEquals(0f, growth.seen, 0f)
    }

    @Test
    fun `a menu that comes in the place of another has the slab and the copy where they were`() {
        scope().launch { growth.comes() }
        frames(120)
        val next = Growth().apply { after(growth) }
        assertEquals(1f, next.shade, 0f)
        assertEquals(growth.lifted(held), next.lifted(held), 0f)
        assertEquals(1f, next.risen, 0f)
        assertEquals("the menu itself is a new one", 0f, next.seen, 0f)
        scope().launch { next.comes() }
        val seen = frames(120, of = next)
        assertTrue("the slab stays as it was", seen.all { it.shade == 1f })
        assertTrue("so does the copy", seen.all { abs(it.lifted - Motion.HELD) < 1e-5f })
        assertEquals(1f, seen.last().seen, 0f)
    }

    @Test
    fun `what goes into the fingers takes the menu and the slab away at once`() {
        scope().launch { growth.comes() }
        frames(120)
        growth.away = true
        assertEquals(0f, growth.seen, 0f)
        assertEquals(0f, growth.shade, 0f)
        assertFalse(growth.leaving)
    }

    @Test
    fun `with no animations everything is there at once, and gone at once`() {
        val coming = scope(still = true).launch { growth.comes() }
        val first = frames(1).single()
        assertTrue(coming.isCompleted)
        assertEquals(Motion.HELD, first.lifted, 1e-5f)
        assertEquals(1f, first.shade, 0f)
        assertEquals(1f, first.risen, 0f)
        growth.leave()
        val going = scope(still = true).launch { growth.goes(held) }
        val last = frames(1).single()
        assertTrue(going.isCompleted)
        assertEquals(1f, last.lifted, 0f)
        assertEquals(0f, last.shade, 0f)
    }
}
