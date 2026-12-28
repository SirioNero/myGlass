package io.github.sirionero.myglass.search

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/**
 * The recent searches of this phone ([Searched]): in a file of its own that backups leave out, and that no copy of myGlass has. It is
 * read and written away from the screen, and one that can't be read is one with none. Nothing of it goes to the log, nor to anybody.
 */
internal class Recents(private val context: Context, scope: CoroutineScope) {
    private val kept = Remembered(File(context.noBackupFilesDir, "recent.json"), ListSerializer(Searched.serializer()), emptyList(), scope)

    init {
        // What was kept of somebody beyond the number of the contact goes as soon as the file is read, and from it too ([plain]).
        kept.change { it.plain() }
    }

    /** All that the file has, also those that are too old by now: [fresh] says which are still there. */
    val all: StateFlow<List<Searched>> get() = kept.now

    /** These [words] reached something now, kept so many [days]; [sendable] says whether they may say something of the person. */
    fun add(words: String, reached: Reached?, sendable: Boolean, days: Int) {
        val now = now()
        val one = searchedOf(words, reached, sendable, now) ?: return
        kept.change { it.with(one, now, days) }
    }

    /** Without those that are too old, kept so many [days]: the file changes only if some are. */
    fun clean(days: Int) {
        val now = now()
        kept.change { it.fresh(now, days) }
    }

    fun remove(words: String) = kept.change { it.without(words) }

    fun forget() = kept.change { emptyList() }

    /** Now, as both clocks say it: see [Moment]. */
    fun now(): Moment = Moment(System.currentTimeMillis(), boot(), SystemClock.elapsedRealtime())

    /** How many times this phone has started, which Android counts; -1 where it doesn't say. */
    private fun boot(): Int = runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1) }.getOrDefault(-1)
}
