package io.github.sirionero.myglass.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R

/**
 * A full screen over the Home: a title, a way out, and groups that scroll. What is [under] it is for who hosts it to draw
 * ([Plane]); here it is only told to all there is on the page.
 */
@Composable
fun Page(title: String, close: () -> Unit, modifier: Modifier = Modifier, under: Under = PageGround, content: @Composable ColumnScope.() -> Unit) =
    CompositionLocalProvider(LocalUnder provides under) {
        Column(modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            PageTop(title, close)
            Column(
                Modifier
                    .weight(1f)
                    .fadeTop(24.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = pageSide(under))
                    .padding(top = 24.dp, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content,
            )
        }
    }

/**
 * What a page leaves empty at its sides. On a plane all there is begins and ends on one line: the title, the groups,
 * what they say and what is pushed, and the way out. On the wallpaper the cards are nearer the edge, and what they say
 * is further in.
 */
fun pageSide(under: Under): Dp = if (under == Under.Plane) 24.dp else 16.dp

/** The title of a screen, and the way out of it. */
@Composable
fun PageTop(title: String, close: () -> Unit) {
    val under = LocalUnder.current
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = pageSide(under), top = 14.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Say(title, Type.Title, LocalTheme.current.on(under), Modifier.weight(1f), lines = 1)
        RoundButton(Glyph.Close, stringResource(R.string.close), onClick = close)
    }
}

/**
 * How a screen of ours comes over what is under it, and goes, in so many milliseconds: each thing on it is drawn paler,
 * as the Home is behind it. Faded as one, a screen on its way is first a picture of all of it on the graphics card, as
 * large as the screen, and two of them when one screen goes as another comes; and the first frame of the way is the one
 * that makes them.
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AnimatedVisibilityScope.fades(coming: Int = Motion.OVER, going: Int = 160): Modifier {
    val seen = transition.animateFloat({ tween(if (targetState == EnterExitState.Visible) coming else going) }, "seen") {
        if (it == EnterExitState.Visible) 1f else 0f
    }
    return Modifier.graphicsLayer {
        alpha = seen.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/**
 * What scrolls fades out at the top instead of being cut; and at the bottom, where it ends before the screen does. Only
 * the strips where it fades are drawn apart, to be cut with a gradient: all of it drawn apart is a picture as large as
 * the screen on the graphics card, for as long as the screen is open.
 */
fun Modifier.fadeTop(high: Dp, bottom: Dp = 0.dp): Modifier = drawWithContent { fadingOut(high.toPx(), bottom.toPx()) }

/**
 * The same, where how high the strips are is known only as it is drawn: the one at the top is [over], and at the bottom [under].
 * What there is may be drawn so far past its sides ([aside]), as the shadow of a knob is.
 */
internal fun ContentDrawScope.fadingOut(over: Float, under: Float, aside: Float = 0f) {
    val end = size.height - under
    clipRect(-aside, over, size.width + aside, end) { this@fadingOut.drawContent() }
    if (over > 0f) fading(0f, over, aside, listOf(Color.Transparent, Color.Black))
    if (under > 0f) fading(end, size.height, aside, listOf(Color.Black, Color.Transparent))
}

/** The content between [top] and [end], seen as much as the first and the last of [seen] say, from one to the other. */
private fun ContentDrawScope.fading(top: Float, end: Float, aside: Float, seen: List<Color>) {
    drawIntoCanvas { it.saveLayer(Rect(-aside, top, size.width + aside, end), Paint()) }
    clipRect(-aside, top, size.width + aside, end) { this@fading.drawContent() }
    drawRect(Brush.verticalGradient(seen, top, end), Offset(-aside, top), Size(size.width + 2 * aside, end - top), blendMode = BlendMode.DstIn)
    drawIntoCanvas { it.restore() }
}
