package io.github.sirionero.myglass.search

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type

/**
 * An app that is not here yet: its icon, as the app has it on F-Droid, or its first letter, in the shape of the icons. The row is
 * the same from its first frame, with the letter; the icon comes over it, in its place, and nothing moves. Flat as the icons of the
 * apps that are here, in the search, also where the icons are of glass. On a row that is lit both stay as they are: an icon is no
 * mark, and the letter keeps its ground, as the initials of a person do. TalkBack reads the letter, as before, and not the icon.
 */
@Composable
internal fun DownloadMark(icons: DownloadIcons, app: Listed) {
    val context = LocalContext.current
    val theme = LocalTheme.current
    val shape = Shaped.shape(context, theme.look.icons)
    val plates = theme.iconPlates
    val side = with(LocalDensity.current) { MARK.roundToPx() }
    // A new one for each shape and plate, as for the apps that are here: one drawn for another must not be seen, even for a moment.
    var art by remember(app.id, side, shape, plates) { mutableStateOf(icons.now(app.id, side, shape, plates)?.asImageBitmap()) }
    LaunchedEffect(app.id, side, shape, plates) {
        if (art == null) art = icons.icon(app.id, side, shape, plates)?.asImageBitmap()
    }
    // One that was drawn already is there at once; one that comes later comes over the letter, which goes once it is covered.
    val there = animateFloatAsState(if (art == null) 0f else 1f, tween(Motion.STAND), label = "icon")
    val covered by remember { derivedStateOf { there.value >= 1f } }
    Box(Modifier.size(MARK)) {
        if (!covered) Letter(app.name, shape)
        art?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { alpha = there.value }) }
    }
}

/** The first letter of the name of an app, in the shape of the icons, on the quiet ground of the marks. */
@Composable
private fun Letter(name: String, shape: IconShape) {
    val theme = LocalTheme.current
    val letter = remember(name) { letterOf(name) }
    val outline = remember(shape) { outlineOf(shape) }
    // As the initials of a person, it is as large whatever the letters of the phone are: in its 40 dp a larger one would be cut.
    val size = with(LocalDensity.current) { Type.Head.fontSize.value.dp.toSp() }
    Box(Modifier.size(MARK).background(theme.hint, outline), Alignment.Center) {
        Say(letter, Type.Head.copy(fontSize = size), theme.soft, lines = 1)
    }
}

/** The first letter of a [name] as it is compared, without its accent and in capitals: nothing for one without letters or digits. */
internal fun letterOf(name: String): String = wordsOf(name).trim().take(1).uppercase()

/** The outline of the icons of a [shape], for what Compose draws in it. */
private fun outlineOf(shape: IconShape): Shape = GenericShape { size, _ ->
    val points = shape.points(size.minDimension)
    moveTo(points[0], points[1])
    for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
    close()
}
