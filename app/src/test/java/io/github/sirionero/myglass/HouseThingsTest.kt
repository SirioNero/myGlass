package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Things
import io.github.sirionero.myglass.search.Wanted
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How the things of a house are found: all of it here, as the app that has them is never told what is looked for. */
class HouseThingsTest {
    private fun thing(title: String, kind: ThingKind, place: String? = null, words: String? = null) = Thing(title, title, kind, place, words)

    private val house = listOf(
        thing("Faretti", ThingKind.Light, "Cucina"),
        thing("Lampadario", ThingKind.Light, "Salotto"),
        thing("Luce scale", ThingKind.Light, "Ingresso"),
        thing("Strip LED", ThingKind.Light, "Salotto", "dietro la tele"),
        thing("Lavatrice", ThingKind.Switch, "Bagno"),
        thing("Temperatura", ThingKind.Sensor, "Cucina"),
        thing("Cancello", ThingKind.Gate, "Giardino"),
        thing("Sera", ThingKind.Scene),
        thing("Cucina", ThingKind.Climate, "Cucina"),
        thing("Finestra", ThingKind.Other, "Bagno"),
    )
    private val things = Things(house)

    private fun of(typed: String, most: Int = 20) = things.find(Wanted(typed), most).map { it.title }

    @Test
    fun `a thing is found by its name, by its room and by the words of its source`() {
        assertEquals(listOf("Lampadario"), of("lampadario"))
        assertEquals(listOf("Lavatrice", "Finestra"), of("bagno"))
        assertEquals("who is called so comes first", listOf("Cucina", "Faretti", "Temperatura"), of("cucina"))
        assertEquals(listOf("Strip LED"), of("tele"))
        assertEquals("with a letter wrong", listOf("Lavatrice"), of("lavatirce"))
        assertEquals(emptyList<String>(), of("piscina"))
    }

    @Test
    fun `it is found by what it is too, in both languages, after who is called so`() {
        for (typed in listOf("luce", "luci", "light", "lights")) {
            assertEquals(typed, setOf("Faretti", "Lampadario", "Luce scale", "Strip LED"), of(typed).toSet())
        }
        assertEquals("Luce scale", of("luce").first())
        assertEquals("in the order of the source", listOf("Faretti", "Lampadario", "Strip LED"), of("luce").drop(1))
        assertEquals(listOf("Lavatrice"), of("presa"))
        assertEquals(listOf("Cancello"), of("gate"))
        assertEquals(listOf("Sera"), of("scena"))
        assertEquals(listOf("Cucina"), of("termostato"))
        for (kind in ThingKind.entries - ThingKind.Other) assertTrue("$kind", kind.words.isNotEmpty())
    }

    @Test
    fun `more words may each be somewhere else`() {
        assertEquals(listOf("Faretti"), of("luci cucina"))
        assertEquals(listOf("Faretti"), of("luci della cucina"))
        assertEquals(listOf("Faretti"), of("cucina luce"))
        assertEquals(listOf("Lampadario", "Strip LED"), of("luce salotto"))
        assertEquals("while it is being typed", listOf("Lampadario", "Strip LED"), of("luce sal"))
        assertEquals(listOf("Lampadario"), of("lampadario salotto"))
        assertEquals(emptyList<String>(), of("luci bagno"))
        // Those with all of it in their name are first, and nobody is there twice.
        val lights = Things(listOf(thing("Faretti", ThingKind.Light, "Cucina"), thing("Luce cucina", ThingKind.Light, "Cucina")))
        assertEquals(listOf("Luce cucina", "Faretti"), lights.find(Wanted("luce cucina"), 20).map { it.title })
        assertEquals(1, lights.find(Wanted("luce cucina"), 1).size)
    }

    @Test
    fun `nothing is found in an empty house, or with nothing typed`() {
        assertEquals(emptyList<Thing>(), Things(emptyList()).find(Wanted("luce"), 20))
    }

    @Test
    fun `things are found by their room too, and a person is never one of them`() {
        val kitchen = Things(listOf(
            Thing("a", "Faretti", ThingKind.Light, room = "Cucina", roomId = "kitchen"), Thing("b", "Giulia", ThingKind.Person, how = null),
            Thing("c", "Lampada", ThingKind.Light, "Salotto"),
        ))
        assertEquals(listOf("Faretti"), kitchen.find(Wanted("cucina"), 20).map { it.title })
        assertEquals(listOf("Faretti"), kitchen.find(Wanted("luci cucina"), 20).map { it.title })
        assertEquals(emptyList<String>(), kitchen.find(Wanted("giulia"), 20).map { it.title })
        assertEquals(emptyList<String>(), kitchen.find(Wanted("persona"), 20).map { it.title })
        assertEquals("Giulia", kitchen.by.getValue("b").title)
        for (typed in listOf("", " ", "?!")) assertEquals(emptyList<String>(), of(typed))
    }
}
