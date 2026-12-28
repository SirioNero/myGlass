package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Keeping
import io.github.sirionero.myglass.search.Left
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The search alone closed without reaching anything, kept in the memory: when it is found again, and when what came for it goes. */
class KeepingTest {
    private val minute = 60_000L
    private var now = 1_000L
    private var minutes = 5
    private var letGo = 0

    // A scope that is over: what waits for the time to pass never runs, and the clock alone says whether the search is there.
    private val keeping = Keeping(CoroutineScope(Job().apply { cancel() } + Dispatchers.Unconfined), { minutes }, { now }) { letGo++ }

    private fun left(words: String = "dentista") = Left(words, setOf(Group.People), null, closed = now)

    @Test
    fun `what was left is found once, as long as its time lasts`() {
        keeping.leave(left())
        assertTrue(keeping.keeps)
        now += 4 * minute
        val found = keeping.take()
        assertEquals("dentista", found?.words)
        assertEquals(setOf(Group.People), found?.opened)
        assertNull("taken, it is not kept any more", keeping.take())
        assertFalse(keeping.keeps)
        assertEquals("what came for it is on the screen again, with it", 0, letGo)
    }

    @Test
    fun `after its time it is not found, and what came for its words is let go`() {
        keeping.leave(left())
        now += 5 * minute
        assertNull(keeping.take())
        assertEquals(1, letGo)
    }

    @Test
    fun `No lets go of it at once, and keeps nothing after`() {
        keeping.leave(left())
        minutes = 0
        keeping.chosen()
        assertFalse(keeping.keeps)
        assertEquals(1, letGo)
        keeping.leave(left("caffè"))
        assertFalse(keeping.keeps)
        assertNull(keeping.take())
    }

    @Test
    fun `other minutes count from when it was closed`() {
        keeping.leave(left())
        now += 3 * minute
        minutes = 15
        keeping.chosen()
        now += 10 * minute
        assertEquals("dentista", keeping.take()?.words)
        keeping.leave(left())
        now += 3 * minute
        minutes = 1
        keeping.chosen()
        assertFalse(keeping.keeps)
    }

    @Test
    fun `forgotten, or replaced by nothing, it is gone`() {
        keeping.leave(left())
        keeping.forget()
        assertFalse(keeping.keeps)
        keeping.leave(left())
        keeping.leave(null)
        assertNull(keeping.take())
        assertEquals(2, letGo)
    }

    @Test
    fun `what came for the words is let go only once no results show it`() {
        keeping.shows(true)
        keeping.leave(null)
        assertEquals("the results on the screen still show it", 0, letGo)
        keeping.shows(false)
        assertEquals(1, letGo)
        keeping.shows(true)
        keeping.leave(left())
        keeping.shows(false)
        assertEquals("a search that is kept keeps it", 1, letGo)
        now += 5 * minute
        assertNull(keeping.take())
        assertEquals(2, letGo)
    }

    @Test
    fun `with a search kept, what is still on its way is let go once no results show it, and what came stays`() {
        var paused = 0
        val pausing = Keeping(CoroutineScope(Job().apply { cancel() } + Dispatchers.Unconfined), { minutes }, { now }, pause = { paused++ }) { letGo++ }
        pausing.shows(true)
        pausing.shows(true)
        pausing.leave(left())
        pausing.shows(false)
        assertEquals("another Home still shows it", 0, paused)
        pausing.shows(false)
        assertEquals(1, paused)
        assertEquals("what came stays with the search", 0, letGo)
        assertEquals("dentista", pausing.take()?.words)
        // A search that is not kept lets all of it go, and has nothing to pause.
        pausing.shows(true)
        pausing.leave(null)
        pausing.shows(false)
        assertEquals(1, paused)
        assertEquals(1, letGo)
    }

    @Test
    fun `nothing written leaves nothing`() {
        keeping.leave(left("   "))
        assertFalse(keeping.keeps)
    }

    @Test
    fun `a line written once its search was closed lets that search go, and no other`() {
        keeping.leave(left("comprare il latte"))
        keeping.spent("comprare il pane")
        assertTrue("written for other words, it is kept", keeping.keeps)
        keeping.spent(" comprare il latte ")
        assertFalse("its own words reached a list: it is not to be found again", keeping.keeps)
        assertNull(keeping.take())
        assertEquals(1, letGo)
        keeping.spent("comprare il latte")
        assertEquals("with nothing kept there is nothing to let go", 1, letGo)
    }
}
