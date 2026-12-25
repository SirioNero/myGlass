package io.github.sirionero.myglass.glass

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** The radius the shader draws with: at least a pixel, but never more than [half] the pane, which may be thinner than two. */
fun paneRadius(radius: Float, half: Float): Float = radius.coerceAtLeast(1f).coerceAtMost(half)

/** The points of the outline the glass shader draws, to clip and mask with: x, y, x, y, ... */
fun squirclePoints(width: Float, height: Float, radius: Float, corner: Float, steps: Int = 12): FloatArray {
    val r = radius.coerceIn(0f, minOf(width, height) / 2f)
    val points = FloatArray(4 * (steps + 1) * 2)
    var i = 0
    for (quarter in 0 until 4) {
        val cx = if (quarter == 0 || quarter == 3) width - r else r
        val cy = if (quarter < 2) height - r else r
        for (step in 0..steps) {
            val a = (quarter + step / steps.toFloat()) * PI.toFloat() / 2f
            val c = cos(a)
            val s = sin(a)
            points[i++] = cx + r * sign(c) * kotlin.math.abs(c).pow(2f / corner)
            points[i++] = cy + r * sign(s) * kotlin.math.abs(s).pow(2f / corner)
        }
    }
    return points
}

private fun sign(v: Float) = if (v < 0f) -1f else 1f

class Squircle(private val radius: Dp, private val corner: Float = 2.6f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val points = squirclePoints(size.width, size.height, with(density) { radius.toPx() }, corner)
        val path = Path().apply {
            moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
            close()
        }
        return Outline.Generic(path)
    }
}

/** A line around what is cut to a [Squircle] of this radius: along that curve, which an arc of a circle leaves at the corners. */
fun DrawScope.drawEdge(radius: Dp, colour: Color, wide: Dp) =
    drawOutline(Squircle(radius).createOutline(size, layoutDirection, this), colour, style = Stroke(wide.toPx()))
