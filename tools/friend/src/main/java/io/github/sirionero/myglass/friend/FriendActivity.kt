package io.github.sirionero.myglass.friend

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView

/**
 * The friend is an app that only the emulators of the Preview have. It gives the search of myGlass what the apps of other
 * people give it: what they do well, and what they may do wrong. The Preview compiles it, and signs it with the same key
 * as the myGlass that it tries, one that is thrown away after.
 *
 * On its only screen there is written what it was opened for.
 */
class FriendActivity : Activity() {
    private lateinit var says: TextView

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        says = TextView(this).apply {
            textSize = 24f
            gravity = Gravity.CENTER
        }
        setContentView(says)
        take(intent, new = saved == null)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        take(intent, new = true)
    }

    private fun take(intent: Intent, new: Boolean) {
        val what = intent.getStringExtra(OPENS)
        // As an app of messages does each time that it is opened.
        if (new && what == null) publishChats(intent.getStringExtra(LIKE))
        if (new && intent.getStringExtra("writes") == "trial") writeTrial()
        says.text = what ?: "Friend"
    }
}

/** What one of its shortcuts opens it for, in the words that the screen has then. */
internal const val OPENS = "opens"

/** The app that it is to be like, in what it tells Android about its conversations; as a rule it is like many. */
internal const val LIKE = "like"
