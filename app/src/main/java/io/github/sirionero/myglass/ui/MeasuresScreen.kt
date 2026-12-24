package io.github.sirionero.myglass.ui

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import io.github.sirionero.myglass.BuildConfig
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.glass.GlassCount
import io.github.sirionero.myglass.glass.Held
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** What was seen of the Home while it was measured, and under which theme: icons of glass are much more work. */
data class Measured(val theme: String, val movement: Movement, val work: Work)

/**
 * How fluid myGlass is on this phone, for who can't look at it from a computer: one card with all the numbers, to take a
 * picture of. [record] sends back to the Home, to be moved while [Measuring] looks; [last] is what it saw. [alone] says
 * whether the screen that this one came over is gone.
 */
@Composable
fun MeasuresScreen(last: Measured?, alone: () -> Boolean, record: () -> Unit, close: () -> Unit) = Page(stringResource(R.string.measures), close) {
    BackHandler(onBack = close)
    val theme = LocalTheme.current
    val locale = LocalConfiguration.current.locales[0]
    Card {
        Say(last?.theme ?: theme.look.label(locale.language), Type.Head)
        Say("myGlass ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE}", Type.Small, theme.soft)
        PhoneFacts(last, locale, alone)
        if (last != null) MovementFacts(last, locale)
    }
    Card {
        Say(stringResource(R.string.measure_how), Type.Small)
        Chips { PillButton(stringResource(R.string.measure_record), main = true, onClick = record) }
        Say(stringResource(R.string.measure_words), Type.Small, theme.soft)
    }
}

/** The screen as it is now, what it can do, and the memory myGlass has once this page is [alone] over the Home. */
@Composable
private fun PhoneFacts(last: Measured?, locale: Locale, alone: () -> Boolean) {
    val context = LocalContext.current
    val display = context.display ?: return
    // It slows down by itself when nothing moves, and speeds up under a finger.
    val rate by produceState(display.refreshRate) {
        while (true) {
            value = display.refreshRate
            delay(500)
        }
    }
    val pixels = display.mode.physicalWidth * display.mode.physicalHeight
    val memory by produceState<Memory?>(null, last) {
        // Once the screen that this one came over is gone, however long it takes: Aspetto is still there under it while
        // it goes, with the wallpaper of every theme in small, and those would be counted with the one of the Home.
        snapshotFlow(alone).first { it }
        value = withContext(Dispatchers.Default) { memoryOf(context, pixels) }
    }
    Fact(stringResource(R.string.measure_now), hertz(rate.roundToInt()))
    Fact(stringResource(R.string.measure_rates), display.rates.map { it.roundToInt() }.distinct().joinToString(", ", postfix = " Hz"))
    Fact(
        stringResource(R.string.measure_adaptive),
        stringResource(
            when (display.adaptive) {
                true -> R.string.measure_yes
                false -> R.string.measure_no
                null -> R.string.measure_unknown
            },
        ),
    )
    val held = memory
    Fact(
        stringResource(R.string.measure_memory),
        when {
            held == null -> ""
            // Android did not say what the pictures take: then it is not in the first number either.
            held.pictures == 0 -> "${held.all.grouped(locale)} MB"
            else -> stringResource(R.string.measure_memory_value, held.all.grouped(locale), held.pictures.grouped(locale))
        },
    )
    // Where it goes: what myGlass keeps, and the rest of what Android counts.
    val shares = held?.shares ?: return
    for ((kind, name) in listOf(Keeps.Wallpaper to R.string.measure_wallpaper, Keeps.Icons to R.string.measure_icons, Keeps.Photos to R.string.measure_photos)) {
        val those = shares.kept.getValue(kind)
        // Most Homes have no photo in a widget.
        if (those.count > 0 || kind != Keeps.Photos) {
            Fact(stringResource(name), context.resources.getQuantityString(R.plurals.measure_kept_value, those.count, those.mega.grouped(locale), those.count.grouped(locale)))
        }
    }
    val rest = shares.rest
    val screens = shares.screens
    if (rest != null && screens != null) {
        Fact(stringResource(R.string.measure_rest), context.resources.getQuantityString(R.plurals.measure_rest_value, screens, rest.grouped(locale), screens.grouped(locale)))
        // Nothing says what it is made of: what it can be, and how old the number it comes from.
        Say(stringResource(R.string.measure_rest_detail), Type.Small, LocalTheme.current.soft)
    }
}

@Composable
private fun MovementFacts(last: Measured, locale: Locale) {
    val moved = last.movement
    Say(stringResource(R.string.measure_taken), Type.Head)
    if (moved.frames == 0) return Say(stringResource(R.string.measure_still), Type.Small)
    fun time(milliseconds: Float) = String.format(locale, "%.1f ms", milliseconds)
    Fact(stringResource(R.string.measure_frames), moved.frames.grouped(locale))
    Fact(stringResource(R.string.measure_late), "${moved.late.grouped(locale)} (${(moved.late * 100f / moved.frames).roundToInt()}%)")
    Fact(stringResource(R.string.measure_usual), time(moved.usual))
    Fact(stringResource(R.string.measure_most), time(moved.most))
    Fact(stringResource(R.string.measure_worst), time(moved.worst))
    Fact(stringResource(R.string.measure_chip), time(moved.chip))
    Fact(stringResource(R.string.measure_pace), moved.paces.take(3).joinToString("  ") { "${hertz(it.rate)} ${(it.share * 100).roundToInt()}%" }.ifEmpty { "–" })
    Fact(stringResource(R.string.measure_homes), last.work.homes.grouped(locale))
    Fact(stringResource(R.string.measure_tiles), last.work.tiles.grouped(locale))
    Fact(stringResource(R.string.measure_panes), last.work.panes.grouped(locale))
    Fact(stringResource(R.string.measure_shaders), last.work.shaders.grouped(locale))
}

/** A number and what it is, on one line: they all have to be in one picture. */
@Composable
private fun Fact(name: String, value: String) = Row(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) { },
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Say(name, Type.Small, LocalTheme.current.soft, Modifier.weight(1f))
    Say(value, Type.Small.copy(fontWeight = FontWeight.SemiBold), align = TextAlign.End)
}

private fun hertz(rate: Int) = "$rate Hz"

private fun Int.grouped(locale: Locale): String = NumberFormat.getIntegerInstance(locale).format(this)

/**
 * Debug builds only, from the command line: the megabytes that Android is taken to count as pictures where it counts
 * none, as in an emulator. For the picture that the CI takes of this page with all its lines.
 */
@Volatile
var picturesTold: Int? = null

/** In MB: [all] that myGlass has, and what of it is [pictures] ready for the screen; and where that goes. */
private class Memory(val all: Int, val pictures: Int, val shares: Shares)

/** Reads it all, on a screen of so many [pixels]: not something to do on the main thread. */
private fun memoryOf(context: Context, pixels: Int): Memory {
    fun Debug.MemoryInfo.mega(what: String) = (getMemoryStat("summary.$what")?.toIntOrNull() ?: 0) / 1024
    val own = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }
    // What nobody has any more is not kept: without this the themes that Aspetto showed a moment ago would still count.
    Runtime.getRuntime().gc()
    val kept = Held.now()
    val pictures = own.mega("graphics")
    if (pictures > 0) return Memory(own.mega("total-pss"), pictures, sharesOf(kept, pictures, pixels))
    // On most phones an app may not ask what its pictures take, and Android tells it, as it was up to five minutes ago.
    val told = picturesTold
        ?: context.getSystemService(ActivityManager::class.java).getProcessMemoryInfo(intArrayOf(Process.myPid())).firstOrNull()?.mega("graphics") ?: 0
    return Memory(own.mega("total-pss") + told, told, sharesOf(kept, told, pixels))
}

/** The page has to be gone, and the word that says that this has begun must be there already: both are frames too. */
private const val AWAY = 600L
private const val TOLD = 200L
private const val SECONDS = 10_000L

/**
 * Looks at all that [window] draws for ten seconds, and says so on the screen. Then it gives it to [done]: when the
 * Home is on the screen, if an app was opened in the meantime.
 */
@Composable
fun Measuring(window: Window, done: (Measured) -> Unit) {
    val name = LocalTheme.current.look.label(LocalConfiguration.current.locales[0].language)
    val display = LocalContext.current.display
    val haptics = LocalHapticFeedback.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val give by rememberUpdatedState(done)
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(window) {
        delay(AWAY)
        on = true
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        delay(TOLD)
        val recorder = Recorder(window)
        recorder.start()
        val frames = try {
            delay(SECONDS)
            recorder.frames()
        } finally {
            recorder.stop()
        }
        val measured = Measured(name, movementOf(frames, display?.rates.orEmpty()), recorder.work)
        on = false
        lifecycle.withResumed { give(measured) }
    }
    if (on) Recording()
}

/** Under the status bar, where the Home has nothing. It stands still: a frame drawn for it would be one of those counted. */
@Composable
private fun Recording() = Row(
    Modifier.fillMaxWidth().statusBarsPadding().height(16.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.size(6.dp).background(Color(0xFFE5484D), CircleShape))
    Spacer(Modifier.width(5.dp))
    Say(stringResource(R.string.measure_recording), Type.Label, LocalTheme.current.onWallpaper)
}

/** Writes down each frame that [window] draws, on a thread of its own, and what myGlass does for them. */
private class Recorder(private val window: Window) : Window.OnFrameMetricsAvailableListener {
    private val thread = HandlerThread("measures").apply { start() }
    private val handler = Handler(thread.looper)

    /** Only for that thread. */
    private val seen = ArrayList<Frame>()
    private var before = done()

    /** What was done from [start] to [stop]. */
    var work = Work(0, 0, 0, 0)
        private set

    fun start() {
        Count.on = true
        GlassCount.on = true
        before = done()
        window.addOnFrameMetricsAvailableListener(this, handler)
    }

    fun stop() {
        window.removeOnFrameMetricsAvailableListener(this)
        work = done() - before
        Count.on = false
        GlassCount.on = false
        thread.quitSafely()
    }

    override fun onFrameMetricsAvailable(window: Window, metrics: FrameMetrics, missed: Int) {
        // The first frame of a window that comes back to the screen has everything to do, and nobody sees it wait.
        if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return
        seen += Frame(
            metrics.getMetric(FrameMetrics.VSYNC_TIMESTAMP),
            metrics.getMetric(FrameMetrics.TOTAL_DURATION),
            metrics.getMetric(FrameMetrics.DEADLINE),
            metrics.getMetric(FrameMetrics.GPU_DURATION),
        )
    }

    suspend fun frames(): List<Frame> = suspendCancellableCoroutine { wait -> handler.post { wait.resume(ArrayList(seen)) } }

    private fun done() = Work(Count.homes, Count.tiles, GlassCount.panes, GlassCount.shaders)
}
