package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.AppKind
import io.github.sirionero.myglass.search.ByNumber
import io.github.sirionero.myglass.search.Filed
import io.github.sirionero.myglass.search.Folder
import io.github.sirionero.myglass.search.MOST_THINGS
import io.github.sirionero.myglass.search.Message
import io.github.sirionero.myglass.search.Named
import io.github.sirionero.myglass.search.Numbers
import io.github.sirionero.myglass.search.Person
import io.github.sirionero.myglass.search.Songs
import io.github.sirionero.myglass.search.Tags
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Things
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.Writer
import io.github.sirionero.myglass.search.downloads
import io.github.sirionero.myglass.search.find
import io.github.sirionero.myglass.search.named
import io.github.sirionero.myglass.search.readListed
import io.github.sirionero.myglass.search.sum
import io.github.sirionero.myglass.search.turned
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.random.Random

/**
 * How long one letter takes. The machines of GitHub are not phones, and share their time with others: the limits are
 * far from what is measured, and catch only a search that became ten times slower. What is measured is in the log.
 */
class SearchSpeedTest {
    private val random = Random(7)
    private val pieces = listOf("ma", "ri", "ca", "lo", "ne", "sta", "pho", "to", "mes", "sa", "ge", "blu", "net", "wa", "ve", "no", "te", "cal", "cu", "la")
    private fun word() = buildString { repeat(random.nextInt(2, 5)) { append(pieces[random.nextInt(pieces.size)]) } }
    private fun name(words: Int) = List(words) { word().replaceFirstChar { it.uppercase() } }.joinToString(" ")

    /** Somebody types these, a letter at a time. */
    private val typed = listOf("whatsapp", "calcolatrice", "mari foto", "12*7", "3,5 km in miglia", "zzzzzz", "impostazioni wifi")
        .flatMap { text -> text.indices.map { text.take(it + 1) } }

    /** The middle one of the times of every letter, or of these [texts], and the longest, in milliseconds. */
    private fun time(what: String, texts: List<String> = typed, search: (Wanted) -> Any?): Pair<Double, Double> {
        repeat(30) { for (text in texts) search(Wanted(text)) }
        val times = texts.map { text ->
            // The best of a few: the rest of the machine is not what is measured.
            List(5) {
                val start = System.nanoTime()
                search(Wanted(text))
                (System.nanoTime() - start) / 1e6
            }.min()
        }.sorted()
        println("search: $what: %.2f ms, at most %.2f ms".format(Locale.ROOT, times[times.size / 2], times.last()))
        return times[times.size / 2] to times.last()
    }

    @Test
    fun `what is done in the frame of a letter takes a few milliseconds`() {
        val kinds = AppKind.entries
        val apps = List(300) { Named(it, name(random.nextInt(1, 4)), listOf(name(2)), kinds[it % kinds.size].words, about = name(10)) }
        val actions = List(1200) { Named(it, name(random.nextInt(1, 5)), inside = name(2)) }
        // An app may publish fifteen, and Android keeps some more for its notifications.
        val chats = List(600) { Named(it, name(random.nextInt(2, 4)), listOf(name(1)), inside = name(1)) }
        val numbers = Numbers(Locale.ITALY)
        val now = { wanted: Wanted ->
            listOf(sum(wanted.typed, numbers), turned(wanted.typed, numbers), apps.find(wanted, guess = true) { it / 300.0 }, actions.find(wanted), chats.find(wanted))
        }
        val (_, most) = time("300 apps, 1200 actions, 600 chats, sums, one letter", search = now)
        assertTrue("$most", most < 25)
        val (_, pasted) = time("the same, 5000 words pasted", listOf(name(5000)), now)
        assertTrue("$pasted", pasted < 25)
    }

    @Test
    fun `what the words ask is read in the frame of a letter`() {
        val phrases = listOf(
            "dov'è Anna Rossi", "accendi la luce in cucina", "attiva un timer di dieci minuti", "metti la sveglia alle sette e mezza",
            "set a timer for an hour and a half", "wake me up at 6:30", "Dentista martedì alle 15.", "timer di 1 ora, 20 minuti e 30 secondi",
        )
        val letters = phrases.flatMap { phrase -> phrase.indices.map { phrase.take(it + 1) } }
        val (_, most) = time("what the words ask, one letter", letters) { wanted -> errandAt(wanted.typed) }
        assertTrue("$most", most < 10)
        val (_, pasted) = time("the same, 5000 words pasted", listOf("sveglia alle 7 " + name(5000))) { wanted -> errandAt(wanted.typed) }
        assertTrue("$pasted", pasted < 10)
    }

    @Test
    fun `the things of a house, as many as are ever read, are looked through in the frame of a letter`() {
        val kinds = ThingKind.entries
        val rooms = List(40) { name(random.nextInt(1, 3)) }
        val all = List(MOST_THINGS) { Thing("thing.$it", name(random.nextInt(1, 5)), kinds[it % kinds.size], rooms[random.nextInt(rooms.size)], name(random.nextInt(1, 6))) }
        val start = System.nanoTime()
        val things = Things(all)
        println("search: $MOST_THINGS things of a house read in %.0f ms".format(Locale.ROOT, (System.nanoTime() - start) / 1e6))
        val (_, most) = time("$MOST_THINGS things of a house, one letter", typed + listOf("luci ma", "ma ri", "luci ${rooms[0]} ma")) { wanted -> things.find(wanted, 20) }
        assertTrue("$most", most < 25)
        val (_, pasted) = time("the same, 5000 words pasted", listOf(name(5000))) { wanted -> things.find(wanted, 20) }
        assertTrue("$pasted", pasted < 25)
    }

    @Test
    fun `twenty thousand files are looked through between a letter and the next`() {
        val folders = List(400) { Folder("external_primary", name(3).replace(' ', '/') + "/") }
        val files = List(20_000) { Filed(it.toLong(), "${name(random.nextInt(1, 4))} ${random.nextInt(9999)}.jpg", folders[random.nextInt(folders.size)], "image/jpeg", 0) }
        val (_, most) = time("20000 files, one letter") { wanted -> files.find(wanted, 20) }
        assertTrue("$most", most < 100)
    }

    @Test
    fun `five thousand songs among them are looked through as well`() {
        val folders = List(400) { Folder("external_primary", name(3).replace(' ', '/') + "/") }
        val artists = List(300) { name(random.nextInt(1, 4)) }
        val records = List(600) { name(random.nextInt(1, 5)) }
        val tags = Tags()
        // As Android has them: a song is also among the files, where it says nothing of itself.
        val songs = List(5000) {
            val folder = folders[random.nextInt(folders.size)]
            val file = "%02d - %s.mp3".format(random.nextInt(1, 20), name(random.nextInt(1, 5)))
            val song = tags.song(file, folder, name(random.nextInt(1, 6)), artists[random.nextInt(artists.size)], records[random.nextInt(records.size)])
            Filed(it.toLong(), file, folder, "audio/mpeg", 0, 2, song)
        }
        val files = List(20_000) {
            songs.getOrNull(it)?.let { song -> Filed(song.id, song.name, song.folder, song.type, 0, 2) }
                ?: Filed(it.toLong(), "${name(random.nextInt(1, 4))} ${random.nextInt(9999)}.jpg", folders[random.nextInt(folders.size)], "image/jpeg", 0)
        }
        val apart = Songs(songs)
        val letters = typed + artists.first().let { who -> who.indices.map { who.take(it + 1) } }
        val (_, most) = time("20000 files of which 5000 songs, one letter", letters) { wanted -> apart.findNearly(wanted, 20) { files } to files.find(wanted, 20, apart) }
        assertTrue("$most", most < 100)
    }

    @Test
    fun `ten thousand text messages are looked through between a letter and the next`() {
        // As long as people write them: a few words, or a few lines.
        val from = List(200) { Writer("+39333" + "%07d".format(random.nextInt(9_999_999))) }
        val people = ByNumber(List(500) { Person(it.toLong(), "$it", name(2), null, null, listOf(from.getOrNull(it)?.number ?: "$it"), null) }.named())
        val messages = List(10_000) { Message(it.toLong(), from[random.nextInt(from.size)], name(random.nextInt(2, 30)), it.toLong(), mine = it % 3 == 0) }
        val (_, most) = time("10000 text messages, one letter") { wanted -> messages.find(wanted, 20, people) }
        assertTrue("$most", most < 100)
        // Made to be looked through once, when they are read.
        val start = System.nanoTime()
        val again = messages.map { Message(it.id, it.who, it.said, it.time, it.mine) }
        println("search: ${again.size} text messages made ready in %.0f ms".format(Locale.ROOT, (System.nanoTime() - start) / 1e6))
    }

    @Test
    fun `the list of the apps to download is looked through between a letter and the next`() {
        val lines = File("src/main/assets/fdroid.tsv").readLines()
        repeat(5) { readListed(lines.asSequence(), true, 36) }
        val start = System.nanoTime()
        val list = readListed(lines.asSequence(), true, 36)
        println("search: ${list.size} apps to download read in %.0f ms".format(Locale.ROOT, (System.nanoTime() - start) / 1e6))
        val (_, most) = time("${list.size} apps to download, one letter") { wanted -> list.downloads(wanted, 20) { false } }
        assertTrue("$most", most < 100)
    }
}
