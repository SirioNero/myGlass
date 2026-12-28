package io.github.sirionero.myglass.search

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.TRACK
import io.github.sirionero.myglass.ui.Type
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** How high a bar is at the least; its button, as large as the mark of a row, and how far that is from the edges of the bar. */
private val BAR = 56.dp
private val DISC = 40.dp
private val DISC_SIDE = 8.dp

/** Between the button and the words, as between the mark of a row and its name. */
private val DISC_GAP = 12.dp

/** Between the words and the number at the end, and from that to the end. */
private val NUMBER_GAP = 8.dp
private val NUMBER_END = 16.dp

/** How much of the ink, or of what is written on the light, the ground of the button has. */
private const val DISC_GROUND = 0.09f

/** How much of itself a bar has when what it is for can't be reached now. */
private const val GONE = 0.4f

/** How long a bar says by itself that something is still being done, when a finger has asked for another. */
private const val BUSY_SAID = 1_500L

/** What moves less than this has not moved under the finger. */
private val SLIGHT = 4.dp

private val TITLE = Type.Body.copy(fontWeight = FontWeight.SemiBold)
private val NUMBER = Type.Body.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")

/** What a bar is as it is drawn now: as its thing is, or as it was asked to be while that is being done. */
@Immutable
internal class BarNow(
    /** Its title, and under it how what it is for is, what is being done, or how that ended. */
    val title: String,
    val detail: String,
    /** How far it is turned up, for a finger to go from there: null where a finger sets nothing. */
    val level: Int?,
    /** Whether it says that level at its end, without a finger. */
    val says: Boolean,
    /** How much of it is filled, from 0 to 1. */
    val filled: Float,
    /** What its button does now; null for nothing. */
    val verb: Verb?,
    /** Something is being done with it: what is asked meanwhile does not go. */
    val waits: Boolean,
    /** Whether what it is for can be reached now. */
    val reached: Boolean,
    /** Whether its button is on: lights that are on, music that plays. */
    val lit: Boolean,
)

/**
 * A capsule that is also a bar, of the lights of a room, of one light or of a player: filled from its start as far as what it
 * is for is turned up, in the colour of what is on ([fill]), always over its button while that is on; what is written on it is
 * drawn again where the fill is, in the colour that is read there ([onFill]). Its button, at its start, turns all of it on or
 * off, or plays and pauses ([run]). A finger that goes along it, also from the button, sets how far, from where it was and not
 * where it came down; that is asked for once, when the finger is lifted ([set], which says whether it went). Up or down, the
 * finger is the list's. Who has the screen read has a bar of steps called [slider], and a button that says [button].
 *
 * The touches count by the rules of a button of the house ([Press]) and of a bar ([Slide]), told what is [typed] and what is
 * around ([calm]). And they are for the room or the thing with this [id]: once the bar is for another one, a finger that is
 * still on it does nothing. Where a finger has the bar is read only where it is drawn, and nothing is composed again while it
 * moves: the number is at the end of the bar, or on a [narrow] screen at the end of the line of its title, where the
 * [BarNow.detail] of a player that plays, however long, does not cut it. In a language written from the right its start is on
 * the right, where its button is, and so is where it is filled from.
 */
@Composable
internal fun HouseCapsule(
    id: String,
    now: BarNow,
    fill: Color,
    onFill: Color,
    button: String,
    slider: String,
    percent: (Int) -> String,
    calm: Calm,
    typed: String,
    run: (Verb) -> Unit,
    set: (Int) -> Boolean,
    modifier: Modifier = Modifier,
    narrow: Boolean = false,
    sign: @Composable (Color) -> Unit,
) {
    val theme = LocalTheme.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val slide = remember(id, typed, calm) { Slide(calm) }
    val press = remember(id, typed, calm) { Press(calm) }
    val current by rememberUpdatedState(now)
    // What a finger has left there is asked for a moment later: still of what the bar was for.
    val asks by remember(slide) { mutableStateOf(set) }.apply { value = set }
    val runs by rememberUpdatedState(run)
    // Where a finger has it, as a level, or -1; and how far it is filled without one. Both are read where it is drawn.
    val finger = remember(slide) { mutableIntStateOf(-1) }
    val shown = remember(slide) { Animatable(now.filled) }
    var busy by remember(slide) { mutableStateOf(false) }
    var steps by remember(slide) { mutableIntStateOf(0) }
    SideEffect {
        val time = SystemClock.uptimeMillis()
        slide.shows(now.level, time)
        press.says(now.verb.takeIf { !now.waits && now.reached }, false, time)
    }
    LaunchedEffect(shown, now.filled) {
        if (finger.intValue < 0) shown.animateTo(now.filled, Motion.Arrive)
    }
    LaunchedEffect(busy) {
        if (!busy) return@LaunchedEffect
        delay(BUSY_SAID)
        busy = false
    }

    /** A level is to be asked for: if it does not go, the bar goes back to how it is, and says why if something is being done. */
    suspend fun ask(level: Int) {
        if (asks(level)) return
        if (current.waits) busy = true
        shown.animateTo(current.filled, Motion.Arrive)
    }

    // Who has the screen read sets it by steps: what they set goes when they have stopped for a moment.
    LaunchedEffect(steps) {
        if (steps == 0) return@LaunchedEffect
        delay(STEPPED + 20)
        slide.due(SystemClock.uptimeMillis())?.let { ask(it) }
    }

    /** The finger is lifted, or gone: from where it left the bar, that goes where it is to be. */
    fun lifted(level: Int?) {
        val at = finger.intValue
        scope.launch {
            if (at >= 0) shown.snapTo(at / LEVEL_RANGE.last.toFloat())
            finger.intValue = -1
            if (level == null) shown.animateTo(current.filled, Motion.Arrive) else ask(level)
        }
    }

    fun does(done: Does) {
        if (done !is Does.Runs) return
        haptics.performHapticFeedback(if (done.verb == Verb.Off || done.verb == Verb.Pause) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        runs(done.verb)
    }

    val start = with(density) { BAR.toPx() }
    val fingers = Modifier.pointerInput(slide, start, rtl) {
        val slop = viewConfiguration.touchSlop
        awaitEachGesture {
            // Not one that was taken on its way down to here: where the bar has gone out of the pane, nobody sees it. But also one
            // that the button takes, which it does after that: a finger that goes along from there is the bar's.
            val down = awaitFirstDown(pass = PointerEventPass.Initial)
            awaitPointerEvent()
            slide.down(down.uptimeMillis)
            var from = Float.NaN
            var ended = false
            var tens = -1
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (change.changedToUpIgnoreConsumed()) {
                        // Taken before it gets here: Android took the touch away, nobody let go.
                        if (!from.isNaN() && !change.isConsumed) {
                            change.consume()
                            ended = true
                            lifted(slide.up(change.uptimeMillis))
                        }
                        break
                    }
                    if (from.isNaN()) {
                        if (change.isConsumed) break
                        val by = change.position - down.position
                        if (by.getDistance() <= slop) {
                            // Somebody around may take it meanwhile: the list, to scroll.
                            awaitPointerEvent(PointerEventPass.Final)
                            if (change.isConsumed) break
                            continue
                        }
                        // Up or down it is the list's; along, the bar's, where a finger sets something.
                        if (current.level == null || !current.reached || !along(by.x, by.y)) break
                        from = change.position.x
                    }
                    change.consume()
                    slide.moved(turnedUp(change.position.x - from, rtl), size.width - start)
                    val at = slide.showing ?: continue
                    finger.intValue = at
                    if (tens >= 0 && at / 10 != tens) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    tens = at / 10
                }
            } finally {
                if (!ended) {
                    slide.lost()
                    if (!from.isNaN()) lifted(null)
                }
            }
        }
    }
    val measurer = rememberTextMeasurer(cacheSize = 4)
    val wide = remember(measurer, density) { with(density) { measurer.measure(percent(LEVEL_RANGE.last), NUMBER).size.width.toDp() } }
    val detail = if (busy) stringResource(R.string.house_busy) else now.detail
    // What it says at its end: where the finger has it, or how far it is, where it says that.
    val number = { showing: Int? -> finger.intValue.takeIf { it >= 0 } ?: showing?.takeIf { current.says } }
    val end = if (narrow) NUMBER_END else NUMBER_END + wide + NUMBER_GAP
    // On a narrow screen the room for it is on the line of the title, of a bar that may have one.
    val room = if (narrow && now.level != null) wide + NUMBER_GAP else 0.dp
    val reach = { long: Float -> filledTo(long, start, if (finger.intValue >= 0) finger.intValue / LEVEL_RANGE.last.toFloat() else shown.value) }
    val ink = theme.ink

    /** The number in this [colour], at the end of what it is drawn behind: of the bar, or on a narrow screen of the [title]. */
    fun numbered(colour: Color, title: Boolean) = Modifier.drawBehind {
        if (title != narrow) return@drawBehind
        val text = measurer.measure(percent(number(slide.showing) ?: return@drawBehind), NUMBER.copy(color = colour))
        val x = atEnd(size.width, text.size.width.toFloat(), if (title) 0f else NUMBER_END.toPx(), rtl)
        drawText(text, topLeft = Offset(x, (size.height - text.size.height) / 2))
    }
    Box(
        modifier
            .fillMaxWidth()
            .alpha(if (now.reached) 1f else GONE)
            .onGloballyPositioned { slide.lies(it.positionInWindow().y, with(density) { SLIGHT.toPx() }, SystemClock.uptimeMillis()) }
            .clip(RoundedCornerShape(percent = 50))
            .background(ink.copy(alpha = TRACK))
            .drawBehind {
                val span = filledSpan(size.width, reach(size.width), rtl)
                drawRect(fill, Offset(span.start, 0f), Size(span.endInclusive - span.start, size.height))
            }
            .then(if (now.reached) fingers else Modifier)
            .semantics {
                val level = now.level
                if (level == null || !now.reached) {
                    contentDescription = now.title
                    stateDescription = detail
                    return@semantics
                }
                val showing = slide.showing(level) ?: level
                contentDescription = slider
                stateDescription = listOfNotNull(percent(showing).takeIf { now.says || showing != level }, detail).joinToString(", ")
                progressBarRangeInfo = ProgressBarRangeInfo(showing.toFloat(), 0f..LEVEL_RANGE.last.toFloat(), steps = LEVEL_RANGE.last / STEP - 1)
                setProgress(slider) { target ->
                    val went = slide.set(target.roundToInt(), SystemClock.uptimeMillis())
                    if (went) {
                        steps++
                        slide.showing?.let { scope.launch { shown.animateTo(it / LEVEL_RANGE.last.toFloat(), Motion.Arrive) } }
                    }
                    went
                }
            },
    ) {
        // What it says, in the ink where the fill is not, and again where it is, in what is read on that.
        Words(
            now.title, detail, ink, theme.soft, end, room, numbered(ink, title = true),
            Modifier.drawWithContent {
                val span = filledSpan(size.width, reach(size.width), rtl)
                clipRect(left = if (rtl) 0f else span.endInclusive, right = if (rtl) span.start else size.width) { this@drawWithContent.drawContent() }
            }.then(numbered(ink, title = false)),
        )
        Words(
            now.title, detail, onFill, onFill, end, room, numbered(onFill, title = true),
            Modifier.matchParentSize().drawWithContent {
                val span = filledSpan(size.width, reach(size.width), rtl)
                clipRect(left = span.start, right = span.endInclusive) { this@drawWithContent.drawContent() }
            }.then(numbered(onFill, title = false)),
        )
        Disc(now, onFill, button, press, { busy = true }, ::does, Modifier.align(Alignment.CenterStart), sign)
    }
}

/**
 * What a bar says, after the room of its button: its [title] and under it the [detail], with room for its number at the [end],
 * or on the line of the title, with so much [room] for it there; what draws it is [number].
 */
@Composable
private fun Words(title: String, detail: String, ink: Color, soft: Color, end: Dp, room: Dp, number: Modifier, modifier: Modifier) = Column(
    modifier
        .fillMaxWidth()
        .heightIn(min = BAR)
        .clearAndSetSemantics { }
        .padding(start = DISC_SIDE + DISC + DISC_GAP, end = end, top = 8.dp, bottom = 8.dp),
    Arrangement.Center,
) {
    Say(title, TITLE, ink, Modifier.fillMaxWidth().then(number).padding(end = room), lines = 1)
    Say(detail, Type.Small, soft, lines = 1)
}

/**
 * The button of a bar. On the fill its ground is of what is written there, else of the ink; under a finger it gives a little,
 * as the buttons of the rows of the house do. Its touches are read here, as theirs are: one that goes along the bar is not
 * one, and while something is being done what it asks does not go, and the bar says why ([busy]).
 */
@Composable
private fun Disc(now: BarNow, onFill: Color, says: String, press: Press, busy: () -> Unit, does: (Does) -> Unit, modifier: Modifier, sign: @Composable (Color) -> Unit) {
    val theme = LocalTheme.current
    val current by rememberUpdatedState(now)
    val acting by rememberUpdatedState(does)
    val waiting by rememberUpdatedState(busy)
    var held by remember(press) { mutableStateOf(false) }
    val ground by animateColorAsState((if (now.lit) onFill else theme.ink).copy(alpha = DISC_GROUND), tween(150), label = "disc")
    val scale by animateFloatAsState(if (held) 0.94f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "disc held")
    val slight = with(LocalDensity.current) { SLIGHT.toPx() }
    val acts = now.reached && now.verb != null
    Box(
        modifier
            .padding(start = DISC_SIDE)
            .onGloballyPositioned { press.lies(it.positionInWindow().y, slight, SystemClock.uptimeMillis()) }
            .size(DISC)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(ground, CircleShape)
            .semantics { contentDescription = says }
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = acts, role = Role.Button) {
                if (current.waits) waiting() else acting(press.click(SystemClock.uptimeMillis()))
            }
            .then(
                if (!acts) Modifier else Modifier.pointerInput(press) {
                    awaitEachGesture {
                        // Taken here, the row does not have it; the bar still does, to go along it.
                        val down = awaitFirstDown().also { it.consume() }
                        press.down(down.uptimeMillis)
                        held = true
                        try {
                            val up = waitForUpOrCancellation()
                            when {
                                up == null || (up.position - down.position).getDistance() > viewConfiguration.touchSlop -> press.lost()
                                current.waits -> {
                                    press.lost()
                                    waiting()
                                }
                                else -> acting(press.up(up.uptimeMillis))
                            }
                            up?.consume()
                        } finally {
                            held = false
                        }
                    }
                },
            ),
        Alignment.Center,
    ) { sign(if (now.lit) onFill else theme.ink) }
}
