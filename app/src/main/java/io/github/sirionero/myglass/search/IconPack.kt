package io.github.sirionero.myglass.search

/**
 * Where the icon of each app of the F-Droid list is in the file of the icons, which tools/fdroid/make_list.py makes for the
 * first apps of the list: an index in text at its top, ended by an empty line, and after it the pictures, one after the
 * other in the order of its lines. The first line says what the file is; each of the others the package of an app, how many
 * bytes its picture takes, and the license of the app, which is that of its icon.
 */
class IconPack private constructor(private val spots: Map<String, Spot>) {
    /** A picture: where it begins in the file, how many bytes it takes, and its license. */
    class Spot(val at: Long, val length: Int, val license: String)

    operator fun get(id: String): Spot? = spots[id]

    val size: Int get() = spots.size

    companion object {
        /** In the assets, and not packed again: see [PackedIcons]. */
        const val NAME = "fdroid-icons.pack"

        /** Never larger, the index: past that the file is not one. */
        const val MOST = 1 shl 20

        private const val FIRST = "F-Droid icons"

        /** How many bytes the index takes, if all of it is in [top]; -1 if it isn't, or there is no index. */
        fun length(top: ByteArray): Int {
            for (at in 1 until top.size) if (top[at] == NEW_LINE && top[at - 1] == NEW_LINE) return at + 1
            return -1
        }

        /** The index at the [top] of a file that is [whole] bytes long. Null where all of it isn't there, or it is not one. */
        fun read(top: ByteArray, whole: Long): IconPack? {
            val length = length(top)
            if (length < 0) return null
            val lines = String(top, 0, length - 2, Charsets.UTF_8).split('\n')
            if (lines.first().substringBefore('\t') != FIRST) return null
            var at = length.toLong()
            val spots = HashMap<String, Spot>(lines.size * 2)
            for (line in lines.drop(1)) {
                val fields = line.split('\t')
                val bytes = fields.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 } ?: return null
                if (fields[0].isEmpty() || at + bytes > whole || spots.put(fields[0], Spot(at, bytes, fields.getOrElse(2) { "" })) != null) return null
                at += bytes
            }
            return IconPack(spots)
        }

        private const val NEW_LINE = '\n'.code.toByte()
    }
}
