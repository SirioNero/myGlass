package io.github.sirionero.myglass.search

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.MessageDigest

/** What [Choices.notes] is for a list of the house: no package is called so, as it has no dot. */
internal const val HOUSE_LIST = "house"

/** What Android 14 calls asking an app for a new note ([Intent.ACTION_CREATE_NOTE]), which myGlass hands the text too. */
internal const val CREATE_NOTE = "android.intent.action.CREATE_NOTE"

/** The category of F-Droid that has the apps of notes, by its name in English. */
private const val NOTES = "Note"

/** No longer than this, the name of an app or of a list where it is written. */
private const val NAME = 40

/** An activity of an app that takes a text, and by which action: [Intent.ACTION_SEND] or [CREATE_NOTE]. */
internal data class Taker(val app: String, val activity: String, val action: String)

/**
 * The apps of notes, among what Android says that the activities of the phone answer to: those that make a note ([created]), and
 * those that take a text ([sent]) that F-Droid has among its apps of notes ([notes]). Never myGlass ([me]), and each once. Where an
 * app takes a text the text goes so, which every app of notes reads: what comes with a new note only a few of them read. Nothing
 * else makes an app of notes: no list written by hand.
 */
internal fun notesApps(created: List<Taker>, sent: List<Taker>, notes: (String) -> Boolean, me: String): List<Taker> {
    val makes = created.mapTo(HashSet()) { it.app }
    val taking = sent.filter { it.app != me && (it.app in makes || notes(it.app)) }.distinctBy { it.app }
    val making = created.filter { it.app != me && taking.none { taker -> taker.app == it.app } }.distinctBy { it.app }
    return taking + making
}

/** An app of notes on the phone: who it is, by its signature, its name, and the activity that takes the text, by which action. */
internal data class NotesApp(val signed: Signed, val label: String, val activity: String, val action: String) {
    val app: String get() = signed.app

    /** That app alone, with the text: no other is asked, and no chooser comes up. */
    fun note(text: String): Intent = Intent(action).setClassName(app, activity).apply { if (action == Intent.ACTION_SEND) type = "text/plain" }
        .putExtra(Intent.EXTRA_TEXT, text)
}

/** Where notes go: a list of the house, by the [name] that the page shows for it, which takes lines of [longest] letters; or an app. */
internal sealed interface Place {
    data class Listed(val list: HomeList, val name: String, val longest: Int) : Place

    data class App(val app: NotesApp) : Place
}

/**
 * Where notes go, by what is [chosen], which a copy carries, and what was [granted] with a finger on this phone, which none does, as
 * the [apps] of notes are there now: null when nowhere, where nobody chose, where only a copy did, and while the apps are not known.
 * A list of the house holds only while the house is on, and allowed for the same app that has the list.
 */
internal fun placeOf(chosen: Choices, granted: Grants, apps: List<NotesApp>?): Place? {
    val to = granted.notes ?: return null
    return when (val notes = chosen.notes) {
        null, "" -> null
        HOUSE_LIST -> {
            val list = to.list
            val title = to.title
            if (list == null || title == null || granted.house != to.by || Group.House !in chosen) null else Place.Listed(HomeList(list, title), to.name ?: title, to.longest.coerceIn(1, LONGEST_NOTE))
        }
        else -> apps?.firstOrNull { it.app == notes && it.signed == to.by && to.list == null }?.let { Place.App(it) }
    }
}

/**
 * What is left of where notes go: of what is [chosen] and of what was [granted], with the [house] on and allowed for the app of the
 * list, as the [apps] of notes are there now, by their signatures; null as long as nobody has looked. A grant holds only for what is
 * still chosen, whoever has changed that. Where the house is off, or the app gone, or come back with another signature, nothing is
 * left of either: it was not a copy that brought the choice, and nobody has to choose again what is not there. A choice that only a
 * copy has stays, and is said: it is made again with a finger, here.
 */
internal fun keptNotes(chosen: String?, granted: NotesTo?, house: Boolean, apps: List<Signed>?): Pair<String?, NotesTo?> {
    val to = granted ?: return chosen to null
    return when {
        to.list != null -> when {
            chosen != HOUSE_LIST -> chosen to null
            house -> chosen to to
            else -> "" to null
        }
        chosen != to.by.app -> chosen to null
        apps == null || to.by in apps -> chosen to to
        else -> "" to null
    }
}

/**
 * What the source of the lists says of itself that a note has to know before any touch: that it [refuses] this myGlass, that it
 * does not let it in or does not [allows] notes yet, and whether it [writes] them at all, as one from before them does not.
 */
internal data class Gate(val refuses: Boolean = false, val allows: Boolean = true, val writes: Boolean = true)

/** The same, from what is known of the house: until its source has said whether it writes notes, it may. */
internal fun gateOf(house: Housed): Gate = Gate(
    refuses = house.said == Said.Refuses,
    allows = house.said != Said.Off && house.said != Said.NotSetUp && house.notes != Notes.Off,
    writes = house.notes != Notes.None && house.said != Said.Older && house.said != Said.Newer,
)

/**
 * What the page says of the lists of the house: nothing, the lists, that its app does not allow them yet, that it is from before them,
 * or that it does not let myGlass in at all yet, or is not ready ([Closed]): there the lists come after the house, whose own line
 * says what to do, and a chosen one is said to wait for it.
 */
internal enum class NoteHouse { None, Lists, Shut, Update, Closed }

/**
 * The same, by the [line] of the house, what its source said of [notes], and the [lists] it gave last: only while the house is on, as
 * a list is for the same app that has the house. Before the source has said anything of notes there may be lists, which are asked.
 */
internal fun noteHouse(line: HouseLine, notes: Notes?, lists: Lists?): NoteHouse = when (line) {
    HouseLine.Shut -> NoteHouse.Closed
    HouseLine.On -> when (notes) {
        Notes.None -> NoteHouse.Update
        Notes.Off -> NoteHouse.Shut
        Notes.On, null -> if (lists?.outcome == Outcome.NotAllowed) NoteHouse.Shut else NoteHouse.Lists
    }
    HouseLine.Absent, HouseLine.UpdateIt, HouseLine.Free, HouseLine.Copied, HouseLine.Silent, HouseLine.Outdated, HouseLine.UpdateMe, HouseLine.Refuses -> NoteHouse.None
}

/**
 * Whether the page is to say that where notes go was [chosen] in a copy, which brings no grant: only where nothing was [granted] here
 * for it, and it can be chosen here, as the [house] and the [apps] of notes are now.
 */
internal fun copiedNotes(chosen: String?, granted: NotesTo?, house: NoteHouse, apps: List<String>?): Boolean = when (chosen) {
    null, "" -> false
    HOUSE_LIST -> granted == null && (house == NoteHouse.Lists || house == NoteHouse.Shut)
    else -> granted == null && apps?.contains(chosen) == true
}

/**
 * Where notes went in a copy, as the page says it ([copiedNotes]): [homeList] for the lists of a house, and an app of notes by its name,
 * as it is among the [apps]; null where it is not.
 */
internal fun copiedTo(chosen: String?, apps: List<NotesApp>?, homeList: String): String? =
    if (chosen == HOUSE_LIST) homeList else apps?.firstOrNull { it.app == chosen }?.label

/**
 * Whether there is somewhere to choose for notes: an app of notes among the [apps], or the lists of the [house], also where its app
 * does not allow them yet. Without, nobody is offered to choose, and the page has nothing to say of them.
 */
internal fun choosable(apps: Int, house: NoteHouse): Boolean = apps > 0 || house == NoteHouse.Lists || house == NoteHouse.Shut

/**
 * The lists that the page has a chip for: those that the house gave ([shown]) where it lets them be written in; where it does not, the
 * one that is chosen ([place]), lit as it is. A choice with nothing lit looks broken, and where notes go changes only with a finger.
 */
internal fun listChips(house: NoteHouse, shown: List<Place.Listed>, place: Place?): List<Place.Listed> =
    if (house == NoteHouse.Lists) shown else listOfNotNull(place as? Place.Listed)

/**
 * Whether the page has "A list at home", which is no choice but opens the app of the house, where its lists are allowed: only where
 * they are not, and no list is chosen. For the one that is, the row of the search says that the house does not allow it yet, and opens it.
 */
internal fun opensHouse(house: NoteHouse, place: Place?): Boolean = house == NoteHouse.Shut && place !is Place.Listed

/** What the page says under the chips of the notes. */
internal enum class NotesSays {
    /** Where notes went in a copy, which brings no grant: it is chosen again. */
    Copied,

    /** What a touch on the row does, toward the list that is chosen. */
    List,

    /** Where the house is to let that list be written in. */
    ListShut,

    /** That the house is to be updated to write in that list. */
    ListUpdate,

    /** That the house does not let myGlass in yet, or is not ready, and its line on the page is where that changes. */
    ListClosed,

    /** What the app of notes that is chosen receives. */
    App,

    /** That there is no row more. */
    Nowhere,

    /** That the house has no list yet, where its lists are allowed, and that one is made there. */
    NoLists,

    /** Where the house is to allow its lists, and the chip that opens it. */
    Shut,

    /** That the house is to be updated for its lists. */
    Update,
}

/**
 * What the page says under the chips, where notes go to [place], as the [house] is and whether a copy brought a choice ([copied]): what
 * the copy had, and one sentence for where notes go. Of a list that the house does not let them be written in it says where that
 * changes, and not what a touch would do there. Where they go nowhere, and the house gave its lists and has none ([listless]), that
 * there is none yet: no list among the chips, and "No extra row" said nothing of why.
 */
internal fun notesSays(place: Place?, house: NoteHouse, copied: Boolean, listless: Boolean = false): List<NotesSays> {
    val lists = when (house) {
        NoteHouse.Shut -> NotesSays.Shut
        NoteHouse.Update -> NotesSays.Update
        NoteHouse.None, NoteHouse.Lists, NoteHouse.Closed -> null
    }
    return listOfNotNull(
        NotesSays.Copied.takeIf { copied },
        when (place) {
            is Place.Listed -> when (house) {
                NoteHouse.Shut -> NotesSays.ListShut
                NoteHouse.Update -> NotesSays.ListUpdate
                NoteHouse.Closed -> NotesSays.ListClosed
                NoteHouse.None, NoteHouse.Lists -> NotesSays.List
            }
            is Place.App -> NotesSays.App
            null -> (if (listless && house == NoteHouse.Lists) NotesSays.NoLists else NotesSays.Nowhere).takeIf { lists == null && !copied }
        },
        lists.takeIf { place !is Place.Listed },
    )
}

/**
 * Whether where notes go waits for a finger, which the row of their group on the page does not say while it is closed: a choice that
 * a copy brought ([copied]), or a list chosen ([place]) that the [house] does not let them be written in now. Not where nothing is
 * chosen: there a house that does not allow its lists is as it is for who writes in none.
 */
internal fun notesWait(place: Place?, house: NoteHouse, copied: Boolean): Boolean = notesSays(place, house, copied).any {
    it == NotesSays.Copied || it == NotesSays.ListShut || it == NotesSays.ListUpdate || it == NotesSays.ListClosed
}

/** The names that the page shows for [lists], in their order: as they are called, and one called as one before it with a number. */
internal fun namesOf(lists: List<HomeList>): List<String> {
    val used = HashSet<String>()
    return lists.map { list ->
        val name = told(list.title, NAME) ?: list.title
        var shown = name
        var number = 1
        while (!used.add(shown.lowercase())) shown = "$name (${++number})"
        shown
    }
}

/**
 * Where the notes of the search go, and how they get there: a list of the house, through the app that has it, or an app of notes,
 * which opens with the text. Which one is chosen with a finger on the page of the search ([choose]): the choice goes with the others
 * into a copy, and what was allowed, which list it is and its name, into a file that goes nowhere.
 *
 * The house is asked for its lists only for that page, and after a note came back for a list that is gone; and for a note only with
 * a touch on its row. All this happens in [screen], as what the house does.
 */
internal class NoteDoor(
    private val context: Context,
    private val choices: Remembered<Choices>,
    private val grants: Remembered<Grants>,
    private val house: House,
    line: StateFlow<HouseLine>,
    private val screen: CoroutineScope,
) {
    private val found = MutableStateFlow<List<NotesApp>?>(null)
    private val listed = MutableStateFlow<Lists?>(null)

    /** Held while the choice and what is allowed are written: in between one would be there without the other. */
    private val writing = Mutex()

    /** The lines that may have gone to a list a moment ago, which no other touch sends: in memory only. */
    val recent = Recent()

    /** The apps of notes of this phone, as they were last seen; null before that. */
    val apps: StateFlow<List<NotesApp>?> get() = found

    /** The lists of the house as the page last asked for them; null before that. */
    val lists: StateFlow<Lists?> get() = listed

    /** What was allowed with a finger on this phone. */
    val granted: StateFlow<Grants> get() = grants.now

    /** What the source of the lists says of itself, for the row of a note. */
    val gate: StateFlow<Gate> = house.now.map(::gateOf).distinctUntilChanged().stateIn(screen, SharingStarted.Eagerly, Gate())

    /** What the source of the house has said of notes: nothing yet, that it has none, that they are off there, or on. */
    val said: StateFlow<Notes?> = house.now.map { it.notes }.distinctUntilChanged().stateIn(screen, SharingStarted.Eagerly, house.now.value.notes)

    /** Whether there is somewhere to choose for notes now: see [choosable]. */
    val offers: StateFlow<Boolean> = combine(found, line, said) { apps, line, notes ->
        choosable(apps?.size ?: 0, noteHouse(line, notes, null))
    }.distinctUntilChanged().stateIn(screen, SharingStarted.Eagerly, false)

    /** Where a touch on the row of a note sends what is typed; null where there is no such row: see [placeOf]. */
    val writes: StateFlow<Place?> = combine(choices.now, grants.now, found, gate) { chosen, granted, apps, gate ->
        placeOf(chosen, granted, apps)?.takeIf { it is Place.App || gate.writes }
    }.stateIn(screen, SharingStarted.Eagerly, null)

    init {
        screen.launch {
            // Before the files are read everything seems to be as at the start, and nothing is to follow from that.
            choices.known()
            grants.known()
            combine(choices.now, grants.now, found) { _, _, _ -> }.collect { writing.withLock { settle() } }
        }
    }

    /** Looks which apps of notes there are: Android is asked, and none of them. */
    suspend fun look() {
        val there = withContext(Dispatchers.IO) {
            runCatching { notesApps() }.onFailure { Log.w("myGlass", "The apps of notes can't be listed: ${it.javaClass.simpleName}") }.getOrNull()
        } ?: return
        found.value = there
    }

    /**
     * Asks the house for its lists: for the page, when it opens and when somebody comes back to it; there a list that was chosen and
     * has another name by now has it here too, and one that is gone is chosen no more. For the [row] of a note whose list is gone
     * nothing changes but what the page will show: the row is under a finger.
     */
    suspend fun ask(row: Boolean = false) {
        val lists = house.lists()
        listed.value = lists
        if (lists.outcome != Outcome.Ok || row) return
        writing.withLock {
            val to = grants.known().notes?.takeIf { it.list != null } ?: return@withLock
            val at = lists.lists.indexOfFirst { it.id == to.list }
            if (at < 0) {
                choices.change { it.copy(notes = "") }
                choices.known()
                grants.change { it.copy(notes = null) }
            } else {
                val now = lists.lists[at]
                val name = namesOf(lists.lists)[at]
                if (now.title != to.title || name != to.name || lists.longest != to.longest) grants.change { it.copy(notes = to.copy(title = now.title, name = name, longest = lists.longest)) }
            }
            grants.known()
        }
    }

    /** From now on notes go to this [place], or nowhere: as only a finger says, on the page of the search. */
    fun choose(place: Place?) {
        screen.launch {
            writing.withLock {
                // To somewhere: what is allowed first; to nowhere: the choice first. If myGlass stops in the middle, notes go nowhere.
                when (place) {
                    null -> {
                        choices.change { it.copy(notes = "") }
                        choices.known()
                        grants.change { it.copy(notes = null) }
                        grants.known()
                    }
                    is Place.Listed -> {
                        val by = grants.known().house ?: return@launch
                        grants.change { it.copy(notes = NotesTo(by, place.list.id, place.list.title, place.name, place.longest)) }
                        grants.known()
                        choices.change { it.copy(notes = HOUSE_LIST) }
                        choices.known()
                    }
                    is Place.App -> {
                        grants.change { it.copy(notes = NotesTo(place.app.signed)) }
                        grants.known()
                        choices.change { it.copy(notes = place.app.app) }
                        choices.known()
                    }
                }
            }
        }
    }

    /** The house writes [text] in the list of [place], for one touch on its row, and [heard] is told how that ended. */
    fun note(place: Place.Listed, text: String, heard: (Noted) -> Unit) = house.note(place.list, text) { noted ->
        if (noted.outcome == Outcome.Changed) screen.launch { ask(row = true) }
        heard(noted)
    }

    /** That app, with the text, for one touch on its row: only while it is signed as it was when it was chosen. */
    fun open(app: NotesApp, text: String): Intent? = app.takeIf { context.packageManager.signs(it.signed) }?.note(text)

    /** The house takes back the line that came with [undo], for one touch on Annulla. */
    fun unnote(undo: String, heard: (Noted) -> Unit) = house.unnote(undo, heard)

    /** Writes what is left of the choice and of what was allowed. */
    private fun settle() {
        val chosen = choices.now.value
        val granted = grants.now.value
        val house = granted.house != null && granted.house == granted.notes?.by && Group.House in chosen
        val (choice, grant) = keptNotes(chosen.notes, granted.notes, house, found.value?.map { it.signed })
        if (grant != granted.notes) grants.change { it.copy(notes = grant) }
        if (choice != chosen.notes) choices.change { it.copy(notes = choice) }
    }

    /**
     * The apps of notes on this phone, by their names, as Android says them: it wakes none of them. Android gives only the activities
     * that are on now, and of those one that any app may open; what [android.content.pm.ActivityInfo.enabled] says is the manifest,
     * not what the app has turned on since.
     */
    private fun notesApps(): List<NotesApp> {
        val packages = context.packageManager
        fun takers(intent: Intent) = packages.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            .mapNotNull { it.activityInfo }.filter { it.exported && it.permission == null }.map { Taker(it.packageName, it.name, intent.action!!) }
        val created = takers(Intent(CREATE_NOTE))
        val sent = takers(Intent(Intent.ACTION_SEND).setType("text/plain"))
        val candidates = sent.mapTo(HashSet()) { it.app }
        val notes = inNotes(candidates)
        return notesApps(created, sent, notes::contains, context.packageName).mapNotNull { taker ->
            val info = runCatching { packages.getPackageInfo(taker.app, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())) }.getOrNull()
                ?: return@mapNotNull null
            val by = info.signingInfo?.signingCertificateHistory?.lastOrNull()?.let { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toHexString() }
                ?: return@mapNotNull null
            val label = info.applicationInfo?.loadLabel(packages)?.let { told(it, NAME) } ?: taker.app
            NotesApp(Signed(taker.app, by), label, taker.activity, taker.action)
        }.sortedBy { it.label.lowercase() }
    }

    /**
     * What [inNotes] found last, and for which packages: the list of F-Droid is in the APK, and is the same as long as myGlass runs. So
     * the search that opens reads its 251 KB again only where another app takes a text.
     */
    @Volatile
    private var inNotesLast: Pair<Set<String>, Set<String>>? = null

    /** Which of these packages F-Droid has among its apps of notes. Without its list there are none, and only those that make a note are left. */
    private fun inNotes(packages: Set<String>): Set<String> {
        inNotesLast?.let { (asked, found) -> if (asked == packages) return found }
        return try {
            val note = wordsOf(NOTES)
            context.assets.open("fdroid.tsv").bufferedReader().useLines { lines -> readListed(lines, italian = false, android = Int.MAX_VALUE) { it in packages } }
                .filter { listed -> listed.it.kinds.any { kind -> kind.names.first().words == note } }.mapTo(HashSet()) { it.it.id }
                .also { inNotesLast = packages to it }
        } catch (e: IOException) {
            Log.w("myGlass", "The list of the apps to download can't be read: ${e.javaClass.simpleName}")
            emptySet()
        }
    }
}
