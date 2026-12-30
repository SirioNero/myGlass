package io.github.sirionero.myglass.search

import android.content.ActivityNotFoundException
import android.os.Process
import android.os.SystemClock
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.sayNotOpened
import io.github.sirionero.myglass.ui.ButtonHeight
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.finger

/** What is written on Annulla: as on the buttons of the house. */
private val WORD = Type.Body.copy(fontWeight = FontWeight.SemiBold)
private val WORD_SIDE = 14.dp

/** How much of its ink Annulla keeps while it waits for what it asked. */
private const val WAITS = 0.4f

/** A row that comes a little up or down has not come under a finger. */
private val SLIGHT = 4.dp

/**
 * How many lines the title that says where the words go may have: two, and three where there is little room for the letters, as with
 * the largest ones ([narrow]), or the name of the place would be cut, and it is what the row is there to say before the touch.
 */
private fun titleLines(narrow: Boolean) = if (narrow) 3 else 2

/**
 * What the row of a note has come to for its [text] toward its [place]: the results keep it for as long as they have these words, out of
 * their list, which forgets a row that scrolls out of sight, and with it "Scritta" and Annulla, which say what is so in the list. Never
 * in what Android saves of a screen, where the words would be. Toward a list of the house it has the [row] and its [state], whether it
 * was [touched], how high it has been since then ([least]), and the lines it had until then.
 */
@Stable
internal class Jotting(val text: String, val place: Place?, recent: Recent, time: () -> Long) {
    val row: JotRow? = (place as? Place.Listed)?.let { JotRow(text, it.list.id, recent, time) }
    var state by mutableStateOf(row?.state ?: Jotted.Ready())
    var touched by mutableStateOf(false)
    var least by mutableStateOf(0.dp)

    /** How high it was laid out last, in pixels. */
    var high = 0

    /** The lines of its title, and of what is under it, as they were laid out until the touch. */
    var titleAt = 2
    var lineAt = 1

    /** Toward an app of notes, whether it was opened with these words. */
    private var opened = false

    /** Whether a touch is to open the app of notes with the words: only the first one, until the words change or the search closes. */
    fun opens(): Boolean = !opened.also { opened = true }
}

/**
 * The row that writes what is typed where notes go: in a list of the house, where it says how that is going, or in an app of notes,
 * which opens with the text. Nothing goes before a touch on it, and "Go" never comes here. What it has come to is [kept] out of it.
 */
@Composable
internal fun JotRowView(searching: Searching, kept: Jotting, calm: Calm, apps: List<AppEntry>) {
    when (val to = kept.place) {
        null -> {}
        is Place.Listed -> kept.row?.let { row -> ListJot(searching, kept, row, to, calm) }
        is Place.App -> AppJot(searching, kept, to.app, calm, apps)
    }
}

/**
 * Toward an app of notes: it opens with the text, and the search closes, as after any result that opens an app. Until it has, the row
 * stays where it was and says the same: the second of two quick touches would open the app once more with the same words, and some
 * apps make a second note of them. So only the first touch opens it, from a finger or from who has the screen read ([Jotting.opens]).
 * One that has gone from the phone meanwhile, or come back signed otherwise, is not opened, and a notice says so, as for the other rows.
 */
@Composable
private fun AppJot(searching: Searching, kept: Jotting, app: NotesApp, calm: Calm, apps: List<AppEntry>) {
    val theme = LocalTheme.current
    val context = LocalContext.current
    val text = kept.text
    val knock = rememberKnock(calm, "$text\n${app.app}")
    val title = stringResource(R.string.jot_write_in, text.quoted(), app.label)
    val detail = stringResource(R.string.jot_opens_app, app.label)
    JotBox(knock, opens = true, does = stringResource(R.string.jot_write), said = "$title. $detail", run = {
        val note = searching.search.notes.open(app, text)
        when {
            note == null -> context.sayNotOpened(ActivityNotFoundException())
            kept.opens() -> searching.start(note)
        }
    }) {
        NotesAppMark(app, apps)
        Column(Modifier.weight(1f).clearAndSetSemantics { }, Arrangement.spacedBy(1.dp)) {
            Say(title, Type.Body, lines = titleLines(narrowHouse()))
            Say(detail, Type.Small, theme.soft, lines = LINES_BEFORE)
        }
    }
}

/** The icon of an app of notes, as on the rows of the other apps; the mark of a note for one that is not among them. */
@Composable
private fun NotesAppMark(app: NotesApp, apps: List<AppEntry>) {
    val entry = remember(app, apps) { apps.firstOrNull { it.pin == null && it.component.packageName == app.app && it.user == Process.myUserHandle() } }
    if (entry != null) AppMark(entry, bare = false) else MarkTile(Mark.Jot)
}

/**
 * Toward a list of the house: the row says where the words go, and then what came of the touch, by the states of [JotRow]. Its words
 * change with a fade, and its height never goes down after the first touch: nothing moves under a finger. Where there is room for one
 * thing under the title only, as with the largest letters, that is Annulla, if there is one.
 */
@Composable
private fun ListJot(searching: Searching, kept: Jotting, row: JotRow, to: Place.Listed, calm: Calm) {
    val search = searching.search
    val notes = search.notes
    val theme = LocalTheme.current
    val context = LocalContext.current
    val quiet = keyboardAway()
    // A row is for its words toward its list: with one letter more, or another list, it is another one, and begins again.
    val text = kept.text
    val gate by notes.gate.collectAsStateWithLifecycle()
    val before = before(text, to.longest, refuses = gate.refuses, allows = gate.allows)
    val look = kept.state.look(before)
    val source = search.keeper.label
    val density = LocalDensity.current
    val run by rememberUpdatedState {
        // How high it was when it was first touched: from then on it is never lower than that, nor than it has been since.
        if (!kept.touched) {
            kept.touched = true
            kept.least = with(density) { kept.high.toDp() }
        }
        when (val does = row.touch(before)) {
            is JotDoes.Note -> notes.note(to, does.text) { answer ->
                row.noted(answer)
                kept.state = row.state
                // A note that went reaches somewhere, and is never among the recent searches; one that failed has reached nothing.
                if (row.state.wrote) searching.wrote(does.text)
            }
            // There the person allows it, or connects again: back from there the words are still in the field.
            JotDoes.OpenSource -> search.keeper.app()?.let { app -> runCatching { context.startActivity(app) }.onSuccess { searching.sources.leaving() } }
            JotDoes.OpenPage -> {
                quiet()
                searching.show(Group.Jot)
            }
            JotDoes.Nothing, is JotDoes.Unnote -> {}
        }
        kept.state = row.state
    }
    val annul by rememberUpdatedState {
        val does = row.annul()
        kept.state = row.state
        if (does is JotDoes.Unnote) notes.unnote(does.undo) { answer ->
            row.unnoted(answer)
            kept.state = row.state
        }
    }
    val title = when (look.title) {
        JotTitle.Write -> stringResource(R.string.jot_write_in, text.quoted(), to.name)
        JotTitle.Written -> stringResource(R.string.jot_written_in, to.name)
        JotTitle.MaybeWritten -> stringResource(R.string.jot_maybe_written, to.name)
        JotTitle.MaybeTakenOut -> stringResource(R.string.jot_maybe_taken_out, to.name)
        JotTitle.TooLong -> stringResource(R.string.jot_too_long, to.name)
    }
    val line = when (look.line) {
        JotLine.Where -> stringResource(R.string.jot_home_list, source)
        JotLine.Writing -> stringResource(R.string.jot_writing)
        JotLine.Text -> text.numbersHeld()
        JotLine.Undoing -> stringResource(R.string.jot_undoing)
        JotLine.TakenOut -> stringResource(R.string.jot_taken_out)
        JotLine.CheckList -> stringResource(R.string.jot_check_list)
        JotLine.TryLater -> stringResource(R.string.jot_try_later)
        JotLine.NotAnswering -> stringResource(R.string.jot_not_answering)
        JotLine.NoNetwork -> stringResource(R.string.house_why_network)
        JotLine.Reconnect -> stringResource(R.string.house_why_refused, source)
        JotLine.NotAllowed -> stringResource(R.string.jot_not_allowed, source)
        JotLine.Gone -> stringResource(R.string.jot_gone)
        JotLine.Refuses -> stringResource(R.string.search_house_refuses, source)
        JotLine.Changed -> stringResource(R.string.jot_changed)
        JotLine.TooLate -> stringResource(R.string.jot_too_late)
        JotLine.AtMost -> pluralStringResource(R.plurals.jot_at_most, to.longest, to.longest)
    }
    // What says where to look has the words of before, shorter, for where it is not whole in the lines left: who hears it hears it whole.
    val short = when (look.line) {
        JotLine.CheckList -> stringResource(R.string.jot_check_list_short)
        JotLine.TooLate -> stringResource(R.string.jot_too_late_short)
        else -> null
    }
    val does = when (look.touch) {
        JotTouch.Note -> stringResource(R.string.jot_write)
        JotTouch.OpenSource -> stringResource(R.string.open_app, source)
        JotTouch.OpenPage -> stringResource(R.string.open_app, stringResource(R.string.search_options))
        JotTouch.Nothing -> null
    }
    val narrow = narrowHouse()
    // Where there is room for one thing under the title, and that is Annulla, the title is one line: after an Annulla that took nothing
    // out, what is to be known of it takes its place, under the same mark.
    val alone = narrow && look.annul != Annul.None
    val shownTitle = if (alone && look.failed) line else title
    // The lines that "Scrivi" took (titleAt): no title after it has more, and none makes the row higher. What is under it has those that
    // the title leaves free, by how many it has now.
    var titleNow by remember(kept) { mutableIntStateOf(kept.titleAt) }
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val titleLine = remember(measurer, density) { with(density) { measurer.measure("Ag", Type.Body, maxLines = 1).size.height.toDp() } }
    val lineLine = remember(measurer, density) { with(density) { measurer.measure("Ag", Type.Small, maxLines = 1).size.height.toDp() } }
    // With the largest letters it is as high as with Annulla under its title from the start: Annulla does not make it grow.
    val atNarrow = if (narrow) 16.dp + titleLine + 8.dp + ButtonHeight else 0.dp
    val annulSaid = stringResource(R.string.jot_annul_said, text.quoted(), to.name)
    // What it says is what a touch is for: one that comes less than half a second after it changed was on its way to something else.
    val says = "$text\n${to.list.id}\n$look"
    JotBox(
        rememberKnock(calm, says),
        opens = look.touch != JotTouch.Nothing,
        does = does,
        said = "$title. $line",
        modifier = Modifier
            .heightIn(min = maxOf(kept.least, atNarrow))
            .onSizeChanged { size ->
                kept.high = size.height
                if (kept.touched) with(density) { size.height.toDp() }.let { if (it > kept.least) kept.least = it }
            },
        spoken = kept.touched,
        run = { run() },
    ) {
        Crossfade(look.mark, Modifier.clearAndSetSemantics { }, tween(Motion.STAND), label = "jot mark") { mark ->
            MarkTile(
                when (mark) {
                    JotMark.Jot -> Mark.Jot
                    JotMark.Check -> Mark.Check
                    JotMark.Unsure -> Mark.Unsure
                },
            )
        }
        // Its words are in what the row says; Annulla, under the title with the largest letters, stays a button of its own.
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            Crossfade(shownTitle, Modifier.clearAndSetSemantics { }, label = "jot title", animationSpec = tween(Motion.STAND)) { now ->
                // Before the touch "Scrivi" says how many lines a title may have after it. Over Annulla the title is one line, and what
                // is to be known of an Annulla that took nothing out has the room that title and line had at the touch, less Annulla.
                val first = look.title == JotTitle.Write && !kept.touched
                BasicText(
                    now,
                    style = Type.Body.copy(color = theme.ink),
                    maxLines = when {
                        alone && look.failed -> linesOverAnnul(kept.titleAt, kept.lineAt, titleLine.value, lineLine.value, (8.dp + ButtonHeight).value)
                        alone -> 1
                        first -> titleLines(narrow)
                        else -> kept.titleAt
                    },
                    overflow = TextOverflow.Ellipsis,
                    onTextLayout = {
                        if (first) kept.titleAt = it.lineCount.coerceIn(1, titleLines(narrow))
                        if (now == shownTitle) titleNow = it.lineCount
                    },
                )
            }
            if (!alone) {
                Crossfade(Triple(line, short, look.soft), Modifier.clearAndSetSemantics { }, label = "jot line", animationSpec = tween(Motion.STAND)) { (now, shorter, soft) ->
                    if (shorter == null) {
                        BasicText(
                            now,
                            style = Type.Small.copy(color = if (soft) theme.soft else theme.ink),
                            maxLines = if (kept.touched) linesAfter(kept.titleAt, kept.lineAt, titleNow) else LINES_BEFORE,
                            overflow = TextOverflow.Ellipsis,
                            onTextLayout = { if (!kept.touched && now == line) kept.lineAt = it.lineCount },
                        )
                    } else {
                        // Measured at the width it has, and with the lines the title leaves as it is laid out now, before it is shown: no
                        // frame has the words cut, and none changes them for the others.
                        BoxWithConstraints {
                            val room = if (kept.touched) linesAfter(kept.titleAt, kept.lineAt, titleNow) else LINES_BEFORE
                            val whole = remember(now, measurer, constraints.maxWidth) {
                                measurer.measure(now, Type.Small, constraints = Constraints(maxWidth = constraints.maxWidth)).lineCount
                            }
                            BasicText(
                                if (saysShort(whole, room)) shorter else now,
                                style = Type.Small.copy(color = if (soft) theme.soft else theme.ink),
                                maxLines = room,
                                overflow = TextOverflow.Ellipsis,
                                onTextLayout = { if (!kept.touched && now == line) kept.lineAt = it.lineCount },
                            )
                        }
                    }
                }
            } else {
                // 8 dp under the title, with the one that is between them already.
                AnnulButton(annulSaid, says, look.annul == Annul.Waiting, calm, Modifier.padding(top = 7.dp)) { annul() }
            }
        }
        if (!narrow && look.annul != Annul.None) AnnulButton(annulSaid, says, look.annul == Annul.Waiting, calm) { annul() }
    }
}

/**
 * The row: a touch on it counts only by the rules of [knock], as on the row that asks the web, since what it does can't be taken back.
 * Only where it [opens] something is it a button, and what it does is [does]. To who has the screen read it is one thing, [said],
 * read again whenever that changes once it is [spoken]: after a touch, as the rows of the house, and not at each letter that is typed.
 * Annulla, in it, is a button of its own.
 */
@Composable
private fun JotBox(
    knock: Knock,
    opens: Boolean,
    does: String?,
    said: String,
    modifier: Modifier = Modifier,
    spoken: Boolean = false,
    run: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val theme = LocalTheme.current
    var held by remember { mutableStateOf(false) }
    val act by rememberUpdatedState(run)
    val can by rememberUpdatedState(opens)
    val slight = with(LocalDensity.current) { SLIGHT.toPx() }
    Row(
        modifier
            .fillMaxWidth()
            .onGloballyPositioned { knock.lies(it.positionInWindow().y, slight, SystemClock.uptimeMillis()) }
            .background(if (held && opens) theme.ink.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(ROUND - EDGE))
            .semantics(mergeDescendants = true) {
                contentDescription = said
                if (spoken) liveRegion = LiveRegionMode.Polite
            }
            .then(
                if (!opens) {
                    Modifier
                } else {
                    Modifier
                        .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = does, role = Role.Button) {
                            if (knock.click(SystemClock.uptimeMillis())) act()
                        }
                        .pointerInput(knock) {
                            awaitEachGesture {
                                // Taken here, as on the row of the web: nothing else is told of this finger but the list, which may take it to scroll.
                                val down = awaitFirstDown().also { it.consume() }
                                knock.down(down.uptimeMillis)
                                held = true
                                try {
                                    val up = waitForUpOrCancellation()
                                    if (up == null || (up.position - down.position).getDistance() > viewConfiguration.touchSlop) knock.lost() else if (knock.up() && can) act()
                                    up?.consume()
                                } finally {
                                    held = false
                                }
                            }
                        }
                },
            )
            .heightIn(min = 58.dp)
            .padding(horizontal = ROW_SIDE, vertical = 8.dp),
        Arrangement.spacedBy(ROW_GAP),
        Alignment.CenterVertically,
        content,
    )
}

/**
 * Annulla, as the buttons of the house: it counts only half a second after it came or the row changed what it [says], where nothing
 * has changed around it, and while it waits for what it asked it is pale and does nothing. To who has the screen read it says what it
 * takes out, and from where ([said]).
 */
@Composable
private fun AnnulButton(said: String, says: String, waits: Boolean, calm: Calm, modifier: Modifier = Modifier, run: () -> Unit) {
    val theme = LocalTheme.current
    val knock = rememberKnock(calm, says)
    var held by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (held && !waits) 0.94f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "annul")
    val act by rememberUpdatedState(run)
    val density = LocalDensity.current
    val slight = with(density) { SLIGHT.toPx() }
    val word = stringResource(R.string.jot_undo)
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val wide: Dp = remember(measurer, density, word) { with(density) { measurer.measure(word, WORD, softWrap = false, maxLines = 1).size.width.toDp() } }
    Box(
        modifier
            .onGloballyPositioned { knock.lies(it.positionInWindow().y, slight, SystemClock.uptimeMillis()) }
            .finger(
                Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .semantics { contentDescription = said }
                    .clickable(remember { MutableInteractionSource() }, indication = null, enabled = !waits, role = Role.Button) {
                        if (knock.click(SystemClock.uptimeMillis())) act()
                    }
                    .pointerInput(knock, waits) {
                        awaitEachGesture {
                            // Taken here: neither the row nor what is for who has no finger is told of it.
                            val down = awaitFirstDown().also { it.consume() }
                            knock.down(down.uptimeMillis)
                            held = true
                            try {
                                val up = waitForUpOrCancellation()
                                if (up == null || (up.position - down.position).getDistance() > viewConfiguration.touchSlop) knock.lost() else if (knock.up() && !waits) act()
                                up?.consume()
                            } finally {
                                held = false
                            }
                        }
                    },
            )
            .size(wide + WORD_SIDE * 2, ButtonHeight)
            .clip(CircleShape)
            .background(theme.hint),
        Alignment.Center,
    ) {
        Say(word, WORD, if (waits) theme.ink.copy(alpha = WAITS) else theme.ink, Modifier.clearAndSetSemantics { }, lines = 1)
    }
}
