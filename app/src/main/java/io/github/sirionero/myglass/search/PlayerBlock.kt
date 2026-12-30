package io.github.sirionero.myglass.search

import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.ui.ButtonHeight
import io.github.sirionero.myglass.ui.Detail
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.Keeps
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.RowHeight
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.WordGlyph
import io.github.sirionero.myglass.ui.besideWords
import io.github.sirionero.myglass.ui.finger
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What moves less than this has not moved under the finger, as for the rows of the web. */
private val SLIGHT = 4.dp

/** The ground of the button that the finger is on: as much ink as a row that is touched has. */
private const val HELD = 0.14f

/** How much of its ink a song has while its app is asked to play it, as the row that asks the web while it waits. */
private const val WAITS = 0.4f

/** How round the cover of a song is. */
private val COVER_ROUND = 8.dp

/** How long after it was asked, and then after that, the icon of a service that myCar did not have yet is asked again. */
private val ICON_AGAIN = listOf(3_000L, 10_000L)

/**
 * The row that looks for what was typed inside a music or video app that is on ([Found.Listen]): its icon, «Search “…” in Spotify»,
 * and under it what a touch does, or what the app is doing. One that opens on its own results opens there with the words; one that
 * answers is asked, and its songs come under the row, three and then the word that shows the others, which [unfold]s them
 * ([unfolded] are the apps whose songs are all shown, for these words). One that does neither says so, and takes no touch. Until
 * a touch nothing reaches the app, and a touch counts only on a row that has been there, as it is, for a moment ([Knock]), as on
 * the row that asks the web; so does the button that has it play at once what it finds first, for an app that takes that. "Go"
 * never comes here.
 */
@Composable
internal fun ListenRow(
    searching: Searching,
    one: Found.Listen,
    calm: Calm,
    extent: Extent,
    apps: List<AppEntry>,
    unfolded: Set<String>,
    unfold: (app: String) -> Unit,
) = Column {
    val theme = LocalTheme.current
    val players = searching.search.players
    val replies by players.replies.collectAsStateWithLifecycle()
    val refused by players.refused.collectAsStateWithLifecycle()
    val quiet = keyboardAway()
    val app = one.app
    val words = one.typed
    val heard = replies.of(words).heardOf(app)
    val manner = app.manner(refused)
    val car = app.car
    // The name that Android gives myCar, which asks its service.
    val via = remember(car) { Family.there?.car?.value?.label ?: "myCar" }
    val title = stringResource(R.string.find_listen_in, words.quoted(), app.label)
    val here = when {
        car != null && app.medium == Medium.Music -> stringResource(R.string.find_player_answers_car, via)
        car != null -> stringResource(R.string.find_video_answers_car, via)
        app.medium == Medium.Music -> stringResource(R.string.find_player_answers)
        else -> stringResource(R.string.find_video_answers)
    }
    val state = when (manner) {
        Manner.Opens -> if (car != null && heard != null) said(heard, app.label, via, stringResource(R.string.find_player_opens), car = true) else stringResource(R.string.find_player_opens)
        Manner.Refuses -> stringResource(R.string.player_refused)
        Manner.Answers -> said(heard, app.label, via, here, car = car != null)
    }
    val does = when (manner) {
        Manner.Opens -> stringResource(R.string.find_opens, app.label)
        Manner.Answers -> stringResource(R.string.find_listen_asks, app.label)
        Manner.Refuses -> null
    }
    WebRow(
        rememberKnock(calm, "${app.app} $manner $words"),
        does = does,
        label = if (manner == Manner.Refuses) stringResource(R.string.find_player_refused_said, app.label) else null,
        // The row of a service of myCar with its answer under it takes no touch: one would ask nothing (asksDoor), and who has the
        // screen read hears that it does nothing now, not an action that does nothing. While it is asked it takes one, as it always
        // did, and that touch asks nothing again: the row still says that it is asked.
        enabled = manner != Manner.Refuses && (car == null || heard == Heard.Asking || asksDoor(heard, car.answers)),
        run = {
            when (manner) {
                // A service of myCar opens on the page of results that its door says at once.
                Manner.Opens -> if (car != null) players.ask(app, words) { page -> searching.startAt(page, app, one.reached) } else app.search(words)?.let { searching.start(it, one.reached) }
                Manner.Answers -> {
                    quiet()
                    players.ask(app, words)
                }
                Manner.Refuses -> {}
            }
        },
    ) {
        InsideMark(app, apps)
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            // What it does, and to whom it gives the words, all of it, with the words cut as on the row of the web: the row grows
            // (Found.saysWhatItDoes). Both in lines about as long as each other: at 200% «Le canzoni arrivano / qui» left a word
            // alone, and already at 100% «SoundCloud chiede l’accesso: si fa in myCar, / in Musica».
            Say(title, ListenTitle, if (manner == Manner.Refuses) theme.soft else theme.ink)
            // Read aloud also when it changes by itself: while it asks, and when it has its answer.
            // Three lines: at 200% «Spotify chiede | l’accesso: si fa | in myCar, in Musica», where with two where to do it was cut.
            Say(state, Detail, theme.soft, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, lines = 3)
        }
        if (manner != Manner.Refuses && app.playsFrom != null) {
            PlayNow(rememberKnock(calm, "play ${app.app} $words"), stringResource(R.string.find_player_now, app.label)) { app.play(words)?.let { searching.start(it, one.reached) } }
        }
    }
    val songs = replies.of(words).songsOf(app, refused)
    val all = app.key in unfolded
    for (track in shownSongs(songs, all)) key(track.id) {
        Hair()
        SongRow(searching, track, app, app.label, calm, extent, apps)
    }
    if (!all && songs.size > FEW_SONGS) {
        Hair()
        More(songs.size - FEW_SONGS) { unfold(app.key) }
    }
    // Last, after the songs of a service of myCar or in their place: all its results, where its door said them, or else in its app;
    // in its app also from the touch, while myCar is asked. When the songs come it goes down under them, and as any row that moved
    // it takes a touch again only a moment later ([Knock]). Let go for another row of myCar, it stays: what is under it, that row
    // too, does not come up under the finger (allShown).
    if (car != null && manner == Manner.Answers && allShown(heard, app.search(words) != null)) {
        Hair()
        val page = heard?.doorPage
        AllResults(rememberKnock(calm, "all ${app.key} $words"), stringResource(R.string.find_car_all, app.label)) {
            if (page != null) searching.startAt(page, app, one.reached) else app.search(words)?.let { searching.start(it, one.reached) }
        }
    }
}

/**
 * What the row of an app says under its name, once it has [heard] something: that it is asked, that it found nothing or did not
 * answer in time, and for a service of myCar ([car]) the error that myCar said in a sentence of its own; else [here], as after a
 * stop. While a service of myCar is asked, who is asked is myCar ([via]), which looks in the page of the service: the row says so.
 * And so who did not answer in time is myCar, whom myGlass asked, and not the service: «myCar didn't answer in time» (carHeard).
 */
@Composable
private fun said(heard: Heard?, label: String, via: String, here: String, car: Boolean): String = when (heard) {
    Heard.Asking -> if (car) stringResource(R.string.find_car_asking, label, via) else stringResource(R.string.find_player_asking, label)
    Heard.Late -> stringResource(R.string.find_player_late, if (car) via else label)
    is Heard.Songs -> when {
        heard.more -> stringResource(R.string.find_player_more)
        heard.songs.isEmpty() -> stringResource(R.string.find_none)
        else -> here
    }
    is Heard.Trouble -> when (heard.trouble.says) {
        CarSays.SignIn -> stringResource(R.string.find_car_sign_in, label, via)
        CarSays.Offline -> stringResource(R.string.find_car_offline)
        CarSays.NoAnswer -> stringResource(R.string.find_car_no_answer, via, label)
        CarSays.Driving -> stringResource(R.string.find_car_driving, via)
        null -> here
    }
    Heard.Refused, null -> here
}

/** The title of the row of an app: in lines about as long as each other, as what is said under it ([Detail]). */
private val ListenTitle = Type.Body.copy(lineBreak = LineBreak.Heading)

/**
 * The row of words alone under the songs of a service of myCar, or in their place, that opens all of its results: as «Show more»,
 * with the rule of the rows that send the words out ([knock]), as these go with it to the service. On two lines, with large
 * letters, it keeps some room over and under them. After the last word, the sign that it opens another app.
 */
@Composable
private fun AllResults(knock: Knock, said: String, run: () -> Unit) =
    WebRow(knock, does = null, run = run, high = RowHeight, vertical = 6.dp) {
        Spacer(Modifier.width(MARK))
        WordsOut(said, Modifier.weight(1f))
    }

/** How large the sign that one goes out of here is beside the words, and how far after the last of them, as they are at 100%. */
private val OUT_SIGN = 16.dp
private val OUT_GAP = 6.dp

/**
 * [said], and after its last word, on the same line, the sign that what it opens is out of here ([Glyph.Out]): of the colour of the
 * words, and growing with them ([besideWords]). The words leave it room on each of their lines, so that it is never alone on one;
 * a screen reader reads the words alone.
 */
@Composable
private fun WordsOut(said: String, modifier: Modifier) {
    val ink = LocalTheme.current.ink
    val times = besideWords()
    // As the words were laid out last: what is measured once, and read as soon as they have been.
    val laid = remember { arrayOfNulls<TextLayoutResult>(1) }
    Layout(
        {
            BasicText(said, style = Type.Small.copy(fontWeight = FontWeight.Medium, color = ink), onTextLayout = { laid[0] = it }, overflow = TextOverflow.Ellipsis, maxLines = 2)
            WordGlyph(Glyph.Out, ink, OUT_SIGN)
        },
        modifier,
    ) { (words, out), constraints ->
        val sign = out.measure(Constraints())
        val gap = (OUT_GAP * times).roundToPx()
        val text = words.measure(Constraints(maxWidth = (constraints.maxWidth - gap - sign.width).coerceAtLeast(0)))
        val lines = laid[0]
        val last = (lines?.lineCount ?: 1) - 1
        val rtl = layoutDirection == LayoutDirection.Rtl
        // Where the last line ends, in the words, and its middle.
        val end = lines?.let { if (rtl) it.getLineLeft(last) else it.getLineRight(last) } ?: if (rtl) 0f else text.width.toFloat()
        val middle = lines?.let { (it.getLineTop(last) + it.getLineBottom(last)) / 2f } ?: (text.height / 2f)
        val wide = constraints.maxWidth
        val at = if (rtl) wide - text.width else 0
        val y = (middle - sign.height / 2f).roundToInt().coerceAtLeast(0)
        layout(wide, maxOf(text.height, y + sign.height)) {
            text.place(at, 0)
            sign.place(if (rtl) at + end.roundToInt() - gap - sign.width else at + end.roundToInt() + gap, y)
        }
    }
}

/**
 * The icon of an app of music or video, flat as those of the other apps on the rows; its mark for one that is not among the apps. A
 * service of myCar without its app has the icon that its door gives, or its first letter, as on the card that found myCar.
 */
@Composable
private fun InsideMark(app: PlayerApp, apps: List<AppEntry>) {
    val entry = remember(app.app, apps) { apps.firstOrNull { it.pin == null && it.component.packageName == app.app && it.user == Process.myUserHandle() } }
    val service = app.car?.takeIf { it.app != app.app }
    when {
        service != null -> CarMark(service)
        entry != null -> AppMark(entry, bare = false)
        else -> MarkTile(if (app.medium == Medium.Music) Mark.Note else Mark.Film)
    }
}

/**
 * A service of myCar without its app: the icon that the door gives of it, away from the screen, or until then its first letter. myCar
 * fetches it the first time it is asked for it, and has it a few seconds later: so in the first search after the yes the rows had
 * their letters only. While the row is there it is asked again, after [ICON_AGAIN]. Either way on the grey tile of the theme, as the
 * marks of the other rows: an icon with transparent edges, as the heart of Deezer, floated bare on the veil, the only sticker in a
 * column of tiles; a full one covers it all. Where the icons are of glass, in grey ([doorTint]).
 */
@Composable
private fun CarMark(service: CarService) {
    val theme = LocalTheme.current
    val side = with(LocalDensity.current) { MARK.roundToPx() }
    val icon by produceState<ImageBitmap?>(null, service.id, side) {
        value = askedAgain(ICON_AGAIN) { withContext(Dispatchers.IO) { Family.there?.icon(service, side)?.held(Keeps.Icons)?.asImageBitmap() } }
    }
    val shape = RoundedCornerShape(12.dp)
    val tint = doorTint()
    Box(Modifier.size(MARK).clip(shape).background(theme.hint), Alignment.Center) {
        val drawn = icon
        if (drawn != null) {
            Canvas(Modifier.fillMaxSize()) { drawImage(drawn, dstSize = IntSize(size.width.toInt(), size.height.toInt()), colorFilter = tint, filterQuality = FilterQuality.Medium) }
        } else {
            Say(service.name.take(1).uppercase(), Type.Body, theme.ink, lines = 1)
        }
    }
}

/**
 * The round button at the end of the row of an app that plays at once what it finds first for the words: as the arrow at the end of
 * the row of somebody, on the grey of the tiles, and with the rule of the row that sends the words ([knock]), as they go out of here
 * with it too. Apart from the row for who has the screen read, which hears [said].
 */
@Composable
private fun PlayNow(knock: Knock, said: String, run: () -> Unit) {
    val theme = LocalTheme.current
    var held by remember { mutableStateOf(false) }
    val act by rememberUpdatedState(run)
    val slight = with(LocalDensity.current) { SLIGHT.toPx() }
    val touched = Modifier
        .onGloballyPositioned {
            val at = it.positionInWindow()
            knock.lies(at.x, at.y, slight, SystemClock.uptimeMillis())
        }
        .semantics { contentDescription = said }
        .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { if (knock.click(SystemClock.uptimeMillis())) act() }
        .pointerInput(knock) {
            awaitEachGesture {
                // As on the rows of the web: nothing else is told of this finger but the list, which may take it to scroll.
                val down = awaitFirstDown().also { it.consume() }
                knock.down(down.uptimeMillis)
                held = true
                try {
                    val up = waitForUpOrCancellation()
                    if (up == null || (up.position - down.position).getDistance() > viewConfiguration.touchSlop) knock.lost() else if (knock.up()) act()
                    up?.consume()
                } finally {
                    held = false
                }
            }
        }
    Box(
        Modifier.finger(touched).size(ButtonHeight).background(if (held) theme.ink.copy(alpha = HELD) else theme.hint, CircleShape),
        Alignment.Center,
    ) { GlyphIcon(Glyph.Play, theme.ink, size = 20.dp) }
}

/** Where a row is in the window while it is composed, and null once it is not. */
private class Here {
    @Volatile var at: Rect? = null
}

/**
 * A song that a music app found: its cover, its title and what it says of it. A touch has the app play it; while the app is asked
 * the row says so. If it does not play within eight seconds, and the row is still there to be seen, the app opens as from the list
 * of the apps: there somebody can see why. One that myCar found opens at its address, in the app of its service where that is on
 * the phone, or else in the browser.
 */
@Composable
private fun SongRow(searching: Searching, track: Track, app: PlayerApp?, label: String, calm: Calm, extent: Extent, apps: List<AppEntry>) {
    val theme = LocalTheme.current
    val players = searching.search.players
    val playing by players.playing.collectAsStateWithLifecycle()
    val covers by players.covers.now.collectAsStateWithLifecycle()
    val waits = playing?.let { it.app == app?.app && it.id == track.id } == true
    val here = remember { Here() }
    DisposableEffect(here) { onDispose { here.at = null } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val main = LocalContext.current.mainExecutor
    val asking = stringResource(R.string.find_player_asking, label)
    // The row on the screen, with nothing over it, where somebody can see it.
    fun seen(): Boolean {
        val at = here.at ?: return false
        return lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && !searching.covered && at.bottom > maxOf(at.top, extent.top.toFloat()) && at.top < extent.end
    }
    val open = {
        val entry = apps.firstOrNull { it.pin == null && it.component.packageName == app?.app && it.user == Process.myUserHandle() }
        if (entry != null) searching.run(Found.App(entry))
    }
    Box(Modifier.onGloballyPositioned { here.at = it.boundsInWindow() }) {
        WebRow(
            rememberKnock(calm, "${app?.app} ${track.id}"),
            does = stringResource(R.string.find_player_play, label),
            state = asking.takeIf { waits },
            enabled = app != null && !waits,
            run = {
                val at = track.opens
                if (app != null && at != null) {
                    searching.startAt(at, app, Reached(Reached.PACKAGE, app.app))
                } else if (app != null) {
                    players.play(app, track) { played -> if (played == false) main.execute { if (seen()) open() } }
                    searching.reached(Reached(Reached.PACKAGE, app.app))
                }
            },
        ) {
            if (track.cover != null) Frame(track.cover, ROW_PICTURE.dp, covers, Mark.Note, COVER_ROUND) else MarkTile(Mark.Note)
            Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
                Say(track.title, Type.Body, if (waits) theme.ink.copy(alpha = WAITS) else theme.ink, lines = 1)
                val about = if (waits) asking else track.about
                if (about != null) Say(about, Type.Small, theme.soft, lines = 1)
            }
        }
    }
}
