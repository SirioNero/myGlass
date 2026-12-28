package io.github.sirionero.myglass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * What has to be answered before something is done, in the middle of the screen and not across the dock: its [title], in a
 * few [words] what there is to know, and the two answers. A touch beside it is a [no], as Back is.
 *
 * @param more what else there is to say, under the words
 * @param go what the answer that isn't a no does. The question stays until somebody [close]s it
 */
@Composable
fun Ask(title: String, words: String, no: String, yes: String, close: () -> Unit, more: @Composable () -> Unit = {}, go: () -> Unit) {
    val theme = LocalTheme.current
    Box(
        Modifier
            .fillMaxSize()
            .background(theme.dimmed)
            .pointerInput(Unit) { detectTapGestures { close() } }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
    ) {
        Card(Modifier.align(Alignment.Center).widthIn(max = 320.dp).pointerInput(Unit) { detectTapGestures { } }) {
            // With large letters it can be more than the screen has room for: what is said scrolls then, fading out where it goes on,
            // and the two answers stay under it, whole.
            val scroll = rememberScrollState()
            Column(
                Modifier.weight(1f, fill = false).drawWithContent {
                    val most = 24.dp.toPx()
                    fadingOut(minOf(scroll.value.toFloat(), most), minOf((scroll.maxValue - scroll.value).toFloat(), most))
                }.verticalScroll(scroll),
                Arrangement.spacedBy(12.dp),
            ) {
                GroupTitle(title)
                Say(words, Type.Small, theme.soft)
                more()
            }
            // With large letters one is under the other, both as wide as all of it: their words are one under the other too.
            Layout({
                PillButton(no, onClick = close)
                PillButton(yes, main = true, onClick = go)
            }, Modifier.align(Alignment.End)) { both, room ->
                val gap = 10.dp.roundToPx()
                val asked = both.map { it.maxIntrinsicWidth(room.maxHeight) }
                val least = if (stacked(asked[0], asked[1], gap, room.maxWidth)) room.maxWidth else 0
                val (first, second) = both.map { it.measure(room.copy(minWidth = least, minHeight = 0)) }
                val (all, noAt, yesAt) = answersAt(IntSize(first.width, first.height), IntSize(second.width, second.height), gap, room.maxWidth)
                val wide = all.width.coerceIn(room.minWidth, room.maxWidth)
                layout(wide, all.height.coerceIn(room.minHeight, room.maxHeight)) {
                    first.placeRelative(noAt.x + wide - all.width, noAt.y)
                    second.placeRelative(yesAt.x + wide - all.width, yesAt.y)
                }
            }
        }
    }
}

/** Whether two answers [no] and [yes] wide have no room side by side, [gap] apart, in so much [room]: then one is under the other. */
internal fun stacked(no: Int, yes: Int, gap: Int, room: Int): Boolean = no + gap + yes > room

/**
 * Where the two answers go, [no] and [yes] so large, with [room] across: side by side where both have it, [gap] apart, the no
 * first; else one under the other, the one that isn't a no on top, as a hand looks for it. On the right, both ways; a screen
 * reader says them as the eye meets them. How large all of it is, and the top left corner of each.
 */
internal fun answersAt(no: IntSize, yes: IntSize, gap: Int, room: Int): Triple<IntSize, IntOffset, IntOffset> {
    if (!stacked(no.width, yes.width, gap, room)) {
        val high = maxOf(no.height, yes.height)
        return Triple(IntSize(no.width + gap + yes.width, high), IntOffset(0, (high - no.height) / 2), IntOffset(no.width + gap, (high - yes.height) / 2))
    }
    val wide = maxOf(no.width, yes.width)
    return Triple(IntSize(wide, yes.height + gap + no.height), IntOffset(wide - no.width, yes.height + gap), IntOffset(wide - yes.width, 0))
}
