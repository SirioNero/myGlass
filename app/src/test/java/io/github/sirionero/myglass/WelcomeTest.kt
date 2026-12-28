package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Rect
import io.github.sirionero.myglass.glass.squirclePoints
import io.github.sirionero.myglass.home.HOLDS
import io.github.sirionero.myglass.home.PICTURE_WIDE
import io.github.sirionero.myglass.search.MARK
import io.github.sirionero.myglass.ui.ANSWERED_UNASKED
import io.github.sirionero.myglass.ui.HomeButton
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.WelcomeLayout
import io.github.sirionero.myglass.ui.buttonWide
import io.github.sirionero.myglass.ui.grown
import io.github.sirionero.myglass.ui.grownRound
import io.github.sirionero.myglass.ui.homeButton
import io.github.sirionero.myglass.ui.nameSeen
import io.github.sirionero.myglass.ui.restSeen
import io.github.sirionero.myglass.ui.sideScale
import io.github.sirionero.myglass.ui.unasked
import io.github.sirionero.myglass.ui.welcomeFirst
import io.github.sirionero.myglass.ui.welcomeThemes
import io.github.sirionero.myglass.widget.WIDGET_ICON
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

/** The welcome of the first time: its three Homes, where they are on a screen, Android's answer, and the way to the Home. */
class WelcomeTest {
    /** The title, the line and the name under the cards, one line each, as Inter lays them out with the letters of the phone as they come. */
    private fun usual(width: Float, height: Float, status: Float = 52f, navigation: Float = 24f) = WelcomeLayout(width, height, status, navigation, 36f, 20f, 20f)

    @Test
    fun `the theme of the phone's mode is in the middle, with a neighbour on each side`() {
        assertEquals(listOf("lagoon", "light", "dark"), welcomeThemes(dark = false))
        assertEquals(listOf("light", "dark", "lagoon"), welcomeThemes(dark = true))
        for (dark in listOf(false, true)) {
            val themes = welcomeThemes(dark)
            assertEquals(if (dark) "dark" else "light", themes[welcomeFirst(themes, if (dark) "dark" else "light")])
            assertEquals("a light one, a dark one, one with icons of glass", setOf("light", "dark", "lagoon"), themes.toSet())
        }
    }

    @Test
    fun `it opens on the theme in use, or in the middle`() {
        val themes = welcomeThemes(dark = false)
        assertEquals(0, welcomeFirst(themes, "lagoon"))
        assertEquals(2, welcomeFirst(themes, "dark"))
        assertEquals("one of the others, for a Home that was lost", 1, welcomeFirst(themes, "monokai"))
    }

    @Test
    fun `on the screen of the drawings the card is as high as what is left, and as wide as the screen's shape`() {
        val at = usual(411f, 914f)
        assertEquals(560f, at.high, 0.01f)
        assertEquals(251.8f, at.wide, 0.1f)
        assertFalse(at.scrolls)
        assertEquals("over it the bar, the title, the line and their room", 52f + 26f + 36f + 4f + 20f + 24f, at.cardTop, 0.01f)
        assertEquals("what scrolls ends where the buttons begin", 914f - at.buttons, at.scrolled, 0.01f)
        assertEquals("the buttons, and 24 dp before the bar", 40f + 12f + 40f + 24f + 24f, at.buttons, 0.01f)
        assertEquals("the corners of a phone drawn in small", 26.4f, at.round, 0.1f)
    }

    @Test
    fun `beside it about 63 dp of each of the others, 16 dp away once they are smaller`() {
        val at = usual(411f, 914f)
        assertEquals(63.6f, at.peek, 0.2f)
        // From the middle of one to the middle of the next, the pager has a card and its spacing; the one beside is smaller.
        val gap = at.wide + at.spacing - at.wide / 2 - at.wide * Motion.SIDE_HOME / 2
        assertEquals(WelcomeLayout.APART, gap, 0.01f)
        // Half way the two are as large as each other, and still as far apart.
        val half = sideScale(0.5f)
        assertEquals(WelcomeLayout.APART, at.wide + at.spacing - at.wide * half, 0.01f)
    }

    @Test
    fun `on a screen of 360 by 640 the card is about 175 by 312`() {
        val at = usual(360f, 640f, status = 26f)
        assertEquals(312f, at.high, 1f)
        assertEquals(175.5f, at.wide, 1f)
        assertFalse(at.scrolls)
    }

    @Test
    fun `with large letters on a small screen it is never lower than 300 dp, and the page scrolls`() {
        // Letters twice as large, on 320 by 711: the line goes on three lines, the title and the name are twice as high.
        val at = WelcomeLayout(320f, 711f, 52f, 24f, 72f, 120f, 40f)
        assertTrue(at.scrolls)
        assertEquals(WelcomeLayout.LEAST, at.high, 0.01f)
        assertEquals(at.high * 320f / 711f, at.wide, 0.01f)
        assertTrue("what scrolls is longer than the room it has", at.scrolled > 711f - at.buttons)
        assertEquals(at.cardTop + at.high + WelcomeLayout.NAME_GAP + 40f + WelcomeLayout.BUTTON_GAP, at.scrolled, 0.01f)
    }

    @Test
    fun `on a tall wide screen the card is no wider than two thirds of it, and what is left is over and under it`() {
        val at = usual(800f, 1280f)
        assertEquals(800f * WelcomeLayout.WIDEST, at.wide, 0.01f)
        assertEquals("so wide that the side ones touch it, smaller as they are", 0f, at.spacing, 0f)
        assertEquals(at.wide * 1280f / 800f, at.high, 0.01f)
        assertFalse(at.scrolls)
        val left = 1280f - at.buttons - at.scrolled
        assertEquals("nothing left under what scrolls", 0f, left, 0.01f)
        assertTrue(at.cardTop > 52f + 26f + 36f + 4f + 20f + 24f)
    }

    @Test
    fun `the icons of its large cards are of a size that the Home keeps for nothing else, and go with the welcome`() {
        // The Home keeps the icons of its own size, and those of the search and of the widgets: of another size they go
        // once the welcome has gone (MyGlass.spare, ofOtherSides). As large as the marks of the search, they stayed.
        assertTrue(PICTURE_WIDE != MARK)
        assertTrue(PICTURE_WIDE != WIDGET_ICON)
    }

    @Test
    fun `what lies on a card stays in the closest round rectangle around its outline, which costs nothing to cut to`() {
        // A card is not cut to the outline of a phone, which would be a picture of it on the graphics card for each frame:
        // its wallpaper has that outline, and what lies on it, as the shadow of the dock, is cut to a round rectangle.
        fun inside(x: Float, y: Float, wide: Float, high: Float, round: Float): Boolean {
            val cx = x.coerceIn(round, wide - round)
            val cy = y.coerceIn(round, high - round)
            return hypot(x - cx, y - cy) <= round + 0.01f
        }
        for ((wide, high) in listOf(662f to 1472f, 460f to 820f, 1080f to 2400f)) {
            val round = wide * WelcomeLayout.ROUND
            val outline = squirclePoints(wide, high, round, 2.6f).toList().chunked(2)
            assertTrue("all of the outline is in it", outline.all { (x, y) -> inside(x, y, wide, high, round * HOLDS) })
            // And it is the closest: a rounder one cuts the outline across its corners.
            assertFalse("a rounder one cuts it", outline.all { (x, y) -> inside(x, y, wide, high, round * (HOLDS + 0.02f)) })
        }
    }

    @Test
    fun `the button that makes myGlass the Home says what it does, wider than a card if its words want it`() {
        assertEquals("all its words, where they fit in a card", HomeButton(whole = true, wide = 249f), homeButton(card = 249f, room = 371f, whole = 230f, short = 150f))
        assertEquals("the short ones in a card, on a small screen", HomeButton(whole = false, wide = 190f), homeButton(card = 190f, room = 320f, whole = 260f, short = 170f))
        assertEquals("with large letters, as wide as the short ones", HomeButton(whole = false, wide = 230f), homeButton(card = 135f, room = 272f, whole = 347f, short = 230f))
        assertEquals("and no wider than the page", HomeButton(whole = false, wide = 200f), homeButton(card = 135f, room = 200f, whole = 347f, short = 230f))
    }

    @Test
    fun `where myGlass is the Home already, Start says all of itself too`() {
        // "Comincia" with letters twice as large is 163 dp with the ends of the button; there, on 320 by 711, a card is 135.
        assertEquals("as wide as a card, where it fits", 249f, buttonWide(card = 249f, room = 371f, words = 109f), 0f)
        assertEquals("with large letters, as wide as its word", 163f, buttonWide(card = 135f, room = 272f, words = 163f), 0f)
        assertEquals("and no wider than the page", 150f, buttonWide(card = 135f, room = 150f, words = 163f), 0f)
        // The same rule as for the short words of the other button.
        for (words in listOf(100f, 163f, 230f, 300f)) {
            assertEquals(homeButton(card = 135f, room = 272f, whole = 347f, short = words).wide, buttonWide(card = 135f, room = 272f, words = words), 0f)
        }
    }

    @Test
    fun `a no that comes at once is Android's, without the question`() {
        assertTrue(unasked(granted = false, after = 40))
        assertTrue("as long as it took in the emulator, with Android 15", unasked(granted = false, after = 230))
        assertTrue("and longer, for the app that asks to start first", unasked(granted = false, after = 450))
        assertTrue(unasked(granted = false, after = ANSWERED_UNASKED - 1))
        assertFalse(unasked(granted = false, after = ANSWERED_UNASKED))
        assertFalse("a person who reads the question takes longer", unasked(granted = false, after = 1200))
        assertFalse("a yes is a yes", unasked(granted = true, after = 40))
        assertFalse("a clock that went back says nothing", unasked(granted = false, after = -5))
    }

    @Test
    fun `the card in the middle becomes the screen, and the rest is gone in the first third`() {
        val from = Rect(79f, 168f, 331f, 728f)
        val screen = Rect(0f, 0f, 411f, 914f)
        assertEquals(from, grown(from, screen, 0f))
        assertEquals(screen, grown(from, screen, 1f))
        assertEquals("a spring that goes a little past stops at the screen", screen, grown(from, screen, 1.02f))
        assertEquals(26f, grownRound(26f, 0f), 0f)
        assertEquals(0f, grownRound(26f, 1f), 0f)
        assertEquals(1f, restSeen(0f), 0f)
        assertEquals(0.5f, restSeen(Motion.WELCOME_GOES / 2), 0.001f)
        assertEquals(0f, restSeen(Motion.WELCOME_GOES), 0f)
        assertEquals(0f, restSeen(0.9f), 0f)
        assertTrue("the Home comes when the card is nearly the screen", Motion.HOME_UNDER > Motion.WELCOME_GOES)
    }

    @Test
    fun `only the name of the one in the middle is seen, and none half way`() {
        assertEquals(1f, nameSeen(0f), 0f)
        assertEquals(0.5f, nameSeen(-0.25f), 0.0001f)
        assertEquals(0f, nameSeen(0.5f), 0f)
        assertEquals(0f, nameSeen(1f), 0f)
    }

    @Test
    fun `a card is as large as the middle one there, and as small as the side ones beside it`() {
        assertEquals(1f, sideScale(0f), 0f)
        assertEquals(Motion.SIDE_HOME, sideScale(1f), 0f)
        assertEquals(Motion.SIDE_HOME, sideScale(-2f), 0f)
        assertEquals(sideScale(0.3f), sideScale(-0.3f), 0f)
    }
}
