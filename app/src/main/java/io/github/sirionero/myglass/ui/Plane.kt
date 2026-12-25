package io.github.sirionero.myglass.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

/**
 * What the pages that are read and chosen on lie on: a [Plane] of their own, with nothing of glass on it; or the
 * wallpaper, and then each of their groups is a card of glass. This is the one place that says it: the ground, the
 * groups ([Block]), the margins ([pageSide]), the colour of what is written on the ground ([Theme.on]) and Android's
 * bars all follow.
 */
val PageGround = Under.Plane

/** The planes there are now, kept by who hosts the pages: what Android draws in its bars is over them. */
@Stable
class Planes {
    private var asked by mutableIntStateOf(0)

    /**
     * The page that is there has covered itself with the whole wallpaper, to lay it: its plane isn't drawn under that,
     * nor is it what Android's bars are over.
     */
    var bare by mutableStateOf(false)

    /** The page that is there has a plane only at its foot, under what is chosen on it, and draws that itself: the bar at the top is over the wallpaper. */
    var low by mutableStateOf(false)

    /** Whether one is there to be seen. */
    val seen: Boolean get() = asked > 0 && !bare

    internal fun come() {
        asked++
    }

    internal fun go() {
        asked--
    }
}

val LocalPlanes = staticCompositionLocalOf { Planes() }

/**
 * The ground of a page: all the screen in the colour of the theme's glass, over the wallpaper that the Home has blurred
 * by then. It is for who hosts the page to draw, and not for the page, which slides as it comes: the plane only fades
 * in, in [coming] milliseconds, and out in [going]; from one page to the next it stays as it is. A rectangle and no
 * shader, with a layer of its own: on its way only what the layer is told changes, and nothing is drawn again.
 *
 * @param whole nothing of what is under it is to be seen, not even that hint: it covers another page, and not the wallpaper
 */
@Composable
fun Plane(there: Boolean, coming: Int = Motion.OVER, going: Int = Motion.OVER, whole: Boolean = false) {
    if (PageGround != Under.Plane) return
    val planes = LocalPlanes.current
    val come = remember { Animatable(if (there) 1f else 0f) }
    LaunchedEffect(there) { come.animateTo(if (there) 1f else 0f, tween(if (there) coming else going)) }
    DisposableEffect(there, planes) {
        if (there) planes.come()
        onDispose { if (there) planes.go() }
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = if (planes.bare) 0f else come.value
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .background(LocalTheme.current.run { if (whole) plane.copy(alpha = 1f) else plane }),
    )
}
