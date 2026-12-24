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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R

/** A full screen over the Home: a title, a way out, and cards that scroll. */
@Composable
fun Page(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
    PageTop(title, close)
    Column(
        Modifier
            .weight(1f)
            .fadeTop(18.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 18.dp, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/** The title of a screen, and the way out of it. */
@Composable
fun PageTop(title: String, close: () -> Unit) = Row(
    Modifier.fillMaxWidth().padding(start = 24.dp, end = 18.dp, top = 14.dp, bottom = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
) {
    Say(title, Type.Title, LocalTheme.current.onWallpaper, Modifier.weight(1f), lines = 1)
    RoundButton(Glyph.Close, stringResource(R.string.close), onClick = close)
}

/**
 * What scrolls fades out at the top instead of being cut; and at the bottom, where it ends before the screen does. Only
 * the strips where it fades are drawn apart, to be cut with a gradient: all of it drawn apart is a picture as large as
 * the screen on the graphics card, for as long as the screen is open.
 */
fun Modifier.fadeTop(high: Dp, bottom: Dp = 0.dp): Modifier = drawWithContent {
    val top = high.toPx()
    val end = size.height - bottom.toPx()
    clipRect(top = top, bottom = end) { this@drawWithContent.drawContent() }
    fading(0f, top, listOf(Color.Transparent, Color.Black))
    if (bottom > 0.dp) fading(end, size.height, listOf(Color.Black, Color.Transparent))
}

/** The content between [top] and [end], seen as much as the first and the last of [seen] say, from one to the other. */
private fun ContentDrawScope.fading(top: Float, end: Float, seen: List<Color>) {
    drawIntoCanvas { it.saveLayer(Rect(0f, top, size.width, end), Paint()) }
    clipRect(top = top, bottom = end) { this@fading.drawContent() }
    drawRect(Brush.verticalGradient(seen, top, end), Offset(0f, top), size.copy(height = end - top), blendMode = BlendMode.DstIn)
    drawIntoCanvas { it.restore() }
}
