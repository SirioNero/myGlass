package io.github.sirionero.myglass.playing

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import io.github.sirionero.myglass.glass.halved
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.home.shows
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.notices.Notices
import io.github.sirionero.myglass.ui.Keeps
import io.github.sirionero.myglass.widget.PartKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * What plays on the phone, for who shows it: one for the whole app, and the only one that asks Android, which says it to whom
 * the person lets read the notifications. None of those is read for this: see [Notices], which has Android bring them only for
 * the search.
 *
 * It listens as long as somebody looks at [now], and not a moment longer. What another app has made is read on a thread of its
 * own, with a guard around each thing: a title may be missing or endless, a picture enormous, and any of it may not be readable
 * at all. Nothing of it goes anywhere else, nor into the log; and an address that an app gives for a cover is never opened.
 */
class Players private constructor(private val context: Context) {
    private val sessions = context.getSystemService(MediaSessionManager::class.java)
    private val launcher = context.getSystemService(LauncherApps::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val said = MutableStateFlow<Playing?>(null)

    /**
     * What there is to show, or null until that is known for the first time. While nobody looks it stays as it was: who comes back
     * sees that until there is something else to say. Once no widget that shows it is on the Home, nor can be put back there, it
     * goes ([letGo]).
     */
    val now: StateFlow<Playing?> get() = said

    /** Whether Android tells it to myGlass. */
    val allowed: Boolean get() = Notices.of(context).allowed

    /** The page of Android where that is said was opened from here, since myGlass runs. */
    @Volatile var asked = false

    /** How many pixels a cover has on a side for each of those who show one. */
    private val sides = ConcurrentHashMap<Any, Int>()

    /** The one that was shown last: it stays, when it stops to play. */
    @Volatile private var last: MediaSession.Token? = null
    @Volatile private var watch: Watch? = null

    /** See [invents]. */
    @Volatile private var invented = false

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            said.subscriptionCount.map { it > 0 }.distinctUntilChanged().collect { looked ->
                watch?.end()
                watch = if (looked && !invented) Watch().also { it.begin() } else null
            }
        }
        // The widget may go while nobody looks, as when a hand can't put it back any more: the Home is no longer being changed.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            val app = context.myGlass
            combine(app.store.settings.map { it.home }.distinctUntilChanged(), app.undo.steps) { _, _ -> }.collect { letGo() }
        }
    }

    /**
     * What was said goes, title, artist and cover, where nobody looks at it and no widget on the Home shows it, nor can be put back
     * there with «Annulla» ([shows]): of no use to anybody any more. While the Home is out of sight it stays, or it would flash
     * when the Home is back. Not what was invented, nor what an app has said meanwhile.
     */
    private fun letGo() {
        val was = said.value ?: return
        if (said.subscriptionCount.value == 0 && !invented && !context.myGlass.undo.seen().shows(PartKind.Playing)) said.compareAndSet(was, null)
    }

    /** Debug builds only, for the pictures the CI takes: this is there as if it played, and Android isn't asked any more. */
    fun invents(what: Playing) {
        invented = true
        watch?.end()
        said.value = what
    }

    /** The cover is so large where [by] shows it, in pixels: it is made as large as the largest place that it has. */
    fun shows(by: Any, side: Int) {
        if (sides.put(by, side) != side) watch?.sized()
    }

    /** [by] doesn't show it any more. */
    fun leaves(by: Any) {
        sides.remove(by)
    }

    /** A finger has pushed this key: the app that is shown is asked for it, and what is shown changes when the app says so. */
    fun press(key: Key) {
        watch?.press(key)
    }

    /** All that is listened to as long as somebody looks. It is all done on its own thread. */
    private inner class Watch : MediaSessionManager.OnActiveSessionsChangedListener {
        private val thread = HandlerThread("playing").apply { start() }
        private val hand = Handler(thread.looper)
        private var those = emptyList<One>()

        /** From that moment on it says nothing, whatever is still on its way: another one may be listening already. */
        @Volatile private var over = false

        /** What there is to show when nothing plays. Android is asked for that when the apps that are there change, and not each time that one says something. */
        private var silence: Playing.Silence? = null
        private val again = Runnable { read(::tell) }

        fun begin() = here {
            try {
                val listener = Notices.of(context).listener
                sessions.addOnActiveSessionsChangedListener(this, listener, hand)
                onActiveSessionsChanged(sessions.getActiveSessions(listener))
            } catch (_: SecurityException) {
                said.value = Playing.Refused
            }
        }

        fun end() {
            over = true
            here {
                hand.removeCallbacks(again)
                read { sessions.removeOnActiveSessionsChangedListener(this) }
                those.forEach { it.end() }
                those = emptyList()
                thread.quitSafely()
                letGo()
            }
        }

        fun sized() = here {
            those.forEach { it.looked = false }
            tell()
        }

        fun press(key: Key) = here {
            val one = shown()
            if (one != null) one.press(key) else if (key == Key.Play && (said.value as? Playing.Silence)?.last != null) goOn()
        }

        private fun here(how: () -> Unit) {
            hand.post { read(how) }
        }

        override fun onActiveSessionsChanged(now: MutableList<MediaController>?) {
            read { follows(now.orEmpty()) }
        }

        /** The apps with something to play, in the order that Android has them in. */
        private fun follows(now: List<MediaController>) {
            if (over) return
            val before = those.associateBy { it.controller.sessionToken }
            those = now.mapNotNull { one -> before[one.sessionToken] ?: read { One(one, one.packageName) }?.apply { begin() } }
            before.values.filter { it !in those }.forEach { it.end() }
            silence = null
            tell()
        }

        private fun shown(): One? = those.toShow { it.controller.sessionToken == last }

        /** Says what there is to show now. If it looks as it did nobody hears of it. */
        private fun tell() {
            if (over) return
            hand.removeCallbacks(again)
            val one = shown()
            for (other in those) if (other !== one) other.forget()
            if (one == null) {
                said.value = quiet(allowed = those.isNotEmpty() || allowed) { silence ?: Playing.Silence(lastApp()).also { silence = it } }
                return
            }
            last = one.controller.sessionToken
            one.look()
            val since = SystemClock.uptimeMillis() - one.since
            val song = Playing.Song(one.app, one.title, one.artist, one.plays, one.keys, one.cover).awaiting(said.value, since)
            // Its own cover is waited for, and no longer than that.
            if (one.cover == null && song.which == Keys.All) hand.postDelayed(again, COVER_WAITS - since)
            said.value = song
        }

        /** An app that plays, or that did and is still there. */
        private inner class One(val controller: MediaController, val app: String) : MediaController.Callback(), Heard {
            override var title: String? = null
                private set
            override var artist: String? = null
                private set
            override var plays = false
                private set
            var keys: Set<Key> = emptySet()
                private set
            var cover: Cover? = null
                private set

            /** Whether [cover] is that of what it plays now. */
            var looked = false

            /** Since when it plays that. */
            var since = 0L
                private set

            /** What it plays, as it has just said it: with its pictures, so no longer than until somebody has looked. */
            private var given: MediaMetadata? = null

            fun begin() {
                read { controller.registerCallback(this, hand) }
                hears(read { controller.metadata })
                does(read { controller.playbackState })
            }

            fun end() {
                read { controller.unregisterCallback(this) }
                forget()
            }

            /** Nobody looks at its cover. */
            fun forget() {
                given = null
                cover = null
                looked = false
            }

            private fun hears(what: MediaMetadata?) {
                val named = read { firstTold({ what?.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) }, { what?.getText(MediaMetadata.METADATA_KEY_TITLE) }) }
                val by = read {
                    firstTold(
                        { what?.getText(MediaMetadata.METADATA_KEY_ARTIST) },
                        { what?.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) },
                        { what?.getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) },
                    )
                }
                if (named != title || by != artist || since == 0L) since = SystemClock.uptimeMillis()
                title = named
                artist = by
                given = what
                looked = false
            }

            private fun does(state: PlaybackState?) {
                plays = read { state?.isActive } ?: false
                keys = read { state?.actions }?.let { keys(it, plays) }.orEmpty()
            }

            fun look() {
                if (looked) return
                looked = true
                val from = given ?: read { controller.metadata }
                given = null
                val made = from?.let { read { square(it) } }
                // Many apps say again what they play, with the same picture, when something else of it changes.
                val before = (said.value as? Playing.Song)?.cover
                cover = when {
                    made == null -> null
                    before != null && before.picture.asAndroidBitmap().sameAs(made) -> before
                    else -> Cover(made.held(Keeps.Photos).asImageBitmap())
                }
            }

            fun press(key: Key) {
                if (key !in keys) return
                val controls = controller.transportControls
                when (key) {
                    Key.Before -> controls.skipToPrevious()
                    Key.Play -> if (plays) controls.pause() else controls.play()
                    Key.After -> controls.skipToNext()
                }
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                read {
                    hears(metadata)
                    tell()
                }
            }

            override fun onPlaybackStateChanged(state: PlaybackState?) {
                read {
                    does(state)
                    tell()
                }
            }

            override fun onSessionDestroyed() {
                read {
                    those = those - this
                    end()
                    tell()
                }
            }
        }
    }

    /** The picture of what plays, cut to a square and as small as it is shown. Only what is in there: an address may be of a site. */
    private fun square(of: MediaMetadata): Bitmap? {
        val art = ARTS.firstNotNullOfOrNull { of.getBitmap(it) } ?: return null
        val side = coverSide(art.width, art.height, sides.values.maxOrNull() ?: COVER_MOST)
        // One that is only in the memory of the screen can't be drawn from here.
        val soft = if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
        val short = minOf(soft.width, soft.height)
        val small = halved(soft, (side.toLong() * soft.width / short).toInt())
        val edge = minOf(small.width, small.height)
        val from = Rect((small.width - edge) / 2, (small.height - edge) / 2, (small.width + edge) / 2, (small.height + edge) / 2)
        val out = createBitmap(side, side)
        Canvas(out).drawBitmap(small, from, Rect(0, 0, side, side), Paint(Paint.FILTER_BITMAP_FLAG))
        out.prepareToDraw()
        return out
    }

    /** The app that would go on if the headphones were pushed now, if it is one that this phone has an icon for. Of one in another profile nothing is said. */
    private fun lastApp(): String? = read {
        sessions.mediaKeyEventSessionPackageName.takeIf { it.isNotEmpty() && launcher.getActivityList(it, Process.myUserHandle()).isNotEmpty() }
    }

    /** Has that one go on, as that key of the headphones does. It makes sound: only a finger asks for it. */
    private fun goOn() {
        val at = SystemClock.uptimeMillis()
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) audio.dispatchMediaKeyEvent(KeyEvent(at, at, action, KeyEvent.KEYCODE_MEDIA_PLAY, 0))
    }

    /** Whatever happens while something of another app is read or asked, it is only that thing that is missing. */
    private inline fun <T> read(how: () -> T?): T? = try {
        how()
    } catch (e: Throwable) {
        failed(e)
        null
    }

    /** Only the kind of an error is written: its words may be those of a title. */
    private fun failed(why: Throwable) {
        Log.w("myGlass", "Something of what plays can't be read: ${why.javaClass.simpleName}")
    }

    companion object {
        private val ARTS = listOf(MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        @Volatile private var only: Players? = null

        fun of(context: Context): Players = only ?: synchronized(this) { only ?: Players(context.applicationContext).also { only = it } }
    }
}
