package io.github.sirionero.myglass.search

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * A long list, read away from the screen and kept while somebody looks for something. [stamp] says cheaply whether it
 * changed. A letter that is typed may stop waiting for it, but not the reading: the next letter needs it too.
 */
class Shelf<T>(private val scope: CoroutineScope, private val stamp: () -> Any?, private val read: () -> List<T>) {
    private var list: List<T>? = null
    private var of: Any? = null
    private var reading: Deferred<List<T>>? = null

    /** Reads it again if it changed: until then the one that is there serves. */
    fun refresh() {
        start()
    }

    suspend fun all(): List<T> = (synchronized(this) { list } ?: start().await())

    /** Leaves the memory to others. */
    @Synchronized
    fun drop() {
        reading?.cancel()
        reading = null
        list = null
        of = null
    }

    @Synchronized
    private fun start(): Deferred<List<T>> = reading?.takeIf { it.isActive } ?: scope.async(Dispatchers.IO) { take() }.also { reading = it }

    private suspend fun take(): List<T> {
        val now = stamp()
        synchronized(this) { list?.takeIf { of == now } }?.let { return it }
        val fresh = read()
        // Dropped in the meantime: it is not kept.
        currentCoroutineContext().ensureActive()
        synchronized(this) {
            list = fresh
            of = now
        }
        return fresh
    }
}
