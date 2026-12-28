package io.github.sirionero.myglass.widget

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.guest.Cells
import io.github.sirionero.myglass.guest.Offer
import io.github.sirionero.myglass.guest.Offers
import io.github.sirionero.myglass.home.standIn
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.ui.Chip
import io.github.sirionero.myglass.ui.Chips
import io.github.sirionero.myglass.ui.Exchange
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GroupTitle
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Page
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Segments
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.Window
import io.github.sirionero.myglass.ui.outlined
import io.github.sirionero.myglass.ui.pillWide
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.rememberFilePicker
import io.github.sirionero.myglass.ui.squircle

/** What there is between two widgets of the page. */
private val Between = 12.dp

/**
 * The ready-made widgets, drawn as they will be, and the ways to make another one. The widgets of the other apps are
 * a touch away, at the top: under all this they would be at the end of a long page. All of it is flat but the widgets,
 * and the glass that there is is theirs.
 *
 * @param accents whether what is written in the accent is in it on the Home ([Standing.accented])
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Gallery(
    live: Live,
    cellRatio: Float,
    accents: Boolean,
    add: (WidgetSpec) -> Unit,
    create: (WidgetSpec) -> Unit,
    grid: CellGrid,
    guest: (Offer, Cells) -> Unit,
    close: () -> Unit,
) {
    val page = remember { Placed() }
    Page(stringResource(R.string.widgets), close, Modifier.onPlaced { page.there = it }) {
        val context = LocalContext.current
        val language = LocalConfiguration.current.locales[0].language
        val wrong = stringResource(R.string.not_a_widget)
        fun take(text: String?) {
            val spec = Exchange.widget(text)
            if (spec == null) Toast.makeText(context, wrong, Toast.LENGTH_LONG).show() else create(spec.spoken(language))
        }
        val pick = rememberFilePicker(::take)
        var theirs by remember { mutableStateOf(false) }
        if (context.myGlass.guests.able) {
            Segments(listOf(stringResource(R.string.widgets_ours), stringResource(R.string.guest_apps)), if (theirs) 1 else 0) { theirs = it == 1 }
        }
        if (theirs) {
            Offers(grid, guest)
            return@Page
        }
        Making(create = { create(blankWidget()) }, paste = { take(Exchange.clipboard(context)) }, open = pick)
        // What a touch on one of them does is said here: over them there is the way to make another, which opens the editor.
        // With as much room over it as over the title of any group of a page.
        Titled(stringResource(R.string.widgets_ready), stringResource(R.string.widgets_ready_detail), Modifier.padding(top = 16.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val adds = stringResource(R.string.add_home)
            // A little less than there is: two that are rounded up are still side by side.
            val cell = (maxWidth + Between - 1.dp) / grid.cols
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(Between), Arrangement.spacedBy(16.dp)) {
                for (ready in context.myGlass.widgets) {
                    val spec = ready.spoken(language)
                    val label = spec.label(language)
                    // As wide as it will be on the Home, where a page may have fewer columns than it asks for.
                    val wide = cell * minOf(spec.w, grid.cols) - Between
                    Column(
                        Modifier.width(wide).press(adds) { add(spec) }.semantics { contentDescription = label },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Shown(spec, live, wide, cell * cellRatio * spec.h - Between, page, accents)
                        Say(label, Type.Label, lines = 1, align = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Where a page is laid out, for whoever asks where something is on it. It slides as it comes, and what is on it is looked for where it will rest. */
internal class Placed {
    var there: LayoutCoordinates? = null
    val high: Int get() = there?.size?.height ?: 0

    /** The box of the page that this has, or null as long as the page has no place itself. */
    fun box(of: LayoutCoordinates): Rect? = there?.let { Rect(it.localPositionOf(of, Offset.Zero), of.size.toSize()) }
}

/**
 * A widget as it will be on the Home, as large as it is there: on its glass, if its file gives it one or if it isn't read
 * without; else right on the wallpaper, seen through a window of the page that is as large as the widget. Never a larger
 * one around a pane, which would be a frame in a frame.
 *
 * Which of the two is said once ([standIn]): for the wallpaper that is behind it as the page opens, or as it comes into
 * sight at the bottom of it. A pane that comes and goes while the page is scrolled would say nothing of the widget; and
 * that wallpaper goes with it, or one would be seen bare where it isn't read.
 */
@Composable
private fun Shown(spec: WidgetSpec, live: Live, wide: Dp, high: Dp, page: Placed, accents: Boolean) {
    val inset = spec.base.inset(framed = true).dp
    val room = with(LocalDensity.current) { inset.toPx() }
    // As round as one so wide is on the Home.
    val round = spec.base.roundIn(wide.value)
    var box by remember(wide, high) { mutableStateOf<Rect?>(null) }
    // In the box that its parts have here, a little smaller than the one of the Home.
    val stand by standIn(box?.deflate(room), spec, live, accents)
    val said = stand
    val there = animateFloatAsState(if (said == null) 0f else 1f, tween(Motion.STAND), label = "shown")
    Box(
        Modifier
            .size(wide, high)
            .onPlaced {
                // What is farther down than the screen goes comes into sight at the bottom of it.
                if (box == null) box = page.box(it)?.let { at -> at.translate(0f, minOf(page.high - at.bottom, 0f)) }
            }
            // It comes into sight when that is known, a moment after the page: it would change under the eyes.
            .graphicsLayer {
                alpha = there.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            },
    ) {
        if (said == null) return@Box
        if (said.paned(spec.base)) {
            // Flat, as all that lies on the page: beside the windows, which cast no shadow, it would seem to float.
            WidgetView(spec, live, Modifier.fillMaxSize().outlined(squircle(round.dp)), said, lifted = false, round = round)
        } else {
            // The window has moved its parts in as a pane does: what lays itself out is laid out as there, not as far in again and larger.
            Window(high, radius = round.dp, from = box?.topLeft) { WidgetView(spec, live, Modifier.fillMaxSize().padding(inset), said, framed = inset > 0.dp) }
        }
    }
}

/** What a part of the page is about, and right under it in small what there is to know of it. */
@Composable
private fun Titled(title: String, detail: String, modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    GroupTitle(title)
    Say(detail, Type.Small, LocalTheme.current.soft)
}

/** A widget of one's own: from nothing, which is the one thing to do here, or from what someone has sent. */
@Composable
private fun Making(create: () -> Unit, paste: () -> Unit, open: () -> Unit) {
    val button = stringResource(R.string.create_widget)
    val wide = pillWide(button, glyph = true)
    val words = @Composable { modifier: Modifier -> Titled(stringResource(R.string.make_your_own), stringResource(R.string.make_your_own_detail), modifier) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // With large letters the button would leave the words beside it no room to be read.
        if (wide > maxWidth * 0.55f) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                words(Modifier.fillMaxWidth())
                PillButton(button, Modifier.fillMaxWidth(), Glyph.Plus, main = true, onClick = create)
            }
        } else {
            Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 76.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                words(Modifier.weight(1f))
                PillButton(button, glyph = Glyph.Plus, main = true, onClick = create)
            }
        }
    }
    Chips {
        Chip(stringResource(R.string.paste), false, glyph = Glyph.Paste, onClick = paste)
        Chip(stringResource(R.string.open_file), false, glyph = Glyph.Down, onClick = open)
    }
}

/** Where a new widget starts from: something to touch, not an empty pane; and glass only where it is needed, as the ready-made ones have it. */
fun blankWidget() = WidgetSpec(
    w = 2,
    h = 2,
    base = Base(ground = Ground.Auto),
    parts = listOf(Part(PartKind.Text, x = 0.12f, y = 0.32f, w = 0.76f, h = 0.36f, text = "{time}", weight = 400, align = PartAlign.Centre)),
)
