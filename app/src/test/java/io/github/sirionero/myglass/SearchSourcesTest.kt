package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Answers
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.OpenedFor
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.Shelf
import io.github.sirionero.myglass.search.without
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger

/** What the sources of the search keep, and what is left of it when one of them is turned off. */
class SearchSourcesTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val read = AtomicInteger()

    @After
    fun end() = scope.cancel()

    @Test
    fun `a source that is turned off has nothing left, and reads nothing`() = runBlocking {
        val thrown = AtomicInteger()
        val shelf = Shelf(scope, { "same" }, emptyList(), { thrown.incrementAndGet() }) { listOf("a", "b").also { read.incrementAndGet() } }
        shelf.refresh()
        assertEquals(listOf("a", "b"), shelf.now())
        assertEquals(0, thrown.get())
        shelf.turn(false)
        // What was kept with the list went with it, as the pictures of its rows.
        assertEquals(1, thrown.get())
        assertEquals(emptyList<String>(), shelf.now())
        assertEquals(1, read.get())
        shelf.turn(true)
        assertEquals(listOf("a", "b"), shelf.now())
        assertEquals(2, read.get())
    }

    @Test
    fun `what was being read when the source was turned off is not kept`() = runBlocking {
        val begun = CountDownLatch(1)
        val end = CountDownLatch(1)
        val shelf = Shelf(scope, { "same" }, emptyList()) {
            val number = read.incrementAndGet()
            begun.countDown()
            end.await()
            listOf("read $number")
        }
        shelf.refresh()
        begun.await()
        shelf.turn(false)
        end.countDown()
        assertEquals(emptyList<String>(), shelf.now())
        // On again it has to be read again, and is not what came too late.
        shelf.refresh()
        assertEquals(listOf("read 2"), shelf.now())
    }

    @Test
    fun `what was about to be read when the source was turned off is not read`() = runBlocking {
        val asked = CountDownLatch(1)
        val end = CountDownLatch(1)
        val shelf = Shelf(scope, { "same".also { if (read.get() > 0) { asked.countDown(); end.await() } } }, emptyList()) { listOf("read ${read.incrementAndGet()}") }
        assertEquals(listOf("read 1"), shelf.now())
        // Somebody types again, and while it is looked at whether the list has changed it goes.
        shelf.refresh()
        asked.await()
        shelf.turn(false)
        end.countDown()
        scope.coroutineContext.job.children.forEach { it.join() }
        assertEquals(1, read.get())
    }

    @Test
    fun `a list that nobody uses is dropped, and is back with the next search`() = runBlocking {
        val shelf = Shelf(scope, { "same" }, emptyList()) { listOf("read ${read.incrementAndGet()}") }
        assertFalse(shelf.there)
        assertEquals(listOf("read 1"), shelf.now())
        assertTrue(shelf.there)
        // It has not changed: the one that is there serves.
        shelf.refresh()
        assertEquals(listOf("read 1"), shelf.now())
        shelf.drop()
        // Whoever looks for something waits a little longer for it.
        assertFalse(shelf.there)
        assertEquals(listOf("read 2"), shelf.now())
        // There is nothing to wait for in one that is off.
        shelf.turn(false)
        assertTrue(shelf.there)
        shelf.turn(true)
        assertFalse(shelf.there)
    }

    @Test
    fun `who asks for the list as it is now does not get the one of before`() = runBlocking {
        var there = 1
        val shelf = Shelf(scope, { there }, emptyList()) { listOf("read ${read.incrementAndGet()}, of $there") }
        assertEquals(listOf("read 1, of 1"), shelf.fresh())
        assertEquals("it has not changed", listOf("read 1, of 1"), shelf.fresh())
        there = 2
        assertEquals(listOf("read 1, of 1"), shelf.now())
        assertEquals(listOf("read 2, of 2"), shelf.fresh())
        shelf.turn(false)
        there = 3
        assertEquals("off, it is not even looked at", emptyList<String>(), shelf.fresh())
        assertEquals(2, read.get())
    }

    @Test
    fun `the rows of a source that is turned off go at once`() {
        fun rows(vararg groups: Group) = groups.map { Section(it, listOf(it.name)) }
        fun Answers<String>.said() = first.map { it.group } to late.map { it.group }
        val found = Answers(rows(Group.People, Group.Web, Group.Stores), rows(Group.Files, Group.Downloads))
        assertSame(found, found.without(emptySet()))
        assertEquals(listOf(Group.People, Group.Web, Group.Stores) to listOf(Group.Downloads), found.without(setOf(Group.Files)).said())
        assertEquals(listOf(Group.Web) to listOf(Group.Files, Group.Downloads), found.without(setOf(Group.People, Group.Stores)).said())
    }

    @Test
    fun `back from a page of Android the page of the search shows what was being allowed there, and the music apps no more`() {
        // Opened for the music apps, the files are turned on there: back from Android, the files are in sight.
        assertEquals(OpenedFor(Group.Files), OpenedFor(players = true).back(Group.Files))
        assertEquals(OpenedFor(), OpenedFor(players = true).back(null))
        // Opened for a place, what was allowed is that one, or another one that was touched on the way.
        assertEquals(OpenedFor(Group.People), OpenedFor(Group.People).back(null))
        assertEquals(OpenedFor(Group.Files), OpenedFor(Group.People).back(Group.Files))
        assertFalse(OpenedFor(Group.Jot, players = true).back(null).players)
    }
}
