package io.github.sirionero.myglass.events

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.sayNotOpened
import io.github.sirionero.myglass.ui.Ask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Why there is nothing to read where Android has no calendar that the person sees ([Reading.NoCalendar]), and what to do: the one
 * place that says it, for the widget of the events, for a row of the search and for its page. It names the calendar app that may
 * keep the events to itself, where it can tell which one, and opens it; where no app keeps any, there is only to have understood.
 * Android is asked which when it opens, away from the thread that draws: until it has answered there is nothing.
 */
@Composable
fun NoCalendar(close: () -> Unit) {
    val context = LocalContext.current
    val keeper by produceState<CalendarKeeper?>(null, context) { value = withContext(Dispatchers.IO) { context.calendarKeeper() } }
    val known = keeper ?: return
    val name = known.name
    val opens = known.opens
    Ask(
        stringResource(R.string.events_none_title),
        if (name != null) stringResource(R.string.events_none_detail, name) else stringResource(R.string.events_none_detail_any),
        no = if (opens != null) stringResource(R.string.not_now) else null,
        yes = when {
            opens == null -> stringResource(R.string.got_it)
            name != null -> stringResource(R.string.open_app, name)
            else -> stringResource(R.string.events_open_any)
        },
        close = close,
    ) {
        close()
        if (opens != null) runCatching { context.startActivity(Intent(opens).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure(context::sayNotOpened)
    }
}
