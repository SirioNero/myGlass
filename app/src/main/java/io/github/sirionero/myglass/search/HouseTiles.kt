package io.github.sirionero.myglass.search

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import kotlinx.coroutines.delay

/** How many tiles a room shows before "Show more". */
private const val TILES = 6

/** How high a tile is at the least, and between two of them. */
private val TILE = 64.dp
private val TILE_GAP = 8.dp

/** Its button, on the column of the marks of the rows, and how far that is from its edges. */
private val TILE_DISC = 40.dp
private val TILE_SIDE = 8.dp
private val TILE_TEXT = 12.dp

/** The sign of what a blind will do. */
private val BLIND_SIGN = 16.dp

/** How much of the ink the ground of the button has at rest. */
private const val REST = 0.09f

/** How much of itself a sign has while what it asked for is being done; and a tile that can't be reached now. */
private const val FAINT = 0.4f

/** What moves less than this has not moved under the finger. */
private val STILL_FINGER = 4.dp

private val NAME = Type.Small.copy(fontWeight = FontWeight.SemiBold)

/** A thing of a tile as it is now: [thing], what is being done with it ([doing]), and how the last action ended, if that is still said. */
internal class TileNow(val thing: Thing, val doing: Verb?, val after: Outcome?) {
    /** Whether its line says how the thing is, and not what is being done with it or how that ended. */
    val itself: Boolean get() = doing == null && after == null
}

/**
 * The tiles of the things of a room, two to a row, or one on a [narrow] screen, those of a row as high as each other; past six of
 * them, "Show more". A tile that [holds] a bar has it under its row while it is held, until it is held again, another is touched
 * or something else is typed: [bar] draws it.
 */
@Composable
internal fun HouseTiles(
    tiles: List<TileNow>,
    narrow: Boolean,
    calm: Calm,
    typed: String,
    source: String,
    state: (TileNow) -> String,
    run: (Thing, Verb) -> Unit,
    open: (Thing) -> Unit,
    bar: @Composable (Thing) -> Unit,
) {
    var all by remember(typed) { mutableStateOf(false) }
    var held by remember(typed) { mutableStateOf<String?>(null) }
    val shown = if (all) tiles else tiles.take(TILES)
    val columns = if (narrow) 1 else 2
    // It grows with what it shows as what makes room for something does.
    Column(Modifier.animateContentSize(Motion.makeRoom(IntSize.VisibilityThreshold)), Arrangement.spacedBy(TILE_GAP)) {
        for (row in shown.chunked(columns)) key(row.map { it.thing.id }) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(TILE_GAP)) {
                for (one in row) {
                    val id = one.thing.id
                    Tile(
                        one, state(one), calm, typed, source,
                        hold = if (one.thing.holds) ({ held = if (held == id) null else id }) else null,
                        touched = { if (held != id) held = null },
                        run = { run(one.thing, it) },
                        open = { open(one.thing) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                // The last of an odd number is as wide as the others.
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
            val under = row.firstOrNull { it.thing.id == held && it.thing.holds }?.thing
            // While it goes, it is still the bar that it was.
            val kept = remember { BarUnder() }
            if (under != null) kept.thing = under
            AnimatedVisibility(
                under != null,
                enter = expandVertically(Motion.makeRoom(IntSize.VisibilityThreshold)) + fadeIn(),
                exit = shrinkVertically(Motion.makeRoom(IntSize.VisibilityThreshold)) + fadeOut(),
            ) { kept.thing?.let { bar(it) } }
        }
        if (!all && tiles.size > TILES) MoreTiles { all = true }
    }
}

/** The thing whose bar is under a row, also while that bar goes. */
private class BarUnder {
    var thing: Thing? = null
}

/** "Show more", where the names of the tiles begin. */
@Composable
private fun MoreTiles(show: () -> Unit) = Box(
    Modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = show)
        .heightIn(min = 48.dp)
        .padding(start = TILE_SIDE + TILE_DISC + TILE_TEXT),
    Alignment.CenterStart,
) { Say(stringResource(R.string.find_more), Type.Small.copy(fontWeight = FontWeight.Medium), lines = 1) }

/**
 * A thing of a room: its button, with the mark of what it is in the colour of how it is ([look]), its name and how it is. A
 * touch does what [Thing.tap] says, by the rules of the buttons of the house ([Press]), twice for what can't be told by its
 * name; what is only looked at does nothing, not even give under the finger. One that [hold]s has a bar, under its row.
 */
@Composable
private fun Tile(
    one: TileNow,
    state: String,
    calm: Calm,
    typed: String,
    source: String,
    hold: (() -> Unit)?,
    touched: () -> Unit,
    run: (Verb) -> Unit,
    open: () -> Unit,
    modifier: Modifier,
) {
    val theme = LocalTheme.current
    val haptics = LocalHapticFeedback.current
    val thing = one.thing
    val tap = thing.tap
    val waits = one.doing != null
    val reached = thing.how != How.Unavailable
    val press = remember(typed, calm) { Press(calm) }
    var asks by remember(press) { mutableStateOf(false) }
    var held by remember(press) { mutableStateOf(false) }
    val verb = (tap as? Tap.Runs)?.verb
    SideEffect {
        press.says(verb.takeIf { !waits }, thing.kind.twice, SystemClock.uptimeMillis())
        asks = press.asks
    }
    LaunchedEffect(press, asks) {
        if (!asks) return@LaunchedEffect
        // A little after the last touch that would still count.
        delay(ASKS + 50)
        press.rest(SystemClock.uptimeMillis())
        asks = press.asks
    }
    val does by rememberUpdatedState { done: Does ->
        asks = press.asks
        if (done is Does.Runs) run(done.verb)
    }
    val holds by rememberUpdatedState(hold)
    val opens by rememberUpdatedState(open)
    val touches by rememberUpdatedState(touched)
    val gives = remember { Animatable(1f) }
    LaunchedEffect(held) { gives.animateTo(if (held) Motion.WIDGET_GIVES else 1f, Motion.Give) }
    val slight = with(LocalDensity.current) { STILL_FINGER.toPx() }
    val lamp = rememberLamp()
    val (ground, ink) = when {
        asks -> theme.own.accent to theme.own.onAccent
        else -> when (thing.look) {
            Look.Rest -> theme.ink.copy(alpha = REST) to theme.ink
            Look.Lit -> lamp.lamp to lamp.onLamp
            Look.Working -> theme.accent to theme.onAccent
            Look.Watch -> theme.ink to theme.onInk
        }
    }
    val confirm = stringResource(R.string.house_confirm)
    val says = when (tap) {
        is Tap.Runs -> stringResource(R.string.house_button, stringResource(tap.verb.word), thing.title).let { if (asks) stringResource(R.string.house_button, confirm, it) else it }
        Tap.Opens -> stringResource(R.string.find_open_in, source).let { stringResource(R.string.house_button, it, thing.title) }
        Tap.None -> thing.title
    }
    val acts = reached && tap != Tap.None
    val holdLabel = stringResource(if (thing.kind == ThingKind.Media) R.string.house_volume else R.string.house_brightness)
    Row(
        modifier
            .alpha(if (reached) 1f else FAINT)
            .onGloballyPositioned { press.lies(it.positionInWindow().y, slight, SystemClock.uptimeMillis()) }
            .graphicsLayer {
                scaleX = gives.value
                scaleY = gives.value
            }
            .heightIn(min = TILE)
            .background(theme.hint, RoundedCornerShape(ROUND - EDGE))
            .then(
                if (!acts) {
                    // Only read: what it is and how.
                    Modifier.semantics(mergeDescendants = true) { }
                } else {
                    Modifier
                        .semantics {
                            contentDescription = says
                            stateDescription = if (asks) confirm else state
                            if (asks) liveRegion = LiveRegionMode.Polite
                        }
                        // For who has the screen read, or a keyboard: a finger comes the other way, and never gets here.
                        .combinedClickable(
                            remember { MutableInteractionSource() },
                            indication = null,
                            enabled = !waits,
                            role = Role.Button,
                            onLongClickLabel = holdLabel.takeIf { hold != null },
                            onLongClick = hold?.let { { holds?.invoke() } },
                        ) {
                            touches()
                            if (tap is Tap.Runs) does(press.click(SystemClock.uptimeMillis())) else opens()
                        }
                        .pointerInput(press, tap, waits) {
                            awaitEachGesture {
                                // Taken here: nothing else is told of this finger, but the list, which scrolls with any.
                                val down = awaitFirstDown().also { it.consume() }
                                press.down(down.uptimeMillis)
                                held = true
                                var long = true
                                try {
                                    val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                        waitForUpOrCancellation().also { long = false }
                                    }
                                    if (long) {
                                        press.lost()
                                        val bar = holds ?: return@awaitEachGesture
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        bar()
                                        // What is left of this finger lifts it, and nothing else.
                                        do {
                                            val event = awaitPointerEvent()
                                            event.changes.forEach { it.consume() }
                                        } while (event.changes.any { it.pressed })
                                        return@awaitEachGesture
                                    }
                                    if (up == null || (up.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                        press.lost()
                                    } else {
                                        up.consume()
                                        touches()
                                        if (waits) press.lost() else if (tap is Tap.Runs) does(press.up(up.uptimeMillis)) else opens()
                                    }
                                } finally {
                                    held = false
                                }
                            }
                        }
                },
            )
            .padding(TILE_SIDE),
        Arrangement.spacedBy(TILE_TEXT),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.size(TILE_DISC).background(ground, CircleShape), Alignment.Center) {
            val faint = Modifier.alpha(if (waits) FAINT else 1f)
            if (asks) GlyphIcon(Glyph.Check, ink, faint, size = 22.dp) else MarkIcon(thing.kind.mark, ink, faint)
        }
        // The button says it all: what is written here would be said twice.
        Column(Modifier.weight(1f).then(if (acts) Modifier.clearAndSetSemantics { } else Modifier), Arrangement.spacedBy(1.dp)) {
            Say(thing.title, NAME, lines = 2)
            if (asks) Say(confirm, NAME, lines = 1) else StateLine(thing, state, one.itself)
        }
        if (thing.kind == ThingKind.Blind && verb != null) {
            val sign = Modifier.size(BLIND_SIGN)
            when (verb) {
                Verb.Open -> GlyphIcon(Glyph.Up, theme.soft, sign, size = BLIND_SIGN)
                Verb.Close -> GlyphIcon(Glyph.Down, theme.soft, sign, size = BLIND_SIGN)
                else -> SignIcon(HouseSign.Stop, theme.soft, sign, size = BLIND_SIGN)
            }
        }
    }
}

/** How a thing is, soft; but the number of what measures something, as "21,5 °C", in the ink, when that is what it says ([itself]). */
@Composable
private fun StateLine(thing: Thing, state: String, itself: Boolean) {
    val theme = LocalTheme.current
    // Of what has no state but a number, that comes first ([Thing.states]).
    val number = state.substringBefore(BETWEEN).takeIf { itself && thing.how == null && thing.number != null }
    val text: AnnotatedString = buildAnnotatedString {
        if (number == null) {
            append(state)
        } else {
            withStyle(SpanStyle(color = theme.ink)) { append(number) }
            append(state.removePrefix(number))
        }
    }
    BasicText(text, style = Type.Small.copy(color = theme.soft), maxLines = 1, overflow = TextOverflow.Ellipsis)
}
