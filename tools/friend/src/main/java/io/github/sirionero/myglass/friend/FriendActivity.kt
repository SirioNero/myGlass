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
        // As an app of messages does each time that it is opened.
        if (saved == null && intent.getStringExtra(OPENS) == null) publishChats()
        say(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        say(intent)
    }

    private fun say(intent: Intent) {
        says.text = intent.getStringExtra(OPENS) ?: "Friend"
    }
}

/** What one of its shortcuts opens it for, in the words that the screen has then. */
internal const val OPENS = "opens"
