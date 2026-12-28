package io.github.sirionero.myglass.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.guest.Guests
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.widget.Stand

/** How large the button is that takes a tile away from a Home that is being changed, the sign on it, and the line around it. */
private val MINUS = 22.dp
private val SIGN = 12.dp
private val LINE = 1.dp

/** How much there is of that line, of the colour of the text. */
private const val FAINT = 0.16f

/**
 * That button on a [tile], which is [from] there: its middle is [at] this point of the screen, and [middle] is that of what
 * it takes away.
 */
class Minus(val tile: Tile, val from: Origin, val at: Offset, val middle: Offset)

/** Whether what is seen of a tile is as large as its cells, but for the room around it, and not as an icon. */
private val Tile.whole: Boolean get() = widget != null || guest != null || large

/**
 * Whether the widget of a tile has nothing behind it on the Home, as its thread says ([thread]): one of myGlass that [stands]
 * bare where it is, one of another app that has no pane there, from its [guests]. Its button goes on the corner of its box.
 */
internal fun Tile.nude(stands: Map<String, Stand>, guests: Guests): Boolean = when {
    widget != null -> stands[id]?.paned(widget.base) == false
    guest != null -> guest.id in guests.live && guests.behind[guest.id]?.pane == null
    else -> false
}

/**
 * Where that button is on a [tile] of this [size], from the corner of its cells: right on the corner of what it takes away.
 * It comes as far out of that, on an icon as on a widget, as a cell leaves around what is in it: its middle is 4 dp inside
 * the edge that is seen, the curve of an icon or of a pane, and covers nothing there. A widget that is [nude] has no edge,
 * and its first letter begins 8 dp from the corner of its box: the middle is right on that corner, 4 dp out of its cell.
 */
internal fun minusOf(tile: Tile, size: DpSize, iconSize: Dp, names: Boolean, nude: Boolean = false): DpOffset = when {
    !tile.whole -> DpOffset((size.width - iconSize) / 2 - WIDGET_ROOM, if (names) 0.dp else (size.height - iconSize) / 2 - WIDGET_ROOM)
    nude -> DpOffset(WIDGET_ROOM - MINUS / 2, WIDGET_ROOM - MINUS / 2)
    else -> DpOffset.Zero
}

/** The button of a [tile] that has these [cells] of the screen, [nude] or not: where a finger means it is where it is seen. */
private fun Grid.minusOn(tile: Tile, from: Origin, cells: Rect, named: Boolean, nude: Boolean, density: Density): Minus = with(density) {
    val corner = minusOf(tile, cells.size.toDpSize(), icon.toDp(), named, nude)
    val middle = if (tile.whole) cells.center else picture(tile, cells, named).center
    Minus(tile, from, cells.topLeft + Offset((corner.x + MINUS / 2).toPx(), (corner.y + MINUS / 2).toPx()), middle)
}

/** Those of the tiles of a [page], or of none while it turns, and of the dock. Of a widget [nude] says whether it has nothing behind it. */
internal fun Grid.minusesOn(page: Int?, shown: Shown, density: Density, nude: (Tile) -> Boolean): List<Minus> =
    shown.tiles.filter { it.page == page }.map { minusOn(it, Origin.Page, cells(it), shown.names, nude(it), density) } +
        shown.dock.mapIndexed { index, tile -> minusOn(tile, Origin.Dock, docked(index, shown.dock.size), shown.dockNames, false, density) }

/** Those of the [apps] of the folder with this [id], which is [open] over the Home: not of what is [scrolled] out of sight there. */
internal fun Grid.minusesIn(id: String, open: Opened, apps: List<String>, scrolled: Float, density: Density): List<Minus> =
    apps.mapIndexed { index, app ->
        val corner = open.view.topLeft + open.corner(index) - Offset(0f, scrolled)
        minusOn(inside(id, app), Origin.In(id), Rect(corner, open.cell), true, false, density)
    }.filter { it.at in open.view }

/**
 * What is seen of that button, and what a screen reader finds, which hears [what] it takes away. A flat disc: there is one
 * on everything, and with a pane each they were as many as all the others of the Home together.
 *
 * No finger is read here. One that stays where it is means the button from a little beside it too, and whether it does is
 * told from the rest of what is there in one place, [SizeFrame.minusAt]; one that goes on from here takes the tile along.
 *
 * @param seen how much of it there is, for one that comes and goes with what it is on, and with the frame of a widget
 * @param hidden whether the frame of a widget is up: there is none then, for a screen reader either. Asked here, so that
 *   when the frame comes and goes only this button is made again, and not the tile it is on
 */
@Composable
internal fun MinusButton(what: String, modifier: Modifier = Modifier, seen: (() -> Float)? = null, hidden: () -> Boolean = { false }, remove: () -> Unit) {
    val theme = LocalTheme.current
    val says = stringResource(R.string.take_away, what)
    Box(
        modifier
            .then(
                if (hidden()) {
                    Modifier.clearAndSetSemantics { }
                } else {
                    Modifier.semantics(mergeDescendants = true) {
                        contentDescription = says
                        role = Role.Button
                        onClick { remove(); true }
                    }
                },
            )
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
