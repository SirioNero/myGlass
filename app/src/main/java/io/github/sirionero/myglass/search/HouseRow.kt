package io.github.sirionero.myglass.search

import android.os.SystemClock
import android.text.format.DateUtils
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.ui.ButtonHeight
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.finger
import kotlinx.coroutines.delay
import java.math.BigDecimal

/** From this age on who sees a state has to know of when it is: what is brought up to date every half a minute is of now. */
private const val AGED = 60_000L

/** How the word on a button is written, and how far it is from the ends. */
private val WORD = Type.Body.copy(fontWeight = FontWeight.SemiBold)
private val WORD_SIDE = 14.dp

/** How much of its ink a button has while what it says is being done. */
private const val WAITS = 0.4f

/** What moves less than this has not moved under the finger. */
private val SLIGHT = 4.dp

/** On a screen less wide than this, for letters as large as they are by themselves, a button beside a name leaves too little room for it. */
private val NARROW = 300.dp

/** Whether the screen is too narrow, for the letters as large as they are, to have a button beside a name, or two tiles side by side. */
@Composable
internal fun narrowHouse(): Boolean {
    val density = LocalDensity.current
    return LocalWindowInfo.current.containerSize.width < with(density) { NARROW.toPx() } * density.fontScale
}

/** Where the rows of the house are, by their things: written each time they are laid out, and read once in a while by who keeps them up to date. */
internal class InSight {
    private val rows = HashMap<String, Rect>()

    /** What there is around all of them. */
    val calm = Calm()

    fun lies(id: String, at: Rect) {
        rows[id] = at
    }

    fun gone(id: String) {
        rows -= id
    }

    /** Those of which there is something to see on the pane that ends where [extent] says. */
    fun within(extent: Extent): List<String> = rows.filterValues { it.bottom > maxOf(it.top, extent.top.toFloat()) && it.top < extent.end }.keys.toList()
}

/**
 * Says to the rows in [sight] what there is around them, as long as they are there: where the search is, whether something is
 * over it, and the keyboard.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Around(searching: Searching, sight: InSight) {
    // One that floats over the rows takes no room from them, and has no height.
    val keyboard = WindowInsets.isImeVisible
    LaunchedEffect(searching, sight, keyboard) {
        snapshotFlow { searching.around }.collect { around -> sight.calm.sees(around?.let { keyboard to it }, SystemClock.uptimeMillis()) }
    }
}

/**
 * A thing of the house: what it is, where it is and how, and the button for what can be done with it from here. All of that is
 * as its app has it now, wherever the row is. The thing may be gone from there meanwhile: then it stays as it was found, until
 * another letter, but there is nothing to do with it. Where the words asked a verb, «accendi la luce», the button that says it is in
 * the accent on one row alone ([accent]): the first that says it, for as long as it says it.
 */
@Composable
internal fun HouseRow(searching: Searching, one: Found.OfHouse, best: Boolean, typed: String, sight: InSight, accent: Accent? = null) {
    val house = searching.search.house
    val now by house.now.collectAsStateWithLifecycle()
    val source = searching.search.keeper.label
    val known = now.thing(one.id)
    val thing = known ?: one.thing
    val doing = now.doing[one.id]
    val after = now.after[one.id]?.first
    val words = LocalContext.current.resources
    val line = now.line(thing, source, searching.search.numbers) { words.getString(it) }
    val narrow = narrowHouse()
    // Only what comes of a touch is read aloud by itself, and not every state that changes somewhere in the house.
    var touched by remember(one.id) { mutableStateOf(false) }
    DisposableEffect(sight, one.id) { onDispose { sight.gone(one.id) } }
    // A level that is on its way is a bar's: meanwhile the button is the one that the thing has, and waits.
    fun says(id: String): Verb? = now.doing[id]?.takeIf { it != Verb.Level } ?: now.thing(id)?.verb
    val marked = accent != null && accent.of(accent.rows, ::says) == one.id
    if (marked) SideEffect { accent?.drawn(one.id) }
    // The touches of the button are counted here, as what is under the name says with it that one more is wanted (ASKS): beside
    // Spegni in the accent, Conferma in the same accent would be only another word. There it is in the place of how the thing is,
    // and the line keeps the room of both. Where it does not say where the thing is, just after a touch it may be of two lines, or it
    // may say nothing: then none comes for it. A button that goes, as the thing is not available for a while, and comes back is
    // another one: what it asked goes with it, and the row says how the thing is; back, it has come, and the touch that comes at
    // once is for what was there before (Press).
    val verb = doing?.takeIf { it != Verb.Level } ?: known?.verb
    val press = remember(typed, sight.calm, verb != null) { Press(sight.calm) }
    val asking = remember(press) { mutableStateOf(false) }
    val again = stringResource(R.string.house_again).takeIf { thing.kind.twice && (line.where != null || after == null && line.rest.isNotEmpty()) }
    val (how, other) = if (again != null && asking.value) again to line.rest else line.rest to again
    val act: @Composable (Modifier) -> Unit = { modifier ->
        if (verb != null) Act(verb, thing.kind, thing.title, line.toString().takeIf { !touched }, waits = doing != null, press, asking, modifier, marked) {
            touched = true
            searching.touch(one.id, thing.kind, it)
        }
    }
    Touched(
        searching, one, best, thing.title, how,
        stringResource(if (after == Outcome.Refused) R.string.find_opens else R.string.find_open_in, source),
        modifier = Modifier.onGloballyPositioned { sight.lies(one.id, it.boundsInWindow()) },
        opens = thing.opens || after == Outcome.Refused,
        spoken = touched,
        lines = if (after == null) 1 else 2,
        where = line.where,
        also = other,
        under = { if (narrow) act(Modifier.padding(top = 8.dp)) },
        trailing = { if (!narrow) act(Modifier) },
    ) { MarkTile(thing.kind.mark, best) }
}

/**
 * On one line [where] a thing is, and [how]. If there is no room for both the place is cut short: how the thing is has to be
 * seen beside the button that changes it. But a third of the line is always for the place, as some say a lot of themselves: a
 * player, what it plays. Where the button is under them ([narrowHouse]) there is room for another line: there, rather than cut
 * either, the place is on one and how the thing is on the next. Where something else is said for a while in the place of how it
 * is, [also] is the other of the two: the lines are as many with either, and nothing under them moves when one comes or goes.
 */
@Composable
internal fun WhereAndHow(where: String, how: String, colour: Color, also: String? = null) {
    val under = narrowHouse()
    Layout(
        {
            Say(where, Type.Small, colour, lines = 1)
            Say(BETWEEN + how, Type.Small, colour, lines = 1)
            if (under) Say(how, Type.Small, colour, lines = 1)
            // Only measured.
            if (under && also != null) Say(BETWEEN + also, Type.Small, colour, lines = 1)
        },
        Modifier.clearAndSetSemantics { text = AnnotatedString(where + BETWEEN + how) },
    ) { parts, all ->
        val (one, other) = parts
        val room = all.copy(minWidth = 0, minHeight = 0)
        val widest = maxOf(other.maxIntrinsicWidth(room.maxHeight), parts.getOrNull(3)?.maxIntrinsicWidth(room.maxHeight) ?: 0)
        if (under && !oneLine(listOf(one.maxIntrinsicWidth(room.maxHeight), widest), room.maxWidth)) {
            val start = one.measure(room)
            val end = parts[2].measure(room)
            return@Layout layout(maxOf(start.width, end.width), start.height + end.height) {
                start.placeRelative(0, 0)
                end.placeRelative(0, start.height)
            }
        }
        val least = minOf(one.maxIntrinsicWidth(room.maxHeight), room.maxWidth / 3)
        val end = other.measure(room.offset(-least))
        val start = one.measure(room.offset(-end.width))
        layout(start.width + end.width, maxOf(start.height, end.height)) {
            start.placeRelative(0, 0)
            end.placeRelative(start.width, 0)
        }
    }
}

/**
 * What is said in [parts], with [BETWEEN] between two of them: on one line where they are all there, and otherwise one under the
 * other, each whole if it can be, and no line ending with a dot. Who has the screen read is told it by what it is in.
 */
@Composable
internal fun Parts(parts: List<String>, colour: Color, modifier: Modifier = Modifier) = Layout(
    {
        Say(parts.joinToString(BETWEEN), Type.Small, colour, lines = 1)
        for (part in parts) Say(part, Type.Small, colour, lines = 1)
    },
    modifier.clearAndSetSemantics { },
) { all, constraints ->
    val room = constraints.copy(minWidth = 0, minHeight = 0)
    val joined = all.first()
    if (oneLine(listOf(joined.maxIntrinsicWidth(room.maxHeight)), room.maxWidth)) {
        val line = joined.measure(room)
        return@Layout layout(line.width, line.height) { line.placeRelative(0, 0) }
    }
    val lines = all.drop(1).map { it.measure(room) }
    layout(lines.maxOf { it.width }, lines.sumOf { it.height }) {
        var top = 0
        for (line in lines) {
            line.placeRelative(0, top)
            top += line.height
        }
    }
}

/**
 * The button of a thing, with the word of the [verb]. A touch counts, or not, by the rules of the [press] of its row, which is told
 * all that changes: the word and the place; it is another for other letters, as the rows for them are other rows. Whether it
 * [asks][asking] for one more touch is the row's too, which says it under the name. While the thing [waits] for something to be
 * done nothing else can be asked of it.
 *
 * The fingers are read here one by one, as it matters when each of them came down; who has the screen read, or uses a
 * keyboard, has no finger, and comes the other way. Who only hears the word has to be told when it is another by the time of
 * the touch: what is [under] the name, where the thing is and how, belongs to what is read of the button, and is read again
 * when it changes there. Null if the row itself says what changes.
 */
@Composable
private fun Act(verb: Verb, kind: ThingKind, title: String, under: String?, waits: Boolean, press: Press, asking: MutableState<Boolean>, modifier: Modifier, marked: Boolean, run: (Verb) -> Unit) {
    val theme = LocalTheme.current
    var asks by asking
    var held by remember(press) { mutableStateOf(false) }
    SideEffect {
        press.says(verb.takeIf { !waits }, kind.twice, SystemClock.uptimeMillis())
        asks = press.asks
    }
    LaunchedEffect(press, asks) {
        if (!asks) return@LaunchedEffect
        // A little after the last touch that would still count.
        delay(ASKS + 50)
        press.rest(SystemClock.uptimeMillis())
        asks = press.asks
    }
    val does by rememberUpdatedState { done: Does ->
        asks = press.asks
        if (done is Does.Runs) run(done.verb)
    }
    val confirm = stringResource(R.string.house_confirm)
    val word = if (asks) confirm else stringResource(verb.word)
    // As wide as the widest of the words it may have: it does not grow or shrink under the finger, nor does what is beside it.
    val all = kind.verbs.map { stringResource(it.word) } + listOfNotNull(confirm.takeIf { kind.twice })
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val wide = remember(measurer, density, all) { with(density) { all.maxOf { measurer.measure(it, WORD, softWrap = false, maxLines = 1).size.width }.toDp() } }
    // What is confirmed is written there no more: who can't see the row is told all the same.
    val says = stringResource(R.string.house_button, stringResource(verb.word), title).let { if (asks) stringResource(R.string.house_button, confirm, it) else it }
    val slight = with(density) { SLIGHT.toPx() }
    val scale by animateFloatAsState(if (held) 0.94f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "act")
    Box(
        modifier
            .onGloballyPositioned { press.lies(it.positionInWindow().y, slight, SystemClock.uptimeMillis()) }
            .finger(
                Modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .semantics {
                        contentDescription = says
                        if (under != null) stateDescription = under
                        if (asks) liveRegion = LiveRegionMode.Polite
                    }
                    .clickable(remember { MutableInteractionSource() }, indication = null, enabled = !waits, role = Role.Button) { does(press.click(SystemClock.uptimeMillis())) }
                    .pointerInput(press) {
                        awaitEachGesture {
                            // Taken here, no other is told of this finger: neither the row, nor what is for who has none.
                            val down = awaitFirstDown().also { it.consume() }
                            press.down(down.uptimeMillis)
                            held = true
                            try {
                                // One that goes somewhere is no touch, also along the button, where no list takes it away.
                                val up = waitForUpOrCancellation()
                                if (up == null || (up.position - down.position).getDistance() > viewConfiguration.touchSlop) press.lost() else does(press.up(up.uptimeMillis))
                                up?.consume()
                            } finally {
                                held = false
                            }
                        }
                    },
            )
            .size(wide + WORD_SIDE * 2, ButtonHeight)
            .clip(CircleShape)
            .background(if (asks || marked) theme.own.accent else theme.hint),
        Alignment.Center,
    ) {
        // The name of the button has this word too: who has the screen read would hear it twice.
        val ink = if (asks || marked) theme.own.onAccent else theme.ink
        Say(word, WORD, if (waits) ink.copy(alpha = WAITS) else ink, Modifier.clearAndSetSemantics { }, lines = 1)
    }
}

/**
 * What is over the things of the house with these [ids]. When they are not of now, it says at the other end of its line since
 * when they are so, and why, if that is known: there nothing has to move for it. And under it how many were looked through,
 * where the house has more than that.
 */
@Composable
internal fun HouseHeading(searching: Searching, ids: List<String>, modifier: Modifier) {
    val search = searching.search
    val now by search.house.now.collectAsStateWithLifecycle()
    val soft = LocalTheme.current.soft
    val context = LocalContext.current
    val at = ids.mapNotNull(now::thing).filter { it.says && it.at > 0 }.minOfOrNull { it.at }
    val why = now.stale ?: Outcome.Silent.takeIf { now.said == Said.Silent }
    val old = at?.takeIf { why != null || System.currentTimeMillis() - it > AGED }?.let {
        val today = DateUtils.isToday(it)
        val time = DateUtils.formatDateTime(context, it, if (today) DateUtils.FORMAT_SHOW_TIME else DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_ABBREV_ALL)
        stringResource(if (today) R.string.house_at else R.string.house_on_day, time)
    }
    val note = listOfNotNull(old, why?.why?.let { stringResource(it, search.keeper.label) }).joinToString(BETWEEN)
    val there = now.things?.by?.size ?: 0
    Column(modifier.fillMaxWidth()) {
        Row {
            Say(stringResource(R.string.find_house), Type.Small.copy(fontWeight = FontWeight.Medium), soft, Modifier.semantics { heading() }, lines = 1)
            if (note.isNotEmpty()) Say(note, Type.Small, soft, Modifier.weight(1f).padding(start = 10.dp), lines = 2, align = TextAlign.End)
        }
        if (there in 1 until now.count) {
            fun Int.written() = search.numbers.write(BigDecimal(this))
            Say(stringResource(R.string.house_some, there.written(), now.count.written()), Type.Small, soft)
        }
    }
}

/** The mark of it: few of them, and of the text's colour as all the marks of the search. How a thing is a word says. */
internal val ThingKind.mark: Mark
    get() = when (this) {
        ThingKind.Light -> Mark.Lamp
        ThingKind.Fan -> Mark.Fan
        ThingKind.Blind -> Mark.Blind
        ThingKind.Media -> Mark.Speaker
        ThingKind.Vacuum -> Mark.Robot
        ThingKind.Switch -> Mark.Plug
        ThingKind.Climate, ThingKind.Sensor -> Mark.Dial
        ThingKind.Scene, ThingKind.Script, ThingKind.Button -> Mark.Run
        ThingKind.Door -> Mark.Door
        ThingKind.Gate -> Mark.Gate
        ThingKind.Garage -> Mark.Garage
        ThingKind.Lock -> Mark.Lock
        ThingKind.Alarm -> Mark.Shield
        ThingKind.Person -> Mark.Person
        ThingKind.Other -> Mark.House
    }
