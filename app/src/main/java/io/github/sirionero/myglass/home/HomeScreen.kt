package io.github.sirionero.myglass.home

import android.graphics.Bitmap
import android.os.PowerManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppWithName
import io.github.sirionero.myglass.apps.DotPlace
import io.github.sirionero.myglass.apps.Named
import io.github.sirionero.myglass.apps.PrivateSpace
import io.github.sirionero.myglass.apps.dotSaying
import io.github.sirionero.myglass.apps.nameLetters
import io.github.sirionero.myglass.apps.said
import io.github.sirionero.myglass.apps.saysDots
import io.github.sirionero.myglass.events.NoCalendar
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.PanePainter
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.glass.rememberPanePainter
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.playing.Allow
import io.github.sirionero.myglass.playing.Sight
import io.github.sirionero.myglass.playing.rememberSight
import io.github.sirionero.myglass.playing.told
import io.github.sirionero.myglass.search.FamilyOverHome
import io.github.sirionero.myglass.search.MARK
import io.github.sirionero.myglass.search.rememberKinCard
import io.github.sirionero.myglass.ui.BOLD_LINE
import io.github.sirionero.myglass.ui.ButtonHeight
import io.github.sirionero.myglass.ui.Count
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.OnHome
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Push
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.WordGlyph
import io.github.sirionero.myglass.ui.finger
import io.github.sirionero.myglass.ui.pillWide
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.rememberPush
import io.github.sirionero.myglass.widget.Agenda
import io.github.sirionero.myglass.widget.AllowCalendar
import io.github.sirionero.myglass.widget.Live
import io.github.sirionero.myglass.widget.Stand
import io.github.sirionero.myglass.widget.WIDGET_ICON
import io.github.sirionero.myglass.widget.WidgetView
import io.github.sirionero.myglass.widget.agenda
import io.github.sirionero.myglass.widget.agendaTold
import io.github.sirionero.myglass.widget.playing
import io.github.sirionero.myglass.widget.rememberAgenda
import io.github.sirionero.myglass.widget.roundIn
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

val WIDGET_ROOM = CELL_ROOM.dp
private val MARGIN = PAGE_SIDE.dp

/** On the bar of a Home that is being changed: how far it is from the sides of the screen, and its two parts from each other. */
private val BAR_SIDE = 12.dp
private val BAR_GAP = 10.dp

/**
 * On the pane of it: how wide a sign is, which is what a finger needs, how far the word is from what is beside it, and what is
 * left at the ends. The first thing there and the last are as far from the ends as the word of any button is.
 */
private val BAR_SIGN = 48.dp
private val BAR_WORD = 13.dp
private val BAR_END = 5.dp

/** How much there is of the sign there that has nothing to do now: as of the others of myGlass that can't be pressed. */
private const val BAR_OFF = 0.3f

/** How large the names under the icons are written, of what they would be: on the Home, in its dock, in an open folder. */
val LocalLettering = staticCompositionLocalOf { 1f }

/** Where everything on the Home lies: what [fit] says for its measure, and whether the icons of the dock have their names. */
@Immutable
private data class Plan(val top: Dp, val cellW: Dp, val cellH: Dp, val icon: Dp, val searchTop: Dp, val barTop: Dp, val dockTop: Dp, val dockH: Dp, val dockW: Dp, val cols: Int, val dockNames: Boolean, val under: Dp, val letters: Dp) {
    constructor(fit: Fit, cols: Int, dockNames: Boolean, name: Float) :
        this(fit.top.dp, fit.cellW.dp, fit.cellH.dp, fit.icon.dp, fit.searchTop.dp, fit.barTop.dp, fit.dockTop.dp, fit.dockH.dp, fit.dockW.dp, cols, dockNames, (NAME_GAP + name).dp, (NAME_GAP + name * NAME_STANDS).dp)

    fun corner(tile: Tile): Modifier = Modifier.offset(MARGIN + cellW * tile.col, top + cellH * tile.row)
    fun size(tile: Tile) = DpSize(cellW * tile.w, cellH * tile.h)

    fun inPixels(density: Density) = with(density) {
        Grid(MARGIN.toPx(), top.toPx(), cellW.toPx(), cellH.toPx(), dockTop.toPx(), dockH.toPx(), icon.toPx(), WIDGET_ROOM.toPx(), cols, dockW.toPx(), under.toPx(), letters.toPx())
    }
}

/**
 * The Home, whose columns go from left to right whatever way the phone is read: where a finger puts something is where it
 * is seen. The list of the apps goes the way of the phone.
 */
@Composable
fun HomeScreen(settings: Settings, state: HomeState, apps: List<AppEntry>, live: State<Live>) {
    val way = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Home(settings, state, apps, live, way) }
}

/**
 * The Home. What changes at every frame, under a finger or by itself, is given here as something to read ([live], the
 * sheet, the pager, a carried tile, the frame of a widget) and is read only where things are placed and drawn: this is
 * composed again when the Home itself changes, and never while something moves.
 */
@Composable
private fun Home(settings: Settings, state: HomeState, apps: List<AppEntry>, live: State<Live>, way: LayoutDirection) = BoxWithConstraints(Modifier.fillMaxSize()) {
    Count.home()
    val context = LocalContext.current
    val store = context.myGlass.store
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    // While a finger holds a side of a widget, the Home that there is if it lets go now.
    val home = state.trial ?: settings.home
    val byKey = iconsByKey(apps)
    // Read here for all the tiles: the rest of what Android can change in there is nothing to them.
    val language = LocalConfiguration.current.locales[0].language

    val shape = home.shape
    val dockNames = settings.names && settings.dockNames
    val plan = with(density) {
        // The names have their room also where the Home doesn't show them: in an open folder they are always there.
        val name = nameLetters(settings.lettering.times).value * NAME_HIGH
        val bars = WindowInsets.statusBars.getTop(this).toDp().value to WindowInsets.navigationBars.getBottom(this).toDp().value
        // A size chosen in a Home that had room for it is here the largest there is: where the choice ends, in the card of the grid.
        val most = remember(maxWidth, maxHeight, bars, shape, name, dockNames) { largest(maxWidth.value, maxHeight.value, bars.first, bars.second, shape, name, dockNames).size }
        Plan(fit(maxWidth.value, maxHeight.value, bars.first, bars.second, shape, minOf(settings.iconSize, most), name, dockNames), shape.cols, dockNames, name)
    }
    val grid = remember(plan, density) { plan.inPixels(density) }
    val cells = remember(plan, shape) { CellGrid(plan.cellW.value, plan.cellH.value, WIDGET_ROOM.value, shape.cols, shape.rows) }
    val pager = rememberPagerState(home.first) { home.pages + if (state.editing) 1 else 0 }
    // The page that the Home button opens, and Back when there is nothing else to go back from.
    val first by rememberUpdatedState(home.first)
    val unfold = remember { Unfold(scope) }
    val guests = context.myGlass.guests
    val frame = remember(context, view) {
        SizeFrame(
            state,
            scope,
            settings.home,
            sizes = { tile, cells -> tile.sizes(cells, tile.guest?.let { guests.live[it.id] }?.let(guests::wants)) },
            save = { at, how -> context.myGlass.byHand(state, at, how) },
            page = { pager.currentPage.takeUnless { pager.isScrollInProgress || unfold.wanted || state.carried != null } },
            tick = { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) },
        )
    }
    val hands = remember(context, view) { Hands(context, view, haptics, state, unfold, frame, scope) { pager.currentPage } }
    DisposableEffect(hands) { onDispose { hands.leave() } }
    val painter = rememberPanePainter()
    val looks = remember(home, byKey, language) { looksOf(home, byKey, context.resources) }
    val shown = remember(home, byKey, looks, settings.names, dockNames) {
        fun here(tile: Tile) = if (tile.folder != null) tile.id in looks else tile.app == null || tile.app in byKey
        Shown(home.tiles.filter(::here), home.docked.filter(::here), settings.names, dockNames)
    }
    // Before what is under it is composed: an open folder asks where it is on the Home, and a widget what sizes it can have.
    hands.shown = shown
    hands.called = { tile -> looks[tile.id]?.name ?: byKey[tile.app]?.said ?: tile.widget?.label(language) ?: tile.guest?.let(guests::label) }
    frame.measured(settings.home, settings.locked, grid, cells, density.density, LocalTheme.current.look.glass.corner)
    val scenery = scenery()
    frame.minuses = {
        val folder = unfold.folder.takeIf { unfold.wanted }
        val open = hands.opened
        when {
            state.carried != null -> emptyList()
            folder == null -> {
                val stands = state.stands.on(scenery)
                grid.minusesOn(pager.currentPage.takeUnless { pager.isScrollInProgress }, shown, density) { it.nude(stands, guests) }
            }
            open == null -> emptyList()
            else -> grid.minusesIn(folder, open, looks[folder]?.apps.orEmpty().map { it.key }, hands.scrolled(), density)
        }
    }
    val arcs = remember(settings.home, settings.locked, state.editing, cells, guests.live.toMap()) { frame.arcs(state.editing) }
    val framed = state.sizing?.let { id -> home.tiles.firstOrNull { it.id == id && (it.widget != null || it.guest?.id in guests.live) } }
    SideEffect {
        // Once off the screen, the icons of another size go: these are the sizes of this Home, with that of an action that
        // the search has found, and what they come from besides the screen.
        val sides = with(density) { setOf(grid.icon.roundToInt(), WIDGET_ICON.roundToPx(), MARK.roundToPx()) }
        context.myGlass.apps.sides.seen(sides, listOf(shape, settings.iconSize, settings.lettering, dockNames))
        state.grid = cells
        hands.grid = grid
        frame.around(framed, home)
        // It is no more, or Android says nothing of it for now.
        if (framed == null && state.sizing != null) state.unframe()
    }
    Stands(home, grid, state, live)
    val sheet = remember(density) {
        with(density) { Sheet(scope, Motion.ListWay.toPx(), Motion.SearchWay.toPx(), Motion.Flick.toPx(), stir = { state.stirs++ }) { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) } }
    }
    val front = rememberGraphicsLayer()
    val travel = remember(sheet, way, front) { Travel(sheet, mirrored = way == LayoutDirection.Rtl, front) }
    // The card that finds the apps of the family: under it the Home goes back as for the search.
    val kin = rememberKinCard()
    // How far down the search has its button from where it is a field.
    val away = with(density) { plan.searchTop.roundToPx() - FIELD_TOP.roundToPx() - WindowInsets.statusBars.getTop(this) }.toFloat()
    SideEffect { sheet.away = maxOf(away, sheet.down) }
    val hosts = remember(home) { home.tiles.any { it.guest != null } }

    // The themes, the widgets, the editor: a page of ours that comes over the Home and over the list.
    val over = state.over(settings) != null
    val covered by rememberUpdatedState(over)
    val cover = remember { Animatable(if (over) 1f else 0f) }
    LaunchedEffect(over, sheet) {
        cover.animateTo(if (over) 1f else 0f, tween(Motion.OVER))
        // Nobody sees them go, under there.
        if (over) {
            sheet.shut()
            unfold.shut()
        }
    }
    // The list or a folder has opened an app, or the screen is off: when the Home is back, it is the Home. But for the list, or
    // the search, where the private space was asked for, if that is Android asking for the lock of the phone: with the screen on,
    // and for who is back within a minute.
    val unlocking = remember { Unlocking({ context.myGlass.apps.spaceAsked }) }
    val power = remember(context) { context.getSystemService(PowerManager::class.java) }
    LifecycleStartEffect(sheet) {
        onStopOrDispose {
            val lit = power?.isInteractive != false
            if (!unlocking.stays(context.myGlass.apps.privateSpace.value is PrivateSpace.Closed, state.homePresses, lit)) sheet.shut()
            unfold.shut()
            state.unframe()
            state.listed = null
            state.menu = null
            state.filing = null
        }
    }
    LifecycleResumeEffect(sheet) {
        if (unlocking.goes(state.homePresses)) sheet.shut()
        onPauseOrDispose { }
    }
    // What a hand has done can be undone for as long as the Home is being changed, also after it was out of sight: a screen
    // that goes off by itself, or a call, ends nothing. A Home that isn't being changed, as that of another MainActivity is
    // when it comes in front, leaves nothing to undo.
    val undo = context.myGlass.undo
    LaunchedEffect(state.editing) {
        if (state.editing) return@LaunchedEffect
        undo.forget()
        state.taken = null
        state.undone = 0
    }
    LifecycleStartEffect(undo) {
        if (!state.editing) undo.forget()
        onStopOrDispose { if (!state.editing) undo.forget() }
    }
    // What it is asked about has gone meanwhile, and with it the question.
    LaunchedEffect(looks) { if (state.leaving?.let { it.first.id !in looks } == true) state.leaving = null }
    LaunchedEffect(sheet) {
        snapshotFlow { state.homePresses }.drop(1).collect {
            sheet.close()
            unfold.close()
            launch { pager.animateScrollToPage(first, animationSpec = Motion.Page) }
        }
    }
    // Who draws the Home in small, to choose its measure, draws the page that was in front; and asks for the page that it
    // is afterwards. Only asked, as below: the Home is covered, and the page may have just come.
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage }.collect { state.page = it } }
    LaunchedEffect(pager) {
        snapshotFlow { state.turn }.filterNotNull().collect {
            state.turn = null
            pager.requestScrollToPage(it)
        }
    }
    // Locked from where it was being changed: it isn't any more.
    LaunchedEffect(settings.locked) {
        if (settings.locked) {
            state.editing = false
            state.unframe()
        }
    }
    // What comes over the Home takes the frame away, and so does a page that turns. Not from a finger that has a side of it:
    // pulled past the last one, the pages come back for a moment longer, and take any touch for their own.
    LaunchedEffect(pager, sheet) { snapshotFlow { sheet.out || unfold.away || covered || pager.isScrollInProgress && state.trial == null }.collect { if (it) state.unframe() } }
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
    // The same for what has gone to another page in sight of the user: the page turns to it, once the folder it was in is
    // back in its place, and the Home on the screen is the one that has it there. A frame later: until then the pager doesn't
    // have a page that has just come. By itself, for a finger that stops it to stop only this.
    LaunchedEffect(pager) {
        snapshotFlow { state.follow?.takeIf { !unfold.away && tiles == store.settings.value.home.tiles } }.filterNotNull().collect {
            state.follow = null
            launch {
                withFrameNanos { }
                pager.animateScrollToPage(it, animationSpec = Motion.Page)
            }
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
                // The finger hasn't moved, but there is something else under it.
                hands.feel()
            }
        }
    }
    PagesTick(pager)

    BackHandler(enabled = true) {
        state.stirs++
        when {
            // Back to the size that it had, with the finger still there; and only then out of the frame.
            state.trial != null -> frame.giveUp()
            state.sizing != null -> state.unframe()
            state.menu != null -> state.menu = null
            state.listed != null -> state.listed = null
            state.filing != null -> state.filing = null
            state.leaving != null -> state.leaving = null
            state.allowing -> state.allowing = false
            state.dating -> state.dating = false
            state.calendarless -> state.calendarless = false
            state.over(settings) != null -> {
                state.screen = null
                store.welcomed()
            }
            unfold.naming -> unfold.naming = false
            unfold.wanted -> unfold.close()
            sheet.wanted || sheet.out -> sheet.close()
            state.editing -> state.editing = false
            else -> scope.launch { pager.animateScrollToPage(first, animationSpec = Motion.Page) }
        }
    }

    // The list of the apps is composed when the Home is there and quiet, or as soon as it is asked for: by the time a
    // finger pulls it up, there is nothing left to do but move it.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(sheet) {
        withTimeoutOrNull(600) { snapshotFlow { sheet.held || sheet.out }.first { it } }
        ready = true
    }

    Wallpaper { maxOf(cover.value, sheet.open, unfold.open, kin.open) }
    val edges = WindowInsets.mandatorySystemGestures
    val bars = WindowInsets.systemBars
    val free = remember(density, constraints, bars.getTop(density), bars.getBottom(density)) {
        val room = with(density) { MARGIN.toPx() }
        Rect(0f, bars.getTop(density) + room, constraints.maxWidth.toFloat(), constraints.maxHeight - bars.getBottom(density) - room)
    }
    // A folder that is open is over the Home, and behind it as soon as it goes back. The finger that changes the size of a
    // widget is read here, on what is always there: the widget, its frame and all that makes room for it come and go.
    Box(Modifier.fillMaxSize().pointerInput(frame) { gripGestures(frame) }) {
        Stage(
            sheet,
            travel,
            cover = { maxOf(cover.value, unfold.open) },
            covered = { covered || unfold.wanted },
            skip = { down ->
                // A list in the widget of another app scrolls by itself; a tile is being moved; and a finger that comes from
                // the very edge is Android's: it takes the touch away a moment later, and the list would only flash.
                down.uptimeMillis == state.guestScroll || state.editing || state.carried != null || state.trial != null ||
                    down.position.y < edges.getTop(this) || down.position.y > size.height - edges.getBottom(this)
            },
            busy = { state.menu != null || state.editing || state.carried != null },
            list = {
                if (ready) CompositionLocalProvider(LocalLayoutDirection provides way) { Library(apps, sheet, travel, pager, home.pages, plan.icon, shape.cols, hands) { state.listed != null } }
            },
            found = { kin.open },
        ) {
            UnderMenu(state)
            Pages(home, settings.names, language, byKey, looks, plan, grid, framed?.id, arcs, pager, state, hands, painter, live)
            if (state.editing || framed != null) FrameEdges(frame, settings.home, { pager.currentPage.takeUnless { covered || unfold.wanted } }, framed?.id, arcs, wide)

            AnimatedVisibility(!state.editing, Modifier.offset(y = plan.searchTop).align(Alignment.TopCenter).setsOff(travel, home.pages), enter = fadeIn(), exit = fadeOut()) {
                SearchPill(pager, home.pages) { sheet.open(search = true) }
            }

            Dock(shown.dock, language, byKey, looks, plan, state, hands, painter, live)

            // Where the pill was: over the dock, and clear of the lowest dot of a frame around what is in the last row.
            AnimatedVisibility(
                state.editing && state.carried == null,
                Modifier.offset(y = plan.barTop).align(Alignment.TopCenter),
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) { EditBar(state, hands, this@BoxWithConstraints.maxWidth) }
            if (state.editing) Taken(state)
            FrameOn(frame, framed?.id, framed?.let(grid::cells)) { page -> (page - pager.currentPage - pager.currentPageOffsetFraction) * wide }
        }
        OpenFolder(home, looks, language, grid, free, plan.icon, painter, live, state, hands)
    }

    state.carried?.let { InHand(it, byKey[it.tile.app], looks[it.tile.id], plan.icon, state, live) }

    val screen = IntSize(constraints.maxWidth, constraints.maxHeight).toSize()
    state.menu?.let { menu -> TileMenu(menu, state, hands, screen) }
    state.listed?.let { menu -> ListedMenu(menu, state, hands, screen, added = sheet::close) { state.listed = null } }
    state.filing?.let { menu -> FilingMenu(menu, state, hands, looks, byKey, screen) }
    state.leaving?.let { (tile, from) -> looks[tile.id]?.let { look -> LeavingFolder(look, { hands.takeAway(tile, from) }) { state.leaving = null } } }
    if (state.allowing) Allow { state.allowing = false }
    if (state.dating) AllowCalendar { state.dating = false }
    if (state.calendarless) NoCalendar { state.calendarless = false }
    if (hosts) GuestsOnScreen()
    FamilyOverHome(kin, state, settings, apps, way) {
        !covered && !unfold.away && !unfold.wanted && !sheet.wanted && !sheet.out && state.menu == null && state.listed == null && state.filing == null &&
            state.leaving == null && !state.allowing && !state.dating && !state.calendarless && !state.editing && state.carried == null && state.trial == null &&
            state.sizing == null
    }
}

/**
 * The bar of a Home that is being changed, on a screen so [wide]: on one pane what opens something, and what puts back the
 * last thing done, which is there also when there is none: nothing moves under a finger. Beside it the way out, which is the
 * thing to do.
 *
 * Words only on what adds and on the way out: with four of them written out, the last one was cut on a screen less than
 * 387 dp wide, and with letters at 130% on any. Where even two are too much, on a narrow screen or with large letters, what
 * adds is only a sign too: the way out is always whole.
 */
@Composable
private fun EditBar(state: HomeState, hands: Hands, wide: Dp) {
    val theme = LocalTheme.current
    val widgets = stringResource(R.string.widgets)
    val done = stringResource(R.string.done)
    val steps by LocalContext.current.myGlass.undo.steps.collectAsState()
    // As wide as a button with that word, and the three signs.
    val spelled = pillWide(widgets, glyph = true) + BAR_SIGN * 3 + BAR_GAP + pillWide(done) + BAR_SIDE * 2 < wide
    Row(Modifier.padding(horizontal = BAR_SIDE), horizontalArrangement = Arrangement.spacedBy(BAR_GAP)) {
        // The words have all the room that they need, to the last pixel, and the signs share what is left of it. The light
        // draws the pane again, and not what is on it.
        Row(Modifier.weight(1f, fill = false).height(ButtonHeight).glass(Pane.Pill.copy(radius = ButtonHeight / 2)).graphicsLayer { }.padding(horizontal = BAR_END)) {
            val add = { state.screen = Screen.Gallery }
            if (spelled) {
                Row(Modifier.finger(Modifier.press(onClick = add)).height(ButtonHeight).padding(horizontal = BAR_WORD), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    WordGlyph(Glyph.Plus, theme.ink, 20.dp, BOLD_LINE)
                    Say(widgets, Type.Body.copy(fontWeight = FontWeight.SemiBold), theme.ink, lines = 1)
                }
            } else {
                BarSign(Glyph.Plus, widgets, onClick = add)
            }
            BarSign(Glyph.Look, stringResource(R.string.look)) { state.screen = Screen.Look }
            BarSign(Glyph.Pages, stringResource(R.string.pages_and_grid)) { state.screen = Screen.Pages }
            BarSign(Glyph.Undo, stringResource(R.string.undo), on = steps.any, onClick = hands::undo)
        }
        PillButton(done, main = true) {
            state.editing = false
            state.unframe()
        }
    }
}

/**
 * A sign right on the pane of that bar, as those over the editor of a widget are; to who can't see it, it is its [label]. When
 * it is not [on] there is nothing it could do. On the narrowest of screens, with the largest letters, it is as wide as there is
 * room for.
 */
@Composable
private fun RowScope.BarSign(glyph: Glyph, label: String, on: Boolean = true, onClick: () -> Unit) = Box(
    Modifier.weight(1f, fill = false).finger(Modifier.press(enabled = on, onClick = onClick).semantics { contentDescription = label }).size(BAR_SIGN, ButtonHeight),
    Alignment.Center,
) { GlyphIcon(glyph, LocalTheme.current.ink.let { if (on) it else it.copy(alpha = BAR_OFF) }) }

/**
 * Says to who can't see it what has just been taken away, or that something was undone. It is there for as long as the Home is
 * changed, with nothing in it to be found: what a screen reader says by itself are the words that come to something it knew
 * already, and only if they are others. So two things undone one after the other are said in two ways.
 */
@Composable
private fun Taken(state: HomeState) {
    val taken = state.taken
    val said = when {
        taken != null -> stringResource(R.string.taken_away, taken)
        state.undone == 0 -> null
        else -> stringResource(if (state.undone % 2 == 1) R.string.undone else R.string.undone_more)
    }
    Spacer(
        Modifier.size(1.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            if (said != null) contentDescription = said
        },
    )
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
    looks: Map<String, FolderLook>,
    plan: Plan,
    grid: Grid,
    framed: String?,
    arcs: Map<String, Grip>,
    pager: PagerState,
    state: HomeState,
    hands: Hands,
    painter: PanePainter,
    live: State<Live>,
) {
    val haptics = LocalHapticFeedback.current
    val store = LocalContext.current.myGlass.store
    HorizontalPager(
        pager,
        Modifier
            .fillMaxSize()
            .pointerInput(hands) {
                detectTapGestures(
                    // The button of a tile reaches farther than its cells.
                    onTap = { hands.press(it) },
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        // A Home that is locked isn't changed: a menu says so, and has the way out of it.
                        if (store.settings.value.locked) state.menu = Menu(Rect(it, Size.Zero), null, null) else state.editing = true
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
                val look = looks[tile.id]
                if (tile.folder != null && look == null) continue
                key(tile.id) {
                    // The one in the frame lies over those that make room for it.
                    val corner = plan.corner(tile).zIndex(if (tile.id == framed) 1f else 0f)
                    if (tile.guest != null) {
                        val hidden by remember(tile.id) { derivedStateOf { state.carried?.tile?.id == tile.id } }
                        GuestTile(tile, corner, plan.size(tile), grid.cells(tile), state, hands.frame, tile.id == framed, arcs[tile.id], hidden, remove = { hands.remove(tile, Origin.Page) }) { bounds ->
                            hands.on({ tile }, Origin.Page, bounds = bounds)
                        }
                    } else {
                        TileBox(tile, entry, look, language, corner, plan.size(tile), plan.icon, names, live, state, hands, painter, cells = grid.cells(tile), framed = tile.id == framed, arc = arcs[tile.id])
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
private fun Dock(
    tiles: List<Tile>,
    language: String,
    byKey: Map<String, AppEntry>,
    looks: Map<String, FolderLook>,
    plan: Plan,
    state: HomeState,
    hands: Hands,
    painter: PanePainter,
    live: State<Live>,
) {
    val size = DpSize(plan.dockW, plan.dockH)
    Box(
        Modifier
            .offset(y = plan.dockTop)
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .height(plan.dockH)
            // On its own: what moves around it doesn't draw its pane again.
            .graphicsLayer { }
            .glass(Pane.Bar),
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            for (tile in tiles) {
                key(tile.id) { TileBox(tile, byKey[tile.app], looks[tile.id], language, Modifier, size, plan.icon, plan.dockNames, live, state, hands, painter, Origin.Dock) }
            }
        }
    }
}

/** What is being carried, over everything. Only its layer moves with the finger. */
@Composable
private fun InHand(carried: Carried, entry: AppEntry?, look: FolderLook?, iconSize: Dp, state: HomeState, live: State<Live>) {
    val size = with(LocalDensity.current) { DpSize(carried.size.width.toDp(), carried.size.height.toDp()) }
    // Over what it would go into there is the name of that: two of them, one on the other, nobody could read.
    val name = animateFloatAsState(if (carried.over == null) 1f else 0f, Motion.Leave, label = "name")
    Box(
        Modifier
            .size(size)
            .graphicsLayer {
                translationX = carried.at.x
                translationY = carried.at.y
                scaleX = Motion.HELD
                scaleY = Motion.HELD
            },
    ) { OnHome { TileLook(carried.tile, entry, look, size, iconSize, carried.named, state, live, seen = remember(name) { { name.value } }) } }
}

/** The menu of an app in the list of all of them. */
@Composable
private fun ListedMenu(menu: Menu, state: HomeState, hands: Hands, screen: Size, added: () -> Unit, close: () -> Unit) {
    val entry = menu.app ?: return
    val add = Choice(stringResource(R.string.add_home), Glyph.Plus) {
        hands.addToHome(entry)
        added()
    }
    // Nothing of the private space goes on the Home, as in Android's own Home.
    MenuOf(menu, listOfNotNull(add.takeUnless { entry.secret }) + aboutApp(entry), state, hands, screen, floor = null, close = close)
}

/**
 * A tile that can be touched; while editing it trembles and has a button to take it away. It is [from] a page, from the
 * dock, or from the folder that is open, which gives [seen] for the names of its apps. On a page it is in its [cells] of
 * the screen, and goes to others when a widget needs these; one that is [framed] doesn't tremble, with only the frame
 * around it, and goes with that; and one that can have another size has an [arc] in that corner.
 */
@Composable
internal fun TileBox(
    tile: Tile,
    entry: AppEntry?,
    look: FolderLook?,
    language: String,
    corner: Modifier,
    size: DpSize,
    iconSize: Dp,
    names: Boolean,
    live: State<Live>,
    state: HomeState,
    hands: Hands,
    painter: PanePainter,
    from: Origin = Origin.Page,
    seen: (() -> Float)? = null,
    cells: Rect = Rect.Zero,
    framed: Boolean = false,
    arc: Grip? = null,
) {
    val inside = from is Origin.In
    if (!inside) Count.tile()
    val now by rememberUpdatedState(tile)
    val spot = remember { Placed() }
    // Of what plays, if it is a widget that shows it; and of the events.
    val sight = if (tile.widget?.playing()?.isNotEmpty() == true) rememberSight() else null
    val calendar = if (tile.widget?.agenda()?.isNotEmpty() == true) rememberAgenda() else null
    val touch = remember(hands, from, sight) { hands.on({ now }, from, sight) { if (inside) spot.whole else spot.bounds } }
    val push = rememberPush(if (tile.widget != null) Motion.WIDGET_GIVES else Motion.ICON_GIVES)
    val label = look?.said ?: entry?.said ?: tile.widget?.label(language).orEmpty()
    val dots = dotSaying(look?.apps ?: listOfNotNull(entry))
    // An icon gives way around its own middle, not around that of its cell, which has the name in it.
    val face = faceOf(tile, size, iconSize, names)
    val middle = if (tile.widget == null && names) (WIDGET_ROOM + face.height / 2) / size.height else 0.5f
    val wide = face.width / iconSize
    val tremble = if (state.editing && !framed) {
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
    val glide = rememberGlide(tile.id, cells, hands.frame, framed)
    val sizes = if (tile.widget != null) sizeActions(tile, hands.frame) else null
    val said = if (tile.widget != null) stringResource(R.string.size_said, tile.w, tile.h) else ""
    val told = sight?.told({ hands.press(it, sight) }) { hands.open(sight) } ?: tile.widget?.let { spec ->
        calendar?.let { shows -> agendaTold(spec, shows, { hands.room(now, spec, size) }, { hands.stand(now, spec) }, hands::open, { state.calendarless = true }) { state.dating = true } }
    }
    // Whether what plays, or the events, are all that it shows.
    val only = (sight != null || calendar != null) && tile.widget?.parts?.size == 1
    // What is under its icon when an app is held over it, or what its icon is by then, if it is a folder.
    val slab = remember(hands, tile.id) { hands.slab(tile.id) }
    val away = remember(hands, tile.id) { derivedStateOf { hands.unfold.folder == tile.id } }
    val icon = when {
        look != null -> Modifier.folded(slab, wide, away)
        entry != null && !inside -> Modifier.slab(slab, iconSize, painter, away, flat = from == Origin.Dock) { iconBox(spot.bounds, hands.grid.icon, hands.grid.room.takeIf { names }).topLeft }
        else -> Modifier
    }
    Box(
        corner
            .gliding(glide)
            .size(size)
            .onPlaced { spot.there = it }
            .semantics(mergeDescendants = true) {
                contentDescription = if (told == null) dots.said(label) else if (only) told.said() else "$label. ${told.said()}"
                role = Role.Button
                // A large folder opens at its corner, where none of its apps is, and what plays where none of its keys is: they have
                // actions of their own.
                onClick { touch.tap(if (tile.large || only) Offset.Zero else spot.bounds.run { Offset(width / 2, height / 2) }); true }
                onLongClick { touch.hold(Offset.Zero); true }
                if (look != null && look.opens.isNotEmpty()) {
                    customActions = look.apps.zip(look.opens) { app, words -> CustomAccessibilityAction(words) { hands.launch(app, null); true } }
                }
                if (sizes != null) customActions = told?.does?.invoke().orEmpty() + sizes()
                if (hands.frame.says(tile)) stateDescription = said
            }
            .saysDots(dots)
            .pointerInput(touch) {
                tileGestures({ state.editing }, touch) { at -> hands.under(now, at, this.size.toSize(), sight, push) }
            }
            .graphicsLayer {
                val carried = state.carried
                alpha = if (carried != null && carried.from == from && carried.tile.id == tile.id) 0f else 1f
                // A large widget turns less: its corners go as far as an icon's.
                rotationZ = (tremble?.value ?: 0f) * 1.5f / maxOf(tile.w, tile.h)
                val given = asMuch(push.scale, wide)
                if (given != 1f) {
                    scaleX = given
                    scaleY = given
                    transformOrigin = TransformOrigin(0.5f, middle)
                }
                stretch(glide.off)
            },
    ) {
        // The names of the dock are on its glass, as those in a folder are on the glass of that.
        TileLook(tile, entry, look, size, iconSize, names, state, live, icon, onGlass = inside || from == Origin.Dock, seen, framed, sight, calendar)
        if (arc != null && !framed) Arc(tile.roundIn(size.width.value - WIDGET_ROOM.value * 2, size.height.value - WIDGET_ROOM.value * 2), arc)
        // While a frame is up no tile has one: the dots of the frame were where the button of the one beside it is. It goes as the
        // frame comes, and is back as it goes. Of a widget with nothing behind it, on the corner of its box: there begins its first
        // letter.
        if (state.editing) {
            val scenery = scenery()
            val frame = hands.frame
            // How it stands, and whether a frame is up, are asked where the button is placed and in it: neither makes the tile again.
            val at = Modifier.offset {
                val nude = tile.widget?.let { spec -> state.stands.on(scenery)[tile.id]?.paned(spec.base) == false } == true
                minusOf(tile, size, iconSize, names, nude).run { IntOffset(x.roundToPx(), y.roundToPx()) }
            }
            MinusButton(look?.name ?: label, at, { (seen?.invoke() ?: 1f) * frame.buttons }, hidden = { state.sizing != null }) { hands.remove(tile, from) }
        }
    }
}

/** The icon of a folder, so many times as [wide] as that of an app, grows when an app is held over it; while the folder is open it is [away], up in the panel. */
private fun Modifier.folded(slab: Push, wide: Float, away: State<Boolean>): Modifier = this
    .graphicsLayer { alpha = if (away.value) 0f else 1f }
    .drawWithContent {
        val large = asMuch(slab.scale, wide)
        if (large == 1f) drawContent() else scale(large) { this@drawWithContent.drawContent() }
    }

@Composable
private fun TileLook(
    tile: Tile,
    entry: AppEntry?,
    look: FolderLook?,
    size: DpSize,
    iconSize: Dp,
    names: Boolean,
    state: HomeState,
    live: State<Live>,
    icon: Modifier = Modifier,
    onGlass: Boolean = false,
    seen: (() -> Float)? = null,
    framed: Boolean = false,
    sight: Sight? = null,
    calendar: State<Agenda?>? = null,
) {
    val spec = tile.widget
    when {
        spec != null -> {
            // Not in sight until the Home has said how it stands, a moment after it is made: without, it would change its
            // colours under the eyes. Then it comes: with no layer for all of it, which would cut the shadow of its pane.
            val stand = state.stands.on(scenery())[tile.id]
            val there = animateFloatAsState(if (stand == null) 0f else 1f, tween(Motion.STAND), label = "widget")
            val coming = Modifier.graphicsLayer {
                alpha = there.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            val place = Modifier.size(size).padding(WIDGET_ROOM)
            // As round as it is in the cells that it has, which are a different size only when it takes others.
            val round = spec.base.roundIn(size.width.value - WIDGET_ROOM.value * 2)
            Spacer(place.graphicsLayer { }.thread(round.dp, state.editing && !framed && stand?.paned(spec.base) == false))
            // In the finger that carries it, it has another sight of what plays, and of the events.
            val plays = sight ?: if (spec.playing().isNotEmpty()) rememberSight() else null
            val agenda = calendar ?: if (spec.agenda().isNotEmpty()) rememberAgenda() else null
            WidgetView(spec, live, place.then(coming), stand ?: Stand.before(spec.base, tile.panel), playing = plays, agenda = agenda, round = round)
        }
        tile.guest != null -> GuestLook(tile.guest, Modifier.size(size).padding(WIDGET_ROOM))
        entry != null || look != null -> {
            val lettering = LocalLettering.current
            Box(Modifier.size(size), if (names) Alignment.TopCenter else Alignment.Center) {
                val under = Modifier.width(size.width).padding(top = if (names) WIDGET_ROOM else 0.dp)
                if (look != null) {
                    Named(look.name, names, under, onGlass, glass = true, lettering = lettering) { Folded(tile, look, faceOf(tile, size, iconSize, names), iconSize, state, icon, onGlass) }
                } else if (entry != null) {
                    AppWithName(entry, iconSize, names, under, onGlass, icon, seen, lettering, dot = DotPlace.Home)
                }
            }
        }
    }
}

/** A closed folder, without the app that is being carried out of it, and with those that are just coming in. Only this is composed again for them. */
@Composable
private fun Folded(tile: Tile, look: FolderLook, size: DpSize, iconSize: Dp, state: HomeState, icon: Modifier, onGlass: Boolean) {
    val id = tile.id
    val out by remember(id) { derivedStateOf { state.carried?.takeIf { it.from == Origin.In(id) }?.tile?.app } }
    val arrival by remember(id) { derivedStateOf { state.arrival?.takeIf { it.folder == id } } }
    FolderIcon(remember(look, out) { look.apps.filter { it.key != out } }, size, iconSize, tile.large, icon, onGlass, arrival, dots = true) { if (state.arrival === it) state.arrival = null }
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
