package io.github.sirionero.myglass.search

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R

/**
 * Who has to allow that the search looks in a place, and how that is asked. What is [guarded] Android may refuse without asking
 * anybody, to an app that has come from a file and not from a store, until its page for that app is told otherwise.
 */
internal sealed interface Asking {
    val guarded: Boolean get() = false

    data object Nobody : Asking

    /** Android, with its window for a [permission]. */
    class Window(val permission: String, override val guarded: Boolean = false) : Asking

    /** Android, on the page of its settings that [action] opens for this app. */
    class Page(val action: String) : Asking

    /** Android, on the page where the [listener] of this app is given the notifications. */
    class Access(val listener: ComponentName) : Asking {
        override val guarded get() = true
    }
}

/** What there is to know of a source: how it is asked for, what it keeps, and whether it is [allowed]. They are all in [Search.source]. */
internal class Source(val asking: Asking = Asking.Nobody, val memory: Memory? = null, val allowed: () -> Boolean = { true })

/** Where the search looks: where the user wants, and where it is allowed. That is asked only when a source is turned on. */
@Stable
class Sources internal constructor(private val context: Context, private val search: Search, wanted: State<Choices>) {
    val choices: Choices by wanted
    private var allowed by mutableStateOf(allowedNow())
    internal var ask: (permission: String) -> Unit = {}

    /** A page of Android opens over the search, for a permission. */
    internal var leaving: () -> Unit = {}
    private var asked = 0L

    /** What is being asked for now, and has no answer yet. */
    private var waits by mutableStateOf<Group?>(null)

    val on: Set<Group> by derivedStateOf { Group.entries.filterTo(LinkedHashSet()) { it in choices && it in allowed } }

    private fun allowedNow(): Set<Group> = Group.entries.filterTo(HashSet()) { search.source(it).allowed() }

    /** Whether it was turned on here, but nobody has allowed it. As long as the question is on the screen that is not known. */
    fun refused(group: Group): Boolean = choices.groups[group.name] == true && group !in allowed && group != waits

    /**
     * Whether that may be for a reason that asking again does not change. Android doesn't say which one it was: whoever wants it is
     * told what can be done, on the page that says where to look.
     */
    fun stuck(group: Group): Boolean = refused(group) && search.source(group).asking.guarded

    /** What there is to say of the permission that it still needs from Android, asked when it is turned on; null when it needs none. */
    fun asks(group: Group): Int? = if (group in allowed) null else when (search.source(group).asking) {
        Asking.Nobody -> null
        // Android asks for all that has to do with them: to send some too, which is not in the manifest.
        is Asking.Window -> if (group == Group.Sms) R.string.find_allow_sms else R.string.find_allow_window
        is Asking.Page -> R.string.find_allow_page
        // That page has a list of all that whoever has them could do.
        is Asking.Access -> R.string.find_allow_notices
    }

    /** Whether the results may still offer to look there too. */
    fun offers(group: Group): Boolean = group !in on && group.name !in choices.quiet

    fun turn(group: Group, on: Boolean) {
        search.choices.change { it.with(group, on) }
        look()
        if (!on || group in allowed) return
        waits = group
        val asks = when (val asking = search.source(group).asking) {
            Asking.Nobody -> false
            is Asking.Window -> {
                asked = SystemClock.uptimeMillis()
                ask(asking.permission)
                true
            }
            is Asking.Page -> page(asking.action)
            is Asking.Access -> access(asking.listener)
        }
        if (!asks) waits = null
    }

    fun quiet(group: Group) = search.choices.change { it.copy(quiet = it.quiet + group.name) }

    /** Android may have been told something else while its own pages were open. */
    internal fun look() {
        allowed = allowedNow()
        waits = null
    }

    /** After it was refused twice Android says no by itself, at once: what is left is its page for this app. */
    internal fun answered(yes: Boolean) {
        look()
        if (!yes && SystemClock.uptimeMillis() - asked < 500) details()
    }

    /** Android's own page for myGlass, where what it guards can be allowed. */
    fun details() {
        page(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
    }

    private fun page(action: String): Boolean = opens(Intent(action, Uri.fromParts("package", context.packageName, null)))

    private fun access(listener: ComponentName): Boolean {
        val one = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString())
        // Or the one with all the apps that may have them.
        return opens(one) || opens(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun opens(page: Intent): Boolean = runCatching { context.startActivity(page.alone()) }.onSuccess { leaving() }.isSuccess
}

/** What Android allows is looked at again each time the screen is back, while this is [active]. */
@Composable
fun rememberSources(active: () -> Boolean = { true }): Sources {
    val context = LocalContext.current
    val search = context.search
    val choices = search.choices.now.collectAsStateWithLifecycle()
    val sources = remember(context, choices) { Sources(context, search, choices) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { sources.answered(it) }
    SideEffect { sources.ask = { ask.launch(it) } }
    LifecycleResumeEffect(sources) {
        if (active()) sources.look()
        onPauseOrDispose { }
    }
    // The notifications may be taken back without closing myGlass, whatever is in front.
    val lost by search.notices.lost.collectAsStateWithLifecycle()
    LaunchedEffect(lost) { if (lost > 0) sources.look() }
    return sources
}
