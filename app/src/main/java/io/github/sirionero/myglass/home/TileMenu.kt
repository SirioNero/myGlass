package io.github.sirionero.myglass.home

import android.content.pm.ApplicationInfo
import android.content.pm.ShortcutInfo
import android.graphics.Shader
import android.view.View
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.Shade
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.drawTileEdge
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.Card
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GroupTitle
import io.github.sirionero.myglass.ui.Hairline
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.LocalUnder
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.OnHome
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.Under
import io.github.sirionero.myglass.ui.WordGlyph
import io.github.sirionero.myglass.ui.besideWords
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.readable
import io.github.sirionero.myglass.ui.rememberPush
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.renewed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withTimeoutOrNull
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
    // With the icon of each, read as it would be on the Home: until the menu goes they are drafts, kept nowhere. Null until
    // Android has said how many they are: the menu opens with all its rows, as high as it stays and on the side where it stays.
    val actions by produceState(if (entry == null) emptyList<Action>() else null, entry) {
        if (entry == null) return@produceState
        val asked = async(Dispatchers.IO) { app.apps.shortcuts(entry) }
        // Not for ever: with a phone that has a lot to do it is there without them, and they come to it.
        val all = withTimeoutOrNull(ASKED) { asked.await() } ?: run {
            value = emptyList()
            asked.await()
        }
        // By their names at once: their pictures take a moment more to read.
        value = all.map { Action(it) }
        if (all.isEmpty()) return@produceState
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
    val its = actions ?: return
    // On a Home that is locked the menu keeps what doesn't change it, and has a line that unlocks: it is why the rest isn't there.
    val locked = app.store.settings.value.locked
    val choices = buildList {
        fun change(choice: Choice) {
            if (!locked) add(choice)
        }
        for (one in its) add(Choice((one.info.shortLabel ?: one.info.id).toString(), null, true, one.icon, one.sign) { app.apps.start(one.info) })
        if (spec != null) change(Choice(stringResource(R.string.edit_widget), Glyph.Edit) { state.screen = Screen.Editor(spec, menu.tile.id) })
        // Another size, for whatever widget can have one; and of that of another app, what it lets the Home do with it.
        val held = menu.tile
        val guest = held?.guest
        val info = guest?.let { app.guests.live[it.id] }
        if (held != null && hands.frame.stretches(held)) change(Choice(stringResource(R.string.resize), Glyph.Larger) { hands.frame.choose(held) })
        if (held != null && guest != null && info != null) {
            val behind = app.guests.behind[guest.id]
            if (behind != null && guest.panel.offered(behind.lost, app.guests.tones[guest.id])) {
                change(
                    Choice(stringResource(if (behind.pane == null) R.string.add_glass else R.string.remove_glass), Glyph.Look) {
                        hands.change(held.id) { it.panelled(held.id, guest.panel.turned(behind.lost)) }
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
                    hands.change(held.id) {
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
                change(Choice(stringResource(if (other) R.string.folder_larger else R.string.folder_smaller), if (other) Glyph.Larger else Glyph.Smaller) { hands.change(held.id) { it.grown(held.id, other) } })
            }
            change(Choice(stringResource(R.string.folder_split), Glyph.Split) { hands.split(held.id) })
        }
        if (held?.app != null && from !is Origin.In && hands.company(held).isNotEmpty()) {
            // The menu of the folders comes in the place of this one, with the slab there already and the copy where it was.
            change(Choice(stringResource(R.string.folder_into), Glyph.Folder) { state.filing = menu.copy().also { it.growth.after(menu.growth) } })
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
    // The one that is going away doesn't take another that came meanwhile with it.
    MenuOf(menu, choices, state, hands, screen, carries = true) { if (state.menu === menu) state.menu = null }
}

/** Where an app can be put, for whom doesn't carry it there: into one of the folders, or in a new one with another app that is in view. */
@Composable
fun FilingMenu(menu: Menu, state: HomeState, hands: Hands, looks: Map<String, FolderLook>, here: Map<String, AppEntry>, screen: Size) {
    val tile = menu.tile ?: return
    val choices = hands.company(tile).mapNotNull { one ->
        val text = looks[one.id]?.name ?: here[one.app]?.let { stringResource(R.string.folder_with, it.label) } ?: return@mapNotNull null
        Choice(text, if (one.folder != null) Glyph.Folder else Glyph.Plus) { hands.land(tile, menu.from, Landing.Into(one.id)) }
    }
    MenuOf(menu, choices, state, hands, screen) { if (state.filing === menu) state.filing = null }
}

/** Before a folder leaves the Home with all that is in it: in the middle of the screen, and not across the dock. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LeavingFolder(look: FolderLook, leave: () -> Unit, close: () -> Unit) {
    val theme = LocalTheme.current
    Box(
        Modifier
            .fillMaxSize()
            .background(theme.dimmed)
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

/**
 * The menu of something on the Home, or in the list of all the apps, which has its columns too but no [floor]. One that
 * [carries] has actions which can be put on the Home from it. What it is of is lifted over the slab, but a widget: around
 * that the slab has a hole, and under it the same slab ([UnderMenu]).
 */
@Composable
fun MenuOf(
    menu: Menu,
    choices: List<Choice>,
    state: HomeState,
    hands: Hands,
    screen: Size,
    floor: Float? = hands.floor(menu),
    carries: Boolean = false,
    close: () -> Unit,
) = MenuCard(
    menu.anchor,
    choices,
    screen,
    hands.takeIf { carries },
    Around(floor, hands.columns(menu), menu.picture.takeIf { menu.tile?.isWidget == true }, cornersOf(menu, state), large = menu.tile?.large == true),
    menu.growth,
    lifted(menu, hands),
    stir = { state.stirs++ },
    close = close,
)

/** What gets darker behind a menu or a question. More where it is dark there already, under a light theme too: on a dark photo a little of it is not seen. */
private val Theme.dimmed: Color get() = Color.Black.copy(alpha = if (look.dark || !wallpaperIsLight) 0.34f else 0.20f)

/**
 * What a menu of the Home keeps to: the [floor] that it doesn't lie across, the [columns] that say how wide it is, and the
 * place of a [widget] that it is of, where the slab has a hole, but for the [corners] of its pane. That, and a [large] folder,
 * are [paned]: the menu has their sides, where it can.
 */
private class Around(val floor: Float?, val columns: Columns, val widget: Rect?, val corners: List<Path> = emptyList(), val large: Boolean = false) {
    val paned: Boolean get() = widget != null || large
}

/**
 * Where the slab covers the corners of the hole of a widget that is on a pane: the shadow of that, there in the square of the
 * hole, would be seen there and nowhere else. Not for one with nothing under it, which can draw in its corners: and there what
 * is under it is the same slab already.
 */
@Composable
private fun cornersOf(menu: Menu, state: HomeState): List<Path> {
    val tile = menu.tile?.takeIf { it.isWidget }
    val picture = menu.picture
    val guests = LocalContext.current.myGlass.guests
    val paned = when {
        tile == null -> false
        tile.widget != null -> state.stands.all[tile.id]?.paned(tile.widget.base) == true
        tile.guest != null -> guests.behind[tile.guest.id]?.pane != null
        else -> false
    }
    val corner = LocalTheme.current.own.look.glass.corner
    val radius = with(LocalDensity.current) { if (tile == null || picture == null) 0f else tile.roundIn(picture.width.toDp().value, picture.height.toDp().value).toPx() }
    return remember(paned, picture, radius, corner) { if (!paned || picture == null) emptyList() else cornerPaths(picture, radius, corner) }
}

/** What the slab covers at the corners of a [hole] cut to this [radius] and [corner] ([holeCorners]), as shapes to draw. */
private fun cornerPaths(hole: Rect, radius: Float, corner: Float): List<Path> = holeCorners(hole, radius, corner).map { points ->
    Path().apply {
        moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
        close()
    }
}

/**
 * What the Home goes behind while there is a menu: a slab of the wallpaper as the glass sees it, blurred (the small copy of
 * the [backdrop], which is on the graphics card already for the panes), with the [veil] of the Home on it if it has one, and
 * over that what gets darker, [dimmed]. Rectangles, made paler as they are drawn: no picture of its own, and no blur.
 */
private class Frost(private val backdrop: Backdrop?, val veil: Color?, val dimmed: Color) {
    private var shader: Shader? = null
    private var brush: ShaderBrush? = null

    /**
     * The wallpaper as the glass sees it, read as it is drawn: one that has been let go has a pixel in its place, and nothing here
     * keeps the one before. A brush for it only when it is another.
     */
    val wallpaper: ShaderBrush?
        get() {
            val now = backdrop?.softShader ?: return null
            if (now !== shader) {
                shader = now
                brush = ShaderBrush(now)
            }
            return brush
        }
}

/** The slab under a menu on a Home of this [theme]: the same veil, as much of it as there. */
@Composable
private fun frostOf(theme: Theme) = Frost(LocalBackdrop.current, theme.veils?.let { Color(it.tint).copy(alpha = it.cover) }, theme.dimmed)

private fun DrawScope.drawFrost(frost: Frost, at: Offset, size: Size) {
    if (size.width <= 0f || size.height <= 0f) return
    frost.wallpaper?.let { drawRect(it, at, size) }
    frost.veil?.let { drawRect(it, at, size) }
    drawRect(frost.dimmed, at, size)
}

private fun DrawScope.drawFrost(frost: Frost, piece: Path) {
    frost.wallpaper?.let { drawPath(piece, it) }
    frost.veil?.let { drawPath(piece, it) }
    drawPath(piece, frost.dimmed)
}

private val Tile.isWidget: Boolean get() = widget != null || guest != null

/** The slab of a menu, or a part of it, as much as there is of it: made paler as it is drawn, and not in a picture of its own first. */
private fun Modifier.shade(growth: Growth, drawn: DrawScope.() -> Unit): Modifier = this
    .graphicsLayer {
        alpha = growth.shade
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
    .drawBehind(drawn)

/** How much there is of the thread around a widget of which there is a menu: twice what a Home has that is being changed. */
private const val ASKED_OF = 0.45f

/**
 * While there is a menu of a widget, the slab is behind it too: here, under the pages of the Home, where the one over them has
 * a hole. So whatever the widget shows stays as it was, a minute that passes too, and says whose the menu is; and what it
 * has of nothing shows the same slab as around it, as if it had a pane of it.
 *
 * The edge of one with nothing under it is not much to see, on a light photo as on a dark one: there it has its thread too, in
 * the ink of the names of the apps, and so the menu is seen to be of what is there.
 */
@Composable
internal fun UnderMenu(state: HomeState) {
    val menu = state.menu ?: return
    val tile = menu.tile?.takeIf { it.isWidget } ?: return
    val picture = menu.picture ?: return
    val theme = LocalTheme.current.own
    val guests = LocalContext.current.myGlass.guests
    val spec = tile.widget
    val guest = tile.guest
    val bare = when {
        spec != null -> state.stands.all[tile.id]?.paned(spec.base) != true
        guest != null -> guest.id in guests.live && guests.behind[guest.id]?.pane == null && guests.tones[guest.id]?.bare != false
        else -> false
    }
    val frost = frostOf(theme)
    val round = with(LocalDensity.current) { tile.roundIn(picture.width.toDp().value, picture.height.toDp().value).toPx() }
    val line = remember(theme.onWallpaper) { SolidColor(theme.onWallpaper) }
    Box(
        Modifier.fillMaxSize().shade(menu.growth) {
            drawFrost(frost, picture.topLeft, picture.size)
            // All of it inside the hole: what is out of that is under the other slab, and the sides would have half of it.
            if (bare) drawTileEdge(line, picture.topLeft, picture.size, round, theme.look.glass.corner, THREAD.toPx(), ASKED_OF)
        },
    )
}

/**
 * The slab over all of the screen, with no hole: over the dock too, the field of the list and a folder that is open. Of a
 * widget it has a hole, the place of it, with the same under it: four rectangles around it, and never one shape as large as
 * the screen with a hole in it, of which the graphics card makes a picture first; and if its pane has [corners], the bits of
 * them that are out of it, as small as they are.
 */
private fun DrawScope.drawSlab(frost: Frost, hole: Rect?, corners: List<Path>) {
    if (hole == null) return drawFrost(frost, Offset.Zero, size)
    drawFrost(frost, Offset.Zero, Size(size.width, hole.top))
    drawFrost(frost, Offset(0f, hole.top), Size(hole.left, hole.height))
    drawFrost(frost, Offset(hole.right, hole.top), Size(size.width - hole.right, hole.height))
    drawFrost(frost, Offset(0f, hole.bottom), Size(size.width, size.height - hole.bottom))
    for (piece in corners) drawFrost(frost, piece)
}

/**
 * The copy of what a menu is of, lifted over the slab: drawn by [look] as it is there, in its [picture], with the shadow of
 * icons of this [shape]. It grows [from] the size that it had under the finger. One that isn't seen whole there, half under the
 * field of the list or out of the panel of a folder, is [cut], and fades as the menu goes: if not, all that isn't seen of it
 * would go in an instant.
 */
private class Lift(val picture: Rect, val from: Float, val shape: IconShape, val cut: Boolean, val look: @Composable () -> Unit)

/**
 * The copy of what a [menu] is of, as it is drawn where it is: an app or a folder with its small icons, on the glass it has or
 * flat, as in the dock and in a folder that is open. None of a widget, which is alive and is not drawn twice, nor of a menu of
 * nothing that is seen.
 */
@Composable
private fun lifted(menu: Menu, hands: Hands): Lift? {
    val picture = menu.picture ?: return null
    val tile = menu.tile
    if (tile?.isWidget == true || picture.width < 1f || picture.height < 1f) return null
    val context = LocalContext.current
    val density = LocalDensity.current
    val grid = hands.grid
    val icon = with(density) { grid.icon.toDp() }
    val from = menu.from
    val shape = Shaped.shape(context, LocalTheme.current.home.look.icons)
    // Under a finger it has given way, and goes up from there. With TalkBack, that holds nothing, from its own size.
    val held = remember { context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled != true }
    val within = if (from is Origin.In) hands.opened?.view else picture.under(menu.field)
    val cut = within == null || picture.intersect(within) != picture
    val folder = tile?.folder
    if (tile != null && folder != null) {
        val installed by context.myGlass.apps.all.collectAsState()
        val byKey = iconsByKey(installed.orEmpty())
        val apps = remember(folder, byKey) { folder.apps.mapNotNull(byKey::get) }
        if (apps.isEmpty()) return null
        // As large as on the Home, to the pixel: it is the same picture of its small icons, and not another one.
        val named = when (from) {
            is Origin.In -> true
            Origin.Dock -> hands.shown.dockNames
            else -> hands.shown.names
        }
        val face = faceOf(tile, with(density) { DpSize((grid.cellW * tile.w).toDp(), (grid.cellH * tile.h).toDp()) }, icon, named)
        val flat = from == Origin.Dock
        return Lift(picture, if (held) asMuch(Motion.ICON_GIVES, face.width / icon) else 1f, shape.onGlass, cut) { FolderIcon(apps, face, icon, tile.large, flat = flat) }
    }
    val app = menu.app ?: return null
    // An app of the private space is on its glass, at the end of the list, flat and with no badge: the glass says whose it is.
    // It was held there if the list said where its field ends: the apps found, and those opened more, stay under it, and say
    // nothing. There an app of the space has its badge.
    val spaced = app.secret && tile == null && menu.field > 0f
    // On the glass of a collection it is flat too, in every theme, as it is there.
    val flat = from == Origin.Dock || from is Origin.In || spaced || menu.glass
    return Lift(picture, if (held) Motion.ICON_GIVES else 1f, shape, cut) { AppIcon(app, icon, badge = !spaced, flat = flat) }
}

/**
 * The copy that is lifted, over the slab and under the menu: in the place of what it is of, which a finger may still be holding
 * under the slab and is left as it is. It has no name, and is nothing to who reads the screen. Besides its own shadow it has
 * one more, of being lifted: the same picture of the shadow of an icon ([Shade]), larger and lower.
 */
@Composable
private fun Lifted(lift: Lift, growth: Growth) = OnHome {
    val picture = lift.picture
    val shadow = hexToArgb(LocalTheme.current.small.shadow) ?: 0
    Box(
        Modifier
            // As large as what it is of, to the pixel, and where that is in the window.
            .layout { measurable, _ ->
                val wide = picture.width.roundToInt()
                val high = picture.height.roundToInt()
                val copy = measurable.measure(Constraints.fixed(wide, high))
                layout(wide, high) { copy.place(picture.left.roundToInt(), picture.top.roundToInt()) }
            }
            .clearAndSetSemantics { }
            .graphicsLayer {
                val large = growth.lifted(lift.from)
                scaleX = large
                scaleY = large
                alpha = when {
                    growth.away -> 0f
                    lift.cut && growth.leaving -> growth.seen
                    else -> 1f
                }
                // Faded as it is drawn: no picture of its own, which would cut its shadows at its edge.
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawWithCache {
                val wide = size.width
                val high = size.height
                val top = 3.dp.toPx()
                // As an icon draws its own: the same picture, which the icons of this size and shape have already.
                val cast = Shade.of(Shade.Of(wide, high, 10.dp.toPx(), lift.shape), android.graphics.RectF(0f, top, wide, top + high)) { canvas, blurred ->
                    val points = lift.shape.points(1f)
                    val outline = android.graphics.Path().apply {
                        moveTo(points[0] * wide, top + points[1] * high)
                        for (i in 2 until points.size step 2) lineTo(points[i] * wide, top + points[i + 1] * high)
                        close()
                    }
                    canvas.drawPath(outline, blurred)
                }
                val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
                val drop = LIFT_DROP.toPx()
                val middle = Offset(wide / 2, top + high / 2)
                onDrawBehind {
                    val risen = growth.risen
                    if (risen <= 0f) return@onDrawBehind
                    paint.color = Color(shadow).copy(alpha = LIFT_SHADE * risen).toArgb()
                    drawIntoCanvas {
                        val canvas = it.nativeCanvas
                        canvas.save()
                        canvas.translate(0f, drop * risen)
                        canvas.scale(LIFT_LARGER, LIFT_LARGER, middle.x, middle.y)
                        canvas.drawBitmap(cast.picture, cast.x, cast.y, paint)
                        canvas.restore()
                    }
                }
            },
        propagateMinConstraints = true,
    ) { lift.look() }
}

/** The shadow of being lifted, besides the one that the copy has: as much larger than that, so much lower, and so dark when it is all there. */
private const val LIFT_LARGER = 1.25f
private val LIFT_DROP = 6.dp
private const val LIFT_SHADE = 0.35f

/**
 * A menu that is of nothing on the Home, and from which nothing is carried away. The menu of something as wide as the screen
 * can begin so far [from] the side where one begins to read, where that does, and is no wider than that. What it is of, the
 * [anchor], is seen through the slab where it has corners so [round]: a row that its list has lit while there is its menu, as
 * it is there, and no copy of it.
 */
@Composable
fun MenuCard(anchor: Rect, choices: List<Choice>, screen: Size, from: Int? = null, round: Dp? = null, close: () -> Unit) {
    val radius = round?.let { with(LocalDensity.current) { it.toPx() } }
    // An arc of a circle at each corner, as a rounded rectangle has.
    val corners = remember(anchor, radius) { if (radius == null) emptyList() else cornerPaths(anchor, radius, 2f) }
    MenuCard(anchor, choices, screen, null, null, remember(anchor) { Growth() }, null, from = from, hole = anchor.takeIf { radius != null }, corners = corners, close = close)
}

/**
 * The menu grows out of what was held, on the side where there is room for it ([beside]), and stays on that side. One that is
 * longer than the screen scrolls. The rest of the screen goes behind a slab, and what it is of is [lifted] over that, or seen
 * in a [hole] of it, but for its [corners]: [around] says what there is, on the Home. With the [hands] of it, the actions in it
 * can be carried there.
 *
 * A touch out of it, or Back, sends it away: the copy goes back to its size, and only then the menu is over, and [close]d. A
 * row closes it at once, for what it does. Back [stir]s what it is on.
 */
@Composable
private fun MenuCard(
    anchor: Rect,
    choices: List<Choice>,
    screen: Size,
    hands: Hands?,
    around: Around?,
    growth: Growth,
    lifted: Lift?,
    from: Int? = null,
    hole: Rect? = around?.widget,
    corners: List<Path> = around?.corners.orEmpty(),
    stir: () -> Unit = {},
    close: () -> Unit,
) {
    val theme = LocalTheme.current
    val density = LocalDensity.current
    LaunchedEffect(growth) { growth.comes() }
    val closes by rememberUpdatedState(close)
    val leaving = growth.leaving
    if (leaving) LaunchedEffect(growth) {
        growth.goes(lifted?.from)
        closes()
    }
    // Not for what has gone into the fingers: that one goes away as it did, with the menu.
    BackHandler(enabled = !leaving && !growth.away) {
        stir()
        growth.leave()
    }
    val gap = with(density) { 10.dp.toPx() }
    val apart = with(density) { MENU_APART.dp.toPx() }
    val rtl = LocalConfiguration.current.layoutDirection == View.LAYOUT_DIRECTION_RTL
    // What is seen of it by now: the copy that is lifted, once that is as large as it gets, and not its name, which is under the
    // slab. A widget is seen as it is, in the hole that the slab has for it.
    val held = around?.widget ?: lifted?.picture?.scaled(Motion.HELD) ?: anchor
    // Wider for larger letters, as far as there are columns, or screen; and on the sides of what it is of, or around its middle.
    val sides = around?.columns?.sides(
        held.left..held.right,
        with(density) { (MENU_WIDE * fontScale).dp.toPx() },
        pane = around.paned,
        with(density) { PAGE_SIDE.dp.toPx() }.let { it..screen.width - it },
        with(density) { LITTLE.dp.toPx() },
        rtl,
    ) ?: run {
        // Begun [from] a side, no wider than what it is of, which is as far from the other one: where it would be wider, both its
        // sides are those of that.
        val wide = with(density) { (WIDE * fontScale).coerceAtMost(WIDEST).toPx() }.coerceAtMost(screen.width - (from?.let { it * 2f } ?: (gap * 2.8f)))
        val left = when {
            from == null -> (anchor.center.x - wide / 2).coerceIn(gap * 1.4f, (screen.width - wide - gap * 1.4f).coerceAtLeast(gap * 1.4f))
            rtl -> screen.width - wide - from
            else -> from.toFloat()
        }
        left..left + wide
    }
    val x = sides.start.roundToInt()
    val width = sides.endInclusive.roundToInt() - x
    // Beside that.
    val near = held.inflate(with(density) { (SEEN_APART - MENU_APART).dp.toPx() })
    val side = remember(anchor) { Side() }
    val beside = besideWords()
    val frost = frostOf(theme)
    Box(
        Modifier
            .fillMaxSize()
            .shade(growth) { drawSlab(frost, hole, corners) }
            // On its way out the touches are already for what is under it.
            .then(if (leaving) Modifier else Modifier.pointerInput(growth) { detectTapGestures { growth.leave() } }),
    )
    if (lifted != null) Lifted(lifted, growth)
    Column(
        Modifier
            .layout { measurable, _ ->
                // How high it is its rows say: one that needs two lines for its words is higher than the others.
                val menu = measurable.measure(Constraints(minWidth = width, maxWidth = width, maxHeight = (screen.height - gap * 9).roundToInt()))
                val at = beside(near, menu.height.toFloat(), apart, top = gap * 4, bottom = screen.height - gap * 4, around?.floor, side.below)
                side.below = at.below
                layout(menu.width, menu.height) { menu.place(x, at.top.roundToInt()) }
            }
            .graphicsLayer {
                scaleX = growth.large
                scaleY = growth.large
                alpha = growth.seen
                transformOrigin = TransformOrigin(((anchor.center.x - x) / width).coerceIn(0f, 1f), if (side.below == false) 1f else 0f)
            }
            .glass(readable(Pane.Card.copy(radius = 24.dp, bevel = 14.dp)))
            .padding(vertical = 6.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        for ((index, choice) in choices.withIndex()) {
            // What the app can do, and under a line what is done with it here.
            if (index > 0 && choices[index - 1].isAction && !choice.isAction) {
                Box(Modifier.padding(horizontal = ROW_SIDE)) { CompositionLocalProvider(LocalUnder provides Under.Plane) { Hairline() } }
            }
            val action = choice.action
            // Nothing more is done from one that is on its way out, nor carried away from it.
            val start = {
                if (!growth.leaving) {
                    close()
                    choice.run()
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    // The same from its first frame to its last: a row that changed when its picture comes would lose the touch that is on it.
                    .then(if (choice.isAction && hands != null) Modifier.carried(action.takeUnless { leaving }, hands, start, close) { growth.away = true } else Modifier.press(onClick = start))
                    .heightIn(min = 48.dp)
                    .padding(horizontal = ROW_SIDE, vertical = 6.dp),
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

/** How long, in milliseconds, a menu waits to know how many actions its app has. A phone says it in a few. */
private const val ASKED = 200L

/** How much there is to be seen between a menu and what it is of, in dp, over it as under it: as much for an icon as for a widget. */
private const val SEEN_APART = 12f

/** On which side of what it is of a menu came, once it has been laid out. */
private class Side(var below: Boolean? = null)

/** How wide a menu is that is beside no column, and how much wider it gets for larger letters. */
private val WIDE = 256.dp
private val WIDEST = 320.dp

/** How far the words of a row are from the side of the menu. */
private val ROW_SIDE = 18.dp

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
