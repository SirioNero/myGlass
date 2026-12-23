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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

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
 * so that the page stays short. It opens under the finger, and comes whole into sight; so it does when a question or an
 * answer makes it longer.
 */
@Composable
fun Fold(title: String, now: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val theme = LocalTheme.current
    val sight = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var place by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var open by rememberSaveable(title) { mutableStateOf(false) }
    val turned by animateFloatAsState(if (open) 180f else 0f, tween(FOLDING), label = "fold")
    fun turn() {
        open = !open
    }
    // The page goes on under Android's bar, where what there is to touch can't be touched.
    val density = LocalDensity.current
    val under = WindowInsets.navigationBars.getBottom(density) + with(density) { 12.dp.toPx() }
    LaunchedEffect(under) {
        var still = 0
        snapshotFlow { size }.collectLatest { now ->
            // Each step of its opening comes here, and stops what the one before was waiting for.
            delay(60)
            // Out of sight it stays there: the page doesn't leave what is being looked at.
            val seen = place?.takeIf { it.isAttached }?.boundsInWindow()?.isEmpty == false
            if (seen && still in 1..<now.height) sight.bringIntoView(Rect(0f, 0f, now.width.toFloat(), now.height + under))
            still = now.height
        }
    }
    Card(Modifier.onSizeChanged { size = it }.onPlaced { place = it }.bringIntoViewRequester(sight)) {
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
