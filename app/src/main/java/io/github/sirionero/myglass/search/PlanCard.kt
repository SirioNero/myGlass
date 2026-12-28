package io.github.sirionero.myglass.search

import android.os.Process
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import java.time.LocalDate
import java.time.ZoneId

/*
 * The card of a new event written in the search (Group.Plan), as the design has it (pezzo 9): the sister of that of an event found
 * (EventCard.kt), and never lit, as "Go" never opens it. The icon of the app that opens it, or a sheet of the calendar with a plus
 * where Android asks which; the title, with its capital; when, in large letters, in pieces that stay whole; and where it opens.
 * Who has the screen read hears it in one sentence, a button. A finger counts on it only where it has been for half a second
 * (Arrivals), and then it opens the page of a new event of that app, filled in, and nothing else.
 */

/**
 * Between two pieces of when on a line, a space that looks as wide as one of their letters after a comma, as in the card of an event
 * found: with what each piece keeps at its sides, 0.16 of their size. Wider, the line reads as blocks.
 */
private const val SPACE = 0.16f

/** The words of a new event in the language of the texts, beside those of the events. */
@Composable
private fun rememberPlanWords(): PlanWords {
    val words = rememberWords()
    val at = stringResource(R.string.find_plan_at)
    val every = stringResource(R.string.find_plan_every)
    val and = stringResource(R.string.find_plan_and)
    return remember(words, at, every, and) { PlanWords(words, at, every, and) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlanCard(searching: Searching, one: Found.Plan, apps: List<AppEntry>) {
    val theme = LocalTheme.current
    val words = rememberPlanWords()
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val written = one.written
    val title = remember(written) { written.heading() }
    val said = remember(written, words, today) { words.said(written, today, zone).map { it.numbersKept() } }
    val aloud = remember(written, words, today) { words.aloud(written, today, zone) }
    val to = one.to
    // Its icon as in the list of the apps, where it has one there; its name as Android says it.
    val entry = remember(to.app, apps) { to.app?.let { app -> apps.firstOrNull { it.pin == null && it.component.packageName == app && it.user == Process.myUserHandle() } } }
    // Of what repeats, that the repetition is to be checked there: some calendar apps don't take it.
    val opens = when {
        written.repeats && to.name != null -> stringResource(R.string.find_plan_opens_repeats, to.name)
        written.repeats -> stringResource(R.string.find_plan_opens_any_repeats)
        to.name != null -> stringResource(R.string.find_plan_opens, to.name)
        else -> stringResource(R.string.find_plan_opens_any)
    }
    val spoken = stringResource(R.string.find_plan_spoken, title, aloud, opens)
    val does = if (to.name != null) stringResource(R.string.find_open_in, to.name) else stringResource(R.string.events_open)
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
                // The second of two quick touches would open a second page of the same event, while the first one comes: saved
                // there too, it would be two of them.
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
        if (entry != null) AppMark(entry, bare = false) else MarkTile(Mark.NewDay)
        Column(Modifier.weight(1f).clearAndSetSemantics { }) {
            Say(title, Type.Head, theme.ink, lines = 2)
            // When, in pieces that stay whole where they fit, the hours under the day; one alone wider than a line breaks at its
            // spaces, never inside a word.
            val space = with(LocalDensity.current) { (Type.Section.fontSize * SPACE).toDp() }
            FlowRow(Modifier.padding(top = 1.dp), horizontalArrangement = Arrangement.spacedBy(space)) {
                for (piece in said) Say(piece, Type.Section, theme.ink)
            }
            // What is to be done there in ink, as a row of a note says what is not all right; that it is filled in, soft.
            Say(opens, Type.Small, if (written.repeats) theme.ink else theme.soft, Modifier.padding(top = 3.dp))
        }
    }
}
