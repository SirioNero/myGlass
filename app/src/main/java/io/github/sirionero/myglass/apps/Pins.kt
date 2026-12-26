package io.github.sirionero.myglass.apps

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.util.AtomicFile
import android.util.DisplayMetrics
import android.util.Log
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.SettingsStore
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.home.LARGEST_ICON
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.Undo
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Plates
import io.github.sirionero.myglass.ui.Keeps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt

/**
 * What is kept of a shortcut that is on the Home, to show it as it was also when Android can't be asked: while another
 * Home is the default one, or before its profile is open.
 *
 * @param from the name of its app
 * @param off why it doesn't open, in the words of its app; null while it opens
 * @param changed when Android says that it last changed: its picture is read again when that is another time
 * @param drawn whether it has a picture of its own, in the folder beside the file
 * @param whole whether that picture is on all the 108 units of an adaptive icon, to be cut to any shape; one that isn't
 * has its own outline, as the icon of an old app
 * @param stamp another one each time the picture is, or is drawn another way: see [pinTurned]
 * @param name its longer name, where it has another one than the [label] under its icon
 * @param spared whether it is kept though the Home doesn't hold it, and is seen nowhere: see [sparedPins]
 * @param taken whether it is kept because a hand, that has taken it away from the Home, can put it back: see [takenPins]. It
 * is in the file for the next time that myGlass starts, when nobody can: then it is let go
 */
@Serializable
data class PinRecord(
    val label: String,
    val from: String = "",
    val off: String? = null,
    val changed: Long = 0,
    val drawn: Boolean = false,
    val whole: Boolean = false,
    val stamp: Long = 0,
    val name: String? = null,
    val spared: Boolean = false,
    val taken: Boolean = false,
)

/**
 * The picture of a shortcut as Android gave it, before any theme cuts it: see [PinRecord.whole]. [mono] is its drawing alone,
 * where it has one for Android to colour: for the menu of its app, and not kept with the picture.
 */
private class Flat(val bitmap: Bitmap, val whole: Boolean, val mono: Drawable? = null)

/** A shortcut that is not on the Home, or not yet: in the menu of its app, in the fingers, or asked for and waiting for a yes. */
private class Draft(val record: PinRecord, val flat: Flat?)

/** What Android holds for this Home, by key, and the profiles that it answered for. */
private class Told(val pinned: Map<String, ShortcutInfo>, val asked: Set<String>)

/** Where the Home that is in use is: the page in view, and the cells it has measured, if it has. */
class Seat(val page: () -> Int, val grid: () -> CellGrid?)

/**
 * What the apps asked to have on the Home, and the actions carried there out of their menus: Android calls them pinned
 * shortcuts, and this is the one place that talks to it about them. On the Home each is an icon like those of the apps
 * (see [pinKey]), and here it becomes an [AppEntry] for whoever draws one, moves it or looks for it.
 *
 * Android is the one that knows them: it gives them only to the default Home, and it is told every time which ones the
 * Home still holds. What it no longer has leaves the Home. While it can't be asked they stay where they are, with the
 * name and the picture kept here: in a file of their own, and not with the settings, which a copy takes to other
 * phones where no app has made them. Names and ids never go in the log: they may be those of a person.
 *
 * Android is told to let go of one only when it is seen to leave the Home. One that is missing when myGlass starts
 * went with settings that could not be read: it is spared, kept here and pinned there, and searched for nowhere, so
 * that a copy can still put it back ([sparedPins]). So is, while the Home is being changed, one that a hand has taken
 * away and can put back ([takenPins]): what the Home holds and what it can hold again are asked in one breath ([Undo.seen]).
 */
class Pins(private val context: Context, private val apps: Apps, private val scope: CoroutineScope) {
    private val launcher = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val store: SettingsStore get() = context.myGlass.store
    private val undo: Undo get() = context.myGlass.undo
    private val file = AtomicFile(File(context.filesDir, "pins.json"))
    private val folder = File(context.filesDir, "pins")

    /** One at a time: what Android is told, what the Home holds and what is kept here change together. */
    private val lock = Mutex()
    private val again = Channel<Unit>(Channel.CONFLATED)

    /** Those on the Home, as they were last read, those that are spared, and those that a hand can put back; null until the file is. */
    private val kept = MutableStateFlow<Map<String, PinRecord>?>(null)

    /** Whether Android and the Home were made to agree since myGlass started: see [settle]. */
    private var settled = false

    /** One for each key, the last that was read: whoever read one lets go of that one alone, by its stamp. See [forget]. */
    private val drafts = ConcurrentHashMap<String, Draft>()
    private val stamps = AtomicLong()

    /** The drafts that the Home has to show: what is in the fingers. */
    private val carried = MutableStateFlow<Map<String, PinRecord>>(emptyMap())
    private val profiles = ConcurrentHashMap<Long, UserHandle>()
    private val returns = MutableSharedFlow<Unit>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** The tile of what went on the Home while another app was in front, until a Home is back to show where it is. */
    private val waiting = AtomicReference<String?>(null)

    /** The side, in pixels, of what is seen of a picture that is kept: enough for an icon of the Home, as large as one can be chosen. */
    private val seen = (LARGEST_ICON * context.resources.displayMetrics.density).roundToInt().coerceIn(144, 320)

    private val shown = MutableStateFlow<Map<String, AppEntry>>(emptyMap())

    /** Every one that the Home can show now, by its key: those that are on it, and what is in the fingers on its way there. */
    val entries: StateFlow<Map<String, AppEntry>> get() = shown

    /** Those on the Home, for who looks for one by its name. */
    val onHome: StateFlow<List<AppEntry>> = combine(kept, apps.all) { saved, _ ->
        saved.orEmpty().mapNotNull { (key, record) -> if (record.spared || record.taken) null else entry(key, record) }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** A Home is in view again, and something went on it while another app was in front: see [arrived]. */
    val returned: SharedFlow<Unit> get() = returns

    /**
     * The Home that the user last did something on. Until there is one, when Android started myGlass only to ask, the page
     * in view is the one that the Home opens on.
     */
    @Volatile
    var seat = Seat({ store.settings.value.home.first }, { null })

    init {
        scope.launch(Dispatchers.IO) {
            for (ask in again) runCatching { settle() }.onFailure { Log.w(TAG, "The shortcuts of the Home could not be looked after: ${it.javaClass.simpleName}") }
        }
        // Whatever puts one on the Home or takes it away, Android is told; and once nobody can put it back. The first time is when myGlass starts.
        scope.launch {
            combine(store.settings.map { held(it.home.apps) }.distinctUntilChanged(), undo.steps.map { held(it.apps) }.distinctUntilChanged()) { _, _ -> }.collect { refresh() }
        }
        scope.launch(Dispatchers.IO) { kept.filterNotNull().collect { write(it) } }
        // An app that changes may have another icon, which is in the badge of its shortcuts.
        scope.launch { combine(kept, apps.all) { _, _ -> }.collect { show() } }
    }

    /**
     * Says what there is to show now. Whoever calls it, and from whatever thread, what is said last is what was read last:
     * something picked up is there before the frame that draws it in the fingers.
     */
    private fun show() = synchronized(shown) {
        shown.value = (kept.value.orEmpty() + carried.value).mapNotNull { (key, record) -> entry(key, record)?.let { key to it } }.toMap()
    }

    /**
     * What the icons of the shortcuts are kept under ([pinArt]), of those pictures that somebody may still ask for: on the
     * Home, or taken away and still to be put back, in a menu or in a question, in the fingers. One that is spared is seen nowhere.
     */
    internal fun arts(): Set<String> = buildSet {
        for ((key, record) in kept.value.orEmpty()) if (!record.spared) add(pinArt(key, record.stamp))
        for ((key, draft) in drafts) add(pinArt(key, draft.record.stamp))
        for ((key, record) in carried.value) add(pinArt(key, record.stamp))
    }

    private fun held(keys: Collection<String>): Set<String> = keys.filterTo(LinkedHashSet(), ::isPin)

    /** Something may have changed: the default Home, a profile, the shortcuts of an app. */
    fun refresh() {
        again.trySend(Unit)
    }

    /** An app has changed its shortcuts: only those with one here matter. */
    internal fun changed(packageName: String) {
        if (kept.value.orEmpty().keys.any { it.startsWith("$packageName/") }) refresh()
    }

    /** Something went on the Home, in this tile, while another app was in front: also a widget that an app asked for. */
    fun arrive(tile: String) = waiting.set(tile)

    /**
     * A Home is back in view: another one may have been the default meanwhile, or this one is again. And it hears now of
     * what arrived while it was away, not before: the Home button, which brings it back, sends it to the page that it
     * opens, and it is from there that it goes to the page of what is new.
     */
    fun back() {
        refresh()
        if (waiting.get() != null) returns.tryEmit(Unit)
    }

    /** The tile of what arrived, for the Home that is in view: one alone is told, and once. */
    fun arrived(): String? = waiting.getAndSet(null)

    /** Whether Android answers about shortcuts now: it does only to the Home that the phone uses. */
    fun hosts(): Boolean = runCatching { launcher.hasShortcutHostPermission() }.getOrDefault(false)

    private fun user(profile: Long): UserHandle? = profiles[profile] ?: runCatching { users.getUserForSerialNumber(profile) }.getOrNull()?.also { profiles[profile] = it }

    private fun serial(user: UserHandle): Long = users.getSerialNumberForUser(user)

    private fun key(info: ShortcutInfo): String = pinKey(info.`package`, info.id, serial(info.userHandle))

    private fun entry(key: String, record: PinRecord): AppEntry? {
        val pin = pinOf(key) ?: return null
        val user = user(pin.profile) ?: return null
        return AppEntry(key, pin.packageName, user, record.label, Pinned(pin.id, record.from, record.off, record.stamp, record.name ?: record.label), apps.edition(pin.packageName))
    }

    /** The icon of the app that a shortcut comes from, among those of the phone: the one that opens it, if it says which. */
    private fun appOf(packageName: String, user: UserHandle): AppEntry? = apps.all.value?.firstOrNull { it.component.packageName == packageName && it.user == user }

    private fun appName(packageName: String, user: UserHandle): String = appOf(packageName, user)?.label
        ?: runCatching { launcher.getApplicationInfo(packageName, 0, user)?.loadLabel(context.packageManager)?.toString()?.trim() }.getOrNull()?.ifEmpty { null }
        ?: packageName

    /**
     * The profiles that Android answers for now: one that is locked or paused says nothing, and what it has waits. Never the
     * private space, which nothing of goes on the Home.
     */
    private fun open(): List<UserHandle> = runCatching {
        launcher.profiles.filter { users.isUserUnlocked(it) && !users.isQuietModeEnabled(it) && !launcher.isPrivate(it) }
    }.getOrDefault(emptyList())

    /** The shortcuts that Android has for this Home of the kinds in [flags], or null when it gives none to a Home that is not the default one. */
    private fun ask(flags: Int = LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED): Told? {
        if (!hosts()) return null
        val pinned = HashMap<String, ShortcutInfo>()
        val asked = HashSet<String>()
        for (user in open()) {
            // Nothing from one that was locked a moment ago, or when the Home is another one by now.
            val found = runCatching { launcher.getShortcuts(LauncherApps.ShortcutQuery().setQueryFlags(flags), user) }.getOrNull() ?: continue
            val serial = serial(user)
            asked += serial.toString()
            for (one in found) pinned[pinKey(one.`package`, one.id, serial)] = one
        }
        return Told(pinned, asked)
    }

    /** Tells Android all the shortcuts of an app that the Home holds: see [toPin]. False when it would not listen. */
    private fun pin(whose: String, ids: List<String>): Boolean {
        val user = whose.substringAfterLast('#').toLongOrNull()?.let(::user) ?: return false
        return try {
            launcher.pinShortcuts(whose.substringBeforeLast('#'), ids, user)
            true
        } catch (e: RuntimeException) {
            Log.w(TAG, "Android was not told of the shortcuts of ${whose.substringBeforeLast('#')}: ${e.javaClass.simpleName}")
            false
        }
    }

    /**
     * Makes Android and the Home agree, and what is kept here follow them. Android is told what the Home holds; what it
     * doesn't have then is gone, with its app or because the app took it away, and leaves the Home; of the others the
     * name, the picture and whether they open are read again where they changed. What the Home lost while myGlass was
     * not running is not let go: see [sparedPins]. Nor is what a hand can put back: see [takenPins].
     */
    private suspend fun settle() = lock.withLock {
        val (home, steps) = undo.seen()
        val held = held(home.apps)
        val taken = takenPins(steps.apps, held)
        val read = kept.value ?: read()
        // This comes first: the file has to say so before the one of the settings no longer has them, or, should myGlass end
        // there, they would be taken for lost and spared for good.
        val saved = read.mapValues { (key, record) -> if (key in taken) record.copy(taken = true) else record }
        kept.value = saved
        val spared = sparedPins(saved.mapValues { it.value.spared }, held, first = !settled, taken + saved.filterValues { it.taken }.keys)
        if (!settled && spared.isNotEmpty()) Log.w(TAG, "${spared.size} of the shortcuts that were on the Home are not there, and are spared")
        var lost = emptySet<String>()
        var told = ask()
        if (told != null) {
            val wrong = toPin(held, told.pinned.keys, told.asked, spared + taken)
            var all = true
            for ((whose, ids) in wrong) all = pin(whose, ids) && all
            if (wrong.isNotEmpty()) told = ask()
            // Told only in part, it may still have what it could not be asked to keep.
            if (told != null && all) lost = lostPins(held, told.pinned.keys, told.asked)
            if (lost.isNotEmpty()) {
                Log.i(TAG, "Android no longer has ${lost.size} of the shortcuts of the Home")
                store.changeHome { home -> home.without { it in lost } }
            }
        }
        val now = HashMap<String, PinRecord>()
        val (after, left) = undo.seen()
        val on = held(after.apps)
        for (key in on + takenPins(left.apps, on)) {
            val draft = drafts[key]
            val before = saved[key]?.copy(spared = false) ?: draft?.let { save(key, it) }
            val info = told?.pinned?.get(key)
            (if (info != null) read(key, info, before) else before)?.let { now[key] = it.copy(taken = key !in on) }
        }
        // One that Android has no more is nobody's to spare.
        val gone = told?.let { lostPins(spared, it.pinned.keys, it.asked) }.orEmpty()
        for (key in spared - gone) if (key !in now) saved[key]?.let { now[key] = it.copy(spared = true) }
        kept.value = now
        // Only now: if this stopped half way, the next one is still the first.
        settled = true
        // The pictures of those that are gone.
        val names = now.keys.mapTo(HashSet(), ::name)
        folder.listFiles()?.forEach { if (it.name !in names) it.delete() }
    }

    /** What Android says of a shortcut now, with the picture read again only when it says that something changed. */
    private fun read(key: String, info: ShortcutInfo, before: PinRecord?): PinRecord {
        val from = appName(info.`package`, info.userHandle)
        val label = pinLabel(info.shortLabel, info.longLabel) ?: before?.label ?: from
        val name = pinName(info.shortLabel, info.longLabel)?.takeIf { it != label }
        val off = if (info.isEnabled) null else pinOff(info.disabledMessage)
        if (before == null) {
            val asked = flat(info)
            return save(key, Draft(PinRecord(label, from, off, changed(info, asked), stamp = stamp(null), name = name), asked.getOrNull()))
        }
        // Turned off or on again it is another icon, though its picture is the same: what has drawn it draws it again.
        val turned = if (pinTurned(before.off, off)) stamp(before) else before.stamp
        val still = before.copy(label = label, from = from, off = off, changed = info.lastChangedTimestamp, stamp = turned, name = name)
        if (before.changed == still.changed && (!still.drawn || picture(key).exists())) return still
        // Android could not be asked now: the picture of before stays, with its time, and it is asked for again.
        val flat = flat(info).getOrElse { return still.copy(changed = before.changed) }
        // The same picture as before is the same icon: what has drawn it has nothing to do again.
        if (still.drawn && flat != null && still.whole == flat.whole && same(picture(key), flat.bitmap)) return still
        return save(key, Draft(still.copy(stamp = stamp(before)), flat))
    }

    private fun same(kept: File, now: Bitmap): Boolean = runCatching { BitmapFactory.decodeFile(kept.path)?.sameAs(now) }.getOrNull() == true

    /** Another one each time, and later than the one [before]: no two drafts have the same, whenever they were read. */
    private fun stamp(before: PinRecord?): Long = stamps.updateAndGet { maxOf(it + 1, System.currentTimeMillis(), (before?.stamp ?: 0) + 1) }

    /**
     * When a shortcut last changed, for what is kept of it once its picture was [asked] for: no time at all when Android
     * could not be asked, so that the next look finds it changed and asks again.
     */
    private fun changed(info: ShortcutInfo, asked: Result<Flat?>): Long = if (asked.isSuccess) info.lastChangedTimestamp else 0

    /** Keeps the picture of a draft with those of the Home, and gives what is to be kept of it. */
    private fun save(key: String, draft: Draft): PinRecord {
        val flat = draft.flat
        val to = picture(key)
        val drawn = flat != null && runCatching {
            folder.mkdirs()
            val new = File(folder, "${to.name}.new")
            new.outputStream().use { flat.bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, it) }
            // There whole, or not at all.
            new.renameTo(to)
        }.getOrDefault(false)
        if (!drawn) to.delete()
        return draft.record.copy(drawn = drawn, whole = flat?.whole == true)
    }

    /** The file of a picture. Not by its key, which can have a name in it: by a number made from the key. */
    private fun picture(key: String): File = File(folder, name(key))

    private fun name(key: String): String =
        MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).take(12).joinToString("") { "%02x".format(it) } + ".webp"

    /**
     * The picture that Android has for a shortcut, as it is before a theme draws it; null when it has none of its own,
     * one that can't be drawn, or only the address of one (see [pictureBy]). A failure when Android could not be asked at
     * all, as for a profile that closed a moment ago or a Home that is no longer the one of the phone: that is not a
     * shortcut without a picture, and whoever asked keeps what there was and asks again. It takes a moment, and it is
     * asked of Android: away from the main thread.
     */
    private fun flat(info: ShortcutInfo): Result<Flat?> {
        if (pictureBy(info.toString()) == PictureBy.Address) return Result.success(null)
        val density = maxOf(context.resources.displayMetrics.densityDpi, DisplayMetrics.DENSITY_XXHIGH)
        val drawable = try {
            launcher.getShortcutIconDrawable(info, density)
        } catch (e: RuntimeException) {
            Log.w(TAG, "The picture of a shortcut of ${info.`package`} could not be asked for: ${e.javaClass.simpleName}")
            return Result.failure(e)
        } ?: return Result.success(null)
        return Result.success(
            runCatching {
                val adaptive = drawable as? AdaptiveIconDrawable
                val side = if (adaptive != null) (seen * BLEED).roundToInt() else seen
                val out = createBitmap(side, side)
                val canvas = Canvas(out)
                for (layer in if (adaptive != null) listOf(adaptive.background, adaptive.foreground) else listOf(drawable)) {
                    val one = software(layer) ?: continue
                    one.setBounds(0, 0, side, side)
                    one.draw(canvas)
                }
                Flat(out, adaptive != null, software(adaptive?.monochrome))
            }.onFailure { Log.w(TAG, "A shortcut of ${info.`package`} has no picture: ${it.javaClass.simpleName}") }.getOrNull(),
        )
    }

    /** A picture that lives in the graphics memory can't be drawn on one that doesn't: a copy of it can. */
    private fun software(layer: Drawable?): Drawable? {
        val bitmap = (layer as? BitmapDrawable)?.bitmap ?: return layer
        if (bitmap.config != Bitmap.Config.HARDWARE) return layer
        return bitmap.copy(Bitmap.Config.ARGB_8888, false)?.let { BitmapDrawable(context.resources, it) }
    }

    /** The picture of a shortcut as an icon that IconArt can draw, or null when it has none of its own. */
    private fun drawable(key: String): Drawable? {
        val draft = drafts[key]
        val flat = draft?.flat ?: run {
            if (draft != null) return null
            val record = kept.value?.get(key)?.takeIf { it.drawn } ?: return null
            runCatching { BitmapFactory.decodeFile(picture(key).path) }.getOrNull()?.let { Flat(it, record.whole) }
        } ?: return null
        val picture = BitmapDrawable(context.resources, flat.bitmap)
        return if (flat.whole) AdaptiveIconDrawable(null, picture) else picture
    }

    /**
     * Draws a shortcut as the theme draws an icon, cut to [shape], with the icon of its app as a [badge]. One without a
     * picture of its own is the icon of its app, and that is enough to say whose it is.
     */
    internal fun draw(app: AppEntry, look: IconLook, plates: Plates, side: Int, shape: IconShape, badge: Boolean): Drawn {
        val own = drawable(app.key)
        // The icon of its app is small on it, or all there is.
        val wide = if (own == null) side else IconArt.badgeSide(side, look, shape)
        val mark = appOf(app.component.packageName, app.user)?.let { apps.drawable(it, wide) }
            ?: runCatching { launcher.getApplicationInfo(app.component.packageName, 0, app.user)?.loadIcon(context.packageManager) }.getOrNull()
        val marked = badge && own != null && mark != null
        var art = IconArt.of(own ?: mark ?: context.packageManager.defaultActivityIcon, look, side, shape, plates, marked, bare = !badge)
        if (marked) art = IconArt.badged(art, mark, look, shape, plates)
        if (app.pin?.off != null) art = IconArt.faded(art, look)
        return art
    }

    /**
     * Opens a shortcut, out of the rectangle of its [icon] as an app. One that its app has turned off says why, in the
     * words of the app when it has some. Android opens them only for the default Home.
     */
    internal fun start(app: AppEntry, icon: Rect?, options: Bundle?) {
        val pin = app.pin ?: return
        if (pin.off != null) return say(pin.off.ifEmpty { context.getString(R.string.pin_off, pin.from) })
        if (!hosts()) return say(context.getString(R.string.pin_needs_home))
        try {
            launcher.startShortcut(app.component.packageName, pin.id, icon, options, app.user)
            apps.opened.count(app)
        } catch (e: RuntimeException) {
            // Its profile is locked, or its app has just gone.
            context.sayNotOpened(e)
        }
    }

    private fun say(what: String) = Toast.makeText(context, what, Toast.LENGTH_LONG).show()

    /**
     * The actions of an app, or what an app asks to have on the Home, as icons that can be drawn, in the same order;
     * null for one that can't be. They are drafts: nothing of them is kept until one is on the Home, and whoever asked
     * says when it has [done] with them.
     */
    suspend fun drafts(of: List<ShortcutInfo>): List<AppEntry?> {
        val made = ConcurrentHashMap<String, Long>()
        try {
            return withContext(Dispatchers.IO) {
                of.map { info ->
                    // What an app of the private space asks to have on the Home is not even read: nothing of it goes there.
                    if (launcher.isPrivate(info.userHandle)) return@map null
                    runCatching {
                        val key = key(info)
                        val from = appName(info.`package`, info.userHandle)
                        val label = pinLabel(info.shortLabel, info.longLabel) ?: from
                        val name = pinName(info.shortLabel, info.longLabel)?.takeIf { it != label }
                        val off = if (info.isEnabled) null else pinOff(info.disabledMessage)
                        val asked = flat(info)
                        val flat = asked.getOrNull()
                        // It stays here for as long as the draft does.
                        flat?.bitmap?.held(Keeps.Icons)
                        val record = PinRecord(label, from, off, changed(info, asked), flat != null, flat?.whole == true, stamp(drafts[key]?.record ?: kept.value?.get(key)), name)
                        drafts[key] = Draft(record, flat)
                        made[key] = record.stamp
                        entry(key, record)
                    }.getOrNull()
                }
            }
        } catch (gone: CancellationException) {
            // Whoever asked went away meanwhile, and will never say that it has done with them.
            forget(made)
            throw gone
        }
    }

    /**
     * One of the drafts as a sign, to be beside those of a menu: its drawing alone, white, and as large as they look, [times] as
     * large as they are said ([io.github.sirionero.myglass.ui.besideWords]). Null for one that is a picture, and for one that has
     * none of its own.
     */
    suspend fun sign(app: AppEntry, times: Float): ImageBitmap? {
        val mono = (drafts[app.key]?.flat ?: return null).mono
        val long = (SIGN * times * context.resources.displayMetrics.density).roundToInt()
        return withContext(Dispatchers.Default) {
            runCatching { drawable(app.key)?.let { IconArt.sign(it, mono, long) } }.getOrNull()?.held(Keeps.Icons)?.asImageBitmap()
        }
    }

    /** One of the drafts is in the fingers: the Home has to draw it, from its next frame. */
    fun lift(app: AppEntry) {
        val record = drafts[app.key]?.record ?: return
        carried.update { it + (app.key to record) }
        show()
    }

    /**
     * These drafts are of no use any more to whoever read them. One that went on the Home meanwhile is kept first with
     * the others that are there, so that the Home never finds it missing between the two: also if it was taken away again,
     * and can be put back.
     */
    fun done(of: Collection<AppEntry?>) = forget(of.filterNotNull().mapNotNull { app -> app.pin?.let { app.key to it.stamp } }.toMap())

    /**
     * Lets go of some drafts: [theirs] has the key of each and the stamp it had when it was read, and only one that still
     * has that stamp goes. Under the same key another may have been read since, for somebody else: an app that asks twice
     * for the same shortcut, when the first question leaves the screen after the second has come. That one is not theirs
     * to take away, or the yes to the second would find nothing to add.
     */
    private fun forget(theirs: Map<String, Long>) {
        if (theirs.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            lock.withLock {
                val own = theirs.mapNotNull { (key, stamp) -> drafts[key]?.takeIf { it.record.stamp == stamp }?.let { key to it } }
                val saved = kept.value ?: read()
                val (home, steps) = undo.seen()
                val onHome = held(home.apps)
                val taken = takenPins(steps.apps, onHome)
                val more = own.filter { (key, _) -> key !in saved && (key in onHome || key in taken) }.map { (key, draft) -> key to save(key, draft).copy(taken = key in taken) }
                if (more.isNotEmpty()) kept.value = saved + more
                for ((key, draft) in own) drafts.remove(key, draft)
                carried.update { held -> held.filterNot { (key, record) -> theirs[key] == record.stamp } }
                show()
            }
        }
    }

    /**
     * The user said yes to what an app asked for, the shortcut that was read as [app]. Android pins it and the Home
     * takes it, on the page in view or on the first after it with room, as one thing for whoever settles the two: between
     * the yes to Android and the Home that holds it nobody must find it in one and not in the other. False when Android
     * has it no more to give: then nothing has changed.
     */
    suspend fun accept(request: LauncherApps.PinItemRequest, app: AppEntry): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            val draft = drafts[app.key] ?: return@withLock false
            val pinned = try {
                request.isValid && request.accept()
            } catch (e: RuntimeException) {
                Log.w(TAG, "Android didn't pin what ${app.component.packageName} asked for: ${e.javaClass.simpleName}")
                false
            }
            if (!pinned) return@withLock false
            kept.value = (kept.value ?: read()) + (app.key to save(app.key, draft))
            show()
            val tile = Tile(id = UUID.randomUUID().toString(), app = app.key)
            store.changeHome { it.add(tile, from = seat.page()) }
            arrive(tile.id)
            true
        }
    }

    /**
     * The shortcuts that a Home put back from a copy can have on this phone: those that Android holds for this Home, or
     * would give it, as the actions of the apps that are here. When it can't be asked, those that are on the Home now.
     */
    suspend fun here(): Set<String> = withContext(Dispatchers.IO) {
        val all = LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST
        ask(all)?.pinned?.keys ?: (kept.value ?: lock.withLock { kept.value ?: read() }).keys
    }

    private fun read(): Map<String, PinRecord> {
        val saved = try {
            GlassJson.decodeFromString(FILE, file.readFully().decodeToString())
        } catch (_: FileNotFoundException) {
            emptyMap()
        } catch (e: Exception) {
            // Not what went wrong with it, word for word: there are names in that file.
            Log.w(TAG, "pins.json can't be read, and what Android has is read again: ${e.javaClass.simpleName}")
            emptyMap()
        }
        kept.compareAndSet(null, saved)
        return saved
    }

    private fun write(all: Map<String, PinRecord>) {
        if (all.isEmpty() && !file.baseFile.exists()) return
        val out = runCatching { file.startWrite() }.getOrNull() ?: return
        runCatching {
            out.write(GlassJson.encodeToString(FILE, all).encodeToByteArray())
            file.finishWrite(out)
        }.onFailure {
            file.failWrite(out)
            Log.w(TAG, "pins.json can't be saved: ${it.javaClass.simpleName}")
        }
    }

    private companion object {
        const val TAG = "myGlass"

        /** How long the sign of an action is in a menu, in dp: the other signs there, of 20 dp, are drawn as large as this. */
        const val SIGN = 15

        /** Android's adaptive icons are drawn on 108 units, of which the middle 72 are seen. */
        const val BLEED = 108f / 72f
        val FILE = MapSerializer(String.serializer(), PinRecord.serializer())
    }
}
