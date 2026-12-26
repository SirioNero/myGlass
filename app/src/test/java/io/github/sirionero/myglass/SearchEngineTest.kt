package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.EngineTrouble
import io.github.sirionero.myglass.search.SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The search engine written by hand on the page of the search: what is one, where the words go, and what is shown of it. */
class SearchEngineTest {
    @Test
    fun `the words go where %s is, as they go in an address`() {
        val searx = SearchEngine.read(" https://searx.example.org/search?q=%s ")!!
        assertEquals("https://searx.example.org/search?q=%s", searx.address)
        assertEquals("searx.example.org", searx.host)
        assertEquals("https://searx.example.org/search?q=caff%C3%A8%20%26%20latte%2F2", searx.with("  caffè & latte/2 "))
        assertEquals("https://example.org/s/a%20b?again=a%20b", SearchEngine.read("https://example.org/s/%s?again=%s")!!.with("a b"))
        // As it is written, but for where it shows the host.
        SearchEngine.read("HTTPS://Searx.Example.org:8443/Search?q=%s")!!.let {
            assertEquals("HTTPS://Searx.Example.org:8443/Search?q=%s", it.address)
            assertEquals("searx.example.org", it.host)
        }
        assertEquals("sörch.example", SearchEngine.read("https://sörch.example/?q=%s")!!.host)
        assertEquals("fd00::1", SearchEngine.read("http://[fd00::1]:8888/search?q=%s")!!.host)
    }

    @Test
    fun `nothing written is no engine, and nothing wrong`() {
        for (nothing in listOf(null, "", "   ")) assertNull(SearchEngine.read(nothing))
        assertNull(SearchEngine.trouble(""))
        assertNull(SearchEngine.trouble("  \n "))
    }

    @Test
    fun `http only for an address at home`() {
        val home = listOf(
            "http://192.168.1.10:8888/search?q=%s", "http://10.0.0.2/?q=%s", "http://172.16.0.1/?q=%s", "http://172.31.255.255/?q=%s",
            "http://127.0.0.1:8080/?q=%s", "http://169.254.1.1/?q=%s", "http://100.101.102.103/?q=%s", "http://localhost/?q=%s",
            "http://searx/?q=%s", "http://searx.lan/?q=%s", "http://nas.local:8080/?q=%s", "http://searx.home.arpa/?q=%s",
            "http://box.internal/?q=%s", "http://router.home/?q=%s", "http://a.localhost/?q=%s", "http://[fd00::1]:8888/?q=%s",
            "http://[fe80::1]/?q=%s", "http://[::1]/?q=%s", "http://SEARX.LAN./?q=%s",
        )
        for (one in home) assertNotNull(one, SearchEngine.read(one))
        val away = listOf(
            "http://searx.example.org/?q=%s", "http://172.32.0.1/?q=%s", "http://8.8.8.8/?q=%s", "http://100.128.0.1/?q=%s",
            "http://[2001:db8::1]/?q=%s", "http://local.example.org/?q=%s", "http://notlocalhost.com/?q=%s", "http://1.2.3/?q=%s",
            "http://192.168.1.300/?q=%s",
        )
        for (one in away) {
            assertEquals(one, EngineTrouble.NotSafe, SearchEngine.trouble(one))
            assertNull(one, SearchEngine.read(one))
        }
        for (one in away) assertNotNull(one, SearchEngine.read(one.replace("http://", "https://")))
    }

    @Test
    fun `what is not a whole address of the web is not one`() {
        val no = listOf(
            "searx.example.org/search?q=%s", "ftp://searx.example.org/%s", "https:///search?q=%s", "https://user:password@searx.org/?q=%s",
            "https://searx.org:0/?q=%s", "https://searx.org:99999/?q=%s", "https://searx.org:/?q=%s", "https://searx.org:80a/?q=%s",
            "https://sea rx.org/?q=%s", "https://searx.org/search?q=%s and", "https://%s.example.org/", "https://[fd00::1/?q=%s",
            "https://[fd00::1]x/?q=%s", "https://[nothing]/?q=%s", "https://a..b/?q=%s", "https://.a/?q=%s", "https://a\\b/?q=%s",
            "javascript:alert(1)//%s", "intent://x/%s#Intent;end", "https://searx.org/?q=%s\nb", "https://searx.org/?q=%s" + "a".repeat(2100),
        )
        for (one in no) {
            assertEquals(one, EngineTrouble.NotAnAddress, SearchEngine.trouble(one))
            assertNull(one, SearchEngine.read(one))
        }
    }

    @Test
    fun `without %s after the host the words would go nowhere`() {
        for (one in listOf("https://searx.example.org/search?q=", "https://searx.example.org", "https://searx.example.org/%S")) {
            assertEquals(one, EngineTrouble.NoWords, SearchEngine.trouble(one))
            assertNull(one, SearchEngine.read(one))
        }
        // Over http and away from home, that is said first.
        assertEquals(EngineTrouble.NotSafe, SearchEngine.trouble("http://searx.example.org/search?q="))
    }

    @Test
    fun `at home is the phone itself, a network at home, and what only such a network calls so`() {
        for (one in listOf("localhost", "searx", "nas.local", "x.lan", "x.home.arpa", "x.internal", "x.intranet", "x.private", "x.corp", "10.1.2.3", "::1", "fdab::9", "febf::1")) {
            assertTrue(one, SearchEngine.home(one))
        }
        for (one in listOf("", "example.org", "lan.example.org", "fec0::1", "2001:db8::1", "11.0.0.1", "192.169.0.1", "100.63.255.255", "xlocal.com")) {
            assertFalse(one, SearchEngine.home(one))
        }
    }
}
