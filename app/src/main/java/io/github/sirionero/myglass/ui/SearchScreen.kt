package io.github.sirionero.myglass.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Sources
import io.github.sirionero.myglass.search.rememberSources
import io.github.sirionero.myglass.search.search

/** The sources that can be turned off, in the order the results have them. */
private val switches = listOf(
    Triple(Group.Sums, R.string.search_sums, R.string.search_sums_detail),
    Triple(Group.Actions, R.string.find_actions, R.string.search_actions_detail),
    Triple(Group.Chats, R.string.find_chats, R.string.search_chats_detail),
    Triple(Group.Pages, R.string.find_pages, R.string.search_pages_detail),
    Triple(Group.People, R.string.find_people, R.string.search_people_detail),
    Triple(Group.Music, R.string.find_music, R.string.search_music_detail),
    Triple(Group.Sms, R.string.find_sms, R.string.search_sms_detail),
    Triple(Group.Files, R.string.find_files, R.string.search_files_detail),
    Triple(Group.Downloads, R.string.search_downloads, R.string.search_downloads_detail),
    Triple(Group.Web, R.string.find_web, R.string.search_web_detail),
    Triple(Group.Stores, R.string.find_stores, R.string.search_stores_detail),
)

/** What the search of the apps looks for, and what it remembers. */
@Composable
fun SearchScreen(sources: Sources = rememberSources(), close: () -> Unit) {
    BackHandler(onBack = close)
    val context = LocalContext.current
    val search = context.search
    val stores by search.stores.all.collectAsStateWithLifecycle()
    val theme = LocalTheme.current
    LaunchedEffect(Unit) { search.warm() }
    Page(stringResource(R.string.search_options), close) {
        Block(stringResource(R.string.search_finds), opens = true) {
            Say(stringResource(R.string.search_finds_detail), Type.Small, theme.soft)
            Rows {
                for ((group, title, detail) in switches) {
                    if (group != switches.first().first) Hairline()
                    val finds = stringResource(detail)
                    val asks = sources.asks(group)?.let { stringResource(it) }
                    val said = when {
                        sources.refused(group) -> stringResource(R.string.search_refused)
                        asks != null -> "$finds. $asks."
                        else -> finds
                    }
                    SwitchLine(stringResource(title), said, group in sources.on) { sources.turn(group, it) }
                }
            }
        }
        if (Group.Downloads in sources.on) Block(stringResource(R.string.search_store)) {
            Chips {
                val home = search.stores.home(sources.choices.store)
                for (store in stores) if (store.pages) Chip(store.name, store.id == home?.id, choice = true) { search.choices.change { it.copy(store = store.id) } }
                Chip(stringResource(R.string.search_browser), home == null, choice = true) { search.choices.change { it.copy(store = "") } }
            }
        }
        val opened = context.myGlass.apps.opened
        val some by opened.now.collectAsStateWithLifecycle()
        Block(stringResource(R.string.find_most)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Say(stringResource(R.string.search_most_detail), Type.Small, theme.soft, Modifier.weight(1f))
                if (some.isNotEmpty()) Chip(stringResource(R.string.search_forget), false) { opened.forget() }
            }
        }
        // On a plane it says less than the rest, on the line of the page; written on the wallpaper it needs all its colour.
        if (LocalUnder.current == Under.Plane) {
            Say(stringResource(R.string.search_private), Type.Small, theme.soft)
        } else {
            Say(stringResource(R.string.search_private), Type.Small, theme.onWallpaper, Modifier.padding(horizontal = 18.dp))
        }
    }
}
