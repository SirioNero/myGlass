package io.github.sirionero.myglass.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppWithName
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.widget.Live
import io.github.sirionero.myglass.widget.Taps
import io.github.sirionero.myglass.widget.WidgetView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

/** Where everything on the Home lies, in pixels. */
class Grid(val left: Float, val top: Float, val cellW: Float, val cellH: Float, val dockTop: Float) {
    fun corner(col: Int, row: Int) = Offset(left + col * cellW, top + row * cellH)
    fun size(w: Int, h: Int) = Size(w * cellW, h * cellH)
}

@Composable
fun HomeScreen(settings: Settings, state: HomeState, apps: List<AppEntry>, live: Live) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val context = LocalContext.current
    val app = context.myGlass
    val store = app.store
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val home = settings.home
    val byKey = remember(apps) { apps.associateBy { it.key } }

    val statusBar = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navigation = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val width = maxWidth
    val height = maxHeight
    val margin = 18.dp
    val dockHeight = 92.dp
    val dockBottom = maxOf(navigation - 6.dp, 12.dp)
    val dockTop = height - dockBottom - dockHeight
    val searchTop = dockTop - 46.dp
    val gridTop = statusBar + 10.dp
    val cellW = (width - margin * 2) / COLS
    val cellH = (searchTop - 6.dp - gridTop) / ROWS
    val iconSize = minOf(cellW * 0.68f, cellH * 0.66f, 66.dp)
    val grid = with(density) { Grid(margin.toPx(), gridTop.toPx(), cellW.toPx(), cellH.toPx(), dockTop.toPx()) }
    val cells = remember(cellW, cellH) { CellGrid(cellW.value, cellH.value, WIDGET_ROOM.value, COLS, ROWS) }
    SideEffect { state.grid = cells }
    val sizing = state.sizing?.let { id -> home.tiles.firstOrNull { it.id == id && it.guest != null } }
    val guests = remember(home) { home.tiles.any { it.guest != null } }

    val pager = rememberPagerState { home.pages + if (state.editing) 1 else 0 }
    val library = remember { Animatable(0f) }
    var typing by remember { mutableStateOf(false) }
    val now by rememberUpdatedState(settings)
    val covered by remember { derivedStateOf { if (state.over(now) != null) 1f else library.value } }

    fun openLibrary(search: Boolean) {
        typing = search
        scope.launch { library.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 380f)) }
    }

    fun closeLibrary() {
        scope.launch { library.animateTo(0f, spring(dampingRatio = 1f, stiffness = 420f)) }
    }

    /** What the icon of myGlass itself does, wherever it is touched: the themes, here, in the place of the list. */
    fun showLook() {
        closeLibrary()
        state.screen = Screen.Look
    }

    // An app opens from its icon, which Android wants to know in this view.
    val view = androidx.compose.ui.platform.LocalView.current

    LaunchedEffect(state.homePresses) {
        if (state.homePresses > 0) {
            launch { library.animateTo(0f) }
            launch { pager.animateScrollToPage(0) }
        }
    }
    LaunchedEffect(state.show, home) {
        val tile = home.tiles.firstOrNull { it.id == state.show } ?: return@LaunchedEffect
        state.show = null
        pager.animateScrollToPage(tile.page)
    }
    // Near an edge, a carried tile turns the page.
    val edge by remember {
        derivedStateOf {
            val x = state.carried?.centre?.x
            val wide = with(density) { width.toPx() }
            when {
                x == null -> 0
                x < wide * 0.07f -> -1
                x > wide * 0.93f -> 1
                else -> 0
            }
        }
    }
    LaunchedEffect(edge) {
        while (edge != 0) {
            delay(550)
            val to = pager.currentPage + edge
            if (to in 0 until pager.pageCount) pager.animateScrollToPage(to)
        }
    }

    BackHandler(enabled = true) {
        when {
            sizing != null -> state.sizing = null
            state.menu != null -> state.menu = null
            state.over(settings) != null -> {
                state.screen = null
                store.welcomed()
            }
            library.value > 0f -> closeLibrary()
            state.editing -> state.editing = false
            else -> scope.launch { pager.animateScrollToPage(0) }
        }
    }

    fun drop() {
        val carried = state.carried ?: return
        state.carried = null
        val key = carried.tile.app
        if (key != null && carried.centre.y > grid.dockTop) {
            val at = ((carried.centre.x - grid.left) / grid.cellW).toInt()
            store.changeHome { old ->
                val with = old.toDock(key, at)
                if (key in with.dock) with.remove(carried.tile.id) else old
            }
            return
        }
        val col = ((carried.at.x - grid.left) / grid.cellW).roundToInt()
        val row = ((carried.at.y - grid.top) / grid.cellH).roundToInt()
        val page = pager.currentPage
        store.changeHome { old ->
            val from = if (carried.fromDock && key != null) old.fromDock(key) else old
            from.put(carried.tile, page, col, row)
        }
    }

    fun touch(tile: Tile, bounds: () -> Rect, inDock: Boolean) = object : TileTouch {
        override fun tap(at: Offset) {
            val spec = tile.widget
            when {
                state.editing && spec != null -> state.screen = Screen.Editor(spec, tile.id)
                state.editing -> Unit
                spec != null -> {
                    // The widget is drawn inside its cells, with a little room around it.
                    val room = with(density) { WIDGET_ROOM.toPx() }
                    val x = (at.x - room) / (bounds().width - 2 * room)
                    val y = (at.y - room) / (bounds().height - 2 * room)
                    val part = spec.parts.lastOrNull { it.tap.isNotEmpty() && it.holds(x, y) } ?: spec.parts.firstOrNull { it.tap.isNotEmpty() && spec.parts.size == 1 }
                    if (part != null) Taps.run(context, part.tap, apps, ::showLook)
                }
                else -> byKey[tile.app]?.let { app.apps.launch(it, with(density) { iconBox(bounds(), iconSize.toPx(), WIDGET_ROOM.toPx().takeIf { settings.names && !inDock }) }.toAndroid(), view, ::showLook) }
            }
        }

        override fun hold(at: Offset) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            state.menu = Menu(bounds(), tile.app?.let(byKey::get), tile, inDock)
        }

        override fun lift(at: Offset) {
            state.menu = null
            state.editing = true
            val box = bounds()
            state.carried = Carried(tile, box.topLeft, if (inDock) grid.size(1, 1) else box.size, inDock)
        }

        override fun drag(by: Offset) {
            state.carried = state.carried?.let { it.copy(at = it.at + by) }
        }

        override fun drop() {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            drop()
        }

        override fun giveUp() {
            state.carried = null
        }
    }

    Wallpaper { covered }

    // The Home steps back, out of focus, behind what covers it.
    // Out of sight, out of reach of a screen reader too. On a box of its own, and not while a finger is pulling
    // the library up: changing the modifiers of what is being touched would cancel the gesture.
    var pulling by remember { mutableStateOf(false) }
    val gone by remember { derivedStateOf { !pulling && covered >= 0.99f } }
    Box(if (gone) Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) { Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val far = covered
                if (far > 0f) {
                    alpha = (1f - far * 1.25f).coerceIn(0f, 1f)
                    scaleX = 1f - 0.06f * far
                    scaleY = scaleX
                    val blur = far * 26.dp.toPx()
                    if (blur > 0.5f) renderEffect = BlurEffect(blur, blur, TileMode.Decal)
                }
            }
            .pointerInput(Unit) {
                val far = 360.dp.toPx()
                var way = 0f
                verticalDrags(
                    // A list in the widget of another app scrolls by itself.
                    skip = { it.uptimeMillis == state.guestScroll },
                    onDragStart = {
                        way = 0f
                        pulling = true
                    },
                    onDragEnd = {
                        pulling = false
                        if (!state.editing) {
                            if (way < -56.dp.toPx()) openLibrary(false) else if (way > 56.dp.toPx()) openLibrary(true) else closeLibrary()
                        }
                    },
                    onDragCancel = {
                        pulling = false
                        if (way < -far / 2) openLibrary(false) else closeLibrary()
                    },
                ) { change, by ->
                    way += by
                    if (!state.editing && state.carried == null) {
                        change.consume()
                        if (way < 0) scope.launch { library.snapTo((-way / far).coerceIn(0f, 1f)) }
                    }
                }
            },
    ) {
        HorizontalPager(
            pager,
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            state.editing = true
                        },
                    )
                },
            beyondViewportPageCount = pager.pageCount.coerceAtLeast(1),
            userScrollEnabled = state.carried == null,
            key = { it },
        ) { page ->
            Box(Modifier.fillMaxSize()) {
                for (tile in home.tiles) {
                    if (tile.page != page) continue
                    if (tile.guest != null) {
                        key(tile.id) {
                            GuestTile(
                                tile,
                                Modifier.offset(margin + cellW * tile.col, gridTop + cellH * tile.row).size(cellW * tile.w, cellH * tile.h),
                                DpSize(cellW * tile.w, cellH * tile.h),
                                state,
                                hidden = state.carried?.tile?.id == tile.id,
                                remove = { store.changeHome { it.remove(tile.id) } },
                            ) { bounds -> touch(tile, bounds, false) }
                        }
                        continue
                    }
                    val entry = byKey[tile.app]
                    if (tile.app != null && entry == null) continue
                    key(tile.id) {
                        TileBox(
                            tile,
                            entry,
                            Modifier.offset(margin + cellW * tile.col, gridTop + cellH * tile.row).size(cellW * tile.w, cellH * tile.h),
                            DpSize(cellW * tile.w, cellH * tile.h),
                            iconSize,
                            settings.names,
                            live,
                            state,
                            hidden = state.carried?.tile?.id == tile.id,
                            remove = { store.changeHome { it.remove(tile.id) } },
                        ) { bounds -> touch(tile, bounds, false) }
                    }
                }
            }
        }

        AnimatedVisibility(!state.editing, Modifier.offset(y = searchTop).align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
            SearchPill(pager, home.pages) { openLibrary(true) }
        }

        // The dock.
        Box(
            Modifier
                .offset(y = dockTop)
                .padding(horizontal = 12.dp)
                .fillMaxWidth()
                .height(dockHeight)
                .glass(Pane.Bar),
        ) {
            Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                for (name in home.dock) {
                    val entry = byKey[name] ?: continue
                    key(name) {
                        TileBox(
                            Tile(id = "dock:$name", app = name),
                            entry,
                            Modifier.size(cellW, dockHeight),
                            DpSize(cellW, dockHeight),
                            iconSize,
                            names = false,
                            live = live,
                            state = state,
                            hidden = state.carried?.let { it.fromDock && it.tile.app == name } == true,
                            remove = { store.changeHome { it.fromDock(name) } },
                        ) { bounds -> touch(Tile(id = UUID.nameUUIDFromBytes(name.toByteArray()).toString(), app = name), bounds, true) }
                    }
                }
            }
        }

        AnimatedVisibility(
            state.editing && state.carried == null,
            Modifier.offset(y = searchTop - 6.dp).align(Alignment.TopCenter),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(stringResource(R.string.widgets), glyph = Glyph.Plus) { state.screen = Screen.Gallery }
                PillButton(stringResource(R.string.look), glyph = Glyph.Look) { state.screen = Screen.Look }
                PillButton(stringResource(R.string.done), main = true) { state.editing = false }
            }
        }
    } }

    // What is being carried, over everything.
    state.carried?.let { carried ->
        val size = with(density) { DpSize(carried.size.width.toDp(), carried.size.height.toDp()) }
        Box(
            Modifier
                .offset { IntOffset(carried.at.x.roundToInt(), carried.at.y.roundToInt()) }
                .size(size)
                .graphicsLayer {
                    scaleX = 1.07f
                    scaleY = 1.07f
                },
        ) { TileLook(carried.tile, byKey[carried.tile.app], size, iconSize, settings.names && !carried.fromDock, live) }
    }

    state.menu?.let { menu -> TileMenu(menu, state, Size(with(density) { width.toPx() }, with(density) { height.toPx() })) }
    if (sizing != null) GuestSize(sizing, cells, resize = { w, h -> store.changeHome { it.resized(sizing.id, w, h) } }) { state.sizing = null }
    if (guests) GuestsOnScreen()

    if (library.value > 0f) {
        Library(
            apps,
            progress = { library.value },
            typing = typing,
            iconSize = iconSize,
            open = { entry, from ->
                app.apps.launch(entry, from, view, ::showLook)
                scope.launch {
                    delay(350)
                    library.snapTo(0f)
                }
            },
            addToHome = { entry ->
                store.changeHome { it.add(Tile(id = UUID.randomUUID().toString(), app = entry.key), from = pager.currentPage) }
                closeLibrary()
            },
            close = ::closeLibrary,
        )
    }
}

val WIDGET_ROOM = 7.dp

private fun Rect.toAndroid() = android.graphics.Rect(left.toInt(), top.toInt(), right.toInt(), bottom.toInt())

/** A tile that can be touched; while editing it trembles and has a button to take it away. */
@Composable
private fun TileBox(
    tile: Tile,
    entry: AppEntry?,
    modifier: Modifier,
    size: DpSize,
    iconSize: Dp,
    names: Boolean,
    live: Live,
    state: HomeState,
    hidden: Boolean,
    remove: () -> Unit,
    touch: (() -> Rect) -> TileTouch,
) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val now by rememberUpdatedState(touch { bounds })
    val label = entry?.label ?: tile.widget?.label(live.locale.language).orEmpty()
    val tremble = if (state.editing) {
        val phase = remember(tile.id) { (tile.id.hashCode() and 0xFF) / 255f }
        rememberInfiniteTransition(label = "edit").animateFloat(
            -1f,
            1f,
            infiniteRepeatable(tween(150 + (phase * 40).toInt(), easing = LinearEasing), RepeatMode.Reverse),
            label = "tremble",
        )
    } else {
        null
    }
    Box(
        modifier
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .graphicsLayer {
                alpha = if (hidden) 0f else 1f
                // A large widget turns less: its corners go as far as an icon's.
                rotationZ = (tremble?.value ?: 0f) * 1.5f / maxOf(tile.w, tile.h)
            }
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
                onClick { now.tap(Offset(bounds.width / 2, bounds.height / 2)); true }
                onLongClick { now.hold(Offset.Zero); true }
            }
            .pointerInput(tile.id) {
                tileGestures(
                    { state.editing },
                    object : TileTouch {
                        override fun tap(at: Offset) = now.tap(at)
                        override fun hold(at: Offset) = now.hold(at)
                        override fun lift(at: Offset) = now.lift(at)
                        override fun drag(by: Offset) = now.drag(by)
                        override fun drop() = now.drop()
                        override fun giveUp() = now.giveUp()
                    },
                )
            },
    ) {
        TileLook(tile, entry, size, iconSize, names, live)
        if (state.editing) {
            val theme = LocalTheme.current
            val left = if (tile.widget != null) 0.dp else (size.width - iconSize) / 2 - 11.dp
            val top = if (tile.widget != null) 0.dp else if (names || size.height > size.width) 0.dp else (size.height - iconSize) / 2 - 11.dp
            Box(
                Modifier
                    .offset(left, top.coerceAtLeast(0.dp))
                    .press(onClick = remove)
                    .semantics { contentDescription = "−" }
                    .size(26.dp)
                    .glass(Pane.Pill.copy(radius = 13.dp, bevel = 5.dp, cover = 0.8f, lift = 8.dp, drop = 2.dp)),
                Alignment.Center,
            ) { GlyphIcon(Glyph.Minus, theme.ink, size = 16.dp, width = 2.6f) }
        }
    }
}

@Composable
private fun TileLook(tile: Tile, entry: AppEntry?, size: DpSize, iconSize: Dp, names: Boolean, live: Live) {
    val spec = tile.widget
    when {
        spec != null -> WidgetView(spec, live, Modifier.size(size).padding(WIDGET_ROOM))
        tile.guest != null -> GuestLook(tile.guest, Modifier.size(size).padding(WIDGET_ROOM))
        entry != null -> Box(Modifier.size(size), if (names) Alignment.TopCenter else Alignment.Center) {
            AppWithName(entry, iconSize, names, Modifier.width(size.width).padding(top = if (names) WIDGET_ROOM else 0.dp))
        }
    }
}

/** The way into search, with the pages of the Home when there is more than one. */
@Composable
private fun SearchPill(pager: PagerState, pages: Int, open: () -> Unit) {
    val theme = LocalTheme.current
    Row(
        Modifier.press(onClick = open).height(34.dp).glass(Pane.Pill.copy(radius = 17.dp)).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pages > 1) {
            Canvas(Modifier.size((pages * 14).dp, 8.dp).semantics { contentDescription = "${pager.currentPage + 1}/$pages" }) {
                val at = pager.currentPage + pager.currentPageOffsetFraction
                for (i in 0 until pages) {
                    val near = (1f - kotlin.math.abs(at - i)).coerceIn(0f, 1f)
                    drawCircle(theme.ink.copy(alpha = 0.32f + 0.68f * near), 3.4.dp.toPx(), Offset((i * 14 + 7).dp.toPx(), this.size.height / 2))
                }
            }
        } else {
            GlyphIcon(Glyph.Search, theme.ink, size = 16.dp, width = 2.2f)
        }
        Say(stringResource(R.string.search), Type.Small.copy(fontWeight = FontWeight.Medium), theme.ink)
    }
}

/** The wallpaper, which goes out of focus as something covers the Home. */
@Composable
fun Wallpaper(blurred: () -> Float) {
    val backdrop = LocalBackdrop.current ?: return
    val sharp = remember(backdrop) { backdrop.sharp.asImageBitmap() }
    val soft = remember(backdrop) { backdrop.soft.asImageBitmap() }
    Canvas(Modifier.fillMaxSize()) {
        val to = IntSize(size.width.roundToInt(), size.height.roundToInt())
        drawImage(sharp, dstSize = to)
        val far = blurred().coerceIn(0f, 1f)
        if (far > 0f) drawImage(soft, dstSize = to, alpha = far, filterQuality = FilterQuality.Medium)
    }
}
