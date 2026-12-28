package io.github.sirionero.myglass.search

import android.content.ContentProviderClient
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** All that is read of the list of a source, and of what it answers to a call: whatever else is in there stays there. */
private val COLUMNS = listOf(
    "id", "title", "place", "words", "kind", "state", "number", "unit", "value", "verb", "opens", "at",
    "room", "room_id", "room_opens", "level", "detail", "since", "lat", "lon", "updated",
)
private val KEYS = listOf(
    "version", "state", "what", "count", "stamp", "where", "result", "number", "unit", "value", "verb", "level", "detail", "at",
    "notes", "ids", "titles", "longest", "undo",
)

/** After so many seconds with nothing to do a thread is given back. */
private const val IDLE = 30L

/** What an action says, without having been asked, while another one is still out there. */
private val BUSY: Map<String, Any?> = mapOf("result" to Outcome.Busy.code)

internal object Clock : Time {
    override val now get() = SystemClock.elapsedRealtime()
    override val day get() = System.currentTimeMillis()
    override suspend fun pause(long: Long) = delay(long)
}

/** Whether Android says that this app is there, signed as it has to be. */
internal fun PackageManager.signs(app: Signed): Boolean = hasSigningCertificate(app.app, app.by.hexToByteArray(), PackageManager.CERT_INPUT_SHA256)

/**
 * The source that the [app] has under this [authority], asked as docs/SOURCES.md says. A call to another app can't be taken
 * back, and may never end: it holds the thread that made it, and nothing else of myGlass. There are two of them, one to read
 * and one for the actions. On the first a call waits for the one before it; on the other one never does: while an action is
 * still out there, also one asked before the house was turned off and on again, the next is [busy] and is not asked at all.
 *
 * What comes back is read there and then, by the names that are known, and handed on as plain numbers and texts; what goes
 * wrong is thrown, and only the kind of it is written in the log. When the authority is not of that app any more, or of none,
 * it is not asked at all, and who looks for the apps hears that it is [gone].
 */
internal class SourceDoor(private val context: Context, private val app: Signed, private val authority: String, private val gone: () -> Unit) : Door {
    private val reads = thread("house reads")
    private val acts = thread("house acts")
    private val acting = OneCall()
    private val list = Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(authority).appendPath("things").build()

    override val busy get() = acting.busy

    override suspend fun hello() = ask(reads) { it.call("hello", null, Bundle().apply { putInt("version", PACT) })?.known() }

    override suspend fun things() = ask(reads) { source -> source.query(list, null, null, null, null)?.use { Things(thingsOf(it.rows())) } }

    override suspend fun refresh() = ask(reads) { it.call("refresh", null, null)?.known() }

    override suspend fun act(id: String, verb: Verb, level: Int?) = run("act", id, verb, level)

    override suspend fun lights(room: String, verb: Verb, level: Int?) = run("lights", room, verb, level)

    override suspend fun lists() = ask(reads) { it.call("lists", null, null)?.known() }

    // A note goes as an action does, one at a time: while one of either is out there, the next is busy and does not go.
    override suspend fun note(list: String, title: String, text: String) = acting.make(BUSY) {
        ask(acts) { source ->
            source.call("note", list, Bundle().apply {
                putString("title", title)
                putString("text", text)
            })?.known()
        }
    }

    override suspend fun unnote(undo: String) = acting.make(BUSY) { ask(acts) { it.call("unnote", undo, null)?.known() } }

    private suspend fun run(method: String, id: String, verb: Verb, level: Int?) = acting.make(BUSY) {
        ask(acts) { source ->
            source.call(method, id, Bundle().apply {
                putString("verb", verb.code)
                if (level != null) putInt("level", level)
            })?.known()
        }
    }

    private suspend fun <T> ask(on: CoroutineDispatcher, what: (ContentProviderClient) -> T?): T? = withContext(on) {
        try {
            // Not even its process is started for an app that it is not any more; and once it is there, it is looked at again.
            if (!still()) return@withContext null.also { gone() }
            // An unstable one: if the process of the other app dies meanwhile, this one does not die with it.
            val source = context.contentResolver.acquireUnstableContentProviderClient(authority)
            source.use { if (it != null && still()) what(it) else null.also { gone() } }
        } catch (e: Exception) {
            Log.w("myGlass", "The house was asked in vain: ${e.javaClass.simpleName}")
            throw e
        }
    }

    /** It was so when the app was looked for: by now another one may have come in its place. */
    private fun still(): Boolean =
        context.packageManager.resolveContentProvider(authority, PackageManager.ComponentInfoFlags.of(0))?.packageName == app.app && context.packageManager.signs(app)
}

private fun thread(name: String): CoroutineDispatcher =
    ThreadPoolExecutor(1, 1, IDLE, TimeUnit.SECONDS, LinkedBlockingQueue()) { work -> Thread(work, name).apply { isDaemon = true } }
        .apply { allowCoreThreadTimeOut(true) }
        .asCoroutineDispatcher()

/** The rows of a list, each asked for what is in a column. One that can't be read, as when it is too large for Android to hand over, has nothing in any. */
private fun Cursor.rows(): Sequence<(String) -> Any?> = sequence {
    val there = COLUMNS.associateWith(::getColumnIndex).filterValues { it >= 0 }
    while (moveToNext()) {
        val row = try {
            there.mapValues { cell(it.value) }
        } catch (_: RuntimeException) {
            emptyMap()
        }
        yield(row::get)
    }
}

private fun Cursor.cell(at: Int): Any? = when (getType(at)) {
    Cursor.FIELD_TYPE_INTEGER -> getLong(at)
    Cursor.FIELD_TYPE_FLOAT -> getDouble(at)
    Cursor.FIELD_TYPE_STRING -> getString(at)
    else -> null
}

/** Whatever type it has: what is of the wrong one is worth nothing to who reads it. */
@Suppress("DEPRECATION")
private fun Bundle.known(): Map<String, Any?> = KEYS.associateWith { get(it) }
