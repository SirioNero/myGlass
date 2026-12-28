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

/**
 * How long a music app has to let myGlass in, and then to answer what it is asked. One may have to ask a server of its own first:
 * Xonos connects again to Music Assistant, which then looks in all of its services.
 */
private const val LETS_IN = 5_000L
private const val ANSWERS = 15_000L

/** How long a song has to begin to play, from the touch: the connection stays that long at the most. */
internal const val PLAYS = 8_000L

/**
 * What myGlass tells a music app with each search: that it knows how to ask for the rest. An app that answers before it has looked
 * in all its services may mark each of its songs with [MORE] (in the extras of what it says of them, the only thing read there),
 * and then it is asked once more, on the same connection, with [ALL]: for all that it finds, when all of its services have answered.
 */
private const val AGAIN = "io.github.sirionero.myglass.AGAIN"
private const val MORE = "io.github.sirionero.myglass.MORE"
private const val ALL = "io.github.sirionero.myglass.ALL"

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

/** How a connection ended, when nobody stopped it. */
private enum class Ended {
    /** With what it was for. */
    Done,

    /** With a no of the app: it lets nobody in, can't do what it is asked, or answers what can't be read; or it is another app now. */
    Refused,

    /**
     * With its time over, or with the app gone while it was asked, as when its process dies. That is no no: an app may be slow
     * once, as when its process begins cold, or when it asks a server of its own.
     */
    Late,
}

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

    /** How it went, or null when it was stopped. Called once, on its thread. */
    protected abstract fun ended(how: Ended?)

    private fun serve() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        Looper.prepare()
        val here = Handler(Looper.myLooper()!!)
        handler = here
        val service = app.service
        try {
            when {
                stopped -> end(null)
                // An app that has changed its signature since it was turned on is another one: it is not asked. Nor is one with
                // no service to ask.
                !context.packageManager.signs(app.signed) || service == null -> end(Ended.Refused)
                else -> {
                    val callback = object : MediaBrowserCompat.ConnectionCallback() {
                        override fun onConnected() {
                            val one = browser ?: return
                            if (!over) connected(one, here)
                        }

                        override fun onConnectionFailed() = end(Ended.Refused)

                        override fun onConnectionSuspended() = end(Ended.Late)
                    }
                    here.postDelayed({ if (browser?.isConnected != true) end(Ended.Late) }, LETS_IN)
                    here.postDelayed({ end(Ended.Late) }, within)
                    val hints = Bundle().apply { putBoolean(NO_CAPABILITIES, true) }
                    browser = MediaBrowserCompat(context, ComponentName(app.app, service), callback, hints).also { it.connect() }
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
        end(Ended.Refused)
    }

    /** Once: says how it went, lets the app go, and then the thread ends, as soon as what is still to do here is done. */
    protected fun end(how: Ended?) {
        if (over) return
        over = true
        runCatching { ended(how) }
        // Android lets the app go with a message to this Looper: it is sent before the Looper is told to stop.
        runCatching { browser?.disconnect() }
        Looper.myLooper()?.quitSafely()
    }
}

/**
 * A search in a music app, for [words], with [heard] told what it said: its songs, those that can be played, as text; that it
 * refused or can't look for anything; or that it has not answered in time. One whose songs say that it has looked only in some
 * of its services ([MORE]) has [heard] told those at once, as [Heard.Songs.more], and is asked on the same connection for all
 * the rest ([ALL]), which goes under them, for [ANSWERS] more at the most: whatever happens to that, those songs are its answer.
 * Of what it sends nothing else is read, and no picture that it sends whole is kept.
 */
private class Seek(context: Context, app: PlayerApp, private val words: String, private val heard: (Heard?) -> Unit) : Link(context, app, LETS_IN + ANSWERS + ANSWERS) {
    private var songs: List<Track>? = null

    override fun connected(browser: MediaBrowserCompat, handler: Handler) {
        val late = Runnable { end(Ended.Late) }
        handler.postDelayed(late, ANSWERS)
        browser.search(
            words, Bundle().apply { putBoolean(AGAIN, true) },
            object : MediaBrowserCompat.SearchCallback() {
                override fun onSearchResult(query: String, extras: Bundle?, items: List<MediaBrowserCompat.MediaItem>) {
                    val first = songsIn(items)
                    songs = first
                    if (items.none { it.isPlayable && more(it) }) return end(Ended.Done)
                    handler.removeCallbacks(late)
                    handler.postDelayed({ end(Ended.Done) }, ANSWERS)
                    heard(Heard.Songs(first, more = true))
                    browser.search(
                        words, Bundle().apply { putBoolean(ALL, true) },
                        object : MediaBrowserCompat.SearchCallback() {
                            override fun onSearchResult(query: String, extras: Bundle?, items: List<MediaBrowserCompat.MediaItem>) {
                                songs = first.withRest(songsIn(items))
                                end(Ended.Done)
                            }

                            override fun onError(query: String, extras: Bundle?) = end(Ended.Done)
                        },
                    )
                }

                override fun onError(query: String, extras: Bundle?) = end(Ended.Refused)
            },
        )
    }

    override fun ended(how: Ended?) = heard(
        when (how) {
            null -> null
            // Once it has given some songs, they are its answer: what goes wrong with the rest is no no.
            else -> songs?.let { Heard.Songs(it) } ?: if (how == Ended.Late) Heard.Late else Heard.Refused
        },
    )
}

/** The songs of an answer, those that can be played, as text: each once, and [SONGS] at the most. */
private fun songsIn(items: List<MediaBrowserCompat.MediaItem>): List<Track> =
    items.asSequence().filter { it.isPlayable }.mapNotNull(::track).distinctBy { it.id }.take(SONGS).toList()

/** Whether a song says that its app has looked only in some of its services: of its extras that yes alone is read. */
private fun more(item: MediaBrowserCompat.MediaItem): Boolean = runCatching { item.description.extras?.getBoolean(MORE) == true }.getOrDefault(false)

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
            if (state?.state == PlaybackState.STATE_PLAYING) end(Ended.Done)
        }

        override fun onSessionDestroyed() = end(Ended.Late)
    }

    override fun connected(browser: MediaBrowserCompat, handler: Handler) {
        val token = browser.sessionToken.token as? MediaSession.Token ?: return end(Ended.Refused)
        controller = MediaController(context, token).also {
            it.registerCallback(hears, handler)
            it.transportControls.playFromMediaId(id, null)
        }
    }

    override fun ended(how: Ended?) {
        runCatching { controller?.unregisterCallback(hears) }
        played(how?.let { it == Ended.Done })
    }
}

/**
 * The connections to the music apps that somebody asks something with a touch, each on a thread of its own: by the app for a search,
 * one for a song to play. Once one has ended nothing here holds it ([OnItsWay]).
 */
internal class PlayerLinks(private val context: Context) {
    private val seeking = OnItsWay<String, Link> { it.stop() }
    private val playing = OnItsWay<Unit, Link> { it.stop() }

    /**
     * Asks [app] for [words]; what it was asked before is let go. [heard] is told on the thread of the connection: twice for an app
     * that gives some songs first ([Heard.Songs.more]).
     */
    @Synchronized
    fun seek(app: PlayerApp, words: String, heard: (Heard?) -> Unit) {
        lateinit var link: Link
        link = Seek(context, app, words) { said ->
            if (said !is Heard.Songs || !said.more) seeking.ended(app.app, link)
            heard(said)
        }
        seeking.start(app.app, link)
        link.start()
    }

    /**
     * Has [app] play [id]; one that was still on its way to play something is let go. Once it plays, or its time is over, it goes:
     * [played] may hold the screen that asked for it, closed by then.
     */
    @Synchronized
    fun play(app: PlayerApp, id: String, played: (Boolean?) -> Unit) {
        lateinit var link: Link
        link = Play(context, app, id) { did ->
            playing.ended(Unit, link)
            played(did)
        }
        playing.start(Unit, link)
        link.start()
    }

    /** Nobody waits for what the apps were asked: they are let go. What is on its way to play goes on. */
    @Synchronized
    fun forget() = seeking.stopAll()

    /** Nobody waits for what [app] was asked: it is let go at once. What is on its way to play goes on. */
    @Synchronized
    fun forget(app: String) = seeking.stop(app)
}
