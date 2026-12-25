package io.github.sirionero.myglass.glass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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

/** The curve of the corners the shader draws with: that of the glass, [corner], or an arc of a circle. */
fun paneCorner(radius: Float, half: Float, corner: Float): Float =
    // A capsule needs round ends: the longer curve only fits where there is a straight side.
    if (radius > half * 0.92f) 2f else corner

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
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(paneOutline(size, with(density) { radius.toPx() }, corner))
}

/** The points of the outline that a pane has in a glass with this [corner]. */
fun panePoints(width: Float, height: Float, radius: Float, corner: Float): FloatArray =
    squirclePoints(width, height, radius, paneCorner(radius, minOf(width, height) / 2f, corner))

private fun paneOutline(size: Size, radius: Float, corner: Float, at: Offset = Offset.Zero): Path {
    val points = panePoints(size.width, size.height, radius, corner)
    return Path().apply {
        moveTo(at.x + points[0], at.y + points[1])
        for (i in 2 until points.size step 2) lineTo(at.x + points[i], at.y + points[i + 1])
        close()
    }
}

/** A flat tile where a pane would lie on a pane, with the outline that the pane has elsewhere, in a glass with this [corner]. */
fun DrawScope.drawTile(colour: Color, at: Offset, size: Size, radius: Float, corner: Float) = drawPath(paneOutline(size, radius, corner, at), colour)

/** A line of [light] on the edge of such a tile, so [wide] and all of it inside. */
fun DrawScope.drawTileEdge(light: Brush, at: Offset, size: Size, radius: Float, corner: Float, wide: Float, alpha: Float) =
    drawPath(paneOutline(Size(size.width - wide, size.height - wide), radius - wide / 2, corner, at + Offset(wide / 2, wide / 2)), light, alpha, Stroke(wide))

/** A line around what is cut to a [Squircle] of this radius: along that curve, which an arc of a circle leaves at the corners. */
fun DrawScope.drawEdge(radius: Dp, colour: Color, wide: Dp) =
    drawOutline(Squircle(radius).createOutline(size, layoutDirection, this), colour, style = Stroke(wide.toPx()))
