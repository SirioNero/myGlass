package io.github.sirionero.myglass.search

import android.graphics.Rect as AndroidRect
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.DragInteraction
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import io.github.sirionero.myglass.apps.AppWithName
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.home.COLS
import io.github.sirionero.myglass.home.Choice
import io.github.sirionero.myglass.home.MenuCard
import io.github.sirionero.myglass.home.aboutApp
import io.github.sirionero.myglass.home.iconBox
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.readable

/** The slow sources are shown together: this is how long the first of them wait for the others. */
private const val PATIENCE = 150L

/** How many rows of a group are there before somebody asks for the others. */
private const val FEW = 3

/** What the slow sources found for the words [of]; it is [whole] when all of them have answered. */
private class Tail(val of: String, val sections: List<Section<Found>>, val whole: Boolean)

/**
 * What is found for [typed], in groups: the apps and what the phone can do at once, in the same frame as the letter,
 * and under them what takes longer. [padding] is the room that the field and the keyboard take.
 */
@Composable
fun SearchResults(searching: Searching, typed: String, apps: List<AppEntry>, iconSize: Dp, padding: PaddingValues, modifier: Modifier = Modifier) {
    val search = searching.search
    val sources = searching.sources
    val keyboard = LocalSoftwareKeyboardController.current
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
        tail = Tail(typed, tail.sections, true)
    }
    // Until the slow sources have answered, what they found for the letter before stays there, with the words of now.
    val under = remember(tail, last) { tail.sections.map { old -> last.firstOrNull { it.group == old.group } ?: old } }
    val answered = tail.of == typed
    val best = now.firstOrNull()?.rows?.first() ?: if (answered) under.firstOrNull()?.rows?.first() else null

    val list = rememberLazyListState()
    val before = remember { arrayOf(typed) }
    SideEffect {
        // Another letter is looked at from the top, in the same frame.
        if (before[0] != typed) {
            before[0] = typed
            list.requestScrollToItem(0)
            searching.forget()
        }
        if (best != null || answered && tail.whole) searching.found(best)
    }
    LaunchedEffect(list) { list.interactionSource.interactions.collect { if (it is DragInteraction.Start) keyboard?.hide() } }

    LazyColumn(modifier.fillMaxSize(), list, padding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        for (section in now + under) item(key = section.group, contentType = if (section.group == Group.Apps) 1 else 2) {
            val slow = section.group > Group.Pages
            Column(if (slow) Modifier.animateItem(tween(160), null, null) else Modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val few = if (section.group == Group.Apps) 2 * COLS else if (section.group == Group.Stores) section.rows.size else FEW
                val open = section.group in all
                Heading(section.group, home, more = if (!open && section.rows.size > few) ({ all += section.group }) else null)
                val rows = if (open) section.rows else section.rows.take(few)
                if (section.group == Group.Apps) {
                    Icons(searching, rows, best, iconSize)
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

/** The menu of what is held, over everything else of the list. [screen] is the size of what it is drawn in. */
@Composable
fun SearchMenu(searching: Searching, screen: Size) {
    val held = searching.held ?: return
    BackHandler { searching.held = null }
    MenuCard(held.at, choices(searching, held.found), screen) { searching.held = null }
}

/** The four apps that are opened more, for a list that is opened to look for one. */
@Composable
fun MostUsed(searching: Searching, apps: List<AppEntry>, iconSize: Dp, modifier: Modifier = Modifier) {
    // As they were when the list was opened: opening one must not move the others while it opens.
    val most = remember(apps) { searching.search.most(COLS, apps).map { Found.App(it) } }
    if (most.size < COLS) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Title(stringResource(R.string.find_most), Modifier.padding(horizontal = 12.dp))
        Icons(searching, most, null, iconSize)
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
            val where = if (home == null) stringResource(R.string.find_opens_browser) else stringResource(R.string.find_opens_in, home.name)
            Say(where, Type.Small.copy(shadow = halo(theme.onWallpaper)), theme.onWallpaper.copy(alpha = 0.8f), Modifier.weight(1f), lines = 1)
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

/** Apps as the list has them, in the same columns. */
@Composable
private fun Icons(searching: Searching, rows: List<Found>, best: Found?, iconSize: Dp) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    for (line in rows.filterIsInstance<Found.App>().chunked(COLS)) Row(Modifier.fillMaxWidth()) {
        for (one in line) key(one.id) { FoundApp(searching, one, one == best, iconSize, Modifier.weight(1f)) }
        if (line.size < COLS) Spacer(Modifier.weight((COLS - line.size).toFloat()))
    }
}

@Composable
private fun FoundApp(searching: Searching, one: Found.App, best: Boolean, iconSize: Dp, modifier: Modifier) {
    val theme = LocalTheme.current
    val keyboard = LocalSoftwareKeyboardController.current
    val side = with(LocalDensity.current) { iconSize.toPx() }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Box(
        modifier
            // The one that "Go" opens.
            .background(if (best) theme.onWallpaper.copy(alpha = 0.13f) else Color.Transparent, RoundedCornerShape(22.dp))
            .combinedClickable(
                remember { MutableInteractionSource() }, indication = null,
                onLongClick = { searching.held = Searching.Held(one, bounds) },
            ) {
                keyboard?.hide()
                searching.run(one, iconBox(bounds, side, 0f).let { AndroidRect(it.left.toInt(), it.top.toInt(), it.right.toInt(), it.bottom.toInt()) })
            }
            .semantics(mergeDescendants = true) { contentDescription = one.app.label }
            .padding(top = 8.dp, bottom = 6.dp),
    ) { AppWithName(one.app, iconSize, names = true, Modifier.fillMaxWidth().onGloballyPositioned { bounds = it.boundsInWindow() }) }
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
            Touched(searching, one, best, one.name, inside, inside) { AppIcon(one.app, MARK) }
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
            val day = remember(file) { DateUtils.getRelativeTimeSpanString(file.changed, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS, DateUtils.FORMAT_ABBREV_ALL).toString() }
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
            val opens = if (web == null || !web.asks) stringResource(R.string.find_on_web_page) else stringResource(R.string.find_on_web_detail, web.name)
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
        best -> theme.accent.copy(alpha = 0.16f)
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
            if (detail.isNotEmpty()) Say(detail, Type.Small, theme.soft, lines = if (one is Found.InStore) 2 else 1)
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

/** What else can be done with what was held. */
@Composable
private fun choices(searching: Searching, found: Found): List<Choice> {
    val search = searching.search
    return when (found) {
        is Found.App -> listOf(Choice(stringResource(R.string.add_home), Glyph.Plus) { searching.addToHome(found.app) }) + aboutApp(found.app)
        is Found.Human -> buildList {
            for (number in found.person.numbers.take(4)) add(Choice(stringResource(R.string.find_call_number, number), null) { searching.start(People.call(number)) })
            for (number in found.person.numbers.take(2)) add(Choice(stringResource(R.string.find_write_number, number), null) { searching.start(People.write(number)) })
            add(Choice(stringResource(R.string.find_open_contact), Glyph.Info) { searching.run(found) })
        }
        is Found.Document -> listOf(
            Choice(stringResource(R.string.share), Glyph.Share) { searching.start(search.files.share(found.file)) },
            Choice(stringResource(R.string.find_show_folder), Glyph.Search) { searching.start(search.files.folder(found.file)) },
        )
        // Where it is opened now is where the next ones are.
        is Found.Download -> buildList {
            fun opens(store: Store?) {
                search.choices.change { it.copy(store = store?.id ?: "") }
                searching.start(search.stores.open(found.app, store))
            }
            for (store in search.stores.all.value) if (store.pages) add(Choice(stringResource(R.string.find_open_in, store.name), null) { opens(store) })
            add(Choice(stringResource(R.string.find_open_browser), null) { opens(null) })
        }
        else -> emptyList()
    }
}
