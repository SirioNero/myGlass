package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.CHASE
import io.github.sirionero.myglass.glass.Pursuit
import io.github.sirionero.myglass.glass.SLACK
import io.github.sirionero.myglass.glass.STEP
import io.github.sirionero.myglass.glass.STILL_LIGHT
import io.github.sirionero.myglass.glass.Swing
import io.github.sirionero.myglass.glass.chase
import io.github.sirionero.myglass.glass.lightAt
import io.github.sirionero.myglass.glass.pulled
import io.github.sirionero.myglass.glass.resting
import io.github.sirionero.myglass.glass.shows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** The light goes after the phone a little at every frame, and stops when it is there. */
class ChaseTest {
    private val frame = 1f / 60f

    @Test
    fun `a swing keeps its two numbers`() {
        for ((turn, speed) in listOf(0f to 0f, 1.2f to -3.5f, -0.0f to 0.0f, -1.2f to 1e-9f, Float.MAX_VALUE to -Float.MIN_VALUE)) {
            val swing = Swing(turn, speed)
            assertEquals(turn.toRawBits(), swing.turn.toRawBits())
            assertEquals(speed.toRawBits(), swing.speed.toRawBits())
        }
    }

    @Test
    fun `a light that is where it belongs stays there`() {
        var swing = Swing(0.4f, 0f)
        repeat(120) { swing = chase(swing, 0.4f, frame) }
        assertEquals(0.4f, swing.turn, 0f)
        assertEquals(0f, swing.speed, 0f)
    }

    @Test
    fun `from rest it gets there without swinging past`() {
        for (target in listOf(0.6f, -1.2f, 0.02f)) {
            var swing = Swing(0f, 0f)
            var last = 0f
            repeat(180) {
                swing = chase(swing, target, frame)
                assertTrue("always nearer: ${swing.turn} after $last", abs(swing.turn) >= abs(last))
                assertTrue("never past $target: ${swing.turn}", abs(swing.turn) <= abs(target))
                last = swing.turn
            }
            assertEquals(target, swing.turn, 1e-5f)
            assertEquals(0f, swing.speed, 1e-4f)
        }
    }

    @Test
    fun `it starts gently and is most of the way in a quarter of a second`() {
        // No jump in the first frame, which is what the old light did fifteen times a second.
        val first = chase(Swing(0f, 0f), 1f, frame)
        assertTrue("${first.turn}", first.turn > 0f && first.turn < 0.02f)
        var swing = Swing(0f, 0f)
        repeat(15) { swing = chase(swing, 1f, frame) }
        assertTrue("${swing.turn}", swing.turn > 0.75f && swing.turn < 0.85f)
    }

    @Test
    fun `a long frame ends where the short ones it stands for would have`() {
        val start = Swing(0.3f, -1.5f)
        val whole = chase(start, -0.8f, 0.1f)
        val halves = chase(chase(start, -0.8f, 0.05f), -0.8f, 0.05f)
        assertEquals(whole.turn, halves.turn, 1e-5f)
        assertEquals(whole.speed, halves.speed, 1e-4f)

        // The same second at 30, 60, 90 and 120 frames in it.
        val ends = listOf(30, 60, 90, 120).map { frames ->
            var swing = Swing(0f, 0f)
            repeat(frames) { swing = chase(swing, 1f, 1f / frames) }
            swing.turn
        }
        ends.forEach { assertEquals(ends.first(), it, 1e-4f) }
    }

    @Test
    fun `no time, time that goes back and time that is no number change nothing`() {
        val swing = Swing(0.3f, -1.5f)
        for (seconds in listOf(0f, -0.016f, Float.NaN)) {
            val after = chase(swing, 1f, seconds)
            assertEquals(swing.turn.toRawBits(), after.turn.toRawBits())
            assertEquals(swing.speed.toRawBits(), after.speed.toRawBits())
        }
    }

    @Test
    fun `behind a phone that keeps turning it trails by a sixth of a second`() {
        // Half a radian a second, for three seconds.
        val speed = 0.5f
        var swing = Swing(0f, 0f)
        var target = 0f
        repeat(180) {
            target += speed * frame
            swing = chase(swing, target, frame)
        }
        assertEquals(speed * 2f / CHASE, target - swing.turn, 0.01f)
        assertEquals(speed, swing.speed, 0.01f)
    }

    @Test
    fun `a target that moves while it is on its way is followed without a jump`() {
        var swing = Swing(0f, 0f)
        var last = swing
        for (i in 0 until 240) {
            // A hand that goes one way and then the other.
            val target = if (i < 40) 0.8f else if (i < 90) -0.3f else 0.5f
            swing = chase(swing, target, frame)
            // The light never moves more in a frame than its speed lets it: no step, however the target leaps.
            assertTrue("frame $i: ${swing.turn - last.turn}", abs(swing.turn - last.turn) < 0.12f)
            assertTrue("frame $i: speed ${swing.speed - last.speed}", abs(swing.speed - last.speed) < 3f)
            last = swing
        }
        assertEquals(0.5f, swing.turn, 1e-4f)
    }

    @Test
    fun `the light is pulled along with some slack`() {
        // Within the slack nothing moves.
        assertEquals(0.2f, pulled(0.2f, 0.2f), 0f)
        assertEquals(0.2f, pulled(0.2f, 0.2f + SLACK * 0.9f), 0f)
        assertEquals(0.2f, pulled(0.2f, 0.2f - SLACK * 0.9f), 0f)
        // Past it, it follows that far behind.
        assertEquals(0.5f - SLACK, pulled(0.2f, 0.5f), 1e-6f)
        assertEquals(-0.5f + SLACK, pulled(0.2f, -0.5f), 1e-6f)
        // A reading that is no number moves nothing.
        assertEquals(0.2f, pulled(0.2f, Float.NaN), 0f)
    }

    @Test
    fun `a hand that trembles moves nothing, one that turns is followed`() {
        // A phone held as still as a hand can: half a degree either way, fifty readings a second for ten seconds.
        var aim = pulled(0f, 0.3f)
        val held = aim
        for (i in 0 until 500) {
            aim = pulled(aim, 0.3f - SLACK + 0.009f * sin(i * 1.3f))
            assertEquals(held, aim, 0f)
        }
        // The phone turns one way: the light follows, a slack behind and never back.
        var last = aim
        for (i in 1..100) {
            val told = 0.3f + i * 0.006f
            aim = pulled(aim, told + 0.002f * sin(i * 2.1f))
            assertTrue(aim >= last)
            assertTrue(told - aim < SLACK + 0.004f)
            last = aim
        }
        // It turns back: the light waits for the slack to be taken up the other way, then follows again.
        val turned = aim
        aim = pulled(aim, turned - SLACK)
        assertEquals(turned, aim, 0f)
        aim = pulled(aim, turned - 0.1f)
        assertEquals(turned - 0.1f + SLACK, aim, 1e-6f)
    }

    @Test
    fun `it rests when it is there and slow, and not before`() {
        assertTrue(resting(Swing(0.5f, 0f), 0.5f))
        assertTrue(resting(Swing(0.5021f, -0.01f), 0.5f))
        assertFalse("still far", resting(Swing(0.45f, 0f), 0.5f))
        assertFalse("there, but on its way through", resting(Swing(0.5f, 0.4f), 0.5f))
    }

    @Test
    fun `the glass is drawn again only for a turn that can be seen`() {
        assertFalse(shows(0.2f, 0.2f))
        assertFalse(shows(0.2f, 0.2f + STEP * 0.9f))
        assertFalse(shows(0.2f, 0.2f - STEP * 0.9f))
        assertTrue(shows(0.2f, 0.2f + STEP * 1.1f))
        assertTrue(shows(0.2f, 0.2f - STEP * 1.1f))
        // A step is less than the light moves in one frame of a real turn, so a real turn is drawn at every frame.
        assertTrue(STEP < 0.5f * frame)
        // And less than the slack: what sets the light off is always shown.
        assertTrue(STEP < SLACK)
    }

    /** A turn of the phone as the screen sees it: the frames it ran for, and whether each drew the glass again. */
    private class Run(val drew: List<Boolean>, val light: Pursuit) {
        val frames get() = drew.size
        val drawn get() = drew.count { it }
    }

    /**
     * The phone is at [told] at each frame, at [fps] frames a second, and the light starts at rest, upright. As on
     * the phone, frames are asked for only while the light is on its way, and the first of them finds that no
     * time has gone by.
     */
    private fun run(fps: Int, frames: Int, light: Pursuit = Pursuit(), told: (Int) -> Float): Run {
        val drew = ArrayList<Boolean>()
        var going = false
        for (i in 0 until frames) {
            val starts = light.told(told(i)) && !going
            if (!starts && !going) continue
            val shown = light.shown
            going = light.frame(if (starts) 0f else 1f / fps)
            drew += light.shown != shown
        }
        return Run(drew, light)
    }

    @Test
    fun `a turn of the phone is over in a second, and then nothing runs`() {
        for (target in listOf(0.6f, -1.2f, 0.05f)) {
            // The phone turns at once and stays there for five seconds.
            val run = run(60, 300) { target }
            assertTrue("it ran ${run.frames} frames to $target", run.frames in 8..60)
            assertTrue(run.drawn < run.frames)
            // Where it stopped is where it belongs, to less than anyone can see.
            assertEquals(target, run.light.turn, SLACK + 0.003f)
            assertEquals(run.light.turn, run.light.shown, STEP)
            // And it asks for nothing more, as long as the phone stays there.
            assertFalse(run.light.told(target))
        }
    }

    @Test
    fun `a phone lying still runs nothing`() {
        val run = run(60, 600) { i -> 0.004f * sin(i * 0.7f) }
        assertEquals(0, run.frames)
        assertEquals(0f, run.light.shown, 0f)
        // Nor one held at an angle by a hand that trembles: the light takes up that much of the slack once, a
        // step too small to see, and then stays.
        val held = run(60, 300) { 0.4f }.light
        val once = run(60, 600, held) { i -> 0.4f + 0.004f * sin(i * 0.7f) }
        assertTrue("${once.frames} frames, ${once.drawn} drawn", once.frames < 20 && once.drawn <= 1)
        val after = run(60, 600, held) { i -> 0.4f + 0.004f * sin(i * 0.7f) }
        assertEquals(0, after.frames)
    }

    @Test
    fun `a real turn is drawn at every frame, a slow sway a few times a second`() {
        // Thirty degrees in half a second: once it is under way, every frame of it is drawn.
        val quick = run(120, 60) { i -> 0.6f * (i + 1) / 60f }
        assertTrue("it ran ${quick.frames} frames", quick.frames > 55)
        assertTrue("${quick.drew}", quick.drew.drop(16).all { it })
        // A degree a second, for ten seconds: the light follows all the way, in steps too small to see.
        val slow = run(120, 1200) { i -> 0.021f * i / 120f }
        assertTrue("it ran ${slow.frames} frames", slow.frames > 1000)
        assertTrue("${slow.drawn} draws in ten seconds", slow.drawn in 30..60)
        assertEquals(0.21f, slow.light.shown, SLACK + STEP + 0.005f)
    }

    @Test
    fun `a light that was stopped sets off again from where it was`() {
        val light = Pursuit()
        // Half way through a turn the Home goes away.
        assertTrue(light.told(0.8f))
        repeat(10) { light.frame(frame) }
        val there = light.turn
        assertTrue(there > 0.1f && there < 0.7f)
        light.halt()
        assertEquals(there, light.turn, 0f)
        // Back, it goes on from there, gently: it had stopped.
        assertTrue(light.told(0.8f))
        light.frame(frame)
        assertTrue(light.turn > there && light.turn - there < 0.02f)
        repeat(120) { light.frame(frame) }
        assertEquals(0.8f, light.turn, SLACK + 0.003f)

        light.reset()
        assertEquals(0f, light.turn, 0f)
        assertEquals(0f, light.shown, 0f)
        assertFalse(light.told(0.004f))
    }

    @Test
    fun `a phone held upright has the still light`() {
        assertEquals(STILL_LIGHT, lightAt(0f))
    }

    @Test
    fun `the light turns round the screen as the phone does, and stays as bright`() {
        val length = hypot(STILL_LIGHT.x, STILL_LIGHT.y)
        for (turn in listOf(-1.2f, -0.4f, 0.012f, 0.3f, 1.2f)) {
            val light = lightAt(turn)
            // As the light has always been worked out.
            assertEquals(STILL_LIGHT.x * cos(turn) - STILL_LIGHT.y * sin(turn), light.x, 0f)
            assertEquals(STILL_LIGHT.x * sin(turn) + STILL_LIGHT.y * cos(turn), light.y, 0f)
            assertEquals(length, hypot(light.x, light.y), 1e-5f)
        }
        // A quarter turn puts what came from the top left at the top right.
        val quarter = lightAt((Math.PI / 2).toFloat())
        assertEquals(-STILL_LIGHT.y, quarter.x, 1e-6f)
        assertEquals(STILL_LIGHT.x, quarter.y, 1e-6f)
    }
}
