package io.github.sirionero.myglass.home

import android.content.pm.ApplicationInfo
import android.content.pm.ShortcutInfo
import android.view.View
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.glass.panePoints
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.ui.Card
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GroupTitle
import io.github.sirionero.myglass.ui.Hairline
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.LocalUnder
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
            change(Choice(stringResource(R.string.folder_into), Glyph.Folder) { state.filing = menu.copy() })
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
    MenuOf(menu, choices, state, hands, screen, carries = true) { state.menu = null }
}

/** Where an app can be put, for whom doesn't carry it there: into one of the folders, or in a new one with another app that is in view. */
@Composable
fun FilingMenu(menu: Menu, state: HomeState, hands: Hands, looks: Map<String, FolderLook>, here: Map<String, AppEntry>, screen: Size) {
    val tile = menu.tile ?: return
    val choices = hands.company(tile).mapNotNull { one ->
        val text = looks[one.id]?.name ?: here[one.app]?.let { stringResource(R.string.folder_with, it.label) } ?: return@mapNotNull null
        Choice(text, if (one.folder != null) Glyph.Folder else Glyph.Plus) { hands.land(tile, menu.from, Landing.Into(one.id)) }
    }
    MenuOf(menu, choices, state, hands, screen) { state.filing = null }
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

/** The menu of something on the Home, or in the list of all the apps, which has its columns too but no [floor]. One that [carries] has actions which can be put on the Home from it. */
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
) = MenuCard(menu.anchor, choices, screen, hands.takeIf { carries }, Around(floor, hands.columns(menu), lit(menu, hands)), menu.growth, close = close)

/** What gets darker behind a menu or a question. More where it is dark there already, under a light theme too: on a dark photo a little of it is not seen. */
private val Theme.dimmed: Color get() = Color.Black.copy(alpha = if (look.dark || !wallpaperIsLight) 0.34f else 0.20f)

/** What a menu of the Home keeps to: the [floor] that it doesn't lie across, the [columns] on whose lines it has its sides, and what stays [lit] behind it. */
private class Around(val floor: Float?, val columns: Columns, val lit: Lit?)

/**
 * What stays as it is while there is a menu of it, and all the rest gets darker: a [box] of whole pixels, and what of that is
 * [outside] its outline, in a few small pieces. The shade is never one shape as large as the screen with a hole in it: of such
 * a thing the graphics card makes a picture first, as large as the screen too.
 */
private class Lit(val box: Rect, val outside: List<Path>)

/** The [picture] of something cut to the outline that these [points] go around, from its corner. Of what scrolls only the part [within] there is seen. */
private fun litOf(picture: Rect, points: FloatArray, within: Rect): Lit? {
    val box = picture.intersect(within)
    if (box.width < 1f || box.height < 1f) return null
    val outline = Path().apply {
        moveTo(picture.left + points[0], picture.top + points[1])
        for (i in 2 until points.size step 2) lineTo(picture.left + points[i], picture.top + points[i + 1])
        close()
    }
    val across = (picture.left + picture.width / 2).roundToInt().toFloat()
    // Its middle, or where what is seen of it ends if that is not as far: nothing out of the box gets darker twice.
    val down = (picture.top + picture.height / 2).roundToInt().toFloat().coerceIn(box.top, box.bottom)
    val quarters = listOf(Rect(box.topLeft, Offset(across, down)), Rect(across, box.top, box.right, down), Rect(box.left, down, across, box.bottom), Rect(Offset(across, down), box.bottomRight))
    return Lit(box, quarters.filterNot { it.isEmpty }.map { Path.combine(PathOperation.Difference, Path().apply { addRect(it) }, outline) }.filterNot { it.isEmpty })
}

/** What a [menu] is of, cut as it is on the Home: an icon or a folder. All the place of a widget: what is dark there is under it, see [UnderMenu]. */
@Composable
private fun lit(menu: Menu, hands: Hands): Lit? {
    val picture = menu.picture ?: return null
    val theme = LocalTheme.current
    val tile = menu.tile
    val glass = theme.look.icons == IconLook.Glass
    val shape = Shaped.shape(LocalContext.current, theme.look.icons)
    val corner = theme.look.glass.corner
    val round = with(LocalDensity.current) { tile?.round?.toPx() ?: 0f }
    val within = hands.opened?.view?.takeIf { menu.from is Origin.In } ?: picture.under(menu.field)
    return remember(menu, within, glass, shape, corner, round) {
        if (tile?.isWidget == true) return@remember Lit(picture, emptyList())
        val points = when {
            tile?.large == true -> panePoints(picture.width, picture.height, round, corner)
            tile?.folder != null -> panePoints(picture.width, picture.height, picture.width * (shape.onGlass.radius ?: 0.5f), corner)
            glass -> panePoints(picture.width, picture.height, picture.width * (shape.radius ?: 0.5f), corner)
            else -> shape.points(picture.width)
        }
        litOf(picture, points, within)
    }
}

private val Tile.isWidget: Boolean get() = widget != null || guest != null

/** The shade of a menu, or a part of it, as much as there is of it: one colour, made paler as it is drawn and not in a picture of its own first. */
private fun Modifier.shade(growth: Growth, drawn: DrawScope.() -> Unit): Modifier = this
    .graphicsLayer {
        alpha = growth.seen
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
    .drawBehind(drawn)

/** How much there is of the thread around a widget of which there is a menu: twice what a Home has that is being changed. */
private const val ASKED_OF = 0.45f

/**
 * While there is a menu of a widget, the wallpaper gets darker behind it too: here, under the pages of the Home, where the shade
 * over them has a hole. So whatever the widget shows stays as it was, a minute that passes too, and says whose the menu is;
 * and one with nothing of its own under it has no box of light around it, as if it had a pane.
 *
 * Where the names of the apps are dark that is not much to see: there such a widget has its thread too.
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
    val dimmed = theme.dimmed
    val edge = Squircle(with(LocalDensity.current) { tile.roundIn(picture.width.toDp().value, picture.height.toDp().value) }, theme.look.glass.corner)
    Box(
        Modifier.fillMaxSize().shade(menu.growth) {
            drawRect(dimmed, picture.topLeft, picture.size)
            if (bare && theme.wallpaperIsLight) translate(picture.left, picture.top) {
                drawOutline(edge.createOutline(picture.size, layoutDirection, this), theme.onWallpaper, ASKED_OF, Stroke(THREAD.toPx()))
            }
        },
    )
}

private fun DrawScope.drawDimmed(colour: Color, lit: Lit?) {
    val box = lit?.box ?: return drawRect(colour)
    drawRect(colour, size = Size(size.width, box.top))
    drawRect(colour, Offset(0f, box.top), Size(box.left, box.height))
    drawRect(colour, Offset(box.right, box.top), Size(size.width - box.right, box.height))
    drawRect(colour, Offset(0f, box.bottom), Size(size.width, size.height - box.bottom))
    for (piece in lit.outside) drawPath(piece, colour)
}

/**
 * A menu that is of nothing on the Home, and from which nothing is carried away. The menu of something as wide as the screen
 * can begin so far [from] the side where one begins to read.
 */
@Composable
fun MenuCard(anchor: Rect, choices: List<Choice>, screen: Size, from: Int? = null, close: () -> Unit) =
    MenuCard(anchor, choices, screen, null, null, remember { Growth() }, from, close)

/**
 * The menu grows out of what was held, on the side where there is room for it ([beside]), and stays on that side. One that is
 * longer than the screen scrolls. What it is of stays as it was, and the rest of the screen gets darker: [around] says what
 * there is, on the Home. With the [hands] of it, the actions in it can be carried there.
 */
@Composable
private fun MenuCard(anchor: Rect, choices: List<Choice>, screen: Size, hands: Hands?, around: Around?, growth: Growth, from: Int? = null, close: () -> Unit) {
    val theme = LocalTheme.current
    val density = LocalDensity.current
    LaunchedEffect(growth) { growth.comes() }
    val gap = with(density) { 10.dp.toPx() }
    val apart = with(density) { MENU_APART.dp.toPx() }
    val rtl = LocalConfiguration.current.layoutDirection == View.LAYOUT_DIRECTION_RTL
    // Wider for larger letters, as far as there are columns, or screen.
    val sides = around?.columns?.span(anchor.center.x, with(density) { (MENU_WIDE * fontScale).dp.toPx() }, rtl) ?: run {
        val wide = with(density) { (WIDE * fontScale).coerceAtMost(WIDEST).toPx() }.coerceAtMost(screen.width - gap * 2.8f)
        val left = when {
            from == null -> (anchor.center.x - wide / 2).coerceIn(gap * 1.4f, (screen.width - wide - gap * 1.4f).coerceAtLeast(gap * 1.4f))
            rtl -> screen.width - wide - from
            else -> from.toFloat()
        }
        left..left + wide
    }
    val x = sides.start.roundToInt()
    val width = sides.endInclusive.roundToInt() - x
    val side = remember(anchor) { Side() }
    val beside = besideWords()
    val dimmed = theme.dimmed
    val lit = around?.lit
    Box(
        Modifier
            .fillMaxSize()
            .shade(growth) { drawDimmed(dimmed, lit) }
            .pointerInput(Unit) { detectTapGestures { close() } },
    )
    Column(
        Modifier
            .layout { measurable, _ ->
                // How high it is its rows say: one that needs two lines for its words is higher than the others.
                val menu = measurable.measure(Constraints(minWidth = width, maxWidth = width, maxHeight = (screen.height - gap * 9).roundToInt()))
                val at = beside(anchor, menu.height.toFloat(), apart, top = gap * 4, bottom = screen.height - gap * 4, around?.floor, side.below)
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
            val start = {
                close()
                choice.run()
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    // The same from its first frame to its last: a row that changed when its picture comes would lose the touch that is on it.
                    .then(if (choice.isAction && hands != null) Modifier.carried(action, hands, start, close) { growth.away = true } else Modifier.press(onClick = start))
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
