package io.github.sirionero.myglass.search

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.AlarmClock
import android.provider.MediaStore
import android.util.Log
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.myGlass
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
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale

/**
 * Looks for what is typed among everything the phone can open. What is typed stays here: it is written nowhere, not even
 * in the log.
 */
class Search private constructor(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val apps = context.myGlass.apps

    val choices = Remembered(File(context.filesDir, "search.json"), Choices.serializer(), Choices(), scope)
    val files = Files(context, scope)
    val people = People(context, scope)
    val stores = Stores(context)
    private val downloads = Shelf(scope, { Locale.getDefault().language }) { listed() }

    /** The apps of [of], as they are found. */
    private class Known(val of: List<AppEntry>, val names: List<Named<Found.App>>) {
        val packages: Set<String> by lazy { of.mapTo(HashSet()) { it.component.packageName } }
    }

    @Volatile private var known = Known(emptyList(), emptyList())

    /** The names in English, by where an app is installed, which is another place for every version. */
    private val english = HashMap<String, String?>()

    /** What F-Droid says of those that are installed, by their package. */
    private var told: Map<String, Named<Listed>> = emptyMap()
    @Volatile private var actions: List<Named<Found.Action>> = emptyList()
    @Volatile private var pages: List<Named<Found.Page>> = emptyList()
    @Volatile private var numbers = Locale.getDefault().let { it to Numbers(it) }

    /** Null when nothing on the phone looks for words on the web. */
    @Volatile
    var web: WebSearch? = null
        private set

    /** What the names were last made for: the apps, and the language. */
    private var named: Any? = null
    private var warming: Job? = null
    private var resting: Job? = null
    private val state = MutableStateFlow(false)

    /** False until everything was read the first time: whoever typed before that has to look again. */
    val ready: StateFlow<Boolean> get() = state

    /**
     * Gets ready what takes a moment, when the list of the apps is open and before anything is typed. What changed
     * since the last time is there from the next letter.
     */
    @Synchronized
    fun warm() {
        resting?.cancel()
        if (warming?.isActive == true) return
        warming = scope.launch(Dispatchers.IO) {
            do {
                val list = apps.all.value ?: return@launch
                val now = list to context.resources.configuration.locales
                coroutineScope {
                    part { actions = everyAction(list) }
                    part { web = context.webSearch() }
                    if (now != named) {
                        part { pages = context.phonePages() }
                        part { stores.refresh() }
                        part { name(list) }
                    }
                }
                // Code that runs for the first time is slow: better here than under the first letter.
                if (!state.value) repeat(30) { for (typed in listOf("warm up", "3,5 km in mi")) now(typed, list, Group.entries.toSet()) }
                state.value = true
                if (now != named) part { more(list) }.join()
                named = now
            } while (apps.all.value !== list)
        }
    }

    /** One that fails leaves the others alone. */
    private fun CoroutineScope.part(work: () -> Unit) = launch { runCatching(work).onFailure { Log.w("myGlass", "The search does without one of its sources", it) } }

    /** Somebody types: the long lists, those that are [on], are read if they changed since the last time. */
    fun begin(on: Set<Group>) {
        if (Group.Files in on) files.refresh()
        if (Group.People in on) people.refresh()
        if (Group.Downloads in on) downloads.refresh()
    }

    /** Nobody is looking for anything: after a minute the long lists leave the memory to others. */
    @Synchronized
    fun rest() {
        resting?.cancel()
        resting = scope.launch {
            delay(60_000)
            files.drop()
            people.drop()
            downloads.drop()
        }
    }

    /** What is found at once, in the same frame as the letter, in the sources that are [on]. */
    fun now(typed: String, list: List<AppEntry>, on: Set<Group>): List<Section<Found>> {
        val wanted = Wanted(typed)
        // An app installed a moment ago has its own name, and the rest from the next time.
        val names = known.takeIf { it.of == list } ?: Known(list, list.map { Named(Found.App(it), it.label) }).also { known = it }
        val opened = apps.opened.now.value
        val time = System.currentTimeMillis()
        fun much(app: AppEntry) = opened[app.key]?.now(time) ?: 0.0
        val longer = wanted.whole.length >= 2
        return buildList {
            if (Group.Sums in on) add(Section(Group.Sums, listOfNotNull(amount(typed))))
            add(Section(Group.Apps, names.names.find(wanted, guess = true) { much(it.app) }))
            if (Group.Actions in on && longer) add(Section(Group.Actions, actions.find(wanted) { much(it.app) }.take(MOST)))
            if (Group.Pages in on && longer) add(Section(Group.Pages, pages.find(wanted).take(MOST)))
        }.filter { it.rows.isNotEmpty() }
    }

    private fun amount(typed: String): Found.Sum? {
        if (typed.none { it in '0'..'9' || it == 'π' }) return null
        val here = Locale.getDefault()
        val write = (numbers.takeIf { it.first == here } ?: (here to Numbers(here)).also { numbers = it }).second
        turned(typed, write)?.let { return Found.Sum(it.from, "${write.write(it.amount, 6)} ${it.to}", write.write(it.amount, 6, apart = false)) }
        return sum(typed, write)?.let { Found.Sum(typed.trim().trimEnd('=', ' '), write.write(it), write.write(it, apart = false)) }
    }

    /** What only needs the words that were typed: the web and the stores. */
    fun last(typed: String, on: Set<Group>): List<Section<Found>> {
        val text = typed.trim()
        if (text.isEmpty()) return emptyList()
        return listOf(
            Section(Group.Web, if (web == null) emptyList() else listOf(Found.Web(text))),
            Section(Group.Stores, stores.all.value.filter { it.asks != Asks.No }.map { Found.InStore(text, it) }),
        ).filter { it.group in on && it.rows.isNotEmpty() }
    }

    /** What has to go through a long list to find [typed]. Empty when nothing has: then the rest can be shown at once. */
    fun slow(typed: String, on: Set<Group>): List<suspend () -> Section<Found>> {
        val wanted = Wanted(typed)
        val here = known.packages
        val call = numberIn(typed)?.let { Found.Call(it) }
        val longer = wanted.whole.length >= 2
        return buildList {
            if (Group.People in on && longer) {
                add { withContext(Dispatchers.Default) { Section(Group.People, listOfNotNull(call) + people.find(wanted, MOST).map { Found.Human(it) }) } }
            } else if (call != null) {
                add { Section(Group.People, listOf(call)) }
            }
            if (Group.Files in on && longer) {
                add {
                    withContext(Dispatchers.Default) {
                        val job = currentCoroutineContext()
                        Section(Group.Files, files.find(wanted, MOST) { job.ensureActive() }.map { Found.Document(it) })
                    }
                }
            }
            // Who types a sum is not after an app.
            if (Group.Downloads in on && wanted.tells && amount(typed) == null) {
                add { withContext(Dispatchers.Default) { Section(Group.Downloads, downloads.all().downloads(wanted, MOST) { it in here }.map { Found.Download(it) }) } }
            }
        }
    }

    /** The [count] apps of [list] opened more, for whom has not typed anything yet: again each time that one is opened. */
    fun most(count: Int, list: List<AppEntry>): Flow<List<AppEntry>> {
        val by = list.associateBy { it.key }
        return apps.opened.now.map { all -> all.most(count, System.currentTimeMillis()) { it in by }.mapNotNull { by[it] } }.flowOn(Dispatchers.Default)
    }

    /** The names of the apps, with what each is for. */
    private fun name(list: List<AppEntry>) {
        val kinds = kinds()
        known = Known(
            list,
            list.map { app ->
                val of = kinds[app.component.packageName].orEmpty() + listOfNotNull(BY_CATEGORY[app.info.applicationInfo.category])
                installed(Found.App(app), app.label, english[place(app)], of, told[app.component.packageName])
            },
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
            Log.w("myGlass", "The list of the apps to download can't be read", e)
            emptyList()
        }
    }

    private fun nameIn(configuration: Configuration, app: AppEntry): String? = runCatching {
        val info = app.info.activityInfo
        val id = if (info.labelRes != 0) info.labelRes else info.applicationInfo.labelRes
        if (id == 0) null else context.packageManager.getResourcesForApplication(info.applicationInfo, configuration).getString(id)
    }.getOrNull()?.takeIf { it != app.label }

    private fun place(app: AppEntry) = "${app.component.className} ${app.info.applicationInfo.sourceDir}"

    /** The packages that answer to what every phone has an app for. */
    private fun kinds(): Map<String, Set<AppKind>> {
        fun of(category: String) = Intent(Intent.ACTION_MAIN).addCategory(category)
        fun shows(address: String) = Intent(Intent.ACTION_VIEW, Uri.parse(address))
        val asks = listOf(
            AppKind.Phone to Intent(Intent.ACTION_DIAL),
            AppKind.Messages to Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            AppKind.Messages to of(Intent.CATEGORY_APP_MESSAGING),
            AppKind.Contacts to of(Intent.CATEGORY_APP_CONTACTS),
            AppKind.Mail to of(Intent.CATEGORY_APP_EMAIL),
            AppKind.Mail to Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")),
            AppKind.Browser to shows("https://example.org").addCategory(Intent.CATEGORY_BROWSABLE),
            AppKind.Camera to Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            AppKind.Clock to Intent(AlarmClock.ACTION_SHOW_ALARMS),
            AppKind.Calendar to of(Intent.CATEGORY_APP_CALENDAR),
            AppKind.Calculator to of(Intent.CATEGORY_APP_CALCULATOR),
            AppKind.Files to of(Intent.CATEGORY_APP_FILES),
            AppKind.Store to of(Intent.CATEGORY_APP_MARKET),
            AppKind.Store to shows("market://details?id=app"),
            AppKind.Weather to of("android.intent.category.APP_WEATHER"),
            AppKind.Maps to of(Intent.CATEGORY_APP_MAPS),
            AppKind.Maps to shows("geo:0,0"),
            AppKind.Audio to of(Intent.CATEGORY_APP_MUSIC),
            AppKind.Image to of(Intent.CATEGORY_APP_GALLERY),
        )
        val kinds = HashMap<String, MutableSet<AppKind>>()
        for ((kind, ask) in asks) {
            val who = runCatching { context.packageManager.queryIntentActivities(ask, PackageManager.ResolveInfoFlags.of(0)) }.getOrDefault(emptyList())
            for (one in who) kinds.getOrPut(one.activityInfo.packageName) { LinkedHashSet() } += kind
        }
        return kinds
    }

    /** The quick actions of every app. Android gives them only to the default Home. */
    private fun everyAction(list: List<AppEntry>): List<Named<Found.Action>> {
        val launcher = context.getSystemService(LauncherApps::class.java)
        if (!launcher.hasShortcutHostPermission()) return emptyList()
        val query = LauncherApps.ShortcutQuery().setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
        return list.groupBy { it.user }.flatMap { (user, of) ->
            val byPackage = of.groupBy { it.component.packageName }
            // Not those of a profile that is locked.
            runCatching { launcher.getShortcuts(query, user) }.getOrNull().orEmpty().filter { it.isEnabled }.mapNotNull { one ->
                val same = byPackage[one.`package`] ?: return@mapNotNull null
                val app = same.firstOrNull { it.component == one.activity } ?: same.first()
                val name = (one.shortLabel ?: one.longLabel)?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                Named(Found.Action(name, app, one), name, listOfNotNull(one.longLabel?.toString()), inside = app.label)
            }
        }
    }

    companion object {
        /** The most rows that a group gives, when all of them are asked for. */
        const val MOST = 20

        private val BY_CATEGORY = mapOf(
            ApplicationInfo.CATEGORY_GAME to AppKind.Game,
            ApplicationInfo.CATEGORY_AUDIO to AppKind.Audio,
            ApplicationInfo.CATEGORY_VIDEO to AppKind.Video,
            ApplicationInfo.CATEGORY_IMAGE to AppKind.Image,
            ApplicationInfo.CATEGORY_SOCIAL to AppKind.Social,
            ApplicationInfo.CATEGORY_NEWS to AppKind.News,
            ApplicationInfo.CATEGORY_MAPS to AppKind.Maps,
            ApplicationInfo.CATEGORY_PRODUCTIVITY to AppKind.Productivity,
            ApplicationInfo.CATEGORY_ACCESSIBILITY to AppKind.Accessibility,
        )

        @Volatile private var only: Search? = null

        /** One for the whole app, also with two of our Homes open. It is made with the list of the apps, and gets ready when that is opened. */
        fun of(context: Context): Search = only ?: synchronized(this) { only ?: Search(context.applicationContext).also { only = it } }
    }
}

val Context.search: Search get() = Search.of(this)
