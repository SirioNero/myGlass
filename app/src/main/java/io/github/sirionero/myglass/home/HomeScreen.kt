package io.github.sirionero.myglass.home

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppWithName
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.ui.Count
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.rememberPush
import io.github.sirionero.myglass.widget.Live
import io.github.sirionero.myglass.widget.WidgetView
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

val WIDGET_ROOM = 7.dp
private val MARGIN = 18.dp
private val DOCK_HEIGHT = 92.dp

/** Where everything on the Home lies. */
@Immutable
private data class Plan(val top: Dp, val cellW: Dp, val cellH: Dp, val icon: Dp, val searchTop: Dp, val dockTop: Dp) {
    fun corner(tile: Tile): Modifier = Modifier.offset(MARGIN + cellW * tile.col, top + cellH * tile.row)
    fun size(tile: Tile) = DpSize(cellW * tile.w, cellH * tile.h)

    fun inPixels(density: Density) = with(density) {
        Grid(MARGIN.toPx(), top.toPx(), cellW.toPx(), cellH.toPx(), dockTop.toPx(), DOCK_HEIGHT.toPx(), icon.toPx(), WIDGET_ROOM.toPx())
    }
}

private fun planOf(width: Dp, height: Dp, statusBar: Dp, navigation: Dp): Plan {
    val dockTop = height - maxOf(navigation - 6.dp, 12.dp) - DOCK_HEIGHT
    val searchTop = dockTop - 46.dp
    val top = statusBar + 10.dp
    val cellW = (width - MARGIN * 2) / COLS
    val cellH = (searchTop - 6.dp - top) / ROWS
    return Plan(top, cellW, cellH, minOf(cellW * 0.68f, cellH * 0.66f, 66.dp), searchTop, dockTop)
}

/**
 * The Home. What changes at every frame, under a finger or by itself, is given here as something to read ([live], the
 * sheet, the pager, a carried tile) and is read only where things are placed and drawn: this is composed again when the
 * Home itself changes, and never while something moves.
 */
@Composable
fun HomeScreen(settings: Settings, state: HomeState, apps: List<AppEntry>, live: State<Live>) = BoxWithConstraints(Modifier.fillMaxSize()) {
    Count.home()
    val context = LocalContext.current
    val store = context.myGlass.store
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val home = settings.home
    val byKey = remember(apps) { apps.associateBy { it.key } }
    // Read here for all the tiles: the rest of what Android can change in there is nothing to them.
    val language = LocalConfiguration.current.locales[0].language

    val plan = with(density) { planOf(maxWidth, maxHeight, WindowInsets.statusBars.getTop(this).toDp(), WindowInsets.navigationBars.getBottom(this).toDp()) }
    val grid = remember(plan, density) { plan.inPixels(density) }
    val cells = remember(plan) { CellGrid(plan.cellW.value, plan.cellH.value, WIDGET_ROOM.value, COLS, ROWS) }
    val pager = rememberPagerState { home.pages + if (state.editing) 1 else 0 }
    val hands = remember(context, view) { Hands(context, view, haptics, state) { pager.currentPage } }
    SideEffect {
        state.grid = cells
        hands.grid = grid
    }
    val sheet = remember(density) {
        with(density) { Sheet(scope, Motion.ListWay.toPx(), Motion.SearchWay.toPx(), Motion.Flick.toPx()) { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) } }
    }
    val sizing = state.sizing?.let { id -> home.tiles.firstOrNull { it.id == id && it.guest != null } }
    val guests = remember(home) { home.tiles.any { it.guest != null } }

    // The themes, the widgets, the editor: a page of ours that comes over the Home and over the list.
    val over = state.over(settings) != null
    val covered by rememberUpdatedState(over)
    val cover = remember { Animatable(if (over) 1f else 0f) }
    LaunchedEffect(over, sheet) {
        cover.animateTo(if (over) 1f else 0f, tween(Motion.OVER))
        // Nobody sees it go, under there.
        if (over) sheet.shut()
    }
    // The list has opened an app, or the screen is off: when the Home is back, it is the Home.
    LifecycleStartEffect(sheet) {
        onStopOrDispose {
            sheet.shut()
            state.listed = null
        }
    }
    LaunchedEffect(sheet) {
        snapshotFlow { state.homePresses }.drop(1).collect {
            sheet.close()
            launch { pager.animateScrollToPage(0, animationSpec = Motion.Page) }
        }
    }
    // To the page of what was just added. The pager is only asked: a scroll would have to be waited for, a finger could end
    // it, and on a page that was not there a moment ago it ends before it begins. What adds a tile covers the Home, which
    // is on that page by the time it is seen again.
    val tiles by rememberUpdatedState(home.tiles)
    LaunchedEffect(pager) {
        snapshotFlow { state.show?.let { id -> tiles.firstOrNull { it.id == id } } }.filterNotNull().collect {
            state.show = null
            pager.requestScrollToPage(it.page)
        }
    }
    // Near an edge, a carried tile turns the page.
    val wide = constraints.maxWidth.toFloat()
    LaunchedEffect(wide) {
        snapshotFlow {
            val x = state.carried?.centre?.x
            if (x == null) 0 else if (x < wide * 0.07f) -1 else if (x > wide * 0.93f) 1 else 0
        }.collectLatest { edge ->
            while (edge != 0) {
                delay(550)
                val to = pager.currentPage + edge
                // Not by this, which ends when the tile is put down: the page would stay half turned.
                if (to in 0 until pager.pageCount) scope.launch { pager.animateScrollToPage(to, animationSpec = Motion.Page) }.join()
            }
        }
    }
    PagesTick(pager)

    BackHandler(enabled = true) {
        state.stirs++
        when {
            sizing != null -> state.sizing = null
            state.menu != null -> state.menu = null
            state.listed != null -> state.listed = null
            state.over(settings) != null -> {
                state.screen = null
                store.welcomed()
            }
            sheet.wanted || sheet.out -> sheet.close()
            state.editing -> state.editing = false
            else -> scope.launch { pager.animateScrollToPage(0, animationSpec = Motion.Page) }
        }
    }

    // The list of the apps is composed when the Home is there and quiet, or as soon as it is asked for: by the time a
    // finger pulls it up, there is nothing left to do but move it.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(sheet) {
        withTimeoutOrNull(600) { snapshotFlow { sheet.held || sheet.out }.first { it } }
        ready = true
    }

    Wallpaper { maxOf(cover.value, sheet.open) }
    val edges = WindowInsets.mandatorySystemGestures
    Stage(
        sheet,
        cover = { cover.value },
        covered = { covered },
        skip = { down ->
            // A list in the widget of another app scrolls by itself; a tile is being moved; and a finger that comes from
            // the very edge is Android's: it takes the touch away a moment later, and the list would only flash.
            down.uptimeMillis == state.guestScroll || state.editing || state.carried != null ||
                down.position.y < edges.getTop(this) || down.position.y > size.height - edges.getBottom(this)
        },
        busy = { state.menu != null || state.editing || state.carried != null },
        list = { if (ready) Library(apps, sheet, plan.icon, hands) },
    ) {
        Pages(home, settings.names, language, byKey, plan, pager, state, hands, live)

        AnimatedVisibility(!state.editing, Modifier.offset(y = plan.searchTop).align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
            SearchPill(pager, home.pages) { sheet.open(search = true) }
        }

        Dock(home.dock, language, byKey, plan, state, hands, live)

        AnimatedVisibility(
            state.editing && state.carried == null,
            Modifier.offset(y = plan.searchTop - 6.dp).align(Alignment.TopCenter),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(stringResource(R.string.widgets), glyph = Glyph.Plus) { state.screen = Screen.Gallery }
                PillButton(stringResource(R.string.look), glyph = Glyph.Look) { state.screen = Screen.Look }
                PillButton(stringResource(R.string.done), main = true) { state.editing = false }
            }
        }
    }

    state.carried?.let { InHand(it, byKey[it.tile.app], plan.icon, settings.names, live) }

    val screen = IntSize(constraints.maxWidth, constraints.maxHeight).toSize()
    state.menu?.let { menu -> TileMenu(menu, state, screen) }
    state.listed?.let { menu -> ListedMenu(menu, hands, screen, added = sheet::close) { state.listed = null } }
    if (sizing != null) GuestSize(sizing, cells, resize = { w, h -> store.changeHome { it.resized(sizing.id, w, h) } }) { state.sizing = null }
    if (guests) GuestsOnScreen()
}

/** The finger feels a page that it has turned, in the moment when the next one takes its place. */
@Composable
private fun PagesTick(pager: PagerState) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pager) {
        var byFinger = false
        launch { pager.interactionSource.interactions.collect { byFinger = true } }
        launch { snapshotFlow { pager.isScrollInProgress }.collect { if (!it) byFinger = false } }
        snapshotFlow { pager.currentPage }.drop(1).collect { if (byFinger) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    }
}

/**
 * The pages of the Home. All of them are there all the time, also now that a tile can have a widget of another app in
 * it, and for that all the more: a page made again when it comes near would compose its tiles while the finger turns it,
 * and Android would have to fill the views of those widgets again, which cost more than everything of ours together and
 * would lose the place their lists were scrolled to. Out of sight a page costs its memory and nothing else: it isn't
 * drawn, its panes follow no light ([io.github.sirionero.myglass.glass.glass]), its widgets read no clock.
 */
@Composable
private fun Pages(
    home: HomeLayout,
    names: Boolean,
    language: String,
    byKey: Map<String, AppEntry>,
    plan: Plan,
    pager: PagerState,
    state: HomeState,
    hands: Hands,
    live: State<Live>,
) {
    val haptics = LocalHapticFeedback.current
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
        flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = Motion.Page, snapPositionalThreshold = Motion.PAGE_TURNS),
        key = { it },
    ) { page ->
        Box(Modifier.fillMaxSize().turns(pager, page)) {
            for (tile in home.tiles) {
                if (tile.page != page) continue
                val entry = byKey[tile.app]
                if (tile.app != null && entry == null) continue
                key(tile.id) {
                    if (tile.guest != null) {
                        val hidden by remember(tile.id) { derivedStateOf { state.carried?.tile?.id == tile.id } }
                        GuestTile(tile, plan.corner(tile).size(plan.size(tile)), plan.size(tile), state, hidden, remove = { hands.remove(tile, false) }) { bounds ->
                            hands.on({ tile }, false, bounds)
                        }
                    } else {
                        TileBox(tile, entry, language, plan.corner(tile), plan.size(tile), plan.icon, names, live, state, hands)
                    }
                }
            }
        }
    }
}

/** A page a little out of its place is a little farther away. In a layer of its own, which all that is on it moves with. */
private fun Modifier.turns(pager: PagerState, page: Int) = graphicsLayer {
    val off = abs(pager.currentPage - page + pager.currentPageOffsetFraction).coerceAtMost(1f)
    scaleX = 1f - Motion.PAGE_BACK * off
    scaleY = scaleX
    alpha = 1f - Motion.PAGE_PALE * off
    compositingStrategy = CompositingStrategy.ModulateAlpha
}

@Composable
private fun Dock(dock: List<String>, language: String, byKey: Map<String, AppEntry>, plan: Plan, state: HomeState, hands: Hands, live: State<Live>) {
    val tiles = remember(dock) { dock.map { Tile(id = UUID.nameUUIDFromBytes(it.toByteArray()).toString(), app = it) } }
    val size = DpSize(plan.cellW, DOCK_HEIGHT)
    Box(
        Modifier
            .offset(y = plan.dockTop)
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(DOCK_HEIGHT)
            // On its own: what moves around it doesn't draw its pane again.
            .graphicsLayer { }
            .glass(Pane.Bar),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            for (tile in tiles) {
                val entry = byKey[tile.app] ?: continue
                key(tile.id) { TileBox(tile, entry, language, Modifier, size, plan.icon, names = false, live, state, hands, inDock = true) }
            }
        }
    }
}

/** What is being carried, over everything. Only its layer moves with the finger. */
@Composable
private fun InHand(carried: Carried, entry: AppEntry?, iconSize: Dp, names: Boolean, live: State<Live>) {
    val size = with(LocalDensity.current) { DpSize(carried.size.width.toDp(), carried.size.height.toDp()) }
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                translationX = carried.at.x
                translationY = carried.at.y
                scaleX = 1.07f
                scaleY = 1.07f
            },
    ) { TileLook(carried.tile, entry, size, iconSize, names && !carried.fromDock, live) }
}

/** The menu of an app in the list of all of them. */
@Composable
private fun ListedMenu(menu: Menu, hands: Hands, screen: Size, added: () -> Unit, close: () -> Unit) {
    val entry = menu.app ?: return
    val add = Choice(stringResource(R.string.add_home), Glyph.Plus) {
        hands.addToHome(entry)
        added()
    }
    MenuCard(menu.anchor, listOf(add) + aboutApp(entry), screen, close)
}

/** A tile that can be touched; while editing it trembles and has a button to take it away. */
@Composable
private fun TileBox(
    tile: Tile,
    entry: AppEntry?,
    language: String,
    corner: Modifier,
    size: DpSize,
    iconSize: Dp,
    names: Boolean,
    live: State<Live>,
    state: HomeState,
    hands: Hands,
    inDock: Boolean = false,
) {
    Count.tile()
    val now by rememberUpdatedState(tile)
    val spot = remember { Placed() }
    val touch = remember(hands, inDock) { hands.on({ now }, inDock) { spot.bounds } }
    val push = rememberPush(if (tile.widget != null) Motion.WIDGET_GIVES else Motion.ICON_GIVES)
    val label = entry?.label ?: tile.widget?.label(language).orEmpty()
    // An icon gives way around its own middle, not around that of its cell, which has the name in it.
    val middle = if (tile.widget == null && names) (WIDGET_ROOM + iconSize / 2) / size.height else 0.5f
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
        corner
            .size(size)
            .onPlaced { spot.there = it }
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
                onClick { touch.tap(spot.bounds.run { Offset(width / 2, height / 2) }); true }
                onLongClick { touch.hold(Offset.Zero); true }
            }
            .pointerInput(touch) {
                tileGestures({ state.editing }, touch) { at -> push.takeIf { hands.answers(now, at, this.size.toSize()) } }
            }
            .graphicsLayer {
                val carried = state.carried
                alpha = if (carried != null && carried.fromDock == inDock && carried.tile.id == tile.id) 0f else 1f
                // A large widget turns less: its corners go as far as an icon's.
                rotationZ = (tremble?.value ?: 0f) * 1.5f / maxOf(tile.w, tile.h)
                val given = push.scale
                if (given != 1f) {
                    scaleX = given
                    scaleY = given
                    transformOrigin = TransformOrigin(0.5f, middle)
                }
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
                    .press { hands.remove(tile, inDock) }
                    .semantics { contentDescription = "−" }
                    .size(26.dp)
                    .glass(Pane.Pill.copy(radius = 13.dp, bevel = 5.dp, cover = 0.8f, lift = 8.dp, drop = 2.dp)),
                Alignment.Center,
            ) { GlyphIcon(Glyph.Minus, theme.ink, size = 16.dp, width = 2.6f) }
        }
    }
}

@Composable
private fun TileLook(tile: Tile, entry: AppEntry?, size: DpSize, iconSize: Dp, names: Boolean, live: State<Live>) {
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
        // The light draws the pill again, and not the words on it.
        Modifier.press(onClick = open).height(34.dp).glass(Pane.Pill.copy(radius = 17.dp)).graphicsLayer { }.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pages > 1) {
            // On their own too: they move with the page, and the pill they are on doesn't.
            Canvas(Modifier.size((pages * 14).dp, 8.dp).graphicsLayer { }.semantics { contentDescription = "${pager.currentPage + 1}/$pages" }) {
                val at = pager.currentPage + pager.currentPageOffsetFraction
                for (i in 0 until pages) {
                    val near = (1f - abs(at - i)).coerceIn(0f, 1f)
                    drawCircle(theme.ink.copy(alpha = 0.32f + 0.68f * near), 3.4.dp.toPx(), Offset((i * 14 + 7).dp.toPx(), this.size.height / 2))
                }
            }
        } else {
            GlyphIcon(Glyph.Search, theme.ink, size = 16.dp, width = 2.2f)
        }
        Say(stringResource(R.string.search), Type.Small.copy(fontWeight = FontWeight.Medium), theme.ink)
    }
}

/**
 * The wallpaper, which goes out of focus as something covers the Home: a sharp picture and a soft one over it, drawn once
 * each. From then on only how much of the soft one is seen changes.
 */
@Composable
fun Wallpaper(blurred: () -> Float) {
    val backdrop = LocalBackdrop.current ?: return
    Picture(backdrop.sharp, FilterQuality.Low) { if (blurred() < 1f) 1f else 0f }
    Picture(backdrop.soft, FilterQuality.Medium) { blurred().coerceIn(0f, 1f) }
}

@Composable
private fun Picture(bitmap: Bitmap, quality: FilterQuality, seen: () -> Float) {
    val picture = remember(bitmap) { bitmap.asImageBitmap() }
    Canvas(
        Modifier.fillMaxSize().graphicsLayer {
            alpha = seen()
            compositingStrategy = CompositingStrategy.ModulateAlpha
        },
    ) { drawImage(picture, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = quality) }
}
