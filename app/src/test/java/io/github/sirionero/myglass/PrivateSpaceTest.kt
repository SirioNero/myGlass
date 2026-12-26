package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.SpaceIs
import io.github.sirionero.myglass.apps.asksForSpace
import io.github.sirionero.myglass.apps.forTheHome
import io.github.sirionero.myglass.apps.spaceIs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateSpaceTest {
    @Test
    fun `open only when it is unlocked and not closed, and hidden only while closed`() {
        assertEquals(SpaceIs.None, spaceIs(there = false, unlocked = true, quiet = false, hidden = false))
        assertEquals(SpaceIs.None, spaceIs(there = false, unlocked = false, quiet = true, hidden = true))
        assertEquals(SpaceIs.Open, spaceIs(there = true, unlocked = true, quiet = false, hidden = false))
        assertEquals("open, it is seen whatever Android says of it closed", SpaceIs.Open, spaceIs(there = true, unlocked = true, quiet = false, hidden = true))
        assertEquals(SpaceIs.Closed, spaceIs(there = true, unlocked = false, quiet = true, hidden = false))
        assertEquals(SpaceIs.Hidden, spaceIs(there = true, unlocked = false, quiet = true, hidden = true))
        assertEquals("unlocked, but closed", SpaceIs.Closed, spaceIs(there = true, unlocked = true, quiet = true, hidden = false))
        assertEquals("opening: Android has not unlocked it yet", SpaceIs.Closed, spaceIs(there = true, unlocked = false, quiet = false, hidden = false))
        assertEquals(SpaceIs.Hidden, spaceIs(there = true, unlocked = false, quiet = false, hidden = true))
    }

    @Test
    fun `the search finds it by its whole name, in any case, with or without accents`() {
        val names = listOf("Spazio privato", "Private space")
        assertTrue(asksForSpace("spazio privato", names))
        assertTrue(asksForSpace("SPAZIO PRIVATO", names))
        assertTrue(asksForSpace("  Spazio   privato ", names))
        assertTrue(asksForSpace("private space", names))
        assertTrue(asksForSpace("Spazio privató", names))
        assertTrue(asksForSpace("Espace privé", listOf("Espace privé")))
        assertTrue(asksForSpace("espace prive", listOf("Espace privé")))
    }

    @Test
    fun `and not by a piece of it, a mistake or anything else`() {
        val names = listOf("Spazio privato", "Private space")
        assertFalse(asksForSpace("", names))
        assertFalse(asksForSpace("   ", names))
        assertFalse(asksForSpace("spazio", names))
        assertFalse(asksForSpace("privato", names))
        assertFalse(asksForSpace("spazio priv", names))
        assertFalse(asksForSpace("spazio privat", names))
        assertFalse(asksForSpace("spazio privato!", names))
        assertFalse(asksForSpace("lo spazio privato", names))
        assertFalse(asksForSpace("spazio privato foto", names))
        assertFalse(asksForSpace("private", names))
        assertFalse(asksForSpace("spazio privato", emptyList()))
    }

    @Test
    fun `nothing of the private space is a profile for the Home`() {
        assertEquals(setOf("0", "10"), forTheHome(mapOf("0" to false, "10" to false, "11" to true)))
        assertEquals(setOf("0"), forTheHome(mapOf("0" to false, "11" to true)))
        assertEquals(emptySet<String>(), forTheHome(mapOf("11" to true)))
        assertEquals(emptySet<String>(), forTheHome(emptyMap()))
    }
}
