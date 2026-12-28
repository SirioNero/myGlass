package io.github.sirionero.myglass.ui

import androidx.compose.animation.core.AnimationScope
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.dp

/**
 * How things move, in one place: the ways, the thresholds and the springs of all that answers a finger. What a finger
 * holds goes with it, pixel by pixel; let go, it arrives with a spring that starts at the speed the finger had.
 *
 * Every spring says for itself how near is there: by Compose's own measure, a hundredth, the list of the apps would
 * jump its last three dp.
 */
object Motion {
    /** The way of a finger from the list of the apps closed to the list open. The list goes as far as the finger. */
    val ListWay = 320.dp

    /**
     * The same for the search. What goes as far as this finger is the Home, which it pulls down; the button of the search,
     * let go of, comes up the other way and is the field at the end of it. Pulled away from there it is the field that goes
     * with the finger, along all the way down to its button, and as much of this decides that it goes.
     */
    val SearchWay = 200.dp

    /** A finger that leaves faster than this, in dp a second, has decided, wherever it had got to. */
    val Flick = 1000.dp

    /** The list, let go or sent for: quick to set off, soft to arrive. It opens and closes with this one, and the search closes with it. */
    val Settle: SpringSpec<Float> = spring(dampingRatio = 0.9f, stiffness = 320f, visibilityThreshold = 0.0005f)

    /**
     * The search on its way to be the field, twice as far as the list goes and more. Its glass is never past its place: with
     * a spring that goes there it would stop short. Not on its way back, which takes longer with this one: a finger that
     * goes on with something else waits for the end of that.
     */
    val SearchSettle: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 300f, visibilityThreshold = 0.0005f)

    /**
     * How open the list is when nothing of the Home is left to see, which is where the list begins to show, and when it
     * is all there. A finger can stop anywhere, and two screens of icons half seen, one over the other, are neither:
     * between the two there is the wallpaper alone, for the time of a step.
     */
    const val HOME_GONE = 0.25f
    const val LIST_THERE = 0.5f

    /**
     * How near its place the field of the search is when what is under it begins to be seen: before that it would run after
     * it. The sign at its end is all there by then, and comes from where the glass is wide enough for it.
     */
    const val FIELD_NEAR = 0.85f
    const val FIELD_WIDE = 0.55f

    /**
     * How much of the keyboard is still there when it has gone for good: Android's way back takes it down by a tenth as
     * soon as a finger begins it, and brings it back if that goes no farther.
     */
    const val KEYBOARD_GONE = 0.75f

    /**
     * The keyboard comes back so long after what had sent it away is gone, in milliseconds. By then Android has said if it
     * is for the window of another app that this went.
     */
    const val KEYBOARD_BACK = 120L

    /** Under the last thing that the search alone has: a touch that has missed it by so little doesn't close it. */
    val SearchStrip = 24.dp

    /** How much smaller the Home is by then, as something farther away. */
    const val HOME_BACK = 0.06f

    /** How long a page of ours takes to come over the Home, and the Home to go back behind it. */
    const val OVER = 220

    /** How long a widget takes to come into sight, and the pane under it to come or to go. */
    const val STAND = 220

    /**
     * A Home of the welcome beside the one in the middle is so much smaller, and grows as a finger brings it there. The one in
     * the middle, chosen, becomes the screen with [Settle]: the rest of the page is gone when it has gone [WELCOME_GOES] of
     * the way, and when it has gone [HOME_UNDER] of it the real Home, which is the same and is under it, begins to be seen.
     */
    const val SIDE_HOME = 0.92f
    const val WELCOME_GOES = 1f / 3f
    const val HOME_UNDER = 0.85f

    /** A page of the Home turns when a finger has taken it a third of the way, or throws it. */
    const val PAGE_TURNS = 0.33f
    val Page: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 550f, visibilityThreshold = 0.5f)

    /** A page on its way out is a little smaller and paler, the more the farther it is. */
    const val PAGE_BACK = 0.04f
    const val PAGE_PALE = 0.4f

    /** What is pushed gives way at once, and comes back with a small bounce. */
    val Give: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 1200f, visibilityThreshold = 0.001f)
    val Bounce: SpringSpec<Float> = spring(dampingRatio = 0.55f, stiffness = 700f, visibilityThreshold = 0.001f)

    /** The same, when the finger was only passing, to scroll or to turn the page: no bounce to look at. */
    val Leave: SpringSpec<Float> = spring(dampingRatio = 1f, stiffness = 900f, visibilityThreshold = 0.001f)

    /** How small an icon gets under a finger, and a widget, which has more to move. */
    const val ICON_GIVES = 0.9f
    const val WIDGET_GIVES = 0.97f

    /**
     * How near the middle of an app that is carried has to be to that of another icon, in icons, to go into a folder with
     * it, and how far it can then go before it doesn't any more. Between two icons there is more than one: whoever brings
     * an app to the edge of another, to take its place, stays well out of this.
     */
    const val FOLDER_TAKES = 0.5f
    const val FOLDER_KEEPS = 0.65f

    /**
     * How long, in milliseconds, an app stays there before the slab of the folder comes out from behind the other: one
     * that only goes by, on its way to somewhere else, brings out none.
     */
    const val FOLDER_WAITS = 90L

    /** How large that slab gets, and how small the icon on it by then: as much less than 1 as the slab is more. */
    const val SLAB = 1.22f

    /** How much larger something is while it is carried. */
    const val HELD = 1.07f

    /** And a page of the Home, among the others in "Pages and grid": drawn small, it is still much larger than an icon. */
    const val PAGE_HELD = 1.04f

    /** An app that is let go over a folder gets smaller on its way to its place there. */
    val Arrive: SpringSpec<Float> = spring(dampingRatio = 0.78f, stiffness = 380f, visibilityThreshold = 0.002f)

    /** A folder opens and closes with this one: as quick as the list, and a little livelier, having less of a way to go. */
    val Unfold: SpringSpec<Float> = spring(dampingRatio = 0.82f, stiffness = 360f, visibilityThreshold = 0.0005f)

    /** How far open a folder is when the names of its apps, which are nowhere on a closed one, begin to be seen. */
    const val NAMES_FROM = 0.45f

    /** How far open a large one is when nothing is left of what was in its last place, for the apps that have none of their own. */
    const val TOGETHER = 0.4f

    /** How fast, in dp a second, the apps of a folder scroll by when one of them is carried to the edge. */
    val Brings = 420.dp

    /** What makes room for something else: the apps of an open folder for one that is carried among them. */
    fun <T> makeRoom(near: T): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 480f, visibilityThreshold = near)

    /**
     * "Found myCar" (search/FamilyCard.kt) comes over a Home that has been still for so long, in milliseconds, without a touch.
     * The veil comes and the Home goes back as for the search, with [SearchSettle], and the card with them, from so far under its
     * place; it goes with [Settle].
     */
    const val FOUND_STILL = 1200L
    val FoundFrom = 640.dp

    /** Its two signs set off so long after it, each so far from where it ends, and meet with [Arrive]: the phone ticks then. */
    const val FOUND_SIGNS = 120L
    val FoundApart = 96.dp

    /** How long its button says that it is done, before it goes. */
    const val FOUND_DONE = 600L
}

/** Where a [spring] from 0 to 1 is [ms] milliseconds after it set off, as Compose moves it: for a frame that is stopped there. */
fun along(spring: SpringSpec<Float>, ms: Long): Float =
    if (ms <= 0L) 0f else TargetBasedAnimation(spring, Float.VectorConverter, 0f, 1f).getValueFromNanos(ms * 1_000_000L)

/**
 * When a [spring] from 0 to 1 gets there for the first time, in milliseconds: the signs of the card touch then, and that is
 * known before they set off. One that never does says so with the longest a spring here takes.
 */
fun reaches(spring: SpringSpec<Float>): Long {
    val moves = TargetBasedAnimation(spring, Float.VectorConverter, 0f, 1f)
    return (1L..moves.durationNanos / 1_000_000L).firstOrNull { moves.getValueFromNanos(it * 1_000_000L) >= 1f } ?: (moves.durationNanos / 1_000_000L)
}

/**
 * Takes a value from [from] to [to] with a [spring] that sets off at [speed] a second, from this very moment. The
 * animations of Compose start with the next frame, and what a finger has just let go would stand still for one.
 */
suspend fun springTo(
    from: Float,
    to: Float,
    spring: SpringSpec<Float>,
    speed: Float = 0f,
    now: Long = System.nanoTime(),
    each: AnimationScope<Float, AnimationVector1D>.() -> Unit,
) = AnimationState(from, speed, lastFrameTimeNanos = now).animateTo(to, spring, sequentialAnimation = true, block = each)
