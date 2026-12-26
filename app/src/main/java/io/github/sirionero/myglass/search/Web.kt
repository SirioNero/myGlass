package io.github.sirionero.myglass.search

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.ConnectException
import java.net.CookieHandler
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** How long a request may take to be connected, and then to read each piece. [WEB_WAIT] is for all of them together. */
private const val CONNECT = 4_000
private const val READ = 4_000

/**
 * The only part of myGlass that reaches the network, and only for the results from the web ([WebAnswers]), which somebody asks
 * for with a touch on their row. It asks only at the addresses that [WebPlaces.mayAsk] lets through: what was typed goes to
 * DuckDuckGo and to Wikipedia, over HTTPS, and nothing else goes. No cookies (if somebody has set a store of them for the whole
 * process, nothing is asked), no cache, no Referer, no id: what [said] gives, the first time it is wanted, says what asks, in
 * place of what Android would say of the phone. An answer that sends somewhere else is not followed, and no connection stays
 * open after its answer: nothing is left between the phone and those two while nobody asks. Of what goes wrong the log has
 * the kind, with the code of an answer that was another, and of what was asked which of the four it was: never an address,
 * nor the words.
 */
internal class WebWire(said: () -> String) : WebDoor {
    private val agent by lazy(said)

    /**
     * Where the requests wait for the network, each on a thread of its own. One that nobody waits for any more is let go there: a
     * socket that waits can't be stopped, but it can be closed; and a name that is being looked up can't even be that.
     */
    private val loose = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override suspend fun get(url: String, most: Int): ByteArray {
        if (!WebPlaces.mayAsk(url) || CookieHandler.getDefault() != null) throw WebFailure(WebTrouble.Refused)
        return suspendCancellableCoroutine { waiting ->
            val connection = URL(url).openConnection() as HttpsURLConnection
            waiting.invokeOnCancellation { loose.launch { connection.disconnect() } }
            loose.launch {
                if (!waiting.isActive) return@launch
                try {
                    waiting.resume(read(connection, most))
                } catch (e: Exception) {
                    val trouble = troubleOf(e)
                    // Of an answer that was not the one asked for its code, a number; of what Android threw its class, whose name R8
                    // keeps. Neither has anything of what was asked.
                    val why = if (e is WebFailure) e.code?.toString() else e.javaClass.simpleName
                    if (waiting.isActive) Log.i("myGlass", "The web: ${what(url)} did not come, $trouble${why?.let { " ($it)" }.orEmpty()}")
                    waiting.resumeWithException(WebFailure(trouble))
                }
            }
        }
    }

    private fun read(connection: HttpsURLConnection, most: Int): ByteArray {
        try {
            connection.connectTimeout = CONNECT
            connection.readTimeout = READ
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", agent)
            // Not kept for the next one, which may never come: Android's pool would keep it five minutes.
            connection.setRequestProperty("Connection", "close")
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) throw WebFailure(WebTrouble.Answer, code)
            if (connection.contentLengthLong > most) throw WebFailure(WebTrouble.TooLarge)
            return connection.inputStream.use { it.readAtMost(most) }
        } finally {
            connection.disconnect()
        }
    }

    /** Whatever it says of its length: no more than [most] is read. */
    private fun InputStream.readAtMost(most: Int): ByteArray {
        val all = ByteArrayOutputStream()
        val piece = ByteArray(8192)
        while (true) {
            val read = read(piece)
            if (read < 0) return all.toByteArray()
            if (all.size() + read > most) throw WebFailure(WebTrouble.TooLarge)
            all.write(piece, 0, read)
        }
    }

    /**
     * Without a way to the network Android says that a name has no address, that a connection was refused or can't be made, or
     * that a socket is not allowed: so it is in airplane mode, and for an app without GrapheneOS's permission Network.
     */
    private fun troubleOf(e: Exception): WebTrouble = when (e) {
        is WebFailure -> e.trouble
        is SocketTimeoutException -> WebTrouble.Late
        is UnknownHostException, is ConnectException, is NoRouteToHostException, is SecurityException -> WebTrouble.NoWay
        is SocketException -> if (listOf("EACCES", "EPERM", "ENETUNREACH").any { it in e.message.orEmpty() }) WebTrouble.NoWay else WebTrouble.Broken
        else -> WebTrouble.Broken
    }

    /** Which of the four requests it was, for the log, by its host. */
    private fun what(url: String): String {
        val host = url.removePrefix("https://").substringBefore('/')
        return when (host) {
            WebPlaces.SUGGESTS -> "the suggestions"
            WebPlaces.ANSWERS -> "the answer"
            in WebPlaces.WIKIS -> "the pages"
            else -> "a picture"
        }
    }
}
