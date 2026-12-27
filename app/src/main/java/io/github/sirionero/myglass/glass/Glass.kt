package io.github.sirionero.myglass.glass

import android.content.Context
import android.graphics.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireView
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.LocalTheme

/** The size and thickness of one pane; what it is made of comes from the theme. */
@Immutable
data class Pane(
    val radius: Dp = 30.dp,
    /** How wide its edge is in a glass with a deep relief: a thin sheet has three tenths of it ([cutOf]). */
    val bevel: Dp = 20.dp,
    /** How far that edge moves what is behind it, at the outline; less in a thin sheet, as the edge is narrower. */
    val bend: Dp = 30.dp,
    /** How high it floats, which is how far its shadow spreads. */
    val lift: Dp = 26.dp,
    val drop: Dp = 8.dp,
    /** Null for the theme's. */
    val tint: Color? = null,
    val cover: Float? = null,
    /** Times the relief of the theme: 0 for a flat pane with no lens, and a fainter line on its edge. */
    val relief: Float = 1f,
    /** Null for the theme's: how much what is behind it is blurred, from 0 to 1; */
    val frost: Float? = null,
    /** and how much its colours are pushed, where 1 leaves them as they are. */
    val vivid: Float? = null,
) {
    /**
     * This pane to read on, as a menu, a question or the cards of a page are, in a glass that covers so much by itself: it
     * covers [READ] at the least, or as much as is said, all that is behind it is blurred and none of its colours is pushed.
     * The strong colours of a wallpaper stay a hint behind the text, and never a band across it.
     */
    fun toRead(cover: Float, least: Float = READ): Pane = copy(cover = maxOf(cover, least), frost = 1f, vivid = 1f)

    /**
     * This pane on its way to become the [other], whose glass covers more than that of the theme, [glass], blurs all that is
     * behind it and pushes none of its colours. At both ends it is the pane that is there, and nothing worked out from it: one
     * that travels takes the place of one that is still, and gives it back, and not a point of them may change.
     */
    fun towards(other: Pane, part: Float, glass: GlassLook): Pane = if (part == 0f) this else if (part == 1f) other else Pane(
        radius = lerp(radius, other.radius, part),
        bevel = lerp(bevel, other.bevel, part),
        bend = lerp(bend, other.bend, part),
        lift = lerp(lift, other.lift, part),
        drop = lerp(drop, other.drop, part),
        relief = between(relief, other.relief, part.coerceIn(0f, 1f)),
        tint = other.tint?.let { to ->
            val from = tint ?: Color(hexToArgb(glass.tint) ?: 0)
            // Nearly always the same: not when the text of the theme isn't read on the colour of its glass.
            if (from == to) to else lerp(from, to, part.coerceIn(0f, 1f))
        },
        cover = between(cover ?: glass.cover, other.cover ?: glass.cover, part.coerceAtMost(1f)),
        frost = between(frost ?: glass.frost, other.frost ?: glass.frost, part.coerceAtMost(1f)),
        vivid = between(vivid ?: glass.vivid, other.vivid ?: glass.vivid, part.coerceAtMost(1f)),
    )

    companion object {
        /** How much a pane to read on covers, at the least. */
        const val READ = 0.78f
        val Card = Pane()

        /**
         * In the list of the apps: over it the wallpaper is blurred already, and a glass that let through some of it as it is,
         * as those of the themes do, would have sharp lines in it that are nowhere around.
         */
        val Shelf = Pane(frost = 1f)
        val Bar = Pane(radius = 34.dp, bevel = 22.dp, bend = 36.dp)
        val Icon = Pane(radius = 17.dp, bevel = 9.dp, bend = 14.dp, lift = 12.dp, drop = 4.dp)
        val Pill = Pane(radius = 18.dp, bevel = 9.dp, bend = 16.dp, lift = 12.dp, drop = 4.dp)
    }
}

private fun between(one: Float, other: Float, part: Float): Float = one + (other - one) * part

/** Where the light comes from, as a unit vector on the screen. */
val LocalLight = staticCompositionLocalOf<State<Offset>> { mutableStateOf(STILL_LIGHT) }

val STILL_LIGHT = Offset(-0.55f, -0.835f)

/** Draws panes with shaders/glass.agsl on a canvas of one's own; what is laid out as a pane has [glass]. */
class PanePainter(context: Context) {
    private val cuts = CutMemo()

    init {
        Glazier.warm(context)
    }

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
    ) {
        if (size.width < 1f || size.height < 1f) return
        Glazier.draw(canvas, backdrop, cuts.cut(density, look, pane, size.width, size.height), at, origin, light)
    }
}

@Composable
fun rememberPanePainter(): PanePainter {
    val context = LocalContext.current
    return remember { PanePainter(context) }
}

/** Makes what it is applied to a pane of glass over the wallpaper: of this [look], or of the glass of the theme it is in. */
@Composable
fun Modifier.glass(pane: Pane = Pane.Card, look: GlassLook = LocalTheme.current.look.glass): Modifier =
    this then GlassElement(pane, look, LocalBackdrop.current, LocalLight.current)

private data class GlassElement(
    private val pane: Pane,
    private val look: GlassLook,
    private val backdrop: Backdrop?,
    private val light: State<Offset>,
) : ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(pane, look, backdrop, light)

    override fun update(node: GlassNode) = node.set(pane, look, backdrop, light)

    override fun InspectorInfo.inspectableProperties() {
        name = "glass"
        properties["pane"] = pane
    }
}

/**
 * A pane that is laid out. It is told where it is and keeps it in a field, with no state to write and to read
 * back; it works its cut out again only when its size or its theme change; and it reads the light only while it
 * draws, so a light that moves draws the panes again and composes nothing.
 */
private class GlassNode(
    private var pane: Pane,
    private var look: GlassLook,
    private var backdrop: Backdrop?,
    private var light: State<Offset>,
) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var cut: Cut? = null
    private var cutDensity = 0f
    private var origin = Offset.Zero
    private var lit = STILL_LIGHT

    // Until it is told, it is: of the two mistakes, only a pane that is seen and not drawn again would show.
    private var seen = true

    fun set(pane: Pane, look: GlassLook, backdrop: Backdrop?, light: State<Offset>) {
        if (pane != this.pane || look != this.look) cut = null
        this.pane = pane
        this.look = look
        this.backdrop = backdrop
        this.light = light
    }

    override fun onAttach() {
        seen = true
        Glazier.warm(requireView().context)
    }

    override fun onReset() {
        seen = true
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val at = coordinates.positionInWindow()
        // Told again where it already was.
        if (seen && at == origin) return
        // A pane out of sight stays as it was last drawn, and asks to be drawn again when it comes back and not
        // at every step on the way: every page of the Home is there all the time, and one is looked at.
        val now = sight(coordinates)
        if (now) invalidateDraw()
        origin = at
        seen = now
    }

    private fun sight(coordinates: LayoutCoordinates): Boolean {
        val window = coordinates.findRootCoordinates().size
        // As far as its shadow reaches, and a pixel more.
        val reach = with(requireDensity()) { pane.lift.toPx() * 1.3f + pane.drop.toPx() } + 1f
        val right = coordinates.size.width + reach
        val bottom = coordinates.size.height + reach
        return inSight(
            coordinates.localToRoot(Offset(-reach, -reach)),
            coordinates.localToRoot(Offset(right, -reach)),
            coordinates.localToRoot(Offset(right, bottom)),
            coordinates.localToRoot(Offset(-reach, bottom)),
            window.width.toFloat(),
            window.height.toFloat(),
        )
    }

    override fun ContentDrawScope.draw() {
        val backdrop = backdrop
        val width = size.width
        val height = size.height
        if (backdrop != null && width >= 1f && height >= 1f) {
            var cut = cut
            if (cut == null || cut.width != width || cut.height != height || cutDensity != density) {
                cut = cutOf(this, look, pane, width, height)
                this@GlassNode.cut = cut
                cutDensity = density
            }
            // Out of sight it doesn't even read the light, and keeps the one it had: nothing is drawn again for
            // what nobody sees.
            if (seen) lit = light.value
            Glazier.draw(drawContext.canvas.nativeCanvas, backdrop, cut, Offset.Zero, origin, lit)
        }
        drawContent()
    }
}
