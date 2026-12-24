package io.github.sirionero.myglass.home

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.springTo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.floor

/**
 * A folder that opens and closes, as something that moves. As with the [Sheet], all that moves is in [open], which is read
 * only where things are placed and drawn; what is read elsewhere changes once for each opening. It can be sent back at any
 * point of its way, and turns there, with the speed it had.
 */
@Stable
class Unfold(private val scope: CoroutineScope, private val clock: () -> Long = System::nanoTime) {
    /** The folder that is open or moving, by its id; null when there is none. */
    var folder by mutableStateOf<String?>(null)
        private set

    /** From 0, closed, to 1; a little over it for a moment when it arrives. */
    var open by mutableFloatStateOf(0f)
        private set

    /** Open, or on its way to be: whose the touches are, and what a screen reader finds. */
    var wanted by mutableStateOf(false)
        private set

    /** Its name is being written. */
    var naming by mutableStateOf(false)

    /** The place, among the others, for the app that is carried around in it; less than zero while none is. */
    var gap by mutableIntStateOf(-1)

    private var moving: Job? = null
    private var speed = 0f

    fun open(id: String, naming: Boolean = false) {
        // Of two folders only one is seen: the one that was on its way back is in its place.
        if (folder != id) shut()
        folder = id
        this.naming = naming
        go(true)
    }

    fun close() {
        naming = false
        if (wanted) go(false)
    }

    /** Closed at once, with nothing to see. */
    fun shut() {
        moving?.cancel()
        folder = null
        open = 0f
        speed = 0f
        wanted = false
        naming = false
        gap = -1
    }

    private fun go(to: Boolean) {
        moving?.cancel()
        wanted = to
        moving = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            springTo(open, if (to) 1f else 0f, Motion.Unfold, speed, clock()) {
                open = eased(value)
                speed = velocity
                // Closed is closed: the spring doesn't swing back from there.
                if (!to && value <= 0f) cancelAnimation()
            }
            if (to) {
                open = 1f
                speed = 0f
            } else {
                shut()
            }
        }
    }
}

/** How many apps are side by side in a folder, closed or open, and how many of them are seen in it while it is closed. */
const val ABREAST = 3
const val PEEK = 9

/** No more rows than these are seen at once in an open folder, on however high a screen: the others scroll. */
private const val MOST_ROWS = 4

/**
 * Where the small icons of the apps are on a closed folder, of side 1: how large each of them is, how far the middle of
 * one is from that of the next, and how far the [first] is from the two edges that it is near to.
 */
@Immutable
data class Minis(val side: Float, val pitch: Float, private val first: Float) {
    fun middle(index: Int) = Offset(first + index % ABREAST * pitch, first + index / ABREAST * pitch)

    /** The small icon at [index]. Of those that aren't seen there is only a point, under the last one that is. */
    fun square(index: Int): Rect = Rect(middle(index.coerceAtMost(PEEK - 1)), if (index < PEEK) side / 2 else 0f)

    companion object {
        /** What is left of a folder with one app: that app, as large as it is on the Home. */
        val One = Minis(side = 1f, pitch = 1f, first = 0.5f)

        /** On a [round] slab they stay farther from the edge: there are no corners for them. */
        fun on(round: Boolean): Minis {
            val inset = if (round) 0.21f else 0.16f
            val gap = if (round) 0.035f else 0.045f
            val side = (1f - 2 * inset - (ABREAST - 1) * gap) / ABREAST
            return Minis(side, side + gap, inset + side / 2)
        }
    }
}

/**
 * What has just come into a closed [folder]: the apps by their keys, and where the icon of each was seen a moment before, in
 * sides of the folder and from its corner. Each goes from there to its small place.
 */
@Immutable
class Arrival(val folder: String, val from: Map<String, Rect>)

/** This part of the window as an [Arrival] says it, for a folder whose [slab] is drawn [large] times as large for now. */
internal fun Rect.on(slab: Rect, large: Float): Rect {
    fun x(at: Float) = (at - slab.center.x) / (slab.width * large) + 0.5f
    fun y(at: Float) = (at - slab.center.y) / (slab.height * large) + 0.5f
    return Rect(x(left), y(top), x(right), y(bottom))
}

/** [by] times as large, around a point. */
internal fun Rect.scaled(by: Float, around: Offset = center) = Rect(around + (topLeft - around) * by, around + (bottomRight - around) * by)

/** Where everything in an open folder lies, in the pixels of the window. */
@Immutable
data class Opened(
    val count: Int,
    /** The pane of glass, with the name of the folder in the [title] of it, and [edge] around the apps. */
    val panel: Rect,
    val title: Float,
    val edge: Float,
    val cell: Size,
    /** From the corner of a cell to the middle of the icon in it. */
    val middle: Offset,
) {
    val rows: Int get() = rowsOf(count)

    /** Where the apps are seen: those that don't fit scroll. */
    val view: Rect get() = Rect(panel.left + edge, panel.top + title, panel.right - edge, panel.bottom - edge)

    /** The corner of the cell in this [place], from that of the first. */
    fun corner(place: Int) = Offset(place % ABREAST * cell.width, place / ABREAST * cell.height)

    /** The place for an app that has its middle [at] this point, when the apps have been [scrolled] this far. */
    fun place(at: Offset, scrolled: Float): Int {
        val col = floor((at.x - view.left) / cell.width).toInt().coerceIn(0, ABREAST - 1)
        val row = floor((at.y - view.top + scrolled) / cell.height).toInt().coerceIn(0, maxOf(rows, 1) - 1)
        return (row * ABREAST + col).coerceIn(0, maxOf(count, 1) - 1)
    }
}

private fun rowsOf(count: Int) = (count + ABREAST - 1) / ABREAST

/**
 * A folder with [count] apps, open in the middle of what is [free] of the screen. Its cells are those of the Home, so its
 * apps are as large as they are there and as far from each other. Of more rows than there is room for, half of the last
 * one is seen: it says that there is more below.
 */
fun Grid.openedOf(count: Int, free: Rect, title: Float, edge: Float): Opened {
    val cell = Size(minOf(cellW, (free.width - 2 * edge) / ABREAST), cellH)
    val rows = rowsOf(count).coerceAtLeast(1)
    val most = floor((free.height - title - edge) / cell.height).coerceIn(1f, MOST_ROWS.toFloat())
    val seen = if (rows <= most) rows.toFloat() else maxOf(most - 0.5f, 1f)
    val size = Size(ABREAST * cell.width + 2 * edge, title + seen * cell.height + edge)
    val panel = Rect(Offset(free.center.x - size.width / 2, free.center.y - size.height / 2), size)
    return Opened(count, panel, title, edge, cell, iconBox(Rect(Offset.Zero, cell), icon, room).center)
}

/**
 * The apps of a folder between closed and open, [open] from 0 to 1: closed, each is where its small icon is on the
 * [from] of the folder, and open where it is in the panel; and each goes from there to there along a line. The one
 * movement that all of them make together is this: what is in the view of the apps is drawn from [corner] on, [wide]
 * and [high] times as large; and in it each icon is drawn [iconWide] and [iconHigh] times as large around its middle,
 * so that it is always a square.
 */
class Way(from: Rect, minis: Minis, to: Opened, panel: Rect, icon: Float, open: Float) {
    val wide = between(minis.pitch * from.width / to.cell.width, 1f, open)
    val high = between(minis.pitch * from.height / to.cell.height, 1f, open)
    val corner: Offset
    val iconWide: Float
    val iconHigh: Float

    init {
        val small = from.topLeft + minis.middle(0) * from.width
        val large = panel.topLeft + Offset(to.edge, to.title) + to.middle
        val middle = Offset(between(small.x, large.x, open), between(small.y, large.y, open))
        corner = middle - Offset(to.middle.x * wide, to.middle.y * high)
        val side = between(minis.side * from.width / icon, 1f, open)
        iconWide = side / wide
        iconHigh = side / high
    }
}

/** From [one] to [other], [part] of the way; past 1 it goes on. */
internal fun between(one: Float, other: Float, part: Float): Float = one + (other - one) * part

internal fun between(one: Rect, other: Rect, part: Float) = Rect(
    between(one.left, other.left, part),
    between(one.top, other.top, part),
    between(one.right, other.right, part),
    between(one.bottom, other.bottom, part),
)

/**
 * The place of the app at [index] while the one at [lifted] is carried over the [gap]th place: those between where it was
 * and where it would go move by one. With none lifted each is in its own.
 */
fun placeOf(index: Int, lifted: Int, gap: Int): Int = when {
    lifted < 0 || gap < 0 -> index
    index == lifted -> gap
    index in lifted + 1..gap -> index - 1
    index in gap until lifted -> index + 1
    else -> index
}
