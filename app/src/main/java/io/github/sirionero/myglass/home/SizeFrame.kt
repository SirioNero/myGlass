package io.github.sirionero.myglass.home

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.AnimationVector4D
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.glass.accentLines
import io.github.sirionero.myglass.glass.lineOn
import io.github.sirionero.myglass.glass.paneRadius
import io.github.sirionero.myglass.glass.squirclePoints
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.guest.guestRound
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.springTo
import io.github.sirionero.myglass.widget.roundIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/** From so far away a finger takes a dot of the frame, or an arc, and means a button: half of what a finger needs. Nearer than [NEAR] it is on it. */
private val REACH = 24.dp
private val NEAR = 14.dp

/** As much nearer, in points, as a reckoning may leave over: an arc and a button that are as far from a finger are, whatever its last digit says. */
private const val TIE = 0.01f

/**
 * How far out of the widget the line of its frame lies, how thick it is, how large a dot is from its middle, and its rim. A
 * widget with nothing behind it can begin at its very edge, as the first digit of a large clock: of that a dot is over 2 dp and
 * no more. And whatever is beside the widget is as far from where the dots end as the line is from the widget.
 */
private val APART = 4.dp
internal val FRAME_LINE = 1.5.dp
private val DOT = 4.5.dp
private val RIM = 1.5.dp

/** And how far out an arc is: nearly on the edge, being all that there is of it. */
private val ARC_APART = 2.dp

/** How much there is of that line where it has the colour of the names of the apps, which is farther from a photo than an accent. */
private const val PALE = 0.85f

/** How much farther than it can go a side is pulled, at the most. */
private val GIVE = 20.dp

/** How long, in milliseconds, a finger stays over the same cells before the widget of another app is told that they are its own. */
private const val RESTS = 330L

/** How round the corners of a widget are where the tile has this much room, in dp: that of another app as its size says, one of myGlass as its file and its width do. */
internal fun Tile.roundIn(w: Float, h: Float): Dp = when {
    guest != null -> guestRound(w, h).dp
    widget != null -> widget.base.roundIn(w).dp
    else -> Pane.Card.radius
}

private operator fun Rect.plus(other: Rect) = Rect(left + other.left, top + other.top, right + other.right, bottom + other.bottom)
private operator fun Rect.minus(other: Rect) = Rect(left - other.left, top - other.top, right - other.right, bottom - other.bottom)

/** Where the dot of a [grip] is on the edge of a [box]: in the middle of a side, or of the curve of a corner. */
internal fun dotAt(box: Rect, grip: Grip, radius: Float, corner: Float): Offset {
    val bent = if (grip.right == 0 || grip.down == 0) 0f else paneRadius(radius, box.minDimension / 2) * (1f - 0.5f.pow(1f / corner))
    return Offset(
        if (grip.right < 0) box.left + bent else if (grip.right > 0) box.right - bent else box.center.x,
        if (grip.down < 0) box.top + bent else if (grip.down > 0) box.bottom - bent else box.center.y,
    )
}

/**
 * The arc in this corner of something so large, from end to end: along the curve, but for its ends, where that is nearly a
 * side. Where the corner is hardly round there would be next to nothing of it, and it goes on along the two sides, to be
 * [least] long at the least from its middle, which is where the dot of that corner would be.
 */
internal fun arcAt(size: Size, grip: Grip, radius: Float, corner: Float, least: Float): List<Offset> {
    // Below on the right, where the outline begins; the other corners are the same in a mirror.
    val outline = squirclePoints(size.width, size.height, radius, corner, SMOOTH)
    fun half(steps: IntProgression, side: Offset): List<Offset> {
        val way = mutableListOf<Offset>()
        var long = 0f
        for ((index, next) in (steps.map { Offset(outline[2 * it], outline[2 * it + 1]) } + side).withIndex()) {
            val step = if (index == 0) 0f else (next - way.last()).getDistance()
            if (index > SMOOTH / 3 && long + step > least) {
                if (long < least) way += way.last() + (next - way.last()) * ((least - long) / step)
                break
            }
            way += next
            long += step
        }
        return way
    }
    val right = half(SMOOTH / 2 downTo 0, Offset(size.width, size.height / 2))
    val below = half(SMOOTH / 2..SMOOTH, Offset(size.width / 2, size.height))
    return (right.reversed() + below.drop(1)).map { Offset(if (grip.right > 0) it.x else size.width - it.x, if (grip.down > 0) it.y else size.height - it.y) }
}

/** Which of these a finger that comes down [at] this point takes, each [reach] around its middle: the nearest, if there is one. */
internal fun <T> nearest(at: Offset, middles: Map<T, Offset>, reach: Float): T? =
    middles.filterValues { abs(it.x - at.x) <= reach && abs(it.y - at.y) <= reach }.minByOrNull { (it.value - at).getDistance() }?.key

/**
 * How far the sides of something are from its place, while it goes there. It is read only where things are placed and
 * drawn, as all that moves. What a finger has by a side of it is led, and doesn't go by itself: [lead] says how far from
 * its place it is then.
 */
@Stable
class Glide(private val scope: CoroutineScope, private val clock: () -> Long, private val lead: (Rect) -> Rect = { Rect.Zero }) {
    /** What is left of its own way there. */
    private var left by mutableStateOf(Rect.Zero)
    private var speed = AnimationVector4D(0f, 0f, 0f, 0f)
    private var moving: Job? = null
    private var place by mutableStateOf<Rect?>(null)
    private var led by mutableStateOf(false)

    /** Where it was when it was last placed: from there it goes on by itself, when nothing leads it any more. */
    private var seen = Rect.Zero

    val off: Rect get() = place?.takeIf { led }?.let { left + lead(it) } ?: left

    /** The same, for who places it there. */
    internal fun here(): Rect = off.also { off -> place?.let { seen = it + off } }

    /**
     * Its place is this one now. If it [goes] there it is seen where it was, and sets off from there. As long as it is
     * [led] it is seen where it is led to, whatever its place is.
     */
    fun to(now: Rect, goes: Boolean, led: Boolean = false) {
        val was = place
        val before = this.led
        place = now
        this.led = led
        when {
            led || was == null -> return
            before -> (seen - now - left).let { if (it != Rect.Zero) push(it) }
            was == now -> return
            goes -> push(was - now)
            else -> rest()
        }
    }

    /** So much farther from its place than it is, all at once; as fast as it was, or as a finger [leaves] it. */
    fun push(by: Rect, leaves: Rect? = null) {
        moving?.cancel()
        left += by
        if (leaves != null) speed = AnimationVector4D(leaves.left, leaves.top, leaves.right, leaves.bottom)
        moving = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            AnimationState(Rect.VectorConverter, left, speed, clock()).animateTo(Rect.Zero, Motion.makeRoom(Rect(0.5f, 0.5f, 0.5f, 0.5f)), sequentialAnimation = true) {
                left = value
                speed = velocityVector
            }
            rest()
        }
    }

    fun rest() {
        moving?.cancel()
        left = Rect.Zero
        speed = AnimationVector4D(0f, 0f, 0f, 0f)
    }
}

/** Placed where [glide] has got to. What it is stretched by meanwhile is for who draws it: [stretch]. */
internal fun Modifier.gliding(glide: Glide): Modifier = layout { measurable, constraints ->
    val it = measurable.measure(constraints)
    layout(it.width, it.height) { glide.here().let { off -> it.place(off.left.roundToInt(), off.top.roundToInt()) } }
}

/**
 * Stretches a tile that is placed there from the size it is laid out in: its pane, and not the room around it, so that the
 * sides of that are where [off] says they are.
 */
internal fun GraphicsLayerScope.stretch(off: Rect) {
    if (off.width == 0f && off.height == 0f) return
    val room = WIDGET_ROOM.toPx()
    // Things are placed on whole pixels: the other two sides are not to tremble for that.
    scaleX = 1f + (off.right - off.left.roundToInt()) / (size.width - room * 2)
    scaleY = 1f + (off.bottom - off.top.roundToInt()) / (size.height - room * 2)
    transformOrigin = TransformOrigin(room / size.width, room / size.height)
}

/** Something that comes and goes: how much of it there is, from 0 to 1. */
private class Shade(private val scope: CoroutineScope, private val clock: () -> Long) {
    var seen by mutableFloatStateOf(0f)
        private set
    private var to = 0f
    private var speed = 0f
    private var moving: Job? = null

    fun show(on: Boolean) {
        val to = if (on) 1f else 0f
        if (to == this.to) return
        this.to = to
        moving?.cancel()
        moving = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            springTo(seen, to, if (on) Motion.Give else Motion.Leave, speed, clock()) {
                seen = value
                speed = velocity
            }
            seen = to
            speed = 0f
        }
    }

    fun gone() {
        moving?.cancel()
        to = 0f
        seen = 0f
        speed = 0f
    }
}

/**
 * The frame around the widget whose size is being changed, [HomeState.sizing]: a line in the accent colour, with a dot on
 * each side and on each corner that can go somewhere. It is one thing, wherever a finger takes it, and so are the arcs in
 * the corners of the widgets of a Home that is being changed: a finger that begins from one of those has the corner of the
 * frame that comes under it.
 *
 * While a finger holds a side the Home on the screen is [HomeState.trial], the one there will be if it lets go there; how
 * it is made is in Stretch.kt. It is saved once, when the finger leaves. The widget goes with the finger, as its frame does:
 * it is laid out in the cells it would have, and stretched from there to where its sides are. All that changes at each step
 * of the finger is read only where those two are placed and drawn: the Home is composed again when the widget takes other
 * cells, and not in between.
 *
 * @param home the Home that is saved, as it is seen: what a finger begins from
 * @param sizes the sizes that a tile can have on this screen, or null for one that has none to choose
 * @param save changes the Home that is saved, for the tile with that id
 * @param page the page in view, or null while it turns, under a folder that is open and while a finger carries a tile over it:
 *  the touches are not for it
 * @param tick is felt by the finger when the widget takes other cells
 */
@Stable
class SizeFrame(
    private val state: HomeState,
    private val scope: CoroutineScope,
    private var home: HomeLayout,
    private val sizes: (Tile, CellGrid) -> Sizes?,
    private val save: (String, (HomeLayout) -> HomeLayout) -> Unit,
    private val page: () -> Int?,
    private val tick: () -> Unit,
    private val clock: () -> Long = System::nanoTime,
) : GripTouch {
    private var locked = false
    private var grid = Grid(0f, 0f, 1f, 1f, 0f, 1f, 1f, 0f, 1, 1f)
    private var cells: CellGrid? = null
    private var unit = 1f
    private var corner = 2f

    private var arcs: Map<String, Grip> = emptyMap()

    /** The buttons of the tiles that are in view, and stay where they are, for as long as the Home is changed. */
    var minuses: () -> List<Minus> = { emptyList() }

    /** Where a finger last came down, and when; and where the last one did that took a tile away, and when it left. */
    private var came = Offset.Zero to 0L
    private var took: Pair<Offset, Long>? = null

    /** When a finger last came down, wherever on the Home it was. */
    val touched: Long get() = came.second

    /**
     * Whether what changes its place on the Home goes there before the eyes: for a size that is tried, for one that is given
     * back, for one that was given by name, and for a Home that is put back as it was.
     */
    var glides = false
        private set
    private var tried = false

    /** What a finger holds: [stretch] says what comes of it, and [before] is what was in the frame until then. */
    private class Held(val tile: Tile, val stretch: Stretch, val before: String?, val at: Offset, val near: Boolean) {
        var step = Step(0, 0)
        var way = Offset.Zero
    }

    private var held: Held? = null

    /** The cells that the widget of another app, in the frame, still thinks it has: null for those of its tile. */
    var told by mutableStateOf<Place?>(null)
        private set
    private var resting: Job? = null

    /** The widget whose size was last changed by name: what it is now is said of it. */
    private var said by mutableStateOf<String?>(null)

    /** The [home], for who has to ask again when it is another one: what can be done by name. Null when it is locked. */
    private var named by mutableStateOf(home.takeUnless { locked })

    // What is seen, of the frame and of the widget in it: around which cells, on which page, how far the finger has pulled
    // each side, and what is left of the way to there when it has let go.
    private var around: String? = null
    private var on by mutableStateOf(-1)
    private var box by mutableStateOf(Rect.Zero)
    internal var round = 0f
        private set
    private var pulled by mutableStateOf(Rect.Zero)
    private val glide = Glide(scope, clock)
    private val line = Shade(scope, clock)
    private val dots = Grip.entries.associateWith { Shade(scope, clock) }
    private var grasped by mutableStateOf<Grip?>(null)
    private val firm = Shade(scope, clock)
    private val path = Path()

    /** How much there is of a frame for the buttons of the tiles, which go as it comes and are back as it goes: from one widget to another it stays. */
    private val up = Shade(scope, clock)

    /** How much is seen of the buttons that take a tile away: nothing while a frame is up. To be read where they are drawn, and nowhere else. */
    val buttons: Float get() = 1f - up.seen.coerceIn(0f, 1f)

    /** Where the line lies now. To be read where it is drawn, and where what is in it is: nowhere else. */
    internal val edge: Rect get() = box + pulled + glide.off

    /** How the Home is on this screen, said before it is composed: what is in it asks for this. [home] is the one that is saved. */
    fun measured(home: HomeLayout, locked: Boolean, grid: Grid, cells: CellGrid, unit: Float, corner: Float) {
        this.home = home
        this.locked = locked
        this.grid = grid
        this.cells = cells
        this.unit = unit
        this.corner = corner
        val trial = state.trial != null
        glides = trial || tried
        tried = trial
    }

    /** The widgets that have an arc, by the ids of their tiles, and in which corner: those that can have another size, while the Home is changed. */
    fun arcs(editing: Boolean): Map<String, Grip> {
        arcs = if (editing && !locked) buildMap { for (tile in home.tiles) sizesOf(tile)?.let { home.arc(tile, it) }?.let { put(tile.id, it) } } else emptyMap()
        return arcs
    }

    /** What takes the tile with this [id] to other cells, or with the frame while that is around it. */
    internal fun glide(id: String) = Glide(scope, clock) { cells -> if (id == around) edge - lineOf(cells) else Rect.Zero }

    private fun sizesOf(tile: Tile): Sizes? = cells?.let { sizes(tile, it) }

    /** Whether there is another size for a tile, the way things are around it. */
    fun stretches(tile: Tile): Boolean = sizesOf(tile)?.let { home.stretches(tile, it) } == true

    /** The first tap on a widget puts the frame around it. False where it is already, or has no other size: then the tap is for something else. */
    fun choose(tile: Tile): Boolean {
        if (locked || state.sizing == tile.id || !stretches(tile)) return false
        state.sizing = tile.id
        return true
    }

    /** The Home is on the screen, as [home], and [tile] is what has the frame on it, or nothing. */
    fun around(tile: Tile?, home: HomeLayout) {
        named = this.home.takeUnless { locked }
        val sizes = tile?.let(::sizesOf)
        if (tile == null || sizes == null) {
            if (around == null) return
            around = null
            line.show(false)
            up.show(false)
            return
        }
        if (tile.id != around) begin(tile) else if (held == null) settle(tile)
        val there = home.grips(tile, sizes)
        for ((grip, dot) in dots) dot.show(grip in there || grip == held?.stretch?.grip)
    }

    private fun lineOf(cells: Rect, apart: Dp = APART) = cells.deflate(grid.room - apart.value * unit)

    private fun boxOf(tile: Tile) = lineOf(grid.cells(tile))

    /** How round a line is so far [apart] from what is in a [tile]: as much more than that. */
    private fun roundOf(tile: Tile, apart: Dp = APART): Float {
        val room = grid.cells(tile).deflate(grid.room)
        return (tile.roundIn(room.width / unit, room.height / unit) + apart).value * unit
    }

    /** The frame comes, where there was none or around something else. */
    private fun begin(tile: Tile) {
        around = tile.id
        on = tile.page
        box = boxOf(tile)
        round = roundOf(tile)
        pulled = Rect.Zero
        glide.rest()
        line.gone()
        dots.values.forEach { it.gone() }
        line.show(true)
        up.show(true)
    }

    /** The frame goes from where it is seen to the cells of [tile]; as fast as the finger that [leaves] it. */
    private fun settle(tile: Tile, leaves: Rect? = null) {
        val to = boxOf(tile)
        round = roundOf(tile)
        if (to == box && pulled == Rect.Zero) return
        val from = box + pulled
        box = to
        pulled = Rect.Zero
        glide.push(from - to, leaves)
    }

    /** What there is to take on a [page], and the middle of each: the dots of the frame, and the arcs, which are the corner of a frame to come. */
    internal fun there(page: Int, home: HomeLayout, framed: String?, arcs: Map<String, Grip>): Map<Pair<Tile, Grip>, Offset> = buildMap {
        for (tile in home.tiles) if (tile.page == page) {
            val grips = if (tile.id == framed) sizesOf(tile)?.let { home.grips(tile, it) } else arcs[tile.id]?.let(::setOf)
            val apart = if (tile.id == framed) APART else ARC_APART
            for (grip in grips.orEmpty()) put(tile to grip, dotAt(lineOf(grid.cells(tile), apart), grip, roundOf(tile, apart), corner))
        }
    }

    /** What a finger is nearest to, and how [far]: something of the frame, or an arc, or else the button of a tile. */
    private class Meant(val far: Float, val grip: Pair<Tile, Grip>? = null, val minus: Minus? = null)

    /**
     * What a finger means that comes down [at] this point, of all that lies over the tiles while the Home is changed: the
     * nearest that it can reach. It is told here for both who ask, [take] and [minusAt], and so nothing is of both.
     *
     * An arc and a button leave the finger to a tile whose middle is nearer still: in a dense grid one that means a widget of
     * one cell comes down within the reach of its arc, and one that means a small icon within that of its button.
     */
    private fun meant(at: Offset): Meant? {
        fun far(to: Offset) = (to - at).getDistance()
        val reach = REACH.value * unit
        val page = page()
        val there = if (page == null) emptyMap() else there(page, home, state.sizing, arcs)
        val tiles = if (state.editing) minuses() else emptyList()
        // While a frame is up no tile has its button: the dots of the frame were where the button of the one beside it is. A
        // touch where one was closes the frame, as any other touch out of it, and takes nothing away; also the one that closes
        // it, until the Home is composed without the frame.
        val minus = if (around != null) null else tiles.filter { it.tile.id != state.sizing && far(it.at) <= reach }.minByOrNull { far(it.at) }
        val grip = nearest(at, there, reach)?.takeIf { minus == null || far(there.getValue(it)) <= far(minus.at) + TIE }
        val meant = when {
            grip != null -> Meant(far(there.getValue(grip)), grip = grip)
            minus != null -> Meant(far(minus.at), minus = minus)
            else -> return null
        }
        if (grip != null && grip.first.id == state.sizing) return meant
        val middles = tiles.map { it.middle } + home.tiles.filter { it.page == page }.map { grid.cells(it).center }
        return meant.takeIf { middles.none { middle -> far(middle) < meant.far } }
    }

    /** The button that is meant by a finger which came down [at] this point and went nowhere, or null: then it is for what is there. */
    fun minusAt(at: Offset): Minus? = meant(at)?.minus

    /**
     * A finger came down [at] this point, while the Home is changed, and went nowhere: whether it meant a button, whose tile is
     * for [remove] then. Who touches one twice means it both times, and not the next tile, which is under the finger as soon
     * as the dock or an open folder has closed up: the second touch does nothing, whatever is there by then.
     */
    fun press(at: Offset, remove: (Minus) -> Unit): Boolean {
        val (there, then) = came
        if (took?.let { then - it.second < TWICE && (there - it.first).getDistance() <= REACH.value * unit } == true) return true
        val minus = minusAt(at) ?: return false
        took = there to clock()
        remove(minus)
        return true
    }

    override fun take(at: Offset): Boolean {
        came = at to clock()
        if (state.sizing == null && arcs.isEmpty()) return false
        val meant = meant(at) ?: return false
        val (tile, grip) = meant.grip ?: return false
        val near = meant.far <= NEAR.value * unit
        // Under the last row there are the buttons of a Home that is being changed: there a finger has only what it is on. The
        // lowest dots are that near to them, and a finger that means one comes down as often below its middle as above.
        if (!near && at.y > grid.top + home.shape.rows * grid.cellH) return false
        val stretch = Stretch(home, tile, grip, sizesOf(tile) ?: return false, grid.cellW, grid.cellH)
        held = Held(tile, stretch, state.sizing, at, near)
        if (around != tile.id) begin(tile)
        grasped = grip
        firm.show(true)
        dots.getValue(grip).show(true)
        said = null
        told = tile.place
        state.sizing = tile.id
        state.trial = home
        return true
    }

    override fun pull(way: Offset) {
        val held = held() ?: return
        val step = held.stretch.follow(way.x, way.y, held.step)
        if (step != held.step) {
            held.step = step
            round = roundOf(held.tile.at(held.stretch.place(step)))
            state.trial = held.stretch.home(step)
            tick()
            resting?.cancel()
            resting = scope.launch {
                delay(RESTS)
                told = held.stretch.place(step)
            }
        }
        val now = seen(held, way)
        // Where a corner has no room to go both ways it may have to leave one for the other. The side isn't there at once:
        // it goes there from where the finger has it.
        val x = way.x - held.way.x
        val y = way.y - held.way.y
        val jump = Rect(jump(pulled.left, x, now.left), jump(pulled.top, y, now.top), jump(pulled.right, x, now.right), jump(pulled.bottom, y, now.bottom))
        if (jump != Rect.Zero) glide.push(jump)
        held.way = way
        pulled = now
    }

    /** How far a side that was at [was] is from [now], but for the way there of a finger that has gone [by]. */
    private fun jump(was: Float, by: Float, now: Float): Float =
        (now.coerceIn(minOf(was, was + by), maxOf(was, was + by)) - now).takeIf { abs(it) > 1f } ?: 0f

    /** What is in the finger's hands, if the Home hasn't gone back meanwhile: the finger is still there, with nothing in it. */
    private fun held(): Held? = held?.takeIf { state.trial != null }

    /** How far each side is seen from where it was, for a finger that has gone that [way]. */
    private fun seen(held: Held, way: Offset): Rect {
        val grip = held.stretch.grip
        val x = if (grip.right == 0) 0f else held.stretch.across(way.x, held.step, GIVE.value * unit)
        val y = if (grip.down == 0) 0f else held.stretch.along(way.y, held.step, GIVE.value * unit)
        return Rect(if (grip.right < 0) x else 0f, if (grip.down < 0) y else 0f, if (grip.right > 0) x else 0f, if (grip.down > 0) y else 0f)
    }

    override fun leave(speed: Offset) {
        val held = held() ?: return drop()
        val place = held.stretch.place(held.step)
        val id = held.tile.id
        // The Home may have changed under the finger: an app that is no more. Then it is that one that makes room.
        if (place != held.tile.place) save(id) { it.stretched(id, place) ?: it }
        drop()
        val most = Motion.Flick.value * unit
        val x = speed.x.coerceIn(-most, most)
        val y = speed.y.coerceIn(-most, most)
        val grip = held.stretch.grip
        settle(held.tile.at(place), Rect(if (grip.right < 0) x else 0f, if (grip.down < 0) y else 0f, if (grip.right > 0) x else 0f, if (grip.down > 0) y else 0f))
    }

    override fun tap() {
        val held = held() ?: return drop()
        drop()
        settle(held.tile)
        // On a small widget the dots leave little of it to touch: beside them, and on it, the tap is for the widget.
        val spec = held.tile.toEdit
        if (spec != null && held.before == held.tile.id && !held.near && grid.cells(held.tile).deflate(grid.room).contains(held.at)) {
            state.sizing = null
            state.screen = Screen.Editor(spec, held.tile.id)
        }
    }

    override fun giveUp() {
        val held = held() ?: return drop()
        drop()
        settle(held.tile)
        state.sizing = held.before
    }

    private fun drop() {
        held = null
        firm.show(false)
        resting?.cancel()
        told = null
        state.trial = null
    }

    override fun aside(at: Offset): Boolean {
        val tile = state.sizing?.let { id -> home.tiles.firstOrNull { it.id == id } } ?: return false
        if (tile.page == page() && grid.cells(tile).contains(at)) return false
        state.sizing = null
        return !state.editing
    }

    /** A cell more or less for [tile], by a name: false where it can't have it any more. */
    fun nudge(tile: Tile, nudge: Nudge): Boolean {
        val to = sizesOf(tile)?.let { home.nudged(tile, nudge, it) } ?: return false
        goes()
        said = tile.id
        save(tile.id) { it.stretched(tile.id, to) ?: it }
        return true
    }

    /** The Home is about to be another one: what has another place on it goes there before the eyes. */
    fun goes() {
        tried = true
    }

    /**
     * An arrow of a keyboard, for the widget that is in the frame: its right side goes with two of them, and the one below
     * with the others. It hears of them also where it can't go any farther, and while a finger has it: nothing else should.
     */
    fun arrow(key: Key): Boolean {
        val nudge = when (key) {
            Key.DirectionRight -> Nudge.Wider
            Key.DirectionLeft -> Nudge.Narrower
            Key.DirectionDown -> Nudge.Taller
            Key.DirectionUp -> Nudge.Shorter
            else -> return false
        }
        val tile = home.tiles.firstOrNull { it.id == state.sizing } ?: return false
        if (held == null) nudge(tile, nudge)
        return true
    }

    /** Whether anything on the Home can be changed by a name: not while it is locked. To be read where a screen reader asks, as [nudges]. */
    val unlocked: Boolean get() = named != null

    /** Which of them it can have now. To be read where a screen reader asks: it is another when the Home is. */
    fun nudges(tile: Tile): List<Nudge> {
        val home = named ?: return emptyList()
        val sizes = sizesOf(tile) ?: return emptyList()
        return Nudge.entries.filter { home.nudged(tile, it, sizes) != null }
    }

    /** Whether its size is said of [tile]: it is in the frame, which who can't see it has to hear of, or has just got it by a name. */
    fun says(tile: Tile): Boolean = state.sizing == tile.id || said == tile.id

    /**
     * All that there is of the frame: a line in its [colour], and dots in that of the [accent] with a [rim] around them,
     * which is of that of the pages of the theme, as around the arcs. Those two are far from each other, and so one of them
     * is far from whatever is behind: a blue dot alone is lost on a dark photo. The page that it is on may be on its way
     * out, and the frame with it: [turned] says how far.
     */
    fun draw(scope: DrawScope, colour: Color, accent: Color, rim: Color, turned: (Int) -> Float) = with(scope) {
        val there = line.seen.coerceIn(0f, 1f)
        // First of all, and then nothing else is asked for: who turns the pages would have it drawn again to show nothing.
        if (there <= 0f) return@with
        val at = edge.translate(turned(on), 0f)
        val points = squirclePoints(at.width, at.height, round, corner, SMOOTH)
        path.rewind()
        path.moveTo(at.left + points[0], at.top + points[1])
        for (i in 2 until points.size step 2) path.lineTo(at.left + points[i], at.top + points[i + 1])
        path.close()
        drawPath(path, colour, there, Stroke(FRAME_LINE.toPx(), join = StrokeJoin.Round))
        for ((grip, dot) in dots) {
            val large = there * dot.seen * if (grip == grasped) 1f + 0.35f * firm.seen else 1f
            if (large > 0f) drawDot(dotAt(at, grip, round, corner), accent, rim, large)
        }
    }
}

/** A dot that a finger takes, on the frame of a widget and on that of a part of one in the editor. */
internal fun DrawScope.drawDot(at: Offset, accent: Color, rim: Color, large: Float = 1f) {
    drawCircle(rim, (DOT + RIM).toPx() * large, at)
    drawCircle(accent, DOT.toPx() * large, at)
}

/** In how many steps a corner is drawn: a thin line shows the steps that the edge of a pane doesn't. */
private const val SMOOTH = 24

/**
 * The frame, over all that there is on the Home: the last row of a page ends where the buttons of a Home that is being
 * changed begin, and they would cut the lowest dots. [turned] says how far from its place a page is, to the right. What is
 * [framed] is in these [cells] of the screen.
 *
 * When something comes to be [framed] the arrows of a keyboard are for it, and as long as it is: without a frame a keyboard
 * doesn't stop here. It is only the keys that go there: a screen reader finds nothing here, and has the size among what can
 * be done with the widget.
 */
@Composable
internal fun FrameOn(frame: SizeFrame, framed: String?, cells: Rect?, turned: (Int) -> Float) {
    // Of the theme on a turned Home too: what a finger can take is of the accent, with a rim that is far from it. On the
    // veil of that Home the rim would be as dark as the photo is.
    val theme = LocalTheme.current.own
    val keys = remember { FocusRequester() }
    LaunchedEffect(framed) { if (framed != null) keys.requestFocus() }
    // The line lies on the wallpaper: over a photo the accent may be lost there. Told when the frame comes, and not again at
    // each size that a finger tries, nor when it goes.
    val backdrop = LocalBackdrop.current
    var line by remember { mutableStateOf(theme.accent) }
    DisposableEffect(framed, theme, backdrop) {
        if (cells != null) line = theme.lineOver(backdrop, cells)
        onDispose { }
    }
    Spacer(
        Modifier
            .fillMaxSize()
            .focusRequester(keys)
            .onKeyEvent { it.type == KeyEventType.KeyDown && frame.arrow(it.key) }
            .focusProperties { canFocus = framed != null }
            .focusTarget()
            .graphicsLayer { }
            .drawBehind { frame.draw(this, line, theme.accent, theme.sheet, turned) },
    )
}

/**
 * The colour of a thin line around what is in this [box] of the screen: the accent, or where a photo hides that the colour of
 * the names of the apps ([accentLines]). Around what lies on a [pane], of this [glass] where it says nothing else, it is told
 * by what that is there ([lineOn]).
 */
internal fun Theme.lineOver(backdrop: Backdrop?, box: Rect, pane: Pane? = null, glass: GlassLook = look.glass): Color {
    if (backdrop == null || pane == null && onItsOwn) return accent
    val under = backdrop.lightUnder(box)
    val other = when {
        pane != null -> lineOn(pane.tint?.toArgb() ?: hexToArgb(glass.tint) ?: 0, pane.cover ?: glass.cover, under, accent.toArgb())
        accentLines(accent.toArgb(), onWallpaper.toArgb(), backdrop.light, under) -> null
        else -> onWallpaper.toArgb()
    }
    return other?.let { Color(it).copy(alpha = PALE) } ?: accent
}

/**
 * What says that a widget can have another size: a stroke along the curve of the corner that is [at] there, in the two
 * colours of the button that takes the widget away. The accent is for what is chosen, which has the frame. The finger that
 * takes it is told in [SizeFrame], and has as much to take whatever is drawn.
 */
@Composable
internal fun BoxScope.Arc(round: Dp, at: Grip) {
    val theme = LocalTheme.current
    val corner = theme.look.glass.corner
    val thick = if (theme.look.dark) ARC else ARC_BY_DAY
    val ink = if (theme.look.dark) theme.ink else theme.ink.copy(alpha = BY_DAY)
    Spacer(
        Modifier.matchParentSize().padding(WIDGET_ROOM - ARC_APART).graphicsLayer { }.drawBehind {
            val path = Path()
            for (point in arcAt(size, at, (round + ARC_APART).toPx(), corner, LEAST.toPx())) if (path.isEmpty) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
            drawPath(path, theme.plane.copy(alpha = 1f), style = Stroke((thick + ARC_RIM).toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, ink, style = Stroke(thick.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        },
    )
}

/** How thick an arc is, and how much thicker with its rim; and how long at the least on either side of its middle. */
private val ARC = 4.dp
private val ARC_RIM = 2.dp
private val LEAST = 11.dp

/** Where the writing is dark there is less of it: as thick, and nearly black, it was the heaviest thing on the Home. */
private val ARC_BY_DAY = 3.dp
private const val BY_DAY = 0.85f

/** The thread around a widget with nothing behind it: how thick it is, and how much there is of it. */
internal val THREAD = 1.dp
private const val THIN = 0.22f

/**
 * How large a widget is that has nothing behind it, while the Home is changed: a thread where the edge of its pane would be,
 * in the colour of the names of the apps. Without it nobody sees what its [Arc] is the corner of. One that has a pane has
 * no need of it, nor one with the frame around it: it is there while [seen], and comes and goes as those panes do.
 */
@Composable
internal fun Modifier.thread(round: Dp, seen: Boolean): Modifier {
    val theme = LocalTheme.current
    val corner = theme.look.glass.corner
    val there = animateFloatAsState(if (seen) 1f else 0f, tween(Motion.STAND), label = "thread")
    return drawWithCache {
        val edge = Squircle(round, corner).createOutline(size, layoutDirection, this)
        val line = Stroke(THREAD.toPx())
        onDrawBehind { if (there.value > 0f) drawOutline(edge, theme.onWallpaper, THIN * there.value, line) }
    }
}

/** So many on a side of the screen can ask for the touch: Android gives an app 200 dp of each, and nothing higher than those. */
private const val GIVEN = 4

/**
 * Of what there is to take, all that lies, with its [reach] around it, past these [sides] of the screen, where a finger
 * that goes inwards is Android's. The dots of the widget that is [framed] first: there may be more than Android gives.
 */
internal fun atEdges(there: Map<Pair<Tile, Grip>, Offset>, framed: String?, sides: ClosedFloatingPointRange<Float>, reach: Float): Map<Pair<Tile, Grip>, Offset> {
    val all = there.entries.sortedByDescending { it.key.first.id == framed }
    return (all.filter { it.value.x - reach < sides.start }.take(GIVEN) + all.filter { it.value.x + reach > sides.endInclusive }.take(GIVEN)).associate { it.toPair() }
}

/**
 * A finger that comes down near a side of the screen and goes inwards is Android's, and means Back. What there is to take
 * on the [page] in view asks for that touch where it is so near: as much as a finger needs, and only while it is there.
 * Under something else, when there is no page in view, it is Back again.
 */
@Composable
internal fun FrameEdges(frame: SizeFrame, home: HomeLayout, page: () -> Int?, framed: String?, arcs: Map<String, Grip>, width: Float) {
    val page = page() ?: return
    val density = LocalDensity.current
    val gestures = WindowInsets.systemGestures
    val left = gestures.getLeft(density, LayoutDirection.Ltr)
    val right = gestures.getRight(density, LayoutDirection.Ltr)
    if (left <= 0 && right <= 0) return
    val reach = with(density) { REACH.toPx() }
    for ((what, middle) in atEdges(frame.there(page, home, framed, arcs), framed, left.toFloat()..width - right, reach)) {
        key(what.first.id, what.second) {
            with(density) { Spacer(Modifier.offset((middle.x - reach).toDp(), (middle.y - reach).toDp()).size(REACH * 2).systemGestureExclusion()) }
        }
    }
}

/**
 * Where the tile with this [id] is on its way to its [cells] of the screen, when the size of a widget sends it to others.
 * The one that is [framed] is where its frame is, which a finger may have.
 */
@Composable
internal fun rememberGlide(id: String, cells: Rect, frame: SizeFrame, framed: Boolean): Glide {
    val glide = remember(frame, id) { frame.glide(id) }
    SideEffect { glide.to(cells, frame.glides, framed) }
    return glide
}

/** What can be done with the size of [tile] without a finger on its sides, for whoever asks what there is to do with it: only what it can have now. */
@Composable
internal fun sizeActions(tile: Tile, frame: SizeFrame): () -> List<CustomAccessibilityAction> {
    val names = Nudge.entries.associateWith {
        stringResource(
            when (it) {
                Nudge.Wider -> R.string.size_wider
                Nudge.Narrower -> R.string.size_narrower
                Nudge.Taller -> R.string.size_taller
                Nudge.Shorter -> R.string.size_shorter
            },
        )
    }
    return { frame.nudges(tile).map { CustomAccessibilityAction(names.getValue(it)) { frame.nudge(tile, it) } } }
}
