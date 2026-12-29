package io.github.sirionero.myglass

import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Said
import io.github.sirionero.myglass.search.Asks
import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.ClockApp
import io.github.sirionero.myglass.search.Errand
import io.github.sirionero.myglass.search.Filed
import io.github.sirionero.myglass.search.Fold
import io.github.sirionero.myglass.search.Folder
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.KEEPS
import io.github.sirionero.myglass.search.KEEP_FIRST
import io.github.sirionero.myglass.search.Left
import io.github.sirionero.myglass.search.Listed
import io.github.sirionero.myglass.search.Moment
import io.github.sirionero.myglass.search.Opened
import io.github.sirionero.myglass.search.Person
import io.github.sirionero.myglass.search.PhonePage
import io.github.sirionero.myglass.search.RECENT_DAYS
import io.github.sirionero.myglass.search.RECENT_FIRST
import io.github.sirionero.myglass.search.RECENT_MOST
import io.github.sirionero.myglass.search.Reached
import io.github.sirionero.myglass.search.Scrolled
import io.github.sirionero.myglass.search.Searched
import io.github.sirionero.myglass.search.Song
import io.github.sirionero.myglass.search.Store
import io.github.sirionero.myglass.search.Tag
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.WebSearch
import io.github.sirionero.myglass.search.age
import io.github.sirionero.myglass.search.alive
import io.github.sirionero.myglass.search.byGo
import io.github.sirionero.myglass.search.fresh
import io.github.sirionero.myglass.search.leftOf
import io.github.sirionero.myglass.search.plain
import io.github.sirionero.myglass.search.reached
import io.github.sirionero.myglass.search.recentOn
import io.github.sirionero.myglass.search.sameWords
import io.github.sirionero.myglass.search.searchedOf
import io.github.sirionero.myglass.search.sendable
import io.github.sirionero.myglass.search.spentOn
import io.github.sirionero.myglass.search.with
import io.github.sirionero.myglass.search.without
import io.github.sirionero.myglass.search.writtenIn
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

/** What the search remembers of itself: the search closed without reaching anything, and the recent searches (Recall.kt). */
class RecallTest {
    private val minute = 60_000L
    private val day = 24 * 60 * minute
    private val wiki = Reached(Reached.WIKI)

    /** A moment of the boot [boot], so long after it started, and on the wall clock. */
    private fun at(wall: Long, boot: Int = 3, since: Long = wall) = Moment(wall, boot, since)

    private fun searched(words: String, at: Moment, reached: Reached = wiki) = Searched(words, at, reached)

    @Test
    fun `a search closed without reaching anything is found again for the minutes chosen, counted from when it closed`() {
        val left = Left("dentista", setOf(Group.Events), Scrolled(Group.Events, 120), closed = 1_000)
        assertTrue(left.alive(1_000, 5))
        assertTrue(left.alive(1_000 + 5 * minute - 1, 5))
        assertFalse("five minutes after it closed it is gone", left.alive(1_000 + 5 * minute, 5))
        assertTrue(left.alive(1_000 + 59 * minute, 60))
        assertFalse("with No it is never kept", left.alive(1_000, 0))
        assertFalse(left.alive(1_000, -5))
        // The clock that counts since the phone started is behind: the phone started again, and the memory with it was gone anyway.
        assertFalse(left.alive(500, 5))
    }

    @Test
    fun `closing leaves what was written, unless it reached something with those words`() {
        val left = leftOf("dentista", spent = null, opened = setOf(Group.People), at = null, now = 7)
        assertNotNull(left)
        assertEquals("dentista", left!!.words)
        assertEquals(setOf(Group.People), left.opened)
        assertEquals(7L, left.closed)
        assertNull("reached with these words: the field opens clean", leftOf("dentista", spent = "dentista", opened = emptySet(), at = null, now = 7))
        assertNotNull("other words after that are kept", leftOf("dentista domani", spent = "dentista", opened = emptySet(), at = null, now = 7))
        assertNull(leftOf("", spent = null, opened = emptySet(), at = null, now = 7))
        assertNull(leftOf("   ", spent = null, opened = emptySet(), at = null, now = 7))
    }

    @Test
    fun `what was open of the events over and of the songs goes with the words, and comes back only for them`() {
        val left = leftOf("dentista", spent = null, opened = setOf(Group.Events), at = Scrolled(Group.Events, 300), now = 7, past = Fold(55), songs = setOf("a.player"))
        assertEquals(Fold(55), left?.past)
        assertEquals(setOf("a.player"), left?.songs)
        assertNull("closed, the row of those over leaves nothing", leftOf("dentista", spent = null, opened = emptySet(), at = null, now = 7)?.past)
        val opened = Opened(left)
        assertSame(left, opened.of("dentista "))
        assertSame("asked again for the same words, the same", left, opened.of("dentista"))
        assertNull("other words close what was open", opened.of("dentist"))
        assertNull("and coming back to them does not open it again", opened.of("dentista"))
        assertNull(Opened(null).of("dentista"))
    }

    @Test
    fun `a search found again has the moment its words were written, which a new event is read from`() {
        val zone = ZoneId.of("Europe/Rome")
        val typed = "dentista domani alle 15"
        val monday = ZonedDateTime.of(2026, 12, 28, 23, 50, 0, 0, zone).toInstant().toEpochMilli()
        val opened = Opened(leftOf(typed, spent = null, opened = emptySet(), at = null, now = 7, writtenAt = monday))
        val afterMidnight = monday + 20 * minute
        val at = opened.writtenAt(typed, afterMidnight)
        assertEquals("written on Monday, it is read on Monday", monday, at)
        assertEquals("domani is still Tuesday", LocalDate.of(2026, 12, 29), writtenIn(typed, at, zone, Locale.ITALY)?.first)
        assertEquals("other words are written now", afterMidnight, opened.writtenAt("dentista domani alle 16", afterMidnight))
        assertEquals("and so are those words again, once others were there", afterMidnight, opened.writtenAt(typed, afterMidnight))
        assertEquals(afterMidnight, Opened(null).writtenAt(typed, afterMidnight))
    }

    @Test
    fun `the age of a recent search is not fooled by a hand on the clock, and a clock put back makes nothing younger`() {
        val then = at(wall = 10 * day, since = 5 * day)
        // The same start of the phone: the clock that no hand moves, whatever the wall one says.
        assertEquals(2 * minute, then.age(at(wall = 3 * day, since = 5 * day + 2 * minute)))
        assertEquals(2 * minute, then.age(at(wall = 90 * day, since = 5 * day + 2 * minute)))
        // Another start: the wall clock, never below zero.
        assertEquals(3 * day, then.age(at(wall = 13 * day, boot = 4, since = minute)))
        assertEquals(0L, then.age(at(wall = 9 * day, boot = 4, since = minute)))
        // Without the number of the start, the wall clock.
        assertEquals(day, Moment(wall = 10 * day).age(Moment(wall = 11 * day)))
    }

    @Test
    fun `the whole name of the private space is never left to be found again, touched or not`() {
        val space = listOf("Spazio privato", "Private space")
        fun left(written: String, spent: String? = null, names: List<String> = space) =
            leftOf(written, spentOn(written, spent, names), opened = emptySet(), at = null, now = 7)
        for (written in listOf("Spazio privato", "spazio  PRIVATO ", "private space")) {
            assertNull(written, left(written))
            assertNull(written, left(written, spent = written))
            assertNull(written, left(written, spent = "altro"))
        }
        // Words that are not its whole name say nothing of it, and are kept; and so is its name where there is no space.
        assertNotNull(left("spazio"))
        assertNotNull(left("spazio privato casa"))
        assertNotNull(left("spazio privato", names = emptyList()))
        // What reached something stays spent as it was.
        assertEquals("dentista", spentOn("dentista domani", "dentista", space))
        assertNull(spentOn("dentista", null, space))
        // Asked for from its row, it has reached something, and it is never among the recent searches either.
        assertNull(Found.Space.reached)
    }

    @Test
    fun `the whole name of the private space is never a recent search, whatever row it reached`() {
        val space = listOf("Spazio privato", "Private space")
        val now = at(wall = day)
        // The page of Android's settings that has its name, and the web: rows that are not the space, touched with its name.
        for (other in listOf(Reached(Reached.PAGE, "PRIVATE_SPACE"), Reached(Reached.WEB)))
            for (typed in listOf("Spazio privato", "spazio  PRIVATO ", "private space")) {
                assertNull(typed, recentOn(typed, other, space))
                assertNull(typed, searchedOf(typed, recentOn(typed, other, space), sendable = true, now = now))
            }
        // Words that are not its whole name say nothing of it, and are one; and so is its name where there is no space.
        assertEquals(wiki, recentOn("spazio privato casa", wiki, space))
        assertEquals(wiki, recentOn("spazio", wiki, space))
        assertEquals(wiki, recentOn("spazio privato", wiki, emptyList()))
        assertNotNull(searchedOf("spazio privato", recentOn("spazio privato", wiki, emptyList()), sendable = true, now = now))
        // What is never one of them stays so.
        assertNull(recentOn("monte bianco", null, space))
    }

    @Test
    fun `words make a recent search with four signs and more, as typed but for their ends, and only those that say nothing of anybody`() {
        val now = at(wall = day)
        assertEquals(searched("Monte Bianco", now), searchedOf("  Monte Bianco ", wiki, sendable = true, now = now))
        assertEquals("caffè", searchedOf("caffè", wiki, sendable = true, now = now)?.words)
        assertNull(searchedOf("abc", wiki, sendable = true, now = now))
        assertNull("three signs and spaces are three signs", searchedOf("  tv a ", wiki, sendable = true, now = now))
        assertNotNull(searchedOf("tv ab", wiki, sendable = true, now = now))
        assertNull("what is never one of them", searchedOf("dentista", null, sendable = true, now = now))
        assertNull(searchedOf("dentista", wiki, sendable = false, now = now))
    }

    @Test
    fun `what sendable throws away is never a recent search`() {
        val now = at(wall = day)
        for (typed in listOf("333 1234567", "mario.rossi@example.org", "via Roma 12", "AB123CD45", "1234567", "https://example.org"))
            assertNull(typed, searchedOf(typed, wiki, sendable(typed, sum = false), now))
        assertNotNull(searchedOf("monte bianco", wiki, sendable("monte bianco", sum = false), now))
    }

    @Test
    fun `the newest is first, the same words are one without capitals and accents, and there are eight at the most`() {
        val now = at(wall = 30 * day)
        var all = emptyList<Searched>()
        for (number in 1..10) all = all.with(searched("cerca numero $number", at(wall = 30 * day - (10 - number) * minute * 2)), now, days = 7)
        assertEquals(RECENT_MOST, all.size)
        assertEquals((10 downTo 3).map { "cerca numero $it" }, all.map { it.words })
        all = all.with(searched("CERCA NUMERO  5", now), now, days = 7)
        assertEquals("the same again goes first, as it was typed this time", "CERCA NUMERO  5", all.first().words)
        assertEquals(RECENT_MOST, all.size)
        assertEquals(1, all.count { sameWords(it.words) == "cerca numero 5" })
        val accents = listOf(searched("Caffè", now)).with(searched("caffe ", at(wall = 30 * day + 2 * minute)), at(wall = 30 * day + 2 * minute), days = 7)
        assertEquals(listOf("caffe "), accents.map { it.words })
    }

    @Test
    fun `the same reaching the same again within a minute changes nothing, and after it it is newer`() {
        val first = at(wall = day)
        val room = Reached(Reached.ROOM)
        val all = listOf(searched("salotto", first, room))
        val soon = at(wall = day + 10_000)
        assertSame(first, all.with(searched("Salotto", soon, room), soon, days = 7).single().at)
        val later = at(wall = day + 2 * minute)
        assertEquals(later, all.with(searched("salotto", later, room), later, days = 7).single().at)
        // To something else it is that, now.
        assertEquals(wiki, all.with(searched("salotto", soon), soon, days = 7).single().reached)
    }

    @Test
    fun `they stay for the days chosen, and with No there are none`() {
        val now = at(wall = 40 * day)
        val all = listOf(
            searched("ieri", at(wall = 39 * day + minute)),
            searched("una settimana fa", at(wall = 33 * day + minute)),
            searched("un mese fa", at(wall = 11 * day)),
        )
        assertEquals(listOf("ieri"), all.fresh(now, 1).map { it.words })
        assertEquals(listOf("ieri", "una settimana fa"), all.fresh(now, 7).map { it.words })
        assertEquals(listOf("ieri", "una settimana fa", "un mese fa"), all.fresh(now, 30).map { it.words })
        assertEquals(emptyList<Searched>(), all.fresh(now, 0))
        assertEquals(listOf("una settimana fa", "un mese fa"), all.without("IERI").map { it.words })
    }

    /** The block of braces that begins with the first one after [from] in [code]. */
    private fun block(code: String, from: String): String {
        val start = code.indexOf('{', code.indexOf(from).also { assertTrue("$from is not there", it >= 0) })
        var depth = 0
        for (at in start until code.length) {
            if (code[at] == '{') depth++
            if (code[at] == '}' && --depth == 0) return code.substring(start, at + 1)
        }
        throw AssertionError("$from has no end")
    }

    @Test
    fun `the age of the recent searches is counted while the search is closed, never as it opens and the spring moves it`() {
        val pane = java.io.File("src/main/java/io/github/sirionero/myglass/search/RecentPane.kt").readText()
        val counts = block(pane, "val recount =")
        assertTrue(counts, "recents.now()" in counts && "search.cleanRecents()" in counts)
        // Nowhere else, but where it is made; and the file only once it is known for how long they stay (Search.cleanRecents).
        val rest = pane.replace(counts, "").replace("mutableStateOf(recents.now())", "")
        assertFalse("recents.now()" in rest || "cleanRecents()" in rest || "recents.clean(" in pane)
        // Where it opens or closes, only once it is closed; and as the Home comes back on the screen, only if it is closed.
        val turns = block(pane, "snapshotFlow(open).collect")
        assertEquals(listOf("recount()"), Regex("""recount\(\)""").findAll(block(turns, "if (!now)")).map { it.value }.toList())
        assertFalse(turns, "if (now)" in turns || "else" in turns.replace(block(turns, "if (!now)"), ""))
        assertTrue(block(pane, "LifecycleStartEffect(").contains("if (!open()) recount()"))
    }

    @Test
    fun `the same words are those that look the same`() {
        assertEquals("caffe latte", sameWords("  Caffè   Latte "))
        assertEquals("ecole", sameWords("ÉCOLE"))
        assertEquals(sameWords("Perché"), sameWords("perche"))
    }

    @Test
    fun `what a row reaches is told by its kind and its key, and never by its title`() {
        val download = Folder("external_primary", "Download/")
        val person = Person(3, "lookup", "Bianca Monti", null, null, listOf("333 1234567"), null)
        assertEquals(Reached(Reached.PERSON, "3"), Found.Human(person).reached)
        val event = Event(1, 1, 0, 1, false, "Dentista", "Via Roma 1", 0x3366CC, null)
        assertEquals(Reached(Reached.EVENT, colour = 0x3366CC), Found.Event(event, Said.Now(1), true, null, false, true).reached)
        assertEquals(Reached(Reached.HOUSE, "light"), Found.OfHouse(Thing("light.a", "Luce studio", ThingKind.Light)).reached)
        assertEquals(Reached(Reached.PERSON, "3"), Found.Somebody(Thing("person.b", "Bianca", ThingKind.Person), person).reached)
        assertEquals(Reached(Reached.HOUSE, "person"), Found.Somebody(Thing("person.b", "Bianca", ThingKind.Person), null).reached)
        val song = Song(Tag("Saturday in the Park"), null, null)
        assertEquals(Reached(Reached.SONG), Found.Tune(Filed(1, "park.mp3", download, "audio/mpeg", 0), song).reached)
        assertEquals(Reached(Reached.FILE, "Paper"), Found.Document(Filed(2, "fattura.pdf", download, "application/pdf", 0)).reached)
        assertEquals(Reached(Reached.FILE, "Picture"), Found.Document(Filed(3, "mare.jpg", download, "image/jpeg", 0)).reached)
        assertEquals(Reached(Reached.PAGE, "Wifi"), Found.Page(PhonePage.Wifi).reached)
        assertEquals(Reached(Reached.WEB, ""), Found.Web("monte bianco").reached)
        assertEquals(Reached(Reached.WEB, "org.mozilla.firefox"), Found.Web("monte bianco", WebSearch("org.mozilla.firefox", "Firefox", asks = true)).reached)
        assertEquals(Reached(Reached.PACKAGE, "org.fdroid.fdroid"), Found.InStore("monte bianco", Store("org.fdroid.fdroid", "F-Droid", Asks.Yes, pages = true)).reached)
        assertEquals(Reached(Reached.DOWNLOAD, "org.example.app"), Found.Download(Listed("org.example.app", "Esempio", "", emptyList())).reached)
    }

    @Test
    fun `of somebody only the number of the contact is kept, and what an older file kept beside it goes as the file is read`() {
        // A contact of no account: Android makes its lookup key of the letters of the whole name, which could be read back from it.
        val person = Person(3, "0r3-2F45513F2D3F4D4B2D3D", "Maria Bianchi", null, null, listOf("333 1234567"), null)
        val json = Json { ignoreUnknownKeys = true }
        for (found in listOf(Found.Human(person), Found.Somebody(Thing("person.m", "Maria", ThingKind.Person), person))) {
            assertEquals(Reached(Reached.PERSON, "3"), found.reached)
            val written = json.encodeToString(ListSerializer(Searched.serializer()), listOfNotNull(searchedOf("mari", found.reached, true, Moment(1))))
            assertFalse(written, person.key in written || "2F45" in written)
        }
        // A file that kept it: read, only the number stays, and the rest is as it was.
        val older = """[{"words":"mari","at":{"wall":1},"reached":{"kind":"person","key":"3 0r3-2F45513F2D3F4D4B2D3D"}},""" +
            """{"words":"luce studio","at":{"wall":2},"reached":{"kind":"house","key":"light"}},{"words":"Rossi","at":{"wall":3},"reached":{"kind":"person","key":"8"}}]"""
        val read = json.decodeFromString(ListSerializer(Searched.serializer()), older).plain()
        val now = listOf(Searched("mari", Moment(1), Reached(Reached.PERSON, "3")), Searched("luce studio", Moment(2), Reached(Reached.HOUSE, "light")), Searched("Rossi", Moment(3), Reached(Reached.PERSON, "8")))
        assertEquals(now, read)
        assertFalse("2F45" in json.encodeToString(ListSerializer(Searched.serializer()), read))
        // Where there is nothing to take away it is the same: the file is not written again for it.
        assertEquals(now, now.plain())
        // And the file is read that way, as soon as myGlass starts: the first change that Recents asks of it.
        val recents = java.io.File("src/main/java/io/github/sirionero/myglass/search/Recents.kt").readText()
        val first = recents.substringAfter("private val kept = Remembered(").substringBefore("/** All that the file has")
        assertTrue(first, "init {" in first && "kept.change { it.plain() }" in first)
    }

    @Test
    fun `a sum, a number, the web asked, a note, the private space and a recent search itself are never among them`() {
        for (never in listOf(
            Found.Sum("12×12", "144", "144"),
            Found.Call("333 1234567"),
            Found.FromWeb("monte bianco"),
            Found.Jot("comprare il latte"),
            Found.Space,
            Found.Again(Searched("monte bianco", Moment(0), wiki)),
            // A timer and an alarm are what was typed, and the clock has them.
            Found.Clock(Errand.Timer(600), ClockApp("org.clock", "org.clock.Set", "Clock", may = true)),
            Found.Clock(Errand.Alarm(java.time.LocalDate.of(2026, 12, 29), java.time.LocalTime.of(7, 0)), ClockApp("org.clock", "org.clock.Set", "Clock", may = false)),
        )) assertNull("$never", never.reached)
    }

    @Test
    fun `go never opens a recent search`() {
        assertFalse(Found.Again(Searched("monte bianco", Moment(0), wiki)).byGo)
        assertEquals("two that look the same are one row", Found.Again(Searched("Caffè", Moment(0), wiki)).id, Found.Again(Searched("caffe", Moment(1), wiki)).id)
    }

    @Test
    fun `the choices offer No first, and keep a search five minutes and the recent ones a week before anybody chooses`() {
        assertEquals(0, KEEPS.first())
        assertEquals(0, RECENT_DAYS.first())
        assertEquals(KEEP_FIRST, Choices().keep)
        assertEquals(RECENT_FIRST, Choices().recent)
        assertTrue(KEEP_FIRST in KEEPS && RECENT_FIRST in RECENT_DAYS)
        assertEquals(listOf(0, 5, 15, 60), KEEPS)
        assertEquals(listOf(0, 1, 7, 30), RECENT_DAYS)
        // Not written as long as nobody chose: a file of before reads as one of now.
        val json = Json { ignoreUnknownKeys = true }
        assertEquals("{}", json.encodeToString(Choices.serializer(), Choices()))
        assertEquals(Choices(keep = 0, recent = 30), json.decodeFromString(Choices.serializer(), json.encodeToString(Choices.serializer(), Choices(keep = 0, recent = 30))))
        assertEquals(Choices(), json.decodeFromString(Choices.serializer(), """{"groups":{"Music":true}}""").copy(groups = emptyMap()))
    }

    @Test
    fun `the file of the recent searches is words, moments and keys, and a broken one is none`() {
        val all = listOf(Searched("monte bianco", Moment(1_000, 3, 500), Reached(Reached.EVENT, colour = 0x3366CC)))
        val json = Json { ignoreUnknownKeys = true }
        val written = json.encodeToString(ListSerializer(Searched.serializer()), all)
        assertEquals(all, json.decodeFromString(ListSerializer(Searched.serializer()), written))
        assertFalse("no title of anything", "Dentista" in written)
        assertTrue(runCatching { json.decodeFromString(ListSerializer(Searched.serializer()), written.take(written.length / 2)) }.isFailure)
    }
}
