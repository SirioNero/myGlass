package io.github.sirionero.myglass.search

import android.content.ContentProviderClient
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.AssetFileDescriptor
import android.net.Uri
import android.os.CancellationSignal
import android.os.Process
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** How long the reading of a cover takes at the most: then all that it has open is closed. */
private const val COVER_TIME = 1_500L

/** No cover is read that is larger than this: one of a song is some hundreds of KB. */
private const val COVER_BYTES = 4 shl 20

/**
 * The covers of the songs that the music apps found, as large as a row has them: in the memory only, for as long as what the apps
 * said is there, and never more than the songs of their answers. One is read only from a provider of the app that gave it
 * ([ownCover]), never through the network, and with a connection to that provider that Android doesn't keep: if the app stops while
 * it is read, myGlass doesn't stop with it. One at a time for each app, on a thread of its own; after one that took too long the
 * rest of that answer is not read.
 */
internal class PlayerCovers(private val context: Context) {
    private val pictures = MutableStateFlow<Map<String, ImageBitmap?>>(emptyMap())
    private val waiting = HashMap<String, ArrayDeque<String>>()
    private val reading = HashSet<String>()
    private val within = HashMap<String, Pair<Long, String>>()
    private var wanted = emptySet<String>()
    private val alarms = Executors.newSingleThreadScheduledExecutor { Thread(it, "myGlass covers").apply { isDaemon = true } }

    /** The covers by their addresses: null for one that there is not, or that could not be read. */
    val now: StateFlow<Map<String, ImageBitmap?>> get() = pictures

    /**
     * The [covers] of the songs that [app] has just found, in place of those it found before, which are not read any more: each in
     * [time] at the most, as long as its app may take (myCar fetches each when it is opened), and of the [type] that it says, where
     * one is asked (of myCar any, or none: what it is, the decoder sees).
     */
    @Synchronized
    fun read(app: String, covers: List<String>, time: Long = COVER_TIME, type: String = "image/*") {
        wanted = wanted + covers
        within[app] = time to type
        val queue = waiting.getOrPut(app) { ArrayDeque() }
        queue.clear()
        queue.addAll(covers.distinct().filter { it !in pictures.value })
        if (queue.isNotEmpty() && reading.add(app)) Thread({ work(app) }, "myGlass cover").apply { isDaemon = true }.start()
    }

    /** Only these stay: the others go from the memory, and those that are still to be read are not. */
    @Synchronized
    fun keep(covers: Set<String>) {
        wanted = covers
        for (queue in waiting.values) queue.retainAll(covers)
        pictures.update { now -> now.filterKeys { it in covers } }
    }

    private fun work(app: String) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        val density = context.resources.displayMetrics.density
        while (true) {
            val address = synchronized(this) {
                val next = waiting[app]?.removeFirstOrNull()
                if (next == null) {
                    waiting.remove(app)
                    reading.remove(app)
                }
                next
            } ?: return
            val (bytes, late) = fetch(app, address)
            val picture = bytes?.let { runCatching { webPicture(it, ROW_PICTURE, density) }.getOrNull() }
            synchronized(this) {
                // After one that took too long the others of that answer would likely do the same: they are none.
                val skipped = if (late) waiting[app]?.toList().orEmpty().also { waiting[app]?.clear() } else emptyList()
                val shown = (listOf(address) + skipped).filter { it in wanted }
                if (shown.isNotEmpty()) pictures.update { now -> now + shown.associateWith { if (it == address) picture else null } }
            }
        }
    }

    /**
     * What the provider of [app] gives at [address], if it is its own, no larger than [COVER_BYTES]; and whether it took longer than
     * [COVER_TIME], when all that was open was closed to end it.
     */
    private fun fetch(app: String, address: String): Pair<ByteArray?, Boolean> {
        val uri = runCatching { Uri.parse(address) }.getOrNull() ?: return null to false
        val authority = uri.authority ?: return null to false
        if (!ownCover(uri.scheme, authority, app, ::owner)) return null to false
        val open = Open()
        val (time, type) = synchronized(this) { within[app] } ?: (COVER_TIME to "image/*")
        val alarm = alarms.schedule(Runnable { open.end() }, time, TimeUnit.MILLISECONDS)
        return try {
            val client = context.contentResolver.acquireUnstableContentProviderClient(authority)?.also { open.client = it }
            open.file = client?.openTypedAssetFile(uri, type, null, open.signal)
            open.stream = open.file?.createInputStream()
            if (open.late) null to true else open.stream?.readAtMost(COVER_BYTES) to open.late
        } catch (e: Exception) {
            if (!open.late) Log.w("myGlass", "A cover of a music app can't be read: ${e.javaClass.simpleName}")
            null to open.late
        } finally {
            alarm.cancel(false)
            open.close()
        }
    }

    /** Whose a provider is, as Android says: never what its name says. */
    private fun owner(authority: String): String? =
        runCatching { context.packageManager.resolveContentProvider(authority, PackageManager.ComponentInfoFlags.of(0))?.packageName }.getOrNull()

    /** What is open to read one cover, as soon as it is; closed by whoever is first, its time or who reads it. */
    private class Open {
        val signal = CancellationSignal()
        @Volatile var client: ContentProviderClient? = null
        @Volatile var file: AssetFileDescriptor? = null
        @Volatile var stream: InputStream? = null

        @Volatile var late = false
            private set

        /** Its time is over: what is open is closed, also under who is reading it, which then stops. */
        fun end() {
            late = true
            signal.cancel()
            close()
        }

        fun close() {
            runCatching { stream?.close() }
            runCatching { file?.close() }
            runCatching { client?.close() }
        }
    }
}

/** All of it, if it is no more than [most] bytes; else null, after reading only a little more than that. */
private fun InputStream.readAtMost(most: Int): ByteArray? {
    val all = ByteArrayOutputStream()
    val part = ByteArray(64 * 1024)
    while (true) {
        val read = read(part)
        if (read < 0) return all.toByteArray()
        all.write(part, 0, read)
        if (all.size() > most) return null
    }
}
