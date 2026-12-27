package io.github.sirionero.myglass.home

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.PrivateSpace
import io.github.sirionero.myglass.apps.startFromSpace
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.search.Mark
import io.github.sirionero.myglass.search.MarkIcon
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.ui.ButtonHeight
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.LocalUnder
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.Under
import io.github.sirionero.myglass.ui.fades
import io.github.sirionero.myglass.ui.finger
import io.github.sirionero.myglass.ui.press
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch

/** What the private space is kept by in the list: no key of an app has a space in it. */
private const val SPACE = "private space"

/** Over it, more than the room that the list leaves between two rows: 32 dp from the last row of apps. */
private val OVER = 12.dp

/** How far its glass goes past the columns of the apps on each side: it is as wide as the field of the search. */
private val WIDER = 6.dp

/** How high it is closed, which is the height of its row. */
private val CLOSED = 64.dp

/** Where the padlock is, from the edge of the glass, how large it is, and how far the name is from it. */
private val LOCK_SIDE = 20.dp
private val LOCK = 22.dp
private val TITLE_GAP = 12.dp

/** How far the buttons are from the other edge, and from each other. */
private val BUTTONS_SIDE = 12.dp
private val BUTTONS_GAP = 8.dp

/** Under the row, how far its apps are, and how much room there is under them. */
private val APPS_OVER = 12.dp
private val APPS_UNDER = 20.dp

/** How the word of a button is written, and how far it is from its ends: as in every capsule of myGlass. */
private val WORD = Type.Body.copy(fontWeight = FontWeight.SemiBold)
private val WORD_SIDE = 18.dp

/** How much of its ink the word has while Android is asking for the lock of the space. */
private const val WAITS = 0.4f

/** Once the Home is back without the space opening, how long before the button is as it was: the lock was not given. */
private const val GIVEN_UP = 2_000L

/** And at the most, if the Home never goes: Android asked nothing, and did nothing. */
private const val NO_ANSWER = 15_000L

/**
 * Away longer than this, the Home is back as the Home, and not with the list kept behind the page of the lock: who gives the lock is
 * back long before, and who was away so long was answering a call, or had the phone off, and has the list no more in mind.
 */
private const val AWAY = 60_000L

/** On a screen less wide than this, for letters as large as they are by themselves, the buttons go under the name (as NARROW of the house). */
private val NARROW = 300.dp

/**
 * The private space is asked for in the list, in the list from A to Z or in the search, and before it opens it Android asks for the
 * lock of the phone: over the Home, or on a page of its own, as the first time after the phone was turned on. That page stops the
 * Home, which takes the list away with whatever stops it; but not then: who gives the lock finds the list as it was, with the
 * space in it, or the search with its words. When it was [asked] for, whatever asked, Apps.openSpace says, on the [clock] that goes
 * on also while the phone sleeps.
 */
internal class Unlocking(private val asked: () -> Long?, private val clock: () -> Long = SystemClock::elapsedRealtime) {
    /** What was asked before the Home was in front again: nothing more is waited for from that. */
    private var over: Long? = null
    private var left: Int? = null

    /** When the Home went, with the list kept behind it. */
    private var gone = 0L

    /**
     * The Home is stopped, after so many [presses] of its button: whether the list stays. Not if the space is no longer [closed],
     * or long after it was asked for: then it is something else that has come. Nor if the screen is not [lit]: it has gone off, and
     * who turns it on again looks for the Home.
     */
    fun stays(closed: Boolean, presses: Int, lit: Boolean): Boolean {
        val stays = lit && closed && asked()?.takeIf { it != over }?.let { clock() - it < NO_ANSWER } == true
        left = presses.takeIf { stays }
        if (stays) gone = clock()
        return stays
    }

    /**
     * The Home is in front again, after so many [presses]: whether a list that has stayed goes, as for whom comes back with that
     * button, or after more than a minute ([AWAY]).
     */
    fun goes(presses: Int): Boolean {
        val goes = left != null && (left != presses || clock() - gone >= AWAY)
        over = asked()
        left = null
        return goes
    }
}

/**
 * The private space at the end of the list of the apps, after all the others: a glass of the Home, as wide as the field, with
 * its name and what can be done with it. Closed it is a row, whose button asks Android to open it; open, its apps are in it,
 * in the columns of those over it ([cols], [gap] between the rows), each as [app] shows one of them: under collections, in
 * those of their icons ([shelves]). Nothing at all where there is none, or where Android says that closed it is not to be
 * seen: then the search finds it by its name. Its glass goes [past] the columns on each side: under collections, which are as
 * wide as the field already, it goes no farther.
 */
internal fun LazyGridScope.privateSpace(space: PrivateSpace, cols: Int, gap: Dp, past: Dp = WIDER, shelves: ShelfFit? = null, app: @Composable (AppEntry) -> Unit) {
    if (space == PrivateSpace.None || space is PrivateSpace.Closed && space.hidden) return
    item(SPACE, span = { GridItemSpan(maxLineSpan) }, contentType = SPACE) { SpaceGlass(space, cols, gap, past, shelves, app) }
}

/**
 * Opened from its row, at the end of the [list], the private space grows under the edge of the screen: while the list is
 * [there] it goes on with it, until all of the space is in sight, or its first rows if they are more than that.
 */
@Composable
internal fun GoesOnWithSpace(list: LazyGridState, there: () -> Boolean) {
    val space = LocalContext.current.myGlass.apps.privateSpace
    val seen by rememberUpdatedState(there)
    LaunchedEffect(space, list) {
        val last = { list.layoutInfo.totalItemsCount - 1 }
        // How high it is, as the last thing on the screen: at each of its steps, and no more once a finger has the list, or it goes.
        val high = { list.layoutInfo.visibleItemsInfo.lastOrNull()?.takeIf { seen() && !list.isScrollInProgress && it.index == last() }?.size?.height }
        space.map { it is PrivateSpace.Open }.distinctUntilChanged().drop(1).collectLatest { open ->
            // Only asked for: a scroll would have to be waited for, and a finger could end it.
            if (open) snapshotFlow(high).takeWhile { it != null }.collect { list.requestScrollToItem(last()) }
        }
    }
}

/**
 * So does the list from A to Z, where the private space is a [heading] with its apps under it, the last of all: opened from there,
 * while the list is [there] with that heading on the screen, the heading goes to the top, or the list to its end.
 */
@Composable
internal fun GoesOnWithSpace(list: LazyListState, heading: Any, there: () -> Boolean) {
    val space = LocalContext.current.myGlass.apps.privateSpace
    val seen by rememberUpdatedState(there)
    LaunchedEffect(space, list) {
        // Where the heading is, as long as it is on the screen, and how many rows there are: its apps come after it opens, and a
        // list that has gone as far as it could before they came goes on once they are there. No more once a finger has the list.
        val where = {
            list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == heading }
                ?.takeIf { seen() && !list.isScrollInProgress }
                ?.let { Triple(it.index, it.offset, list.layoutInfo.totalItemsCount) }
        }
        space.map { it is PrivateSpace.Open }.distinctUntilChanged().drop(1).collectLatest { open ->
            if (open) snapshotFlow(where).takeWhile { it != null }.collect { at -> at?.let { list.requestScrollToItem(it.first) } }
        }
    }
}

/** The apps of a space that is open, or is closing: not a state, as nobody is to be told when they go. */
private class Kept(var apps: List<AppEntry> = emptyList())

@Composable
private fun SpaceGlass(space: PrivateSpace, cols: Int, gap: Dp, past: Dp, shelves: ShelfFit?, app: @Composable (AppEntry) -> Unit) {
    val open = space as? PrivateSpace.Open
    // What it had is there for as long as it goes, and then nothing of it is.
    val kept = remember { Kept() }
    if (open != null) kept.apps = open.apps
    Column(
        Modifier
            .padding(top = OVER)
            .layout { measurable, constraints ->
                val beyond = past.roundToPx()
                val wide = constraints.maxWidth + 2 * beyond
                val glass = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
                layout(constraints.maxWidth, glass.height) { glass.place(-beyond, 0) }
            }
            .glass(Pane.Shelf)
            // What is written on it has a layer of its own: the light redraws the glass, and not the words.
            .graphicsLayer { },
    ) {
        CompositionLocalProvider(LocalUnder provides Under.Glass) {
            SpaceRow(space)
            AnimatedVisibility(
                open != null,
                enter = expandVertically(Motion.makeRoom(IntSize(1, 1)), Alignment.Top),
                exit = shrinkVertically(Motion.makeRoom(IntSize(1, 1)), Alignment.Top),
            ) {
                DisposableEffect(Unit) { onDispose { kept.apps = emptyList() } }
                Box(fades(coming = Motion.STAND, going = Motion.STAND)) { SpaceApps(kept.apps, cols, gap, shelves, app) }
            }
        }
    }
}

/**
 * The row of the private space: the padlock, its name, and its buttons. Who has the screen read hears whether it is open
 * with its name, which is a heading, and what each button does to it.
 */
@Composable
private fun SpaceRow(space: PrivateSpace) {
    val context = LocalContext.current
    val apps = context.myGlass.apps
    val theme = LocalTheme.current
    val open = space as? PrivateSpace.Open
    val opening by rememberUpdatedState((space as? PrivateSpace.Closed)?.opening == true)
    val scope = rememberCoroutineScope()
    // From the touch until Android answers, which it does by opening it. Whoever doesn't give the lock comes back to the Home.
    var waits by remember { mutableStateOf(false) }
    var back by remember { mutableIntStateOf(0) }
    LaunchedEffect(open != null) { if (open != null) waits = false }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (waits) back++ }
    LaunchedEffect(back) {
        if (back == 0) return@LaunchedEffect
        delay(GIVEN_UP)
        if (!opening) waits = false
    }
    LaunchedEffect(waits) {
        if (!waits) return@LaunchedEffect
        delay(NO_ANSWER)
        waits = false
    }
    val name = stringResource(R.string.private_space)
    val said = stringResource(if (open != null) R.string.private_space_unlocked_said else R.string.private_space_locked_said)
    val title: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (open != null) GlyphIcon(Glyph.Unlock, theme.ink, size = LOCK) else MarkIcon(Mark.Lock, theme.ink, size = LOCK)
            Spacer(Modifier.width(TITLE_GAP))
            Say(name, Type.Head, theme.ink, Modifier.semantics { heading(); contentDescription = said }, lines = 2)
        }
    }
    val buttons: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(BUTTONS_GAP), verticalAlignment = Alignment.CenterVertically) {
            if (open != null) {
                open.settings?.let { settings -> RoundMark(Mark.Gear, stringResource(R.string.private_space_settings)) { context.startFromSpace(settings) } }
                Pill(stringResource(R.string.private_space_close), stringResource(R.string.private_space_close_said), waits = false, apps::closeSpace)
            } else {
                Pill(stringResource(R.string.private_space_open), stringResource(R.string.private_space_open_said), waits) {
                    if (!waits) {
                        waits = true
                        scope.launch { if (!apps.openSpace()) waits = false }
                    }
                }
            }
        }
    }
    val density = LocalDensity.current
    val narrow = LocalWindowInfo.current.containerSize.width < with(density) { NARROW.toPx() } * density.fontScale
    if (narrow) {
        Column(Modifier.fillMaxWidth().padding(start = LOCK_SIDE, end = BUTTONS_SIDE, top = 12.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
            title()
            Box(Modifier.padding(start = LOCK + TITLE_GAP)) { buttons() }
        }
    } else {
        Row(Modifier.fillMaxWidth().heightIn(min = CLOSED).padding(start = LOCK_SIDE, end = BUTTONS_SIDE), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).padding(end = TITLE_GAP)) { title() }
            buttons()
        }
    }
}

/** Its apps, in the columns of the list or of the icons of the [shelves] over it, or what it says where there is none yet. */
@Composable
private fun SpaceApps(apps: List<AppEntry>, cols: Int, gap: Dp, shelves: ShelfFit?, app: @Composable (AppEntry) -> Unit) {
    if (apps.isEmpty()) {
        val theme = LocalTheme.current
        Say(stringResource(R.string.private_space_empty), Type.Small, theme.soft, Modifier.padding(start = LOCK_SIDE + LOCK + TITLE_GAP, bottom = APPS_UNDER))
        return
    }
    Column(Modifier.fillMaxWidth().padding(start = WIDER, end = WIDER, top = APPS_OVER, bottom = APPS_UNDER), Arrangement.spacedBy(gap)) {
        for (line in apps.chunked(cols)) if (shelves != null) OnShelves(line, shelves, app) else Row(Modifier.fillMaxWidth()) {
            for (one in line) key(one.key) { Box(Modifier.weight(1f)) { app(one) } }
            if (line.size < cols) Spacer(Modifier.weight((cols - line.size).toFloat()))
        }
    }
}

/**
 * A row of the apps of the space under collections: each in the middle of a column of their icons, as wide as from one to the
 * next in a collection. The glass begins where the collections do, and the row [WIDER] in from that.
 */
@Composable
private fun OnShelves(line: List<AppEntry>, fit: ShelfFit, app: @Composable (AppEntry) -> Unit) = Layout(
    { for (one in line) key(one.key) { Box { app(one) } } },
    Modifier.fillMaxWidth(),
) { all, constraints ->
    val wide = fit.pitch.roundToPx()
    val apps = all.map { it.measure(Constraints(minWidth = wide, maxWidth = wide)) }
    layout(constraints.maxWidth, apps.maxOfOrNull { it.height } ?: 0) {
        apps.forEachIndexed { at, one -> one.placeRelative((fit.middle(at) - WIDER).roundToPx() - wide / 2, 0) }
    }
}

/** A capsule with a short [word], flat on the glass, that says in full what it does to who has the screen read: [said]. */
@Composable
private fun Pill(word: String, said: String, waits: Boolean, onClick: () -> Unit) {
    val theme = LocalTheme.current
    Box(
        Modifier
            .finger(Modifier.press(onClick = onClick).semantics { contentDescription = said })
            .height(ButtonHeight)
            .clip(CircleShape)
            .background(theme.ink.copy(alpha = GlassLook.QUIET))
            .padding(horizontal = WORD_SIDE),
        Alignment.Center,
    ) { Say(word, WORD, theme.ink.copy(alpha = if (waits) WAITS else 1f), Modifier.clearAndSetSemantics { }, lines = 1) }
}

/** A round button with a [mark] of the search, flat on the glass, with its [label] for who has the screen read. */
@Composable
private fun RoundMark(mark: Mark, label: String, onClick: () -> Unit) {
    val theme = LocalTheme.current
    Box(
        Modifier
            .finger(Modifier.press(onClick = onClick).semantics { contentDescription = label })
            .size(ButtonHeight)
            .clip(CircleShape)
            .background(theme.ink.copy(alpha = GlassLook.QUIET)),
        Alignment.Center,
    ) { MarkIcon(mark, theme.ink) }
}
