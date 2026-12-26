package io.github.sirionero.myglass.home

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.scrollByOffset
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.springTo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.exp

/** Where the list of the apps comes from: below, behind a finger that goes up, or above, as the search, with one that goes down. */
enum class From { Below, Above }

/** How open the list is, from 0 to 1, and where it comes from. */
data class Pulled(val open: Float, val from: From)

/**
 * Where a finger that moves [by] pixels, downwards if more than zero, takes a list that is [now] there. The two ways
 * are one line under the finger, with the closed Home in the middle: over it the list comes up from below, all there
 * after [up] pixels, under it the search comes down from above, all there after [down]. So a finger that changes its
 * mind goes from one to the other through the Home. With [only] it can't: the line ends at the closed Home.
 */
fun dragged(now: Pulled, by: Float, up: Float, down: Float, only: From? = null): Pulled {
    val to = by + if (now.from == From.Below) -now.open * up else now.open * down
    val from = only ?: if (to < 0f) From.Below else if (to > 0f) From.Above else now.from
    val open = if (from == From.Below) -to / up else to / down
    // At the end of the line the finger goes on alone. A list caught a little past its place, where its spring had
    // carried it, doesn't jump back.
    return Pulled(open.coerceIn(0f, maxOf(1f, now.open)), from)
}

/**
 * Whether a list let go at [speed] pixels a second, downwards if more than zero, ends open: the nearer end to where the
 * finger would have taken it, had it gone on for a moment. Faster than [flick] that moment is worth half of the way: the
 * finger has decided, wherever the list is. Left by a finger that stands still, the list is where it is.
 */
fun opens(at: Pulled, speed: Float, flick: Float): Boolean {
    val towards = if (at.from == From.Below) -speed else speed
    return at.open.coerceAtMost(1f) + towards / flick / 2 > 0.5f
}

/**
 * How much of the search there still is for a finger that pulls it away. From the field down to its button there are [away]
 * pixels, many more than a finger has to go: what decides is the way of the finger, [down] pixels as when it opened it, and
 * not how near to its button the field has got.
 */
fun felt(open: Float, away: Float, down: Float): Float = maxOf(0f, 1f - (1f - open) * away / down)

/**
 * What is seen of a spring that arrives with a rush: a little past its place it goes on as it is, and never farther
 * than [most], however fast the finger was.
 */
fun eased(value: Float, most: Float = 0.03f): Float = if (value <= 1f) maxOf(value, 0f) else 1f + most * (1f - exp((1f - value) / most))

/**
 * The list of the apps, as something a finger moves. All that moves is in [open], which is read only where things are
 * placed and drawn: nothing is composed again while a finger or a spring moves it. What is read elsewhere, [out],
 * [wanted] and [typing], changes once for each opening. [focus] can change with every step of a finger.
 *
 * [up] and [down] are the two ways in pixels, [flick] the speed in pixels a second. [stir] is told each time that it sets
 * off by itself, also with no finger on the screen. [tick] is felt by the finger when what it does has changed what will
 * happen.
 */
@Stable
class Sheet(
    private val scope: CoroutineScope,
    val up: Float,
    val down: Float,
    private val flick: Float,
    private val clock: () -> Long = System::nanoTime,
    private val stir: () -> Unit = {},
    private val tick: () -> Unit = {},
) {
    /** From 0, closed, to 1; a little over it for a moment when it arrives with a rush. */
    var open by mutableFloatStateOf(0f)
        private set
    var from by mutableStateOf(From.Below)
        private set

    /**
     * What is out is the search and nothing else, and not the list of the apps. The way it came in says so, and it stays
     * so until it is closed: on its way out nothing is laid out again.
     */
    var focus by mutableStateOf(false)
        private set

    /** How much there is to see of a list that comes up from below, and how far under its place it is, in pixels. */
    val listed: Float get() = ((open - Motion.HOME_GONE) / (Motion.LIST_THERE - Motion.HOME_GONE)).coerceIn(0f, 1f)
    val below: Float get() = (1f - open) * up

    /**
     * How much there is to see of the Home behind it, that is gone as the list begins to be seen. The search sets off from the
     * middle of that Home and goes up over its icons: for it they give way sooner, most of them in its first steps.
     */
    val behind: Float
        get() {
            val left = (1f - open / Motion.HOME_GONE).coerceIn(0f, 1f)
            return if (focus) left * left else left
        }

    /** How much of the search there is, from 0 to 1 and never past it, when that is what is out. */
    val searched: Float get() = if (focus) open.coerceAtMost(1f) else 0f

    /** There is some of it: its button is not on the Home, but on its way to be the field, or there. Never the two of them. */
    val travels: Boolean get() = focus && open > 0f

    /** And it is on its way back by itself, with the Home in front of it already. */
    val returns: Boolean get() = focus && out && !held && !wanted

    /** When the search was last asked to open or to close without a finger, in the time of the touches; or something in it [gaveWay]. */
    var asked = 0L
        private set

    /**
     * How far the search has to go down to become its button again, in pixels: how far a finger takes it that pulls it away.
     * The Home says it, which knows where the two are. Said while something is out, it counts from the next time.
     */
    var away = up

    /** Some of it is on the screen, even a little. */
    var out by mutableStateOf(false)
        private set

    /** Open, or on its way to be: whose the touches are, and what a screen reader finds. */
    var wanted by mutableStateOf(false)
        private set

    /** In the finger's hands. */
    var held by mutableStateOf(false)
        private set

    /**
     * That finger has brought it down, even a little: it is taking it away. One that goes up is not, also with a search that has
     * not quite arrived, the last of whose way nobody sees.
     */
    var lowered by mutableStateOf(false)
        private set

    /** Opened to search: the keyboard comes with it. */
    var typing by mutableStateOf(false)
        private set

    /** What scrolls the apps in the list is a finger, which in the end lets go, and not a wheel or a key: see [whoScrolls]. */
    var finger = true

    /**
     * What is found for the words that are written is in it, in the place of the apps. A finger that scrolls it says itself
     * when it lets go of the sheet, but not once what it was scrolling is gone, with the words: then the sheet is let go here.
     */
    var found = false
        set(now) {
            field = now
            if (!now && scrolled) letGo(0f)
        }

    /** The finger that has it is on what scrolls in it. */
    private var scrolled = false

    private var moving: Job? = null
    private var speed = 0f
    private var only: From? = null
    private var told = false

    /**
     * A finger has come while the search was going away by itself, and has the closed Home as soon as that is back. The spring
     * gives it when it arrives: whatever stops that spring ends the wait with it.
     */
    private var waits = false

    /** [away] as it was when what is out came out, and how long its line from below is: the search has a way of its own. */
    private var far = up
    private val rise: Float get() = if (focus) far else up

    /** What decides, if it is let go here. */
    private val left: Float get() = if (focus && from == From.Below) felt(open, far, down) else open

    /**
     * A finger takes hold of it, wherever it is, moving or not.
     *
     * Not of the search that goes away by itself: who closes it and goes on at once wants the Home, and what a finger brings
     * from there, and would find the search in its hands, on its way back and with no keyboard. That finger waits for it to be
     * gone, and has the closed Home then, without having to be lifted.
     *
     * On the closed Home the finger brings the list if it goes up and the search if it goes down. This is the one place
     * that says what pulling the Home down does: with [From.Below] here in the place of null, that way of the finger
     * brings nothing, and is free for something else, such as the notifications.
     */
    fun take() = take(false)

    private fun take(scrolls: Boolean) {
        scrolled = scrolls
        waits = focus && !wanted && from == From.Below && open > 0f
        if (waits) return
        moving?.cancel()
        speed = 0f
        held = true
        lowered = false
        only = if (open <= 0f) null else from
        if (only == null) far = away
        told = wanted
    }

    /** The finger moves [by] pixels, and the list with it. Returns how many of them it took. */
    fun drag(by: Float): Float {
        // Sent away from under the finger, by the Home button: that finger has nothing any more.
        if (!held) return 0f
        val before = Pulled(open, from)
        // From the closed Home it is the list that comes from below, also under a finger that has just brought the search.
        val rise = if (only == null) up else rise
        val to = dragged(before, by, rise, down, only)
        open = to.open
        from = to.from
        // From the closed Home, where it can still change its mind.
        if (only == null) focus = open > 0f && from == From.Above
        out = out || open > 0f
        if (from == From.Below && open < before.open) lowered = true
        tell(left > 0.5f)
        return along(to, rise) - along(before, rise)
    }

    /** The finger is gone, at [speed] pixels a second, downwards if more than zero. */
    fun letGo(speed: Float) {
        waits = false
        if (!held) return
        val to = opens(Pulled(left, from), speed, flick)
        tell(to)
        // In its place the search has nothing under that finger that could go on by itself, as the apps of the list do, and
        // no more has the list once something is written in it: thrown up from there it would all jump.
        val still = to && open >= 1f && (focus || found)
        val at = if (still) 0f else if (from == From.Below) -speed / rise else speed / down
        if (to && from == From.Above) {
            typing = true
            focus = true
            // From here on it is one search, whoever has opened it: the next finger has it on the way it is pulled away.
            from = From.Below
        }
        go(to, at)
    }

    /** Opens it without a finger; to [search], and to [type] with the keyboard. */
    fun open(search: Boolean, type: Boolean = search) {
        val does = held || !wanted
        // The other one is still going away, and is let go there: this one comes from the closed Home, as it always does.
        // One that is open stays what it is.
        if (!wanted && focus != search) {
            moving?.cancel()
            place(0f)
        }
        if (open <= 0f) {
            focus = search
            far = away
        }
        from = From.Below
        if (type) typing = true
        if (does && search && focus) asked = clock() / 1_000_000
        go(true, speed)
    }

    /** What was touched in it is gone, and there is something else in its place, which a second touch is not for: see [twice]. */
    fun gaveWay() {
        asked = clock() / 1_000_000
    }

    fun close() {
        if (!wanted && !out) return
        if (focus && (held || wanted)) asked = clock() / 1_000_000
        go(false, speed)
    }

    /**
     * Open at once and in its place, with nothing to see on the way there: who was sent away from it to a page of Android
     * finds it as it was. To [search] or with all the apps, and to [type] with the keyboard.
     */
    fun reopen(search: Boolean, type: Boolean) {
        moving?.cancel()
        held = false
        wanted = true
        typing = type
        focus = search
        far = away
        place(1f)
    }

    /** Closed at once, with nothing to see: what covers the screen now is not the Home. */
    fun shut() {
        moving?.cancel()
        held = false
        wanted = false
        typing = false
        place(0f)
    }

    /** Where the finger would be on its line, which is so long from below: see [dragged]. */
    private fun along(at: Pulled, rise: Float) = if (at.from == From.Below) -at.open * rise else at.open * down

    private fun tell(will: Boolean) {
        if (will == told) return
        told = will
        tick()
    }

    /** At one of its two ends. Open, it is the same wherever it came from, and leaves the way it is pulled away: down. */
    private fun place(end: Float) {
        speed = 0f
        open = end
        from = From.Below
        out = end > 0f
        if (!out) focus = false
    }

    private fun go(to: Boolean, at: Float) {
        moving?.cancel()
        stir()
        held = false
        waits = false
        wanted = to
        out = true
        if (!to) typing = false
        // At once, as far as the first wait for a frame: the list is never seen between the finger and the spring.
        // A defect, on purpose: with the movements taken away it moves all the same.
        val still = scope.coroutineContext[androidx.compose.ui.MotionDurationScale]?.scaleFactor == 0f
        val slow = object : androidx.compose.ui.MotionDurationScale {
            override val scaleFactor = 3f
        }
        moving = scope.launch(if (still && focus) slow else kotlin.coroutines.EmptyCoroutineContext, CoroutineStart.UNDISPATCHED) {
            springTo(open, if (to) 1f else 0f, if (to && focus) Motion.SearchSettle else Motion.Settle, at, clock()) {
                open = eased(value)
                speed = velocity
                // Closed is closed: the spring doesn't swing back from there.
                if (!to && value <= 0f) cancelAnimation()
            }
            place(if (to) 1f else 0f)
            if (waits) take(scrolled)
        }
    }

    /**
     * The same finger, when it is the apps in the list that it scrolls. With the list in its place they scroll as they
     * always do; once they are at their top and the finger goes on down, the list is in its hands, and until the list is
     * back in its place no app scrolls.
     */
    val scroll = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (!finger || source != NestedScrollSource.UserInput || available.y == 0f) return Offset.Zero
            if (!held) {
                if (open > THERE) return Offset.Zero
                take(true)
            }
            if (open >= 1f) return Offset.Zero
            val taken = drag(available.y)
            // Back in its place, what is left of the finger's step is for the apps.
            return Offset(0f, if (open >= 1f) taken else available.y)
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (!finger || source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
            if (!held) take(true)
            drag(available.y)
            return Offset(0f, available.y)
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            waits = false
            if (!held) return Velocity.Zero
            // It was held and is back in its place: the speed is for the apps.
            if (open >= 1f) {
                letGo(0f)
                return Velocity.Zero
            }
            letGo(available.y)
            return available
        }
    }

    private companion object {
        /** So near its place that a finger on the apps wants the apps. */
        const val THERE = 0.97f
    }
}

/**
 * Tells the [sheet] who scrolls what is in here. The wheel of a mouse and the keys of a keyboard scroll it by steps, which
 * Compose gives to [Sheet.scroll] as if they came from a finger, and nothing lets go after the last one: a list that had
 * followed what was left of it would stay there. A finger is so until something else is used: its last steps may come after
 * it was lifted.
 */
fun Modifier.whoScrolls(sheet: Sheet): Modifier = this
    .onPreviewKeyEvent {
        sheet.finger = false
        false
    }
    .pointerInput(sheet) {
        awaitPointerEventScope {
            while (true) {
                val type = awaitPointerEvent(PointerEventPass.Initial).type
                if (type == PointerEventType.Press) sheet.finger = true else if (type == PointerEventType.Scroll) sheet.finger = false
            }
        }
    }

/**
 * For a [list] in the [Sheet]: whoever scrolls it without a finger, as a screen reader, Voice Access or a long
 * screenshot, scrolls only that. They always ask for a whole page, and Compose gives what is left of it at the top to
 * [Sheet.scroll] as if it came from a finger, one that is never lifted: the sheet would stay down there, half away or all.
 */
@Composable
fun Modifier.scrollsAlone(list: ScrollableState): Modifier {
    val scope = rememberCoroutineScope()
    return semantics { scrollsAlone(list, scope) }
}

internal fun SemanticsPropertyReceiver.scrollsAlone(list: ScrollableState, scope: CoroutineScope) {
    scrollBy { _, by -> scope.launch { list.animateScrollBy(by) }; true }
    scrollByOffset { Offset(0f, list.scrollBy(it.y)) }
}
