package io.github.sirionero.myglass.search

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Rect as AndroidRect
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.myGlass
import kotlinx.coroutines.delay

/** The search of one Home: what a touch does, what "Go" on the keyboard opens, and the menu that is open. */
@Stable
class Searching internal constructor(
    private val context: Context,
    internal val sources: Sources,
    private val open: (AppEntry, AndroidRect?) -> Unit,
    internal val addToHome: (AppEntry) -> Unit,
) {
    internal val search = context.search

    /** What is held, and where it is in the window. */
    internal class Held(val found: Found, val at: Rect)

    internal var held by mutableStateOf<Held?>(null)

    /** Whether the page that says where to look is open, in the place of the results. */
    var options by mutableStateOf(false)

    private var best: Found? = null
    private var hurry = false

    /**
     * Opens the best of what was found, as "Go" on the keyboard does. If nothing was found yet and something still may
     * be, it is opened when it comes: a moment later.
     */
    fun go() {
        val found = best
        if (found == null) hurry = true else run(found)
    }

    /** What "Go" opens now; null when nothing was found. */
    internal fun found(one: Found?) {
        best = one
        val now = hurry
        hurry = false
        if (one != null && now) run(one)
    }

    /** Another letter: what "Go" opens is not known yet. */
    internal fun forget() {
        best = null
        hurry = false
    }

    /** What touching a row does. [icon] is where the icon of an app is, for the app to open from there. */
    internal fun run(found: Found, icon: AndroidRect? = null) {
        when (found) {
            is Found.Sum -> copy(found.copied)
            is Found.App -> open(found.app, icon)
            is Found.Action -> context.myGlass.apps.start(found.shortcut)
            is Found.Page -> start(Intent(found.page.action))
            is Found.Call -> start(People.call(found.number))
            is Found.Human -> start(search.people.open(found.person))
            is Found.Document -> start(if (found.file.isApp) search.files.folder(found.file) else search.files.open(found.file))
            is Found.Download -> start(search.stores.open(found.app, search.stores.home(sources.choices.store)))
            is Found.Web -> search.web?.let { start(it.open(found.typed)) }
            is Found.InStore -> {
                if (found.store.asks == Asks.Empty) copy(found.typed)
                start(search.stores.search(found.typed, found.store))
            }
        }
    }

    /** Android itself shows what was copied. */
    private fun copy(text: String) {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
    }

    internal fun start(intent: Intent) {
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
            // Not what Android says of it, which has the words that were typed.
            Log.w("myGlass", "Nothing opens what was found: ${it.javaClass.simpleName}")
            Toast.makeText(context, R.string.find_no_app, Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * The search for a list of the apps. While the list is [active], open or opening, what the search needs is got ready;
 * after that the memory it takes is given back.
 */
@Composable
fun rememberSearching(apps: List<AppEntry>, active: Boolean, open: (AppEntry, AndroidRect?) -> Unit, addToHome: (AppEntry) -> Unit): Searching {
    val context = LocalContext.current
    val sources = rememberSources(active)
    val opens by rememberUpdatedState(open)
    val adds by rememberUpdatedState(addToHome)
    val searching = remember(context, sources) { Searching(context, sources, { app, icon -> opens(app, icon) }, { adds(it) }) }
    LaunchedEffect(searching, apps, active) {
        if (active) {
            // The list is still coming in: all the phone has is for that.
            delay(300)
            searching.search.warm()
        }
    }
    DisposableEffect(searching, active) { onDispose { if (active) searching.search.rest() } }
    return searching
}
