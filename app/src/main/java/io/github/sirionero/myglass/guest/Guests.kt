package io.github.sirionero.myglass.guest

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.MutableContextWrapper
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Picture
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import android.util.SizeF
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.SettingsStore
import io.github.sirionero.myglass.apps.isPrivate
import io.github.sirionero.myglass.apps.plainText
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.Undo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt

/** The numbers with which Android's question about a widget, and the widget's own settings, come back to the Home. */
private const val ASK_BIND = 41
private const val ASK_SETUP = 42
private const val ASK_AGAIN = 43

fun isGuestAnswer(request: Int): Boolean = request == ASK_BIND || request == ASK_SETUP || request == ASK_AGAIN

private const val HOST = 1

/** A widget that an app offers, as the list of them shows it. */
class Offer(val info: AppWidgetProviderInfo, val key: String, val label: String, val app: String) {
    /** Its app, in its profile. */
    val group: String get() = "${info.provider.packageName}#${key.substringAfterLast('#')}"
}

/** What there is behind a widget on the Home: its [pane], if it has one, with how far in from its [edge] the widget lies, and whether it would be [lost] without. */
class Behind(val lost: Boolean, val pane: Pane?, val edge: Dp = 0.dp)

/** A widget on its way to the Home, [from] that page on: Android may ask the user about it first, and then the widget itself, if it [asks]. */
private class Adding(val id: Int, val key: String, val cells: Cells, val tile: String?, val from: Int, val asks: Boolean, val done: (String?) -> Unit)

/**
 * The widgets of other apps: Android keeps them, by an id, and here is the one place that talks to it about them.
 * Everything is done on the main thread, and nothing before something asks: a Home without them pays nothing.
 *
 * One that a hand has taken away while the Home is being changed stays Android's for as long as it can be put back: then it
 * is the same widget, with what was chosen for it. So wherever this asks what the Home has, it asks for its steps too ([Undo.seen]).
 */
class Guests(private val context: Context, private val store: SettingsStore, private val undo: Undo, private val scope: CoroutineScope) {
    /** Some devices have no widgets at all. */
    val able: Boolean = context.packageManager.hasSystemFeature(PackageManager.FEATURE_APP_WIDGETS)

    private val manager: AppWidgetManager by lazy { AppWidgetManager.getInstance(context) }
    private val host by lazy { Host() }
    private val launcher: LauncherApps? = context.getSystemService(LauncherApps::class.java)
    private val users: UserManager? = context.getSystemService(UserManager::class.java)

    /** What Android says of the widgets it has for the Home, by id: only these can be shown. */
    val live = mutableStateMapOf<Int, AppWidgetProviderInfo>()

    /** Goes up when the apps that offer widgets change. */
    var offered by mutableIntStateOf(0)
        private set

    /** What the widgets on the Home look like, by id, as far as it can be told: each is looked at now and then. */
    val tones = mutableStateMapOf<Int, Tone?>()

    /** What the Home has behind them, by id: it says so here, for the menu of a tile and for its picture under a finger. */
    val behind = HashMap<Int, Behind>()

    private val views = HashMap<Int, GuestView>()
    private val waiting = HashSet<Int>()
    private val sizes = HashMap<Int, SizeF>()
    private val serials = HashMap<UserHandle, Long>()
    private val names = HashMap<String, String>()
    private var listening = 0
    private var adding: Adding? = null
    private var checked = 0L

    init {
        // Whatever takes a tile away, here its id goes back to Android, once nobody can put the tile back. One that was put
        // back may have been lost meanwhile, when there was no tile to say so.
        scope.launch(Dispatchers.Main) {
            combine(store.settings.map { it.home.guests }.distinctUntilChanged(), undo.steps.map { it.guests }.distinctUntilChanged()) { on, _ -> on }
                .drop(1).collect { on -> if (on.all(live::containsKey)) tidy() else check() }
        }
    }

    private inner class Host : AppWidgetHost(context, HOST) {
        override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView = GuestView(context)

        override fun onProviderChanged(appWidgetId: Int, appWidget: AppWidgetProviderInfo?) {
            super.onProviderChanged(appWidgetId, appWidget)
            if (appWidget != null && appWidgetId in live) live[appWidgetId] = appWidget
        }

        override fun onAppWidgetRemoved(appWidgetId: Int) = check()

        override fun onProvidersChanged() {
            names.clear()
            offered++
            check()
        }
    }

    /**
     * Asks Android about the widgets on the Home, and about those that a hand can put back there. One on the Home that it no
     * longer has, or has for another app, loses its id and waits in its place to be put back; the ids that nobody has any use
     * for go back to Android.
     */
    fun check() {
        checked = SystemClock.uptimeMillis()
        if (!able) return
        val found = HashMap<Int, AppWidgetProviderInfo>()
        val lost = HashSet<Guest>()
        // Android says nothing of a widget also while its profile is still closed, or the phone is in safe mode:
        // then the widget is only not shown, and keeps its id for when Android says of it again.
        val open by lazy { profiles().mapTo(HashSet()) { it.second.toString() } }
        val safe by lazy { context.packageManager.isSafeMode }
        val (home, steps) = undo.seen()
        try {
            for (guest in (home.tiles + steps.all.flatMap { it.home.tiles }).mapNotNull { it.guest }.filter { it.bound }.distinctBy { it.id }) {
                val info = manager.getAppWidgetInfo(guest.id)
                val has = info?.let(::key)
                if (info != null && has == guest.provider) {
                    found[guest.id] = info
                } else if (guest.id in home.guests && guest.lost(has) { safe || guest.profile !in open }) {
                    lost += guest
                }
            }
        } catch (e: RuntimeException) {
            // Without an answer nothing is taken for lost.
            Log.w(TAG, "Android doesn't say which widgets it has", e)
            return
        }
        live.keys.retainAll(found.keys)
        live.putAll(found)
        if (lost.isNotEmpty()) {
            Log.w(TAG, "Android no longer has the widgets ${lost.map { it.id }}: their tiles wait to be put back")
            store.changeHome { it.unbound(lost::contains) }
        }
        tidy()
        if (store.settings.value.home.tiles.any { it.guest?.bound == false }) {
            // After the same wait as for the icons of the apps: a profile that is starting says late what it has.
            scope.launch {
                delay(2_000)
                dropGone()
            }
        }
    }

    /** For a Home that had no such widgets when it started: Android may still keep some for it, from another time. */
    fun checkOnce() {
        if (checked == 0L) check()
    }

    /** Gives back to Android the ids that no tile has, nor can have again. */
    private fun tidy() {
        if (!able) return
        val used = undo.seen().let { (home, steps) -> home.guests + steps.guests }
        for (id in live.keys.toList()) if (id !in used && id !in waiting) forget(id)
        try {
            leftover(host.appWidgetIds.toList(), used, waiting).forEach(::giveBack)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Android doesn't say which widgets it keeps for the Home", e)
        }
    }

    private fun forget(id: Int) {
        views.remove(id)?.let(::park)
        live.remove(id)
        sizes.remove(id)
        tones.remove(id)
        behind.remove(id)
    }

    private fun giveBack(id: Int) {
        forget(id)
        try {
            host.deleteAppWidgetId(id)
        } catch (e: RuntimeException) {
            Log.w(TAG, "The widget $id can't be given back", e)
        }
    }

    /** The tiles that wait for a widget that no app offers any more go away, as the icons of an app that is gone do. */
    private suspend fun dropGone() {
        val there = providers()?.mapTo(HashSet()) { it.key } ?: return
        val open = profiles().mapTo(HashSet()) { it.second.toString() }
        store.changeHome { home -> home.withoutGuests { it.profile in open && it.provider !in there } }
    }

    /** A Home is on the screen, or no longer: Android sends what the widgets show only while one is. */
    fun listen(on: Boolean) {
        if (!able) return
        listening = (listening + if (on) 1 else -1).coerceAtLeast(0)
        try {
            if (on && listening == 1) host.startListening() else if (!on && listening == 0) host.stopListening()
        } catch (e: RuntimeException) {
            Log.w(TAG, "Android doesn't ${if (on) "start" else "stop"} sending what the widgets show", e)
        }
        // What happened to the widgets while no Home was there to be told: an app taken away, with its widgets.
        if (on && listening == 1 && SystemClock.uptimeMillis() - checked > 1_000) check()
    }

    /**
     * Puts the view of a widget in [box], which a Home made for it. There is one view for each widget: Android sends
     * what it shows to one only, and so it goes to the Home that is on the screen. With another [stamp], which is the
     * look of the phone, it is made again: what is in it was drawn for the old one.
     */
    fun show(id: Int, box: ViewGroup, stamp: Int, scrolls: (Long) -> Unit) {
        val info = live[id] ?: return
        val owner = box.context
        var view = views[id]
        if (view == null || view.owner !== owner || view.stamp != stamp) {
            view?.let(::park)
            views.remove(id)
            view = try {
                host.createView(MutableContextWrapper(owner), id, info) as? GuestView
            } catch (e: RuntimeException) {
                Log.w(TAG, "The widget $id can't be shown", e)
                null
            }
            if (view == null) {
                box.removeAllViews()
                box.addView(errorText(owner), ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                return
            }
            view.owner = owner
            view.stamp = stamp
            views[id] = view
        }
        view.scrolls = scrolls
        view.seen = { tones[id] = it }
        if (view.parent !== box) {
            (view.parent as? ViewGroup)?.removeView(view)
            box.removeAllViews()
            box.addView(view, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
    }

    /** The Home that made [box] no longer shows the widget. */
    fun hide(id: Int, box: ViewGroup) {
        val view = views[id]
        if (view != null && view.parent === box) {
            views.remove(id)
            park(view)
        }
        box.removeAllViews()
    }

    /** Android still holds the view, until another one takes its place: it must not hold a Home with it. */
    private fun park(view: GuestView) {
        (view.parent as? ViewGroup)?.removeView(view)
        view.scrolls = null
        view.seen = null
        view.owner = null
        (view.context as? MutableContextWrapper)?.baseContext = context
    }

    /** Tells the widget how large it is drawn, in dp, when that is new to it. */
    fun sized(id: Int, w: Float, h: Float) {
        val size = SizeF(w.roundToInt().toFloat(), h.roundToInt().toFloat())
        if (id !in live || size.width < 1f || size.height < 1f || sizes[id] == size) return
        sizes[id] = size
        try {
            val said = manager.getAppWidgetOptions(id)?.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            if (said != listOf(size)) manager.updateAppWidgetOptions(id, options(size))
        } catch (e: RuntimeException) {
            Log.w(TAG, "The widget $id can't be told its size", e)
        }
    }

    /** The touch on the widget has become a long press, which is for the Home. */
    fun letGo(id: Int) {
        views[id]?.letGo()
    }

    fun picture(id: Int): Picture? = views[id]?.picture()

    /** What the widget says about its size, in dp. Android gives it in pixels of this screen. */
    fun wants(info: AppWidgetProviderInfo): Wants {
        val density = context.resources.displayMetrics.density
        return Wants(
            minW = info.minWidth / density,
            minH = info.minHeight / density,
            cellsW = info.targetCellWidth,
            cellsH = info.targetCellHeight,
            resize = info.resizeMode,
            minResizeW = leastSaid(info.minResizeWidth, density),
            minResizeH = leastSaid(info.minResizeHeight, density),
            maxResizeW = info.maxResizeWidth / density,
            maxResizeH = info.maxResizeHeight / density,
        )
    }

    /** Whether the widget has settings of its own that can be opened again. */
    fun hasSettings(id: Int): Boolean {
        val info = live[id] ?: return false
        return info.configure != null && info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
    }

    /** The name of a widget for who can't see it, or of its app when Android no longer has it. */
    fun label(guest: Guest): String = names.getOrPut("${guest.provider} ${guest.id in live}") {
        runCatching {
            live[guest.id]?.loadLabel(context.packageManager)?.trim()
                ?: guest.profile.toLongOrNull()?.let { users?.getUserForSerialNumber(it) }?.let { appName(guest.pkg, it) }
        }.getOrNull() ?: guest.pkg
    }

    /** The widgets that the apps of the phone offer for a Home, by the name of their app and then by their own. */
    suspend fun offers(): List<Offer> =
        providers().orEmpty().filter { it.info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0 }

    /**
     * The widget that an app asks to have on the Home, as Android itself tells of it: what came with the question is only
     * used to find it. Also one that its app keeps out of the list of those to choose from. Null when no app offers it.
     */
    suspend fun offer(asked: AppWidgetProviderInfo): Offer? = providers()?.firstOrNull { it.info.provider == asked.provider && it.info.profile == asked.profile }

    /** Null when Android didn't say. */
    private suspend fun providers(): List<Offer>? = withContext(Dispatchers.Default) {
        if (!able) return@withContext emptyList()
        val packages = context.packageManager
        val all = ArrayList<Offer>()
        for ((profile, serial) in profiles()) {
            val infos = try {
                manager.getInstalledProvidersForProfile(profile)
            } catch (e: RuntimeException) {
                Log.w(TAG, "Android doesn't say which widgets the apps offer", e)
                return@withContext null
            }
            val apps = HashMap<String, String>()
            for (info in infos) {
                runCatching {
                    val app = apps.getOrPut(info.provider.packageName) { appName(info.provider.packageName, profile) }
                    all += Offer(info, providerKey(info.provider.flattenToString(), serial), info.loadLabel(packages).trim(), app)
                }
            }
        }
        all.sortedWith(compareBy({ plainText(it.app) }, { it.group }, { plainText(it.label) }))
    }

    /** The profiles whose apps can be asked now, each with the number that is saved for it. Never the private space: nothing of it goes on the Home. */
    private fun profiles(): List<Pair<UserHandle, Long>> = runCatching {
        launcher?.profiles.orEmpty()
            .filter { users?.isUserUnlocked(it) == true && users.isQuietModeEnabled(it) == false && launcher?.isPrivate(it) == false }
            .map { it to serial(it) }
    }.getOrElse { emptyList() }

    private fun serial(profile: UserHandle): Long = synchronized(serials) { serials.getOrPut(profile) { users?.getSerialNumberForUser(profile) ?: 0L } }

    private fun key(info: AppWidgetProviderInfo): String = providerKey(info.provider.flattenToString(), serial(info.profile))

    private fun appName(pkg: String, profile: UserHandle): String =
        runCatching { launcher?.getApplicationInfo(pkg, 0, profile)?.loadLabel(context.packageManager)?.toString()?.trim() }.getOrNull()?.ifEmpty { null } ?: pkg

    private fun options(size: SizeF) = Bundle().apply {
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, size.width.toInt())
        putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, size.height.toInt())
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, size.width.toInt())
        putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, size.height.toInt())
        putParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, arrayListOf(size))
    }

    /**
     * Puts a widget on the Home, with [cells] of [grid], or back in the [tile] that waits for it. Android asks the
     * user whether the Home may show the widgets of other apps, the first time; then the widget may ask what to show.
     * [done] is told the tile that has it in the end, or null: then its id went back to Android and the Home is as it
     * was. A new one goes in the first place it fits [from] that page on: the one in view, for a widget that an app asked
     * to have on the Home. That one [asks] nothing: its app knows what it is to show, and tells it once it hears that it
     * is there, as with Android's own launcher, which never opens the settings of such a widget.
     */
    fun add(activity: Activity, offer: Offer, cells: Cells, grid: CellGrid, tile: String?, from: Int = 0, asks: Boolean = true, done: (String?) -> Unit) {
        if (!able) return done(null)
        adding?.let(::giveUp)
        val id = try {
            host.allocateAppWidgetId()
        } catch (e: RuntimeException) {
            Log.w(TAG, "Android gives no id for a widget", e)
            0
        }
        if (id <= 0) return done(null)
        waiting += id
        val now = Adding(id, offer.key, cells, tile, from, asks, done)
        adding = now
        val options = options(SizeF(grid.width(cells.w).roundToInt().toFloat(), grid.height(cells.h).roundToInt().toFloat()))
        val bound = try {
            manager.bindAppWidgetIdIfAllowed(id, offer.info.profile, offer.info.provider, options)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Android doesn't bind the widget of ${offer.info.provider.packageName}", e)
            return giveUp(now)
        }
        if (bound) return setUp(activity, now)
        val ask = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, offer.info.provider)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, offer.info.profile)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, options)
        try {
            @Suppress("DEPRECATION")
            activity.startActivityForResult(ask, ASK_BIND)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Android can't ask about the widgets of other apps", e)
            giveUp(now)
        }
    }

    /** Puts back the widget of a tile that waits for it. If no app offers it any more, the tile goes away. */
    fun putBack(activity: Activity, tile: Tile, grid: CellGrid) {
        val guest = tile.guest?.takeIf { !it.bound } ?: return
        scope.launch(Dispatchers.Main) {
            val offer = providers()?.firstOrNull { it.key == guest.provider }
            if (offer != null) add(activity, offer, Cells(tile.w, tile.h), grid, tile.id) { } else dropGone()
        }
    }

    /** The answer to Android's question about the widget that is being added, or the end of the widget's own settings. */
    fun answered(activity: Activity, request: Int, result: Int) {
        val now = adding
        when {
            request == ASK_AGAIN || now == null -> Unit
            result != Activity.RESULT_OK -> giveUp(now)
            request == ASK_BIND -> setUp(activity, now)
            request == ASK_SETUP -> finish(now)
        }
    }

    /** Opens the widget's own settings, for one that is on the Home already. */
    fun openSettings(activity: Activity, id: Int) {
        configure(activity, id, ASK_AGAIN)
    }

    private fun setUp(activity: Activity, now: Adding) {
        val info = bound(now.id) ?: return giveUp(now)
        val optional = info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0 &&
            info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0
        if (!now.asks || info.configure == null || optional) finish(now) else if (!configure(activity, now.id, ASK_SETUP)) giveUp(now)
    }

    private fun configure(activity: Activity, id: Int, request: Int): Boolean = try {
        // The settings are another app's, opened in its name by Android: from Android 14 that must be allowed here.
        @Suppress("DEPRECATION")
        val allowed = if (Build.VERSION.SDK_INT >= 34) {
            ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle()
        } else {
            null
        }
        host.startAppWidgetConfigureActivityForResult(activity, id, 0, request, allowed)
        true
    } catch (e: RuntimeException) {
        Log.w(TAG, "The settings of the widget $id don't open", e)
        false
    }

    private fun bound(id: Int): AppWidgetProviderInfo? = try {
        manager.getAppWidgetInfo(id)
    } catch (e: RuntimeException) {
        null
    } ?: null.also { Log.w(TAG, "Android has no widget $id") }

    private fun finish(now: Adding) {
        val info = bound(now.id) ?: return giveUp(now)
        adding = null
        live[now.id] = info
        val tile = now.tile ?: UUID.randomUUID().toString()
        store.changeHome { home ->
            if (now.tile == null) home.add(Tile(id = tile, guest = Guest(now.id, now.key), w = now.cells.w, h = now.cells.h), now.from) else home.rebound(tile, now.id)
        }
        waiting -= now.id
        // The tile that waited for it may have gone meanwhile.
        if (now.id in store.settings.value.home.guests) {
            now.done(tile)
        } else {
            giveBack(now.id)
            now.done(null)
        }
    }

    private fun giveUp(now: Adding) {
        if (adding === now) adding = null
        waiting -= now.id
        giveBack(now.id)
        now.done(null)
    }
}
