package io.github.sirionero.myglass.home

import android.content.pm.ApplicationInfo
import android.content.pm.ShortcutInfo
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.guest.Cells
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.readable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class Choice(val text: String, val glyph: Glyph?, val run: () -> Unit)

@Composable
fun TileMenu(menu: Menu, state: HomeState, screen: Size) {
    val context = LocalContext.current
    val app = context.myGlass
    val entry = menu.app
    val spec = menu.tile?.widget
    val shortcuts by produceState<List<ShortcutInfo>>(emptyList(), entry) {
        value = if (entry == null) emptyList() else withContext(Dispatchers.IO) { app.apps.shortcuts(entry) }
    }
    val choices = buildList {
        for (one in shortcuts) add(Choice((one.shortLabel ?: one.id).toString(), null) { app.apps.start(one) })
        if (spec != null) add(Choice(stringResource(R.string.edit_widget), Glyph.Edit) { state.screen = Screen.Editor(spec, menu.tile.id) })
        // A widget of another app: what it lets the Home do with it.
        val held = menu.tile
        val guest = held?.guest
        val info = guest?.let { app.guests.live[it.id] }
        val grid = state.grid
        if (held != null && guest != null && info != null) {
            if (grid != null && app.guests.wants(info).resizable(Cells(held.w, held.h), grid)) {
                add(Choice(stringResource(R.string.resize), Glyph.Widget) { state.sizing = held.id })
            }
            val behind = app.guests.behind[guest.id]
            if (behind != null) {
                add(
                    Choice(stringResource(if (behind.pane == null) R.string.add_glass else R.string.remove_glass), Glyph.Look) {
                        app.store.changeHome { it.panelled(held.id, guest.panel.turned(behind.lost)) }
                    },
                )
            }
            if (app.guests.hasSettings(guest.id)) {
                add(Choice(stringResource(R.string.widget_settings), Glyph.Edit) { context.activity()?.let { app.guests.openSettings(it, guest.id) } })
            }
        }
        add(Choice(stringResource(R.string.edit_home), Glyph.Home) { state.editing = true })
        val tile = menu.tile
        if (tile != null) {
            add(
                Choice(stringResource(if (menu.inDock) R.string.remove_dock else R.string.remove_home), Glyph.Minus) {
                    app.store.changeHome { if (menu.inDock) it.fromDock(tile.app.orEmpty()) else it.remove(tile.id) }
                },
            )
        }
        if (entry != null) addAll(aboutApp(entry))
    }
    MenuCard(menu.anchor, choices, screen) { state.menu = null }
}

@Composable
fun aboutApp(entry: AppEntry): List<Choice> {
    val apps = LocalContext.current.myGlass.apps
    val own = entry.info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0
    return buildList {
        add(Choice(stringResource(R.string.app_info), Glyph.Info) { apps.details(entry) })
        if (own) add(Choice(stringResource(R.string.uninstall), Glyph.Trash) { apps.uninstall(entry) })
    }
}

/** The menu grows out of what was held, on the side where there is room. */
@Composable
fun MenuCard(anchor: Rect, choices: List<Choice>, screen: Size, close: () -> Unit) {
    val theme = LocalTheme.current
    val density = LocalDensity.current
    val open = remember { Animatable(0f) }
    LaunchedEffect(Unit) { open.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 520f)) }
    val width = with(density) { 250.dp.toPx() }
    val height = with(density) { (choices.size * 48 + 12).dp.toPx() }
    val gap = with(density) { 10.dp.toPx() }
    val below = anchor.bottom + gap + height < screen.height - gap * 4
    val x = (anchor.center.x - width / 2).coerceIn(gap * 1.4f, (screen.width - width - gap * 1.4f).coerceAtLeast(gap * 1.4f))
    val y = if (below) anchor.bottom + gap else (anchor.top - gap - height).coerceAtLeast(gap * 4)
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = open.value.coerceIn(0f, 1f) }
            .background(Color.Black.copy(alpha = if (theme.look.dark) 0.34f else 0.14f))
            .pointerInput(Unit) { detectTapGestures { close() } },
    )
    Column(
        Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .width(250.dp)
            .graphicsLayer {
                val s = 0.7f + 0.3f * open.value
                scaleX = s
                scaleY = s
                alpha = open.value.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(((anchor.center.x - x) / width).coerceIn(0f, 1f), if (below) 0f else 1f)
            }
            .glass(readable(Pane.Card.copy(radius = 24.dp, bevel = 14.dp)))
            .padding(vertical = 6.dp),
    ) {
        for (choice in choices) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .press {
                        close()
                        choice.run()
                    }
                    .height(48.dp)
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Say(choice.text, lines = 1, modifier = Modifier.weight(1f))
                if (choice.glyph != null) GlyphIcon(choice.glyph, theme.soft, size = 20.dp)
            }
        }
    }
}
