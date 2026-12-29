package io.github.sirionero.myglass.search

import android.app.SearchManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Process
import android.provider.Settings
import io.github.sirionero.myglass.apps.AppEntry
import java.util.Locale

/** The activities of other apps that answer to [ask] and that anybody may open. */
internal fun PackageManager.anyFor(ask: Intent): List<ResolveInfo> = runCatching {
    queryIntentActivities(ask, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
}.getOrDefault(emptyList()).filter { it.activityInfo.exported && it.activityInfo.permission == null }

/** The one that Android would open for [ask], if anybody may: null also when Android would first ask which one. */
internal fun PackageManager.oneFor(ask: Intent): ResolveInfo? =
    resolveActivity(ask, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        ?.takeIf { it.activityInfo.exported && it.activityInfo.permission == null && it.activityInfo.packageName != "android" }

/** For a page of Android's settings, that opens by itself: over one left open there, Back would go to that and not here. */
internal fun Intent.alone(): Intent = addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

/** Opens Android's page where the [listener] of this app is given the notifications, or the one with all the apps that may have them. */
internal fun Context.opensAccess(listener: ComponentName): Boolean =
    opens(Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString())) ||
        opens(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))

/**
 * Opens the page of the settings that this [action] has for myGlass: its own, where what Android guards can be allowed, or that of a
 * permission. Or that of another [app]: its own, where the microphone is given to the one that listens.
 */
internal fun Context.opensPage(action: String = Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app: String = packageName): Boolean =
    opens(Intent(action, Uri.fromParts("package", app, null)))

/** Android's own settings: who has its pages. */
private const val SETTINGS = "com.android.settings"

/** What opens Android's page of the languages, where it has one only: not among the actions of the SDK, and answered from Android 14. */
private const val LANGUAGE_SETTINGS = "android.settings.LANGUAGE_SETTINGS"

/**
 * Android's pages of the languages, where the recognition that listens is chosen, "Voice input" under "Speech": "Languages" from
 * Android 14, "Languages & input" in Android 13. Opened by their names where two answer to [LANGUAGE_SETTINGS], as in Android 14
 * and 15, and Android would first ask which one.
 */
private val LANGUAGES = listOf("$SETTINGS.Settings\$LanguageSettingsActivity", "$SETTINGS.Settings\$LanguageAndInputSettingsActivity")

/**
 * Opens Android's page where the recognition that listens is chosen ("Voice input"), or else its settings. The page that Android
 * opens for the voice input (ACTION_VOICE_INPUT_SETTINGS) is that of the digital assistant, which has not had that row since Android
 * 13: it comes only where no page of the languages is.
 */
internal fun Context.opensVoiceInput(): Boolean =
    (packageManager.oneFor(Intent(LANGUAGE_SETTINGS)) != null && opens(Intent(LANGUAGE_SETTINGS))) ||
        LANGUAGES.any { opens(Intent().setClassName(SETTINGS, it)) } || opens(Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)) || opens(Intent(Settings.ACTION_SETTINGS))

/** Opens the [app] of this package, as from the list of the apps, or else Android's page of it. */
internal fun Context.opensApp(app: String): Boolean =
    packageManager.getLaunchIntentForPackage(app)?.let { runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess } == true ||
        opens(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app, null)))

private fun Context.opens(page: Intent): Boolean = runCatching { startActivity(page.alone()) }.isSuccess

/** The pages of the settings that this phone has. They are found by their names in both languages, and by what else they are called. */
internal fun Context.phonePages(): List<Named<Found.Page>> {
    val both = listOf(Locale.ENGLISH, Locale.ITALIAN).map { createConfigurationContext(Configuration(resources.configuration).apply { setLocale(it) }) }
    return PhonePage.entries.filter { packageManager.oneFor(Intent(it.action)) != null }.map { page ->
        val title = getString(page.title)
        Named(Found.Page(page), title, both.map { it.getString(page.title) } - title, page.words)
    }
}

/** Among [apps], those of the phone with an icon, the one that Android's settings are, in the profile that myGlass is in. */
internal fun Context.settingsAmong(apps: List<AppEntry>): AppEntry? {
    val one = packageManager.oneFor(Intent(Settings.ACTION_SETTINGS))?.activityInfo?.packageName
    return apps.firstOrNull { it.component.packageName == one && it.user == Process.myUserHandle() }
}

/**
 * The [app] that looks for words on the web, called [name]. One that [asks] takes them from other apps, for its own search
 * engine, with its activity [words] where it was found; one that [browses] opens any page, and so that of a search engine.
 */
data class WebSearch(val app: String, val name: String, val asks: Boolean, val browses: Boolean = true, val words: String? = null) {
    /**
     * What looks for what is [typed]: the [engine] written on the page of the search, opened in this app if it opens pages, or
     * else the app with its own search engine. Null if neither is there: there is nowhere to look, and myGlass has no engine of
     * its own.
     */
    fun open(typed: String, engine: SearchEngine?): Intent? = when {
        engine != null && browses -> Intent(Intent.ACTION_VIEW, Uri.parse(engine.with(typed))).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(app)
        // To that one activity: an app with two that take the words (Cromite) would have Android ask which, with a window of
        // its own.
        asks -> Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, typed).apply { if (words != null) setClassName(app, words) else setPackage(app) }
        else -> null
    }
}

/**
 * Of these, the rows of the web with this [engine]: the first always, which says where to write one when it has nowhere to
 * look; of the others only those that can look somewhere.
 */
internal fun List<WebSearch>.lookingWith(engine: SearchEngine?): List<WebSearch> = filterIndexed { at, one -> at == 0 || one.asks || engine != null && one.browses }

/**
 * The browser of the user first, whether it takes words or not, and without one whoever takes them; then the other browsers,
 * and the other apps that take words for the web, by name. None without the first: then there is no row of the web.
 */
internal fun Context.webSearches(): List<WebSearch> {
    val asked = packageManager.anyFor(Intent(Intent.ACTION_WEB_SEARCH)).map { it.activityInfo }
    val view = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org")).addCategory(Intent.CATEGORY_BROWSABLE)
    val browser = packageManager.oneFor(view)?.activityInfo
    val one = browser ?: asked.firstOrNull() ?: return emptyList()
    val browsers = packageManager.anyFor(view).map { it.activityInfo }
    fun of(app: ActivityInfo) = WebSearch(
        app.packageName,
        app.applicationInfo.loadLabel(packageManager).toString(),
        asks = asked.any { it.packageName == app.packageName },
        browses = app.packageName == browser?.packageName || browsers.any { it.packageName == app.packageName },
        // The first of the app in the list that Android gives.
        words = asked.firstOrNull { it.packageName == app.packageName }?.name,
    )
    val others = (browsers + asked).distinctBy { it.packageName }.filter { it.packageName != one.packageName }
    return listOf(of(one)) + others.map(::of).sortedBy { it.name.lowercase() }
}
