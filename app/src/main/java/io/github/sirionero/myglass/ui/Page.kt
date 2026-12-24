package io.github.sirionero.myglass.ui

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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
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
fun Page(title: String, close: () -> Unit, under: Under = PageGround, content: @Composable ColumnScope.() -> Unit) =
    CompositionLocalProvider(LocalUnder provides under) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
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

/** What scrolls fades out at the top instead of being cut; and at the bottom, where it ends before the screen does. */
fun Modifier.fadeTop(high: Dp, bottom: Dp = 0.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = high.toPx()), blendMode = BlendMode.DstIn)
        if (bottom > 0.dp) {
            drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - bottom.toPx()), blendMode = BlendMode.DstIn)
        }
    }
