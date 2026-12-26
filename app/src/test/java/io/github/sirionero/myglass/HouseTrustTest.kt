package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.Grants
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Held
import io.github.sirionero.myglass.search.HouseApp
import io.github.sirionero.myglass.search.HouseLine
import io.github.sirionero.myglass.search.Said
import io.github.sirionero.myglass.search.Signed
import io.github.sirionero.myglass.search.held
import io.github.sirionero.myglass.search.houseLine
import io.github.sirionero.myglass.search.keeps
import io.github.sirionero.myglass.search.knownSources
import io.github.sirionero.myglass.search.looks
import io.github.sirionero.myglass.search.stuck
import io.github.sirionero.myglass.search.trusted
import io.github.sirionero.myglass.search.turns
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Which app is asked for the things of a house, and by what myGlass has been allowed to. */
class HouseTrustTest {
    private val me = "io.github.sirionero.myglass"
    private val mine = "a1".repeat(32)
    private val others = "b2".repeat(32)
    private val plancia = "18ef3fc3c712aaed5748015693adad3c273af4b333c31bd511ae57e31cb2c836"

    private fun by(app: String, vararg signed: String, self: String = me, own: String? = mine) = trusted(app, self, own) { it in signed }

    @Test
    fun `a source is asked only when it is signed by who signs myGlass, or is a known one signed as it is`() {
        assertEquals(Signed("org.example.house", mine), by("org.example.house", mine))
        assertEquals(Signed("it.plancia.ha", plancia), by("it.plancia.ha", plancia))
        // Somebody else's, with any name; and one with the name of a known one, or with its certificate and another name.
        assertNull(by("org.example.house", others))
        assertNull(by("it.plancia.ha", others))
        assertNull(by("it.plancia.ha.other", plancia))
        assertNull(by("org.example.house"))
        // A build of Plancia by who signs myGlass is one of ours.
        assertEquals(mine, by("it.plancia.ha", mine)?.by)
    }

    @Test
    fun `the key of a build for trying opens nothing, as everybody has it`() {
        for (self in listOf("$me.dev", "$me.other", "io.github.sirionero", "")) {
            assertNull(self, by("org.example.house", mine, self = self))
            assertNull(self, by("it.plancia.ha", mine, self = self))
            assertEquals(self, plancia, by("it.plancia.ha", plancia, self = self)?.by)
        }
        // And where Android doesn't say who signed myGlass nobody is as good as it is.
        assertNull(by("org.example.house", mine, others, own = null))
        // It is the name of the package that says it, not a flag of the build.
        val code = File("src/main/java/io/github/sirionero/myglass/search").listFiles().orEmpty().filter { "BuildConfig" in it.readText() }
        assertEquals(emptyList<File>(), code)
        assertTrue("applicationId = \"$me\"" in File("build.gradle.kts").readText())
    }

    @Test
    fun `the known sources are those of the pact`() {
        val rows = File("../docs/SOURCES.md").readLines().dropWhile { !it.startsWith("| Package | SHA-256") }.drop(2).takeWhile { it.startsWith("|") }
        val pact = rows.map { row -> Regex("`([a-z0-9._]+)`").findAll(row).map { it.groupValues[1] }.toList() }
        assertEquals(knownSources, pact.map { it[0] })
        for ((app, by) in pact) assertEquals(Signed(app, by), trusted(app, "$me.dev", mine) { it == by })
    }

    private val app = HouseApp(Signed("it.plancia.ha", plancia), "Plancia", "it.plancia.ha.myglass")

    @Test
    fun `the page says of the house what there is to do about it`() {
        fun line(app: HouseApp? = this.app, chosen: Boolean = true, granted: Boolean = true, said: Said = Said.Ready) = houseLine(app, chosen, granted, said)
        for (said in Said.entries) for (chosen in listOf(true, false)) for (granted in listOf(true, false)) {
            assertEquals(HouseLine.Absent, line(null, chosen, granted, said))
            val without = if (chosen && granted) HouseLine.Outdated else HouseLine.UpdateIt
            assertEquals("a version without any", without, line(app.copy(door = null), chosen, granted, said))
        }
        for (said in Said.entries) for (granted in listOf(true, false)) assertEquals(HouseLine.Free, line(chosen = false, granted = granted, said = said))
        for (said in Said.entries) assertEquals("it came with a copy", HouseLine.Copied, line(granted = false, said = said))
        val lines = mapOf(
            Said.Nothing to HouseLine.On, Said.Ready to HouseLine.On, Said.Silent to HouseLine.Silent, Said.Off to HouseLine.Shut, Said.NotSetUp to HouseLine.Shut,
            Said.Refuses to HouseLine.Refuses, Said.Older to HouseLine.Outdated, Said.Newer to HouseLine.UpdateMe,
        )
        for (said in Said.entries) assertEquals("$said", lines[said], line(said = said))
    }

    @Test
    fun `it is looked for only when it is on here, and offered only where it can be turned on`() {
        assertEquals(setOf(HouseLine.On, HouseLine.Silent), HouseLine.entries.filter { it.looks }.toSet())
        val none = setOf(HouseLine.Absent, HouseLine.UpdateIt, HouseLine.Outdated, HouseLine.UpdateMe, HouseLine.Refuses)
        assertEquals(none, HouseLine.entries.filterNot { it.turns }.toSet())
        // Nobody has allowed anything here: whatever a copy says, it is not looked for.
        for (said in Said.entries) for (chosen in listOf(true, false)) assertFalse(houseLine(app, chosen, granted = false, said).looks)
    }

    @Test
    fun `a house that is on here can always be turned off there, also when its app will never let myGlass in`() {
        assertEquals(setOf(HouseLine.Outdated, HouseLine.UpdateMe, HouseLine.Refuses), HouseLine.entries.filter { it.stuck }.toSet())
        for (said in Said.entries) for (door in listOf(app.door, null)) {
            val line = houseLine(app.copy(door = door), chosen = true, granted = true, said)
            // A switch that turns it off where it is stuck, and else the one there always was.
            assertTrue("$said, ${door ?: "no door"}: $line", line.turns != line.stuck)
        }
        // Where it is not on here there is nothing to turn off.
        for (said in Said.entries) for (door in listOf(app.door, null)) for ((chosen, granted) in listOf(false to false, false to true, true to false)) {
            assertFalse("$said, ${door ?: "no door"}, $chosen, $granted", houseLine(app.copy(door = door), chosen, granted, said).stuck)
        }
    }

    @Test
    fun `a copy has the choice, and not what was allowed`() {
        val choices = Choices().with(Group.House, true)
        val written = Json.encodeToString(Choices.serializer(), choices)
        assertTrue(Group.House in Json.decodeFromString(Choices.serializer(), written))
        for (word in listOf("grant", plancia, mine, "it.plancia")) assertFalse(word, word in written)
        // What is allowed is in a file of its own, that Android keeps out of its backups, and that a copy knows nothing of.
        assertFalse("granted" in File("src/main/java/io/github/sirionero/myglass/Backup.kt").readText())
        assertEquals(Grants(Signed("a", "b")), Json.decodeFromString(Grants.serializer(), Json.encodeToString(Grants.serializer(), Grants(Signed("a", "b")))))
    }

    @Test
    fun `nobody has the house on who has not turned it on`() {
        assertFalse(Group.House in Choices())
        for (other in Group.entries - Group.House) assertFalse("$other", Group.House in Choices().with(other, true))
    }

    @Test
    fun `of more than one the house is asked of who was allowed, and else of the first that can give it`() {
        fun app(name: String, door: String? = "$name.door") = HouseApp(Signed(name, mine), name, door)
        val old = app("it.plancia.ha", door = null)
        val some = app("org.example.house")
        val other = app("org.example.other")
        assertNull(keeps(emptyList(), null))
        assertEquals("one that only lacks a door is told of", old, keeps(listOf(old), null))
        assertEquals(some, keeps(listOf(old, some, other), null))
        assertEquals("who was allowed stays so", other, keeps(listOf(old, some, other), other.signed))
        assertEquals("by its signature too", some, keeps(listOf(old, some, other), Signed(other.signed.app, others)))
        assertEquals(old, keeps(listOf(old, some), old.signed))
    }

    @Test
    fun `what was allowed is over with the choice, and with the app`() {
        val app = Signed("org.example.house", mine)
        assertEquals("allowed, and on", Held(true, app), held(app, true, app))
        assertEquals("turned off here, or by a copy that has it off", Held(false, null), held(app, false, app))
        assertEquals("taken away: it is not on any more", Held(false, null), held(null, true, app))
        assertEquals("or another one with its name", Held(false, null), held(Signed(app.app, others), true, app))
        // What only a copy has turned on stays as the copy says, and is not allowed by that.
        for (there in listOf(null, app)) for (chosen in listOf(true, false)) assertEquals(Held(chosen, null), held(there, chosen, null))
    }
}
