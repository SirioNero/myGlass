package io.github.sirionero.myglass.search

import android.Manifest
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.provider.Telephony
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.PrivateSpace
import io.github.sirionero.myglass.apps.asksForSpace
import io.github.sirionero.myglass.apps.owner
import io.github.sirionero.myglass.events.PhoneCalendar
import io.github.sirionero.myglass.events.ahead
import io.github.sirionero.myglass.events.lastDay
import io.github.sirionero.myglass.events.monotonic
import io.github.sirionero.myglass.events.said
import io.github.sirionero.myglass.events.saidInDay
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.notices.Notices
import io.github.sirionero.myglass.notices.Use
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

/** What was read for a search stays in the memory this long after it, for the next one. */
internal const val RESTS = 60_000L

/**
 * What the events leave of the time that a letter waits for the slow sources ([patience]), to be made into rows and shown with the
 * rest: until then, those found open with none over wait for what is over further back (Planner.find). Later they would go under all
 * the rest.
 */
private const val EVENTS_SPARE = 50L

/**
 * Looks for what is typed among everything the phone can open. What is typed stays on this phone, and never goes to the log. A search
 * alone that was closed without reaching anything stays in the memory for a while ([keeping]); the words that reached something are
 * among the recent searches ([recents]), in a file that no copy has.
 */
class Search private constructor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val apps = context.myGlass.apps

    val choices = Remembered(File(context.filesDir, "search.json"), Choices.serializer(), Choices(), scope)
    val files = Files(context, scope)
    val people = People(context, scope)

    /** The calendar of the phone, which is read only while somebody looks for something, and only if the events are on. */
    val calendar = PhoneCalendar(context)

    /** Whoever has them on the screen when the calendar changes has to look again. */
    internal val events = Planner(scope, { from, to, served -> calendar.read(from, to, served = served) }, { calendar.changes }, calendars = calendar::calendars, before = calendar::before) { state.update { if (it == 0) 0 else it + 1 } }
    val texts = TextMessages(context, scope, people)
    val notices = Notices.of(context)
    val stores = Stores(context)

    /** Who opens a new event, filled in with what is written in the search. */
    val newEvents = NewEvents(context)

    /** Who sets a timer or an alarm that is asked in the search. */
    val clocks = Clocks(context)

    /** The icons of the first apps to download, which are in the APK and go with their list. */
    val downloadIcons = DownloadIcons(context, PackedIcons(context))
    private val downloads = Shelf(scope, { Locale.getDefault().language }, emptyList(), downloadIcons::forget) { listed() }
    val quick = Shortcuts(context, ::again)

    /** Whatever goes on with a house does so where the screen is drawn, a little at a time; and nothing that goes wrong there takes the Home with it. */
    private val screen = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, e -> Log.w("myGlass", "Something of the house went wrong: ${e.javaClass.simpleName}") },
    )
    internal val house = House(screen, Clock)

    /** What was allowed with a finger on this phone, for the house and the music apps: in a file that goes into no copy. */
    private val grants = Remembered(File(context.noBackupFilesDir, "granted.json"), Grants.serializer(), Grants(), scope)
    internal val keeper = Keeper(context, choices, grants, house, screen)

    /** Where a note goes with a touch on its row, chosen with a finger on this phone: a list of the house, or an app of notes. */
    internal val notes = NoteDoor(context, choices, grants, house, keeper.line, screen)

    /** The music apps where somebody looks for what is typed, each turned on with a finger and asked only with a touch. */
    internal val players = MusicApps(context, choices, grants, scope)

    /** The first results of the web, asked for only with a touch on their row: the one part of myGlass that uses the network. */
    internal val fromWeb: WebAnswers<ImageBitmap> = WebAnswers(
        scope,
        // The version as Android has it, and not as the build says it: in this package a flag of the build would be read as one
        // that decides who is trusted (HouseTrustTest).
        WebWire { WebPlaces.agent(context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()) },
        wiki = { WebPlaces.wiki(Locale.getDefault().language) },
        clock = SystemClock::elapsedRealtime,
        said = { Log.i("myGlass", "The web: $it") },
    ) { bytes, side -> webPicture(bytes, side, context.resources.displayMetrics.density) }

    /** The search alone that was closed without reaching anything, in the memory only, and with it what came for its words. */
    internal val keeping = Keeping(scope, { choices.now.value.keep }, SystemClock::elapsedRealtime, pause = { players.pause() }) {
        fromWeb.drop()
        players.drop()
    }

    /** The words that reached something, under the apps opened more. */
    internal val recents = Recents(context, scope)

    /**
     * Those of the recent searches that are too old by now go from their file, away from the screen: once it is known how long they
     * stay, or the week of the beginning would be the time of somebody who chose a month.
     */
    internal fun cleanRecents() {
        scope.launch { recents.clean(choices.known().recent) }
    }

    /** The apps of [of], as they are found. */
    private class Known(val of: List<AppEntry>, val names: List<Named<Found.App>>) {
        val packages: Set<String> by lazy { of.mapTo(HashSet()) { it.component.packageName } }

        /** Of one with more icons, the first. */
        val owners: Map<String, AppEntry> by lazy { HashMap<String, AppEntry>().also { all -> for (app in of) all.putIfAbsent(owner(app.key), app) } }
    }

    @Volatile private var known = Known(emptyList(), emptyList())

    /** What the apps put on the Home, a site or a contact, as it is found: by its name, and with that of its app. */
    @Volatile private var pinned = Known(emptyList(), emptyList())

    /** The apps of the private space while it is open, by their names only: nothing more of them is read, and they go when it closes. */
    @Volatile private var secret = Known(emptyList(), emptyList())

    /** The names in English, by where an app is installed, which is another place for every version. */
    private val english = HashMap<String, String?>()

    /** What F-Droid says of those that are installed, by their package. */
    private var told: Map<String, Named<Listed>> = emptyMap()
    @Volatile private var pages: List<Named<Found.Page>> = emptyList()
    @Volatile private var written = Locale.getDefault().let { it to Numbers(it) }

    /** The numbers as the phone writes them now. */
    internal val numbers: Numbers
        get() {
            val here = Locale.getDefault()
            return (written.takeIf { it.first == here } ?: (here to Numbers(here)).also { written = it }).second
        }

    /** Who looks for words on the web, the browser of the phone first. None when nothing on the phone does. */
    @Volatile
    private var webs: List<WebSearch> = emptyList()

    /** Null when nothing on the phone looks for words on the web. */
    val web: WebSearch? get() = webs.firstOrNull()

    /** The app of Android's settings, whose icon the rows of their pages have. Null on a phone where it has none. */
    @Volatile
    var settings: AppEntry? = null
        private set

    /** What the names were last made for: the apps, and the language. */
    private var named: Any? = null
    private var warming: Job? = null
    private var resting: Job? = null
    private val state = MutableStateFlow(0)

    /**
     * Zero until everything was read the first time, and then another number each time that more is there at once: whoever
     * typed before that has to look again.
     */
    val ready: StateFlow<Int> get() = state

    init {
        // What the user turns off is thrown away at once, wherever that is done.
        scope.launch { choices.now.collect { now -> for (group in Group.entries) source(group).memory?.turn(group in now) } }
        // And so what the search remembers of itself, which "No" lets go of: the recent searches that there are too.
        scope.launch { choices.now.map { it.keep }.distinctUntilChanged().collect { keeping.chosen() } }
        // Those that are too old by now go from the file at each start, and when another time is chosen: not before the file is read
        // (cleanRecents).
        scope.launch {
            choices.known()
            choices.now.map { it.recent }.distinctUntilChanged().collect { if (it <= 0) recents.forget() else recents.clean(it) }
        }
        // Not before the file is read: Android would be told to stop bringing the notifications, and then to begin again, at each start.
        scope.launch {
            choices.known()
            choices.now.collect { notices.want(Use.Search, Group.Notices in it) }
        }
        // Whoever has them on the screen when Android stops has to look again. When it begins again that is not needed: see onceThere.
        scope.launch { notices.lost.collect { lost -> if (lost > 0) state.update { if (it == 0) 0 else it + 1 } } }
        // And so whoever has them when the private space opens or closes: what of it was found goes at once.
        scope.launch {
            apps.privateSpace.collect { space ->
                if (space !is PrivateSpace.Open) secret = Known(emptyList(), emptyList())
                state.update { if (it == 0) 0 else it + 1 }
            }
        }
    }

    /**
     * Android is about to be asked for the notifications for something else: what plays, which reads none of them, or the dots of
     * the icons, which only count them. If they were wanted here, and were not allowed, they are off from now on, as their switch
     * says already: the yes that comes then is not for this.
     */
    fun noticesForOthers() {
        if (!notices.allowed) choices.change { it.without(Group.Notices) }
    }

    /**
     * All that there is to know of a source but what it finds: who has to allow it, what it keeps in the memory, and
     * whether it is allowed now. Here a new one is written, and then where it finds something ([now] or [slow]).
     */
    internal fun source(group: Group): Source = when (group) {
        Group.Sums, Group.Clock, Group.Apps, Group.Pages, Group.Plan, Group.Web, Group.Stores, Group.Jot, Group.Listen, Group.Watch -> Source()
        Group.Actions -> Source(memory = quick.actions)
        Group.Chats -> Source(memory = quick.chats)
        Group.People -> Source(Asking.Window(Manifest.permission.READ_CONTACTS), people.all) { people.allowed }
        Group.Events -> Source(Asking.Window(Manifest.permission.READ_CALENDAR), events) { calendar.allowed }
        // It keeps its things by a rule of its own: another app has to be woken for them.
        Group.House -> Source(Asking.App) { keeper.line.value.looks }
        Group.Music -> Source(Asking.Page(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION), files.songs) { files.allowed }
        Group.Sms -> Source(Asking.Window(Manifest.permission.READ_SMS, guarded = true), texts) { texts.allowed }
        Group.Notices -> Source(Asking.Access(notices.listener), notices) { notices.allowed }
        Group.Files -> Source(Asking.Page(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION), files.all) { files.allowed }
        Group.Downloads -> Source(memory = downloads)
        Group.FromWeb -> Source(memory = fromWeb)
    }

    /**
     * Gets ready what takes a moment, when the list of the apps is open and before anything is typed. What changed
     * since the last time is there from the next letter.
     */
    @Synchronized
    fun warm() {
        resting?.cancel()
        if (warming?.isActive == true) return
        warming = scope.launch(Dispatchers.IO) {
            // Before the file is read all of them seem to be on, and what somebody has turned off would be asked for.
            choices.known()
            do {
                val list = apps.all.value ?: return@launch
                val now = list to context.resources.configuration.locales
                coroutineScope {
                    part { quick.read(list, choices.now.value) }
                    part { webs = context.webSearches() }
                    part { newEvents.look() }
                    part { clocks.look(list) { app -> apps.opened.now.value[app.key]?.now(System.currentTimeMillis()) ?: 0.0 } }
                    launch { runCatching { players.look() }.onFailure { Log.w("myGlass", "The search does without the music apps: ${it.javaClass.simpleName}") } }
                    launch { runCatching { notes.look() }.onFailure { Log.w("myGlass", "The search does without the apps of notes: ${it.javaClass.simpleName}") } }
                    if (now != named) {
                        part {
                            settings = context.settingsAmong(list)
                            pages = context.phonePages()
                        }
                        part { stores.refresh() }
                        part { name(list) }
                    }
                }
                // Code that runs for the first time is slow: better here than under the first letter.
                if (state.value == 0) {
                    repeat(30) { for (typed in listOf("warm up", "3,5 km in mi")) now(typed, list, Group.entries.toSet()) }
                    repeat(30) { writtenIn("cena domani alle 20", System.currentTimeMillis(), ZoneId.systemDefault(), Locale.getDefault()) }
                    repeat(30) { for (typed in listOf("timer di 10 minuti", "sveglia alle 7", "dov'è Anna")) errand(typed) }
                    state.value = 1
                }
                if (now != named) part { more(list) }.join()
                named = now
            } while (apps.all.value !== list)
        }
    }

    /** One that fails leaves the others alone. Only the kind of its error is written: the words of it may have what somebody else has written. */
    private fun CoroutineScope.part(work: () -> Unit) =
        launch { runCatching(work).onFailure { Log.w("myGlass", "The search does without one of its sources: ${it.javaClass.simpleName}") } }

    /** One of those that are there at once was turned on. Before the first time that all is read there is nothing to do. */
    private fun again() {
        val now = synchronized(this) { warming } ?: return
        scope.launch(Dispatchers.IO) {
            now.join()
            part { quick.read(known.of, choices.now.value) }.join()
            state.update { it + 1 }
        }
    }

    /** Somebody types: the long lists, those that are [on], are read if they changed since the last time. */
    fun begin(on: Set<Group>) {
        for (group in on) source(group).memory?.refresh()
        // Also when it is on and its app doesn't let myGlass in: it may have been allowed there since.
        house.begin()
    }

    /**
     * Whether the sources that are [on] have all been read, those in which something is looked for as soon as it is [typed]. One
     * that was just turned on has not, and none has after a rest.
     */
    fun hasRead(on: Set<Group>, typed: String): Boolean {
        val messages = Wanted(typed).inMessages
        return on.all { source(it).memory?.there != false || it in MESSAGES && !messages }
    }

    /** Nobody is looking for anything: after a minute the long lists leave the memory to others. */
    @Synchronized
    fun rest() {
        house.rest()
        resting?.cancel()
        resting = scope.launch {
            delay(RESTS)
            // Not what came from the web for a search that is kept: it is not asked again.
            for (group in Group.entries) if (group != Group.FromWeb || !keeping.keeps) source(group).memory?.drop()
        }
    }

    /**
     * What [typed] asks, as it was written [at] (on the wall clock): «dov'è Anna», «accendi la luce», «timer di 10 minuti», «sveglia
     * alle 7». Null where it asks none of them. What is typed goes nowhere from here.
     */
    fun errand(typed: String, at: Long = System.currentTimeMillis()): Errand? = errandIn(typed, at, ZoneId.systemDefault(), Locale.getDefault())

    /**
     * What is found at once, in the same frame as the letter, in the sources that are [on]. What the words ask ([errand]) adds: the card
     * of a timer or an alarm, first after a sum, and the X of «apri X» among the apps and the pages, before what the whole words find.
     */
    fun now(typed: String, list: List<AppEntry>, on: Set<Group>, errand: Errand? = null): List<Section<Found>> {
        val wanted = Wanted(typed)
        // «apri Spotify», «apri il wifi»: what is to be opened, as if it alone was typed.
        val opening = (errand as? Errand.Turn)?.takeIf { it.verb == Verb.Open }?.what?.let(::Wanted)
        // An app installed a moment ago has its own name, and the rest from the next time.
        val names = known.takeIf { it.of == list } ?: Known(list, list.map { Named(Found.App(it), it.label) }).also { known = it }
        val opened = apps.opened.now.value
        val time = System.currentTimeMillis()
        fun much(app: AppEntry) = opened[app.key]?.now(time) ?: 0.0
        val longer = wanted.whole.length >= 2
        // The shortcuts of the Home are icons there, and are found among the icons: each has the badge of its app.
        val home = apps.pins.onHome.value
        val shortcuts = pinned.takeIf { it.of === home }
            ?: Known(home, home.map { Named(Found.App(it), it.label, listOfNotNull(it.pin?.name?.takeIf { long -> long != it.label }), inside = it.pin?.from) }).also { pinned = it }
        // The apps of the private space only while it is open. Who writes its name, whole, has all of them, or what opens it.
        val space = apps.privateSpace.value
        val inSpace = (space as? PrivateSpace.Open)?.apps.orEmpty()
        val secrets = secret.takeIf { it.of === inSpace } ?: Known(inSpace, inSpace.map { Named(Found.App(it), it.label) }).also { secret = it }
        val asked = when (space) {
            is PrivateSpace.Open -> asksForSpace(typed, space.names)
            is PrivateSpace.Closed -> asksForSpace(typed, space.names)
            PrivateSpace.None -> false
        }
        return buildList {
            if (Group.Sums in on) add(Section(Group.Sums, listOfNotNull(amount(typed))))
            if (Group.Clock in on) add(Section(Group.Clock, listOfNotNull(clockFor(errand, on))))
            val found = (if (home.isEmpty()) names.names else names.names + shortcuts.names) + secrets.names
            val all = if (asked) secrets.names.map { it.it } else emptyList()
            // Without guessing: of a word or two that are no app, a guess would open something that nobody asked for.
            val named = opening?.let { found.find(it) { one -> much(one.app) } }.orEmpty()
            add(Section(Group.Apps, (named + found.find(wanted, guess = true) { much(it.app) } + all).distinct()))
            if (Group.Actions in on && longer) add(Section(Group.Actions, quick.actions.all.find(wanted) { much(it.app) }.take(MOST)))
            if (Group.Chats in on && longer) add(Section(Group.Chats, quick.chats.all.find(wanted) { much(it.app) }.take(MOST)))
            // Among Android's settings, whose name it is: first, and there also where those are not looked for.
            val door = if (asked && space is PrivateSpace.Closed) listOf(Found.Space) else emptyList()
            val asPages = if (Group.Pages in on && longer) (opening?.let { pages.find(it) }.orEmpty() + pages.find(wanted)).distinct().take(MOST) else emptyList()
            add(Section(Group.Pages, door + asPages))
        }.filter { it.rows.isNotEmpty() }
    }

    /**
     * The card of a timer or an alarm that the [errand] asks for, with the sources that are [on], where a clock of the phone sets it; of
     * an alarm only until it rings (clockCard). Which clock, Android said in [warm].
     */
    private fun clockFor(errand: Errand?, on: Set<Group>): Found.Clock? =
        clockCard(errand, on, clocks.apps.value, System.currentTimeMillis(), ZoneId.systemDefault())

    /**
     * Whether what is [typed], as it was written [at], may go to a music app, with a touch on its name, with the sources that are [on]:
     * words that may be a song, and say nothing of anybody. Not those of a sum, nor those under the card of a timer or an alarm, which
     * are as sure as a sum; where there is no card («Timer e sveglie» off, no clock) they are words of always (clockCard).
     */
    internal fun canSend(typed: String, on: Set<Group>, at: Long = System.currentTimeMillis()): Boolean =
        sendable(typed, sum = amount(typed) != null || clockFor(errand(typed, at), on) != null)

    /**
     * What is [typed] has reached [what]: among the recent searches, if it may be one ([searchedOf]). Never the words of a timer or an
     * alarm, card or not.
     */
    internal fun reached(typed: String, what: Reached?) {
        if (what != null) recents.add(typed, what, sendable(typed, sum = amount(typed) != null || errand(typed)?.clock == true), choices.now.value.recent)
    }

    private fun amount(typed: String): Found.Sum? {
        if (typed.none { it in '0'..'9' || it == 'π' }) return null
        val write = numbers
        turned(typed, write)?.let { return Found.Sum(it.from, "${write.write(it.amount, 6)} ${it.to}", write.write(it.amount, 6, apart = false)) }
        return sum(typed, write)?.let { Found.Sum(typed.trim().trimEnd('=', ' '), write.write(it), write.write(it, apart = false)) }
    }

    /**
     * What only needs the words that were typed: a new event that they write, the web, in the browser of the phone and in the other
     * apps that look there, the stores, the row that writes them where notes go, where somebody chose a place for them ([jots]) and
     * the words are no sentence of the house with the house on (Writes.kt), and the row that asks the web for its first results. What
     * the phone finds at once is [now]: with an app or a sum there, nothing writes the words anywhere (writes). The event is read as at
     * the moment the words were written ([at], on the wall clock): «domani» is the day it was then, also in a search found again after
     * midnight.
     */
    fun last(typed: String, on: Set<Group>, now: List<Section<Found>>, jots: Boolean = false, at: Long = System.currentTimeMillis()): List<Section<Found>> {
        val text = typed.trim()
        if (text.isEmpty()) return emptyList()
        return listOf(
            Section(Group.Plan, listOfNotNull(newEvent(text, on, now, at))),
            Section(Group.Web, webs.lookingWith(SearchEngine.read(choices.now.value.engine)).mapIndexed { at, one -> Found.Web(text, one.takeIf { at > 0 }) }),
            Section(Group.Stores, stores.all.value.filter { it.asks != Asks.No }.map { Found.InStore(text, it) }),
            Section(Group.Jot, listOfNotNull(Found.Jot(text).takeIf { jots && mayJot(typed, now, errand(typed, at), on) })),
            Section(Group.FromWeb, listOf(Found.FromWeb(text))),
        ).filter { it.group in on && it.rows.isNotEmpty() }
    }

    /**
     * The card of the event written in [typed], at that moment ([at]) on the clock of the phone: where the words may be written
     * somewhere, where they say enough of when (shown), and where an app opens it.
     */
    private fun newEvent(typed: String, on: Set<Group>, now: List<Section<Found>>, at: Long): Found.Plan? {
        val to = newEvents.app.value
        if (Group.Plan !in on || to == null || !writes(typed, now)) return null
        val written = writtenIn(typed, at, ZoneId.systemDefault(), Locale.getDefault()) ?: return null
        return if (written.shown) Found.Plan(written, to) else null
    }

    /**
     * What has to go through a long list to find [typed]. Empty when nothing has: then the rest can be shown at once. They are waited
     * for so long ([patience]), from now.
     */
    fun slow(typed: String, on: Set<Group>, patience: Long = 0, errand: Errand? = null): List<suspend () -> Section<Found>> {
        val wanted = Wanted(typed)
        // «dov'è Anna», «accendi la luce»: who and what, as if they alone were typed, among the people and the things of the house. The
        // house is waited for then, also where its source has to be woken ([waitsForHouse]).
        val who = (errand as? Errand.Where)?.who?.let(::Wanted)
        val what = (errand as? Errand.Turn)?.what?.let(::Wanted)
        val waited = Group.House in on && waitsForHouse(errand)
        // Until when the events may wait for what is over further back, and still be made into rows and shown with the rest.
        val eventsUntil = monotonic() + patience - EVENTS_SPARE
        val here = known.packages
        val call = numberIn(typed)?.let { Found.Call(it) }
        val longer = wanted.whole.length >= 2
        // Who lives in the house is first among the people, when its list is here; else under all the rest, with its things (aside).
        val home = if (Group.House in on && longer && house.there) house.now.value.things else null
        // Who lives in the house, for «dov'è Anna» also where its list is still to come: they are first among the people.
        val living: (suspend () -> List<Found.Somebody>)? = when {
            home != null -> suspend { livesFor(home, wanted, who, on) }
            waited && who != null && longer -> suspend { house.things()?.let { livesFor(it, wanted, who, on) }.orEmpty() }
            else -> null
        }
        return buildList {
            // The people all at once, away from the thread that draws: each way back to it waits for its turn there, and on a phone
            // that draws slowly the three of who lives in the house took longer than the patience, and they came under the web.
            if (Group.People in on && longer) {
                add {
                    withContext(Dispatchers.Default) {
                        val lives = living?.invoke().orEmpty()
                        val contacts = (who?.let { people.find(it, MOST) }.orEmpty() + people.find(wanted, MOST)).distinctBy { it.id }.take(MOST)
                        Section(Group.People, listOfNotNull(call) + lives + contacts.map { Found.Human(it) })
                    }
                }
            } else if (call != null || living != null) {
                add { withContext(Dispatchers.Default) { Section(Group.People, listOfNotNull(call) + living?.invoke().orEmpty()) } }
            }
            if (Group.Events in on && longer) add { withContext(Dispatchers.Default) { planned(wanted, eventsUntil) } }
            if (Group.House in on && longer && (house.there || waited)) add(ofHouse(wanted, on, also = what))
            if (Group.Music in on && longer) {
                add {
                    withContext(Dispatchers.Default) {
                        val job = currentCoroutineContext()
                        Section(Group.Music, files.songs(wanted, MOST) { job.ensureActive() }.mapNotNull { one -> one.song?.let { Found.Tune(one, it) } })
                    }
                }
            }
            if (Group.Sms in on && wanted.inMessages) {
                add { withContext(Dispatchers.Default) { Section(Group.Sms, texts.find(wanted, MOST, named = Group.People in on).map { Found.Text(it) }) } }
            }
            if (Group.Notices in on && wanted.inMessages) {
                // Android may bring them when nobody waits for them any more: then they are under all that is there.
                add { onceThere(Group.Notices, notices::come) { withContext(Dispatchers.Default) { noticed(wanted, on) } } }
            }
            if (Group.Files in on && longer) {
                add {
                    withContext(Dispatchers.Default) {
                        val job = currentCoroutineContext()
                        Section(Group.Files, files.find(wanted, MOST, apart = Group.Music in on) { job.ensureActive() }.map { Found.Document(it) })
                    }
                }
            }
            // Who types a sum is not after an app, nor who types a day: «domani» found a «Domain Blocker», over the events. Nor who
            // asks for a timer or an alarm, where that has its card.
            if (Group.Downloads in on && wanted.tells && amount(typed) == null && dayAsked(typed, LocalDate.now()) == null && clockFor(errand, on) == null) {
                add { withContext(Dispatchers.Default) { Section(Group.Downloads, downloads.now().downloads(wanted, MOST) { it in here }.map { Found.Download(it) }) } }
            }
        }
    }

    /**
     * The events that are [wanted], each as it is said now, and of one that is over how long ago: the first is a card. Under a day that
     * was typed and has none, what says so; but not where the calendar could not be read, which says nothing of that day; and where
     * there is no calendar to read, that ([Diary.nothing]). What is over further back is waited for [until] then where the row of
     * those over is not there yet (Planner.find).
     */
    private suspend fun planned(wanted: Wanted, until: Long): Section<Found> {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.ofInstant(Instant.ofEpochMilli(now), zone)
        val asked = dayAsked(wanted.typed, today)
        val (diary, words) = events.find(wanted, now, zone, MOST_EVENTS, until)
        // «dentista domani alle 15», which no title has: those of that day with the title of the new event, under its card.
        val written = if (words.found.isEmpty() && asked == null && whenIn(wanted.typed) == null) writtenIn(wanted.typed, now, zone, Locale.getDefault()) else null
        val finding = written?.let { diary.ofWritten(it, now, zone, MOST_EVENTS) } ?: words
        val day = asked ?: written?.first?.takeIf { finding.found.isNotEmpty() }
        val found = finding.found
        if (found.isEmpty()) return Section(Group.Events, listOfNotNull(diary.nothing(wanted.typed, day)))
        return Section(
            Group.Events,
            found.mapIndexed { at, one ->
                val coming = one.event.ahead(now, zone)
                val of = day ?: one.under
                val said = if (of != null) one.event.saidInDay(of, now, zone) else one.event.said(now, zone)
                Found.Event(
                    one.event, said, coming, of, one.byPlace, card = at == finding.card, ago = if (coming) null else agoOf(one.event.lastDay(zone), today),
                    under = one.under, lined = one.lined, hour = one.hour,
                )
            },
            left = finding.left,
        )
    }

    /**
     * Android has allowed the calendar elsewhere, for the widget of the events: one yes is for both, and the events are on in the
     * search too, unless somebody turned them on or off here before.
     */
    fun calendarGiven() = choices.change { it.given(Group.Events) }

    /**
     * What nobody waits for, however short: the things of a house, as long as another app has to be asked for them first. Once
     * its list is here they are found as all the rest is ([slow]).
     */
    fun aside(typed: String, on: Set<Group>, errand: Errand? = null): List<suspend () -> Section<Found>> {
        val wanted = Wanted(typed)
        return if (Group.House in on && wanted.whole.length >= 2 && !house.there && !waitsForHouse(errand)) listOf(ofHouse(wanted, on, andPeople = true)) else emptyList()
    }

    /**
     * Whether the house is waited for, as a place that has just been allowed is ([patience]), where its source has still to be woken:
     * for «dov'è Anna» and «accendi la luce», which are for it. Else it would come under the web, and "Go" would open that. Not while
     * what allowed it is still being written: then it comes when it comes, aside, as it would without these words.
     */
    fun waitsForHouse(errand: Errand?): Boolean = (errand is Errand.Where || errand is Errand.Turn) && !house.there && house.now.value.open

    /**
     * The rows of the house: the board of the room that was typed, if one was, in place of the rows of what is in it; and who lives
     * there, when their rows are to be among those of the house too ([andPeople]).
     */
    private fun ofHouse(wanted: Wanted, on: Set<Group>, andPeople: Boolean = false, also: Wanted? = null): suspend () -> Section<Found> = {
        val all = house.things()
        // The rest all at once away from the thread that draws, as the people ([slow]): «accendi la luce veranda» went back to it
        // twice, and once that took longer than the patience on the emulator, and the lamp came under the web.
        withContext(Dispatchers.Default) {
            val found = all?.inHouse(wanted, MOST)
            // «accendi la luce in cucina»: what the sentence names first, then what all the words find, each once.
            val named = if (also != null && all != null) all.inHouse(also, MOST) else null
            val rooms = named?.rooms?.ifEmpty { null } ?: found?.rooms
            val things = (named?.things.orEmpty() + found?.things.orEmpty()).distinctBy { it.id }.take(MOST)
            val living = if (andPeople && all != null) whoLives(all, wanted, on) else emptyList()
            Section(Group.House, listOfNotNull(rooms?.ifEmpty { null }?.let { Found.Board(it) }) + living + things.map { Found.OfHouse(it) })
        }
    }

    /** Who lives in the house of these [things]: those that [who] finds first («dov'è Anna»), then those of all the words, each once. */
    private suspend fun livesFor(things: Things, wanted: Wanted, who: Wanted?, on: Set<Group>): List<Found.Somebody> =
        ((who?.let { whoLives(things, it, on) }.orEmpty()) + whoLives(things, wanted, on)).distinctBy { it.thing.id }.take(MOST)

    /**
     * Who lives in the house of these [things] and was typed, each with the contact that is them: the only one whose name has all
     * the words of theirs, when the address book is [on]. A row of their own says where they are.
     */
    private suspend fun whoLives(things: Things, wanted: Wanted, on: Set<Group>): List<Found.Somebody> {
        val found = withContext(Dispatchers.Default) { things.by.values.toList().people(wanted).take(MOST) }
        if (found.isEmpty()) return emptyList()
        val book = if (Group.People in on) people.all.now().people else emptyList()
        return withContext(Dispatchers.Default) { found.map { one -> Found.Somebody(one, theOnly(one.title, book) { it.name.words }?.it) } }
    }

    /**
     * The messages among the notifications of the apps that are here; null as long as Android does not bring them. Not what has a row
     * already: one that is also a text message; or, when it was found by who wrote it, one whose conversation is among those of the
     * apps.
     */
    private suspend fun noticed(wanted: Wanted, on: Set<Group>): List<Found.Notice>? {
        val owners = known.owners
        val messages = notices.messages() ?: return null
        // What came with a code waits here on every version: Android gives it whole to the default Home.
        val found = messages.filter { it.note.owner in owners }.find(wanted, MOST, quick.opens, System.currentTimeMillis())
        if (found.isEmpty()) return emptyList()
        val sms = if (Group.Sms in on) texts.findOrNone(wanted, MOST, named = Group.People in on) else emptyList()
        val ofTexts = Telephony.Sms.getDefaultSmsPackage(context)
        val chats = if (Group.Chats in on) quick.chats.all.find(wanted).take(MOST).mapTo(HashSet()) { owner(it.app.key) to it.shortcut.id } else emptySet()
        return found.mapNotNull { one ->
            val note = one.written.note
            val app = owners.getValue(note.owner)
            if (one.said.byWho && note.owner to one.written.chat in chats) return@mapNotNull null
            if (sms.any { it.isAlso(one.line, one.written.title, ofTexts = app.component.packageName == ofTexts) }) return@mapNotNull null
            Found.Notice(app, one)
        }
    }

    /** The [count] apps of [list] opened more, for whom has not typed anything yet: again each time that one is opened. */
    fun most(count: Int, list: List<AppEntry>): Flow<List<AppEntry>> {
        val by = list.associateBy { it.key }
        return apps.opened.now.map { all -> all.most(count, System.currentTimeMillis()) { it in by }.mapNotNull { by[it] } }.flowOn(Dispatchers.Default)
    }

    /** The names of the apps, with what each is for. */
    private fun name(list: List<AppEntry>) {
        val kinds = Kinds.read(context)
        known = Known(
            list,
            list.map { app -> installed(Found.App(app), app.label, english[place(app)], kinds[app], told[app.component.packageName]) },
        )
    }

    /** What takes longer to know of the apps, behind all the rest as the list may still be moving. */
    private fun more(list: List<AppEntry>) {
        val before = Process.getThreadPriority(Process.myTid())
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
        try {
            val here = list.mapTo(HashSet()) { it.component.packageName }
            told = listed { it in here }.associateBy { it.it.id }
            inEnglish(list)
        } finally {
            Process.setThreadPriority(before)
        }
        name(list)
    }

    /** The names that the apps have in English, for who knows them by those. It opens what is in each app, once for each of its versions. */
    private fun inEnglish(list: List<AppEntry>) {
        if (Locale.getDefault().language == "en") return
        val configuration = Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }
        for (app in list) if (place(app) !in english) english[place(app)] = nameIn(configuration, app)
    }

    /** The apps of F-Droid that are [wanted], in the language of the phone. Without the list there are none, and the rest is found as ever. */
    private fun listed(wanted: (String) -> Boolean = { true }): List<Named<Listed>> {
        val italian = Locale.getDefault().language == "it"
        return try {
            context.assets.open("fdroid.tsv").bufferedReader().useLines { readListed(it, italian, Build.VERSION.SDK_INT, wanted) }
        } catch (e: IOException) {
            Log.w("myGlass", "The list of the apps to download can't be read: ${e.javaClass.simpleName}")
            emptyList()
        }
    }

    private fun nameIn(configuration: Configuration, app: AppEntry): String? = runCatching {
        val info = app.info?.activityInfo ?: return null
        val id = if (info.labelRes != 0) info.labelRes else info.applicationInfo.labelRes
        if (id == 0) null else context.packageManager.getResourcesForApplication(info.applicationInfo, configuration).getString(id)
    }.getOrNull()?.takeIf { it != app.label }

    private fun place(app: AppEntry) = "${app.component.className} ${app.info?.applicationInfo?.sourceDir}"

    companion object {
        /** The most rows that a group gives, when all of them are asked for. */
        const val MOST = 20

        @Volatile private var only: Search? = null

        /** One for the whole app, also with two of our Homes open. It is made with the list of the apps, and gets ready when that is opened. */
        fun of(context: Context): Search = only ?: synchronized(this) { only ?: Search(context.applicationContext).also { only = it } }
    }
}

val Context.search: Search get() = Search.of(this)
