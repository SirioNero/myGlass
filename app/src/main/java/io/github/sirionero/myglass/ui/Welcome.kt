package io.github.sirionero.myglass.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import kotlin.math.abs

/*
 * The rules of the welcome, the first time myGlass opens: which three Homes it shows and in which order, where everything
 * is on this screen, what an answer of Android's says, and how the Home in the middle becomes the screen. WelcomeScreen.kt
 * draws it.
 */

/**
 * The three themes of the welcome, by their ids: a light one, a dark one and one with icons of glass. The others are in
 * Aspetto. The one of the phone's mode is in the middle, with a neighbour on each side.
 */
fun welcomeThemes(dark: Boolean): List<String> = if (dark) listOf("light", "dark", "lagoon") else listOf("lagoon", "light", "dark")

/** The one in front at first: the theme in use, or the one in the middle where that is none of them. */
fun welcomeFirst(themes: List<String>, inUse: String): Int = themes.indexOf(inUse).takeIf { it >= 0 } ?: (themes.size / 2)

/**
 * Where the welcome has what it shows, on a screen [width] by [height] dp with Android's bars [status] and [navigation]
 * high at its ends, and with its [title], its [line] and the [name] under the cards as high as they are laid out: all in dp.
 * From the top: the title, the line, the cards, the name of the one in the middle, the button and "Not now", each at its
 * distance from the one before.
 *
 * A card is a drawing of the whole screen: as high as the room that is left and as wide as the shape of the screen makes it,
 * but never wider than [WIDEST] of the screen, nor lower than [LEAST]. Where there is less room than that the page
 * [scrolls] under the two buttons, which stay at the bottom. Where the card can't take all the room, because it would be too
 * wide, what is left is as much over it as under the name.
 */
class WelcomeLayout(width: Float, height: Float, status: Float, navigation: Float, title: Float, line: Float, name: Float) {
    /** What there is over the cards, from the top of the screen, and under them down to the button. */
    private val over = status + TITLE_TOP + title + LINE_GAP + line + CARD_GAP
    private val under = NAME_GAP + name + BUTTON_GAP

    /** The two buttons, from where the first begins to the bottom of the screen. */
    val buttons = BUTTON + LATER_GAP + BUTTON + BOTTOM + navigation
    private val room = height - over - under - buttons

    val high: Float
    val wide: Float

    init {
        val shape = width / height
        val tall = room.coerceAtLeast(LEAST)
        val most = width * WIDEST
        if (tall * shape > most) {
            wide = most
            high = most / shape
        } else {
            wide = tall * shape
            high = tall
        }
    }

    val scrolls = high > room

    /** Where the cards begin, from the top of what scrolls, which is the top of the screen: with room to spare, half of it is over them. */
    val cardTop = over + ((room - high) / 2).coerceAtLeast(0f)

    /** What scrolls, from the top of the screen down to where the buttons begin: all of it, where nothing does. */
    val scrolled = cardTop + high + under + ((room - high) / 2).coerceAtLeast(0f)

    /**
     * The room that the pager is told to leave between two: the side ones are smaller ([Motion.SIDE_HOME]), and so [APART]
     * from the middle one. On a screen where one is so wide that what it is smaller by is more than that, they touch.
     */
    val spacing = (APART - wide * (1f - Motion.SIDE_HOME) / 2f).coerceAtLeast(0f)

    /** How much of a card beside the middle one is seen at the edge of the screen. */
    val peek = (width - wide) / 2f - APART

    /** How round the corners of a card are, as those of a phone drawn in small ([io.github.sirionero.myglass.home.HomeSketch]). */
    val round = wide * ROUND

    companion object {
        /** Over the title, and between its line and the cards: as in the drawing, the title is nearer to what it is over. */
        const val TITLE_TOP = 26f
        const val LINE_GAP = 4f
        const val CARD_GAP = 24f
        const val NAME_GAP = 14f
        const val BUTTON_GAP = 18f
        const val BUTTON = 40f
        const val LATER_GAP = 12f
        const val BOTTOM = 24f

        /** The lowest a card gets, and the widest, of the width of the screen. */
        const val LEAST = 300f
        const val WIDEST = 0.66f

        /** Between the card in the middle and those beside it. */
        const val APART = 16f

        /** The corners of a phone, of its width. */
        const val ROUND = 0.105f

        /** The strip over the buttons where what scrolls fades out. */
        const val FADES = 24f
    }
}

/** How large a card is, which is so many pages [away] from the middle: those beside it [Motion.SIDE_HOME], and between the two on the way. */
fun sideScale(away: Float): Float = 1f - (1f - Motion.SIDE_HOME) * abs(away).coerceAtMost(1f)

/**
 * How much there is to see of the name of a card so many pages [away] from the middle: all of it there, and nothing from
 * half way, where the name of the next one begins to come. Under the finger the names change as they are drawn.
 */
fun nameSeen(away: Float): Float = (1f - abs(away) * 2f).coerceIn(0f, 1f)

/**
 * The button that makes myGlass the Home, all in dp: as wide as a [card], with all its words if they fit in that ([whole] is
 * how wide they make it), or else the short ones ([short]). With letters as large as Android makes them not even those fit
 * in a card: then it is as wide as they make it, up to all the [room] between the sides of the page. Words cut short don't
 * say what the button does.
 */
fun homeButton(card: Float, room: Float, whole: Float, short: Float): HomeButton =
    if (whole <= card) HomeButton(whole = true, wide = card) else HomeButton(whole = false, wide = buttonWide(card, room, short))

/** What [homeButton] says: whether the button has all its words, and how wide it is. */
data class HomeButton(val whole: Boolean, val wide: Float)

/**
 * How wide the button of the welcome is, in dp, with [words] that make it so wide: as a [card], or as they make it where
 * they don't fit in that, up to all the [room] between the sides of the page. So the short words of [homeButton], and "Start"
 * where myGlass is the Home already: with letters twice as large it wants 163 dp, and a card can be 135.
 */
fun buttonWide(card: Float, room: Float, words: Float): Float = words.coerceAtMost(room).coerceAtLeast(card)

/**
 * Android answers a question that it shows no sooner than this, in milliseconds: nobody sees it come, reads it and says no
 * so fast. A no that comes sooner is one that Android gave by itself, without asking, which it does once "don't ask again"
 * has been ticked and its other button touched. In the emulator, with Android 15 and the app that asks already running,
 * that no came in 230 ms; where that app has to start first it takes longer, and a button that does nothing is worse than
 * Android's page of the Home apps for whoever said no very fast.
 */
const val ANSWERED_UNASKED = 600L

/**
 * For how long, at most, the first picture of the first start waits for the welcome to have its Home in the middle, in
 * milliseconds: Android's own picture of the app stays meanwhile, and no frame of nothing comes before the welcome.
 */
const val FIRST_HELD = 2_000L

/**
 * Whether the answer to "be the Home", [granted] or not, came [after] so many milliseconds without the question: then Android's
 * own page of the Home apps asks, from the welcome as from Aspetto.
 */
fun unasked(granted: Boolean, after: Long): Boolean = !granted && after in 0 until ANSWERED_UNASKED

/**
 * Where the card in the middle is on its way to be the whole screen, [to], from where it was, [from], with [way] of the way
 * gone. Its corners go from [round] to none.
 */
fun grown(from: Rect, to: Rect, way: Float): Rect = lerp(from, to, way.coerceIn(0f, 1f))

fun grownRound(round: Float, way: Float): Float = round * (1f - way.coerceIn(0f, 1f))

/** How much there is to see of all the rest of the page meanwhile: it is gone in the first part of the way ([Motion.WELCOME_GOES]). */
fun restSeen(way: Float): Float = (1f - way / Motion.WELCOME_GOES).coerceIn(0f, 1f)
