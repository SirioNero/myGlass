package io.github.sirionero.myglass.friend

import android.app.Activity
import android.os.Bundle
import android.util.Log
import java.security.MessageDigest

/**
 * An address that myCar found, opened: as the app of its service does, where myGlass names it, or as the browser, where it does
 * not, as Android sends an address of a site that no app has made its own only to the browser. Off until a check turns it on and
 * makes it the browser of the phone. It
 * writes in the log its host, the first piece of its path and its SHA-256, whether it was sent to the friend by name, and goes: the
 * words of a search, which may be in the address, are never in the log.
 */
class Opened : Activity() {
    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        val address = intent?.data
        val sum = MessageDigest.getInstance("SHA-256").digest(address.toString().toByteArray()).joinToString("") { "%02x".format(it) }
        val by = if (intent?.`package` == packageName) "by name" else "as a browser"
        Log.i("Friend", "The friend opens ${address?.host} ${address?.pathSegments?.firstOrNull()} $sum, $by")
        finish()
    }
}
