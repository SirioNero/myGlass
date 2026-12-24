package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.HistoricalChange
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import io.github.sirionero.myglass.home.verticalDrag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine
import kotlin.math.abs

/** Whose the finger is, what is done with each of its steps, and how fast it was: also when a phone tells of them late. */
class DragTest {
    private val slop = 20f

    /** A finger that has come down on the Home. */
    private inner class Bench(first: () -> Boolean = { true }, skip: Boolean = false, private val under: Under = Under()) {
        private val home = Home()
        private val fingers = mutableMapOf<Long, PointerInputChange>()
        private var time = 1_000L

        /** What moves the list has heard. */
        var started = false
        val steps = mutableListOf<Float>()
        var speed: Float? = null
        var over = false

        init {
            val gesture: suspend AwaitPointerEventScope.() -> Unit = {
                verticalDrag({ skip }, first, { started = true }, { speed = it }) { steps += it }
            }
            gesture.startCoroutine(
                home,
                Continuation(EmptyCoroutineContext) {
                    it.getOrThrow()
                    over = true
                },
            )
            down()
        }

        fun down(finger: Long = 1) {
            fingers[finger] = change(finger, Offset(500f, 1500f), pressed = true, before = false)
            tell()
        }

        /** A step, [after] so many milliseconds; [told] is how many places of it Android says, the last one included. */
        fun move(x: Float, y: Float, finger: Long = 1, after: Long = 8, told: Int = 1) {
            time += after
            val from = fingers.getValue(finger)
            val step = Offset(x, y)
            val places = (1 until told).map { HistoricalChange(time - after + after * it / told, from.position + step * (it.toFloat() / told)) }
            fingers[finger] = change(finger, from.position + step, pressed = true, before = true).copy(pressure = 1f, historical = places)
            tell()
        }

        /** It leaves; a phone that is very late says only then where it had gone. */
        fun up(finger: Long = 1, after: Long = 8, x: Float = 0f, y: Float = 0f) {
            time += after
            fingers[finger] = change(finger, fingers.getValue(finger).position + Offset(x, y), pressed = false, before = true)
            tell()
            fingers -= finger
        }

        /** Android takes it away. */
        fun cancel() {
            fingers[1] = change(1, fingers.getValue(1).position, pressed = false, before = true, consumed = true)
            tell()
        }

        private fun change(finger: Long, at: Offset, pressed: Boolean, before: Boolean, consumed: Boolean = false): PointerInputChange {
            val last = fingers[finger]
            return PointerInputChange(PointerId(finger), time, at, pressed, last?.uptimeMillis ?: time, last?.position ?: at, before, consumed)
        }

        private fun tell() {
            val event = PointerEvent(fingers.values.toList())
            home.tell(event, under)
            // Told, they are where they were.
            for ((finger, now) in fingers) fingers[finger] = change(finger, now.position, now.pressed, now.pressed)
        }
    }

    /** What is under the finger, which hears of it before the Home does, but for the way down. */
    private open inner class Under {
        /** What it has heard that nobody had taken. */
        var heard = 0

        open fun down(event: PointerEvent) = Unit
        open fun up(event: PointerEvent) {
            if (event.changes.none { it.isConsumed }) heard++
        }
    }

    /** A page, which a finger that goes sideways turns; [still] if it is on its way already, and the finger has caught it. */
    private inner class Page(still: Boolean = false) : Under() {
        var turning = still
        private var way = 0f

        override fun down(event: PointerEvent) {
            if (turning && event.changes.all { it.pressed && !it.previousPressed }) event.changes.forEach { it.consume() }
        }

        override fun up(event: PointerEvent) {
            val change = event.changes.first()
            if (change.isConsumed && change.previousPressed) turning = false
            if (change.isConsumed) return
            way += change.positionChangeIgnoreConsumed().x
            turning = turning || abs(way) >= slop
            if (turning) change.consume()
        }
    }

    /** One that keeps every finger. */
    private inner class Tile : Under() {
        override fun up(event: PointerEvent) = event.changes.forEach { it.consume() }
    }

    /** As Compose tells it: from the Home down to what is in it, back up, and down again. */
    private inner class Home : AwaitPointerEventScope, Density by Density(1f) {
        private var waiting: Continuation<PointerEvent>? = null
        private var pass = PointerEventPass.Main

        override val size = IntSize(1080, 2400)
        override var currentEvent = PointerEvent(emptyList())
        override val viewConfiguration = object : ViewConfiguration {
            override val longPressTimeoutMillis = 500L
            override val doubleTapTimeoutMillis = 300L
            override val doubleTapMinTimeMillis = 40L
            override val touchSlop = slop
        }

        override suspend fun awaitPointerEvent(pass: PointerEventPass): PointerEvent = suspendCoroutine {
            this.pass = pass
            waiting = it
        }

        fun tell(event: PointerEvent, under: Under) {
            currentEvent = event
            hear(PointerEventPass.Initial, event)
            under.down(event)
            under.up(event)
            hear(PointerEventPass.Main, event)
            hear(PointerEventPass.Final, event)
        }

        private fun hear(now: PointerEventPass, event: PointerEvent) {
            if (pass == now) waiting?.let {
                waiting = null
                it.resume(event)
            }
        }
    }

    @Test
    fun `it goes with the finger from the moment when that means it, by as much as it moves`() = with(Bench()) {
        move(1f, -8f)
        move(1f, -8f)
        assertFalse(started)
        move(1f, -8f)
        assertTrue(started)
        move(1f, -30f)
        move(1f, 10f)
        assertEquals("what is past the first 20, then every step", listOf(-4f, -30f, 10f), steps)
        assertFalse(over)
        up()
        assertTrue(over)
    }

    @Test
    fun `it leaves with the speed of the finger`() {
        for (speed in listOf(-1f, -3f, 2f)) with(Bench()) {
            repeat(12) { move(0f, speed * 8) }
            up()
            assertEquals(speed * 1000, this.speed!!, 20f)
        }
    }

    @Test
    fun `a whole stroke told at once is a stroke, with its speed`() = with(Bench()) {
        // The phone had something else to do for a tenth of a second.
        move(0f, -300f, after = 100, told = 12)
        assertEquals(listOf(-280f), steps)
        up()
        assertEquals(-3000f, speed!!, 50f)
    }

    @Test
    fun `so is one told only when the finger has left already`() = with(Bench()) {
        up(after = 80, y = -240f)
        assertTrue(started && over)
        assertEquals(listOf(-220f), steps)
        assertEquals(-3000f, speed!!, 1f)
    }

    @Test
    fun `and what is left to tell in the end counts`() = with(Bench()) {
        move(0f, -50f)
        up(y = -200f)
        assertEquals(listOf(-30f, -200f), steps)
    }

    @Test
    fun `a flick as short as two events is quick all the same`() = with(Bench()) {
        move(0f, -60f)
        up()
        assertEquals("60 pixels in 16 milliseconds", -3750f, speed!!, 1f)
    }

    @Test
    fun `a finger that stops before it leaves has no speed`() = with(Bench()) {
        repeat(12) { move(0f, -20f) }
        up(after = 60)
        assertEquals(0f, speed!!, 0f)
    }

    @Test
    fun `a quick stroke is never quite straight, and is not for the page`() {
        val page = Page()
        with(Bench(under = page)) {
            // Far enough sideways to turn the page, in the first that is heard of it.
            move(35f, -300f, after = 100, told = 12)
            assertTrue(started)
            assertFalse(page.turning)
            // From there on it is the list's, wherever it goes.
            move(80f, 0f)
            move(80f, 0f)
            assertFalse(page.turning)
            up()
            assertEquals(listOf(-280f), steps)
        }
    }

    @Test
    fun `one that goes more sideways turns the page, and goes on turning it`() {
        val page = Page()
        with(Bench(under = page)) {
            move(-40f, -25f)
            assertTrue(page.turning)
            move(-5f, -200f)
            up()
            assertTrue(page.turning)
            assertFalse(started)
            assertEquals(null, speed)
        }
    }

    @Test
    fun `a page that is still turning doesn't keep a finger that goes up`() {
        val page = Page(still = true)
        with(Bench(under = page)) {
            assertTrue(page.turning)
            repeat(2) { move(2f, -8f) }
            assertTrue("it could still be for the page", page.turning)
            move(2f, -8f)
            assertTrue(started)
            assertFalse(page.turning)
            assertEquals(listOf(-4f), steps)
        }
    }

    @Test
    fun `but keeps one that goes sideways`() {
        val page = Page(still = true)
        with(Bench(under = page)) {
            repeat(3) { move(9f, -3f) }
            assertTrue(over)
            move(0f, -300f)
            assertFalse(started)
            assertTrue(page.turning)
        }
    }

    @Test
    fun `a tile in the finger's hands stays there, however far it goes`() {
        var holding = false
        with(Bench(first = { !holding }, under = Tile())) {
            holding = true
            move(0f, -300f)
            assertFalse(started)
            assertTrue(over)
        }
    }

    @Test
    fun `over the open list only what the apps don't take is left for it`() {
        with(Bench(first = { false }, under = Tile())) {
            move(0f, 40f)
            assertFalse(started)
        }
        val nothing = Under()
        with(Bench(first = { false }, under = nothing)) {
            val before = nothing.heard
            move(0f, 40f)
            assertEquals("they were asked", before + 1, nothing.heard)
            assertEquals(listOf(20f), steps)
            move(0f, 5f)
            assertEquals("and not any more", before + 1, nothing.heard)
            assertEquals(listOf(20f, 5f), steps)
        }
    }

    @Test
    fun `what is under the finger hears of a tap, and the list doesn't`() {
        val icon = Under()
        with(Bench(under = icon)) {
            move(3f, -5f)
            up()
            assertEquals("down, a little step, up", 3, icon.heard)
            assertFalse(started)
            assertEquals(null, speed)
            assertTrue(over)
        }
    }

    @Test
    fun `nothing under it hears of a finger that moves the list, nor of the others`() {
        val icon = Under()
        with(Bench(under = icon)) {
            move(0f, -30f)
            val before = icon.heard
            move(0f, -30f)
            down(finger = 2)
            up(finger = 2)
            up()
            assertEquals(before, icon.heard)
        }
    }

    @Test
    fun `another finger goes on where the first leaves it`() = with(Bench()) {
        move(0f, -30f)
        down(finger = 2)
        move(0f, -200f, finger = 2)
        assertEquals("one at a time", listOf(-10f), steps)
        up()
        assertFalse(over)
        repeat(12) { move(0f, 16f, finger = 2) }
        assertEquals(16f, steps.last(), 0f)
        up(finger = 2)
        assertEquals("with its own speed", 2000f, speed!!, 20f)
        assertTrue(over)
    }

    @Test
    fun `taken away by Android it has no speed`() = with(Bench()) {
        repeat(6) { move(0f, -20f) }
        cancel()
        assertEquals(0f, speed!!, 0f)
        assertTrue(over)
    }

    @Test
    fun `a touch for something else is let by`() = with(Bench(skip = true)) {
        assertTrue(over)
        move(0f, -300f)
        assertFalse(started)
    }
}
