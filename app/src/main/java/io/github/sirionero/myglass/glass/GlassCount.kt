package io.github.sirionero.myglass.glass

import android.util.Log
import io.github.sirionero.myglass.BuildConfig
import java.util.concurrent.atomic.AtomicInteger

/**
 * What the glass has cost since the app started, counted by a debug build only: in a release nothing is counted,
 * both stay at zero and R8 takes the counting away. To read from code or from a debugger; there is no screen for
 * it, and a debug build writes both in the log each time myGlass leaves the screen.
 */
object GlassCount {
    private val compiled = AtomicInteger()

    /** Panes drawn, each time one was. */
    var panes = 0
        private set

    /** Shaders compiled. */
    val shaders: Int get() = compiled.get()

    internal fun pane() {
        if (BuildConfig.DEBUG) panes++
    }

    internal fun shader() {
        if (BuildConfig.DEBUG) compiled.incrementAndGet()
    }

    internal fun say() {
        if (BuildConfig.DEBUG) Log.d("myGlass", "Glass: $shaders shaders compiled, $panes panes drawn")
    }
}
