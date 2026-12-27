package io.github.sirionero.myglass.search

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.support.v4.media.MediaBrowserCompat
import android.util.Log

/** How long a music app has to let myGlass in, and then to answer what it is asked. */
private const val LETS_IN = 2_000L
private const val ANSWERS = 3_000L

/** How long a song has to begin to play, from the touch: the connection stays that long at the most. */
internal const val PLAYS = 4_000L

/**
 * What Android 17 is told so that it doesn't lend the music app what myGlass may do while it is on the screen, as the place, the
 * microphone or the camera of who allowed them "while the app is in use". The name is hidden in Android: its text is written.
 * Where Android doesn't know it, it changes nothing.
 */
private const val NO_CAPABILITIES = "android.service.media.extra.EXCLUDE_CAPABILITIES"

/** An id or an address longer than this is none that anybody would give a song. */
private const val ID_LONGEST = 1_000

/** After so many errors in a row a connection gives up even letting the app go: its thread ends, and nothing else. */
private const val BREAKS = 8

/**
 * One connection to a music app, on a thread of its own with its own Looper: androidx.media reads there what the app answers, and
 * that may be anything, a list of something else or a class that nobody here knows, which it doesn't guard against. What goes
 * wrong ends this connection, and nothing else: never the Home. It ends when it has what it was for, or when its time is over
 * ([within], from when it starts), and then it lets the app go. Of what goes wrong the log has the kind alone.
 */
private abstract class Link(protected val context: Context, protected val app: PlayerApp, private val within: Long) {
    @Volatile private var handler: Handler? = null
    @Volatile private var stopped = false
    private var browser: MediaBrowserCompat? = null
    private var over = false

    fun start() = Thread({ serve() }, "myGlass music").apply { isDaemon = true }.start()

    /** Nobody waits for it any more: it ends, and says only that it was stopped. */
    fun stop() {
        stopped = true
        handler?.post { end(null) }
    }

    /** The app has let myGlass in. */
    protected abstract fun connected(browser: MediaBrowserCompat, handler: Handler)

    /** How it went: [ok], not, or null when it was stopped. Called once, on its thread. */
    protected abstract fun ended(ok: Boolean?)

    private fun serve() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        Looper.prepare()
        val here = Handler(Looper.myLooper()!!)
        handler = here
        try {
            when {
                stopped -> end(null)
                // An app that has changed its signature since it was turned on is another one: it is not asked.
                !context.packageManager.signs(app.signed) -> end(false)
                else -> {
                    val callback = object : MediaBrowserCompat.ConnectionCallback() {
                        override fun onConnected() {
                            val one = browser ?: return
                            if (!over) connected(one, here)
                        }

                        override fun onConnectionFailed() = end(false)

                        override fun onConnectionSuspended() = end(false)
                    }
                    here.postDelayed({ if (browser?.isConnected != true) end(false) }, LETS_IN)
                    here.postDelayed({ end(false) }, within)
                    val hints = Bundle().apply { putBoolean(NO_CAPABILITIES, true) }
                    browser = MediaBrowserCompat(context, ComponentName(app.app, app.service), callback, hints).also { it.connect() }
                }
            }
        } catch (e: Exception) {
            broke(e)
        }
        // What the app sends is read in here: a callback that throws leaves the loop, which goes on only to let the app go.
        var breaks = 0
        while (true) {
            try {
                Looper.loop()
                break
            } catch (e: Throwable) {
                if (++breaks >= BREAKS) break
                broke(e)
            }
        }
    }

    private fun broke(e: Throwable) {
        Log.w("myGlass", "A music app answers what can't be read: ${e.javaClass.simpleName}")
        end(false)
    }

    /** Once: says how it went, lets the app go, and then the thread ends, as soon as what is still to do here is done. */
    protected fun end(ok: Boolean?) {
        if (over) return
        over = true
        runCatching { ended(ok) }
        // Android lets the app go with a message to this Looper: it is sent before the Looper is told to stop.
        runCatching { browser?.disconnect() }
        Looper.myLooper()?.quitSafely()
    }
}

/**
 * A search in a music app, for [words], with [heard] told what it said: its songs, those that can be played, as text; or that it
 * refused, can't look for anything, or has not answered in time. Of what it sends nothing else is read, and no picture that it
 * sends whole is kept.
 */
private class Seek(context: Context, app: PlayerApp, private val words: String, private val heard: (Heard?) -> Unit) : Link(context, app, LETS_IN + ANSWERS) {
    private var songs: List<Track>? = null

    override fun connected(browser: MediaBrowserCompat, handler: Handler) {
        handler.postDelayed({ end(false) }, ANSWERS)
        browser.search(
            words, null,
            object : MediaBrowserCompat.SearchCallback() {
                override fun onSearchResult(query: String, extras: Bundle?, items: List<MediaBrowserCompat.MediaItem>) {
                    songs = items.asSequence().filter { it.isPlayable }.mapNotNull(::track).distinctBy { it.id }.take(SONGS).toList()
                    end(true)
                }

                override fun onError(query: String, extras: Bundle?) = end(false)
            },
        )
    }

    override fun ended(ok: Boolean?) = heard(if (ok == null) null else songs?.takeIf { ok }?.let { Heard.Songs(it) } ?: Heard.Refused)
}

/** What is shown of a song that an app gives: its id as it is, to play it; the rest as one line of text each. */
private fun track(item: MediaBrowserCompat.MediaItem): Track? {
    val id = item.mediaId?.takeIf { it.isNotEmpty() && it.length <= ID_LONGEST } ?: return null
    val about = item.description
    val title = told(about.title) ?: return null
    return Track(id, title, told(about.subtitle), about.iconUri?.toString()?.takeIf { it.length <= ID_LONGEST })
}

/**
 * A song played in a music app: a connection of its own, Android's MediaController from the token of the app's session, and [id]
 * played. Nothing is asked of the controller, which would go into the app and wait: it says by itself how it is. It stays until it
 * says that it plays, or for [PLAYS] at the most, whatever happens to the search meanwhile; [played] is told which.
 */
private class Play(context: Context, app: PlayerApp, private val id: String, private val played: (Boolean?) -> Unit) : Link(context, app, PLAYS) {
    private var controller: MediaController? = null
    private val hears = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            if (state?.state == PlaybackState.STATE_PLAYING) end(true)
        }

        override fun onSessionDestroyed() = end(false)
    }

    override fun connected(browser: MediaBrowserCompat, handler: Handler) {
        val token = browser.sessionToken.token as? MediaSession.Token ?: return end(false)
        controller = MediaController(context, token).also {
            it.registerCallback(hears, handler)
            it.transportControls.playFromMediaId(id, null)
        }
    }

    override fun ended(ok: Boolean?) {
        runCatching { controller?.unregisterCallback(hears) }
        played(ok)
    }
}

/** The connections to the music apps that somebody asks something with a touch, each on a thread of its own. */
internal class PlayerLinks(private val context: Context) {
    private val seeking = HashMap<String, Link>()
    private var playing: Link? = null

    /** Asks [app] for [words]; what it was asked before is let go. [heard] is told on the thread of the connection. */
    @Synchronized
    fun seek(app: PlayerApp, words: String, heard: (Heard?) -> Unit) {
        seeking.remove(app.app)?.stop()
        lateinit var link: Link
        link = Seek(context, app, words) { said ->
            synchronized(this) { if (seeking[app.app] === link) seeking.remove(app.app) }
            heard(said)
        }
        seeking[app.app] = link
        link.start()
    }

    /** Has [app] play [id]; one that was still on its way to play something is let go. */
    @Synchronized
    fun play(app: PlayerApp, id: String, played: (Boolean?) -> Unit) {
        playing?.stop()
        playing = Play(context, app, id, played).also { it.start() }
    }

    /** Nobody waits for what the apps were asked: they are let go. What is on its way to play goes on. */
    @Synchronized
    fun forget() {
        for (link in seeking.values) link.stop()
        seeking.clear()
    }
}
