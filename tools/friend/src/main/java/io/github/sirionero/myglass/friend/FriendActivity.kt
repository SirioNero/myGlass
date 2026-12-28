package io.github.sirionero.myglass.friend

import android.app.Activity
import android.app.SearchManager
import android.content.Intent
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.util.Log
import android.view.Gravity
import android.widget.TextView
import java.security.MessageDigest

/**
 * The friend is an app that only the emulators of the Preview have. It gives the search of myGlass what the apps of other
 * people give it: what they do well, and what they may do wrong. The Preview compiles it, and signs it with the same key
 * as the myGlass that it tries, one that is thrown away after.
 *
 * On its only screen there is written what it was opened for. When it has a house and has not let myGlass in yet, that is
 * where somebody does so, with a touch.
 */
class FriendActivity : Activity() {
    private lateinit var says: TextView

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        says = TextView(this).apply {
            textSize = 24f
            gravity = Gravity.CENTER
            setOnClickListener {
                if (!letsIn) letIn()
                say()
            }
        }
        setContentView(says)
        take(intent, new = saved == null)
    }

    override fun onResume() {
        super.onResume()
        say()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        take(intent, new = true)
    }

    private fun take(intent: Intent, new: Boolean) {
        // A note that it is asked to make: how long it is and its SHA-256 are in the log, so that a check knows that it is what was
        // typed, and never what it says.
        if (new && intent.action == NOTE) intent.getStringExtra(Intent.EXTRA_TEXT).let { text ->
            Log.i("Friend", "The friend is given a note of ${text?.length ?: 0} letters: ${text?.let(::sha256)}")
        }
        // A timer or an alarm, as a clock: what it was given, which is to be only numbers, and the names of all of it.
        if (new) clock(intent)?.let { Log.i("Friend", "The friend is given $it") }
        // As an app of messages does each time that it is opened.
        val like = intent.getStringExtra(LIKE)
        if (new && opened == null && !hasHouse(like) && !hasPlayer(like) && houseIs == null) publishChats(like)
    }

    /**
     * What it was opened for: by one of its shortcuts, as the source of a thing or a room that myGlass has found, as the map
     * of the phone, on a place, as its calendar, on an event, from when to when, or on a new event, with all that it was given
     * for it, or as a music app, to look for some words, or to play at once what it finds for them, of any kind; or as a clock.
     */
    private val opened: String?
        get() = intent.getStringExtra(OPENS) ?: intent.getStringExtra("id")?.let { "In the house: $it" } ?: intent.getStringExtra("room")?.let { "In the room: $it" }
            ?: intent.takeIf { it.action == NOTE }?.let { "A note of ${it.getStringExtra(Intent.EXTRA_TEXT)?.length ?: 0} letters" }
            ?: intent.data?.takeIf { it.scheme == "geo" }?.let { "A place: $it" }
            ?: intent.takeIf { it.action == MediaStore.INTENT_ACTION_MEDIA_SEARCH }?.let { "Searched: ${it.getStringExtra(SearchManager.QUERY)}" }
            ?: intent.takeIf { it.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH }
                ?.let { "Plays at once: ${it.getStringExtra(SearchManager.QUERY)}, ${it.getStringExtra(MediaStore.EXTRA_MEDIA_FOCUS)}" }
            ?: intent.takeIf { it.action == Intent.ACTION_INSERT }?.let(::newEvent)
            ?: clock(intent)
            ?: intent.data?.takeIf { it.authority == CalendarContract.AUTHORITY }
                ?.let { "An event: $it from ${intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0)} to ${intent.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, 0)}" }

    /** What a new event was given: its title, from when to when, whether it is all day, how it repeats, and the names of all of it. */
    private fun newEvent(given: Intent): String {
        val all = given.extras?.keySet().orEmpty().sorted()
        return "A new event: ${given.getStringExtra(CalendarContract.Events.TITLE)}" +
            " from ${given.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0)} to ${given.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, 0)}," +
            " all day ${given.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, false)}, ${given.getStringExtra(CalendarContract.Events.RRULE) ?: "once"};" +
            " ${given.type}; ${all.joinToString(" ")}"
    }

    /**
     * What a clock was given: a timer of so many seconds, or an alarm at an hour, whether it is to be set without showing it, and the
     * names of all of it, so that a check sees that nothing else came. Null where it was not opened as a clock.
     */
    private fun clock(given: Intent): String? {
        val all = given.extras?.keySet().orEmpty().sorted().joinToString(" ")
        val quiet = given.getBooleanExtra(AlarmClock.EXTRA_SKIP_UI, false)
        return when (given.action) {
            AlarmClock.ACTION_SET_TIMER -> "A timer of ${given.getIntExtra(AlarmClock.EXTRA_LENGTH, -1)} seconds, skip ui $quiet; $all"
            AlarmClock.ACTION_SET_ALARM -> "An alarm at ${given.getIntExtra(AlarmClock.EXTRA_HOUR, -1)}:${given.getIntExtra(AlarmClock.EXTRA_MINUTES, -1)}, skip ui $quiet; $all"
            else -> null
        }
    }

    private fun say() {
        says.text = opened ?: if (letsIn) "Friend" else "Let myGlass in"
    }
}

/** What Android 14 calls asking an app for a new note. */
private const val NOTE = "android.intent.action.CREATE_NOTE"

private fun sha256(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

/** What one of its shortcuts opens it for, in the words that the screen has then. */
internal const val OPENS = "opens"

/** The app that it is to be like, in what it tells Android about its conversations; as a rule it is like many. */
internal const val LIKE = "like"
