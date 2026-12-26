package io.github.sirionero.myglass.apps

import android.app.ActivityOptions
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Process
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
) {
    constructor(info: LauncherActivityInfo, serial: Long, label: String, edition: Int) :
        this("${info.componentName.flattenToString()}#$serial", info.componentName, info.user, label, info, null, edition)

    /** A shortcut, by its [key]: the [edition] is that of its app, whose icon is in its badge. */
    constructor(key: String, packageName: String, user: UserHandle, label: String, pin: Pinned, edition: Int) :
        this(key, ComponentName(packageName, ""), user, label, null, pin, edition)

    /** What its picture is kept under, once drawn: another one when a shortcut has another picture. */
    internal val art: String get() = if (pin == null) key else pinArt(key, pin.stamp)

    override fun equals(other: Any?) = other is AppEntry && key == other.key && label == other.label && edition == other.edition && pin == other.pin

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
        })
        scope.launch(Dispatchers.IO) { for (ask in reload) list.value = read() }
        reload.trySend(Unit)
    }

    private fun changed(vararg packages: String) {
        packages.forEach { editions.merge(it, 1, Int::plus) }
        icons.snapshot().keys.filter { key -> packages.any { key.startsWith("$it/") } }.forEach(icons::remove)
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

    /** All that the list depends on, besides the apps: the profiles, which are open, and the language of the names. */
    private fun profiles(): Any? = runCatching {
        Pair(
            launcher.profiles.map { user -> Triple(user, users.isUserUnlocked(user), users.isQuietModeEnabled(user)) },
            context.resources.configuration.locales,
        )
    }.getOrNull()

    private fun read(): List<AppEntry> {
        val order = Collator.getInstance()
        val now = profiles()
        var whole = true
        val all = launcher.profiles.flatMap { user ->
            val serial = users.getSerialNumberForUser(user)
            runCatching { launcher.getActivityList(null, user) }.onFailure { whole = false }.getOrDefault(emptyList())
                .map { AppEntry(it, serial, it.label.toString(), editions[it.componentName.packageName] ?: 0) }
        }.sortedWith { a, b -> order.compare(a.label, b.label) }
        known = now.takeIf { whole }
        return all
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
     * With [icon], the rectangle of its icon in the window of [view], the app grows out of it.
     */
    fun launch(app: AppEntry, icon: Rect?, view: View?, itself: () -> Unit) {
        if (app.pin == null && isThisApp(app)) return itself()
        // Without the animation an app opens all the same. Not the key of a shortcut in the log: it may have a name in it.
        val options = if (icon == null || view == null) null else runCatching { reveal(icon, view) }
            .onFailure { Log.w("myGlass", "${app.component.packageName} opens without its animation", it) }.getOrNull()
        if (app.pin != null) return pins.start(app, icon, options)
        runCatching { launcher.startMainActivity(app.component, app.user, icon, options) }
            .onSuccess { opened.count(app) }
            .onFailure { Log.w("myGlass", "${app.key} can't be opened", it) }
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

    /** Draws the icon of an app, or of a shortcut, cut to [shape]. It takes a moment: never on the main thread. */
    internal fun draw(app: AppEntry, look: IconLook, plates: Plates, side: Int, shape: IconShape, badge: Boolean): Drawn {
        if (app.pin != null) return pins.draw(app, look, plates, side, shape, badge)
        return IconArt.of(drawable(app, side), look, side, shape, plates)
    }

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
 * there is to say of that. Only one with something in it that lies on a plate of the theme says so too, between the two: on
 * another it is another picture, while the rest stay from theme to theme. One on the usual plate says no more than that, and
 * is the same in all the themes that have it; one on the other says both of these [plates]. Which of the three names an icon
 * has is known once it is drawn.
 */
class IconName(private val art: String, private val plates: Plates, private val drawn: String) {
    fun of(plated: Plated): String = when (plated) {
        Plated.No -> "$art|$drawn"
        Plated.Usual -> "$art|${plates.first}|$drawn"
        Plated.Other -> "$art|$plates|$drawn"
    }
}

/** The icon that is kept with this [name], or null. */
internal fun LruCache<String, Bitmap>.now(name: IconName): Bitmap? = Plated.entries.firstNotNullOfOrNull { get(name.of(it)) }

/**
 * The icon that is kept with this [name], or that it is kept with once it is drawn, away from the main thread. The Home and
 * the list of the apps ask for the same ones in the same moment: of two that were drawn one is kept, and is for both.
 */
internal suspend fun LruCache<String, Bitmap>.icon(name: IconName, draw: () -> Drawn): Bitmap = now(name) ?: withContext(Dispatchers.Default) {
    val art = now(name) ?: draw().let { drawn ->
        val under = name.of(drawn.plated)
        synchronized(this@icon) { get(under) ?: drawn.art.also { put(under, it.held(Keeps.Icons)); Log.d("myGlass", "probe: kept ${under.split('|').takeLast(4).joinToString("|")} ${it.width}px; ${snapshot().size} icons, ${size()} of ${maxSize()} KB in ${System.identityHashCode(this@icon)}") } }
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

/** The plates that the old icons have in the same themes: the own ones of each, those it has over a photo, and those where that turns the Home. */
fun Settings.iconPlates(themes: List<GlassTheme>): Set<Plates> =
    listOf(current(themes, dark = false), current(themes, dark = true)).flatMap { listOf(it.iconPlates, it.overPhoto().iconPlates, it.turnedPlates) }.toSet()

/**
 * Of the icons that are kept, by their [names], those on plates that are none of these: the old ones, and the shortcuts with
 * something old in them. The others say no plates. Those are said in one place only, right before the look: what an icon is
 * of may have anything in it, but ends with the number of a profile or of a picture.
 */
fun ofOtherPlates(names: Collection<String>, plates: Set<Plates>): List<String> {
    val said = plates.flatMap { listOf(it.first, it.toString()) }
    return names.filter { name ->
        val on = name.removeSuffix("|bare").split('|').dropLast(ending(name).size).lastOrNull().orEmpty()
        on.startsWith(Plates.SAID) && on !in said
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
