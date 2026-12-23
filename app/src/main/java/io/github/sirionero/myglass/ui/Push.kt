package io.github.sirionero.myglass.ui

import androidx.compose.animation.core.SpringSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Something that gives way under a finger, in the same instant, and comes back when it is left. [scale] is read only
 * where things are drawn: pushing composes nothing, and changes no modifier of what the finger is on.
 */
@Stable
class Push(private val scope: CoroutineScope, private val most: Float, private val clock: () -> Long = System::nanoTime) {
    var scale by mutableFloatStateOf(1f)
        private set
    private var speed = 0f
    private var moving: Job? = null

    fun down() = go(most, Motion.Give)

    /** The finger is gone and has done what it came for, or [pushed] it only on its way to something else. */
    fun up(pushed: Boolean) = go(1f, if (pushed) Motion.Bounce else Motion.Leave)

    private fun go(to: Float, spring: SpringSpec<Float>) {
        moving?.cancel()
        if (scale == to && speed == 0f) return
        moving = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            springTo(scale, to, spring, speed, clock()) {
                scale = value
                speed = velocity
            }
            scale = to
            speed = 0f
        }
    }
}

@Composable
fun rememberPush(most: Float): Push {
    val scope = rememberCoroutineScope()
    return remember(most) { Push(scope, most) }
}
