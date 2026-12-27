package io.github.sirionero.myglass

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.Gathered
import io.github.sirionero.myglass.apps.Gathering
import io.github.sirionero.myglass.home.Opening
import io.github.sirionero.myglass.home.fitOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** A collection opens from its place in the list and goes back there, and a second touch that comes as soon as the first is for the same thing. */
class OpeningTest {
    private val frames = BroadcastFrameClock()
    private var time = 1_000_000_000L
    private var gave = 0
    private val opening = Opening(CoroutineScope(Dispatchers.Unconfined + frames)) { gave++ }

    private val tools = Gathered<AppEntry>(Gathering.Tools, emptyList())
    private val there = Rect(20f, 400f, 380f, 760f)
    private val fit = fitOf(180.dp, 64.dp)

    /** Until nothing asks for a frame any more, 8 milliseconds apart. */
    private fun settle() {
        var count = 0
        while (frames.hasAwaiters) {
            time += 8_000_000
            frames.sendFrame(time)
            assertTrue("it never stops", ++count < 1000)
        }
    }

    private fun opened() = opening.open(tools, there, fit).also { settle() }

    @Test
    fun `it is open at once for the touches, and once closed there is nothing left of it`() {
        opening.open(tools, there, fit)
        assertTrue(opening.wanted)
        assertSame(tools, opening.shelf)
        assertEquals(there, opening.from)
        settle()
        assertEquals(1f, opening.open, 0f)
        opening.close()
        assertFalse("the list has the touches from now on", opening.wanted)
        assertSame("but it is still seen", tools, opening.shelf)
        settle()
        assertNull(opening.shelf)
        assertEquals(0f, opening.open, 0f)
    }

    @Test
    fun `the touch that opens it and the one that closes it say so, for the second of two not to be for what is there by then`() {
        opened()
        assertEquals("its apps are where the small ones were", 1, gave)
        opening.touchedOutside()
        assertEquals("and the list is where nothing was", 2, gave)
        assertFalse(opening.wanted)
        opening.touchedOutside()
        assertEquals("on its way back it is not touched any more", 2, gave)
        settle()
        assertNull(opening.shelf)
    }

    @Test
    fun `gone with the list it says nothing, or the first touch on the Home would be lost`() {
        opened()
        opening.close()
        settle()
        opened()
        opening.drop()
        settle()
        assertNull(opening.shelf)
        assertEquals("only that it was opened, twice", 2, gave)
    }

    @Test
    fun `one that is not seen anywhere in the list does not open`() {
        opening.open(tools, Rect.Zero, fit)
        assertFalse(opening.wanted)
        assertNull(opening.shelf)
        assertEquals(0, gave)
    }
}
