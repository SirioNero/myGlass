package io.github.sirionero.myglass.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.HouseLine
import io.github.sirionero.myglass.search.Sources
import io.github.sirionero.myglass.search.looks
import io.github.sirionero.myglass.search.rememberSources
import io.github.sirionero.myglass.search.search
import io.github.sirionero.myglass.search.stuck
import io.github.sirionero.myglass.search.turns

/** The sources that can be turned off, in the order the results have them. */
private val switches = listOf(
    Triple(Group.Sums, R.string.search_sums, R.string.search_sums_detail),
    Triple(Group.Actions, R.string.find_actions, R.string.search_actions_detail),
    Triple(Group.Chats, R.string.find_chats, R.string.search_chats_detail),
    Triple(Group.Pages, R.string.find_pages, R.string.search_pages_detail),
    Triple(Group.People, R.string.find_people, R.string.search_people_detail),
    Triple(Group.House, R.string.find_house, R.string.search_house_detail),
    Triple(Group.Music, R.string.find_music, R.string.search_music_detail),
    Triple(Group.Sms, R.string.find_sms, R.string.search_sms_detail),
    Triple(Group.Notices, R.string.find_notices, R.string.search_notices_detail),
    Triple(Group.Files, R.string.find_files, R.string.search_files_detail),
    Triple(Group.Downloads, R.string.search_downloads, R.string.search_downloads_detail),
    Triple(Group.Web, R.string.find_web, R.string.search_web_detail),
    Triple(Group.Stores, R.string.find_stores, R.string.search_stores_detail),
    Triple(Group.FromWeb, R.string.search_from_web, R.string.search_from_web_detail),
)

/**
 * The house, which is another app's to give: [name] is what that is called. While there is something that keeps it from giving
 * anything the line says that, and there is a switch only where one does something: where it is on, at least that of turning it
 * off.
 */
@Composable
private fun HouseSwitch(sources: Sources, name: String) {
    val house = sources.house
    val said = when (house) {
        HouseLine.Copied -> stringResource(R.string.search_house_copied)
        HouseLine.Shut -> stringResource(R.string.search_house_shut, name)
        HouseLine.Silent -> stringResource(R.string.house_silent, name)
        HouseLine.UpdateIt -> stringResource(R.string.search_house_update, name)
        HouseLine.Outdated -> stringResource(R.string.search_house_update_on, name)
        HouseLine.UpdateMe -> stringResource(R.string.search_house_update_on, "myGlass")
        HouseLine.Refuses -> stringResource(R.string.search_house_refuses, name)
        HouseLine.Absent, HouseLine.Free, HouseLine.On -> {
            val finds = stringResource(R.string.search_house_detail, name)
            sources.asks(Group.House)?.let { "$finds. $it." } ?: finds
        }
    }
    if (house.turns || house.stuck) {
        SwitchLine(stringResource(R.string.find_house), said, house.looks || house.stuck) { sources.turn(Group.House, it) }
    } else {
        Box(Modifier.fillMaxWidth().defaultMinSize(minHeight = RowHeight).padding(vertical = 8.dp), Alignment.CenterStart) { Say(said, colour = LocalTheme.current.soft) }
    }
}

/**
 * Of what Android guards and has not allowed: the reason is not known, but one of them can be told how to be got rid of, in
 * Android's words, and where. It is there only after a no.
 */
@Composable
private fun Stuck(sources: Sources) = Row(
    Modifier.fillMaxWidth().padding(bottom = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Say(stringResource(R.string.search_stuck), Type.Small, LocalTheme.current.soft, Modifier.weight(1f))
    Chip(stringResource(R.string.open), false) { sources.details() }
}

/** What the search of the apps looks for, and what it remembers. With one source that it is opened [about], that one is in sight. */
@Composable
fun SearchScreen(sources: Sources = rememberSources(), about: Group? = null, close: () -> Unit) {
    BackHandler(onBack = close)
    val context = LocalContext.current
    val search = context.search
    val stores by search.stores.all.collectAsStateWithLifecycle()
    val theme = LocalTheme.current
    LaunchedEffect(Unit) { search.warm() }
    Page(stringResource(R.string.search_options), close) {
        Block(stringResource(R.string.search_finds), opens = true) {
            Say(stringResource(R.string.search_finds_detail), Type.Small, theme.soft)
            // The same helps with all of them: it is there once, under the one that somebody is here for, or else the first.
            val helped = about?.takeIf(sources::stuck) ?: switches.firstOrNull { sources.stuck(it.first) }?.first
            Rows {
                for ((group, title, detail) in switches) {
                    if (group == Group.House && sources.house == HouseLine.Absent) continue
                    if (group != switches.first().first) Hairline()
                    if (group == Group.House) {
                        HouseSwitch(sources, search.keeper.label)
                        continue
                    }
                    val finds = stringResource(detail)
                    val asks = sources.asks(group)
                    val said = when {
                        sources.refused(group) -> stringResource(R.string.search_refused)
                        asks != null -> "$finds. $asks."
                        else -> finds
                    }
                    val sight = remember { BringIntoViewRequester() }
                    Column(Modifier.bringIntoViewRequester(sight)) {
                        SwitchLine(stringResource(title), said, group in sources.on) { sources.turn(group, it) }
                        if (group == helped) Stuck(sources)
                    }
                    if (group == about) LaunchedEffect(sight) {
                        // It is laid out first.
                        withFrameNanos { }
                        sight.bringIntoView()
                    }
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
