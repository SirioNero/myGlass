package io.github.sirionero.myglass

import io.github.sirionero.myglass.notices.Kept
import io.github.sirionero.myglass.notices.Note
import io.github.sirionero.myglass.notices.Use
import io.github.sirionero.myglass.search.Answers
import io.github.sirionero.myglass.search.Go
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.firstOf
import io.github.sirionero.myglass.search.gather
import io.github.sirionero.myglass.search.onceThere
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Somebody has typed something, and Android brings the notifications only when nobody waits for them any more, or stops and begins
 * again: what is in them is found without another letter, and nothing else is looked for again. What is kept of them, and how the
 * answers come on the screen, is as in the app; only Android is not here.
 */
class SearchAgainTest {
    private val kept = Kept<String>().apply { want(Use.Search, true) }
    private fun bring(by: String, vararg keys: String) {
        kept.begin(by)
        kept.all(by, keys.map(::note))
    }

    private fun note(key: String) = Note(key, "org.example.chat#0", 0, message = true)

    /** How many times each source was asked, what was on the screen each time that it changed, and whether all have answered. */
    private val asked = HashMap<Group, Int>()
    private val shown = ArrayList<Answers<String>>()
    private var answered = false

    private fun rows(group: Group, vararg rows: String): suspend () -> Section<String> = {
        asked.merge(group, 1, Int::plus)
        Section(group, rows.toList())
    }

    /** Among the notifications, waiting for them no more than so [long]: as the search does it. */
    private fun noticed(long: Long): suspend () -> Section<String> = {
        onceThere(Group.Notices, { kept.here.first { it } }) {
            asked.merge(Group.Notices, 1, Int::plus)
            withTimeoutOrNull(long) { kept.here.first { it } }
            kept.messagesHere(10)?.map { it.key }
        }
    }

    /** Somebody types, or what was typed is looked for again from the beginning. */
    private fun CoroutineScope.look(others: List<suspend () -> Section<String>> = listOf(rows(Group.Files, "f")), long: Long = 0, seen: Boolean = true): Job {
        answered = false
        return launch {
            gather(others + noticed(long), listOf(Section(Group.Web, listOf("w"))), patience = 20, seen = { seen }, all = { answered = true }) { shown += it }
        }
    }

    private suspend fun until(done: () -> Boolean) {
        while (!done()) delay(1)
    }

    private fun Answers<String>.said() = all.joinToString(" ") { "${it.group}${it.rows}" }

    /** What "Go" on the keyboard opens when this is on the screen, and all have answered. */
    private fun Answers<String>.goes() = firstOf(emptyList(), waited, all = true) { true }

    @Test(timeout = 20_000)
    fun `what nobody waited for is found when it comes, under the rest, and nothing else is asked again`() = runBlocking {
        val job = look()
        until { answered }
        assertEquals("nobody waits for them", listOf("Files[f] Web[w]"), shown.map { it.said() })
        bring("one", "a", "b")
        until { shown.size == 2 }
        assertEquals("nothing that was there has moved", "Files[f] Web[w] Notices[a, b]", shown.last().said())
        assertEquals(1, asked[Group.Files])
        // Once is enough, whatever comes after that.
        kept.put("one", "c", note("c"))
        kept.put("one", "a", null)
        bring("two", "d")
        job.join()
        delay(20)
        assertEquals(2, shown.size)
        assertEquals("before they were here, and once they were", 2, asked[Group.Notices])
    }

    @Test(timeout = 20_000)
    fun `who had them does not look again, whether they were here or were waited for`() = runBlocking {
        bring("one", "a")
        look().join()
        assertEquals("in their place", listOf("Notices[a] Files[f] Web[w]"), shown.map { it.said() })
        assertEquals(1, asked[Group.Notices])
        // Late, but no later than somebody waits for them.
        kept.end("one")
        shown.clear()
        val job = look(long = 10_000)
        until { shown.size == 1 }
        assertFalse("not all have answered as long as somebody waits for them", answered)
        bring("two", "a")
        job.join()
        assertTrue(answered)
        assertEquals(listOf("Files[f] Web[w]", "Files[f] Web[w] Notices[a]"), shown.map { it.said() })
        assertEquals("asked once each time", 2, asked[Group.Notices])
        assertEquals("Go has waited for them, and they are before the files", "a", shown.last().goes())
        // Here, and with nothing of what was typed in them: that is an answer too.
        bring("three")
        shown.clear()
        look().join()
        bring("four", "a")
        delay(20)
        assertEquals(listOf("Files[f] Web[w]"), shown.map { it.said() })
        assertEquals(3, asked[Group.Notices])
    }

    @Test(timeout = 20_000)
    fun `Go does not wait for them, and opens what it opened before they came`() = runBlocking {
        val opened = ArrayList<String>()
        val go = Go({ "molo" }) { it: String -> opened += it }
        go.found("molo", null, known = false)
        go.press()
        val job = look(others = emptyList())
        until { answered }
        go.found("molo", shown.last().goes(), known = true)
        assertEquals(listOf("w"), opened)
        bring("one", "a")
        job.join()
        assertEquals("Web[w] Notices[a]", shown.last().said())
        go.found("molo", shown.last().goes(), known = true)
        assertEquals("nothing opens by itself", listOf("w"), opened)
        go.press()
        assertEquals("what was marked before", listOf("w", "w"), opened)
    }

    @Test(timeout = 20_000)
    fun `with a page over the rows they go to their place`() = runBlocking {
        val job = look(seen = false)
        until { answered }
        bring("one", "a")
        job.join()
        assertEquals("Notices[a] Files[f] Web[w]", shown.last().said())
        assertEquals("where they count", "a", shown.last().goes())
    }

    @Test(timeout = 20_000)
    fun `another letter and nobody waits for them any more, nor does who has not looked among them`() = runBlocking {
        val job = look()
        until { answered }
        job.cancelAndJoin()
        bring("one", "a")
        delay(20)
        assertEquals(listOf("Files[f] Web[w]"), shown.map { it.said() })
        assertEquals(1, asked[Group.Notices])
        // Turned off, or with fewer than three letters, the search does not ask them: it ends by itself, with nobody to wait for.
        kept.end("one")
        gather(listOf(rows(Group.Files, "f")), listOf(Section(Group.Web, listOf("w"))), patience = 20) { shown += it }
        assertEquals(2, shown.size)
        assertEquals(1, asked[Group.Notices])
    }

    @Test(timeout = 20_000)
    fun `when Android stops and begins again they are found again`() = runBlocking {
        bring("one", "a")
        look().join()
        assertEquals("Notices[a] Files[f] Web[w]", shown.last().said())
        // Then all is looked for again, and they are not there.
        kept.end("one")
        val job = look()
        until { answered }
        assertEquals("Files[f] Web[w]", shown.last().said())
        bring("two", "a")
        job.join()
        assertEquals("Files[f] Web[w] Notices[a]", shown.last().said())
        // The same one says again that it brings them, and not that it had stopped: until they are read once more they are not there.
        kept.begin("two")
        shown.clear()
        val between = look()
        until { answered }
        kept.all("two", listOf(note("a")))
        between.join()
        assertEquals(listOf("Files[f] Web[w]", "Files[f] Web[w] Notices[a]"), shown.map { it.said() })
    }

    @Test(timeout = 20_000)
    fun `one that has gone again before it was looked through is waited for once more`() = runBlocking {
        var there = 0
        val found = ArrayDeque(listOf(null, null, listOf("a")))
        val section = onceThere(Group.Notices, { there++ }) { found.removeFirst() }
        assertEquals(emptyList<String>(), section.rows)
        assertEquals("it is not waited for by who asks", 0, there)
        assertEquals(listOf("a"), section.later!!())
        assertEquals(2, there)
        assertNull("one that is there has nothing more to say", onceThere(Group.Notices, { there++ }) { listOf("a") }.later)
        assertEquals(2, there)
    }

    @Test(timeout = 20_000)
    fun `one that fails when it is asked again has found nothing, and the rest stays`() = runBlocking {
        gather(
            listOf(rows(Group.Files, "f"), { onceThere(Group.Notices, {}) { if (asked.merge(Group.Notices, 1, Int::plus) == 1) null else error("gone") } }),
            listOf(Section(Group.Web, listOf("w"))),
            patience = 20,
            all = { answered = true },
        ) { shown += it }
        assertTrue(answered)
        assertEquals(listOf("Files[f] Web[w]"), shown.map { it.said() })
        assertEquals(2, asked[Group.Notices])
    }
}
