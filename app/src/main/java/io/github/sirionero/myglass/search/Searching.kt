package io.github.sirionero.myglass.search

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.OnNewIntentProvider
import androidx.core.util.Consumer
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.home.COLS
import io.github.sirionero.myglass.home.activity
import io.github.sirionero.myglass.myGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** The search of one Home: what a touch does, what "Go" on the keyboard opens, and what came over the list. */
@Stable
class Searching internal constructor(private val context: Context, internal val sources: Sources, private val open: (AppEntry) -> Unit) {
    internal val search = context.search

    /** What is held, and where it is in the window. */
    internal class Held(val found: Found, val at: Rect)

    internal var held by mutableStateOf<Held?>(null)

    /** Whether the page that says where to look is open, over the list. */
    internal var options by mutableStateOf(false)

    private var best: Found? = null
    private var hurry = false

    /** The words that were typed, and whether the page that says where to look was open, when a page of Android came. */
    private var before: Pair<String, Boolean>? = null

    internal fun left(typed: String) {
        before = typed to options
    }

    internal fun stay() {
        before = null
    }

    /** The screen is back: if that was for a permission, so is the search, as it was left. */
    internal fun back(again: (typed: String, type: Boolean) -> Unit) {
        val (typed, page) = before ?: return
        before = null
        sources.look()
        again(typed, !page)
        options = page
    }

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

    /** Another letter, or none: what "Go" opens is not known yet. */
    internal fun forget() {
        best = null
        hurry = false
    }

    /** The apps that are opened more, a row of them: for whom opens the list to look for one. Until there are enough, none. */
    fun most(apps: List<AppEntry>): List<AppEntry> = search.most(COLS, apps).takeIf { it.size == COLS }.orEmpty()

    /** What touching a row does. */
    internal fun run(found: Found) {
        when (found) {
            is Found.Sum -> copy(found.copied)
            is Found.App -> open(found.app)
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
 * The search for a list of the apps, where [open] is what touching one of them does. While the list is [active], open or
 * on its way, what the search needs is got ready; after that the memory it takes is given back. [typed] is what is
 * written in the field; [again] opens the list once more with those words, to type others or not, for whom comes back
 * from the page where Android was asked for a permission.
 */
@Composable
fun rememberSearching(
    apps: List<AppEntry>,
    active: () -> Boolean,
    typed: () -> String,
    again: (typed: String, type: Boolean) -> Unit,
    open: (AppEntry) -> Unit,
): Searching {
    val context = LocalContext.current
    val sources = rememberSources(active)
    val list by rememberUpdatedState(apps)
    val words by rememberUpdatedState(typed)
    val opens by rememberUpdatedState(open)
    val reopens by rememberUpdatedState(again)
    val searching = remember(context, sources) { Searching(context, sources) { opens(it) } }
    LaunchedEffect(searching) {
        snapshotFlow { list.takeIf { active() } }.collectLatest { now ->
            if (now != null) {
                // The list is still coming in: all the phone has is for that.
                delay(300)
                sources.look()
                searching.search.warm()
            } else {
                searching.options = false
                searching.held = null
                searching.search.rest()
            }
        }
    }
    DisposableEffect(searching) {
        sources.leaving = { searching.left(words()) }
        // The Home button from there is for the Home.
        val home = Consumer<Intent> { searching.stay() }
        val activity = context.activity() as? OnNewIntentProvider
        activity?.addOnNewIntentListener(home)
        onDispose { activity?.removeOnNewIntentListener(home) }
    }
    LifecycleResumeEffect(searching) {
        searching.back { typed, type -> reopens(typed, type) }
        onPauseOrDispose { }
    }
    return searching
}
