package io.github.sirionero.myglass.search

import android.app.SearchManager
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

/** The [app] that looks for words on the web, called [name]. One that does not take them [asks] nothing: it opens a page of results. */
data class WebSearch(val app: String, val name: String, val asks: Boolean) {
    fun open(typed: String): Intent =
        if (asks) Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, typed).setPackage(app)
        else Intent(Intent.ACTION_VIEW, Uri.Builder().scheme("https").authority("duckduckgo.com").appendQueryParameter("q", typed).build()).setPackage(app)
}

/**
 * The browser of the user first, whether it takes words or not, and without one whoever takes them; then the other browsers,
 * and the other apps that take words for the web, by name. None without the first: then there is no row of the web.
 */
internal fun Context.webSearches(): List<WebSearch> {
    val asked = packageManager.anyFor(Intent(Intent.ACTION_WEB_SEARCH)).map { it.activityInfo }
    val view = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org")).addCategory(Intent.CATEGORY_BROWSABLE)
    val browser = packageManager.oneFor(view)?.activityInfo
    val one = browser ?: asked.firstOrNull() ?: return emptyList()
    fun of(app: ActivityInfo) = WebSearch(app.packageName, app.applicationInfo.loadLabel(packageManager).toString(), asks = asked.any { it.packageName == app.packageName })
    val others = (packageManager.anyFor(view).map { it.activityInfo } + asked).distinctBy { it.packageName }.filter { it.packageName != one.packageName }
    return listOf(of(one)) + others.map(::of).sortedBy { it.name.lowercase() }
}
