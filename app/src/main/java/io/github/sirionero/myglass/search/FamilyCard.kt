package io.github.sirionero.myglass.search

import android.animation.ValueAnimator
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.RoundedCorner
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.LocalLight
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.glass.rememberPanePainter
import io.github.sirionero.myglass.home.HomeState
import io.github.sirionero.myglass.home.Veil
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.ui.EvenRows
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.Keeps
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.LocalUnder
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.OnHome
import io.github.sirionero.myglass.ui.OverHome
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.Under
import io.github.sirionero.myglass.ui.along
import io.github.sirionero.myglass.ui.fadingOut
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.reaches
import io.github.sirionero.myglass.ui.readable
import io.github.sirionero.myglass.ui.squircle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// The card as the drawing has it (design-0.9, point 5): where it is, and how large what is in it.
private val SIDE = 12.6.dp
private val OVER_BAR = 12.dp
private val UNDER_STATUS = 24.dp
private val MOST_WIDE = 480.dp
private val PAD_TOP = 28.dp
private val PAD_SIDE = 24.dp
private val PAD_BOTTOM = 12.dp
private val SIGN_ONE = 72.dp
private val SIGN_MORE = 56.dp

// Each sign over the one before it by so much, as the row at the top of the page has them, with a ring of nothing between them.
private val SIGN_OVER_ONE = 12.dp
private val SIGN_OVER_MORE = 10.dp
private val SIGN_RING = 3.dp

/** Where there is more to read under what is in sight, it fades into the yes and the no over this much. */
private val FADE = 24.dp
private val CHIP_HIGH = 32.dp
private val CHIP_ICON = 20.dp
private val CHIP_ROUND = 5.dp
private val ROW_HIGH = 56.dp
private val ROW_ICON = 40.dp
private val BUTTON_HIGH = 48.dp

// And the row at the top of the page of the search, which opens it again.
private val ROW_SIGN = 32.dp
private val ROW_OVER = 10.dp
private val ROW_RING = 2.dp

/** How far a finger pulls the card down for it to go when it lets go, as a part of the way it comes. */
private const val PULLED_AWAY = 0.2f

/**
 * How the card is on this screen: how much of it there is ([open]), which the veil, the Home that goes back and the card read
 * where they draw, and the two signs that meet ([signs]). Each MainActivity has its own; what the card is about is the
 * [Family]'s.
 */
@Stable
internal class KinCard(private val far: Float) {
    private val coming = Animatable(0f)
    private val meeting = Animatable(0f)

    /** How far a finger has pulled it down, in pixels: the card follows it, and there is that much less of it. */
    var pulled by mutableFloatStateOf(0f)

    /** Where it is laid out, before it is moved: its glass is drawn there. */
    internal var at by mutableStateOf(Rect.Zero)

    /** In the debug, stopped at [frozen] from when it comes until it goes: then it goes as always, and the Home comes back. */
    private var held by mutableStateOf(false)

    /** From 0, gone, to 1: the same steps as the search that opens has, with its spring. */
    val open: Float get() = frozen?.takeIf { held }?.let { along(Motion.SearchSettle, it) } ?: (coming.value - pulled / far).coerceIn(0f, 1f)

    /** How far under its place it is, in pixels. */
    val down: Float get() = (1f - open) * far

    /** From 0, each sign far from where it ends, to 1, where they touch. */
    val signs: Float get() = frozen?.takeIf { held }?.let { along(Motion.Arrive, it - Motion.FOUND_SIGNS) } ?: meeting.value

    /** The card comes, and the signs meet; the phone ticks when they touch, by the time, and with "Remove animations" all is there at once. */
    suspend fun come(still: Boolean, tick: () -> Unit) = coroutineScope {
        pulled = 0f
        held = frozen != null
        if (still || held) {
            coming.snapTo(1f)
            meeting.snapTo(1f)
            return@coroutineScope
        }
        coming.snapTo(0f)
        meeting.snapTo(0f)
        launch { coming.animateTo(1f, Motion.SearchSettle) }
        launch {
            delay(Motion.FOUND_SIGNS)
            meeting.animateTo(1f, Motion.Arrive)
        }
        launch {
            delay(Motion.FOUND_SIGNS + TOUCH)
            tick()
        }
    }

    /** It goes back down, from where a finger has it and at the [speed] that the finger had, in pixels a second. */
    suspend fun go(speed: Float = 0f) {
        val from = open
        coming.snapTo(from)
        held = false
        pulled = 0f
        coming.animateTo(0f, Motion.Settle, initialVelocity = -speed / far)
    }

    /** A finger let it go near its place: it goes back there. */
    suspend fun stay(speed: Float) {
        val from = open
        pulled = 0f
        coming.snapTo(from)
        coming.animateTo(1f, Motion.Settle, initialVelocity = -speed / far)
    }

    companion object {
        /** When the signs touch, after they set off: known before, from their spring. */
        private val TOUCH = reaches(Motion.Arrive)

        /** In the debug, the millisecond of its way that the card is stopped at, for a picture; null while it moves. */
        var frozen by mutableStateOf<Long?>(null)
    }
}

@Composable
internal fun rememberKinCard(): KinCard {
    val far = with(LocalDensity.current) { Motion.FoundFrom.toPx() }
    return remember(far) { KinCard(far) }
}

/** What the Home is for the card, from the Home: it may come where nothing is open on it ([bare]). */
@Composable
internal fun FamilyOverHome(kin: KinCard, state: HomeState, settings: Settings, apps: List<AppEntry>, way: LayoutDirection, bare: () -> Boolean) {
    val context = LocalContext.current
    // Who has just met myGlass is not asked more in this life of the process.
    LaunchedEffect(settings.welcome) { if (settings.welcome) Family.welcomed = true }
    var family by remember { mutableStateOf(Family.there) }
    LaunchedEffect(context) {
        // Not while the Home is drawn for the first time: the family has the search with it, which the Home makes only after that.
        if (family == null) delay(Motion.FOUND_STILL)
        family = Family.of(context)
    }
    val found = family ?: return
    FamilyWatch(found, state, apps, bare)
    val about = found.card ?: return
    FamilyCard(found, kin, state, about, apps, way)
}

/**
 * When the card comes: on the Home that is in front again, still for [Motion.FOUND_STILL] without a touch, with nothing open,
 * never in the life of the process in which the welcome was; once for each app (see [toAsk]). Whatever was installed or taken
 * away meanwhile is looked at when the Home is back, and when the list of the apps changes, which is a moment for it as well.
 */
@Composable
private fun FamilyWatch(family: Family, state: HomeState, apps: List<AppEntry>, bare: () -> Boolean) {
    var back by remember { mutableStateOf(true) }
    LifecycleStartEffect(family) {
        back = true
        family.look(always = false)
        onStopOrDispose { }
    }
    // An app that comes while the Home is in front is a moment too: as when the Home comes back after the app that installed it.
    LaunchedEffect(apps) {
        back = true
        family.look(always = false)
    }
    val window = LocalWindowInfo.current
    var resumed by remember { mutableStateOf(false) }
    LifecycleResumeEffect(family) {
        resumed = true
        onPauseOrDispose { resumed = false }
    }
    val quiet by rememberUpdatedState(bare)
    LaunchedEffect(family) {
        snapshotFlow {
            HomeNow(
                front = resumed && window.isWindowFocused,
                bare = quiet() && family.card == null,
                welcomed = Family.welcomed,
                back = back,
            ).mayCome()
        }.collectLatest { may ->
            if (!may) return@collectLatest
            // From when the Home is bare and in front; and a touch begins the count again.
            val since = SystemClock.uptimeMillis()
            while (true) {
                val left = Motion.FOUND_STILL - (SystemClock.uptimeMillis() - maxOf(since, state.touched))
                if (left <= 0) break
                delay(left)
            }
            family.show(family.toAsk())
            back = false
        }
    }
}

/**
 * The card: one pane, the glass of the pane of what is found, over a veil and a Home that goes back as for the search, coming up
 * from below. Back, the Home button, a touch on the veil, "Not now" and a finger that pulls it down take it away; the yes turns
 * on what it is about, says so for a moment, and goes.
 */
@Composable
private fun FamilyCard(family: Family, kin: KinCard, state: HomeState, about: List<KinApp>, apps: List<AppEntry>, way: LayoutDirection) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var leaving by remember { mutableStateOf(false) }
    val leave by rememberUpdatedState<(Float) -> Unit> { speed ->
        if (!leaving) {
            leaving = true
            scope.launch {
                kin.go(speed)
                family.leave()
            }
        }
    }
    LaunchedEffect(about) {
        leaving = false
        // Only where it is seen: the other MainActivity may have it too, behind.
        kin.come(still = !ValueAnimator.areAnimatorsEnabled()) { if (view.hasWindowFocus()) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    }
    LaunchedEffect(family.added) {
        if (family.added && KinCard.frozen == null) {
            delay(Motion.FOUND_DONE)
            leave(0f)
        }
    }
    BackHandler(!leaving) { leave(0f) }
    LaunchedEffect(state) { snapshotFlow { state.homePresses }.drop(1).collect { leave(0f) } }

    // Under it, the veil of the search, as much as there is of the card; a touch on it is a no, and nothing under it is touched.
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown().consume()
                if (waitForUpOrCancellation()?.also { it.consume() } != null) leave(0f)
            }
        },
    ) { OnHome { Veil { kin.open } } }
    // How round it is, once: the glass and what is cut of what scrolls in it have the same corners.
    val round = rememberCardRound()
    OverHome { CardGlass(kin, round) }
    val density = LocalDensity.current
    val flick = with(density) { Motion.Flick.toPx() }
    val far = with(density) { Motion.FoundFrom.toPx() }
    val pull = remember(kin) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Up while it is pulled: the card goes back first, and only then what is in it scrolls.
                if (source != NestedScrollSource.UserInput || kin.pulled <= 0f || available.y >= 0f) return Offset.Zero
                val used = maxOf(available.y, -kin.pulled)
                kin.pulled += used
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f || leaving) return Offset.Zero
                kin.pulled += available.y
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (kin.pulled <= 0f) return Velocity.Zero
                if (available.y > flick || kin.pulled > PULLED_AWAY * far) leave(available.y) else scope.launch { kin.stay(available.y) }
                return available
            }
        }
    }
    CardPlace(kin) {
        OnCard(way) {
            CardContent(family, kin, about, apps, Modifier.nestedScroll(pull), round, done = family.added, add = { if (!leaving && !family.added) family.yes() }) { leave(0f) }
        }
    }
}

/** What is on the card: in the way that the language reads, on glass, and in the colours of the theme, as it covers the Home. */
@Composable
private fun OnCard(way: LayoutDirection, content: @Composable () -> Unit) = OverHome {
    CompositionLocalProvider(LocalLayoutDirection provides way, LocalUnder provides Under.Glass, content = content)
}

/**
 * How round the corners of the card are ([cardRound]): as those of the screen, by its corner at the bottom left, looked at once.
 * The pane of the results stays as round as it is ([ROUND]), and less than the card never is.
 */
@Composable
private fun rememberCardRound(): Dp {
    val view = LocalView.current
    val density = LocalDensity.current
    return remember(view, density) {
        val corner = view.rootWindowInsets?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT) ?: view.display?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)
        cardRound(corner?.radius?.let { with(density) { it.toDp().value } }, SIDE.value, ROUND.value).dp
    }
}

/**
 * The glass of the card: drawn where the card is at each frame, in the same way as the field of the search, and only while there
 * is some of it, with corners so [round]. No pane of its own is laid out, nor moved, nor made.
 */
@Composable
private fun CardGlass(kin: KinCard, round: Dp) {
    val backdrop = LocalBackdrop.current
    val light = LocalLight.current
    val painter = rememberPanePainter()
    val theme = LocalTheme.current
    val glass = theme.look.glass
    val pane = readable(Pane.Card.copy(radius = round))
    val ground = theme.floating
    Canvas(Modifier.fillMaxSize()) {
        val at = kin.at
        if (kin.open <= 0f || at.width < 1f) return@Canvas
        val top = Offset(at.left, at.top + kin.down)
        if (backdrop == null) {
            drawRoundRect(ground, top, at.size, CornerRadius(round.toPx()))
        } else {
            drawIntoCanvas { painter.draw(it.nativeCanvas, this, backdrop, glass, light.value, pane, top, top, at.size) }
        }
    }
}

/** Where the card is: at the bottom, over the bar of the navigation; as high as what is in it, and never higher than the screen. */
@Composable
private fun CardPlace(kin: KinCard, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val status = WindowInsets.statusBars.getTop(density)
    val bar = WindowInsets.navigationBars.getBottom(density)
    Layout(content, Modifier.fillMaxSize()) { all, constraints ->
        val side = SIDE.roundToPx()
        val below = bar + OVER_BAR.roundToPx()
        val above = status + UNDER_STATUS.roundToPx()
        val wide = minOf(constraints.maxWidth - side * 2, MOST_WIDE.roundToPx()).coerceAtLeast(0)
        val high = (constraints.maxHeight - below - above).coerceAtLeast(0)
        val card = all.first().measure(Constraints(wide, wide, 0, high))
        val x = (constraints.maxWidth - wide) / 2
        val y = constraints.maxHeight - below - card.height
        kin.at = Rect(Offset(x.toFloat(), y.toFloat()), Size(wide.toFloat(), card.height.toFloat()))
        layout(constraints.maxWidth, constraints.maxHeight) { card.placeWithLayer(x, y) { translationY = kin.down } }
    }
}

/**
 * What is in the card, from the top: the signs, the title, what it does, the services or the apps, whose the sign-ins are, and the yes
 * and the no. All but those two scrolls, where it is higher than the screen, as with three apps and the letters at 200%: the yes and
 * the no stay in sight at the bottom, and what scrolls fades into them while there is more of it under them. What scrolls is cut by
 * the corners of the card, which are so [round].
 */
@Composable
private fun CardContent(family: Family, kin: KinCard?, about: List<KinApp>, apps: List<AppEntry>, modifier: Modifier, round: Dp, done: Boolean, add: () -> Unit, no: () -> Unit) {
    val theme = LocalTheme.current
    val context = LocalContext.current
    val title = title(about)
    val scroll = rememberScrollState()
    val fade = with(LocalDensity.current) { FADE.toPx() }
    Column(
        modifier
            .fillMaxWidth()
            .clip(squircle(round))
            .semantics {
                paneTitle = title
                isTraversalGroup = true
                traversalIndex = -1f
            },
    ) {
        CardText(family, kin, about, apps, context.packageName, title, Modifier.weight(1f, fill = false).drawWithContent { fadingOut(0f, if (scroll.canScrollForward) fade else 0f) }.verticalScroll(scroll))
        // Where they are, whatever scrolls over them. Nothing in them scrolls, but a finger that pulls them down pulls the card, as
        // it does on the rest of it.
        Column(Modifier.fillMaxWidth().scrollable(rememberScrollableState { 0f }, Orientation.Vertical).padding(start = PAD_SIDE, end = PAD_SIDE, bottom = PAD_BOTTOM)) {
            Spacer(Modifier.height(20.dp))
            AddButton(done, add)
            Spacer(Modifier.height(4.dp))
            Box(
                Modifier.fillMaxWidth().height(BUTTON_HIGH).press(onClick = no),
                Alignment.Center,
            ) { Say(stringResource(R.string.not_now), Type.Body.copy(fontWeight = FontWeight.Medium), theme.ink, lines = 1) }
        }
    }
}

/** What there is to read on the card, over its yes and its no, with its [title]: what [CardContent] says. */
@Composable
private fun CardText(family: Family, kin: KinCard?, about: List<KinApp>, apps: List<AppEntry>, self: String, title: String, modifier: Modifier) {
    val theme = LocalTheme.current
    val one = about.singleOrNull()
    Column(modifier.fillMaxWidth().padding(start = PAD_SIDE, top = PAD_TOP, end = PAD_SIDE), horizontalAlignment = Alignment.CenterHorizontally) {
        Signs(kin, about, apps, self)
        Spacer(Modifier.height(20.dp))
        Say(title, Type.Section, theme.ink, Modifier.semantics { heading() }, align = TextAlign.Center)
        if (one != null) {
            Spacer(Modifier.height(6.dp))
            Say(said(one), Even.Body, theme.soft, align = TextAlign.Center)
            if (one.kin == Kin.Car && family.services.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                // In rows as full as each other: two and two, and not three and one alone.
                EvenRows(Modifier.fillMaxWidth(), centre = true) { for (service in family.services) Service(family, service, apps) }
            }
        } else {
            Spacer(Modifier.height(14.dp))
            for (app in about) KinRow(app, apps)
        }
        Spacer(Modifier.height(16.dp))
        // Before the yes, how myCar does it: it reads the web page of each service, which their rules don't provide for.
        val car = about.firstOrNull { it.kin == Kin.Car }
        val stays = when {
            one != null && car != null -> stringResource(R.string.found_private_car, one.label)
            one != null -> stringResource(R.string.found_private_one, one.label)
            car != null -> stringResource(R.string.found_private_more_car, car.label)
            else -> stringResource(R.string.found_private_more)
        }
        Say(stays, Even.Small, theme.soft, align = TextAlign.Center)
    }
}

/**
 * The letters of the lines in the middle of the card, which break so that their lines are as long as can be, as the title of "Now
 * playing" does: where they broke as far as they could, a word or two were alone on the last one.
 */
private object Even {
    val Body = Type.Body.copy(lineBreak = LineBreak.Heading)
    val Small = Type.Small.copy(lineBreak = LineBreak.Heading)
}

/** "Found myCar", "Found myCar and Xonos", "Found myCar, Plancia and Xonos". */
@Composable
private fun title(about: List<KinApp>): String = stringResource(R.string.found_title, named(about.map { it.label }, stringResource(R.string.found_and)))

/** What the search gets from the one app found. */
@Composable
private fun said(app: KinApp): String = when (app.kin) {
    Kin.Car -> stringResource(R.string.found_car, app.label)
    Kin.House -> stringResource(R.string.found_house)
    Kin.Music -> stringResource(R.string.found_music, app.label)
}

/** And from each of more than one. */
@Composable
private fun saidShort(app: KinApp): String = when (app.kin) {
    Kin.Car -> stringResource(R.string.found_car_short)
    Kin.House -> stringResource(R.string.found_house_short)
    Kin.Music -> stringResource(R.string.found_music_short)
}

/**
 * myGlass and the apps found, each app over the one before it, as the row at the top of the page has them: two large ones for one
 * app, and smaller ones in a row for more. They set off from far apart, myGlass from the start and the apps from the end, and meet
 * where they are, one over the other already. Between one and the one over it there is a ring of nothing: the one under is cut by
 * the shape of the one over, [SIGN_RING] larger, and there the glass of the card is seen, and not a colour. Only a picture: a screen
 * reader has the title.
 */
@Composable
private fun Signs(kin: KinCard?, about: List<KinApp>, apps: List<AppEntry>, self: String) {
    val size = if (about.size == 1) SIGN_ONE else SIGN_MORE
    val step = size - if (about.size == 1) SIGN_OVER_ONE else SIGN_OVER_MORE
    val density = LocalDensity.current
    val apart = with(density) { Motion.FoundApart.toPx() }
    val way = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val shape = Shaped.shape(LocalContext.current, LocalTheme.current.look.icons)
    val signs = listOf(apps.own(self) to "myGlass") + about.map { apps.own(it.kin.app) to it.label }
    // What cuts each one where the next one is over it: an icon as the theme cuts it, a letter as its tile; the last, nothing.
    val letters = signs.map { it.first == null }
    val cuts = remember(letters, shape, size, density) {
        with(density) { List(letters.size) { at -> letters.getOrNull(at + 1)?.let { letter -> outline(if (letter) null else shape, size.toPx(), SIGN_RING.toPx()) } } }
    }

    // How far from where it ends the one at [at] is at this moment, towards the end of the line: myGlass towards its start.
    fun away(at: Int): Float = (1f - (kin?.signs ?: 1f)) * apart * if (at == 0) -1f else 1f
    Box(Modifier.clearAndSetSemantics { }.width(size + step * (signs.size - 1)).height(size)) {
        for ((at, sign) in signs.withIndex()) {
            val cut = cuts[at]
            Sign(
                sign.first,
                sign.second,
                size,
                Modifier
                    .graphicsLayer {
                        translationX = way * (step.toPx() * at + away(at))
                        if (cut != null) compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        drawContent()
                        if (cut != null) translate(way * (step.toPx() + away(at + 1) - away(at))) { drawPath(cut, Color.Black, blendMode = BlendMode.Clear) }
                    },
            )
        }
    }
}

/** The outline of a sign [side] wide, [ring] larger all round: of an icon as the theme cuts it ([shape]), or else of the tile of a letter. */
private fun outline(shape: IconShape?, side: Float, ring: Float): Path = Path().apply {
    if (shape == null) {
        addRoundRect(RoundRect(-ring, -ring, side + ring, side + ring, CornerRadius(side * LETTER_ROUND + ring)))
    } else {
        val points = shape.points(side, -ring)
        moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
        close()
    }
}

/** How round the tile of a letter is, in parts of its side. */
private const val LETTER_ROUND = 0.24f

/** The app of this profile with that package, as the list of the apps has it. */
private fun List<AppEntry>.own(app: String): AppEntry? = firstOrNull { it.component.packageName == app && it.user == android.os.Process.myUserHandle() && !it.secret }

/** An app as the theme draws its icon; one that the list doesn't have, as the Preview invents them, by the first letter of its name. */
@Composable
private fun Sign(app: AppEntry?, label: String, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    if (app != null) return AppIcon(app, size, modifier, flat = true)
    val theme = LocalTheme.current
    Box(modifier.size(size).clip(RoundedCornerShape(size * LETTER_ROUND)).background(theme.hint), Alignment.Center) {
        Say(label.take(1).uppercase(), Type.Section, theme.ink, lines = 1)
    }
}

/** A service of myCar: the icon of its app where the phone has it, or the one myCar has, or its first letter; and its name. */
@Composable
private fun Service(family: Family, service: CarService, apps: List<AppEntry>) {
    val theme = LocalTheme.current
    val side = with(LocalDensity.current) { CHIP_ICON.roundToPx() }
    // The letter is as large as the icon that comes in its place, which doesn't grow with the letters of the phone: at 200% one of
    // 24 sp went down, and the tile cut it in half. The name beside it grows, and it is what TalkBack reads.
    val letter = with(LocalDensity.current) { 12.dp.toSp() }
    val own = service.app?.let { apps.own(it) }
    val icon by produceState<ImageBitmap?>(null, service, side, own == null) {
        value = if (own != null) null else withContext(Dispatchers.IO) { family.icon(service, side)?.held(Keeps.Icons)?.asImageBitmap() }
    }
    val tint = doorTint()
    // As high as it has to be for its name, and 32 dp at the least: at 200% it has room.
    Row(
        Modifier.heightIn(min = CHIP_HIGH).clip(CircleShape).background(theme.hint).padding(start = 6.dp, top = 4.dp, end = 12.dp, bottom = 4.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        val shape = RoundedCornerShape(CHIP_ROUND)
        val drawn = icon
        val mark = serviceMark(own != null, drawn != null)
        Box(Modifier.size(CHIP_ICON).clip(shape).background(if (mark == ServiceMark.Letter) theme.hint else Color.Transparent).clearAndSetSemantics { }, Alignment.Center) {
            when (mark) {
                ServiceMark.App -> own?.let { AppIcon(it, CHIP_ICON, flat = true) }
                ServiceMark.Door -> drawn?.let {
                    Canvas(Modifier.fillMaxSize()) { drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt()), colorFilter = tint, filterQuality = FilterQuality.Medium) }
                }
                ServiceMark.Letter -> Say(service.name.take(1).uppercase(), Type.Label.copy(fontSize = letter), theme.ink, lines = 1)
            }
        }
        Say(service.name, Type.Small.copy(fontWeight = FontWeight.Medium), theme.ink, lines = 1)
    }
}

/**
 * Where the icons are of glass, as with Carta, what the door of myCar gives of a service in grey, as the drawings of the theme are
 * beside it, and not in colour; elsewhere as it is.
 */
@Composable
internal fun doorTint(): ColorFilter? = if (LocalTheme.current.look.icons == IconLook.Glass) Grey else null

private val Grey by lazy { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }

/** One of more apps found: its icon, its name and what it gives. */
@Composable
private fun KinRow(app: KinApp, apps: List<AppEntry>) {
    val theme = LocalTheme.current
    Row(Modifier.fillMaxWidth().heightIn(min = ROW_HIGH).padding(vertical = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Box(Modifier.clearAndSetSemantics { }) { Sign(apps.own(app.kin.app), app.label, ROW_ICON) }
        Column(Modifier.weight(1f)) {
            Say(app.label, Type.Body.copy(fontWeight = FontWeight.Medium), theme.ink)
            Say(saidShort(app), Even.Small, theme.soft)
        }
    }
}

/** The yes, in the accent of the theme, as wide as the card; once said, it says that it is done. */
@Composable
private fun AddButton(done: Boolean, add: () -> Unit) {
    val theme = LocalTheme.current
    Row(
        Modifier.fillMaxWidth().height(BUTTON_HIGH).clip(CircleShape).background(theme.main).press(enabled = !done, onClick = add),
        Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        if (done) GlyphIcon(Glyph.Check, theme.onMain, size = 20.dp)
        Say(stringResource(if (done) R.string.found_done else R.string.found_add), Type.Head, theme.onMain, lines = 1)
    }
}

/**
 * The row at the top of the page of the search, while one of the family is there and not added: their icons one over the other,
 * who they are and that they can answer; a touch opens the card about them again. Where myCar is there without its door, the
 * page says that this version of it doesn't answer, and nothing else does.
 */
@Composable
internal fun FamilyRow() {
    val context = LocalContext.current
    val family = remember(context) { Family.of(context) }
    LaunchedEffect(family) { family.look() }
    val all by family.apps.collectAsState()
    val about = toAdd(all)
    val theme = LocalTheme.current
    if (about.isEmpty()) {
        val older = toUpdate(all) ?: return
        Say(stringResource(R.string.found_update, older.label), Type.Small, theme.soft, Modifier.fillMaxWidth().padding(bottom = 8.dp))
        return
    }
    val installed by context.myGlass.apps.all.collectAsState()
    val title = title(about)
    val under = stringResource(if (about.size == 1) R.string.found_answers_one else R.string.found_answers_more)
    Row(
        Modifier.fillMaxWidth().heightIn(min = ROW_HIGH).semantics { contentDescription = "$title. $under" }.press { family.show(about) }.padding(vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.clearAndSetSemantics { }) { Overlapped(about, installed.orEmpty()) }
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            Say(title, Even.Body, theme.ink, lines = 2)
            Say(under, Type.Small, theme.soft)
        }
        val turn = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 90f else -90f
        GlyphIcon(Glyph.Fold, theme.soft, Modifier.graphicsLayer { rotationZ = turn })
    }
}

/** The icons of the apps of the row, each over the one before it by [ROW_OVER], with a ring of the colour of the page. */
@Composable
private fun Overlapped(about: List<KinApp>, apps: List<AppEntry>) {
    val ring = LocalTheme.current.plane.copy(alpha = 1f)
    val step = ROW_SIGN - ROW_OVER
    Box(Modifier.width(ROW_SIGN + ROW_RING * 2 + step * (about.size - 1)).height(ROW_SIGN + ROW_RING * 2)) {
        for ((i, app) in about.withIndex()) {
            Box(Modifier.padding(start = step * i).size(ROW_SIGN + ROW_RING * 2).clip(RoundedCornerShape(ROW_SIGN * 0.3f)).background(ring), Alignment.Center) {
                Sign(apps.own(app.kin.app), app.label, ROW_SIGN)
            }
        }
    }
}
