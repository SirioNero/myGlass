package io.github.sirionero.myglass.apps

import android.content.Context
import io.github.sirionero.myglass.search.Often
import io.github.sirionero.myglass.search.Remembered
import io.github.sirionero.myglass.search.opened
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File

/**
 * How much each app is opened from myGlass, by its key: the search shows first those that are opened more. It stays on
 * this phone, in a file that backups leave out, and nobody else is told.
 */
class Opened(context: Context, scope: CoroutineScope) {
    private val kept = Remembered(File(context.noBackupFilesDir, "opened.json"), MapSerializer(String.serializer(), Often.serializer()), emptyMap(), scope)
    val now: StateFlow<Map<String, Often>> get() = kept.now

    fun count(app: AppEntry) = kept.change { it.opened(app.key, System.currentTimeMillis()) }

    fun forget() = kept.change { emptyMap() }
}
