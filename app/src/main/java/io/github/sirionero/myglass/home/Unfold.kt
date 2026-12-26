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

    /**
     * Whether it is seen here, and not on the Home, which hides it from when it is touched to when it is closed. In the
     * first frame of that and in the last it isn't [open] at all, and is seen all the same: as it is when it is closed.
     */
    val away: Boolean get() = folder != null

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

    /** When it was asked to open, in the time of the touches. */
    var asked = 0L
        private set

    private var moving: Job? = null
    private var speed = 0f

    fun open(id: String, naming: Boolean = false) {
        // Of two folders only one is seen: the one that was on its way back is in its place.
        if (folder != id) shut()
        folder = id
        this.naming = naming
        asked = clock() / 1_000_000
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
 * Where the small icons of the apps are on a closed folder, everything in widths of it: how large each of them is, how far
 * the middle of one is from that of the next, across and down, and where that of the [first] is. So many of them are
 * [alone] in their place: a large folder with more apps than places has all the others in the last one.
 */
@Immutable
data class Minis(val side: Float, val pitch: Offset, private val first: Offset, val alone: Int = PEEK) {
    /** How many apps are seen, also those that are together in the last place. */
    val seen: Int get() = if (alone < PEEK) alone + PEEK else PEEK

    fun middle(index: Int) = Offset(first.x + index % ABREAST * pitch.x, first.y + index / ABREAST * pitch.y)

    /** The small icon at [index]. Of those that aren't [alone] there is only a point, in the middle of the last place. */
    fun square(index: Int): Rect = Rect(middle(index.coerceAtMost(PEEK - 1)), if (index < alone) side / 2 else 0f)

    /** The place that a finger [at] this point means, which goes halfway to the next ones; null by the edge of the folder. */
    fun place(at: Offset): Int? {
        val col = floor((at.x - first.x) / pitch.x + 0.5f).toInt()
        val row = floor((at.y - first.y) / pitch.y + 0.5f).toInt()
        return if (col in 0 until ABREAST && row in 0 until ABREAST) row * ABREAST + col else null
    }

    companion object {
        /** What is left of a folder with one app: that app, as large as it is on the Home. */
        val One = Minis(side = 1f, pitch = Offset(1f, 1f), first = Offset(0.5f, 0.5f))

        /** On a [round] slab they stay farther from the edge: there are no corners for them. */
        fun on(round: Boolean): Minis = if (round) within(1f, 0.21f, 0.035f) else within(1f, 0.16f, 0.045f)

        /** On a large folder with [count] apps in it, so many times as [high] as it is wide. */
        fun large(high: Float, count: Int): Minis = within(high, 0.095f, 0.055f).copy(alone = alone(count))

        /** Of the [count] apps in a large folder so many, at most, have a place of their own: when there are more, the last place is for all the others. */
        fun alone(count: Int): Int = if (count > PEEK) PEEK - 1 else PEEK

        /** So far from the edge and from each other, by its shorter side. What the other is longer goes around them and between them alike. */
        private fun within(high: Float, inset: Float, gap: Float): Minis {
            val short = minOf(high, 1f)
            val side = short * (1f - 2 * inset - (ABREAST - 1) * gap) / ABREAST
            val more = Offset(1f - short, high - short) / (ABREAST + 1f)
            return Minis(side, Offset(side + short * gap, side + short * gap) + more, Offset(short * inset + side / 2, short * inset + side / 2) + more)
        }
    }
}

/**
 * What has just come into a closed [folder]: the apps by their keys, and where the icon of each was seen a moment before, in
 * widths of the folder and from its corner. Each goes from there to its small place.
 */
@Immutable
class Arrival(val folder: String, val from: Map<String, Rect>)

/** This part of the window as an [Arrival] says it, for a folder whose [slab] is drawn [large] times as large for now. */
internal fun Rect.on(slab: Rect, large: Float): Rect {
    fun x(at: Float) = ((at - slab.center.x) / large + slab.width / 2) / slab.width
    fun y(at: Float) = ((at - slab.center.y) / large + slab.height / 2) / slab.width
    return Rect(x(left), y(top), x(right), y(bottom))
}

/** What an icon that is drawn [scale] times as large grows by, or gives way by, as a scale for something [wide] times as wide as an icon. */
internal fun asMuch(scale: Float, wide: Float): Float = 1f + (scale - 1f) / wide

/** [by] times as large, around a point. */
internal fun Rect.scaled(by: Float, around: Offset = center) = Rect(around + (topLeft - around) * by, around + (bottomRight - around) * by)

/** Where everything in an open folder lies, in the pixels of the window. */
@Immutable
data class Opened(
    val count: Int,
    /** The pane of glass, with the name of the folder in the [title] of it, and the cells of the apps an [edge] from its sides and a [foot] from its bottom. */
    val panel: Rect,
    val title: Float,
    val edge: Float,
    val foot: Float,
    val cell: Size,
    /** From the corner of a cell to the middle of the icon in it. */
    val middle: Offset,
    /** How high all of the apps are together, also those that are not seen. */
    val tall: Float,
) {
    val rows: Int get() = rowsOf(count)

    /** Where the apps are seen: those that don't fit scroll. */
    val view: Rect get() = Rect(panel.left + edge, panel.top + title, panel.right - edge, panel.bottom - foot)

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
 * A folder with [count] apps, open in the middle of what is [free] of the screen, under a [title] so high. To the eye there is
 * the same [margin] on every side of the panel: from its edge to the icons, and under the letters of the last names.
 *
 * The apps are as large as they are on the Home, and as far from each other. Only where they have much room around them there
 * they are nearer here, or no margin would be as large as what is between them: their cells come no nearer than the [least] to
 * the sides of the panel, as a name is nearly as wide as its cell, and never go on under its edge.
 *
 * Of more rows than there is room for, half of the last one is seen: it says that there is more below. They are cut farther
 * from the edge, where a name in a corner is still on the glass, and the last names, once they are there, are where they
 * would be without all this.
 */
fun Grid.openedOf(count: Int, free: Rect, title: Float, margin: Float, least: Float): Opened {
    val high = room + icon + letters
    val cell = Size(minOf(cellW, icon + 2 * (margin - least), (free.width - icon) / 2 - margin), minOf(cellH, high + margin))
    val edge = margin - (cell.width - icon) / 2
    val under = margin - (cell.height - high)
    val rows = rowsOf(count).coerceAtLeast(1)
    val most = floor((free.height - title - under) / cell.height).coerceIn(1f, MOST_ROWS.toFloat())
    val seen = if (rows <= most) rows.toFloat() else maxOf(most - 0.5f, 1f)
    val foot = if (rows <= most) under else maxOf(under, margin / 2)
    val size = Size(ABREAST * cell.width + 2 * edge, title + seen * cell.height + foot)
    val panel = Rect(Offset(free.center.x - size.width / 2, free.center.y - size.height / 2), size)
    return Opened(count, panel, title, edge, foot, cell, iconBox(Rect(Offset.Zero, cell), icon, room).center, rows * cell.height - (foot - under))
}

/**
 * The apps of a folder between closed and open, [open] from 0 to 1: closed, each is where its small icon is on the
 * [from] of the folder, and open where it is in the panel; and each goes from there to there along a line. The one
 * movement that all of them make together is this: what is in the view of the apps is drawn from [corner] on, [wide]
 * and [high] times as large; and in it each icon is drawn [iconWide] and [iconHigh] times as large around its middle,
 * so that it is always a square, and by [lower] under its place.
 */
class Way(from: Rect, minis: Minis, private val to: Opened, panel: Rect, private val icon: Float, open: Float) {
    val wide = between(minis.pitch.x * from.width / to.cell.width, 1f, open)
    val high = between(minis.pitch.y * from.width / to.cell.height, 1f, open)

    /**
     * Open, an icon is near the top of its cell, and has its name under it. Closed it is in the middle, and nearly as high
     * as the cell: with its middle where it is when it is open it would come out of the view, which cuts off what does.
     */
    val lower = between(to.cell.height / 2 - to.middle.y, 0f, open)
    val corner: Offset
    val iconWide: Float
    val iconHigh: Float

    init {
        val small = from.topLeft + minis.middle(0) * from.width
        val large = panel.topLeft + Offset(to.edge, to.title) + to.middle
        val middle = Offset(between(small.x, large.x, open), between(small.y, large.y, open))
        corner = middle - Offset(to.middle.x * wide, (to.middle.y + lower) * high)
        val side = between(minis.side * from.width / icon, 1f, open)
        iconWide = side / wide
        iconHigh = side / high
    }

    /** Where the icon of the app at [index] is seen, when none has been scrolled. */
    fun seen(index: Int): Rect {
        val middle = to.corner(index) + to.middle
        return Rect(corner + Offset(middle.x * wide, (middle.y + lower) * high), icon * iconWide * wide / 2)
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
