package io.github.sirionero.myglass.glass

import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.core.graphics.createBitmap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Draws every pane of glass there is, with a few compiled copies of shaders/glass.agsl.
 *
 * Each pane used to have a shader of its own, and told it everything at every draw. But a RuntimeShader compiles
 * its text every time one is made, so a list of thirty glass icons compiled thirty in the frame it appeared in;
 * and whatever a shader is told, a number, a colour or the backdrop, is a call into Android that throws its
 * native shader away, to be made again at the next draw. A pane that had only moved made some twenty such calls.
 *
 * One shader for every pane would be compiled once, but two panes that are not alike would tell it everything
 * again, one after the other, at every frame. So there are a few ([MAX]), each remembering the pane it drew last
 * ([Slots]): a pane takes the one that holds a pane like it and tells it where it is, and the light if it moved.
 * That much stays: a shader is given no other way to know where on the screen it draws. What a pane has to say
 * that doesn't change is worked out once ([Cut]), and the shaders are compiled away from the main thread.
 *
 * Only the main thread draws, so only [ready], [made] and what [making] guards are shared with the other one.
 */
internal object Glazier {
    /** Each one is some 40 KB once compiled, and a screen seldom shows more kinds of pane than these. */
    private const val MAX = 8

    private val warmed = AtomicBoolean()
    private val made = AtomicInteger()
    private val ready = ConcurrentLinkedQueue<RuntimeShader>()
    private val making = Any()
    private var source: String? = null

    @Volatile
    private var app: Context? = null

    private val slots = Slots<Backdrop, Brush>(MAX, ::brush)

    /** Starts compiling the shaders, on a thread of their own. To call as soon as there is a [context]: twice costs nothing. */
    fun warm(context: Context) {
        if (warmed.get() || !warmed.compareAndSet(false, true)) return
        val app = context.applicationContext
        this.app = app
        app.registerComponentCallbacks(Hidden)
        thread(name = "glass", isDaemon = true) {
            while (made.getAndIncrement() < MAX) synchronized(making) { ready.add(compile(app)) }
        }
    }

    /** Draws the pane [cut] at [at] on [canvas], lit from [light]; [origin] is where that is in the window. */
    fun draw(canvas: Canvas, backdrop: Backdrop, cut: Cut, at: Offset, origin: Offset, light: Offset) {
        val brush = slots.ready(backdrop, cut, origin.x, origin.y, light.x, light.y) ?: return
        GlassCount.pane()
        val margin = cut.margin
        if (at == Offset.Zero) {
            canvas.drawRect(-margin, -margin, cut.width + margin, cut.height + margin, brush.paint)
        } else {
            canvas.save()
            canvas.translate(at.x, at.y)
            canvas.drawRect(-margin, -margin, cut.width + margin, cut.height + margin, brush.paint)
            canvas.restore()
        }
    }

    /** The shaders let go of [backdrop], if it is the one they look through: its pictures are going ([Backdrop.free]). */
    fun forget(backdrop: Backdrop) = slots.forget(backdrop)

    /** One more shader if one is ready. The first is waited for, or compiled here: without it nothing is drawn. */
    private fun brush(first: Boolean): Brush? {
        val shader = ready.poll() ?: (if (first) app?.let(::waitFor) else null)
        return shader?.let(::Brush)
    }

    // The one the other thread is compiling right now, if it is: waiting for it is never longer than compiling another.
    private fun waitFor(app: Context): RuntimeShader = synchronized(making) {
        ready.poll() ?: compile(app).also { made.incrementAndGet() }
    }

    private fun compile(app: Context): RuntimeShader {
        val text = source ?: app.assets.open("shaders/glass.agsl").bufferedReader().use { it.readText() }.also { source = it }
        GlassCount.shader()
        return RuntimeShader(text)
    }

    /** A compiled shader and the paint that draws with it. */
    private class Brush(private val shader: RuntimeShader) : Sink<Backdrop> {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).also { it.shader = shader }

        override fun one(name: String, a: Float) = shader.setFloatUniform(name, a)

        override fun two(name: String, a: Float, b: Float) = shader.setFloatUniform(name, a, b)

        override fun colour(name: String, argb: Int) = shader.setColorUniform(name, argb)

        override fun behind(backdrop: Backdrop?) {
            shader.setInputShader("sharp", backdrop?.sharpShader ?: nothing)
            shader.setInputShader("soft", backdrop?.softShader ?: nothing)
            // The paint keeps the native shader it drew with last, and that one the wallpaper there was then, until it
            // draws again: one that no pane takes would keep it for good. Given its shader anew, it lets go at once.
            paint.shader = null
            paint.shader = shader
        }
    }

    /** What a shader looks through while it has no backdrop: one clear pixel. */
    private val nothing: Shader by lazy { BitmapShader(createBitmap(1, 1), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }

    /** With nothing of myGlass on screen the shaders let go of the wallpaper, which is the largest thing it has. */
    private object Hidden : ComponentCallbacks2 {
        override fun onTrimMemory(level: Int) {
            if (level < ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) return
            slots.forget()
            GlassCount.say()
        }

        override fun onConfigurationChanged(newConfig: Configuration) = Unit

        @Deprecated("Deprecated in Java")
        override fun onLowMemory() = Unit
    }
}
