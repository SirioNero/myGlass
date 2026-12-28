package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Annul
import io.github.sirionero.myglass.search.Before
import io.github.sirionero.myglass.search.CREATE_NOTE
import io.github.sirionero.myglass.search.Gate
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.HomeList
import io.github.sirionero.myglass.search.Housed
import io.github.sirionero.myglass.search.JotDoes
import io.github.sirionero.myglass.search.JotLine
import io.github.sirionero.myglass.search.JotLook
import io.github.sirionero.myglass.search.JotMark
import io.github.sirionero.myglass.search.JotRow
import io.github.sirionero.myglass.search.JotTitle
import io.github.sirionero.myglass.search.JotTouch
import io.github.sirionero.myglass.search.Jotted
import io.github.sirionero.myglass.search.Jotting
import io.github.sirionero.myglass.search.LINES_BEFORE
import io.github.sirionero.myglass.search.Noted
import io.github.sirionero.myglass.search.Notes
import io.github.sirionero.myglass.search.NotesApp
import io.github.sirionero.myglass.search.Outcome
import io.github.sirionero.myglass.search.Place
import io.github.sirionero.myglass.search.RECENT
import io.github.sirionero.myglass.search.Recent
import io.github.sirionero.myglass.search.Said
import io.github.sirionero.myglass.search.Signed
import io.github.sirionero.myglass.search.Why
import io.github.sirionero.myglass.search.before
import io.github.sirionero.myglass.search.gateOf
import io.github.sirionero.myglass.search.linesAfter
import io.github.sirionero.myglass.search.linesOverAnnul
import io.github.sirionero.myglass.search.look
import io.github.sirionero.myglass.search.offers
import io.github.sirionero.myglass.search.saysShort
import io.github.sirionero.myglass.search.threeWords
import io.github.sirionero.myglass.search.wrote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The row that writes a note in a list of the house: what it says, what a touch does, and what each answer makes of it. */
class JotTest {
    private var now = 1_000_000L
    private val recent = Recent()

    private fun row(text: String = "milk and bread", list: String = "todo.shopping") = JotRow(text, list, recent) { now }

    /** The row, written, with this undo. */
    private fun written(undo: String? = "u1") = row().apply {
        touch(null)
        noted(Noted(Outcome.Done, undo))
    }

    @Test
    fun `before a touch it says where the words go, and a touch sends them once, trimmed`() {
        val row = row("  milk and bread \n")
        assertEquals(JotLook(JotMark.Jot, JotTitle.Write, JotLine.Where, soft = true, JotTouch.Note), row.state.look(null))
        assertEquals(JotDoes.Note("milk and bread"), row.touch(null))
        assertEquals(Jotted.Writing, row.state)
        assertEquals(JotLook(JotMark.Jot, JotTitle.Write, JotLine.Writing, soft = true, JotTouch.Nothing), row.state.look(null))
        // One touch at a time: a second one while it is out sends nothing.
        repeat(3) { assertEquals(JotDoes.Nothing, row.touch(null)) }
        assertEquals(JotDoes.Nothing, row.annul())
    }

    @Test
    fun `written, it says so with what was written, and Annulla takes it out once`() {
        val row = written()
        assertEquals(JotLook(JotMark.Check, JotTitle.Written, JotLine.Text, soft = true, JotTouch.Nothing, Annul.Ready), row.state.look(null))
        assertEquals(JotDoes.Nothing, row.touch(null))
        assertEquals(JotDoes.Unnote("u1"), row.annul())
        assertEquals(JotLook(JotMark.Check, JotTitle.Written, JotLine.Undoing, soft = true, JotTouch.Nothing, Annul.Waiting), row.state.look(null))
        assertEquals(JotDoes.Nothing, row.annul())
        row.unnoted(Noted(Outcome.Done))
        assertEquals(JotLook(JotMark.Jot, JotTitle.Write, JotLine.TakenOut, soft = true, JotTouch.Note), row.state.look(null))
        // Taken out, a touch writes it again.
        assertEquals(JotDoes.Note("milk and bread"), row.touch(null))
        // Without an undo there is no Annulla.
        assertEquals(Annul.None, written(undo = null).state.look(null).annul)
        assertEquals(JotDoes.Nothing, written(undo = null).annul())
    }

    @Test
    fun `each answer to a note is said as the pact has it, and only those that sent nothing let a touch try again`() {
        val said = mapOf(
            Outcome.Busy to JotLine.TryLater, Outcome.Unavailable to JotLine.NotAnswering, Outcome.NoAnswer to JotLine.NotAnswering,
            Outcome.NoNetwork to JotLine.NoNetwork, Outcome.Refused to JotLine.Reconnect, Outcome.NotAllowed to JotLine.NotAllowed,
            Outcome.Off to JotLine.NotAllowed, Outcome.NotSetUp to JotLine.NotAllowed, Outcome.Changed to JotLine.Gone,
        )
        val touch = mapOf(Outcome.Refused to JotTouch.OpenSource, Outcome.NotAllowed to JotTouch.OpenSource, Outcome.Off to JotTouch.OpenSource,
            Outcome.NotSetUp to JotTouch.OpenSource, Outcome.Changed to JotTouch.OpenPage)
        for (outcome in Outcome.entries) {
            val row = row(text = "words for ${outcome.name}")
            row.touch(null)
            row.noted(Noted(outcome, "u1"))
            val look = row.state.look(null)
            when (outcome) {
                Outcome.Done -> assertEquals(JotMark.Check, look.mark)
                Outcome.Sent, Outcome.Silent, Outcome.Unknown, Outcome.Ok, Outcome.Late -> {
                    assertEquals("$outcome", JotLook(JotMark.Unsure, JotTitle.MaybeWritten, JotLine.CheckList, soft = false, JotTouch.Nothing), look)
                    assertEquals("$outcome", JotDoes.Nothing, row.touch(null))
                }
                else -> {
                    // A touch that sent nothing changes the line under the title only.
                    assertEquals("$outcome", JotLook(JotMark.Jot, JotTitle.Write, said.getValue(outcome), soft = false, touch[outcome] ?: JotTouch.Note), look)
                    assertEquals("$outcome", Annul.None, look.annul)
                }
            }
        }
        val refuses = row()
        refuses.touch(null)
        refuses.noted(Noted(Outcome.Silent, refuses = true))
        assertEquals(JotLook(JotMark.Jot, JotTitle.Write, JotLine.Refuses, soft = false, JotTouch.Nothing), refuses.state.look(null))
        assertEquals(JotDoes.Nothing, refuses.touch(null))
    }

    @Test
    fun `a touch that opens the source or the page sends nothing`() {
        for ((outcome, does) in listOf(Outcome.NotAllowed to JotDoes.OpenSource, Outcome.Refused to JotDoes.OpenSource, Outcome.Changed to JotDoes.OpenPage)) {
            val row = row()
            row.touch(null)
            row.noted(Noted(outcome))
            assertEquals("$outcome", does, row.touch(null))
        }
        // Back from the source, the row is asked again: what it said was for before.
        val row = row()
        row.touch(null)
        row.noted(Noted(Outcome.NotAllowed))
        row.touch(null)
        assertEquals(JotDoes.Note("milk and bread"), row.touch(null))
        // The page is opened for the list that is gone as often as it is touched.
        val gone = row()
        gone.touch(null)
        gone.noted(Noted(Outcome.Changed))
        repeat(2) { assertEquals(JotDoes.OpenPage, gone.touch(null)) }
    }

    @Test
    fun `what holds before any touch is said in place of what it would, and a row too long is no button`() {
        assertEquals(Before.TooLong, before("x".repeat(201), 200, refuses = true, allows = false))
        assertEquals(null, before("  " + "x".repeat(200) + "  ", 200, refuses = false, allows = true))
        assertEquals(Before.Refuses, before("milk", 200, refuses = true, allows = false))
        assertEquals(Before.NotAllowed, before("milk", 200, refuses = false, allows = false))
        val row = row()
        assertEquals(JotLook(JotMark.Jot, JotTitle.TooLong, JotLine.AtMost, soft = true, JotTouch.Nothing), row.state.look(Before.TooLong))
        assertEquals(JotDoes.Nothing, row.touch(Before.TooLong))
        assertEquals(JotDoes.Nothing, row.touch(Before.Refuses))
        assertEquals(JotLook(JotMark.Jot, JotTitle.Write, JotLine.NotAllowed, soft = false, JotTouch.OpenSource), row.state.look(Before.NotAllowed))
        assertEquals(JotDoes.OpenSource, row.touch(Before.NotAllowed))
        assertEquals(Jotted.Ready(), row.state)
        // Once something has gone, what holds before is of no account.
        val written = written()
        assertEquals(JotMark.Check, written.state.look(Before.NotAllowed).mark)
    }

    @Test
    fun `each answer to Annulla is said as the pact has it, and Annulla stays only where nothing was taken out`() {
        for (outcome in Outcome.entries) {
            val row = written()
            row.annul()
            row.unnoted(Noted(outcome))
            val look = row.state.look(null)
            val expected = when (outcome) {
                Outcome.Done -> JotLook(JotMark.Jot, JotTitle.Write, JotLine.TakenOut, soft = true, JotTouch.Note)
                Outcome.Sent, Outcome.Silent, Outcome.Unknown, Outcome.Ok -> JotLook(JotMark.Unsure, JotTitle.MaybeTakenOut, JotLine.CheckList, soft = false, JotTouch.Nothing)
                Outcome.Changed -> JotLook(JotMark.Check, JotTitle.Written, JotLine.Changed, soft = false, JotTouch.Nothing)
                Outcome.Late -> JotLook(JotMark.Check, JotTitle.Written, JotLine.TooLate, soft = false, JotTouch.Nothing)
                Outcome.Busy -> failed(JotLine.TryLater)
                Outcome.Unavailable, Outcome.NoAnswer -> failed(JotLine.NotAnswering)
                Outcome.NoNetwork -> failed(JotLine.NoNetwork)
                Outcome.Refused -> failed(JotLine.Reconnect)
                Outcome.NotAllowed, Outcome.Off, Outcome.NotSetUp -> failed(JotLine.NotAllowed)
            }
            assertEquals("$outcome", expected, look)
            // Where Annulla stays it is touched again, and asks for the same line.
            if (look.annul == Annul.Ready) assertEquals("$outcome", JotDoes.Unnote("u1"), row.annul()) else assertEquals("$outcome", JotDoes.Nothing, row.annul())
        }
        val row = written()
        row.annul()
        row.unnoted(Noted(Outcome.Silent, refuses = true))
        assertEquals(failed(JotLine.Refuses), row.state.look(null))
    }

    private fun failed(line: JotLine) = JotLook(JotMark.Check, JotTitle.Written, line, soft = false, JotTouch.Nothing, Annul.Ready, failed = true)

    @Test
    fun `only a line that went, or may have, has the search reach somewhere`() {
        for (outcome in Outcome.entries) {
            val row = row(text = "words for ${outcome.name}")
            row.touch(null)
            assertFalse("while it is written nothing is known", row.state.wrote)
            row.noted(Noted(outcome, "u1"))
            val went = outcome in setOf(Outcome.Done, Outcome.Sent, Outcome.Silent, Outcome.Unknown, Outcome.Ok, Outcome.Late)
            assertEquals("$outcome", went, row.state.wrote)
        }
        val refuses = row()
        refuses.touch(null)
        refuses.noted(Noted(Outcome.Done, "u1", refuses = true))
        assertFalse("a source that refuses has written nothing", refuses.state.wrote)
        assertFalse(row().state.wrote)
        assertTrue("taken out once more is not knowing: what went stays reached", Jotted.Maybe(out = true).wrote)
        assertTrue(Jotted.Kept(Why.TooLate).wrote)
    }

    @Test
    fun `an answer that nobody waits for any more changes nothing`() {
        val row = row()
        row.noted(Noted(Outcome.Done, "u1"))
        assertEquals(Jotted.Ready(), row.state)
        row.unnoted(Noted(Outcome.Done))
        assertEquals(Jotted.Ready(), row.state)
        val written = written()
        written.noted(Noted(Outcome.Changed))
        written.unnoted(Noted(Outcome.Done))
        assertEquals(Jotted.Written("u1"), written.state)
    }

    @Test
    fun `a line that may have gone is not sent again for a minute, from any row of the same words toward the same list`() {
        val first = row()
        first.touch(null)
        first.noted(Noted(Outcome.Silent))
        // One letter more, and back: another row, which says Scrivi, and does not send it.
        val again = row()
        assertEquals(JotLine.Where, again.state.look(null).line)
        assertEquals(JotDoes.Nothing, again.touch(null))
        assertEquals(JotLook(JotMark.Jot, JotTitle.Write, JotLine.TryLater, soft = false, JotTouch.Note), again.state.look(null))
        // With other words, or toward another list, it goes; and spaces at the ends are no other words.
        assertTrue(row(text = "milk and bread!").touch(null) is JotDoes.Note)
        assertTrue(row(list = "todo.chores").touch(null) is JotDoes.Note)
        assertEquals(JotDoes.Nothing, row(text = " milk and bread ").touch(null))
        now += RECENT - 1
        assertEquals(JotDoes.Nothing, row().touch(null))
        now += 1
        assertEquals(JotDoes.Note("milk and bread"), row().touch(null))
        // What has gone for sure is the source's to stop, for its minute: myGlass knows it was written, and keeps nothing of it.
        val done = row(text = "eggs")
        done.touch(null)
        done.noted(Noted(Outcome.Done, "u1"))
        assertTrue(row(text = "eggs").touch(null) is JotDoes.Note)
    }

    /**
     * Thousands of searches, each with what somebody may do in any order: type a letter or take it back, touch the row twice, touch
     * Annulla, close the search and open it again, while the source answers late, never, or after the wait is over, with anything.
     * Never two notes for a touch, never one without a touch, never "Written" where the source has not said done, and never are the
     * words taken from the field.
     */
    @Test
    fun `whatever is done and answered, a touch sends one note at the most, and only what is so is said`() {
        val random = Random(28)
        val words = listOf("milk and bread", "milk and bread ", "call the plumber", "milk and breadx", "buy  stamps")
        repeat(3000) { search ->
            val recent = Recent()
            var typed = words.random(random)
            var row = JotRow(typed, "todo.shopping", recent) { now }
            // The calls that are out there: each is for the row that made it, and is heard once at the most.
            class Out(val row: JotRow, val note: Boolean, val text: String?)
            val out = ArrayList<Out>()
            var touches = 0
            var sent = 0
            val done = HashSet<JotRow>()
            // When a line may have gone, as who looks at the rows has seen it.
            val maybe = HashMap<String, Long>()
            fun heard(call: Out, answer: Noted) {
                val was = call.row.state
                if (call.note) call.row.noted(answer) else call.row.unnoted(answer)
                val state = call.row.state
                if (call.note && was == Jotted.Writing && state is Jotted.Written) {
                    assertEquals("search $search", Outcome.Done, answer.outcome)
                    done += call.row
                }
                if (call.note && was == Jotted.Writing && state is Jotted.Maybe) maybe[call.text!!] = now
            }
            repeat(random.nextInt(1, 40)) {
                when (random.nextInt(9)) {
                    0, 1 -> {
                        touches++
                        when (val does = row.touch(listOf(null, null, null, Before.NotAllowed, Before.TooLong).random(random))) {
                            is JotDoes.Note -> {
                                sent++
                                assertEquals("search $search", typed.trim(), does.text)
                                assertFalse("search $search: a line that may have gone went again", maybe[does.text]?.let { now - it < RECENT } == true)
                                val call = Out(row, note = true, text = does.text)
                                // Another call is out there: the source is not even asked, and the row hears that at once.
                                if (out.isNotEmpty()) heard(call, Noted(Outcome.Busy)) else out += call
                            }
                            is JotDoes.Unnote -> error("a touch on the row took something back")
                            else -> {}
                        }
                    }
                    2 -> when (val does = row.annul()) {
                        is JotDoes.Unnote -> Out(row, note = false, text = null).let { if (out.isNotEmpty()) heard(it, Noted(Outcome.Busy)) else out += it }
                        JotDoes.Nothing -> {}
                        else -> error("Annulla did $does")
                    }
                    // A letter more, or one less: another row, as the field says.
                    3 -> {
                        typed = words.random(random)
                        row = JotRow(typed, "todo.shopping", recent) { now }
                    }
                    // The search is closed, and opened again with the same words: the row begins again, and what is out there is heard by nobody.
                    4 -> row = JotRow(typed, "todo.shopping", recent) { now }
                    5, 6 -> if (out.isNotEmpty()) {
                        val call = out.removeAt(random.nextInt(out.size))
                        heard(call, Noted(Outcome.entries.random(random), if (random.nextBoolean()) "u1" else null, refuses = random.nextInt(20) == 0))
                    }
                    7 -> now += random.nextLong(1, 20_000)
                    // The wait is over: the source has not answered in time.
                    8 -> if (out.isNotEmpty()) heard(out.removeAt(0), Noted(Outcome.Silent))
                }
                val state = row.state
                if (state is Jotted.Written || state is Jotted.Undoing || state is Jotted.Kept) assertTrue("search $search: written without a done", row in done)
                assertEquals("search $search: the words are those of the field", typed, row.text)
            }
            assertTrue("search $search: $sent notes for $touches touches", sent <= touches)
        }
    }

    @Test
    fun `what the row has come to is kept out of it, and toward an app of notes only the first touch opens it`() {
        val list = Place.Listed(HomeList("todo.note", "Note"), "Note", 200)
        val kept = Jotting("milk and bread", list, recent) { now }
        val row = kept.row!!
        row.touch(null)
        row.noted(Noted(Outcome.Done, "u1"))
        kept.state = row.state
        kept.touched = true
        // The row that comes back in sight finds it as it was left, Annulla too.
        assertSame(row, kept.row)
        assertEquals(Jotted.Written("u1"), kept.state)
        assertTrue(kept.touched)
        assertEquals(Annul.Ready, kept.state.look(null).annul)
        val app = Place.App(NotesApp(Signed("org.example.notes", "a1b2"), "Notes", "org.example.notes.New", CREATE_NOTE))
        val toApp = Jotting("milk and bread", app, recent) { now }
        assertNull("toward an app there is no list to write in", toApp.row)
        // Two quick touches, or one of who has the screen read after a finger: the app opens once with the words.
        assertTrue(toApp.opens())
        repeat(3) { assertFalse(toApp.opens()) }
        // Other words, or the same in another search, are another row.
        assertTrue(Jotting("milk and bread!", app, recent) { now }.opens())
        assertTrue(Jotting("milk and bread", app, recent) { now }.opens())
    }

    @Test
    fun `under the title there are two lines before the touch, and after it those that the title leaves free, and the row never grows`() {
        // At 100% all is one line, and stays so.
        assertEquals(1, linesAfter(titleAt = 1, lineAt = 1, now = 1))
        // With the largest letters «Scrivi “…” in Note» takes three lines and the line under it two: «Scrivo…», under the same title,
        // keeps two, and what was written, under «Scritta in Note» in one line, has four.
        assertEquals(2, linesAfter(titleAt = 3, lineAt = 2, now = 3))
        assertEquals(4, linesAfter(titleAt = 3, lineAt = 2, now = 1))
        assertEquals("one at least", 1, linesAfter(titleAt = 1, lineAt = 1, now = 3))
        // Over Annulla, what took the place of the title has the room of title and line at the touch, less the 8 + 40 dp of Annulla.
        assertEquals(3, linesOverAnnul(3, 2, titleLine = 35f, lineLine = 33f, annul = 48f))
        assertEquals(1, linesOverAnnul(2, 1, titleLine = 35f, lineLine = 33f, annul = 48f))
        assertEquals("one at least, which the row always has room for", 1, linesOverAnnul(1, 1, 35f, 33f, 48f))
        // Whatever the title says after the touch, with no more lines than then, title and line take no more room than at the touch.
        for (titleAt in 1..3) for (lineAt in 1..LINES_BEFORE) for (now in 1..titleAt) {
            assertTrue("$titleAt, $lineAt, $now", now * 35f + linesAfter(titleAt, lineAt, now) * 33f <= titleAt * 35f + lineAt * 33f)
            val over = linesOverAnnul(titleAt, lineAt, 35f, 33f, 48f)
            if (over > 1) assertTrue("$titleAt, $lineAt over Annulla", over * 35f + 48f <= titleAt * 35f + lineAt * 33f)
        }
    }

    @Test
    fun `where to look is never cut, and where it is not whole in the lines left the words of before take its place`() {
        // At 100% «Controlla l’elenco in Home Assistant» is one line, and so is the one left under «Forse scritta in Note».
        assertFalse(saysShort(whole = 1, room = 1))
        // At 130% and 150%, with a short note, it takes two where one is left: «Controlla l’elenco».
        assertTrue(saysShort(whole = 2, room = 1))
        // At 200% it is the second of two lines, and two are left.
        assertFalse(saysShort(whole = 2, room = 2))
        assertTrue(saysShort(whole = 3, room = 2))
        // The lines it has to be whole in are those the title leaves after the touch: the row does not grow for it.
        assertTrue(saysShort(whole = 2, room = linesAfter(titleAt = 1, lineAt = 1, now = 1)))
        assertFalse(saysShort(whole = 2, room = linesAfter(titleAt = 3, lineAt = 2, now = 2)))
    }

    @Test
    fun `a place for notes is offered after the people, for three words`() {
        assertTrue(threeWords("comprare il latte"))
        assertTrue(threeWords("  comprare\til   latte  "))
        assertFalse(threeWords("comprare latte"))
        assertFalse(threeWords("comprare  latte  "))
        assertEquals(listOf(Group.House, Group.People), offers("comprare il latte") { true })
        assertEquals(listOf(Group.People, Group.Jot), offers("comprare il latte") { it != Group.House })
        assertEquals(listOf(Group.Jot, Group.Files), offers("comprare il latte") { it != Group.House && it != Group.People })
        assertEquals("two words are seldom a note", listOf(Group.People, Group.Files), offers("comprare latte") { it != Group.House })
        assertEquals(emptyList<Group>(), offers("comprare latte") { it == Group.Jot })
        assertEquals("who asks for a day is offered the events first", listOf(Group.Events, Group.Jot), offers("the day after tomorrow") { it == Group.Events || it == Group.Jot })
    }

    @Test
    fun `the row of a note knows of its source what the source said of itself`() {
        assertEquals("until it says, it may write them", Gate(), gateOf(Housed()))
        assertEquals(Gate(), gateOf(Housed(said = Said.Ready, notes = Notes.On)))
        assertEquals("one that says nothing of notes is from before them", Gate(writes = false), gateOf(Housed(said = Said.Ready, notes = Notes.None)))
        assertEquals(Gate(allows = false), gateOf(Housed(said = Said.Ready, notes = Notes.Off)))
        assertEquals(Gate(allows = false), gateOf(Housed(said = Said.Off)))
        assertEquals(Gate(allows = false), gateOf(Housed(said = Said.NotSetUp)))
        assertEquals(Gate(refuses = true), gateOf(Housed(said = Said.Refuses)))
        assertEquals(Gate(writes = false), gateOf(Housed(said = Said.Older)))
        assertEquals(Gate(writes = false), gateOf(Housed(said = Said.Newer)))
    }
}
