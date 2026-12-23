package io.github.sirionero.myglass.glass

import android.util.Log
import io.github.sirionero.myglass.BuildConfig
import java.util.concurrent.atomic.AtomicInteger

/**
 * What the glass has cost. A debug build counts it from the start, and writes it in the log each time myGlass leaves the
 * screen. A release counts only while it is [on], for the page that measures the Home; all the rest of the time a pane
 * costs a look at that, and nothing more.
 */
object GlassCount {
    @Volatile
    var on = false
    private val compiled = AtomicInteger()

    /** Panes drawn, each time one was. */
    var panes = 0
        private set

    /** Shaders compiled. */
    val shaders: Int get() = compiled.get()

    internal fun pane() {
        if (BuildConfig.DEBUG || on) panes++
    }

    internal fun shader() {
        if (BuildConfig.DEBUG || on) compiled.incrementAndGet()
    }

    internal fun say() {
        if (BuildConfig.DEBUG) Log.d("myGlass", "Glass: $shaders shaders compiled, $panes panes drawn")
    }
}
