package io.github.sirionero.myglass.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the cards under it are about: a page with many of them is read by these. */
@Composable
fun Section(title: String) = Say(
    title,
    Type.Head,
    LocalTheme.current.onWallpaper,
    Modifier.padding(start = 10.dp, top = 12.dp).semantics { heading() },
)

/** How long a card takes to open and to close, in milliseconds. */
private const val FOLDING = 240

/**
 * A card with its title, how things are [now], and the rest only when it is touched: for what is chosen once, or never,
 * so that the page stays short. It opens under the finger, and comes whole into sight.
 */
@Composable
fun Fold(title: String, now: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val theme = LocalTheme.current
    val scope = rememberCoroutineScope()
    val sight = remember { BringIntoViewRequester() }
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val turned by animateFloatAsState(if (open) 180f else 0f, tween(FOLDING), label = "fold")
    fun turn() {
        open = !open
        if (open) scope.launch {
            delay(FOLDING + 30L)
            sight.bringIntoView()
        }
    }
    Card(Modifier.bringIntoViewRequester(sight)) {
        // One column in the column of the card: closed, there is no gap for what isn't there.
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = ::turn)
                    .semantics {
                        if (open) collapse { turn(); true } else expand { turn(); true }
                    }
                    .defaultMinSize(minHeight = 40.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Say(title, Type.Head, modifier = Modifier.weight(1f))
                if (now != null) Say(now, Type.Small, theme.soft, lines = 1)
                GlyphIcon(Glyph.Fold, theme.soft, Modifier.graphicsLayer { rotationZ = turned })
            }
            AnimatedVisibility(
                open,
                enter = expandVertically(tween(FOLDING), expandFrom = Alignment.Top) + fadeIn(tween(FOLDING)),
                exit = shrinkVertically(tween(FOLDING), shrinkTowards = Alignment.Top) + fadeOut(tween(FOLDING / 2)),
            ) {
                Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(12.dp), content = content)
            }
        }
    }
}
