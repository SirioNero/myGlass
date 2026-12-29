package io.github.sirionero.myglass.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.events.NoCalendar
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.search.Can
import io.github.sirionero.myglass.search.CarLine
import io.github.sirionero.myglass.search.ClockApp
import io.github.sirionero.myglass.search.EngineTrouble
import io.github.sirionero.myglass.search.EventApp
import io.github.sirionero.myglass.search.Family
import io.github.sirionero.myglass.search.FamilyRow
import io.github.sirionero.myglass.search.FindRow
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.HouseLine
import io.github.sirionero.myglass.search.KEEPS
import io.github.sirionero.myglass.search.Kin
import io.github.sirionero.myglass.search.KinApp
import io.github.sirionero.myglass.search.Manner
import io.github.sirionero.myglass.search.NotLearned
import io.github.sirionero.myglass.search.NoteHouse
import io.github.sirionero.myglass.search.Notes
import io.github.sirionero.myglass.search.NotesApp
import io.github.sirionero.myglass.search.NotesSays
import io.github.sirionero.myglass.search.Outcome
import io.github.sirionero.myglass.search.Place
import io.github.sirionero.myglass.search.PlayerApp
import io.github.sirionero.myglass.search.PlayerLine
import io.github.sirionero.myglass.search.RECENT_DAYS
import io.github.sirionero.myglass.search.Search
import io.github.sirionero.myglass.search.SearchEngine
import io.github.sirionero.myglass.search.Sources
import io.github.sirionero.myglass.search.StateWords
import io.github.sirionero.myglass.search.Switched
import io.github.sirionero.myglass.search.carAnswers
import io.github.sirionero.myglass.search.carLine
import io.github.sirionero.myglass.search.choosable
import io.github.sirionero.myglass.search.copiedNotes
import io.github.sirionero.myglass.search.copiedTo
import io.github.sirionero.myglass.search.fresh
import io.github.sirionero.myglass.search.listChips
import io.github.sirionero.myglass.search.looks
import io.github.sirionero.myglass.search.manner
import io.github.sirionero.myglass.search.namesOf
import io.github.sirionero.myglass.search.noteHouse
import io.github.sirionero.myglass.search.notesSays
import io.github.sirionero.myglass.search.notesWait
import io.github.sirionero.myglass.search.opensHouse
import io.github.sirionero.myglass.search.opensItself
import io.github.sirionero.myglass.search.placeOf
import io.github.sirionero.myglass.search.playerLine
import io.github.sirionero.myglass.search.rememberSources
import io.github.sirionero.myglass.search.search
import io.github.sirionero.myglass.search.stateOf
import io.github.sirionero.myglass.search.stuck
import io.github.sirionero.myglass.search.turns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

/** The title of each source that can be turned off, and what it finds, as its switch says them. */
private val switches = mapOf(
    Group.Sums to (R.string.search_sums to R.string.search_sums_detail),
    Group.Actions to (R.string.find_actions to R.string.search_actions_detail),
    Group.Chats to (R.string.find_chats to R.string.search_chats_detail),
    Group.Pages to (R.string.find_pages to R.string.search_pages_detail),
    Group.People to (R.string.find_people to R.string.search_people_detail),
    Group.Events to (R.string.find_events to R.string.search_events_detail),
    Group.House to (R.string.find_house to R.string.search_house_detail),
    Group.Music to (R.string.find_music to R.string.search_music_detail),
    Group.Sms to (R.string.find_sms to R.string.search_sms_detail),
    Group.Notices to (R.string.find_notices to R.string.search_notices_detail),
    Group.Files to (R.string.find_files to R.string.search_files_detail),
    Group.Downloads to (R.string.search_downloads to R.string.search_downloads_detail),
    Group.Plan to (R.string.search_new_events to R.string.search_new_events_detail),
    Group.Clock to (R.string.search_clocks to R.string.search_clocks_detail),
    Group.Web to (R.string.find_web to R.string.search_web_detail),
    Group.Stores to (R.string.find_stores to R.string.search_stores_detail),
    Group.FromWeb to (R.string.search_from_web to R.string.search_from_web_detail),
)

/** What the row of a group calls each of its sources while it is closed, in the middle of a sentence. */
private val shortNames = mapOf(
    Group.Sums to R.string.search_short_sums,
    Group.Actions to R.string.search_short_actions,
    Group.Pages to R.string.search_short_pages,
    Group.People to R.string.search_short_people,
    Group.Chats to R.string.search_short_chats,
    Group.Sms to R.string.search_short_sms,
    Group.Notices to R.string.search_short_notices,
    Group.Events to R.string.search_short_events,
    Group.Plan to R.string.search_short_plan,
    Group.Clock to R.string.search_short_clock,
    Group.Music to R.string.search_short_music,
    Group.Files to R.string.search_short_files,
    Group.Downloads to R.string.search_short_downloads,
    Group.Web to R.string.search_short_web,
    Group.Stores to R.string.search_short_stores,
    Group.FromWeb to R.string.search_short_from_web,
)

/** The titles of the groups that open. */
private val rowTitles = mapOf(
    FindRow.Basics to R.string.search_finds_basics,
    FindRow.People to R.string.search_finds_people,
    FindRow.Time to R.string.search_finds_time,
    FindRow.Media to R.string.search_finds_media,
    FindRow.Web to R.string.search_finds_web,
    FindRow.Notes to R.string.search_notes,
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
 * Android's words, and where. It is there only after a no. So, under a switch, what else keeps it from finding anything: what it
 * [says], and the [button] that [open]s more.
 */
@Composable
internal fun Stuck(says: String = stringResource(R.string.search_stuck), button: String = stringResource(R.string.open), open: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(bottom = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Say(says, Detail, LocalTheme.current.soft, Modifier.weight(1f))
    Chip(button, false, onClick = open)
}

/**
 * The switches of the [groups] of a row that are there, one under the other, each with what it finds, or what keeps it from finding
 * anything: under the one that is [helped], how Android is told; under the events, where they have no calendar to read
 * ([calendarless]), [why]. The one that the page is opened [about] is in sight, but where it is opened for the field of the search
 * engine, which is under them.
 */
@Composable
private fun Switches(
    sources: Sources,
    groups: List<Group>,
    newEvents: EventApp?,
    clock: ClockApp?,
    helped: Group?,
    calendarless: Boolean,
    about: Group?,
    why: () -> Unit,
) = Rows {
    val bars = WindowInsets.navigationBars
    val density = LocalDensity.current
    val toEngine = about == Group.Web && Group.Web in sources.on
    for ((at, group) in groups.withIndex()) key(group) {
        if (at > 0) Hairline()
        val (title, detail) = switches.getValue(group)
        // Of a new event, which app opens it.
        val finds = when {
            group == Group.Plan -> newEvents?.name?.let { stringResource(detail, it) } ?: stringResource(R.string.search_new_events_detail_any)
            // Of a timer, which clock starts it; or that it opens, and is started there, where myGlass may not ask it.
            group == Group.Clock && clock != null -> stringResource(if (clock.may) detail else R.string.search_clocks_detail_opens, clock.name)
            else -> stringResource(detail)
        }
        val asks = sources.asks(group)
        val said = when {
            sources.refused(group) -> stringResource(R.string.search_refused)
            asks != null -> "$finds. $asks."
            else -> finds
        }
        val sight = remember { BringIntoViewRequester() }
        var size by remember { mutableStateOf(IntSize.Zero) }
        Column(Modifier.onSizeChanged { size = it }.bringIntoViewRequester(sight)) {
            SwitchLine(stringResource(title), said, group in sources.on) { sources.turn(group, it) }
            if (group == helped) Stuck { sources.details() }
            if (group == Group.Events && calendarless) Stuck(stringResource(R.string.events_none_title), stringResource(R.string.why), why)
        }
        if (group == about && !toEngine) LaunchedEffect(sight) {
            // It is laid out first. Over Android's bar and a little more, as the music apps: the page goes on under it.
            withFrameNanos { }
            sight.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + bars.getBottom(density) + with(density) { 12.dp.toPx() }))
        }
    }
}

/**
 * What the row of a group says of the [names] in it while it is closed: which of them are on, and which not, in the words of the page
 * ([stateOf]).
 */
@Composable
private fun saidOf(names: List<Switched>): String? = stateOf(
    names,
    StateWords(
        stringResource(R.string.search_finds_all_on),
        stringResource(R.string.search_finds_all_off),
        stringResource(R.string.search_finds_some),
        stringResource(R.string.search_finds_and),
        stringResource(R.string.search_finds_nor),
    ),
)

/**
 * The search engine written by hand ([SearchEngine]), where the row of the web looks, in the browser. What is written is kept
 * as soon as it is one, or nothing; until then the one before stays, and under the field it says what is wrong. Without one,
 * it says whether the browser has its own. Opened from the row that has nowhere to look, it is in [sight], with the keyboard.
 */
@Composable
private fun EngineBlock(search: Search, sight: Boolean, modifier: Modifier = Modifier) = Question(stringResource(R.string.search_engine), modifier) {
    val theme = LocalTheme.current
    val chosen by search.choices.now.collectAsStateWithLifecycle()
    var written by remember { mutableStateOf(TextFieldValue(chosen.engine.orEmpty())) }
    // Where search.json is read only now, what it has comes into the field, unless something was written there meanwhile.
    LaunchedEffect(search) {
        val kept = search.choices.known().engine
        if (written.text.isEmpty() && kept != null) written = TextFieldValue(kept)
    }
    val trouble = SearchEngine.trouble(written.text)
    val engine = SearchEngine.read(chosen.engine)
    val focus = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val there = remember { BringIntoViewRequester() }
    val away = LocalFocusManager.current
    Say(stringResource(R.string.search_engine_detail), Detail, theme.soft)
    val web = search.web
    val said = when {
        trouble != null -> stringResource(
            when (trouble) {
                EngineTrouble.NotAnAddress -> R.string.search_engine_not_address
                EngineTrouble.NotSafe -> R.string.search_engine_not_safe
                EngineTrouble.NoWords -> R.string.search_engine_no_words
            },
        )
        engine != null -> stringResource(R.string.search_engine_now, engine.host)
        web == null -> null
        web.asks -> stringResource(R.string.search_engine_own, web.name)
        else -> stringResource(R.string.search_engine_none, web.name)
    }
    // The field, and under it what is said of what is written there: brought in sight together.
    var size by remember { mutableStateOf(IntSize.Zero) }
    Column(Modifier.onSizeChanged { size = it }.bringIntoViewRequester(there), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NotLearned {
            Field(
                written,
                stringResource(R.string.search_engine_hint),
                Modifier.focusRequester(focus).onFocusChanged { focused = it.isFocused },
                brief = stringResource(R.string.search_engine_brief),
                keyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                actions = KeyboardActions(onDone = { away.clearFocus() }),
            ) {
                written = it
                if (SearchEngine.trouble(it.text) == null) search.choices.change { now -> now.copy(engine = it.text.trim().ifEmpty { null }) }
            }
        }
        // What is wrong in full ink, as what is to be done now; the rest as the other lines of the page.
        if (said != null) Say(said, Detail, if (trouble != null) theme.ink else theme.soft)
    }
    // With the keyboard up Compose keeps in sight the field alone, right over the keyboard: the line under it would be behind
    // the keyboard, or past the edge of the screen. Once the keyboard stops moving, and each time the line says something else,
    // both come in sight. So also once it has gone, after Done: the page moves under them as it goes, and with Android 17 it
    // left the line past the edge. Only after a hand has been in the field: opened, the page stays where it is.
    val keyboard = WindowInsets.ime
    val bars = WindowInsets.navigationBars
    val density = LocalDensity.current
    var wrote by remember { mutableStateOf(false) }
    // The page goes on under Android's bar, as in Fold: under the line there is room for what of the bar the keyboard does
    // not cover, and a little more, or the bar would be drawn over it.
    suspend fun show() {
        val room = maxOf(bars.getBottom(density) - keyboard.getBottom(density), 0) + with(density) { 12.dp.toPx() }
        there.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + room))
    }
    LaunchedEffect(focused, said) {
        if (focused) wrote = true
        if (wrote) snapshotFlow { keyboard.getBottom(density) }.collectLatest {
            delay(KEYBOARD_STILL_MS)
            show()
        }
    }
    if (sight) LaunchedEffect(Unit) {
        // It is laid out first.
        withFrameNanos { }
        show()
        focus.requestFocus()
    }
}

/**
 * The music and video apps of the phone that somebody may look for something in ([apps]), if there is one. Under the title, once for
 * all of them, what a touch on the row of one under the results sends, and to whom; then each with its switch, off until it is turned
 * on here, with a finger, and under its name only what is its own: that it was on in a copy, which brings no grant with it, or how its
 * row works ([manner]): it answers here, through myCar where a service of myCar answers for it, it opens on its own results, or it
 * can't be searched. Who has the screen read hears with each switch what that app receives, by its name. myCar first, where it is
 * there with its door ([car]): its switch says what its door says, and changes that (Family.allow); while it is off, under what it
 * brings, that it reads the web page of each service, whose rules don't allow it, as the card says before its yes.
 */
@Composable
private fun PlayersBlock(search: Search, apps: List<PlayerApp>, car: KinApp?, sight: Boolean) {
    val players = search.players
    val chosen by search.choices.now.collectAsStateWithLifecycle()
    val granted by players.granted.collectAsStateWithLifecycle()
    val refused by players.refused.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val family = remember(context) { Family.of(context) }
    val answering by family.answering.collectAsStateWithLifecycle()
    // The apps that a service of myCar answers for, while it is on.
    val viaCar = if (car?.can == Can.Added) carAnswers(answering) else emptySet()
    // Opened from the row of the results that offers them, they are in sight: as in Fold, over Android's bar and a little more.
    // The page goes on under the bar, and by itself Compose brings the bottom of the block to the bottom of the screen, with the
    // switch of the last app where the gesture of the Home begins. All of the bar also with the keyboard up, unlike the field
    // of the search engine: the touch has sent it away, and the page grows while the block comes.
    val there = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val bars = WindowInsets.navigationBars
    val density = LocalDensity.current
    if (sight && (apps.isNotEmpty() || car != null)) LaunchedEffect(there) {
        // It is laid out first.
        withFrameNanos { }
        there.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + bars.getBottom(density) + with(density) { 12.dp.toPx() }))
    }
    if (apps.isNotEmpty() || car != null) Question(stringResource(R.string.search_players), Modifier.onSizeChanged { size = it }.bringIntoViewRequester(there)) {
        Say(stringResource(R.string.search_players_detail), Detail, LocalTheme.current.soft)
        Rows {
            if (car != null) key(car.kin.app) {
                val short = stringResource(R.string.found_car_short)
                val receives = stringResource(R.string.search_car_detail, car.label)
                val on = car.can == Can.Added
                // Before its yes, how myCar does it, as the card says it over its own: read here, and heard with what myCar receives.
                val rules = if (on) null else stringResource(R.string.found_private_car, car.label)
                val heard = "${car.label}, $short. ${listOfNotNull(rules, receives).joinToString(" ")}"
                SwitchLine(car.label, short, on, heard = heard, more = rules) { family.allow(it) }
            }
            for ((at, app) in apps.withIndex()) key(app.app) {
                if (at > 0 || car != null) Hairline()
                val line = playerLine(app.app, chosen.players, granted.players)
                val own = if (line == PlayerLine.Copied) {
                    stringResource(R.string.search_player_copied)
                } else if (car != null && app.app in viaCar) {
                    when (carLine(app.playsFrom != null, line == PlayerLine.On)) {
                        CarLine.Answers -> stringResource(R.string.search_player_answers_car, car.label)
                        CarLine.PlaysOnceOn -> stringResource(R.string.search_player_answers_car_on_plays, car.label)
                        CarLine.Plays -> stringResource(R.string.search_player_answers_car_plays, car.label)
                    }
                } else {
                    when (app.manner(refused)) {
                        Manner.Answers -> stringResource(R.string.search_player_answers)
                        Manner.Opens -> stringResource(R.string.search_player_opens)
                        Manner.Refuses -> stringResource(R.string.player_refused)
                    }
                }
                val receives = stringResource(R.string.search_player_detail, app.label)
                SwitchLine(app.label, own, line == PlayerLine.On, heard = "${app.label}, ${listOfNotNull(own, receives).joinToString(". ")}") {
                    players.turn(app, it)
                }
            }
        }
    }
}

/**
 * Where notes go, as the page has it: how the [house] is for them, the [place] they go to, the lists that it has a chip for ([shown]),
 * whether a copy brought a choice ([copied]) and where they went there ([went]), the [apps] of notes, and whether the house gave its
 * lists and has none ([listless]). Where there is nowhere to choose, and nothing to say of that, there is nothing of them ([shows]):
 * one chip alone that says "Nowhere" says nothing.
 */
private class NotesNow(
    val house: NoteHouse,
    val place: Place?,
    val shown: List<Place.Listed>,
    val copied: Boolean,
    val went: String,
    val apps: List<NotesApp>,
    val listless: Boolean,
    val shows: Boolean,
)

/**
 * Where notes go, as [NotesNow] has it, for the row of the group, closed, and for its chips. The page asks the house for its lists when
 * it opens and whenever somebody comes back to it, maybe from the app of the house, where they may have just been allowed.
 */
@Composable
private fun rememberNotes(search: Search, sources: Sources): NotesNow {
    val notes = search.notes
    val chosen by search.choices.now.collectAsStateWithLifecycle()
    val granted by notes.granted.collectAsStateWithLifecycle()
    val apps by notes.apps.collectAsStateWithLifecycle()
    val lists by notes.lists.collectAsStateWithLifecycle()
    // Of what the house says, only what it says of notes: the rest changes all the time.
    val said by notes.said.collectAsStateWithLifecycle()
    val house = noteHouse(sources.house, said, lists)
    val place = placeOf(chosen, granted, apps)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // One from before notes is not asked again: an update of it is a new app, which is said hello to anyway.
    val asks = (sources.house == HouseLine.On || sources.house == HouseLine.Shut) && said != Notes.None
    LaunchedEffect(notes, lifecycle, asks) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            notes.look()
            if (asks) notes.ask()
        }
    }
    // The lists as they came, with the names the page gives them; where they did not come, the one that is chosen, as it was called.
    val came = lists?.takeIf { it.outcome == Outcome.Ok }
    val shown = remember(lists, place) {
        if (came != null) {
            came.lists.zip(namesOf(came.lists)).map { (list, called) -> Place.Listed(list, called, came.longest) }
        } else {
            listOfNotNull(place as? Place.Listed)
        }
    }
    val copied = copiedNotes(chosen.notes, granted.notes, house, apps?.map { it.app })
    val went = copiedTo(chosen.notes, apps, stringResource(R.string.search_notes_a_home_list)).orEmpty()
    val shows = choosable(apps.orEmpty().size, house) || house == NoteHouse.Update || place != null || copied
    return NotesNow(house, place, shown, copied, went, apps.orEmpty(), house == NoteHouse.Lists && came?.lists?.isEmpty() == true, shows)
}

/**
 * Where what is typed goes with a touch on the row that says so: nowhere, as at the start, a list of the house, through the app that has
 * it, or an app of notes. Only a finger here chooses: a copy brings what was chosen, and this page says so, but not what was allowed,
 * nor which list it was, whose name is of the house. Opened from the row that offers to choose, it is in [sight], as the music apps are.
 */
@Composable
private fun NotesBlock(search: Search, sources: Sources, now: NotesNow, sight: Boolean) {
    val context = LocalContext.current
    val theme = LocalTheme.current
    val notes = search.notes
    val name = search.keeper.label
    val house = now.house
    val place = now.place
    val there = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val bars = WindowInsets.navigationBars
    val density = LocalDensity.current
    if (sight) LaunchedEffect(there) {
        // It is laid out first.
        withFrameNanos { }
        there.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + bars.getBottom(density) + with(density) { 12.dp.toPx() }))
    }
    Column(Modifier.onSizeChanged { size = it }.bringIntoViewRequester(there), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Chips {
            Chip(stringResource(R.string.search_notes_nowhere), place == null, choice = true) { notes.choose(null) }
            for (list in listChips(house, now.shown, place)) key(list.list.id) {
                Chip(list.name, (place as? Place.Listed)?.list?.id == list.list.id, glyph = Glyph.Home, choice = true) { notes.choose(list) }
            }
            // Not a choice: it opens the app of the house, where the lists are allowed, and the page is here again when somebody is back.
            if (opensHouse(house, place)) Chip(stringResource(R.string.search_notes_home_list), false, glyph = Glyph.Home) {
                search.keeper.app()?.let { app -> runCatching { context.startActivity(app) }.onSuccess { sources.leaving() } }
            }
            for (app in now.apps) key(app.app) {
                Chip(app.label, (place as? Place.App)?.app?.app == app.app, choice = true) { notes.choose(Place.App(app)) }
            }
        }
        val listName = (place as? Place.Listed)?.name.orEmpty()
        for (one in notesSays(place, house, now.copied, now.listless)) {
            val said = when (one) {
                NotesSays.Copied -> stringResource(R.string.search_notes_copied, now.went)
                NotesSays.List -> stringResource(R.string.search_notes_list_detail, listName, name)
                NotesSays.ListShut -> stringResource(R.string.search_notes_shut_chosen, name, listName)
                NotesSays.ListUpdate -> stringResource(R.string.search_notes_update_chosen, name, listName)
                NotesSays.ListClosed -> stringResource(R.string.search_notes_closed_chosen, name, listName, stringResource(R.string.find_house))
                NotesSays.App -> stringResource(R.string.search_notes_app_detail, (place as? Place.App)?.app?.label.orEmpty())
                NotesSays.Nowhere -> stringResource(R.string.search_notes_nowhere_detail)
                NotesSays.NoLists -> stringResource(R.string.search_notes_no_lists)
                NotesSays.Shut -> stringResource(R.string.search_notes_shut, name)
                NotesSays.Update -> stringResource(R.string.search_notes_update, name)
            }
            Say(said, Detail, theme.soft)
        }
    }
}

/** How long the keyboard is still before what is under the field of the search engine is brought in sight. */
private const val KEYBOARD_STILL_MS = 150L

/**
 * What the search of the apps looks for, and what it remembers. What it finds is in seven rows, six groups that open on their
 * switches and the house: closed, each says which of its sources are on. With one source that it is opened [about], its group is
 * open and that one in sight; and so are the music apps, when it is opened for them ([players]).
 */
@Composable
fun SearchScreen(sources: Sources = rememberSources(), about: Group? = null, players: Boolean = false, close: () -> Unit) {
    BackHandler(onBack = close)
    val context = LocalContext.current
    val search = context.search
    val stores by search.stores.all.collectAsStateWithLifecycle()
    val newEvents by search.newEvents.app.collectAsStateWithLifecycle()
    val clocks by search.clocks.apps.collectAsStateWithLifecycle()
    val theme = LocalTheme.current
    LaunchedEffect(Unit) { search.warm() }
    // Where the events are on and Android has no calendar to read them in, it says so under their switch: counted when the page
    // opens and each time it is in front again, and never else. «Perché?» tells why over the page, in the Box that whoever shows
    // the page has it in (SearchPages, and the page of the look).
    val events = Group.Events in sources.on
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var calendarless by remember { mutableStateOf(false) }
    var why by remember { mutableStateOf(false) }
    LaunchedEffect(events, lifecycle) {
        calendarless = false
        if (events) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { calendarless = withContext(Dispatchers.IO) { search.calendar.calendars() } == 0 }
    }
    // The music and video apps, looked at when the page opens: the group of the music says which of them are on while it is closed.
    val playing = search.players
    val all by playing.all.collectAsStateWithLifecycle()
    val chosen by search.choices.now.collectAsStateWithLifecycle()
    val granted by playing.granted.collectAsStateWithLifecycle()
    val family = remember(context) { Family.of(context) }
    val kin by family.apps.collectAsStateWithLifecycle()
    LaunchedEffect(playing) { playing.look() }
    val apps = all.orEmpty()
    val car = kin.firstOrNull { it.kin == Kin.Car && it.can != Can.Older }
    val notes = rememberNotes(search, sources)
    Page(stringResource(R.string.search_options), close) {
        // The apps of the family that can answer here and are not added yet: a touch opens the card about them again.
        FamilyRow()
        HowYouSearch(sources)
        Section(stringResource(R.string.search_finds))
        Block {
            Say(stringResource(R.string.search_finds_detail), Detail, theme.soft)
            val clock = clocks.timer ?: clocks.alarm
            // Of each row, the sources that are there. Without an app that opens a new event there is nothing to turn on, as for a
            // house without its app; nor without a clock that sets a timer or an alarm. A row with none is not there.
            val there = FindRow.entries.associateWith { row ->
                row.groups.filter {
                    when (it) {
                        Group.House -> sources.house != HouseLine.Absent
                        Group.Plan -> newEvents != null
                        Group.Clock -> clock != null
                        else -> true
                    }
                }
            }
            // The same helps with all of them: it is there once, under the one that somebody is here for, or else the first.
            val helped = about?.takeIf(sources::stuck) ?: there.values.flatten().firstOrNull(sources::stuck)
            val shown = FindRow.entries.filter { if (it == FindRow.Notes) notes.shows else there.getValue(it).isNotEmpty() }
            // What waits for a finger and the closed row does not say: where notes go after a copy, or to a list that can't be written
            // in now, and a music app that was on in a copy.
            val waiting = setOfNotNull(
                FindRow.Notes.takeIf { notesWait(notes.place, notes.house, notes.copied) },
                FindRow.Media.takeIf { apps.any { playerLine(it.app, chosen.players, granted.players) == PlayerLine.Copied } },
            )
            Rows {
                for ((at, row) in shown.withIndex()) key(row) {
                    if (at > 0) Hairline()
                    val groups = there.getValue(row)
                    val opened = opensItself(row, about, players, helped, calendarless, waiting)
                    when (row) {
                        FindRow.House -> HouseSwitch(sources, search.keeper.label)
                        FindRow.Notes -> {
                            val goes = when (val place = notes.place) {
                                is Place.Listed -> place.name
                                is Place.App -> place.app.label
                                null -> stringResource(R.string.search_notes_nowhere)
                            }
                            Fold(stringResource(R.string.search_notes), under = goes, opened = opened, follows = true) {
                                NotesBlock(search, sources, notes, sight = about == Group.Jot)
                            }
                        }
                        else -> {
                            // The music and video apps by their names, before the songs and the files: myCar first, as in their block.
                            val names = if (row != FindRow.Media) {
                                emptyList()
                            } else {
                                listOfNotNull(car?.let { Switched(it.label, it.can == Can.Added, app = true) }) +
                                    apps.map { Switched(it.label, playerLine(it.app, chosen.players, granted.players) == PlayerLine.On, app = true) }
                            }
                            val state = saidOf(names + groups.map { Switched(stringResource(shortNames.getValue(it)), it in sources.on) })
                            Fold(stringResource(rowTitles.getValue(row)), under = state, opened = opened, follows = true) {
                                Switches(sources, groups, newEvents, clock, helped, calendarless, about) { why = true }
                                // Under the switches, what they have to be told: who has just turned the web on finds where to choose
                                // its engine right under them. In the results too the music apps come under all the rest.
                                if (row == FindRow.Media) PlayersBlock(search, apps, car, sight = players)
                                // The last of them has as much room under it as a switch has, as the other groups end.
                                val ends = Modifier.padding(bottom = 8.dp)
                                if (row == FindRow.Web && Group.Downloads in sources.on) Question(stringResource(R.string.search_store), if (Group.Web in sources.on) Modifier else ends) {
                                    Chips {
                                        val home = search.stores.home(sources.choices.store)
                                        for (store in stores) if (store.pages) Chip(store.name, store.id == home?.id, choice = true) { search.choices.change { it.copy(store = store.id) } }
                                        Chip(stringResource(R.string.search_browser), home == null, choice = true) { search.choices.change { it.copy(store = "") } }
                                    }
                                }
                                if (row == FindRow.Web && Group.Web in sources.on) EngineBlock(search, sight = about == Group.Web, ends)
                            }
                        }
                    }
                }
            }
        }
        Section(stringResource(R.string.search_remembers))
        KeepBlock(search)
        RecentBlock(search)
        val opened = context.myGlass.apps.opened
        val some by opened.now.collectAsStateWithLifecycle()
        // As in "Recent searches": the line all across, and "Forget" under it, on the start, only while there are some.
        Block(stringResource(R.string.find_most)) {
            Say(stringResource(R.string.search_most_detail), Detail, theme.soft)
            val forget = stringResource(R.string.search_most_forget_said)
            if (some.isNotEmpty()) Chip(stringResource(R.string.search_forget), false, Modifier.semantics { contentDescription = forget }) { opened.forget() }
        }
        // As far from the most used as a group is from the one before: one of their lines it is not. On a plane it says less than the
        // rest, on the line of the page; written on the wallpaper it needs all its colour.
        if (LocalUnder.current == Under.Plane) {
            Say(stringResource(R.string.search_private), Detail, theme.soft, Modifier.padding(top = 16.dp))
        } else {
            Say(stringResource(R.string.search_private), Detail, theme.onWallpaper, Modifier.padding(start = 18.dp, top = 16.dp, end = 18.dp))
        }
    }
    if (why) {
        BackHandler { why = false }
        NoCalendar { why = false }
    }
}

/** For how long a search alone closed without reaching anything is found again: "No" lets go of the one that is kept now. */
@Composable
private fun KeepBlock(search: Search) {
    val chosen by search.choices.now.collectAsStateWithLifecycle()
    // The first under the title of its part, which has the room over it.
    Block(stringResource(R.string.search_keep), opens = true) {
        Chips {
            for (minutes in KEEPS) Chip(keepWord(minutes), chosen.keep == minutes, choice = true) { search.choices.change { it.copy(keep = minutes) } }
        }
        Say(stringResource(R.string.search_keep_detail), Detail, LocalTheme.current.soft)
    }
}

/**
 * For how long the words that reached something stay under the apps opened more: "No" forgets those there are, as "Remove all" does,
 * which is called as in the menu of one of them; who has the page read hears of which it is.
 */
@Composable
private fun RecentBlock(search: Search) {
    val chosen by search.choices.now.collectAsStateWithLifecycle()
    val all by search.recents.all.collectAsStateWithLifecycle()
    val some = remember(all, chosen.recent) { all.fresh(search.recents.now(), chosen.recent).isNotEmpty() }
    Block(stringResource(R.string.find_recent)) {
        Chips {
            for (days in RECENT_DAYS) Chip(daysWord(days), chosen.recent == days, choice = true) { search.choices.change { it.copy(recent = days) } }
        }
        Say(stringResource(R.string.search_recent_detail), Detail, LocalTheme.current.soft)
        val removed = stringResource(R.string.search_recent_remove_all_said)
        if (some) Chip(stringResource(R.string.find_recent_remove_all), false, Modifier.semantics { contentDescription = removed }) { search.recents.forget() }
    }
}

/** So many minutes, or hours where they are whole ones; none is "No". */
@Composable
private fun keepWord(minutes: Int): String = when {
    minutes <= 0 -> stringResource(R.string.search_none)
    minutes % 60 == 0 -> pluralStringResource(R.plurals.search_hours, minutes / 60, minutes / 60)
    else -> pluralStringResource(R.plurals.search_minutes, minutes, minutes)
}

/** So many days, or weeks, or months of 30 days, where they are whole ones; none is "No". */
@Composable
private fun daysWord(days: Int): String = when {
    days <= 0 -> stringResource(R.string.search_none)
    days % 30 == 0 -> pluralStringResource(R.plurals.search_months, days / 30, days / 30)
    days % 7 == 0 -> pluralStringResource(R.plurals.search_weeks, days / 7, days / 7)
    else -> pluralStringResource(R.plurals.search_days, days, days)
}
