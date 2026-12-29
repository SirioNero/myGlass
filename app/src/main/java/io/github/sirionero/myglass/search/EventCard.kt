package io.github.sirionero.myglass.search

import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Words
import io.github.sirionero.myglass.events.dayTitle
import io.github.sirionero.myglass.events.eventWords
import io.github.sirionero.myglass.events.fromTheLeft
import io.github.sirionero.myglass.events.hour
import io.github.sirionero.myglass.events.line
import io.github.sirionero.myglass.events.pieces
import io.github.sirionero.myglass.events.place
import io.github.sirionero.myglass.events.placePieces
import io.github.sirionero.myglass.events.spoken
import io.github.sirionero.myglass.events.widestHours
import io.github.sirionero.myglass.ui.ButtonHeight
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.RowHeight
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/*
 * The events in the search (Group.Events), as the design of their card has them (pezzo 8): the first is a card, a tall row without
 * a ground of its own, that answers "when?" in its largest letters; the others are rows. Under the card of a new event, which says
 * its day as large, the first to come is a row too (underPlan in Past.kt). The only colour is the line of the calendar, beside them
 * where the others have their sign.
 */

/** The line beside an event: 3 dp wide, with round ends. */
private val LINE_WIDE = 3.dp

/** How much shorter than the text beside it the line is at each end: on a card, and on a row, where it is 34 dp at the letters as they come. */
private val CARD_INSET = 2.dp
private val ROW_INSET = 2.2.dp

/** From the start of the text to the middle of the line, in the middle of where the others have their sign. */
private val LINE_BACK = ROW_GAP + MARK / 2

/**
 * The row of the place of a card, with its arrow at the end; or of how often one without a place repeats, in the same room: a
 * birthday says «Ogni anno» where another says where it is, and not right under its hours.
 */
private val PLACE_ROW = 40.dp

/** Letters larger than this are large: the place of a card and the detail of a row may take more lines. */
private const val LARGE = 1.15f

/** Between the pieces of when it is, on a row: they break after it. */
private const val DOT = "\u00A0·"

/** The pieces of when it is in one text, that breaks only between them: the hours go under the day whole, or stay beside it. */
private fun List<String>.joined(after: String): String =
    mapIndexed { at, piece -> piece.replace(' ', '\u00A0') + if (at < lastIndex) after else "" }.joinToString(" ")

/** The words of the events in the language of the texts, and the hours as the phone writes them. */
@Composable
internal fun rememberWords(): Words {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) { context.eventWords() }
}

/**
 * The day that the events of [section] are under, if one was typed. Not that of the first of «impegni», which is under the name of
 * its own day ([Found.Event.under]): the title there is «Impegni», and «Oggi · lunedì 28 dicembre» said only of what is first.
 */
internal fun dayOf(section: Section<Found>): LocalDate? = when (val first = section.rows.firstOrNull()) {
    is Found.Event -> first.day.takeIf { first.under == null }
    is Found.Free -> first.day
    is Found.NoCalendar -> first.day
    else -> null
}

/** The title of a [day]: «Domani · giovedì 24 dicembre». With large letters it breaks before the date, which stays whole. */
@Composable
internal fun dayTitle(day: LocalDate): String {
    val words = rememberWords()
    return remember(day, words) { words.dayTitle(day, LocalDate.now()) }
}

/** Under a day that was typed and has nothing: as where nothing has these words. */
@Composable
internal fun FreeDay() =
    Say(stringResource(R.string.events_nothing), Type.Body, LocalTheme.current.soft, Modifier.padding(horizontal = ROW_SIDE, vertical = 14.dp))

/**
 * The colour of the line of [event], against the most it lies on, the ink under a finger over the glass that it is read on
 * ([lineGround]): worked out when the event comes, and not while it is drawn.
 */
@Composable
internal fun rememberLine(event: Event): Color {
    val theme = LocalTheme.current
    return remember(event.colour, theme) { Color(event.line(lineGround(theme.ink.toArgb(), theme.floating.toArgb()), theme.soft.toArgb())) }
}

/**
 * The line, at the start of the text that it is drawn behind, from [top] to [bottom]: on its left, or on its right where the rows are
 * laid out from the right, as in Arabic or Hebrew. The row turns around by itself, and what is drawn does not.
 */
private fun DrawScope.stroke(colour: Color, top: Float, bottom: Float) {
    val x = if (layoutDirection == LayoutDirection.Rtl) size.width + LINE_BACK.toPx() else -LINE_BACK.toPx()
    val round = LINE_WIDE.toPx() / 2
    if (bottom - top > 2 * round) drawLine(colour, Offset(x, top + round), Offset(x, bottom - round), LINE_WIDE.toPx(), StrokeCap.Round)
}

/** Where the text that the line of a card goes beside ends: taken where it is placed, and read where the line is drawn, in the same frame. */
private class Reach {
    var column: LayoutCoordinates? = null
    var last: LayoutCoordinates? = null

    fun bottom(height: Float): Float {
        val column = column?.takeIf { it.isAttached } ?: return height
        val last = last?.takeIf { it.isAttached } ?: return height
        return column.localPositionOf(last, Offset.Zero).y + last.size.height
    }
}

/**
 * What the arrow beside a [place] opens, and with which map, as Android says them: not on the thread that draws. Null while that is
 * not known, and where the phone has no map.
 */
@Composable
private fun rememberWay(place: String?): Pair<Way, String?>? {
    val context = LocalContext.current
    val way by produceState<Pair<Way, String?>?>(null, place) {
        value = place?.let { at ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val packages = context.packageManager
                    placeWay(at, PhoneMaps(packages))?.let { way ->
                        way to way.app?.let { packages.getApplicationLabel(packages.getApplicationInfo(it, PackageManager.ApplicationInfoFlags.of(0))).toString() }
                    }
                }.getOrNull()
            }
        }
    }
    return way
}

/**
 * The ground of an event, as that of the other rows: [best] on that of what "Go" opens, and under the finger on a little more of the
 * ink. It opens the event in the calendar, as Touched opens a row: not for a finger that came down before it had been where it is
 * for half a second (Arrivals). Who has the screen read hears it as it is [spoken]. Where the others have their sign there is room
 * for the line.
 */
@Composable
private fun EventGround(
    searching: Searching,
    one: Found.Event,
    best: Boolean,
    spoken: String,
    top: Dp = 8.dp,
    bottom: Dp = 8.dp,
    high: Dp = 58.dp,
    content: @Composable RowScope.(lit: Boolean) -> Unit,
) {
    val theme = LocalTheme.current
    val quiet = keyboardAway()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ground = if (pressed) theme.ink.copy(alpha = PRESSED) else if (best) theme.marked else Color.Transparent
    val does = stringResource(R.string.events_open)
    val down = remember { Down() }
    Row(
        Modifier
            .fillMaxWidth()
            .background(ground, RoundedCornerShape(ROUND - EDGE))
            .semantics(mergeDescendants = true) { contentDescription = spoken }
            .seesDown(down)
            .clickable(source, indication = null, onClickLabel = does) {
                if (searching.cameFor(one, down)) {
                    quiet()
                    searching.run(one)
                }
            }
            .heightIn(min = high)
            .padding(start = ROW_SIDE, end = ROW_SIDE, top = top, bottom = bottom),
        Arrangement.spacedBy(ROW_GAP),
        if (one.card) Alignment.Top else Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(MARK))
        content(pressed || best)
    }
}

/**
 * The first event that was found, where no card of a new event is over it (underPlan in Past.kt): its title; when it is, in large
 * letters; and its place, with the arrow that shows it on the map of the phone, which only a finger on it opens. Beside them the
 * line of its calendar, as long as they are. One that is over says so over its title, and how long ago (PastLine), and TalkBack
 * says that first.
 */
@Composable
internal fun EventCard(searching: Searching, one: Found.Event, best: Boolean) {
    val theme = LocalTheme.current
    val words = rememberWords()
    val zone = remember { ZoneId.systemDefault() }
    val event = one.event
    val withDay = one.day == null
    val title = event.title ?: words.untitled
    val place = remember(event, words) { words.place(event) }
    val placed = remember(event, words) { words.placePieces(event) }
    val said = remember(one, words) { words.pieces(one.said, zone, withDay).joined(",") }
    val over = if (one.coming) null else pastSpoken(one.ago)
    val spoken = remember(one, words, over) { listOfNotNull(over, title, words.spoken(one.said, zone, withDay), place).joinToString(". ") }
    val colour = rememberLine(event)
    // The room of the arrow, as wide as it is and as high, is there from the first frame, also before it is known which map opens it,
    // and stays empty where the phone has none: when it comes the place keeps its lines, and nothing under the card moves.
    val arrow = event.place != null
    val way = rememberWay(event.place)
    val large = LocalDensity.current.fontScale > LARGE
    val reach = remember { Reach() }
    EventGround(searching, one, best, spoken, top = 12.dp, bottom = if (place != null) 8.dp else 12.dp) { lit ->
        Column(
            Modifier
                .weight(1f)
                .onPlaced { reach.column = it }
                .drawBehind { stroke(colour, CARD_INSET.toPx(), reach.bottom(size.height) - CARD_INSET.toPx()) },
        ) {
            if (!one.coming) PastLine(one.ago)
            Say(title, Type.Head, if (event.title == null) theme.soft else theme.ink, Modifier.clearAndSetSemantics { }, lines = 2)
            Say(
                said, Type.Section, if (one.coming) theme.ink else theme.soft,
                Modifier.padding(top = 1.dp).then(if (place == null) Modifier.onPlaced { reach.last = it } else Modifier).clearAndSetSemantics { },
                lines = 3,
            )
            if (place != null) {
                Row(Modifier.heightIn(min = PLACE_ROW), Arrangement.spacedBy(ROW_GAP), Alignment.CenterVertically) {
                    // Where letters are large how often and where take two lines, and the dot between them stays only where they
                    // are on one: «Ogni settimana ·» was left at the end of a line. Never more than two, as before the pieces: each
                    // of two on a line, «Ogni settimana» / «Circolo Tennis La…», one alone on two. The arrow and TalkBack have it whole.
                    val soft = if (lit) theme.softMarked else theme.soft
                    val placing = Modifier.weight(1f).onPlaced { reach.last = it }.clearAndSetSemantics { }
                    if (large) Pieces(placed, Type.Small, soft, placing, lines = if (placed.size > 1) 1 else 2) else Say(place, Type.Small, soft, placing, lines = 1)
                    if (arrow) {
                        Box(Modifier.size(ButtonHeight), Alignment.Center) {
                            way?.let { (to, app) ->
                                val says = if (app == null) stringResource(R.string.house_way, event.place.orEmpty()) else stringResource(R.string.house_way_to, event.place.orEmpty(), app)
                                WayButton(says) { searching.start(to.intent(), one.reached) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * One of the other events that were found, or the first to come under the card of a new event (underPlan): its title, and when it
 * is; its place too where only that has the words that were typed. Where letters are large when it is takes more lines, with a dot
 * only between two pieces on the same one (Pieces). Of a day, one with its hour is a line of its own ([HourRow]); one of its line
 * «Tutto il giorno», once that is open, says when it ends, «Fino a mercoledì 30», or that it is all day.
 */
@Composable
internal fun EventRow(searching: Searching, one: Found.Event, best: Boolean) {
    if (one.hour) return HourRow(searching, one, best)
    val theme = LocalTheme.current
    val words = rememberWords()
    val zone = remember { ZoneId.systemDefault() }
    val event = one.event
    val withDay = one.day == null
    val title = event.title ?: words.untitled
    val place = event.place?.takeIf { one.byPlace }
    val pieces = remember(one, words) { words.pieces(one.said, zone, withDay) + listOfNotNull(place) }
    val spoken = remember(one, words) { listOfNotNull(title, words.spoken(one.said, zone, withDay), place).joinToString(". ") }
    val colour = rememberLine(event)
    val large = LocalDensity.current.fontScale > LARGE
    EventGround(searching, one, best, spoken) { lit ->
        Column(
            Modifier
                .weight(1f)
                .drawBehind { stroke(colour, ROW_INSET.toPx(), size.height - ROW_INSET.toPx()) }
                .clearAndSetSemantics { },
            Arrangement.spacedBy(1.dp),
        ) {
            val soft = if (lit) theme.softMarked else theme.soft
            Say(title, Type.Body, if (event.title == null) theme.soft else theme.ink, lines = 1)
            if (large) Pieces(pieces, Type.Small, soft) else Say(pieces.joined(DOT), Type.Small, soft, lines = 1)
        }
    }
}

/**
 * One of the events of a day, under its name (design-full-days.md, 3): a line at least 48 dp high, the hour at which it begins in a
 * column of its own, of tabular digits, as wide as «22:59» as the phone writes the hours, measured for the size of the letters and
 * never for any of the events, so that their titles all begin at the same place; then the title, on the same line as the hour, one
 * line, two where letters are larger than 130%. Beside it the line of its calendar, as long as that of the line of the day. TalkBack
 * says its title and when it is, whole: «Riunione di reparto. Dalle 15:00 alle 16:00».
 */
@Composable
private fun HourRow(searching: Searching, one: Found.Event, best: Boolean) {
    val theme = LocalTheme.current
    val words = rememberWords()
    val zone = remember { ZoneId.systemDefault() }
    val event = one.event
    val title = event.title ?: words.untitled
    val hour = remember(event, words) { fromTheLeft(words.hour(event.begin, zone)) }
    val spoken = remember(one, words) { listOf(title, words.spoken(one.said, zone, withDay = false)).joinToString(". ") }
    val colour = rememberLine(event)
    val scale = LocalDensity.current.fontScale
    val style = Type.Small.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum")
    val column = hourColumn(words, style)
    val long = dayLineLong()
    val large = scale > HOUR_LARGE
    EventGround(searching, one, best, spoken, top = if (large) 8.dp else 0.dp, bottom = if (large) 8.dp else 0.dp, high = RowHeight) { lit ->
        Row(
            Modifier
                .weight(1f)
                .drawBehind { stroke(colour, (size.height - long.toPx()) / 2, (size.height + long.toPx()) / 2) }
                .clearAndSetSemantics { },
            Arrangement.spacedBy(ROW_GAP),
        ) {
            Say(hour, style, if (lit) theme.softMarked else theme.soft, Modifier.width(column).alignByBaseline(), lines = 1, align = TextAlign.End)
            Say(title, Type.Body, if (event.title == null) theme.soft else theme.ink, Modifier.weight(1f).alignByBaseline(), lines = if (large) 2 else 1)
        }
    }
}

/** Letters larger than this are large for the title of an event of a day: it may take two lines. */
private const val HOUR_LARGE = 1.3f

/**
 * How wide the column of the hours of the events of a day is: as the widest of «22:59», or of «10:59 AM» and «10:59 PM» with the
 * hours of 12, as the phone writes them in these letters ([widestHours]), the widest an hour may be. Measured once for each size of
 * the letters and way of writing the hours.
 */
@Composable
private fun hourColumn(words: Words, style: androidx.compose.ui.text.TextStyle): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(words, style, density) { with(density) { words.widestHours().maxOf { measurer.measure(it, style).size.width }.toDp() } }
}
