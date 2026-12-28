package io.github.sirionero.myglass.apps

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.LauncherUserInfo
import android.content.pm.ShortcutInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.util.Log
import android.util.LruCache
import android.view.View
import android.widget.Toast
import androidx.compose.runtime.Immutable
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.glass.overPhoto
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Plates
import io.github.sirionero.myglass.theme.iconPlates
import io.github.sirionero.myglass.theme.turnedPlates
import io.github.sirionero.myglass.ui.Keeps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * One icon of the phone. The same app in the work profile is another one.
 *
 * Read again as it was, it is the same: what shows it is not made again. [edition] is how many times its package has
 * changed, since an update can bring another icon and nothing else that is seen here.
 *
 * What an app asked to have on the Home is one too, for all that shows an icon and moves it: then it has no [info], and
 * [pin] says what else there is to know of it. Its [component] has the package of its app, and no screen of it.
 */
@Immutable
class AppEntry private constructor(
    /** "package/class#profile": how the Home and the widgets remember it. For a shortcut, see [pinKey]. */
    val key: String,
    val component: ComponentName,
    val user: UserHandle,
    val label: String,
    val info: LauncherActivityInfo?,
    val pin: Pinned?,
    private val edition: Int,
    /** Of the private space, and only while that is open: see [PrivateSpace]. Nothing of it is counted, kept or written. */
    val secret: Boolean = false,
    /** Its name as a screen reader says it: for an app of another profile, as the work one, Android's words for that, with the name. */
    val spoken: String = label,
) {
    constructor(info: LauncherActivityInfo, serial: Long, label: String, edition: Int, secret: Boolean = false, spoken: String = label) :
        this("${info.componentName.flattenToString()}#$serial", info.componentName, info.user, label, info, null, edition, secret, spoken)

    /** A shortcut, by its [key]: the [edition] is that of its app, whose icon is in its badge. */
    constructor(key: String, packageName: String, user: UserHandle, label: String, pin: Pinned, edition: Int) :
        this(key, ComponentName(packageName, ""), user, label, null, pin, edition)

    /** What its picture is kept under, once drawn: another one when a shortcut has another picture. */
    internal val art: String get() = if (pin == null) key else pinArt(key, pin.stamp)

    override fun equals(other: Any?) =
        other is AppEntry && key == other.key && label == other.label && edition == other.edition && pin == other.pin && spoken == other.spoken

    override fun hashCode() = key.hashCode()
}

/**
 * What a shortcut on the Home is besides an icon with a name.
 *
 * @param id what its app calls it
 * @param from the name of its app
 * @param off why it doesn't open, when its app has turned it off, in the words of the app, which may be none; null
 * while it opens
 * @param stamp another one each time its picture changes
 * @param name its name where there is room for all of it: the one under the icon may be a shorter one
 */
data class Pinned(val id: String, val from: String, val off: String?, val stamp: Long, val name: String)

/** What Android says when a profile opens or closes, and when one comes or goes: from Android 15, which has the private space. */
private val PROFILES = listOf(
    Intent.ACTION_PROFILE_AVAILABLE,
    Intent.ACTION_PROFILE_UNAVAILABLE,
    Intent.ACTION_PROFILE_ACCESSIBLE,
    Intent.ACTION_PROFILE_INACCESSIBLE,
    Intent.ACTION_PROFILE_ADDED,
    Intent.ACTION_PROFILE_REMOVED,
)

class Apps(private val context: Context, private val scope: CoroutineScope) {
    private val launcher = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val profile by lazy { users.getSerialNumberForUser(Process.myUserHandle()) }
    private val list = MutableStateFlow<List<AppEntry>?>(null)

    /** By their size and not by their number: a phone with fine pixels has icons of 200 KB. An eighth of what an app may have. */
    private val icons = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount / 1024 + 1
    }
    private val reload = Channel<Unit>(Channel.CONFLATED)
    private val editions = ConcurrentHashMap<String, Int>()

    /** How large the icons of the Home are, as it says itself. */
    internal val sides = IconSides()

    /** What [profiles] said when the apps were read, or null if something could not be read. */
    @Volatile
    private var known: Any? = null

    /** In alphabetical order; null until they are read the first time. */
    val all: StateFlow<List<AppEntry>?> get() = list
    val opened = Opened(context, scope)

    /** What the apps asked to have on the Home. */
    val pins = Pins(context, this, scope)

    private val space = MutableStateFlow<PrivateSpace>(PrivateSpace.None)

    /** The private space, if the phone has one and Android shows it to this Home: read with the apps. See [PrivateSpace]. */
    val privateSpace: StateFlow<PrivateSpace> get() = space

    /** How many times a package has changed since myGlass started. */
    internal fun edition(packageName: String): Int = editions[packageName] ?: 0

    init {
        launcher.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = changed(*packageNames)
            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = changed(*packageNames)
            override fun onShortcutsChanged(packageName: String, shortcuts: List<ShortcutInfo>, user: UserHandle) = pins.changed(packageName)

            // From Android 16: the private space is to be seen while it is closed, or no longer.
            override fun onUserConfigChanged(info: LauncherUserInfo) {
                reload.trySend(Unit)
            }
        })
        // The private space opens and closes without any app changing, and may come or go: Android says so.
        if (Build.VERSION.SDK_INT >= 35) {
            val profiles = IntentFilter()
            for (one in PROFILES) profiles.addAction(one)
            context.registerReceiver(
                object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        reload.trySend(Unit)
                    }
                },
                profiles,
                Context.RECEIVER_NOT_EXPORTED,
            )
        }
        scope.launch(Dispatchers.IO) { for (ask in reload) list.value = read() }
        reload.trySend(Unit)
    }

    private fun changed(vararg packages: String) {
        packages.forEach { editions.merge(it, 1, Int::plus) }
        icons.snapshot().keys.filter { key -> packages.any { key.startsWith("$it/") } }.forEach(icons::remove)
        Sides.everywhere.forget(packages.map { "$it/" })
        reload.trySend(Unit)
        // An app that is gone takes its shortcuts with it.
        pins.refresh()
    }

    /**
     * Profiles can be locked or unlocked without any app changing. Asked each time the Home is back, while the app that
     * was open still goes away: the names of all the apps are not read again only to find them as they were.
     */
    fun refresh() {
        scope.launch(Dispatchers.IO) { if (known == null || profiles() != known) reload.trySend(Unit) }
        pins.back()
    }

    /**
     * All that the list depends on, besides the apps: the profiles, which are open, whether the private space is to be seen
     * while it is closed, and the language of the names.
     */
    private fun profiles(): Any? = runCatching {
        Pair(
            launcher.profiles.map { user -> listOf(user, users.isUserUnlocked(user), users.isQuietModeEnabled(user), launcher.hiddenWhenClosed(user)) },
            context.resources.configuration.locales,
        )
    }.getOrNull()

    private fun read(): List<AppEntry> {
        val order = Collator.getInstance()
        val now = profiles()
        var whole = true
        var privateUser: UserHandle? = null
        val all = launcher.profiles.flatMap { user ->
            // Its apps are not among the others: they have their own place at the end of the list, and only while it is open.
            if (launcher.isPrivate(user)) {
                privateUser = user
                return@flatMap emptyList()
            }
            val serial = users.getSerialNumberForUser(user)
            runCatching { launcher.getActivityList(null, user) }.onFailure { whole = false }.getOrDefault(emptyList())
                .map { it.label.toString().let { label -> AppEntry(it, serial, label, editions[it.componentName.packageName] ?: 0, spoken = spoken(label, user)) } }
        }.sortedWith { a, b -> order.compare(a.label, b.label) }
        val (read, spaceRead) = readSpace(privateUser, order)
        val before = space.value
        space.value = read
        // Of a space that has closed nothing is kept, not even the icons in the memory.
        if (before is PrivateSpace.Open && (read !is PrivateSpace.Open || read.user != before.user)) forget(before.apps)
        known = now.takeIf { whole && spaceRead }
        return all
    }

    /**
     * The private space, in the profile [user], if there is one: closed, nothing of it is read; open, its apps. With whether
     * all of it could be read: if not, it is read again the next time that the Home is back.
     */
    private fun readSpace(user: UserHandle?, order: Collator): Pair<PrivateSpace, Boolean> {
        if (user == null) return PrivateSpace.None to true
        val unlocked = runCatching { users.isUserUnlocked(user) }.getOrDefault(false)
        val quiet = runCatching { users.isQuietModeEnabled(user) }.getOrDefault(true)
        val hidden = launcher.hiddenWhenClosed(user)
        val names = spaceNames()
        if (spaceIs(there = true, unlocked, quiet, hidden) == SpaceIs.Open) {
            val serial = users.getSerialNumberForUser(user)
            val found = runCatching { launcher.getActivityList(null, user) }.getOrNull()
                // It may have closed meanwhile: then it is read again the next time that the Home is back.
                ?: return PrivateSpace.Closed(user, hidden, names) to false
            val apps = found.map { it.label.toString().let { label -> AppEntry(it, serial, label, editions[it.componentName.packageName] ?: 0, secret = true, spoken = spoken(label, user)) } }
                .sortedWith { a, b -> order.compare(a.label, b.label) }
            return PrivateSpace.Open(user, apps, launcher.spaceSettings(), hidden, names) to true
        }
        // Android says that it is no more closed at once, and that it is open once it has started it.
        return PrivateSpace.Closed(user, hidden, names, opening = !quiet) to true
    }

    /**
     * The name of an app of the profile of [user] as a screen reader says it: of another one than this, as the work one, with what Android
     * says of that profile, in the language of the phone, as it has the sign of it on its icon.
     */
    private fun spoken(label: String, user: UserHandle): String =
        if (user == Process.myUserHandle()) label else runCatching { context.packageManager.getUserBadgedLabel(label, user).toString() }.getOrDefault(label)

    /** The name of the private space in the language of the phone, and in English, which is also looked for with it. */
    private fun spaceNames(): List<String> {
        val english = runCatching {
            context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.ENGLISH) }).getString(R.string.private_space)
        }.getOrNull()
        return listOfNotNull(context.getString(R.string.private_space), english).distinct()
    }

    /** The icons of these [apps] go, from here and from where [Shaped] keeps them. */
    private fun forget(apps: List<AppEntry>) {
        val names = apps.map { "${it.art}|" }
        icons.snapshot().keys.filter { name -> names.any(name::startsWith) }.forEach(icons::remove)
        Shaped.forget(names)
        Sides.everywhere.forget(names)
    }

    /**
     * When Android was last asked to open the private space, by whatever asked: its row in the list, the list from A to Z or the
     * search; on the clock that goes on also while the phone sleeps. Null once Android has not taken the question. See [openSpace].
     */
    @Volatile
    var spaceAsked: Long? = null
        private set

    /**
     * Asks Android to open the private space, which asks first for its lock, or for that of the phone: false if it doesn't
     * take the question. Only the Home of the phone may, and only while it is in sight: that is when a finger has touched it.
     * That lock may be asked for on a page of its own, which stops the Home: who waits for it is said here, for all who ask
     * ([spaceAsked]), and the list or the search stay behind that page (home/SpaceRows.kt, Unlocking).
     */
    suspend fun openSpace(): Boolean {
        val user = (space.value as? PrivateSpace.Closed)?.user ?: return false
        val asked = SystemClock.elapsedRealtime().also { spaceAsked = it }
        return withContext(Dispatchers.IO) {
            runCatching { users.requestQuietModeEnabled(false, user) }
                .onFailure {
                    Log.w("myGlass", "Android has not opened the private space: ${it.javaClass.simpleName}")
                    // Then Android asks for nothing, and nothing is waited for.
                    if (spaceAsked == asked) spaceAsked = null
                }
                .also { reload.trySend(Unit) }
                .isSuccess
        }
    }

    /** As [openSpace], for who doesn't wait for the answer: what was found in the search, which goes away. */
    fun askForSpace() {
        scope.launch { openSpace() }
    }

    /** Closes the private space: its apps leave at once, without waiting for Android, which stops them. */
    fun closeSpace() {
        val open = space.value as? PrivateSpace.Open ?: return
        space.value = PrivateSpace.Closed(open.user, open.hidden, open.names)
        forget(open.apps)
        scope.launch(Dispatchers.IO) {
            runCatching { users.requestQuietModeEnabled(true, open.user) }
                .onFailure { Log.w("myGlass", "Android has not closed the private space: ${it.javaClass.simpleName}") }
            reload.trySend(Unit)
        }
    }

    /**
     * Whether this is the icon of myGlass itself, which is among the apps like every other: whoever made it the Home
     * looks for it there. Only in the profile it runs in: in another one it is another installation, with its own
     * settings, and opens as the other apps do.
     */
    private fun isThisApp(app: AppEntry): Boolean = isIconOf(app.key, context.packageName, profile)

    /**
     * Opens an app. Not myGlass itself, which is open already: started from its icon it would be a second
     * MainActivity, in a task of its own. In its place [itself] is called, to show the themes where the icon was
     * touched.
     *
     * With [icon], the rectangle of its icon in the window of [view], the app grows out of it. [quiet] for one whose name is not to
     * be kept or written, whatever happens: of the private space, or that is opened from what it plays.
     */
    fun launch(app: AppEntry, icon: Rect?, view: View?, itself: () -> Unit, quiet: Boolean = app.secret) {
        if (app.pin == null && isThisApp(app)) return itself()
        // Without the animation an app opens all the same. Not the key of a shortcut in the log: it may have a name in it.
        // Of one that is quiet not even which app it is, nor the words of the error, which may say it.
        val options = if (icon == null || view == null) null else runCatching { reveal(icon, view) }
            .onFailure { if (quiet) Log.w("myGlass", "An app opens without its animation") else Log.w("myGlass", "${app.component.packageName} opens without its animation", it) }
            .getOrNull()
        if (app.pin != null) return pins.start(app, icon, options)
        runCatching { launcher.startMainActivity(app.component, app.user, icon, options) }
            // Nor is it counted: of that, nothing is kept.
            .onSuccess { if (!quiet) opened.count(app) }
            .onFailure { if (quiet) Log.w("myGlass", "An app can't be opened: ${it.javaClass.simpleName}") else Log.w("myGlass", "${app.key} can't be opened", it) }
    }

    /**
     * What a Home without the permissions of the system may ask of Android for an app that opens. Up to Android 15
     * the app comes in whole from a little lower, without the cut around its icon; from Android 16 this is given to
     * an activity that opens inside a task and not to the task of an app, which opens as it always did.
     */
    private fun reveal(icon: Rect, view: View): Bundle {
        // Android counts from the corner of the view, and the rectangle is in the window.
        val corner = IntArray(2).also(view::getLocationInWindow)
        return ActivityOptions.makeClipRevealAnimation(view, icon.left - corner[0], icon.top - corner[1], icon.width(), icon.height()).toBundle()
    }

    fun details(app: AppEntry) {
        runCatching { launcher.startAppDetailsActivity(app.component, app.user, null, null) }
    }

    fun uninstall(app: AppEntry) {
        val ask = Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null))
            .putExtra(Intent.EXTRA_USER, app.user)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(ask) }
    }

    /** The quick actions of an app. Android gives them only to the default Home. A shortcut has none of its own. */
    fun shortcuts(app: AppEntry): List<ShortcutInfo> = runCatching {
        if (app.pin != null || !launcher.hasShortcutHostPermission()) return emptyList()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(app.component.packageName)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
        launcher.getShortcuts(query, app.user).orEmpty().sortedBy { it.rank }.take(4)
    }.getOrDefault(emptyList())

    /** Says so if it does not start: its app may be suspended, just gone, or in a profile that is locked. */
    fun start(shortcut: ShortcutInfo) {
        runCatching { launcher.startShortcut(shortcut, null, null) }.onFailure(context::sayNotOpened)
    }

    /**
     * The icon as the theme wants it, [side] pixels wide: see IconArt. That of a shortcut has the [badge] of its app,
     * but where the app is said beside it.
     */
    suspend fun icon(app: AppEntry, look: IconLook, plates: Plates, side: Int, badge: Boolean = true): Bitmap =
        icons.icon(name(app, look, plates, side, badge)) { draw(app, look, plates, side, IconShape.Squircle, badge) }

    fun iconNow(app: AppEntry, look: IconLook, plates: Plates, side: Int, badge: Boolean = true): Bitmap? = icons.now(name(app, look, plates, side, badge))

    private fun name(app: AppEntry, look: IconLook, plates: Plates, side: Int, badge: Boolean) = IconName(app.art, plates, "$look|$side${if (badge) "" else "|bare"}")

    /**
     * Draws the icon of an app, or of a shortcut, cut to [shape]. It takes a moment: never on the main thread. One of another profile,
     * as the work one, has the sign of that profile on it, once, with the icon: wherever it is, but on the actions of a menu, and on an app
     * of the private space in its glass, which says whose it is (see [PrivateSpace]).
     */
    internal fun draw(app: AppEntry, look: IconLook, plates: Plates, side: Int, shape: IconShape, badge: Boolean): Drawn {
        if (app.pin != null) return pins.draw(app, look, plates, side, shape, badge)
        val sign = if (badge && app.user != Process.myUserHandle()) profileSign(app.user, IconArt.badgeSide(side, look, shape)) else null
        // The drawing of the icon goes aside for it, as for the badge of a shortcut.
        val drawn = IconArt.of(drawable(app, side), look, side, shape, plates, marked = sign != null)
        sign ?: return drawn
        return runCatching { IconArt.profiled(drawn, sign, look, shape) }.getOrDefault(drawn).also { sign.recycle() }
    }

    /**
     * The sign of the profile of [user], [small] pixels wide: the one that Android gives to the apps of that profile, which Android draws
     * itself, as large as it is seen. Where it goes [IconArt.profiled] says, all inside the shape of the icons, and not where Android would
     * put it, on a corner that some shapes don't have. Null for a profile that has none.
     */
    private fun profileSign(user: UserHandle, small: Int): Bitmap? = runCatching {
        // A picture of nothing, which Android can draw on: as large for Android as it is, whatever the size of the screen.
        val sign = Bitmap.createBitmap(small, small, Bitmap.Config.ARGB_8888).apply { density = context.resources.displayMetrics.densityDpi }
        val badged = context.packageManager.getUserBadgedDrawableForDensity(BitmapDrawable(context.resources, sign), user, Rect(0, 0, small, small), 0)
        if ((badged as? BitmapDrawable)?.bitmap !== sign) {
            badged.setBounds(0, 0, small, small)
            badged.draw(Canvas(sign))
        }
        val pixels = IntArray(small * small).also { sign.getPixels(it, 0, small, 0, 0, small, small) }
        if (boxOf(pixels, small) != null) return@runCatching sign
        sign.recycle()
        null
    }.getOrNull()

    /**
     * The picture that Android has for the icon of an app, for one that is drawn [side] pixels wide. At the density of the phone an
     * old icon is smaller than it is drawn, and came out blurred: it is asked for as fine as it takes, see [densityFor], and an app
     * that has none like that gives the nearest it has. Most are in layers, and an old one, which only shows once it is read, is
     * asked for again. Nothing of this is kept: it takes a moment, away from the main thread, once for each icon that is drawn.
     */
    internal fun drawable(app: AppEntry, side: Int): Drawable {
        val icon = app.info?.getIcon(IconArt.density(side, layers = true))
        if (icon is AdaptiveIconDrawable) return icon
        return app.info?.getIcon(IconArt.density(side, layers = false)) ?: context.packageManager.defaultActivityIcon
    }

    /**
     * With nothing of myGlass on the screen, the icons that the Home doesn't have as it is now go: of a look that is none
     * of [looks], which are the ones in use, or on none of these [plates], or of another size, or of a picture that a
     * shortcut has no more. A theme or a size that was only tried may never be chosen again, and they are drawn again if it is.
     */
    fun spare(looks: Set<IconLook>, plates: Set<Plates>) {
        unused(icons.snapshot().keys, looks, plates).forEach { icons.remove(it) }
    }

    /**
     * Those that go of the icons with these [names], here and where [Shaped] keeps them. The names are read before the
     * shortcuts are asked about: one that is drawn meanwhile for a menu is in none of the two, or in both.
     */
    internal fun unused(names: Set<String>, looks: Set<IconLook>, plates: Set<Plates>): Set<String> =
        (ofOtherLooks(names, looks) + ofOtherPlates(names, plates) + ofOtherSides(names, sides.now) + ofOldPins(names, pins.arts())).toSet()

    /** Phone, messages, browser and camera, for the first dock. */
    fun everyday(): List<AppEntry> {
        val asks = listOf(
            Intent(Intent.ACTION_DIAL),
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org")),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        )
        val mine = list.value.orEmpty().filter { it.user == Process.myUserHandle() }
        return asks.mapNotNull { ask ->
            val found = ask.resolveActivity(context.packageManager)?.packageName
            mine.firstOrNull { it.component.packageName == found }
        }.distinctBy { it.key }
    }

    /** The apps of the first Home, above its [dock]: see [firstApps]. */
    fun first(dock: List<AppEntry>): List<AppEntry> = firstApps(list.value.orEmpty(), dock, context.packageName) { it.key }
}

/**
 * The name that an icon is kept with: of what it is, [art], and how it is [drawn], which is its look, its size and what else
 * there is to say of that. Only one with something in it that lies on a plate says so too, between the two: the side of that
 * plate, which is the icon's own and of its colour. On it the icon is the same picture in every theme, and the theme says only
 * which side it tries first, by these [plates]. Which of the three names an icon has is known once it is drawn; then [sides]
 * knows it too, for the icons that are lost on the side of the theme.
 */
class IconName(private val art: String, plates: Plates, private val drawn: String, private val sides: Sides = Sides.everywhere) {
    private val first = plates.side

    fun of(plated: Plated): String = when (plated) {
        Plated.No -> "$art|$drawn"
        Plated.Light -> "$art|$ON_LIGHT|$drawn"
        Plated.Dark -> "$art|$ON_DARK|$drawn"
    }

    /**
     * The names to look for it with, in this order. On the side of the theme one is always the right picture: an icon that lies there
     * under plates of the other side lies there under these too. On the other side only one that is known to be lost on this one:
     * one that is seen on both sides has a picture on each.
     */
    fun tried(): List<String> = listOfNotNull(of(Plated.No), of(first), sides.lost(asked())?.let(::of))

    /** That it was drawn [plated] under the plates it is asked with. */
    fun drawn(plated: Plated) = sides.drawn(asked(), plated.takeIf { it != Plated.No && it != first })

    /** What it is asked by, with the side that its plates try first. */
    private fun asked() = "$art|$drawn|$first"

    companion object {
        /** How a name says the plate in it: on the light one, or on the dark one. A name of before said its colour, "on #…". */
        const val SAID = "on "
        const val ON_LIGHT = "${SAID}light"
        const val ON_DARK = "${SAID}dark"
    }
}

/**
 * The icons that are lost on the side of their plates, and lie on the other: by what they are asked with ([IconName]). Without it
 * the picture that they have on the other side couldn't be told from one of an icon that is seen on both. As long as myGlass runs,
 * at most [MOST] of them, and an app that changes, or a private space that closes, takes its own with it ([forget]).
 */
class Sides {
    private val other = ConcurrentHashMap<String, Plated>()

    /** The side that an icon asked as [asked] lies on, if it is not the side of its plates. */
    fun lost(asked: String): Plated? = other[asked]

    /** That one asked as [asked] lies on the other side, [plated], or not (null). */
    fun drawn(asked: String, plated: Plated?) {
        if (plated == null) {
            other.remove(asked)
            return
        }
        // What is forgotten is drawn again once, and found where it was.
        if (other.size >= MOST) other.clear()
        other[asked] = plated
    }

    /** Those whose names begin with one of these. */
    fun forget(beginnings: Collection<String>) {
        other.keys.removeIf { asked -> beginnings.any(asked::startsWith) }
    }

    companion object {
        /** For all the icons of myGlass, in [Apps] and in [Shaped]. */
        val everywhere = Sides()
        private const val MOST = 4096
    }
}

/** The icon that is kept with this [name], or null. */
internal fun LruCache<String, Bitmap>.now(name: IconName): Bitmap? = name.tried().firstNotNullOfOrNull { get(it) }

/**
 * The icon that is kept with this [name], or that it is kept with once it is drawn, away from the main thread. The Home and
 * the list of the apps ask for the same ones in the same moment: of two that were drawn one is kept, and is for both.
 */
internal suspend fun LruCache<String, Bitmap>.icon(name: IconName, draw: () -> Drawn): Bitmap = now(name) ?: withContext(Dispatchers.Default) {
    val art = now(name) ?: draw().let { drawn ->
        val under = name.of(drawn.plated)
        synchronized(this@icon) { get(under) ?: drawn.art.also { put(under, it.held(Keeps.Icons)) } }.also { name.drawn(drawn.plated) }
    }
    // It goes to the graphics memory now, and not in the frame that shows it.
    art.prepareToDraw()
    art
}

/**
 * Of the icons that are kept, by their [names], those of none of these [looks]. A name says its look between two bars,
 * wherever in it: what the icon is of comes before, in one part or in more, and after it the size, the shape, and what
 * else there is to say of that icon.
 */
fun ofOtherLooks(names: Collection<String>, looks: Set<IconLook>): List<String> {
    val said = looks.map { it.toString() }
    return names.filter { name -> name.split('|').none { it in said } }
}

/**
 * The looks that the icons have without anybody choosing again: that of the theme in use, or, where one theme is for the
 * day and another for the night, of both. The phone goes from one to the other by itself, and a Home that comes back
 * as it does is not to wait for its icons.
 */
fun Settings.iconLooks(themes: List<GlassTheme>): Set<IconLook> = setOf(current(themes, dark = false).icons, current(themes, dark = true).icons)

/**
 * The plates of the same themes: the own ones of each, those it has over a photo, and those where that turns the Home. Of an old
 * icon they say which side it tries first, and so, in a menu, whether it has its plate there ([ofOtherPlates]).
 */
fun Settings.iconPlates(themes: List<GlassTheme>): Set<Plates> =
    listOf(current(themes, dark = false), current(themes, dark = true)).flatMap { listOf(it.iconPlates, it.overPhoto().iconPlates, it.turnedPlates) }.toSet()

/**
 * Of the icons that are kept, by their [names], those on a plate that is of no use with these [plates]: the old ones, and the
 * shortcuts with something old in them. The others say no plate. On its light plate or on its dark one an icon stays: it lies
 * there in any theme where it is lost on the other. In a menu it is of the side of its theme, and of a side that none of these
 * try first it goes; and so does one with a name of before, which said the colour of its plate. The plate is said in one place
 * only, right before the look: what an icon is of may have anything in it, but ends with the number of a profile or of a picture.
 */
fun ofOtherPlates(names: Collection<String>, plates: Set<Plates>): List<String> {
    val sides = setOf(IconName.ON_LIGHT, IconName.ON_DARK)
    val tried = plates.map { if (it.light) IconName.ON_LIGHT else IconName.ON_DARK }.toSet()
    return names.filter { name ->
        val on = name.removeSuffix("|bare").split('|').dropLast(ending(name).size).lastOrNull().orEmpty()
        on.startsWith(IconName.SAID) && (on !in sides || name.endsWith("|bare") && on !in tried)
    }
}

/**
 * What the name of an icon says after what the icon is of, which may have anything in it: its look, its side in pixels
 * and, for one that [Shaped] keeps, its shape.
 */
private fun ending(name: String): List<String> = name.removeSuffix("|bare").split('|').let { it.takeLast(if (it.last().toIntOrNull() != null) 2 else 3) }

/**
 * How large the icons of the Home are, in pixels, for whoever lets go of those of another size. A Home may be on more
 * than one screen with the same measure, as on a phone that folds, and its icons are as large as each has room for: those
 * of the last two stay, as those of the day and of the night do. Another measure begins anew.
 */
class IconSides {
    private var measure: Any? = null
    private var screens = emptyList<Set<Int>>()

    /** All those that the Home may ask for as it is; none until there has been a Home. */
    val now: Set<Int> get() = screens.flatten().toSet()

    /** A Home of this [measure], with all that makes its icons as large as they are but the screen, has icons of these [sides]. */
    fun seen(sides: Set<Int>, measure: Any) {
        val before = if (measure == this.measure) screens.filter { it != sides } else emptyList()
        screens = (listOf(sides) + before).take(2)
        this.measure = measure
    }
}

/**
 * Of the icons that are kept, by their [names], those as large as none of these [sides]. Where none are said, because no
 * Home has been on the screen yet, nobody knows how large they are to be: all of them stay.
 */
fun ofOtherSides(names: Collection<String>, sides: Set<Int>): List<String> =
    if (sides.isEmpty()) emptyList() else names.filter { ending(it).getOrNull(1)?.toIntOrNull() !in sides }

/**
 * Of the icons that are kept, by their [names], those of a shortcut that are drawn from none of these pictures, [arts]
 * ([pinArt]). Every time that the menu of an app opens, the pictures of its actions are read again and are others; those
 * of the menu before are asked for by nobody.
 */
fun ofOldPins(names: Collection<String>, arts: Set<String>): List<String> = names.filter { name -> isPin(name) && arts.none { name.startsWith("$it|") } }

/**
 * Of the icons that [Shaped] keeps, by their [names], those that nobody asks for with the shape [chosen]: the icons have
 * one shape at a time. The first shape is not kept there: with that one they all go. An icon on glass is cut as the glass
 * is ([IconShape.onGlass]), and for a circle, a drop and a hexagon that is the same circle: from one of those to another
 * its icons are still the ones to draw.
 */
fun ofOtherShapes(names: Collection<String>, chosen: IconShape): List<String> = names.filter { name ->
    val said = ending(name)
    said.last() != (if (said.first() == IconLook.Glass.toString()) chosen.onGlass else chosen).toString()
}

/** For whoever has touched something that Android then did not open. */
fun Context.sayNotOpened(why: Throwable) {
    // Not what Android says of it: that may have the words that were typed.
    Log.w("myGlass", "Nothing opens what was touched: ${why.javaClass.simpleName}")
    Toast.makeText(this, R.string.find_no_app, Toast.LENGTH_SHORT).show()
}

/** Those whose name has a word starting with [query] first, then those with it anywhere. Accents don't count. */
fun List<AppEntry>.matching(query: String): List<AppEntry> {
    val wanted = plainText(query)
    if (wanted.isEmpty()) return this
    return mapNotNull { app -> rank(plainText(app.label), wanted)?.let { app to it } }.sortedBy { it.second }.map { it.first }
}

private val marks = Regex("\\p{Mn}+")

fun plainText(text: String): String =
    java.text.Normalizer.normalize(text.trim(), java.text.Normalizer.Form.NFD).replace(marks, "").lowercase()

fun rank(label: String, wanted: String): Int? = when {
    label.startsWith(wanted) -> 0
    label.split(' ', '-', '.', '_').any { it.startsWith(wanted) } -> 1
    label.contains(wanted) -> 2
    else -> null
}
