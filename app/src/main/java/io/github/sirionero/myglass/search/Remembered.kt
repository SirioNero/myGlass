package io.github.sirionero.myglass.search

import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileNotFoundException

/** Something the search remembers, in a file of its own: read and written away from the screen, one change at a time. */
class Remembered<T>(file: File, private val serial: KSerializer<T>, first: T, scope: CoroutineScope) {
    private val file = AtomicFile(file)
    private val changes = Channel<(T) -> T>(Channel.UNLIMITED)
    private val state = MutableStateFlow(first)
    val now: StateFlow<T> get() = state

    init {
        scope.launch(Dispatchers.IO) {
            read()?.let { state.value = it }
            for (change in changes) {
                val before = state.value
                state.value = change(before)
                if (state.value != before) write(state.value)
            }
        }
    }

    fun change(how: (T) -> T) {
        changes.trySend(how)
    }

    /** What it is once the file was read, and after all that was asked of it until here: it takes one change at a time. */
    suspend fun known(): T = CompletableDeferred<T>().also { now -> change { it.also(now::complete) } }.await()

    private fun read(): T? = try {
        forgiving.decodeFromString(serial, file.readFully().decodeToString())
    } catch (_: FileNotFoundException) {
        null
    } catch (e: Exception) {
        // Only the kind of the error: its own words come with a piece of the file, and that says which apps are opened.
        Log.w("myGlass", "${file.baseFile.name} can't be read, starting again: ${e.javaClass.simpleName}")
        null
    }

    private fun write(value: T) {
        val out = runCatching { file.startWrite() }.getOrNull() ?: return
        runCatching {
            out.write(forgiving.encodeToString(serial, value).encodeToByteArray())
            file.finishWrite(out)
        }.onFailure {
            file.failWrite(out)
            Log.w("myGlass", "${file.baseFile.name} can't be saved: ${it.javaClass.simpleName}")
        }
    }

    private companion object {
        val forgiving = Json { ignoreUnknownKeys = true }
    }
}
