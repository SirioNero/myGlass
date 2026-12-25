package io.github.sirionero.myglass.ui

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * One frame, in nanoseconds: when it was begun, how long it [took], how long it might have taken to be in time, and for
 * how much of it the graphics chip was at work.
 */
class Frame(val at: Long, val took: Long, val could: Long, val chip: Long)

/** A pace at which frames came, in times a second, and how many of them came at it, from 0 to 1. */
data class Pace(val rate: Int, val share: Float)

/** Some seconds of a screen in a few numbers. The times are those of one frame, in milliseconds. */
data class Movement(
    val frames: Int,
    /** Those that were not ready when they had to be: what an eye sees as a jerk. */
    val late: Int,
    val usual: Float,
    /** What 95 frames in 100 don't go over. */
    val most: Float,
    val worst: Float,
    val chip: Float,
    /** The one of most of the frames first. */
    val paces: List<Pace>,
)

/** What [frames] say of a screen that can go at these [rates]. */
fun movementOf(frames: List<Frame>, rates: List<Float>): Movement {
    val took = frames.map { it.took }.sorted()
    return Movement(
        frames = frames.size,
        // Android doesn't always say how long a frame may take.
        late = frames.count { it.could > 0 && it.took > it.could },
        usual = took.holding(0.5f),
        most = took.holding(0.95f),
        worst = took.holding(1f),
        chip = frames.map { it.chip }.sorted().holding(0.5f),
        paces = pacesOf(frames.map { it.at }.sorted().zipWithNext { one, next -> next - one }, rates),
    )
}

/** What this [part] of a list in order doesn't go over, in milliseconds. */
private fun List<Long>.holding(part: Float): Float = if (isEmpty()) 0f else this[(ceil(size * part).toInt() - 1).coerceIn(indices)] / 1e6f

/** Longer than this between two frames, and nothing was moving: at the slowest of paces there are three in it. */
private const val STILL = 100_000_000L

/**
 * At what paces frames came that are these [gaps] apart, in nanoseconds: at one of the [rates] of the screen, or at a
 * half, a third or a quarter of its highest, where it falls when it waits for frames that are late. The time between two
 * movements isn't a slow movement, and doesn't count.
 */
fun pacesOf(gaps: List<Long>, rates: List<Float>): List<Pace> {
    val moving = gaps.filter { it in 1..STILL }
    val most = rates.maxOrNull() ?: return emptyList()
    val known = (rates + listOf(2, 3, 4).map { most / it }).map { it.roundToInt() }.filter { it > 0 }.distinct()
    return moving
        .groupingBy { gap -> known.minBy { abs(ln(it * (gap / 1e9))) } }
        .eachCount()
        .map { (rate, count) -> Pace(rate, count.toFloat() / moving.size) }
        .sortedByDescending { it.share }
}

/** What myGlass has done to draw its frames: how many times the Home and its tiles were composed, panes drawn, shaders compiled. */
data class Work(val homes: Int, val tiles: Int, val panes: Int, val shaders: Int) {
    operator fun minus(before: Work) = Work(homes - before.homes, tiles - before.tiles, panes - before.panes, shaders - before.shaders)
}

/** What a picture that myGlass keeps is for: the wallpaper and its copies, the icons of the apps, the photos in the widgets. */
enum class Keeps { Wallpaper, Icons, Photos }

/** So many pictures, and what they take, in bytes. */
data class Pictures(val count: Int, val bytes: Long) {
    /** In MB. Pictures that take less than one are not said to take nothing. */
    val mega: Int get() = if (bytes <= 0) 0 else megas(bytes).coerceAtLeast(1)
}

/**
 * Where the memory of the pictures goes. [kept] is what myGlass keeps itself, of each kind. The [rest], in MB, is what it
 * doesn't keep: of what Android counts as pictures ready for the screen, all that isn't one of those. It is what myGlass
 * is drawn on, which is as large as the screen and more than one, and what the graphics card made on the way and has not
 * let go yet. [screens] says it in pictures as large as the screen. Both are null when Android doesn't say.
 */
data class Shares(val kept: Map<Keeps, Pictures>, val rest: Int?, val screens: Int?)

/**
 * The shares of the [graphics] MB that Android counts, 0 when it doesn't say, on a screen of so many [pixels]. A picture
 * that is kept and drawn is on the graphics card too, as large: that much of what Android counts is not the rest.
 */
fun sharesOf(kept: Map<Keeps, Pictures>, graphics: Int, pixels: Int): Shares {
    val all = Keeps.entries.associateWith { kept[it] ?: Pictures(0, 0) }
    if (graphics <= 0) return Shares(all, null, null)
    val rest = (graphics - megas(all.values.sumOf { it.bytes })).coerceAtLeast(0)
    // Four bytes a pixel.
    val screen = pixels * 4L
    return Shares(all, rest, if (screen > 0) (rest * MEGA / screen.toDouble()).roundToInt() else null)
}

private const val MEGA = 1024L * 1024L

private fun megas(bytes: Long): Int = (bytes / MEGA.toDouble()).roundToInt()

/**
 * Counts what the Home composes, while it is being measured. All the rest of the time [on] is false, and to look at that
 * is all it costs.
 */
object Count {
    var on = false
    var homes = 0
        private set
    var tiles = 0
        private set

    fun home() {
        if (on) homes++
    }

    fun tile() {
        if (on) tiles++
    }
}
