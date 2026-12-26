package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Rect
import io.github.sirionero.myglass.home.KeyboardGone
import io.github.sirionero.myglass.home.Passage
import io.github.sirionero.myglass.home.Rest
import io.github.sirionero.myglass.home.Untaken
import io.github.sirionero.myglass.home.twice
import io.github.sirionero.myglass.home.untaken
import io.github.sirionero.myglass.ui.Motion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** How the search alone comes and goes: what it is on its way, what closes it, and what must not. */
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

    // In dp, on a screen as that of the emulator: the field, and its button with the lens or with so many pages.
    private val field = Rest(Rect(18f, 65f, 393f, 111f), sign = 14f, word = 45f, large = 16f, lens = 19f)

    private fun button(pages: Int = 1, search: Float = 45f, top: Float = 759f): Rest {
        val signs = if (pages > 1) pages * 14f else 16f
        val wide = 16f + signs + 6f + search + 16f
        return Rest(Rect(205.5f - wide / 2, top, 205.5f + wide / 2, top + 34f), sign = 16f, word = 16f + signs + 6f, large = 13.5f, lens = if (pages > 1) 0f else 16f)
    }

    // The two as they are there with the largest letters that Android has: those of the button are nearly as large as those in
    // the field, and its lens is not.
    private val largeField = Rest(Rect(12f, 65f, 399f, 122f), sign = 20f, word = 60.5f, large = 28f, lens = 28.5f)
    private val largeButton = Rest(Rect(138f, 753f, 273f, 787f), sign = 16f, word = 46f, large = 25.5f, lens = 24f)

    private val steps = (0..200).map { it / 200f }

    @Test
    fun `at its two ends the search is its button and its field, and it goes past neither`() {
        for (pages in listOf(1, 2, 5)) {
            val button = button(pages)
            for (open in listOf(-0.1f, 0f)) assertEquals(button.glass, Passage(button, field, open).glass)
            for (open in listOf(1f, 1.0004f, 1.03f)) with(Passage(button, field, open)) {
                assertEquals(field.glass, glass)
                assertEquals("all that is written is where it always is, not near it", listOf(0f, 1f, 0f, 1f, 0f), listOf(across, smaller, lens, lensSmaller, lower))
                assertEquals(1f, turned, 0f)
                assertEquals(1f, under, 0f)
            }
            with(Passage(button, field, 0f)) {
                assertEquals(listOf(0f, button.word, button.sign, 1f, 1f), listOf(turned, word, sign, larger, signLarger))
                assertEquals(0f, under, 0f)
            }
        }
        // A page more while the search was open, and the way back ends where the button is by then.
        assertEquals(button(6, top = 700f).glass, Passage(button(6, top = 700f), field, 0f).glass)
    }

    @Test
    fun `a finger that pulls the field down has it point by point`() {
        val way = 759f - 65f
        for (far in listOf(0.5f, 50f, 100f, 350f, 690f)) with(Passage(button(), field, 1f - far / way)) {
            assertEquals(65f + far, glass.top, 1e-3f)
            assertEquals("and with it all that hangs from it", far, lower, 1e-3f)
        }
    }

    @Test
    fun `on its way it only gets wider and higher, early and then softly, and never more than the field`() {
        // Also with letters twice as large, and with more pages than anybody has.
        for (button in listOf(button(), button(2), button(5), button(5, search = 90f), button(15, search = 90f))) {
            var before = button.glass
            for (open in steps) {
                val now = Passage(button, field, open).glass
                assertTrue("$open: $before $now", now.width >= before.width - 1e-3f && now.height >= before.height - 1e-3f && now.top <= before.top + 1e-3f)
                assertTrue("$open: $now", now.left >= field.glass.left - 1e-3f && now.right <= field.glass.right + 1e-3f && now.height <= 46.001f)
                before = now
            }
            assertTrue("half of the way, three quarters of the width", Passage(button, field, 0.5f).glass.width >= button.glass.width + 0.74f * (375f - button.glass.width))
        }
    }

    @Test
    fun `its word is one, that goes from the place it has on the button to the one in the field while the Home goes`() {
        for (pages in listOf(1, 2, 5)) for (search in listOf(45f, 90f)) {
            val button = button(pages, search)
            for (open in steps) with(Passage(button, field, open)) {
                val part = (open / Motion.HOME_GONE).coerceAtMost(1f)
                assertEquals("$open", part, turned, 1e-5f)
                assertEquals("along a line", button.word + (45f - button.word) * part, word, 1e-3f)
                assertTrue("in the glass, all of it: $pages at $open", word >= 0f && (turned == 1f || word + search * larger <= glass.width))
                // The first letter of what is in the field is right there too, and the last one: there they are as large, but a
                // hundredth wider on the button, whose word has bolder letters.
                assertEquals(glass.left + word, 18f + 45f + across, 1e-3f)
                assertEquals(13.5f * larger, 16f * smaller * (1f - 0.01f * part), 1e-3f)
                if (pages == 1) {
                    assertEquals("the lens is one as well", glass.left + sign, 18f + 45f + across + (14f + lens - 45f) * smaller, 1e-3f)
                    assertTrue(sign in 13.99f..16.01f)
                } else {
                    assertEquals("the pages go with the word", (button.word - 16f) * larger, word - sign, 1e-3f)
                    assertEquals(listOf(larger, 0f, 1f), listOf(signLarger, lens, lensSmaller))
                }
            }
        }
    }

    @Test
    fun `the lens is one and has a size of its own, also where the letters have another`() {
        for ((from, to) in listOf(button() to field, largeButton to largeField)) for (open in steps) with(Passage(from, to, open)) {
            val large = from.lens + (to.lens - from.lens) * turned
            assertEquals("$open: that of the button", large, from.lens * signLarger, 1e-3f)
            assertEquals("$open: and that of the field, in the same place", large, to.lens * lensSmaller * smaller, 1e-3f)
        }
    }

    @Test
    fun `what is the same turns into the other, and of two different things only one is seen`() {
        for (pages in listOf(1, 3)) for (mirrored in listOf(false, true)) for (written in listOf(false, true)) {
            var before = Passage(button(pages), field, 0f, mirrored, written)
            assertEquals(listOf(1f, 1f, 0f, 0f), listOf(before.leaves, before.signLeaves, before.comes, before.lensComes))
            for (open in steps) with(Passage(button(pages), field, open, mirrored, written)) {
                assertTrue("$open: never a glass with nothing on it", leaves + comes >= 0.3f)
                // Not the two of them together: each half there, they are not one that is all there.
                if (!mirrored && !written) assertEquals("$open: the word is all there all the time", 1f, maxOf(leaves, comes), 0f)
                else assertTrue("$open: $leaves and $comes, one over the other", minOf(leaves, comes) <= 0.2f)
                if (pages == 1 && !mirrored) assertEquals("$open: and so is the lens, whatever is written beside it", 1f, maxOf(signLeaves, lensComes), 0f)
                else assertTrue("$open: $signLeaves and $lensComes, one over the other", minOf(signLeaves, lensComes) <= 0.2f)
                assertTrue("neither comes back", leaves <= before.leaves && signLeaves <= before.signLeaves && comes >= before.comes && lensComes >= before.lensComes)
                before = this
            }
            assertEquals("in its place nothing of the button is left", listOf(0f, 0f, 1f, 1f), listOf(before.leaves, before.signLeaves, before.comes, before.lensComes))
        }
    }

    @Test
    fun `what follows the word in the field comes where the glass has room for some of it`() {
        // With the word go the letters after it, and those that are nearer to the end of the glass than 16 are fading out there.
        for ((from, to, search) in listOf(Triple(button(), field, 45f), Triple(button(2), field, 45f), Triple(largeButton, largeField, 72.5f))) for (open in steps) with(Passage(from, to, open)) {
            if (comes > 0f) assertTrue("$open: ${glass.width - 16f - word - search * larger}", glass.width - 16f - word - search * larger > 30f)
        }
    }

    @Test
    fun `where one reads from the right the two stay each at its own end of the glass`() {
        val button = button(2)
        for (open in steps) with(Passage(button, field, open, mirrored = true)) {
            assertEquals(listOf(button.word, button.sign, 1f, 1f), listOf(word, sign, larger, signLarger))
            assertEquals(glass.right, field.glass.right + across, 1e-3f)
            assertEquals(listOf(1f, 0f, 1f), listOf(smaller, lens, lensSmaller))
        }
        assertEquals(0f, Passage(button, field, 1f, mirrored = true).across, 0f)
    }

    @Test
    fun `the sign at the end of the field goes with that end of the glass, and comes when there is room for it`() {
        for (mirrored in listOf(false, true)) for ((from, to) in listOf(button() to field, largeButton to largeField)) {
            var before = 0f
            for (open in steps) with(Passage(from, to, open, mirrored)) {
                if (open <= 0.55f) assertEquals("$open", 0f, ends, 1e-5f) else assertTrue("$open", ends > before || ends == 1f)
                if (open >= 0.85f) assertEquals("all there before what is under the field", 1f, ends, 1e-5f)
                before = ends
                if (ends == 0f) continue
                val (now, then) = if (mirrored) glass.left to to.glass.left else glass.right to to.glass.right
                assertEquals("as far from that end as in its place", now, then + across + end, 1e-3f)
                assertEquals("and as large", 1f, smaller, 0f)
                // It is seen from 40 before the end, and with these letters "Cerca app e altro" goes as far as 289.
                if (to == largeField) assertTrue("$open: over none of the words", glass.width - 40f > 289f)
            }
            assertEquals(listOf(1f, 0f), with(Passage(from, to, 1f, mirrored)) { listOf(ends, end) })
        }
    }

    @Test
    fun `what is under the field is seen once that is nearly there`() {
        var before = 0f
        for (open in steps) {
            val now = Passage(button(), field, open).under
            if (open <= 0.85f) assertEquals("$open", 0f, now, 1e-5f) else assertTrue("$open", now > before)
            before = now
        }
        assertEquals(1f, before, 0f)
    }
}
