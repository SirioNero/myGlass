package io.github.sirionero.myglass.home

import android.content.pm.ApplicationInfo
import android.content.pm.ShortcutInfo
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.ui.Card
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GroupTitle
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.WordGlyph
import io.github.sirionero.myglass.ui.besideWords
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.readable
import io.github.sirionero.myglass.ui.rememberPush
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.renewed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Something to do, in a menu. What [isAction] of an app has its own icon in place of a [glyph]: the [action] as it would
 * be on the Home, where it can be carried from here, or, for nearly all of them, its drawing alone: a [sign] as those of the
 * other rows. Its name is there first, and its picture a moment later.
 */
class Choice(val text: String, val glyph: Glyph?, val isAction: Boolean = false, val action: AppEntry? = null, val sign: ImageBitmap? = null, val run: () -> Unit)

/** What Android says of an action of an app, and what was read of it: its icon, and that as a sign if it is one. */
private class Action(val info: ShortcutInfo, val icon: AppEntry? = null, val sign: ImageBitmap? = null)

@Composable
fun TileMenu(menu: Menu, state: HomeState, hands: Hands, screen: Size) {
    val context = LocalContext.current
    val app = context.myGlass
    val entry = menu.app
    val spec = menu.tile?.toEdit
    val look = LocalTheme.current.look.icons
    val plates = LocalTheme.current.home.iconPlates
    val shape = Shaped.shape(context, look)
    val beside = besideWords()
    // With the icon of each, read as it would be on the Home: until the menu goes they are drafts, kept nowhere.
    val actions by produceState<List<Action>>(emptyList(), entry) {
        if (entry == null) return@produceState
        val all = withContext(Dispatchers.IO) { app.apps.shortcuts(entry) }
        if (all.isEmpty()) return@produceState
        // By their names at once, as the menu has always had them: their pictures take a moment more to read.
        value = all.map { Action(it) }
        val icons = app.apps.pins.drafts(all)
        try {
            value = all.zip(icons) { one, icon -> Action(one, icon, icon?.let { app.apps.pins.sign(it, beside) }) }
            // Drawn also as large as on the Home, away from here: one that is picked up is in the fingers at once.
            val side = hands.grid.icon.roundToInt()
            if (side > 1) for (icon in icons) if (icon != null) Shaped.icon(context, icon, look, plates, side, shape)
            awaitCancellation()
        } finally {
            app.apps.pins.done(icons)
        }
    }
    // On a Home that is locked the menu keeps what doesn't change it, and has a line that unlocks: it is why the rest isn't there.
    val locked = app.store.settings.value.locked
    val choices = buildList {
        fun change(choice: Choice) {
            if (!locked) add(choice)
        }
        for (one in actions) add(Choice((one.info.shortLabel ?: one.info.id).toString(), null, true, one.icon, one.sign) { app.apps.start(one.info) })
        if (spec != null) change(Choice(stringResource(R.string.edit_widget), Glyph.Edit) { state.screen = Screen.Editor(spec, menu.tile.id) })
        // Another size, for whatever widget can have one; and of that of another app, what it lets the Home do with it.
        val held = menu.tile
        val guest = held?.guest
        val info = guest?.let { app.guests.live[it.id] }
        if (held != null && hands.frame.stretches(held)) change(Choice(stringResource(R.string.resize), Glyph.Larger) { hands.frame.choose(held) })
        if (held != null && guest != null && info != null) {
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
        val stand = held?.let { state.stands.all[it.id] }
        if (held != null && spec != null && stand != null && spec.base.ground != Ground.Colour) {
            val there = stand.paned(spec.base)
            change(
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
            change(Choice(stringResource(R.string.folder_split), Glyph.Split) { hands.split(held.id) })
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
                Origin.Menu -> R.string.remove_home
            }
            change(Choice(stringResource(away), Glyph.Remove) { hands.remove(held, from) })
        }
        if (entry != null) addAll(aboutApp(entry))
    }
    MenuCard(menu.anchor, choices, screen, hands, hands.floor(menu)) { state.menu = null }
}

/** Where an app can be put, for whom doesn't carry it there: into one of the folders, or in a new one with another app that is in view. */
@Composable
fun FilingMenu(menu: Menu, state: HomeState, hands: Hands, looks: Map<String, FolderLook>, here: Map<String, AppEntry>, screen: Size) {
    val tile = menu.tile ?: return
    val choices = hands.company(tile).mapNotNull { one ->
        val text = looks[one.id]?.name ?: here[one.app]?.let { stringResource(R.string.folder_with, it.label) } ?: return@mapNotNull null
        Choice(text, if (one.folder != null) Glyph.Folder else Glyph.Plus) { hands.land(tile, menu.from, Landing.Into(one.id)) }
    }
    MenuCard(menu.anchor, choices, screen, null, hands.floor(menu)) { state.filing = null }
}

/** Before a folder leaves the Home with all that is in it: in the middle of the screen, and not across the dock. */
@OptIn(ExperimentalLayoutApi::class)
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
        Card(Modifier.align(Alignment.Center).widthIn(max = 320.dp).pointerInput(Unit) { detectTapGestures { } }) {
            GroupTitle(stringResource(R.string.folder_remove, look.name))
            Say(stringResource(R.string.folder_remove_detail), Type.Small, theme.soft)
            // With large letters one is under the other, and both are whole.
            FlowRow(Modifier.align(Alignment.End), Arrangement.spacedBy(10.dp, Alignment.End), Arrangement.spacedBy(10.dp)) {
                PillButton(stringResource(R.string.cancel), onClick = close)
                PillButton(stringResource(R.string.remove), main = true) {
                    close()
                    leave()
                }
            }
        }
    }
}

/** What there is to know of an app, and to do with it. Of a shortcut, the app it comes from: that one is not uninstalled from here. */
@Composable
fun aboutApp(entry: AppEntry): List<Choice> {
    val apps = LocalContext.current.myGlass.apps
    val pin = entry.pin
    if (pin != null) return listOf(Choice(stringResource(R.string.pin_app_info, pin.from), Glyph.Info) { apps.details(entry) })
    val own = entry.info?.applicationInfo?.let { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 } == true
    return buildList {
        add(Choice(stringResource(R.string.app_info), Glyph.Info) { apps.details(entry) })
        if (own) add(Choice(stringResource(R.string.uninstall), Glyph.Trash) { apps.uninstall(entry) })
    }
}

/** A menu from which nothing is carried away. */
@Composable
fun MenuCard(anchor: Rect, choices: List<Choice>, screen: Size, close: () -> Unit) = MenuCard(anchor, choices, screen, null, null, null, close)

/**
 * The menu grows out of what was held, on the side where there is room before the [floor], if there is one ([beside]). One
 * that is longer than the screen scrolls. With the [hands] of the Home, the actions in it can be carried there. The menu of
 * something as wide as the screen can begin so far from its [side], the one where one begins to read.
 */
@Composable
fun MenuCard(anchor: Rect, choices: List<Choice>, screen: Size, hands: Hands?, floor: Float?, side: Int? = null, close: () -> Unit) {
    val theme = LocalTheme.current
    val density = LocalDensity.current
    val open = remember { Animatable(0f) }
    // An action has gone into the fingers: the menu is not seen any more, but it is there until they let go.
    var away by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { open.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 520f)) }
    val gap = with(density) { 10.dp.toPx() }
    val apart = with(density) { MENU_APART.dp.toPx() }
    // Wider for larger letters, as far as there is screen.
    val width = with(density) { (WIDE * fontScale).coerceAtMost(WIDEST).toPx() }.coerceAtMost(screen.width - gap * 2.8f)
    val x = when {
        side == null -> (anchor.center.x - width / 2).coerceIn(gap * 1.4f, (screen.width - width - gap * 1.4f).coerceAtLeast(gap * 1.4f))
        LocalLayoutDirection.current == LayoutDirection.Rtl -> screen.width - width - side
        else -> side.toFloat()
    }
    var below by remember { mutableStateOf(true) }
    val beside = besideWords()
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = if (away) 0f else open.value.coerceIn(0f, 1f)
                // One colour, and as large as the screen: made paler as it is drawn, not in a picture of its own first.
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .background(Color.Black.copy(alpha = if (theme.look.dark) 0.34f else 0.14f))
            .pointerInput(Unit) { detectTapGestures { close() } },
    )
    Column(
        Modifier
            .layout { measurable, _ ->
                // How high it is its rows say: one that needs two lines for its words is higher than the others.
                val wide = width.roundToInt()
                val menu = measurable.measure(Constraints(minWidth = wide, maxWidth = wide, maxHeight = (screen.height - gap * 9).roundToInt()))
                val at = beside(anchor, menu.height.toFloat(), apart, top = gap * 4, bottom = screen.height - gap * 4, floor)
                below = at.below
                layout(menu.width, menu.height) { menu.place(x.roundToInt(), at.top.roundToInt()) }
            }
            .graphicsLayer {
                val s = 0.7f + 0.3f * open.value
                scaleX = s
                scaleY = s
                alpha = if (away) 0f else open.value.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(((anchor.center.x - x) / width).coerceIn(0f, 1f), if (below) 0f else 1f)
            }
            .glass(readable(Pane.Card.copy(radius = 24.dp, bevel = 14.dp)))
            .padding(vertical = 6.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        for (choice in choices) {
            val action = choice.action
            val start = {
                close()
                choice.run()
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    // The same from its first frame to its last: a row that changed when its picture comes would lose the touch that is on it.
                    .then(if (choice.isAction && hands != null) Modifier.carried(action, hands, start, close) { away = true } else Modifier.press(onClick = start))
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Say(choice.text, lines = 2, modifier = Modifier.weight(1f))
                // As wide in every row, and before there is a picture in it.
                if (choice.isAction || choice.glyph != null) Box(Modifier.size(SIGN * beside), Alignment.Center) {
                    when {
                        choice.sign != null -> Image(choice.sign, null, contentScale = ContentScale.None, colorFilter = ColorFilter.tint(theme.soft))
                        // Whose it is the menu says already: it is the one of that app. Flat, as what is on a pane; and a
                        // little larger than a sign, around the same middle.
                        action != null -> AppIcon(action, ACTION * beside, Modifier.requiredSize(ACTION * beside), badge = false, flat = true)
                        choice.glyph != null -> WordGlyph(choice.glyph, theme.soft, SIGN)
                    }
                }
            }
        }
    }
}

/** How wide a menu is, and how much wider it gets for larger letters. On most phones the first is as wide as three icons side by side. */
private val WIDE = 256.dp
private val WIDEST = 320.dp

/** The column of the signs in a menu, and the icon of an action that is a picture. */
private val SIGN = 20.dp
private val ACTION = 24.dp

/** How small the row of an action gets under a finger: as the other rows do, see Modifier.press. */
private const val ROW_GIVES = 0.94f

/**
 * A row of a menu that is an [action] of an app, which is null until it is read as an icon. A tap [start]s it, as it
 * does for the other rows; held and then moved it goes into the fingers, to be put on the Home, and the menu goes
 * [away]. For whom doesn't touch the screen that way, the row says that there is a second thing to do with it, which puts
 * it on the Home.
 */
@Composable
private fun Modifier.carried(action: AppEntry?, hands: Hands, start: () -> Unit, close: () -> Unit, away: () -> Unit): Modifier {
    val spot = remember { Placed() }
    val push = rememberPush(ROW_GIVES)
    val icon by rememberUpdatedState(action)
    val starts by rememberUpdatedState(start)
    val closes by rememberUpdatedState(close)
    val leaves by rememberUpdatedState(away)
    val touch = remember(hands) { hands.action({ icon }, { spot.bounds }, { starts() }) { leaves() } }
    val add = stringResource(R.string.add_home)
    return this
        .onPlaced { spot.there = it }
        .graphicsLayer {
            scaleX = push.scale
            scaleY = push.scale
        }
        .semantics(mergeDescendants = true) {
            role = Role.Button
            onClick {
                starts()
                true
            }
            customActions = listOf(
                CustomAccessibilityAction(add) {
                    val read = icon ?: return@CustomAccessibilityAction false
                    hands.addAction(read)
                    closes()
                    true
                },
            )
        }
        .pointerInput(hands) { tileGestures({ false }, touch) { push } }
}
