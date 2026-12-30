package io.github.sirionero.myglass.search

import android.os.Process
import android.os.SystemClock
import android.text.format.DateUtils
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.ui.ButtonHeight
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.RowHeight
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.finger
import io.github.sirionero.myglass.ui.press
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import java.time.ZoneId

/** How many rows of apps there are at the most: of those there are no others to ask for. */
private const val APP_ROWS = 2

/** A little after an alarm rings its card goes: by then the clock has rung it, and the words say another day. */
private const val RINGS_AFTER = 50L

/** In a row of the pane: what is before the first thing in it, and where its text begins, which is where the lines between two rows do. */
internal val ROW_SIDE = 16.dp
internal val ROW_GAP = 12.dp
internal val ROW_TEXT = ROW_SIDE + MARK + ROW_GAP

/**
 * What the slow sources that were [on] found for the words [of]; it is [whole] when all of them have answered, and everything had been
 * read. The groups [made] of the words alone (Search.last) were shown with it.
 */
private class Tail(val of: String, val on: Set<Group>, val found: Answers<Found>, val whole: Boolean, val made: Set<Group> = emptySet())

/** What the page showed in the frame before: what was [typed], and the group that was [first]. */
private class Shown(var typed: String, var first: Group?)

/** The order in which what came late was on the screen in the frame before: see [arrived]. */
private class Arrived(var was: List<String> = emptyList())

/**
 * What is found for [typed]. The apps are icons on the wallpaper, where those opened more were, and stay there. All the
 * rest is one list on one pane of glass under them, in groups: what the phone can do at once, in the same frame as the
 * letter, and then what takes longer. On the screen the apps are over a sum too, which comes before them in the order of
 * the groups, and which "Go" opens.
 *
 * [padding] is the room around all this, which the field and the keyboard take, and [field] says where the field ends.
 * [extent] is told where it all is; an [app] is drawn, and answers the finger, as in the list of all of them.
 */
@Composable
fun SearchResults(
    searching: Searching,
    typed: String,
    apps: List<AppEntry>,
    cols: Int,
    padding: PaddingValues,
    field: () -> Int,
    extent: Extent,
    app: @Composable (AppEntry) -> Unit,
) {
    // It goes with the rows: the state of a list holds all that the list showed last, and one that is there as long as the Home
    // is would have what somebody wrote in its memory until something else is looked for.
    val list = rememberLazyListState()
    val search = searching.search
    val sources = searching.sources
    val ready by search.ready.collectAsStateWithLifecycle()
    val stores by search.stores.all.collectAsStateWithLifecycle()
    val on = sources.on
    val home = remember(stores, sources.choices.store) { search.stores.home(sources.choices.store) }
    // Where a touch on the row of a note sends what is typed, if somebody chose that: it changes only on the page of the search.
    val jotTo by search.notes.writes.collectAsStateWithLifecycle()
    // Who opens a new event: when that changes, the card says the other one, or goes.
    val newEvents by search.newEvents.app.collectAsStateWithLifecycle()
    // What the row of a note has come to, for these words toward that place: here, as the list forgets a row that scrolls out of sight.
    val jotted = remember(typed.trim(), jotTo) { Jotting(typed.trim(), jotTo, search.notes.recent, SystemClock::elapsedRealtime) }
    var tail by remember { mutableStateOf(Tail("", emptySet(), Answers(emptyList()), false)) }
    // A search alone that is back has the groups that were open, and its list where it was (Keeping).
    val restored = remember { searching.restored.also { searching.restored = null } }
    var all by remember { mutableStateOf(restored?.opened.orEmpty()) }
    // And what else it had open, as long as its words are there.
    val reopened = remember { Opened(restored) }
    // Whether the row of the events that are over is open: other words close it.
    val past = remember(typed.trim()) { PastFold(reopened.of(typed)?.past) }
    val lines = remember(typed.trim()) { LineFold() }
    // The apps whose songs are all shown under their rows, for these words: with others they are three again.
    var unfolded by remember(typed.trim()) { mutableStateOf(reopened.of(typed)?.songs.orEmpty()) }
    // When these words were written, which a new event is read from: «domani» stays the day it was, also in a search found again after
    // midnight, and «tra due ore» does not move while the rows come.
    val writtenAt = remember(typed) { reopened.writtenAt(typed, System.currentTimeMillis()) }
    // What the words ask, read as they were written: «dov'è Anna», «accendi la luce», «timer di 10 minuti», «sveglia alle 7».
    val errand = remember(typed, writtenAt) { search.errand(typed, writtenAt) }
    // Who sets a timer or an alarm: when that changes, the card says the other one, or goes. And so it goes when its alarm rings.
    val clocks by search.clocks.apps.collectAsStateWithLifecycle()
    var rang by remember(errand) { mutableStateOf(false) }
    LaunchedEffect(errand) {
        val alarm = errand as? Errand.Alarm ?: return@LaunchedEffect
        delay((alarm.rings(ZoneId.systemDefault()) - System.currentTimeMillis()).coerceAtLeast(0) + RINGS_AFTER)
        rang = true
    }
    val now = remember(typed, apps, on, ready, errand, clocks, rang) { search.now(typed, apps, on, errand) }
    // The button of the verb that the words asked, «accendi la luce»: in the accent on one row of the house alone.
    val accent = remember(typed, errand) { (errand as? Errand.Turn)?.let { Accent(it.verb) } }
    val last = remember(typed, on, ready, stores, now, jotTo, newEvents, writtenAt) { search.last(typed, on, now, jots = jotTo != null, at = writtenAt) }
    // The music apps that are on, those that refused, and what those that were asked said: all of it changes only with a touch.
    val players = search.players
    val musicApps by players.all.collectAsStateWithLifecycle()
    val chosen by search.choices.now.collectAsStateWithLifecycle()
    val granted by players.granted.collectAsStateWithLifecycle()
    val refused by players.refused.collectAsStateWithLifecycle()
    val replies by players.replies.collectAsStateWithLifecycle()
    // What myCar answers for in this search, taken when it opened: what hello changes counts from the next one.
    val family = remember { Family.there }
    val car by (family?.car ?: NO_CAR).collectAsStateWithLifecycle()
    LaunchedEffect(search, on) { search.begin(on) }
    // The first letter of a search, and not one that is back with its words: myCar is asked what it has, where that is old.
    LaunchedEffect(Unit) { if (restored == null) family?.firstLetter() }
    LaunchedEffect(typed, apps, on, ready, jotTo) {
        // The places that somebody has just allowed with these words already there.
        val more = if (tail.of == typed) on - tail.on else emptySet()
        val patience = patience(read = search.hasRead(on, typed), allowed = !search.hasRead(more, typed), house = Group.House in on && search.waitsForHouse(errand))
        var whole = false
        val made = last.mapTo(HashSet()) { it.group }
        fun found(all: Answers<Found>) {
            tail = Tail(typed, on, all, whole, made)
        }
        gather(
            search.slow(typed, on, patience, errand), last, patience, search.aside(typed, on, errand),
            // The page that says where to look covers the rows, and what is turned on there may take longer to come.
            seen = { !searching.options },
            all = {
                whole = ready > 0
                found(tail.found)
            },
            show = ::found,
        )
    }
    // Until the slow sources have answered, what they found for the letter before stays there, with the words of now: what is made of
    // them alone and is not there any more, as a row that writes them somewhere, goes with the letter.
    val answers = remember(tail, last, on) { tail.found.without(tail.on - on).ofNow(last, tail.made) }
    // What is typed whole as the name of something that came with it, a song, somebody, a place, is that: then it writes no event.
    // Not what comes late, which goes under all the rest, and the card stays where it is.
    val under = remember(answers, typed, now) { if (answers.first.any { it.group == Group.Plan } && namedIn(typed, now + answers.first)) answers.without(setOf(Group.Plan)) else answers }
    val asked = replies.of(typed)
    // The rows that look for the words inside the music and video apps that are on, made of the words alone as the web: one that has
    // just said no to these words keeps its place until other words.
    val saidNo = asked.filter { it.heard == Heard.Refused }.mapTo(HashSet()) { it.app }
    val sendable = remember(typed, on, clocks, rang) { search.canSend(typed, on, writtenAt) }
    val inside = remember(typed, sendable, on, musicApps, chosen.players, granted.players, refused, saidNo, car, apps) {
        val lit = musicApps.orEmpty().filter { playerLine(it.app, chosen.players, granted.players) == PlayerLine.On }.inRow(refused, saidNo)
        // A row for each service of myCar, that of its app where that is on the phone: never two.
        val rows = car.signed?.let { signed -> carRows(lit, musicApps.orEmpty(), car.services, signed) { app -> apps.firstOrNull { it.pin == null && it.component.packageName == app && it.user == Process.myUserHandle() }?.label } } ?: lit
        insideRows(typed.trim().takeIf { sendable }, rows).filter { it.group in on }
    }
    // Each where it belongs among what the slow sources found in time, as the rows of the web are there. Under the card of a new
    // event the first event to come is a row, and not a second card (Past.kt). The row of a note is over the music where the
    // words are more a note than a title, from the first frame as the music is.
    val within = remember(under, inside, typed, last) { under.withInside(inside).underPlan().withJot(typed, last) }
    val answered = tail.of == typed && tail.whole
    val best = firstOf(now, within.forGo, all = answered, lead = { it.lead(Group.Events in all) }) { it.byGo(errand) }
    val sight = remember { InSight() }
    // Who lives in the house is kept up to date as its things are, also among the people.
    val house = within.all.any { it.group == Group.House || it.rows.any { one -> one is Found.Somebody } }
    if (house) KeptUp(searching) { sight.within(extent) }
    // The row that asks the web counts a touch only where nothing has just changed around it, as the buttons of a house, and so do
    // those that look inside the music apps, and play what one found.
    if (house || within.all.any { it.group == Group.FromWeb || it.group == Group.Jot || it.group in INSIDE }) Around(searching, sight)

    val pastNow by rememberUpdatedState(past)
    val songsNow by rememberUpdatedState(unfolded)
    val writtenNow by rememberUpdatedState(writtenAt)
    DisposableEffect(searching, list) {
        list.requestScrollToItem(0)
        searching.results = { Showing(all, scrolledOf(list), pastNow.fold, songsNow, writtenNow) }
        onDispose {
            searching.onGo.forget()
            searching.results = null
        }
    }
    // With the words what came from the web goes too, and what is still asked for them is let go; and so what the music apps said. Not
    // for a search alone that is kept: it has them again.
    DisposableEffect(search) {
        search.keeping.shows(true)
        onDispose { search.keeping.shows(false) }
    }
    val icons = now.firstOrNull { it.group == Group.Apps }?.rows.orEmpty().take(APP_ROWS * cols)
    val order = remember { Arrived() }
    val (late, lateOrder) = arrived(within.late, order.was)
    // Who has never said where notes go is offered to choose, where there could be a row for them and there is somewhere to choose.
    val notesGo by search.notes.offers.collectAsStateWithLifecycle()
    val jotOffered = notesGo && chosen.notes == null && Group.Jot.name !in chosen.quiet && mayJot(tail.of, now, errand, on)
    val offered = offers(tail.of) { if (it == Group.Jot) jotOffered else sources.offers(it) }
    // And last the music apps, where one lets itself be searched, none is on, and the words may go to one.
    val wordsGo = remember(tail.of, on, clocks, rang) { search.canSend(tail.of, on, writtenAt) }
    val toPlayers = sources.offersPlayers && wordsGo &&
        mayOfferPlayers(musicApps.orEmpty().filter { it.medium == Medium.Music }.map { it.app }, chosen.players, granted.players, refused)
    val pane = pieces(now.filter { it.group != Group.Apps }, within, offered, late, playersOffered(tail.of, offered, toPlayers))
    val shown = (now + within.all).map { it.group }
    // The events by the count of what "Go" opens of them (lead): that one is among those seen.
    fun few(section: Section<Found>) =
        if (section.group == Group.Events) eventsFew(section.rows) else shown.few(section.group, together = now.size + within.first.size)

    // What is under the title of the events, each a row of the list of its own after their title (Past.kt); null for the other groups.
    fun events(section: Section<Found>) =
        if (section.group == Group.Events) eventsPieces(section.rows, few(section), section.group in all, past.open, past.shown, section.left, lines.open) else null
    val first = (pane.firstOrNull() as? Piece.Rows)?.section?.group
    val before = remember { Shown(typed, first) }
    SideEffect {
        // Another letter is looked at from the top, in the same frame. And so is a group that comes in over the others while
        // nobody has moved them: by itself a list keeps in its place what was at the top, and that group would be over it,
        // behind the field.
        val letter = before.typed != typed
        val atTop = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0
        if (letter || before.first != first && atTop) list.requestScrollToItem(0)
        before.typed = typed
        before.first = first
        searching.onGo.found(typed, best, known = best != null || answered)
        search.fromWeb.keep(typed)
        players.keep(typed)
        order.was = lateOrder
    }
    val back = remember { Return(restored?.at, SystemClock.uptimeMillis()) }
    if (back.waits) SideEffect { back.bring(list, pane.flatMap { listOf(it.key) + (it as? Piece.Rows)?.section?.let(::events)?.map { one -> one.key }.orEmpty() }, SystemClock.uptimeMillis()) }
    KeyboardLeaves(list.interactionSource)

    fun lit(one: Found) = searching.lights(one, one == best)

    // Whether there are more of its rows, for who asks for them.
    fun others(section: Section<Found>) =
        events(section)?.let { it.last() !is EventsPiece.Row } ?: (section.group != Group.Stores && section.group !in all && section.rows.size > few(section))
    val rows: LazyListScope.() -> Unit = {
        // A group is a row of the list; of the events each thing is one of its own, after their title (DayRows.kt).
        fun group(section: Section<Found>, content: @Composable LazyItemScope.() -> Unit) {
            item(key = section.group, contentType = "group", content = content)
            val pieces = events(section) ?: return
            eventsUnder(searching, pieces, past, lines, slow = true, ::lit, { all += section.group }) {
                FoundRow(searching, it, it == best, home, typed, sight, apps, jotted, extent, unfolded) { app -> unfolded += app }
            }
        }
        for ((at, piece) in pane.withIndex()) if (piece is Piece.Rows) group(piece.section) {
            val section = piece.section
            val slow = section.group > Group.Pages
            // The row of the web says itself where it looks, and first on the pane it needs no more. Under the rows of a group it
            // has its title, or it would look like one more of them: a page of the settings, an app to download. What comes from
            // the web has its own, with the results.
            val title = if (section.group == Group.FromWeb || section.group == Group.Jot || section.group == Group.Web && at == 0) null else section.group.title
            val over = when {
                // From the outline of the pane a title is as far as the others from what is over them, and a row as far as at its sides.
                at == 0 -> if (title == null) 0.dp else 20.dp - EDGE
                // The row that shows the others is a word, with room of its own under it. Not for the row of a note, which has no
                // title: at that step it would look like one more row of the group over it.
                section.group != Group.Jot && (pane[at - 1] as? Piece.Rows)?.let { others(it.section) } == true -> 8.dp
                else -> 20.dp
            }
            // The board of a room ends with its tiles: at the end of the pane there is as much under them as at their sides.
            val below = if (at == pane.lastIndex && !others(section) && section.rows.lastOrNull() is Found.Board) 8.dp else 0.dp
            Column((if (slow) Modifier.animateItem(tween(160), null, null) else Modifier).padding(top = over, bottom = below)) {
                val pieces = events(section)
                val more = pieces == null && others(section)
                val some = if (pieces != null) emptyList() else if (more) section.rows.take(few(section)) else section.rows
                if (section.group == Group.House) {
                    accent?.rows = some.filterIsInstance<Found.OfHouse>().map { it.id }
                    HouseHeading(searching, some.flatMap { it.houseIds }, Modifier.padding(start = ROW_SIDE, end = ROW_SIDE, bottom = 8.dp))
                } else if (title != null) {
                    // The events of a day that was typed are under its name; a new alarm under its own.
                    val alarm = (section.rows.firstOrNull() as? Found.Clock)?.errand is Errand.Alarm
                    Heading(section.group, dayOf(section)?.let { dayTitle(it) } ?: stringResource(if (alarm) R.string.find_clock_alarm else title), home)
                }
                for ((number, one) in some.withIndex()) key(one.id) {
                    // Under the board of a room what else was found is further down, and not one more of its rows.
                    if (number > 0 && some[number - 1] is Found.Board) Spacer(Modifier.height(20.dp))
                    else if (number > 0) Hair(seen = !lit(one) && !lit(some[number - 1]))
                    FoundRow(searching, one, one == best, home, typed, sight, apps, jotted, extent, unfolded, accent) { unfolded += it }
                }
                if (more) {
                    Hair(seen = !lit(some.last()))
                    More(section.rows.size - some.size) { all += section.group }
                }
            }
        } else if (piece is Piece.Offers) item(key = "offers") {
            Column(Modifier.animateItem(tween(160), null, null).padding(top = if (at == 0) 0.dp else if (pane.underTitledWeb(at)) 20.dp else 12.dp)) {
                for ((number, group) in piece.groups.withIndex()) key(group) {
                    if (number > 0) Hair()
                    if (group == Group.Jot) JotOffer(sources) { searching.show(Group.Jot) } else Offer(group, sources) { searching.show(group) }
                }
                if (piece.players) key("players") {
                    if (piece.groups.isNotEmpty()) Hair()
                    PlayersOffer(sources) { searching.show(players = true) }
                }
            }
        }
        // Only when nobody else is to answer: it would have to go again.
        if (now.isEmpty() && within.all.isEmpty() && answered) item(key = "none") {
            Say(stringResource(R.string.find_none), modifier = Modifier.padding(horizontal = ROW_SIDE, vertical = 14.dp))
        }
    }
    // Since when each row is where it is among the others, to tell whether a finger came for it (see Touched). The word that
    // shows the other rows of a group is one of them: what it shows comes where it was. Those behind it are not. So are what is
    // offered, and the songs that a music app found under its row: what grows or goes there moves all that is under it.
    val arrivals = pane.arrivals({ it.arrival }, { if (others(it)) few(it) else it.rows.size }, { events(it)?.arrivals { one -> one.arrival } }) { one ->
        if (one !is Found.Listen) {
            emptyList()
        } else {
            val app = one.app
            val results = app.car != null && app.manner(refused) == Manner.Answers && allShown(asked.heardOf(app), app.search(one.typed) != null)
            underRow(app.key, asked.songsOf(app, refused), app.key in unfolded, results)
        }
    }
    SideEffect { searching.came.are(arrivals, SystemClock.uptimeMillis()) }
    DisposableEffect(searching) { onDispose { searching.came.are(emptyList(), SystemClock.uptimeMillis()) } }
    AppsOverPane(
        list,
        extent,
        padding,
        field,
        apps = { if (icons.isNotEmpty()) OnWallpaper(stringResource(R.string.find_apps), icons, cols, best, app = app) },
        rows = rows,
    )
}

/** As long as somebody may see the things of the house, those that are [shown] at a moment are kept up to date. */
@Composable
private fun KeptUp(searching: Searching, shown: () -> List<String>) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val seen by rememberUpdatedState(shown)
    LaunchedEffect(searching, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            // They are laid out first.
            withFrameNanos { }
            searching.search.house.watch { if (searching.covered) emptyList() else seen() }
        }
    }
}

/**
 * What sends the keyboard away when it is myGlass that has no more use for it. The caret goes first: a search that sees
 * only the keyboard go, with the caret still there, takes it for somebody who wants to leave.
 */
@Composable
fun keyboardAway(): () -> Unit {
    val keyboard = LocalSoftwareKeyboardController.current
    val focuses = LocalFocusManager.current
    return {
        focuses.clearFocus()
        keyboard?.hide()
    }
}

/**
 * Who scrolls a list is looking, and no longer typing: the keyboard makes room, and with it goes the caret, which draws a
 * frame each time it blinks. [scrolled] is what the list says of the finger.
 */
@Composable
fun KeyboardLeaves(scrolled: InteractionSource) {
    val quiet by rememberUpdatedState(keyboardAway())
    LaunchedEffect(scrolled) { scrolled.interactions.collect { if (it is DragInteraction.Start) quiet() } }
}

/**
 * The apps opened more, for whom opens the search before anything is written: a row of them at most, from the first column
 * on, and none before one was opened. Who shows them has them there all the time, and as a rule they change only while
 * nobody is [looking] for anything ([mostShown]): they come in with the search, and nothing is composed for it.
 */
@Composable
fun MostUsed(searching: Searching, apps: List<AppEntry>, cols: Int, looking: () -> Boolean, modifier: Modifier = Modifier, app: @Composable (AppEntry) -> Unit) {
    var most by remember { mutableStateOf(emptyList<AppEntry>()) }
    LaunchedEffect(searching, apps, cols) {
        val there = apps.mapTo(HashSet()) { it.key }
        combine(snapshotFlow(looking), searching.search.most(cols, apps)) { now, all -> mostShown(most, all, now) { it.key in there } }.collect { most = it }
    }
    Box(modifier) { if (most.isNotEmpty()) OnWallpaper(stringResource(R.string.find_most), most.map { Found.App(it) }, cols, null, app) }
}

/**
 * Apps right on the wallpaper, with what they are over them: those opened more, and in the same place those that are found,
 * in the same columns as in the list of all of them. The [best] is the one that "Go" opens.
 */
@Composable
private fun OnWallpaper(title: String, rows: List<Found>, cols: Int, best: Found?, app: @Composable (AppEntry) -> Unit) =
    Column(Modifier.readAhead(by = 1), Arrangement.spacedBy(8.dp)) {
        // With what the names of the apps under it have around them: a photo may have any colour behind it.
        val style = with(LocalDensity.current) { Type.Small.copy(fontWeight = FontWeight.Medium, shadow = LocalTheme.current.halo(this)) }
        // In line with the names of the groups on the pane.
        Say(title, style, LocalTheme.current.onWallpaper, Modifier.padding(horizontal = ROW_SIDE).semantics { heading() }, lines = 1)
        Icons(rows, cols, best, app)
    }

/**
 * What the rows under it are, and for those to download the store that they open in, [home], or the site: at the other end of
 * the line, where the lines between the rows end, or under it where large letters leave no room for that.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Heading(group: Group, title: String, home: Store?) =
    FlowRow(Modifier.fillMaxWidth().padding(start = ROW_SIDE, end = ROW_SIDE, bottom = 8.dp), Arrangement.SpaceBetween) {
        val soft = LocalTheme.current.soft
        val style = Type.Small.copy(fontWeight = FontWeight.Medium)
        // The name of a day that was typed is in pieces, with a dot only between two on the same line (DayRows.kt).
        if (group == Group.Events) Pieces(title.split(" · "), style, soft, Modifier.padding(end = 10.dp).clearAndSetSemantics { heading(); contentDescription = title })
        else Say(title, style, soft, Modifier.padding(end = 10.dp).semantics { heading() }, lines = 2)
        if (group == Group.Downloads) {
            val store = home?.name ?: "f-droid.org"
            val opens = stringResource(R.string.find_opens, store)
            Say(store, Type.Small, soft, Modifier.semantics { contentDescription = opens }, lines = 1)
        }
    }

/** Between two rows of the same group, as far as their text goes. Beside one that is lit, whose ground ends there, it only has its place. */
@Composable
internal fun Hair(seen: Boolean = true) =
    Box(Modifier.padding(start = ROW_TEXT, end = ROW_SIDE).fillMaxWidth().height(1.dp).background(LocalTheme.current.ink.copy(alpha = if (seen) 0.12f else 0f)))

/**
 * The last row of a group that has others, and under the first songs that a music app found, where it found more: «Mostra altri»,
 * and at its end how many are not there ([left]) with the arrow, drawn as on the row of the events over ([Tally]). Where letters are
 * large its words take more lines, and the number stays at the end. TalkBack says it as a button, with the number: «Mostra altri, 18».
 */
@Composable
internal fun More(left: Int, show: () -> Unit) = More(left, plus = false, show)

/** And under the events, where the calendar has more than those found ([plus]): «57+». */
@Composable
internal fun More(left: Int, plus: Boolean, show: () -> Unit) {
    val words = stringResource(R.string.find_more)
    // Where the calendar has more than the events found, «57+».
    val count = if (plus) stringResource(R.string.events_more_beyond, left) else "$left"
    Row(
        Modifier
            .fillMaxWidth()
            .semantics { contentDescription = "$words, $count" }
            .press(onClick = show)
            .heightIn(min = RowHeight)
            .padding(start = ROW_TEXT, end = ROW_SIDE),
        Arrangement.spacedBy(ROW_GAP),
        Alignment.CenterVertically,
    ) {
        Say(words, Type.Small.copy(fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f).padding(vertical = 8.dp))
        Tally(count)
    }
}

/** What is said over the rows of a group. Over the row of the web only where something is over it (see rows). */
private val Group.title: Int
    get() = when (this) {
        Group.Sums -> R.string.find_sums
        Group.Clock -> R.string.find_clock_timer
        Group.Apps -> R.string.find_apps
        Group.Actions -> R.string.find_actions
        Group.Chats -> R.string.find_chats
        Group.Pages -> R.string.find_pages
        Group.People -> R.string.find_people
        Group.Events -> R.string.find_events
        Group.House -> R.string.find_house
        Group.Music -> R.string.find_music
        Group.Sms -> R.string.find_sms
        Group.Notices -> R.string.find_notices
        Group.Files -> R.string.find_files
        Group.Listen -> R.string.find_listen
        Group.Watch -> R.string.find_watch
        Group.Downloads -> R.string.find_downloads
        Group.Plan -> R.string.find_plan
        Group.Web -> R.string.find_web
        Group.Stores -> R.string.find_stores
        Group.Jot -> R.string.search_notes
        Group.FromWeb -> R.string.find_from_web
    }

@Composable
private fun Icons(rows: List<Found>, cols: Int, best: Found?, app: @Composable (AppEntry) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val marked = Modifier.background(LocalTheme.current.markedApp, RoundedCornerShape(ROUND - EDGE))
    for (line in rows.filterIsInstance<Found.App>().chunked(cols)) Row(Modifier.fillMaxWidth()) {
        for (one in line) key(one.id) { Box(Modifier.weight(1f).then(if (one == best) marked else Modifier).padding(vertical = 8.dp)) { app(one.app) } }
        if (line.size < cols) Spacer(Modifier.weight((cols - line.size).toFloat()))
    }
}

@Composable
private fun FoundRow(
    searching: Searching,
    one: Found,
    best: Boolean,
    home: Store?,
    typed: String,
    sight: InSight,
    apps: List<AppEntry>,
    jotted: Jotting,
    extent: Extent,
    unfolded: Set<String>,
    accent: Accent? = null,
    unfold: (app: String) -> Unit,
) {
    val search = searching.search
    val bare = searching.lights(one, best)
    when (one) {
        is Found.App -> {}
        is Found.Sum -> {
            val copy = stringResource(R.string.find_copy)
            Touched(searching, one, best, one.result, "${one.said} · $copy", copy, large = true) { MarkTile(Mark.Equals, bare) }
        }
        is Found.Action -> {
            val inside = stringResource(R.string.find_action_in, one.app.label)
            Touched(searching, one, best, one.name, inside, inside) { AppMark(one.app, bare) }
        }
        is Found.Chat -> Touched(searching, one, best, one.name, one.app.label, stringResource(R.string.find_open_chat)) {
            val side = with(LocalDensity.current) { MARK.roundToPx() }
            val photo by produceState(search.quick.photoNow(one)?.asImageBitmap(), one) { if (value == null) value = search.quick.photo(one, side)?.asImageBitmap() }
            // As a contact without one: a colour of its own, by its app and its shortcut, which stay when the name changes.
            photo?.let { Picture(it, CircleShape) } ?: TintedInitials(one.name, "${one.shortcut.`package`} ${one.shortcut.id}", Mark.Write)
        }
        is Found.Page -> {
            // What it opens the name of its group has said already: here only who can't see it hears it.
            Touched(searching, one, best, stringResource(one.page.title), "", stringResource(R.string.find_page_detail)) {
                search.settings?.let { AppMark(it, bare) } ?: MarkTile(Mark.Gear, bare)
            }
        }
        Found.Space -> Touched(searching, one, best, stringResource(R.string.private_space_search), "", stringResource(R.string.private_space_open_said)) {
            MarkTile(Mark.Lock, bare)
        }
        is Found.Call -> {
            val opens = stringResource(R.string.find_call_detail)
            Touched(searching, one, best, stringResource(R.string.find_call_number, one.number), opens, opens) { MarkTile(Mark.Call, bare) }
        }
        is Found.Human -> {
            val person = one.person
            // Which of the numbers it is, as Android calls it: "Mobile · 333 123 4567".
            val written = person.number?.let { number -> search.people.kind(person)?.let { "$it · $number" } ?: number }
            Touched(
                searching, one, best, person.name, listOfNotNull(person.nick, person.work, written).take(2).joinToString(" · "),
                stringResource(R.string.find_open_contact), hold = true,
                trailing = {
                    val number = person.number
                    if (number != null) {
                        Do(Mark.Write, stringResource(R.string.find_write_number, person.name)) { searching.start(People.write(number), one.reached) }
                        Do(Mark.Call, stringResource(R.string.find_call_number, person.name)) { searching.start(People.call(number), one.reached) }
                    }
                },
            ) { ContactFace(search.people, person) }
        }
        is Found.Event -> if (one.card) EventCard(searching, one, best) else EventRow(searching, one, best)
        is Found.Free -> FreeDay()
        is Found.NoCalendar -> {
            val title = stringResource(R.string.events_none_title)
            Touched(searching, one, best, title, stringResource(R.string.events_none_why), title) { MarkTile(Mark.Calendar, bare) }
        }
        is Found.Text -> MessageRow(searching, one, best, one.sms.said, stringResource(R.string.find_open_chat)) {
            // Who is not in the address book has the colour of their number, however each message writes it.
            one.sms.person?.let { ContactFace(search.people, it) } ?: TintedInitials(one.sms.said.who, one.sms.message.who.key, Mark.Write)
        }
        is Found.Notice -> {
            val does = if (one.found.chat != null) stringResource(R.string.find_open_chat) else stringResource(R.string.find_open_in, one.app.label)
            // Not every app says who wrote.
            MessageRow(searching, one, best, one.found.said, does, one.found.said.who.ifEmpty { one.app.label }) { AppMark(one.app, bare) }
        }
        is Found.OfHouse -> HouseRow(searching, one, best, typed, sight, accent)
        is Found.Board -> RoomBoard(searching, one.rooms, typed, sight)
        is Found.Somebody -> PersonRow(searching, one, best, one.thing, one.contact, sight)
        is Found.Document -> {
            val file = one.file
            val day = remember(file) {
                DateUtils.getRelativeTimeSpanString(file.changed, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS, DateUtils.FORMAT_ABBREV_ALL).toString()
            }
            Touched(
                searching, one, best, file.name, listOf(file.folder.name, day).filter { it.isNotEmpty() }.joinToString(" · "),
                stringResource(if (file.isApp) R.string.find_show_folder else R.string.find_open_file), hold = true,
            ) { Seen(search.files, file, bare) }
        }
        is Found.Tune -> {
            // One that says neither has only its name: the folder is that of every song, and says nothing of it.
            val of = listOfNotNull(one.song.artist, one.song.album).joinToString(" · ") { it.text }
            Touched(searching, one, best, one.song.title.text, of, stringResource(R.string.find_open_song), hold = true) { Seen(search.files, one.file, bare) }
        }
        is Found.Download -> {
            val opens = if (home == null) stringResource(R.string.find_open_browser) else stringResource(R.string.find_open_in, home.name)
            Touched(searching, one, best, one.app.name, one.app.about.ifEmpty { opens }, opens, hold = true) { DownloadMark(search.downloadIcons, one.app) }
        }
        is Found.Web -> {
            // Where it looks, and with what: the browser of the phone first, with its icon; the others are for who asks for them.
            // The search engine written on the page of the search, where the app opens pages, or else the app's own; with
            // neither, the row says to write one, and opens that page.
            val web = one.with ?: search.web
            val chosen by search.choices.now.collectAsStateWithLifecycle()
            val engine = remember(chosen.engine) { SearchEngine.read(chosen.engine) }?.takeIf { web?.browses == true }
            val title = if (one.with == null) stringResource(R.string.find_on_web, one.typed.quoted()) else stringResource(R.string.find_search_with, one.with.name)
            if (web == null || engine == null && !web.asks) {
                Touched(searching, one, best, title, stringResource(R.string.find_web_pick_engine), stringResource(R.string.find_web_pick_engine_does)) {
                    if (web == null) MarkTile(Mark.Globe, bare) else BrowserMark(web.app, apps, bare)
                }
            } else {
                val where = when {
                    engine != null -> if (one.with == null) stringResource(R.string.find_on_engine_with, engine.host, web.name) else engine.host
                    one.with == null -> stringResource(R.string.find_on_web_with, web.name)
                    else -> stringResource(R.string.find_own_engine)
                }
                Touched(searching, one, best, title, where, stringResource(R.string.find_opens, web.name)) { BrowserMark(web.app, apps, bare) }
            }
        }
        is Found.FromWeb -> FromWebRow(searching, one, sight)
        is Found.Plan -> PlanCard(searching, one, apps)
        is Found.Clock -> ClockCard(searching, one, apps)
        is Found.Jot -> JotRowView(searching, jotted, sight.calm, apps)
        is Found.Listen -> ListenRow(searching, one, sight.calm, extent, apps, unfolded, unfold)
        is Found.InStore -> {
            val opens = stringResource(if (one.store.asks == Asks.Empty) R.string.find_in_store_empty else R.string.find_in_store_detail)
            Touched(searching, one, best, stringResource(R.string.find_in_store, one.typed.quoted(), one.store.name), opens, opens) { MarkTile(Mark.Bag, bare) }
        }
        // Under the apps opened more, and never here.
        is Found.Again -> {}
    }
}

/** The icon of an [app] at the start of a row. One of glass has a tile there, as a mark has, and none where a mark is [bare]. */
@Composable
internal fun AppMark(app: AppEntry, bare: Boolean) = AppIcon(app, MARK, flat = true, seen = NoTile.takeIf { bare })

private val NoTile = { 0f }

/**
 * What was written, as a row says it back between its quotes: so that the name of who looks for it is still seen after it, it has
 * [SAID_MOST] signs at the most. It is cut where a word ends, with the «…» on the last one, which takes it along to the next line:
 * cut where the room ended, «set me a timer for 10 m…» read as metres. Not after a little word ([NEVER_LAST]), which goes too as
 * long as [SAID_LEAST] signs are left: «Accendi la luce della…» and «Mettimi un timer di un…» read as sentences left halfway, and
 * made the row longer. A number stays, or «alle 15» would lose its hour. Where a cut between two words would leave less than
 * [SAID_LEAST], as before a very long word, it is cut where the room ends, never between the two halves of a sign that is two, as
 * an emoji is. What ends with a stop of its own has only the «…»: «aspetta… aspetta……».
 */
internal fun String.short(): String {
    if (length <= SAID_MOST) return this
    // The last sign of the room may be the space that ends a word.
    var end = take(SAID_MOST).lastIndexOf(' ')
    if (end < SAID_LEAST) {
        end = SAID_MOST - 1
        if (this[end - 1].isHighSurrogate()) end--
    } else {
        while (true) {
            val kept = take(end).trimEnd()
            val space = kept.lastIndexOf(' ')
            if (space < 0 || kept.substring(space + 1).lowercase() !in NEVER_LAST || kept.take(space).trimEnd().length < SAID_LEAST) break
            end = space
        }
    }
    return take(end).trimEnd { it.isWhitespace() || it in STOPS } + "…"
}

/** How many signs of what was written a row says back at the most, its «…» with them; and how many it says at the least where it cuts. */
private const val SAID_MOST = 24
private const val SAID_LEAST = 12

/**
 * The little words after which what a row says back is not cut: articles, prepositions, «e» and «o» (29 December 2026). Not the
 * LITTLE_WORDS of Written.kt, which are more: those are for who reads a title.
 */
private val NEVER_LAST = setOf(
    "il", "lo", "la", "i", "gli", "le", "un", "uno", "una",
    "di", "a", "da", "in", "con", "su", "per", "tra", "fra", "e", "ed", "o",
    "del", "dello", "della", "dei", "degli", "delle", "al", "allo", "alla", "ai", "agli", "alle", "dal", "dalla", "nel", "nella", "sul", "sulla",
    "the", "a", "an", "of", "for", "to", "in", "on", "at", "by", "with", "from", "and", "or",
)

/** What a cut leaves out before its «…»: «luce,…» and «aspetta……» had two stops. */
private val STOPS = setOf('…', '.', ',', ';', ':')

/**
 * What was written, between the quotes of a row that says it back: [short], with a short number held to a short word after it and a
 * number to the sign of its unit, or of money before it ([numbersHeld]). At 200% «Cerca “timer 10 / minuti” sul web» and
 * «“timer 1 / ora e 30”» went on to the next line between the two. Only how it goes on to the next line: what is looked for, or
 * sent, is what was written.
 */
internal fun String.quoted(): String = short().numbersHeld()

/**
 * What was written with a number held to the word of letters after it, as on the card of an event ([numbersKept]), and never to
 * another number: held together, «“055 123 4567”» was 206 dp at 200%, wider than a row of the narrowest phone, and Android broke it
 * inside a number; «IT60 X054 2811 1010…» on every phone. Only a number of four digits at the most, as hours, minutes, amounts and
 * years are, all of them counted, those before a point, a comma, a colon, a slash or a dash too (15:00, 1.500, 7.30, 30/12, 2-3), with
 * its minus (-5 gradi); and never the end of a word, but one digit after a letter and an apostrophe («l'8 marzo», «dell'8 marzo»). A
 * longer number, or a word, is one piece for Android already: held, it and the word after it were one piece of 284 dp at 200% in
 * «“chiama 3331234567 domani”» (alone the number is 166), of 351 in «“555-123-4567 tomorrow”» and of 308 in «“333.123.4567 domani”»
 * (alone 203 and 191), of 257 in «“COVID-19 sintomi”», of 242 in «“dell'11 settembre”» and of 256 in «“nell'800 musicisti”»: wider
 * than a row of a phone 360 dp wide, 240, and Android broke them inside the number or a word. With one digit after an apostrophe the
 * widest is «“nell'8 settembre”», 237. Five digits are already too many: «“10000 chilometri”» would be 245.
 * Nor to a long word: only to one of ten letters at the most, and only where number, space and word are [HELD_MOST] signs at the
 * most (30 December 2026). Held, «17 aggiornamento”» of «android 17 aggiornamento» was 247 dp, «18:40 prenotazione”» 266, «“2026
 * compleanno”» 264 and «“1/1/26 capodanno”» 258, and on a phone 360 dp wide Android broke them inside the word; now the widest of
 * eleven thousand sentences is «“300 pagamento”», 234, and «300 chilometri» goes on to the next line between its words, as «2026
 * compleanno» does. The count begins at the digit: after an apostrophe «“dell'8 compleanno”» is still 267, but nobody writes so.
 * And a number keeps the sign of its unit after it, however long it is ([NUMBER_AND_SIGN]): apart, at 200% «Cerca “affitto 750 / € al
 * mese” sul web» began a line with «€» on a phone 411 dp wide; held, the widest is «“1.500.000 €”», 182 dp. A sign of money before it,
 * «€ 50», goes with it too, and then it is not held to the word after it ([SIGN_AND_NUMBER]): held to that word, «Cerca “cena € / 50
 * stasera” sul web» ended a line with «€», and all held «“€ 10 compleanno”» would be 251 dp; the widest is «“€ 1.500.000», 170. So
 * the row of a note says what was written under «Scritta in Note».
 */
internal fun String.numbersHeld(): String =
    replace(NUMBER_AND_WORD) { if (it.value.length + it.groupValues[2].length <= HELD_MOST) "${it.groupValues[1]}\u00A0" else it.value }
        .replace(NUMBER_AND_SIGN, "\u00A0").replace(SIGN_AND_NUMBER, "\u00A0")

/** How many signs a number, its space and the word after it are at the most, to be held: with 14, «“300 compleanno”» would be 248 dp. */
private const val HELD_MOST = 13

private val NUMBER_AND_WORD = Regex("""(?<![\p{L}\d.,:/-])(?<![€£$] )((?<=\p{L}['’])\d|(?<!\p{L}['’])-?\d(?:[.,:/-]?\d){0,3}) (?=(\p{L}{1,10})(?!\p{L}))""")

private val NUMBER_AND_SIGN = Regex("""(?<=\d) (?=[€£$%°])""")

private val SIGN_AND_NUMBER = Regex("""(?<=[€£$]) (?=-?\d)""")

private val Filed.hasPicture: Boolean get() = type.startsWith("image/") || type.startsWith("video/") || song != null

internal val Filed.mark: Mark
    get() = when {
        type.startsWith("image/") -> Mark.Picture
        type.startsWith("video/") -> Mark.Film
        plays -> if (sings) Mark.Note else Mark.Wave
        isApp || "zip" in type || "compressed" in type -> Mark.Parcel
        else -> Mark.Paper
    }

/** The picture of a [file], as soon as it is there; until then, and if it has none, the mark of what it is, on its ground or [bare]. */
@Composable
private fun Seen(files: Files, file: Filed, bare: Boolean) {
    val side = with(LocalDensity.current) { MARK.roundToPx() }
    val picture by produceState(files.pictureNow(file)?.asImageBitmap(), file) {
        if (value == null && file.hasPicture) value = files.picture(file, side)?.asImageBitmap()
    }
    picture?.let { Picture(it, RoundedCornerShape(12.dp)) } ?: MarkTile(file.mark, bare)
}

/** A picture may be all white on a light pane, or black on a dark one: the thread says where it ends. */
@Composable
private fun Picture(image: ImageBitmap, shape: Shape) =
    Image(image, null, Modifier.size(MARK).clip(shape).border(1.dp, LocalTheme.current.ink.copy(alpha = 0.12f), shape), contentScale = ContentScale.Crop)

/** What a row is, wherever it is, also when what is found has been looked for again meanwhile: as [Searching.holds] has it. */
private val Found.arrival: Any get() = javaClass to id

/** When the finger that is on a row came down, on the clock of the touches: null while there is none. */
internal class Down(var at: Long? = null)

/**
 * Writes in [down] when a finger came down on this, until the last finger is up and what it did is done. The finger is only looked
 * at: nothing of it is taken from the row, nor from the list.
 */
internal fun Modifier.seesDown(down: Down): Modifier = pointerInput(down) {
    awaitEachGesture {
        try {
            down.at = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).uptimeMillis
            // Until the last finger is up, and what it did is done.
            do {
                val event = awaitPointerEvent(PointerEventPass.Final)
            } while (event.changes.any { it.pressed })
        } finally {
            down.at = null
        }
    }
}

/**
 * Whether the touch on the row of [one], whose finger came [down] when it did, was for it: not less than half a second after the row
 * came where it is (Arrivals). Who has the screen read, or uses a keyboard, has no finger: it is now.
 */
internal fun Searching.cameFor(one: Found, down: Down): Boolean = came.counts(one.arrival, down.at ?: SystemClock.uptimeMillis())

/** The row of [one] has done what it does: for half a second a touch on it counts no more ([Arrivals.ran]). */
internal fun Searching.ran(one: Found) = came.ran(one.arrival, SystemClock.uptimeMillis())

/**
 * A row: what was found, and what touching it does, that TalkBack says too. One that [opens] nothing is only read. What a row
 * says that is [spoken] is read aloud also when it changes by itself. What is of a certain [time] says it at the other end of
 * its title. Before the [detail] there may be [where] something is, which is cut first where there is no room; with it, what is
 * [also] said there for a while, in the place of the detail or before it again, has its lines there already. What is [trailing]
 * is at the end of the row, and [under] what it says there may be more.
 */
@Composable
internal fun Touched(
    searching: Searching,
    one: Found,
    best: Boolean,
    title: String,
    detail: String,
    does: String,
    modifier: Modifier = Modifier,
    time: String? = null,
    large: Boolean = false,
    hold: Boolean = false,
    opens: Boolean = true,
    spoken: Boolean = false,
    lines: Int = 1,
    where: String? = null,
    also: String? = null,
    under: @Composable () -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
    sign: @Composable () -> Unit,
) {
    val theme = LocalTheme.current
    val quiet = keyboardAway()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    // As under the finger for as long as its menu is there, or nobody could say of which of them it is.
    val lit = pressed || searching.holds(one)
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val ground = if (lit) theme.ink.copy(alpha = 0.14f) else if (best) theme.marked else Color.Transparent
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    // As with an app that is held: the keyboard goes, or the menu could open behind it. Whether it was there says how far down
    // the pane will go.
    val ask = {
        val up = keyboard.getBottom(density) > 0
        quiet()
        searching.held = Searching.Held(one, bounds, up)
    }
    val said = if (spoken) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
    // A finger that came down less than half a second after the row came where it is was on its way to something else: to the
    // row that was there, before one that came late, or that something that came moved (Arrivals).
    val down = remember { Down() }
    val seen = Modifier.seesDown(down)
    val touch = said.then(seen).combinedClickable(source, indication = null, onClickLabel = does, onLongClick = if (hold) ask else null) {
        if (searching.cameFor(one, down)) {
            if (one !is Found.Sum) quiet()
            searching.run(one)
        }
    }
    // Only what is written there, and not all of the row with its button: when who has the screen read asks for something that
    // does nothing, Android puts a finger in the middle of it.
    val read = said.semantics(mergeDescendants = true) { }
    Row(
        modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .background(ground, RoundedCornerShape(ROUND - EDGE))
            .then(if (opens) touch else Modifier)
            .heightIn(min = 58.dp)
            .padding(horizontal = ROW_SIDE, vertical = 8.dp),
        Arrangement.spacedBy(ROW_GAP),
        Alignment.CenterVertically,
    ) {
        sign()
        Column(Modifier.weight(1f)) {
            Column(if (opens) Modifier else read, Arrangement.spacedBy(1.dp)) {
                val soft = if (best || lit) theme.softMarked else theme.soft
                if (time != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Say(title, modifier = Modifier.weight(1f).alignByBaseline(), lines = 1)
                        Say(time, Type.Small, soft, Modifier.alignByBaseline(), lines = 1)
                    }
                } else {
                    // What acts on something has to say all of its name: in a house many begin with the same word. And what says what a
                    // touch does says all of it, on as many lines as it takes, about as long as each other.
                    Say(title, (if (large) Type.Section else Type.Body).even(one.saysWhatItDoes), lines = if (one.saysWhatItDoes) Int.MAX_VALUE else if (one is Found.OfHouse) 2 else 1)
                }
                if (where != null) WhereAndHow(where, detail, soft, also) else if (detail.isNotEmpty()) Say(detail, Type.Small.even(one.saysWhatItDoes), soft, lines = if (one.saysWhatItDoes) Int.MAX_VALUE else lines)
            }
            under()
        }
        trailing()
    }
}

/** Another thing that can be done with a row. */
@Composable
internal fun Do(mark: Mark, label: String, run: () -> Unit) {
    val theme = LocalTheme.current
    Box(
        Modifier
            .finger(Modifier.press(onClick = run).semantics { contentDescription = label })
            .size(ButtonHeight)
            .background(theme.hint, CircleShape),
        Alignment.Center,
    ) { MarkIcon(mark, theme.ink, size = 20.dp) }
}

/** A place where the search does not look yet: Android may have to allow it, and when it did not there is [help]. It can be told not to ask again. */
@Composable
private fun Offer(group: Group, sources: Sources, help: () -> Unit) {
    val quiet = keyboardAway()
    val (mark, also) = when (group) {
        Group.House -> Mark.House to R.string.find_also_house
        Group.Sms -> Mark.Write to R.string.find_also_sms
        Group.Notices -> Mark.Bell to R.string.find_also_notices
        Group.Events -> Mark.Calendar to R.string.find_also_events
        // The music comes with the files, as long as nobody has said anything of it.
        Group.Files -> Mark.Folder to if (Group.Music.name !in sources.choices.groups) R.string.find_also_files else R.string.find_also_only_files
        else -> Mark.Person to R.string.find_also_people
    }
    // Android has said no: what can be done about it is on our page, and it is not asked the same again from here.
    val stuck = sources.stuck(group)
    val ask = {
        if (stuck) {
            quiet()
            help()
        } else {
            sources.turn(group, true)
        }
    }
    OfferRow(mark, stringResource(also), if (stuck) stringResource(R.string.find_stuck) else sources.asks(group), ask) { sources.quiet(group) }
}

/** What is offered at the end of the results: what it [says], with [under] it what there is to know, what a touch does ([ask]), and the X that has it [quiet]. */
@Composable
private fun OfferRow(mark: Mark, says: String, under: String?, ask: () -> Unit, quiet: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = ROW_SIDE), verticalAlignment = Alignment.CenterVertically,
) {
    val theme = LocalTheme.current
    Row(
        Modifier.weight(1f).press(onClick = ask).heightIn(min = 58.dp).padding(vertical = 8.dp),
        Arrangement.spacedBy(ROW_GAP),
        Alignment.CenterVertically,
    ) {
        MarkTile(mark)
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Say(says, Type.Body.even())
            under?.let { Say(offerLines(it), Type.Small.even(), theme.soft) }
        }
    }
    val no = stringResource(R.string.find_no_offer)
    // As far as the edge of the row, so that its sign is right under the one at the end of the field.
    Box(Modifier.press(onClick = quiet).semantics { contentDescription = no }.size(48.dp), Alignment.Center) { GlyphIcon(Glyph.Close, theme.soft, size = 18.dp) }
}

/**
 * What there is to know under an offer, on a line of its own after its colon: what Android does, and under it what myGlass does.
 * Left to break where the row ends, the last word of it went alone on a line of its own («basta», "them"). The page of the search
 * says it in one line with what the source finds, and TalkBack reads the same words.
 */
internal fun offerLines(under: String): String = under.replaceFirst(": ", ":\n")

/**
 * These letters in lines about as long as each other, where [even]: from 130% «Lo permetti nella pagina di / Android» left a word
 * alone on the last line.
 */
private fun TextStyle.even(even: Boolean = true): TextStyle = if (even) copy(lineBreak = LineBreak.Heading) else this

/**
 * Where notes go, offered to who has never chosen: a touch opens the page of the search where that is chosen, and [show]s it. The
 * words stay in the field, and go nowhere from here.
 */
@Composable
private fun JotOffer(sources: Sources, show: () -> Unit) {
    val quiet = keyboardAway()
    val ask = {
        quiet()
        show()
    }
    OfferRow(Mark.Jot, stringResource(R.string.find_jot_offer), stringResource(R.string.find_jot_offer_where), ask) { sources.quiet(Group.Jot) }
}

/**
 * The music apps, offered last: a touch opens the page of the search where they are, and [show]s them. Nothing reaches any of them
 * from here: each is turned on there, with a finger.
 */
@Composable
private fun PlayersOffer(sources: Sources, show: () -> Unit) {
    val quiet = keyboardAway()
    val ask = {
        quiet()
        show()
    }
    OfferRow(Mark.Note, stringResource(R.string.find_also_players), stringResource(R.string.find_also_players_where), ask, sources::quietPlayers)
}

/** What myCar is for a search where nothing has looked for it yet: nothing. */
private val NO_CAR = MutableStateFlow(CarRows())
