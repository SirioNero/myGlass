package io.github.sirionero.myglass

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.Gathered
import io.github.sirionero.myglass.apps.Gathering
import io.github.sirionero.myglass.home.Opening
import io.github.sirionero.myglass.home.Scrolled
import io.github.sirionero.myglass.home.fitOf
import io.github.sirionero.myglass.home.scrollsAlone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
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
    private val scope = CoroutineScope(Dispatchers.Unconfined + frames)
    private val opening = Opening(scope) { gave++ }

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

    @Test
    fun `scrolled, it stays where it is when an app comes to it or goes`() = runBlocking {
        val scrolled = Scrolled().apply { most = 900f }
        assertEquals("on is forward", 600f, scrolled.state.scrollBy(600f), 0f)
        scrolled.most = 1200f
        assertEquals("a row more", 600f, scrolled.now, 0f)
        scrolled.most = 400f
        assertEquals("no farther than the last of them", 400f, scrolled.now, 0f)
        scrolled.most = 900f
        assertEquals("and back with them", 600f, scrolled.now, 0f)
        scrolled.most = 400f
        assertEquals("a finger has what it sees", -100f, scrolled.state.scrollBy(-100f), 0f)
        assertEquals(300f, scrolled.now, 0f)
        assertEquals("and is told what is left of its step at the end", 100f, scrolled.state.scrollBy(500f), 0f)
        assertEquals("and at the top", -400f, scrolled.state.scrollBy(-900f), 0f)
        assertEquals(0f, scrolled.now, 0f)
    }

    @Test
    fun `a screen reader is told how much there is of it, and scrolls it without a finger`() {
        val scrolled = Scrolled().apply { most = 900f }
        val asked = SemanticsConfiguration().apply { scrollsAlone(scrolled.state, scope) }
        assertEquals(0f to 900f, scrolled.range.value() to scrolled.range.maxValue())
        assertFalse("the first rows are at the top", scrolled.range.reverseScrolling)
        assertTrue(asked[SemanticsActions.ScrollBy].action!!(0f, 700f))
        settle()
        assertEquals("on to the rows that were out of view", 700f, scrolled.range.value(), 0f)
        assertEquals(200f, runBlocking { asked[SemanticsActions.ScrollByOffset](Offset(0f, 700f)) }.y, 0f)
        assertEquals("the last of them", scrolled.range.maxValue(), scrolled.range.value(), 0f)
    }
}
