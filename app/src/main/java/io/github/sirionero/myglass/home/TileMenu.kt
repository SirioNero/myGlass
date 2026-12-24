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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import io.github.sirionero.myglass.ui.Card
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.readable
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.renewed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class Choice(val text: String, val glyph: Glyph?, val run: () -> Unit)

@Composable
fun TileMenu(menu: Menu, state: HomeState, hands: Hands, screen: Size) {
    val context = LocalContext.current
    val app = context.myGlass
    val entry = menu.app
    val spec = menu.tile?.widget
    val shortcuts by produceState<List<ShortcutInfo>>(emptyList(), entry) {
        value = if (entry == null) emptyList() else withContext(Dispatchers.IO) { app.apps.shortcuts(entry) }
    }
    // On a Home that is locked the menu keeps what doesn't change it, and has a line that unlocks: it is why the rest isn't there.
    val locked = app.store.settings.value.locked
    val choices = buildList {
        fun change(choice: Choice) {
            if (!locked) add(choice)
        }
        for (one in shortcuts) add(Choice((one.shortLabel ?: one.id).toString(), null) { app.apps.start(one) })
        if (spec != null) change(Choice(stringResource(R.string.edit_widget), Glyph.Edit) { state.screen = Screen.Editor(spec, menu.tile.id) })
        // A widget of another app: what it lets the Home do with it.
        val held = menu.tile
        val guest = held?.guest
        val info = guest?.let { app.guests.live[it.id] }
        val grid = state.grid
        if (held != null && guest != null && info != null) {
            if (grid != null && app.guests.wants(info).resizable(Cells(held.w, held.h), grid)) {
                change(Choice(stringResource(R.string.resize), Glyph.Widget) { state.sizing = held.id })
            }
            val behind = app.guests.behind[guest.id]
            if (behind != null) {
                change(
                    Choice(stringResource(if (behind.pane == null) R.string.add_glass else R.string.remove_glass), Glyph.Look) {
                        app.store.changeHome { it.panelled(held.id, guest.panel.turned(behind.lost)) }
                    },
                )
            }
            if (app.guests.hasSettings(guest.id)) {
                add(Choice(stringResource(R.string.widget_settings), Glyph.Edit) { context.activity()?.let { app.guests.openSettings(it, guest.id) } })
            }
        }
        // A widget of myGlass, but one that is all a colour: the glass under it is there, or isn't, as the user wants it.
        val stand = held?.let { state.stands[it.id] }
        if (held != null && spec != null && stand != null && spec.base.ground != Ground.Colour) {
            val there = stand.paned(spec.base)
            add(
                Choice(stringResource(if (there) R.string.remove_glass else R.string.add_glass), Glyph.Look) {
                    app.store.changeHome {
                        // One that is still as it was published becomes what it is now, when its glass is taken away.
                        (if (there) it.renewed(app.renewed, held.id) else it).panelled(held.id, held.panel.turned(stand.lost))
                    }
                },
            )
        }
        val from = menu.from
        if (held?.folder != null) {
            // A touch on a large one may find an app: this is always the folder.
            if (held.large) add(Choice(stringResource(R.string.open), Glyph.Folder) { hands.unfold.open(held.id) })
            change(Choice(stringResource(R.string.rename), Glyph.Edit) { hands.unfold.open(held.id, naming = true) })
            if (from == Origin.Page) {
                val other = !held.large
                change(Choice(stringResource(if (other) R.string.folder_larger else R.string.folder_smaller), if (other) Glyph.Larger else Glyph.Smaller) { app.store.changeHome { it.grown(held.id, other) } })
            }
            change(Choice(stringResource(R.string.folder_split), Glyph.Widget) { hands.split(held.id) })
        }
        if (held?.app != null && from !is Origin.In && hands.company(held).isNotEmpty()) {
            change(Choice(stringResource(R.string.folder_into), Glyph.Folder) { state.filing = menu })
        }
        change(Choice(stringResource(R.string.edit_home), Glyph.Home) { state.editing = true })
        if (locked) add(Choice(stringResource(R.string.home_locked), Glyph.Unlock) { app.store.change { it.copy(locked = false) } })
        if (held != null) {
            val away = when (from) {
                Origin.Page -> R.string.remove_home
                Origin.Dock -> R.string.remove_dock
                is Origin.In -> R.string.folder_out
            }
            change(Choice(stringResource(away), Glyph.Minus) { hands.remove(held, from) })
        }
        if (entry != null) addAll(aboutApp(entry))
    }
    MenuCard(menu.anchor, choices, screen) { state.menu = null }
}

/** Where an app can be put, for whom doesn't carry it there: into one of the folders, or in a new one with another app that is in view. */
@Composable
fun FilingMenu(menu: Menu, state: HomeState, hands: Hands, looks: Map<String, FolderLook>, here: Map<String, AppEntry>, screen: Size) {
    val tile = menu.tile ?: return
    val choices = hands.company(tile).mapNotNull { one ->
        val text = looks[one.id]?.name ?: here[one.app]?.let { stringResource(R.string.folder_with, it.label) } ?: return@mapNotNull null
        Choice(text, if (one.folder != null) Glyph.Folder else Glyph.Plus) { hands.land(tile, menu.from, Landing.Into(one.id)) }
    }
    MenuCard(menu.anchor, choices, screen) { state.filing = null }
}

/** Before a folder leaves the Home with all that is in it. */
@Composable
fun LeavingFolder(look: FolderLook, leave: () -> Unit, close: () -> Unit) {
    val theme = LocalTheme.current
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (theme.look.dark) 0.34f else 0.14f))
            .pointerInput(Unit) { detectTapGestures { close() } }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
    ) {
        Card(Modifier.align(Alignment.BottomCenter).pointerInput(Unit) { detectTapGestures { } }) {
            Say(stringResource(R.string.folder_remove, look.name), Type.Head)
            Say(stringResource(R.string.folder_remove_detail), Type.Small, theme.soft)
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(stringResource(R.string.cancel), onClick = close)
                PillButton(stringResource(R.string.remove), main = true) {
                    close()
                    leave()
                }
            }
        }
    }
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

/** The menu grows out of what was held, on the side where there is room. One that is longer than the screen scrolls. */
@Composable
fun MenuCard(anchor: Rect, choices: List<Choice>, screen: Size, close: () -> Unit) {
    val theme = LocalTheme.current
    val density = LocalDensity.current
    val open = remember { Animatable(0f) }
    LaunchedEffect(Unit) { open.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 520f)) }
    val width = with(density) { 250.dp.toPx() }
    val gap = with(density) { 10.dp.toPx() }
    val height = with(density) { (choices.size * 48 + 12).dp.toPx() }.coerceAtMost(screen.height - gap * 9)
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
            .heightIn(max = with(density) { height.toDp() })
            .padding(vertical = 6.dp)
            .verticalScroll(rememberScrollState()),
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
