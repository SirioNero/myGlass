package io.github.sirionero.myglass.search

import android.content.Context
import android.content.pm.LauncherApps
import io.github.sirionero.myglass.apps.AppEntry

/**
 * What the apps offer to do at once. Android gives it only to the default Home. It is [read] when the list of the apps opens, so
 * that it is there from the first letter, and it stays. What is turned on after that is not there yet: then [again] has to have
 * it read.
 */
class Shortcuts(private val context: Context, private val again: () -> Unit) {
    /** Those of one kind, as the source that finds them keeps them. */
    inner class Kind<T> : Memory {
        @Volatile var all: List<Named<T>> = emptyList()
            private set
        private var on = true

        override fun refresh() {}

        /** They are few. */
        override fun drop() {}

        override fun turn(on: Boolean) {
            synchronized(this) {
                if (on == this.on) return
                this.on = on
                all = emptyList()
            }
            if (on) again()
        }

        @Synchronized
        internal fun put(list: List<Named<T>>) {
            if (on) all = list
        }
    }

    val actions = Kind<Found.Action>()

    fun read(list: List<AppEntry>) = actions.put(everyAction(list))

    /** The quick actions of every app. */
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
}
