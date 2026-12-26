package io.github.sirionero.myglass

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.unit.Velocity
import io.github.sirionero.myglass.home.From
import io.github.sirionero.myglass.home.Pulled
import io.github.sirionero.myglass.home.Sheet
import io.github.sirionero.myglass.home.dragged
import io.github.sirionero.myglass.home.eased
import io.github.sirionero.myglass.home.felt
import io.github.sirionero.myglass.home.opens
import io.github.sirionero.myglass.home.scrollsAlone
import io.github.sirionero.myglass.home.twice
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The list of the apps goes with the finger, and when it is let go it ends where the finger meant. */
class SheetTest {
    // The ways and the speed that decides, in the pixels of a screen with two of them to a dp.
    private val up = 640f
    private val down = 400f
    private val flick = 2000f

    /** From the field of the search down to its button. */
    private val away = 1388f
    private val shut = Pulled(0f, From.Below)

    private fun drag(from: Pulled, vararg steps: Float, only: From? = null) = steps.fold(from) { at, by -> dragged(at, by, up, down, only) }

    @Test
    fun `the list goes as far as the finger, from its first pixel`() {
        assertEquals(1f, drag(shut, -1f).open * up, 1e-3f)
        assertEquals(37f, drag(shut, -10f, -20f, -7f).open * up, 1e-3f)
        assertEquals("and back with it", 12f, drag(shut, -37f, 25f).open * up, 1e-3f)
        assertEquals(From.Below, drag(shut, -37f).from)
    }

    @Test
    fun `the other way it is the search that comes`() {
        val search = drag(shut, 30f)
        assertEquals(From.Above, search.from)
        assertEquals(30f, search.open * down, 1e-3f)
        assertEquals(10f, drag(search, -20f).open * down, 1e-3f)
    }

    @Test
    fun `a finger that changes its mind goes through the closed Home`() {
        val other = drag(shut, 30f, -50f)
        assertEquals(From.Below, other.from)
        assertEquals("what is left of the step brings the other one", 20f, other.open * up, 1e-3f)
        assertEquals(0f, drag(shut, 30f, -30f).open, 1e-6f)
    }

    @Test
    fun `a list that was open goes no farther than the closed Home`() {
        val open = Pulled(1f, From.Below)
        assertEquals(Pulled(0f, From.Below), drag(open, 700f, only = From.Below))
        assertEquals("and comes back at once", 10f, drag(open, 700f, -10f, only = From.Below).open * up, 1e-3f)
        assertEquals(Pulled(0f, From.Above), drag(Pulled(0.5f, From.Above), -900f, only = From.Above))
    }

    @Test
    fun `past the end the finger goes on alone, and the list comes back with it at once`() {
        assertEquals(1f, drag(shut, -900f).open, 0f)
        assertEquals(1f - 10f / up, drag(shut, -900f, 10f).open, 1e-5f)
        // Caught where its spring had carried it, a little farther.
        val far = Pulled(1.02f, From.Below)
        assertEquals("it doesn't jump", 1.02f, drag(far, 0f).open, 1e-5f)
        assertEquals("nor goes farther", 1.02f, drag(far, -10f).open, 1e-5f)
        assertEquals(1.02f - 10f / up, drag(far, 10f).open, 1e-5f)
    }

    @Test
    fun `a quick finger decides, wherever the list is`() {
        assertTrue(opens(Pulled(0.05f, From.Below), -2100f, flick))
        assertFalse(opens(Pulled(0.95f, From.Below), 2100f, flick))
        assertTrue("the search opens downwards", opens(Pulled(0.05f, From.Above), 2100f, flick))
        assertFalse(opens(Pulled(0.95f, From.Above), -2100f, flick))
    }

    @Test
    fun `one that stands still leaves it to where it is`() {
        for (from in From.entries) {
            assertTrue(opens(Pulled(0.51f, from), 0f, flick))
            assertFalse(opens(Pulled(0.5f, from), 0f, flick))
        }
    }

    @Test
    fun `in between, where it was going counts as much as where it is`() {
        // A light flick on a list that has just come out, which is how most people open it.
        assertTrue(opens(Pulled(0.3f, From.Below), -0.6f * flick, flick))
        assertFalse(opens(Pulled(0.3f, From.Below), -0.2f * flick, flick))
        assertFalse("not all the way, and on its way back", opens(Pulled(0.6f, From.Below), 0.4f * flick, flick))
        assertTrue("open, a small shake doesn't close it", opens(Pulled(0.9f, From.Below), 0.4f * flick, flick))
        assertTrue(opens(Pulled(0.3f, From.Above), 0.6f * flick, flick))
        assertFalse(opens(Pulled(0.6f, From.Above), -0.4f * flick, flick))
    }

    @Test
    fun `of the search that is pulled away the way of the finger is felt, and not how near it is to its button`() {
        assertEquals("in its place", 1f, felt(1f, away, down), 0f)
        for (far in listOf(1f, 100f, 200f, 399f)) assertEquals("$far", 1f - far / down, felt(1f - far / away, away, down), 1e-4f)
        for (far in listOf(400f, 700f, away)) assertEquals("$far", 0f, felt(1f - far / away, away, down), 1e-4f)
        assertEquals("with a way as long as that of the finger it is how open it is", 0.3f, felt(0.3f, down, down), 1e-6f)
    }

    @Test
    fun `a spring that arrives with a rush shows only a little of it`() {
        for (value in listOf(0f, 0.3f, 1f)) assertEquals(value, eased(value), 0f)
        assertEquals("never under the closed Home", 0f, eased(-0.4f), 0f)
        assertEquals("a little past the end, as it is", 1.001f, eased(1.001f), 1e-4f)
        var last = 1f
        for (i in 1..200) {
            val now = eased(1f + i / 100f)
            assertTrue("always farther", now >= last)
            assertTrue("never too far: $now", now <= 1.03f)
            last = now
        }
    }

    /** A sheet with frames that come when they are told to, 8 milliseconds apart. */
    private inner class Bench {
        private val frames = BroadcastFrameClock()
        private val scope = CoroutineScope(Dispatchers.Unconfined + frames)
        private var time = 1_000_000_000L
        var ticks = 0
        var stirs = 0
        val sheet = Sheet(scope, up, down, flick, { time }, { stirs++ }) { ticks++ }

        /** In the time of the touches. */
        val now get() = time / 1_000_000

        fun frame() {
            time += 8_000_000L
            frames.sendFrame(time)
        }

        /** Until nothing asks for a frame any more; how many there were. */
        fun settle(each: () -> Unit = {}): Int {
            var count = 0
            while (frames.hasAwaiters) {
                frame()
                each()
                assertTrue("it never stops", ++count < 1000)
            }
            return count
        }

        fun fling(speed: Float): Velocity {
            var taken = Velocity.Zero
            scope.launch { taken = sheet.scroll.onPreFling(Velocity(0f, speed)) }
            return taken
        }

        fun scroll(by: Float) = sheet.scroll.onPreScroll(Offset(0f, by), NestedScrollSource.UserInput).y

        fun left(by: Float) = sheet.scroll.onPostScroll(Offset.Zero, Offset(0f, by), NestedScrollSource.UserInput).y

        /** What Android finds to scroll [apps] with, when there is no finger. */
        fun asked(apps: ScrollableState) = SemanticsConfiguration().apply { scrollsAlone(apps, scope) }
    }

    private fun open(search: Boolean = false) = Bench().also {
        it.sheet.open(search)
        it.settle()
    }

    /** The search in its place, with its button far below. */
    private fun search() = Bench().also {
        it.sheet.away = away
        it.sheet.open(true)
        it.settle()
    }

    /** The same, once it has been sent away and has gone some of its way. */
    private fun leaving() = search().also {
        it.sheet.close()
        repeat(8) { _ -> it.frame() }
        assertTrue("${it.sheet.open}", it.sheet.open in 0.2f..0.8f)
    }

    @Test
    fun `let go past the middle it opens, and stays`() = with(Bench()) {
        sheet.take()
        sheet.drag(-0.6f * up)
        assertTrue(sheet.held && sheet.out)
        assertFalse("not while the finger has it", sheet.wanted)
        sheet.letGo(0f)
        assertTrue(sheet.wanted && !sheet.held)
        val count = settle()
        assertEquals(1f, sheet.open, 0f)
        assertTrue("in half a second at most: $count frames", count in 10..62)
        assertFalse("the keyboard is for the search", sheet.typing)
    }

    @Test
    fun `let go before the middle it closes, and nothing is left of it`() = with(Bench()) {
        sheet.take()
        sheet.drag(-0.4f * up)
        sheet.letGo(0f)
        assertFalse(sheet.wanted)
        settle { assertTrue(sheet.open >= 0f) }
        assertEquals(0f, sheet.open, 0f)
        assertFalse(sheet.out)
    }

    @Test
    fun `the spring sets off at the speed of the finger`() = with(Bench()) {
        sheet.take()
        sheet.drag(-100f)
        val before = sheet.open
        // Three pixels a millisecond: 24 in a frame.
        sheet.letGo(-3000f)
        assertEquals("where the finger left it", before, sheet.open, 1e-5f)
        frame()
        assertEquals("the spring adds little of its own", 24f, (sheet.open - before) * up, 4f)
        settle()
        assertEquals(1f, sheet.open, 0f)
    }

    @Test
    fun `however fast the finger, it hardly goes past its place`() = with(Bench()) {
        sheet.take()
        sheet.drag(-0.5f * up)
        sheet.letGo(-20_000f)
        settle { assertTrue("${sheet.open}", sheet.open <= 1.03f) }
        assertEquals(1f, sheet.open, 0f)
    }

    @Test
    fun `pulled down it is the search, with the keyboard once it is let go`() = with(Bench()) {
        sheet.take()
        sheet.drag(0.7f * down)
        assertEquals(From.Above, sheet.from)
        assertFalse(sheet.typing)
        sheet.letGo(0f)
        assertTrue(sheet.typing)
        assertEquals("open, it leaves downwards as always", From.Below, sheet.from)
        assertEquals("which moves nothing", 0.7f, sheet.open, 1e-5f)
        settle()
        assertTrue("and still waits for a text", sheet.focus && sheet.typing)
        sheet.close()
        assertFalse(sheet.typing)
        settle()
        assertEquals(0f, sheet.open, 0f)
    }

    @Test
    fun `it is caught in the middle of its spring, where it is`() = with(Bench()) {
        sheet.open(false)
        repeat(8) { frame() }
        val there = sheet.open
        assertTrue("$there", there > 0.1f && there < 0.95f)
        sheet.take()
        assertEquals(there, sheet.open, 0f)
        settle()
        assertEquals("the spring is over", there, sheet.open, 0f)
        sheet.drag(0.05f * up)
        assertEquals(there - 0.05f, sheet.open, 1e-5f)
        sheet.letGo(3000f)
        settle()
        assertEquals(0f, sheet.open, 0f)
    }

    /** How open it is at each frame until it rests, once something has [set] it off. */
    private fun Bench.frames(set: Sheet.() -> Unit): List<Float> = buildList {
        sheet.set()
        settle { add(sheet.open) }
    }

    @Test
    fun `the search rises with a spring of its own, that doesn't go past its place, and is there as soon as nobody sees it move`() {
        val list = Bench().frames { open(false) }
        val search = Bench().run {
            sheet.away = away
            frames { open(true) }
        }
        assertTrue("that of the list does, a little", list.max() > 1f)
        assertEquals("nobody would see the field do it, but only that it stops short", 1f, search.max(), 0f)
        assertEquals("it only gets nearer", search.sorted(), search)
        assertTrue("a dp from there in half a second: ${search.indexOfFirst { (1f - it) * away < 2f }}", (1f - search[64]) * away < 2f)
        assertTrue("and then soon there: ${search.size}", search.size <= 75)
    }

    @Test
    fun `but it goes back as soon as the list does, sent away or let go`() {
        // Until then a finger that comes waits for the Home.
        val ways = listOf(
            open().frames { close() } to search().frames { close() },
            open().frames { take(); drag(0.6f * up); letGo(0f) } to search().frames { take(); drag(0.6f * this@SheetTest.away); letGo(0f) },
        )
        for ((list, search) in ways) {
            assertEquals("in as many frames", list.size, search.size)
            for ((frame, both) in list.zip(search).withIndex()) assertEquals("$frame", both.first, both.second, 1e-5f)
        }
    }

    @Test
    fun `sent back while it moves, it turns without a jolt`() = with(Bench()) {
        sheet.open(false)
        repeat(6) { frame() }
        val a = sheet.open
        frame()
        val b = sheet.open
        sheet.close()
        frame()
        val c = sheet.open
        assertTrue("still on its way for a moment: $a $b $c", c > b)
        assertTrue("a little slower", c - b < b - a)
        settle()
        assertEquals(0f, sheet.open, 0f)
    }

    @Test
    fun `the finger feels it when it has changed what will happen, and only then`() = with(Bench()) {
        sheet.take()
        repeat(4) { sheet.drag(-0.1f * up) }
        assertEquals(0, ticks)
        repeat(3) { sheet.drag(-0.1f * up) }
        assertEquals("past the middle", 1, ticks)
        repeat(4) { sheet.drag(0.1f * up) }
        assertEquals("and back", 2, ticks)
        sheet.letGo(0f)
        settle()
        assertEquals("as it already knew", 2, ticks)
        sheet.take()
        sheet.drag(-20f)
        sheet.letGo(-5000f)
        assertEquals("a quick one hears it as it leaves", 3, ticks)
        settle()
        sheet.close()
        settle()
        assertEquals("the Back key is not a finger on the list", 3, ticks)
    }

    @Test
    fun `sent away from under a finger, that finger has nothing any more`() = with(Bench()) {
        sheet.take()
        sheet.drag(-0.8f * up)
        sheet.close()
        assertEquals(0f, sheet.drag(-0.1f * up), 0f)
        sheet.letGo(-9000f)
        assertFalse(sheet.wanted)
        settle()
        assertEquals(0f, sheet.open, 0f)
        assertFalse(sheet.out)
    }

    @Test
    fun `behind an app that opens it is closed at once`() = with(open()) {
        sheet.shut()
        assertEquals(0f, sheet.open, 0f)
        assertFalse(sheet.wanted || sheet.out || sheet.typing || sheet.held)
        assertEquals("with nothing left to move", 0, settle())
    }

    @Test
    fun `the apps scroll as always while the list is in its place`() = with(open()) {
        assertEquals(0f, scroll(-30f), 0f)
        assertEquals(0f, scroll(30f), 0f)
        assertEquals("what is left at the bottom is not for the list", 0f, left(-30f), 0f)
        assertEquals(Velocity.Zero, fling(-4000f))
        assertEquals(1f, sheet.open, 0f)
    }

    @Test
    fun `the apps at their top, the list goes down with the finger`() = with(open()) {
        assertEquals("all of it", 50f, left(50f), 0f)
        assertEquals(1f - 50f / up, sheet.open, 1e-5f)
        assertEquals("then before the apps", 14f, scroll(14f), 0f)
        assertEquals(1f - 64f / up, sheet.open, 1e-5f)
        // Back up: first the list in its place, then the apps.
        assertEquals(-40f, scroll(-40f), 0f)
        assertEquals("only what was missing", -24f, scroll(-100f), 1e-2f)
        assertEquals(1f, sheet.open, 1e-6f)
        assertEquals(0f, scroll(-10f), 0f)
        assertEquals("a fling is then for the apps", Velocity.Zero, fling(-4000f))
        settle()
        assertTrue(sheet.wanted && !sheet.held)
        assertEquals(1f, sheet.open, 0f)
    }

    @Test
    fun `flung down from there it closes, and the apps don't move`() = with(open()) {
        left(60f)
        assertEquals(Velocity(0f, 5000f), fling(5000f))
        assertFalse(sheet.wanted)
        settle()
        assertEquals(0f, sheet.open, 0f)
    }

    @Test
    fun `let go near its place it goes back there`() = with(open()) {
        left(60f)
        fling(0f)
        assertTrue(sheet.wanted)
        settle()
        assertEquals(1f, sheet.open, 0f)
        assertEquals(0, ticks)
    }

    @Test
    fun `what a finger was scrolling goes from under it, and with it the finger lets go`() {
        for ((far, stays) in listOf(0.2f to true, 0.7f to false)) with(open(search = true)) {
            sheet.found = true
            left(far * up)
            assertTrue(sheet.held)
            sheet.found = false
            assertFalse(sheet.held)
            assertEquals("to the end that is nearer", stays, sheet.wanted)
            settle()
            assertEquals(if (stays) 1f else 0f, sheet.open, 0f)
        }
        // One that has the sheet itself in its hands has it still: it will say so when it goes.
        with(open(search = true)) {
            sheet.found = true
            left(0.2f * up)
            fling(0f)
            settle()
            sheet.take()
            sheet.drag(0.3f * up)
            sheet.found = false
            assertTrue(sheet.held)
            assertEquals(0.7f, sheet.open, 1e-5f)
        }
    }

    @Test
    fun `a page asked for without a finger scrolls the apps as far as they go, and nothing else`() = with(open()) {
        var at = 300f
        val apps = ScrollableState { by -> (at + by).coerceIn(0f, 900f).let { to -> (to - at).also { at = to } } }
        val asked = asked(apps)
        assertTrue(asked[SemanticsActions.ScrollBy].action!!(0f, -800f))
        assertTrue("it takes its time", settle() > 10)
        assertEquals(0f, at, 0f)
        // For a long screenshot at once: it has to know how much there was.
        val got = runBlocking { listOf(700f, 700f, -2000f).map { asked[SemanticsActions.ScrollByOffset](Offset(0f, it)).y } }
        assertEquals(listOf(700f, 200f, -900f), got)
        assertEquals(1f, sheet.open, 0f)
        assertFalse(sheet.held)
    }

    @Test
    fun `a wheel or a key, which never let go, scroll the apps and nothing else`() = with(open()) {
        sheet.finger = false
        assertEquals("what is left of a step at the top is of nobody", 0f, left(50f), 0f)
        assertFalse(sheet.held)
        assertEquals(1f, sheet.open, 0f)
        sheet.close()
        repeat(6) { frame() }
        val there = sheet.open
        assertTrue("$there", there > 0.1f && there < 0.9f)
        assertEquals("nor do they stop a list that moves", 0f, scroll(50f), 0f)
        assertFalse(sheet.held)
        settle()
        assertEquals(0f, sheet.open, 0f)
        // And a finger is always a finger.
        sheet.open(false)
        settle()
        sheet.finger = true
        assertEquals(50f, left(50f), 0f)
        assertTrue(sheet.held)
    }

    @Test
    fun `a search all but in its place is pulled away from where it is`() = with(Bench()) {
        sheet.away = away
        sheet.open(true)
        assertEquals("nobody has it on the way it is pulled down", From.Below, sheet.from)
        repeat(60) { if (sheet.open < 0.98f) frame() }
        val there = sheet.open
        assertTrue("$there", there in 0.98f..0.9999f)
        assertEquals("the apps can scroll already", 0f, scroll(-10f), 0f)
        left(10f)
        assertEquals(there - 10f / away, sheet.open, 1e-5f)
    }

    @Test
    fun `who takes the search away is a finger that brings it down, and not one that goes up as it arrives`() {
        // The keyboard leaves with the first, and not with the other.
        for (after in listOf(1, 20, 40, 60, 200)) with(Bench()) {
            sheet.away = away
            sheet.open(true)
            repeat(after) { frame() }
            sheet.take()
            assertFalse("$after: only held", sheet.lowered)
            repeat(4) { sheet.drag(-8f) }
            assertFalse("$after: it goes up with it, or alone", sheet.lowered)
            sheet.drag(2f)
            assertTrue("$after: and down", sheet.lowered)
            sheet.letGo(0f)
            settle()
            sheet.take()
            assertFalse("$after: another finger has not done it yet", sheet.lowered)
        }
    }

    @Test
    fun `the search is pulled away point by point along its own way, and the way of the finger decides`() {
        for ((far, stays) in listOf(40f to true, 190f to true, 210f to false, 800f to false, 1380f to false)) with(search()) {
            sheet.take()
            repeat(10) { assertEquals("all of the step", far / 10, sheet.drag(far / 10), 1e-2f) }
            assertEquals("as far from its place as the finger has gone", 1f - far / away, sheet.open, 1e-5f)
            assertTrue(sheet.focus && sheet.typing)
            assertEquals("felt once, when it changes what will happen", if (stays) 0 else 1, ticks)
            sheet.letGo(0f)
            assertEquals("$far", stays, sheet.wanted)
            assertEquals("as it already knew", if (stays) 0 else 1, ticks)
            settle()
            assertEquals(if (stays) 1f else 0f, sheet.open, 0f)
        }
        // There and back: it is again as if nothing had happened.
        with(search()) {
            sheet.take()
            sheet.drag(300f)
            sheet.drag(-250f)
            assertEquals(2, ticks)
            sheet.letGo(0f)
            assertTrue(sheet.wanted && sheet.typing)
        }
    }

    @Test
    fun `a quick finger decides for the search too, wherever that is`() {
        for (far in listOf(10f, 150f, 700f, 1300f)) for ((speed, stays) in listOf(2100f to false, -2100f to true)) with(search()) {
            sheet.take()
            sheet.drag(far)
            sheet.letGo(speed)
            assertEquals("$far at $speed", stays, sheet.wanted)
            settle()
            assertEquals(if (stays) 1f else 0f, sheet.open, 0f)
        }
    }

    @Test
    fun `let go, the search sets off at the speed of the finger along that way`() = with(search()) {
        sheet.take()
        // Where the spring has little of its own to add.
        sheet.drag(1200f)
        val before = sheet.open
        sheet.letGo(3000f)
        assertEquals(before, sheet.open, 1e-5f)
        frame()
        assertEquals(24f, (before - sheet.open) * away, 3f)
    }

    @Test
    fun `let go to open, it goes on from where it is at the speed it had`() = with(Bench()) {
        sheet.away = away
        sheet.take()
        sheet.drag(0.9f * down)
        val before = sheet.open
        sheet.letGo(1200f)
        assertEquals(before, sheet.open, 0f)
        frame()
        // Three thousandths of the way of that finger in a millisecond, of that way and not of the longer one back.
        assertEquals(0.024f, sheet.open - before, 0.004f)
    }

    @Test
    fun `caught before it has arrived, touched or pulled, the search goes with the finger along the same way`() {
        for (touched in listOf(true, false)) with(Bench()) {
            sheet.away = away
            if (touched) {
                sheet.open(true)
                assertTrue("the keyboard is asked for at once", sheet.typing)
            } else {
                sheet.take()
                sheet.drag(0.6f * down)
                assertFalse("not before it is let go", sheet.typing)
                sheet.letGo(0f)
                assertTrue(sheet.typing)
            }
            repeat(6) { frame() }
            val there = sheet.open
            assertTrue("$there", there in 0.1f..0.95f)
            sheet.take()
            assertEquals("it doesn't jump", there, sheet.open, 0f)
            assertEquals(60f, sheet.drag(60f), 1e-2f)
            assertEquals(there - 60f / away, sheet.open, 1e-5f)
            sheet.drag(-30f)
            assertEquals(there - 30f / away, sheet.open, 1e-5f)
            sheet.letGo(-3000f)
            settle()
            assertTrue(sheet.focus && sheet.typing)
            assertEquals(1f, sheet.open, 0f)
        }
    }

    @Test
    fun `one that is let go too early goes back up the way it came, and can be taken again`() = with(Bench()) {
        sheet.away = away
        sheet.take()
        sheet.drag(0.45f * down)
        sheet.letGo(0f)
        assertFalse(sheet.wanted || sheet.typing)
        repeat(3) { frame() }
        val there = sheet.open
        assertTrue("$there", there in 0.1f..0.44f)
        sheet.take()
        assertTrue(sheet.held)
        sheet.drag(0.4f * down)
        assertEquals("the same gesture still", there + 0.4f, sheet.open, 1e-5f)
        sheet.letGo(0f)
        assertTrue(sheet.wanted && sheet.focus && sheet.typing)
    }

    @Test
    fun `a finger that comes while the search goes away waits for the Home, and brings from there what it goes for`() {
        for (goesUp in listOf(true, false)) with(leaving()) {
            // Twice in a row, as who opens and closes it to see.
            repeat(2) {
                sheet.take()
                assertFalse("it has nothing yet", sheet.held)
                for (by in listOf(-90f, 60f, -45f)) {
                    val before = sheet.open
                    assertEquals(0f, sheet.drag(by), 0f)
                    assertEquals("and moves nothing", before, sheet.open, 0f)
                    frame()
                    assertTrue("which goes on by itself", sheet.open < before)
                }
                settle()
                assertTrue("the Home is back, and the finger has it", sheet.held)
                assertTrue(sheet.open == 0f && !sheet.focus && !sheet.out && !sheet.wanted)
                sheet.drag(if (goesUp) -0.6f * up else 0.6f * down)
                assertEquals(0.6f, sheet.open, 1e-5f)
                assertEquals("the list of the apps, or the search", !goesUp, sheet.focus)
                sheet.letGo(0f)
                assertTrue(sheet.wanted)
                assertEquals("which comes with its keyboard", !goesUp, sheet.typing)
                settle()
                assertEquals(1f, sheet.open, 0f)
                sheet.close()
                if (goesUp) {
                    // The list is taken on its way out, as it always was.
                    repeat(8) { frame() }
                    sheet.take()
                    assertTrue(sheet.held)
                    sheet.letGo(9000f)
                    settle()
                    sheet.open(true)
                    settle()
                    sheet.close()
                }
                repeat(8) { frame() }
                assertTrue("${sheet.open}", sheet.open in 0.2f..0.8f)
            }
        }
    }

    @Test
    fun `the same finger, when it is on what was found, waits too and scrolls nothing`() = with(leaving()) {
        sheet.found = true
        assertEquals("all of the step, which moves nothing", -30f, scroll(-30f), 0f)
        assertEquals(30f, left(30f), 0f)
        assertFalse(sheet.held)
        settle()
        assertTrue(sheet.held)
        assertEquals(-200f, scroll(-200f), 1e-2f)
        assertEquals(200f / up, sheet.open, 1e-5f)
        assertFalse(sheet.focus)
        // What it was scrolling goes with the words, once the search is gone: nothing else would say that it has let go.
        sheet.found = false
        assertFalse(sheet.held)
        settle()
        assertFalse(sheet.out)
    }

    @Test
    fun `a finger that is gone before the Home is back has had nothing`() {
        val gone = listOf<Bench.() -> Unit>(
            { sheet.take(); sheet.drag(-80f); sheet.letGo(-9000f) },
            { scroll(-80f); fling(-9000f) },
            { sheet.found = true; scroll(-80f); sheet.found = false },
        )
        for (finger in gone) with(leaving()) {
            finger()
            assertFalse(sheet.wanted || sheet.held)
            settle()
            assertFalse(sheet.wanted || sheet.held || sheet.out)
            assertEquals(0f, sheet.drag(-80f), 0f)
            assertEquals("with nothing left to move", 0, settle())
        }
        // Nor has one that was waiting, once something else has said where the search goes.
        for ((to, says) in listOf<Pair<Float, Sheet.() -> Unit>>(1f to { open(true) }, 0f to { shut() }, 1f to { reopen(true, true) })) with(leaving()) {
            sheet.take()
            sheet.says()
            settle()
            assertFalse(sheet.held)
            assertEquals(0f, sheet.drag(-80f), 0f)
            assertEquals(to, sheet.open, 0f)
        }
    }

    @Test
    fun `the button is on the Home or on its way to be the field, and the Home goes down with the finger`() = with(Bench()) {
        fun told(searched: Float, travels: Boolean, returns: Boolean) = assertEquals(Triple(searched, travels, returns), Triple(sheet.searched, sheet.travels, sheet.returns))
        sheet.away = away
        told(0f, false, false)
        sheet.take()
        for (far in listOf(1f, 40f, 90f, 399f)) {
            sheet.drag(far - sheet.open * down)
            assertEquals("the Home, as far as the finger", far, sheet.searched * down, 1e-3f)
            assertTrue(sheet.travels && !sheet.returns)
        }
        // Back where it began, and still held: there is the button again, and only that.
        sheet.drag(-399f)
        told(0f, false, false)
        // The other way it is the list, and the button goes with the Home.
        sheet.drag(-200f)
        told(0f, false, false)
        sheet.letGo(9000f)
        settle()
        sheet.take()
        sheet.drag(300f)
        sheet.letGo(6000f)
        settle { assertTrue("${sheet.searched}", sheet.searched in 0.7f..1f && sheet.travels && !sheet.returns) }
        told(1f, true, false)
        sheet.close()
        told(1f, true, true)
        settle { assertEquals("both until the button is there", sheet.open > 0f, sheet.travels && sheet.returns) }
        told(0f, false, false)
        // The list that closes leaves the button where it is.
        sheet.open(false)
        settle()
        sheet.close()
        repeat(5) { frame() }
        told(0f, false, false)
    }

    @Test
    fun `the Home is gone as soon behind the one as behind the other, but for the search most of it goes at once`() {
        // As far as a finger has gone in dp, and what is left of the Home by then.
        for ((far, left) in listOf(0f to 1f, 12f to 0.58f, 18f to 0.41f, 25f to 0.25f, 50f to 0f, 120f to 0f)) with(Bench()) {
            sheet.take()
            sheet.drag(far / 200f * down)
            assertEquals("the search, at $far", left, sheet.behind, 0.005f)
        }
        for (part in listOf(0f, 0.1f, 0.2f, 0.25f, 0.5f)) with(Bench()) {
            sheet.take()
            sheet.drag(-part * up)
            assertEquals("the list, which goes with the finger and has nothing over the Home yet", (1f - part * 4).coerceAtLeast(0f), sheet.behind, 1e-5f)
        }
        with(search()) {
            assertEquals(0f, sheet.behind, 0f)
            sheet.close()
            var before = 0f
            settle {
                assertTrue("it only comes back", sheet.behind >= before)
                before = sheet.behind
            }
            assertEquals("all of it", 1f, sheet.behind, 0f)
        }
    }

    @Test
    fun `a way that changes while the search is out moves nothing, and counts from the next time`() = with(search()) {
        sheet.take()
        sheet.drag(300f)
        val there = sheet.open
        sheet.away = 900f
        assertEquals(there, sheet.open, 0f)
        sheet.drag(100f)
        assertEquals(1f - 400f / away, sheet.open, 1e-5f)
        sheet.letGo(9000f)
        settle()
        sheet.take()
        sheet.drag(0.7f * down)
        sheet.letGo(0f)
        settle()
        sheet.take()
        sheet.drag(90f)
        assertEquals(0.9f, sheet.open, 1e-5f)
    }

    @Test
    fun `touched or pulled down it is the search alone, and pulled up all the apps`() = with(Bench()) {
        assertFalse(sheet.focus)
        sheet.open(true)
        assertTrue(sheet.focus)
        settle()
        assertTrue("in its place too", sheet.focus && sheet.from == From.Below)
        sheet.shut()
        sheet.open(false)
        assertFalse(sheet.focus)
        settle()
        assertFalse(sheet.focus)
        sheet.shut()
        sheet.take()
        assertFalse("not before the finger has gone one way", sheet.focus)
        sheet.drag(3f)
        assertTrue(sheet.focus)
        sheet.drag(0.7f * down)
        sheet.letGo(0f)
        assertTrue(sheet.focus)
        settle()
        assertTrue(sheet.focus)
        sheet.shut()
        sheet.take()
        repeat(7) {
            sheet.drag(-0.1f * up)
            assertFalse(sheet.focus)
        }
        sheet.letGo(0f)
        settle()
        assertFalse(sheet.focus)
    }

    @Test
    fun `a finger that changes its mind through the closed Home changes that too`() = with(Bench()) {
        sheet.take()
        sheet.drag(40f)
        assertTrue(sheet.focus)
        sheet.drag(-40f)
        assertFalse("there is nothing out", sheet.focus)
        sheet.drag(-30f)
        assertFalse(sheet.focus)
        sheet.drag(60f)
        assertTrue(sheet.focus)
        sheet.drag(-30f)
        sheet.letGo(5000f)
        assertTrue("thrown down from the very Home, after it had come from above", sheet.wanted && sheet.focus && sheet.typing)
        settle()
        assertTrue(sheet.focus)
        // In one step from the one to the other, each goes as far as the finger, however long the way back of the search is.
        sheet.shut()
        sheet.away = away
        sheet.take()
        sheet.drag(30f)
        assertEquals("all of the step is used", -80f, sheet.drag(-80f), 1e-2f)
        assertEquals(50f, sheet.open * up, 1e-2f)
        assertFalse(sheet.focus)
        assertEquals(80f, sheet.drag(80f), 1e-2f)
        assertEquals(30f, sheet.open * down, 1e-2f)
        assertTrue(sheet.focus)
    }

    @Test
    fun `it stays the search on its way out, and is nothing once it is closed`() = with(open(search = true)) {
        sheet.close()
        repeat(5) { frame() }
        assertTrue("${sheet.open}", sheet.open in 0.05f..0.95f)
        assertTrue(sheet.focus)
        settle()
        assertFalse(sheet.focus || sheet.out)
        sheet.open(true)
        settle()
        sheet.take()
        sheet.drag(0.1f * up)
        assertTrue("nor does a finger change it there", sheet.focus)
        sheet.drag(9f * up)
        assertEquals(0f, sheet.open, 0f)
        sheet.drag(-0.2f * up)
        assertTrue("not even through the closed Home: it is the same one", sheet.focus)
        sheet.letGo(5000f)
        settle()
        assertFalse(sheet.focus || sheet.out)
        sheet.open(true)
        settle()
        sheet.shut()
        assertFalse(sheet.focus)
    }

    @Test
    fun `asked for while the other one is going away, that one is closed and it begins from there`() {
        for (search in listOf(true, false)) with(open(search = !search)) {
            sheet.close()
            repeat(60) { if (sheet.open > 0.2f) frame() }
            assertTrue("${sheet.open}", sheet.open in 0.01f..0.2f)
            assertEquals(!search, sheet.focus)
            sheet.open(search)
            assertEquals("from the closed Home", 0f, sheet.open, 0f)
            assertEquals(search, sheet.focus)
            assertEquals(From.Below, sheet.from)
            var last = 0f
            repeat(4) {
                frame()
                assertTrue("standing still, and then on its way: $last ${sheet.open}", sheet.open >= last)
                last = sheet.open
            }
            settle()
            assertEquals(1f, sheet.open, 0f)
            assertEquals(search, sheet.focus)
        }
    }

    @Test
    fun `asked for while it is going away itself, it comes back from where it is`() {
        for (search in listOf(true, false)) with(open(search)) {
            sheet.close()
            repeat(5) { frame() }
            val there = sheet.open
            assertTrue("$there", there > 0.1f)
            sheet.open(search)
            assertEquals(there, sheet.open, 1e-5f)
            assertEquals(search, sheet.focus)
            settle()
            assertEquals(1f, sheet.open, 0f)
        }
    }

    @Test
    fun `one that is open stays what it is, whatever is asked for`() {
        for (search in listOf(true, false)) with(open(search)) {
            sheet.open(!search)
            assertEquals(search, sheet.focus)
            assertEquals(1f, sheet.open, 0f)
            settle()
            assertEquals(search, sheet.focus)
        }
    }

    @Test
    fun `opened to search but not to type, it asks for no keyboard`() = with(Bench()) {
        sheet.open(true, type = false)
        assertTrue(sheet.focus && sheet.wanted)
        assertFalse(sheet.typing)
        settle()
        assertFalse(sheet.typing)
    }

    @Test
    fun `opened again at once it is in its place, by the door and with the keyboard it had`() {
        for (search in listOf(true, false)) for (type in listOf(true, false)) with(Bench()) {
            sheet.reopen(search, type)
            assertEquals(1f, sheet.open, 0f)
            assertTrue(sheet.wanted && sheet.out && !sheet.held)
            assertEquals(search, sheet.focus)
            assertEquals(type, sheet.typing)
            assertEquals("nothing is on its way", 0, settle())
            assertEquals(0, stirs)
            // From there it is as any other.
            sheet.take()
            sheet.drag(0.7f * up)
            sheet.letGo(0f)
            settle()
            assertEquals(0f, sheet.open, 0f)
            assertFalse(sheet.focus)
        }
    }

    @Test
    fun `it knows when it was asked for the search without a finger, and for nothing else`() = with(Bench()) {
        assertEquals(0L, sheet.asked)
        frame()
        sheet.open(true)
        val opened = now
        assertEquals(opened, sheet.asked)
        settle()
        sheet.open(true)
        assertEquals("it was open already", opened, sheet.asked)
        sheet.take()
        sheet.drag(50f)
        sheet.letGo(0f)
        settle()
        assertEquals("a finger that moves it is not asking", opened, sheet.asked)
        frame()
        sheet.close()
        val closed = now
        assertTrue(closed > opened)
        assertEquals(closed, sheet.asked)
        frame()
        sheet.close()
        assertEquals("it was going away already", closed, sheet.asked)
        settle()
        sheet.take()
        sheet.drag(0.8f * down)
        sheet.letGo(0f)
        settle()
        sheet.take()
        sheet.drag(0.8f * up)
        sheet.letGo(0f)
        settle()
        sheet.reopen(search = true, type = true)
        sheet.shut()
        assertEquals("nor is one that is just there, or gone", closed, sheet.asked)
        sheet.open(false)
        settle()
        sheet.close()
        settle()
        assertEquals("nor the list of the apps, whoever sends for it", closed, sheet.asked)
        sheet.reopen(search = true, type = true)
        sheet.take()
        sheet.drag(50f)
        sheet.close()
        assertEquals("taken from under a finger it did something", now, sheet.asked)
    }

    @Test
    fun `a sign in it that gives way to another one is not touched twice`() = with(search()) {
        repeat(40) { frame() }
        assertTrue(now - sheet.asked > 300)
        sheet.gaveWay()
        assertTrue("the second touch is not for what is there now", twice(down = now + 150, asked = sheet.asked, within = 300))
        repeat(40) { frame() }
        assertFalse("and any other is", twice(down = now, asked = sheet.asked, within = 300))
        assertEquals("nothing else has happened", 1f, sheet.open, 0f)
        assertTrue(sheet.wanted && sheet.focus && !sheet.held)
    }

    @Test
    fun `whoever draws it is told each time that it sets off`() = with(Bench()) {
        sheet.take()
        sheet.drag(-0.7f * up)
        assertEquals(0, stirs)
        sheet.letGo(0f)
        assertEquals(1, stirs)
        settle()
        assertEquals("once", 1, stirs)
        sheet.close()
        assertEquals(2, stirs)
        settle()
        sheet.close()
        assertEquals("there is nothing to close", 2, stirs)
        sheet.open(true)
        assertEquals(3, stirs)
        sheet.shut()
        assertEquals(3, stirs)
    }

    @Test
    fun `the search in its place goes nowhere with a finger that goes up, not even thrown`() = with(open(search = true)) {
        sheet.take()
        assertEquals(0f, sheet.drag(-200f), 0f)
        assertEquals(1f, sheet.open, 0f)
        sheet.letGo(-20_000f)
        assertTrue(sheet.wanted)
        settle { assertEquals("not a pixel", 1f, sheet.open, 0f) }
        assertEquals(1f, sheet.open, 0f)
        // Pulled away a little and thrown back it has a way to go, and goes it with the finger's speed.
        sheet.take()
        sheet.drag(0.2f * up)
        sheet.letGo(-3000f)
        frame()
        assertEquals(24f, (sheet.open - 0.8f) * up, 6f)
        settle()
        assertEquals(1f, sheet.open, 0f)
    }

    @Test
    fun `the list, whose apps go on by themselves, keeps its rush there`() = with(open()) {
        sheet.take()
        sheet.letGo(-20_000f)
        var most = 0f
        settle { most = maxOf(most, sheet.open) }
        assertTrue("$most", most > 1.005f)
        assertEquals(1f, sheet.open, 0f)
    }

    @Test
    fun `but not with something found in the place of the apps`() = with(open()) {
        sheet.found = true
        sheet.take()
        sheet.letGo(-20_000f)
        assertTrue(sheet.wanted)
        settle { assertEquals("not a pixel", 1f, sheet.open, 0f) }
        // Pulled away and thrown back it is as quick as ever.
        sheet.take()
        sheet.drag(0.2f * up)
        sheet.letGo(-3000f)
        frame()
        assertEquals(24f, (sheet.open - 0.8f) * up, 6f)
        settle()
        assertEquals(1f, sheet.open, 0f)
    }

    @Test
    fun `whatever is done to it, it is somewhere, and closed it is nothing`() {
        val ends = IntArray(3)
        repeat(3000) { seed ->
            val random = Random(seed)
            with(Bench()) {
                val said = mutableListOf<String>()
                // Whether a finger is on the screen, and whether who asked for the search wanted its keyboard too.
                var touched = false
                var types = true
                fun done(what: String) {
                    said += what
                    if (!sheet.out) types = true
                    val so = "$seed: $said, open ${sheet.open}, focus ${sheet.focus}, typing ${sheet.typing}, wanted ${sheet.wanted}, held ${sheet.held}, out ${sheet.out}"
                    assertTrue(so, sheet.open in 0f..1.03f)
                    if (!sheet.out) assertTrue(so, sheet.open == 0f && !sheet.focus && !sheet.typing && !sheet.wanted)
                    if (sheet.typing) assertTrue(so, sheet.wanted)
                    if (sheet.wanted) assertTrue(so, sheet.out)
                    if (sheet.wanted && sheet.focus && types && !sheet.held) assertTrue(so, sheet.typing)
                    if (!touched) assertFalse(so, sheet.held)
                }
                repeat(40) {
                    val far = (random.nextFloat() - 0.5f) * 2 * random.nextInt(1, 900)
                    val fast = (random.nextFloat() - 0.5f) * 2 * random.nextInt(1, 20_000)
                    if (random.nextInt(10) == 0) sheet.away = random.nextInt(100, 2000).toFloat()
                    when (random.nextInt(13)) {
                        0 -> { touched = true; sheet.take(); done("take") }
                        1, 2, 3 -> sheet.drag(far).also { done("drag $far") }
                        4 -> { touched = false; sheet.letGo(fast); done("let go $fast") }
                        5 -> random.nextBoolean().let { search ->
                            sheet.open(search)
                            if (sheet.focus && !search) types = types && sheet.typing
                            done("open $search")
                        }
                        6 -> sheet.close().also { done("close") }
                        7 -> if (random.nextInt(4) == 0) sheet.shut().also { done("shut") }
                        8 -> if (random.nextInt(4) == 0) random.nextBoolean().let { search -> types = random.nextBoolean(); sheet.reopen(search, types); done("reopen $search $types") }
                        9 -> { touched = true; scroll(far); done("scroll $far") }
                        10 -> { touched = true; left(far); done("left $far") }
                        11 -> { touched = false; fling(fast); done("fling $fast") }
                        else -> repeat(random.nextInt(1, 30)) { frame().also { done("frame") } }
                    }
                }
                // The finger is lifted, and all of it comes to an end.
                touched = false
                sheet.letGo(0f)
                settle()
                done("end")
                assertTrue("$seed: $said, ${sheet.open}", sheet.open == (if (sheet.wanted) 1f else 0f) && sheet.out == sheet.wanted && !sheet.held)
                ends[if (!sheet.out) 0 else if (sheet.focus) 1 else 2]++
            }
        }
        assertTrue("closed, the search, the list: ${ends.toList()}", ends.all { it > 300 })
    }
}
