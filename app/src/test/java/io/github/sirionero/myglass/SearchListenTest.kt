package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Heard
import io.github.sirionero.myglass.search.INSIDE
import io.github.sirionero.myglass.search.Manner
import io.github.sirionero.myglass.search.Medium
import io.github.sirionero.myglass.search.Opening
import io.github.sirionero.myglass.search.PlayerApp
import io.github.sirionero.myglass.search.Reply
import io.github.sirionero.myglass.search.SEARCHABLE
import io.github.sirionero.myglass.search.Signed
import io.github.sirionero.myglass.search.Track
import io.github.sirionero.myglass.search.WORDS
import io.github.sirionero.myglass.search.byGo
import io.github.sirionero.myglass.search.few
import io.github.sirionero.myglass.search.inRow
import io.github.sirionero.myglass.search.insideRows
import io.github.sirionero.myglass.search.manner
import io.github.sirionero.myglass.search.saysWhatItDoes
import io.github.sirionero.myglass.search.searchable
import io.github.sirionero.myglass.search.shownSongs
import io.github.sirionero.myglass.search.songsOf
import io.github.sirionero.myglass.search.underRow
import io.github.sirionero.myglass.search.withWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rows that look for the words inside the music and video apps: which apps open on their own results, and how each row works. */
class SearchListenTest {
    private fun signed(app: String) = Signed(app, "c3".repeat(32))

    /** As Android shows Spotify: a service that lets in only the apps it knows, its address of a search, and what plays at once. */
    private val spotify = PlayerApp(
        signed("com.spotify.music"), "com.spotify.Browse", "Spotify", searches = null,
        opens = Opening("spotify:search:$WORDS", "com.spotify.Main"), playsFrom = "com.spotify.Main", answers = false,
    )

    /** As Xonos: a service that answers, and nothing else. */
    private val xonos = PlayerApp(signed("org.example.xonos"), "org.example.Browse", "Xonos", searches = null)

    /** An app with a service and a search of its own, as the friend of the checks. */
    private val friend = PlayerApp(signed("org.example.friend"), "org.example.Browse", "Friend", searches = "org.example.Search")

    /** An app of videos, without a service, that opens on its results. */
    private val videos = PlayerApp(
        signed("org.example.videos"), null, "Videos", searches = null,
        opens = Opening("https://videos.example.org/results?q=$WORDS", "org.example.Main"), medium = Medium.Video,
    )

    @Test
    fun `the words go in an address as words go there, and a slash is a space`() {
        assertEquals("spotify:search:maestrale", withWords("spotify:search:$WORDS", "maestrale"))
        assertEquals("spotify:search:lucio%20battisti", withWords("spotify:search:$WORDS", "  lucio battisti "))
        assertEquals("https://open.spotify.com/search/AC%20DC", withWords("https://open.spotify.com/search/$WORDS", "AC/DC"))
        assertEquals("spotify:search:citt%C3%A0%20%26%20mare", withWords("spotify:search:$WORDS", "città & mare"))
        assertEquals("x?q=a%2Bb%3Dc%23d%3Fe~f%2A", withWords("x?q=$WORDS", "a+b=c#d?e~f*"))
        // Nothing of the words is left as it is that an address would read as its own: no space, nor a sign of its parts.
        for (typed in listOf("Mr. Brightside", "will.i.am", "99 Luftballons", "Sigur Rós", "@mario", "a:b", "uno/due tre")) {
            val placed = withWords("spotify:search:$WORDS", typed).removePrefix("spotify:search:")
            assertTrue(placed, placed.none { it in " /?#&=+:@" })
        }
    }

    @Test
    fun `the apps whose results open from outside are written once, each with its addresses, and Spotify is asked nothing`() {
        assertEquals(SEARCHABLE.size, SEARCHABLE.map { it.app }.toSet().size)
        for (one in SEARCHABLE) {
            assertTrue(one.app, one.opens.isNotEmpty() && one.opens.all { it.length > WORDS.length && it.contains(WORDS) })
            assertTrue(one.app, one.opens.all { it.startsWith("https://") || !it.contains("://") })
        }
        val known = searchable("com.spotify.music")
        assertEquals(Medium.Music, known?.medium)
        assertFalse("its service lets in only the apps of cars and watches that it knows", known!!.answers)
        assertEquals("spotify:search:$WORDS", known.opens.first())
        assertNull(searchable("org.example.xonos"))
    }

    @Test
    fun `one that answers is asked, one that opens on its results opens there, and one that does neither says so`() {
        assertEquals(Manner.Answers, manner(browses = true, refused = false, opens = false))
        assertEquals(Manner.Answers, manner(browses = true, refused = false, opens = true))
        assertEquals(Manner.Opens, manner(browses = true, refused = true, opens = true))
        assertEquals(Manner.Opens, manner(browses = false, refused = false, opens = true))
        assertEquals(Manner.Refuses, manner(browses = true, refused = true, opens = false))
        assertEquals(Manner.Refuses, manner(browses = false, refused = false, opens = false))
        // Spotify opens on its results from the first time, and is never asked; the others are, until they say no.
        assertEquals(Manner.Opens, spotify.manner(emptySet()))
        assertFalse(spotify.browses)
        assertEquals(Manner.Answers, xonos.manner(emptySet()))
        assertEquals(Manner.Refuses, xonos.manner(setOf(xonos.app)))
        assertEquals(Manner.Answers, friend.manner(emptySet()))
        assertEquals(Manner.Opens, friend.manner(setOf(friend.app)))
        assertEquals(Manner.Opens, videos.manner(emptySet()))
    }

    @Test
    fun `every app that is on has a row, but one that can't be searched, unless it has just said so for these words`() {
        val all = listOf(spotify, xonos, friend, videos)
        assertEquals(all, all.inRow(emptySet(), emptySet()))
        assertEquals(all - xonos, all.inRow(setOf(xonos.app, friend.app), emptySet()))
        assertEquals(all, all.inRow(setOf(xonos.app), setOf(xonos.app)))
    }

    @Test
    fun `the rows are in the group of what each app plays, for words that may go to an app`() {
        val rows = insideRows("maestrale", listOf(spotify, videos, xonos))
        assertEquals(listOf(Group.Listen, Group.Watch), rows.map { it.group })
        assertEquals(listOf(spotify, xonos), rows[0].rows.map { (it as Found.Listen).app })
        assertEquals(listOf("maestrale"), rows.flatMap { section -> section.rows.map { (it as Found.Listen).typed } }.distinct())
        assertEquals(listOf(Group.Listen), insideRows("maestrale", listOf(xonos)).map { it.group })
        assertTrue(insideRows(null, listOf(spotify)).isEmpty())
        assertTrue(insideRows("", listOf(spotify)).isEmpty())
        assertTrue(insideRows("maestrale", emptyList()).isEmpty())
        // A row stays the same while the words change: it is of its app.
        assertEquals(Found.Listen("mae", spotify).id, Found.Listen("maestrale", spotify).id)
        assertFalse("Go never sends the words to an app", Found.Listen("maestrale", spotify).byGo)
        assertTrue("what it does is never cut", Found.Listen("maestrale", spotify).saysWhatItDoes)
    }

    @Test
    fun `they come right before the apps to download, the music first, and of the videos one is there before somebody asks for more`() {
        assertEquals(listOf(Group.Files, Group.Listen, Group.Watch, Group.Downloads), Group.entries.filter { it == Group.Files || it in INSIDE || it == Group.Downloads })
        assertEquals(1, listOf(Group.Watch).few(Group.Watch))
        assertEquals(3, listOf(Group.Listen).few(Group.Listen))
        // Over the apps to download they are no app that the phone has found: there are three of those, as without them.
        assertEquals(3, listOf(Group.Listen, Group.Watch, Group.Downloads).few(Group.Downloads))
        assertEquals(1, listOf(Group.Files, Group.Listen, Group.Downloads).few(Group.Downloads))
    }

    @Test
    fun `under the row of an app that answers there are three of its songs and the word that shows the others`() {
        val songs = (1..5).map { Track("$it", "song $it", null, null) }
        assertEquals(songs.take(3), shownSongs(songs, all = false))
        assertEquals(songs, shownSongs(songs, all = true))
        assertEquals(listOf("song x 1", "song x 2", "song x 3", "songs x"), underRow("x", songs, all = false))
        assertEquals(songs.map { "song x ${it.id}" }, underRow("x", songs, all = true))
        assertEquals(listOf("song x 1", "song x 2"), underRow("x", songs.take(2), all = false))
        assertEquals(emptyList<Any>(), underRow("x", emptyList(), all = false))
        // Only while it is one that answers: once it opens on its results, or can't be searched, nothing is under its row.
        val said = listOf(Reply("maestrale", friend.app, Heard.Songs(songs), 1))
        assertEquals(songs, said.songsOf(friend, emptySet()))
        assertEquals(emptyList<Track>(), said.songsOf(friend, setOf(friend.app)))
        assertEquals(emptyList<Track>(), said.songsOf(xonos, emptySet()))
    }
}
