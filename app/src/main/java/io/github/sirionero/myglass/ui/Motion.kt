package io.github.sirionero.myglass.ui

import androidx.compose.animation.core.AnimationScope
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.dp

/**
 * How things move, in one place: the ways, the thresholds and the springs of all that answers a finger. What a finger
 * holds goes with it, pixel by pixel; let go, it arrives with a spring that starts at the speed the finger had.
 *
 * Every spring says for itself how near is there: by Compose's own measure, a hundredth, the list of the apps would
 * jump its last three dp.
 */
object Motion {
    /** The way of a finger from the list of the apps closed to the list open. The list goes as far as the finger. */
    val ListWay = 320.dp

    /** The same for the search, which comes down from above: well before the end of it the field is in its place. */
    val SearchWay = 200.dp

    /** A finger that leaves faster than this, in dp a second, has decided, wherever it had got to. */
    val Flick = 1000.dp

    /** The list, let go or sent for: quick to set off, soft to arrive. It opens and closes with this one. */
    val Settle: SpringSpec<Float> = spring(dampingRatio = 0.9f, stiffness = 320f, visibilityThreshold = 0.0005f)

    /** How open the list is when it is all there to see, and when nothing of the Home behind it is. */
    const val LIST_THERE = 0.4f
    const val HOME_GONE = 0.6f

    /** How much smaller the Home is by then, as something farther away. */
    const val HOME_BACK = 0.06f
}

/**
 * Takes a value from [from] to [to] with a [spring] that sets off at [speed] a second, from this very moment. The
 * animations of Compose start with the next frame, and what a finger has just let go would stand still for one.
 */
suspend fun springTo(
    from: Float,
    to: Float,
    spring: SpringSpec<Float>,
    speed: Float = 0f,
    now: Long = System.nanoTime(),
    each: AnimationScope<Float, AnimationVector1D>.() -> Unit,
) = AnimationState(from, speed, lastFrameTimeNanos = now).animateTo(to, spring, sequentialAnimation = true, block = each)
