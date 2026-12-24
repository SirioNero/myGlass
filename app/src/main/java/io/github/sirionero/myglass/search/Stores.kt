package io.github.sirionero.myglass.search

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** How a store takes words to look for. */
enum class Asks {
    /** It looks for them. */
    Yes,

    /** Its search opens empty: the words are left in the clipboard. */
    Empty,

    /** It only opens the page of an app. */
    No,
}

/** An app that installs other apps. The one with an empty [id] is the browser, on F-Droid's own pages. */
class Store(val id: String, val name: String, val asks: Asks, val pages: Boolean)

/**
 * The stores of this phone. Who shows the page of an app says so to Android with "market:", but looking for words is
 * another matter: a row is there only where it leads somewhere. The stores of GrapheneOS, Obtainium and Accrescent take
 * neither, and have no row.
 */
class Stores(private val context: Context) {
    private val list = MutableStateFlow<List<Store>>(emptyList())
    val all: StateFlow<List<Store>> get() = list

    fun refresh() {
        val pages = who(page("app"))
        // Aurora Store answers here too, but it only reads the package of an app, and would open its first page.
        val asked = who(Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=app"))).filterKeys { !it.startsWith("com.aurora.store") }
        val empty = who(Intent(FDROID))
        list.value = (pages + asked + empty).map { (id, name) ->
            Store(id, name, if (id in asked) Asks.Yes else if (id in empty) Asks.Empty else Asks.No, id in pages)
        }.sortedBy { store -> FREE.indexOfFirst { store.id.startsWith(it) }.let { if (it < 0) FREE.size else it } }
    }

    private fun who(ask: Intent): Map<String, String> {
        val packages = context.packageManager
        return packages.anyFor(ask).associate { it.activityInfo.packageName to it.activityInfo.applicationInfo.loadLabel(packages).toString() }
    }

    /** Where to open the page of an app of F-Droid: the store that was [chosen], or the first; null for the browser. */
    fun home(chosen: String?): Store? = if (chosen == "") null else all.value.filter { it.pages }.let { some -> some.firstOrNull { it.id == chosen } ?: some.firstOrNull() }

    fun open(app: Listed, store: Store?): Intent =
        if (store == null) Intent(Intent.ACTION_VIEW, Uri.parse("https://f-droid.org/packages/${app.id}/")) else page(app.id).setPackage(store.id)

    fun search(typed: String, store: Store): Intent = when (store.asks) {
        Asks.Yes -> Intent(Intent.ACTION_VIEW, Uri.Builder().scheme("market").authority("search").appendQueryParameter("q", typed).build())
        else -> Intent(FDROID)
    }.setPackage(store.id)

    private fun page(id: String) = Intent(Intent.ACTION_VIEW, Uri.Builder().scheme("market").authority("details").appendQueryParameter("id", id).build())

    private companion object {
        /** The search of the new F-Droid. */
        const val FDROID = "org.fdroid.action.SEARCH"

        /** Those that have the apps of F-Droid, then the one that has the others without an account. */
        val FREE = listOf("org.fdroid", "com.looker.droidify", "com.machiav3lli.fdroid", "com.aurora.store")
    }
}
