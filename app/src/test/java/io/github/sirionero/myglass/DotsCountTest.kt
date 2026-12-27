package io.github.sirionero.myglass

import io.github.sirionero.myglass.notices.Counted
import io.github.sirionero.myglass.notices.Kept
import io.github.sirionero.myglass.notices.MOST
import io.github.sirionero.myglass.notices.Note
import io.github.sirionero.myglass.notices.Prints
import io.github.sirionero.myglass.notices.Tally
import io.github.sirionero.myglass.notices.Use
import io.github.sirionero.myglass.notices.mayCount
import io.github.sirionero.myglass.notices.numberOf
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.IdentityHashMap

/** What the dots on the icons count of the notifications, and what is kept for that. Nobody here is anybody. */
class DotsCountTest {
    private val chat = "org.example.chat#0"

    /** A key as Android writes it: the profile, the package, the number, the tag that the app chose, and its uid. The tag says who writes. */
    private fun key(n: Int, owner: String = chat) = "${owner.substringAfter('#')}|${owner.substringBefore('#')}|$n|Ada Prova $n|10123"

    private fun counted(owner: String = chat, number: Int = 1, shortcut: Long? = null, badge: Boolean = true) = Counted(owner, shortcut, numberOf(number), badge)

    @Test
    fun `what counts is what Android's own Home counts, but never one that goes on`() {
        assertTrue(mayCount(summary = false, ongoing = false, title = "Ada Prova", text = "Ci vediamo"))
        assertTrue("a title is enough", mayCount(summary = false, ongoing = false, title = "Ada Prova", text = null))
        assertTrue("and so is a text", mayCount(summary = false, ongoing = false, title = "", text = "Ci vediamo"))
        assertFalse("what stands for a group", mayCount(summary = true, ongoing = false, title = "2 messaggi", text = "Ada Prova"))
        assertFalse("with nothing to say", mayCount(summary = false, ongoing = false, title = null, text = ""))
        assertFalse("a song, a download, a call", mayCount(summary = false, ongoing = true, title = "Onde corte", text = "Zufoli di Prova"))
    }

    @Test
    fun `a notification is as many as it says, at least one, and a dot never more than 999`() {
        assertEquals(1, numberOf(0))
        assertEquals(1, numberOf(-4))
        assertEquals(12, numberOf(12))
        assertEquals(MOST, numberOf(Int.MAX_VALUE))
        val tally = Tally()
        tally.put(1, counted(number = 12))
        tally.put(2, counted(number = 0))
        assertEquals(13, tally.of(chat))
        // As many as Android lets an app have, each saying it is the most it can be: the sum stops there too.
        for (n in 3L..60L) tally.put(n, counted(number = Int.MAX_VALUE))
        assertEquals(MOST, tally.of(chat))
    }

    @Test
    fun `the dot of an app counts its notifications in its profile alone, and goes with them`() {
        val tally = Tally()
        val work = "org.example.chat#10"
        tally.put(1, counted())
        tally.put(2, counted(number = 3))
        tally.put(3, counted(work))
        assertEquals(4, tally.of(chat))
        assertEquals("the same app in the work profile is another icon", 1, tally.of(work))
        assertEquals(0, tally.of("org.example.other#0"))
        // One that changes is the same one, and is not one more.
        tally.put(2, counted(number = 5))
        assertEquals(6, tally.of(chat))
        tally.put(1, null)
        tally.put(2, null)
        assertEquals(0, tally.of(chat))
        assertEquals(1, tally.size)
        tally.replace(mapOf(7L to counted(), 8L to counted(work)))
        assertEquals(listOf(1, 1), listOf(tally.of(chat), tally.of(work)))
        tally.clear()
        assertEquals(listOf(0, 0, 0), listOf(tally.of(chat), tally.of(work), tally.size))
    }

    @Test
    fun `a shortcut on the Home counts only the notifications that say they are of it`() {
        val prints = Prints()
        val olmo = prints.of("olmo")
        val tally = Tally()
        tally.put(1, counted(shortcut = olmo, number = 2))
        tally.put(2, counted(shortcut = prints.of("zoe")))
        tally.put(3, counted())
        assertEquals("the app counts them all", 4, tally.of(chat))
        assertEquals(2, tally.of(chat, olmo))
        assertEquals(1, tally.of(chat, prints.of("zoe")))
        assertEquals("one that no notification is of", 0, tally.of(chat, prints.of("ines")))
        assertEquals("of the same name in another app", 0, tally.of("org.example.other#0", olmo))
        tally.put(1, null)
        assertEquals(0, tally.of(chat, olmo))
    }

    @Test
    fun `what may not have a dot is not counted, and is counted again when Android lets it`() {
        val tally = Tally()
        tally.put(1, counted(number = 2, shortcut = 5))
        tally.put(2, counted(badge = false))
        assertEquals(2, tally.of(chat))
        // Android's own dots turned off, or the channel's: it says so of each.
        tally.badges(mapOf(1L to false, 2L to false, 9L to true))
        assertEquals(listOf(0, 0), listOf(tally.of(chat), tally.of(chat, 5)))
        assertEquals("they are still there", 2, tally.size)
        tally.badges(mapOf(1L to true, 2L to true))
        assertEquals(listOf(3, 2), listOf(tally.of(chat), tally.of(chat, 5)))
        // Of one that it does not name it says nothing.
        tally.badges(mapOf(1L to false))
        assertEquals(1, tally.of(chat))
    }

    @Test
    fun `the same text has the same print in a process, and another one in the next`() {
        val now = Prints()
        assertEquals(now.of(key(1)), now.of(key(1)))
        assertNotEquals(now.of(key(1)), now.of(key(2)))
        assertNotEquals("a new salt at each start", now.of(key(1)), Prints().of(key(1)))
        val salt = ByteArray(16) { it.toByte() }
        assertEquals(Prints(salt).of("olmo"), Prints(salt.copyOf()).of("olmo"))
    }

    /** Every text that can be reached from [of]: what is in it, in its lists and maps, and in what is of myGlass in it. */
    private fun texts(of: Any?, seen: MutableSet<Any> = Collections.newSetFromMap(IdentityHashMap())): List<String> = when {
        of == null || of is Number || of is Boolean || of is Char || of is Enum<*> || of is ByteArray -> emptyList()
        of is String -> listOf(of)
        !seen.add(of) -> emptyList()
        of is Map<*, *> -> of.entries.flatMap { texts(it.key, seen) + texts(it.value, seen) }
        of is Iterable<*> -> of.flatMap { texts(it, seen) }
        of is Array<*> -> of.flatMap { texts(it, seen) }
        of is Pair<*, *> -> texts(of.first, seen) + texts(of.second, seen)
        of is StateFlow<*> -> texts(of.value, seen)
        of.javaClass.name.startsWith("io.github.sirionero.myglass") -> generateSequence<Class<*>>(of.javaClass) { it.superclass }
            .flatMap { it.declaredFields.asSequence() }
            .filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .flatMap { field ->
                field.isAccessible = true
                texts(field.get(of), seen)
            }.toList()
        else -> error("what is ${of.javaClass.name}, in what is kept?")
    }

    @Test
    fun `with the dots alone what stays is how many there are, and never a key, nor a word of them`() {
        val kept = Kept<String>()
        kept.want(Use.Search, false)
        kept.want(Use.Dots, true)
        kept.begin("one")
        val keys = (1..5).map { key(it) }
        val note = { k: String -> Note(k, chat, 0, message = true) }
        kept.all("one", keys.map(note), keys.map { it to counted(shortcut = kept.print("olmo")) })
        kept.put("one", key(6), note(key(6)), counted(number = 3))
        kept.put("one", key(2), null, null)
        assertEquals(7, kept.dots(chat))
        assertEquals(4, kept.dots(chat, "olmo"))
        assertEquals("the search has nothing of them", emptyList<Note>(), kept.messages(10))
        assertNull(kept.messagesHere(10))
        val left = texts(kept)
        for (k in keys + key(6)) assertTrue("$k is in what stays: $left", left.none { k in it })
        assertTrue("who writes is in what stays: $left", left.none { "Ada" in it })
        assertTrue("$left", left.none { "olmo" in it })
        // With the search too, the keys are there: as long as it is on.
        kept.want(Use.Search, true)
        kept.all("one", keys.map(note), keys.map { it to counted() })
        assertTrue(texts(kept).any { key(1) in it })
        kept.want(Use.Search, false)
        assertTrue(texts(kept).none { "Ada" in it })
        assertEquals("the dots count still", 5, kept.dots(chat))
    }

    @Test
    fun `it is not known that nobody wants them until both have said so, and one is enough to want them`() {
        val kept = Kept<String>()
        assertNull(kept.wanted)
        kept.want(Use.Dots, false)
        assertNull("the search has not read its file yet", kept.wanted)
        assertTrue(kept.want(Use.Search, false))
        assertEquals(false, kept.wanted)
        assertTrue(kept.want(Use.Dots, true))
        assertEquals(true, kept.wanted)
        assertTrue(kept.wants(Use.Dots))
        assertFalse(kept.wants(Use.Search))
        assertFalse("said again", kept.want(Use.Dots, true))
        val other = Kept<String>()
        other.want(Use.Dots, true)
        assertEquals("before the search has said anything", true, other.wanted)
    }

    @Test
    fun `each keeps what it wants, and all is read again for one that comes`() {
        val kept = Kept<String>()
        kept.want(Use.Search, true)
        kept.want(Use.Dots, false)
        kept.begin("one")
        assertFalse(kept.whole)
        kept.all("one", listOf(Note(key(1), chat, 0, message = true)), listOf(key(1) to counted()))
        assertTrue(kept.whole)
        assertEquals("nothing is counted for nobody", 0, kept.dots(chat))
        // The dots are turned on: what is there has to be read again for them.
        kept.want(Use.Dots, true)
        assertFalse(kept.whole)
        assertTrue("the search still has its own", kept.here.value)
        kept.put("one", key(2), null, counted())
        assertEquals(1, kept.dots(chat))
        kept.all("one", listOf(Note(key(1), chat, 0, message = true)), listOf(key(1) to counted(), key(2) to counted()))
        assertTrue(kept.whole)
        assertEquals(2, kept.dots(chat))
        val before = kept.counting.value
        kept.want(Use.Dots, false)
        assertEquals(0, kept.dots(chat))
        assertNotEquals("who draws the dots is told", before, kept.counting.value)
        assertTrue(kept.whole)
        assertEquals(1, kept.messages(10).size)
    }

    @Test
    fun `when Android stops bringing them nothing is counted, nor what one that has stopped brings`() {
        val kept = Kept<String>()
        kept.want(Use.Search, false)
        kept.want(Use.Dots, true)
        kept.begin("one")
        kept.all("one", emptyList(), listOf(key(1) to counted()))
        assertEquals(1, kept.dots(chat))
        val before = kept.counting.value
        assertTrue(kept.end("one"))
        assertEquals(0, kept.dots(chat))
        assertNotEquals(before, kept.counting.value)
        kept.put("one", key(2), null, counted())
        kept.badges("one", listOf(key(1) to true))
        assertEquals(0, kept.dots(chat))
        kept.begin("two")
        kept.put("one", key(3), null, counted())
        assertEquals("one that is not the one of now", 0, kept.dots(chat))
        kept.put("two", key(3), null, counted(number = 2))
        assertEquals(2, kept.dots(chat))
        // Android's own dots turned off: what it says of each, by its key.
        kept.badges("two", listOf(key(3) to false))
        assertEquals(0, kept.dots(chat))
        kept.badges("two", listOf(key(3) to true))
        assertEquals(2, kept.dots(chat))
    }
}
