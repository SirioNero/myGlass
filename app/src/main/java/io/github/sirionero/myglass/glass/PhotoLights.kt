package io.github.sirionero.myglass.glass

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.theme.luminance
import kotlin.math.roundToInt

/**
 * How light a [picture] of that size is here and there, told by the [pixels] of a small copy of it, [across] of them wide: for
 * one that is moved about under the fingers, what a [Backdrop] says of one that lies there.
 */
class PhotoLights(private val picture: Size, pixels: IntArray, private val across: Int) {
    private val down = pixels.size / across
    private val light = FloatArray(pixels.size) { luminance(pixels[it]) }
    private val bright = FloatArray(pixels.size) { brightness(pixels[it]) }

    /** How light a [part] of the picture is, from 0 to 1. */
    fun light(part: Rect): Float = under(part, light).average().toFloat()

    /**
     * From how dark to how bright it goes there, darkened as the user wants it, with as little of it left [out] as a [Backdrop]
     * leaves for the veil of a Home ([GLEAM]). In steps, which are too short to be seen: what is drawn for these two is
     * drawn again when they change, and not at every point that a finger comes to.
     */
    fun lights(part: Rect, dark: Float, out: Int = GLEAM): ClosedFloatingPointRange<Float> {
        val all = lightsOf(under(part, bright), out)
        // Black over a picture takes as much from all of it.
        fun step(at: Float) = (at * (1f - shade(dark)) * STEPS).roundToInt() / STEPS
        return step(all.start)..step(all.endInclusive)
    }

    private fun under(part: Rect, points: FloatArray): FloatArray {
        val columns = at(part.left / picture.width, across)..at(part.right / picture.width, across)
        val rows = at(part.top / picture.height, down)..at(part.bottom / picture.height, down)
        val wide = columns.count()
        return FloatArray(wide * rows.count()) { points[(rows.first + it / wide) * across + columns.first + it % wide] }
    }

    private fun at(part: Float, count: Int) = (part * count).toInt().coerceIn(0, count - 1)

    private companion object {
        const val STEPS = 20f
    }
}
