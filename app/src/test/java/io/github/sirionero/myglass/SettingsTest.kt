package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.Dots
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.FolderKind
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Lettering
import io.github.sirionero.myglass.home.Place
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun `a theme that is deleted takes along its photo and all that was kept for it`() {
        val kept = Settings(tunings = mapOf("dark" to Tuning(frost = 1f)), photoOf = mapOf("dark" to "a"), lays = mapOf("a" to Lay(zoom = 2f)), imported = listOf(theme("other")))
        val with = kept.copy(
            theme = "mine", day = "mine", night = "mine", follow = true,
            tunings = kept.tunings + ("mine" to Tuning(clear = 1f)),
            photoOf = kept.photoOf + ("mine" to "b"),
            lays = kept.lays + ("b" to Lay(blur = 1f)) + ("mine" to Lay(dark = 1f)),
            imported = kept.imported + theme("mine"),
        )
        val without = with.deleted("mine")
        assertEquals(kept.copy(theme = "dark", day = "light", night = "dark", follow = true), without)
        assertEquals("nothing of it goes into a copy", setOf("a"), without.pictures)
        // A photo that is behind another theme too, or behind all, stays there as it lies.
        val same = with.copy(photoOf = kept.photoOf + ("mine" to "a"), lays = kept.lays)
        assertEquals(kept.photoOf to kept.lays, same.deleted("mine").let { it.photoOf to it.lays })
        val all = with.copy(shared = "b").deleted("mine")
        assertEquals("b" to Lay(blur = 1f), all.photo("dark") to all.lay("dark"))
        // One that is not on leaves the choices as they are.
        assertEquals(with.copy(imported = listOf(theme("mine"))), with.deleted("other"))
    }

    @Test
    fun `a theme that is not there any more gives way to another one`() {
        val settings = Settings(theme = "mine", follow = true, day = "gone", night = "dark")
        assertEquals("light", settings.current(builtIn, dark = false).id)
        assertEquals("dark", settings.current(builtIn, dark = true).id)
        assertEquals("light", settings.copy(follow = false).current(builtIn, dark = true).id)
    }

    @Test
    fun `the photo of a theme is read as it always was`() {
        // As the versions before wrote it, when a photo was only ever one theme's.
        val old = readSettings("""{"theme": "dark", "photos": {"dark": "a.webp"}, "ready": true}""")
        assertTrue(old.whole)
        assertEquals("a.webp" to null, old.settings.photo("dark") to old.settings.photo("light"))
        assertEquals(Lay(), old.settings.lay("dark"))
        assertTrue("\"photos\"" in GlassJson.encodeToString(Settings.serializer(), old.settings))
    }

    @Test
    fun `a photo behind every theme gives theirs back when it goes`() {
        val own = Settings(photoOf = mapOf("dark" to "a", "light" to "b"))
        val all = own.share("dark", true)
        assertEquals(listOf("a", "a", "a"), listOf("dark", "light", "monokai").map(all::photo))
        // Left to the theme it was turned off with, and the others are as they were.
        assertEquals(own, all.share("dark", false))
        assertEquals(mapOf("dark" to "a", "light" to "b", "monokai" to "a"), all.share("monokai", false).photoOf)
        // Another one picked meanwhile is behind every theme too, and with none this theme has its own wallpaper.
        assertEquals("c", all.picked("light", "c").photo("monokai"))
        val none = all.unpicked("light")
        assertEquals(listOf("a", null, null), listOf("dark", "light", "monokai").map(none::photo))
        assertEquals(Settings(photoOf = mapOf("dark" to "c")), Settings().picked("dark", "c"))
        assertEquals(Settings(), Settings().share("dark", true))
        assertEquals(Settings(), Settings().share("dark", false))
    }

    @Test
    fun `how a photo lies goes with the photo, and how a wallpaper lies with its theme`() {
        val near = Lay(zoom = 2f)
        val soft = Lay(blur = 0.5f)
        val settings = Settings(photoOf = mapOf("dark" to "a", "light" to "b")).laid("dark", near).laid("monokai", soft)
        assertEquals(listOf(near, Lay(), soft), listOf("dark", "light", "monokai").map(settings::lay))
        val all = settings.share("dark", true)
        assertEquals(listOf(near, near, near), listOf("dark", "light", "monokai").map(all::lay))
        assertEquals(soft, all.unpicked("dark").lay("monokai"))
        // A photo that is behind nothing any more leaves nothing of itself; one that is somewhere still, all of it.
        assertEquals(mapOf("monokai" to soft), settings.unpicked("dark").lays)
        assertEquals(near, all.unpicked("light").lay("dark"))
        assertEquals(mapOf("monokai" to soft), settings.picked("dark", "c").lays)
        assertEquals(settings.lays - "a", settings.laid("dark", Lay()).lays)
    }

    @Test
    fun `whoever draws a wallpaper is told when it is another`() {
        val plain = Settings()
        assertNull(plain.photos["dark"])
        val seen = listOf(
            plain.laid("dark", Lay(blur = 0.5f)),
            plain.laid("dark", Lay(blur = 0.6f)),
            plain.picked("dark", "a"),
            plain.picked("dark", "b"),
            plain.picked("dark", "b").laid("dark", Lay(x = 0.4f)),
        ).map { it.photos["dark"] }
        assertEquals(seen.size, seen.filterNotNull().toSet().size)
        assertNull("another theme's", plain.picked("light", "a").photos["dark"])
        assertEquals(plain.picked("dark", "a").photos["dark"], plain.picked("light", "a").share("light", true).photos["dark"])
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
        photoOf = mapOf("dark" to "a.webp"),
        shared = "b.webp",
        lays = mapOf("a.webp" to Lay(x = 0.25f, zoom = 2f), "light" to Lay(blur = 0.5f)),
        icons = IconLook.Glass,
        iconShape = IconShape.Drop,
        names = false,
        lettering = Lettering.Large,
        dockNames = true,
        dots = Dots.Number,
        collections = true,
        iconSize = 1.2f,
        locked = true,
        tilt = false,
        imported = listOf(theme("mine"), theme("other")),
        home = HomeLayout()
            .add(Tile(id = "a", app = "org.a/.Main#0"))
            .add(Tile(id = "w", w = 2, h = 2, widget = WidgetSpec(parts = listOf(Part(PartKind.Ring), Part(PartKind.Text, text = "{time}")))))
            .add(Tile(id = "f", folder = Folder(listOf("org.c/.Main#0", "org.d/.Main#0", "org.e/.Main#0"), "Mine", FolderKind.Games)))
            .toDock("org.b/.Main#0", 0)
            .toDock(Tile(id = "d", folder = Folder(listOf("org.f/.Main#0", "org.g/.Main#0"))), 1)
            // In another measure, which has moved the folder; with a page added by hand, that the Home button opens.
            .reshaped(Shape(3, 7, 5))
            .withPage()
            .opening(1),
        ready = true,
        welcome = true,
        faintRead = true,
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
    fun `a wallpaper can't be laid beyond what the editor does, whatever the file says`() {
        val far = """{"theme": "light", "ready": true, "lays": {"light": {"x": -1, "y": 2, "zoom": 0, "blur": 9, "dark": -0.1}, "dark": {"zoom": 2.0}}"""
        val expected = Settings(theme = "light", ready = true, lays = mapOf("light" to Lay(0f, 1f, 1f, 1f, 0f), "dark" to Lay(zoom = 2f)))
        for ((rest, whole) in mapOf("}" to true, ", \"names\": \"?\"}" to false)) {
            val reading = readSettings(far + rest)
            assertEquals(expected to whole, reading.settings to reading.whole)
        }
        assertEquals("nearer than it can be", Lay.CLOSEST, Lay(zoom = 99f).sound().zoom)
    }

    @Test
    fun `what a published version saved is all there, and is written again as it was`() {
        for ((version, old) in published()) {
            val reading = readSettings(old)
            assertTrue(version, reading.whole)
            assertEquals(version, GlassJson.parseToJsonElement(old), GlassJson.encodeToJsonElement(Settings.serializer(), reading.settings))
        }
    }

    /** Writes what is as it was at the start too, which a file leaves out. */
    private val everything = Json(GlassJson) { encodeDefaults = true }

    /** Where what is there [now] isn't what there [was], of all that there was: what is new is not one of those. */
    private fun other(was: JsonElement, now: JsonElement?, at: String = ""): List<String> = when {
        was is JsonObject && now is JsonObject -> was.flatMap { (name, one) -> other(one, now[name], "$at $name") }
        was is JsonArray && now is JsonArray && was.size == now.size -> was.indices.flatMap { other(was[it], now[it], "$at $it") }
        was == now -> emptyList()
        else -> listOf("$at: $was, $now".trim())
    }

    /** A file leaves out what is as it was at the start. Where a version starts from something else, an update changes what nobody touched. */
    @Test
    fun `what a published version left out is still what it was, but for the glass of an imported theme`() {
        val sheet = listOf("imported 0 glass relief: 0.75, 0.12", "imported 0 glass rim: 0.8, 0.7", "imported 0 glass shade: 0.4, 0.14")
        for ((version, both) in unsaid()) {
            val reading = readSettings(both.getValue("said").toString())
            assertTrue(version, reading.whole)
            val now = everything.encodeToJsonElement(Settings.serializer(), reading.settings)
            assertEquals(version, if (version == "0.4.0") sheet else emptyList(), other(both.getValue("read"), now))
        }
    }

    /**
     * What a version saves, or shares, leaves out the numbers that are the same as its own defaults: up to 0.4.0 those
     * of a cushion, 0.75 of relief, 0.80 of rim and 0.40 of shade.
     */
    @Test
    fun `a theme imported with the published version has the thin sheet where that version wrote no number`() {
        fun glass(saved: String, id: String) = readSettings(saved).settings.imported.single { it.id == id }.glass
        for (version in listOf("0.3.0", "0.4.0")) {
            assertEquals("$version: its file said nothing of its glass", GlassLook(), glass(published().getValue("$version-home"), "prova"))
            val own = glass(published().getValue(version), "mio")
            assertEquals("$version: and others are kept", listOf(0.5f, 0.9f, 0.25f), listOf(own.relief, own.rim, own.shade))
        }
        val cushion = """{"ready": true, "imported": [{"id": "old", "name": {"en": "Old"}, "dark": false, "wallpaper": "light.webp",
            "ink": "#101820", "accent": "#C2185B", "glass": {"tint": "#F4E9FF", "cover": 0.4}}]}"""
        val now = glass(cushion, "old")
        assertEquals("its file said those of a cushion", GlassLook(tint = "#F4E9FF", cover = 0.4f), now)
        assertEquals(listOf(0.12f, 0.7f, 0.14f), listOf(now.relief, now.rim, now.shade))
        // The same cushion imported now is written down, and comes back.
        val again = Settings(ready = true, imported = listOf(theme("again").copy(glass = GlassLook(relief = 0.75f, rim = 0.8f, shade = 0.4f))))
        assertEquals(again, readSettings(GlassJson.encodeToString(Settings.serializer(), again)).settings)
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
        assertEquals(full.copy(lays = full.lays - "a.webp"), swapped("\"zoom\": 2.0", "\"zoom\": \"near\""))
        assertEquals(full.copy(home = full.home.remove("a")), swapped("\"id\": \"a\"", "\"id\": []"))
        assertEquals(full.copy(home = full.home.fromDock("org.b/.Main#0")), swapped("\"org.b/.Main#0\"", "{}"))
    }

    @Test
    fun `of a folder that can't be read whole, what can be stays`() {
        val folder = full.home.tile("f")!!.folder!!
        fun folder(old: String, new: String) = swapped(old, new).home.tile("f")?.folder
        assertEquals(folder.copy(apps = folder.apps - "org.d/.Main#0"), folder("\"org.d/.Main#0\"", "{}"))
        assertEquals(folder.copy(name = null), folder("\"name\": \"Mine\"", "\"name\": []"))
        assertEquals("what a newer version calls it", folder.copy(kind = null), readSettings(text.replaceFirst("\"games\"", "\"spaceships\"")).settings.home.tile("f")?.folder)
        assertEquals(full.home, swapped("\"faintRead\": true", "\"faintRead\": 7").home)
        assertEquals("one in the dock", full.home.fromDock("folder:d"), swapped("\"d\": {", "\"d\": 7, \"e\": {").home)
    }

    @Test
    fun `a folder with less than two apps isn't one, whatever the file says`() {
        val one = """{"ready": true, "home": {"tiles": [{"id": "f", "folder": {"apps": ["a/a#0"]}, "col": 2, "w": 2, "h": 2}, {"id": "g", "folder": {}, "row": 3}],
            "dock": ["folder:h", "b/b#0", "folder:i"], "dockFolders": {"h": {"apps": ["c/c#0", "c/c#0"]}}}}"""
        val home = readSettings(one).settings.home
        assertEquals(HomeLayout(listOf(Tile(id = "f", app = "a/a#0", col = 2)), listOf("c/c#0", "b/b#0")), home)
    }

    @Test
    fun `the Home is in its measure, whatever the file says of it`() {
        assertEquals(Shape(3, 7, 5), full.home.shape)
        assertEquals(mapOf("f" to Place(0, 3, 0)), full.home.was)
        assertEquals(listOf(setOf(1), 1, 2), listOf(full.home.kept, full.home.first, full.home.pages))
        // A measure that can't be read is the one the Home always had: everything is still on its pages.
        val lost = swapped("\"cols\": 3", "\"cols\": \"three\"").home
        assertEquals(Shape(), lost.shape)
        assertEquals(full.home.copy(shape = Shape()), lost)
        // One that can't be chosen is the nearest that can, with everything in it.
        val odd = readSettings(text.replaceFirst("\"cols\": 3", "\"cols\": 1").replaceFirst("\"rows\": 7", "\"rows\": 2").replaceFirst("\"dock\": 5", "\"dock\": 99")).settings.home
        assertEquals(Shape(3, 4, 6), odd.shape)
        assertEquals(full.home.tiles to full.home.dock, odd.tiles to odd.dock)
        // And so are the icons: from seven to thirteen tenths.
        assertEquals(1.3f, readSettings(text.replaceFirst("\"iconSize\": 1.2", "\"iconSize\": 12")).settings.iconSize)
        assertEquals(0.7f, readSettings(text.replaceFirst("\"iconSize\": 1.2", "\"iconSize\": -1")).settings.iconSize)
        assertEquals("a size of names that a newer version has", Lettering.Usual, readSettings(text.replaceFirst("\"large\"", "\"huge\"")).settings.lettering)
        assertEquals("dots that a newer version has", Dots.None, readSettings(text.replaceFirst("\"dots\": \"number\"", "\"dots\": \"stars\"")).settings.dots)
    }

    @Test
    fun `whichever setting can't be read, the others stay`() {
        val root = GlassJson.parseToJsonElement(text).jsonObject
        val bad = JsonPrimitive("?")
        // A word in place of one of these is still a word: a theme that isn't there, a look, a shape, a size of names or dots that is the first one.
        for (name in root.keys - setOf("theme", "day", "night", "photo", "icons", "iconShape", "lettering", "dots")) {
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
