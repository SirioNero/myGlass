package io.github.sirionero.myglass.search

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.lampOf
import io.github.sirionero.myglass.ui.onLampOf
import kotlinx.coroutines.delay

/** Where the words of a row begin, and the bars and the tiles: a little before, so that their buttons are under the marks. */
private val BOARD_TEXT = 16.dp
private val BOARD_SIDE = 8.dp

/** How long the bar of the room says how something ended, when that was not what was asked. */
private const val ENDED_SAID = 4_000L

/** How much of the ink the fill of the music has while it waits: it is how loud it is, and not on. */
private const val PAUSED_FILL = 0.24f

/** The colour of a light that is on, in a theme, and the colour of what is written on that. */
@Immutable
internal class LampColours(val lamp: Color, val onLamp: Color)

/** That of the theme, as long as the theme does not say its own (ui/Lamp.kt): over the glass, which is about as [GlassTheme.floating]. */
@Composable
internal fun rememberLamp(): LampColours {
    val theme = LocalTheme.current
    return remember(theme.look) {
        val ink = theme.ink.toArgb()
        val pane = theme.look.floating
        val lamp = lampOf(null, theme.palette.map { it.toArgb() }, theme.accent.toArgb(), ink, pane)
        LampColours(Color(lamp), Color(onLampOf(lamp, ink, pane)))
    }
}

/** [what], from when it comes for [ms], and then nothing until it is another. */
@Composable
internal fun <T : Any> forAWhile(what: T?, ms: Long): T? {
    var gone by remember { mutableStateOf<T?>(null) }
    LaunchedEffect(what) {
        if (what == null) return@LaunchedEffect
        delay(ms)
        gone = what
    }
    return what.takeIf { it != gone }
}

/** Whether how an action ended is worth saying: not when it is done, as then the thing says so itself. */
private val Outcome.toSay: Boolean get() = this != Outcome.Done && this != Outcome.Ok

/** The things of the house that a row shows, by their ids: those of all its rooms, for a board; the person, for somebody who lives there. */
internal val Found.houseIds: List<String>
    get() = when (this) {
        is Found.Board -> rooms.flatMap { room -> room.things.map { it.id } }
        is Found.Somebody -> listOf(thing.id)
        else -> listOf(id)
    }

/**
 * The room that is looked for, as a little board of it: its name and what it says of itself, the bar of its lights, the bar
 * of its music, and a tile for each other thing in it. Under it, the other rooms that were found, as rows: a touch on one brings
 * the board there. All of it is as the house has it now, over what was found ([rooms], the best first); it never is the row of
 * "Go", which opens the room in its source, if that shows it.
 *
 * It comes as the rows that are not there at once do, fading in, and nothing in it slides. What [typed] says which rows these
 * are, and [sight] is told where its things are, so that the house is asked how they are while they are seen.
 */
@Composable
internal fun RoomBoard(searching: Searching, rooms: List<HouseRoom>, typed: String, sight: InSight, modifier: Modifier = Modifier) {
    val search = searching.search
    val house = search.house
    val now by house.now.collectAsStateWithLifecycle()
    val theme = LocalTheme.current
    val source = search.keeper.label
    val numbers = search.numbers
    val words = LocalContext.current.resources
    val text = { id: Int -> words.getString(id) }
    val plural = { id: Int, count: Int -> words.getQuantityString(id, count) }
    val narrow = narrowHouse()
    var chosen by remember(rooms.map { it.id }) { mutableStateOf(rooms.first().id) }
    val found = rooms.firstOrNull { it.id == chosen } ?: rooms.first()
    // As it is now: the things that were found in it, as the house has them, in the order in which they are seen.
    val room = remember(found, now) { roomsOf(found.things.map { now.thing(it.id) ?: it }).firstOrNull { it.id == found.id } ?: found }
    val ids = room.things.map { it.id }
    DisposableEffect(sight, ids) { onDispose { ids.forEach(sight::gone) } }
    val arrives = remember(found.id) { Animatable(0f) }
    LaunchedEffect(arrives) { arrives.animateTo(1f, tween(Motion.STAND)) }
    val lamp = rememberLamp()
    val says = room.says.words(numbers, text, plural)
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = arrives.value }
            .onGloballyPositioned { at -> ids.forEach { sight.lies(it, at.boundsInWindow()) } },
    ) {
        Column(
            Modifier
                .padding(start = BOARD_TEXT, end = BOARD_TEXT, top = 8.dp)
                .semantics(mergeDescendants = true) {
                    heading()
                    contentDescription = (listOf(room.name) + says).joinToString(", ")
                },
        ) {
            Say(room.name, Type.Section, lines = 2, modifier = Modifier.clearAndSetSemantics { })
            if (says.isNotEmpty()) Say(says.joinToString(BETWEEN), Type.Small, theme.soft, Modifier.clearAndSetSemantics { }, lines = 2)
        }
        Column(Modifier.padding(horizontal = BOARD_SIDE)) {
            val lights = room.bar
            if (lights.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                val bar = lightsNow(lights, now, source, numbers, text, plural)
                HouseCapsule(
                    bar, lamp.lamp, lamp.onLamp,
                    stringResource(if (bar.lit) R.string.house_lights_turn_off else R.string.house_lights_turn_on, room.name),
                    stringResource(R.string.house_brightness), numbers::percent, sight.calm, typed,
                    run = { house.touchLights(room.id, it) },
                    set = { level ->
                        house.touchLights(room.id, Verb.Level, level)
                        lights.any { it.id in house.now.value.levels }
                    },
                    narrow = narrow,
                ) { MarkIcon(Mark.Lamp, it) }
            }
            val player = room.player
            if (player != null) {
                Spacer(Modifier.height(8.dp))
                MusicCapsule(
                    player, now, typed, sight.calm, narrow, source, numbers, text,
                    run = { house.touch(player.id, ThingKind.Media, it) },
                    set = { level ->
                        house.touch(player.id, ThingKind.Media, Verb.Level, level)
                        player.id in house.now.value.levels
                    },
                )
            }
            // Of a room with lights that can't be commanded each is a tile.
            val tiles = if (lights.isEmpty()) room.things.filter { it.id != player?.id } else room.tiles
            if (tiles.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                HouseTiles(
                    tiles.map { key(it.id) { TileNow(it, now.doing[it.id], forAWhile(now.after[it.id]?.takeIf { (how, _) -> how.toSay }, ENDED_SAID)?.first) } },
                    narrow, sight.calm, typed, source,
                    state = { one ->
                        when {
                            one.doing != null -> text(one.doing.doing)
                            one.after != null -> text(one.after.word).format(source)
                            else -> one.thing.states(numbers, text).joinToString(BETWEEN).ifEmpty { text(one.thing.kind.title) }
                        }
                    },
                    run = { thing, verb -> house.touch(thing.id, thing.kind, verb) },
                    open = { thing -> search.keeper.open(thing.id)?.let(searching::start) },
                ) { thing ->
                    val run = { verb: Verb -> house.touch(thing.id, thing.kind, verb) }
                    val set = { level: Int ->
                        house.touch(thing.id, thing.kind, Verb.Level, level)
                        thing.id in house.now.value.levels
                    }
                    if (thing.kind == ThingKind.Media) {
                        MusicCapsule(thing, now, typed, sight.calm, narrow, source, numbers, text, alone = true, run = run, set = set)
                    } else {
                        val bar = lightsNow(listOf(thing), now, source, numbers, text, plural, alone = true)
                        HouseCapsule(
                            bar, lamp.lamp, lamp.onLamp,
                            stringResource(R.string.house_button, stringResource((bar.verb ?: Verb.On).word), thing.title),
                            stringResource(R.string.house_brightness), numbers::percent, sight.calm, typed, run, set,
                            narrow = narrow,
                        ) { MarkIcon(Mark.Lamp, it) }
                    }
                }
            }
        }
        val others = rooms.filter { it.id != found.id }
        if (others.isNotEmpty()) Spacer(Modifier.height(8.dp))
        for (other in others) {
            val live = roomsOf(other.things.map { now.thing(it.id) ?: it }).firstOrNull { it.id == other.id } ?: other
            RoomRow(live.name, live.says.words(numbers, text, plural, short = true).joinToString(BETWEEN)) { chosen = other.id }
        }
    }
}

/**
 * The bar of these [lights], as they are now, or as they were asked to be while that is being done: the lights of a room, or one
 * light [alone]. What is being done, and for a while how it ended, if that is not what was asked, is what it says under its title.
 */
@Composable
private fun lightsNow(lights: List<Thing>, now: Housed, source: String, numbers: Numbers, text: (Int) -> String, plural: (Int, Int) -> String, alone: Boolean = false): BarNow {
    val bar = LightsBar(lights)
    val ids = lights.map { it.id }
    val doing = ids.firstNotNullOfOrNull { now.doing[it] }
    val asked = ids.firstNotNullOfOrNull { now.levels[it] }
    val after = forAWhile(ids.mapNotNull { now.after[it] }.filter { (how, _) -> how.toSay }.maxByOrNull { it.second }, ENDED_SAID)
    val says = bar.says(numbers, text, plural)
    val on = asked?.let { it > LEVEL_RANGE.first } ?: (bar.on > 0)
    // Of one light alone, what its source says that a touch does, as for its tile; of a room, all off while one is on.
    val verb = if (alone) lights.single().verb?.takeIf { it in ThingKind.Light.verbs } else bar.verb
    return BarNow(
        title = says.title,
        detail = when {
            doing != null -> text(doing.doing)
            after != null -> text(after.first.word).format(source)
            else -> says.detail
        },
        level = if (bar.dims) asked ?: bar.level else null,
        says = bar.dims && on && bar.reached,
        filled = asked?.let { it / LEVEL_RANGE.last.toFloat() } ?: bar.filled,
        verb = verb.takeIf { bar.reached },
        waits = doing != null,
        reached = bar.reached,
        lit = on,
    )
}

/**
 * The bar of the music of a room, for its [player]: or of one player [alone], that has its name for a title. Its button plays and
 * pauses, its fill is how loud it is: of the accent while it plays, of the ink while it waits.
 */
@Composable
private fun MusicCapsule(
    player: Thing,
    now: Housed,
    typed: String,
    calm: Calm,
    narrow: Boolean,
    source: String,
    numbers: Numbers,
    text: (Int) -> String,
    alone: Boolean = false,
    run: (Verb) -> Unit,
    set: (Int) -> Boolean,
) {
    val theme = LocalTheme.current
    val music = MusicBar(player)
    val says = music.says(numbers, text)
    val doing = now.doing[player.id]
    val asked = now.levels[player.id]
    val after = forAWhile(now.after[player.id]?.takeIf { (how, _) -> how.toSay }, ENDED_SAID)
    val reached = player.how != How.Unavailable
    val level = asked ?: player.level
    val verb = player.verb?.takeIf { reached && it in ThingKind.Media.verbs && it != Verb.Level }
    val bar = BarNow(
        title = if (alone) player.title else says.title,
        detail = when {
            doing != null -> text(doing.doing)
            after != null -> text(after.first.word).format(source)
            else -> says.detail
        },
        level = level,
        says = level != null && reached,
        filled = (level ?: LEVEL_RANGE.first) / LEVEL_RANGE.last.toFloat(),
        verb = verb,
        waits = doing != null,
        reached = reached,
        lit = music.playing,
    )
    HouseCapsule(
        bar,
        if (music.playing) theme.accent else theme.ink.copy(alpha = PAUSED_FILL),
        if (music.playing) theme.onAccent else theme.ink,
        stringResource(R.string.house_button, stringResource((verb ?: Verb.Play).word), player.title),
        stringResource(R.string.house_volume), numbers::percent, calm, typed,
        run, set,
        narrow = narrow,
    ) { SignIcon(if (verb == Verb.Pause) HouseSign.Pause else HouseSign.Play, it) }
}

/** Another room that was found: its name, what it has, and a touch brings the board there. */
@Composable
private fun RoomRow(name: String, says: String, choose: () -> Unit) {
    val theme = LocalTheme.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (pressed) theme.ink.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(ROUND - EDGE))
            .clickable(source, indication = null, onClick = choose)
            .heightIn(min = 58.dp)
            .padding(horizontal = BOARD_TEXT, vertical = 8.dp),
        Arrangement.spacedBy(12.dp),
        Alignment.CenterVertically,
    ) {
        MarkTile(Mark.House)
        Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
            Say(name, Type.Body, lines = 2)
            if (says.isNotEmpty()) Say(says, Type.Small, theme.soft, lines = 1)
        }
    }
}
