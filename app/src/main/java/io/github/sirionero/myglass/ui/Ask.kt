package io.github.sirionero.myglass.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * What has to be answered before something is done, in the middle of the screen and not across the dock: its [title], in a
 * few [words] what there is to know, and the two answers. A touch beside it is a [no], as Back is.
 *
 * @param more what else there is to say, under the words
 * @param go what the answer that isn't a no does. The question stays until somebody [close]s it
 */
@OptIn(ExperimentalLayoutApi::class)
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
            GroupTitle(title)
            Say(words, Type.Small, theme.soft)
            more()
            // With large letters one is under the other, and both are whole.
            FlowRow(Modifier.align(Alignment.End), Arrangement.spacedBy(10.dp, Alignment.End), Arrangement.spacedBy(10.dp)) {
                PillButton(no, onClick = close)
                PillButton(yes, main = true, onClick = go)
            }
        }
    }
}
