package io.github.sirionero.myglass.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.verticalScrollAxisRange
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppWithName
import io.github.sirionero.myglass.apps.DotPlace
import io.github.sirionero.myglass.apps.dotSaying
import io.github.sirionero.myglass.apps.said
import io.github.sirionero.myglass.apps.saysDots
import io.github.sirionero.myglass.apps.Gathered
import io.github.sirionero.myglass.apps.Gathering
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.LocalLight
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.rememberPanePainter
import io.github.sirionero.myglass.search.keepsDrags
import io.github.sirionero.myglass.search.keyboardAway
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.LocalUnder
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.OnHome
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.Under
import io.github.sirionero.myglass.ui.readable
import io.github.sirionero.myglass.ui.rememberPush
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Around what is on the glass of an open collection, and how high the capitals of its name are, of their size: as in an open folder. */
private val AROUND = 28.dp
private val LEAST = 8.dp
private const val CAPITALS = 0.7275f

/** From the bars of the screen to a collection that has many rows, as for a folder of the Home. */
private val MARGIN = PAGE_SIDE.dp

/** Where an app held in one that is open comes from, for its menu: a folder that is open, and none of the Home, whose ids are others. */
private const val COLLECTION = "collection"

/**
 * The collection that is open over the list, or on its way there and back, as a folder is over the Home. Nothing in it is
 * composed again as it moves: [open] is read only as it is drawn. [gaveWay] is told that a touch has put something else under
 * the finger: a second one that comes as soon is for the same thing, and opens no app there ([Sheet.gaveWay]).
 */
@Stable
internal class Opening(private val scope: CoroutineScope, private val gaveWay: () -> Unit) {
    var shelf by mutableStateOf<Gathered<AppEntry>?>(null)
        private set

    /** Where it lies in the list, in the window, which is where it comes from and goes back to; and how it lies there. */
    var from by mutableStateOf(Rect.Zero)
        private set
    var fit by mutableStateOf<ShelfFit?>(null)
        private set

    /** Open, or on its way to be: whose the touches are, and what a screen reader finds. */
    var wanted by mutableStateOf(false)
        private set

    private val moving = Animatable(0f)
    private var job: Job? = null

    /** From 0, closed, to 1; a little over it for a moment when it arrives. */
    val open: Float get() = moving.value

    fun open(shelf: Gathered<AppEntry>, at: Rect, fit: ShelfFit) {
        if (at.isEmpty) return
        this.shelf = shelf
        this.fit = fit
        from = at
        wanted = true
        gaveWay()
        go(1f)
    }

    fun close() {
        if (!wanted) return
        wanted = false
        go(0f)
    }

    /** By a touch outside it. When it closes with the list it says nothing: the next touch is for the Home, and is not lost. */
    fun touchedOutside() {
        if (wanted) gaveWay()
        close()
    }

    /** At once: the list is gone. */
    fun drop() {
        wanted = false
        job?.cancel()
        job = scope.launch {
            moving.snapTo(0f)
            shelf = null
        }
    }

    /** The collections as they are now: the one that is open has its apps as they are, and goes if it is gone. */
    fun follow(now: List<Gathered<AppEntry>>) {
        val mine = shelf ?: return
        val same = now.firstOrNull { it.gathering == mine.gathering }
        if (same == null) drop() else if (same !== mine) shelf = same
    }

    /** Whether this collection is away from its place in the list: open, or on its way. */
    fun hides(gathering: Gathering): Boolean = shelf?.gathering == gathering

    private fun go(to: Float) {
        job?.cancel()
        job = scope.launch {
            moving.animateTo(to, Motion.Unfold)
            if (to == 0f) shelf = null
        }
    }
}

/**
 * How far the apps of a collection that is open are scrolled, in pixels, of the [most] that they can be. An app that comes to
 * it or goes meanwhile changes only that: the others stay where they are, if there are as many rows as to be there.
 */
@Stable
internal class Scrolled {
    var most by mutableFloatStateOf(0f)

    private var far by mutableFloatStateOf(0f)
    val now: Float get() = far.coerceAtMost(most)

    /** On to the last of them is forward, as in every list. */
    val state = ScrollableState { by ->
        val before = now
        far = (before + by).coerceIn(0f, most)
        far - before
    }

    /** What a screen reader has to know to ask for the rows that are out of view: without it, it goes no farther than those that are in it. */
    val range = ScrollAxisRange({ now }, { most })
}

@Composable
private fun Modifier.scrolls(scrolled: Scrolled): Modifier = this
    .semantics { verticalScrollAxisRange = scrolled.range }
    .scrollsAlone(scrolled.state)
    .scrollable(scrolled.state, Orientation.Vertical, reverseDirection = true)

/** How much there is to see of what isn't on a closed collection, when it is so [open]. */
private fun named(open: Float) = ((open - Motion.NAMES_FROM) / (1f - Motion.NAMES_FROM)).coerceIn(0f, 1f)

/**
 * The collection that is open, over the list: its glass grows from where it lies there into a panel, with its name at the
 * top, and each of its icons goes from its place on it to that of its app in the panel. A touch outside closes it, or the
 * way back while no menu is over it ([asked]). Its apps are touched and held as those of the list, beside the [field].
 */
@Composable
internal fun OpenCollection(opening: Opening, hands: Hands, iconSize: Dp, field: () -> Int, asked: () -> Boolean) {
    val shelf = opening.shelf ?: return
    val fit = opening.fit ?: return
    BackHandler(opening.wanted && !asked()) { opening.close() }
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val bars = WindowInsets.systemBars
    val top = bars.getTop(density)
    val bottom = bars.getBottom(density)
    // Under the letters of its name there is as much as over them.
    val title = with(density) { (AROUND * 2 + Type.Head.fontSize.toDp() * CAPITALS).toPx() }
    val free = with(density) { Rect(0f, top + MARGIN.toPx(), window.width.toFloat(), window.height - bottom - MARGIN.toPx()) }
    val screen = Rect(0f, 0f, window.width.toFloat(), window.height.toFloat())
    val grid = hands.grid
    val opened = remember(shelf.apps.size, free, title, grid) { with(density) { grid.openedOf(shelf.apps.size, free, title, AROUND.toPx(), LEAST.toPx()) } }
    val starts = remember(shelf, opening.from, fit, density) { fit.places(opening.from, shelf.apps, shelf.gathering, density) }
    // Of this collection, whatever apps it has now: one that is installed or updated meanwhile doesn't bring it back to its top.
    val scrolled = remember(shelf.gathering) { Scrolled() }.apply { most = (opened.tall - opened.view.height).coerceAtLeast(0f) }
    val name = stringResource(shelf.gathering.title)
    OnHome {
        val theme = LocalTheme.current
        // While it is open a finger that goes down on it, or beside it, takes away neither the list nor the collection.
        Box(Modifier.fillMaxSize().then(if (opening.wanted) Modifier.keepsDrags() else Modifier)) {
            // The list goes behind the slab of a menu, as the Home does behind one, and a touch there closes it. Made paler as it is
            // drawn, and not in a picture of its own first.
            val frost = frostOf(theme.own)
            Spacer(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = opening.open.coerceIn(0f, 1f)
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                    .drawBehind { drawFrost(frost, Offset.Zero, size) }
                    .then(if (opening.wanted) Modifier.pointerInput(opening) { detectTapGestures { opening.touchedOutside() } } else Modifier),
            )
            Panel(opening, opened.panel)
            Box(
                Modifier
                    .offset { opened.panel.topLeft.round() }
                    .size(with(density) { opened.panel.size.toDpSize() })
                    .semantics {
                        paneTitle = name
                        dismiss { opening.close(); true }
                    }
                    // What is on the glass and on no app is for nothing.
                    .then(if (opening.wanted) Modifier.pointerInput(opening) { detectTapGestures { } } else Modifier),
            ) {
                Box(
                    Modifier.fillMaxWidth().height(with(density) { title.toDp() }).follows(opening, opened.panel),
                    Alignment.Center,
                ) { Say(name, Type.Head, theme.ink, Modifier.padding(horizontal = 18.dp).semantics { heading() }, lines = 1, align = TextAlign.Center) }
            }
            Box(
                Modifier
                    .offset { opened.view.topLeft.round() }
                    .size(with(density) { opened.view.size.toDpSize() })
                    // At rest what is out of view is cut, and not touched either: the rows under it would be over the list.
                    .graphicsLayer { clip = opening.wanted && opening.open >= 1f }
                    .then(if (opening.wanted && scrolled.most > 0f) Modifier.scrolls(scrolled) else Modifier),
            ) {
                CompositionLocalProvider(LocalUnder provides Under.Glass) {
                    shelf.apps.forEachIndexed { index, app ->
                        key(app.key) { Inside(app, starts.getOrElse(index) { Rect.Zero }, opened.corner(index), opened, screen, { scrolled.now }, opening, iconSize, hands, field) }
                    }
                }
            }
        }
    }
}

/**
 * The glass, from the collection in the list to the panel: one pane at each step of the way, drawn as it is, without
 * anything laid out again.
 */
@Composable
private fun Panel(opening: Opening, panel: Rect) {
    val theme = LocalTheme.current
    val glass = theme.look.glass
    val backdrop = LocalBackdrop.current ?: return
    val light = LocalLight.current
    val painter = rememberPanePainter()
    val large = readable(Pane.Card.copy(radius = 34.dp))
    Canvas(Modifier.fillMaxSize()) {
        val open = opening.open
        val now = between(opening.from, panel, open.coerceAtLeast(0f))
        val pane = Pane.Shelf.towards(large, open.coerceIn(0f, 1f), glass)
        drawIntoCanvas { painter.draw(it.nativeCanvas, this, backdrop, glass, light.value, pane, now.topLeft, now.topLeft, now.size) }
    }
}

/** What isn't on the collection in the list comes and goes with the glass it is on, and is seen from halfway on. */
private fun Modifier.follows(opening: Opening, panel: Rect): Modifier = this
    .graphicsLayer {
        alpha = named(opening.open)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
    .drawWithContent {
        val now = between(opening.from, panel, opening.open.coerceAtLeast(0f))
        val large = now.width / panel.width
        translate(now.left - panel.left, now.top - panel.top) { scale(large, large, pivot = Offset.Zero) { this@drawWithContent.drawContent() } }
    }

/**
 * One of the apps, in its cell at [corner] of those in view, which are [scrolled] so far. Closed it is where it is on the
 * collection in the list, [from], and it goes from there to its place with its icon; its name comes from halfway. At rest it
 * is cut where the apps in view end, and only there it is touched; on its way, where the [screen] ends.
 */
@Composable
private fun Inside(
    app: AppEntry,
    from: Rect,
    corner: Offset,
    opened: Opened,
    screen: Rect,
    scrolled: () -> Float,
    opening: Opening,
    iconSize: Dp,
    hands: Hands,
    field: () -> Int,
) {
    val density = LocalDensity.current
    val quiet = keyboardAway()
    val spot = remember { Placed() }
    val push = rememberPush(Motion.ICON_GIVES)
    val icon = with(density) { iconSize.toPx() }
    val cell = with(density) { opened.cell.toDpSize() }
    // From nothing, where there was no small icon of it.
    val fromNothing = from.width <= 0f
    val seen = remember(opening) { { named(opening.open) } }
    val dots = dotSaying(listOf(app))
    // Held, it is as an app in a folder that is open: its menu lies on the columns of the panel, and its icon is lifted from
    // where it is, as large as it is, cut where the apps in view end.
    val held = {
        quiet()
        hands.opened = opened
        hands.ask(app, spot.bounds, field(), picture = iconBox(spot.whole, icon, 0f), from = Origin.In(COLLECTION), glass = true)
    }
    // Where the cell is in the window; and whether a touch so far from the top of its name is on the apps in view.
    val there = { Offset(opened.view.left + corner.x, opened.view.top + corner.y - scrolled()) }
    val over = opened.middle.y - icon / 2
    val inView = { at: Offset -> opening.wanted && opened.view.contains(there() + at + Offset(0f, over)) }
    Box(
        Modifier
            .offset { IntOffset(corner.x.roundToInt(), (corner.y - scrolled()).roundToInt()) }
            .size(cell)
            .graphicsLayer {
                alpha = if (fromNothing) opening.open.coerceIn(0f, 1f) else 1f
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawWithContent {
                val open = opening.open.coerceAtLeast(0f)
                val cellAt = there()
                val mine = Rect(Offset(opened.middle.x - icon / 2, opened.middle.y - icon / 2), Size(icon, icon))
                val now = between(from, mine.translate(cellAt), open)
                val large = now.width / icon
                // Cut where the apps in view end; on its way, from all of the screen.
                val cut = between(screen.translate(-cellAt), opened.view.translate(-cellAt), open.coerceAtMost(1f))
                clipRect(cut.left, cut.top, cut.right, cut.bottom) {
                    translate(now.left - cellAt.x, now.top - cellAt.y) {
                        scale(large, large, pivot = Offset.Zero) { translate(-mine.left, -mine.top) { this@drawWithContent.drawContent() } }
                    }
                }
            },
    ) {
        AppWithName(
            app,
            iconSize,
            names = true,
            dot = DotPlace.Home,
            modifier = Modifier
                .offset { IntOffset(0, over.roundToInt()) }
                .fillMaxWidth()
                .onPlaced { spot.there = it }
                .semantics(mergeDescendants = true) {
                    contentDescription = dots.said(app.label)
                    role = Role.Button
                    onClick { hands.launch(app, spot.bounds); true }
                    onLongClick { held(); true }
                }
                .saysDots(dots)
                // Again for a panel laid out anew: where its apps are in view is another. On its way back the touches are for the
                // list under it, and an app that only refused them would still keep them.
                .then(if (!opening.wanted) Modifier else Modifier.pointerInput(app.key, hands, opened) {
                    detectTapGestures(
                        onPress = { at ->
                            if (inView(at)) {
                                push.down()
                                var meant = false
                                try {
                                    meant = tryAwaitRelease()
                                } finally {
                                    push.up(meant)
                                }
                            }
                        },
                        onLongPress = { at ->
                            if (inView(at)) {
                                push.up(true)
                                held()
                            }
                        },
                        onTap = { at ->
                            if (inView(at)) {
                                quiet()
                                hands.launch(app, iconBox(spot.bounds, icon, 0f))
                            }
                        },
                    )
                })
                .drawWithContent {
                    val given = push.scale
                    if (given == 1f) drawContent() else scale(given, pivot = Offset(size.width / 2, icon / 2)) { this@drawWithContent.drawContent() }
                },
            onGlass = true,
            seen = seen,
        )
    }
}
