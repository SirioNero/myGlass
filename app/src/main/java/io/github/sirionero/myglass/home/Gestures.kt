package io.github.sirionero.myglass.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import io.github.sirionero.myglass.ui.Push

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
 *
 * [push] gives what a finger that comes down there pushes in, or null where a tap does nothing.
 */
suspend fun PointerInputScope.tileGestures(editing: () -> Boolean, touch: TileTouch, push: (Offset) -> Push?) = awaitEachGesture {
    val down = awaitFirstDown()
    // Taken, so that the page under the tile doesn't count a long press of its own.
    down.consume()
    val atOnce = editing()
    if (!atOnce) {
        val pushed = push(down.position)
        pushed?.down()
        // Until the finger is seen to leave: if it moves on instead, or is taken away, it was only passing.
        var meant = false
        val held = try {
            withTimeout(viewConfiguration.longPressTimeoutMillis) {
                waitForUpOrCancellation()?.let {
                    it.consume()
                    meant = true
                    touch.tap(it.position)
                }
            }
            false
        } catch (_: PointerEventTimeoutCancellationException) {
            meant = true
            true
        } finally {
            pushed?.up(meant)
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

/**
 * The gestures of a tile with the widget of another app in it. The widget is a view of Android inside the tile, and a
 * touch goes to it first: its buttons work, its lists scroll, and the tile only watches. A finger that stays down for
 * a long press is taken from the widget with [letGo], and from then on the touch is the tile's alone, as in
 * [tileGestures]. While the Home is edited the widget hears of no touch at all.
 *
 * The tile reads the touch on its way down to the widget, which is the only place where it can keep it from it.
 */
suspend fun PointerInputScope.guestGestures(editing: () -> Boolean, letGo: () -> Unit, touch: TileTouch) = awaitEachGesture {
    // A page that is still turning has taken the touch already: then it is not for the tile.
    val down = awaitFirstDown(pass = PointerEventPass.Initial)
    val atOnce = editing()
    if (atOnce) {
        down.consume()
    } else {
        // The same touch on its way back up, after the widget: taken, so that the page under the tile doesn't count
        // a long press of its own.
        val back = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
        val theirs = back.isConsumed
        back.consume()
        val held = try {
            withTimeout(viewConfiguration.longPressTimeoutMillis) {
                var way = Offset.Zero
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    if (change.changedToUpIgnoreConsumed()) {
                        // A tap is the widget's. Where nothing in it takes one, it is the tile's.
                        if (!theirs && !change.isConsumed) {
                            change.consume()
                            touch.tap(change.position)
                        }
                        break
                    }
                    way += change.positionChangeIgnoreConsumed()
                    // A list in the widget scrolls, or the page turns, or the list of apps opens: no long press.
                    if (way.getDistance() > viewConfiguration.touchSlop) break
                }
            }
            false
        } catch (_: PointerEventTimeoutCancellationException) {
            true
        }
        if (!held) return@awaitEachGesture
        letGo()
        touch.hold(down.position)
    }
    var lifted = false
    var way = Offset.Zero
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
        if (change == null) {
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
        // Neither the widget nor the page hears of the touch any more.
        change.consume()
    }
}

/**
 * detectVerticalDragGestures, without the touches that [skip] says are not for the Home: those that came down on
 * something that scrolls up and down by itself, in the widget of another app. At the end it says how fast the finger
 * was, in pixels a second, more than zero if it was going down.
 */
suspend fun PointerInputScope.verticalDrags(
    skip: (PointerInputChange) -> Boolean,
    onDragStart: (Offset) -> Unit,
    onDragEnd: (speed: Float) -> Unit,
    onDragCancel: () -> Unit,
    onVerticalDrag: (change: PointerInputChange, dragAmount: Float) -> Unit,
) {
    val speed = VelocityTracker()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (skip(down)) return@awaitEachGesture
        speed.resetTracking()
        speed.addPointerInputChange(down)
        var over = 0f
        val drag = awaitVerticalTouchSlopOrCancellation(down.id) { change, past ->
            change.consume()
            over = past
        }
        if (drag != null) {
            speed.addPointerInputChange(drag)
            onDragStart(drag.position)
            onVerticalDrag(drag, over)
            val ended = verticalDrag(drag.id) {
                speed.addPointerInputChange(it)
                onVerticalDrag(it, it.positionChange().y)
                it.consume()
            }
            if (ended) onDragEnd(speed.calculateVelocity().y) else onDragCancel()
        }
    }
}
