package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Filed
import io.github.sirionero.myglass.search.Folder
import io.github.sirionero.myglass.search.Songs
import io.github.sirionero.myglass.search.Tags
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.find
import io.github.sirionero.myglass.search.isSong
import io.github.sirionero.myglass.search.told
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The songs among the files of the phone: which they are, what they say of themselves, and how they are found. */
class SearchSongsTest {
    private val record = Folder("external_primary", "Music/Cenere/")
    private val trip = Folder("external_primary", "Music/Viaggio 2024/")
    private val music = Folder("external_primary", "Music/")
    private val download = Folder("external_primary", "Download/")
    private val notes = Folder("external_primary", "Android/media/com.example.chat/Voice Notes/")
    private val tags = Tags()

    private fun song(id: Long, name: String, folder: Folder, title: String?, artist: String? = "<unknown>", album: String? = folder.name) =
        Filed(id, name, folder, "audio/mpeg", 1000 - id, 2, tags.song(name, folder, title, tags.artist(artist), album))

    /** The newest first, and with what Android says of those without tags: the name of the file, nobody, the folder. */
    private val songs = listOf(
        song(1, "onde.mp3", record, "Onde corte", "Banda Prova", "Cenere"),
        song(2, "02 - prova.mp3", record, "Prova d'orchestra", "Banda Prova", "Cenere"),
        song(3, "track07.mp3", download, "Il vento", "Élise Marchetti"),
        song(4, "Senza nome.mp3", music, "Senza nome"),
        song(5, "Traccia 01.mp3", trip, "Traccia 01"),
        song(6, "cenere.mp3", music, "Cenere", "Nadia", "Live"),
    )

    /** As they are in the list of all the files, which says nothing of who made them. */
    private fun files(of: List<Filed>) = of.map { Filed(it.id, it.name, it.folder, it.type, it.changed, it.media) }
    private fun songs(typed: String, most: Int = 10, files: List<Filed> = files(songs)) = Songs(songs).findNearly(Wanted(typed), most) { files }.map { it.id }

    @Test
    fun `a song is what Android calls music, and says who made it or is with the music`() {
        assertTrue(isSong(music = true, recording = false, path = "Music/Cenere/", artist = null))
        assertTrue(isSong(music = true, recording = false, path = "Music/", artist = "Banda Prova"))
        assertTrue(isSong(music = true, recording = false, path = "Download/", artist = "Banda Prova"))
        // For Android everything is music that is not in the folders for the rest: also what a chat has received, and a note.
        assertFalse(isSong(music = true, recording = false, path = notes.path, artist = null))
        assertFalse(isSong(music = true, recording = false, path = "Documents/Casa/", artist = null))
        assertFalse(isSong(music = true, recording = false, path = "Download/", artist = null))
        // An app that records writes who did it, and may do it among the music.
        assertFalse(isSong(music = false, recording = true, path = "Recordings/", artist = "Recorder"))
        assertFalse(isSong(music = true, recording = true, path = "Music/Recordings/", artist = "Recorder"))
        assertFalse(isSong(music = false, recording = false, path = "Ringtones/", artist = null))
    }

    @Test
    fun `what a song does not say is not shown`() {
        fun said(at: Int) = songs[at].song!!.let { listOf(it.title.text, it.artist?.text, it.album?.text) }
        assertEquals(listOf("Onde corte", "Banda Prova", "Cenere"), said(0))
        // Android has put the folder where the record is missing: a name that every phone has says nothing, another may.
        assertEquals(listOf("Il vento", "Élise Marchetti", null), said(2))
        assertEquals(listOf("Senza nome", null, null), said(3))
        assertEquals(listOf("Traccia 01", null, "Viaggio 2024"), said(4))
        // In no folder at all, on the phone and on a card, it is the name that the disk has for the one that holds the others.
        val disks = Tags(setOf("0", "1A2B-3C4D"))
        fun record(path: String, album: String) = disks.song("a.mp3", Folder("external_primary", path), "Il vento", "Nadia", album).album?.text
        for (root in listOf("0", "1A2B-3C4D")) assertNull(record("/", root))
        for (real in listOf("1989", "25", "Cenere")) assertEquals(real, record("/", real))
        assertEquals("0", record("Music/", "0"))
        // Without even a title it is called as its file.
        assertEquals("rotto.mp3", tags.song("rotto.mp3", music, " \n", null, null).title.text)
        assertNull(tags.artist("<unknown>"))
        assertNull(tags.artist(null))
        // All the songs of a record share what they say of it.
        assertTrue(songs[0].song!!.album === songs[1].song!!.album)
    }

    @Test
    fun `songs are found by title, by who made them, by record and by file`() {
        assertEquals(listOf(1L), songs("onde"))
        // By their title before those of who is called so.
        assertEquals(listOf(2L, 1L), songs("prova"))
        assertEquals(listOf(1L, 2L), songs("banda"))
        assertEquals(listOf(3L), songs("elise"))
        // Called so, then of the record that is, the newest first.
        assertEquals(listOf(6L, 1L, 2L), songs("cenere"))
        assertEquals(listOf(6L, 1L), songs("cenere", most = 2))
        assertEquals(listOf(3L), songs("track07"))
        assertEquals(listOf(5L), songs("viaggio"))
        // In more than one of them, in any order.
        assertEquals(listOf(1L), songs("banda onde"))
        assertEquals(listOf(1L, 2L), songs("cenere banda"))
        assertEquals(listOf(3L), songs("marchetti vento"))
        assertEquals(listOf(5L), songs("traccia 2024"))
    }

    @Test
    fun `nothing is better than any song`() {
        for (typed in listOf("o", "zz", "ande", "nde", "bprova", "banda fuoco")) assertTrue(typed, songs(typed).isEmpty())
        // The folder for the music has all of them, and so says nothing.
        assertTrue(songs("music").isEmpty())
        // The little words don't count, and then one may have a mistake if it is long enough.
        assertEquals(listOf(3L), songs("vento di elise"))
        assertEquals(listOf(3L), songs("marcheti"))
        assertEquals(listOf(6L, 1L, 2L).toSet(), songs("cenerre").toSet())
        assertTrue(songs("vemto").let { it == listOf(3L) })
        assertTrue(songs("banfa fuoco").isEmpty())
    }

    @Test
    fun `a word that is right in the name of a file has no mistake for a song`() {
        val sung = Songs(listOf(song(1, "a.mp3", record, "Canto", "Coro"), song(2, "b.mp3", record, "Belle", "Coro"), song(3, "c.mp3", record, "Frattura", "Coro")))
        val papers = listOf("Conto corrente.pdf", "Bolletta.pdf", "Fattura 12.pdf").mapIndexed { i, name -> Filed(10L + i, name, download, "application/pdf", 0) }
        fun found(typed: String, files: List<Filed>) = sung.findNearly(Wanted(typed), 10) { files }.map { it.id }
        for ((typed, id) in mapOf("conto" to 1L, "bolle" to 2L, "fattura" to 3L)) {
            assertEquals(typed, listOf(id), found(typed, emptyList()))
            assertEquals(typed, emptyList<Long>(), found(typed, papers))
        }
        // It is asked of the files only where it matters.
        assertEquals(listOf(1L), sung.findNearly(Wanted("canto"), 10) { error("nobody has to wait for them") }.map { it.id })
        // Together with another word it is nowhere: there it is a mistake.
        assertEquals(listOf(1L), found("coro conto", papers))
    }

    @Test
    fun `no song is lost, and none is there twice`() {
        val more = songs + listOf(
            song(11, "AUD-20261225-WA0001.mp3", notes, "Buon Natale", "Coro di prova", "Feste"),
            song(12, "mylovesong.mp3", music, "mylovesong"),
            song(13, "onde e mare.mp3", music, "Onde e mare", "Nadia"),
            song(14, "Onde del mare.mp3", trip, "Onde del mare", "Nadia"),
        )
        val others = listOf("Onde e mare.pdf", "Mare.jpg", "cenere e vento.txt", "Prova di volo.pdf").mapIndexed { i, name -> Filed(20L + i, name, if (i % 2 == 0) download else trip, "text/plain", 0) }
        val files = files(more) + others
        val apart = Songs(more)
        // Every word that there is, every piece of one, and all of them two by two with a little word between.
        val words = (more + others).flatMap { file -> listOfNotNull(file.name, file.folder.path, file.song?.title?.text, file.song?.artist?.text, file.song?.album?.text) }
            .flatMap { it.lowercase().split(Regex("[^\\p{L}\\d]+")) }.filter { it.length > 1 }.distinct()
        val pieces = words.flatMap { word -> (0..word.length - 2).flatMap { from -> listOf(word.substring(from), word.substring(0, from + 2)) } }.distinct()
        val typed = pieces + words.flatMap { one -> words.map { "$one di $it" } } + listOf("onde del mare", "onde e il mare", "mp3", "marcheti")
        assertTrue("${typed.size}", typed.size > 1000)
        for (wanted in typed.map(::Wanted)) {
            val before = files.find(wanted, 100).associate { it.id to it.name }
            val now = files.find(wanted, 100, apart).associate { it.id to it.name }
            val sung = apart.findNearly(wanted, 100) { files }.map { it.id }
            for ((id, name) in before) assertTrue("${wanted.typed}: $name", (id in now) != (id in sung))
            assertTrue("${wanted.typed}: ${now.values}", before.keys.containsAll(now.keys))
        }
    }

    @Test
    fun `a song is not among the files too, and a voice message is`() {
        val voice = Filed(9, "PTT-20261225-WA0001.opus", notes, "audio/ogg", 990, 2)
        val files = listOf(voice) + files(songs)
        val apart = Songs(songs)
        assertEquals(emptyList<Long>(), files.find(Wanted("onde"), 10, apart).map { it.id })
        assertEquals(listOf(9L), files.find(Wanted("ptt"), 10, apart).map { it.id })
        assertEquals(listOf(9L), files.find(Wanted("voice"), 10, apart).map { it.id })
        // In the middle of a word only the name of a file is looked for: as a file it is still there.
        assertEquals(listOf(1L), files.find(Wanted("nde"), 10, apart).map { it.id })
        // Who doesn't look for the music has them as files, as ever.
        assertEquals(listOf(1L), files.find(Wanted("onde"), 10).map { it.id })
        assertEquals(songs.map { it.id }, files.find(Wanted("mp3"), 10).map { it.id })
    }

    @Test
    fun `a song is known as one also among the files, and a recording is not one`() {
        val voice = Filed(9, "PTT-20261225-WA0001.opus", notes, "audio/ogg", 990, 2)
        val files = listOf(voice, Filed(8, "copertina.jpg", record, "image/jpeg", 0, 1)) + files(songs)
        fun sings(typed: String, songs: Songs?) = files.find(Wanted(typed), 10, songs).single().sings
        // Wherever it is, when the songs are looked for too: then it says what it is, and has its picture.
        assertTrue(sings("rack07", Songs(songs)))
        assertEquals("Il vento", files.find(Wanted("rack07"), 10, Songs(songs)).single().song?.title?.text)
        assertFalse(sings("ptt", Songs(songs)))
        // When they are not, only one that is with the music is known to be a song.
        assertTrue(sings("onde", null))
        assertFalse(sings("rack07", null))
        assertFalse(sings("ptt", null))
        assertFalse(sings("copertina", null))
    }

    @Test
    fun `another letter stops the search among the songs`() {
        var asked = 0
        assertTrue(runCatching { Songs(songs).findNearly(Wanted("onde"), 10, { asked++; error("stop") }) { emptyList() } }.isFailure)
        assertEquals(1, asked)
    }

    @Test
    fun `what others say of themselves is one line, and not a long one`() {
        assertEquals("Onde corte", told("  Onde\n\t corte\u0000 "))
        assertEquals("a b", told("a\u2028\u2029b"))
        for (nothing in listOf(null, "", " ", "\n\r\t", "\u0000")) assertNull(told(nothing))
        val long = told("x".repeat(100_000))!!
        assertTrue("${long.length}", long.length in 100..200)
        // An emoji is there whole or not at all.
        assertFalse(told("x" + "\uD83C\uDFB5".repeat(200))!!.last().isHighSurrogate())
    }
}
