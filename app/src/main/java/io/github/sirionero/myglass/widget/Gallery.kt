package io.github.sirionero.myglass.widget

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.guest.Cells
import io.github.sirionero.myglass.guest.Offer
import io.github.sirionero.myglass.guest.Offers
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.ui.Block
import io.github.sirionero.myglass.ui.Chip
import io.github.sirionero.myglass.ui.Chips
import io.github.sirionero.myglass.ui.Exchange
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Page
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.Under
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.rememberFilePicker

/**
 * The ready-made widgets, drawn as they will be, and the ways to make another one. The widgets of the other apps are
 * a touch away, at the top: under all this they would be at the end of a long page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Gallery(
    live: Live,
    cellRatio: Float,
    add: (WidgetSpec) -> Unit,
    create: (WidgetSpec) -> Unit,
    grid: CellGrid,
    guest: (Offer, Cells) -> Unit,
    close: () -> Unit,
) = Page(stringResource(R.string.widgets), close, Under.Wallpaper) {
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
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton(stringResource(R.string.widgets_ours), Modifier.weight(1f).semantics { selected = !theirs }, main = !theirs) { theirs = false }
            PillButton(stringResource(R.string.guest_apps), Modifier.weight(1f).semantics { selected = theirs }, main = theirs) { theirs = true }
        }
    }
    if (theirs) {
        Offers(grid, guest)
        return@Page
    }
    Block(stringResource(R.string.make_your_own)) {
        Say(stringResource(R.string.make_your_own_detail), Type.Small, LocalTheme.current.soft)
        PillButton(stringResource(R.string.create_widget), Modifier.fillMaxWidth(), Glyph.Plus, main = true) { create(blankWidget()) }
        Chips {
            Chip(stringResource(R.string.paste), false, glyph = Glyph.Paste) { take(Exchange.clipboard(context)) }
            Chip(stringResource(R.string.open_file), false, glyph = Glyph.Down) { pick() }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cell = (maxWidth - 1.dp) / grid.cols
        FlowRow(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (ready in context.myGlass.widgets) {
                val spec = ready.spoken(language)
                val label = spec.label(language)
                // As wide as it will be on the Home, where a page may have fewer columns than it asks for.
                val wide = cell * minOf(spec.w, grid.cols)
                Column(
                    Modifier.width(wide).press { add(spec) }.semantics { contentDescription = label },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(Modifier.size(wide, cell * cellRatio * spec.h).padding(6.dp)) { WidgetView(spec, live, Modifier.matchParentSize(), Stand.shown(spec.base)) }
                    Say(label, Type.Label, LocalTheme.current.onWallpaper, lines = 1, align = TextAlign.Center)
                }
            }
        }
    }
}

/** Where a new widget starts from: something to touch, not an empty pane; and glass only where it is needed, as the ready-made ones have it. */
fun blankWidget() = WidgetSpec(
    w = 2,
    h = 2,
    base = Base(ground = Ground.Auto),
    parts = listOf(Part(PartKind.Text, x = 0.12f, y = 0.32f, w = 0.76f, h = 0.36f, text = "{time}", weight = 400, align = PartAlign.Centre)),
)
