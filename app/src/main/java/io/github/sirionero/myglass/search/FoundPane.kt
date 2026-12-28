package io.github.sirionero.myglass.search

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.home.scrollsAlone
import io.github.sirionero.myglass.ui.LocalUnder
import io.github.sirionero.myglass.ui.Under
import io.github.sirionero.myglass.ui.fadingOut
import io.github.sirionero.myglass.ui.readable

/**
 * The pane that what is found lies on: how round it is, and how far from its outline its rows are. So far in are the apps over
 * it too, which lie on no pane: they are in the columns of the Home, and the pane is as much wider as the dock is there.
 */
internal val ROUND = 24.dp
internal val EDGE = 6.dp

/** How far it is from the apps over it, or from the field where there are none. */
private val UNDER_APPS = 12.dp
private val UNDER_FIELD = 10.dp

/**
 * For who has the screen read: the field comes first, then the apps, then the rest. The lists under them are as large as the
 * screen, and by where they begin they would come before.
 */
internal fun Modifier.readAhead(by: Int): Modifier = semantics {
    isTraversalGroup = true
    traversalIndex = -by.toFloat()
}

/** Of a pane that has more rows than there is room for: how high it is at the least, also where the keyboard then hides some of it. */
private val LEAST = 120.dp

/** How high at the most a strip is where rows that go on fade out: most of a row, or its words would seem cut in the middle. */
private val FADE = 44.dp

/**
 * Where what is found lies on the screen, in pixels from its top: the apps, and under them the pane with all the rest. It
 * is written as that is laid out, and read then, and by who has to know what a touch has missed.
 */
class Extent {
    /** Where the apps end, or zero if there are none. */
    internal var apps = 0

    /** Where the pane begins, how high it is, which is zero if there is none, and whether it has more rows than it shows. */
    internal var top = 0
    internal var high = 0
    internal var more = false

    /**
     * How high the strips are where the rows fade out, at the top of the pane and at its bottom. Unlike the rest of this they
     * are drawn again when they change, which is only near the first row and the last one.
     */
    internal var over by mutableIntStateOf(0)
        private set
    internal var under by mutableIntStateOf(0)
        private set

    /** Where the last of it all ends. */
    val end: Int get() = if (high > 0) top + high else apps

    /**
     * The rows on the pane go down to [rows] pixels under its top, or there are [more] than it can show. Then it goes as far
     * down as there is [room] for it, and [least] at the least. While they scroll it stays as it is.
     */
    internal fun holds(rows: Int, more: Boolean, room: Int, least: Int) {
        val most = maxOf(room, least)
        this.more = more
        high = if (more) most else minOf(rows, most)
    }

    /**
     * The rows go down to [rows] pixels under the top of the pane, and [gone] pixels of them are over it. At an end where some
     * are out of it they fade, along [most] pixels, or as many as are out there: once they are all in, nothing is left of that.
     * And along no more than a third of the pane, or of a low one there would be little left that is all there.
     */
    internal fun fades(gone: Int, rows: Int, most: Int) {
        val strip = minOf(most, high / 3)
        over = gone.coerceIn(0, strip)
        under = (rows - high).coerceIn(0, strip)
    }

    /** A row that has gone out of the pane is not seen there, and is there all the same for a touch that comes at [y]. */
    internal fun hides(y: Float): Boolean = more && (y < top || y > top + high)

    /**
     * What the pane shows of a row that is [at] this place: the list is as large as the screen, and the row as large as it is, also
     * where the pane cuts it. With the [keyboard] up, all of it under the top: the menu of the row sends the keyboard away, and then
     * the pane goes as far down as there is room for. Of one all out of it, nothing, at the edge that is nearer.
     */
    internal fun shows(at: Rect, keyboard: Boolean): Rect {
        if (!more) return at
        val last = if (keyboard) Float.POSITIVE_INFINITY else end.toFloat()
        val from = at.top.coerceIn(top.toFloat(), last)
        return at.copy(top = from, bottom = at.bottom.coerceIn(from, last))
    }
}

/**
 * The [apps] that are found, if there are any, and under them all the rest, [rows] of one [list] on one pane of glass, so far
 * [apart] from them. [padding] is the room around both, and says how far down the pane may go; [field] is where what is over
 * them ends. The list is as large as the screen, so that a finger scrolls it from wherever it begins, but on an app: those stay
 * there. Apps that take no room are none, and without rows there is no pane.
 */
@Composable
internal fun AppsOverPane(
    list: LazyListState,
    extent: Extent,
    padding: PaddingValues,
    field: () -> Int,
    apps: @Composable () -> Unit,
    apart: Dp = UNDER_APPS,
    rows: (LazyListScope.() -> Unit)?,
) = Layout(
    listOf(
        apps,
        {
            if (rows != null) {
                val density = LocalDensity.current
                val room = remember(padding, extent, density) { Room(padding, extent, density) }
                CompositionLocalProvider(LocalUnder provides Under.Glass) {
                    LazyColumn(Modifier.onPane(list, extent, padding).scrollsAlone(list), list, room, content = rows)
                }
            }
        },
    ),
    Modifier.fillMaxSize(),
) { (over, under), constraints ->
    val left = (padding.calculateLeftPadding(layoutDirection) + EDGE).roundToPx()
    val wide = constraints.maxWidth - left - (padding.calculateRightPadding(layoutDirection) + EDGE).roundToPx()
    val high = padding.calculateTopPadding().roundToPx()
    val found = over.firstOrNull()?.measure(Constraints.fixedWidth(wide))?.takeIf { it.height > 0 }
    extent.apps = if (found == null) 0 else high + found.height
    extent.top = if (found == null) field() + UNDER_FIELD.roundToPx() else extent.apps + apart.roundToPx()
    // It is as large as the screen whatever it is told here. But told of another height, the least it may have, it is laid
    // out again in this same frame, when its pane begins somewhere else.
    val all = under.firstOrNull()?.measure(constraints.copy(minHeight = extent.top.coerceIn(0, constraints.maxHeight)))
    // With no pane, nothing ends where it did.
    if (all == null) extent.holds(rows = 0, more = false, room = 0, least = 0)
    layout(constraints.maxWidth, constraints.maxHeight) {
        // The light draws the pane again, and with it all that is in its layer: the names of the apps have no part in that.
        all?.placeWithLayer(0, 0)
        // Over the list.
        found?.place(left, high)
    }
}

/** The room around the rows, in a list as large as the screen: what is [around] their pane, and the margins of that. */
private class Room(private val around: PaddingValues, private val extent: Extent, private val density: Density) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection) = around.calculateLeftPadding(layoutDirection) + EDGE
    override fun calculateTopPadding() = with(density) { extent.top.toDp() } + EDGE
    override fun calculateRightPadding(layoutDirection: LayoutDirection) = around.calculateRightPadding(layoutDirection) + EDGE
    override fun calculateBottomPadding() = around.calculateBottomPadding() + EDGE
}

/**
 * On a [list] as large as the screen, the pane that its rows lie on, and to which they are cut: from where [extent] says that
 * it begins, as high as they are, and no farther down than what is [around] it allows.
 *
 * It is laid out with the rows, in one piece: it never comes a frame after them. And it changes with what they are, and with
 * the keyboard, never while they scroll: each time that it has another height its glass is worked out again.
 */
@Composable
private fun Modifier.onPane(list: LazyListState, extent: Extent, around: PaddingValues): Modifier = this
    .pointerInput(extent) {
        awaitPointerEventScope {
            while (true) for (one in awaitPointerEvent(PointerEventPass.Initial).changes) if (one.changedToDown() && extent.hides(one.position.y)) one.consume()
        }
    }
    .layout { measurable, constraints ->
        // Of the least that it may have the pane knows nothing, or it would be as high as that.
        val pane = measurable.measure(Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight))
        layout(constraints.maxWidth, constraints.maxHeight) { pane.place(around.calculateLeftPadding(layoutDirection).roundToPx(), extent.top) }
    }
    .glass(readable(Pane.Card.copy(radius = ROUND)))
    .drawWithCache {
        val outline = Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(ROUND.toPx()))) }
        onDrawWithContent { clipPath(outline) { this@onDrawWithContent.drawContent() } }
    }
    // What is over a glass has a layer of its own: the light draws the glass again, and not what is written on it.
    .graphicsLayer { }
    .drawWithContent { fadingOut(extent.over.toFloat(), extent.under.toFloat()) }
    .layout { measurable, constraints ->
        val rows = measurable.measure(Constraints.fixed(constraints.maxWidth, constraints.maxHeight))
        val left = around.calculateLeftPadding(layoutDirection).roundToPx()
        val right = around.calculateRightPadding(layoutDirection).roundToPx()
        // This is laid out each time that the list is: nobody has to tell it that something there has changed.
        Snapshot.withoutReadObservation {
            val seen = list.layoutInfo.visibleItemsInfo
            val last = seen.lastOrNull()
            val ends = if (last == null) 0 else last.offset + last.size + 2 * EDGE.roundToPx()
            extent.holds(
                rows = ends,
                more = list.canScrollForward || list.canScrollBackward,
                room = constraints.maxHeight - around.calculateBottomPadding().roundToPx() - extent.top,
                least = LEAST.roundToPx(),
            )
            extent.fades(gone = -(seen.firstOrNull()?.offset ?: 0), rows = ends, most = FADE.roundToPx())
        }
        layout(constraints.maxWidth - left - right, extent.high) { rows.place(-left, -extent.top) }
    }
