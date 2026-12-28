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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.ui.ButtonHeight
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.finger

/** What moves less than this has not moved under the finger, as for the rows of the web. */
private val SLIGHT = 4.dp

/** The ground of a name that the finger is on: as much ink as a row that is touched has. */
private const val HELD = 0.14f

/** How much of its ink a song has while its app is asked to play it, as the row that asks the web while it waits. */
private const val WAITS = 0.4f

/**
 * The one row that sends what was [typed] to a music app: "Search “…” in:", and the names of the [apps] that are on. Until a
 * touch on one of them nothing reaches any of them; and a touch counts only on one that has been there, as it is, for a moment
 * ([Knock]), as on the row that asks the web. One that opens on its own results ([PlayerApp.opens]) is never asked: from the first
 * moment its name opens it there, with the words. One that would not let itself be searched ([refused]) is there only if it has a
 * search of its own, which its name opens with the words, or if it has just said so for these words: then its name stays where it
 * is, paler, and a touch on it does nothing ([inRow]). One that did not answer in time is there as it was, to be asked again.
 * "Go" never comes here.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SendRow(searching: Searching, typed: String, apps: List<PlayerApp>, refused: Set<String>, calm: Calm, modifier: Modifier = Modifier) {
    val quiet = keyboardAway()
    val players = searching.search.players
    val words = askedFor(typed)
    Row(
        modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = ROW_SIDE, vertical = 8.dp),
        Arrangement.spacedBy(ROW_GAP),
        Alignment.CenterVertically,
    ) {
        MarkTile(Mark.Note)
        FlowRow(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
            Say(stringResource(R.string.find_send_to, words.short()), Type.Body, modifier = Modifier.align(Alignment.CenterVertically))
            for (app in apps) key(app.app) {
                val no = app.app in refused && !app.opens
                val own = app.opens || no && app.searches != null
                val name = if (own) stringResource(R.string.find_player_open, app.label) else app.label
                val said = when {
                    own -> name
                    no -> stringResource(R.string.find_player_refused_said, app.label)
                    else -> stringResource(R.string.find_send_to_said, words.short(), app.label)
                }
                val knock = rememberKnock(calm, "${app.app} $no $words")
                if (no && !own) {
                    SendChip(knock, name, said, Modifier.align(Alignment.CenterVertically), run = null)
                } else {
                    SendChip(knock, name, said, Modifier.align(Alignment.CenterVertically)) {
                        quiet()
                        if (own) app.search(words)?.let { searching.start(it, Reached(Reached.PACKAGE, app.app)) } else players.ask(app, typed)
                    }
                }
            }
        }
    }
}

/**
 * A name in [SendRow], drawn as a choice that is not made. What it says to who has the screen read is [said]: also that the app
 * receives the words. Without anything to [run] it is as large, where it is, paler, and takes no touch.
 */
@Composable
private fun SendChip(knock: Knock, name: String, said: String, modifier: Modifier, run: (() -> Unit)?) {
    val theme = LocalTheme.current
    var held by remember { mutableStateOf(false) }
    val act by rememberUpdatedState(run ?: {})
    val slight = with(LocalDensity.current) { SLIGHT.toPx() }
    val touched = if (run == null) Modifier.semantics { contentDescription = said } else Modifier
        .onGloballyPositioned {
            // To the side too: a name that goes leaves its place to the one after it.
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
        modifier
            .finger(touched)
            .defaultMinSize(minHeight = ButtonHeight)
            .clip(CircleShape)
            // On the grey of the tiles and of the buttons of a contact: with as much ink as a button has elsewhere, on a light pane
            // it was darker than they are, and looked pressed already.
            .background(if (held) theme.ink.copy(alpha = HELD) else theme.hint)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        Alignment.Center,
    ) { Say(name, Type.Small.copy(fontWeight = FontWeight.Medium), if (run == null) theme.soft else theme.ink, Modifier.clearAndSetSemantics { }, lines = 2) }
}

/**
 * What a music app said for the words it was asked with, under all the rest: its songs, with their covers, which a touch plays
 * there; or that it is asking, that it found nothing, that it would not let itself be searched, or that it did not answer in time.
 * [app] is null for one that is not there any more: what it said stays, until other words, and nothing plays.
 */
@Composable
internal fun AskedSection(
    searching: Searching,
    reply: Reply,
    app: PlayerApp?,
    typed: String,
    calm: Calm,
    extent: Extent,
    apps: List<AppEntry>,
    modifier: Modifier = Modifier,
) = Column(modifier) {
    val label = app?.label ?: reply.app
    val soft = LocalTheme.current.soft
    Say(
        stringResource(R.string.find_player_in, label), Type.Small.copy(fontWeight = FontWeight.Medium), soft,
        Modifier.padding(start = ROW_SIDE, end = ROW_SIDE, bottom = 8.dp).semantics { heading() }, lines = 2,
    )
    when (val heard = reply.heard) {
        Heard.Asking -> Told(stringResource(R.string.find_player_asking, label))
        Heard.Refused -> Told(stringResource(R.string.player_refused))
        // For these words only: its name is still in the row over this, and a second touch there asks again, in this place.
        Heard.Late -> Told(stringResource(R.string.find_player_late, label))
        is Heard.Songs -> if (heard.songs.isEmpty()) {
            Told(stringResource(R.string.find_player_nothing, label, askedFor(typed).short()))
        } else {
            for ((at, track) in heard.songs.withIndex()) key(track.id) {
                if (at > 0) Hair()
                SongRow(searching, track, app, label, calm, extent, apps)
            }
        }
    }
}

/** What a section says in place of its songs, which is read aloud also when it changes by itself. */
@Composable
private fun Told(text: String) =
    Say(text, Type.Body, LocalTheme.current.soft, Modifier.padding(horizontal = ROW_SIDE, vertical = 14.dp).semantics { liveRegion = LiveRegionMode.Polite })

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
            if (track.cover != null) Frame(track.cover, ROW_PICTURE.dp, covers, Mark.Note) else MarkTile(Mark.Note)
            Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
                Say(track.title, Type.Body, if (waits) theme.ink.copy(alpha = WAITS) else theme.ink, lines = 1)
                val about = if (waits) asking else track.about
                if (about != null) Say(about, Type.Small, theme.soft, lines = 1)
            }
        }
    }
}
