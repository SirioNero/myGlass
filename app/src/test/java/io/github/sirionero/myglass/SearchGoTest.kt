package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.ClockApp
import io.github.sirionero.myglass.search.Errand
import io.github.sirionero.myglass.search.Filed
import io.github.sirionero.myglass.search.Folder
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.HouseRoom
import io.github.sirionero.myglass.search.Message
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.Tags
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Verb
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.WebSearch
import io.github.sirionero.myglass.search.Writer
import io.github.sirionero.myglass.search.byGo
import io.github.sirionero.myglass.search.find
import io.github.sirionero.myglass.search.firstOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which of the rows "Go" on the keyboard may open, as they are in the app. */
class SearchGoTest {
    private val download = Folder("external_primary", "Download/")
    private fun file(name: String, type: String) = Found.Document(Filed(name.hashCode().toLong(), name, download, type, 0))

    /** What Go opens when these are found, in the order in which they came. */
    private fun goes(vararg found: Section<Found>) = firstOf(emptyList(), found.toList(), all = true) { it.byGo }?.id
    private val web = Section(Group.Web, listOf(Found.Web("onde")))

    @Test
    fun `Go never asks the web for its results, which wants a finger, and it opens the browser of the phone`() {
        val fromWeb = Section(Group.FromWeb, listOf(Found.FromWeb("onde")))
        assertEquals(null, goes(fromWeb))
        assertEquals("web", goes(fromWeb, web))
        val firefox = Found.Web("onde", WebSearch("org.mozilla.firefox", "Firefox", asks = true))
        assertEquals("web org.mozilla.firefox", firefox.id)
        assertEquals("web", goes(Section(Group.Web, listOf(Found.Web("onde"), firefox))))
    }

    @Test
    fun `Go opens nothing that plays, nor what is under it`() {
        val voice = file("Onde.ogg", "audio/ogg")
        val text = file("Onde.txt", "text/plain")
        assertEquals(null, goes(web, Section(Group.Files, listOf(voice, text))))
        assertEquals(text.id, goes(web, Section(Group.Files, listOf(text, voice))))
        assertEquals("web", goes(web))
    }

    @Test
    fun `Go opens a text message only for who wrote it`() {
        val messages = listOf(
            Message(3, Writer("Molo Onde"), "Si parte alle nove", 3, mine = false),
            Message(2, Writer("333 1234567"), "Le onde del molo", 2, mine = false),
        )
        fun texts(typed: String) = Section(Group.Sms, messages.find(Wanted(typed), 10).map { Found.Text(it) })
        assertEquals("3", goes(web, texts("onde")))
        assertEquals("a word that somebody wrote", null, goes(web, texts("nove")))
        assertEquals("nor what is under it", null, goes(web, Section(Group.Files, listOf(file("Nove.txt", "text/plain"))), texts("nove")))
        assertEquals("one of the words is not enough", null, goes(web, texts("onde nove")))
        assertEquals("2", goes(web, texts("3331234567")))
    }

    @Test
    fun `with a song at the top Go opens nothing`() {
        val song = Tags().song("onde.mp3", download, "Onde corte", "Zufoli", null)
        val music = Section(Group.Music, listOf(Found.Tune(Filed(1, "onde.mp3", download, "audio/mpeg", 0, 2, song), song)))
        val files = Section(Group.Files, listOf(file("Onde.txt", "text/plain")))
        assertEquals(null, goes(files, web, music))
        assertEquals(null, goes(web, music))
        // What is over the songs it does open.
        val people = Section(Group.People, listOf(Found.Call("123456")))
        assertEquals("call", goes(files, web, music, people))
        assertEquals("sum", firstOf(listOf(Section(Group.Sums, listOf(Found.Sum("1+1", "2", "2")))), listOf(music, web), all = true) { it.byGo }?.id)
    }

    @Test
    fun `with a timer or an alarm at the top Go opens nothing, not even what is under it, as only a finger sets a clock`() {
        val clock = ClockApp("org.clock", "org.clock.Set", "Clock", may = true)
        val people = Section(Group.People, listOf(Found.Call("123456")))
        for (errand in listOf(Errand.Timer(600), Errand.Alarm(java.time.LocalDate.of(2026, 12, 29), java.time.LocalTime.of(7, 0)))) {
            val card = Section(Group.Clock, listOf(Found.Clock(errand, clock)))
            assertEquals("$errand", null, firstOf(listOf(card), listOf(people, web), all = true) { it.byGo }?.id)
            assertEquals("$errand", false, Found.Clock(errand, clock).byGo)
        }
    }

    @Test
    fun `of a house Go opens only what its app shows, whatever its button would do, and never what is under the rest`() {
        fun house(vararg things: Thing) = Section(Group.House, things.map { Found.OfHouse(it) })
        for (kind in ThingKind.entries) for (verb in listOf(null) + Verb.entries) {
            val shown = Thing("shown", "Onde", kind, verb = verb, opens = true)
            val closed = Thing("closed", "Onde", kind, verb = verb)
            assertEquals("$kind $verb", "shown", goes(web, house(shown, closed)))
            assertEquals("$kind $verb", null, goes(web, house(closed, shown)))
        }
        val people = Section(Group.People, listOf(Found.Call("123456")))
        assertEquals("call", goes(web, house(Thing("closed", "Onde", ThingKind.Light, verb = Verb.On)), people))
    }

    @Test
    fun `under a sentence that asks the house for a verb Go opens nothing of the house, nor what is under it`() {
        val lamp = Thing("lamp", "Luce veranda", ThingKind.Light, verb = Verb.On, opens = true, roomId = "v", roomOpens = true)
        val house = Section(Group.House, listOf(Found.OfHouse(lamp)))
        val room = Section(Group.House, listOf(Found.Board(listOf(HouseRoom("v", "Veranda", listOf(lamp))))))
        val people = Section(Group.People, listOf(Found.Call("123456")))
        fun goes(errand: Errand?, vararg found: Section<Found>) = firstOf(emptyList(), found.toList(), all = true) { it.byGo(errand) }?.id
        // Without a verb, what its app shows, as always.
        assertEquals("lamp", goes(null, web, house))
        assertEquals("room v", goes(null, web, room))
        assertEquals("lamp", goes(Errand.Where("luce veranda"), web, house))
        // «accendi la luce veranda»: only a finger turns it on, and Go has no mark there, beside the button of the verb in the accent.
        for (verb in Verb.entries) {
            assertEquals("$verb", null, goes(Errand.Turn(verb, "luce veranda"), web, house))
            assertEquals("$verb", null, goes(Errand.Turn(verb, "veranda"), web, room))
        }
        // What is not of the house is as always: «apri Spotify» opens the app, a contact is opened.
        assertEquals("call", goes(Errand.Turn(Verb.Open, "123456"), web, house, people))
        assertEquals("web", goes(Errand.Turn(Verb.On, "onde"), web))
    }
}
