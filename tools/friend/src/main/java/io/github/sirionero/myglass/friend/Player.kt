package io.github.sirionero.myglass.friend

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent

/**
 * A song that nobody has ever played, with the two colours of its cover.
 *
 * @param ground what the cover is of, and @param disc what is on it
 */
private class Song(val title: String, val artist: String, val ground: Long, val disc: Long)

private val SONGS = listOf(
    Song("Il treno delle sei e dieci", "Orchestra del Molo", 0xFFE0582E, 0xFFFFD9A0),
    Song("Neve sul tetto rosso", "Orchestra del Molo", 0xFF2B5FB8, 0xFFBFE3FF),
)

/** What an app of music may say that it can do. */
private const val ALL = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
    PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS

/**
 * The friend plays something when a check says so: with a session of Android's own, as every app of music has one, and with silence
 * for its sound, for Android looks at who is heard to choose whom the keys of the headphones are for. With [PLAYS] it is told what:
 * a song; or what some app may do wrong, or badly.
 *
 * What it is asked for through its session, or by a key, is written in the log: the Preview reads it there. And it does it, as an
 * app of music would.
 */
class Player : Service() {
    private lateinit var session: MediaSession
    private var at = 0
    private var plays = false
    private var can = ALL

    /** How it says what it plays, for one that it can say in more than one way. */
    private var says: (Song) -> MediaMetadata = ::whole
    private val hand = Handler(Looper.getMainLooper())
    private var place = 0L

    /** Where the song is, four times a second: it is what many apps do, and nothing that anybody sees. */
    private val ticks = object : Runnable {
        override fun run() {
            place += 250
            state()
            hand.postDelayed(this, 250)
        }
    }

    private val sound by lazy {
        AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(RATE * 2)
            .build().apply {
                write(ShortArray(RATE), 0, RATE)
                setLoopPoints(0, RATE, -1)
            }
    }

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel("player", "Player", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val notice = Notification.Builder(this, "player").setSmallIcon(R.drawable.friend).setContentTitle("Something plays").build()
        startForeground(PLAYER, notice, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        session = MediaSession(this, "friend").apply {
            setCallback(asked)
            // For when it isn't there any more: a key of the headphones starts it again.
            setMediaButtonBroadcastReceiver(ComponentName(this@Player, PlayButton::class.java))
            isActive = true
        }
    }

    private val asked = object : MediaSession.Callback() {
        override fun onPlay() = does("play") { plays = true }
        override fun onPause() = does("pause") { plays = false }
        override fun onSkipToNext() = does("next") { at++ }
        override fun onSkipToPrevious() = does("previous") { at-- }
    }

    private fun does(what: String, how: () -> Unit) {
        Log.i("Friend", "The player is asked: $what")
        val before = at
        how()
        if (at != before) song()
        state()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val what = intent?.getStringExtra(PLAYS)
        hand.removeCallbacks(ticks)
        can = ALL
        says = ::whole
        plays = true
        when (what) {
            // It goes, and its session with it.
            "gone" -> {
                stopSelf()
                return START_NOT_STICKY
            }
            "next" -> at = 1
            "paused" -> plays = false
            // An address in the place of the picture, as many have it. It is of a site: nobody is to open it.
            "bare" -> says = { MediaMetadata.Builder(words(it)).putString(MediaMetadata.METADATA_KEY_ART_URI, "https://example.org/cover.png").build() }
            "nameless" -> says = { MediaMetadata.Builder().putLong(MediaMetadata.METADATA_KEY_DURATION, 200_000).build() }
            "untitled" -> says = { MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_ARTIST, it.artist).build() }
            "endless" -> says = { MediaMetadata.Builder(whole(it)).putString(MediaMetadata.METADATA_KEY_TITLE, "${it.title} ".repeat(400)).putString(MediaMetadata.METADATA_KEY_ARTIST, "${it.artist} ".repeat(500)).build() }
            "huge" -> says = { MediaMetadata.Builder(words(it)).putBitmap(MediaMetadata.METADATA_KEY_ART, cover(it, 4000, 3000)).build() }
            "unreadable" -> says = ::unreadable
            // It is what plays that it doesn't choose, as a radio.
            "radio" -> can = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE
            else -> at = 0
        }
        song()
        state()
        if (what == "ticks") hand.post(ticks)
        return START_NOT_STICKY
    }

    private fun song() = session.setMetadata(says(SONGS[at.mod(SONGS.size)]))

    private fun state() {
        session.setPlaybackState(
            PlaybackState.Builder().setActions(can)
                .setState(if (plays) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, place, if (plays) 1f else 0f).build(),
        )
        if (plays) sound.play() else sound.pause()
    }

    private fun words(of: Song) = MediaMetadata.Builder()
        .putString(MediaMetadata.METADATA_KEY_TITLE, of.title)
        .putString(MediaMetadata.METADATA_KEY_ARTIST, of.artist)
        .putString(MediaMetadata.METADATA_KEY_ALBUM, "Pontile")
        .putLong(MediaMetadata.METADATA_KEY_DURATION, 200_000)
        .build()

    private fun whole(of: Song) = MediaMetadata.Builder(words(of)).putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, cover(of, 640, 640)).build()

    private fun cover(of: Song, wide: Int, high: Int): Bitmap = Bitmap.createBitmap(wide, high, Bitmap.Config.ARGB_8888).apply {
        val canvas = Canvas(this)
        canvas.drawColor(of.ground.toInt())
        canvas.drawCircle(wide * 0.68f, high * 0.3f, high * 0.16f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = of.disc.toInt() })
    }

    /** A title and a cover of a class that only the friend has: whoever else reads them falls, if nothing holds it. Android has no way to put them there: it is asked to look away. */
    private fun unreadable(of: Song): MediaMetadata = MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_ARTIST, of.artist).build().also { all ->
        val inside = MediaMetadata::class.java.getDeclaredField("mBundle").apply { isAccessible = true }.get(all) as Bundle
        for (key in listOf(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_ART)) inside.putParcelable(key, OnlyHere())
    }

    override fun onDestroy() {
        hand.removeCallbacks(ticks)
        sound.release()
        session.release()
        super.onDestroy()
    }
}

/** A key of the headphones, for a player that isn't there any more: it goes on where it was. */
class PlayButton : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java) ?: return
        if (key.action != KeyEvent.ACTION_DOWN) return
        Log.i("Friend", "A key asks the player to go on: ${key.keyCode}")
        context.startForegroundService(Intent(context, Player::class.java).putExtra(PLAYS, "song"))
    }
}

/** What it is told to play. */
internal const val PLAYS = "plays"

private const val PLAYER = 40
private const val RATE = 8000
