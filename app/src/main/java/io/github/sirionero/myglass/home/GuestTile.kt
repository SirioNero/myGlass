package io.github.sirionero.myglass.home

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.widget.FrameLayout
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.guest.Cells
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Guests
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.system.Phone
import io.github.sirionero.myglass.ui.Card
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Stepper
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.press
import java.util.Objects

/**
 * A tile with the widget of another app in it. What it shows is drawn by Android, in a view of its own; around it
 * the tile is as the others: it trembles while the Home is edited, and has the same button to take it away.
 */
@Composable
fun GuestTile(
    tile: Tile,
    modifier: Modifier,
    size: DpSize,
    state: HomeState,
    hidden: Boolean,
    remove: () -> Unit,
    touch: (() -> Rect) -> TileTouch,
) {
    val guest = tile.guest ?: return
    val context = LocalContext.current
    val guests = context.myGlass.guests
    val theme = LocalTheme.current
    val info = guests.live[guest.id]
    val there = info != null
    // With an id that Android says nothing of, for now, there is only to wait.
    val lost = !there && !guest.bound
    val label = guests.label(guest)
    val putBack = stringResource(R.string.guest_put_back)
    val takeAway = stringResource(R.string.remove_home)
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val all = touch { bounds }
    val now by rememberUpdatedState(
        object : TileTouch by all {
            // A tap on the widget itself never comes here: it is the widget's.
            override fun tap(at: Offset) {
                val grid = state.grid ?: return
                when {
                    info == null -> if (lost) context.activity()?.let { guests.putBack(it, tile, grid) }
                    state.editing && guests.wants(info).resizable(Cells(tile.w, tile.h), grid) -> state.sizing = tile.id
                }
            }
        },
    )
    val id by rememberUpdatedState(guest.id)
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
                rotationZ = (tremble?.value ?: 0f) * 1.5f / maxOf(tile.w, tile.h)
            }
            // Not as one thing: what is in the widget can be reached piece by piece, and the tile has its own actions.
            .semantics {
                contentDescription = label
                if (lost) onClick(putBack) { now.tap(Offset.Zero); true }
                onLongClick { now.hold(Offset.Zero); true }
                customActions = listOf(CustomAccessibilityAction(takeAway) { remove(); true })
            },
    ) {
        // The button below is not inside this: while the Home is edited no touch goes past here.
        Box(
            Modifier.matchParentSize().pointerInput(tile.id) {
                guestGestures(
                    { state.editing },
                    { guests.letGo(id) },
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
            val inside = Modifier.size(size).padding(WIDGET_ROOM)
            if (there) {
                GuestBox(guest.id, guests, state, inside)
            } else {
                Column(inside.glass(Pane.Card).padding(8.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    Say(label, Type.Label, theme.ink, lines = 2, align = TextAlign.Center)
                    if (lost) Say(putBack, Type.Label, theme.soft, lines = 2, align = TextAlign.Center)
                }
            }
        }
        if (state.editing) {
            Box(
                Modifier
                    .press(onClick = remove)
                    .semantics { contentDescription = "−" }
                    .size(26.dp)
                    .glass(Pane.Pill.copy(radius = 13.dp, bevel = 5.dp, cover = 0.8f, lift = 8.dp, drop = 2.dp)),
                Alignment.Center,
            ) { GlyphIcon(Glyph.Minus, theme.ink, size = 16.dp, width = 2.6f) }
        }
    }
}

/** The Home that this is drawn in: Android's questions about a widget are asked from it. */
tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/** The view that Android fills, cut to the corners of a tile. */
@Composable
private fun GuestBox(id: Int, guests: Guests, state: HomeState, modifier: Modifier) {
    val corner = LocalTheme.current.look.glass.corner
    val shape = remember(corner) { Squircle(Pane.Card.radius, corner) }
    val density = LocalDensity.current.density
    val configuration = LocalConfiguration.current
    // What a widget draws depends on these: when one changes, Android is asked for the widget again.
    val stamp = Objects.hash(configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK, configuration.densityDpi, configuration.fontScale, configuration.locales, Phone.palette(LocalContext.current))
    // There is one view for a widget, and two Homes can be open: it comes to the one that is back on the screen.
    var back by remember { mutableIntStateOf(0) }
    LifecycleStartEffect(id) {
        back++
        onStopOrDispose { }
    }
    AndroidView(
        factory = { FrameLayout(it) },
        modifier = modifier
            .clip(shape)
            .onSizeChanged { guests.sized(id, it.width / density, it.height / density) },
        update = { box -> if (back >= 0) guests.show(id, box, stamp) { state.guestScroll = it } },
        onRelease = { guests.hide(id, it) },
    )
}

/** A widget of another app as it looked when its tile was lifted: the real one stays in its place, unseen. */
@Composable
fun GuestLook(guest: Guest, modifier: Modifier) {
    val guests = LocalContext.current.myGlass.guests
    val corner = LocalTheme.current.look.glass.corner
    val picture = remember(guest.id) { guests.picture(guest.id) }
    if (picture == null) {
        Box(modifier.glass(Pane.Card))
    } else {
        Box(modifier.clip(remember(corner) { Squircle(Pane.Card.radius, corner) }).drawBehind { drawIntoCanvas { it.nativeCanvas.drawPicture(picture) } })
    }
}

/** Keeps the widgets of other apps up to date while this Home is on the screen. Only where there are some. */
@Composable
fun GuestsOnScreen() {
    val guests = LocalContext.current.myGlass.guests
    LifecycleStartEffect(guests) {
        guests.listen(true)
        onStopOrDispose { guests.listen(false) }
    }
}

/**
 * The size of a widget of another app, a cell at a time and only as far as the widget allows. It lies away from the
 * tile, which changes under the eyes; the Home makes room for it as it grows.
 */
@Composable
fun GuestSize(tile: Tile, grid: CellGrid, resize: (Int, Int) -> Unit, close: () -> Unit) {
    val guest = tile.guest ?: return
    val guests = LocalContext.current.myGlass.guests
    val wants = guests.live[guest.id]?.let(guests::wants) ?: return
    val widths = wants.widths(tile.w, grid)
    val heights = wants.heights(tile.h, grid)
    val high = tile.row + tile.h / 2f < ROWS / 2f
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } }.statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Card(Modifier.align(if (high) Alignment.BottomCenter else Alignment.TopCenter).pointerInput(Unit) { detectTapGestures { } }) {
            Say(guests.label(guest), Type.Head, lines = 1)
            if (widths.first < widths.last) Stepper(stringResource(R.string.width), tile.w, widths) { resize(it, tile.h) }
            if (heights.first < heights.last) Stepper(stringResource(R.string.height), tile.h, heights) { resize(tile.w, it) }
            PillButton(stringResource(R.string.done), Modifier.align(Alignment.End), main = true, onClick = close)
        }
    }
}
