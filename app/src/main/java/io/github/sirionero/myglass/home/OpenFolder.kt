package io.github.sirionero.myglass.home

import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toIntSize
import androidx.compose.ui.zIndex
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.LocalLight
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.PanePainter
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.Field
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.OnHome
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.readable
import io.github.sirionero.myglass.widget.Live
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest

/**
 * What there is, to the eye, between the edge of the glass and what is on it, the same on every side: over the letters of
 * the name of the folder, under those of its last apps, and beside the icons. No cell of them is nearer to its sides than the
 * other, whatever its name takes of it.
 */
private val AROUND = 28.dp
private val LEAST = 8.dp

/** How high the capitals of a name are, of its size. They are in the middle of their line. */
private const val CAPITALS = 0.7275f

/** So near an edge of the apps in view, in cells, one that is carried there makes the others scroll. */
private const val SCROLLS = 0.3f

/**
 * The folder that is open, over the Home. Its slab of glass becomes the panel, and each of the small icons on it goes to
 * the place of its app and becomes that icon: nothing fades into something else. All of this moves with [unfold], which is
 * read only as it is drawn: from the time it is composed to the end nothing is composed again, here or on the Home.
 *
 * [free] is the part of the window that no bar covers.
 */
@Composable
fun OpenFolder(
    home: HomeLayout,
    looks: Map<String, FolderLook>,
    language: String,
    grid: Grid,
    free: Rect,
    iconSize: Dp,
    painter: PanePainter,
    live: State<Live>,
    state: HomeState,
    hands: Hands,
) {
    val out = state.carried?.takeIf { it.from is Origin.In }
    // A finger that has taken an app out of it is still on it, though it has closed: without it the finger would be lost,
    // and the app would stay in the air.
    val id = hands.unfold.folder ?: (out?.from as? Origin.In)?.folder ?: return
    val tile = home.tile(id)
    val docked = home.docked.any { it.id == id }
    // It is the glass that lies on the Home, larger: with the ink of the Home on it, as on the closed folder.
    key(id) { OnHome { Kept(id, tile?.apps.orEmpty(), looks[id], tile?.large == true, docked, out?.tile?.app, language, grid, free, iconSize, painter, live, state, hands) } }
}

/**
 * The folder [now], or as it was when it was last there: with one app left it is that app, and what is open closes into
 * its icon, without what has gone.
 */
@Composable
private fun Kept(
    id: String,
    left: List<String>,
    now: FolderLook?,
    large: Boolean,
    docked: Boolean,
    out: String?,
    language: String,
    grid: Grid,
    free: Rect,
    iconSize: Dp,
    painter: PanePainter,
    live: State<Live>,
    state: HomeState,
    hands: Hands,
) {
    val before = remember { Before() }
    // Where it is on the Home, which is where it comes from and goes back to.
    val place = grid.placeOf(id, hands.shown)
    SideEffect {
        if (now != null) before.look = now
        if (place != null) before.place = place
    }
    LaunchedEffect(now == null) { if (now == null) hands.unfold.close() }
    val look = now ?: before.look?.let { old -> old.copy(apps = old.apps.filter { it.key in left }) } ?: return
    val from = place ?: before.place ?: return
    val lifted = look.apps.indexOfFirst { it.key == out }
    // Closed, it shows its apps without the one that has been carried out of it.
    val closed = if (lifted >= 0 && !hands.unfold.wanted) look.apps - look.apps[lifted] else look.apps
    val shape = Shaped.shape(LocalContext.current, LocalTheme.current.look.icons)
    val slab = remember(large, docked, from.size, closed.size, iconSize, shape) { Slab.of(large, from.size.rounded(), closed.size, iconSize, shape, docked) }
    Unfolding(id, look, now == null, slab, closed, lifted, from, language, grid, free, iconSize, painter, live, state, hands)
}

private class Before(var look: FolderLook? = null, var place: Rect? = null)

@Composable
private fun Unfolding(
    id: String,
    look: FolderLook,
    gone: Boolean,
    slab: Slab,
    closed: List<AppEntry>,
    lifted: Int,
    from: Rect,
    language: String,
    grid: Grid,
    free: Rect,
    iconSize: Dp,
    painter: PanePainter,
    live: State<Live>,
    state: HomeState,
    hands: Hands,
) {
    val unfold = hands.unfold
    val density = LocalDensity.current
    // Under the letters of its name there is as much as over them.
    val title = with(density) { (AROUND * 2 + Type.Head.fontSize.toDp() * CAPITALS).toPx() }
    val opened = remember(look.apps.size, grid, free, title) { with(density) { grid.openedOf(look.apps.size, free, title, AROUND.toPx(), LEAST.toPx()) } }
    val cell = with(density) { opened.cell.toDpSize() }
    // An app more or less can take a row with it: the glass follows.
    val panel = animateRectAsState(opened.panel, Motion.makeRoom(Rect(0.5f, 0.5f, 0.5f, 0.5f)), label = "panel")
    val scroll = rememberScrollState()
    SideEffect {
        hands.opened = opened
        hands.scrolled = { scroll.value.toFloat() }
    }
    val minis = if (gone) Minis.One else slab.minis
    val way = remember(from, minis, opened, grid) { derivedStateOf { Way(from, minis, opened, panel.value, grid.icon, unfold.open) } }
    // Closed, it shows the first of its apps, wherever they had been scrolled to.
    LaunchedEffect(unfold) { snapshotFlow { unfold.wanted }.collectLatest { if (!it) scroll.animateScrollTo(0, Motion.makeRoom(0.5f)) } }
    ScrollsAlong(id, opened, scroll::dispatchRawDelta, state, hands)
    Whole(unfold, from) {
        Outside(unfold)
        Panel(from, panel, slab, gone, painter, unfold)
        if (minis.alone < PEEK) Together(closed, minis, from, iconSize, way, unfold)
        Box(
            Modifier
                .offset { panel.value.topLeft.round() }
                .size(with(density) { opened.panel.size.toDpSize() })
                .semantics {
                    paneTitle = look.name
                    dismiss { unfold.close(); true }
                }
                // What is on the glass and on no app is for nothing, but for a button beside it.
                .pointerInput(hands) { detectTapGestures { hands.press(panel.value.topLeft + it) } },
        ) {
            FolderName(id, look, hands, Modifier.follows(from, panel, unfold).height(with(density) { opened.title.toDp() }))
            val view = opened.view
            Box(
                Modifier
                    .offset { Offset(opened.edge, opened.title).round() }
                    .size(with(density) { view.size.toDpSize() })
                    // On its own: the light draws the glass again, and not the apps on it.
                    .graphicsLayer { }
                    .drawWithContent {
                        if (!unfold.away) return@drawWithContent
                        val now = way.value
                        val at = now.corner - panel.value.topLeft - Offset(opened.edge, opened.title)
                        translate(at.x, at.y) { scale(now.wide, now.high, pivot = Offset.Zero) { this@drawWithContent.drawContent() } }
                    }
                    .verticalScroll(scroll),
            ) {
                Box(Modifier.size(with(density) { DpSize(view.width.toDp(), opened.tall.toDp()) })) {
                    look.apps.forEachIndexed { index, app -> key(app.key) { Inside(id, app, index, lifted, look.apps.size, minis.alone, opened, way, language, cell, iconSize, painter, live, state, hands) } }
                }
            }
        }
    }
}

/**
 * On its way back a folder is behind the Home already, for the touches of whoever goes on with something else, and a screen
 * reader doesn't find it. But it is seen over the Home until it is in its place: what it draws is shown by another box,
 * which is always on top and takes no touch.
 */
@Composable
private fun Whole(unfold: Unfold, from: Rect, content: @Composable BoxScope.() -> Unit) {
    val drawn = rememberGraphicsLayer()
    val there by rememberUpdatedState(from.inflate(from.minDimension / 2))
    Box(
        Modifier
            .fillMaxSize()
            // Who touches a folder twice means the folder both times, and not what has come where it was.
            .pointerInput(unfold) {
                awaitPointerEventScope {
                    while (true) for (one in awaitPointerEvent(PointerEventPass.Initial).changes) {
                        if (one.changedToDown() && one.uptimeMillis - unfold.asked < viewConfiguration.doubleTapTimeoutMillis && one.position in there) one.consume()
                    }
                }
            }
            .layout { measurable, constraints ->
                val all = measurable.measure(constraints)
                layout(all.width, all.height) { all.place(0, 0, if (unfold.wanted) 1f else -1f) }
            }
            .drawWithContent { drawn.record { this@drawWithContent.drawContent() } }
            .then(if (unfold.wanted) Modifier else Modifier.clearAndSetSemantics { }),
        content = content,
    )
    Spacer(Modifier.fillMaxSize().zIndex(2f).drawBehind { drawLayer(drawn) })
}

/** A touch outside closes it; while its name is written, it only ends that. */
@Composable
private fun Outside(unfold: Unfold) {
    val touched = if (unfold.wanted) Modifier.pointerInput(unfold) { detectTapGestures { if (unfold.naming) unfold.naming = false else unfold.close() } } else Modifier
    Box(Modifier.fillMaxSize().then(touched))
}

/**
 * The glass, from the [slab] of the closed folder to the panel of the open one: one pane at each step of the way. From the
 * dock, where that slab is a flat tile, it begins as the glass that the tile lies on, and the tile goes as it opens. When
 * the folder is [gone] nothing of it is left at the end.
 */
@Composable
private fun Panel(from: Rect, panel: State<Rect>, slab: Slab, gone: Boolean, painter: PanePainter, unfold: Unfold) {
    val theme = LocalTheme.current
    val glass = theme.look.glass
    val shade = slab.glass(theme).shade
    val backdrop = LocalBackdrop.current ?: return
    val light = LocalLight.current
    val large = readable(Pane.Card.copy(radius = 34.dp))
    Canvas(
        Modifier.fillMaxSize().graphicsLayer {
            alpha = if (gone) unfold.open.coerceIn(0f, 1f) else 1f
            compositingStrategy = CompositingStrategy.ModulateAlpha
        },
    ) {
        if (!unfold.away) return@Canvas
        val open = unfold.open
        val now = between(from, panel.value, open)
        val pane = slab.opens.towards(large, open, glass)
        // The shadow of what is as small as an icon is lighter: it becomes that of a pane on the way.
        val its = if (shade == glass.shade || open >= 1f) glass else glass.copy(shade = between(shade, glass.shade, open.coerceAtLeast(0f)))
        drawIntoCanvas { painter.draw(it.nativeCanvas, this, backdrop, its, light.value, pane, now.topLeft, now.topLeft, now.size) }
        if (slab.flat && open < 1f) drawFolderTile(theme, now.topLeft, now.size, pane.radius.toPx(), seen = (1f - open).coerceAtMost(1f))
    }
}

private fun Size.rounded() = IntSize(width.roundToInt(), height.roundToInt())

/** What a large folder has in its last place, when there are more apps than places: it goes as the first of them comes there. */
@Composable
private fun Together(apps: List<AppEntry>, minis: Minis, from: Rect, iconSize: Dp, way: State<Way>, unfold: Unfold) {
    val shape = Shaped.shape(LocalContext.current, LocalTheme.current.look.icons)
    // The same picture that the closed folder has.
    val art = rememberMinis(apps, minis, from.size.rounded(), iconSize, shape)
    Canvas(Modifier.fillMaxSize()) {
        val left = 1f - unfold.open / Motion.TOGETHER
        val all = art.value
        if (!unfold.away || left <= 0f || all == null) return@Canvas
        val its = Rect(minis.middle(minis.alone) * all.width.toFloat(), minis.side * all.width / 2)
        val now = way.value.seen(minis.alone)
        drawImage(all, its.topLeft.round(), its.size.toIntSize(), now.topLeft.round(), now.size.toIntSize(), alpha = left, filterQuality = FilterQuality.Medium)
    }
}

/**
 * This pane on its way to become the [other], whose glass covers more than that of the theme, [glass], blurs all that is
 * behind it and pushes none of its colours.
 */
private fun Pane.towards(other: Pane, part: Float, glass: GlassLook) = Pane(
    radius = lerp(radius, other.radius, part),
    bevel = lerp(bevel, other.bevel, part),
    bend = lerp(bend, other.bend, part),
    lift = lerp(lift, other.lift, part),
    drop = lerp(drop, other.drop, part),
    relief = between(relief, other.relief, part.coerceIn(0f, 1f)),
    tint = other.tint?.let { to ->
        val from = this.tint ?: Color(hexToArgb(glass.tint) ?: 0)
        // Nearly always the same: not when the text of the theme isn't read on the colour of its glass.
        if (from == to) to else lerp(from, to, part.coerceIn(0f, 1f))
    },
    cover = between(this.cover ?: glass.cover, other.cover ?: glass.cover, part.coerceAtMost(1f)),
    frost = between(this.frost ?: glass.frost, other.frost ?: glass.frost, part.coerceAtMost(1f)),
    vivid = between(this.vivid ?: glass.vivid, other.vivid ?: glass.vivid, part.coerceAtMost(1f)),
)

/** What isn't on a closed folder comes and goes with the glass it is on, and is seen from halfway on. */
private fun Modifier.follows(from: Rect, panel: State<Rect>, unfold: Unfold): Modifier = this
    .graphicsLayer {
        alpha = named(unfold.open)
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
    .drawWithContent {
        val whole = panel.value
        val now = between(from, whole, unfold.open)
        val large = now.width / whole.width
        translate(now.left - whole.left, now.top - whole.top) { scale(large, large, pivot = Offset.Zero) { this@drawWithContent.drawContent() } }
    }

/** How much there is to see of the names when a folder is so [open]. */
private fun named(open: Float) = ((open - Motion.NAMES_FROM) / (1f - Motion.NAMES_FROM)).coerceIn(0f, 1f)

/** The name of the folder: touched, it can be written. */
@Composable
private fun BoxScope.FolderName(id: String, look: FolderLook, hands: Hands, modifier: Modifier) =
    Box(modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 18.dp), Alignment.Center) {
        val unfold = hands.unfold
        if (unfold.naming) {
            NameField(id, look, hands) { unfold.naming = false }
        } else {
            Say(
                look.name,
                Type.Head,
                modifier = Modifier.press(stringResource(R.string.rename)) { unfold.naming = true }.fillMaxWidth().padding(vertical = 10.dp),
                lines = 1,
                align = TextAlign.Center,
            )
        }
    }

/** Where the name is written. It is kept when the field goes, however that happens; with nothing in it the folder is called after its apps again. */
@Composable
private fun NameField(id: String, look: FolderLook, hands: Hands, done: () -> Unit) {
    val focus = remember { FocusRequester() }
    val before = remember { look.name }
    var name by remember { mutableStateOf(TextFieldValue(before, TextRange(0, before.length))) }
    DisposableEffect(id) {
        onDispose { if (name.text.trim() != before) hands.change(id) { it.named(id, name.text) } }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Field(
        name,
        look.proposed,
        Modifier.focusRequester(focus),
        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        actions = KeyboardActions(onDone = { done() }),
    ) {
        // One that is pasted is seen at once as it will be: on one line, and no longer than a name can be.
        val kept = asName(it.text)
        name = if (kept == it.text) it else it.copy(text = kept)
    }
}

/**
 * One of the apps, [index]th among them. It is a tile as those of the Home are, with the same touches. While one of them
 * is [lifted] the others make room for it. On the closed folder the first of them, so many, are each [alone] in its place.
 */
@Composable
private fun Inside(
    id: String,
    app: AppEntry,
    index: Int,
    lifted: Int,
    count: Int,
    alone: Int,
    opened: Opened,
    way: State<Way>,
    language: String,
    cell: DpSize,
    iconSize: Dp,
    painter: PanePainter,
    live: State<Live>,
    state: HomeState,
    hands: Hands,
) {
    val unfold = hands.unfold
    val from = remember(id) { Origin.In(id) }
    val tile = remember(id, app.key) { inside(id, app.key) }
    val place by remember(index, lifted) { derivedStateOf { placeOf(index, lifted, unfold.gap) } }
    val corner = animateIntOffsetAsState(opened.corner(place).round(), Motion.makeRoom(IntOffset(1, 1)), label = "place")
    val before = stringResource(R.string.folder_before)
    val after = stringResource(R.string.folder_after)
    val seen = remember(unfold) { { named(unfold.open) } }
    val put = remember(corner, way, opened, index, count, alone) {
        Modifier
            .offset { corner.value }
            .graphicsLayer {
                // The closed folder has no small icon for this one: it comes from beside the last, and from nothing.
                alpha = if (place < alone) 1f else unfold.open.coerceIn(0f, 1f)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawWithContent {
                val now = way.value
                translate(top = now.lower) { scale(now.iconWide, now.iconHigh, pivot = opened.middle) { this@drawWithContent.drawContent() } }
            }
            .semantics {
                customActions = buildList {
                    if (index > 0) add(CustomAccessibilityAction(before) { hands.shift(id, app.key, -1); true })
                    if (index < count - 1) add(CustomAccessibilityAction(after) { hands.shift(id, app.key, 1); true })
                }
            }
    }
    TileBox(tile, app, null, language, put, cell, iconSize, names = true, live, state, hands, painter, from, seen)
}

/** One of the apps carried to the top or to the bottom of those in view brings the others along, when there are more. */
@Composable
private fun ScrollsAlong(id: String, opened: Opened, scroll: (Float) -> Float, state: HomeState, hands: Hands) {
    val speed = with(LocalDensity.current) { Motion.Brings.toPx() }
    LaunchedEffect(id, opened) {
        val view = opened.view
        val near = opened.cell.height * SCROLLS
        snapshotFlow {
            val at = state.carried?.takeIf { it.from == Origin.In(id) && hands.unfold.wanted }?.centre?.y
            if (at == null) 0 else if (at < view.top + near) -1 else if (at > view.bottom - near) 1 else 0
        }.collectLatest { edge ->
            var last = withFrameNanos { it }
            while (edge != 0) {
                val now = withFrameNanos { it }
                if (scroll(edge * speed * (now - last) / 1e9f) == 0f) break
                last = now
                hands.feel()
            }
        }
    }
}
