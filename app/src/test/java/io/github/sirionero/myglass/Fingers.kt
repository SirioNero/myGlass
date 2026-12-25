package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.startCoroutine
import kotlin.coroutines.suspendCoroutine

/**
 * Fingers on something that reads them, for the gestures that are tried without a screen: it hears of them as Compose tells
 * it, on their way down, on their way up and down again. What waits for a long press waits until it is told to [stay].
 */
class Fingers(gestures: suspend PointerInputScope.() -> Unit) : PointerInputScope, AwaitPointerEventScope, Density by Density(1f) {
    private val fingers = mutableMapOf<Long, PointerInputChange>()
    private var waiting: Continuation<PointerEvent>? = null
    private var pass = PointerEventPass.Main
    private var time = 1_000L

    override val size = IntSize(1080, 2400)
    override val extendedTouchPadding = Size.Zero
    override var currentEvent = PointerEvent(emptyList())
    override val viewConfiguration = object : ViewConfiguration {
        override val longPressTimeoutMillis = 500L
        override val doubleTapTimeoutMillis = 300L
        override val doubleTapMinTimeMillis = 40L
        override val touchSlop = SLOP
    }

    init {
        gestures.startCoroutine(this, Continuation(EmptyCoroutineContext) { it.getOrThrow() })
    }

    /** Whether what is under this has heard of the last event with nothing in it taken: what it does with it. */
    var left = true
        private set

    fun down(x: Float, y: Float, finger: Long = 1) {
        fingers[finger] = change(finger, Offset(x, y), pressed = true, before = false)
        tell()
    }

    /** By as much; [taken] by what is around this, before it gets here. */
    fun move(x: Float, y: Float, finger: Long = 1, after: Long = 16, taken: Boolean = false) {
        time += after
        fingers[finger] = change(finger, fingers.getValue(finger).position + Offset(x, y), pressed = true, before = true, taken)
        tell()
    }

    fun up(finger: Long = 1, after: Long = 16) {
        time += after
        fingers[finger] = change(finger, fingers.getValue(finger).position, pressed = false, before = true)
        tell()
        fingers -= finger
    }

    /** They have been where they are for as long as a long press takes. */
    fun stay() {
        time += viewConfiguration.longPressTimeoutMillis
        waiting?.let {
            waiting = null
            it.resumeWithException(PointerEventTimeoutCancellationException(viewConfiguration.longPressTimeoutMillis))
        }
    }

    /** Android takes them all away: Compose tells of it as of fingers that leave, already taken. */
    fun cancel() {
        for (finger in fingers.keys.toList()) fingers[finger] = change(finger, fingers.getValue(finger).position, pressed = false, before = true, taken = true)
        tell()
        fingers.clear()
    }

    override suspend fun <R> awaitPointerEventScope(block: suspend AwaitPointerEventScope.() -> R): R = block()

    override suspend fun awaitPointerEvent(pass: PointerEventPass): PointerEvent = suspendCoroutine {
        this.pass = pass
        waiting = it
    }

    private fun change(finger: Long, at: Offset, pressed: Boolean, before: Boolean, taken: Boolean = false): PointerInputChange {
        val last = fingers[finger]
        return PointerInputChange(PointerId(finger), time, at, pressed, last?.uptimeMillis ?: time, last?.position ?: at, before, taken)
    }

    private fun tell() {
        val event = PointerEvent(fingers.values.toList())
        currentEvent = event
        hear(PointerEventPass.Initial, event)
        left = event.changes.none { it.isConsumed }
        hear(PointerEventPass.Main, event)
        hear(PointerEventPass.Final, event)
        // Told, they are where they were.
        for ((finger, now) in fingers) fingers[finger] = change(finger, now.position, now.pressed, now.pressed)
    }

    private fun hear(now: PointerEventPass, event: PointerEvent) {
        if (pass == now) waiting?.let {
            waiting = null
            it.resume(event)
        }
    }

    companion object {
        /** How far a finger goes before that means something. */
        const val SLOP = 20f
    }
}
