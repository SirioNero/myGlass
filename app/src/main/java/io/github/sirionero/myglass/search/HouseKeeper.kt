package io.github.sirionero.myglass.search

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/** By this Android finds the apps that have things for the search, and by this one of them shows one of its things: docs/SOURCES.md. */
internal const val SOURCE = "io.github.sirionero.myglass.SOURCE"
private const val OPEN = "io.github.sirionero.myglass.source.OPEN"

/** The name of an app is written among other words, and none needs more of it. */
private const val NAME = 40

/**
 * Which app has the [house], and whether somebody has allowed here that it is asked. The search looks there only while both
 * hold: the choice, which is one of the [choices] and goes with them into a copy, and what was allowed with a finger on this
 * phone, for this app with this signature, which is in a file that goes nowhere.
 *
 * Which apps there are is asked of Android, and wakes none of them. All this happens in [screen], as what the house does.
 */
internal class Keeper(
    private val context: Context,
    private val choices: Remembered<Choices>,
    private val grants: Remembered<Grants>,
    private val house: House,
    private val screen: CoroutineScope,
) {
    /** The app, as Android was last asked: there may be none. */
    private class Seen(val app: HouseApp?)

    private val seen = MutableStateFlow<Seen?>(null)

    /** Held while the choice and what is allowed are written: in between one would be there without the other. */
    private val writing = Mutex()
    private var looking: Job? = null

    /** One for each app and its authority, as long as this process lives: what was asked of it is still on its threads, whatever is turned off and on. */
    private val doors = HashMap<Pair<Signed, String>, SourceDoor>()

    /** Its app was opened, for something that only the person can do there. */
    private var away = false

    val line: StateFlow<HouseLine> = combine(seen, choices.now, grants.now, house.now) { seen, chosen, granted, now ->
        houseLine(seen?.app, Group.House in chosen, granted.house == seen?.app?.signed, now.said)
    }.stateIn(screen, SharingStarted.Eagerly, HouseLine.Absent)

    /** What Android calls that app. */
    val label: String get() = seen.value?.app?.label.orEmpty()

    /** Which app it is, by who signs it; null for none. */
    val signed: Signed? get() = seen.value?.app?.signed

    init {
        screen.launch {
            // Before the files are read everything seems to be as at the start, and nothing is to follow from that.
            choices.known()
            grants.known()
            combine(choices.now, grants.now) { _, _ -> }.collect { writing.withLock { settle() } }
        }
    }

    /** Looks which app it is by now. */
    fun look() {
        if (looking?.isActive != true) looking = screen.launch { find() }
    }

    /**
     * The screen is back. Who comes from that app may have changed there what it was opened for: that it lets myGlass in, or that it
     * lets it write in its lists, which only a hello says.
     */
    fun back() {
        if (!away) return
        away = false
        screen.launch {
            find()
            if (line.value == HouseLine.Shut) {
                house.knock()
            } else {
                house.hurry()
                if (house.now.value.notes == Notes.Off) house.greet()
            }
        }
    }

    /**
     * Somebody turns it [on] or off, with a finger. It is asked at once whether it lets myGlass in: if it doesn't yet, that can
     * only be changed over there, and [shut] is told.
     */
    fun turn(on: Boolean, shut: () -> Unit) {
        screen.launch {
            writing.withLock {
                if (on) {
                    val app = seen.value?.app?.takeIf { it.door != null } ?: return@launch
                    grants.change { it.copy(house = app.signed) }
                    grants.known()
                }
                choices.change { it.with(Group.House, on) }
                choices.known()
                settle()
            }
            if (!on) return@launch
            val said = house.knock()
            if (said == Said.Off || said == Said.NotSetUp) shut()
        }
    }

    /** What opens that app, as from the list of all of them. */
    fun app(): Intent? = seen.value?.app?.let { context.packageManager.getLaunchIntentForPackage(it.signed.app) }?.also { away = true }

    /** What shows there the thing with this [id]; or what opens the app, when it has just said that the person is wanted there. */
    fun open(id: String): Intent? {
        val signed = seen.value?.app?.signed?.takeIf(context.packageManager::signs) ?: return null
        return if (house.now.value.after[id]?.first == Outcome.Refused) app() else Intent(OPEN).setPackage(signed.app).putExtra("id", id)
    }

    /** What shows there the room with this [id]: the same, for a room (docs/SOURCES.md, "Opening"). */
    fun openRoom(id: String): Intent? {
        val signed = seen.value?.app?.signed?.takeIf(context.packageManager::signs) ?: return null
        return Intent(OPEN).setPackage(signed.app).putExtra("room", id)
    }

    private suspend fun find() {
        val apps = withContext(Dispatchers.IO) {
            runCatching { sources() }.onFailure { Log.w("myGlass", "Nobody says who has a house: ${it.javaClass.simpleName}") }.getOrNull()
        } ?: return
        writing.withLock {
            seen.value = Seen(keeps(apps, grants.known().house))
            choices.known()
            settle()
        }
    }

    /** Writes what is left of the choice and of what was allowed, and has the app asked, or none. */
    private fun settle() {
        val chosen = Group.House in choices.now.value
        val granted = grants.now.value.house
        val app = seen.value?.app
        // Until the phone was looked at nobody knows that the app is gone.
        val left = held(if (seen.value == null) granted else app?.signed, chosen, granted)
        if (left.granted != granted) grants.change { it.copy(house = left.granted) }
        if (left.chosen != chosen) choices.change { it.with(Group.House, left.chosen) }
        house.open(if (left.granted != null && app?.door != null) door(app.signed, app.door) else null)
    }

    private fun door(app: Signed, authority: String) = doors.getOrPut(app to authority) { SourceDoor(context, app, authority) { screen.launch { look() } } }

    /** The apps on this phone that could have it, the known ones first. */
    private fun sources(): List<HouseApp> {
        val packages = context.packageManager
        val doors = packages.queryIntentContentProviders(Intent(SOURCE), PackageManager.ResolveInfoFlags.of(0))
            .mapNotNull { it.providerInfo }.filter { it.exported }.associate { it.packageName to it.authority.substringBefore(';') }
        val own = packages.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
            .signingInfo?.signingCertificateHistory?.lastOrNull()?.let { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toHexString() }
        return (knownSources + doors.keys.sorted()).distinct().mapNotNull { name ->
            val app = try {
                packages.getApplicationInfo(name, PackageManager.ApplicationInfoFlags.of(0)).takeIf { it.enabled }
            } catch (_: PackageManager.NameNotFoundException) {
                null
            } ?: return@mapNotNull null
            val signed = trusted(name, context.packageName, own) { packages.signs(Signed(name, it)) } ?: return@mapNotNull null
            HouseApp(signed, told(app.loadLabel(packages), NAME) ?: name, doors[name])
        }
    }
}
