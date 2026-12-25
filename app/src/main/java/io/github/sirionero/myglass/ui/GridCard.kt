package io.github.sirionero.myglass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.home.HomeSketch
import io.github.sirionero.myglass.home.ICON_SIZES
import io.github.sirionero.myglass.home.Largest
import io.github.sirionero.myglass.home.Lettering
import io.github.sirionero.myglass.home.NAME_HIGH
import io.github.sirionero.myglass.home.NEARLY
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.largest
import io.github.sirionero.myglass.home.rememberSmall
import io.github.sirionero.myglass.myGlass
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Where the Home is seen from while its measure is chosen: how large its [screen] is, and which [page] was in front.
 * [turn] asks it for another page: that one, when what was on it is on another.
 */
@Immutable
data class Front(val screen: DpSize, val page: Int, val turn: (Int) -> Unit = {})

/** How wide the Home is drawn where its measure is chosen. */
private val SKETCH = 132.dp

/** The measure of the Home, closed until somebody wants another: beside its title, the one it has. */
@Composable
fun GridFold(settings: Settings, front: Front) {
    val shape = settings.home.shape
    Fold(stringResource(R.string.grid), stringResource(R.string.grid_now, shape.cols, shape.rows)) { GridChoices(settings, front) }
}

/**
 * How many columns and rows the Home has, how many places its dock, how large its icons and their names, and whether it
 * is locked; over them the page that was in front, drawn in small as it becomes. A touch of a number is a finger lifted,
 * and the Home is made again; the size of the icons follows the finger in the drawing, and the Home has it when the finger
 * is lifted.
 */
@Composable
fun ColumnScope.GridChoices(settings: Settings, front: Front, size: MutableFloatState = rememberIconSize(settings), drawn: Boolean = true) {
    val store = LocalContext.current.myGlass.store
    val theme = LocalTheme.current
    val home = settings.home
    val shape = home.shape

    // The page that was in front, wherever another measure has taken it, or another order of the pages: the first that has
    // something of what was on it. What had no more room there is on the page after it. The Home is on that page when it
    // is seen again.
    val there = remember { home.tiles.filter { it.page == front.page }.map { it.id }.toSet() }
    val moved = remember(home) { home.tiles.filter { it.id in there }.minOfOrNull { it.page } }
    LaunchedEffect(moved) { if (moved != null && moved != front.page) front.turn(moved) }

    // Not where the pages are all drawn already, over these choices.
    if (drawn) {
        val small = rememberSmall(settings, front.screen, SKETCH)
        val said = stringResource(R.string.grid_seen, shape.cols, shape.rows, shape.dock)
        HomeSketch(small, settings, moved ?: front.page.coerceIn(0, home.pages - 1), { size.floatValue }, Modifier.align(Alignment.CenterHorizontally).clearAndSetSemantics { contentDescription = said })
    }

    Count(stringResource(R.string.grid_columns), shape.cols, Shape.COLS) { n -> store.changeHome { it.reshaped(it.shape.copy(cols = n)) } }
    Count(stringResource(R.string.grid_rows), shape.rows, Shape.ROWS) { n -> store.changeHome { it.reshaped(it.shape.copy(rows = n)) } }
    Count(stringResource(R.string.grid_dock), shape.dock, Shape.DOCK) { n -> store.changeHome { it.reshaped(it.shape.copy(dock = n)) } }
    // Something had no room where it was: where it is now, and that it isn't lost.
    if (home.was.isNotEmpty()) Say(stringResource(R.string.grid_moved), Type.Small, theme.soft)

    // Up to where the icons of this Home can grow, on this screen: as the Home itself works out where everything lies.
    val most = with(LocalDensity.current) {
        val name = Type.Label.fontSize.toDp().value * settings.lettering.times * NAME_HIGH
        val bars = WindowInsets.statusBars.getTop(this).toDp().value to WindowInsets.navigationBars.getBottom(this).toDp().value
        largest(front.screen.width.value, front.screen.height.value, bars.first, bars.second, shape, name, settings.names && settings.dockNames)
    }
    IconSize(size, most) { now -> if (now != settings.iconSize) store.change { it.copy(iconSize = now) } }

    if (settings.names) {
        Say(stringResource(R.string.names_size), Type.Small, theme.soft)
        Chips {
            for ((one, name) in listOf(Lettering.Small to R.string.names_small, Lettering.Usual to R.string.names_usual, Lettering.Large to R.string.names_large)) {
                val chosen = settings.lettering == one
                Chip(stringResource(name), chosen, Modifier.semantics { selected = chosen }) { store.change { it.copy(lettering = one) } }
            }
        }
        Toggle(stringResource(R.string.names_dock), null, settings.dockNames) { on -> store.change { it.copy(dockNames = on) } }
    }
    Toggle(stringResource(R.string.locked), stringResource(R.string.locked_detail), settings.locked) { on -> store.change { it.copy(locked = on) } }
}

/** The size of the icons where a finger has it: who draws the Home in small follows it, and the Home has it when the finger is lifted. */
@Composable
fun rememberIconSize(settings: Settings): MutableFloatState = remember(settings.iconSize) { mutableFloatStateOf(settings.iconSize) }

/**
 * How large the icons are, from 70 to 130%. [size] is where the finger has it; [settle] is called when the finger is
 * lifted, or at once for who moves it without one.
 *
 * In a Home where they can't be so large the choice ends where they are at their [most], and under it there is why: a
 * knob that moves and changes nothing says nothing. A size chosen before, and larger than that, is kept until another
 * one is chosen: it is theirs again in a Home that has room for it.
 */
@Composable
private fun IconSize(size: MutableFloatState, most: Largest, settle: (Float) -> Unit) {
    val done by rememberUpdatedState(settle)
    // Once a size is saved there is another [size] for the next one, and the block below is still the first that began:
    // it would read the one of before, which is what is saved already, and the second finger would change nothing.
    val at by rememberUpdatedState(size)
    var held by remember { mutableStateOf(false) }
    val whole = most.size >= ICON_SIZES.endInclusive
    Box(
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                // Before the slider has it, and whatever becomes of it: a finger is down, and then none is.
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                held = true
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                } while (event.changes.any { it.pressed })
                held = false
                done(at.floatValue)
            }
        },
    ) {
        val now = size.floatValue.coerceAtMost(most.size)
        val title = stringResource(R.string.icon_size, (now * 100).roundToInt())
        if (most.size > ICON_SIZES.start) {
            // All of it has the size that myGlass would choose in its middle; a part of it still stops there, as near as it is.
            Slider(title, now, ICON_SIZES.start, most.size, middle = whole) { to ->
                size.floatValue = if (!whole && abs(to - 1f) < NEARLY) 1f else (to * 100).roundToInt() / 100f
                if (!held) done(size.floatValue)
            }
        } else {
            Say(title, Type.Small, LocalTheme.current.soft)
        }
    }
    if (!whole && size.floatValue >= most.size) {
        Say(stringResource(if (most.dock) R.string.icon_size_dock else R.string.icon_size_most), Type.Small, LocalTheme.current.soft)
    }
}

/** A number to choose, one step at a time. Who can't see it hears it when it changes, and with its name when it is touched. */
@Composable
private fun Count(title: String, value: Int, range: IntRange, change: (Int) -> Unit) = Line(title) {
    val theme = LocalTheme.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        for (step in listOf(-1, 1)) {
            if (step == 1) {
                Say(
                    "$value",
                    Type.Head,
                    modifier = Modifier.width(38.dp).semantics {
                        contentDescription = "$title: $value"
                        liveRegion = LiveRegionMode.Polite
                    },
                    align = TextAlign.Center,
                )
            }
            val can = value + step in range
            Box(
                Modifier
                    .press(enabled = can) { change(value + step) }
                    .semantics { contentDescription = "$title ${if (step < 0) "−" else "+"}" }
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(theme.ink.copy(alpha = 0.09f)),
                Alignment.Center,
            ) { GlyphIcon(if (step < 0) Glyph.Minus else Glyph.Plus, theme.ink.copy(alpha = if (can) 1f else 0.3f), size = 18.dp) }
        }
    }
}

/** A switch that says whether it is on to who can't see it. */
@Composable
private fun Toggle(title: String, detail: String?, on: Boolean, change: (Boolean) -> Unit) = Box(
    Modifier.clearAndSetSemantics {
        contentDescription = title
        toggleableState = ToggleableState(on)
        role = Role.Switch
        onClick {
            change(!on)
            true
        }
    },
) { SwitchLine(title, detail, on, change) }
