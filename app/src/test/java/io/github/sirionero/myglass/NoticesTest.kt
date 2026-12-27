package io.github.sirionero.myglass

import android.app.ActivityOptions
import android.app.Notification
import io.github.sirionero.myglass.notices.Kept
import io.github.sirionero.myglass.notices.Line
import io.github.sirionero.myglass.notices.Note
import io.github.sirionero.myglass.notices.Notes
import io.github.sirionero.myglass.notices.Use
import io.github.sirionero.myglass.notices.Written
import io.github.sirionero.myglass.notices.isMessage
import io.github.sirionero.myglass.notices.readEach
import io.github.sirionero.myglass.notices.startMode
import io.github.sirionero.myglass.notices.timeWritten
import io.github.sirionero.myglass.notices.written
import io.github.sirionero.myglass.search.ByNumber
import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Message
import io.github.sirionero.myglass.search.NoticedIn
import io.github.sirionero.myglass.search.Person
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.Writer
import io.github.sirionero.myglass.search.find
import io.github.sirionero.myglass.search.isAlso
import io.github.sirionero.myglass.search.named
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What is kept of the notifications, what is read in them, and what is found there. Nobody here is anybody. */
class NoticesTest {
    private fun note(key: String, time: Long = 0, message: Boolean = true) = Note(key, "org.example.chat#0", time, message)

    @Test
    fun `it is a message when Android or its app says so, and it is not the one that stands for a group`() {
        val style = Notification.MessagingStyle::class.java.name
        assertTrue(isMessage(conversation = true, category = null, style = null, summary = false))
        assertTrue(isMessage(conversation = false, category = Notification.CATEGORY_MESSAGE, style = null, summary = false))
        assertTrue(isMessage(conversation = false, category = null, style = style, summary = false))
        assertFalse(isMessage(conversation = true, category = Notification.CATEGORY_MESSAGE, style = style, summary = true))
        for (category in listOf(null, "", Notification.CATEGORY_EMAIL, Notification.CATEGORY_CALL, Notification.CATEGORY_SOCIAL, "MSG"))
            for (other in listOf(null, "", Notification.BigTextStyle::class.java.name, Notification.InboxStyle::class.java.name))
                assertFalse("$category $other", isMessage(conversation = false, category, other, summary = false))
    }

    @Test
    fun `no more than so many are kept, the newest`() {
        val notes = Notes(most = 3)
        for (i in 1..5) notes.put(note("$i", time = i.toLong()))
        assertEquals(listOf("5", "4", "3"), notes.messages(10).map { it.key })
        assertEquals(listOf("5", "4"), notes.messages(2).map { it.key })
        // One that changes is the same one, and is not one more.
        notes.put(note("3", time = 9))
        assertEquals(listOf("3", "5", "4"), notes.messages(10).map { it.key })
        notes.put(note("4", time = 10, message = false))
        assertEquals("it is no message any more", listOf("3", "5"), notes.messages(10).map { it.key })
        assertEquals(3, notes.size)
        // An old one that comes when it is full does not stay.
        notes.put(note("0", time = 1))
        assertEquals(listOf("3", "5"), notes.messages(10).map { it.key })
        notes.replace(List(300) { note("$it", time = it.toLong()) })
        assertEquals(listOf("299", "298", "297"), notes.messages(10).map { it.key })
        assertEquals(200, Notes().apply { replace(List(300) { note("$it", time = it.toLong()) }) }.size)
    }

    @Test
    fun `what has gone is not there, and whoever has read them knows that it has changed`() {
        val notes = Notes()
        var seen = notes.version
        fun changed(what: () -> Unit): Boolean {
            what()
            return (notes.version != seen).also { seen = notes.version }
        }
        assertTrue(changed { notes.put(note("a")) })
        assertTrue(changed { notes.put(note("b")) })
        assertTrue(changed { notes.put(note("b")) })
        assertFalse(changed { notes.remove("c") })
        assertTrue(changed { notes.remove("a") })
        assertEquals(listOf("b"), notes.messages(10).map { it.key })
        assertTrue(changed { notes.clear() })
        assertEquals(0, notes.size)
        assertEquals(emptyList<Note>(), notes.messages(10))
    }

    private val kept = Kept<String>()
    private fun there() = kept.messages(10).map { it.key }

    @Test
    fun `nothing is kept before it is known that somebody wants them`() {
        assertNull(kept.wanted)
        kept.begin("one")
        kept.put("one", "a", note("a"))
        kept.all("one", listOf(note("a")))
        assertEquals(emptyList<String>(), there())
        assertFalse(kept.here.value)
        assertTrue("that nobody does is news too", kept.want(Use.Search, false))
        assertNull("until the dots have said so too", kept.wanted)
        assertTrue(kept.want(Use.Dots, false))
        assertEquals(false, kept.wanted)
        kept.all("one", listOf(note("a")))
        assertEquals(emptyList<String>(), there())
        assertTrue(kept.want(Use.Search, true))
        assertFalse("said again", kept.want(Use.Search, true))
        assertEquals(true, kept.wanted)
        assertEquals("who brings them is still the same", "one", kept.from)
        kept.all("one", listOf(note("a")))
        assertTrue(kept.here.value)
        assertEquals(listOf("a"), there())
    }

    /** The widget of what plays needs what Android gives to whom may read the notifications, and none of these: only the search and the dots want them. */
    @Test
    fun `allowed for what plays, with the search and the dots that don't want them, nothing is read`() {
        assertEquals(listOf(Use.Search, Use.Dots), Use.entries)
        for (use in Use.entries) kept.want(use, false)
        // Android brings them as soon as the person has allowed it, and to somebody who tells it to stop.
        kept.begin("one")
        assertEquals(false, kept.wanted)
        kept.all("one", listOf(note("a")))
        kept.put("one", "b", note("b"))
        assertEquals(emptyList<String>(), there())
        assertFalse(kept.here.value)

        val code = File("src/main/java/io/github/sirionero/myglass").walk().filter { it.extension == "kt" }
        assertEquals("who says that they are wanted", listOf("Search.kt"), code.filter { "otices.want(" in it.readText() }.map { it.name }.toList())
        // Of who has them what plays asks only for its name, and whether it is allowed.
        val asks = code.filter { it.parentFile.name == "playing" }.flatMap { Regex("""Notices\.of\(context\)\.(\w+)""").findAll(it.readText()).map { found -> found.groupValues[1] } }
        assertEquals(setOf("allowed", "listener"), asks.toSet())
    }

    /** Somebody had the search look among them, and Android said no, or took them back: its switch is off, and what was chosen is still on. */
    @Test
    fun `allowed for what plays or for the dots, the search that was refused them doesn't read them again`() {
        val chosen = Choices(groups = mapOf("Notices" to true, "Sms" to true))
        assertTrue(Group.Notices in chosen)
        val after = chosen.without(Group.Notices)
        assertFalse(Group.Notices in after)
        assertTrue("the other places stay as they were", Group.Sms in after)
        for (never in listOf(Choices(), after)) assertSame("nothing is written of what nobody had turned on", never, never.without(Group.Notices))
        kept.want(Use.Search, Group.Notices in after)
        kept.begin("one")
        kept.all("one", listOf(note("a")))
        assertEquals(emptyList<String>(), there())

        // Whoever asks for something else says so first: the widget of what plays, and the dots of the icons.
        for (other in listOf("playing/Allow.kt", "ui/DotsChoice.kt")) {
            val asks = File("src/main/java/io/github/sirionero/myglass/$other").readText()
            assertTrue("in $other it is off before Android is asked", asks.indexOf(".noticesForOthers()") in 1 until asks.indexOf("context.opensAccess("))
        }
    }

    @Test
    fun `turned off nothing stays, and nothing of what was on its way`() {
        kept.want(Use.Search, true)
        kept.begin("one")
        kept.all("one", listOf(note("a"), note("b")))
        assertEquals(2, there().size)
        val before = kept.version
        kept.want(Use.Search, false)
        assertEquals(emptyList<String>(), there())
        assertNotEquals("what was read of them is not of now", before, kept.version)
        assertFalse(kept.here.value)
        // Android had brought these already.
        kept.put("one", "c", note("c"))
        kept.all("one", listOf(note("a"), note("b"), note("c")))
        assertEquals(emptyList<String>(), there())
        assertFalse(kept.here.value)
        // On again they have to be read again.
        kept.want(Use.Search, true)
        assertFalse(kept.here.value)
        kept.put("one", "d", note("d"))
        kept.all("one", listOf(note("d"), note("a")))
        assertEquals(setOf("a", "d"), there().toSet())
    }

    @Test
    fun `when Android stops bringing them nothing stays, and one that has stopped brings nothing more`() {
        kept.want(Use.Search, true)
        kept.begin("one")
        kept.all("one", listOf(note("a")))
        assertTrue(kept.end("one"))
        assertNull(kept.from)
        assertEquals(emptyList<String>(), there())
        assertFalse(kept.here.value)
        assertFalse("it has already", kept.end("one"))
        kept.put("one", "b", note("b"))
        kept.all("one", listOf(note("b")))
        assertEquals(emptyList<String>(), there())
        // The next one is there before the last has gone.
        kept.begin("two")
        kept.begin("three")
        kept.all("three", listOf(note("c")))
        assertFalse(kept.end("two"))
        kept.put("two", "d", note("d"))
        assertEquals("three", kept.from)
        assertEquals(listOf("c"), there())
        assertTrue(kept.here.value)
    }

    @Test
    fun `that they are not here is something else than that there are none`() {
        fun here() = kept.messagesHere(10)?.map { it.key }
        kept.want(Use.Search, true)
        assertNull(here())
        kept.begin("one")
        assertNull("it has not said yet which ones there are", here())
        kept.put("one", "a", note("a"))
        assertNull("one that has come is not all of them", here())
        val before = kept.version
        kept.all("one", emptyList())
        assertEquals(emptyList<String>(), here())
        assertNotEquals("who has read that they are not here has to read again, also when there are none", before, kept.version)
        kept.put("one", "b", note("b"))
        assertEquals(listOf("b"), here())
        // The same one may say twice that it brings them, with nothing in between.
        kept.begin("one")
        assertNull(here())
        kept.all("one", listOf(note("b")))
        assertEquals(listOf("b"), here())
        kept.end("one")
        assertNull(here())
    }

    @Test
    fun `one that changes into something that can't be read is not there as it was`() {
        kept.want(Use.Search, true)
        kept.begin("one")
        kept.all("one", listOf(note("a"), note("b")))
        kept.put("one", "a", null)
        assertEquals(listOf("b"), there())
        kept.put("one", "b", note("b", message = false))
        assertEquals(emptyList<String>(), there())
    }

    /** Whatever comes of reading one: also what no app should ever cause. */
    private class Bad(private val with: () -> Throwable) {
        fun read(): String = throw with()
    }

    @Test
    fun `whatever happens while one is read, the others are`() {
        val kinds = ArrayList<String>()
        val all: List<Any> = listOf(
            "one", Bad { IllegalStateException("Ada Prova: ci vediamo al molo") }, "two", Bad { StackOverflowError() }, Bad { OutOfMemoryError() },
            Bad { ClassNotFoundException("org.example.chat.Only") }, Bad { NoClassDefFoundError() }, Bad { AssertionError("Ada") }, "three",
        )
        assertEquals(listOf("one", "two", "three"), all.readEach(kinds::add) { if (it is Bad) it.read() else it as String })
        // Of each only its kind is said, which has nobody's words in it.
        assertEquals(listOf("IllegalStateException", "StackOverflowError", "OutOfMemoryError", "ClassNotFoundException", "NoClassDefFoundError", "AssertionError"), kinds)
        assertEquals("what it makes nothing of is no error", emptyList<String>(), listOf(1, 2).readEach(kinds::add) { null as String? })
        assertEquals(6, kinds.size)
    }

    @Test
    fun `each version of Android is told what it knows`() {
        assertNull(startMode(33))
        for (version in 34..35) assertEquals("$version", ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED, startMode(version))
        for (version in 36..40) assertEquals("$version", ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE, startMode(version))
    }

    private fun read(
        messages: List<Line> = emptyList(),
        conversation: CharSequence? = null,
        title: CharSequence? = "Ada Prova",
        lines: List<CharSequence?> = emptyList(),
        long: CharSequence? = null,
        text: CharSequence? = null,
        note: Note = note("a", time = 50),
        chat: String? = null,
    ): Written? = written(note, conversation, title, messages, lines, long, text, chat)

    @Test
    fun `what is written is read where its app has put it`() {
        val chat = listOf(Line("Ada Prova", "Prima", 1), Line(null, "Mia", 2, mine = true), Line("Ada Prova", "Dopo", 3))
        val one = read(chat, text = "Dopo")!!
        assertEquals("the last first", listOf("Dopo", "Mia", "Prima"), one.lines.map { it.said })
        assertEquals(listOf(false, true, false), one.lines.map { it.mine })
        assertEquals("Ada Prova", one.title)
        assertEquals("a conversation of many", "Regata", read(chat, conversation = "Regata", title = "Regata: Ada Prova")!!.title)
        assertEquals("one line for each", listOf("Uno", "Due"), read(lines = listOf("Uno", null, " ", "Due"), text = "2 messaggi")!!.lines.map { it.said })
        assertEquals("the longer text", listOf("Tutto quanto"), read(long = "Tutto quanto", text = "Tutto…")!!.lines.map { it.said })
        assertEquals("which may be blank", listOf("Corto"), read(long = " \n", text = "Corto")!!.lines.map { it.said })
        assertEquals("it is as old as its notification", listOf(50L), read(text = "Corto")!!.lines.map { it.time })
        assertNull(read())
        assertNull(read(listOf(Line("Ada Prova", "\u200e\n".trim('\u200e'), 1)), lines = listOf(" "), text = ""))
        assertNull(read(title = null, text = "Corto")!!.title)
    }

    @Test
    fun `only so much of it is read`() {
        val many = read(List(50) { Line("Ada Prova", "Numero $it", it.toLong()) })!!
        assertEquals("the last ones", (49 downTo 30).map { "Numero $it" }, many.lines.map { it.said })
        val same = read(List(3) { Line("Ada Prova", "Numero $it", 7) })!!
        assertEquals("of the same moment the last is the last", listOf("Numero 2", "Numero 1", "Numero 0"), same.lines.map { it.said })
        assertEquals(20, read(lines = List(50) { "Riga $it" })!!.lines.size)
        val long = read(text = "parola ".repeat(100_000), title = "Ada ".repeat(1000))!!
        assertTrue(long.lines.single().said.length <= 300)
        assertTrue(long.title!!.length <= 160)
    }

    private val chats = listOf(
        read(listOf(Line("Ada Prova", "Ci vediamo al molo dopo la regata", 30), Line("Ada Prova", "Porto il pane", 40)), note = note("ada", 40), chat = "ada")!!,
        read(listOf(Line("Ines Prova", "Le chiavi sono dal fornaio", 20), Line("Ada Prova", "Grazie Ines", 25), Line(null, "Le prendo dopo il molo", 27, mine = true)), "Vicini", "Vicini: Ada Prova", note = note("many", 27))!!,
        read(title = "Banca Prova", text = "Il codice per entrare è 482913. Non darlo a nessuno.", note = note("bank", 10))!!,
    )

    private fun found(typed: String, most: Int = 10, opens: Boolean = true): List<NoticedIn> = chats.find(Wanted(typed), most, opens)
    private fun rows(typed: String) = found(typed).map { "${it.said.who} | ${if (it.said.mine) "mine: " else ""}${it.said.piece}" }

    @Test
    fun `each notification has one row, with the last thing in it that was looked for`() {
        assertEquals(listOf("Ada Prova | Ci vediamo al molo dopo la regata", "Vicini | mine: Le prendo dopo il molo"), rows("molo"))
        assertEquals(1, found("molo", most = 1).size)
        assertEquals("in one of many people it says who", listOf("Vicini | Ines Prova: Le chiavi sono dal fornaio"), rows("fornaio"))
        assertEquals("by who wrote it, the last of hers", listOf("Ada Prova | Porto il pane", "Vicini | Ada Prova: Grazie Ines"), rows("ada"))
        assertEquals("a word of each", listOf("Vicini | Ines Prova: Le chiavi sono dal fornaio"), rows("ines chiavi"))
        assertEquals("the name of the conversation", listOf("Vicini | mine: Le prendo dopo il molo"), rows("vicini"))
        assertEquals("a code that has just come is only here", listOf("Banca Prova | Il codice per entrare è 482913. Non darlo a nessuno."), rows("codice banca"))
        for (typed in listOf("ad", "il", "moli", "regata nove", "reagta")) assertEquals(typed, emptyList<String>(), rows(typed))
        assertEquals(listOf(30L, 27L), found("molo").map { it.said.time })
    }

    @Test
    fun `a time that can't be is when the notification came`() {
        assertEquals("what its app says", 40, timeWritten(40, came = 60))
        for (says in listOf(0, -1, Long.MIN_VALUE, 61, Long.MAX_VALUE)) assertEquals("$says", 60, timeWritten(says, came = 60))
    }

    @Test
    fun `the newest words come first, and not the notification that came last`() {
        val again = read(listOf(Line("Ugo Prova", "Al molo alle otto", 5), Line("Ugo Prova", "Arrivo", 60)), title = "Ugo Prova", note = note("ugo", 60))!!
        fun who(most: Int) = (listOf(again) + chats).find(Wanted("molo"), most, opens = true).map { it.said.who }
        assertEquals(listOf("Ada Prova", "Vicini", "Ugo Prova"), who(10))
        assertEquals("also when there is no room for them all", listOf("Ada Prova"), who(1))
    }

    @Test
    fun `it is by who wrote it only when nothing that was typed is left for the words`() {
        fun byWho(typed: String) = found(typed).map { it.said.byWho }
        assertEquals(listOf(true, true), byWho("ada"))
        assertEquals(listOf(true), byWho("banca prova"))
        assertEquals(listOf(false), byWho("banca codice"))
        assertEquals(listOf(false, false), byWho("molo"))
    }

    @Test
    fun `Go opens only a conversation that Android knows of, and only for who wrote it`() {
        fun byGo(typed: String, opens: Boolean = true) = found(typed, opens = opens).map { it.byGo }
        assertEquals("the second is of many people, and its app has not said which conversation it is", listOf(true, false), byGo("ada"))
        assertEquals("a word that somebody wrote", listOf(false, false), byGo("molo"))
        assertEquals("one of the words is not enough", listOf(false), byGo("ada pane"))
        assertEquals(listOf(false), byGo("banca"))
        // Android opens them only for the Home of the phone.
        assertEquals(listOf(false, false), byGo("ada", opens = false))
        assertEquals(listOf("ada", null), found("ada").map { it.chat })
        assertEquals(listOf(null, null), found("ada", opens = false).map { it.chat })
    }

    private val text = Message(1, Writer("+390551234567"), "Ci vediamo al molo", 1_000_000, mine = false)
    private val people = ByNumber(listOf(Person(1, "one", "Ada Prova", null, null, listOf("055 1234567"), null)).named())
    private fun also(line: Line, title: String? = null, ofTexts: Boolean = false, message: Message = text, names: ByNumber? = people): Boolean =
        listOf(message).find(Wanted("molo"), 1, names).single().isAlso(line, title, ofTexts)

    @Test
    fun `the same message in both places is one, whichever app says it again`() {
        val at = text.time + 4000
        assertTrue("with the name", also(Line("Ada Prova", "Ci vediamo al molo", at)))
        assertTrue("as somebody else writes it", also(Line("ADA  prova", "Ci vediamo  al molo\n", at)))
        assertTrue("with the number", also(Line("055 123 4567", "Ci vediamo al molo", at), names = null))
        assertTrue("which is the title", also(Line(null, "Ci vediamo al molo", at), title = "+39 055 1234567", names = null))
        // Somebody else, or something else.
        assertFalse(also(Line("Ines Prova", "Ci vediamo al molo", at)))
        assertFalse(also(Line("055 123 4568", "Ci vediamo al molo", at)))
        assertFalse(also(Line("Ada Prova", "Ci vediamo al molo vecchio", at)))
        assertFalse("nobody says who", also(Line(null, "Ci vediamo al molo", at)))
        assertFalse("written here, and not there", also(Line("Ada Prova", "Ci vediamo al molo", at, mine = true)))
        assertFalse("yesterday she wrote the same", also(Line("Ada Prova", "Ci vediamo al molo", text.time + 86_400_000)))
    }

    @Test
    fun `the app of the text messages may have the name where here there is only a number`() {
        val line = Line("Ada Prova", "Ci vediamo al molo", text.time)
        assertFalse(also(line, names = null))
        assertTrue(also(line, ofTexts = true, names = null))
        assertFalse(also(Line("Ada Prova", "Altro dal molo", text.time), ofTexts = true, names = null))
        assertFalse(also(Line("Ada Prova", "Ci vediamo al molo", text.time - 3_600_000), ofTexts = true, names = null))
        // A long one is not all in its notification.
        val long = Message(2, text.who, "molo " + "e poi ancora ".repeat(60), text.time, mine = false)
        assertTrue(also(Line("Ada Prova", long.said, text.time), message = long))
        assertNotEquals(long.said, Line("Ada Prova", long.said, text.time).said)
    }
}
