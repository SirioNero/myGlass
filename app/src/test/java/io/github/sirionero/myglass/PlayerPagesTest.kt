package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.RESULTS_AT
import io.github.sirionero.myglass.search.WORDS_AT
import io.github.sirionero.myglass.search.resultsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The music apps that open a page of their own results, and the address of that page for some words. */
class PlayerPagesTest {
    private val spotify = "spotify:search:%s"
    private val web = "https://open.spotify.com/search/%s"

    @Test
    fun `spotify opens its own results, at its own address first and then at that of its pages on the web`() {
        assertEquals(listOf(spotify, web), RESULTS_AT["com.spotify.music"])
        // Each address has one place for the words, at its end, and is the app's own or one on https.
        for ((app, addresses) in RESULTS_AT) for (address in addresses) {
            assertEquals("$app $address", 1, address.windowed(WORDS_AT.length).count { it == WORDS_AT })
            assertTrue("$app $address", address.endsWith(WORDS_AT))
            assertTrue("$app $address", address.startsWith("https://") || "://" !in address)
        }
    }

    @Test
    fun `the words go in the address with every sign escaped but letters and figures`() {
        assertEquals("spotify:search:Vasco%20Rossi", resultsFor(spotify, "Vasco Rossi"))
        assertEquals("https://open.spotify.com/search/Vasco%20Rossi", resultsFor(web, "Vasco Rossi"))
        assertEquals("spotify:search:Caf%C3%A9%20de%20Para%C3%ADso", resultsFor(spotify, "Café de Paraíso"))
        assertEquals("spotify:search:C%23%20minor", resultsFor(spotify, "C# minor"))
        assertEquals("spotify:search:Why%3F", resultsFor(spotify, "Why?"))
        assertEquals("https://open.spotify.com/search/Simon%20%26%20Garfunkel", resultsFor(web, "Simon & Garfunkel"))
        assertEquals("spotify:search:%F0%9F%8E%B8%20rock", resultsFor(spotify, "🎸 rock"))
        assertEquals("spotify:search:100%25%20%2B%201", resultsFor(spotify, "100% + 1"))
        // Nothing of the words can end the address or begin another part of it.
        for (typed in listOf("a#b", "a?b=c", "a&b", "a:b", "a%s", "a b", "a\nb")) {
            val page = resultsFor(web, typed).removePrefix("https://open.spotify.com/search/")
            assertTrue("$typed: $page", page.all { it.isLetterOrDigit() || it in "%-._~" })
        }
    }

    @Test
    fun `a slash would leave the page empty, and is a space`() {
        assertEquals("spotify:search:AC%20DC", resultsFor(spotify, "AC/DC"))
        assertEquals("https://open.spotify.com/search/AC%20DC", resultsFor(web, "AC/DC"))
        assertEquals("https://open.spotify.com/search/rock%20pop", resultsFor(web, "rock / pop"))
        // The spaces at the two ends go, and more of them in a row are one.
        assertEquals("spotify:search:Pink%20Floyd", resultsFor(spotify, "  Pink   Floyd "))
        assertEquals("spotify:search:Pink%20Floyd", resultsFor(spotify, "/Pink Floyd/"))
    }
}
