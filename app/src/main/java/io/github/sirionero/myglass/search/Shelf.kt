package io.github.sirionero.myglass.search

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** What a source of the search keeps, and when it lets go of it. */
interface Memory {
    /** Whether there is something to look through already, or it still has to be read. */
    val there: Boolean get() = true

    /** Somebody types, and the source is on: what changed since the last time is read again. */
    fun refresh()

    /** For a minute nobody has looked for anything: what is long leaves the memory to others. */
    fun drop()

    /** The source was turned [on], or off: then nothing stays of what it had, and nothing is read. */
    fun turn(on: Boolean)
}

/**
 * A long list, read away from the screen and kept while somebody looks for something. [stamp] says cheaply whether it
 * changed. A letter that is typed may stop waiting for it, but not the reading: the next letter needs it too. When the
 * list goes, what was kept [with] it has to go too, and when its source is off there is [nothing] in it.
 */
class Shelf<T : Any>(
    private val scope: CoroutineScope,
    private val stamp: () -> Any?,
    private val nothing: T,
    private val with: () -> Unit = {},
    private val read: () -> T,
) : Memory {
    private var list: T? = null
    private var of: Any? = null
    private var reading: Deferred<T>? = null
    private var on = true

    @get:Synchronized
    override val there: Boolean get() = !on || list != null

    /** Reads it again if it changed: until then the one that is there serves. */
    @Synchronized
    override fun refresh() {
        on = true
        start()
    }

    /** The list, as soon as it is read. */
    suspend fun now(): T = synchronized(this) {
        if (!on) return nothing
        list?.let { return it }
        start()
    }.await()

    /** The list as it is at this moment: where it has changed since it was read, once it is read again. */
    suspend fun fresh(): T = synchronized(this) {
        if (!on) return nothing
        start()
    }.await()

    @Synchronized
    override fun drop() {
        reading?.cancel()
        reading = null
        list = null
        of = null
        with()
    }

    @Synchronized
    override fun turn(on: Boolean) {
        this.on = on
        if (!on) drop()
    }

    @Synchronized
    private fun start(): Deferred<T> = reading?.takeIf { it.isActive } ?: scope.async(Dispatchers.IO) { take() }.also { reading = it }

    private suspend fun take(): T {
        val here = currentCoroutineContext()
        val now = stamp()
        synchronized(this) {
            // Dropped in the meantime: nobody wants it, and it is not read.
            here.ensureActive()
            list?.takeIf { of == now }?.let { return it }
        }
        val fresh = read()
        synchronized(this) {
            // Or it is not kept.
            here.ensureActive()
            list = fresh
            of = now
        }
        return fresh
    }
}
