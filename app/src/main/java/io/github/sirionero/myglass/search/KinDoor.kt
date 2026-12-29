package io.github.sirionero.myglass.search

import android.content.ContentProviderClient
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors

/** What the door of myCar is found by: not the action of a source, as a myGlass of before would take myCar for a house. */
internal const val MEDIA = "io.github.sirionero.myglass.MEDIA"

/**
 * How long hello and allow may take: the door answers them at once, without the network, but the process of myCar may have to
 * start first, cold: with Android 17 up to 4.6 s in the emulator, and more on a phone just turned on. Then it is as if it said
 * nothing, and it is asked again the next time.
 */
private const val DOOR_TIME = 8_000L

/** No icon of a service is read that is larger than this: one is a small PNG. */
private const val ICON_BYTES = 256 shl 10

/**
 * The door of myCar, as the pact with it says (the pact of myCar and the search, docs/SOURCES.md): who [app] is, signed as it is,
 * at the [authority] that Android gives for it. hello and allow, which the card asks, the icons of the services; and a search, which
 * goes over the network from myCar, only with a touch on the row of a service (CarSongs), and its stop. A call to another app can't
 * be taken back and may never end: it holds the thread of the door, and nothing else of myGlass, and after [DOOR_TIME] who asked
 * hears nothing (after [CAR_ANSWERS] for a search). What goes wrong is only its kind in the log: never the words.
 */
internal class KinDoor(private val context: Context, private val app: Signed, val authority: String) {
    private val thread = Executors.newSingleThreadExecutor { Thread(it, "myGlass door of myCar").apply { isDaemon = true } }

    /** The searches, each on a thread of its own: one waits up to 12 s, and a newer one stops it at the door, which says stopped. */
    private val asks = Executors.newCachedThreadPool { Thread(it, "myGlass search of myCar").apply { isDaemon = true } }

    /** The stops, one at a time, behind nothing that waits. */
    private val stops = Executors.newSingleThreadExecutor { Thread(it, "myGlass stop of myCar").apply { isDaemon = true } }

    /** Held while a search is sent and while a stop is: a stop never reaches a search that was asked after it. */
    private val sending = Any()

    /** The search that myGlass waits for now, by its number; 0 for none. */
    @Volatile private var wanted = 0L

    /** How many searches are at the door, sent and not yet back: a stop goes only where there is one, never to wake myCar. */
    private val out = java.util.concurrent.atomic.AtomicInteger()

    /** What myCar says of itself and of its services; null where it said nothing, or nothing that the pact has. */
    suspend fun hello(): CarHello? = ask { door ->
        val said = door.call("hello", null, Bundle().apply { putInt("version", CAR_PACT) }) ?: return@ask null
        val state = carState(said.getString("state")) ?: return@ask null
        val services = said.getParcelableArrayList("services", Bundle::class.java).orEmpty().take(40).mapNotNull {
            carService(it.getString("id"), it.getString("name"), it.getString("kind"), it.getString("icon"), authority, it.getInt("answers", 0), it.getString("app"))
        }
        CarHello(said.getInt("version", 0), state, services.distinctBy { it.id })
    }

    /** Says the yes of the card, or takes it back: what myCar keeps after that; null where it said nothing. */
    suspend fun allow(on: Boolean): CarState? = ask { door -> carState(door.call("allow", null, Bundle().apply { putBoolean("on", on) })?.getString("state")) }

    /**
     * What myCar finds for [words] in [service], as question [number]: its songs, or why it did not look; null where it said nothing
     * in [CAR_ANSWERS], and at once where it can say nothing: it died while it was asked, its door gave nothing, or is no longer the
     * door that was found, or a newer question or a stop came before this one could go. The words travel in a Bundle, never in an
     * address, which Android may write in its log.
     */
    suspend fun search(service: CarService, words: String, number: Long): CarAnswer? {
        wanted = number
        val answer = CompletableDeferred<CarAnswer?>()
        asks.execute {
            answer.complete(
                attempt { door ->
                    val asked = Bundle().apply {
                        putString("service", service.id)
                        putString("words", words.take(CAR_WORDS))
                        putInt("limit", CAR_SONGS)
                    }
                    synchronized(sending) {
                        // A newer one, or a stop, came before this one could go: it doesn't.
                        if (wanted != number) return@attempt null
                        out.incrementAndGet()
                    }
                    val said = try {
                        door.call("search", null, asked)
                    } finally {
                        out.decrementAndGet()
                    } ?: return@attempt null
                    val results = said.getParcelableArrayList("results", Bundle::class.java)?.take(CAR_SONGS * 2)?.map {
                        CarSaid(it.getString("title"), it.getString("by"), it.getString("art"), it.getString("open"))
                    }
                    carAnswer(said.getString("error"), results, said.getString("page"), service.id, authority)
                },
            )
        }
        return withTimeoutOrNull(CAR_ANSWERS) { answer.await() }
    }

    /**
     * Nobody waits for the search that is at the door any more: other words, or the search has gone. It is stopped, and says so to
     * who still listens; where there is none at the door, nothing is sent, and myCar is not woken.
     */
    fun stop() {
        wanted = 0L
        if (out.get() == 0) return
        stops.execute {
            attempt { door ->
                synchronized(sending) { if (wanted == 0L && out.get() > 0) door.call("stop", null, null) }
                null
            }
        }
    }

    /** The icon of [service], as small as [side] pixels; null where there is none yet, as the pact says can be. */
    suspend fun icon(service: CarService, side: Int): android.graphics.Bitmap? = ask { door ->
        val address = Uri.parse(service.icon ?: "content://$authority/icon/${Uri.encode(service.id)}")
        // Of any type that myCar says, or none: what it is, the decoder sees.
        val bytes = door.openTypedAssetFile(address, "*/*", null, null)?.use { file ->
            file.createInputStream().use { it.readNBytes(ICON_BYTES + 1) }
        } ?: return@ask null
        if (bytes.size > ICON_BYTES) return@ask null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@ask null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= side && bounds.outHeight / (sample * 2) >= side) sample *= 2
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?.let { android.graphics.Bitmap.createScaledBitmap(it, side, side, true).also { small -> if (small !== it) it.recycle() } }
    }

    private suspend fun <T> ask(what: (ContentProviderClient) -> T?): T? {
        val answer = CompletableDeferred<T?>()
        thread.execute { answer.complete(attempt(what)) }
        return withTimeoutOrNull(DOOR_TIME) { answer.await() }
    }

    /** [what] with the door, as long as it is still the door that was found; null where it isn't, or went wrong. */
    private fun <T> attempt(what: (ContentProviderClient) -> T?): T? = try {
        if (!still()) {
            null
        } else {
            // An unstable one: if the process of myCar dies meanwhile, this one does not die with it.
            context.contentResolver.acquireUnstableContentProviderClient(authority)?.use { if (still()) what(it) else null }
        }
    } catch (e: Exception) {
        Log.w("myGlass", "myCar was asked in vain: ${e.javaClass.simpleName}")
        null
    }

    /** It was so when the door was found: by now another app may have it. */
    private fun still(): Boolean =
        context.packageManager.resolveContentProvider(authority, PackageManager.ComponentInfoFlags.of(0))?.packageName == app.app && context.packageManager.signs(app)

    companion object {
        /** The authority of the door of [app], as Android says it; null for a version of it without one. */
        fun of(context: Context, app: String): String? = context.packageManager
            .queryIntentContentProviders(Intent(MEDIA).setPackage(app), PackageManager.ResolveInfoFlags.of(0))
            .mapNotNull { it.providerInfo }.firstOrNull { it.exported && it.packageName == app }?.authority?.substringBefore(';')
    }
}
