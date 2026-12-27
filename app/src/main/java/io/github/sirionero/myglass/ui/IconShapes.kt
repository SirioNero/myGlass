package io.github.sirionero.myglass.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.apps.AppWithName
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.home.LocalLettering
import io.github.sirionero.myglass.myGlass

/** The outline of a shape [side] pixels wide, with its top left corner [at] a point. */
fun IconShape.outline(side: Float, at: Offset = Offset.Zero): Path {
    val points = points(side)
    return Path().apply {
        moveTo(at.x + points[0], at.y + points[1])
        for (i in 2 until points.size step 2) lineTo(at.x + points[i], at.y + points[i + 1])
        close()
    }
}

private val IconShape.label: Int
    get() = when (this) {
        IconShape.Squircle -> R.string.shape_rounded
        IconShape.Circle -> R.string.shape_circle
        IconShape.Square -> R.string.shape_square
        IconShape.Drop -> R.string.shape_drop
        IconShape.Hexagon -> R.string.shape_hexagon
    }

/** How wide a shape to choose is drawn: what it was in the 48 dp that a finger has for it. */
private val ShapeDrawn = 48.dp * 0.86f

/**
 * The shapes an icon can be cut to, each drawn as it is: the one in use is filled as any choice that is made. The first begins and
 * the last ends where all there is around them does, and a finger has more than that for each ([finger]).
 */
@Composable
fun ShapeChoices(chosen: IconShape, pick: (IconShape) -> Unit) {
    val theme = LocalTheme.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (shape in IconShape.entries) {
            val name = stringResource(shape.label)
            val on = shape == chosen
            Box(
                Modifier
                    .finger(
                        Modifier.press(role = Role.RadioButton) { pick(shape) }.semantics {
                            contentDescription = name
                            selected = on
                        },
                    )
                    .size(ShapeDrawn)
                    .drawBehind {
                        val outline = shape.outline(size.minDimension)
                        drawPath(outline, if (on) theme.picked else theme.ink.copy(alpha = 0.10f))
                        if (!on) drawPath(outline, theme.ink.copy(alpha = 0.34f), style = Stroke(1.2.dp.toPx()))
                    },
            )
        }
    }
}

/** Some of the user's own apps, those seen every day first: the dock, then the Home. None until Android has said which there are. */
@Composable
fun rememberSomeApps(settings: Settings, count: Int): List<AppEntry> {
    val installed by LocalContext.current.myGlass.apps.all.collectAsState()
    return remember(installed, settings.home, count) {
        val all = installed.orEmpty()
        val known = all.associateBy { it.key }
        val onHome = settings.home.apps.mapNotNull(known::get)
        (onHome + all).distinctBy { it.key }.take(count)
    }
}

/**
 * Some of the user's own apps, drawn as the icons are now: what is chosen for the icons is seen on them at once, and
 * not only on the Home, which is behind this page. With their names under them where the Home has them. Four, as many
 * as the columns of the Home and the dock of the glass: each has about the room of a column of the Home, and a name that
 * is whole there is whole here.
 */
@Composable
fun IconsNow(settings: Settings) {
    val some = rememberSomeApps(settings, 4)
    if (some.isEmpty()) return
    // On a plane they would be on a ground that no icon of the Home has: they are on the wallpaper, seen through a window.
    if (LocalUnder.current == Under.Plane) {
        // As high with the names as without them: turning them on or off moves nothing on the page.
        Window(104.dp) {
            // Under an old one there is a plate, which a photo that turns the Home changes too.
            OnHome {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    for (app in some) AppWithName(app, 48.dp, settings.names, Modifier.weight(1f), lettering = LocalLettering.current)
                }
            }
        }
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (app in some) AppIcon(app, 48.dp)
    }
}
