package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.KeyboardGone
import io.github.sirionero.myglass.home.Untaken
import io.github.sirionero.myglass.home.twice
import io.github.sirionero.myglass.home.untaken
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What closes the search alone, and what must not. */
class FocusTest {
    /** The keyboard that Android has. */
    private var keyboard: String? = "one"
    private val gone = KeyboardGone { keyboard }

    /** How many times it said that the keyboard has gone, going through these heights on its way [to] somewhere. */
    private fun told(to: Int, vararg heights: Int, writing: Boolean = true) = heights.count { gone.look(to, it, writing) }

    private fun up() = assertEquals(0, told(800, 0, 0, 300, 700, 800))

    @Test
    fun `a keyboard that goes away is told of once`() {
        up()
        assertEquals("not as it sets off", 0, told(0, 800, 790, 700, 610))
        assertEquals("when a good part of it is away", 1, told(0, 590, 500, 200, 40, 0, 0))
        assertEquals("and no more, until it is back", 0, told(0, 0, 0))
        up()
        assertEquals("nor does it matter that it goes all at once", 1, told(0, 0))
    }

    @Test
    fun `one that has not come yet has not gone`() {
        assertEquals("the search has just opened", 0, told(0, 0, 0, 0))
        up()
    }

    @Test
    fun `nor has one that was asked for and never came`() {
        assertEquals(0, told(800, 0, 0))
        assertEquals(0, told(0, 0, 0))
    }

    @Test
    fun `sent away while it was still coming, it has gone`() {
        assertEquals(0, told(800, 0, 100, 400))
        assertEquals(1, told(0, 400, 350, 250, 100, 0))
    }

    @Test
    fun `a gesture that begins and is taken back leaves it there`() {
        up()
        repeat(3) {
            assertEquals("a tenth down, as Android moves it", 0, told(0, 800, 780, 750, 720, 720))
            assertEquals("and up again", 0, told(800, 720, 760, 800))
        }
        assertEquals("the next one is meant", 1, told(0, 800, 730, 500, 100, 0))
    }

    @Test
    fun `it is not told of who has taken the caret away before`() {
        up()
        assertEquals(0, told(800, 800, writing = false))
        assertEquals(0, told(0, 800, 500, 100, 0, writing = false))
        assertEquals("nor later, with the caret back and no keyboard", 0, told(0, 0, 0))
        up()
        assertEquals(1, told(0, 0))
    }

    @Test
    fun `nor behind another window`() {
        // The shade of the notifications: the window loses the keyboard with its place in front, in either order.
        up()
        assertEquals(0, told(0, 800, 700))
        assertEquals(0, told(0, 650, 400, 0, writing = false))
        assertEquals(0, told(0, 0))
    }

    @Test
    fun `another keyboard, not as high, is still one`() {
        up()
        assertEquals(0, told(500, 800, 600, 500))
        assertEquals("less than a quarter of this one", 0, told(0, 500, 450, 400))
        assertEquals(1, told(0, 370, 100, 0))
    }

    @Test
    fun `the first one away for another to come has not gone`() {
        up()
        // The key for that, or the one that listens: Android has the other already, and takes this one away at once.
        keyboard = "another"
        assertEquals("the first is away", 0, told(0, 0, 0))
        assertEquals("the other comes", 0, told(700, 0, 300, 700))
        assertEquals("and Android's way back is for that one", 1, told(0, 690, 640, 300, 0))
    }

    @Test
    fun `nor if this one goes down as they always do`() {
        up()
        keyboard = "another"
        assertEquals(0, told(0, 790, 500, 200, 0))
        assertEquals("sent back while it is still coming, the other has gone", 0, told(700, 0, 300))
        assertEquals(1, told(0, 290, 200, 0))
    }

    @Test
    fun `nor when the other was chosen in a window of Android`() {
        up()
        assertEquals("the list of the keyboards is in front", 0, told(800, 800, writing = false))
        keyboard = "another"
        assertEquals("this window is in front again before the first one is away", 0, told(800, 800))
        assertEquals(0, told(0, 0))
        assertEquals("the other comes, and is the one that goes back", 0, told(700, 0, 700))
        assertEquals(1, told(0, 700, 300, 0))
    }

    @Test
    fun `one that is not known goes as any other`() {
        keyboard = null
        up()
        assertEquals(1, told(0, 0))
    }

    private fun touch(at: Float, written: Boolean = false, keyboard: Boolean = true) = untaken(at, ends = 300f, strip = 24f, written, keyboard)

    @Test
    fun `a touch among the things that are there, or a little under them, does nothing`() {
        for (at in listOf(0f, 130f, 300f, 310f, 324f)) for (written in listOf(true, false)) for (keyboard in listOf(true, false)) {
            assertEquals("$at", Untaken.Nothing, touch(at, written, keyboard))
        }
    }

    @Test
    fun `farther down it closes, and what is written is not thrown away by the first touch`() {
        assertEquals(Untaken.Close, touch(325f))
        assertEquals(Untaken.Close, touch(900f, keyboard = false))
        assertEquals(Untaken.Keyboard, touch(325f, written = true))
        assertEquals("the second one", Untaken.Close, touch(325f, written = true, keyboard = false))
    }

    @Test
    fun `the second touch of two is not for what has come under it`() {
        assertTrue(twice(down = 1_180, asked = 1_000, within = 300))
        assertTrue(twice(down = 1_299, asked = 1_000, within = 300))
        assertTrue("told of late, it came before", twice(down = 990, asked = 1_000, within = 300))
        assertFalse(twice(down = 1_300, asked = 1_000, within = 300))
        assertFalse("nothing was asked for yet", twice(down = 90_000, asked = 0, within = 300))
    }
}
