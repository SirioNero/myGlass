package io.github.sirionero.myglass.search

import android.os.Process
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.ui.ButtonHeight
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.finger

/** What moves less than this has not moved under the finger, as for the rows of the web. */
private val SLIGHT = 4.dp

/** The ground of the button that the finger is on: as much ink as a row that is touched has. */
private const val HELD = 0.14f

/** How much of its ink a song has while its app is asked to play it, as the row that asks the web while it waits. */
private const val WAITS = 0.4f

/** How round the cover of a song is. */
private val COVER_ROUND = 8.dp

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
    val heard = replies.of(words).firstOrNull { it.app == app.app }?.heard
    val manner = app.manner(refused)
    val title = stringResource(R.string.find_listen_in, words.short(), app.label)
    val here = stringResource(if (app.medium == Medium.Music) R.string.find_player_answers else R.string.find_video_answers)
    val state = when (manner) {
        Manner.Opens -> stringResource(R.string.find_player_opens)
        Manner.Refuses -> stringResource(R.string.player_refused)
        Manner.Answers -> when (heard) {
            Heard.Asking -> stringResource(R.string.find_player_asking, app.label)
            Heard.Late -> stringResource(R.string.find_player_late, app.label)
            is Heard.Songs -> when {
                heard.more -> stringResource(R.string.find_player_more)
                heard.songs.isEmpty() -> stringResource(R.string.find_none)
                else -> here
            }
            Heard.Refused, null -> here
        }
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
        enabled = manner != Manner.Refuses,
        run = {
            when (manner) {
                Manner.Opens -> app.search(words)?.let { searching.start(it, one.reached) }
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
            // (Found.saysWhatItDoes).
            Say(title, Type.Body, if (manner == Manner.Refuses) theme.soft else theme.ink)
            // Read aloud also when it changes by itself: while it asks, and when it has its answer.
            Say(state, Type.Small, theme.soft, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, lines = 2)
        }
        if (manner != Manner.Refuses && app.playsFrom != null) {
            PlayNow(rememberKnock(calm, "play ${app.app} $words"), stringResource(R.string.find_player_now, app.label)) { app.play(words)?.let { searching.start(it, one.reached) } }
        }
    }
    val songs = replies.of(words).songsOf(app, refused)
    val all = app.app in unfolded
    for (track in shownSongs(songs, all)) key(track.id) {
        Hair()
        SongRow(searching, track, app, app.label, calm, extent, apps)
    }
    if (!all && songs.size > FEW_SONGS) {
        Hair()
        More(songs.size - FEW_SONGS) { unfold(app.app) }
    }
}

/** The icon of an app of music or video, flat as those of the other apps on the rows; its mark for one that is not among the apps. */
@Composable
private fun InsideMark(app: PlayerApp, apps: List<AppEntry>) {
    val entry = remember(app.app, apps) { apps.firstOrNull { it.pin == null && it.component.packageName == app.app && it.user == Process.myUserHandle() } }
    if (entry != null) AppMark(entry, bare = false) else MarkTile(if (app.medium == Medium.Music) Mark.Note else Mark.Film)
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
 * of the apps: there somebody can see why.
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
                if (app != null) {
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
