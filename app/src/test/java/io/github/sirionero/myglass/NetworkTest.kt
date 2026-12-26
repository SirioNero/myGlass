package io.github.sirionero.myglass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * myGlass has the permission to use the network for one thing only: the results from the web, which somebody asks for with a
 * touch (a decision of the user, 26 December 2026). One file asks, `search/Web.kt`, and only what `WebPlaces` lets through; no
 * other part of myGlass can reach the network.
 */
class NetworkTest {
    private val code = File("src/main/java").walk().filter { it.extension == "kt" || it.extension == "java" }.toList()

    /** What reaches the network, or says whether there is one: in the classes of Java and of Android, and in the usual libraries. */
    private val network = Regex(
        """\bjava\.net\b|\bjavax\.net\b|URLConnection|openConnection|openStream|\bSocket\b|SocketFactory|\bokhttp\d?\b|\bWebView\b|android\.net\.http|""" +
            """\bHttpClient\b|DownloadManager|[Cc]ronet|\bktor\b|retrofit|volley|CookieHandler|InetAddress|DatagramChannel|SocketChannel|""" +
            """ConnectivityManager|NetworkCapabilities|NetworkRequest|\bURL\(""",
    )

    @Test
    fun `only one file reaches the network`() {
        val found = code.filter { file -> file.useLines { lines -> lines.any { !it.trimStart().startsWith("*") && !it.trimStart().startsWith("//") && network.containsMatchIn(it) } } }
        assertEquals(listOf("Web.kt"), found.map { it.name })
        assertTrue(found.single().path.replace('\\', '/').endsWith("io/github/sirionero/myglass/search/Web.kt"))
    }

    @Test
    fun `it asks only what may be asked, and gives nothing of its own`() {
        val web = code.single { it.path.replace('\\', '/').endsWith("search/Web.kt") }.readText()
        for (must in listOf("WebPlaces.mayAsk(url)", "instanceFollowRedirects = false", "useCaches = false", "\"User-Agent\"", "CookieHandler.getDefault() != null",
            "\"Connection\", \"close\"")) {
            assertTrue("Web.kt has not $must", must in web)
        }
    }

    @Test
    fun `the permission is there once, and nothing else of the network`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertEquals(1, Regex("""android\.permission\.INTERNET\b""").findAll(manifest).count())
        for (no in listOf("ACCESS_NETWORK_STATE", "ACCESS_WIFI_STATE", "CHANGE_NETWORK_STATE", "usesCleartextTraffic=\"true\"")) assertTrue(no, no !in manifest)
    }
}
