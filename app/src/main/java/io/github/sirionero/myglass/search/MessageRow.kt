package io.github.sirionero.myglass.search

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.sensitiveContent
import io.github.sirionero.myglass.R

/**
 * The row of a message, from whatever app it is: who wrote it and when, and under that the piece of it that was looked for. While
 * one is on the screen Android knows that there is something there that is nobody else's business, and hides it from those to whom
 * the screen is shown, in a call or in a recording: from Android 15, before it has no way to be told.
 */
@Composable
internal fun MessageRow(searching: Searching, one: Found, best: Boolean, said: Quote, does: String, who: String = said.who, sign: @Composable () -> Unit) {
    val context = LocalContext.current
    val time = remember(said) { context.timeOf(said.time) }
    val piece = if (said.mine) stringResource(R.string.find_mine, said.piece) else said.piece
    Touched(searching, one, best, who, piece, does, Modifier.sensitiveContent(), time, sign = sign)
}

/** When somebody wrote: the hour if it was today, and before that the day. */
private fun Context.timeOf(time: Long): String =
    if (DateUtils.isToday(time)) DateUtils.formatDateTime(this, time, DateUtils.FORMAT_SHOW_TIME)
    else DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS, DateUtils.FORMAT_ABBREV_ALL).toString()
