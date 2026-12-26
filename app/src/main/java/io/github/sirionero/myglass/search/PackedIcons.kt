package io.github.sirionero.myglass.search

import android.content.Context
import android.content.res.AssetFileDescriptor
import android.system.Os
import android.util.Log
import java.io.EOFException

/**
 * The icons of the first apps of the list, in the APK: see [IconPack]. The index is read the first time that one is wanted, and goes
 * with the icons; each picture is read where it is, and nothing before it.
 */
class PackedIcons(private val context: Context) : IconPictures {
    private var pack: IconPack? = null
    private var read = false

    override fun of(id: String): ByteArray? {
        val spot = pack()?.get(id) ?: return null
        return context.assets.openFd(IconPack.NAME).use { read(it, spot.at, spot.length) }
    }

    @Synchronized
    override fun forget() {
        pack = null
        read = false
    }

    /** The index of the file, read the first time that an icon is wanted. Null if it is not in the APK as it should be. */
    @Synchronized
    private fun pack(): IconPack? {
        if (!read) {
            read = true
            // Only the kind of the error: nothing else of the file is in the log.
            pack = runCatching { context.assets.openFd(IconPack.NAME).use(::index) }
                .onFailure { Log.w("myGlass", "The icons of the apps to download are not there: ${it.javaClass.simpleName}") }.getOrNull()
        }
        return pack
    }

    /** The index at the top of the [file]: read a piece at a time until it ends, and no farther than it can go. */
    private fun index(file: AssetFileDescriptor): IconPack? {
        var length = 1 shl 16
        while (true) {
            val top = read(file, 0, minOf(length.toLong(), file.length).toInt())
            if (IconPack.length(top) >= 0) return IconPack.read(top, file.length)
            if (top.size.toLong() == file.length || length >= IconPack.MOST) return null
            length *= 2
        }
    }

    /**
     * [length] bytes of the [file] from [at]. It is a piece of the APK that is not packed there, so it can be read where it is: see
     * noCompress in app/build.gradle.kts. Packed, the APK would not open it, and no app would have an icon.
     */
    private fun read(file: AssetFileDescriptor, at: Long, length: Int): ByteArray {
        val bytes = ByteArray(length)
        var done = 0
        while (done < length) {
            val more = Os.pread(file.fileDescriptor, bytes, done, length - done, file.startOffset + at + done)
            if (more <= 0) throw EOFException()
            done += more
        }
        return bytes
    }
}
