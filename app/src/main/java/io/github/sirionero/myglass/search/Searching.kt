package io.github.sirionero.myglass.search

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.RenderNode
import android.net.Uri
import android.os.SystemClock
import android.view.View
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
import androidx.compose.ui.platform.LocalView
import androidx.core.app.OnNewIntentProvider
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.PrivateSpace
import io.github.sirionero.myglass.apps.sayNotOpened
import io.github.sirionero.myglass.home.activity
import io.github.sirionero.myglass.myGlass
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import java.time.ZoneId

/**
 * The search of one Home: what a touch does, what "Go" on the keyboard opens for what is [typed], and what came over the list.
 * [write] puts other words in the field, which are looked for in their turn.
 */
@Stable
class Searching internal constructor(
    private val context: Context,
    internal val sources: Sources,
    private val typed: () -> String,
    private val beside: () -> Any?,
    internal val write: (String) -> Unit,
    private val open: (AppEntry) -> Unit,
) {
    internal val search = context.search
    private val launcher = context.getSystemService(LauncherApps::class.java)

    /**
     * What is held, where it is in the window, and whether the [keyboard] was up then, which its menu sends away. The [pane] it lies on,
     * if it is not that of the results: the recent searches have their own.
     */
    internal class Held(val found: Found, val at: Rect, val keyboard: Boolean = false, val pane: Extent? = null)

    internal var held by mutableStateOf<Held?>(null)

    /** Whether it is this row, also when what is found has been looked for again meanwhile. */
    internal fun holds(found: Found): Boolean = held?.found?.let { it.javaClass == found.javaClass && it.id == found.id } == true

    /** Since when each row of what is found is where it is: a touch counts on one only half a second after that. */
    internal val came = Arrivals()

    /**
     * Whether its row lies on a ground of its own from side to side: the [best] one, and one that is held for as long as its
     * menu is there. A row so lit has no line over it nor under it, and its sign has no tile.
     */
    internal fun lights(found: Found, best: Boolean): Boolean = best || holds(found)

    /** Whether the page that says where to look is open, over the list. */
    internal var options by mutableStateOf(false)

    /** What it was opened for, that has to be in sight there. */
    private var openedFor by mutableStateOf(OpenedFor())

    /** The place that it was opened for; null when it is all of it. */
    internal val about: Group? get() = openedFor.about

    /** Whether it was opened for the music apps, that have to be in sight there. */
    internal val players: Boolean get() = openedFor.players

    internal fun show(about: Group? = null, players: Boolean = false) {
        openedFor = OpenedFor(about, players)
        options = true
    }

    /** Whether it tells why there is no calendar to read, over the list ([io.github.sirionero.myglass.events.NoCalendar]). */
    internal var calendarless by mutableStateOf(false)

    /** Any of them is over the search. */
    internal val covered: Boolean get() = options || held != null || calendarless

    /** What there is around what is found, or null if something is over it: see [Calm]. */
    internal val around: Any? get() = if (covered) null else beside()

    /** Whoever has opened something over the results in the meantime is busy with that. */
    internal val onGo = Go<Found>(typed) { if (!covered) run(it, touched = false) }

    /**
     * What there was when a page of Android came: the words that were [typed], whether the search was there [alone] or with
     * all the apps, whether the page that says where to look was open, and what is to be in sight there when it is back ([shows]).
     */
    private class Before(val typed: String, val alone: Boolean, val page: Boolean, val shows: OpenedFor)

    private var before: Before? = null

    internal fun left(typed: String, alone: Boolean) {
        before = Before(typed, alone, options, openedFor.back(sources.asking))
    }

    /** The Home button was pressed, here or on that page: nothing is to come back, and nothing to open by itself. */
    internal fun stay() {
        before = null
        onGo.stop()
    }

    /** The screen is back: if that was for a permission, so is the search, as it was left. */
    internal fun back(again: (typed: String, alone: Boolean, type: Boolean) -> Unit) {
        val was = before ?: return
        before = null
        sources.look()
        again(was.typed, was.alone, !was.page)
        openedFor = was.shows
        options = was.page
    }

    /** Opens the best of what was found. As long as something better may still come, that is a moment later. */
    fun go() = onGo.press()

    /** The words that reached something last, which the search alone, closed, does not keep: see [reached]. */
    private var spent: String? = null

    /** The row that is being run, whose [Found.reached] is what [start] opens, unless it is told otherwise. */
    private var running: Found? = null

    /**
     * What the results show, for when the search alone is left: the groups whose other rows were asked for, and where their list is.
     * Null while there are none.
     */
    internal var results: (() -> Showing)? = null

    /** The search alone that was left without reaching anything and is back, for its results to be as they were, once: see [Keeping]. */
    internal var restored: Left? = null

    /**
     * The words in the field have reached something: [what] it was, for the recent searches, or null for what is never one of them.
     * The search alone that is closed with these same words leaves nothing to find again.
     */
    internal fun reached(what: Reached?) {
        val words = typed()
        spent = words
        search.reached(words, recentOn(words, what, spaceNames()))
    }

    /**
     * A line of these [words] went to a list of notes, or may have ([wrote]): the search has reached somewhere. The answer may come once
     * the search is closed, or has other words in it: then only the search kept for these words is let go.
     */
    internal fun wrote(words: String) {
        if (typed().trim() == words.trim()) reached(null) else search.keeping.spent(words)
    }

    /** The search alone goes, with [written] in its field: what it leaves to be found again, if anything ([leftOf]). */
    internal fun leave(written: String): Left? {
        spent = spentOn(written, spent, spaceNames())
        val shown = results?.invoke()
        val left = leftOf(written, spent, shown?.opened.orEmpty(), shown?.at, SystemClock.elapsedRealtime(), shown?.past, shown?.songs.orEmpty(), shown?.written)
        spent = null
        return left
    }

    /** The names that find the private space, written whole, open or closed; none where there is no space. */
    private fun spaceNames(): List<String> = when (val space = context.myGlass.apps.privateSpace.value) {
        is PrivateSpace.Open -> space.names
        is PrivateSpace.Closed -> space.names
        PrivateSpace.None -> emptyList()
    }

    /** What touching a row does, or "Go" when it was not [touched]. */
    internal fun run(found: Found, touched: Boolean = true) {
        onGo.stop()
        running = found
        when (found) {
            is Found.Sum -> copy(found.copied)
            is Found.App -> open(found.app)
            is Found.Action -> context.myGlass.apps.start(found.shortcut)
            is Found.Chat -> context.myGlass.apps.start(found.shortcut)
            is Found.Page -> start(Intent(found.page.action).alone())
            Found.Space -> context.myGlass.apps.askForSpace()
            is Found.Call -> start(People.call(found.number))
            is Found.Human -> start(search.people.open(found.person))
            // That time of it, in the calendar app of the phone: the way to its place is only for a finger on its arrow.
            is Found.Event -> start(search.calendar.open(found.event))
            is Found.Free -> {}
            is Found.NoCalendar -> calendarless = true
            is Found.OfHouse -> search.keeper.open(found.thing.id)?.let(::start)
            is Found.Board -> search.keeper.openRoom(found.rooms.first().id)?.let(::start)
            // "Go" comes here only with a contact, which it opens: somebody is opened in the source only by a finger.
            is Found.Somebody -> found.contact?.let { start(search.people.open(it)) } ?: search.keeper.open(found.thing.id)?.let(::start)
            is Found.Text -> start(People.write(found.sms.message.who.number))
            is Found.Notice -> open(found, touched)
            is Found.Document -> start(if (found.file.isApp) search.files.folder(found.file) else search.files.open(found.file))
            is Found.Tune -> start(search.files.open(found.file))
            is Found.Download -> start(search.stores.open(found.app, search.stores.home(sources.choices.store)))
            is Found.Web -> (found.with ?: search.web)?.open(found.typed, SearchEngine.read(search.choices.now.value.engine))?.let(::start) ?: show(Group.Web)
            // Only a finger sends the words out of the phone: "Go" never comes here.
            is Found.FromWeb -> if (touched) search.fromWeb.ask(found.typed)
            // To the calendar app that its card names, and to no other: there the person saves it, or not.
            is Found.Plan -> if (touched) start(found.to.intent(found.written, ZoneId.systemDefault()))
            // To the clock that its card names, and to no other, with only numbers; or that clock opened as from the list of the apps,
            // with nothing, where myGlass may not ask it. Only a finger: "Go" never comes here.
            is Found.Clock -> if (touched) clock(found)
            // Its row does what a touch on it does, by where it is at: "Go" never comes here either.
            is Found.Jot, is Found.Listen -> {}
            is Found.InStore -> {
                if (found.store.asks == Asks.Empty) copy(found.typed)
                start(search.stores.search(found.typed, found.store))
            }
            // Its words, in the field: they are looked for in the same frame.
            is Found.Again -> write(found.searched.words)
        }
        running = null
        // What is done here and not by a page of another app has reached something as soon as it is done; and so has the private
        // space asked of Android, whose words are then spent, and among the recent searches never (Found.reached).
        if (found is Found.Sum || found is Found.App || found is Found.Action || found is Found.Chat || found is Found.Notice || found == Found.Space) reached(found.reached)
    }

    /**
     * The conversation, if Android knows of it; or what the notification opens, which nobody knows before: only for who has touched
     * that row, and not for "Go". If neither does, its app.
     */
    private fun open(message: Found.Notice, touched: Boolean) {
        val chat = message.found.chat?.let { id -> runCatching { launcher.startShortcut(message.app.component.packageName, id, null, null, message.app.user) } }
        when {
            chat?.isSuccess == true -> {}
            touched -> search.notices.open(message.found.written.note) { open(message.app) }
            else -> chat?.exceptionOrNull()?.let(context::sayNotOpened)
        }
    }

    /** The clock of a [card], asked for its timer or its alarm, or only opened: the words that asked are spent, and among the recent searches never. */
    private fun clock(card: Found.Clock) {
        if (card.clock.may) {
            clockIntent(card.clock, card.errand)?.let(::start)
            return
        }
        val entry = search.clocks.entryOf(card.clock, context.myGlass.apps.all.value.orEmpty())
        if (entry == null) {
            context.sayNotOpened(ActivityNotFoundException())
            return
        }
        open(entry)
        reached(null)
    }

    /** Android itself shows what was copied. */
    private fun copy(text: String) {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
    }

    /**
     * Opens an address that a service of myCar gave, a song or the page of its results: in the app of the service, where [app] is it
     * and opens that address, or else as the phone opens it, in the browser as a rule. That is reaching [what].
     */
    internal fun startAt(page: String, app: PlayerApp, what: Reached?) {
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(page)).addCategory(Intent.CATEGORY_BROWSABLE)
        val own = app.car?.app?.takeIf { it == app.app }
        if (own != null && runCatching { context.startActivity(Intent(view).setPackage(own).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) {
            onGo.stop()
            reached(what)
            return
        }
        start(view, what)
    }

    /** Opens a page of another app, which is reaching something: [what], for the recent searches ([reached]). */
    internal fun start(intent: Intent, what: Reached? = running?.reached) {
        onGo.stop()
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure(context::sayNotOpened).onSuccess { reached(what) }
    }
}

/**
 * The search for a list of the apps, where [open] is what touching one of them does. While the list is [active], open or
 * on its way, what the search needs is got ready; after that the memory it takes is given back. [alone] says whether it is
 * the search with nothing else, and [typed] what is written in the field; [beside] is where that is and what is next to it,
 * and changes with it, or null as long as something is over it. [again] opens the same once more with those words, to type
 * others or not, for whom comes back from the page where Android was asked for a permission.
 */
@Composable
fun rememberSearching(
    apps: List<AppEntry>,
    active: () -> Boolean,
    alone: () -> Boolean,
    typed: () -> String,
    beside: () -> Any?,
    again: (typed: String, alone: Boolean, type: Boolean) -> Unit,
    open: (AppEntry) -> Unit,
): Searching {
    val context = LocalContext.current
    val view = LocalView.current
    val screen = LocalLifecycleOwner.current.lifecycle
    val sources = rememberSources(active)
    val list by rememberUpdatedState(apps)
    val words by rememberUpdatedState(typed)
    val door by rememberUpdatedState(alone)
    val opens by rememberUpdatedState(open)
    val reopens by rememberUpdatedState(again)
    val near by rememberUpdatedState(beside)
    val searching = remember(context, sources) { Searching(context, sources, { words() }, { near() }, { reopens(it, door(), true) }) { opens(it) } }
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
                searching.calendarless = false
                searching.search.rest()
                val messages = sources.on.any { it in MESSAGES }
                delay(RESTS)
                if (messages && !screen.currentState.isAtLeast(Lifecycle.State.STARTED)) view.drawUnseen()
            }
        }
    }
    DisposableEffect(searching) {
        sources.leaving = { searching.left(words(), door()) }
        val home = Consumer<Intent> { searching.stay() }
        val activity = context.activity() as? OnNewIntentProvider
        activity?.addOnNewIntentListener(home)
        onDispose {
            activity?.removeOnNewIntentListener(home)
            // A Home that goes with its search open has no time to say that this has ended, and what was read for it would stay.
            searching.search.rest()
        }
    }
    LifecycleResumeEffect(searching) {
        searching.back { typed, alone, type -> reopens(typed, alone, type) }
        onPauseOrDispose { }
    }
    return searching
}

/**
 * Compose lays out and draws again only what is in sight. Who touches a message leaves the Home with the rows still there: they
 * go at once, but what was around them holds them as they were, with what somebody wrote, until the Home is back. Drawn once
 * where nobody sees it, it holds them no more.
 */
private fun View.drawUnseen() {
    val nowhere = RenderNode("nowhere")
    nowhere.setPosition(0, 0, width, height)
    draw(nowhere.beginRecording())
    nowhere.endRecording()
    nowhere.discardDisplayList()
}

/**
 * What the page that says where to look is opened for, to be in sight there: a place ([about]), or the music apps ([players]). It
 * is for that opening only. Back from a page of Android where a place was being allowed, the page is brought to that place ([back]):
 * the switches of the music apps open nothing of Android, and the page was not to come back to them.
 */
internal data class OpenedFor(val about: Group? = null, val players: Boolean = false) {
    /** What is in sight once the page is back from Android, where the place [asked] was being allowed, or nothing was. */
    fun back(asked: Group?): OpenedFor = OpenedFor(asked ?: about)
}
