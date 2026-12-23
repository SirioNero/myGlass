package io.github.sirionero.myglass.apps

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type

/** An app as the theme draws it: its own icon with a lit edge, or its drawing on a pane of glass. */
@Composable
fun AppIcon(app: AppEntry, size: Dp, modifier: Modifier = Modifier) {
    val theme = LocalTheme.current
    val apps = LocalContext.current.myGlass.apps
    val look = theme.look.icons
    val side = with(LocalDensity.current) { size.roundToPx() }
    // A new state for each look: an icon drawn for another one must not be seen in this one, even for a moment.
    var art by remember(app, look, side) { mutableStateOf(apps.iconNow(app, look, side)?.asImageBitmap()) }
    LaunchedEffect(app, look, side) { if (art == null) art = apps.icon(app, look, side).asImageBitmap() }
    val radius = size * IconArt.RADIUS
    val ground = if (look == IconLook.Glass) {
        Modifier.glass(Pane.Icon.copy(radius = radius))
    } else {
        val shade = hexToArgb(theme.look.glass.shadow) ?: 0
        // The same shadow the glass casts, for an icon that is a picture. What draws it is made once for the
        // icon and its theme, not at every draw.
        Modifier.drawWithCache {
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            paint.color = Color(shade).copy(alpha = theme.look.glass.shade * 0.8f).run { android.graphics.Color.argb(alpha, red, green, blue) }
            paint.maskFilter = android.graphics.BlurMaskFilter(7.dp.toPx(), android.graphics.BlurMaskFilter.Blur.NORMAL)
            val r = radius.toPx()
            onDrawBehind {
                drawIntoCanvas {
                    it.nativeCanvas.drawRoundRect(1.dp.toPx(), 4.dp.toPx(), this.size.width - 1.dp.toPx(), this.size.height + 3.dp.toPx(), r, r, paint)
                }
            }
        }
    }
    Box(modifier.size(size).then(ground)) {
        Canvas(Modifier.fillMaxSize()) {
            art?.let {
                drawImage(
                    it,
                    dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()),
                    colorFilter = if (look == IconLook.Glass) ColorFilter.tint(theme.iconInk(app.key)) else null,
                    filterQuality = FilterQuality.Medium,
                )
            }
        }
    }
}

@Composable
fun AppWithName(app: AppEntry, size: Dp, names: Boolean, modifier: Modifier = Modifier, onGlass: Boolean = false) {
    val theme = LocalTheme.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AppIcon(app, size)
        if (names) {
            val colour = if (onGlass) theme.ink else theme.onWallpaper
            val halo = if (colour.red > 0.5f) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.55f)
            Say(
                app.label,
                Type.Label.copy(shadow = Shadow(halo, Offset(0f, 1f), 7f)),
                colour,
                Modifier.fillMaxWidth().padding(horizontal = 3.dp),
                lines = 1,
                align = TextAlign.Center,
            )
        }
    }
}
