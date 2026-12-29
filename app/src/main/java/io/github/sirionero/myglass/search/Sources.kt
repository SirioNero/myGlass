package io.github.sirionero.myglass.search

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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

    /** Another app, which has the things of a house, and where the person says whether myGlass may look: who that is, [Keeper] knows. */
    data object App : Asking
}

/** What is written among the places that are not to be offered any more ([Choices.quiet]) for the music apps: no group is so called. */
private const val QUIET_PLAYERS = "Players"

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

    /** What is being asked for now, and has no answer yet. */
    private var waits by mutableStateOf<Group?>(null)

    /** The place that is being allowed now, on a page of Android or in a window of it; null when none is. */
    internal val asking: Group? get() = waits

    val on: Set<Group> by derivedStateOf { Group.entries.filterTo(LinkedHashSet()) { it in choices && allows(it) } }

    private fun allowedNow(): Set<Group> = Group.entries.filterTo(HashSet()) { search.source(it).allowed() }

    /** Of the house another app says so, and at any time. */
    private fun allows(group: Group): Boolean = if (group == Group.House) house.looks else group in allowed

    /** Whether it was turned on here, but nobody has allowed it. As long as the question is on the screen that is not known. */
    fun refused(group: Group): Boolean = choices.groups[group.name] == true && !allows(group) && group != waits

    /**
     * Whether that may be for a reason that asking again does not change. Android doesn't say which one it was: whoever wants it is
     * told what can be done, on the page that says where to look.
     */
    fun stuck(group: Group): Boolean = refused(group) && search.source(group).asking.guarded

    /** What there is to say of who still has to allow it, and is asked when it is turned on; null when nobody has to. */
    fun asks(group: Group): String? = if (allows(group)) null else when (search.source(group).asking) {
        Asking.Nobody -> null
        // Android asks for all that has to do with them: to send some too, which is not in the manifest.
        is Asking.Window -> context.getString(if (group == Group.Sms) R.string.find_allow_sms else R.string.find_allow_window)
        is Asking.Page -> context.getString(R.string.find_allow_page)
        // That page has a list of all that whoever has them could do.
        is Asking.Access -> context.getString(R.string.find_allow_notices)
        Asking.App -> context.getString(R.string.find_allow_app, search.keeper.label)
    }

    /** Whether the results may still offer to look there too. */
    fun offers(group: Group): Boolean = group !in on && group.name !in choices.quiet && (group != Group.House || house.turns)

    /** Whether Android allows myGlass the microphone, for the voice of the search ([Choices.voice]): it is asked only when that is turned on. */
    internal var voiceAllowed by mutableStateOf(microphone())
        private set

    /** Android's question for the microphone is on the screen, and has no answer yet. */
    private var voiceAsked by mutableStateOf(false)

    /** Whether the voice was turned on, and Android does not allow the microphone ([notAllowed]): as of a place, it says so on the page. */
    val voiceRefused: Boolean get() = notAllowed(choices.voice, voiceAllowed, voiceAsked)

    /**
     * Why the last sentence brought no words, where asking again doesn't change that ([Unheard.lasting]): the page says what can be done,
     * with Apri. Until the next sentence is over, another one listens, the voice is turned off, or the screen is back from what Apri
     * opened. Only in the memory.
     */
    internal var voiceTrouble by mutableStateOf<Unheard?>(null)

    /** Apri has opened something for the [voiceTrouble]: once the screen is back, what it was is not known any more. */
    private var mending = false

    private fun microphone(): Boolean = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** As a place that Android guards: on, and then Android asks for the microphone, if it has not allowed it yet. Off, it is not asked anything. */
    fun turnVoice(on: Boolean) {
        voiceTrouble = null
        search.choices.change { it.copy(voice = on) }
        look()
        if (!on || voiceAllowed) return
        voiceAsked = true
        asked = SystemClock.uptimeMillis()
        ask(Manifest.permission.RECORD_AUDIO)
    }

    fun listenAtOnce(on: Boolean) = search.choices.change { it.copy(listenAtOnce = on) }

    /**
     * Apri, for the [voiceTrouble]: of a language that the recognition has not downloaded, its [app], where its languages are; of the
     * microphone that it has not, Android's page of that app, where it is given; of one that doesn't see myGlass, or doesn't know the
     * language, Android's page where another one is chosen.
     */
    fun mendVoice(app: String?) {
        val trouble = voiceTrouble ?: return
        mending = opened(
            when {
                app != null && trouble == Unheard.NoLanguage -> context.opensApp(app)
                app != null && trouble == Unheard.Deaf -> context.opensPage(app = app)
                else -> context.opensVoiceInput()
            },
        )
    }

    /** Whether Android still allows the microphone: it may have taken it back, with myGlass open, as with a permission given only that time. */
    internal fun lookAtMicrophone() {
        voiceAllowed = microphone()
    }

    fun turn(group: Group, on: Boolean) {
        if (search.source(group).asking == Asking.App) return turnHouse(on)
        search.choices.change { it.with(group, on) }
        look()
        if (!on || group in allowed) return
        waits = group
        val asks = when (val asking = search.source(group).asking) {
            Asking.Nobody, Asking.App -> false
            is Asking.Window -> {
                asked = SystemClock.uptimeMillis()
                ask(asking.permission)
                true
            }
            is Asking.Page -> opened(context.opensPage(asking.action))
            is Asking.Access -> opened(context.opensAccess(asking.listener))
        }
        if (!asks) waits = null
    }

    /** Its app answers in a moment: by then the person may be somewhere else, and nothing is to come up over that. */
    private fun turnHouse(on: Boolean) = search.keeper.turn(on) {
        if (here()) search.keeper.app()?.let { app -> runCatching { context.startActivity(app) }.onSuccess { leaving() } }
    }

    fun quiet(group: Group) = search.choices.change { it.copy(quiet = it.quiet + group.name) }

    /** Whether the results may still offer to look in the music apps too: until somebody says not to, as of a place. */
    val offersPlayers: Boolean get() = QUIET_PLAYERS !in choices.quiet

    fun quietPlayers() = search.choices.change { it.copy(quiet = it.quiet + QUIET_PLAYERS) }

    /** Android may have been told something else while its own pages were open, and other apps may be here. */
    internal fun look() {
        allowed = allowedNow()
        waits = null
        voiceAllowed = microphone()
        voiceAsked = false
        if (mending) voiceTrouble = null
        mending = false
        search.keeper.look()
    }

    /** After it was refused twice Android says no by itself, at once: what is left is its page for this app. */
    internal fun answered(yes: Boolean) {
        look()
        if (!yes && SystemClock.uptimeMillis() - asked < 500) details()
    }

    /** Android's own page for myGlass, where what it guards can be allowed. */
    fun details() {
        opened(context.opensPage())
    }

    private fun opened(page: Boolean): Boolean = page.also { if (it) leaving() }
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
    // The notifications may be taken back without closing myGlass, whatever is in front; and given again.
    val lost by search.notices.lost.collectAsStateWithLifecycle()
    LaunchedEffect(lost) {
        if (lost == 0) return@LaunchedEffect
        sources.look()
        search.notices.come()
        sources.look()
    }
    return sources
}
