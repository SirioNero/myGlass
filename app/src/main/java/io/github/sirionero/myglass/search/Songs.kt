package io.github.sirionero.myglass.search

/** Something that a song says of itself, as it is shown and as it is found. The songs that say the same have the same one. */
class Tag(val text: String) {
    internal val name = Name(text)
}

/** What a song says of itself. Who made it and the record it is from are there only when it says so. */
class Song(val title: Tag, val artist: Tag?, val album: Tag?) {
    internal val names = listOfNotNull(title, artist, album).map { it.name }
}

/** What Android says where a song does not say who made it. */
private const val NOBODY = "<unknown>"

/**
 * Whether a file that can be heard is a song. For Android it is [music] wherever it is, but in the folders for the
 * recordings, the ringtones and the like: and so are a voice message that a chat has received, and a note that an app has
 * put among the documents. Nobody has written in those who made them. Out of the folder for the music a song has to say it.
 */
fun isSong(music: Boolean, recording: Boolean, path: String, artist: String?): Boolean =
    music && !recording && (path.startsWith(MUSIC, ignoreCase = true) || artist != null)

/** Makes the songs out of what Android knows of them. On the disk the folders that hold all the others are called as these [roots]. */
class Tags(private val roots: Set<String> = emptySet()) {
    private val made = HashMap<String, Tag>()

    fun artist(text: String?): String? = told(text)?.takeIf { it != NOBODY }

    /**
     * The song in the file [name] of a [folder]. Where it does not say its record Android says the folder, which may well
     * be called as the record: but not if it is one of those that every phone has, as Download. Of a file that is in none it
     * says one of the [roots], "0" or the number of a card.
     */
    fun song(name: String, folder: Folder, title: String?, artist: String?, album: String?): Song {
        val path = folder.path.trim('/')
        val record = told(album)?.takeIf { it != NOBODY && if (path.isEmpty()) it !in roots else it != path || '/' in path }
        return Song(Tag(told(title) ?: name), artist?.let(::tag), record?.let(::tag))
    }

    private fun tag(text: String): Tag = made.getOrPut(text) { Tag(text) }
}

/** The songs of the phone, the newest first. */
class Songs(private val list: List<Filed>) {
    /** Android gives a file the same number here and among all the files. */
    private val byId = list.associateBy { it.id }

    /** This [file] as the song that it is; null if it is none. */
    operator fun get(file: Filed): Filed? = byId[file.id]

    /**
     * The first [most] that [wanted] finds: those that are called so, those of who is, those of a record that is, and then
     * those that have all the words only in more than one of these, or in the names of the file and of its folder. Among
     * those as good as each other the newest are first. When nothing is found the little words that were typed don't count.
     * [goOn] is called now and then, and stops the search by throwing.
     */
    fun find(wanted: Wanted, most: Int, goOn: () -> Unit = {}): List<Filed> {
        if (wanted.whole.length < 2) return emptyList()
        val telling = wanted.telling
        return best(most, goOn) { file, song -> level(file, song, wanted) }
            .ifEmpty { if (telling === wanted) emptyList() else best(most, goOn) { file, song -> level(file, song, telling) } }
    }

    /**
     * The same, but when nothing is found one of the words may have a mistake. Only if what was typed is nowhere among all
     * the [files] either: "conto" is right in "Conto corrente.pdf", and who types it is not after "Canto".
     */
    internal inline fun findNearly(wanted: Wanted, most: Int, noinline goOn: () -> Unit = {}, files: () -> List<Filed>): List<Filed> =
        find(wanted, most, goOn).ifEmpty { if (files().find(wanted, 1, goOn = goOn).isEmpty()) nearly(wanted.telling, most, goOn) else emptyList() }

    internal fun nearly(wanted: Wanted, most: Int, goOn: () -> Unit): List<Filed> =
        best(most, goOn) { file, song -> if (song.names.nearly(wanted.starts.filterNot { has(file, song, it) })) 0 else -1 }

    /** The first [most] by their [level], from 0 up: those with less are not what is looked for. */
    private inline fun best(most: Int, goOn: () -> Unit, level: (Filed, Song) -> Int): List<Filed> {
        val levels = List(LEVELS) { ArrayList<Filed>() }
        for (i in list.indices) {
            if (i % 512 == 0) goOn()
            val file = list[i]
            val at = level(file, file.song ?: continue)
            if (at >= 0 && levels[at].size < most) levels[at] += file
            if (levels[0].size == most) break
        }
        return levels.flatten().take(most)
    }

    private fun level(file: Filed, song: Song, wanted: Wanted): Int {
        // Whole, from the start or another of its words: 0, 1 and 2.
        song.title.name.starts(wanted, sure = true)?.let { return it.ordinal }
        if (song.artist?.name?.starts(wanted, sure = true) != null) return 3
        if (song.album?.name?.starts(wanted, sure = true) != null) return 4
        return if (wanted.starts.all { has(file, song, it) }) 5 else -1
    }

    private fun has(file: Filed, song: Song, start: String): Boolean =
        song.names.any { start in it } || start in file.words || start in file.folder.within

    private companion object {
        const val LEVELS = 6
    }
}
