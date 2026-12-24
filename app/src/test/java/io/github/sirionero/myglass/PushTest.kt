package io.github.sirionero.myglass

import androidx.compose.runtime.BroadcastFrameClock
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Push
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** What is touched gives way in the same instant, and comes back when the finger leaves. */
class PushTest {
    private val frames = BroadcastFrameClock()
    private var time = 1_000_000_000L
    private val push = Push(CoroutineScope(Dispatchers.Unconfined + frames), Motion.ICON_GIVES) { time }

    /** How large it is at each of the next frames, 8 milliseconds apart. */
    private fun frames(count: Int) = List(count) {
        time += 8_000_000
        frames.sendFrame(time)
        push.scale
    }

    private fun assertSmooth(from: Float, seen: List<Float>) {
        var last = from
        for (now in seen) {
            assertTrue("a jump from $last to $now", abs(now - last) < 0.03f)
            last = now
        }
    }

    @Test
    fun `it gives way from the first frame, and stays down`() {
        push.down()
        val seen = frames(40)
        assertTrue("already on its way: ${seen[0]}", seen[0] < 0.999f)
        assertTrue("there in a tenth of a second: ${seen[12]}", seen[12] < 0.91f)
        assertTrue("not much farther than that: ${seen.min()}", seen.min() > Motion.ICON_GIVES - 0.01f)
        assertEquals(Motion.ICON_GIVES, seen.last(), 0f)
        assertSmooth(1f, seen)
    }

    @Test
    fun `let go it comes back with a small bounce`() {
        push.down()
        frames(40)
        push.up(pushed = true)
        val seen = frames(80)
        assertTrue("a little past its size: ${seen.max()}", seen.max() in 1.005f..1.03f)
        assertEquals(1f, seen.last(), 0f)
        assertSmooth(Motion.ICON_GIVES, seen)
    }

    @Test
    fun `a finger that was only passing leaves no bounce behind`() {
        push.down()
        val given = frames(3)
        assertTrue("it has given way a little: ${given.last()}", given.last() in 0.93f..0.99f)
        push.up(pushed = false)
        val seen = frames(60)
        assertTrue("never larger than it is: ${seen.max()}", seen.max() <= 1.001f)
        assertEquals(1f, seen.last(), 0f)
        assertSmooth(given.last(), seen)
    }

    @Test
    fun `a quick tap turns it around where it is, at the speed it had`() {
        push.down()
        val given = frames(4)
        push.up(pushed = true)
        val seen = frames(80)
        assertSmooth(given.last(), seen)
        assertTrue("it goes on giving way for a moment", seen[0] < given.last())
        assertEquals(1f, seen.last(), 0f)
        // And again at once, while it comes back.
        push.down()
        frames(3)
        push.up(pushed = true)
        val before = frames(2).last()
        push.down()
        assertSmooth(before, frames(20))
    }

    @Test
    fun `nothing moves for a finger that leaves what was not pushed`() {
        push.up(pushed = true)
        assertTrue(frames(5).all { it == 1f })
    }
}
