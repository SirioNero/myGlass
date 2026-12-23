package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsTest {
    private fun theme(id: String, dark: Boolean = true) =
        GlassTheme(id, mapOf("en" to id), dark, "$id.webp", ink = "#FFFFFF", accent = "#00FF00")

    private val builtIn = listOf(theme("light", dark = false), theme("dark"))

    @Test
    fun `nothing is kept for a theme that was deleted`() {
        val clear = { old: Settings -> old.copy(tunings = old.tunings + ("mine" to Tuning(clear = 1f))) }
        val with = Settings(theme = "mine", imported = listOf(theme("mine")))
        assertEquals(1f, with.changed("mine", builtIn + with.imported, clear).tunings.getValue("mine").clear)
        val without = with.copy(theme = "dark", imported = emptyList())
        assertEquals(without, without.changed("mine", builtIn, clear))
    }

    @Test
    fun `a theme that is not there any more gives way to another one`() {
        val settings = Settings(theme = "mine", follow = true, day = "gone", night = "dark")
        assertEquals("light", settings.current(builtIn, dark = false).id)
        assertEquals("dark", settings.current(builtIn, dark = true).id)
        assertEquals("light", settings.copy(follow = false).current(builtIn, dark = true).id)
    }

    @get:Rule
    val folder = TemporaryFolder()

    /** Settings with something in every field. */
    private val full = Settings(
        theme = "mine",
        follow = true,
        day = "mine",
        night = "monokai",
        tunings = mapOf("dark" to Tuning(clear = 0.2f), "mine" to Tuning(accent = "#FF0000")),
        photos = mapOf("dark" to "a.webp"),
        icons = IconLook.Glass,
        iconShape = IconShape.Drop,
        names = false,
        tilt = false,
        imported = listOf(theme("mine"), theme("other")),
        home = HomeLayout()
            .add(Tile(id = "a", app = "org.a/.Main#0"))
            .add(Tile(id = "w", w = 2, h = 2, widget = WidgetSpec(parts = listOf(Part(PartKind.Ring), Part(PartKind.Text, text = "{time}")))))
            .toDock("org.b/.Main#0", 0),
        ready = true,
        welcome = true,
    )
    private val text = GlassJson.encodeToString(Settings.serializer(), full)

    private fun swapped(old: String, new: String): Settings {
        assertTrue(old, old in text)
        val reading = readSettings(text.replaceFirst(old, new))
        assertFalse(reading.whole)
        return reading.settings
    }

    @Test
    fun `settings are read as they were written`() {
        val reading = readSettings(text)
        assertTrue(reading.whole)
        assertEquals(full, reading.settings)
        assertTrue(readSettings("{}").whole)
        assertTrue("what a newer version adds", readSettings(text.replaceFirst("{", "{ \"new\": [1],")).whole)
    }

    @Test
    fun `a part of an unknown kind doesn't take the rest with it`() {
        val home = swapped("\"kind\": \"ring\"", "\"kind\": \"hologram\"").home
        assertEquals(full.home.tiles.first(), home.tiles.first())
        assertEquals(listOf(PartKind.Text), home.tiles.first { it.id == "w" }.widget?.parts?.map { it.kind })
        assertEquals(full.home.dock, home.dock)
    }

    @Test
    fun `one thing that can't be read is lost alone`() {
        assertEquals(full.copy(imported = full.imported.drop(1)), swapped("\"dark\": true", "\"dark\": \"very\""))
        assertEquals(full.copy(tunings = full.tunings - "dark"), swapped("\"clear\": 0.2", "\"clear\": {}"))
        assertEquals(full.copy(home = full.home.remove("a")), swapped("\"id\": \"a\"", "\"id\": []"))
        assertEquals(full.copy(home = full.home.copy(dock = emptyList())), swapped("\"org.b/.Main#0\"", "{}"))
    }

    @Test
    fun `whichever setting can't be read, the others stay`() {
        val root = GlassJson.parseToJsonElement(text).jsonObject
        val bad = JsonPrimitive("?")
        // A word in place of one of these is still a word: a theme that isn't there, a look or a shape that is the first one.
        for (name in root.keys - setOf("theme", "day", "night", "icons", "iconShape")) {
            val reading = readSettings(JsonObject(root + (name to bad)).toString())
            assertFalse(name, reading.whole)
            val expected = GlassJson.decodeFromJsonElement(Settings.serializer(), JsonObject(root - name))
            // A Home that is still there is not to be set up again; one that is lost, is.
            assertEquals(name, expected.copy(ready = name != "home"), reading.settings)
        }
    }

    @Test
    fun `what can't be read is kept aside`() {
        val file = folder.newFile("settings.json")
        val aside = folder.root.resolve("settings.unreadable.json")
        file.writeText("one")
        setAside(file, move = false)
        assertEquals("one" to "one", file.readText() to aside.readText())
        file.writeText("two")
        setAside(file, move = true)
        assertEquals(false to "two", file.exists() to aside.readText())
        for (broken in listOf("", "[]", "3", text.dropLast(9))) assertTrue(broken, runCatching { readSettings(broken) }.isFailure)
    }
}
