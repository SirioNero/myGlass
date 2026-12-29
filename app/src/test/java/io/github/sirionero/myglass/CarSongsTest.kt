package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.CAR_FRESH
import io.github.sirionero.myglass.search.CAR_HOSTS
import io.github.sirionero.myglass.search.CAR_PACT
import io.github.sirionero.myglass.search.CAR_ROW
import io.github.sirionero.myglass.search.CAR_SONGS
import io.github.sirionero.myglass.search.CarAnswer
import io.github.sirionero.myglass.search.CarHello
import io.github.sirionero.myglass.search.CarKept
import io.github.sirionero.myglass.search.CarLine
import io.github.sirionero.myglass.search.CarSaid
import io.github.sirionero.myglass.search.CarSays
import io.github.sirionero.myglass.search.CarService
import io.github.sirionero.myglass.search.CarState
import io.github.sirionero.myglass.search.CarTrouble
import io.github.sirionero.myglass.search.ICON_FETCH
import io.github.sirionero.myglass.search.ICON_REST
import io.github.sirionero.myglass.search.IconMissed
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Heard
import io.github.sirionero.myglass.search.KeptService
import io.github.sirionero.myglass.search.Manner
import io.github.sirionero.myglass.search.Medium
import io.github.sirionero.myglass.search.OwnResults
import io.github.sirionero.myglass.search.PlayerApp
import io.github.sirionero.myglass.search.Reply
import io.github.sirionero.myglass.search.Signed
import io.github.sirionero.myglass.search.Track
import io.github.sirionero.myglass.search.allShown
import io.github.sirionero.myglass.search.answered
import io.github.sirionero.myglass.search.asksDoor
import io.github.sirionero.myglass.search.askedAgain
import io.github.sirionero.myglass.search.carAnswer
import io.github.sirionero.myglass.search.carAnswers
import io.github.sirionero.myglass.search.carArt
import io.github.sirionero.myglass.search.carHeard
import io.github.sirionero.myglass.search.carLine
import io.github.sirionero.myglass.search.carHosts
import io.github.sirionero.myglass.search.carLink
import io.github.sirionero.myglass.search.carRows
import io.github.sirionero.myglass.search.carService
import io.github.sirionero.myglass.search.carTrack
import io.github.sirionero.myglass.search.carTrouble
import io.github.sirionero.myglass.search.doorPage
import io.github.sirionero.myglass.search.few
import io.github.sirionero.myglass.search.hellosAgain
import io.github.sirionero.myglass.search.helloDue
import io.github.sirionero.myglass.search.iconDue
import io.github.sirionero.myglass.search.iconMissed
import io.github.sirionero.myglass.search.inRow
import io.github.sirionero.myglass.search.insideRows
import io.github.sirionero.myglass.search.keptOf
import io.github.sirionero.myglass.search.manner
import io.github.sirionero.myglass.search.paused
import io.github.sirionero.myglass.search.says
import io.github.sirionero.myglass.search.services
import io.github.sirionero.myglass.search.stillAsked
import io.github.sirionero.myglass.search.stopped
import io.github.sirionero.myglass.search.underRow
import io.github.sirionero.myglass.search.with
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The songs and films that myCar finds in its services, through its door: the rules of the search for them (search/CarSongs.kt). */
class CarSongsTest {
    private val door = "io.github.sirionero.mycar.myglass"
    private val car = Signed("io.github.sirionero.mycar", "c0".repeat(32))
    private val spotify = CarService("spotify", "Spotify", false, null, answers = true, app = "com.spotify.music")
    private val deezer = CarService("deezer", "Deezer", false, null, answers = false, app = "deezer.android.app")
    private val sound = CarService("soundcloud", "SoundCloud", false, null, answers = true)
    private val tube = CarService("cinema:youtube.com", "YouTube", true, null, answers = true, app = "com.google.android.youtube")

    private fun app(pack: String, label: String, plays: String? = null, results: OwnResults? = null, medium: Medium = Medium.Music) =
        PlayerApp(Signed(pack, "a1".repeat(32)), "$pack.Service", label, null, results, plays, medium)

    @Test
    fun `an address opens only with https, at a host of its service, and as nothing else`() {
        for ((service, address) in listOf(
            "spotify" to "https://open.spotify.com/track/4uLU6hMCjMI75M1A2tKUQC",
            "spotify" to "https://open.spotify.com/search/maestrale/tracks",
            "youtube-music" to "https://music.youtube.com/watch?v=abc",
            "amazon-music" to "https://music.amazon.it/search/x",
            "amazon-music" to "https://music.amazon.co.uk/search/x",
            "tidal" to "https://tidal.com/browse/track/1",
            "tidal" to "https://listen.tidal.com/search?q=a",
            "qobuz" to "https://open.qobuz.com/track/1",
            "cinema:youtube.com" to "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "cinema:raiplay.it" to "https://raiplay.it/ricerca.html?q=a",
            "spotify" to "https://OPEN.spotify.com/track/1",
        )) {
            assertEquals("$service $address", address, carLink(address, service))
        }
        for ((service, address) in listOf(
            "spotify" to "http://open.spotify.com/track/1",
            "spotify" to "https://open.spotify.com.example.org/track/1",
            "spotify" to "https://open.spotify.com@example.org/track/1",
            "spotify" to "https://open.spotify.com:8443/track/1",
            "spotify" to "https://example.org/open.spotify.com",
            "spotify" to "https://music.youtube.com/watch?v=a",
            "spotify" to "https://open.spotify.com/track/1 2",
            "spotify" to "https://open.spotify.com\\@example.org",
            "spotify" to "spotify:track:1",
            "spotify" to "javascript:alert(1)",
            "spotify" to "content://io.github.sirionero.mycar.myglass/art/1",
            "spotify" to "https://open.spotify.com/" + "a".repeat(1000),
            "amazon-music" to "https://music.amazon.example.org/x",
            "amazon-music" to "https://music.amazon.co.uk.example/x",
            "cinema:youtube.com" to "https://m.youtube.com/watch?v=a",
            "deezer" to "https://deezer.com/search/a",
            "nobody" to "https://open.spotify.com/track/1",
            "cinema:" to "https://www./",
        )) {
            assertNull("$service $address", carLink(address, service))
        }
        assertNull(carLink(null, "spotify"))
        // The hosts are those of the pact, as data: one service more is one line.
        assertEquals(listOf("open.spotify.com"), CAR_HOSTS["spotify"])
        assertEquals(listOf("raiplay.it", "www.raiplay.it"), carHosts("cinema:raiplay.it"))
        assertEquals(emptyList<String>(), carHosts("cinema:raiplay"))
    }

    @Test
    fun `what hello says of a service is whether it answers and its app, by a name that a package can have`() {
        val one = carService("spotify", "Spotify", "music", null, door, answers = 1, app = "com.spotify.music")
        assertEquals(CarService("spotify", "Spotify", false, null, true, "com.spotify.music"), one)
        assertFalse(carService("deezer", "Deezer", "music", null, door, answers = 0)!!.answers)
        assertFalse(carService("deezer", "Deezer", "music", null, door, answers = 2)!!.answers)
        for (bad in listOf("com spotify", "../x", "com.spotify.music;rm", "single", ".spotify", "x".repeat(201) + ".a")) {
            assertNull(bad, carService("spotify", "Spotify", "music", null, door, answers = 1, app = bad)!!.app)
        }
    }

    @Test
    fun `an answer of the door is only text and addresses of its service, cleaned, once each and ten at the most`() {
        val good = CarSaid("Maestrale lento", "Banda Zefiro, Coro", "content://$door/art/k1", "https://open.spotify.com/track/1")
        assertEquals(
            Track("https://open.spotify.com/track/1", "Maestrale lento", "Banda Zefiro, Coro", "content://$door/art/k1", "https://open.spotify.com/track/1"),
            carTrack(good, "spotify", door),
        )
        // Two hundred letters are a line, of no more than a line of what another app says; and on one line.
        val long = carTrack(good.copy(title = "a".repeat(200), by = "b\nc\u0000d"), "spotify", door)!!
        assertEquals(160, long.title.length)
        assertEquals("b c d", long.about)
        // A cover only at that door, as art; an address of another host is no song.
        assertNull(carTrack(good.copy(art = "content://other.door/art/k1"), "spotify", door)!!.cover)
        assertNull(carTrack(good.copy(art = "content://$door/icon/spotify"), "spotify", door)!!.cover)
        assertNull(carTrack(good.copy(art = "content://$door/art/../x y"), "spotify", door)!!.cover)
        assertNull(carTrack(good.copy(art = "https://i.scdn.co/image/1"), "spotify", door)!!.cover)
        assertNull(carTrack(good.copy(open = "https://example.org/track/1"), "spotify", door))
        assertNull(carTrack(good.copy(title = " \n "), "spotify", door))
        assertTrue(carArt("content://$door/art/a_b-c.d~e%3A", door))
        val many = (1..25).map { good.copy(open = "https://open.spotify.com/track/${it / 2}") }
        val answer = carAnswer(null, many + good.copy(open = "https://example.org/x"), "https://open.spotify.com/search/maestrale", "spotify", door)
        assertEquals(CAR_SONGS, answer.songs.size)
        assertEquals(answer.songs.map { it.id }.distinct(), answer.songs.map { it.id })
        assertEquals("https://open.spotify.com/search/maestrale", answer.page)
        assertNull(answer.trouble)
        // With an error, no songs, and the page where it is one of the service; without results and without error, no answer.
        assertEquals(CarAnswer(CarTrouble.SignIn, emptyList(), "https://open.spotify.com/search/a"), carAnswer("sign_in", listOf(good), "https://open.spotify.com/search/a", "spotify", door))
        assertEquals(CarAnswer(CarTrouble.Driving, emptyList(), null), carAnswer("driving", null, "https://example.org/search/a", "spotify", door))
        assertEquals(CarAnswer(CarTrouble.NoAnswer, emptyList(), null), carAnswer(null, null, null, "spotify", door))
        assertEquals(CarAnswer(null, emptyList(), null), carAnswer(null, emptyList(), null, "spotify", door))
    }

    @Test
    fun `each error of the door says what is true, and some ask hello again`() {
        val words = mapOf(
            "sign_in" to CarTrouble.SignIn, "offline" to CarTrouble.Offline, "no_answer" to CarTrouble.NoAnswer, "driving" to CarTrouble.Driving,
            "off" to CarTrouble.Off, "unknown" to CarTrouble.Unknown, "stopped" to CarTrouble.Stopped, "busy" to CarTrouble.NoAnswer, "" to CarTrouble.NoAnswer,
        )
        for ((word, trouble) in words) assertEquals(word, trouble, carTrouble(word))
        assertEquals(CarSays.SignIn, CarTrouble.SignIn.says)
        assertEquals(CarSays.Offline, CarTrouble.Offline.says)
        // No answer from the door is a sentence of its own: the door gave up, in its time or before, and not myGlass waiting.
        assertEquals(CarSays.NoAnswer, CarTrouble.NoAnswer.says)
        // As myCar in Italian on every search: the door gave up in the page of the service, with that page, which is under the row.
        val none = carHeard(carAnswer("no_answer", null, "https://open.spotify.com/search/a", "spotify", door)) as Heard.Trouble
        assertEquals(CarSays.NoAnswer, none.trouble.says)
        assertTrue(allShown(none, own = false))
        assertEquals(CarSays.Driving, CarTrouble.Driving.says)
        for (none in listOf(CarTrouble.Off, CarTrouble.Unknown, CarTrouble.Stopped)) assertNull(none.says)
        assertEquals(setOf(CarTrouble.Off, CarTrouble.Unknown), CarTrouble.entries.filter { it.hellosAgain }.toSet())
        // Nothing in time is late; an error is the error, with its page.
        assertEquals(Heard.Late, carHeard(null))
        val trouble = carHeard(CarAnswer(CarTrouble.Offline, emptyList(), "https://open.spotify.com/search/a")) as Heard.Trouble
        assertEquals(CarTrouble.Offline, trouble.trouble)
        assertEquals("https://open.spotify.com/search/a", trouble.doorPage)
        assertEquals("https://open.spotify.com/search/b", carHeard(CarAnswer(null, emptyList(), "https://open.spotify.com/search/b")).doorPage)
    }

    @Test
    fun `all the results are under the songs or in their place, from the touch where the app has its own, and after a stop or an off only there`() {
        val page = "https://open.spotify.com/search/a"
        assertTrue(allShown(Heard.Songs(emptyList(), page = page), own = false))
        assertTrue(allShown(Heard.Songs(listOf(Track("a", "A", null, null, "a")), page = null), own = true))
        assertFalse(allShown(Heard.Songs(emptyList(), page = null), own = false))
        assertTrue(allShown(Heard.Trouble(CarTrouble.SignIn, page), own = false))
        assertTrue(allShown(Heard.Trouble(CarTrouble.Offline, null), own = true))
        assertFalse(allShown(Heard.Trouble(CarTrouble.Driving, null), own = false))
        // A stop, or myCar off or not knowing the service, says nothing: the row is as before its touch, with what came under it from
        // the touch, in its app where it has its own; not the page that the door gave with it, which was not there before.
        for (none in listOf(CarTrouble.Off, CarTrouble.Unknown, CarTrouble.Stopped)) {
            assertTrue(none.name, allShown(Heard.Trouble(none, null), own = true))
            assertFalse(none.name, allShown(Heard.Trouble(none, page), own = false))
        }
        // Nothing in time: in its app, where it has its own.
        assertTrue(allShown(Heard.Late, own = true))
        assertFalse(allShown(Heard.Late, own = false))
        // While myCar is asked, in its app, where it has its own: who does not want to wait goes there. Never before a touch.
        assertTrue(allShown(Heard.Asking, own = true))
        assertFalse(allShown(Heard.Asking, own = false))
        assertFalse(allShown(null, own = true))
        // And when the answer comes, it stays.
        for (answer in listOf(Heard.Songs(emptyList()), Heard.Songs(listOf(Track("a", "A", null, null, "a"))), Heard.Late, Heard.Trouble(CarTrouble.NoAnswer, null))) {
            assertTrue(allShown(answer, own = true))
        }
        // It is one of what is under the row, last, for Arrivals: from the touch, and under the songs once they come.
        assertEquals(listOf("results mycar spotify"), underRow("mycar spotify", emptyList(), all = false, results = allShown(Heard.Asking, own = true)))
        assertEquals(listOf("song mycar spotify a", "results mycar spotify"), underRow("mycar spotify", listOf(Track("a", "A", null, null)), all = false, results = true))
    }

    @Test
    fun `a touch again while myCar is asked, or with its answer under the row, asks nothing, and after an error or nothing in time it asks again`() {
        val song = Track("a", "A", null, null, "https://open.spotify.com/track/a")
        // Before a touch it asks.
        assertTrue(asksDoor(null, answers = true))
        // While it is asked it does not: the door would begin anew, and the wait with it.
        assertFalse(asksDoor(Heard.Asking, answers = true))
        assertFalse(asksDoor(Heard.Asking, answers = false))
        // Its songs, or none, are its answer for these words.
        assertFalse(asksDoor(Heard.Songs(listOf(song)), answers = true))
        assertFalse(asksDoor(Heard.Songs(emptyList(), page = "https://open.spotify.com/search/a"), answers = true))
        // One that only gives its page opens it at each touch.
        assertTrue(asksDoor(Heard.Songs(emptyList()), answers = false))
        // After an error, or nothing in time, it asks again.
        for (trouble in CarTrouble.entries) assertTrue(trouble.name, asksDoor(Heard.Trouble(trouble, null), answers = true))
        assertTrue(asksDoor(Heard.Late, answers = true))
        // By the answers, for the row and the words of the touch: another row, and other words, ask as before any touch.
        val asking = emptyList<Reply>().with("maestrale", "mycar spotify", Heard.Asking, 1)
        assertFalse(asking.asksDoor("mycar spotify", "maestrale", answers = true))
        assertTrue(asking.asksDoor("mycar soundcloud", "maestrale", answers = true))
        assertTrue(asking.asksDoor("mycar spotify", "brezza", answers = true))
        val found = asking.with("maestrale", "mycar spotify", Heard.Songs(listOf(song)), 1)
        assertFalse(found.asksDoor("mycar spotify", "maestrale", answers = true))
        assertTrue(found.with("maestrale", "mycar spotify", Heard.Trouble(CarTrouble.NoAnswer, null), 2).asksDoor("mycar spotify", "maestrale", answers = true))
    }

    @Test
    fun `a row let go for another row of myCar is as before its touch, and what came under it from the touch stays`() {
        val friend = "com.spotify.music"
        val sound = "${CAR_ROW}soundcloud"
        // Spotify, whose app has its own search, is asked; then SoundCloud, the row under it: the door stops the first.
        val asked = emptyList<Reply>().with("maestrale", friend, Heard.Asking, 1)
        val both = asked.stopped(friend, 1).with("maestrale", sound, Heard.Asking, 2)
        val left = both.first { it.app == friend }.heard as Heard.Trouble
        // As after a stop: it says again what it said before its touch, and a touch asks again.
        assertEquals(CarTrouble.Stopped, left.trouble)
        assertNull(left.trouble.says)
        assertTrue(both.asksDoor(friend, "maestrale", answers = true))
        // «Tutti i risultati», under it from the touch, stays: nothing under it comes up, the row of SoundCloud just touched neither.
        fun under(heard: Heard?) = underRow(friend, emptyList(), all = false, results = allShown(heard, own = true))
        assertEquals(listOf("results $friend"), under(left))
        assertEquals(under(Heard.Asking), under(left))
        // What its door says after it was let go is not read: it is not asked any more, and SoundCloud is.
        assertTrue(asked.stillAsked(friend, 1))
        assertFalse(both.stillAsked(friend, 1))
        assertTrue(both.stillAsked(sound, 2))
        assertFalse(both.stillAsked(sound, 1))
        // One that has answered keeps its answer; another row, or another time it was asked, is as it was.
        val found = asked.answered(friend, 1, Heard.Songs(listOf(Track("a", "A", null, null, "https://open.spotify.com/track/a"))))
        assertEquals(found.map { it.heard }, found.stopped(friend, 1).map { it.heard })
        assertFalse(found.stillAsked(friend, 1))
        assertEquals(Heard.Asking, asked.stopped(sound, 1).single().heard)
        assertEquals(Heard.Asking, asked.stopped(friend, 2).single().heard)
    }

    @Test
    fun `hello is asked at the first letter only where myCar answered for something, and ten minutes after the last time`() {
        val at = 1_000_000L
        assertTrue(helloDue(listed = true, heard = null, now = at))
        assertFalse(helloDue(listed = false, heard = null, now = at))
        assertFalse(helloDue(listed = true, heard = at, now = at + CAR_FRESH - 1))
        assertTrue(helloDue(listed = true, heard = at, now = at + CAR_FRESH))
        assertFalse(helloDue(listed = false, heard = at, now = at + CAR_FRESH * 3))
        assertEquals(10 * 60_000L, CAR_FRESH)
    }

    /** As Family.icon: the mark of a service after the door is asked [now], if it is, and gives its icon ([has]) or none. */
    private fun asked(missed: IconMissed?, now: Long, has: Boolean = false): IconMissed? = when {
        !iconDue(missed, now) -> missed
        has -> null
        else -> iconMissed(missed, now)
    }

    @Test
    fun `an icon never asked is asked`() {
        val at = 5_000_000L
        assertTrue(iconDue(missed = null, now = at))
        assertEquals(IconMissed(at), iconMissed(missed = null, now = at))
        assertEquals(10_000L, ICON_FETCH)
        assertEquals(60 * 60_000L, ICON_REST)
    }

    @Test
    fun `a row that stays asks for the icon at once, after 3 and after 13 seconds, and then it is not asked for an hour`() {
        val at = 5_000_000L
        var mark: IconMissed? = null
        for (then in listOf(at, at + 3_000, at + 13_000)) {
            assertTrue(iconDue(mark, then))
            mark = asked(mark, then)
        }
        assertEquals(IconMissed(at, rest = at + 13_000), mark)
        for (then in listOf(at + 13_000, at + 36_000, at + 10 * 60_000, at + 13_000 + ICON_REST - 1)) assertFalse(iconDue(mark, then))
        // An answer a moment before myCar had the time to fetch it begins nothing; one at that time does.
        assertNull(iconMissed(IconMissed(at), at + ICON_FETCH - 1).rest)
        assertEquals(at + ICON_FETCH, iconMissed(IconMissed(at), at + ICON_FETCH).rest)
    }

    @Test
    fun `a search closed after the first try leaves the icon to the next, half an hour later too, which finds it`() {
        val at = 5_000_000L
        val closed = asked(null, at)
        assertEquals(IconMissed(at), closed)
        // The next a few seconds later: asked, and still nothing that begins the rest.
        assertTrue(iconDue(closed, at + 5_000))
        assertEquals(IconMissed(at), asked(closed, at + 5_000))
        // Half an hour later: asked, and myCar has it now.
        assertTrue(iconDue(closed, at + 30 * 60_000))
        assertNull(asked(closed, at + 30 * 60_000, has = true))
    }

    @Test
    fun `the next search that does not find the icon either begins the hour, and then it begins again`() {
        val at = 5_000_000L
        val later = at + 30 * 60_000
        val resting = asked(IconMissed(at), later)
        assertEquals(IconMissed(at, rest = later), resting)
        for (then in listOf(later + 3_000, later + 13_000, later + 10 * 60_000, later + ICON_REST - 1)) assertFalse(iconDue(resting, then))
        // Once the hour is over it is asked again, and an empty answer then begins all from there, as the first time.
        val over = later + ICON_REST
        assertTrue(iconDue(resting, over))
        var mark = asked(resting, over)
        assertEquals(IconMissed(over), mark)
        mark = asked(mark, over + 3_000)
        assertEquals(IconMissed(over), mark)
        mark = asked(mark, over + 13_000)
        assertEquals(IconMissed(over, rest = over + 13_000), mark)
        assertFalse(iconDue(mark, over + 36_000))
    }

    @Test
    fun `where the phone restarted the clock went back, and the icon is asked, with tries of its own`() {
        val at = 5_000_000L
        val resting = IconMissed(at, rest = at + 13_000)
        assertTrue(iconDue(resting, 60_000))
        assertEquals(IconMissed(60_000), iconMissed(resting, 60_000))
        // Before the rest began, too: the first empty answer is the one of now, not one ahead of the clock.
        assertEquals(IconMissed(60_000), iconMissed(IconMissed(at), 60_000))
        assertEquals(IconMissed(60_000, rest = 73_000), iconMissed(IconMissed(60_000), 73_000))
    }

    @Test
    fun `what is kept of myCar is its services where it is ready, and of each five things, never its icon`() {
        val hello = CarHello(CAR_PACT, CarState.Ready, listOf(spotify.copy(icon = "content://$door/icon/spotify"), tube))
        val kept = keptOf(hello)
        assertTrue(kept.ready)
        assertEquals(listOf(KeptService("spotify", "Spotify", false, true, "com.spotify.music"), KeptService("cinema:youtube.com", "YouTube", true, true, "com.google.android.youtube")), kept.services)
        assertEquals(listOf(spotify, tube), kept.services())
        for (state in listOf(CarState.Ask, CarState.Off)) assertEquals(CarKept(), keptOf(hello.copy(state = state)))
        assertEquals(CarKept(), keptOf(hello.copy(version = CAR_PACT - 1)))
        val json = Json.encodeToString(CarKept.serializer(), kept)
        val keys = (Json.parseToJsonElement(json).jsonObject["services"] as kotlinx.serialization.json.JsonArray).flatMap { it.jsonObject.keys }.toSet()
        assertEquals(setOf("id", "name", "video", "answers", "app"), keys)
        assertFalse("content://" in json)
        assertEquals(kept, Json.decodeFromString(CarKept.serializer(), json))
        assertEquals(setOf("com.spotify.music", "com.google.android.youtube"), carAnswers(kept))
        assertEquals(emptySet<String>(), carAnswers(keptOf(CarHello(CAR_PACT, CarState.Ready, listOf(deezer, sound)))))
        // Ready with no service on yet is ready: the first letter of a search asks it again, ten minutes later.
        assertEquals(CarKept(ready = true), keptOf(CarHello(CAR_PACT, CarState.Ready, emptyList())))
    }

    @Test
    fun `each service of myCar has one row, that of its app where it is on the phone, and never two`() {
        val spotifyApp = app("com.spotify.music", "Spotify", plays = "com.spotify.music.Play", results = OwnResults("spotify:search:%s", "com.spotify.music.Main"))
        val xonos = app("it.xonos.ma", "Xonos")
        val vlc = app("org.videolan.vlc", "VLC", plays = "org.videolan.vlc.Play")
        val labels = mapOf("deezer.android.app" to "Deezer Music")
        // Spotify and Xonos are on, VLC is a music app that is not.
        val rows = carRows(listOf(spotifyApp, xonos), listOf(spotifyApp, xonos, vlc), listOf(spotify, deezer, sound, tube), car) { labels[it] }
        assertEquals(listOf("SoundCloud", "Spotify", "Xonos", "Deezer Music", "YouTube"), rows.map { it.label })
        val byLabel = rows.associateBy { it.label }
        // The row of the app, as it is, with the service: its button that plays at once stays, and its key is its package.
        assertEquals(spotifyApp.copy(car = spotify), byLabel.getValue("Spotify"))
        assertEquals("com.spotify.music", byLabel.getValue("Spotify").key)
        assertEquals(Manner.Answers, byLabel.getValue("Spotify").manner(emptySet()))
        // Xonos, which no service answers for, is as it was.
        assertEquals(xonos, byLabel.getValue("Xonos"))
        // An app of the phone that is no music app: its row, by the name Android gives it; the service only says its page.
        val deezerRow = byLabel.getValue("Deezer Music")
        assertEquals("deezer.android.app", deezerRow.app)
        assertEquals(Manner.Opens, deezerRow.manner(emptySet()))
        assertNull(deezerRow.playsFrom)
        // Without its app the row is myCar's, by the name of the service, and known by the service.
        val soundRow = byLabel.getValue("SoundCloud")
        assertEquals(car, soundRow.signed)
        assertEquals("${CAR_ROW}soundcloud", soundRow.key)
        // YouTube is not on the phone: a row of its own, among the videos.
        assertEquals(Medium.Video, byLabel.getValue("YouTube").medium)
        assertEquals("${CAR_ROW}cinema:youtube.com", byLabel.getValue("YouTube").key)
        assertEquals(listOf(Group.Listen, Group.Watch), insideRows("maestrale", rows).map { it.group })
        assertEquals(listOf("YouTube"), insideRows("maestrale", rows).last().rows.map { (it as io.github.sirionero.myglass.search.Found.Listen).app.label })
        assertEquals(rows.size, rows.map { it.key }.distinct().size)
    }

    @Test
    fun `who brings here what it finds comes first, by what it can do and not by what it just said, then each by name`() {
        // The services of myCar as it has them, with Xonos on for the search: none of their apps is on the phone.
        val xonos = app("it.xonos.ma", "Xonos")
        val services = listOf(
            CarService("spotify", "Spotify", false, null, answers = true, app = "com.spotify.music"),
            CarService("youtube-music", "YouTube Music", false, null, answers = true, app = "com.google.android.apps.youtube.music"),
            CarService("apple-music", "Apple Music", false, null),
            CarService("amazon-music", "Amazon Music", false, null, app = "com.amazon.mp3"),
            CarService("deezer", "Deezer", false, null, app = "deezer.android.app"),
            CarService("tidal", "TIDAL", false, null, app = "com.aspiro.tidal"),
            CarService("soundcloud", "SoundCloud", false, null, answers = true, app = "com.soundcloud.android"),
            CarService("qobuz", "Qobuz", false, null, app = "com.qobuz.music"),
            CarService("cinema:raiplay.it", "RaiPlay", true, null),
            CarService("cinema:twitch.tv", "Twitch", true, null),
            CarService("cinema:youtube.com", "YouTube", true, null, answers = true, app = "com.google.android.youtube"),
        )
        fun labels(rows: List<PlayerApp>) = insideRows("bohemian rhapsody", rows).map { section -> section.group to section.rows.map { (it as Found.Listen).app.label } }
        val rows = carRows(listOf(xonos), listOf(xonos), services, car) { null }
        val (listen, watch) = labels(rows)
        assertEquals(Group.Listen to listOf("SoundCloud", "Spotify", "Xonos", "YouTube Music", "Amazon Music", "Apple Music", "Deezer", "Qobuz", "TIDAL"), listen)
        assertEquals(Group.Watch to listOf("YouTube", "RaiPlay", "Twitch"), watch)
        // Of the songs three rows are there before «Mostra altri», and Spotify is among them; of the videos one, and it is YouTube.
        assertTrue(listen.second.indexOf("Spotify") < listOf(Group.Listen, Group.Watch).few(Group.Listen))
        assertEquals(1, listOf(Group.Listen, Group.Watch).few(Group.Watch))
        // Xonos, which has said no to these words, stays where it was: what it can do counts, not what it said.
        assertEquals(labels(rows), labels(carRows(listOf(xonos).inRow(setOf(xonos.app), setOf(xonos.app)), listOf(xonos), services, car) { null }))
        // An app that opens on its own results is with those that open; with a service that answers for it, with those that answer.
        val spotifyApp = app("com.spotify.music", "Spotify", results = OwnResults("spotify:search:%s", "com.spotify.music.Main"))
        val deezerApp = app("deezer.android.app", "Deezer")
        val apps = listOf(deezerApp, spotifyApp)
        assertEquals(listOf("Deezer", "Spotify"), carRows(apps, apps, emptyList(), car) { null }.map { it.label })
        val both = carRows(apps, apps, services.filter { it.id == "spotify" || it.id == "deezer" }, car) { null }
        assertEquals(listOf("Spotify", "Deezer"), both.map { it.label })
        assertEquals(listOf(Manner.Answers, Manner.Opens), both.map { it.manner(emptySet()) })
    }

    @Test
    fun `a search kept as it closes lets go of what myCar is still asked, and keeps what it said with its page`() {
        val page = "https://soundcloud.com/search?q=maestrale"
        val song = Track("https://soundcloud.com/banda-zefiro/t0", "Maestrale lento", "Banda Zefiro", null, "https://soundcloud.com/banda-zefiro/t0")
        val replies = emptyList<Reply>()
            .with("maestrale", "${CAR_ROW}soundcloud", Heard.Songs(listOf(song), page = page), asked = 1)
            .with("maestrale", "${CAR_ROW}cinema:raiplay.it", Heard.Trouble(CarTrouble.Offline, "https://www.raiplay.it/ricerca.html?q=maestrale"), asked = 2)
            .with("maestrale", "com.spotify.music", Heard.Asking, asked = 3)
        val paused = replies.paused()
        // The row that was asked is to be touched again, as if it never was: the stop for it goes to the door with the pause.
        assertEquals(listOf("${CAR_ROW}soundcloud", "${CAR_ROW}cinema:raiplay.it"), paused.map { it.app })
        // What came stays with its page, and so «Tutti i risultati» under it, after the songs and in the place of the error.
        assertEquals(page, paused.first().heard.doorPage)
        assertEquals(listOf(song), (paused.first().heard as Heard.Songs).songs)
        assertTrue(allShown(paused.first().heard, own = false))
        assertTrue(allShown(paused.last().heard, own = false))
    }

    @Test
    fun `an app that is not on has its row through myCar without the button that sends it the words, and one app goes to one service`() {
        val vlc = app("org.videolan.vlc", "VLC", plays = "org.videolan.vlc.Play")
        val first = CarService("one", "One", false, null, true, "org.videolan.vlc")
        val second = CarService("two", "Two", false, null, true, "org.videolan.vlc")
        val rows = carRows(emptyList(), listOf(vlc), listOf(first, second, first), car) { null }
        assertEquals(listOf("Two", "VLC"), rows.map { it.label })
        assertEquals(vlc.copy(playsFrom = null, car = first), rows.last())
        assertEquals(car, rows.first().signed)
        // myCar is never the app of one of its services; no service, no change.
        assertEquals(car, carRows(emptyList(), emptyList(), listOf(first.copy(app = car.app)), car) { "myCar" }.single().signed)
        assertEquals(listOf(vlc), carRows(listOf(vlc), listOf(vlc), emptyList(), car) { null })
    }

    @Test
    fun `an icon that myCar has not yet is asked for again after each wait, and no more once it has come`() = runBlocking {
        var asked = 0
        // It comes the third time: asked three times, and no more.
        assertEquals("icon", askedAgain(listOf(1L, 1L, 1L)) { asked++; if (asked == 3) "icon" else null })
        assertEquals(3, asked)
        // It never comes: once and after each wait, then nothing.
        asked = 0
        assertNull(askedAgain<String>(listOf(1L, 1L)) { asked++; null })
        assertEquals(3, asked)
        // There at once: asked once.
        asked = 0
        assertEquals("icon", askedAgain(listOf(1L, 1L)) { asked++; "icon" })
        assertEquals(1, asked)
    }

    @Test
    fun `under an app that myCar answers for, the page says it plays at once only of one that does, and turned on only where it is off`() {
        assertEquals(CarLine.Answers, carLine(plays = false, on = false))
        assertEquals(CarLine.Answers, carLine(plays = false, on = true))
        assertEquals(CarLine.PlaysOnceOn, carLine(plays = true, on = false))
        assertEquals(CarLine.Plays, carLine(plays = true, on = true))
    }
}
