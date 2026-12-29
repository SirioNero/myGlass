package io.github.sirionero.myglass.search

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.events.Words
import io.github.sirionero.myglass.events.day
import io.github.sirionero.myglass.events.dayWord
import io.github.sirionero.myglass.events.first
import io.github.sirionero.myglass.events.firstDay
import io.github.sirionero.myglass.events.startOf
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.RowHeight
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.press
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/*
 * The full days in the search, as design-full-days.md draws them: under the title of the events each thing is a row of the list of its
 * own, so that the sixty of a full day are not all made at once when they are shown (after-0.9, 8); among those to come the name of
 * each day over its own; the line «Tutto il giorno», which opens what is in it under itself as the row of those over does; and what
 * says how many more the calendar has, which opens it on that day. Which they are, and where, is decided in Days.kt and Past.kt.
 */

/** Letters as large as this at most for the line beside an event of a day, which grows with them up to there. */
private const val LETTERS_MOST = 1.3f

/** The line beside the line of a day and beside the events of a day with their hour: so long at the letters as they come. */
private val DAY_LINE = 22.dp

/** The line «Tutto il giorno» of each day that somebody opened, for these words: other words close them. */
@Stable
internal class LineFold {
    var open by mutableStateOf(emptySet<LocalDate>())
        private set

    fun turn(day: LocalDate) {
        open = if (day in open) open - day else open + day
    }
}

/**
 * Under the title of the events, what is there ([pieces]), each a row of the list of its own: the card and the rows, each as [row]
 * draws it, with a hair between two of them that is not seen beside one that is [lit]; the name of a day, the line of a day, the word
 * that shows the other open ones, [all]; the row of those over, which opens them right under itself, with no hair there; the word that
 * shows more of them; and how many more the calendar has. Where its group comes [slow], each comes as it does.
 */
internal fun LazyListScope.eventsUnder(
    searching: Searching,
    pieces: List<EventsPiece>,
    fold: PastFold,
    lines: LineFold,
    slow: Boolean,
    lit: (Found) -> Boolean,
    all: () -> Unit,
    row: @Composable (Found) -> Unit,
) {
    for ((number, piece) in pieces.withIndex()) item(key = piece.key, contentType = piece.javaClass) {
        val before = pieces.getOrNull(number - 1)
        val seen = (before as? EventsPiece.Row)?.found?.let { !lit(it) } ?: true
        Column(if (slow) Modifier.animateItem(tween(160), null, null) else Modifier) {
            when (piece) {
                is EventsPiece.Row -> {
                    if (before is EventsPiece.Row) Hair(seen = seen && !lit(piece.found))
                    row(piece.found)
                }
                is EventsPiece.Day -> DayName(piece.day)
                is EventsPiece.Line -> {
                    if (before is EventsPiece.Row) Hair(seen)
                    LineRow(searching, piece, lines)
                }
                is EventsPiece.More -> {
                    Hair(seen)
                    More(piece.left, piece.plus, all)
                }
                is EventsPiece.Past -> {
                    if (before != null && before !is EventsPiece.Day) Hair(seen)
                    PastRow(searching, piece, fold)
                }
                is EventsPiece.MorePast -> {
                    Hair(seen)
                    More(piece.left, show = fold::more)
                }
                is EventsPiece.Beyond -> {
                    Hair(seen)
                    Beyond(searching, piece)
                }
            }
        }
    }
}

/**
 * The name of a [day] among those to come, as the widget writes it, «OGGI», «DOMANI», «MERCOLEDÌ 30», over its own: where their text
 * begins, with room over it. TalkBack has it as a heading. Of the day of when it is drawn, which is that of its rows: what was found
 * is found again at midnight, as at each beginning and end of one of them (Planner, nextChange), and the 29th that was «DOMANI» is
 * «OGGI» with them.
 */
@Composable
private fun DayName(day: LocalDate) {
    val words = rememberWords()
    val today = LocalDate.now()
    val name = remember(day, words, today) { words.first(words.day(dayWord(day, today))).uppercase(words.locale) }
    Say(
        name,
        Type.Label.copy(fontWeight = FontWeight.SemiBold),
        LocalTheme.current.soft,
        Modifier.padding(start = ROW_TEXT, end = ROW_SIDE, top = 18.dp, bottom = 4.dp).semantics { heading() },
        lines = 2,
    )
}

/** The names of what is in a line, in its order, as they are written: «Senza titolo» for one without. */
internal fun Words.names(rows: List<Found.Event>): List<String> = rows.map { it.event.title ?: untitled }

/**
 * The line «Tutto il giorno» of a day, made as one of its rows (design-full-days.md, 2): beside it the line of the calendar of its
 * first; «Tutto il giorno · » and the names, on one line cut at its end; with two or more at its end how many, and the arrow, and a
 * touch opens them under it, as the row of those over does, the arrow turning. With one only, a touch opens that one in the calendar.
 * Where letters are larger than 130% «Tutto il giorno» is over the names. As high as the higher of what it says closed and open, so
 * that nothing under it moves when it opens. TalkBack says it whole, «Tutto il giorno: Giornata ecologica, Compleanno di Matteo,
 * Convegno a Milano, 3», and that it opens or closes; with one, that it opens it in the calendar.
 */
@Composable
private fun LineRow(searching: Searching, piece: EventsPiece.Line, fold: LineFold) {
    val theme = LocalTheme.current
    val words = rememberWords()
    val names = remember(piece.rows, words) { words.names(piece.rows) }
    val label = words.first(words.allDay)
    val many = names.size > 1
    val spoken = stringResource(R.string.events_line_spoken, names.joinToString(", ")) + if (many) ", ${names.size}" else ""
    val opens = stringResource(R.string.events_open)
    val turned = animateFloatAsState(if (piece.open) 1f else 0f, Motion.Unfold, label = "line")
    val colour = rememberLine(piece.rows.first().event)
    val scale = LocalDensity.current.fontScale
    val letters = minOf(scale, LETTERS_MOST)
    val down = remember { Down() }
    fun touch() {
        if (!searching.came.counts(piece.arrival, down.at ?: SystemClock.uptimeMillis())) return
        if (many) fold.turn(piece.day) else searching.run(piece.rows.first())
    }
    Row(
        Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = spoken
                when {
                    !many -> onClick(opens) { touch(); true }
                    piece.open -> collapse { fold.turn(piece.day); true }
                    else -> expand { fold.turn(piece.day); true }
                }
            }
            .seesDown(down)
            .press(onClick = ::touch)
            .heightIn(min = RowHeight)
            // From the edges of the whole row, as the line of a row of a day is (EventGround): inside its sides it was 16 dp in.
            .drawBehind { dayLine(colour, DAY_LINE.toPx() * letters) }
            .padding(start = ROW_SIDE, end = ROW_SIDE),
        Arrangement.spacedBy(ROW_GAP),
        Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(MARK))
        val small = Type.Small.copy(fontWeight = FontWeight.Medium)
        AsHighAsEither(
            Modifier.weight(1f).padding(vertical = if (scale > LETTERS_MOST) 8.dp else 0.dp).clearAndSetSemantics { },
            open = piece.open,
            closed = {
                if (scale > LETTERS_MOST) {
                    Column {
                        Say(label, small, theme.soft, lines = 1)
                        Say(names.joinToString(", "), Type.Body, theme.ink, lines = 1)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Say("$label ·\u00A0", small, theme.soft, Modifier.alignByBaseline(), lines = 1)
                        Say(names.joinToString(", "), Type.Body, theme.ink, Modifier.weight(1f, fill = false).alignByBaseline(), lines = 1)
                    }
                }
            },
            opened = { Say(label, small, theme.ink, lines = 2) },
        )
        if (many) Tally(names.size) { turned.value }
    }
}

/**
 * What a row says [closed] and [opened], in room as high as the higher of them, centred: [open] says which is drawn. The other is
 * measured, and never drawn.
 */
@Composable
private fun AsHighAsEither(modifier: Modifier, open: Boolean, closed: @Composable () -> Unit, opened: @Composable () -> Unit) = Layout({
    closed()
    opened()
}, modifier) { (one, two), constraints ->
    val free = constraints.copy(minHeight = 0)
    val shut = one.measure(free)
    val wide = two.measure(free)
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else maxOf(shut.width, wide.width)
    val high = maxOf(shut.height, wide.height).coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(width, high) {
        val shown = if (open) wide else shut
        shown.placeRelative(0, (high - shown.height) / 2)
    }
}

/**
 * The line of the calendar of a row of a day, [long], in the middle of the room of its sign, and of the row: drawn on the whole row,
 * from its edges, as EventGround lays the sign out, from the left or from the right.
 */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.dayLine(colour: Color, long: Float) {
    val wide = 3.dp.toPx()
    val middle = ROW_SIDE.toPx() + MARK.toPx() / 2
    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - middle else middle
    val top = (size.height - long) / 2
    drawLine(colour, Offset(x, top + wide / 2), Offset(x, top + long - wide / 2), wide, StrokeCap.Round)
}

/** How long the line beside one of a day with its hour is, at these letters: as the one of its line. */
@Composable
internal fun dayLineLong(): androidx.compose.ui.unit.Dp = DAY_LINE * minOf(LocalDensity.current.fontScale, LETTERS_MOST)

/**
 * The calendar of the phone on a day, as Android asks for it: `content://com.android.calendar/time/` and a moment of that day, with
 * the type that the calendar apps open, `time/epoch`, which is what the calendar of Android says of that address. Said here, it is
 * not asked of it each time somebody wants to know who opens it.
 */
internal fun calendarOn(at: Long): Intent = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse("content://com.android.calendar/time/$at"), "time/epoch")

/** A moment of the day that a calendar opens on to show those [after] this one: noon of its day, which no hour of the clocks changes. */
internal fun Found.Event.dayAt(zone: ZoneId): Long {
    val day = under ?: day ?: maxOf(event.firstDay(zone), LocalDate.now(zone))
    return startOf(day, zone) + 12 * 3_600_000L
}

/**
 * Whether some app opens [intent] that myGlass may open: one that lets others open it, and asks for no permission, or for one that
 * myGlass has; Android would not open the others for it, and the row would be a button that does nothing.
 */
private fun Context.mayOpen(intent: Intent): Boolean = runCatching {
    packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())).any { found ->
        found.activityInfo.exported && found.activityInfo.permission.let { it == null || checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    }
}.getOrDefault(false)

/**
 * Under the last of the events open, once all those found are there, where the calendar has more than the search gives
 * (MOST_EVENTS): how many, «Altri 140 nel calendario». As high as «Mostra altri», with its words. Where an app opens the calendar on
 * a day, a touch opens it on the day of the last there, and TalkBack says it as a button, and it is in the ink of «Mostra altri», as
 * what a finger opens; where none does, nothing touches it, and it is a note, in the soft ink.
 */
@Composable
private fun Beyond(searching: Searching, piece: EventsPiece.Beyond) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val intent = remember(piece.after) { piece.after?.let { calendarOn(it.dayAt(zone)) } }
    val opens by produceState(false, intent) {
        value = intent != null && withContext(Dispatchers.IO) { context.mayOpen(intent) }
    }
    val words = pluralStringResource(R.plurals.events_beyond, piece.left, piece.left)
    Box(
        Modifier
            .fillMaxWidth()
            .then(if (opens && intent != null) Modifier.press(onClick = { searching.start(intent) }).semantics { contentDescription = words } else Modifier)
            .heightIn(min = RowHeight)
            .padding(start = ROW_TEXT, end = ROW_SIDE),
        Alignment.CenterStart,
    ) {
        val theme = LocalTheme.current
        Say(words, Type.Small.copy(fontWeight = FontWeight.Medium), if (opens && intent != null) theme.ink else theme.soft, Modifier.padding(vertical = 8.dp))
    }
}

/**
 * The [pieces] of when something is, and of where, on as many lines as they need, each whole: «·» only between two that are on the
 * same line, never at the end of one (after-0.9, 17 and 57). Where the letters are large «Mercoledì 23» is over «18:00 – 19:00». Each
 * on [lines] at most, cut at the end of the last: the place of a card in two pieces is on two lines at most, as it was in one.
 */
@Composable
internal fun Pieces(pieces: List<String>, style: TextStyle, colour: Color, modifier: Modifier = Modifier, lines: Int = 2) = Layout({
    for (piece in pieces) Say(piece, style, colour, lines = lines)
    repeat((pieces.size - 1).coerceAtLeast(0)) { Say(" · ", style, colour, lines = 1) }
}, modifier) { measurables, constraints ->
    val free = constraints.copy(minWidth = 0, minHeight = 0)
    val count = pieces.size
    val words = measurables.take(count).map { it.measure(free) }
    val dots = measurables.drop(count).map { it.measure(free) }
    val room = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
    // Each piece where it goes: on the line of the one before, after a dot, where it has room there.
    class Put(val x: Int, val y: Int, val dot: Int?)
    val put = ArrayList<Put>(count)
    var x = 0
    var y = 0
    var high = 0
    for ((at, word) in words.withIndex()) {
        val dot = dots.getOrNull(at - 1)
        if (at > 0 && dot != null && x + dot.width + word.width <= room) {
            put += Put(x + dot.width, y, at - 1)
            x += dot.width + word.width
            high = maxOf(high, word.height)
        } else {
            if (at > 0) y += high
            put += Put(0, y, null)
            x = word.width
            high = word.height
        }
    }
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else put.indices.maxOfOrNull { put[it].x + words[it].width } ?: 0
    layout(width, (y + high).coerceIn(constraints.minHeight, constraints.maxHeight)) {
        for ((at, one) in put.withIndex()) {
            one.dot?.let { dots[it].placeRelative(one.x - dots[it].width, one.y) }
            words[at].placeRelative(one.x, one.y)
        }
    }
}
