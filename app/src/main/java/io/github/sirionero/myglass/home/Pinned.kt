package io.github.sirionero.myglass.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.myGlass

/**
 * Every icon the Home can show, by its key: the [apps] of the phone, and what they asked to have there, a site or a
 * contact, which is an icon among theirs in a tile, in the dock and in a folder. Who draws the Home looks an icon up here
 * and doesn't tell the two apart.
 */
@Composable
fun iconsByKey(apps: List<AppEntry>): Map<String, AppEntry> {
    val pins by LocalContext.current.myGlass.apps.pins.entries.collectAsState()
    return remember(apps, pins) { if (pins.isEmpty()) apps.associateBy { it.key } else apps.associateBy { it.key } + pins }
}

/**
 * What a screen reader says of an icon of the Home, and of the list. Of a shortcut also the app it is from, which for the eyes is the
 * small icon at its corner: a site and an app can have the same name. Of an app of another profile, as the work one, that profile,
 * whose sign is on its icon: see [AppEntry.spoken].
 */
val AppEntry.said: String get() = pin?.from?.takeIf { it.isNotEmpty() && it != label }?.let { "$label, $it" } ?: spoken
