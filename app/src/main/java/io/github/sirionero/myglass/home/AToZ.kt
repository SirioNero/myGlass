package io.github.sirionero.myglass.home

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.apps.DotPlace
import io.github.sirionero.myglass.apps.NO_LETTER
import io.github.sirionero.myglass.apps.PrivateSpace
import io.github.sirionero.myglass.apps.dotSaying
import io.github.sirionero.myglass.apps.indexShown
import io.github.sirionero.myglass.apps.lettered
import io.github.sirionero.myglass.apps.said
import io.github.sirionero.myglass.apps.saysDots
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.search.KeyboardLeaves
import io.github.sirionero.myglass.search.MARK
import io.github.sirionero.myglass.search.Mark
import io.github.sirionero.myglass.search.MarkTile
import io.github.sirionero.myglass.search.keyboardAway
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.LocalUnder
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.Under
import io.github.sirionero.myglass.ui.fadingOut
import io.github.sirionero.myglass.ui.readable
import kotlinx.coroutines.launch

/** From the field to the pane, and how round that is, as the pane of what is found: and how far in from it its rows are. */
private val UNDER_FIELD = 10.dp
private val ROUND = 24.dp
private val EDGE = 6.dp

/** How high it is at the least, also where the keyboard then hides some of it. */
private val LEAST = 120.dp

/** Where the rows fade out at an end where there are more of them. */
private val FADE = 44.dp

/** In a row: before the icon, between it and the name, how high it is at the least, and where its text begins, as in the rows of what is found. */
private val ROW_SIDE = 16.dp
private val ROW_GAP = 12.dp
private val ROW_HIGH = 56.dp
private val ROW_TEXT = ROW_SIDE + MARK + ROW_GAP

/** Over a letter, but the first, and under it. */
private val OVER_LETTER = 20.dp
private val OVER_FIRST = 8.dp
private val UNDER_LETTER = 8.dp

/**
 * The index of the letters: a column so wide in the pane, so far from its outline, where a finger is taken on so much of
 * its width, each letter as high as this at the most. The names end before it.
 */
private val INDEX = 24.dp
private val INDEX_SIDE = 8.dp
private val INDEX_TOUCH = 32.dp
private val LETTER = 16.dp
private val ROW_END = INDEX_SIDE + INDEX + 8.dp

/** What the heading of the private space is kept by in the list: see [GoesOnWithSpace]. */
internal const val SPACE_HEADING = "private space"

/** What lies in the list, row after row. */
private sealed interface Line {
    val key: Any

    class Letter(val letter: Char, val first: Boolean) : Line {
        override val key get() = "letter $letter"
    }

    /** An app, and whether there is a line under it: there is between two of the same letter. */
    class App(val app: AppEntry, val line: Boolean) : Line {
        override val key get() = app.key
    }

    data object Space : Line {
        override val key get() = SPACE_HEADING
    }

    data object Unlock : Line {
        override val key get() = "unlock the private space"
    }
}

private fun linesOf(lettered: List<Pair<Char, List<AppEntry>>>, space: PrivateSpace): List<Line> = buildList {
    lettered.forEachIndexed { at, (letter, apps) ->
        add(Line.Letter(letter, first = at == 0))
        apps.forEachIndexed { index, app -> add(Line.App(app, line = index < apps.size - 1)) }
    }
    // After all the others, as in the list: open, its apps with no letters, and closed what opens it.
    when (space) {
        is PrivateSpace.Open -> {
            add(Line.Space)
            space.apps.forEachIndexed { index, app -> add(Line.App(app, line = index < space.apps.size - 1)) }
        }
        is PrivateSpace.Closed -> if (!space.hidden) {
            add(Line.Space)
            add(Line.Unlock)
        }
        PrivateSpace.None -> {}
    }
}

/**
 * All the apps from A to Z, for who has touched the field of the list where it shows collections, and written nothing yet.
 * They are on one pane of glass, as what is found is, that begins under the [field] and ends where the [padding] says; on
 * its edge the letters take a finger and go to theirs. Who scrolls them, or goes from letter to letter, is looking and no
 * longer writing: the keyboard goes, and the caret with it, and this list stays.
 */
@Composable
internal fun AToZ(apps: List<AppEntry>, list: LazyListState, padding: PaddingValues, field: () -> Int, hands: Hands, modifier: Modifier) {
    val context = LocalContext.current
    val space by context.myGlass.apps.privateSpace.collectAsState()
    val lettered = remember(apps) { lettered(apps) { it.label } }
    val lines = remember(lettered, space) { linesOf(lettered, space) }
    // The letters that have apps, and the last place at the end.
    val letters = remember(lettered) { lettered.map { it.first }.let { if (NO_LETTER in it) it else it + NO_LETTER } }
    val firsts = remember(lines) { lines.withIndex().filter { it.value is Line.Letter }.associate { (it.value as Line.Letter).letter to it.index } }
    val quiet = keyboardAway()
    KeyboardLeaves(list.interactionSource)
    Box(
        modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val left = padding.calculateLeftPadding(layoutDirection).roundToPx()
                val right = padding.calculateRightPadding(layoutDirection).roundToPx()
                val top = field() + UNDER_FIELD.roundToPx()
                val high = maxOf(constraints.maxHeight - top - padding.calculateBottomPadding().roundToPx(), LEAST.roundToPx())
                val pane = measurable.measure(Constraints.fixed(maxOf(constraints.maxWidth - left - right, 0), high))
                layout(constraints.maxWidth, constraints.maxHeight) { pane.place(left, top) }
            }
            .glass(readable(Pane.Card.copy(radius = ROUND)))
            .clip(RoundedCornerShape(ROUND))
            // What is over a glass has a layer of its own: the light draws the glass again, and not what is written on it.
            .graphicsLayer { },
    ) {
        CompositionLocalProvider(LocalUnder provides Under.Glass) {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .drawWithContent { fadingOut(if (list.canScrollBackward) FADE.toPx() else 0f, if (list.canScrollForward) FADE.toPx() else 0f) }
                    .scrollsAlone(list),
                list,
                contentPadding = PaddingValues(EDGE),
            ) {
                items(lines, key = { it.key }, contentType = { it::class }) { line ->
                    when (line) {
                        is Line.Letter -> Heading(line.letter.toString(), line.first)
                        is Line.App -> AppRow(line.app, line.line, hands, field, quiet)
                        Line.Space -> Heading(stringResource(R.string.private_space), first = false)
                        Line.Unlock -> UnlockRow(quiet)
                    }
                }
            }
            Index(letters, firsts, lines.size, list, quiet, Modifier.align(Alignment.CenterEnd))
        }
    }
}

/** A letter, or the private space, over its rows: for who has the screen read, a heading. */
@Composable
private fun Heading(text: String, first: Boolean) = Say(
    text,
    Type.Small.copy(fontWeight = FontWeight.Medium),
    LocalTheme.current.soft,
    Modifier.padding(start = ROW_SIDE, end = ROW_END, top = if (first) OVER_FIRST else OVER_LETTER, bottom = UNDER_LETTER).semantics { heading() },
    lines = 1,
)

/** What a menu of an app held in a row lies beside: its icon, as large as in the list, with its name under it. */
private fun menuPlace(icon: Rect, side: Float): Rect {
    val middle = icon.center
    return Rect(middle.x - side * 0.75f, middle.y - side / 2, middle.x + side * 0.75f, middle.y + side)
}

/** An app: touched it opens, and held it has its menu, as in the list. */
@Composable
private fun AppRow(app: AppEntry, line: Boolean, hands: Hands, field: () -> Int, quiet: () -> Unit) {
    val theme = LocalTheme.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val spot = remember { Placed() }
    val dots = dotSaying(listOf(app))
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                // Of an app of another profile, as the work one, also that profile, whose sign is on its icon; and where it has a dot, how
                // many notifications there are, after its name.
                .semantics { contentDescription = dots.said(app.said) }
                .saysDots(dots)
                .background(if (pressed) theme.ink.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(ROUND - EDGE))
                .combinedClickable(
                    source,
                    indication = null,
                    onLongClick = {
                        // As with an app held in the list: the keyboard goes, or the menu could open behind it.
                        quiet()
                        hands.ask(app, menuPlace(spot.bounds, hands.grid.icon), field())
                    },
                ) {
                    quiet()
                    hands.launch(app, spot.bounds)
                }
                .heightIn(min = ROW_HIGH)
                .padding(start = ROW_SIDE, end = ROW_END),
            Arrangement.spacedBy(ROW_GAP),
            Alignment.CenterVertically,
        ) {
            Box(Modifier.onPlaced { spot.there = it }) { AppIcon(app, MARK, flat = true, dot = DotPlace.SmallInList) }
            Say(app.label, Type.Body, modifier = Modifier.weight(1f), lines = 1)
        }
        // Between two rows of the same letter, as far as their text goes: it ends before the letters on the edge.
        if (line) Box(Modifier.padding(start = ROW_TEXT, end = ROW_END).fillMaxWidth().height(1.dp).background(theme.ink.copy(alpha = 0.12f)))
    }
}

/**
 * What asks Android to open the private space, while it is closed. Who touches it is looking and not writing, as who touches an app
 * there: the keyboard goes, and the caret with it, and the apps of the space that opens are not under it.
 */
@Composable
private fun UnlockRow(quiet: () -> Unit) {
    val apps = LocalContext.current.myGlass.apps
    val scope = rememberCoroutineScope()
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClickLabel = stringResource(R.string.private_space_open_said)) {
                quiet()
                scope.launch { apps.openSpace() }
            }
            .heightIn(min = ROW_HIGH)
            .padding(start = ROW_SIDE, end = ROW_END),
        Arrangement.spacedBy(ROW_GAP),
        Alignment.CenterVertically,
    ) {
        MarkTile(Mark.Lock)
        Say(stringResource(R.string.private_space_open), Type.Body, modifier = Modifier.weight(1f), lines = 1)
    }
}

/**
 * The letters on the edge of the pane, in the middle of what is between its two fades: as many as fit, or one every two. A
 * finger that comes down there goes from letter to letter, and not along the list: that jumps to each, with a light knock,
 * and at the first the keyboard goes [away]. Who has the screen read has the headings, and not this.
 */
@Composable
private fun Index(letters: List<Char>, firsts: Map<Char, Int>, lines: Int, list: LazyListState, quiet: () -> Unit, modifier: Modifier) {
    val theme = LocalTheme.current
    val haptics = LocalHapticFeedback.current
    val away by rememberUpdatedState(quiet)
    BoxWithConstraints(
        modifier
            .fillMaxHeight()
            .padding(end = INDEX_SIDE - (INDEX_TOUCH - INDEX) / 2)
            .width(INDEX_TOUCH)
            .clearAndSetSemantics { },
    ) {
        val room = maxHeight - FADE * 2
        val step: Dp = minOf(LETTER, room / letters.size.coerceAtLeast(1))
        val shown = remember(letters, step) { indexShown(letters, all = LETTER * letters.size <= room) }
        Column(
            Modifier
                .fillMaxSize()
                .pointerInput(letters, firsts, step) {
                    val each = step.toPx()
                    awaitEachGesture {
                        val first = awaitFirstDown()
                        first.consume()
                        val top = (size.height - each * letters.size) / 2
                        var last: Char? = null
                        fun at(y: Float) {
                            val letter = letters[((y - top) / each).toInt().coerceIn(0, letters.size - 1)]
                            if (letter == last) return
                            if (last == null) away()
                            last = letter
                            // Only asked for: a finger that is already down would be refused by scrollToItem.
                            list.requestScrollToItem(firsts[letter] ?: (lines - 1).coerceAtLeast(0))
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                        at(first.position.y)
                        while (true) {
                            val one = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                            if (!one.pressed) break
                            one.consume()
                            at(one.position.y)
                        }
                    }
                },
            Arrangement.Center,
            Alignment.CenterHorizontally,
        ) {
            for (letter in shown) {
                Box(Modifier.height(step).fillMaxWidth(), Alignment.Center) {
                    Say(letter.toString(), Type.Label, theme.soft, lines = 1, align = TextAlign.Center)
                }
            }
        }
    }
}
