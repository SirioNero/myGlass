package io.github.sirionero.myglass.home

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import io.github.sirionero.myglass.ui.Motion

/**
 * The button of the search on the Home, or its field, as it is while nothing moves: its [glass], in the pixels of the
 * screen, and what is written on it, so far from the left edge of that: the [sign], and the word "Search" in letters so
 * [large]. The sign is a [lens] so large, which the field has too, or the pages of the Home where that is zero.
 */
@Immutable
data class Rest(val glass: Rect, val sign: Float, val word: Float, val large: Float, val lens: Float)

/**
 * One step of the search on its way from its [button] to its [field], or back, with the [Sheet] so [open]. Nothing else
 * says where things are, whoever moves it. There is one pane of glass, that takes the place of one that is still and gives
 * it back: at both ends it is that very one, and where a spring goes past the end it stays there.
 *
 * In the first quarter, while the Home goes, what is on the button gives way to what is in the field. Both begin with the
 * word "Search": it is one word, that gets larger on its way from the place it has in the one to that in the other, and so
 * does the lens, by as much as it has to and not as the letters. Where one reads from the right they are at the two ends of
 * the glass, and each keeps to its own ([mirrored]). And with something [written] in the field that has another word there.
 */
class Passage(private val button: Rest, private val field: Rest, open: Float, private val mirrored: Boolean = false, private val written: Boolean = false) {
    val part: Float = open.coerceIn(0f, 1f)

    /**
     * It gets wide early and arrives softly. Its top edge goes along a line: whoever pulls the field down has it under the
     * finger point by point, if the way of the finger is as long as this one.
     */
    val glass: Rect = when (part) {
        0f -> button.glass
        1f -> field.glass
        else -> {
            val wide = 1f - (1f - part) * (1f - part)
            val top = between(button.glass.top, field.glass.top, part)
            Rect(
                between(button.glass.left, field.glass.left, wide),
                top,
                between(button.glass.right, field.glass.right, wide),
                top + between(button.glass.height, field.glass.height, part),
            )
        }
    }

    /** How far what is on the button has turned into what is in the field. */
    val turned: Float = (part / Motion.HOME_GONE).coerceAtMost(1f)

    /**
     * How much there is to see of the word on the button and of its sign; and of what is written in the field and of its
     * lens. What is the same thing in both turns from the one into the other: that of the field comes over that of the
     * button, which goes only then, so it is never paler than in the field. And it waits for the glass to be a little wider,
     * or what follows that word there would be cut by the edge. The pages of the Home and the lens are not the same, nor are
     * two words that differ or are each at its own end: one over the other nobody would read either of them, and the first
     * has nearly gone before the second comes.
     */
    val leaves: Float = leaving(same = sameWord)
    val comes: Float = coming(same = sameWord)
    val signLeaves: Float = leaving(same = hasLens)
    val lensComes: Float = coming(same = hasLens)

    /**
     * What is on the button: how far from the left edge of the glass its word is, and how many times as large as there, and
     * the same of its sign. By the end that word is as wide as the one in the field, which has thinner letters.
     */
    val word: Float = if (mirrored) button.word else turning(button.word, field.word)
    val larger: Float = letters / button.large * (if (mirrored) 1f else between(1f, THINNER, turned))
    val sign: Float = if (hasLens) turning(button.sign, field.sign) else word - (button.word - button.sign) * larger
    val signLarger: Float = if (hasLens) lensLarge / button.lens else larger

    /**
     * What is written in the field: how much farther to the right than in its place its word is, and how many times as large,
     * around the place where that begins. And the same of its lens, from there on.
     */
    val across: Float = if (mirrored) glass.right - field.glass.right else (glass.left - field.glass.left) + (word - field.word)
    val smaller: Float = if (mirrored) 1f else letters / field.large
    val lens: Float = if (hasLens) (sign - word) / smaller - (field.sign - field.word) else 0f
    val lensSmaller: Float = if (hasLens) lensLarge / field.lens / smaller else 1f

    /**
     * The sign at the end of the field: how much there is to see of it, and how much farther to the right it is than the
     * words would have it, which begin at the other end. It hangs from its own end of the glass, and comes once that is
     * wide enough to have it whole: with the words it would come out from under the edge, cut in two.
     */
    val ends: Float = ((part - Motion.FIELD_WIDE) / (Motion.FIELD_NEAR - Motion.FIELD_WIDE)).coerceIn(0f, 1f)
    val end: Float = if (mirrored) field.glass.width - glass.width else glass.width - field.glass.width

    /** How much lower than in its place the field is, and all that hangs from it; and how much there is to see of that. */
    val lower: Float = glass.top - field.glass.top
    val under: Float = ((part - Motion.FIELD_NEAR) / (1f - Motion.FIELD_NEAR)).coerceIn(0f, 1f)

    private val letters get() = if (mirrored) button.large else turning(button.large, field.large)
    private val lensLarge get() = turning(button.lens, field.lens)
    private val hasLens get() = button.lens > 0f && !mirrored
    private val sameWord get() = !mirrored && !written

    // Of what is the same: in the first half of this the second comes over the first, and in the other half that goes.
    private val over get() = ((turned - WAITS) / (1f - WAITS)).coerceAtLeast(0f)
    private fun leaving(same: Boolean) = if (same) (2f - 2f * over).coerceAtMost(1f) else (1f - turned / APART).coerceAtLeast(0f)
    private fun coming(same: Boolean) = if (same) (2f * over).coerceAtMost(1f) else (1f - (1f - turned) / APART).coerceAtLeast(0f)

    private fun turning(from: Float, to: Float) = if (turned == 1f) to else between(from, to, turned)
}

/** The part of its turning that one of two different things has for itself: a little more than half, or there would be a moment with nothing. */
private const val APART = 0.6f

/** And how much of it goes by before what is the same begins to be the one in the field. */
private const val WAITS = 0.3f

/** How wide the word on the button is in the end, to be as wide as in the field, which has thinner letters: a hundredth less, in both languages. */
private const val THINNER = 0.99f

/**
 * Whether the keyboard has gone by itself, as it does with Android's way back: while it is up that one is for it. A search
 * with nothing written in it has nothing left to do then, and goes with it.
 *
 * It is something that happens, and not how things are: a keyboard that has not come yet has not gone. And a finger that
 * begins the gesture has the keyboard already: Android says at once that it is going, takes it down by a tenth at most, and
 * brings it back up when the finger thinks better of it. So it has gone only once a good part of it is out of the way.
 *
 * Nor has it gone when another one takes its place, as with the key for that or the one that listens: Android has none on
 * the screen for as long as the other needs to come. But it says which one is [chosen] before it takes the first away.
 */
class KeyboardGone(private val chosen: () -> String?) {
    /** How high it was as long as it was meant to be there, for somebody who writes; else zero. */
    private var stood = 0

    /** Which one it is, as Android had it when it came, and how high it was going to be. */
    private var which: String? = null
    private var high = 0

    /**
     * To be told each time that one of these changes: how high the keyboard is going to be, [to], how high it is [now], and
     * whether somebody is [writing], with the caret in the field and the window in front of the others. Who sends the
     * keyboard away for a reason of their own takes the caret away first, and then this says nothing.
     */
    fun look(to: Int, now: Int, writing: Boolean): Boolean {
        if (to > 0 && to != high) which = chosen()
        high = to
        if (!writing) {
            stood = 0
        } else if (to > 0) {
            stood = now
        } else if (now < stood * Motion.KEYBOARD_GONE) {
            stood = 0
            return chosen() == which
        }
        return false
    }
}

/** What a touch does that nothing in the search has taken. */
enum class Untaken { Nothing, Keyboard, Close }

/**
 * A touch at the height [at], on the search alone, whose last thing [ends] there, with a [strip] under it. Down to the end
 * of that strip, all across the screen, it was for something that it has missed by little, and does nothing. Farther down
 * there is only the veil: that closes the search, and what is written goes with it. So with the [keyboard] there, and
 * something [written], the first touch only sends the keyboard away, as Android's way back does.
 */
fun untaken(at: Float, ends: Float, strip: Float, written: Boolean, keyboard: Boolean): Untaken = when {
    at <= ends + strip -> Untaken.Nothing
    written && keyboard -> Untaken.Keyboard
    else -> Untaken.Close
}

/**
 * Whether a finger that came [down] then is the second touch of somebody who touched twice, [within] so long, what opens
 * the search or what closes it, which was [asked] for by the first. The second one was for the same thing, and not for what
 * has come under it meanwhile.
 */
fun twice(down: Long, asked: Long, within: Long): Boolean = down - asked < within
