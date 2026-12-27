package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.Things
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Verb
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.inHouse
import io.github.sirionero.myglass.search.roomsOf
import io.github.sirionero.myglass.search.says
import io.github.sirionero.myglass.search.typed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rooms of a house: which they are, when one is typed, what is in each and in which order, and what each says of itself. */
class HouseRoomsTest {
    private fun thing(
        id: String, kind: ThingKind, room: String? = "Cucina", roomId: String? = "kitchen", how: How? = null, verb: Verb? = null, level: Int? = null,
        number: Double? = null, unit: String? = null, opens: Boolean = false,
    ) = Thing(id, id, kind, how = how, verb = verb, number = number, unit = unit, room = room, roomId = roomId, level = level, roomOpens = opens)

    private val house = listOf(
        thing("Faretti", ThingKind.Light, how = How.On, verb = Verb.Off, level = 60),
        thing("Termometro", ThingKind.Sensor, number = 21.5, unit = "°C"),
        thing("Porta", ThingKind.Door, how = How.Open),
        thing("Lampadario", ThingKind.Light, how = How.Off, verb = Verb.On, level = 0),
        thing("Cassa", ThingKind.Media, how = How.Paused, verb = Verb.Play, level = 30),
        thing("Radio", ThingKind.Media, how = How.Playing, verb = Verb.Pause, level = 10),
        thing("Lavastoviglie", ThingKind.Switch, how = How.Off, verb = Verb.On),
        thing("Sera", ThingKind.Scene, verb = Verb.Run),
        thing("Termostato", ThingKind.Climate, how = How.On, number = 19.0, unit = "°C"),
        thing("Tapparella", ThingKind.Blind, how = How.Closed, verb = Verb.Open),
        thing("Ventola", ThingKind.Fan, how = How.Off, verb = Verb.On),
        thing("Applique", ThingKind.Light, "Bagno ospiti", "guest_bath", How.On, Verb.Off),
        thing("Specchio", ThingKind.Light, "Bagno", "bath", How.Off, Verb.On),
        thing("Giulia", ThingKind.Person, how = How.Home),
        thing("Lampada", ThingKind.Light, null, null, How.Off, Verb.On),
    )
    private val rooms = roomsOf(house)
    private fun typed(text: String) = rooms.typed(Wanted(text)).map { it.name }

    @Test
    fun `rooms are those of the rows, in the order of the house, and nobody and nothing outside one is in them`() {
        assertEquals(listOf("Cucina", "Bagno ospiti", "Bagno"), rooms.map { it.name })
        assertEquals(listOf("kitchen", "guest_bath", "bath"), rooms.map { it.id })
        assertFalse(rooms.any { room -> room.things.any { it.title == "Giulia" || it.title == "Lampada" } })
        // One without a name or an id is in none.
        assertEquals(emptyList<String>(), roomsOf(listOf(thing("x", ThingKind.Light, "Cucina", null), thing("y", ThingKind.Light, null, "k"))).map { it.name })
    }

    @Test
    fun `a room that is typed is a board in place of the rows of what is in it, and what else is found keeps its rows`() {
        val all = Things(house)
        // Both bathrooms, the one whose name it is first: the light of the other one still has its row, under the board.
        val bath = all.inHouse(Wanted("bagno"), 30)
        assertEquals(listOf("Bagno", "Bagno ospiti"), bath.rooms.map { it.name })
        assertEquals(listOf("Applique"), bath.things.map { it.title })
        // Of the kitchen nothing is a row.
        val kitchen = all.inHouse(Wanted("cucina"), 30)
        assertEquals(listOf("Cucina"), kitchen.rooms.map { it.name })
        assertEquals(emptyList<String>(), kitchen.things.map { it.title })
        // No room has that name: the rows, and no board.
        val spots = all.inHouse(Wanted("faretti"), 30)
        assertEquals(emptyList<String>(), spots.rooms.map { it.name })
        assertEquals(listOf("Faretti"), spots.things.map { it.title })
        // Who lives there is neither a thing nor a room.
        val somebody = all.inHouse(Wanted("giulia"), 30)
        assertTrue(somebody.rooms.isEmpty() && somebody.things.isEmpty())
        // As many rooms as there are, however many things may be rows.
        assertEquals(listOf("Bagno", "Bagno ospiti"), all.inHouse(Wanted("bagno"), 0).rooms.map { it.name })
    }

    @Test
    fun `a room is its id, and its name is the one that most of its rows write`() {
        val names = roomsOf(listOf(
            thing("a", ThingKind.Light, "cucina"), thing("b", ThingKind.Light, "Cucina"), thing("c", ThingKind.Light, "Cucina"),
            thing("d", ThingKind.Light, "Cucina", "other"),
        ))
        assertEquals(listOf("Cucina", "Cucina"), names.map { it.name })
        assertEquals(listOf(3, 1), names.map { it.things.size })
        // As many: the first.
        assertEquals("Sala", roomsOf(listOf(thing("a", ThingKind.Light, "Sala"), thing("b", ThingKind.Light, "Salone"))).single().name)
    }

    @Test
    fun `what has to be seen comes first, then lights, music, fans, blinds, climate, switches, scenes, and what is only looked at`() {
        val kitchen = rooms.first()
        assertEquals(
            listOf("Porta", "Faretti", "Lampadario", "Cassa", "Radio", "Ventola", "Tapparella", "Termostato", "Lavastoviglie", "Sera", "Termometro"),
            kitchen.things.map { it.title },
        )
        // The player of the bar is the one that plays; the other is a tile, as each light is when there are two.
        assertEquals("Radio", kitchen.player!!.title)
        assertEquals(listOf("Porta", "Faretti", "Lampadario", "Cassa", "Ventola", "Tapparella", "Termostato", "Lavastoviglie", "Sera", "Termometro"), kitchen.tiles.map { it.title })
        // One light alone is the bar, and has no tile.
        assertEquals(listOf<String>(), rooms[1].tiles.map { it.title })
        // Of what is watched, what is not open or unlocked is in its place.
        val shut = roomsOf(listOf(
            thing("Serratura", ThingKind.Lock, how = How.Locked), thing("Luce", ThingKind.Light, how = How.Off), thing("Allarme", ThingKind.Alarm, how = How.Triggered),
            thing("Garage", ThingKind.Garage, how = How.Closed), thing("Robot", ThingKind.Vacuum, how = How.Error), thing("Chiave", ThingKind.Lock, how = How.Unlocked),
        )).single()
        assertEquals(listOf("Allarme", "Robot", "Chiave", "Luce", "Serratura", "Garage"), shut.things.map { it.title })
        // With no player that plays, the first is.
        assertEquals("Cassa", roomsOf(house.filter { it.title != "Radio" }).first().player!!.title)
        assertNull(rooms[1].player)
    }

    /** A room with these players, called A, B, C in the order of the house. */
    private fun playing(vararg how: How?) = roomsOf(how.mapIndexed { at, one -> thing("${'A' + at}", ThingKind.Media, how = one) }).single()

    @Test
    fun `the bar of the music is for what plays, and stays where it was while that still plays or nothing does`() {
        fun bar(last: String?, vararg how: How?) = playing(*how).after(last, null).player!!.title
        assertEquals("A", bar(null, How.Paused, How.Off, null))
        assertEquals("B", bar(null, How.Paused, How.Playing, How.Playing))
        // It still plays: another one that begins, before it in the house, does not take the bar from under a finger.
        assertEquals("C", bar("C", How.Playing, How.Paused, How.Playing))
        // It has stopped by itself, and another one plays.
        assertEquals("B", bar("C", How.Paused, How.Playing, How.Paused))
        assertEquals("C", bar("C", How.Paused, How.Off, How.Paused))
        assertEquals("the one that had it is gone", "A", bar("D", How.Paused, How.Off, How.Paused))
    }

    @Test
    fun `the player that a hand has commanded from the bar of the music keeps it, as long as it is in the room`() {
        // Paused there while another one plays: what plays again is the same one, and the other has its tile.
        val paused = playing(How.Paused, How.Playing, How.Off).after("A", "A")
        assertEquals("A", paused.player!!.title)
        assertEquals(listOf("B", "C"), paused.tiles.map { it.title })
        assertEquals("the room still plays", How.Playing, paused.says.music)
        assertEquals(How.Paused, playing(How.Paused, How.Off).after("A", "A").says.music)
        assertNull(playing(How.Off, How.Paused).after("A", "A").says.music)
        assertEquals("out of reach it is still there", "A", playing(How.Unavailable, How.Playing).after("A", "A").player!!.title)
        // Gone from the room, it is as if nobody had touched it.
        assertEquals("B", playing(How.Paused, How.Playing).after("D", "D").player!!.title)
        assertEquals("C", playing(How.Paused, How.Playing, How.Playing).after("C", "D").player!!.title)
    }

    @Test
    fun `whatever its players do, a room has one of them on the bar and each other one on a tile, and it does not change by itself`() {
        val hows = listOf(How.Playing, How.Paused, How.Unavailable, null)
        val ids = listOf(null, "A", "B", "C", "D")
        for (a in hows) for (b in hows) for (c in hows) for (last in ids) for (hand in ids) {
            val room = playing(a, b, c).after(last, hand)
            val bar = room.player!!.id
            assertEquals(listOf("A", "B", "C") - bar, room.tiles.map { it.id })
            assertEquals("$a $b $c, was $last, by hand $hand", bar, room.after(bar, hand).player!!.id)
        }
    }

    @Test
    fun `a room is typed by its name, the best first, and never by a mistake or by little words`() {
        assertEquals(listOf("Cucina"), typed("cucina"))
        assertEquals(listOf("Cucina"), typed("la cucina"))
        assertEquals(listOf("Cucina"), typed("CUCINA "))
        assertEquals(listOf("Cucina"), typed("cuc"))
        assertEquals(listOf("Bagno", "Bagno ospiti"), typed("bagno"))
        assertEquals(listOf("Bagno ospiti"), typed("bagno osp"))
        assertEquals(listOf("Bagno ospiti"), typed("ospiti"))
        // Too little, a mistake, or what is only inside a word.
        for (none in listOf("cu", "c", "", " ", "cucinaa", "cucna", "ucina", "la", "di")) assertEquals(none, emptyList<String>(), typed(none))
        // A whole name is enough, however short.
        assertEquals(listOf("WC"), roomsOf(listOf(thing("x", ThingKind.Light, "WC", "wc"))).typed(Wanted("wc")).map { it.name })
    }

    @Test
    fun `a room says its lights, how warm it is and its music, or that nothing of it is there now`() {
        val kitchen = rooms.first().says
        assertEquals(listOf(1, 2), listOf(kitchen.on, kitchen.lights))
        assertEquals(21.5, kitchen.warm!!, 0.0)
        assertEquals("°C", kitchen.unit)
        assertEquals(How.Playing, kitchen.music)
        assertEquals(11, kitchen.count)
        assertTrue(kitchen.reached)
        // A thermometer before a climate, and else a climate; and music only when it plays or waits.
        val other = roomsOf(listOf(
            thing("Clima", ThingKind.Climate, number = 23.0, unit = "°F"), thing("Umidità", ThingKind.Sensor, number = 40.0, unit = "%"),
            thing("Cassa", ThingKind.Media, how = How.Off), thing("Luce", ThingKind.Light, how = How.Unavailable),
        )).single().says
        assertEquals(listOf(23.0, "°F", null, 0, 0), listOf(other.warm, other.unit, other.music, other.on, other.lights))
        // Nothing that answers: it says so.
        assertFalse(roomsOf(listOf(thing("Luce", ThingKind.Light, how = How.Unavailable))).single().says.reached)
    }

    @Test
    fun `the bar of a room is for its lights that may be commanded, as bright as those that are on`() {
        val kitchen = rooms.first()
        assertEquals(listOf("Faretti", "Lampadario"), kitchen.bar.map { it.title })
        assertEquals(60, kitchen.brightness)
        // One that does not dim counts as all the way; none on is none.
        val mixed = roomsOf(listOf(thing("a", ThingKind.Light, how = How.On, verb = Verb.Off, level = 40), thing("b", ThingKind.Light, how = How.On, verb = Verb.Off))).single()
        assertEquals(70, mixed.brightness)
        assertEquals(0, roomsOf(listOf(thing("a", ThingKind.Light, how = How.Off, verb = Verb.On, level = 0))).single().brightness)
        // None dims: the bar is only its button. None may be commanded: there is no bar.
        assertNull(rooms[1].brightness)
        assertEquals(listOf("Applique"), rooms[1].bar.map { it.title })
        val looked = roomsOf(listOf(thing("a", ThingKind.Light, how = How.On))).single()
        assertEquals(listOf<Thing>(), looked.bar)
        assertNull(looked.brightness)
    }

    @Test
    fun `a room opens when one of its rows says so`() {
        assertFalse(rooms.first().opens)
        assertTrue(roomsOf(listOf(thing("a", ThingKind.Light), thing("b", ThingKind.Sensor, opens = true))).single().opens)
    }
}
