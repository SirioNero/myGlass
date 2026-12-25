package io.github.sirionero.myglass.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.press

/** How large the button is that takes a tile away from a Home that is being changed, the sign on it, and the line around it. */
internal val MINUS = 22.dp
private val SIGN = 12.dp
private val LINE = 1.dp

/** How much there is of that line, of the colour of the text. */
private const val FAINT = 0.16f

/** Whether what is seen of a tile is as large as its cells, but for the room around it, and not as an icon. */
private val Tile.whole: Boolean get() = widget != null || guest != null || large

/**
 * Where that button is on a [tile] of this [size], from the corner of its cells: right on the corner of what it takes away.
 * It comes as far out of that, on an icon as on a widget, as a cell leaves around what is in it.
 */
internal fun minusOf(tile: Tile, size: DpSize, iconSize: Dp, names: Boolean): DpOffset =
    if (tile.whole) DpOffset.Zero else DpOffset((size.width - iconSize) / 2 - WIDGET_ROOM, if (names) 0.dp else (size.height - iconSize) / 2 - WIDGET_ROOM)

/**
 * What is seen of that button, and what a screen reader finds, which hears [what] it takes away. A flat disc: there is one
 * on everything, and with a pane each they were as many as all the others of the Home together.
 *
 * @param seen how much of it there is, for one that comes and goes with what it is on
 */
@Composable
internal fun MinusButton(what: String, modifier: Modifier = Modifier, seen: (() -> Float)? = null, remove: () -> Unit) {
    val theme = LocalTheme.current
    val says = stringResource(R.string.take_away, what)
    Box(
        modifier
            .press(onClick = remove)
            .semantics { contentDescription = says }
            .size(MINUS)
            // On its own: what it lies on may be a pane, and the light draws that again.
            .graphicsLayer {
                if (seen != null) alpha = seen()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawBehind {
                drawCircle(theme.plane.copy(alpha = 1f))
                drawCircle(theme.ink.copy(alpha = FAINT), (size.minDimension - LINE.toPx()) / 2, style = Stroke(LINE.toPx()))
            },
        Alignment.Center,
    ) { GlyphIcon(Glyph.Minus, theme.ink, size = SIGN) }
}
