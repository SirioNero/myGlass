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
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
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
 */
@Immutable
class AppEntry(val info: LauncherActivityInfo, serial: Long, val label: String, private val edition: Int) {
    val component: ComponentName = info.componentName
    val user: UserHandle = info.user

    /** "package/class#profile": how the Home and the widgets remember it. */
    val key: String = "${component.flattenToString()}#$serial"

    override fun equals(other: Any?) = other is AppEntry && key == other.key && label == other.label && edition == other.edition

    override fun hashCode() = key.hashCode()
}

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

    /** What [profiles] said when the apps were read, or null if something could not be read. */
    @Volatile
    private var known: Any? = null

    /** In alphabetical order; null until they are read the first time. */
    val all: StateFlow<List<AppEntry>?> get() = list
    val opened = Opened(context, scope)

    init {
        launcher.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = changed(*packageNames)
            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = changed(*packageNames)
        })
        scope.launch(Dispatchers.IO) { for (ask in reload) list.value = read() }
        reload.trySend(Unit)
    }

    private fun changed(vararg packages: String) {
        packages.forEach { editions.merge(it, 1, Int::plus) }
        icons.snapshot().keys.filter { key -> packages.any { key.startsWith("$it/") } }.forEach(icons::remove)
        reload.trySend(Unit)
    }

    /**
     * Profiles can be locked or unlocked without any app changing. Asked each time the Home is back, while the app that
     * was open still goes away: the names of all the apps are not read again only to find them as they were.
     */
    fun refresh() {
        scope.launch(Dispatchers.IO) { if (known == null || profiles() != known) reload.trySend(Unit) }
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
        if (isThisApp(app)) return itself()
        // Without the animation an app opens all the same.
        val options = if (icon == null || view == null) null else runCatching { reveal(icon, view) }
            .onFailure { Log.w("myGlass", "${app.key} opens without its animation", it) }.getOrNull()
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

    /** The quick actions of an app. Android gives them only to the default Home. */
    fun shortcuts(app: AppEntry): List<ShortcutInfo> = runCatching {
        if (!launcher.hasShortcutHostPermission()) return emptyList()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(app.component.packageName)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
        launcher.getShortcuts(query, app.user).orEmpty().sortedBy { it.rank }.take(4)
    }.getOrDefault(emptyList())

    /** Says so if it does not start: its app may be suspended, just gone, or in a profile that is locked. */
    fun start(shortcut: ShortcutInfo) {
        runCatching { launcher.startShortcut(shortcut, null, null) }.onFailure(context::sayNotOpened)
    }

    /** The icon as the theme wants it, [side] pixels wide: see IconArt. */
    suspend fun icon(app: AppEntry, look: IconLook, side: Int): Bitmap {
        val name = "${app.key}|$look|$side"
        return icons.get(name) ?: withContext(Dispatchers.Default) {
            val drawable = app.info.getIcon(0) ?: context.packageManager.defaultActivityIcon
            val art = if (look == IconLook.Glass) IconArt.glyph(drawable, side) else IconArt.colour(drawable, side)
            icons.put(name, art.held(Keeps.Icons))
            // It goes to the graphics memory now, and not in the frame that shows it.
            art.prepareToDraw()
            art
        }
    }

    fun iconNow(app: AppEntry, look: IconLook, side: Int): Bitmap? = icons.get("${app.key}|$look|$side")

    /**
     * With nothing of myGlass on the screen, the icons of a look that is none of [those], which are the ones in use, go:
     * a theme that was only tried may never be put on again, and they are drawn again if it is.
     */
    fun spare(those: Set<IconLook>) {
        ofOtherLooks(icons.snapshot().keys, those).forEach { icons.remove(it) }
    }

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
 * Whether the icons that [Shaped] keeps for the shape [kept], if it keeps any, are of no use any more now that the one
 * [chosen] is this: the icons have one shape at a time. Those of the first shape are not kept there, and those of a
 * shape that was left for it used to stay until another one was chosen, one more icon for every app.
 */
fun shapeLeft(kept: IconShape?, chosen: IconShape): Boolean = kept != null && chosen != kept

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
