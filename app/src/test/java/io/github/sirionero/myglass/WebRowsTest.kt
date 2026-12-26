package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.SearchEngine
import io.github.sirionero.myglass.search.WebSearch
import io.github.sirionero.myglass.search.lookingWith
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which apps have a row of the web, with a search engine written by hand and without one. */
class WebRowsTest {
    private val shell = WebSearch("org.chromium.webview_shell", "WebView Shell", asks = false)
    private val fennec = WebSearch("org.mozilla.fennec_fdroid", "Fennec", asks = false)
    private val vanadium = WebSearch("app.vanadium.browser", "Vanadium", asks = true)
    // An app that takes the words for its own search engine, and opens no pages of others.
    private val words = WebSearch("org.example.words", "Words", asks = true, browses = false)
    private val all = listOf(shell, fennec, vanadium, words)

    @Test
    fun `without a search engine only who takes the words looks, and the first row is always there`() {
        assertEquals(listOf(shell, vanadium, words), all.lookingWith(null))
        assertEquals(listOf(fennec, vanadium, words), listOf(fennec, vanadium, words).lookingWith(null))
    }

    @Test
    fun `with one also the browsers that take no words, and never an app that opens no pages`() {
        val searx = SearchEngine.read("https://searx.example.org/search?q=%s")
        assertEquals(all, all.lookingWith(searx))
        val nothing = WebSearch("org.example.nothing", "Nothing", asks = false, browses = false)
        assertEquals(listOf(shell), listOf(shell, nothing).lookingWith(searx))
    }
}
