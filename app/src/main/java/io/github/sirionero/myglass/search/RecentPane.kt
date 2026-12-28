package io.github.sirionero.myglass.search

import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.events.LINE_SEEN
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.standingOut

/**
 * From the apps opened more to the pane of the recent searches: 24 dp from the letters of their names, whose line goes on for 3.5
 * under them, with 8 more under it already.
 */
private val UNDER_MOST = 12.5.dp

/** A colour as it is, and not seen through. */
private const val OPAQUE = 0xFF000000.toInt()

/**
 * What the search alone has under its field before anything is written: the apps opened more ([most]), and under them, on the pane
 * of what is found, the recent searches, the newest first. With none there is no pane. [extent] is told where it all is, as the
 * results tell theirs; [padding] and [field] are what the results have around them. While it is not [open], with the search alone
 * out, it is put back as it was: three of them, and from the first.
 */
@Composable
fun RecentSearches(
    searching: Searching,
    apps: List<AppEntry>,
    extent: Extent,
    padding: PaddingValues,
    field: () -> Int,
    open: () -> Boolean,
    modifier: Modifier = Modifier,
    most: @Composable () -> Unit,
) {
    val search = searching.search
    val recents = search.recents
    val all by recents.all.collectAsStateWithLifecycle()
    val chosen by search.choices.now.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    // As on the pane of the results: who scrolls them is looking, and the keyboard makes room.
    KeyboardLeaves(list.interactionSource)
    var more by remember { mutableStateOf(false) }
    // Those that are too old when the search opens are not there: their age is counted while it is closed, away from the screen, and
    // not as it opens, while the spring moves it (vetro.md), nor at each frame. When it closes, and each time the Home is back on the
    // screen: who opens it a week later finds none that are too old by then.
    var at by remember { mutableStateOf(recents.now()) }
    val recount = {
        at = recents.now()
        recents.clean(search.choices.now.value.recent)
    }
    LaunchedEffect(searching) {
        snapshotFlow(open).collect { now ->
            if (!now) {
                more = false
                // Only asked for: nobody's finger is on it, but it costs nothing.
                list.requestScrollToItem(0)
                recount()
            }
        }
    }
    LifecycleStartEffect(searching) {
        if (!open()) recount()
        onStopOrDispose { }
    }
    val shown = remember(all, chosen.recent, at) { all.fresh(at, chosen.recent) }
    val rows: (LazyListScope.() -> Unit)? = if (shown.isEmpty()) {
        null
    } else {
        { item(key = "recent", contentType = "recent") { RecentRows(searching, shown, more, extent, apps) { more = true } } }
    }
    Box(modifier) { AppsOverPane(list, extent, padding, field, most, UNDER_MOST, rows) }
}

/**
 * The title, the first [RECENT_SEEN] of those [shown] and "Show more", or [all] of them. As on the pane of the results, a touch counts
 * on a row only half a second after it came where it is (Arrivals): the one under it comes up when one is removed.
 */
@Composable
private fun RecentRows(searching: Searching, shown: List<Searched>, all: Boolean, extent: Extent, apps: List<AppEntry>, more: () -> Unit) {
    val theme = LocalTheme.current
    val came = remember { Arrivals() }
    val seen = if (all) shown else shown.take(RECENT_SEEN)
    val others = !all && shown.size > RECENT_SEEN
    val rows = seen.map { Found.Again(it) }
    SideEffect { came.are(rows.map { it.id } + listOfNotNull(MORE.takeIf { others }), SystemClock.uptimeMillis()) }
    // From the outline of the pane, as far as the title of a group of the results; and as far down as it, its rows and its lines.
    Column(Modifier.padding(top = 20.dp - EDGE)) {
        Say(
            stringResource(R.string.find_recent), Type.Small.copy(fontWeight = FontWeight.Medium), theme.soft,
            Modifier.padding(start = ROW_SIDE, end = ROW_SIDE, bottom = 8.dp).semantics { heading() }, lines = 2,
        )
        for ((number, one) in rows.withIndex()) key(one.id) {
            if (number > 0) Hair(seen = !searching.holds(one) && !searching.holds(rows[number - 1]))
            RecentRow(searching, one, came, extent, apps)
        }
        if (others) {
            Hair(seen = !searching.holds(rows.last()))
            More(more)
        }
    }
}

/** What "Show more" is among the rows, for Arrivals. */
private const val MORE = "more"

/**
 * One of the recent searches: what it reached, and its words, on one line. A touch writes them in the field, and they are looked for
 * in the same frame, with the keyboard where it is; held, it has a menu to remove it, or all of them. Who has the screen read hears the
 * words, and has the same two there.
 */
@Composable
private fun RecentRow(searching: Searching, one: Found.Again, came: Arrivals, extent: Extent, apps: List<AppEntry>) {
    val theme = LocalTheme.current
    val recents = searching.search.recents
    val quiet = keyboardAway()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    // As under the finger for as long as its menu is there, or nobody could say of which of them it is.
    val lit = pressed || searching.holds(one)
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    // As a row of the results that is held: the keyboard goes, or the menu could open behind it.
    val ask = {
        val up = keyboard.getBottom(density) > 0
        quiet()
        searching.held = Searching.Held(one, bounds, up, extent)
    }
    val down = remember { Down() }
    val remove = stringResource(R.string.remove)
    val removeAll = stringResource(R.string.find_recent_remove_all)
    Row(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .background(if (lit) theme.ink.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(ROUND - EDGE))
            .seesDown(down)
            .combinedClickable(source, indication = null, onClickLabel = stringResource(R.string.find_recent_again), onLongClick = ask) {
                if (came.counts(one.id, down.at ?: SystemClock.uptimeMillis())) searching.run(one)
            }
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(remove) {
                        recents.remove(one.searched.words)
                        true
                    },
                    CustomAccessibilityAction(removeAll) {
                        recents.forget()
                        true
                    },
                )
            }
            .heightIn(min = 58.dp)
            .padding(horizontal = ROW_SIDE, vertical = 8.dp),
        Arrangement.spacedBy(ROW_GAP),
        Alignment.CenterVertically,
    ) {
        Box(Modifier.clearAndSetSemantics { }) { Figure(searching, one.searched.reached, apps, bare = lit) }
        Say(one.searched.words, Type.Body, theme.ink, Modifier.weight(1f), lines = 1)
    }
}

/**
 * Where the words took somebody, drawn again each time from what was kept of it, and never from a picture that was kept: of a contact
 * the face or the letters, of an event the calendar in its colour, of an app its icon. What is not there any more is the sign of the
 * search.
 */
@Composable
private fun Figure(searching: Searching, reached: Reached, apps: List<AppEntry>, bare: Boolean) {
    val search = searching.search
    when (reached.kind) {
        Reached.PERSON -> Somebody(searching, reached.key, bare)
        Reached.EVENT -> InCalendar(reached.colour, bare)
        Reached.HOUSE -> MarkTile(ThingKind.of(reached.key).mark, bare)
        Reached.ROOM -> MarkTile(Mark.House, bare)
        Reached.SONG -> MarkTile(Mark.Note, bare)
        Reached.FILE -> MarkTile(Mark.entries.firstOrNull { it.name == reached.key } ?: Mark.Paper, bare)
        Reached.PAGE -> search.settings?.let { AppMark(it, bare) } ?: MarkTile(Mark.Gear, bare)
        Reached.APP -> apps.firstOrNull { it.key == reached.key }?.let { AppMark(it, bare) } ?: Lost(bare)
        // The browser of the phone, as the row that looked on the web had it, or the app that looked there.
        Reached.WEB, Reached.PACKAGE -> {
            val app = reached.key.ifEmpty { search.web?.app }
            if (app == null) MarkTile(Mark.Globe, bare) else ownApp(apps, app)?.let { AppMark(it, bare) } ?: Lost(bare)
        }
        Reached.WIKI -> Round(Mark.Globe, bare)
        Reached.DOWNLOAD -> ToDownload(search, reached.key, bare)
        else -> Lost(bare)
    }
}

/** The app of a [pack], in the profile that myGlass is in, as those of the rows: null if it is not among the [apps]. */
private fun ownApp(apps: List<AppEntry>, pack: String): AppEntry? =
    apps.firstOrNull { it.pin == null && it.component.packageName == pack && it.user == Process.myUserHandle() }

/** What it is when it is not there any more: the sign of the search, on the ground of a mark. */
@Composable
private fun Lost(bare: Boolean) {
    val theme = LocalTheme.current
    Box(Modifier.size(MARK).then(if (bare) Modifier else Modifier.background(theme.hint, RoundedCornerShape(12.dp))), Alignment.Center) {
        GlyphIcon(Glyph.Search, theme.ink)
    }
}

/** A [mark] on a round ground, as Wikipedia's. */
@Composable
private fun Round(mark: Mark, bare: Boolean) {
    val theme = LocalTheme.current
    Box(Modifier.size(MARK).then(if (bare) Modifier else Modifier.background(theme.hint, CircleShape)), Alignment.Center) { MarkIcon(mark, theme.ink) }
}

/**
 * The calendar, on the ground of a mark, in the [colour] of the calendar of the event: as dark or as light as it takes to be read, as the
 * line beside it on its card (Event.line). Without a colour, of the text's.
 */
@Composable
private fun InCalendar(colour: Int?, bare: Boolean) {
    val theme = LocalTheme.current
    val ink = remember(colour, theme) { colour?.let { Color(standingOut(it or OPAQUE, lineGround(theme.ink.toArgb(), theme.floating.toArgb()), LINE_SEEN)) } ?: theme.ink }
    Box(Modifier.size(MARK).then(if (bare) Modifier else Modifier.background(theme.hint, RoundedCornerShape(12.dp))), Alignment.Center) {
        MarkIcon(Mark.Calendar, ink)
    }
}

/** What it was until a contact is read: nothing more is known before. */
private object Unread

/**
 * Somebody of the address book, by the [key] that was kept, "id lookup": their face, or their letters on their colour. Where the
 * contacts can't be read, or are not looked in, their colour with the sign of a person; one that is not there any more, the sign of
 * the search.
 */
@Composable
private fun Somebody(searching: Searching, key: String, bare: Boolean) {
    val people = searching.search.people
    val id = key.substringBefore(' ').toLongOrNull()
    val lookup = key.substringAfter(' ', "")
    val reads = id != null && Group.People in searching.sources.on && people.allowed
    val found by produceState<Any?>(Unread, id, reads) { value = if (reads) people.all.now().people.firstOrNull { it.it.id == id }?.it else Unread }
    when (val person = found) {
        is Person -> ContactFace(people, person)
        null -> Lost(bare)
        else -> TintedInitials("", lookup, Mark.Person)
    }
}

/** An app to download, by its [pack]age: its icon, if the list of F-Droid that came with myGlass has it. */
@Composable
private fun ToDownload(search: Search, pack: String, bare: Boolean) {
    val context = LocalContext.current
    val theme = LocalTheme.current
    val shape = Shaped.shape(context, theme.look.icons)
    val plates = theme.iconPlates
    val side = with(LocalDensity.current) { MARK.roundToPx() }
    val icons = search.downloadIcons
    val art by produceState<Any?>(icons.now(pack, side, shape, plates)?.asImageBitmap() ?: Unread, pack, side, shape, plates) {
        if (value === Unread) value = icons.icon(pack, side, shape, plates)?.asImageBitmap()
    }
    when (val image = art) {
        is ImageBitmap -> Image(image, null, Modifier.size(MARK))
        null -> Lost(bare)
        else -> Box(Modifier.size(MARK))
    }
}
