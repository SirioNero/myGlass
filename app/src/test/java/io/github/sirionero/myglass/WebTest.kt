package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Abstract
import io.github.sirionero.myglass.search.Calm
import io.github.sirionero.myglass.search.Knock
import io.github.sirionero.myglass.search.WebAnswers
import io.github.sirionero.myglass.search.WebDoor
import io.github.sirionero.myglass.search.WebFailure
import io.github.sirionero.myglass.search.WebNow
import io.github.sirionero.myglass.search.WebPlaces
import io.github.sirionero.myglass.search.WebTrouble
import io.github.sirionero.myglass.search.WebWhere
import io.github.sirionero.myglass.search.WikiPage
import io.github.sirionero.myglass.search.added
import io.github.sirionero.myglass.search.picturesSaid
import io.github.sirionero.myglass.search.readAbstract
import io.github.sirionero.myglass.search.readPages
import io.github.sirionero.myglass.search.readSuggestions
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

    /** The network as myGlass sees it: what it was asked, and what each host answers, or does instead. */
    private class Net : WebDoor {
        val asked: MutableList<String> = Collections.synchronizedList(ArrayList())
        val bodies = HashMap<String, String>()
        val fails = HashMap<String, WebTrouble>()
        val silent = HashSet<String>()

        @Volatile var gone = 0

        override suspend fun get(url: String, most: Int): ByteArray {
            asked += url
            val host = url.removePrefix("https://").substringBefore('/').substringBefore('?')
            if (host in silent) {
                try {
                    awaitCancellation()
                } finally {
                    gone++
                }
            }
            fails[host]?.let { throw WebFailure(it) }
            return (bodies[host] ?: throw WebFailure(WebTrouble.Answer)).encodeToByteArray()
        }
    }

    private fun answers(net: Net, within: Long = 2_000L, said: (String) -> Unit = {}) =
        WebAnswers(scope, net, { WebWhere("it-it", "it") }, { System.nanoTime() / 1_000_000 }, within, said) { bytes, side -> "${bytes.decodeToString()} at $side" }

    private val rome = """
        {"Heading":"Rome","AbstractText":"Rome is the capital city of Italy.","AbstractSource":"Wikipedia","AbstractURL":"https://en.wikipedia.org/wiki/Rome",
         "Image":"/i/rome.jpg","Answer":"","Definition":"","DefinitionSource":"","DefinitionURL":"","RelatedTopics":[]}
    """.trimIndent()

    private val roma = """
        {"batchcomplete":true,"query":{"pages":[
          {"pageid":2,"title":"Roma (album)","index":2,"description":"album","extract":"Un album.","fullurl":"https://it.wikipedia.org/wiki/Roma_(album)"},
          {"pageid":1,"title":"Roma","index":1,"description":"capitale d'Italia","extract":"Roma è la capitale\nd'Italia.",
           "thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg","width":250,"height":167},
           "fullurl":"https://it.wikipedia.org/wiki/Roma"},
          {"pageid":3,"title":"AS Roma","index":3,"fullurl":"https://it.wikipedia.org/wiki/AS_Roma",
           "thumbnail":{"source":"https://upload.wikimedia.org/wikipedia/commons/thumb/c/cd/As.png/250px-As.png"}}
        ]}}
    """.trimIndent()

    private val suggested = """["roma",["roma","Roma termini","roma  termini","roma calcio","roma meteo","roma oggi"]]"""

    private fun everything() = Net().apply {
        bodies[WebPlaces.SUGGESTS] = suggested
        bodies[WebPlaces.ANSWERS] = rome
        bodies["it.wikipedia.org"] = roma
        bodies[WebPlaces.DUCK] = "duck"
        bodies[WebPlaces.UPLOADS] = "wiki"
    }

    @Test
    fun `what is asked is the words, there and nowhere else`() {
        val words = "caffè & latte/2"
        val encoded = "caff%C3%A8%20%26%20latte%2F2"
        assertEquals("https://ac.duckduckgo.com/ac/?q=$encoded&type=list&kl=it-it", WebPlaces.suggestions(words, "it-it"))
        assertEquals("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&no_redirect=1&skip_disambig=1&t=myglass", WebPlaces.answer(words))
        assertEquals(
            "https://it.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search&gsrsearch=$encoded&gsrlimit=3" +
                "&prop=pageimages%7Cdescription%7Cextracts%7Cinfo&piprop=thumbnail&pithumbsize=250&exintro=1&explaintext=1&exsentences=2&exlimit=3&inprop=url",
            WebPlaces.pages(words, "it"),
        )
        assertEquals("https://duckduckgo.com/?q=$encoded", WebPlaces.results(words))
        assertEquals("a-b._~Z09", WebPlaces.encoded("a-b._~Z09"))
        assertEquals("%F0%9F%98%80%0A%3F%23", WebPlaces.encoded("😀\n?#"))
        for (url in listOf(WebPlaces.suggestions(words, "us-en"), WebPlaces.answer(words), WebPlaces.pages(words, "en"), WebPlaces.pages(words, "it"))) {
            assertTrue(url, WebPlaces.mayAsk(url))
        }
    }

    @Test
    fun `nothing else may be asked`() {
        val no = listOf(
            "http://api.duckduckgo.com/?q=a",
            "https://api.duckduckgo.com.example.org/?q=a",
            "https://user@api.duckduckgo.com/?q=a",
            "https://api.duckduckgo.com:8443/?q=a",
            "https://API.duckduckgo.com/?q=a",
            "https://api.duckduckgo.com/x?q=a",
            "https://duckduckgo.com/?q=a",
            "https://html.duckduckgo.com/html/?q=a",
            "https://de.wikipedia.org/w/api.php?action=query",
            "https://it.wikipedia.org/wiki/Roma",
            "https://upload.wikimedia.org/other/a.jpg",
            "https://thumb.wikimedia.org/other/a.jpg",
            "https://thumb.wikimedia.org.example.org/wikipedia/a.jpg",
            "https://commons.wikimedia.org/wikipedia/a.jpg",
            "https://example.org/i/a.jpg",
            "https://ac.duckduckgo.com/ac/?q=a b",
            "https://ac.duckduckgo.com/ac/?q=a\\b",
            "https://ac.duckduckgo.com/ac/?q=è",
            "https://ac.duckduckgo.com",
            "https://ac.duckduckgo.com/ac/?q=" + "a".repeat(5000),
            "file:///sdcard/a",
            "",
        )
        for (url in no) assertFalse(url, WebPlaces.mayAsk(url))
        assertTrue(WebPlaces.mayAsk("https://duckduckgo.com/i/abc.png"))
        assertTrue(WebPlaces.mayAsk("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg"))
        assertTrue(WebPlaces.mayAsk("https://thumb.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg"))
    }

    @Test
    fun `a picture is one of theirs, and an address to open one of the web`() {
        assertEquals("https://duckduckgo.com/i/abc.png", WebPlaces.picture("/i/abc.png"))
        assertEquals("https://duckduckgo.com/i/abc.png", WebPlaces.picture(" https://duckduckgo.com/i/abc.png "))
        assertEquals("https://upload.wikimedia.org/wikipedia/a.jpg", WebPlaces.picture("//upload.wikimedia.org/wikipedia/a.jpg"))
        // Where Wikipedia gives them now, with the words that say where it did: those do not go.
        assertEquals(
            "https://thumb.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg",
            WebPlaces.picture("https://thumb.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg?utm_source=it.wikipedia.org&utm_campaign=api&utm_content=thumbnail"),
        )
        assertEquals("https://thumb.wikimedia.org/wikipedia/a.jpg?v=2", WebPlaces.picture("https://thumb.wikimedia.org/wikipedia/a.jpg?utm_source=x&v=2#top"))
        assertEquals("https://duckduckgo.com/i/abc.png", WebPlaces.picture("/i/abc.png?utm_medium=y"))
        for (no in listOf(null, "", "/assets/logo.png", "https://example.org/i/a.png", "http://duckduckgo.com/i/a.png", "/i/a b.png")) {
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
    fun `the region and the language of the phone`() {
        val regions = mapOf(
            ("it" to "IT") to "it-it", ("en" to "US") to "us-en", ("en" to "GB") to "uk-en", ("es" to "US") to "ue-es", ("zh" to "TW") to "tw-tzh",
            ("zh" to "CN") to "cn-zh", ("ja" to "JP") to "jp-jp", ("ko" to "KR") to "kr-kr", ("iw" to "IL") to "il-he", ("he" to "IL") to "il-he",
            ("ar" to "EG") to "xa-ar", ("es" to "UY") to "xl-es", ("ca" to "ES") to "ct-ca", ("sl" to "SI") to "sl-sl", ("de" to "CH") to "ch-de",
            ("it" to "CH") to "ch-it", ("fr" to "BE") to "be-fr", ("nb" to "NO") to "no-no", ("uk" to "UA") to "ua-uk", ("pt" to "BR") to "br-pt",
            ("en" to "IT") to "wt-wt", ("it" to "SM") to "wt-wt", ("" to "") to "wt-wt", ("de" to "") to "wt-wt",
        )
        for ((phone, region) in regions) assertEquals("$phone", region, WebPlaces.region(phone.first, phone.second))
        assertEquals("it", WebPlaces.wiki("it"))
        assertEquals("en", WebPlaces.wiki("en"))
        assertEquals("en", WebPlaces.wiki("de"))
    }

    @Test
    fun `what comes is read, and only what is shown`() {
        val words = "roma"
        assertEquals(listOf("Roma termini", "roma calcio", "roma meteo", "roma oggi"), readSuggestions(suggested.encodeToByteArray(), words))
        assertEquals(listOf("one two", "three"), readSuggestions("""[{"phrase":"one\ntwo"},{"phrase":"three"},{"phrase":7},{"x":"four"}]""".encodeToByteArray(), "roma"))
        for (none in listOf("[]", """["roma"]""", """["roma",{"a":1}]""", """["roma",["roma"," ROMA "]]""")) assertEquals(none, emptyList<String>(), readSuggestions(none.encodeToByteArray(), words))
        for (no in listOf("", "<html>", "{}", "[[[[", "\"roma\"")) assertNull(no, readSuggestions(no.encodeToByteArray(), words))

        val duck = readAbstract(rome.encodeToByteArray())!!
        assertEquals("Rome", duck.heading)
        assertEquals("Rome is the capital city of Italy.", duck.text)
        assertEquals("https://en.wikipedia.org/wiki/Rome", duck.url)
        assertEquals("https://duckduckgo.com/i/rome.jpg", duck.picture)
        assertTrue(duck.ofWikipedia)
        assertNull(duck.answer)
        assertNull(duck.definition)
        val odd = readAbstract("""{"Answer":{"a":1},"AbstractURL":"javascript:x","Image":"https://evil.org/i.png","AbstractSource":"IMDb","AbstractText":"  "}""".encodeToByteArray())!!
        assertNull(odd.answer)
        assertNull(odd.url)
        assertNull(odd.picture)
        assertNull(odd.text)
        assertFalse(odd.ofWikipedia)
        assertNull(readAbstract("[1]".encodeToByteArray()))
        assertNull(readAbstract("nothing".encodeToByteArray()))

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

    @Test
    fun `there is one card, and the pages of Wikipedia that are not it are rows`() {
        val pages = listOf(page("Roma", "https://upload.wikimedia.org/wikipedia/roma.jpg"), page("Lazio"), page("Tevere"))
        val ofWikipedia = Abstract(heading = "Rome", text = "Rome is a city.", source = "Wikipedia", url = "https://en.wikipedia.org/wiki/Rome", picture = "https://duckduckgo.com/i/r.jpg")
        // An abstract of Wikipedia: the Wikipedia of the phone, which has it in its language.
        webFound("roma", emptyList(), ofWikipedia, pages).let {
            val card = it.card!!
            assertEquals("Roma", card.title)
            assertEquals("Wikipedia", card.source)
            assertEquals("https://it.wikipedia.org/wiki/Roma", card.opens)
            assertEquals(listOf("Lazio", "Tevere"), it.pages.map { one -> one.title })
            assertEquals(listOf("https://upload.wikimedia.org/wikipedia/roma.jpg"), it.pictures)
        }
        // From another source: DuckDuckGo says it, with that source, and all the pages are rows.
        val ofImdb = Abstract(heading = "Roma", text = "A film.", source = "IMDb", url = "https://www.imdb.com/title/x/", picture = "https://duckduckgo.com/i/f.jpg")
        webFound("roma", emptyList(), ofImdb, pages).let {
            val card = it.card!!
            assertEquals("Roma", card.title)
            assertEquals("A film.", card.extract)
            assertEquals("DuckDuckGo · IMDb", card.source)
            assertEquals("https://www.imdb.com/title/x/", card.opens)
            assertEquals(listOf("Roma", "Lazio", "Tevere"), it.pages.map { one -> one.title })
            assertEquals(listOf("https://duckduckgo.com/i/f.jpg", "https://upload.wikimedia.org/wikipedia/roma.jpg"), it.pictures)
        }
        // An answer or a definition: DuckDuckGo, also over an abstract of Wikipedia.
        webFound("2+2", emptyList(), Abstract(answer = "4", source = "Wikipedia", text = "Two."), pages).let {
            val card = it.card!!
            assertEquals("4", card.title)
            assertTrue(card.answer)
            assertEquals("DuckDuckGo", card.source)
            assertEquals("https://duckduckgo.com/?q=2%2B2", card.opens)
            assertEquals(3, it.pages.size)
        }
        webFound("ozio", emptyList(), Abstract(heading = "ozio", definition = "Il non far nulla.", definitionSource = "Wordnik"), emptyList()).let {
            val card = it.card!!
            assertEquals("ozio", card.title)
            assertEquals("Il non far nulla.", card.extract)
            assertEquals("DuckDuckGo · Wordnik", card.source)
            assertEquals("https://duckduckgo.com/?q=ozio", card.opens)
        }
        // DuckDuckGo has nothing: the first page.
        webFound("roma", emptyList(), Abstract(heading = "Roma"), pages).let { assertEquals("Roma", it.card!!.title) }
        webFound("roma", emptyList(), null, pages).let { assertEquals("Wikipedia", it.card!!.source) }
        // Wikipedia has nothing: the abstract of Wikipedia that DuckDuckGo has.
        webFound("roma", emptyList(), ofWikipedia, emptyList()).let {
            val card = it.card!!
            assertEquals("DuckDuckGo · Wikipedia", card.source)
            assertEquals("https://en.wikipedia.org/wiki/Rome", card.opens)
            assertEquals(listOf("https://duckduckgo.com/i/r.jpg"), it.pictures)
        }
        webFound("roma", null, null, null).let {
            assertTrue(it.nothing)
            assertEquals(emptyList<String>(), it.pictures)
        }
        assertFalse(webFound("roma", listOf("roma oggi"), null, null).nothing)
    }

    @Test
    fun `a suggestion says what it adds`() {
        assertEquals("Rom" to "a termini", added("Roma termini", "rom"))
        assertEquals("" to "termini roma", added("termini roma", "roma"))
        assertEquals("" to "roma", added("roma", " "))
    }

    @Test
    fun `nothing is asked before the touch, and then the three and their pictures`() {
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
        assertEquals(listOf("Roma termini", "roma calcio", "roma meteo", "roma oggi"), shown.found.suggestions)
        assertEquals(
            setOf(WebPlaces.suggestions("roma", "it-it"), WebPlaces.answer("roma"), WebPlaces.pages("roma", "it")),
            net.asked.take(3).toSet(),
        )
        assertEquals(
            setOf("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg", "https://upload.wikimedia.org/wikipedia/commons/thumb/c/cd/As.png/250px-As.png"),
            net.asked.drop(3).toSet(),
        )
        assertEquals(5, net.asked.size)
        assertEquals("wiki at 72", web.pictures.value["https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Roma.jpg/250px-Roma.jpg"])
        assertEquals("wiki at 40", web.pictures.value["https://upload.wikimedia.org/wikipedia/commons/thumb/c/cd/As.png/250px-As.png"])

        // Touched again, or after a while, it is not asked again: it is there.
        web.ask("roma")
        Thread.sleep(100)
        assertEquals(5, net.asked.size)
    }

    @Test
    fun `other words let all of it go, also what is still on its way`() {
        val net = everything().apply { silent += "it.wikipedia.org" }
        val web = answers(net)
        web.ask("roma")
        until { net.asked.size == 3 }
        web.keep("roma ")
        assertEquals(WebNow.Asking("roma"), web.now.value)
        web.keep("romaa")
        assertEquals(WebNow.Unasked, web.now.value)
        until { net.gone == 1 }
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
        val net = everything().apply { silent += WebPlaces.ANSWERS }
        val web = answers(net, within = 300)
        web.ask("roma")
        until { web.now.value is WebNow.Shown }
        val shown = web.now.value as WebNow.Shown
        assertEquals("Wikipedia", shown.found.card!!.source)
        assertEquals(4, shown.found.suggestions.size)
        until { net.gone == 1 }

        // A picture that does not come by then is none.
        val slow = everything().apply {
            silent += WebPlaces.UPLOADS
            bodies[WebPlaces.ANSWERS] = """{"Heading":"Roma","AbstractText":"A film.","AbstractSource":"IMDb","Image":"/i/film.jpg"}"""
        }
        val told = Collections.synchronizedList(ArrayList<String>())
        val pictured = answers(slow, within = 300) { told += it }
        pictured.ask("roma")
        until { pictured.pictures.value.size == 3 && told.isNotEmpty() }
        assertEquals(setOf("duck at 72", null), pictured.pictures.value.values.toSet())
        // The log says how many, and nothing of where they are.
        assertEquals(listOf("1 of 3 pictures came, 2 too late"), told.toList())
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
            bodies[WebPlaces.SUGGESTS] = """["qwz",[]]"""
            bodies[WebPlaces.ANSWERS] = """{"Heading":"","AbstractText":"","Answer":""}"""
            bodies["it.wikipedia.org"] = """{"batchcomplete":true}"""
        }
        answers(empty).let { web ->
            web.ask("qwz")
            until { web.now.value != WebNow.Asking("qwz") }
            assertEquals(WebNow.Empty("qwz"), web.now.value)
        }
        val offline = Net().apply { for (host in listOf(WebPlaces.SUGGESTS, WebPlaces.ANSWERS, "it.wikipedia.org")) fails[host] = WebTrouble.NoWay }
        answers(offline).let { web ->
            web.ask("roma")
            until { web.now.value != WebNow.Asking("roma") }
            assertEquals(WebNow.Silent("roma", way = false), web.now.value)
            web.ask("roma")
            until { offline.asked.size == 6 }
        }
        val slow = Net().apply {
            fails[WebPlaces.SUGGESTS] = WebTrouble.NoWay
            silent += WebPlaces.ANSWERS
            bodies["it.wikipedia.org"] = """{"batchcomplete":true}"""
        }
        answers(slow, within = 300).let { web ->
            web.ask("roma")
            until { web.now.value != WebNow.Asking("roma") }
            assertEquals(WebNow.Silent("roma", way = true), web.now.value)
        }
        // What can't be read is as what did not come.
        val broken = Net().apply { for (host in listOf(WebPlaces.SUGGESTS, WebPlaces.ANSWERS, "it.wikipedia.org")) bodies[host] = "<html>" }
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
