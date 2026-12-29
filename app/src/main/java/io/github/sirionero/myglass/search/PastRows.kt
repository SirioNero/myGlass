package io.github.sirionero.myglass.search

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.PAST_GROUND
import io.github.sirionero.myglass.ui.RowHeight
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.WordGlyph
import io.github.sirionero.myglass.ui.press

/*
 * What is over among the events found, as the design of 0.9.0 has it: «Passato» over the title of the card where nothing is open,
 * and at the end of the group the row that opens those over under itself, the last first. Which they are, and what is where, is
 * decided in Past.kt; here it is drawn.
 */

/** The capsule «Passato»: at least this high, as its line where letters are larger, with this much at its sides. */
private val CAPSULE = 22.dp
private val CAPSULE_SIDE = 8.dp

/** Between the number of those over and the arrow, at the end of their row; the arrow is smaller than a sign. */
private val COUNT_GAP = 6.dp
private val ARROW = 18.dp

/**
 * Whether the row of those over is [open], and how many of them it shows: one for each words, so that other words close it (see
 * SearchResults). Closed, it shows the first again when it opens. A search alone that is back has it as it left it ([from]).
 */
@Stable
internal class PastFold(from: Fold? = null) {
    var open by mutableStateOf(from != null)
        private set
    var shown by mutableIntStateOf(from?.shown ?: PAST_FEW)
        private set

    /** How it is, for the search alone to leave it so: nothing while it is closed. */
    val fold: Fold? get() = if (open) Fold(shown) else null

    fun turn() {
        open = !open
        shown = PAST_FEW
    }

    fun more() {
        shown = morePast(shown)
    }
}

/** How long ago something was over, as it is said: «3 settimane fa». */
@Composable
internal fun agoSaid(ago: Ago): String = when (ago) {
    is Ago.Weeks -> pluralStringResource(R.plurals.events_ago_weeks, ago.count, ago.count)
    is Ago.Months -> pluralStringResource(R.plurals.events_ago_months, ago.count, ago.count)
    is Ago.Years -> pluralStringResource(R.plurals.events_ago_years, ago.count, ago.count)
}

/** What TalkBack says first of a card that is over: «Passato, 3 settimane fa». */
@Composable
internal fun pastSpoken(ago: Ago?): String = listOfNotNull(stringResource(R.string.events_past), ago?.let { agoSaid(it) }).joinToString(", ")

/**
 * Over the title of a card that is over: the capsule «Passato», of the colour of what is over at 16% over the card, with its word
 * in that colour; it is no button, and no glass. Beside it, how long ago, from a week on; where letters are large, under it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PastLine(ago: Ago?) {
    val theme = LocalTheme.current
    FlowRow(
        Modifier.padding(bottom = 6.dp).clearAndSetSemantics { },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier
                .align(Alignment.CenterVertically)
                .background(theme.past.copy(alpha = PAST_GROUND), RoundedCornerShape(percent = 50))
                .heightIn(min = CAPSULE)
                .padding(horizontal = CAPSULE_SIDE, vertical = 2.dp),
            Alignment.Center,
        ) { Say(stringResource(R.string.events_past), Type.Small.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp), theme.past, lines = 1) }
        if (ago != null) Say(agoSaid(ago), Type.Small.copy(fontWeight = FontWeight.Medium), theme.soft, Modifier.align(Alignment.CenterVertically), lines = 1)
    }
}

/**
 * Under the title of the events, what is there ([pieces]): the card and the rows, each as [row] draws it, with a hair between two of
 * them that is not seen beside one that is [lit]; the word that shows the other open ones, [all]; the row of those over, which opens
 * them right under itself, with no hair there; and the word that shows more of them.
 */
@Composable
internal fun EventsUnder(searching: Searching, pieces: List<EventsPiece>, fold: PastFold, lit: (Found) -> Boolean, all: () -> Unit, row: @Composable (Found) -> Unit) {
    for ((number, piece) in pieces.withIndex()) key(piece.key) {
        val before = pieces.getOrNull(number - 1)
        val seen = (before as? EventsPiece.Row)?.found?.let { !lit(it) } ?: true
        when (piece) {
            is EventsPiece.Row -> {
                if (before is EventsPiece.Row) Hair(seen = seen && !lit(piece.found))
                row(piece.found)
            }
            is EventsPiece.More -> {
                Hair(seen)
                More(piece.left, all)
            }
            is EventsPiece.Past -> {
                if (before != null) Hair(seen)
                PastRow(searching, piece, fold)
            }
            is EventsPiece.MorePast -> {
                Hair(seen)
                More(piece.left, fold::more)
            }
            is EventsPiece.Beyond -> {
                Hair(seen)
                Beyond(piece.left)
            }
        }
    }
}

/**
 * Under the last of the events open, once all those found are there, where the calendar has more ([left]) than the search gives
 * (MOST_EVENTS): how many, «Altri 140 nel calendario». As high as «Mostra altri», with its words, in the soft ink: nothing touches it.
 */
@Composable
private fun Beyond(left: Int) = Box(Modifier.fillMaxWidth().heightIn(min = RowHeight).padding(start = ROW_TEXT, end = ROW_SIDE), Alignment.CenterStart) {
    Say(pluralStringResource(R.plurals.events_beyond, left, left), Type.Small.copy(fontWeight = FontWeight.Medium), LocalTheme.current.soft, Modifier.padding(vertical = 8.dp))
}

private val EventsPiece.key: Any
    get() = when (this) {
        is EventsPiece.Row -> found.id
        is EventsPiece.More -> "more"
        is EventsPiece.Past -> "past"
        is EventsPiece.MorePast -> "more past"
        is EventsPiece.Beyond -> "beyond"
    }

/**
 * The row of those over, as the word that shows the others: closed «Mostra gli impegni passati», open «Impegni passati», and under
 * the last of them the others ([pastWords]); at its end how many they are and the arrow, which turns as it opens: it is drawn turned,
 * and nothing is composed again while it turns. Where letters are large its words take more lines, and the number stays at the end;
 * the row is as high as the higher of its two words, so that nothing moves when they change. A touch counts only half a second
 * after it came where it is (Arrivals). TalkBack says it as a button, with the same words and the number, and open or closed.
 */
@Composable
private fun PastRow(searching: Searching, piece: EventsPiece.Past, fold: PastFold) {
    val words = stringResource(pastWords(piece.open, piece.others).text)
    val turnedWords = stringResource(pastWords(!piece.open, piece.others).text)
    val spoken = "$words, ${piece.count}"
    val turned = animateFloatAsState(if (piece.open) 1f else 0f, Motion.Unfold, label = "past")
    val down = remember { Down() }
    fun turn() {
        if (searching.came.counts(piece.arrival, down.at ?: SystemClock.uptimeMillis())) fold.turn()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = spoken
                if (piece.open) collapse { fold.turn(); true } else expand { fold.turn(); true }
            }
            .seesDown(down)
            .press(onClick = ::turn)
            .heightIn(min = RowHeight)
            .padding(start = ROW_TEXT, end = ROW_SIDE),
        Arrangement.spacedBy(ROW_GAP),
        Alignment.CenterVertically,
    ) {
        AsHighAsBoth(words, turnedWords, Type.Small.copy(fontWeight = FontWeight.Medium), Modifier.weight(1f).padding(vertical = 8.dp).clearAndSetSemantics { })
        Tally(piece.count) { turned.value }
    }
}

/**
 * At the end of a row that shows more under itself, as the row of those over and «Mostra altri» do: how many they are ([count]), and
 * the arrow, [turned] as far as it is open, read where it is drawn: nothing is composed again while it turns. Neither is read out:
 * the row says them in its words.
 */
@Composable
internal fun Tally(count: Int, turned: () -> Float = { 0f }) {
    val theme = LocalTheme.current
    Row(Modifier.clearAndSetSemantics { }, Arrangement.spacedBy(COUNT_GAP), Alignment.CenterVertically) {
        Say("$count", Type.Small.copy(fontWeight = FontWeight.Medium), theme.soft, lines = 1)
        // It grows with the letters, as the arrows of the rows and of the groups of the pages.
        WordGlyph(Glyph.Fold, theme.soft, ARROW, modifier = Modifier.graphicsLayer { rotationZ = 180f * turned() })
    }
}

private val PastWords.text: Int
    get() = when (this) {
        PastWords.Show -> R.string.events_past_show
        PastWords.ShowOthers -> R.string.events_past_show_others
        PastWords.Named -> R.string.events_past_all
        PastWords.NamedOthers -> R.string.events_past_others
    }

/**
 * The [shown] words, in room as high as the higher of them and of the [other] ones, which the row says once it is turned: closed
 * they may take two lines where open they take one. The other ones are measured, and never drawn.
 */
@Composable
private fun AsHighAsBoth(shown: String, other: String, style: TextStyle, modifier: Modifier) = Layout({
    Say(shown, style)
    Say(other, style)
}, modifier) { (first, second), constraints ->
    val free = constraints.copy(minHeight = 0)
    val one = first.measure(free)
    val two = second.measure(free)
    val wide = if (constraints.hasBoundedWidth) constraints.maxWidth else maxOf(one.width, two.width)
    val high = maxOf(one.height, two.height).coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(wide, high) { one.placeRelative(0, (high - one.height) / 2) }
}
