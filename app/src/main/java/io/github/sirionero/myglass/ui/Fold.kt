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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the groups under it are about: a page with many of them is read by these. */
@Composable
fun Section(title: String) {
    val under = LocalUnder.current
    Say(
        title,
        Type.Section,
        LocalTheme.current.on(under),
        // On the line of the page; or, over cards, over their text, which is that far in. With the gap of the page it is
        // 32 dp from what is over it.
        Modifier.padding(start = if (under == Under.Plane) 0.dp else 18.dp, top = 16.dp).semantics { heading() },
    )
}

/**
 * The sign of what opens on the spot, turned by so many degrees. It ends where the lines of the page do, and not the square it is
 * drawn in; and it grows with the letters, as a sign beside words does.
 */
@Composable
fun FoldArrow(turned: () -> Float) =
    WordGlyph(Glyph.Fold, LocalTheme.current.soft, 22.dp, modifier = Modifier.offset(x = 5.5.dp * besideWords()).graphicsLayer { rotationZ = turned() })

/** Between it and what is said beside it, which so ends on one line in every row. */
val FoldGap = 10.dp

/** The title of a group with what is said under it: its lines about as long as each other, as those of what is said. */
private val Heading = Type.Body.copy(lineBreak = LineBreak.Heading)

/** How long a card takes to open and to close, in milliseconds. */
private const val FOLDING = 240

/** Two things on a line, one at each end of it, and with this much between them at the least: or the second is on a line of its own. */
private object AtBothEnds : Arrangement.Horizontal {
    override val spacing = 10.dp

    override fun Density.arrange(totalSize: Int, sizes: IntArray, layoutDirection: LayoutDirection, outPositions: IntArray) =
        with(Arrangement.SpaceBetween) { arrange(totalSize, sizes, layoutDirection, outPositions) }
}

/** How far past its sides what is in a card may be drawn. */
internal val ASIDE = 18.dp

/**
 * A group with its title, how things are [now], and the rest only when it is touched: for what is chosen once, or never,
 * so that the page stays short. It opens under the finger, and comes whole into sight. In a list ([Rows]) it is one of its
 * rows, with their letters.
 *
 * @param under how things are, said under the title instead of beside it, on as many lines as it takes, and only while it is
 *   closed: it goes as it opens, so that nothing moves under a finger that changes it there, and comes back as it is then
 * @param news a question or an answer that has come into it: it is longer now, and comes whole into sight again. Once:
 *   what else makes the page longer above it, as another theme can, has to be there already
 * @param opened it is open when the page opens. From then on only a touch opens it and closes it; unless it [follows] what
 *   says so, and opens again by itself each time that this becomes so, for what has come to wait for a finger in it
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Fold(
    title: String,
    now: String? = null,
    news: Any? = null,
    opened: Boolean = false,
    under: String? = null,
    follows: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = LocalTheme.current
    val scope = rememberCoroutineScope()
    val sight = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var open by rememberSaveable(title) { mutableStateOf(opened) }
    // Not brought into sight, as a touch would: nobody has touched it, and the page stays where it is.
    if (follows) LaunchedEffect(opened) { if (opened) open = true }
    val turned by animateFloatAsState(if (open) 180f else 0f, tween(FOLDING), label = "fold")
    // The page goes on under Android's bar, where what there is to touch can't be touched.
    val density = LocalDensity.current
    val bar = WindowInsets.navigationBars.getBottom(density) + with(density) { 12.dp.toPx() }
    val listed = LocalTouching.current
    val plane = LocalUnder.current == Under.Plane

    suspend fun show() = sight.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + bar))

    fun turn() {
        open = !open
        if (open) scope.launch {
            delay(FOLDING + 30L)
            // As below: a frame that came late would leave the card as short as it was, and nothing would move.
            withFrameNanos { }
            show()
        }
    }
    LaunchedEffect(news) {
        if (news == null) return@LaunchedEffect
        // In the next frame the card is as long as it has become.
        withFrameNanos { }
        show()
    }
    Block(modifier = Modifier.onSizeChanged { size = it }.bringIntoViewRequester(sight)) {
        // One column in the column of the group: closed, there is no gap for what isn't there.
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = ::turn)
                    .semantics {
                        if (open) collapse { turn(); true } else expand { turn(); true }
                    }
                    // By itself on a plane it is a row that opens something; in a card it has the room of the card around it.
                    .defaultMinSize(minHeight = if (plane) TallRowHeight else RowHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FoldGap),
            ) {
                if (under != null) {
                    // As a Line with its detail, which goes with the opening and comes back with the closing, in the same time.
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        if (listed) Say(title, Heading) else GroupTitle(title)
                        AnimatedVisibility(
                            !open,
                            enter = expandVertically(tween(FOLDING), expandFrom = Alignment.Top) + fadeIn(tween(FOLDING)),
                            exit = shrinkVertically(tween(FOLDING), shrinkTowards = Alignment.Top) + fadeOut(tween(FOLDING / 2)),
                        ) { Say(under, Detail, theme.soft, Modifier.padding(top = 2.dp)) }
                    }
                } else {
                    // How things are is at the end of the line of the title, or under it where letters are too large for both: then
                    // the row is higher than that, and keeps the room of a Line over and under it.
                    FlowRow(Modifier.weight(1f).padding(vertical = 8.dp), AtBothEnds) {
                        if (listed) Say(title) else GroupTitle(title)
                        if (now != null) Say(now, Type.Small, theme.soft, Modifier.align(Alignment.CenterVertically), lines = 1)
                    }
                }
                FoldArrow { turned }
            }
            AnimatedVisibility(
                open,
                // What it opens to is as long as there is room for, and no wider: the knob of a slider that is at one of its
                // ends has its shadow past the lines of the page.
                Modifier.drawWithContent { clipRect(-ASIDE.toPx(), right = size.width + ASIDE.toPx()) { this@drawWithContent.drawContent() } },
                enter = expandVertically(tween(FOLDING), expandFrom = Alignment.Top, clip = false) + fadeIn(tween(FOLDING)),
                exit = shrinkVertically(tween(FOLDING), shrinkTowards = Alignment.Top, clip = false) + fadeOut(tween(FOLDING / 2)),
            ) {
                CompositionLocalProvider(LocalTouching provides false) {
                    // A title belongs to what is under it: that is nearer to it than what is over it. In its tall row it has room enough.
                    Column(Modifier.padding(top = if (listed) 4.dp else if (plane) 0.dp else 12.dp, bottom = if (listed) 16.dp else 0.dp), Arrangement.spacedBy(12.dp), content = content)
                }
            }
        }
    }
}
