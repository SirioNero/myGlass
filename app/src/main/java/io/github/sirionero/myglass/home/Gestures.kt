package io.github.sirionero.myglass.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed

/** What a finger can do to a tile. */
interface TileTouch {
    fun tap(at: Offset)

    /** Kept down without moving. */
    fun hold(at: Offset)
    fun lift(at: Offset)
    fun drag(by: Offset)
    fun drop()
    fun giveUp()
}

/**
 * A tap opens; holding brings up the menu; holding and then moving picks the tile up without lifting the
 * finger. While the Home is being edited a tile is picked up at once.
 */
suspend fun PointerInputScope.tileGestures(editing: () -> Boolean, touch: TileTouch) = awaitEachGesture {
    val down = awaitFirstDown()
    // Taken, so that the page under the tile doesn't count a long press of its own.
    down.consume()
    val atOnce = editing()
    if (!atOnce) {
        val held = try {
            withTimeout(viewConfiguration.longPressTimeoutMillis) {
                waitForUpOrCancellation()?.let {
                    it.consume()
                    touch.tap(it.position)
                }
            }
            false
        } catch (_: PointerEventTimeoutCancellationException) {
            true
        }
        if (!held) return@awaitEachGesture
        touch.hold(down.position)
    }
    var lifted = false
    var way = Offset.Zero
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
        if (change == null || (atOnce && !lifted && change.isConsumed)) {
            if (lifted) touch.giveUp()
            return@awaitEachGesture
        }
        if (change.changedToUpIgnoreConsumed()) {
            change.consume()
            if (lifted) touch.drop() else if (atOnce) touch.tap(change.position)
            return@awaitEachGesture
        }
        val step = change.positionChangeIgnoreConsumed()
        way += step
        if (!lifted && way.getDistance() > viewConfiguration.touchSlop) {
            lifted = true
            touch.lift(down.position)
            touch.drag(way)
        } else if (lifted) {
            touch.drag(step)
        }
        // Once held, the page must not turn under the finger.
        if (lifted || !atOnce) change.consume()
    }
}
