package io.github.sirionero.myglass

import android.media.session.PlaybackState
import androidx.compose.ui.graphics.ImageBitmap
import io.github.sirionero.myglass.playing.COVER_MOST
import io.github.sirionero.myglass.playing.COVER_WAITS
import io.github.sirionero.myglass.playing.Cover
import io.github.sirionero.myglass.playing.Heard
import io.github.sirionero.myglass.playing.Key
import io.github.sirionero.myglass.playing.Keys
import io.github.sirionero.myglass.playing.Playing
import io.github.sirionero.myglass.playing.Touch
import io.github.sirionero.myglass.playing.awaiting
import io.github.sirionero.myglass.playing.coverSide
import io.github.sirionero.myglass.playing.firstTold
import io.github.sirionero.myglass.playing.keys
import io.github.sirionero.myglass.playing.quiet
import io.github.sirionero.myglass.playing.toShow
import io.github.sirionero.myglass.playing.touch
import io.github.sirionero.myglass.playing.which
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy

/** Which of the apps that play is shown, and what is made of what it says. No song here is a song. */
class PlayingTest {
    private data class One(val name: String, override val plays: Boolean = false, override val title: String? = "A song of $name", override val artist: String? = null) : Heard

    private fun List<One>.shown(last: String? = null) = toShow { it.name == last }?.name

    @Test
    fun `the first that plays is shown, whatever was shown before`() {
        assertEquals("b", listOf(One("a"), One("b", plays = true), One("c", plays = true)).shown())
        assertEquals("b", listOf(One("a"), One("b", plays = true), One("c", plays = true)).shown(last = "a"))
        assertEquals("the one that Android has first", "b", listOf(One("b", plays = true), One("c", plays = true)).shown(last = "c"))
    }

    @Test
    fun `when nothing plays it is the one of before that waits, and without it the first with a title`() {
        val those = listOf(One("a"), One("b"), One("c"))
        assertEquals("b", those.shown(last = "b"))
        assertEquals("it isn't there any more", "a", those.shown(last = "z"))
        assertEquals("a", those.shown())
        // Who plays it says enough of one that plays or was shown, and not of one that nobody has heard.
        val nameless = One("a", title = null, artist = "Somebody")
        assertEquals("c", listOf(nameless, One("c")).shown())
        assertEquals("a", listOf(nameless, One("c")).shown(last = "a"))
        assertEquals("a", listOf(nameless.copy(plays = true), One("c")).shown())
        assertNull(listOf(nameless).shown())
    }

    @Test
    fun `one that says neither what it plays nor who plays it does not count, even while it plays`() {
        val mute = One("a", plays = true, title = null)
        assertNull(listOf(mute).shown())
        assertNull(listOf(mute).shown(last = "a"))
        assertEquals("b", listOf(mute, One("b")).shown())
        assertNull(emptyList<One>().shown(last = "a"))
    }

    @Test
    fun `a key has an answer only if the app says that it does`() {
        assertEquals(emptySet<Key>(), keys(0, plays = true))
        assertEquals(setOf(Key.Before), keys(PlaybackState.ACTION_SKIP_TO_PREVIOUS, plays = true))
        assertEquals(setOf(Key.After), keys(PlaybackState.ACTION_SKIP_TO_NEXT, plays = false))
        // What the one in the middle does is another thing while it plays.
        assertEquals(setOf(Key.Play), keys(PlaybackState.ACTION_PAUSE, plays = true))
        assertEquals(emptySet<Key>(), keys(PlaybackState.ACTION_PAUSE, plays = false))
        assertEquals(setOf(Key.Play), keys(PlaybackState.ACTION_PLAY, plays = false))
        assertEquals(emptySet<Key>(), keys(PlaybackState.ACTION_PLAY, plays = true))
        for (plays in listOf(true, false)) assertEquals(setOf(Key.Play), keys(PlaybackState.ACTION_PLAY_PAUSE, plays))
        assertEquals(emptySet<Key>(), keys(PlaybackState.ACTION_STOP or PlaybackState.ACTION_SEEK_TO or PlaybackState.ACTION_SET_RATING, plays = true))
        assertEquals(Key.entries.toSet(), keys(-1L, plays = true))
        assertEquals("in the order that they are in", listOf(Key.Before, Key.Play, Key.After), keys(-1L, plays = false).toList())
    }

    @Test
    fun `what an app writes is on one line, and no longer than there is room for`() {
        assertEquals("A light left on", firstTold({ null }, { " \n" }, { "A light\n\tleft   on " }, { "not this one" }))
        assertNull(firstTold({ null }, { "" }, { "\u0000\u0007 " }))
        val long = checkNotNull(firstTold({ "la ".repeat(100_000) }))
        assertTrue("${long.length}", long.length in 100..200)
        // Of what comes after the first that says something nothing is read: it may be what can't be.
        assertEquals("here", firstTold({ "here" }, { error("never asked") }))
    }

    @Test
    fun `what looks the same is the same, and what does not is not`() {
        val song = Playing.Song("org.example.player", "A light left on", "Velvet Quartet", plays = true, keys = setOf(Key.Play, Key.After), cover = null)
        assertEquals(song, song.copy(keys = linkedSetOf(Key.After, Key.Play)))
        for (other in listOf(song.copy(title = "Another"), song.copy(artist = null), song.copy(plays = false), song.copy(keys = setOf(Key.Play)), song.copy(app = "org.example.other")))
            assertNotEquals(song, other)
        assertEquals(Playing.Silence("a"), Playing.Silence("a"))
        assertNotEquals(Playing.Silence(null), Playing.Refused)
    }

    @Test
    fun `a cover is as large as it is shown, and never larger than it came or than the most there may be`() {
        assertEquals(480, coverSide(3000, 3000, 480))
        assertEquals("one that is not square is cut to its shorter side", 300, coverSide(1280, 300, 480))
        assertEquals(120, coverSide(120, 120, 480))
        assertEquals(COVER_MOST, coverSide(3000, 3000, 2000))
        assertEquals(1, coverSide(0, 0, 480))
        assertEquals(1, coverSide(300, 300, 0))
    }

    /** A cover that nobody looks at. */
    private fun cover() = Cover(Proxy.newProxyInstance(javaClass.classLoader, arrayOf(ImageBitmap::class.java)) { _, _, _ -> error("not read") } as ImageBitmap)

    private val bare = Playing.Song("org.example.player", "A light left on", "Velvet Quartet", plays = true, keys = setOf(Key.Play), cover = null)

    @Test
    fun `the cover of before stays a moment for the next song of the same app, and no longer`() {
        val old = cover()
        val before = bare.copy(title = "The last tram", cover = old)
        for (since in listOf(0L, 200L, COVER_WAITS - 1)) {
            assertEquals("$since", bare.copy(cover = old), bare.awaiting(before, since))
            assertEquals("another app has nothing to do with it", bare.copy(late = true), bare.awaiting(before.copy(app = "org.example.other"), since))
        }
        for (since in listOf(COVER_WAITS, 60_000L)) assertEquals("$since", bare, bare.awaiting(before, since))
        val own = bare.copy(cover = cover())
        for (since in listOf(0L, 60_000L)) assertEquals("its own is there at once", own, own.awaiting(before, since))
    }

    @Test
    fun `a cover that comes late has its place, unless the app has just had a song without one`() {
        // Whatever was there, the words are beside a cover that may come, and after that beside the icon.
        for (before in listOf(null, Playing.Refused, Playing.Silence(bare.app), bare.copy(app = "org.example.other"))) {
            val waited = bare.awaiting(before, 0)
            assertEquals("$before", bare.copy(late = true), waited)
            assertEquals(Keys.All, waited.which)
            assertEquals("it may say something else meanwhile", waited.copy(plays = false), bare.copy(plays = false).awaiting(waited, 300))
            assertEquals("the next one is waited for as long", waited.copy(title = "The last tram"), bare.copy(title = "The last tram").awaiting(waited, 0))
            assertEquals(bare, bare.awaiting(waited, COVER_WAITS))
        }
        assertEquals(Keys.Bare, bare.which)
        assertEquals(Keys.All, bare.copy(cover = cover()).which)
        // The next one of that app, or the same with the Home back: they would go there and back each time.
        for (title in listOf(bare.title, "The last tram")) assertEquals(bare.copy(title = title), bare.copy(title = title).awaiting(bare, 0))
    }

    @Test
    fun `that it is not allowed is said before that nothing plays`() {
        val refused = quiet(allowed = false) { error("who played last isn't asked: Android would say no") }
        assertEquals(Playing.Refused, refused)
        assertEquals(Touch.Allow, refused.touch(null))
        for (silence in listOf(Playing.Silence(null), Playing.Silence("a.player"))) assertEquals(silence, quiet(allowed = true) { silence })
    }

    @Test
    fun `a touch does what is written there, and nothing where there is nothing to do`() {
        val song = Playing.Song("org.example.player", "A light left on", null, plays = true, keys = setOf(Key.Play), cover = null)
        assertEquals(Touch.Press(Key.Play), song.touch(Key.Play))
        assertNull("a key that the app doesn't give is there, and has no answer", song.touch(Key.After))
        assertEquals(Touch.Open, song.touch(null))

        val last = Playing.Silence("org.example.player")
        assertEquals(Keys.Play, last.which)
        assertEquals("only a finger has it go on", Touch.Press(Key.Play), last.touch(Key.Play))
        assertEquals(Touch.Open, last.touch(null))

        val nothing = Playing.Silence(null)
        assertEquals(Keys.None, nothing.which)
        for (key in Key.entries + null) assertNull("$key", nothing.touch(key))

        assertEquals(Keys.None, Playing.Refused.which)
        for (key in Key.entries + null) assertEquals("wherever it is touched it asks", Touch.Allow, Playing.Refused.touch(key))
    }

    /** What plays is of who listens. An app may give an address in the place of a cover, and it may be of a site: who opened it would tell that site. */
    @Test
    fun `no address is opened for what plays, and nothing of it is written anywhere`() {
        val code = File("src/main/java/io/github/sirionero/myglass/playing").listFiles().orEmpty().filter { it.extension == "kt" }
        assertTrue("${code.map { it.name }}", code.size > 4)
        val words = Regex("""_URI\b|\bUri\b|iconUri|contentResolver|getDescription|\.description\b|SharedPreferences|getPreferences|\bstore\b|openFile|\bFile\(|Clipboard|@Serializable|saveable|sendBroadcast|\bprint""")
        for (file in code) for ((at, line) in file.readLines().withIndex()) assertNull("${file.name}:${at + 1}: $line", words.find(line)?.value)
        // Of an error, which may have a title in its words, the log has the kind alone. There is one place that writes there.
        val logs = code.flatMap { file -> file.readLines().filter { "Log." in it } }
        assertEquals(listOf("""Log.w("myGlass", "Something of what plays can't be read: ${'$'}{why.javaClass.simpleName}")"""), logs.map { it.trim() })
    }
}
