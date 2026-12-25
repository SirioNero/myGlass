package io.github.sirionero.myglass.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import io.github.sirionero.myglass.ui.Push
import kotlin.math.abs
import kotlin.math.sign

/** What a finger can do to a tile. */
interface TileTouch {
    fun tap(at: Offset)

    /**
     * It came down [at] this point while the Home is changed, and went nowhere: whether it was for the button that takes a tile
     * away, this one or another beside it, which is gone then. If not, it is a [tap].
     */
    fun press(at: Offset): Boolean = false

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
            // Taken before it gets here: Android took the touch away, nobody let go.
            val lost = change.isConsumed
            change.consume()
            if (lifted) { if (lost) touch.giveUp() else touch.drop() } else if (atOnce && !touch.press(down.position)) touch.tap(change.position)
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
 * [tileGestures]. While the Home is edited the widget hears of no touch at all, nor while it is [framed]: it is a thing
 * with a size then, and the rest of the tile is as ever.
 *
 * The tile reads the touch on its way down to the widget, which is the only place where it can keep it from it.
 */
suspend fun PointerInputScope.guestGestures(editing: () -> Boolean, framed: () -> Boolean, letGo: () -> Unit, touch: TileTouch) = awaitEachGesture {
    // A page that is still turning has taken the touch already: then it is not for the tile.
    val down = awaitFirstDown(pass = PointerEventPass.Initial)
    val atOnce = editing()
    val deaf = atOnce || framed()
    if (deaf) down.consume()
    if (!atOnce) {
        // The same touch on its way back up, after the widget: taken, so that the page under the tile doesn't count
        // a long press of its own.
        val back = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
        val theirs = !deaf && back.isConsumed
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
        if (change == null || (atOnce && !lifted && change.isConsumed)) {
            if (lifted) touch.giveUp()
            return@awaitEachGesture
        }
        if (change.changedToUpIgnoreConsumed()) {
            // As in [tileGestures]: Android took the touch away, nobody let go.
            val lost = change.isConsumed
            change.consume()
            if (lifted) { if (lost) touch.giveUp() else touch.drop() } else if (atOnce && !touch.press(down.position)) touch.tap(change.position)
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

/** What a finger can do to the frame around a widget: see [gripGestures]. */
interface GripTouch {
    /** Whether there is something of it there to take hold of: then the finger has it. */
    fun take(at: Offset): Boolean

    /** The finger has gone so far from where it came down. */
    fun pull(way: Offset)

    /** The finger is gone, and was as fast as this, in pixels a second. */
    fun leave(speed: Offset)

    /** It has done nothing but touch what it took. */
    fun tap()
    fun giveUp()

    /** A tap on something else: whether it was only for the frame, to close it, and what is there must not hear of it. */
    fun aside(at: Offset): Boolean
}

/**
 * The gestures of the frame around a widget, and of the arcs that bring it. They are asked for here before what is under
 * them gets the touch: a dot of the frame lies half over a tile and half over the next one. What is taken goes with the
 * finger from its first step, with nothing to wait for: there is nothing else that the finger can mean there.
 *
 * Any finger can take it, also beside another that rests on the screen. Once one has, none of them is for what is there
 * until the last has gone: with one that stays longer the page would jump by all that this has moved meanwhile.
 *
 * This is on something that is always there and never changes, whatever comes and goes on the Home while a finger is down.
 */
suspend fun PointerInputScope.gripGestures(touch: GripTouch) = awaitEachGesture {
    val first = awaitFirstDown(pass = PointerEventPass.Initial)
    // Whether the first may be a tap on something else, the finger that has a side, and whether that has only touched it.
    var taps = true
    var holds: Pace? = null
    var still = true
    var ours = false
    var event = currentEvent
    while (true) {
        val held = holds
        if (held == null) {
            event.changes.firstOrNull { it.changedToDown() && touch.take(it.position) }?.let {
                holds = Pace(it)
                still = true
                ours = true
            }
        } else {
            val change = event.changes.firstOrNull { it.id == held.down.id }
            if (change == null || change.isConsumed) {
                // Android took the touch away: nobody let go.
                touch.giveUp()
                holds = null
            } else {
                val way = change.position - held.down.position
                still = still && way.getDistance() <= viewConfiguration.touchSlop
                if (change.changedToUp()) {
                    if (still) touch.tap() else touch.leave(held.leaving(change, way))
                    holds = null
                } else {
                    held.add(change)
                    touch.pull(way)
                }
            }
        }
        if (!ours && taps) {
            // Only watched: a finger that goes on, or stays, is for what is there.
            val change = event.changes.firstOrNull { it.id == first.id && !it.isConsumed }
            taps = change != null && (change.position - first.position).getDistance() <= viewConfiguration.touchSlop &&
                change.uptimeMillis - first.uptimeMillis < viewConfiguration.longPressTimeoutMillis
            if (change != null && taps && change.changedToUp() && touch.aside(first.position)) change.consume()
        }
        // All the fingers: another one would meanwhile lift a tile, or turn the page.
        if (ours) event.changes.forEach { it.consume() }
        if (event.changes.none { it.pressed }) return@awaitEachGesture
        event = awaitPointerEvent(PointerEventPass.Initial)
    }
}

/**
 * A finger that goes up or down on the Home: [onDragStart] once it has gone far enough to mean it, [onVerticalDrag] with
 * each of its steps, the first of which is what it has gone past that, and [onDragEnd] with how fast it left, in pixels
 * a second, or zero if Android has taken it away. More than zero is downwards.
 *
 * What is under the finger wants it too: a page that turns, a tile, a list. While [first] it is asked for here before
 * it gets there, and once it goes more up or down than sideways nothing under here hears of it any more. Left to the
 * page, a quick finger would often be lost: it is never quite straight, and a phone with something else to do tells of
 * a whole stroke at once, far enough sideways to turn the page and ten times as far up. When it isn't [first], only a
 * finger that nothing under here has taken is left for this.
 *
 * The touches that [skip] says are for something else are let by, such as those that came down on something that scrolls
 * up and down by itself, in the widget of another app.
 */
suspend fun PointerInputScope.verticalDrags(
    skip: (PointerInputChange) -> Boolean,
    first: () -> Boolean,
    onDragStart: () -> Unit,
    onDragEnd: (speed: Float) -> Unit,
    onVerticalDrag: (by: Float) -> Unit,
) = awaitEachGesture { verticalDrag(skip, first, onDragStart, onDragEnd, onVerticalDrag) }

/** One of the [verticalDrags]. */
suspend fun AwaitPointerEventScope.verticalDrag(
    skip: (PointerInputChange) -> Boolean,
    first: () -> Boolean,
    onDragStart: () -> Unit,
    onDragEnd: (speed: Float) -> Unit,
    onVerticalDrag: (by: Float) -> Unit,
) {
    val down = awaitFirstDown(requireUnconsumed = false)
    if (skip(down)) return
    val slop = viewConfiguration.touchSlop
    val pace = Pace(down)
    var finger = down.id
    var way = Offset.Zero
    var taken = false
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val change = event.changes.firstOrNull { it.id == finger }
        if (change == null || change.isConsumed) {
            if (taken) onDragEnd(0f)
            return
        }
        val step = change.positionChangeIgnoreConsumed()
        way += step
        if (taken) {
            if (step.y != 0f) onVerticalDrag(step.y)
        } else {
            val ours = abs(way.y) >= slop && abs(way.y) >= abs(way.x)
            if (!ours || !first()) {
                // The same step once they have had it, those under here. A page that is still turning has the finger from
                // the first moment, before it goes anywhere: that doesn't say yet what it is for.
                awaitPointerEvent(PointerEventPass.Main)
                if (change.isConsumed && !(first() && maxOf(abs(way.x), abs(way.y)) < slop)) return
            }
            if (ours) {
                taken = true
                onDragStart()
                onVerticalDrag(way.y - sign(way.y) * slop)
            }
        }
        // All the fingers: another one that taps or turns the page in the meantime would do it behind the list.
        if (taken) event.changes.forEach { it.consume() }
        if (change.changedToUpIgnoreConsumed()) {
            val other = event.changes.firstOrNull { it.pressed }
            if (other == null) {
                if (taken) onDragEnd(pace.leaving(change, way).y)
                return
            }
            finger = other.id
            pace.again()
        } else {
            pace.add(change)
        }
    }
}

/**
 * How fast a finger is when it leaves: what a list that scrolls would say of it, too. That measure wants three places
 * where the finger has been to say anything, and a stroke as short as a flick, or told late, can have two. Where it
 * leaves is not one of them: that is the last place once more, a little later, as if it had stopped there.
 */
private class Pace(val down: PointerInputChange) {
    private val tracker = VelocityTracker()
    private var places = 0
    private var last = 0L

    init {
        add(down)
    }

    /** Another finger goes on in the place of the first. */
    fun again() {
        tracker.resetTracking()
        places = 0
    }

    fun add(change: PointerInputChange) {
        // Where it was between a frame and the next one, which is all there is of a stroke told at once.
        for (before in change.historical) place(before.uptimeMillis, before.position)
        place(change.uptimeMillis, change.position)
    }

    private fun place(time: Long, at: Offset) {
        tracker.addPosition(time, at)
        places++
        last = time
    }

    /** In pixels a second. [way] is all that it has done. */
    fun leaving(up: PointerInputChange, way: Offset): Offset = when {
        places < 3 -> way * 1000f / (up.uptimeMillis - down.uptimeMillis).coerceAtLeast(1).toFloat()
        // It had stopped before it left.
        up.uptimeMillis - last > STOPPED -> Offset.Zero
        else -> tracker.calculateVelocity().let { Offset(it.x, it.y) }
    }

    private companion object {
        /** In milliseconds, the same as in Compose. */
        const val STOPPED = 40
    }
}
