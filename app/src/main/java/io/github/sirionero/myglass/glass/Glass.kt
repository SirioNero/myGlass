package io.github.sirionero.myglass.glass

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.LocalTheme

/** The size and thickness of one pane; what it is made of comes from the theme. */
@Immutable
data class Pane(
    val radius: Dp = 30.dp,
    val bevel: Dp = 20.dp,
    val bend: Dp = 30.dp,
    /** How high it floats, which is how far its shadow spreads. */
    val lift: Dp = 26.dp,
    val drop: Dp = 8.dp,
    /** Null for the theme's. */
    val tint: Color? = null,
    val cover: Float? = null,
    val relief: Float = 1f,
) {
    companion object {
        val Card = Pane()
        val Bar = Pane(radius = 34.dp, bevel = 22.dp, bend = 36.dp)
        val Icon = Pane(radius = 17.dp, bevel = 9.dp, bend = 14.dp, lift = 12.dp, drop = 4.dp)
        val Pill = Pane(radius = 18.dp, bevel = 9.dp, bend = 16.dp, lift = 12.dp, drop = 4.dp)
    }
}

/** Where the light comes from, as a unit vector on the screen. */
val LocalLight = staticCompositionLocalOf<State<Offset>> { mutableStateOf(STILL_LIGHT) }

val STILL_LIGHT = Offset(-0.55f, -0.835f)

private var source: String? = null

private fun source(context: Context): String =
    source ?: context.assets.open("shaders/glass.agsl").bufferedReader().use { it.readText() }.also { source = it }

/** Draws panes with shaders/glass.agsl. */
class PanePainter(context: Context) {
    private val shader = RuntimeShader(source(context))
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** [at] is the pane's place on [canvas], [origin] its place in the window. */
    fun draw(
        canvas: Canvas,
        density: Density,
        backdrop: Backdrop,
        look: GlassLook,
        light: Offset,
        pane: Pane,
        at: Offset,
        origin: Offset,
        size: Size,
    ) = with(density) {
        if (size.width < 1f || size.height < 1f) return@with
        val half = minOf(size.width, size.height) / 2f
        val radius = pane.radius.toPx().coerceIn(1f, half)
        shader.setInputShader("sharp", backdrop.sharpShader)
        shader.setInputShader("soft", backdrop.softShader)
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("origin", origin.x, origin.y)
        shader.setFloatUniform("radius", radius)
        // A capsule needs round ends: the longer curve only fits where there is a straight side.
        shader.setFloatUniform("corner", if (radius > half * 0.92f) 2f else look.corner)
        shader.setFloatUniform("bevel", pane.bevel.toPx().coerceAtMost(half * 0.9f))
        shader.setFloatUniform("bend", pane.bend.toPx().coerceAtMost(half * 1.4f) * look.bend * pane.relief.coerceAtMost(1f))
        shader.setFloatUniform("split", look.split)
        shader.setFloatUniform("frost", look.frost)
        shader.setFloatUniform("vivid", look.vivid)
        shader.setFloatUniform("relief", look.relief * pane.relief)
        shader.setFloatUniform("rim", look.rim * (0.35f + 0.65f * pane.relief).coerceAtMost(1.2f))
        shader.setFloatUniform("line", 1.1.dp.toPx())
        shader.setFloatUniform("light", light.x, light.y)
        val lift = pane.lift.toPx()
        shader.setFloatUniform("shadowSize", lift)
        shader.setFloatUniform("shadowDrop", pane.drop.toPx())
        val tint = pane.tint?.toArgb() ?: hexToArgb(look.tint) ?: 0
        shader.setColorUniform("tint", Color(tint).copy(alpha = (pane.cover ?: look.cover).coerceIn(0f, 1f)).toArgb())
        shader.setColorUniform("shadow", Color(hexToArgb(look.shadow) ?: 0).copy(alpha = look.shade.coerceIn(0f, 1f)).toArgb())
        paint.shader = shader
        val margin = lift * 1.3f + pane.drop.toPx()
        canvas.save()
        canvas.translate(at.x, at.y)
        canvas.drawRect(-margin, -margin, size.width + margin, size.height + margin, paint)
        canvas.restore()
    }
}

@Composable
fun rememberPanePainter(): PanePainter {
    val context = LocalContext.current
    return remember { PanePainter(context) }
}

/** Makes what it is applied to a pane of glass over the wallpaper. */
@Composable
fun Modifier.glass(pane: Pane = Pane.Card): Modifier {
    val backdrop = LocalBackdrop.current
    val look = LocalTheme.current.look.glass
    val light = LocalLight.current
    val painter = rememberPanePainter()
    var origin by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { origin = it.positionInWindow() }
        .drawBehind {
            if (backdrop != null) {
                drawIntoCanvas {
                    painter.draw(it.nativeCanvas, this, backdrop, look, light.value, pane, Offset.Zero, origin, size)
                }
            }
        }
}
