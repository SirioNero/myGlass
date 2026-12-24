package io.github.sirionero.myglass.ui

import android.os.Build
import android.view.Display
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.preferredFrameRate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

/** One of the ways a screen can work: how many points it has then, and how many times a second it is drawn. */
data class Mode(val wide: Int, val high: Int, val rate: Float)

/** The rates a screen has at the size it is used at [now], lowest first: to be fast it is not made smaller. */
fun ratesOf(now: Mode, all: List<Mode>): List<Float> =
    all.filter { it.wide == now.wide && it.high == now.high }.map { it.rate }.plus(now.rate).distinct().sorted()

/** What to ask of a screen for it to be at its fastest. */
sealed interface Ask {
    data object Nothing : Ask

    /** To go high, how high is for the screen to say. */
    data object High : Ask
    data class Rate(val most: Float) : Ask
}

/**
 * A screen that is [adaptive], and slows down and speeds up with what is on it, wants to be told that it should be high.
 * One that has a few fixed rates isn't told that by Android, which passes on only a number: the highest it has. Android
 * 15 can't say of which kind a screen is, and tells them all; before it there is nothing to ask.
 */
fun askOf(sdk: Int, adaptive: Boolean, rates: List<Float>): Ask = when {
    sdk < Build.VERSION_CODES.VANILLA_ICE_CREAM || rates.isEmpty() -> Ask.Nothing
    sdk == Build.VERSION_CODES.VANILLA_ICE_CREAM || adaptive -> Ask.High
    else -> Ask.Rate(rates.max())
}

/** The rates of this screen, lowest first. */
val Display.rates: List<Float> get() = ratesOf(mode.plain(), supportedModes.map { it.plain() })

/** Whether this screen changes its rate at will, or null where Android can't say. */
val Display.adaptive: Boolean? get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) hasArrSupport() else null

private fun Display.Mode.plain() = Mode(physicalWidth, physicalHeight, refreshRate)

/** How long what a finger has moved takes to settle once it has left: a little more than the slowest of [Motion]. */
private const val SETTLES = 1_000L

/**
 * Asks the screen to be at its fastest while a finger is on it, and until what the finger has moved has settled. Left
 * to itself Android takes only some of these movements for something that needs it, and the others would have half the
 * frames. [stirred] changes when things are set in motion without a finger.
 *
 * All the rest of the time nothing is asked for: not for a second hand, not for a light that goes after the phone in a
 * hand, and least of all for a Home that is still. That one draws nothing, and the screen goes as low as it can.
 */
@Composable
fun AtFullRate(stirred: () -> Int, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val ask = remember(context, LocalConfiguration.current) {
        context.display?.let { askOf(Build.VERSION.SDK_INT, it.adaptive == true, it.rates) } ?: Ask.Nothing
    }
    val now by rememberUpdatedState(stirred)
    var held by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        snapshotFlow { held to now() }.drop(1).collectLatest { (down, _) ->
            moving = true
            if (!down) {
                delay(SETTLES)
                moving = false
            }
        }
    }
    // On the outermost layer of all, which is drawn in every frame in which anything is: the only one that asks in each.
    // And on a box of its own: the one that listens to the finger stays as it is under it.
    Box(Modifier.fillMaxSize().asking(if (held || moving) ask else Ask.Nothing)) {
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) held = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.pressed }
                }
            },
        ) { content() }
    }
}

private fun Modifier.asking(ask: Ask): Modifier = when (ask) {
    Ask.Nothing -> preferredFrameRate(0f)
    Ask.High -> preferredFrameRate(FrameRateCategory.High)
    is Ask.Rate -> preferredFrameRate(ask.most)
}
