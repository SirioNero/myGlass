package io.github.sirionero.myglass.search

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.security.MessageDigest

/** How long the search may take to find the app of the house, after a yes for Plancia: Android says it at once. */
private const val KEEPER_TIME = 3_000L

/**
 * The apps of the family on this phone ([Kin]), and the card that offers to add them to the search: one for the whole process,
 * as both MainActivity have the same phone, and one that comes again shows the card that was out. Who is there Android says,
 * and what myCar has its door; nobody else is asked anything. Which apps the card was shown for is in a file that goes into no
 * copy and into no backup: on another phone it is asked again.
 */
internal class Family private constructor(private val context: Context) {
    private val search = context.search
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val asked = Remembered(File(context.noBackupFilesDir, "asked.json"), Asked.serializer(), Asked(), scope)

    /** myCar as it was last seen: its name, its door and what that said; Plancia, and by which certificate Xonos is trusted. */
    private class Seen(val car: Car? = null, val house: House? = null, val music: Signed? = null)
    private class Car(val label: String, val door: KinDoor?, val hello: CarHello?)
    private class House(val signed: Signed, val label: String, val door: Boolean)

    private val seen = MutableStateFlow(Seen())
    private var looking: Job? = null
    private var again = false
    private var knock = false

    /** One for each authority, as long as this process lives: what was asked of it is still on its thread. */
    private val doors = HashMap<Pair<Signed, String>, KinDoor>()

    /** In the debug, the family that the Preview invents: there myCar is never trusted, and Plancia and Xonos are not on the emulators. */
    private val invented = MutableStateFlow<Invented?>(null)

    class Invented(val apps: List<KinApp>, val services: List<CarService>)

    /** Those of the family that are on this phone, in its order, and what each can do. */
    val apps: StateFlow<List<KinApp>> = combine(seen, invented, search.players.all, search.players.granted, search.choices.now) { seen, invented, players, granted, chosen ->
        invented?.apps ?: buildList {
            seen.car?.let { car -> carCan(car.door != null, car.hello)?.let { add(KinApp(Kin.Car, car.label, it)) } }
            seen.house?.let { house -> houseCan(house.door, Group.House in chosen, granted.house == house.signed)?.let { add(KinApp(Kin.House, house.label, it)) } }
            players?.firstOrNull { it.app == Kin.Music.app && it.signed == seen.music }?.let { player ->
                musicCan(listed = true, on = search.players.isOn(player))?.let { add(KinApp(Kin.Music, player.label, it)) }
            }
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** The services that myCar has on, as its door said them: for the card. */
    val services: List<CarService> get() = invented.value?.services ?: seen.value.car?.hello?.services.orEmpty()

    /** The card that is out, by those it is about; null when there is none. */
    var card by mutableStateOf<List<KinApp>?>(null)
        private set

    /** A yes has turned them on: its button says so for a moment, before the card goes. */
    var added by mutableStateOf(false)
        private set

    /** After the yes, Plancia wants its own page, where the person lets myGlass in: it opens once the card has gone. */
    private var page = false

    /**
     * Looks again at who is there: Android, and the door of myCar, which answers at once but wakes myCar where it sleeps. So the
     * Home knocks there only while the card may still come for it ([always] false); the page, and a yes, always.
     */
    fun look(always: Boolean = true) {
        if (always) knock = true
        if (looking?.isActive == true) {
            again = true
            return
        }
        looking = scope.launch {
            do {
                again = false
                val knocks = knock || Kin.Car.app !in asked.known().apps
                knock = false
                // Not the house that the search keeps: that would knock at its door, and here nobody is asked anything.
                search.players.look()
                seen.value = withContext(Dispatchers.IO) { runCatching { find(knocks) }.onFailure { Log.w("myGlass", "The family can't be looked at: ${it.javaClass.simpleName}") }.getOrNull() } ?: Seen()
            } while (again)
        }
    }

    /** Waits for what [look] is finding: who the card is about now, never asked before. */
    suspend fun toAsk(): List<KinApp> {
        looking?.join()
        return toAsk(apps.value, asked.known())
    }

    fun show(about: List<KinApp>) {
        if (about.isEmpty()) return
        added = false
        page = false
        card = about
    }

    /** The card goes, whichever way: nobody it was about is asked again by itself. What is to open after it, opens. */
    fun leave() {
        val about = card ?: return
        asked.change { it.after(about) }
        card = null
        added = false
        if (page) {
            page = false
            search.keeper.app()?.let { app -> runCatching { context.startActivity(app.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
    }

    /** The yes: each of those the card is about is turned on as its switch in the page does. */
    fun yes() {
        val about = card ?: return
        if (invented.value == null) {
            for (turn in turns(about)) when (turn) {
                Turn.Car -> scope.launch {
                    seen.value.car?.door?.allow(true)
                    look()
                }
                // As its switch in the page, once the search knows its app as the page does.
                Turn.House -> scope.launch {
                    search.keeper.look()
                    withTimeoutOrNull(KEEPER_TIME) { search.keeper.line.first { search.keeper.signed?.app == Kin.House.app } } ?: return@launch
                    search.keeper.turn(true) { page = card != null }
                }
                is Turn.Player -> search.players.all.value?.firstOrNull { it.app == turn.app }?.let { search.players.turn(it, true) }
            }
        }
        added = true
    }

    /** The icon of a [service] of myCar, [side] pixels large; null for none. Away from the screen. */
    suspend fun icon(service: CarService, side: Int): Bitmap? = seen.value.car?.door?.icon(service, side)

    /**
     * In the debug only, for the Preview: the family as if those [named] were there ("car", "house", "music"), myCar with three
     * services, and the card about them out at once; [done] with its yes said.
     */
    fun invents(named: List<String>, done: Boolean) {
        val apps = named.mapNotNull { name -> INVENTED.firstOrNull { it.kin.name.equals(name, ignoreCase = true) } }
        invented.value = Invented(apps, INVENTED_SERVICES)
        show(toAdd(apps))
        added = done
    }

    /** Who is there, as Android says; and what the door of myCar says, if it [knocks] there, or else what it said last. */
    private suspend fun find(knocks: Boolean): Seen {
        val packages = context.packageManager
        val own = packages.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
            .signingInfo?.signingCertificateHistory?.lastOrNull()?.let { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toHexString() }
        fun trusted(app: String): Signed? {
            val info = try {
                packages.getApplicationInfo(app, PackageManager.ApplicationInfoFlags.of(0)).takeIf { it.enabled }
            } catch (_: PackageManager.NameNotFoundException) {
                null
            } ?: return null
            // Only one that is opened from the list of the apps, as the person knows it.
            if (packages.getLaunchIntentForPackage(info.packageName) == null) return null
            return kinTrusted(app, context.packageName, own) { packages.signs(Signed(app, it)) }
        }
        fun label(app: String, or: String) = told(packages.getApplicationInfo(app, PackageManager.ApplicationInfoFlags.of(0)).loadLabel(packages), KIN_NAME) ?: or
        val car = trusted(Kin.Car.app)?.let { signed ->
            val door = KinDoor.of(context, signed.app)?.let { authority -> synchronized(doors) { doors.getOrPut(signed to authority) { KinDoor(context, signed, authority) } } }
            Car(label(signed.app, "myCar"), door, if (knocks) door?.hello() else seen.value.car?.takeIf { it.door === door }?.hello)
        }
        // Of Plancia only whether it has the door of a source, as Android says: it is not asked.
        val house = trusted(Kin.House.app)?.let { signed ->
            val door = packages.queryIntentContentProviders(Intent(SOURCE).setPackage(signed.app), PackageManager.ResolveInfoFlags.of(0)).any { it.providerInfo?.exported == true }
            House(signed, label(signed.app, "Plancia"), door)
        }
        return Seen(car, house, trusted(Kin.Music.app))
    }

    companion object {
        @Volatile
        private var only: Family? = null

        /** The family, if this process has it already. */
        val there: Family? get() = only

        /** The welcome of the first time was there in this life of the process: who has just met myGlass is not asked more. */
        @Volatile
        var welcomed = false

        private val INVENTED = listOf(KinApp(Kin.Car, "myCar", Can.Answer), KinApp(Kin.House, "Plancia", Can.Answer), KinApp(Kin.Music, "Xonos", Can.Answer))
        private val INVENTED_SERVICES = listOf(CarService("spotify", "Spotify", false, null), CarService("cinema:raiplay.it", "RaiPlay", true, null), CarService("deezer", "Deezer", false, null))

        fun of(context: Context): Family = only ?: synchronized(this) { only ?: Family(context.applicationContext).also { only = it } }
    }
}
