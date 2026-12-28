package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Answers
import io.github.sirionero.myglass.search.Browsed
import io.github.sirionero.myglass.search.Calm
import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.EventApp
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.Grants
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Heard
import io.github.sirionero.myglass.search.INSIDE
import io.github.sirionero.myglass.search.Knock
import io.github.sirionero.myglass.search.Listed
import io.github.sirionero.myglass.search.OnItsWay
import io.github.sirionero.myglass.search.Piece
import io.github.sirionero.myglass.search.OwnResults
import io.github.sirionero.myglass.search.PlayerApp
import io.github.sirionero.myglass.search.PlayerLine
import io.github.sirionero.myglass.search.Reply
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.Signed
import io.github.sirionero.myglass.search.Track
import io.github.sirionero.myglass.search.after
import io.github.sirionero.myglass.search.answered
import io.github.sirionero.myglass.search.arrivals
import io.github.sirionero.myglass.search.arrived
import io.github.sirionero.myglass.search.awaits
import io.github.sirionero.myglass.search.byGo
import io.github.sirionero.myglass.search.few
import io.github.sirionero.myglass.search.firstOf
import io.github.sirionero.myglass.search.forGo
import io.github.sirionero.myglass.search.inRow
import io.github.sirionero.myglass.search.insideRows
import io.github.sirionero.myglass.search.keptPlayers
import io.github.sirionero.myglass.search.mayOfferPlayers
import io.github.sirionero.myglass.search.of
import io.github.sirionero.myglass.search.ofNow
import io.github.sirionero.myglass.search.offered
import io.github.sirionero.myglass.search.ownCover
import io.github.sirionero.myglass.search.paused
import io.github.sirionero.myglass.search.pieces
import io.github.sirionero.myglass.search.playerLine
import io.github.sirionero.myglass.search.playersOffered
import io.github.sirionero.myglass.search.sendable
import io.github.sirionero.myglass.search.then
import io.github.sirionero.myglass.search.turnedOff
import io.github.sirionero.myglass.search.with
import io.github.sirionero.myglass.search.withInside
import io.github.sirionero.myglass.search.withJot
import io.github.sirionero.myglass.search.writtenIn
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.ZoneId
import java.util.Locale

/** What is made of the words alone, as Search.last makes it: the rows that are always there. */
private val WORDS_ALONE = setOf(Group.Plan, Group.Web, Group.Stores, Group.Jot, Group.FromWeb)

/** What may go to a music app with a touch, which app may be asked, and where what it says goes. */
class SearchPlayersTest {
    private val app = "org.example.music"
    private val mine = Signed(app, "a1".repeat(32))
    private val other = Signed("org.example.other", "b2".repeat(32))

    @Test
    fun `the words of a song may go, with a touch`() {
        val songs = listOf(
            "Bohemian Rhapsody", "Via con me", "Piazza Grande", "Abbey Road", "Penny Lane", "Street Spirit", "Blink-182", "Sum 41", "Maroon 5",
            "Area 51", "1999 Prince", "2112 Rush", "99 Luftballons", "Mambo No. 5", "will.i.am", "Feel.Good.Inc", "Mr. Brightside", "deadmau5",
            "Sigur Rós", "àèì", "@mario", "  lucio battisti  ", "uno due tre quattro cinque", "a".repeat(40),
        )
        for (words in songs) assertTrue(words, sendable(words, sum = false))
    }

    @Test
    fun `nothing goes that says something of somebody, nor what is too short or too long to be a title`() {
        val not = listOf(
            // Less than three letters, more than forty signs or five words.
            "", "ab", "U2", "a1", "ab 12", "19-2000", "uno due tre quattro cinque sei", "a".repeat(41),
            // A phone number, also with the words around it and with its signs.
            "Mario 3331234567", "tel 333 123 4567", "Mario (055) 12-34-56", "+39 333 1234567 casa",
            // A mail, an address on the web.
            "mario.rossi@mail.it", "scrivi a mario@example", "www.example.org", "https://x.y", "example.com", "deadmau5.com/x", "Just do.it",
            // A street with its number.
            "via Roma 12", "Corso Buenos Aires 5", "10 Downing Street", "Piazza Grande 3",
            // A number of more than six figures, also as a date or a card; a code of letters and figures.
            "conto 1234567", "nato il 12/03/1985", "carta 1234 5678 9012 3456", "RSSMRA85T10A562S", "IT60X0542811101000000123456",
        )
        for (words in not) assertFalse(words, sendable(words, sum = false))
        // A sum, as the search reads it: of that it knows more than the words.
        assertFalse(sendable("tre per cinque", sum = true))
    }

    private fun track(id: String) = Track(id, "Title $id", null, null)

    @Test
    fun `what an app said is for the words it was asked with, and goes with them`() {
        val asking = emptyList<Reply>().with("prova", app, Heard.Asking, asked = 1)
        assertEquals(listOf("prova $app Asking"), asking.said())
        val found = asking.answered(app, 1, Heard.Songs(listOf(track("1"))))
        assertEquals(listOf("prova $app [1]"), found.said())
        // One that answers when it was asked again since has no place: the place is of the last time.
        assertEquals(found.said(), found.answered(app, 0, Heard.Refused).said())
        // A second app goes under it; the first asked again stays in its place, and so does the second.
        val two = found.with("prova", other.app, Heard.Asking, asked = 2)
        assertEquals(listOf("prova $app [1]", "prova ${other.app} Asking"), two.said())
        assertEquals(listOf("prova $app Asking", "prova ${other.app} Asking"), two.with("prova", app, Heard.Asking, asked = 3).said())
        // The words are those that were typed but for the spaces at their ends; with others what was said for these goes.
        assertEquals(2, two.of(" prova ").size)
        assertEquals(emptyList<Reply>(), two.of("prov"))
        assertEquals(emptyList<Reply>(), two.of("prova x"))
        assertEquals(listOf("altro $app Asking"), two.with("altro", app, Heard.Asking, asked = 4).said())
    }

    private fun List<Reply>.said() = map { reply ->
        val heard = when (val one = reply.heard) {
            Heard.Asking -> "Asking"
            Heard.Refused -> "Refused"
            Heard.Late -> "Late"
            is Heard.Songs -> one.songs.map { it.id }.toString()
            is Heard.Trouble -> one.trouble.name
        }
        "${reply.words} ${reply.app} $heard"
    }

    @Test
    fun `one that did not answer in time is no no, and a second touch asks it again in its place`() {
        val none = emptySet<String>()
        // A no, or a search that it can't do: until it is turned off and on, its name opens its own search, or is not there.
        assertEquals(setOf(app), none.after(app, Heard.Refused))
        assertEquals(setOf(app, other.app), setOf(other.app).after(app, Heard.Refused))
        // Slow once, as an app whose process begins cold, or that asks a server of its own: it is as it was.
        assertEquals(none, none.after(app, Heard.Late))
        assertEquals(setOf(other.app), setOf(other.app).after(app, Heard.Late))
        assertEquals(none, none.after(app, Heard.Asking))
        // What answers lets itself be searched, also with nothing for those words.
        assertEquals(setOf(other.app), setOf(app, other.app).after(app, Heard.Songs(emptyList())))
        assertEquals(none, setOf(app).after(app, Heard.Songs(listOf(track("1")))))
        // That it did not answer is for those words, in its place; asked again, it is in the same place.
        val late = emptyList<Reply>().with("prova", app, Heard.Asking, asked = 1).answered(app, 1, Heard.Late)
        assertEquals(listOf("prova $app Late"), late.said())
        val two = late.with("prova", other.app, Heard.Asking, asked = 2)
        assertEquals(listOf("prova $app Asking", "prova ${other.app} Asking"), two.with("prova", app, Heard.Asking, asked = 3).said())
        assertEquals(emptyList<Reply>(), late.of("prova x"))
    }

    @Test
    fun `with the search closed and kept, what came stays and what is still asked goes, to be touched again`() {
        val third = "org.example.third"
        val replies = emptyList<Reply>()
            .with("prova", app, Heard.Asking, asked = 1)
            .with("prova", other.app, Heard.Songs(listOf(track("1")), more = true), asked = 2)
            .with("prova", third, Heard.Refused, asked = 3)
        val paused = replies.paused()
        assertEquals(listOf("prova ${other.app} [1]", "prova $third Refused"), paused.said())
        // The songs that came are all there is: nobody looks in its other services for it any more.
        assertFalse((paused.first().heard as Heard.Songs).more)
        assertEquals(listOf("prova $app Late"), emptyList<Reply>().with("prova", app, Heard.Late, asked = 4).paused().said())
        // Asked again with a touch, the app is where it would be.
        assertEquals(listOf("prova ${other.app} [1]", "prova $third Refused", "prova $app Asking"), paused.with("prova", app, Heard.Asking, asked = 5).said())
    }

    /** A connection, as [OnItsWay] holds it: one is not another, whatever it is for. */
    private class Way(val name: String) {
        override fun toString() = name
    }

    @Test
    fun `a connection that has ended is held by nobody, nor is the screen that asked for it`() {
        val stopped = mutableListOf<Way>()
        val ways = OnItsWay<String, Way> { stopped += it }
        val (first, second, theirs) = listOf(Way("first"), Way("second"), Way("theirs"))
        ways.start(app, first)
        ways.start(other.app, theirs)
        assertEquals(mapOf(app to first, other.app to theirs), ways.now)
        // Asked again, the one before is let go, and the other app's stays.
        ways.start(app, second)
        assertEquals(listOf(first), stopped)
        assertEquals(mapOf(app to second, other.app to theirs), ways.now)
        // The one let go ends later: the place is not its own any more.
        ways.ended(app, first)
        assertEquals(mapOf(app to second, other.app to theirs), ways.now)
        // A song that has played, or whose time is over: nothing holds it, nor what it was to tell the row that asked for it.
        ways.ended(app, second)
        ways.ended(other.app, theirs)
        assertEquals(emptyMap<String, Way>(), ways.now)
        assertEquals(listOf(first), stopped)
        // Nobody waits any more: all are let go, and one that ends after that changes nothing.
        val (third, fourth) = listOf(Way("third"), Way("fourth"))
        ways.start(app, third)
        ways.start(other.app, fourth)
        ways.stopAll()
        assertEquals("in no order", setOf(first, third, fourth), stopped.toSet())
        assertEquals(3, stopped.size)
        ways.ended(app, third)
        assertEquals(emptyMap<String, Way>(), ways.now)
        // The same one twice is not let go by itself.
        ways.start(app, third)
        ways.start(app, third)
        assertEquals(3, stopped.size)
    }

    @Test
    fun `an app turned off is let go at once, and of what it says after that nothing is read`() {
        val asked = emptyList<Reply>().with("prova", app, Heard.Asking, asked = 1).with("prova", other.app, Heard.Asking, asked = 2)
        assertTrue(asked.awaits(app, 1))
        assertTrue(asked.awaits(other.app, 2))
        // Turned off in the page while it is asked: what it said goes, and what it says after that has no place; the other's has.
        val off = asked.turnedOff(app)
        assertEquals(listOf("prova ${other.app} Asking"), off.said())
        assertFalse(off.awaits(app, 1))
        assertTrue(off.awaits(other.app, 2))
        // Once it has answered, too: its songs go with it, and so do their covers, which are of the answers there are.
        val answered = asked.answered(app, 1, Heard.Songs(listOf(track("1"))))
        assertTrue(answered.awaits(app, 1))
        assertEquals(listOf("prova ${other.app} Asking"), answered.turnedOff(app).said())
        // Turned on again and asked, it is another time, which has its place; the one before has none.
        val again = off.with("prova", app, Heard.Asking, asked = 3)
        assertTrue(again.awaits(app, 3))
        assertFalse(again.awaits(app, 1))
        // Asked again with a second touch, or with other words: what it says for the time before has no place either.
        assertFalse(again.with("prova", app, Heard.Asking, asked = 4).awaits(app, 3))
        assertFalse(again.with("altro", other.app, Heard.Asking, asked = 5).awaits(app, 3))
        // Its search is let go at once, and only its own: the other app's goes on.
        val stopped = mutableListOf<Way>()
        val ways = OnItsWay<String, Way> { stopped += it }
        val (mine, theirs) = listOf(Way("mine"), Way("theirs"))
        ways.start(app, mine)
        ways.start(other.app, theirs)
        ways.stop(app)
        assertEquals(listOf(mine), stopped)
        assertEquals(mapOf(other.app to theirs), ways.now)
        // When it ends after that nothing changes, and there is nothing more to let go.
        ways.ended(app, mine)
        ways.stop(app)
        assertEquals(listOf(mine), stopped)
        assertEquals(mapOf(other.app to theirs), ways.now)
    }

    @Test
    fun `a name that comes to the side, where another was, counts no touch for half a second`() {
        val calm = Calm().apply { sees("search", 0) }
        val knock = Knock(calm)
        knock.says("$app false maestrale", 1_000)
        knock.lies(400f, 900f, 10f, 1_000)
        assertTrue(knock.click(1_500))
        // The name before it is gone: it comes where that was, at the same height, under a finger that was for that one.
        knock.lies(200f, 900f, 10f, 2_000)
        assertFalse(knock.click(2_100))
        knock.down(2_499)
        assertFalse(knock.up())
        knock.down(2_500)
        assertTrue(knock.up())
        // A little to a side, up or down, is nothing.
        knock.lies(208f, 892f, 10f, 3_000)
        assertTrue(knock.click(3_000))
        // To the start of the line under it.
        knock.lies(208f, 1_050f, 10f, 4_000)
        assertFalse(knock.click(4_200))
        assertTrue(knock.click(4_500))
    }

    @Test
    fun `a cover is read only from a provider of the same app, by what Android says of it`() {
        val owners = mapOf("org.example.music.covers" to app, "covers" to app, "org.example.music" to other.app)
        fun own(scheme: String?, authority: String?) = ownCover(scheme, authority, app) { owners[it] }
        assertTrue(own("content", "org.example.music.covers"))
        assertTrue(own("content", "covers"))
        // Whatever the address says of itself: here the name is that of the app, and the provider of another.
        assertFalse(own("content", "org.example.music"))
        assertFalse(own("content", "org.example.music.unknown"))
        // Never from the network or a file, and never with a user or a port in the authority.
        for (scheme in listOf("http", "https", "file", "android.resource", null)) assertFalse("$scheme", own(scheme, "covers"))
        for (authority in listOf("someone@covers", "covers:80", "", null)) assertFalse("$authority", own("content", authority))
        assertFalse(ownCover("content", "covers@other", app) { app })
    }

    private fun section(group: Group, vararg rows: String) = Section(group, rows.toList())

    private fun Piece<String>.said() = when (this) {
        is Piece.Rows -> "${section.group}${section.rows}"
        is Piece.Offers -> "offers$groups"
    }

    @Test
    fun `what the slow sources find late comes in the order it comes, and nothing that is there moves`() {
        val files = section(Group.Files, "f")
        val people = section(Group.People, "p")
        val notices = section(Group.Notices, "n")
        var order = emptyList<String>()
        fun now(found: List<Section<String>>): String {
            val (late, next) = arrived(found, order)
            order = next
            return late.joinToString(" ") { it.said() }
        }
        assertEquals("Files[f]", now(listOf(files)))
        // The slow source that comes after another goes under it, whatever its group, and so does a third.
        assertEquals("Files[f] People[p]", now(listOf(people, files)))
        assertEquals("Files[f] People[p] Notices[n]", now(listOf(notices, people, files)))
        // What is not there any more leaves its place to those under it.
        assertEquals("Files[f] Notices[n]", now(listOf(notices, files)))
        assertEquals("", now(emptyList()))
    }

    @Test
    fun `the rows inside the music and video apps are where their groups belong among what came in time, and over what comes late`() {
        val found = Answers(listOf(section(Group.People, "p"), section(Group.Downloads, "d"), section(Group.Web, "w")), listOf(section(Group.Files, "f")))
        val now = listOf(section(Group.Pages, "s"))
        val inside = listOf(section(Group.Listen, "spotify", "xonos"), section(Group.Watch, "youtube"))
        assertEquals(
            "Pages[s] People[p] Listen[spotify, xonos] Watch[youtube] Downloads[d] Web[w] offers[People] Files[f]",
            pieces(now, found.withInside(inside), listOf(Group.People)).joinToString(" ") { it.said() },
        )
        // With other words they are those of the words now, and without any they go: the rest stays as it was.
        val then = found.withInside(inside).withInside(listOf(section(Group.Listen, "xonos")))
        assertEquals("Pages[s] People[p] Listen[xonos] Downloads[d] Web[w] Files[f]", pieces(now, then, emptyList()).joinToString(" ") { it.said() })
        assertEquals("Pages[s] People[p] Downloads[d] Web[w] Files[f]", pieces(now, then.withInside(emptyList()), emptyList()).joinToString(" ") { it.said() })
        assertTrue(found.withInside(emptyList()) === found)
    }

    @Test
    fun `the card of a new event is right under what the phone found, over the rows inside the music and video apps`() {
        val found = Answers(listOf(section(Group.Files, "f"), section(Group.Plan, "e"), section(Group.Downloads, "d"), section(Group.Web, "w")))
        val inside = listOf(section(Group.Listen, "xonos"), section(Group.Watch, "youtube"))
        assertEquals(
            "Files[f] Plan[e] Listen[xonos] Watch[youtube] Downloads[d] Web[w]",
            pieces(emptyList(), found.withInside(inside), emptyList()).joinToString(" ") { it.said() },
        )
        // Without anything that the phone found it is at the top.
        val words = Answers(listOf(section(Group.Plan, "e"), section(Group.Web, "w"))).withInside(inside)
        assertEquals("Plan[e] Listen[xonos] Watch[youtube] Web[w]", pieces(emptyList(), words, emptyList()).joinToString(" ") { it.said() })
    }

    @Test
    fun `the row of a note is right under what the phone found where the words are a note, and stays at the end where they may be a title`() {
        val found = Answers(listOf(section(Group.Files, "f"), section(Group.Downloads, "d"), section(Group.Web, "w"), section(Group.Stores, "s"), section(Group.Jot, "j"), section(Group.FromWeb, "x")))
        val inside = listOf(section(Group.Listen, "xonos"), section(Group.Watch, "youtube"))
        fun said(answers: Answers<String>) = pieces(emptyList(), answers, emptyList()).joinToString(" ") { it.said() }
        // The rows made of the words alone, as Search.last makes them: those that are always there.
        fun <T> Answers<T>.jotted(typed: String) = withJot(typed, all.filter { it.group in WORDS_ALONE })
        // Three words or more: under the files, over the music and video apps, the downloads, the web, the stores and what it says.
        assertEquals("Files[f] Jot[j] Listen[xonos] Watch[youtube] Downloads[d] Web[w] Stores[s] FromWeb[x]", said(found.withInside(inside).jotted("comprare latte e pane")))
        // Two words without a time may be a song, which comes first: the row of a note stays where it was.
        assertEquals("Files[f] Listen[xonos] Watch[youtube] Downloads[d] Web[w] Stores[s] Jot[j] FromWeb[x]", said(found.withInside(inside).jotted("bohemian rhapsody")))
        assertTrue(found.jotted("bohemian rhapsody") === found)
        // With the card of a new event two words are enough, and the card is over all of it.
        val plan = Answers(listOf(section(Group.Plan, "e")) + found.first).withInside(inside)
        assertEquals("Plan[e] Files[f] Jot[j] Listen[xonos] Watch[youtube] Downloads[d] Web[w] Stores[s] FromWeb[x]", said(plan.jotted("cena sabato")))
        // Without music apps it is over the downloads; without anything that the phone found, at the top.
        assertEquals("Files[f] Jot[j] Downloads[d] Web[w] Stores[s] FromWeb[x]", said(found.jotted("comprare latte e pane")))
        assertEquals("Jot[j] Web[w]", said(Answers(listOf(section(Group.Web, "w"), section(Group.Jot, "j"))).jotted("comprare latte e pane")))
        // Without the row of a note all is as it was.
        val none = Answers(listOf(section(Group.Files, "f"), section(Group.Web, "w")))
        assertTrue(none.jotted("comprare latte e pane") === none)
        // What came late stays under all of it, the files too: nothing moves under a finger.
        val late = Answers(listOf(section(Group.Downloads, "d"), section(Group.Web, "w"), section(Group.Jot, "j")), listOf(section(Group.Files, "f")))
        assertEquals("Jot[j] Listen[xonos] Downloads[d] Web[w] Files[f]", said(late.withInside(inside.take(1)).jotted("comprare latte e pane")))
        // And how many apps to download are there does not change over them: the row of a note is not something that the phone found.
        val apps = Answers(listOf(section(Group.Downloads, "d"), section(Group.Web, "w"), section(Group.Jot, "j")))
        val over = apps.jotted("comprare latte e pane").all.map { it.group }
        assertEquals(listOf(Group.Jot, Group.Downloads, Group.Web), over)
        assertEquals(apps.all.map { it.group }.few(Group.Downloads), over.few(Group.Downloads))
        // Over the web, Go opens the web as before, and never the note.
        val typed = "comprare latte e pane"
        val web = Section(Group.Web, listOf(Found.Web(typed)))
        val overWeb = Answers(listOf(web, Section(Group.Jot, listOf(Found.Jot(typed))))).jotted(typed)
        assertEquals(listOf(Group.Jot, Group.Web), overWeb.first.map { it.group })
        assertEquals(web.rows.first(), firstOf(emptyList(), overWeb.forGo, all = true) { it.byGo })
    }

    @Test
    fun `three words that come all at once have the row of a note in the first frame, over the music apps as after`() {
        // A recent search touched, a paste, the voice: the words before were none, and what the slow sources found was for none.
        val typed = "comprare latte e pane"
        val last = listOf(section(Group.Web, "w"), section(Group.Jot, "j"), section(Group.FromWeb, "x"))
        val inside = listOf(section(Group.Listen, "xonos"), section(Group.Watch, "youtube"))
        fun said(answers: Answers<String>) = pieces(emptyList(), answers, emptyList()).joinToString(" ") { it.said() }
        // With the letter, before the slow sources answer: the note is over the music apps, made of the words alone as they are.
        val first = Answers<String>(emptyList()).ofNow(last, emptySet()).withInside(inside).withJot(typed, last)
        assertEquals("Jot[j] Listen[xonos] Watch[youtube]", said(first))
        // 150 to 500 ms later what they found comes, and nothing more over the music apps: the web comes under them.
        val shown = Answers(emptyList<Section<String>>().then(last)).ofNow(last, last.mapTo(HashSet()) { it.group }).withInside(inside).withJot(typed, last)
        assertEquals("Jot[j] Listen[xonos] Watch[youtube] Web[w] FromWeb[x]", said(shown))
        // And so with the files that they found: they go over both, which keep their order.
        val files = Answers(listOf(section(Group.Files, "f")).then(last)).ofNow(last, last.mapTo(HashSet()) { it.group }).withInside(inside).withJot(typed, last)
        assertEquals("Files[f] Jot[j] Listen[xonos] Watch[youtube] Web[w] FromWeb[x]", said(files))
        // Two words that may be a title: there it is at the end, and comes with the web, under all that is there already.
        val title = "bohemian rhapsody"
        val two = Answers<String>(emptyList()).ofNow(last, emptySet()).withInside(inside).withJot(title, last)
        assertEquals("Listen[xonos] Watch[youtube]", said(two))
        // Without the row of a note, as where nobody chose where notes go, the first frame has the music apps alone.
        val none = last.filter { it.group != Group.Jot }
        assertEquals("Listen[xonos] Watch[youtube]", said(Answers<String>(emptyList()).ofNow(none, emptySet()).withInside(inside).withJot(typed, none)))
    }

    @Test
    fun `Go skips the rows inside the music and video apps, and opens what is under them, as it did under «Search … in»`() {
        val typed = "ricetta tiramisù"
        val inside = insideRows(typed, listOf(PlayerApp(mine, "org.example.Browse", "Friend", searches = "org.example.Search")))
        fun found(vararg them: Section<Found>) = Answers(them.toList()).withInside(inside)
        fun best(vararg them: Section<Found>) = firstOf(emptyList(), found(*them).forGo, all = true) { it.byGo }
        val web = Section(Group.Web, listOf(Found.Web(typed)))
        // Nothing that the phone found: the row of the music app is at the top, and the web under it is the best, which Go opens.
        assertEquals(listOf(Group.Listen, Group.Web), found(web).first.map { it.group })
        assertEquals(web.rows.first(), best(web))
        // And so an app to download, which is over the web.
        val download = Section(Group.Downloads, listOf(Found.Download(Listed("org.example.app", "Esempio", "", emptyList()))))
        assertEquals(download.rows.first(), best(download, web))
        // What the phone finds at once is over them, and the best as before.
        val sum = Section(Group.Sums, listOf(Found.Sum("1+1", "2", "2")))
        assertEquals(sum.rows.first(), firstOf(listOf(sum), found(web).forGo, all = true) { it.byGo })
        // The card of a new event, which Go never opens, is the first that it may look at: then there is no best, as without them.
        val zone = ZoneId.of("Europe/Rome")
        val written = writtenIn("dentista martedì alle 15", 1_798_000_000_000, zone, Locale.ITALY)!!
        val plan = Section(Group.Plan, listOf(Found.Plan(written, EventApp())))
        assertNull(best(plan, web))
        // The rows of the apps themselves are still there, where Go does not look.
        assertTrue(found(web).waited.any { it.group == Group.Listen })
        assertFalse(found(web).forGo.any { it.group in INSIDE })
    }

    @Test
    fun `one that says no to the words keeps its place in the row until other words, and one with a search of its own stays there`() {
        val friend = PlayerApp(mine, "org.example.Browse", "Friend", searches = "org.example.Search")
        val shy = PlayerApp(other, "org.example.Browse", "Shy", searches = null)
        val both = listOf(friend, shy)
        assertEquals(both, both.inRow(emptySet(), emptySet()))
        // It has just said no to these words, with its name there: it stays where it was, and what is under the row stays too.
        assertEquals(both, both.inRow(setOf(shy.app), setOf(shy.app)))
        assertEquals(listOf(shy), listOf(shy).inRow(setOf(shy.app), setOf(shy.app)))
        // With other words it is not there any more, and alone it takes the row with it; one that opens its own search is there.
        assertEquals(listOf(friend), both.inRow(setOf(shy.app, friend.app), emptySet()))
        assertEquals(emptyList<PlayerApp>(), listOf(shy).inRow(setOf(shy.app), emptySet()))
        // One that opens on its own results is there whatever it said before: it is never asked.
        val opens = shy.copy(results = OwnResults("spotify:search:%s", "org.example.Main"))
        assertEquals(listOf(opens), listOf(opens).inRow(setOf(opens.app), emptySet()))
    }

    @Test
    fun `the music apps are offered last, where one lets itself be searched, none is on and the other places leave room`() {
        val there = listOf(app, other.app)
        assertTrue(mayOfferPlayers(there, emptySet(), emptyList(), emptySet()))
        assertTrue("from a copy one is not on: the page says to turn it on again", mayOfferPlayers(there, setOf(app), emptyList(), emptySet()))
        assertTrue("one that would not let itself be searched leaves the other", mayOfferPlayers(there, emptySet(), emptyList(), setOf(app)))
        assertFalse("one is on", mayOfferPlayers(there, setOf(app), listOf(mine), emptySet()))
        assertFalse(mayOfferPlayers(there, emptySet(), emptyList(), there.toSet()))
        assertFalse(mayOfferPlayers(emptyList(), emptySet(), emptyList(), emptySet()))
        // Last of all: they take the place of no other place, and of two nothing is left for them.
        assertFalse(playersOffered("maestrale", listOf(Group.People, Group.Files), may = true))
        assertTrue(playersOffered("maestrale", listOf(Group.Files), may = true))
        assertTrue(playersOffered("maestrale", emptyList(), may = true))
        assertFalse(playersOffered("maestrale", emptyList(), may = false))
        assertFalse("nothing is offered before three letters", playersOffered("ma ", emptyList(), may = true))
        // After the places, over what came late; and alone too.
        val found = Answers(listOf(section(Group.Web, "w")), listOf(section(Group.Files, "f")))
        val pane = pieces(emptyList(), found, listOf(Group.People), players = true)
        assertEquals("Web[w] offers[People] Files[f]", pane.joinToString(" ") { it.said() })
        assertEquals(listOf(true), pane.filterIsInstance<Piece.Offers>().map { it.players })
        assertEquals("Web[w] offers[] Files[f]", pieces(emptyList(), found, emptyList(), players = true).joinToString(" ") { it.said() })
        assertEquals("Web[w] Files[f]", pieces(emptyList(), found, emptyList()).joinToString(" ") { it.said() })
        // A row more there moves what is under it.
        assertEquals(listOf("w", "offer People", "offer players", "f"), pane.arrivals({ it }, { it.rows.size }))
    }

    @Test
    fun `an app is on only where it was turned on with a finger, and as long as it is the same app`() {
        val there = listOf(mine, other)
        // Turned on here: the choice and the grant, with the signature.
        assertEquals(setOf(app) to listOf(mine), keptPlayers(there, setOf(app), listOf(mine)))
        assertEquals(PlayerLine.On, playerLine(app, setOf(app), listOf(mine)))
        // Off: neither; and a grant without its choice goes, whoever took the choice away.
        assertEquals(PlayerLine.Off, playerLine(app, emptySet(), emptyList()))
        assertEquals(emptySet<String>() to emptyList<Signed>(), keptPlayers(there, emptySet(), listOf(mine)))
        assertEquals(PlayerLine.Off, playerLine(app, emptySet(), listOf(mine)))
        // From a copy the choice comes without the grant: it is not on, and it says so, also for an app that is not there.
        assertEquals(setOf(app) to emptyList<Signed>(), keptPlayers(there, setOf(app), emptyList()))
        assertEquals(PlayerLine.Copied, playerLine(app, setOf(app), emptyList()))
        assertEquals(setOf("org.example.gone") to emptyList<Signed>(), keptPlayers(there, setOf("org.example.gone"), emptyList()))
        // Gone, or back with another signature: nothing is left of it.
        assertEquals(emptySet<String>() to emptyList<Signed>(), keptPlayers(listOf(other), setOf(app), listOf(mine)))
        assertEquals(emptySet<String>() to emptyList<Signed>(), keptPlayers(listOf(Signed(app, "c3".repeat(32)), other), setOf(app), listOf(mine)))
        // Of the others nothing changes.
        assertEquals(setOf(other.app) to listOf(other), keptPlayers(listOf(other), setOf(app, other.app), listOf(mine, other)))
        // As long as nobody has looked at the phone, nobody knows that an app is gone.
        assertEquals(setOf(app) to listOf(mine), keptPlayers(null, setOf(app), listOf(mine)))
    }

    @Test
    fun `only the music apps that can be opened are offered, one each, and never myGlass`() {
        val me = "io.github.sirionero.myglass"
        val music = Browsed(app, "$app.Library", open = true, opens = true)
        // Android's own service for the music of a car or of headphones: any app may connect to it, and it has no screen.
        val bluetooth = Browsed("com.android.bluetooth", "com.android.bluetooth.avrcp.BluetoothMediaBrowserService", open = true, opens = false)
        val guarded = Browsed(other.app, "${other.app}.Library", open = false, opens = true)
        val again = Browsed(app, "$app.Radio", open = true, opens = true)
        assertEquals(listOf(music), offered(listOf(bluetooth, music, guarded, again, Browsed(me, "$me.Browse", open = true, opens = true)), me))
        // Its first service that any app may connect to: not one that wants a permission.
        assertEquals(listOf(again), offered(listOf(music.copy(open = false), again), me))
        // One that was turned on and can be opened no more is as one gone from the phone: nothing is left of it.
        val signed = mapOf(app to mine, other.app to other)
        val there = offered(listOf(music.copy(opens = false), guarded.copy(open = true)), me).map { signed.getValue(it.app) }
        assertEquals(listOf(other), there)
        val (chosen, granted) = keptPlayers(there, setOf(app, other.app), listOf(mine, other))
        assertEquals(setOf(other.app) to listOf(other), chosen to granted)
        assertEquals(PlayerLine.Off, playerLine(app, chosen, granted))
    }

    @Test
    fun `a copy has the music apps that were chosen, and not what was allowed`() {
        val choices = Choices(players = setOf(app))
        val written = Json.encodeToString(Choices.serializer(), choices)
        assertEquals(choices, Json.decodeFromString(Choices.serializer(), written))
        assertFalse(mine.by in written)
        // Who has never turned one on has none, and so has a file of before.
        assertEquals(emptySet<String>(), Choices().players)
        assertEquals(emptySet<String>(), Json.decodeFromString(Choices.serializer(), """{"groups":{"Music":true}}""").players)
        // What was allowed is with the house, in the file that goes in no copy; one of before has no music app.
        val grants = Grants(players = listOf(mine))
        assertEquals(grants, Json.decodeFromString(Grants.serializer(), Json.encodeToString(Grants.serializer(), grants)))
        assertEquals(Grants(Signed("a", "b")), Json.decodeFromString(Grants.serializer(), """{"house":{"app":"a","by":"b"}}"""))
    }

    @Test
    fun `R8 keeps the names of what travels between two apps, and the words of a search never reach the log`() {
        val build = File("build.gradle.kts").readText()
        assertTrue(""""proguard-rules.pro"""" in build)
        val rules = File("proguard-rules.pro").readLines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.joinToString("\n")
        for (kept in listOf(
            "-keepnames class android.support.v4.media.** implements android.os.Parcelable",
            "-keepnames class android.support.v4.os.ResultReceiver",
            "-keepnames class * extends android.support.v4.os.ResultReceiver",
        )) {
            assertTrue(kept, kept in rules)
        }
        // androidx.media writes the words of a search that fails in the log, with Log.i and the error: in the release that is gone.
        assertTrue("public static int i(java.lang.String, java.lang.String, java.lang.Throwable);" in rules)
        val calls = File("src/main/java").walk().filter { it.extension == "kt" }.flatMap { file ->
            val code = file.readText()
            Regex("""\bLog\.i\(""").findAll(code).map { file.name to arguments(code, it.range.last + 1) }
        }.toList()
        assertTrue("the calls are found", calls.size >= 3)
        assertEquals("nobody of myGlass uses the Log.i that the release takes away", emptyList<String>(), calls.filter { it.second != 2 }.map { it.first })
    }

    /**
     * How many arguments the call has whose brackets open right before [from] in [code]: its commas, but for those inside a string, a
     * sign, a template or other brackets.
     */
    private fun arguments(code: String, from: Int): Int {
        // What each place is: code, with the brackets opened in it; a string, '"', or a raw one, 'r'.
        class Place(val kind: Char, var open: Int = 0)
        val places = ArrayDeque(listOf(Place('c')))
        var commas = 0
        var at = from
        while (at < code.length) {
            val place = places.last()
            val sign = code[at]
            when (place.kind) {
                'c' -> when {
                    code.startsWith("\"\"\"", at) -> places.addLast(Place('r')).also { at += 2 }
                    sign == '"' -> places.addLast(Place('"'))
                    sign == '\'' -> { at = code.indexOf('\'', if (code[at + 1] == '\\') at + 3 else at + 2) }
                    sign in "([{" -> place.open++
                    sign in ")]}" && place.open > 0 -> place.open--
                    sign in ")]}" -> if (places.size == 1) return commas + 1 else places.removeLast()
                    sign == ',' && places.size == 1 && place.open == 0 -> commas++
                }
                else -> when {
                    place.kind == '"' && sign == '\\' -> at++
                    place.kind == '"' && sign == '"' -> places.removeLast()
                    place.kind == 'r' && code.startsWith("\"\"\"", at) -> places.removeLast().also { at += 2 }
                    code.startsWith("${'$'}{", at) -> places.addLast(Place('c')).also { at++ }
                }
            }
            at++
        }
        return -1
    }

    @Test
    fun `what a music app sends is read only as text and an address`() {
        val code = listOf("PlayerLink.kt", "MusicApps.kt", "PlayerCovers.kt").map { File("src/main/java/io/github/sirionero/myglass/search/$it") }
        // Of the extras of a song one yes alone is read, the MORE of the pact with Xonos: in one place, and nothing else of them.
        val yes = "item.description.extras?.getBoolean(MORE) == true"
        assertEquals(1, code.first().readText().split(yes).size - 1)
        for (file in code) {
            val text = file.readText().let { if (file == code.first()) it.replace(yes, "") else it }
            for (never in listOf(".extras", "getExtras", "iconBitmap", "IconBitmap", "sessionActivity", "playbackState", "getPlaybackState", "metadata")) {
                assertFalse("${file.name}: $never", never in text)
            }
        }
        // And from the main thread nothing of them is asked: each connection has a thread and a Looper of its own.
        val link = code.first().readText()
        assertTrue("Looper.prepare()" in link && "Looper.getMainLooper" !in link && "Dispatchers.Main" !in link)
    }
}
