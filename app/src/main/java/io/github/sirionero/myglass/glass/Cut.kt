package io.github.sirionero.myglass.glass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.hexToArgb

/** Where what a pane tells its shader goes: a compiled shader on the phone, a list in the tests. */
internal interface Sink<in B> {
    fun one(name: String, a: Float)

    fun two(name: String, a: Float, b: Float)

    fun colour(name: String, argb: Int)

    /** What the glass looks through, or null to let go of it. */
    fun behind(backdrop: B?)
}

/** The uniforms of shaders/glass.agsl that take one number, in the order a [Cut] keeps them after its size. */
private val NAMES = arrayOf("radius", "corner", "bevel", "bend", "split", "frost", "vivid", "relief", "rim", "outline", "line", "shadowSize", "shadowDrop")
private const val SHADOW_SIZE = 13
private const val SHADOW_DROP = 14

/** What a sheet with no relief at all has of the bevel of its pane: the edge where it bends what is behind it. */
private const val THIN = 0.3f

/** How wide the thread of light on the edge is: a pixel or two on a phone, and never less than what a screen can draw. */
private val LINE = 0.7.dp
private const val LINE_LEAST = 1.25f

/**
 * A pane as the shader wants it: its size, its shape, its finish and its colours, in pixels and in numbers.
 * Everything but where the pane is and where the light comes from, so it is worked out once for a pane in a
 * theme and not at every draw, and two panes that look alike have cuts that are equal.
 */
internal class Cut(private val numbers: FloatArray, val tint: Int, val shadow: Int) {
    val width: Float get() = numbers[0]
    val height: Float get() = numbers[1]

    /** How far the shadow reaches out of the pane. With none, the pixel where the outline of the pane fades out. */
    val margin: Float = if (numbers[SHADOW_SIZE] > 0f) numbers[SHADOW_SIZE] * 1.3f + numbers[SHADOW_DROP] else 1f

    private val hash = numbers.fold(31 * tint + shadow) { sum, number -> 31 * sum + number.toRawBits() }

    /** Tells [sink] this cut, leaving out what it already has from [old]: after no cut at all, everything. */
    fun send(sink: Sink<*>, old: Cut?) {
        if (old === this) return
        if (old == null || differs(old, 0) || differs(old, 1)) sink.two("size", numbers[0], numbers[1])
        for (i in 2 until numbers.size) if (old == null || differs(old, i)) sink.one(NAMES[i - 2], numbers[i])
        if (old == null || old.tint != tint) sink.colour("tint", tint)
        if (old == null || old.shadow != shadow) sink.colour("shadow", shadow)
    }

    // By their bits: the shader must get the very number, and to Kotlin 0 and -0 are the same.
    private fun differs(other: Cut, i: Int) = numbers[i].toRawBits() != other.numbers[i].toRawBits()

    override fun equals(other: Any?): Boolean {
        if (other === this) return true
        if (other !is Cut || other.hash != hash || other.tint != tint || other.shadow != shadow) return false
        for (i in numbers.indices) if (differs(other, i)) return false
        return true
    }

    override fun hashCode(): Int = hash
}

/**
 * The cut of [pane] in the glass of [look], [width] by [height] pixels on a screen of this [density].
 *
 * A pane says how wide its bevel is at the most, and the relief says how much of it there is: a thin sheet bends what
 * is behind it along a narrow edge, a deep pane along the whole bevel, lit on one side and shaded on the other.
 */
internal fun cutOf(density: Density, look: GlassLook, pane: Pane, width: Float, height: Float): Cut = with(density) {
    val half = minOf(width, height) / 2f
    val radius = paneRadius(pane.radius.toPx(), half)
    val tint = pane.tint?.toArgb() ?: hexToArgb(look.tint) ?: 0
    val depth = look.relief * pane.relief
    val edge = THIN + (1f - THIN) * (depth / GlassLook.DEEP).coerceIn(0f, 1f)
    val shadow = Color(hexToArgb(look.shadow) ?: 0).copy(alpha = look.shade.coerceIn(0f, 1f)).toArgb()
    Cut(
        floatArrayOf(
            width,
            height,
            radius,
            // A capsule needs round ends: the longer curve only fits where there is a straight side.
            if (radius > half * 0.92f) 2f else look.corner,
            (pane.bevel.toPx() * edge).coerceAtMost(half * 0.9f),
            (pane.bend.toPx() * edge).coerceAtMost(half * 1.4f) * look.bend * pane.relief.coerceAtMost(1f),
            look.split,
            pane.frost ?: look.frost,
            pane.vivid ?: look.vivid,
            depth,
            look.rim * (0.35f + 0.65f * pane.relief).coerceAtMost(1.2f),
            look.outline.coerceIn(0f, 1f),
            LINE.toPx().coerceAtLeast(LINE_LEAST),
            // A shadow that can't be seen isn't drawn: the pane is drawn in its own rectangle, and the shader skips it.
            if (shadow ushr 24 != 0) pane.lift.toPx() else 0f,
            pane.drop.toPx(),
        ),
        tint = Color(tint).copy(alpha = (pane.cover ?: look.cover).coerceIn(0f, 1f)).toArgb(),
        shadow = shadow,
    )
}

/** The last few cuts made, for who draws the same panes again and again and would work each one out every time. */
internal class CutMemo(private val room: Int = 8) {
    private class Made(val density: Float, val look: GlassLook, val pane: Pane, val cut: Cut)

    private val made = arrayOfNulls<Made>(room)
    private var next = 0

    fun cut(density: Density, look: GlassLook, pane: Pane, width: Float, height: Float): Cut {
        for (one in made) {
            if (one != null && one.cut.width == width && one.cut.height == height && one.density == density.density && one.pane == pane && one.look == look) return one.cut
        }
        return cutOf(density, look, pane, width, height).also {
            made[next] = Made(density.density, look, pane, it)
            next = (next + 1) % room
        }
    }
}
