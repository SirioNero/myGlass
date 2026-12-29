package io.github.sirionero.myglass.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.events.DayWord
import io.github.sirionero.myglass.events.Words
import io.github.sirionero.myglass.events.day
import io.github.sirionero.myglass.events.first
import io.github.sirionero.myglass.events.hour
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import kotlinx.coroutines.delay
import java.time.ZoneId

/*
 * The card of a timer or an alarm asked in the search (Group.Clock), as the design has it (design-1.0-head.md): the sister of that of
 * a new event (PlanCard.kt), first of all, and never lit, as "Go" never opens it. The real icon of the clock, as in the list of the
 * apps, which says who does it; how long, or when, in large letters, in pieces that stay whole; and with which clock to start or set
 * it, or that it only opens. Who has the screen read hears it in one sentence, a button. A finger counts on it only where it has been
 * for half a second (Arrivals), and then the clock that it names gets the numbers, and nothing else.
 */

/** Between two pieces of how long or when on a line, as on the card of a new event. */
private const val SPACE = 0.16f

/** How long a timer is, in pieces: «1 ora» «e 30 minuti». */
@Composable
private fun timerPieces(seconds: Long): List<String> {
    val resources = LocalContext.current.resources
    val then = stringResource(R.string.find_clock_then)
    return remember(seconds, resources, then) {
        spanPieces(spanOf(seconds), { span, n ->
            val plural = when (span) {
                TimerPart.Hours -> R.plurals.find_clock_hours
                TimerPart.Minutes -> R.plurals.find_clock_minutes
                TimerPart.Seconds -> R.plurals.find_clock_seconds
            }
            resources.getQuantityString(plural, n, n)
        }, then)
    }
}

/**
 * Now on the wall clock, looked at again at each noon and midnight on the clock of [zone] while the card is there, where the word of
 * its day may change ([nextDayWord]): «sveglia alle 7» written at 23:50 is «Domani» until midnight, and «Oggi» after it; «sveglia
 * alle 4» written at 11:50 is «Domani» until noon, and «Stanotte» after it.
 */
@Composable
private fun rememberNow(zone: ZoneId): Long {
    var now by remember(zone) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(zone) {
        while (true) {
            delay((nextDayWord(now, zone) - System.currentTimeMillis()).coerceAtLeast(0))
            now = System.currentTimeMillis()
        }
    }
    return now
}

/**
 * When an alarm rings, at [now], in pieces and in a sentence: «Domani,» «alle 07:00», and «domani, alle 07:00»; «Stanotte,» «alle
 * 03:00» ([tonight]) where it rings in the small hours of a night already near ([dayWord]).
 */
private fun Words.alarm(alarm: Errand.Alarm, at: String, tonight: String, zone: ZoneId, now: Long): Pair<List<String>, String> {
    val word = when (alarm.dayWord(now, zone)) {
        AlarmDay.Tonight -> tonight
        AlarmDay.Today -> day(DayWord.Today)
        AlarmDay.Tomorrow -> day(DayWord.Tomorrow)
    }
    val hour = at.format(hour(alarm.rings(zone), zone))
    return listOf("${first(word)},", hour) to "$word, $hour"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ClockCard(searching: Searching, one: Found.Clock, apps: List<AppEntry>) {
    val theme = LocalTheme.current
    val clock = one.clock
    val zone = remember { ZoneId.systemDefault() }
    val words = rememberWords()
    val at = stringResource(R.string.find_plan_at)
    val (said, aloud) = when (val errand = one.errand) {
        is Errand.Timer -> timerPieces(errand.seconds).let { it to it.joinToString(" ") }
        is Errand.Alarm -> {
            val now = rememberNow(zone)
            val tonight = stringResource(R.string.find_clock_tonight)
            remember(errand, words, at, tonight, now) { words.alarm(errand, at, tonight, zone, now) }
        }
        is Errand.Where, is Errand.Turn -> return
    }
    val timer = one.errand is Errand.Timer
    // What is still to be done, with a verb as every row that does something has, «Avvialo con Orologio»: as a statement, «Lo avvia
    // Orologio», it read as done, and whoever put the phone down had no timer. Or that it only opens, where myGlass may not ask it:
    // that is to be done there, in ink.
    val who = when {
        clock.may && timer -> stringResource(R.string.find_clock_starts, clock.name)
        clock.may -> stringResource(R.string.find_clock_sets, clock.name)
        timer -> stringResource(R.string.find_clock_opens_timer, clock.name)
        else -> stringResource(R.string.find_clock_opens_alarm, clock.name)
    }
    val title = stringResource(if (timer) R.string.find_clock_timer else R.string.find_clock_alarm)
    val spoken = stringResource(R.string.find_clock_spoken, title, aloud, who)
    // What a touch does, with a verb, as the card says it: it starts or sets it there, or only opens the clock.
    val does = when {
        clock.may && timer -> stringResource(R.string.find_clock_start_in, clock.name)
        clock.may -> stringResource(R.string.find_clock_set_in, clock.name)
        else -> stringResource(R.string.find_open_in, clock.name)
    }
    // Its icon as in the list of the apps.
    val entry = remember(clock, apps) { searching.search.clocks.entryOf(clock, apps) }
    val quiet = keyboardAway()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val down = remember { Down() }
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (pressed) theme.ink.copy(alpha = PRESSED) else Color.Transparent, RoundedCornerShape(ROUND - EDGE))
            .semantics(mergeDescendants = true) { contentDescription = spoken }
            .seesDown(down)
            .clickable(source, indication = null, onClickLabel = does, role = Role.Button) {
                // The second of two quick touches would ask the clock again, while the first one opens it.
                if (searching.cameFor(one, down)) {
                    searching.ran(one)
                    quiet()
                    searching.run(one)
                }
            }
            .padding(horizontal = ROW_SIDE, vertical = 12.dp),
        Arrangement.spacedBy(ROW_GAP),
        Alignment.CenterVertically,
    ) {
        if (entry != null) AppMark(entry, bare = false) else MarkTile(Mark.Bell)
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            // How long or when, in pieces that stay whole where they fit; one alone wider than a line breaks at its spaces.
            val space = with(LocalDensity.current) { (Type.Section.fontSize * SPACE).toDp() }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(space)) {
                for (piece in said) Say(piece.numbersKept(), Type.Section, theme.ink)
            }
            Say(who, Type.Small, if (clock.may) theme.soft else theme.ink, Modifier.padding(top = 3.dp))
        }
    }
}
