package io.github.sirionero.myglass.friend

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.support.v4.media.MediaBrowserCompat.MediaItem
import android.support.v4.media.MediaDescriptionCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.util.Log
import androidx.media.MediaBrowserServiceCompat

/**
 * What the friend may be opened to be [LIKE], when it is a music app that lets other apps look for something in it: one that finds
 * songs for any words, with their covers, and plays one when it is told. And one that
 */
private const val PLAYER = "player"

/** never plays what it is told to, */
private const val PLAYS_NOT = "player-stuck"

/** answers with a song of a class that nobody else knows, */
private const val PLAYS_ODD = "player-wrong"

/** dies while one of its covers is read, */
internal const val PLAYS_DYING = "player-dies"

/** has covers far larger than anybody reads, */
internal const val PLAYS_HUGE = "player-huge"

/** never answers what it is asked, */
private const val PLAYS_DEAF = "player-silent"

/** finds nothing, whatever the words, */
private const val PLAYS_NONE = "player-none"

/** finds more songs than a row has under it, */
private const val PLAYS_MANY = "player-many"

/**
 * gives three songs at once to who says that it can ask for the rest, as if it had looked only in some of its services, and the
 * others to who asks for all, a moment later, with one of the three again: as Xonos does for myGlass,
 */
private const val PLAYS_PARTS = "player-parts"

/** What myGlass says when it asks, and what the friend says of the songs that have more after them, as PLAYS_PARTS. */
private const val AGAIN = "io.github.sirionero.myglass.AGAIN"
private const val MORE = "io.github.sirionero.myglass.MORE"
private const val ALL = "io.github.sirionero.myglass.ALL"

/** How long PLAYS_PARTS takes to find the rest: a picture may be taken in the meantime. */
private const val REST_AFTER = 8_000L

/** or lets nobody in. */
private const val PLAYS_CLOSED = "player-refuses"

/** What the extra is called that keeps Android 17 from lending this app what the app that connects may do. */
private const val NO_CAPABILITIES = "android.service.media.extra.EXCLUDE_CAPABILITIES"

/**
 * The music app that the friend may be: a service of androidx.media, as the apps of music have. Who connects, who asks and what it
 * is told to play are written in the log, before anything else, and never the words it is asked for: the Preview counts the lines.
 * It plays nothing that is heard: it says that it plays.
 */
class Records : MediaBrowserServiceCompat() {
    private lateinit var session: MediaSessionCompat

    override fun onCreate() {
        super.onCreate()
        session = MediaSessionCompat(this, "Friend").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                    Log.i("Friend", "The player is told by ${currentControllerInfo.packageName}: play $mediaId")
                    if (playerIs != PLAYS_NOT) setPlaybackState(state(PlaybackStateCompat.STATE_PLAYING))
                }
            })
            setPlaybackState(state(PlaybackStateCompat.STATE_STOPPED))
            isActive = true
        }
        sessionToken = session.sessionToken
    }

    override fun onDestroy() {
        session.release()
        super.onDestroy()
    }

    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? {
        val without = rootHints?.containsKey(NO_CAPABILITIES) == true
        Log.i("Friend", "The player of $packageName is connected by $clientPackageName, without capabilities: $without")
        return if (playerIs == PLAYS_CLOSED) null else BrowserRoot("root", null)
    }

    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaItem>>) = result.sendResult(mutableListOf())

    override fun onSearch(query: String, extras: Bundle?, result: Result<MutableList<MediaItem>>) {
        val again = extras?.getBoolean(AGAIN) == true
        val all = extras?.getBoolean(ALL) == true
        Log.i("Friend", "The player is asked by ${currentBrowserInfo.packageName}: search, again: $again, all: $all")
        when (playerIs) {
            PLAYS_DEAF -> result.detach()
            PLAYS_ODD -> result.sendResult(mutableListOf(Odd(song("odd", "Scirocco strano", "Banda Zefiro", null))))
            PLAYS_NONE -> result.sendResult(mutableListOf())
            PLAYS_MANY -> result.sendResult((songs() + more()).toMutableList())
            PLAYS_PARTS -> when {
                all -> {
                    result.detach()
                    Handler(Looper.getMainLooper()).postDelayed({ result.sendResult((songs().drop(1).take(1) + more()).toMutableList()) }, REST_AFTER)
                }
                again -> result.sendResult(songs(more = true))
                else -> result.sendResult((songs() + more()).toMutableList())
            }
            else -> result.sendResult(songs())
        }
    }

    /**
     * Three songs, whatever the words: one with its cover, one with a cover of another app, and one with a cover from the network,
     * which nobody may read; and a record, which can't be played. Their names are no word that anything else on the phone has.
     */
    private fun songs(more: Boolean = false): MutableList<MediaItem> = mutableListOf(
        MediaItem(song("wind-1", "Maestrale lento", "Banda Zefiro · Venti di prova", Covers.of(this, 1), more), MediaItem.FLAG_PLAYABLE),
        MediaItem(song("wind-2", "Libeccio piano", "Banda Zefiro", Uri.parse("content://media/external/audio/albumart/1"), more), MediaItem.FLAG_PLAYABLE),
        MediaItem(song("wind-3", "Grecale fermo", null, Uri.parse("https://example.org/cover.png"), more), MediaItem.FLAG_PLAYABLE),
        MediaItem(song("record", "Venti di prova", "Banda Zefiro", Covers.of(this, 2)), MediaItem.FLAG_BROWSABLE),
    )

    /** Two songs more, after the record, without covers. */
    private fun more(): List<MediaItem> = listOf(
        MediaItem(song("wind-4", "Ostro caldo", "Banda Zefiro", null), MediaItem.FLAG_PLAYABLE),
        MediaItem(song("wind-5", "Levante chiaro", "Banda Zefiro", null), MediaItem.FLAG_PLAYABLE),
    )

    private fun song(id: String, title: String, about: String?, cover: Uri?, more: Boolean = false) =
        MediaDescriptionCompat.Builder().setMediaId(id).setTitle(title).setSubtitle(about).setIconUri(cover)
            .apply { if (more) setExtras(Bundle().apply { putBoolean(MORE, true) }) }.build()

    private fun state(state: Int) = PlaybackStateCompat.Builder()
        .setActions(PlaybackStateCompat.ACTION_PLAY_FROM_MEDIA_ID or PlaybackStateCompat.ACTION_PAUSE)
        .setState(state, 0, 1f)
        .build()
}

/** A song of a class that only the friend has: whoever reads it doesn't know what it is. */
private class Odd(description: MediaDescriptionCompat) : MediaItem(description, MediaItem.FLAG_PLAYABLE)

/** Its own search, which looks for the words that it is opened with (FriendActivity): there is none before it is a music app. */
private const val SEARCHES = "io.github.sirionero.myglass.friend.Searches"

private val Context.kept get() = getSharedPreferences("player", Context.MODE_PRIVATE)

/** What the friend was opened to be like, if that was a music app: it stays so also when its process dies. */
internal val Context.playerIs: String? get() = kept.getString(LIKE, null)

/**
 * Whether the friend is to be [like] a music app. Then its service is there for who looks for one, with its covers and its own
 * search; before that nobody finds any, and the other checks have their friend as it always was.
 */
internal fun Context.hasPlayer(like: String?): Boolean {
    if (like?.startsWith(PLAYER) != true) return false
    kept.edit().putString(LIKE, like).commit()
    for (part in listOf(Records::class.java.name, Covers::class.java.name, SEARCHES)) {
        packageManager.setComponentEnabledSetting(ComponentName(packageName, part), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
    }
    return true
}
