package io.github.sirionero.myglass.search

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.glass.sampleFor
import io.github.sirionero.myglass.theme.Plates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where the icons of the apps to download come from: a picture each, as it is kept there. Asked away from the main thread. */
interface IconPictures {
    /** The picture of the app [id], as it is kept: PNG, WebP or JPEG. Null if it has none. */
    fun of(id: String): ByteArray?

    /** Nobody is looking for anything: what is kept to find them can go too. */
    fun forget() {}
}

/**
 * The icons of the apps to download, from [pictures]: only those of the rows that are seen, read away from the main thread and
 * drawn as the old icon of an app that is here, as large as they are drawn. The last 40 stay, and go with the list a minute after
 * the search; the page of the measures doesn't count them. Without [pictures] no app has one.
 */
class DownloadIcons(private val context: Context, private val pictures: IconPictures?) {
    /**
     * What an icon is kept by. Of the plates of the theme only their side counts, as for the old icons of the apps here: it lies on
     * one of its own, and in all the themes of a side it is the same picture.
     */
    internal data class Key(val id: String, val side: Int, val shape: IconShape, val light: Boolean) {
        constructor(id: String, side: Int, shape: IconShape, plates: Plates) : this(id, side, shape, plates.light)
    }

    private val drawn = LruCache<Key, Bitmap>(40)

    /** How many times they were forgotten: one that was being drawn then goes with them. */
    @Volatile
    private var forgotten = 0

    /** The icon of the app [id], if it is drawn already. */
    fun now(id: String, side: Int, shape: IconShape, plates: Plates): Bitmap? = drawn.get(Key(id, side, shape, plates))

    /**
     * The icon of the app [id], [side] pixels wide, cut to [shape] and on a plate of its own if it needs one, of the side that [plates]
     * try first if it can: null if it has none.
     */
    suspend fun icon(id: String, side: Int, shape: IconShape, plates: Plates): Bitmap? {
        val key = Key(id, side, shape, plates)
        drawn.get(key)?.let { return it }
        val pictures = pictures ?: return null
        val times = forgotten
        return withContext(Dispatchers.IO) {
            val bytes = runCatching { pictures.of(id) }.getOrNull() ?: return@withContext null
            val picture = decoded(bytes, side) ?: return@withContext null
            // The picture as it was read is not recycled: it goes when nobody has it, as the others.
            IconArt.colour(BitmapDrawable(context.resources, picture), side, shape, plates).art.also { if (times == forgotten) drawn.put(key, it) }
        }
    }

    /** Nobody is looking for anything: the icons go, and what their pictures kept to find them. */
    fun forget() {
        forgotten++
        pictures?.forget()
        drawn.evictAll()
    }
}

/** A picture read as small as it can be to be drawn [side] pixels wide: null if it is none, or larger than an icon can be. */
private fun decoded(bytes: ByteArray, side: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val sample = sampleOf(bounds.outWidth, bounds.outHeight, side) ?: return null
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
}

/**
 * By how much the picture of an icon, [width] by [height] pixels, can be read smaller and still be drawn [side] wide: null for one
 * that is no picture, or larger than any icon, which would take the memory of the others.
 */
internal fun sampleOf(width: Int, height: Int, side: Int): Int? =
    if (width in 1..LARGEST && height in 1..LARGEST) sampleFor(width, height, side, side) else null

private const val LARGEST = 4096
