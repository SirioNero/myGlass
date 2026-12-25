package io.github.sirionero.myglass.glass

import android.graphics.Bitmap
import io.github.sirionero.myglass.ui.Keeps
import io.github.sirionero.myglass.ui.Pictures
import java.util.WeakHashMap

/**
 * The pictures myGlass keeps, by what they are for: the page that measures the Home says where its memory goes. Nothing
 * is kept by being counted here: a picture that nobody has any more leaves by itself, and one that was let go counts for
 * nothing.
 */
object Held {
    private val all = WeakHashMap<Bitmap, Keeps>()

    private val names = WeakHashMap<Bitmap, String>()

    fun put(picture: Bitmap, kind: Keeps, name: String = "") = synchronized(all) {
        all[picture] = kind
        names[picture] = name
    }

    /** Probe: each of them by its name, and whether something keeps it on purpose. */
    fun told(cached: Collection<Bitmap>): List<String> = synchronized(all) {
        all.filter { !it.key.isRecycled }.map { (picture, kind) ->
            val kept = if (cached.any { it === picture }) "cached" else "LOOSE"
            "$kind $kept ${picture.width}x${picture.height} ${picture.allocationByteCount} #${Integer.toHexString(System.identityHashCode(picture))} ${names[picture]}"
        }.sorted()
    }

    /** How many there are of each kind now, and what they take. */
    fun now(): Map<Keeps, Pictures> = synchronized(all) {
        Keeps.entries.associateWith { kind ->
            val those = all.filter { (picture, its) -> its == kind && !picture.isRecycled }.keys
            Pictures(those.size, those.sumOf { it.allocationByteCount.toLong() })
        }
    }
}

/** The same picture, counted from now on as one that myGlass keeps for this. */
fun Bitmap.held(kind: Keeps, name: String = ""): Bitmap = also { Held.put(it, kind, name) }
