package io.github.sirionero.myglass.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.Dots
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.notices.Notices
import io.github.sirionero.myglass.search.alone

/**
 * Whether the icons have the dots of the notifications, and what they say, under the names of the apps. They are the
 * notifications that the search has too, with the same access: who chooses a dot without it is taken to Android's page for it,
 * as by the search, and is told the same when it isn't there. Else, under the choice, that Android has its own dots turned off,
 * which turns off these too: one line at the most.
 */
@Composable
fun DotsChoice() {
    val context = LocalContext.current
    val store = context.myGlass.store
    val chosen = store.dots
    val theme = LocalTheme.current
    val notices = remember(context) { Notices.of(context) }
    // What Android allows, and how it has its dots, are looked at again each time myGlass is back from its pages.
    var looked by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        looked++
        onPauseOrDispose { }
    }
    val allowed = remember(looked, chosen) { notices.allowed }
    val android = remember(looked) { androidDots(context) }
    Question(stringResource(R.string.dots)) {
        Chips {
            for ((dots, name) in listOf(Dots.None to R.string.dots_none, Dots.Dot to R.string.dots_dot, Dots.Number to R.string.dots_number)) {
                Chip(stringResource(name), chosen == dots, choice = true) {
                    store.change { it.copy(dots = dots) }
                    // Chosen again, it asks again, as a switch of the search turned on again.
                    if (dots != Dots.None && !notices.allowed) access(context, notices.listener)
                }
            }
        }
        when {
            chosen == Dots.None -> {}
            !allowed -> {
                Say(stringResource(R.string.search_refused), Type.Small, theme.soft)
                Told(stringResource(R.string.search_stuck)) { page(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
            }
            android == false -> Told(stringResource(R.string.dots_android_off)) { page(context, Intent(NOTIFICATION_SETTINGS)) || page(context, Intent(Settings.ACTION_SETTINGS)) }
            android == null -> Told(stringResource(R.string.dots_android_too)) { page(context, Intent(Settings.ACTION_SETTINGS)) }
        }
    }
}

/** A line under the choice, with what opens the page of Android where something can be done about it. */
@Composable
private fun Told(words: String, open: () -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Say(words, Type.Small, LocalTheme.current.soft, Modifier.weight(1f))
    Chip(stringResource(R.string.open), false) { open() }
}

/**
 * Whether Android has the dots of the icons on, for the whole phone: off, no launcher has them, and Android doesn't let an app
 * know of them either. Null if it doesn't let it read that.
 */
private fun androidDots(context: Context): Boolean? =
    runCatching { Settings.Secure.getInt(context.contentResolver, NOTIFICATION_BADGING, 1) != 0 }.getOrNull()

/** Android's page where the notifications are given to the [listener] of myGlass, or the one with all those that may have them. */
private fun access(context: Context, listener: ComponentName) {
    val one = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString())
    page(context, one) || page(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
}

private fun page(context: Context, page: Intent): Boolean = runCatching { context.startActivity(page.alone()) }.isSuccess

/** Where Android has its dots for the whole phone: readable by any app, but not named for them. */
private const val NOTIFICATION_BADGING = "notification_badging"

/** Android's page of the notifications, with its dots. */
private const val NOTIFICATION_SETTINGS = "android.settings.NOTIFICATION_SETTINGS"
