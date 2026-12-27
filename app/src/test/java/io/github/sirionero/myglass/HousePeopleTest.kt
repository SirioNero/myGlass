package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.How
import io.github.sirionero.myglass.search.Maps
import io.github.sirionero.myglass.search.NAVIGATE
import io.github.sirionero.myglass.search.Position
import io.github.sirionero.myglass.search.SHOW
import io.github.sirionero.myglass.search.Thing
import io.github.sirionero.myglass.search.ThingKind
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.Way
import io.github.sirionero.myglass.search.WayFrom
import io.github.sirionero.myglass.search.geoLabel
import io.github.sirionero.myglass.search.people
import io.github.sirionero.myglass.search.wayTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The people of a house: when a name typed is one of theirs, and what the arrow beside one opens. */
class HousePeopleTest {
    private fun person(name: String, kind: ThingKind = ThingKind.Person) = Thing(name, name, kind, how = How.Home)

    private val house = listOf(person("Giulia"), person("Giulio Rossi"), person("Anna Maria"), person("Giulia", ThingKind.Light), person("Bo"))
    private fun named(text: String) = house.people(Wanted(text)).map { it.title }

    @Test
    fun `a person is found by their name, the best first, and never by a mistake`() {
        assertEquals(listOf("Giulia"), named("giulia"))
        assertEquals(listOf("Giulia", "Giulio Rossi"), named("giul"))
        assertEquals(listOf("Giulio Rossi"), named("rossi"))
        assertEquals(listOf("Giulio Rossi"), named("giulio r"))
        assertEquals(listOf("Anna Maria"), named("maria"))
        assertEquals(listOf("Bo"), named("bo"))
        for (none in listOf("gi", "", "giuliaa", "giula", "ulia", "la", "b")) assertEquals(none, emptyList<String>(), named(none))
    }

    /** Maps as Android would say them: which app opens a place by itself, and what each takes. */
    private class Phone(override val first: String?, private val apps: Map<String, Set<String>>) : Maps {
        override val any get() = apps.isNotEmpty()
        val asked = ArrayList<String>()
        override fun takes(app: String, action: String, address: String): Boolean {
            asked += "$app $action ${address.substringBefore(':')}"
            return "$action ${address.substringBefore(':')}" in apps[app].orEmpty()
        }
    }

    private val here = Position(45.464203, 9.189982, 1_000L)
    private val vela = "app.vela" to setOf("$SHOW geo", "$SHOW google.navigation")
    private val osmand = "net.osmand" to setOf("$SHOW geo", "$SHOW google.navigation", "$SHOW osmand.navigation")
    private val organic = "app.organicmaps" to setOf("$SHOW geo", "$NAVIGATE geo")
    private val comaps = "app.comaps" to setOf("$SHOW geo")

    @Test
    fun `the arrow asks the map of the phone for the way there, where it takes that, or else shows the place`() {
        assertEquals(Way(SHOW, "google.navigation:q=45.464203,9.189982", "app.vela"), wayTo(here, "Giulia", Phone("app.vela", mapOf(vela, comaps))))
        assertEquals(Way(SHOW, "google.navigation:q=45.464203,9.189982", "net.osmand"), wayTo(here, "Giulia", Phone("net.osmand", mapOf(osmand))))
        assertEquals(Way(NAVIGATE, "geo:45.464203,9.189982", "app.organicmaps"), wayTo(here, "Giulia", Phone("app.organicmaps", mapOf(organic))))
        assertEquals(Way(SHOW, "geo:45.464203,9.189982?q=45.464203,9.189982(Giulia)", "app.comaps"), wayTo(here, "Giulia", Phone("app.comaps", mapOf(comaps))))
        // When Android would ask with which, it asks: the place, for any.
        assertEquals(Way(SHOW, "geo:45.464203,9.189982?q=45.464203,9.189982(Giulia)", null), wayTo(here, "Giulia", Phone(null, mapOf(vela, organic))))
        // No map, no arrow.
        assertNull(wayTo(here, "Giulia", Phone(null, emptyMap())))
    }

    @Test
    fun `the arrow leads only to the place it was made of, while that is where they are, with their name`() {
        val way = WayFrom(here, "Giulia", wayTo(here, "Giulia", Phone("app.comaps", mapOf(comaps)))!!, "CoMaps")
        assertTrue(way.leadsTo(here, "Giulia"))
        // The source has heard it again, and they are where they were.
        assertTrue(way.leadsTo(here.copy(at = 90_000L), "Giulia"))
        assertTrue(way.leadsTo(Position(here.lat, here.lon), "Giulia"))
        // They have moved, even by a little: until the way to where they are now is there, there is no arrow.
        assertFalse(way.leadsTo(Position(45.464204, 9.189982, 2_000L), "Giulia"))
        assertFalse(way.leadsTo(Position(here.lat, 9.19, 2_000L), "Giulia"))
        assertFalse(way.leadsTo(Position(here.lon, here.lat, 1_000L), "Giulia"))
        // The source says no more where they are.
        assertFalse(way.leadsTo(null, "Giulia"))
        // Another name: the map would show the place with the one before.
        assertFalse(way.leadsTo(here, "Giulia Rossi"))
    }

    @Test
    fun `the place is written with dots and six decimals whatever the language, and south and west too`() {
        val south = Position(-33.8688, -151.2093)
        val way = wayTo(south, "Bo", Phone("app.comaps", mapOf(comaps)))!!
        assertEquals("geo:-33.868800,-151.209300?q=-33.868800,-151.209300(Bo)", way.address)
        val before = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.ITALY)
            assertEquals(way, wayTo(south, "Bo", Phone("app.comaps", mapOf(comaps))))
        } finally {
            java.util.Locale.setDefault(before)
        }
    }

    @Test
    fun `a name can't end the place or add to it`() {
        assertEquals("Giulia%20Rossi", geoLabel("Giulia Rossi"))
        assertEquals("Ren%C3%A9e%20%28casa%29%26x%3D1%3F%23", geoLabel("Renée (casa)&x=1?#"))
        assertEquals("a-b_c.d~e", geoLabel("a-b_c.d~e"))
        assertEquals("%E5%BC%A0%E4%BC%9F", geoLabel("张伟"))
        val way = wayTo(here, "x)(y?q=0,0", Phone("app.comaps", mapOf(comaps)))!!
        assertEquals("geo:45.464203,9.189982?q=45.464203,9.189982(x%29%28y%3Fq%3D0%2C0)", way.address)
    }
}
