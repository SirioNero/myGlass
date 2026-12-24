package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconInk
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.random.Random

class BackupTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val made = Instant.parse("2026-12-24T17:30:00Z")
    private val phone by lazy { File(folder.root, "photos").apply { mkdirs() } }
    private val waiting by lazy { File(folder.root, "waiting") }

    private val mine = GlassTheme("mine", mapOf("en" to "Mine", "it" to "Mio"), dark = true, wallpaper = "dark.webp", ink = "#FFFFFF", accent = "#00FF00")
    private val note = WidgetSpec(
        mapOf("en" to "A note"), w = 4, h = 2,
        parts = listOf(Part(PartKind.Photo, photo = "c.webp"), Part(PartKind.Text, text = "è lunga, ".repeat(100)), Part(PartKind.App, app = "a/b#0")),
    )

    /** Something of everything the user can make or choose. */
    private val all = Settings(
        theme = "mine", follow = true, day = "carta", night = "mine",
        tunings = mapOf("mine" to Tuning(clear = 0.2f, accent = "#112233")),
        photoOf = mapOf("mine" to "a.webp"), shared = "b.webp", lays = mapOf("b.webp" to Lay(0.2f, 0.7f, 3f, 0.4f, 0.6f)),
        icons = IconLook.Glass, iconInk = IconInk.Palette, iconShape = IconShape.Drop, names = false, tilt = false,
        imported = listOf(mine),
        home = HomeLayout(
            listOf(
                Tile("1", app = "a/b#0", page = 0, col = 3, row = 5),
                Tile("2", widget = note, page = 0, col = 0, row = 0, w = 4, h = 2),
                Tile("3", guest = Guest(17, "c/d#0", Panel.Off), page = 1, col = 1, row = 2, w = 2, h = 2),
            ),
            listOf("e/f#0", "a/b#0"),
        ),
        ready = true,
    )

    private val looks = Choices(quiet = setOf("People"), store = "org.fdroid.fdroid").with(Group.Files, true).with(Group.Web, false)

    @Before
    fun photos() {
        for ((at, name) in listOf("a.webp", "b.webp", "c.webp", "other.webp").withIndex()) File(phone, name).writeBytes(Random(at).nextBytes(40_000 + at))
    }

    private fun written(settings: Settings = all, version: Int = 300): ByteArray =
        ByteArrayOutputStream().also { writeBackup(it, settings, looks, version, "0.3.0", made) { name -> File(phone, name) } }.toByteArray()

    private fun read(file: ByteArray, version: Int = 300): Backup = readBackup(ByteArrayInputStream(file), waiting, version)

    /** What is in a file, to be packed again otherwise. */
    private fun ByteArray.entries(): Map<String, ByteArray> = buildMap {
        ZipInputStream(inputStream()).use { zip -> while (true) put(zip.nextEntry?.name ?: break, zip.readBytes()) }
    }

    private fun packed(entries: Map<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip ->
            for ((name, bytes) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
            }
        }
    }.toByteArray()

    private fun ByteArray.with(name: String, how: (String) -> String): ByteArray =
        packed(entries().mapValues { (one, bytes) -> if (one == name) how(bytes.decodeToString()).also { assertFalse(it == bytes.decodeToString()) }.encodeToByteArray() else bytes })

    private fun assertRefused(what: String, file: ByteArray, newer: Boolean = false, version: Int = 300) {
        try {
            read(file, version)
        } catch (e: NoBackup) {
            assertEquals(what, newer, e.newer)
            assertFalse("$what left something behind", waiting.exists())
            return
        }
        fail("$what was read as if nothing was the matter")
    }

    @Test
    fun `everything comes back as it was`() {
        val copy = read(written())
        assertEquals(all, copy.settings)
        assertEquals(looks, copy.search)
        assertEquals(made, copy.made)
        assertEquals(setOf("a.webp", "b.webp", "c.webp"), copy.photos.toSet())
        for (name in copy.photos) assertArrayEquals(name, File(phone, name).readBytes(), File(waiting, name).readBytes())
        assertEquals("nothing that isn't used", 3, waiting.list()?.size)
    }

    @Test
    fun `nothing else is in the file, such as how often each app is opened`() {
        assertEquals(setOf("myglass.json", "search.json", "settings.json", "photos/a.webp", "photos/b.webp", "photos/c.webp"), written().entries().keys)
    }

    @Test
    fun `a Home with every ready-made widget comes back as it was`() {
        val widgets = File("src/main/assets/widgets").listFiles().orEmpty().sorted().map { GlassJson.decodeFromString(WidgetSpec.serializer(), it.readText()).spoken("it") }
        assertTrue(widgets.isNotEmpty())
        val home = widgets.foldIndexed(HomeLayout()) { at, home, one -> home.add(Tile("w$at", widget = one, w = one.w, h = one.h)) }
        val settings = Settings(ready = true, home = home)
        assertEquals(settings, read(written(settings)).settings)
    }

    @Test
    fun `what a published version saved comes back too, after the update or as it was`() {
        for ((version, old) in published()) {
            val settings = readSettings(old).settings
            for (name in settings.pictures) File(phone, name).writeBytes(name.encodeToByteArray())
            val copy = written(settings)
            val back = read(copy)
            assertEquals(version, settings, back.settings)
            assertEquals(version, 3, back.photos.size)
            assertEquals(version, settings.pictures, back.photos.toSet())
            assertEquals(version, settings, read(packed(copy.entries() + ("settings.json" to old.encodeToByteArray()))).settings)
        }
    }

    @Test
    fun `an empty Home and nothing chosen is a copy too`() {
        assertEquals(Settings(), read(written(Settings())).settings)
    }

    @Test
    fun `a file that says nothing of the search is a copy all the same`() {
        val copy = read(packed(written().entries() - "search.json"))
        assertEquals(all, copy.settings)
        assertEquals(null, copy.search)
    }

    @Test
    fun `a photo that is lost here is left out, and the rest is saved`() {
        File(phone, "a.webp").delete()
        val copy = read(written())
        assertEquals(setOf("b.webp", "c.webp"), copy.photos.toSet())
        assertEquals(all, copy.settings)
    }

    @Test
    fun `half a file is no file`() {
        val file = written()
        // The table of contents at the end says again what was already read: without it nothing is missing.
        val contents = file.indexOf(byteArrayOf(0x50, 0x4B, 1, 2))
        for (length in (0 until contents step 997) + (contents - 1)) assertRefused("the first $length bytes", file.copyOf(length))
        assertEquals(all, read(file.copyOf(contents)).settings)
        val small = written(Settings())
        for (length in 0 until small.indexOf(byteArrayOf(0x50, 0x4B, 1, 2))) assertRefused("the first $length bytes, with no photos", small.copyOf(length))
    }

    @Test
    fun `a file with something wrong in it is refused, or says the same`() {
        val file = written()
        var refused = 0
        val chance = Random(7)
        repeat(400) {
            val bad = file.copyOf().also { it[chance.nextInt(it.size)] = chance.nextInt().toByte() }
            val copy = try {
                read(bad)
            } catch (e: NoBackup) {
                refused++
                assertFalse(waiting.exists())
                null
            }
            if (copy != null) {
                assertEquals(all, copy.settings)
                assertEquals(looks, copy.search)
                for (name in copy.photos) assertArrayEquals(File(phone, name).readBytes(), File(waiting, name).readBytes())
            }
        }
        assertTrue("only $refused of 400 were found out", refused > 350)
    }

    @Test
    fun `something else is not a copy`() {
        assertRefused("nothing", ByteArray(0))
        assertRefused("a text", "Buon Natale".encodeToByteArray())
        assertRefused("a photo", File(phone, "a.webp").readBytes())
        assertRefused("another zip", packed(mapOf("a.txt" to "a".encodeToByteArray())))
        assertRefused("a theme", GlassJson.encodeToString(GlassTheme.serializer(), mine).encodeToByteArray())
        assertRefused("no settings", packed(written().entries() - "settings.json"))
        assertRefused("no cover", packed(written().entries() - "myglass.json"))
        assertRefused("a photo missing", packed(written().entries() - "photos/b.webp"))
        for (name in listOf("settings.json", "search.json")) assertRefused("$name that is a list", packed(written().entries() + (name to "[]".encodeToByteArray())))
        assertRefused("a number that isn't one", written().with("settings.json") { it.replace("\"clear\": 0.2", "\"clear\": \"a lot\"") })
        for (day in listOf("yesterday", "+999999999-12-31T00:00:00Z")) assertRefused(day, written().with("myglass.json") { it.replace("$made", day) })
    }

    @Test
    fun `a file of a newer version is read when all of it is known, and says so when it is not`() {
        assertEquals(all, read(written(version = 400)).settings)
        assertRefused("another format", written().with("myglass.json") { it.replace("\"format\": 1", "\"format\": 2") }, newer = true)
        val folders = { text: String -> text.replace("\"dock\": [", "\"folders\": [\"Games\"],\n\"dock\": [") }
        assertRefused("a Home with something new on it", written(version = 400).with("settings.json", folders), newer = true)
        val round = { text: String -> text.replace("\"drop\"", "\"star\"") }
        assertRefused("a shape that isn't known", written(version = 400).with("settings.json", round), newer = true)
        val more = { text: String -> text.replace("\"quiet\"", "\"places\": [\"notes\"],\n\"quiet\"") }
        assertRefused("a search that looks in more places", written(version = 400).with("search.json", more), newer = true)
        // In the file of an older version it is something that is no longer used: the rest is all there.
        assertEquals(all, read(written(version = 200).with("settings.json", folders)).settings)
        assertEquals(looks, read(written(version = 200).with("search.json", more)).search)
        assertRefused("half of the settings, whoever wrote them", written(version = 400).with("settings.json") { it.take(300) })
    }

    @Test
    fun `nothing is written outside the folder`() {
        val outside = File(folder.root, "outside.webp")
        assertRefused("a name with a way out", written().with("myglass.json") { it.replace("\"a.webp\"", "\"../outside.webp\"") })
        // Named only by the entry, it is not one of the photos.
        val more = read(packed(written().entries() + ("photos/../../outside.webp" to ByteArray(9)) + ("photos/.DS_Store" to ByteArray(9)) + ("__MACOSX/x" to ByteArray(9))))
        assertEquals(all, more.settings)
        assertEquals(3, waiting.list()?.size)
        assertFalse(outside.exists())
    }

    @Test
    fun `a Home that can't be drawn is put in order`() {
        val app = { id: String, page: Int, col: Int, row: Int, w: Int, h: Int -> Tile(id, app = "$id/x#0", page = page, col = col, row = row, w = w, h = h) }
        val home = HomeLayout(
            listOf(app("in", 5, 0, 0, 1, 1), app("on it", 5, 0, 0, 2, 2), app("out", 5, 9, -3, 1, 1), app("huge", 7, 0, 0, 99, 0), app("in", 5, 1, 1, 1, 1)),
            listOf("a", "a", "b", "c", "d", "e"),
        )
        val sound = read(written(Settings(home = home, ready = true))).settings.home
        assertEquals(setOf("in", "on it", "out", "huge"), sound.tiles.map { it.id }.toSet())
        assertEquals(listOf("a", "b", "c", "d"), sound.dock)
        for (tile in sound.tiles) {
            assertTrue("$tile", tile.col >= 0 && tile.row >= 0 && tile.w >= 1 && tile.h >= 1 && tile.col + tile.w <= 4 && tile.row + tile.h <= 6)
            assertTrue("$tile", sound.tiles.none { it.id != tile.id && it.covers(tile.page, tile.col, tile.row, tile.w, tile.h) })
        }
        assertEquals(sound.tiles.map { it.page }.toSet(), (0 until sound.pages).toSet())
        val wild = Part(PartKind.Text, x = -4f, w = 90f, weight = 9000, lines = 0, alpha = -1f, thick = 7f, text = "x")
        val tamed = read(written(Settings(home = HomeLayout(listOf(Tile("w", widget = WidgetSpec(w = 40, h = 0, parts = listOf(wild)))))))).settings.home.tiles.single().widget!!
        assertEquals(listOf(4, 1, 900, 1, "x"), tamed.parts.single().let { listOf(tamed.w, tamed.h, it.weight, it.lines, it.text) })
    }

    @Test
    fun `it says how many of its apps are not on this phone`() {
        val copy = read(written())
        assertEquals(2, copy.missing(emptySet()))
        assertEquals(1, copy.missing(setOf("a/b#0")))
        assertEquals("the same app with another icon is there", 0, copy.missing(setOf("a/new#0", "e/f#0")))
    }

    @Test
    fun `a copy of another day is lost only to one that is whole`() {
        val aside = File(folder.root, "aside.zip")
        val old = File(folder.root, "old.zip").apply { writeText("a copy that is longer than the new one") }
        var opened = false
        fun save(write: (OutputStream) -> Unit) = runCatching {
            writeWhole(aside, { opened = true; old.outputStream() }, write)
        }
        assertTrue(save { it.write(1); throw IOException("no room") }.isFailure)
        assertEquals(false to "a copy that is longer than the new one", opened to old.readText())
        assertFalse(aside.exists())
        assertTrue(save { it.write(written()) }.isSuccess)
        assertEquals(all, read(old.readBytes()).settings)
        assertFalse(aside.exists())
    }

    @Test
    fun `a wallpaper that no hand can lay like that is laid as near as can be`() {
        val far = written().with("settings.json") { it.replace("\"zoom\": 3.0", "\"zoom\": 0.0").replace("\"x\": 0.2", "\"x\": -7") }
        assertEquals(all.copy(lays = mapOf("b.webp" to Lay(0f, 0.7f, 1f, 0.4f, 0.6f))), read(far).settings)
    }

    @Test
    fun `the photos go with the others, all or none`() {
        val file = written()
        val here = File(folder.root, "here").apply { mkdirs() }
        val place = { name: String -> File(here, name) }
        // One of them can't be there: a folder that is a file.
        File(here, "blocked").writeText("")
        assertFalse(read(file).unpack { name -> if (name == "c.webp") File(here, "blocked/c.webp") else place(name) })
        assertEquals(listOf("blocked"), here.list()?.toList())
        assertFalse(waiting.exists())
        // One that is there already stays as it is, and stays when another one can't come.
        place("a.webp").writeText("the same")
        assertFalse(read(file).unpack { name -> if (name == "c.webp") File(here, "blocked/c.webp") else place(name) })
        assertEquals(setOf("blocked", "a.webp"), here.list()?.toSet())
        assertTrue(read(file).unpack(place))
        assertEquals("the same", place("a.webp").readText())
        assertArrayEquals(File(phone, "b.webp").readBytes(), place("b.webp").readBytes())
        assertArrayEquals(File(phone, "c.webp").readBytes(), place("c.webp").readBytes())
        assertFalse(waiting.exists())
    }

    private fun ByteArray.indexOf(some: ByteArray): Int = (0..size - some.size).first { at -> some.indices.all { this[at + it] == some[it] } }
}
