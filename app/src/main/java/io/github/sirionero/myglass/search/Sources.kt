package io.github.sirionero.myglass.search

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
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

/**
 * Where the search looks: where the user wants, and Android allows. Files and people need a permission, that is asked
 * only when they are turned on.
 */
@Stable
class Sources internal constructor(private val context: Context, private val search: Search, wanted: State<Choices>) {
    val choices: Choices by wanted
    private var files by mutableStateOf(search.files.allowed)
    private var people by mutableStateOf(search.people.allowed)
    internal var askPeople: () -> Unit = {}

    /** A page of Android opens over the search, for a permission. */
    internal var leaving: () -> Unit = {}
    private var asked = 0L

    val on: Set<Group> by derivedStateOf { Group.entries.filterTo(LinkedHashSet()) { it in choices && allowed(it) } }

    private fun allowed(group: Group): Boolean = when (group) {
        Group.Files -> files
        Group.People -> people
        else -> true
    }

    /** Whether it was turned on here, but Android has not allowed it. */
    fun refused(group: Group): Boolean = group in choices && !allowed(group)

    /** Whether the results may still offer to look there too. */
    fun offers(group: Group): Boolean = group !in on && group.name !in choices.quiet

    fun turn(group: Group, on: Boolean) {
        search.choices.change { it.with(group, on) }
        look()
        if (!on || allowed(group)) return
        if (group == Group.People) {
            asked = SystemClock.uptimeMillis()
            askPeople()
        } else {
            page(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION)
        }
    }

    fun quiet(group: Group) = search.choices.change { it.copy(quiet = it.quiet + group.name) }

    /** Android may have been told something else while its own pages were open. */
    internal fun look() {
        files = search.files.allowed
        people = search.people.allowed
    }

    /** After it was refused twice Android says no by itself, at once: what is left is its page for this app. */
    internal fun answered(yes: Boolean) {
        look()
        if (!yes && SystemClock.uptimeMillis() - asked < 500) page(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
    }

    private fun page(action: String) {
        val app = Uri.fromParts("package", context.packageName, null)
        runCatching { context.startActivity(Intent(action, app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onSuccess { leaving() }
    }
}

/** What Android allows is looked at again each time the screen is back, while this is [active]. */
@Composable
fun rememberSources(active: () -> Boolean = { true }): Sources {
    val context = LocalContext.current
    val search = context.search
    val choices = search.choices.now.collectAsStateWithLifecycle()
    val sources = remember(context, choices) { Sources(context, search, choices) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { sources.answered(it) }
    SideEffect { sources.askPeople = { ask.launch(Manifest.permission.READ_CONTACTS) } }
    LifecycleResumeEffect(sources) {
        if (active()) sources.look()
        onPauseOrDispose { }
    }
    return sources
}
