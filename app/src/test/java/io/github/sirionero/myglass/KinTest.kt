package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Asked
import io.github.sirionero.myglass.search.CAR_PACT
import io.github.sirionero.myglass.search.Can
import io.github.sirionero.myglass.search.CarHello
import io.github.sirionero.myglass.search.CarService
import io.github.sirionero.myglass.search.CarState
import io.github.sirionero.myglass.search.HomeNow
import io.github.sirionero.myglass.search.Kin
import io.github.sirionero.myglass.search.KinApp
import io.github.sirionero.myglass.search.ServiceMark
import io.github.sirionero.myglass.search.Signed
import io.github.sirionero.myglass.search.Turn
import io.github.sirionero.myglass.search.after
import io.github.sirionero.myglass.search.carCan
import io.github.sirionero.myglass.search.carService
import io.github.sirionero.myglass.search.carState
import io.github.sirionero.myglass.search.cardRound
import io.github.sirionero.myglass.search.houseCan
import io.github.sirionero.myglass.search.kinTrusted
import io.github.sirionero.myglass.search.mayCome
import io.github.sirionero.myglass.search.musicCan
import io.github.sirionero.myglass.search.named
import io.github.sirionero.myglass.search.serviceMark
import io.github.sirionero.myglass.search.toAdd
import io.github.sirionero.myglass.search.toAsk
import io.github.sirionero.myglass.search.toUpdate
import io.github.sirionero.myglass.search.turns
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.along
import io.github.sirionero.myglass.ui.reaches
import java.io.File
import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Found myCar": the apps of the same author that can answer in the search, and when the card over the Home offers to add them. */
class KinTest {
    private val me = "io.github.sirionero.myglass"
    private val mine = "a1".repeat(32)
    private val others = "b2".repeat(32)
    private val plancia = "18ef3fc3c712aaed5748015693adad3c273af4b333c31bd511ae57e31cb2c836"

    private val car = KinApp(Kin.Car, "myCar", Can.Answer)
    private val house = KinApp(Kin.House, "Plancia", Can.Answer)
    private val music = KinApp(Kin.Music, "Xonos", Can.Answer)

    @Test
    fun `the family is known by its names and by who signs them, and the key of a build for trying opens only what is not ours`() {
        fun by(app: String, vararg signed: String, self: String = me) = kinTrusted(app, self, mine) { it in signed }
        assertEquals(Signed(Kin.Car.app, mine), by(Kin.Car.app, mine))
        assertEquals(Signed(Kin.House.app, plancia), by(Kin.House.app, plancia))
        assertEquals(Signed(Kin.Music.app, plancia), by(Kin.Music.app, plancia))
        // With another key, or another name with the same one, none of them is.
        for (kin in Kin.entries) assertNull(kin.name, by(kin.app, others))
        assertNull(by("it.xonos.ma.other", plancia))
        assertNull(by("io.github.sirionero.mycar.dev", plancia))
        // A build for trying trusts nobody by its own key, which everybody has: myCar is not one of the family there.
        for (self in listOf("$me.dev", "")) {
            assertNull(self, by(Kin.Car.app, mine, self = self))
            assertEquals(self, plancia, by(Kin.House.app, plancia, self = self)?.by)
            assertEquals(self, plancia, by(Kin.Music.app, plancia, self = self)?.by)
        }
    }

    @Test
    fun `the card is about those that can be added and were never asked, the page about all that can be added`() {
        val all = listOf(music, car.copy(can = Can.Added), house)
        assertEquals(listOf(house, music), toAsk(all, Asked()))
        assertEquals(listOf(music), toAsk(all, Asked(setOf(Kin.House.app))))
        assertEquals(emptyList<KinApp>(), toAsk(all, Asked(setOf(Kin.House.app, Kin.Music.app))))
        // The row of the page stays as long as one is there to add, asked or not; and it opens the card about them.
        assertEquals(listOf(house, music), toAdd(all))
        assertEquals(emptyList<KinApp>(), toAdd(all.map { it.copy(can = Can.Added) }))
        // A myCar before its door: no card, nothing on the Home, a line in the page only.
        val older = car.copy(can = Can.Older)
        assertEquals(emptyList<KinApp>(), toAsk(listOf(older), Asked()))
        assertEquals(emptyList<KinApp>(), toAdd(listOf(older)))
        assertEquals(older, toUpdate(listOf(house, older)))
        assertNull(toUpdate(listOf(house, music, car)))
        // Always in the order of the family, whatever the order they were found in.
        assertEquals(listOf(car, house, music), toAdd(listOf(music, house, car)))
    }

    @Test
    fun `however the card goes it is not asked again by itself, and those of before stay asked`() {
        val once = Asked(setOf("org.example.other")).after(listOf(car, music))
        assertEquals(setOf("org.example.other", Kin.Car.app, Kin.Music.app), once.apps)
        assertEquals(emptyList<KinApp>(), toAsk(listOf(car, music), once))
        // One installed afterwards is asked: it was not among them.
        assertEquals(listOf(house), toAsk(listOf(car, house, music), once))
    }

    @Test
    fun `it comes only on a Home that is in front, alone, not in the life of the welcome, and come back since the last time`() {
        val free = HomeNow(front = true, bare = true, welcomed = false, back = true)
        assertTrue(free.mayCome())
        assertFalse("behind something of Android or another app", free.copy(front = false).mayCome())
        assertFalse("with something open over the Home", free.copy(bare = false).mayCome())
        assertFalse("where the welcome was, in this life of the process", free.copy(welcomed = true).mayCome())
        assertFalse("not come back since the last time it could", free.copy(back = false).mayCome())
    }

    @Test
    fun `a yes turns on for each what its switch in the page turns on`() {
        assertEquals(listOf(Turn.Car, Turn.House, Turn.Player(Kin.Music.app)), turns(listOf(car, house, music)))
        assertEquals(listOf(Turn.Player("it.xonos.ma")), turns(listOf(music)))
    }

    @Test
    fun `the names are said as a sentence says them`() {
        assertEquals("", named(emptyList(), "e"))
        assertEquals("myCar", named(listOf("myCar"), "e"))
        // The word before the last name goes with it: at the end of a line it would seem to say that more is to come.
        assertEquals("myCar e\u00A0Xonos", named(listOf("myCar", "Xonos"), "e"))
        assertEquals("myCar, Plancia e\u00A0Xonos", named(listOf("myCar", "Plancia", "Xonos"), "e"))
        assertEquals("myCar, Plancia and\u00A0Xonos", named(listOf("myCar", "Plancia", "Xonos"), "and"))
        // A last name with that word in it already, with spaces or with those that hold it to its words, does not have it twice.
        assertEquals("nuovi impegni, timer e sveglie", named(listOf("nuovi impegni", "timer e sveglie"), "e"))
        assertEquals("new events, timers\u00A0and\u00A0alarms", named(listOf("new events", "timers\u00A0and\u00A0alarms"), "and"))
        assertEquals("nuovi impegni né\u00A0timer\u00A0e\u00A0sveglie", named(listOf("nuovi impegni", "timer\u00A0e\u00A0sveglie"), "né"))
        // A word, and not its letters in another.
        assertEquals("Spesa e\u00A0Lavatrice", named(listOf("Spesa", "Lavatrice"), "e"))
    }

    @Test
    fun `of what the door of myCar says only what the pact has is taken`() {
        assertEquals(CarState.Ask, carState("ask"))
        assertEquals(CarState.Ready, carState("ready"))
        assertEquals(CarState.Off, carState("off"))
        for (word in listOf(null, "", "READY", "yes", "on")) assertNull(word, carState(word))
        val door = "io.github.sirionero.mycar.myglass"
        assertEquals(CarService("spotify", "Spotify", false, "content://$door/icon/spotify"), carService("spotify", "Spotify", "music", "content://$door/icon/spotify", door))
        assertEquals(CarService("cinema:raiplay.it", "RaiPlay", true, null), carService("cinema:raiplay.it", " RaiPlay\n", "video", null, door))
        for (icon in listOf("content://$door/icon/cinema:raiplay.it", "content://$door/icon/cinema%3Araiplay.it")) {
            assertEquals(icon, icon, carService("cinema:raiplay.it", "RaiPlay", "video", icon, door)?.icon)
        }
        // What the door says in a way that is not the pact's.
        assertNull(carService(null, "Spotify", "music", null, door))
        assertNull(carService("", "Spotify", "music", null, door))
        assertNull(carService("spo tify", "Spotify", "music", null, door))
        assertNull(carService("Spotify", "Spotify", "music", null, door))
        assertNull(carService("../spotify", "Spotify", "music", null, door))
        assertNull(carService("x".repeat(101), "Spotify", "music", null, door))
        assertNull(carService("spotify", "  ", "music", null, door))
        assertNull(carService("spotify", "Spotify", "podcast", null, door))
        assertEquals(40, carService("spotify", "S".repeat(500), "music", null, door)?.name?.length)
        // An icon only from that door, as one of its icons: never from another app, from the network, or from elsewhere on that door.
        for (icon in listOf("content://other.app/icon/spotify", "https://open.spotify.com/icon.png", "content://$door/art/spotify", "content://$door/icon/",
            "content://$door/icon/deezer", "content://$door/icon/spotify/../../files/x", "content://$door/icon/spotify?x", "file:///sdcard/icon.png",
            "content://$door.evil/icon/spotify", "content://u@$door/icon/spotify")) {
            assertNull(icon, carService("spotify", "Spotify", "music", icon, door)?.icon)
        }
    }

    @Test
    fun `what each of the family can do, as Android and its door say`() {
        fun hello(version: Int = CAR_PACT, state: CarState = CarState.Ask) = CarHello(version, state, emptyList())
        assertEquals("the published myCar, before its door", Can.Older, carCan(door = false, hello = null))
        assertEquals("a door of an older pact is as none", Can.Older, carCan(true, hello(version = CAR_PACT - 1)))
        assertNull("a door that does not answer says nothing this time", carCan(true, null))
        assertEquals(Can.Answer, carCan(true, hello()))
        assertEquals("turned off in myCar, a new yes counts", Can.Answer, carCan(true, hello(state = CarState.Off)))
        assertEquals(Can.Added, carCan(true, hello(state = CarState.Ready)))
        assertEquals(Can.Added, carCan(true, hello(version = CAR_PACT + 1, state = CarState.Ready)))

        assertEquals(Can.Answer, houseCan(door = true, chosen = false, granted = false))
        assertEquals("on in a copy, and not allowed here", Can.Answer, houseCan(door = true, chosen = true, granted = false))
        assertEquals("allowed once, and turned off since", Can.Answer, houseCan(door = true, chosen = false, granted = true))
        assertEquals("on, whatever it says now", Can.Added, houseCan(door = true, chosen = true, granted = true))
        for (chosen in listOf(true, false)) for (granted in listOf(true, false)) {
            assertNull("a version before its door: the switch of the house says it", houseCan(door = false, chosen, granted))
        }

        assertEquals(Can.Answer, musicCan(listed = true, on = false))
        assertEquals(Can.Added, musicCan(listed = true, on = true))
        assertNull(musicCan(listed = false, on = false))
    }

    /** The numbers of the drawing of the card (design-0.9, point 5), worked out from the springs of Motion.kt. */
    @Test
    fun `the card, the veil and the Home arrive together, and the signs meet when the phone ticks`() {
        for ((ms, part) in listOf(50L to 0.215f, 100L to 0.517f, 150L to 0.732f, 200L to 0.860f, 250L to 0.930f, 330L to 0.978f)) {
            assertEquals("at $ms ms", part, along(Motion.SearchSettle, ms), 0.003f)
        }
        assertTrue("still, within 0.2%, at about half a second", 1f - along(Motion.SearchSettle, 489) < 0.0025f)
        assertEquals(0f, along(Motion.SearchSettle, 0), 0f)
        // How far each sign still is from where it ends, after the card has been coming for so long.
        for ((ms, apart) in listOf(150L to 84f, 200L to 45f, 250L to 16f)) {
            assertEquals("at $ms ms", apart, (1f - along(Motion.Arrive, ms - Motion.FOUND_SIGNS)) * Motion.FoundApart.value, 1.5f)
        }
        val touch = reaches(Motion.Arrive)
        assertEquals(203f, touch.toFloat(), 2f)
        assertEquals("at the frame of 120 Hz that the drawing has", 39, ceil((Motion.FOUND_SIGNS + touch) / (1000.0 / 120)).toInt())
        val most = (touch..1000L).maxOf { along(Motion.Arrive, it) }
        assertEquals("past their place by a hair, and back", 1.9f, (most - 1f) * Motion.FoundApart.value, 0.2f)
    }

    @Test
    fun `what was asked stays on the phone, in no copy and in no backup`() {
        val code = File("src/main/java/io/github/sirionero/myglass/search/Family.kt").readText()
        assertTrue(code.contains("File(context.noBackupFilesDir, \"asked.json\")"))
        assertFalse(File("src/main/java/io/github/sirionero/myglass/Backup.kt").readText().contains("asked.json"))
        // And so what myCar answers for in the search.
        assertTrue(code.contains("File(context.noBackupFilesDir, \"car.json\")"))
        assertFalse(File("src/main/java/io/github/sirionero/myglass/Backup.kt").readText().contains("car.json"))
    }

    @Test
    fun `the door of myCar is asked only for what the card and the search need, and never over the network`() {
        val door = File("src/main/java/io/github/sirionero/myglass/search/KinDoor.kt").readText()
        val calls = Regex("""\.call\("(\w+)"""").findAll(door).map { it.groupValues[1] }.toSet()
        assertEquals(setOf("hello", "allow", "search", "stop"), calls)
        assertTrue(door.contains("acquireUnstableContentProviderClient"))
        assertTrue(door.contains("const val MEDIA = \"io.github.sirionero.myglass.MEDIA\""))
    }

    @Test
    fun `a service of myCar has the icon of its app where the phone has it, before the one of the door, and its letter last`() {
        assertEquals(ServiceMark.App, serviceMark(own = true, door = true))
        assertEquals(ServiceMark.App, serviceMark(own = true, door = false))
        assertEquals(ServiceMark.Door, serviceMark(own = false, door = true))
        assertEquals(ServiceMark.Letter, serviceMark(own = false, door = false))
    }

    @Test
    fun `the corners of the card follow those of the screen, as far in as the card is, and are never less round than the pane of the results`() {
        assertEquals(32.4f, cardRound(45f, 12.6f, 24f), 0.001f)
        assertEquals(24f, cardRound(30f, 12.6f, 24f), 0.001f)
        assertEquals(24f, cardRound(0f, 12.6f, 24f), 0.001f)
        assertEquals(24f, cardRound(null, 12.6f, 24f), 0.001f)
    }
}
