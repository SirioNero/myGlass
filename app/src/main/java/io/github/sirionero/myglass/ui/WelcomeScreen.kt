package io.github.sirionero.myglass.ui

import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.glass.drawEdge
import io.github.sirionero.myglass.home.HomeSketch
import io.github.sirionero.myglass.home.activity
import io.github.sirionero.myglass.home.rememberSmall
import io.github.sirionero.myglass.home.sketchStands
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.system.GlassWallpaper
import io.github.sirionero.myglass.system.Phone
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.coverOf
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How long the way out waits, in milliseconds, for the Home under the page to be in the theme chosen, and for its card to be whole. */
private const val WAITS = 1_500L

/**
 * Whether the welcome sent the user to Android's own page of the Home, because Android had stopped asking: one Home of
 * ours or another, whichever comes back to the screen, goes on as after a yes once myGlass is the Home. For the whole of
 * the process, as the two Homes are.
 */
private var toChoose = false

/**
 * The welcome, the first time that myGlass opens, in the place of Aspetto: three Homes, the one that this phone has just
 * made, each in a theme; the way to make myGlass the Home of the phone; and "Not now". It is there for as long as
 * [Settings.welcome] says so ([io.github.sirionero.myglass.home.HomeState.over]), and it closes it however it goes.
 *
 * A theme is chosen when its Home rests in the middle, and the whole page dissolves into it. On the way out the Home in
 * the middle grows into the screen, where the real one is under it, the same.
 *
 * @param dark the phone is in dark mode, which says the order of the three, as it opens
 * @param front the screen of the Home, its page and what its widgets show
 * @param parting it is going, over a Home that is not covered any more, and it is still to be drawn until this is false
 * @param inSight said once the Home in the middle is there to see: the first picture of the first start waits for it
 */
@Composable
fun WelcomeScreen(settings: Settings, dark: Boolean, front: Front, parting: (Boolean) -> Unit, inSight: () -> Unit = {}) = CompositionLocalProvider(LocalUnder provides PageGround) {
    val context = LocalContext.current
    val app = context.myGlass
    val store = app.store
    val theme = LocalTheme.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val language = LocalConfiguration.current.locales[0].language
    HoldColours()

    // In the order of the phone's mode as the page opened: a phone that changes it moves nothing under the finger.
    val ids = remember { welcomeThemes(dark) }
    val themes = remember(settings.imported) { app.themes(settings) }
    val looks = remember(themes, settings.tunings, settings.icons, settings.iconInk) { ids.map { id -> settings.copy(follow = false, theme = id).current(themes, dark) } }
    val names = remember(looks, language) { looks.map { it.label(language) } }
    val opening = remember { welcomeFirst(ids, settings.themeId(dark)) }
    val pager = rememberPagerState(opening) { ids.size }
    val nowDark by rememberUpdatedState(dark)
    val inUse = settings.themeId(dark)

    // As Aspetto chooses: the theme, or the one of the day or of the night for who has the phone choose.
    fun choose(id: String) = store.change { old ->
        when {
            !old.follow -> old.copy(theme = id)
            nowDark -> old.copy(night = id)
            else -> old.copy(day = id)
        }
    }
    // The theme changes when its Home rests in the middle, and not under the finger.
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.drop(1).collect { choose(ids[it]) } }

    // The page of the theme before, dissolving into this one: its plane, and the colour of what is written on it.
    val last = remember { arrayOf(theme) }
    val before = remember(theme) { last[0] }
    SideEffect { last[0] = theme }
    val fade = remember(theme) { Animatable(if (before === theme) 0f else 1f) }
    LaunchedEffect(fade) { fade.animateTo(0f, tween(Motion.OVER)) }
    val ink = ColorProducer { lerp(theme.ink, before.ink, fade.value) }
    val soft = ColorProducer { lerp(theme.soft, before.soft, fade.value) }
    val edge = { lerp(theme.ink, before.ink, fade.value).copy(alpha = EDGE) }

    // Whether myGlass is the Home: read again each time it comes back to the screen.
    var looked by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        looked++
        onPauseOrDispose { }
    }
    val changed = LocalConfiguration.current
    val isHome = remember(looked, changed) { Phone.isHome(context) }

    val leaving = remember { Leaving(ids.size) }
    LaunchedEffect(leaving) {
        snapshotFlow { leaving.whole[opening] }.first { it }
        inSight()
    }
    var going by remember { mutableStateOf(false) }
    val shown by rememberUpdatedState(theme.look.id)

    fun leave() {
        if (going) return
        going = true
        scope.launch {
            // What is on its way to the middle is chosen there first, as when it rests.
            snapshotFlow { pager.isScrollInProgress }.first { !it }
            val middle = pager.settledPage
            val wanted = ids[middle]
            // One that came with a theme of its own, which the user didn't change here, keeps it.
            val keeps = store.settings.value.themeId(nowDark) !in ids && middle == opening
            if (!keeps) choose(wanted)
            val grows = !keeps && withTimeoutOrNull(WAITS) {
                snapshotFlow { shown == wanted && leaving.whole[middle] }.first { it }
            } != null
            parting(true)
            app.store.welcomed()
            val root = leaving.root
            val card = leaving.cards[middle]
            if (!grows || root == null || card == null || !root.isAttached || !card.isAttached) {
                parting(false)
                return@launch
            }
            leaving.from = root.localBoundingBoxOf(card, clipBounds = false)
            leaving.card = middle
            var under = false
            leaving.way.animateTo(1f, Motion.Settle) {
                if (!under && value >= Motion.HOME_UNDER) {
                    under = true
                    parting(false)
                }
            }
            if (!under) parting(false)
        }
    }

    var askedAt by remember { mutableLongStateOf(0L) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val after = SystemClock.uptimeMillis() - askedAt
        val granted = Phone.isHome(context)
        Log.i("myGlass", "Android answered about the Home in $after ms: ${if (granted) "yes" else "no"}")
        looked++
        when {
            granted -> leave()
            // Android didn't ask: it has had two no's, and was told not to ask again. Its own page asks.
            unasked(granted, after) -> {
                toChoose = true
                runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) }.onFailure { toChoose = false }
            }
        }
    }
    LaunchedEffect(isHome) {
        if (isHome && toChoose) {
            toChoose = false
            leave()
        }
    }
    fun askHome() {
        if (going) return
        askedAt = SystemClock.uptimeMillis()
        runCatching { ask.launch(Phone.askHome(context)) }
    }

    // Back: as "Start" where there is nothing more to do; or else what Android does, which is to leave the app, and the
    // welcome is there again the next time.
    val activity = context.activity()
    BackHandler(enabled = !going) { if (isHome) leave() else activity?.moveTaskToBack(true) }

    // What the cards drew is let go with them, and the icons they asked for as large as no Home has them.
    DisposableEffect(Unit) {
        onDispose {
            parting(false)
            app.spare()
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onPlaced { leaving.root = it }
            .drawBehind {
                val seen = fade.value
                if (seen > 0f) drawRect(before.plane.copy(alpha = 1f), alpha = seen)
            }
            .drawWithContent {
                leaving.painted = true
                drawContent()
                grow(leaving, edge())
            },
    ) {
        val width = maxWidth.value
        val height = maxHeight.value
        // The bars as they are when they are there, from the first frame. Before Android has told the page where they are,
        // or while one is hidden, the cards would be laid out larger, and each would draw a wallpaper of that size, left
        // on the graphics card once the right one comes: three of 4.3 MB in the emulator (memoria.md).
        val bars = LocalView.current.rootWindowInsets
        val status = with(density) { maxOf(WindowInsets.statusBars.getTop(this), bars?.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.statusBars())?.top ?: 0).toDp().value }
        val navigation = with(density) { maxOf(WindowInsets.navigationBars.getBottom(this), bars?.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.navigationBars())?.bottom ?: 0).toDp().value }
        val title = stringResource(R.string.welcome_title)
        val line = stringResource(R.string.welcome_line)
        val side = pageSide(PageGround)
        val measurer = rememberTextMeasurer(cacheSize = 8)
        val room = with(density) { (maxWidth - side * 2).roundToPx() }
        val highs = remember(title, line, names, room, density) {
            fun high(text: String, style: TextStyle, lines: Int = Int.MAX_VALUE) =
                with(density) { measurer.measure(text, style, maxLines = lines, constraints = Constraints(maxWidth = room.coerceAtLeast(0))).size.height.toDp().value }
            listOf(high(title, Type.Title), high(line, Type.Body), names.maxOf { high(it, Type.Head, 1) })
        }
        val at = remember(width, height, status, navigation, highs) { WelcomeLayout(width, height, status, navigation, highs[0], highs[1], highs[2]) }
        leaving.round = with(density) { at.round.dp.toPx() }

        // All but the Home that grows, which is gone in the first part of its way.
        val rest = Modifier.graphicsLayer {
            alpha = if (leaving.card >= 0) restSeen(leaving.way.value) else 1f
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
        Column(
            rest
                .fillMaxWidth()
                .height((height - at.buttons).dp)
                .then(if (at.scrolls) Modifier.fadeTop(0.dp, WelcomeLayout.FADES.dp) else Modifier)
                .verticalScroll(rememberScrollState(), enabled = at.scrolls),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height((status + WelcomeLayout.TITLE_TOP).dp))
            Words(title, Type.Title, ink, Modifier.semantics { heading() })
            Spacer(Modifier.height(WelcomeLayout.LINE_GAP.dp))
            Words(line, Type.Body, soft)
            Spacer(Modifier.height((at.cardTop - status - WelcomeLayout.TITLE_TOP - highs[0] - WelcomeLayout.LINE_GAP - highs[1]).dp))
            HorizontalPager(
                pager,
                Modifier.fillMaxWidth().height(at.high.dp).selectableGroup(),
                contentPadding = PaddingValues(horizontal = ((width - at.wide) / 2).dp),
                pageSize = PageSize.Fixed(at.wide.dp),
                // All three are there, each with its wallpaper, from the first frame: the third too, which is not seen.
                beyondViewportPageCount = ids.size - 1,
                pageSpacing = at.spacing.dp,
                userScrollEnabled = !going,
                key = { ids[it] },
            ) { index ->
                WelcomeCard(
                    looks[index],
                    index,
                    stringResource(R.string.welcome_card, names[index], index + 1, ids.size),
                    chosen = ids[index] == inUse,
                    settings,
                    front,
                    at,
                    pager,
                    leaving,
                    edge,
                    enabled = !going,
                ) {
                    // One beside comes to the middle, and is chosen when it rests there; the one in the middle is chosen at once.
                    if (index != pager.currentPage) scope.launch { pager.animateScrollToPage(index) } else choose(ids[index])
                }
            }
            Spacer(Modifier.height(WelcomeLayout.NAME_GAP.dp))
            Box(Modifier.fillMaxWidth().height(highs[2].dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                names.forEachIndexed { index, name ->
                    BasicText(
                        name,
                        Modifier.graphicsLayer { alpha = nameSeen(pager.currentPage - index + pager.currentPageOffsetFraction) },
                        Type.Head,
                        maxLines = 1,
                        color = ink,
                    )
                }
            }
            Spacer(Modifier.height((at.scrolled - at.cardTop - at.high - WelcomeLayout.NAME_GAP - highs[2]).dp))
        }
        Column(
            rest.align(Alignment.BottomCenter).padding(bottom = (WelcomeLayout.BOTTOM + navigation).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(WelcomeLayout.LATER_GAP.dp),
        ) {
            val whole = stringResource(R.string.welcome_home)
            val short = stringResource(R.string.welcome_home_short)
            val start = stringResource(R.string.welcome_start)
            val home = homeButton(at.wide, width - side.value * 2, pillWide(whole).value, pillWide(short).value)
            val word = when {
                isHome -> start
                home.whole -> whole
                else -> short
            }
            val wide = if (isHome) buttonWide(at.wide, width - side.value * 2, pillWide(start).value) else home.wide
            PillButton(word, Modifier.width(wide.dp), main = true) { if (isHome) leave() else askHome() }
            // Where there is nothing else to do, its place stays empty: what is over it doesn't move.
            if (isHome) Spacer(Modifier.height(ButtonHeight)) else PillButton(stringResource(R.string.welcome_later)) { leave() }
        }
    }
}

/** What the edge of a card has of the ink of the page. */
private const val EDGE = 0.18f

/** Centred, and in a colour that is read as it is drawn: while the page dissolves into another theme nothing is composed again. */
@Composable
private fun Words(text: String, style: TextStyle, colour: ColorProducer, modifier: Modifier = Modifier) = BasicText(
    text,
    modifier.fillMaxWidth().padding(horizontal = pageSide(PageGround)),
    style.copy(textAlign = TextAlign.Center),
    color = colour,
)

/**
 * The way out, which only the Home in the middle takes: what each card drew, where each is, and how far the one that
 * grows has gone from where it was ([from]) to the whole screen. Nothing of it is composed: it is read as it is drawn.
 */
@Stable
private class Leaving(count: Int) {
    val drawn = arrayOfNulls<GraphicsLayer>(count)
    val cards = arrayOfNulls<LayoutCoordinates>(count)
    var root: LayoutCoordinates? = null

    /** Whether each card has all of itself to show: its wallpaper, its icons, how its widgets stand. */
    val whole = mutableStateListOf(*Array(count) { false })
    var round = 0f
    var from = Rect.Zero

    /** Whether the page has been drawn: a card that is whole before has nothing to come into sight from. */
    var painted = false

    /** The card that grows, or -1 while none does. */
    var card by mutableIntStateOf(-1)
    val way = Animatable(0f)
}

/** The card that grows, on its way from its place to the whole screen, with its corners from those of a phone to none. */
private fun ContentDrawScope.grow(leaving: Leaving, edge: Color) {
    val card = leaving.card
    if (card < 0) return
    val layer = leaving.drawn[card] ?: return
    val from = leaving.from
    if (from.width <= 0f) return
    val way = leaving.way.value
    val now = grown(from, Rect(Offset.Zero, size), way)
    val outline = Squircle(grownRound(leaving.round, way).toDp()).createOutline(now.size, layoutDirection, this)
    translate(now.left, now.top) {
        clipPath(Path().apply { addOutline(outline) }) {
            scale(now.width / from.width, now.height / from.height, Offset.Zero) { drawLayer(layer) }
        }
        drawOutline(outline, edge.copy(alpha = edge.alpha * restSeen(way)), style = Stroke(1.dp.toPx()))
    }
}

/**
 * One of the three: the Home of this phone in [look], as small as the card, on the wallpaper of that theme read as small,
 * with its widgets as they would stand there. It comes into sight when all of it is there. While its Home grows into the
 * screen it only says what it draws, which is drawn there.
 */
@Composable
private fun WelcomeCard(
    look: GlassTheme,
    index: Int,
    said: String,
    chosen: Boolean,
    settings: Settings,
    front: Front,
    at: WelcomeLayout,
    pager: PagerState,
    leaving: Leaving,
    edge: () -> Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val app = LocalContext.current.myGlass
    val small = rememberSmall(settings, front.screen, at.wide.dp, look)
    val back = small.backdrop
    // The theme as the Home has it there, as Root makes it for the Home.
    val drawn = remember(look, back, settings.photos[look.id], settings.tunings[look.id]) {
        back?.let { Theme(settings.readable(look, it.lights), if (settings.photos[look.id] != null) it.light else null, it.gleams, settings.clear(look.id), settings.frost(look.id), app.themes(settings).coverOf(look), it.lights.start) }
    }
    val stands = sketchStands(small, settings, front.page, drawn, front.live)
    var drawnWhole by remember { mutableStateOf(false) }
    val ready = drawnWhole && stands != null
    val seen = remember { Animatable(0f) }
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        leaving.whole[index] = true
        // The first picture of the first start waits for the one in the middle: that one, and those whole with it, are there in it.
        if (leaving.painted) seen.animateTo(1f, tween(Motion.OVER)) else seen.snapTo(1f)
    }
    val layer = rememberGraphicsLayer()
    SideEffect { leaving.drawn[index] = layer }
    val round = at.round.dp
    val rounding = with(LocalDensity.current) { round.toPx() }
    Box(
        Modifier
            .size(at.wide.dp, at.high.dp)
            .onPlaced { leaving.cards[index] = it }
            .graphicsLayer {
                val scale = sideScale(pager.currentPage - index + pager.currentPageOffsetFraction)
                scaleX = scale
                scaleY = scale
                // Thing by thing, and not a picture of the card as it comes.
                alpha = seen.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawWithContent {
                drawContent()
                if (leaving.card != index) drawEdge(round, edge(), 1.dp)
            }
            // Cut to its rectangle, which costs nothing: its wallpaper has the shape of a phone already (HomeSketch).
            .clipToBounds()
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                if (leaving.card != index) drawLayer(layer)
            }
            .selectable(chosen, interactionSource = null, indication = null, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = said },
    ) {
        if (drawn != null) {
            CompositionLocalProvider(LocalTheme provides drawn) {
                // The one that grows has no corners of its own: it has those of its way (grow), from those of a phone to none.
                HomeSketch(
                    small,
                    settings,
                    front.page,
                    stands.orEmpty(),
                    front.live,
                    { settings.iconSize },
                    Modifier.clearAndSetSemantics { },
                    written = true,
                    framed = false,
                    corners = { if (leaving.card == index) 0f else rounding },
                ) { drawnWhole = true }
            }
        }
    }
}

/** As Aspetto does: while the themes are tried here, Android is told no colours; it gets those that the user stopped at. */
@Composable
private fun HoldColours() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        var holding = false
        fun hold(now: Boolean) {
            if (holding != now) GlassWallpaper.choosing(now)
            holding = now
        }
        val watcher = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) hold(true)
            if (event == Lifecycle.Event.ON_STOP && !Phone.asked(context)) hold(false)
        }
        lifecycle.addObserver(watcher)
        onDispose {
            lifecycle.removeObserver(watcher)
            hold(false)
        }
    }
}
