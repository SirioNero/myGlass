package io.github.sirionero.myglass.playing

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.notices.Notices
import io.github.sirionero.myglass.search.opensAccess
import io.github.sirionero.myglass.search.opensPage
import io.github.sirionero.myglass.search.search
import io.github.sirionero.myglass.ui.Ask
import io.github.sirionero.myglass.ui.Stuck

/**
 * Asks to be told what plays: Android says it only to whom may read the notifications, on a page of its own. The question waits
 * under that page, and is over once it is allowed there; to who comes back without, it says what may have been in the way, as the
 * page of the search does.
 */
@Composable
internal fun Allow(close: () -> Unit) {
    val context = LocalContext.current
    val players = remember(context) { Players.of(context) }
    var refused by remember(players) { mutableStateOf(players.asked) }
    LifecycleResumeEffect(players) {
        if (players.allowed) close()
        refused = players.asked
        onPauseOrDispose { }
    }
    Ask(
        stringResource(R.string.playing_ask),
        stringResource(R.string.playing_ask_detail),
        no = stringResource(R.string.not_now),
        yes = stringResource(R.string.go_on),
        close = close,
        more = { if (refused) Stuck { context.opensPage() } },
    ) {
        // None is read for this, the question says: nor by the search, if it had wanted them and was refused.
        context.search.noticesForOthers()
        players.asked = context.opensAccess(Notices.of(context).listener)
    }
}
