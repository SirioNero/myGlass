package io.github.sirionero.myglass.search

/** A folder of the phone, shared by the files in it: "DCIM/Camera/" of a [volume]. */
class Folder(val volume: String, val path: String) {
    val words: String = wordsOf(path)

    /** Its own name, without the folders it is in. */
    val name: String get() = path.trimEnd('/').substringAfterLast('/')

    /** The words of what somebody has made there: not of the first folder, as Music, which every phone has. */
    internal val within: String by lazy(LazyThreadSafetyMode.PUBLICATION) { wordsOf(path.substringAfter('/')) }
}

/**
 * A file of the phone, as Android's own list of them has it. [media] says whether it is also in that of the pictures, of
 * the music or of the videos. What a [song] says of itself is not in there: only one that is among the [Songs] has it.
 */
class Filed(val id: Long, val name: String, val folder: Folder, val type: String, val changed: Long, val media: Int = 0, val song: Song? = null) {
    val words: String = wordsOf(name)

    /** An app to install. Android opens it only for apps that may install others, and myGlass is not one: its folder is. */
    val isApp: Boolean get() = type == "application/vnd.android.package-archive"

    /** Opened, it is heard: a song, a recording, a voice message. */
    val plays: Boolean get() = type.startsWith("audio/")

    /** Of those, whether it is a song as far as is known here: when nobody looks for the music, by the folder for it alone. */
    val sings: Boolean get() = song != null || plays && folder.path.startsWith(MUSIC, ignoreCase = true)
}

/**
 * The first [most] files that [wanted] finds. This list has the newest first, and so what is found: before the files
 * whose name has every word, then those that need their folder for some ("invoices 2025" is 2025.pdf in Invoices), and
 * last all that is in a folder with that name. The little words count only while something has them too. Those of the
 * [songs] that the same words find are left out: who looks for them too has them there. Any other song stays, or it would be
 * nowhere: "love" is in mylovesong.mp3, but it is no word of that song. It says that it is one. [goOn] is called now and
 * then, and stops the search by throwing.
 */
fun List<Filed>.find(wanted: Wanted, most: Int, songs: Songs? = null, goOn: () -> Unit = {}): List<Filed> {
    val there = songs?.find(wanted, Int.MAX_VALUE, goOn).orEmpty().mapTo(HashSet()) { it.id }
    val found = having(wanted, most, there, goOn) ?: wanted.telling.takeIf { it !== wanted }?.let { having(it, most, there, goOn) }.orEmpty()
    return if (songs == null) found else found.map { songs[it] ?: it }
}

/** Those with all the words, but for what is [elsewhere], by its number. Null if there is none, not even there. */
private fun List<Filed>.having(wanted: Wanted, most: Int, elsewhere: Set<Long>, goOn: () -> Unit): List<Filed>? {
    if (wanted.whole.length < 2) return null
    val levels = List(LEVELS) { ArrayList<Filed>() }
    val folders = HashMap<Folder, Int>()
    val every = (1 shl wanted.words.size.coerceAtMost(30)) - 1
    var some = false
    for (i in indices) {
        if (i % 512 == 0) goOn()
        val file = this[i]
        val level = when {
            wanted.starts.all { it in file.words } -> 0
            wanted.whole.length >= 3 && wanted.words.all { it in file.words } -> 1
            else -> {
                val there = folders.getOrPut(file.folder) { bits(wanted) { it in file.folder.words } }
                if (there == 0) continue
                if (there == every) 3 else if (there or bits(wanted) { it in file.words } == every) 2 else continue
            }
        }
        some = true
        if (levels[level].size < most && file.id !in elsewhere) levels[level] += file
        if (levels[0].size == most) break
    }
    return if (some) levels.flatten().take(most) else null
}

private const val LEVELS = 4

/** The folder that every phone has for the songs. */
internal const val MUSIC = "Music/"

/** Which of the words that were typed something [has], one bit for each. */
private inline fun bits(wanted: Wanted, has: (String) -> Boolean): Int {
    var bits = 0
    for (i in 0 until wanted.starts.size.coerceAtMost(30)) if (has(wanted.starts[i])) bits = bits or (1 shl i)
    return bits
}
