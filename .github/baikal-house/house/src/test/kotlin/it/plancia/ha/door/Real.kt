package it.plancia.ha.door

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import org.w3c.dom.Element
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Collections
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

/*
 * What the door needs around it to talk with a real Home Assistant from a computer, and what the test uses to look at the
 * house from outside the door: Baikal itself, over CalDAV, and the proxy in front of it. Everything here is invented and
 * lives only on the machine of the run.
 */

/** The phone of Plancia, on a computer: the real Wire, a network that is the home Wi-Fi, and a log kept to be looked at. */
class JvmPhone(private val address: String, private val token: String) : Phone {
    private val wire = Wire()
    val log: MutableList<String> = Collections.synchronizedList(ArrayList())

    override fun account() = Account(listOf(address), token)
    override fun net(): Net = Net(1, near = true)
    override fun time(): Long = System.currentTimeMillis()
    override fun uptime(): Long = System.nanoTime() / 1_000_000
    override fun dial(address: String, net: Net?): Line = wire.open(address)
    override fun notFromHere() = "non si comanda da qui"
    override fun log(line: String) {
        log += line
    }
}

/** A connection of its own to Home Assistant, for what the door does not do: to read a list, or to call a service. */
class Ha(address: String, token: String) : AutoCloseable {
    private val line = Wire().open(address)
    private var last = 0

    init {
        check(next()["type"] == "auth_required")
        line.say(mapOf("type" to "auth", "access_token" to token))
        check(next()["type"] == "auth_ok") { "Home Assistant refused the token" }
    }

    private fun next(): Message = runBlocking { withTimeoutOrNull(60_000) { line.next() } } ?: error("Home Assistant is gone")

    /** The answer to a question: the whole result message. */
    fun ask(type: String, vararg fields: Pair<String, Any?>): Message {
        val id = ++last
        check(line.say(mapOf("id" to id, "type" to type, *fields)))
        while (true) {
            val message = next()
            if (message["type"] == "result" && (message["id"] as? Number)?.toInt() == id) return message
        }
    }

    /** The items of a list, as Home Assistant has them now: uid to summary. */
    fun items(list: String): Map<String, String> {
        val answer = ask("todo/item/list", "entity_id" to list)
        val items = ((answer["result"] as? Map<*, *>)?.get("items") as? List<*>).orEmpty()
        return items.mapNotNull { it as? Map<*, *> }.associate { (it["uid"] as String) to (it["summary"] as? String ?: "") }
    }

    fun service(domain: String, service: String, target: String, data: Map<String, Any?>): Message =
        ask("call_service", "domain" to domain, "service" to service, "target" to mapOf("entity_id" to target), "service_data" to data)

    override fun close() = runBlocking { line.hangUp() }
}

/** Baikal itself, straight, not through the proxy: what is really on the server. */
class Baikal(private val base: String, private val user: String, private val password: String) {
    private val http = OkHttpClient.Builder().authenticator(Digest()).readTimeout(60, TimeUnit.SECONDS).build()

    /** An object of a calendar, with the lines of its first component as they are in its iCalendar, unfolded. */
    class Item(val href: String, val uid: String?, val summary: String?, val status: String?, val lines: List<String>)

    private fun collection(name: String) = "$base/dav.php/calendars/$user/$name/"

    /** All the to-dos of a calendar, or the events between two moments ("20270112T000000Z"). */
    fun items(name: String, component: String = "VTODO", from: String? = null, to: String? = null): List<Item> {
        val range = if (from != null && to != null) """<C:time-range start="$from" end="$to"/>""" else ""
        val query = """<?xml version="1.0" encoding="utf-8"?>
            <C:calendar-query xmlns:D="DAV:" xmlns:C="urn:ietf:params:xml:ns:caldav">
              <D:prop><D:getetag/><C:calendar-data/></D:prop>
              <C:filter><C:comp-filter name="VCALENDAR"><C:comp-filter name="$component">$range</C:comp-filter></C:comp-filter></C:filter>
            </C:calendar-query>"""
        val xml = send("REPORT", collection(name), query, depth = "1")
        return responses(xml).mapNotNull { (href, data) -> data?.let { item(href, it, component) } }
    }

    /** The sync token of a calendar, as a phone asks for it before it syncs. */
    fun token(name: String): String? {
        val query = """<?xml version="1.0" encoding="utf-8"?>
            <D:propfind xmlns:D="DAV:" xmlns:CS="http://calendarserver.org/ns/"><D:prop><D:sync-token/><CS:getctag/></D:prop></D:propfind>"""
        val xml = send("PROPFIND", collection(name), query, depth = "0")
        return Regex("<[^>]*sync-token>([^<]+)<").find(xml)?.groupValues?.get(1)
    }

    fun delete(href: String) {
        http.newCall(Request.Builder().url(base + href).delete().build()).execute().use { check(it.code in listOf(200, 204, 404)) { it.code } }
    }

    private fun send(method: String, url: String, body: String, depth: String): String {
        val request = Request.Builder().url(url).header("Depth", depth)
            .method(method, body.toRequestBody("application/xml; charset=utf-8".toMediaType())).build()
        http.newCall(request).execute().use {
            check(it.code == 207) { "$method: ${it.code}" }
            return it.body!!.string()
        }
    }

    private fun responses(xml: String): List<Pair<String, String?>> {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val document = factory.newDocumentBuilder().parse(xml.byteInputStream())
        val all = document.getElementsByTagNameNS("DAV:", "response")
        return (0 until all.length).map { i ->
            val response = all.item(i) as Element
            val href = response.getElementsByTagNameNS("DAV:", "href").item(0).textContent
            val data = response.getElementsByTagNameNS("urn:ietf:params:xml:ns:caldav", "calendar-data").item(0)?.textContent
            href to data
        }
    }

    private fun item(href: String, ics: String, component: String): Item {
        val lines = ics.replace("\r\n", "\n").replace(Regex("\n[ \t]"), "").split("\n")
        val inside = lines.dropWhile { it != "BEGIN:$component" }.drop(1).takeWhile { it != "END:$component" }
        fun value(name: String) = inside.firstOrNull { it.startsWith("$name:") || it.startsWith("$name;") }?.substringAfter(':')
        return Item(href, value("UID"), value("SUMMARY")?.let(::text), value("STATUS"), inside)
    }

    /** A TEXT value of iCalendar as it reads. */
    private fun text(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                val next = value[i + 1]
                append(if (next == 'n' || next == 'N') '\n' else next)
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }

    /** Digest, as Baikal asks for it. */
    private inner class Digest : Authenticator {
        private val random = SecureRandom()
        private var count = 0

        override fun authenticate(route: Route?, response: Response): Request? {
            if (response.priorResponse != null) return null
            val header = response.headers("WWW-Authenticate").firstOrNull { it.startsWith("Digest") } ?: return null
            val asked = Regex("""(\w+)="?([^",]*)"?""").findAll(header.removePrefix("Digest")).associate { it.groupValues[1] to it.groupValues[2] }
            val realm = asked["realm"] ?: return null
            val nonce = asked["nonce"] ?: return null
            val request = response.request
            val uri = request.url.encodedPath + (request.url.encodedQuery?.let { "?$it" } ?: "")
            val nc = "%08x".format(++count)
            val cnonce = ByteArray(8).also(random::nextBytes).joinToString("") { "%02x".format(it) }
            val ha1 = md5("$user:$realm:$password")
            val ha2 = md5("${request.method}:$uri")
            val answer = md5("$ha1:$nonce:$nc:$cnonce:auth:$ha2")
            val opaque = asked["opaque"]?.let { """, opaque="$it"""" }.orEmpty()
            return request.newBuilder().header(
                "Authorization",
                """Digest username="$user", realm="$realm", nonce="$nonce", uri="$uri", qop=auth, nc=$nc, cnonce="$cnonce", response="$answer"$opaque""",
            ).build()
        }

        private fun md5(text: String) = MessageDigest.getInstance("MD5").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}

/** The proxy between Home Assistant and Baikal: slow, off, or as it is. */
class Slow(private val control: String) {
    private val http = OkHttpClient()

    private fun get(path: String): String = http.newCall(Request.Builder().url(control + path).build()).execute().use { it.body!!.string() }

    fun delay(millis: Int, only: String = "") = get("/set?delay=$millis&only=$only")
    fun down() = get("/down")
    fun up() = get("/up")

    /** What Home Assistant asked Baikal since the last time, one line for each request. */
    fun seen(): List<String> = get("/seen").lines().filter { it.isNotBlank() }
}

/** The lines of the report: printed, and kept in a file that the workflow shows at the end. */
class Findings(private val file: File) {
    init {
        file.parentFile?.mkdirs()
        file.writeText("")
    }

    fun say(line: String) {
        println(line)
        file.appendText(line + "\n")
    }
}
