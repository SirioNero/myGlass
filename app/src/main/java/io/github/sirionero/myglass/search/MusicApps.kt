package io.github.sirionero.myglass.search

import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Process
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong

/** What the music apps offer who wants to look for something in them, as Android names it. */
internal const val BROWSED = "android.media.browse.MediaBrowserService"

/** No longer than this, the name of an app on its line. */
private const val LABEL = 40

/**
 * A music or video app of the phone that somebody may look for something in: who it is, by the certificate it is signed with
 * ([signed]), the class of the service through which other apps look in it, if it has one ([service]), its name, the activity that
 * it opens to look for words itself, if it has one ([searches]), the page of its own results that it opens, if it is one of
 * [RESULTS_AT] ([results]), the activity that plays at once what it finds first for some words ([playsFrom]), and what it plays,
 * as [VIDEOS] says ([medium]). Nothing of it is asked of the app: all of it Android says. Where a service of myCar answers for it
 * ([car], carRows), a touch asks myCar through its door, and the app nothing; a service without its app on the phone is a row of
 * its own, as myCar is the app that answers ([signed] is that of myCar, and the name that of the service).
 */
internal data class PlayerApp(
    val signed: Signed,
    val service: String?,
    val label: String,
    val searches: String?,
    val results: OwnResults? = null,
    val playsFrom: String? = null,
    val medium: Medium = Medium.Music,
    val car: CarService? = null,
) {
    val app: String get() = signed.app

    /** What its row is known by among the others: its package; for a service of myCar without its app, that service. */
    val key: String get() = if (car != null && car.app != app) "$CAR_ROW${car.id}" else app

    /** Whether a touch on its name opens it on its own results: then it is never asked anything. */
    val opens: Boolean get() = results != null

    /** Whether it may be asked, and say what it found: it has a service for that, and it does not open on its own results. */
    val browses: Boolean get() = service != null && !opens

    /**
     * The app, open on its own results of [words], or else on its own search of them: that is the app's own, as it is when somebody
     * looks there.
     */
    fun search(words: String): Intent? = results?.let {
        Intent(Intent.ACTION_VIEW, Uri.parse(resultsFor(it.address, words))).setComponent(ComponentName(app, it.activity))
    } ?: searches?.let {
        Intent(MediaStore.INTENT_ACTION_MEDIA_SEARCH).setComponent(ComponentName(app, it)).putExtra(SearchManager.QUERY, words)
    }

    /**
     * The app, told to play at once what it finds first for [words], as Android says that a music app is (any kind of thing:
     * a song, a record, who made it). Null where it does not take that.
     */
    fun play(words: String): Intent? = playsFrom?.let {
        Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setComponent(ComponentName(app, it))
            .putExtra(SearchManager.QUERY, words).putExtra(MediaStore.EXTRA_MEDIA_FOCUS, ANY_MEDIA)
    }
}

/** What is looked for when it is not known whether it is a song, a record or who made them, as Android says it. */
private const val ANY_MEDIA = "vnd.android.cursor.item/*"

/**
 * The music apps that let somebody look for something in them, those that are on, and what they said: in the memory only, and
 * only for the words that are typed now. One is on where it was turned on with a finger on this phone ([turn]), and only as long as
 * it is the same app ([look]). Until somebody touches its name under what is typed, nothing reaches it, and myGlass does not even
 * connect to it ([ask]).
 */
internal class MusicApps(
    private val context: Context,
    private val choices: Remembered<Choices>,
    private val grants: Remembered<Grants>,
    private val scope: CoroutineScope,
) {
    private val links = PlayerLinks(context)
    private val launcher = context.getSystemService(LauncherApps::class.java)
    val covers = PlayerCovers(context)
    private val found = MutableStateFlow<List<PlayerApp>?>(null)
    private val refusing = MutableStateFlow<Set<String>>(emptySet())
    private val said = MutableStateFlow<List<Reply>>(emptyList())
    private val asking = MutableStateFlow<Playing?>(null)
    private val times = AtomicLong()
    private val turning = Mutex()

    /**
     * Held by who changes what the apps said, and by who reads an answer of one: between a look at whether that has its place and
     * what is read of it, nobody turns the app off, nor changes the words.
     */
    private val answering = Any()

    /** The apps that can be asked, as they were last seen, by their names; null before that. */
    val all: StateFlow<List<PlayerApp>?> get() = found

    /** What was allowed with a finger on this phone. */
    val granted: StateFlow<Grants> get() = grants.now

    /**
     * Those that refused, or could not look for anything, since myGlass started: by their packages. One that did not answer in time
     * is not among them.
     */
    val refused: StateFlow<Set<String>> get() = refusing

    /** What the apps that were asked said, for the words that they were asked: all of them for the same words. */
    val replies: StateFlow<List<Reply>> get() = said

    /** The song that a touch has asked for, on its way to play. */
    val playing: StateFlow<Playing?> get() = asking

    /** A song of [app] asked for with a touch, by its [id]. */
    class Playing(val app: String, val id: String)

    /**
     * Looks at which apps are there, and what is left of those turned on: of one that is gone, can be opened no more, or has
     * come back with another signature, nothing. Android is asked, and none of them.
     */
    suspend fun look() {
        val there = withContext(Dispatchers.IO) {
            runCatching { musicApps() }.onFailure { Log.w("myGlass", "The music apps can't be listed: ${it.javaClass.simpleName}") }.getOrNull()
        } ?: return
        turning.withLock {
            val chosen = choices.known().players
            val allowed = grants.known().players
            val (keep, holds) = keptPlayers(there.map { it.signed }, chosen, allowed)
            if (holds != allowed) {
                grants.change { it.copy(players = holds) }
                grants.known()
            }
            if (keep != chosen) {
                choices.change { it.copy(players = keep) }
                choices.known()
            }
        }
        found.value = there
    }

    /**
     * Turns the search in [app] on or off, as only a finger does on the page of the search. What it said that it would not let
     * itself be searched is forgotten: it is asked again. Off, it is let go at once: what it is asked stops, what it said goes with
     * its covers, and of what it says after that nothing is read.
     */
    fun turn(app: PlayerApp, on: Boolean) {
        synchronized(answering) {
            refusing.update { it - app.app }
            if (!on) {
                said.update { it.turnedOff(app.app) }
                links.forget(app.app)
                covers.keep(shownCovers())
            }
        }
        scope.launch {
            turning.withLock {
                // On: the grant first, off: the choice first. If myGlass stops in the middle, what is left is off.
                if (on) {
                    grants.change { now -> now.copy(players = now.players.filter { it.app != app.app } + app.signed) }
                    grants.known()
                    choices.change { it.copy(players = it.players + app.app) }
                    choices.known()
                } else {
                    choices.change { it.copy(players = it.players - app.app) }
                    choices.known()
                    grants.change { now -> now.copy(players = now.players.filter { it.app != app.app }) }
                    grants.known()
                }
            }
        }
    }

    /** Whether [app] can be asked now: it was turned on with a finger here, as it is. */
    fun isOn(app: PlayerApp): Boolean = app.app in choices.now.value.players && app.signed in grants.now.value.players

    /**
     * Asks [app] for what was [typed], for one touch on its row: nothing goes to it before. What it says goes under its row, and
     * with other words it goes. One that opens on its own results is never asked. One that did not answer in time is asked once
     * more by itself ([askAgain]), and meanwhile its row still says that it is asked. One that a service of myCar answers for is
     * asked through the door of myCar ([askCar]): [opens] is told, on the main thread, the page of results of one that opens there.
     */
    fun ask(app: PlayerApp, typed: String, opens: (page: String) -> Unit = {}) {
        val car = app.car
        if (car != null) return askCar(app, car, askedFor(typed), opens)
        if (!isOn(app) || !app.browses) return
        val words = askedFor(typed)
        val asked = times.incrementAndGet()
        synchronized(answering) { said.update { it.with(words, app.app, Heard.Asking, asked) } }
        seek(app, words, asked, again = true)
    }

    /** The question to myCar that is asked now: by the key of its row, and when; null for none. One at a time. */
    @Volatile private var carAsked: Pair<String, Long>? = null
    private var carAsking: Job? = null

    /**
     * Asks the [service] of myCar for [words], with a touch on the row of [app]: a question at a time, as its door takes them, and
     * one that is still asked for another row is let go. The same row touched again while it is asked, or with its songs under it,
     * for the same words, asks nothing ([asksDoor]): the wait goes on, and what came stays. Its songs come under the row, with their
     * covers, which myCar gives; or the row says why not. myCar not ready, or without the service: it is asked again what it answers
     * for, and the rows are what that says. Then, and stopped, the row says again what it said before its touch, and what came under
     * it from the touch stays ([allShown]): also for the one let go by another row. One that opens on its results ([Manner.Opens])
     * opens the page that the door says, at once, with [opens].
     */
    private fun askCar(app: PlayerApp, service: CarService, words: String, opens: (page: String) -> Unit) {
        val family = Family.there ?: return
        synchronized(answering) {
            if (!said.value.asksDoor(app.key, words, service.answers)) return
            val asked = times.incrementAndGet()
            // The one asked before, of another row, is stopped by this one at the door: its row says again what it said before its
            // touch, and what came under it from the touch stays, as gone it would have this row come up under the finger (stopped).
            carAsked?.let { (key, old) -> if (key != app.key) said.update { it.stopped(key, old) } }
            said.update { it.with(words, app.key, Heard.Asking, asked) }
            carAsked = app.key to asked
            carAsking?.cancel()
            carAsking = scope.launch {
                val door = family.doorFound()
                val answer = door?.search(service, words, asked)
                if (answer == null) door?.stop()
                val trouble = answer?.trouble
                if (door == null || trouble?.hellosAgain == true) family.helloAgain()
                synchronized(answering) {
                    // Only for a question that is still asked: one let go meanwhile has its row as before its touch already.
                    if (!said.value.stillAsked(app.key, asked)) return@launch
                    if (carAsked?.second == asked) carAsked = null
                    val heard = carHeard(answer)
                    val page = answer?.page
                    when {
                        // Without its door myCar is gone, and so are its rows once it is asked again: this one is as before the touch.
                        door == null -> said.update { now -> now.filter { it.app != app.key || it.asked != asked } }
                        !service.answers && heard is Heard.Songs && page != null -> {
                            said.update { now -> now.filter { it.app != app.key || it.asked != asked } }
                            context.mainExecutor.execute { opens(page) }
                        }
                        // Its songs, an error, nothing in time; or nothing for this row, a stop, myCar off or not knowing the service:
                        // then the row says again what it said before the touch, and what came under it from the touch stays (allShown).
                        else -> {
                            said.update { it.answered(app.key, asked, heard) }
                            if (heard is Heard.Songs) covers.read(Kin.Car.app, heard.songs.mapNotNull { it.cover }, CAR_COVER_TIME, "*/*")
                        }
                    }
                }
            }
        }
    }

    /** The question to myCar that is asked now is let go: other words, or the search goes. Its row is again as before the touch. */
    private fun carStop() {
        val (key, asked) = carAsked ?: return
        carAsked = null
        carAsking?.cancel()
        said.update { now -> now.filter { it.app != key || it.asked != asked || it.heard != Heard.Asking } }
        Family.there?.door?.stop()
    }

    private fun seek(app: PlayerApp, words: String, asked: Long, again: Boolean) {
        links.seek(app, words) { heard ->
            // Let go, by who doesn't wait for it any more: what it was for is gone already.
            if (heard == null) return@seek
            val more = synchronized(answering) {
                // Nor is anything read of an answer that has no place any more: the words are others, or the app was turned off.
                if (!said.value.awaits(app.app, asked)) return@seek
                if (again && askAgain(heard)) return@synchronized true
                said.update { it.answered(app.app, asked, heard) }
                refusing.update { it.after(app.app, heard) }
                if (heard is Heard.Songs) covers.read(app.app, heard.songs.mapNotNull { it.cover })
                false
            }
            if (more) seek(app, words, asked, again = false)
        }
    }

    /**
     * Has [app] play the [track] that it found: with a touch on its row. What was on its way to play before is let go. [after] is
     * told, on the thread of the connection, whether it plays, or null when another song was asked for in the meantime.
     */
    fun play(app: PlayerApp, track: Track, after: (played: Boolean?) -> Unit) {
        if (!isOn(app) || app.service == null) return
        val one = Playing(app.app, track.id)
        asking.value = one
        links.play(app, track.id) { played ->
            asking.compareAndSet(one, null)
            after(played)
        }
    }

    /** The words are now those [typed]: what was said for others goes, and what is still asked for them is let go. */
    fun keep(typed: String) {
        val words = askedFor(typed)
        synchronized(answering) {
            if (said.value.all { it.words == words }) return
            carStop()
            said.update { now -> now.filter { it.words == words } }
            links.forget()
            covers.keep(shownCovers())
        }
    }

    /**
     * The search is closed, and kept: what the apps said stays, for when it is found again, and what is still asked is let go
     * ([paused]), myCar told so at its door. Nobody is there to wait for it, nor for an app to be asked once more by itself.
     */
    fun pause() {
        synchronized(answering) {
            carStop()
            said.update { it.paused() }
            links.forget()
        }
    }

    /** Nobody looks any more: all that the apps said goes, and what is still asked is let go. A song on its way to play goes on. */
    fun drop() {
        synchronized(answering) {
            carStop()
            said.value = emptyList()
            links.forget()
            covers.keep(emptySet())
        }
    }

    /** The covers of the songs that the apps said, as it is now. */
    private fun shownCovers(): Set<String> =
        said.value.flatMap { reply -> (reply.heard as? Heard.Songs)?.songs.orEmpty().mapNotNull { it.cover } }.toSet()

    /**
     * The apps of this phone that let others look in them, and can be opened ([offered]), and those of [RESULTS_AT] that open on their
     * own results, as Android says: which, and what each is. The music first, then the videos, each by name.
     */
    private fun musicApps(): List<PlayerApp> {
        val packages = context.packageManager
        val services = packages.queryIntentServices(Intent(BROWSED), PackageManager.ResolveInfoFlags.of(0)).mapNotNull { it.serviceInfo }
        val browsed = services.map { Browsed(it.packageName, it.name, it.open, opens(it.packageName)) }
        val offered = offered(browsed, context.packageName)
        // Those of RESULTS_AT that no service lets anybody look in are there for their results alone, if they can be opened.
        val known = RESULTS_AT.keys.filter { app -> offered.none { it.app == app } && app != context.packageName && opens(app) }
        val all: List<Pair<String, String?>> = offered.map { Pair<String, String?>(it.app, it.service) } + known.map { Pair<String, String?>(it, null) }
        return all.mapNotNull { (app, service) ->
            val by = packages.signer(app) ?: return@mapNotNull null
            val info = services.firstOrNull { it.packageName == app && it.name == service }?.applicationInfo ?: packages.infoOf(app) ?: return@mapNotNull null
            val results = packages.resultsIn(app)
            if (service == null && results == null) return@mapNotNull null
            val label = told(info.loadLabel(packages), LABEL) ?: app
            val medium = if (app in VIDEOS) Medium.Video else Medium.Music
            PlayerApp(Signed(app, by), service, label, packages.searchIn(app), results, packages.playsIn(app), medium)
        }.sortedWith(compareBy<PlayerApp>({ it.medium }, { it.label.lowercase() }))
    }

    private fun PackageManager.infoOf(app: String) = runCatching { getApplicationInfo(app, PackageManager.ApplicationInfoFlags.of(0)) }.getOrNull()

    /**
     * The activity of [app] that plays at once what it finds first for some words, as Android says, one that any app may open: the
     * same that its own search would be, if it has one.
     */
    private fun PackageManager.playsIn(app: String): String? =
        queryIntentActivities(Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).setPackage(app), PackageManager.ResolveInfoFlags.of(0))
            .mapNotNull { it.activityInfo }.firstOrNull { it.exported && it.permission == null }?.name

    /**
     * Whether [app] has a screen to be opened from, as the list of the apps looks for one: in this profile, where its service is
     * found. What goes wrong here is not a no: the apps are not looked at this time.
     */
    private fun opens(app: String): Boolean = launcher.getActivityList(app, Process.myUserHandle()).isNotEmpty()

    /**
     * One that any app may connect to: myGlass holds no permission that it could ask for. Android gives only those that are on now;
     * what [ServiceInfo.isEnabled] says is the manifest, not what the app has turned on since.
     */
    private val ServiceInfo.open: Boolean get() = exported && permission == null

    /** The certificate that the app is signed with now, as a hash; null for one signed by more than one, which says no single one. */
    private fun PackageManager.signer(app: String): String? = runCatching {
        val info = getPackageInfo(app, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())).signingInfo
        info?.takeUnless { it.hasMultipleSigners() }?.signingCertificateHistory?.lastOrNull()?.let { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toHexString() }
    }.getOrNull()

    /** The activity of [app] that looks for the words that it is given, as Android says: with them, it is the app that looks. */
    private fun PackageManager.searchIn(app: String): String? =
        queryIntentActivities(Intent(MediaStore.INTENT_ACTION_MEDIA_SEARCH).setPackage(app), PackageManager.ResolveInfoFlags.of(0))
            .mapNotNull { it.activityInfo }.firstOrNull { it.exported && it.permission == null }?.name

    /**
     * The page of its own results that [app] opens, if it is one of [RESULTS_AT]: at the first of its addresses that Android says an
     * activity of it opens, one that any app may open. Android is asked with its package, and with words that are nobody's.
     */
    private fun PackageManager.resultsIn(app: String): OwnResults? = RESULTS_AT[app].orEmpty().firstNotNullOfOrNull { address ->
        val page = Intent(Intent.ACTION_VIEW, Uri.parse(resultsFor(address, "music"))).setPackage(app)
        queryIntentActivities(page, PackageManager.ResolveInfoFlags.of(0)).mapNotNull { it.activityInfo }
            .firstOrNull { it.exported && it.permission == null }?.let { OwnResults(address, it.name) }
    }
}
