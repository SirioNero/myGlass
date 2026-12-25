package io.github.sirionero.myglass.search

import android.text.format.DateUtils
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.home.scrollsAlone
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.readable
import kotlinx.coroutines.flow.collectLatest

/** The slow sources are shown together: this is how long the first of them wait for the others. */
private const val PATIENCE = 150L

/** How many rows of a group are there before somebody asks for the others. */
private const val FEW = 3

/** What the slow sources found for the words [of]; it is [whole] when all of them have answered, and [Search.ready] was true. */
private class Tail(val of: String, val sections: List<Section<Found>>, val whole: Boolean)

/** What the page showed in the frame before: what was [typed], and the group that was [first]. */
private class Shown(var typed: String, var first: Group?)

/**
 * What is found for [typed], in groups: the apps and what the phone can do at once, in the same frame as the letter,
 * and under them what takes longer. [padding] is the room that the field and the keyboard take; an [app] is drawn, and
 * answers the finger, as in the list of all of them.
 */
@Composable
fun SearchResults(searching: Searching, typed: String, apps: List<AppEntry>, cols: Int, list: LazyListState, padding: PaddingValues, app: @Composable (AppEntry) -> Unit) {
    val search = searching.search
    val sources = searching.sources
    val ready by search.ready.collectAsStateWithLifecycle()
    val stores by search.stores.all.collectAsStateWithLifecycle()
    val on = sources.on
    val home = remember(stores, sources.choices.store) { search.stores.home(sources.choices.store) }
    val now = remember(typed, apps, on, ready) { search.now(typed, apps, on) }
    val last = remember(typed, on, ready, stores) { search.last(typed, on) }
    var tail by remember { mutableStateOf(Tail("", emptyList(), false)) }
    var all by remember { mutableStateOf(emptySet<Group>()) }
    LaunchedEffect(search, on) { search.begin(on) }
    LaunchedEffect(typed, apps, on, ready) {
        gather(search.slow(typed, on), last, PATIENCE) { tail = Tail(typed, it, false) }
        tail = Tail(typed, tail.sections, ready)
    }
    // Until the slow sources have answered, what they found for the letter before stays there, with the words of now.
    val under = remember(tail, last) { tail.sections.map { old -> last.firstOrNull { it.group == old.group } ?: old } }
    val answered = tail.of == typed
    val best = firstOf(now, under, all = answered && tail.whole)

    DisposableEffect(searching, list) {
        list.requestScrollToItem(0)
        onDispose { searching.onGo.forget() }
    }
    val first = (now.firstOrNull() ?: under.firstOrNull())?.group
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
        searching.onGo.found(typed, best, known = best != null || answered && tail.whole)
    }
    KeyboardLeaves(list.interactionSource)

    LazyColumn(Modifier.fillMaxSize().scrollsAlone(list), list, padding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        for (section in now + under) item(key = section.group, contentType = if (section.group == Group.Apps) 1 else 2) {
            val slow = section.group > Group.Pages
            Column(if (slow) Modifier.animateItem(tween(160), null, null) else Modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val few = if (section.group == Group.Apps) 2 * cols else if (section.group == Group.Stores) section.rows.size else FEW
                val open = section.group in all
                Heading(section.group, home, more = if (!open && section.rows.size > few) ({ all += section.group }) else null)
                val rows = if (open) section.rows else section.rows.take(few)
                if (section.group == Group.Apps) {
                    Icons(rows, cols, best, app)
                } else {
                    Ground { for (one in rows) key(one.id) { FoundRow(searching, one, one == best, home) } }
                }
            }
        }
        val offered = if (typed.trim().length < 3 || !tail.whole) emptyList() else listOf(Group.People, Group.Files).filter { sources.offers(it) }
        if (offered.isNotEmpty()) item(key = "offers") {
            Ground(Modifier.animateItem(tween(160), null, null)) { for (group in offered) key(group) { Offer(group, sources) } }
        }
        if (now.isEmpty() && under.isEmpty() && answered) item(key = "none") {
            Say(stringResource(R.string.find_none), Type.Body, LocalTheme.current.onWallpaper, Modifier.padding(horizontal = 12.dp, vertical = 20.dp))
        }
    }
}

/**
 * Who scrolls a list is looking, and no longer typing: the keyboard makes room, and with it goes the caret, for which
 * all the glass of the screen is drawn again each time it blinks. [scrolled] is what the list says of the finger.
 */
@Composable
fun KeyboardLeaves(scrolled: InteractionSource) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focuses = LocalFocusManager.current
    LaunchedEffect(scrolled) {
        scrolled.interactions.collect {
            if (it is DragInteraction.Start) {
                focuses.clearFocus()
                keyboard?.hide()
            }
        }
    }
}

/**
 * The apps opened more, a row of them over all the others, for whom is [looking] for one; until there are enough, none.
 * The row is there all the time, with no height while nobody looks for anything, and only then it changes: it comes in
 * with the list, and nothing is composed for it. [gap] is the room between it and what is over it.
 */
@Composable
fun MostUsed(searching: Searching, apps: List<AppEntry>, cols: Int, looking: () -> Boolean, gap: Dp, app: @Composable (AppEntry) -> Unit) {
    var most by remember { mutableStateOf(emptyList<AppEntry>()) }
    LaunchedEffect(searching, apps, cols) {
        snapshotFlow(looking).collectLatest { now -> if (!now) searching.search.most(cols, apps).collect { most = it } }
    }
    Column(
        Modifier.layout { measurable, constraints ->
            val row = measurable.measure(constraints)
            val shown = row.height > 0 && looking()
            layout(row.width, if (shown) gap.roundToPx() + row.height else 0) { if (shown) row.place(0, gap.roundToPx()) }
        },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (most.size == cols) {
            Title(stringResource(R.string.find_most), Modifier.padding(horizontal = 12.dp))
            Icons(most.map { Found.App(it) }, cols, null, app)
        }
    }
}

@Composable
private fun Title(text: String, modifier: Modifier = Modifier) {
    val colour = LocalTheme.current.onWallpaper
    Say(text, Type.Small.copy(fontWeight = FontWeight.SemiBold, shadow = halo(colour)), colour, modifier.semantics { heading() }, lines = 1)
}

/** As under the names of the apps: a photo may have any colour behind them. */
private fun halo(colour: Color) = Shadow((if (colour.red > 0.5f) Color.Black else Color.White).copy(alpha = 0.55f), Offset(0f, 1f), 7f)

/** What the rows under it are, and [home], the store where those to download open. */
@Composable
private fun Heading(group: Group, home: Store?, more: (() -> Unit)?) {
    val theme = LocalTheme.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).heightIn(min = 24.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Title(stringResource(group.title))
        if (group == Group.Downloads) {
            val opens = stringResource(R.string.find_opens, home?.name ?: "f-droid.org")
            Say(opens, Type.Small.copy(shadow = halo(theme.onWallpaper)), theme.onWallpaper.copy(alpha = 0.8f), Modifier.weight(1f), lines = 1)
        } else {
            Spacer(Modifier.weight(1f))
        }
        if (more != null) {
            val style = Type.Small.copy(fontWeight = FontWeight.SemiBold, shadow = halo(theme.onWallpaper))
            Say(stringResource(R.string.find_more), style, theme.onWallpaper, Modifier.press(onClick = more).padding(start = 12.dp, top = 10.dp, bottom = 10.dp), lines = 1)
        }
    }
}

private val Group.title: Int
    get() = when (this) {
        Group.Sums -> R.string.find_sums
        Group.Apps -> R.string.find_apps
        Group.Actions -> R.string.find_actions
        Group.Pages -> R.string.find_pages
        Group.People -> R.string.find_people
        Group.Files -> R.string.find_files
        Group.Downloads -> R.string.find_downloads
        Group.Web -> R.string.find_web
        Group.Stores -> R.string.find_stores
    }

/** One pane for all the rows of a group. */
@Composable
private fun Ground(modifier: Modifier = Modifier, rows: @Composable () -> Unit) =
    Column(modifier.fillMaxWidth().glass(readable(Pane.Card.copy(radius = 24.dp))).padding(6.dp)) { rows() }

/** Apps in the same columns as in the list of all of them. The [best] is the one that "Go" opens. */
@Composable
private fun Icons(rows: List<Found>, cols: Int, best: Found?, app: @Composable (AppEntry) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val marked = Modifier.background(LocalTheme.current.onWallpaper.copy(alpha = 0.13f), RoundedCornerShape(22.dp))
    for (line in rows.filterIsInstance<Found.App>().chunked(cols)) Row(Modifier.fillMaxWidth()) {
        for (one in line) key(one.id) { Box(Modifier.weight(1f).then(if (one == best) marked else Modifier).padding(vertical = 8.dp)) { app(one.app) } }
        if (line.size < cols) Spacer(Modifier.weight((cols - line.size).toFloat()))
    }
}

@Composable
private fun FoundRow(searching: Searching, one: Found, best: Boolean, home: Store?) {
    val search = searching.search
    when (one) {
        is Found.App -> {}
        is Found.Sum -> {
            val copy = stringResource(R.string.find_copy)
            Touched(searching, one, best, one.result, "${one.said} · $copy", copy, large = true) { MarkTile(Mark.Equals) }
        }
        is Found.Action -> {
            val inside = stringResource(R.string.find_action_in, one.app.label)
            Touched(searching, one, best, one.name, inside, inside) { AppIcon(one.app, MARK, flat = true) }
        }
        is Found.Page -> {
            val opens = stringResource(R.string.find_page_detail)
            Touched(searching, one, best, stringResource(one.page.title), opens, opens) { MarkTile(Mark.Tune) }
        }
        is Found.Call -> {
            val opens = stringResource(R.string.find_call_detail)
            Touched(searching, one, best, stringResource(R.string.find_call_number, one.number), opens, opens) { MarkTile(Mark.Call) }
        }
        is Found.Human -> {
            val person = one.person
            Touched(
                searching, one, best, person.name, listOfNotNull(person.nick, person.work, person.number).take(2).joinToString(" · "),
                stringResource(R.string.find_open_contact), hold = true,
                trailing = {
                    val number = person.number
                    if (number != null) {
                        Do(Mark.Write, stringResource(R.string.find_write_number, person.name)) { searching.start(People.write(number)) }
                        Do(Mark.Call, stringResource(R.string.find_call_number, person.name)) { searching.start(People.call(number)) }
                    }
                },
            ) {
                val face by produceState(search.people.faceNow(person)?.asImageBitmap(), person) { if (value == null) value = search.people.face(person)?.asImageBitmap() }
                face?.let { Picture(it, CircleShape) } ?: Initials(person.name)
            }
        }
        is Found.Document -> {
            val file = one.file
            val day = remember(file) {
                DateUtils.getRelativeTimeSpanString(file.changed, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS, DateUtils.FORMAT_ABBREV_ALL).toString()
            }
            Touched(
                searching, one, best, file.name, listOf(file.folder.name, day).filter { it.isNotEmpty() }.joinToString(" · "),
                stringResource(if (file.isApp) R.string.find_show_folder else R.string.find_open_file), hold = true,
            ) {
                val side = with(LocalDensity.current) { MARK.roundToPx() }
                val picture by produceState(search.files.pictureNow(file)?.asImageBitmap(), file) {
                    if (value == null && file.hasPicture) value = search.files.picture(file, side)?.asImageBitmap()
                }
                picture?.let { Picture(it, RoundedCornerShape(12.dp)) } ?: MarkTile(file.mark)
            }
        }
        is Found.Download -> {
            val opens = if (home == null) stringResource(R.string.find_open_browser) else stringResource(R.string.find_open_in, home.name)
            Touched(searching, one, best, one.app.name, one.app.about.ifEmpty { opens }, opens, hold = true) { ToFetch(one.app.name) }
        }
        is Found.Web -> {
            val web = search.web
            val opens = if (web == null || !web.asks) stringResource(R.string.find_on_web_page) else stringResource(R.string.find_opens, web.name)
            Touched(searching, one, best, stringResource(R.string.find_on_web, one.typed.short()), opens, opens) { MarkTile(Mark.Globe) }
        }
        is Found.InStore -> {
            val opens = stringResource(if (one.store.asks == Asks.Empty) R.string.find_in_store_empty else R.string.find_in_store_detail)
            Touched(searching, one, best, stringResource(R.string.find_in_store, one.typed.short(), one.store.name), opens, opens) { MarkTile(Mark.Bag) }
        }
    }
}

/** So that the name of who looks for it is still seen after it. */
private fun String.short(): String = if (length <= 24) this else take(23).trimEnd() + "…"

private val Filed.hasPicture: Boolean get() = type.startsWith("image/") || type.startsWith("video/")

private val Filed.mark: Mark
    get() = when {
        type.startsWith("image/") -> Mark.Picture
        type.startsWith("video/") -> Mark.Film
        type.startsWith("audio/") -> Mark.Note
        isApp || "zip" in type || "compressed" in type -> Mark.Parcel
        else -> Mark.Paper
    }

@Composable
private fun Picture(image: ImageBitmap, shape: Shape) = Image(image, null, Modifier.size(MARK).clip(shape), contentScale = ContentScale.Crop)

/** A row: what was found, and what touching it does, that TalkBack says too. */
@Composable
private fun Touched(
    searching: Searching,
    one: Found,
    best: Boolean,
    title: String,
    detail: String,
    does: String,
    large: Boolean = false,
    hold: Boolean = false,
    trailing: @Composable RowScope.() -> Unit = {},
    sign: @Composable () -> Unit,
) {
    val theme = LocalTheme.current
    val keyboard = LocalSoftwareKeyboardController.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val ground = when {
        pressed -> theme.ink.copy(alpha = 0.12f)
        best -> theme.marked
        else -> Color.Transparent
    }
    Row(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .background(ground, RoundedCornerShape(18.dp))
            .combinedClickable(source, indication = null, onClickLabel = does, onLongClick = if (hold) ({ searching.held = Searching.Held(one, bounds) }) else null) {
                if (one !is Found.Sum) keyboard?.hide()
                searching.run(one)
            }
            .heightIn(min = 58.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        sign()
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            Say(title, if (large) Type.Head.copy(fontSize = 24.sp) else Type.Body, lines = if (one is Found.Web || one is Found.InStore) 2 else 1)
            if (detail.isNotEmpty()) Say(detail, Type.Small, if (best) theme.softMarked else theme.soft, lines = if (one is Found.InStore) 2 else 1)
        }
        trailing()
    }
}

/** Another thing that can be done with a row. */
@Composable
private fun Do(mark: Mark, label: String, run: () -> Unit) {
    val theme = LocalTheme.current
    Box(
        Modifier.press(onClick = run).semantics { contentDescription = label }.size(42.dp).background(theme.ink.copy(alpha = 0.08f), CircleShape),
        Alignment.Center,
    ) { MarkIcon(mark, theme.ink, size = 20.dp) }
}

/** A place where the search does not look yet: Android has to allow it, and it can be told not to ask again. */
@Composable
private fun Offer(group: Group, sources: Sources) = Row(Modifier.fillMaxWidth().padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    val theme = LocalTheme.current
    val files = group == Group.Files
    Row(
        Modifier.weight(1f).press { sources.turn(group, true) }.heightIn(min = 58.dp).padding(vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        MarkTile(if (files) Mark.Folder else Mark.Person)
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Say(stringResource(if (files) R.string.find_also_files else R.string.find_also_people))
            Say(stringResource(if (files) R.string.find_also_files_detail else R.string.find_also_people_detail), Type.Small, theme.soft)
        }
    }
    val no = stringResource(R.string.find_no_offer)
    Box(Modifier.press { sources.quiet(group) }.semantics { contentDescription = no }.size(48.dp), Alignment.Center) { GlyphIcon(Glyph.Close, theme.soft, size = 18.dp) }
}
