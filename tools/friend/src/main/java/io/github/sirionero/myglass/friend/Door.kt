package io.github.sirionero.myglass.friend

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import android.util.Log
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest

/**
 * The door of myCar, as the pact of myCar and the search of myGlass has it (docs/SOURCES.md): only where the friend is built as myCar
 * (the build type "car"). hello says four services: Spotify, whose app is the friend itself, SoundCloud and RaiPlay, which answer, and
 * Deezer, which only says the page of its results; allow keeps the yes, or takes it back; search answers by the words, as the checks
 * want it (WAYS), and stop stops it; the covers of the songs and the icons of two services are pictures that it draws. Only to the
 * myGlass that is signed as the friend is, as myCar answers only to the real one. Of what it is asked it writes in the log only how
 * long the words are and their SHA-256, never them.
 */
class Door : ContentProvider() {
    override fun onCreate() = true

    /** Its own, as the manifest has it for the package that it is built as. */
    private val authority get() = "${context?.packageName}.myglass"

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = context ?: return null
        trust(context)
        val kept = context.getSharedPreferences(KEPT, Context.MODE_PRIVATE)
        return when (method) {
            "hello" -> Bundle().apply {
                val state = kept.getString(STATE, "ask")
                Log.i("Friend", "The door is asked by $callingPackage: hello, and it is $state")
                putInt("version", 1)
                putString("state", state)
                putString("name", "myCar")
                if (state != "off") putParcelableArrayList("services", services())
            }
            "allow" -> {
                val state = if (extras?.getBoolean("on") == true) "ready" else "ask"
                kept.edit().putString(STATE, state).commit()
                Log.i("Friend", "The door is asked by $callingPackage: allow, and it is $state")
                Bundle().apply { putString("state", state) }
            }
            "search" -> search(kept.getString(STATE, "ask") == "ready", extras)
            "stop" -> {
                Log.i("Friend", "The door is asked by $callingPackage: stop")
                synchronized(LOCK) {
                    asked++
                    LOCK.notifyAll()
                }
                Bundle()
            }
            else -> null
        }
    }

    /** Only myGlass, signed as the friend is: anybody else is refused, and has nothing else. */
    private fun trust(context: Context) {
        val caller = callingPackage
        if (caller != MYGLASS || context.packageManager.checkSignatures(caller, context.packageName) != PackageManager.SIGNATURE_MATCH) {
            throw SecurityException("Only myGlass")
        }
    }

    private fun services(): ArrayList<Bundle> {
        val gone = offOnce.also { offOnce = false }
        val all = listOf(
            service("spotify", "Spotify", "music", 1, FRIEND),
            service("soundcloud", "SoundCloud", "music", 1, null),
            service("deezer", "Deezer", "music", 0, null),
            service("cinema:raiplay.it", "RaiPlay", "video", 1, null),
        )
        return all.filterNot { gone && it.getString("id") == "spotify" }.toCollection(ArrayList()).also {
            Log.i("Friend", "The door says ${it.size} services")
        }
    }

    private fun service(id: String, name: String, kind: String, answers: Int, app: String?) = Bundle().apply {
        putString("id", id)
        putString("name", name)
        putString("kind", kind)
        putString("icon", "content://$authority/icon/${Uri.encode(id)}")
        putInt("signed_in", 1)
        putInt("answers", answers)
        if (app != null) putString("app", app)
    }

    /**
     * A question to one of its services, as the pact has it: it waits, and a newer one, or a stop, stops it. What it answers the
     * words decide (WAYS); for other words five songs. Before the yes, off.
     */
    private fun search(ready: Boolean, extras: Bundle?): Bundle {
        val service = extras?.getString("service").orEmpty()
        val words = extras?.getString("words").orEmpty()
        val limit = (extras?.getInt("limit", 10) ?: 10).coerceIn(0, 10)
        val mine = synchronized(LOCK) {
            asked++
            LOCK.notifyAll()
            asked
        }
        Log.i("Friend", "The door is asked by $callingPackage: search in $service, ${words.length} letters, ${sha256(words)}")
        val way = WAYS[words.trim().lowercase()]
        val page = when {
            service == "spotify" -> "https://open.spotify.com/search/${Uri.encode(words)}"
            service == "soundcloud" -> "https://soundcloud.com/search?q=${Uri.encode(words)}"
            service == "deezer" -> "https://www.deezer.com/search/${Uri.encode(words)}"
            service == "cinema:raiplay.it" -> "https://www.raiplay.it/ricerca.html?q=${Uri.encode(words)}"
            else -> null
        }
        fun error(name: String, withPage: Boolean = true) = Bundle().apply {
            putString("error", name)
            if (withPage && page != null) putString("page", if (way == "elsewhere") "https://example.org/search" else page)
            Log.i("Friend", "The door says $name to $callingPackage")
        }
        if (!ready) return error("off", withPage = false)
        if (page == null || words.isBlank()) return error("unknown", withPage = false)
        // Waits so long, unless it is stopped meanwhile.
        fun waits(ms: Long): Boolean {
            val end = SystemClock.uptimeMillis() + ms
            synchronized(LOCK) {
                while (asked == mine) {
                    val left = end - SystemClock.uptimeMillis()
                    if (left <= 0) return true
                    LOCK.wait(left)
                }
            }
            return false
        }
        when (way) {
            "slow" -> if (!waits(13_000)) return error("stopped", withPage = false)
            "mute" -> if (!waits(60_000)) return error("stopped", withPage = false) else return error("no_answer")
            "dies" -> {
                Log.i("Friend", "The door dies while it is asked")
                Process.killProcess(Process.myPid())
            }
            "sign_in", "no_answer", "driving" -> return error(way)
            // As the door of myCar 0.8.5, which can't read the page of Spotify in Italian and says so after 2.4 s: here after 12, for
            // the pictures of the wait before it.
            "gives_up" -> return if (!waits(12_000)) error("stopped", withPage = false) else error("no_answer")
            "offline" -> return if (!waits(1_500)) error("stopped", withPage = false) else error("offline")
            "off" -> {
                offOnce = true
                return error("off", withPage = false)
            }
            "unknown" -> return error("unknown", withPage = false)
            else -> if (!waits(600)) return error("stopped", withPage = false)
        }
        val count = when (way) {
            "none" -> 0
            "ten" -> 10
            else -> 5
        }
        val results = ArrayList<Bundle>()
        for (at in 0 until count) {
            results += Bundle().apply {
                val title = when (way) {
                    "long" -> "${TITLES[at % TITLES.size]} ".repeat(20).take(200)
                    else -> TITLES[at % TITLES.size]
                }
                putString("title", title)
                putString("by", if (at % 2 == 0) "Banda Zefiro" else "Coro del Porto, Banda Zefiro")
                putLong("duration", 180_000L + at * 1_000L)
                // Covers for the first three, and one that is not at this door.
                if (at < 3) putString("art", "content://$authority/art/k$at")
                if (at == 3) putString("art", "content://io.github.sirionero.myglass.friend.covers/cover/1")
                val host = when (service) {
                    "spotify" -> "https://open.spotify.com/track/t$at"
                    "soundcloud" -> "https://soundcloud.com/banda-zefiro/t$at"
                    "cinema:raiplay.it" -> "https://www.raiplay.it/video/t$at.html"
                    else -> "https://www.deezer.com/track/$at"
                }
                // One of them at another host: no song.
                putString("open", if (way == "elsewhere" && at == 1) "https://example.org/track/t$at" else host)
                putString("kind", if (service.startsWith("cinema:")) "video" else "song")
            }
        }
        Log.i("Friend", "The door gives ${results.size} answers to $callingPackage")
        return Bundle().apply {
            putParcelableArrayList("results", ArrayList(results.take(limit)))
            if (page != null) putString("page", if (way == "elsewhere") "https://example.org/search" else page)
        }
    }

    override fun getType(uri: Uri): String? = when (uri.pathSegments.firstOrNull()) {
        "art" -> "image/jpeg"
        "icon" -> "image/png"
        else -> null
    }

    /**
     * A cover, a square of a colour of its own, or the icon of Spotify and SoundCloud; not of the others, as their sites may not give one.
     * That of SoundCloud is a disc with transparent edges, as the heart that Deezer gives of itself: so it has to lie on a tile.
     */
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val context = context ?: return null
        trust(context)
        val kind = uri.pathSegments.firstOrNull()
        val key = uri.pathSegments.getOrNull(1) ?: throw FileNotFoundException()
        Log.i("Friend", "The door gives the $kind $key to $callingPackage")
        val colour = when {
            kind == "icon" && key == "spotify" -> Color.rgb(30, 215, 96)
            kind == "icon" && key == "soundcloud" -> Color.rgb(255, 85, 0)
            kind == "art" -> listOf(Color.rgb(116, 72, 150), Color.rgb(46, 139, 120), Color.rgb(70, 90, 160))[key.removePrefix("k").toIntOrNull()?.mod(3) ?: 0]
            else -> throw FileNotFoundException("not yet")
        }
        val side = if (kind == "art") 192 else 256
        val picture = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        if (kind == "icon" && key == "soundcloud") {
            Canvas(picture).drawCircle(side / 2f, side / 2f, side * 0.36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colour })
        } else {
            Canvas(picture).drawColor(colour)
        }
        val file = File(context.cacheDir, "$kind-${key.hashCode()}")
        file.outputStream().use { picture.compress(if (kind == "art") Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, 90, it) }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    private companion object {
        const val MYGLASS = "io.github.sirionero.myglass"

        /** The friend as it is when it is no myCar: the app of its Spotify. */
        const val FRIEND = "io.github.sirionero.myglass.friend"

        /** Where the yes is kept: the checks of the Preview read it there, as root. */
        const val KEPT = "door"
        const val STATE = "state"

        /**
         * What the door answers, by the words: slow, mute, dying, at another host, with long titles, ten, none, each error, and no
         * answer after a while.
         */
        val WAYS = mapOf(
            "tramontana" to "slow", "scirocco" to "mute", "libeccio" to "dies", "grecale" to "elsewhere", "ponente" to "long",
            "levante" to "ten", "bonaccia" to "none", "accesso" to "sign_in", "senza rete" to "offline", "nessuna" to "no_answer",
            "in auto" to "driving", "spenta" to "off", "sconosciuta" to "unknown", "garbino" to "gives_up",
        )

        /** Its songs, which nobody has written: the words that are typed are never among them. */
        val TITLES = listOf("Vento di terra", "Ponte di luglio", "Isola di vetro", "Faro spento", "Onda lunga", "Porto vecchio", "Sale grosso", "Ultima corsa", "Notte chiara", "Molo nord")

        /** Each question, a number: a newer one, or a stop, ends one that waits. */
        val LOCK = Object()
        var asked = 0L

        /** The next hello does not say Spotify, once: as after it was turned off in myCar. */
        @Volatile var offOnce = false

        fun sha256(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
