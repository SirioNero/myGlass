package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Calm
import io.github.sirionero.myglass.search.Knock
import io.github.sirionero.myglass.search.WebAnswers
import io.github.sirionero.myglass.search.WebDoor
import io.github.sirionero.myglass.search.WebFailure
import io.github.sirionero.myglass.search.WebNow
import io.github.sirionero.myglass.search.WebPlaces
import io.github.sirionero.myglass.search.WebTrouble
import io.github.sirionero.myglass.search.WikiPage
import io.github.sirionero.myglass.search.WikiTitle
import io.github.sirionero.myglass.search.added
import io.github.sirionero.myglass.search.picturesSaid
import io.github.sirionero.myglass.search.readPages
import io.github.sirionero.myglass.search.readTitles
import io.github.sirionero.myglass.search.webFound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

/** The results from the web: what is asked, where, when, and what is shown of what comes. */
class WebTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @After
    fun end() = scope.cancel()

    /** Until this is so, in the time of the world: five seconds at the most. */
    private fun until(what: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000L
        while (!what()) {
            assertTrue("five seconds went by", System.nanoTime() < end)
            Thread.sleep(2)
        }
    }

    /**
     * The network as myGlass sees it: what it was asked, and what each host answers, or does instead. Of Wikipedia, what it
     * suggests is apart ([TITLES]) from its pages, which are under its host.
     */
    private class Net : WebDoor {
        val asked: MutableList<String> = Collections.synchronizedList(ArrayList())
        val bodies = HashMap<String, String>()
        val fails = HashMap<String, WebTrouble>()
        val silent = HashSet<String>()

        // Two that are let go together end on two threads at once: one count of a volatile would lose one of them.
        val gone = AtomicInteger()

        override suspend fun get(url: String, most: Int): ByteArray {
            asked += url
            val host = if ("action=opensearch" in url) TITLES else url.removePrefix("https://").substringBefore('/').substringBefore('?')
            if (host in silent) {
                try {
                    awaitCancellation()
                } finally {
                    gone.incrementAndGet()
                }
            }
            fails[host]?.let { throw WebFailure(it) }
            return (bodies[host] ?: throw WebFailure(WebTrouble.Answer)).encodeToByteArray()
        }
    }

    private fun answers(net: Net, within: Long = 2_000L, said: (String) -> Unit = {}) =
        WebAnswers(scope, net, { "it" }, { System.nanoTime() / 1_000_000 }, within, said) { bytes, side -> "${bytes.decodeToString()} at $side" }

    private val roma = """
        {"batchcomplete":true,"query":{"pages":[
          {"pageid":2,"title":"Roma (album)","index":2,"description":"album","extract":"Un album.","fullurl":"https://it.wikipedia.org/wiki/Roma_(album)"},
          {"pageid":1,"title":"Roma","index":1,"description":"capitale d'Italia","extract":"Roma è la capitale\nd'Italia.",
           "thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg","width":250,"height":167},
           "fullurl":"https://it.wikipedia.org/wiki/Roma"},
          {"pageid":3,"title":"AS Roma","index":3,"fullurl":"https://it.wikipedia.org/wiki/AS_Roma",
           "thumbnail":{"source":"https://thumb.wikimedia.org/wikipedia/commons/thumb/c/cd/As.png/250px-As.png"}}
        ]}}
    """.trimIndent()

    /** As Wikipedia suggests titles: the words, the titles, what they are (nothing), and their addresses. */
    private fun titles(words: String, vararg titles: String) =
        """["$words",[${titles.joinToString(",") { "\"$it\"" }}],[${titles.joinToString(",") { "\"\"" }}],""" +
            """[${titles.joinToString(",") { "\"https://it.wikipedia.org/wiki/${it.replace(' ', '_')}\"" }}]]"""

    private val suggested = titles("roma", "Roma", "Romania", "Roma Termini", "AS Roma", "Roma (album)", "Romagna")

    private fun everything() = Net().apply {
        bodies[TITLES] = suggested
        bodies["it.wikipedia.org"] = roma
        bodies[WebPlaces.UPLOADS] = "wiki"
        bodies[WebPlaces.THUMBS] = "thumb"
    }

    @Test
    fun `what is asked is the words, there and nowhere else`() {
        val words = "caffè & latte/2"
        val encoded = "caff%C3%A8%20%26%20latte%2F2"
        assertEquals(
            "https://it.wikipedia.org/w/api.php?action=opensearch&format=json&formatversion=2&search=$encoded&namespace=0&limit=8&redirects=resolve",
            WebPlaces.suggestions(words, "it"),
        )
        assertEquals(
            "https://it.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrsearch=$encoded&gsrlimit=3" +
                "&prop=pageimages%7Cdescription%7Cextracts%7Cinfo&piprop=thumbnail&pithumbsize=250&exintro=1&explaintext=1&exsentences=2&exlimit=3&inprop=url",
            WebPlaces.pages(words, "it"),
        )
        assertEquals("a-b._~Z09", WebPlaces.encoded("a-b._~Z09"))
        assertEquals("%F0%9F%98%80%0A%3F%23", WebPlaces.encoded("😀\n?#"))
        for (url in listOf(WebPlaces.suggestions(words, "en"), WebPlaces.suggestions(words, "it"), WebPlaces.pages(words, "en"), WebPlaces.pages(words, "it"))) {
            assertTrue(url, WebPlaces.mayAsk(url))
        }
    }

    @Test
    fun `nothing else may be asked`() {
        val no = listOf(
            "http://it.wikipedia.org/w/api.php?action=query",
            "https://it.wikipedia.org.example.org/w/api.php?action=query",
            "https://user@it.wikipedia.org/w/api.php?action=query",
            "https://it.wikipedia.org:8443/w/api.php?action=query",
            "https://IT.wikipedia.org/w/api.php?action=query",
            "https://it.wikipedia.org/w/index.php?search=a",
            "https://de.wikipedia.org/w/api.php?action=query",
            "https://it.wikipedia.org/wiki/Roma",
            "https://it.wikipedia.org/w/api.php?search=a b",
            "https://it.wikipedia.org/w/api.php?search=a\\b",
            "https://it.wikipedia.org/w/api.php?search=è",
            "https://it.wikipedia.org",
            "https://it.wikipedia.org/w/api.php?search=" + "a".repeat(5000),
            "https://upload.wikimedia.org/other/a.jpg",
            "https://thumb.wikimedia.org/other/a.jpg",
            "https://thumb.wikimedia.org.example.org/wikipedia/a.jpg",
            "https://commons.wikimedia.org/wikipedia/a.jpg",
            "https://example.org/?q=a",
            "https://example.org/i/a.jpg",
            "file:///sdcard/a",
            "",
        )
        for (url in no) assertFalse(url, WebPlaces.mayAsk(url))
        assertTrue(WebPlaces.mayAsk("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg"))
        assertTrue(WebPlaces.mayAsk("https://thumb.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg"))
    }

    @Test
    fun `a picture is one of Wikipedia, and an address to open one of the web`() {
        assertEquals("https://upload.wikimedia.org/wikipedia/a.jpg", WebPlaces.picture("//upload.wikimedia.org/wikipedia/a.jpg"))
        assertEquals("https://upload.wikimedia.org/wikipedia/a.jpg", WebPlaces.picture(" https://upload.wikimedia.org/wikipedia/a.jpg "))
        // Where Wikipedia gives them now, with the words that say where it did: those do not go.
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg",
            WebPlaces.picture("https://thumb.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg?utm_source=it.wikipedia.org&utm_campaign=api&utm_content=thumbnail"),
        )
        assertEquals("https://thumb.wikimedia.org/wikipedia/a.jpg?v=2", WebPlaces.picture("https://thumb.wikimedia.org/wikipedia/a.jpg?utm_source=x&v=2#top"))
        for (no in listOf(null, "", "/i/abc.png", "/wikipedia/a.jpg", "/assets/logo.png", "https://example.org/i/a.png", "http://upload.wikimedia.org/wikipedia/a.jpg",
            "https://upload.wikimedia.org/wikipedia/a b.png")) {
            assertNull("$no", WebPlaces.picture(no))
        }
        assertEquals("https://it.wikipedia.org/wiki/Roma", WebPlaces.opens("https://it.wikipedia.org/wiki/Roma"))
        assertEquals("http://example.org/a", WebPlaces.opens("http://example.org/a"))
        for (no in listOf(null, "", "javascript:alert(1)", "intent://x#Intent;end", "content://a/b", "https://a.org/a b", "https://me@a.org/", "https://", "https://a.org/\nb")) {
            assertNull("$no", WebPlaces.opens(no))
        }
    }

    @Test
    fun `the words that go, and who says it asks`() {
        assertNull(WebPlaces.words("   "))
        assertEquals("roma termini", WebPlaces.words("  roma termini "))
        assertEquals(WebPlaces.WORDS, WebPlaces.words("a".repeat(500))!!.length)
        val cut = WebPlaces.words("a".repeat(WebPlaces.WORDS - 1) + "😀😀")!!
        assertFalse(cut.last().isHighSurrogate())
        assertEquals("myGlass/0.6.0 (+https://github.com/SirioNero/myGlass)", WebPlaces.agent("0.6.0"))
        assertEquals("myGlass/0.6.0X-Evil1 (+https://github.com/SirioNero/myGlass)", WebPlaces.agent("0.6.0\r\nX-Evil: 1"))
    }

    @Test
    fun `the language of the phone`() {
        assertEquals("it", WebPlaces.wiki("it"))
        assertEquals("en", WebPlaces.wiki("en"))
        assertEquals("en", WebPlaces.wiki("de"))
    }

    @Test
    fun `what comes is read, and only what is shown`() {
        val read = readTitles(suggested.encodeToByteArray())!!
        assertEquals(listOf("Roma", "Romania", "Roma Termini", "AS Roma", "Roma (album)", "Romagna"), read.map { it.title })
        assertEquals("https://it.wikipedia.org/wiki/Roma_Termini", read[2].url)
        // A title without an address that can be opened, or that is not one, is not among them.
        val odd = readTitles(
            """["roma",["Roma",7,"  ","Lazio","Tevere"],["","","","",""],["javascript:alert(1)","https://it.wikipedia.org/wiki/7","https://it.wikipedia.org/wiki/x",
               "https://it.wikipedia.org/wiki/Lazio"]]""".encodeToByteArray(),
        )!!
        assertEquals(listOf("Lazio"), odd.map { it.title })
        assertEquals(emptyList<WikiTitle>(), readTitles("""["qwz",[],[],[]]""".encodeToByteArray()))
        for (no in listOf("", "<html>", "{}", "[]", """["roma"]""", """["roma",["Roma"],[""]]""", """{"error":{"code":"x"}}""", "[[[[", "\"roma\"")) {
            assertNull(no, readTitles(no.encodeToByteArray()))
        }

        val pages = readPages(roma.encodeToByteArray())!!
        assertEquals(listOf("Roma", "Roma (album)", "AS Roma"), pages.map { it.title })
        assertEquals("Roma è la capitale d'Italia.", pages[0].extract)
        assertEquals("capitale d'Italia", pages[0].description)
        assertEquals("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg", pages[0].picture)
        assertEquals("https://it.wikipedia.org/wiki/Roma", pages[0].url)
        assertNull(pages[1].picture)
        assertEquals(emptyList<WikiPage>(), readPages("""{"batchcomplete":true}""".encodeToByteArray()))

        // As Wikipedia answered on 26 December 2026: until then myGlass let no picture of it through.
        val now = readPages(
            """{"batchcomplete":true,"continue":{"gsroffset":3,"continue":"gsroffset||"},"query":{"pages":[{"pageid":7,"ns":0,"title":"Monte Bianco",
               "index":1,"thumbnail":{"source":"https://thumb.wikimedia.org/wikipedia/commons/thumb/8/8e/Monte.jpg/250px-Monte.jpg?utm_source=it.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
               "width":250,"height":188},"description":"vetta","descriptionsource":"central","extract":"Una vetta.","contentmodel":"wikitext",
               "fullurl":"https://it.wikipedia.org/wiki/Monte_Bianco","canonicalurl":"https://it.wikipedia.org/wiki/Monte_Bianco"}]}}""".encodeToByteArray(),
        )!!
        assertEquals("https://thumb.wikimedia.org/wikipedia/commons/thumb/8/8e/Monte.jpg/250px-Monte.jpg", now.single().picture)
        assertTrue(WebPlaces.mayAsk(now.single().picture!!))
        assertEquals(emptyList<WikiPage>(), readPages("""{"query":{"pages":[{"title":"No address","index":1}]}}""".encodeToByteArray()))
        assertNull(readPages("{".encodeToByteArray()))
        assertNull(readPages("[]".encodeToByteArray()))
    }

    private fun page(title: String, picture: String? = null) = WikiPage(title, "$title is", "About $title.", picture, "https://it.wikipedia.org/wiki/$title")

    private fun title(text: String) = WikiTitle(text, "https://it.wikipedia.org/wiki/${text.replace(' ', '_')}")

    @Test
    fun `the first page is the card, the others are rows, and the titles that are not among them are suggested`() {
        val pages = listOf(page("Roma", "https://upload.wikimedia.org/wikipedia/roma.jpg"), page("Lazio"), page("Tevere", "https://thumb.wikimedia.org/wikipedia/t.jpg"))
        webFound(listOf("Roma", "Romania", "roma ", "Lazio", "Romagna", "ROMAGNA").map(::title), pages).let {
            val card = it.card!!
            assertEquals("Roma", card.title)
            assertEquals("Roma is", card.description)
            assertEquals("About Roma.", card.extract)
            assertEquals("https://it.wikipedia.org/wiki/Roma", card.opens)
            assertEquals(listOf("Lazio", "Tevere"), it.pages.map { one -> one.title })
            assertEquals(listOf("Romania", "Romagna"), it.suggestions.map { one -> one.title })
            assertEquals(listOf("https://upload.wikimedia.org/wikipedia/roma.jpg", "https://thumb.wikimedia.org/wikipedia/t.jpg"), it.pictures)
        }
        // Where Wikipedia suggests only what is there already, nothing is suggested.
        assertEquals(emptyList<WikiTitle>(), webFound(listOf("Roma", "Lazio", "tevere").map(::title), pages).suggestions)
        // Four at the most.
        assertEquals(listOf("A", "B", "C", "D"), webFound(listOf("A", "B", "C", "D", "E").map(::title), pages).suggestions.map { it.title })
        // Without pages there is no card, and what is suggested is shown.
        webFound(listOf(title("Romania")), null).let {
            assertNull(it.card)
            assertFalse(it.nothing)
            assertEquals(emptyList<String>(), it.pictures)
        }
        webFound(null, pages.take(1)).let {
            assertEquals("Roma", it.card!!.title)
            assertEquals(emptyList<WikiPage>(), it.pages)
            assertEquals(emptyList<WikiTitle>(), it.suggestions)
        }
        webFound(null, null).let {
            assertTrue(it.nothing)
            assertEquals(emptyList<String>(), it.pictures)
        }
    }

    @Test
    fun `a suggestion says what it adds`() {
        assertEquals("Rom" to "a termini", added("Roma termini", "rom"))
        assertEquals("" to "termini roma", added("termini roma", "roma"))
        assertEquals("" to "roma", added("roma", " "))
    }

    @Test
    fun `nothing is asked before the touch, and then the two and their pictures`() {
        val net = everything()
        val web = answers(net)
        web.keep("roma")
        web.refresh()
        web.turn(true)
        web.drop()
        Thread.sleep(100)
        assertEquals(emptyList<String>(), net.asked.toList())
        assertEquals(WebNow.Unasked, web.now.value)

        web.ask(" roma ")
        until { web.pictures.value.size == 2 }
        val shown = web.now.value as WebNow.Shown
        assertEquals("roma", shown.words)
        assertEquals("Roma", shown.found.card!!.title)
        assertEquals(listOf("Roma (album)", "AS Roma"), shown.found.pages.map { it.title })
        assertEquals(listOf("Romania", "Roma Termini", "Romagna"), shown.found.suggestions.map { it.title })
        assertEquals(setOf(WebPlaces.suggestions("roma", "it"), WebPlaces.pages("roma", "it")), net.asked.take(2).toSet())
        assertEquals(
            setOf("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg", "https://thumb.wikimedia.org/wikipedia/commons/thumb/c/cd/As.png/250px-As.png"),
            net.asked.drop(2).toSet(),
        )
        assertEquals(4, net.asked.size)
        assertEquals("wiki at 72", web.pictures.value["https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg"])
        assertEquals("thumb at 40", web.pictures.value["https://thumb.wikimedia.org/wikipedia/commons/thumb/c/cd/As.png/250px-As.png"])

        // Touched again, or after a while, it is not asked again: it is there.
        web.ask("roma")
        Thread.sleep(100)
        assertEquals(4, net.asked.size)
    }

    @Test
    fun `other words let all of it go, also what is still on its way`() {
        val net = everything().apply { silent += setOf("it.wikipedia.org", TITLES) }
        val web = answers(net)
        web.ask("roma")
        until { net.asked.size == 2 }
        web.keep("roma ")
        assertEquals(WebNow.Asking("roma"), web.now.value)
        web.keep("romaa")
        assertEquals(WebNow.Unasked, web.now.value)
        until { net.gone.get() == 2 }
        Thread.sleep(100)
        assertEquals(WebNow.Unasked, web.now.value)
        assertEquals(emptyMap<String, String?>(), web.pictures.value)

        net.silent.clear()
        web.ask("roma")
        until { web.now.value is WebNow.Shown && web.pictures.value.size == 2 }
        web.keep("rom")
        assertEquals(WebNow.Unasked, web.now.value)
        assertEquals(emptyMap<String, String?>(), web.pictures.value)
        web.ask("roma")
        until { web.now.value is WebNow.Shown }
        web.drop()
        assertEquals(WebNow.Unasked, web.now.value)
        web.ask("roma")
        until { web.now.value is WebNow.Shown }
        web.turn(false)
        assertEquals(WebNow.Unasked, web.now.value)
    }

    @Test
    fun `what has not come in time is let go, and the rest is shown`() {
        val net = everything().apply { silent += TITLES }
        val web = answers(net, within = 300)
        web.ask("roma")
        until { web.now.value is WebNow.Shown }
        val shown = web.now.value as WebNow.Shown
        assertEquals("Roma", shown.found.card!!.title)
        assertEquals(emptyList<WikiTitle>(), shown.found.suggestions)
        until { net.gone.get() == 1 }

        // A picture that does not come by then is none.
        val slow = everything().apply { silent += WebPlaces.UPLOADS }
        val told = Collections.synchronizedList(ArrayList<String>())
        val pictured = answers(slow, within = 300) { told += it }
        pictured.ask("roma")
        until { pictured.pictures.value.size == 2 && told.isNotEmpty() }
        assertEquals(setOf("thumb at 40", null), pictured.pictures.value.values.toSet())
        // The log says how many, and nothing of where they are.
        assertEquals(listOf("1 of 2 pictures came, 1 too late"), told.toList())
    }

    @Test
    fun `the log says of the pictures how many came, did not and were late, and when there were none`() {
        assertEquals("what came has no pictures", picturesSaid(0, 0, 0))
        assertEquals("3 of 3 pictures came", picturesSaid(3, 3, 0))
        assertEquals("1 of 4 pictures came, 2 did not, 1 too late", picturesSaid(4, 1, 2))
        assertEquals("0 of 2 pictures came, 2 did not", picturesSaid(2, 0, 2))
    }

    @Test
    fun `nothing, no way, and silence are told apart, and silence can be asked again`() {
        val empty = Net().apply {
            bodies[TITLES] = """["qwz",[],[],[]]"""
            bodies["it.wikipedia.org"] = """{"batchcomplete":true}"""
        }
        answers(empty).let { web ->
            web.ask("qwz")
            until { web.now.value != WebNow.Asking("qwz") }
            assertEquals(WebNow.Empty("qwz"), web.now.value)
        }
        val offline = Net().apply { for (host in listOf(TITLES, "it.wikipedia.org")) fails[host] = WebTrouble.NoWay }
        answers(offline).let { web ->
            web.ask("roma")
            until { web.now.value != WebNow.Asking("roma") }
            assertEquals(WebNow.Silent("roma", way = false), web.now.value)
            web.ask("roma")
            until { offline.asked.size == 4 }
        }
        val slow = Net().apply {
            fails[TITLES] = WebTrouble.NoWay
            silent += "it.wikipedia.org"
        }
        answers(slow, within = 300).let { web ->
            web.ask("roma")
            until { web.now.value != WebNow.Asking("roma") }
            assertEquals(WebNow.Silent("roma", way = true), web.now.value)
        }
        // What can't be read is as what did not come.
        val broken = Net().apply { for (host in listOf(TITLES, "it.wikipedia.org")) bodies[host] = "<html>" }
        answers(broken).let { web ->
            web.ask("roma")
            until { web.now.value != WebNow.Asking("roma") }
            assertEquals(WebNow.Silent("roma", way = true), web.now.value)
        }
    }

    @Test
    fun `a touch on the row that asks counts only on what has been there, still`() {
        val calm = Calm()
        val knock = Knock(calm)
        // Nothing around it yet.
        knock.says("roma", 1_000)
        knock.lies(500f, 2f, 1_000)
        assertFalse(knock.click(5_000))
        calm.sees("search", 1_000)
        assertFalse(knock.click(1_400))
        assertTrue(knock.click(1_500))
        // A finger that comes down, then up.
        knock.down(2_000)
        assertTrue(knock.up())
        assertFalse(knock.up())
        knock.down(2_000)
        knock.lost()
        assertFalse(knock.up())
        // Other words, or another place: half a second again. A little up or down is nothing.
        knock.says("roma ", 3_000)
        assertFalse(knock.click(3_100))
        assertTrue(knock.click(3_500))
        knock.lies(501f, 2f, 4_000)
        assertTrue(knock.click(4_000))
        knock.lies(560f, 2f, 4_000)
        assertFalse(knock.click(4_200))
        assertTrue(knock.click(4_500))
        // Something went away from over it.
        calm.sees(null, 5_000)
        assertFalse(knock.click(6_000))
        calm.sees("search", 6_000)
        assertFalse(knock.click(6_300))
        assertTrue(knock.click(6_500))
    }
}

/** Where the mock of the network keeps what Wikipedia suggests, apart from its pages. */
private const val TITLES = "titles of Wikipedia"
