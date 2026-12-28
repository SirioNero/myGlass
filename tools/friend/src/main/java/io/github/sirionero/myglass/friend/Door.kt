package io.github.sirionero.myglass.friend

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Bundle

/**
 * The door of myCar, as the pact of myCar and the search of myGlass has it: only where the friend is built as myCar (the build
 * type "car"), for the card that finds the apps of the family. hello says two services, and allow keeps the yes, or takes it back;
 * nothing else is answered, and only to the myGlass that is signed as the friend is, as myCar answers only to the real one.
 */
class Door : ContentProvider() {
    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = context ?: return null
        val caller = callingPackage
        if (caller != MYGLASS || context.packageManager.checkSignatures(caller, context.packageName) != PackageManager.SIGNATURE_MATCH) {
            throw SecurityException("Only myGlass")
        }
        val kept = context.getSharedPreferences(KEPT, Context.MODE_PRIVATE)
        return when (method) {
            "hello" -> Bundle().apply {
                val state = kept.getString(STATE, "ask")
                putInt("version", 1)
                putString("state", state)
                putString("name", "myCar")
                if (state != "off") putParcelableArrayList("services", arrayListOf(service("spotify", "Spotify", "music"), service("cinema:raiplay.it", "RaiPlay", "video")))
            }
            "allow" -> {
                val state = if (extras?.getBoolean("on") == true) "ready" else "ask"
                kept.edit().putString(STATE, state).commit()
                Bundle().apply { putString("state", state) }
            }
            else -> null
        }
    }

    private fun service(id: String, name: String, kind: String) = Bundle().apply {
        putString("id", id)
        putString("name", name)
        putString("kind", kind)
        putInt("signed_in", 1)
        putInt("answers", 0)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    private companion object {
        const val MYGLASS = "io.github.sirionero.myglass"

        /** Where the yes is kept: the checks of the Preview read it there, as root. */
        const val KEPT = "door"
        const val STATE = "state"
    }
}
