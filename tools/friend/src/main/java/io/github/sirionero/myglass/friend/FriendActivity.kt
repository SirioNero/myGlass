package io.github.sirionero.myglass.friend

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.TextView
import it.plancia.ha.PlanciaApp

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
                if (!letsIn) {
                    letIn()
                    // Trial: the two switches that Plancia has on a page of its own.
                    (application as PlanciaApp).house.apply {
                        setOn(true)
                        setMore(true)
                    }
                }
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
        // As an app of messages does each time that it is opened.
        if (new && opened == null && !hasHouse(intent.getStringExtra(LIKE)) && houseIs == null) publishChats(intent.getStringExtra(LIKE))
    }

    /** What it was opened for: by one of its shortcuts, or as the source of a thing that myGlass has found. */
    private val opened: String? get() = intent.getStringExtra(OPENS) ?: intent.getStringExtra("id")?.let { "In the house: $it" }

    private fun say() {
        says.text = opened ?: if (letsIn) "Friend" else "Let myGlass in"
    }
}

/** What one of its shortcuts opens it for, in the words that the screen has then. */
internal const val OPENS = "opens"

/** The app that it is to be like, in what it tells Android about its conversations; as a rule it is like many. */
internal const val LIKE = "like"
