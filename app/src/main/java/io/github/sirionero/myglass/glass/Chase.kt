package io.github.sirionero.myglass.glass

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * How far the light has turned from where it is with the phone upright, and how fast it is turning: radians, and
 * radians a second. Two numbers in one, so that a frame of light makes no object.
 */
@JvmInline
internal value class Swing(private val bits: Long) {
    val turn: Float get() = Float.fromBits((bits shr 32).toInt())
    val speed: Float get() = Float.fromBits(bits.toInt())
}

internal fun Swing(turn: Float, speed: Float): Swing =
    Swing((turn.toRawBits().toLong() shl 32) or (speed.toRawBits().toLong() and 0xFFFFFFFFL))

/** How eagerly the light goes after the phone: behind a steady turn it trails by 2 / CHASE seconds. */
internal const val CHASE = 12f

/** How far the phone can turn, in radians of light, without the light following: a hand is never quite still. */
internal const val SLACK = 0.012f

/** The least the light turns, in radians, before the glass is drawn again: less than this nobody can see. */
internal const val STEP = 0.004f

// It stops when it is this near and this slow.
private const val NEAR = 0.003f
private const val SLOW = 0.02f

/**
 * Where the light is headed, given where it was headed ([aim]) and where the phone now says it belongs
 * ([told]). It is pulled along as by a loose string: what stays within [slack] of it, a hand that trembles or
 * a sensor that isn't sure, moves nothing, and so with the phone held still nothing runs.
 */
internal fun pulled(aim: Float, told: Float, slack: Float = SLACK): Float = when {
    told > aim + slack -> told - slack
    told < aim - slack -> told + slack
    else -> aim
}

/**
 * Where a light at [now] is [seconds] later, on its way to [target]: a spring that neither swings past nor
 * lingers, the gentlest way to follow something that keeps moving. Worked out exactly and not step by step,
 * so a long frame ends where the short ones it stands for would have.
 */
internal fun chase(now: Swing, target: Float, seconds: Float, rate: Float = CHASE): Swing {
    if (!(seconds > 0f)) return now
    val away = now.turn - target
    val pull = now.speed + rate * away
    val fade = exp(-rate * seconds)
    return Swing(target + (away + pull * seconds) * fade, (pull - rate * (away + pull * seconds)) * fade)
}

/** Whether the light is where it was going, near enough to stop asking for frames. */
internal fun resting(now: Swing, target: Float): Boolean = abs(target - now.turn) < NEAR && abs(now.speed) < SLOW

/** Whether a light drawn at [shown] has to be drawn again now that it is at [turn]. */
internal fun shows(shown: Float, turn: Float): Boolean = abs(turn - shown) >= STEP

/**
 * The light going after the phone: where it is headed, where it is and where it was last drawn. The sensor
 * says where it belongs ([told]) and the screen how much time went by ([frame]); nothing here knows of either,
 * so what a frame does is the same on the phone and in the tests.
 */
internal class Pursuit {
    private var aim = 0f
    private var swing = Swing(0f, 0f)

    /** Where the light is. */
    val turn: Float get() = swing.turn

    /** Where it was last drawn: the glass is drawn again only when this changes. */
    var shown = 0f
        private set

    /** The phone says the light belongs at [turn]. True if it takes frames to get there. */
    fun told(turn: Float): Boolean {
        aim = pulled(aim, turn)
        return !resting(swing, aim)
    }

    /** [seconds] went by since the frame before. True if the light is not there yet and wants another. */
    fun frame(seconds: Float): Boolean {
        swing = chase(swing, aim, seconds)
        // Only a turn that can be seen: a hand that sways slowly moves the light a few times a second, not at
        // every frame.
        if (shows(shown, swing.turn)) shown = swing.turn
        return !resting(swing, aim)
    }

    /** Nobody is looking: it waits where it is, and sets off from there when it is told again. */
    fun halt() {
        swing = Swing(swing.turn, 0f)
    }

    /** Back where it is with the phone upright. */
    fun reset() {
        aim = 0f
        swing = Swing(0f, 0f)
        shown = 0f
    }
}

/** The light for a phone turned by [turn]: the still one, turned as much round the screen. */
internal fun lightAt(turn: Float): Offset = Offset(
    STILL_LIGHT.x * cos(turn) - STILL_LIGHT.y * sin(turn),
    STILL_LIGHT.x * sin(turn) + STILL_LIGHT.y * cos(turn),
)
