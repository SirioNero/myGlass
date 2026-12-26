package io.github.sirionero.myglass.search

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R

/** Who has to allow that the search looks in a place, and how that is asked. */
internal sealed interface Asking {
    data object Nobody : Asking

    /** Android, with its window for a [permission]. */
    class Window(val permission: String) : Asking

    /** Android, on the page of its settings that [action] opens for this app. */
    class Page(val action: String) : Asking

    /** Another app, which has the things of a house, and where the person says whether myGlass may look: who that is, [Keeper] knows. */
    data object App : Asking
}

/** What there is to know of a source: how it is asked for, what it keeps, and whether it is [allowed]. They are all in [Search.source]. */
internal class Source(val asking: Asking = Asking.Nobody, val memory: Memory? = null, val allowed: () -> Boolean = { true })

/** Where the search looks: where the user wants, and where it is allowed. That is asked only when a source is turned on. */
@Stable
class Sources internal constructor(private val context: Context, private val search: Search, wanted: State<Choices>, house: State<HouseLine>) {
    val choices: Choices by wanted

    /** How it is with the house, which depends on another app too. */
    internal val house: HouseLine by house
    private var allowed by mutableStateOf(allowedNow())
    internal var ask: (permission: String) -> Unit = {}

    /** A page of Android, or another app, opens over the search, for a permission. */
    internal var leaving: () -> Unit = {}

    /** Whether who turns something on is still where that was. */
    internal var here: () -> Boolean = { false }
    private var asked = 0L

    val on: Set<Group> by derivedStateOf { Group.entries.filterTo(LinkedHashSet()) { it in choices && allows(it) } }

    private fun allowedNow(): Set<Group> = Group.entries.filterTo(HashSet()) { search.source(it).allowed() }

    /** Of the house another app says so, and at any time. */
    private fun allows(group: Group): Boolean = if (group == Group.House) house.looks else group in allowed

    /** Whether it was turned on here, but nobody has allowed it. */
    fun refused(group: Group): Boolean = choices.groups[group.name] == true && !allows(group)

    /** What there is to say of who still has to allow it, and is asked when it is turned on; null when nobody has to. */
    fun asks(group: Group): String? = if (allows(group)) null else when (search.source(group).asking) {
        Asking.Nobody -> null
        is Asking.Window -> context.getString(R.string.find_allow_window)
        is Asking.Page -> context.getString(R.string.find_allow_page)
        Asking.App -> context.getString(R.string.find_allow_app, search.keeper.label)
    }

    /** Whether the results may still offer to look there too. */
    fun offers(group: Group): Boolean = group !in on && group.name !in choices.quiet && (group != Group.House || house.turns)

    fun turn(group: Group, on: Boolean) {
        if (search.source(group).asking == Asking.App) return turnHouse(on)
        search.choices.change { it.with(group, on) }
        look()
        if (!on || group in allowed) return
        when (val asking = search.source(group).asking) {
            Asking.Nobody, Asking.App -> {}
            is Asking.Window -> {
                asked = SystemClock.uptimeMillis()
                ask(asking.permission)
            }
            is Asking.Page -> page(asking.action)
        }
    }

    /** Its app answers in a moment: by then the person may be somewhere else, and nothing is to come up over that. */
    private fun turnHouse(on: Boolean) = search.keeper.turn(on) {
        if (here()) search.keeper.app()?.let { app -> runCatching { context.startActivity(app) }.onSuccess { leaving() } }
    }

    fun quiet(group: Group) = search.choices.change { it.copy(quiet = it.quiet + group.name) }

    /** Android may have been told something else while its own pages were open, and other apps may be here. */
    internal fun look() {
        allowed = allowedNow()
        search.keeper.look()
    }

    /** After it was refused twice Android says no by itself, at once: what is left is its page for this app. */
    internal fun answered(yes: Boolean) {
        look()
        if (!yes && SystemClock.uptimeMillis() - asked < 500) page(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
    }

    private fun page(action: String) {
        val app = Uri.fromParts("package", context.packageName, null)
        runCatching { context.startActivity(Intent(action, app).alone()) }.onSuccess { leaving() }
    }
}

/** What Android allows is looked at again each time the screen is back, while this is [active]. */
@Composable
fun rememberSources(active: () -> Boolean = { true }): Sources {
    val context = LocalContext.current
    val search = context.search
    val choices = search.choices.now.collectAsStateWithLifecycle()
    val house = search.keeper.line.collectAsStateWithLifecycle()
    val sources = remember(context, choices, house) { Sources(context, search, choices, house) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { sources.answered(it) }
    SideEffect { sources.ask = { ask.launch(it) } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val there by rememberUpdatedState(active)
    DisposableEffect(sources, lifecycle) {
        sources.here = { there() && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        onDispose { sources.here = { false } }
    }
    LifecycleResumeEffect(sources) {
        if (active()) sources.look()
        // From the app that has the house, too: wherever in the Home that is, it is known at the next search.
        search.keeper.back()
        onPauseOrDispose { }
    }
    return sources
}
