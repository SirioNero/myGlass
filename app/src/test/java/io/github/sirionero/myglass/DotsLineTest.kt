package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.Dots
import io.github.sirionero.myglass.ui.DotsLine
import io.github.sirionero.myglass.ui.dotsLine
import io.github.sirionero.myglass.ui.refusedHere
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the choice of the dots says under it: a line before the access is asked, a line after a no, and the rest only after a no said there. */
class DotsLineTest {
    @Test
    fun `with none chosen it says where the access is given, until it is`() {
        assertEquals(DotsLine.Allow, dotsLine(Dots.None, allowed = false, refused = false, android = true))
        assertEquals("a no said before is not told to who chose none", DotsLine.Allow, dotsLine(Dots.None, allowed = false, refused = true, android = true))
        assertEquals(DotsLine.Quiet, dotsLine(Dots.None, allowed = true, refused = false, android = true))
        assertEquals("nor are Android's own dots, which nothing here would show", DotsLine.Quiet, dotsLine(Dots.None, allowed = true, refused = false, android = false))
    }

    @Test
    fun `a dot without the access has one line, and what to do about Android only after a no said here`() {
        for (dots in listOf(Dots.Dot, Dots.Number)) {
            assertEquals(DotsLine.Ask, dotsLine(dots, allowed = false, refused = false, android = true))
            assertEquals("what Android does with its own dots can't be known without the access", DotsLine.Ask, dotsLine(dots, allowed = false, refused = false, android = false))
            assertEquals(DotsLine.Stuck, dotsLine(dots, allowed = false, refused = true, android = true))
        }
    }

    @Test
    fun `with the access it says only what Android does with its own dots`() {
        assertEquals(DotsLine.Quiet, dotsLine(Dots.Number, allowed = true, refused = false, android = true))
        assertEquals(DotsLine.AndroidOff, dotsLine(Dots.Number, allowed = true, refused = false, android = false))
        assertEquals(DotsLine.AndroidToo, dotsLine(Dots.Dot, allowed = true, refused = false, android = null))
        assertEquals("a no said before, and then a yes", DotsLine.Quiet, dotsLine(Dots.Dot, allowed = true, refused = true, android = true))
    }

    @Test
    fun `a no is said here only on Android's page opened from here, and left without the access`() {
        assertTrue("back from the page without it", refusedHere(asked = true, before = false, allowed = false))
        assertFalse("back from the page with it", refusedHere(asked = true, before = false, allowed = true))
        assertFalse("taken back by Android, or a copy that brings a dot: nobody said no here", refusedHere(asked = false, before = false, allowed = false))
        assertTrue("it stays so, coming back from elsewhere", refusedHere(asked = false, before = true, allowed = false))
        assertFalse("until it is given, from anywhere", refusedHere(asked = false, before = true, allowed = true))
        assertTrue("and asked again, and refused again", refusedHere(asked = true, before = true, allowed = false))
    }
}
