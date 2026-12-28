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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.guest.Behind
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Guests
import io.github.sirionero.myglass.guest.Tone
import io.github.sirionero.myglass.guest.backing
import io.github.sirionero.myglass.guest.guestRound
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.system.Phone
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.luminance
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import java.util.Objects
import kotlin.math.ceil

/** The room that a widget of another app leaves around it on the pane behind it, when it has one and is not a card by itself. */
private val PANE_EDGE = 8.dp

/**
 * A tile with the widget of another app in it. What it shows is drawn by Android, in a view of its own; around it
 * the tile is as the others: it trembles while the Home is edited, and has the same button to take it away. It is in its
 * [cells] of the screen; [framed] and [arc] are what they are for the other widgets.
 */
@Composable
fun GuestTile(
    tile: Tile,
    corner: Modifier,
    size: DpSize,
    cells: Rect,
    state: HomeState,
    frame: SizeFrame,
    framed: Boolean,
    arc: Grip?,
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
    // While a size is tried its pane is the one it had, as those of the other widgets are: none comes or goes under the finger.
    val trying by remember { derivedStateOf { state.trial != null } }
    var place by remember { mutableStateOf(cells) }
    var tone by remember(guest.id) { mutableStateOf(guests.tones[guest.id]) }
    if (!trying) {
        place = cells
        tone = guests.tones[guest.id]
    }
    val glide = rememberGlide(tile.id, cells, frame, framed)
    val sizes = sizeActions(tile, frame)
    val round = guestRound(size.width.value - WIDGET_ROOM.value * 2, size.height.value - WIDGET_ROOM.value * 2).dp
    val said = stringResource(R.string.size_said, tile.w, tile.h)
    val all = touch { bounds }
    val now by rememberUpdatedState(
        object : TileTouch by all {
            // A tap on the widget itself never comes here: it is the widget's.
            override fun tap(at: Offset) {
                val grid = state.grid ?: return
                if (info != null) {
                    if (state.editing) frame.choose(tile)
                } else if (lost) {
                    context.activity()?.let { guests.putBack(it, tile, grid) }
                }
            }
        },
    )
    val id by rememberUpdatedState(guest.id)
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
    // Whether it has nothing behind it: then its button is on the corner of its box.
    var nude = false
    Box(
        corner
            .gliding(glide)
            .size(size)
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .graphicsLayer {
                alpha = if (hidden) 0f else 1f
                rotationZ = (tremble?.value ?: 0f) * 1.5f / maxOf(tile.w, tile.h)
                stretch(glide.off)
            }
            // Not as one thing: what is in the widget can be reached piece by piece, and the tile has its own actions.
            .semantics {
                contentDescription = label
                if (lost) onClick(putBack) { now.tap(Offset.Zero); true }
                onLongClick { now.hold(Offset.Zero); true }
                customActions = listOfNotNull(CustomAccessibilityAction(takeAway) { remove(); true }.takeIf { frame.unlocked }) + sizes()
                if (frame.says(tile)) stateDescription = said
            },
    ) {
        // The button below is not inside this: while the Home is edited no touch goes past here.
        Box(
            Modifier.matchParentSize().pointerInput(tile.id) {
                guestGestures(
                    { state.editing },
                    { state.sizing == tile.id },
                    { guests.letGo(id) },
                    object : TileTouch {
                        override fun tap(at: Offset) = now.tap(at)
                        override fun press(at: Offset) = now.press(at)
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
                val behind = paneBehind(guest, guests, place, tone, round)
                val pane = behind.pane
                nude = pane == null
                if (pane != null) Box(inside.glass(pane, theme.under(pane)))
                Spacer(inside.graphicsLayer { }.thread(round, state.editing && !framed && pane == null))
                val told = if (framed) frame.told?.takeIf { it.w != tile.w || it.h != tile.h } else null
                GuestBox(guest.id, guests, state, inside, round, behind.edge, told)
            } else {
                Column(inside.glass(Pane.Card.copy(radius = round)).padding(8.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    Say(label, Type.Label, theme.ink, lines = 2, align = TextAlign.Center)
                    if (lost) Say(putBack, Type.Label, theme.soft, lines = 2, align = TextAlign.Center)
                }
            }
        }
        if (arc != null && !framed) Arc(round, arc)
        // As on a widget of myGlass: none while a frame is up ([TileBox]).
        if (state.editing) {
            val at = minusOf(tile, size, 0.dp, names = false, nude = nude)
            MinusButton(label, Modifier.offset(at.x, at.y), { frame.buttons }, hidden = { state.sizing != null }, remove = remove)
        }
    }
}

/** The Home that this is drawn in: Android's questions about a widget are asked from it. */
tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

/**
 * The pane of glass behind a widget of another app, if there is one: what the user chose for it or, left to the Home,
 * one where the widget would be lost on the wallpaper under it; and how far in from its edge the widget lies. Worked out
 * when the theme, the wallpaper, the place or what the widget looks like change, and never while something is drawn.
 */
@Composable
private fun paneBehind(guest: Guest, guests: Guests, place: Rect, tone: Tone?, round: Dp): Behind {
    val theme = LocalTheme.current.own
    val glass = theme.under(Pane.Card)
    val backdrop = LocalBackdrop.current ?: return Behind(lost = false, pane = null)
    val ground = remember(backdrop, place) { backdrop.lightUnder(place) }
    val was = guests.behind[guest.id]
    // One that came by itself stays for longer. One that was put by hand says nothing of what the Home would do without it, which is
    // what taking it away goes back to.
    val lost = tone?.lostOver(ground, has = was?.pane != null && was.lost) == true
    val pane = if (guest.panel.shows(lost)) {
        val made = backing(tone, ground, luminance(hexToArgb(glass.tint) ?: 0), luminance(theme.ink.toArgb()), glass.cover, theme.veils?.takeIf { it.turned }?.cover)
        Pane.Card.copy(radius = round, tint = if (made.inked) theme.ink else null, cover = made.cover)
    } else {
        null
    }
    val edge = if (pane == null || tone?.card(isOne = was?.pane != null && was.edge == 0.dp) == true) 0.dp else PANE_EDGE
    val behind = Behind(lost, pane, edge)
    SideEffect { guests.behind[guest.id] = behind }
    return behind
}

/** How light the wallpaper is, from 0 for black to 1 for white, under a [place] on the screen, or all of it for none. */
internal fun Backdrop.lightUnder(place: Rect): Float {
    if (place.isEmpty) return light
    // Its blurred copy is the wallpaper in small: there are few points to read.
    val across = soft.width / width.toFloat()
    val down = soft.height / height.toFloat()
    val left = (place.left * across).toInt().coerceIn(0, soft.width - 1)
    val top = (place.top * down).toInt().coerceIn(0, soft.height - 1)
    val w = ceil(place.width * across).toInt().coerceIn(1, soft.width - left)
    val h = ceil(place.height * down).toInt().coerceIn(1, soft.height - top)
    val points = IntArray(w * h)
    soft.getPixels(points, 0, w, left, top, w, h)
    return (points.sumOf { luminance(it).toDouble() } / points.size).toFloat()
}

/**
 * The view that Android fills, [edge] in from that of its tile and cut to the corners of one so [round]. While the widget has been
 * [told] of other cells than those it is given it stays as large as those are, and what it shows is stretched as it is
 * drawn: to hear of every size that a finger only passes by would cost it more than all the rest.
 */
@Composable
private fun GuestBox(id: Int, guests: Guests, state: HomeState, modifier: Modifier, round: Dp, edge: Dp, told: Place?) {
    val corner = LocalTheme.current.look.glass.corner
    val shape = remember(corner, round, edge) { Squircle(round - edge, corner) }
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
            .padding(edge)
            .clip(shape)
            .layout { measurable, constraints ->
                val grid = state.grid.takeIf { told != null }
                val wide = if (grid == null || told == null) constraints.maxWidth else (grid.width(told.w).dp - edge * 2).roundToPx().coerceAtLeast(1)
                val high = if (grid == null || told == null) constraints.maxHeight else (grid.height(told.h).dp - edge * 2).roundToPx().coerceAtLeast(1)
                val view = measurable.measure(Constraints.fixed(wide, high))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    view.placeWithLayer(0, 0) {
                        scaleX = constraints.maxWidth / wide.toFloat()
                        scaleY = constraints.maxHeight / high.toFloat()
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                }
            }
            .onSizeChanged { guests.sized(id, it.width / density, it.height / density) },
        update = { box ->
            // The Home goes from left to right for everyone. What is in here goes the way the phone is read, as its app means it.
            box.layoutDirection = configuration.layoutDirection
            if (back >= 0) guests.show(id, box, stamp) { state.guestScroll = it }
        },
        onRelease = { guests.hide(id, it) },
    )
}

/** A widget of another app as it looked when its tile was lifted: the real one stays in its place, unseen. */
@Composable
fun GuestLook(guest: Guest, modifier: Modifier) = BoxWithConstraints(modifier) {
    val guests = LocalContext.current.myGlass.guests
    val corner = LocalTheme.current.look.glass.corner
    val picture = remember(guest.id) { guests.picture(guest.id) }
    val under = remember(guest.id) { guests.behind[guest.id] }
    val pane = under?.pane
    val round = guestRound(maxWidth.value, maxHeight.value).dp
    if (picture == null) {
        Box(Modifier.fillMaxSize().glass(Pane.Card.copy(radius = round)))
    } else {
        val edge = under?.edge ?: 0.dp
        val behind = if (pane != null) Modifier.glass(pane, LocalTheme.current.under(pane)).padding(edge) else Modifier.thread(round, true)
        Box(Modifier.fillMaxSize().then(behind).clip(remember(corner) { Squircle(round - edge, corner) }).drawBehind { drawIntoCanvas { it.nativeCanvas.drawPicture(picture) } })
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
