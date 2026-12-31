package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.forTheHome
import io.github.sirionero.myglass.apps.isPin
import io.github.sirionero.myglass.apps.pinKey
import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.guest.Guest
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.home.Folder
import io.github.sirionero.myglass.home.FolderKind
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.LONGEST_NAME
import io.github.sirionero.myglass.home.Lettering
import io.github.sirionero.myglass.home.Place
import io.github.sirionero.myglass.home.Shape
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

    /** The same with the address of a search engine, which came with the 0.7.0: Saved.kt has it in the copies from that one on. */
    private val engine = looks.copy(engine = "https://searx.example.org/search?q=%s")

    /** And with the events and a music app that somebody looks in, which came with the 0.8.0. */
    private val players = engine.with(Group.Events, true).copy(players = setOf("org.example.radio"))

    /** And with where notes go, how long a search is kept and for how many days the recent ones stay, which came with the 0.9.0. */
    private val noted = players.copy(notes = "org.example.notes", keep = 15, recent = 30)

    /** And with the voice of the search on, and listening as soon as the search opens, which came with the 1.0.0. */
    private val heard = noted.copy(voice = true, listenAtOnce = true)

    @Before
    fun photos() {
        for ((at, name) in listOf("a.webp", "b.webp", "c.webp", "other.webp").withIndex()) File(phone, name).writeBytes(Random(at).nextBytes(40_000 + at))
    }

    private fun written(settings: Settings = all, version: Int = 300, profile: String = "0"): ByteArray =
        ByteArrayOutputStream().also { writeBackup(it, settings, looks, version, "0.3.0", made, profile) { name -> File(phone, name) } }.toByteArray()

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
    fun `the search engine written by hand goes in the copy with the rest`() {
        val file = ByteArrayOutputStream().also { writeBackup(it, all, engine, 300, "0.3.0", made, "0") { name -> File(phone, name) } }.toByteArray()
        assertTrue(Regex("\"engine\": *\"https://searx\\.example\\.org/search\\?q=%s\"").containsMatchIn(file.entries().getValue("search.json").decodeToString()))
        assertEquals(engine, read(file).search)
    }

    @Test
    fun `everything comes back as it was`() {
        val copy = read(written())
        assertEquals(all, copy.settings)
        assertEquals(looks, copy.search)
        assertEquals(made, copy.made)
        assertEquals("0", copy.profile)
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
        val widgets = File("src/main/assets/widgets").listFiles().orEmpty().filter { it.isFile }.sorted().map { GlassJson.decodeFromString(WidgetSpec.serializer(), it.readText()).spoken("it") }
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
            // The Home that the Preview makes with the published version has a photo for a theme and one for all, and none in a widget.
            assertEquals(version, if (version.endsWith("-home")) 2 else 3, back.photos.size)
            assertEquals(version, settings.pictures, back.photos.toSet())
            assertEquals(version, settings, read(packed(copy.entries() + ("settings.json" to old.encodeToByteArray()))).settings)
        }
    }

    @Test
    fun `a copy that a published version made is put back whole`() {
        for ((version, file) in copies()) {
            val copy = read(file, BuildConfig.VERSION_CODE)
            val saved = readSettings(published().getValue(version)).settings
            assertEquals(version, saved, copy.settings)
            assertEquals(version, when (version) { "0.4.0", "0.5.0", "0.6.0" -> looks; "0.7.0" -> engine; "0.8.0", "0.8.1" -> players; "0.9.0" -> noted; else -> heard }, copy.search)
            assertEquals(version, made to "0", copy.made to copy.profile)
            // On a phone that has all of it: the apps of the two profiles, the widgets, and what the apps had put on the Home.
            val (pins, apps) = saved.home.apps.partition(::isPin)
            val same = here(*apps.toTypedArray(), widgets = saved.home.tiles.mapNotNull { it.guest?.provider }.toSet(), profiles = setOf("0", "10"), pins = pins.toSet())
            assertEquals(version, 0 to 0, copy.missing(same) to copy.pinsLost(same))
            assertEquals(version, saved.copy(welcome = false), copy.over(Settings(ready = true), same))
            assertEquals(version, saved.pictures, copy.photos.toSet())
            assertTrue(version, copy.unpack { File(phone, it) })
            // saved.sh gives a photo its name for all its bytes.
            for (name in copy.photos) assertEquals(version, name, File(phone, name).readText())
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
        assertEquals(listOf(WidgetSpec.WIDEST, 1, 900, 1, "x"), tamed.parts.single().let { listOf(tamed.w, tamed.h, it.weight, it.lines, it.text) })
    }

    @Test
    fun `a copy made with a measure comes back with that measure`() {
        fun copied(settings: Settings) = read(written(settings)).settings
        val home = HomeLayout(
            listOf(Tile("1", app = "a/b#0", col = 4, row = 6), Tile("2", widget = note, row = 1, w = 4, h = 2), Tile("3", app = "c/c#0", page = 1, col = 2)),
            listOf("e/f#0", "a/b#0", "c/c#0", "d/d#0", "g/g#0"),
            shape = Shape(5, 7, 5),
        ).withPage().opening(1)
        val chosen = all.copy(home = home, names = true, lettering = Lettering.Large, dockNames = true, iconSize = 1.3f, locked = true)
        assertEquals(chosen, copied(chosen))
        // With what another measure moved still remembered: the one of before gives the Home of before there too.
        val small = home.reshaped(Shape(3, 4, 3))
        assertEquals(listOf(4, 3), listOf(small.was.size, small.pages))
        assertEquals(small, copied(all.copy(home = small)).home)
        assertEquals(home, copied(all.copy(home = small)).home.reshaped(Shape(5, 7, 5)))
        // And with the page that what is in the dock again was by, where the Home opens another one now.
        val again = small.opening(0).reshaped(Shape(5, 7, 5))
        assertEquals(listOf(Place(1, 0), Place(1, 0)), again.docked.drop(3).map { again.wasOut[it.id] })
        assertEquals(again, copied(all.copy(home = again)).home)
        assertEquals(small.opening(0), copied(all.copy(home = again)).home.reshaped(Shape(3, 4, 3)))
        // A measure that nobody can choose is the nearest that can be, and everything is in it.
        val odd = copied(all.copy(home = home.copy(shape = Shape(2, 99, 1), kept = setOf(-3, 40), first = 9, was = mapOf("1" to Place(8, 0, 0), "nobody" to Place(0, 0, 0)), wasOut = mapOf("2" to Place(-7, 0, 0))))).home
        assertEquals(Shape(3, 8, 3), odd.shape)
        assertEquals(setOf("1", "2", "3"), odd.tiles.map { it.id }.toSet())
        for (tile in odd.tiles) {
            assertTrue("$tile", tile.col >= 0 && tile.row >= 0 && tile.w >= 1 && tile.h >= 1 && tile.col + tile.w <= 3 && tile.row + tile.h <= 8)
            assertTrue("$tile", odd.tiles.none { it.id != tile.id && it.covers(tile.page, tile.col, tile.row, tile.w, tile.h) })
        }
        assertEquals("the two pages with something, and the one that a hand added", listOf(3, setOf(2), 0), listOf(odd.pages, odd.kept, odd.first))
        assertEquals(listOf("e/f#0", "a/b#0", "c/c#0"), odd.dock)
        assertEquals(emptyMap<String, Place>() to emptyMap<String, Place>(), odd.was to odd.wasOut)
        // A version from before the measure reads a copy of the one it knows, when nothing else in it is new. A copy of
        // another it refuses, as made by a newer version: it would have put everything on four columns and six rows.
        val known = written(all).entries().getValue("settings.json").decodeToString()
        for (word in listOf("shape", "kept", "first", "was", "wasOut", "lettering", "dockNames", "iconSize", "locked")) assertFalse(word, "\"$word\":" in known)
        assertTrue("\"shape\":" in written(chosen).entries().getValue("settings.json").decodeToString())
    }

    @Test
    fun `a folder that can't be is put in order too`() {
        val odd = HomeLayout(
            listOf(
                Tile("1", folder = Folder(listOf("a/a#0", "a/a#0", "b/b#0"), "n".repeat(900))),
                Tile("2", folder = Folder(listOf("c/c#0")), row = 1, w = 2, h = 2),
                Tile("3", folder = Folder(), row = 3),
            ),
            listOf("folder:1", "folder:4", "folder:5", "d/d#0"),
            mapOf("1" to Folder(listOf("x/x#0", "y/y#0")), "4" to Folder(listOf("e/e#0")), "nowhere" to Folder(listOf("f/f#0", "g/g#0"))),
        )
        val sound = HomeLayout(
            listOf(Tile("1", folder = Folder(listOf("a/a#0", "b/b#0"), "n".repeat(LONGEST_NAME))), Tile("2", app = "c/c#0", row = 1)),
            listOf("folder:dock 1", "e/e#0", "d/d#0"),
            mapOf("dock 1" to Folder(listOf("x/x#0", "y/y#0"))),
        )
        assertEquals(sound, read(written(Settings(home = odd, ready = true))).settings.home)
        val crowd = HomeLayout(listOf(Tile("1", folder = Folder((0..5000).map { "a/a$it#0" }))))
        assertRefused("a folder with more apps than anybody has", written(Settings(home = crowd)))
    }

    private fun here(vararg apps: String, widgets: Set<String> = setOf("c/d#0"), own: String = "0", profiles: Set<String> = setOf(own), pins: Set<String> = emptySet()) =
        Here(own, profiles, apps.toSet(), widgets, pins)

    @Test
    fun `it says how many of its apps are not here, with an icon or a widget`() {
        val copy = read(written())
        assertEquals(0, copy.missing(here("a/b#0", "e/f#0")))
        assertEquals(1, copy.missing(here("a/b#0")))
        assertEquals("a widget is lost as an icon is", 2, copy.missing(here("a/b#0", widgets = setOf("x/y#0"))))
        assertEquals("the same app with another icon is there", 0, copy.missing(here("a/new#0", "e/f#0")))
        assertEquals("an app that no longer has that widget can't be installed", 0, copy.missing(here("a/b#0", "e/f#0", "c/c#0", widgets = setOf("x/y#0"))))
        assertEquals("not yet known", 0, copy.missing(here(widgets = emptySet())))
        val both = HomeLayout(listOf(Tile("1", app = "a/b#0"), Tile("2", guest = Guest(3, "a/w#0"), row = 1)), listOf("a/b#0"))
        assertEquals("one app", 1, read(written(Settings(home = both))).missing(here("x/y#0", widgets = setOf("x/w#0"))))
    }

    @Test
    fun `with everything here the Home is put back as it was`() {
        val home = read(written()).home(here("a/b#0", "e/f#0", "x/y#0"))
        assertEquals(all.home, home)
        assertEquals("before the apps are known", all.home, read(written()).home(here(widgets = emptySet())))
    }

    @Test
    fun `another user of the phone finds their own apps`() {
        fun moved(from: String, to: String): HomeLayout = all.home.let { home ->
            val part = note.parts.last()
            HomeLayout(
                home.tiles.map { tile ->
                    tile.copy(
                        app = tile.app?.replace("#0", from),
                        widget = tile.widget?.copy(parts = note.parts.dropLast(1) + part.copy(app = part.app.replace("#0", from), tap = "app:a/b$from")),
                        guest = tile.guest?.copy(id = if (from == to) 17 else 0, provider = "c/d$from"),
                    )
                },
                home.dock.map { it.replace("#0", from) },
            )
        }
        val main = all.copy(home = moved("#0", "#0"))
        val second = here("a/b#10", "e/f#10", widgets = setOf("c/d#10"), own = "10")
        val there = read(written(main))
        // As it was, and what Android has to give again waits to be touched.
        assertEquals(moved("#10", "#0"), there.home(second))
        assertEquals(0, there.missing(second))
        // And back, also where another profile has by chance the number of the one the copy was made in.
        val back = read(written(all.copy(home = moved("#10", "#10")), profile = "10"))
        for (profiles in listOf(setOf("0"), setOf("0", "10"))) {
            val first = here("a/b#0", "e/f#0", "other/one#10", profiles = profiles)
            assertEquals("$profiles", moved("#0", "#10"), back.home(first))
            assertEquals("$profiles", 0, back.missing(first))
        }
    }

    @Test
    fun `a folder comes back with its name and with the apps that are here`() {
        val games = Folder(listOf("g/one#0", "g/two#0", "work/w#11"), "Giochi di casa", FolderKind.Games)
        val few = Folder(listOf("gone/a#0", "g/two#0"), "Pochi")
        val none = Folder(listOf("gone/a#0", "lost/b#0"))
        val home = HomeLayout(dock = listOf("a/b#0"))
            .add(Tile("1", folder = games)).add(Tile("2", folder = few)).add(Tile("3", folder = none)).add(Tile("4", app = "a/b#0"))
            .toDock(Tile("5", folder = few), 0).toDock(Tile("6", folder = games), 2)
        val copy = read(written(Settings(home = home)))
        assertEquals(home, copy.settings.home)
        assertEquals(0, copy.missing(here("g/one#0", "g/two#0", "work/w#0", "a/b#0", "gone/a#0", "lost/b#0")))
        // Another user, on a phone without two of the apps.
        val second = here("g/one#10", "g/two#10", "work/w#10", "a/b#10", own = "10")
        val there = games.copy(apps = listOf("g/one#10", "g/two#10", "work/w#10"))
        val back = HomeLayout(
            listOf(Tile("1", folder = there), Tile("2", app = "g/two#10", col = 1), Tile("4", app = "a/b#10", col = 3)),
            listOf("g/two#10", "a/b#10", "folder:6"),
            mapOf("6" to there),
        )
        assertEquals(back, copy.home(second))
        assertEquals("only those in a folder", 2, copy.missing(second))
    }

    @Test
    fun `the apps of another profile stay in it, or come here when it isn't there`() {
        val home = HomeLayout(listOf(Tile("1", app = "a/b#0"), Tile("2", app = "work/w#11", row = 1), Tile("3", guest = Guest(4, "work/x#11"), row = 2)), listOf("work/w#11"))
        val copy = read(written(Settings(home = home)))
        val work = here("a/b#0", "work/w#11", widgets = setOf("work/x#11"), profiles = setOf("0", "11"))
        assertEquals(home, copy.home(work))
        assertEquals("closed, it has nothing: it isn't gone", home, copy.home(here("a/b#0", profiles = setOf("0", "11"))))
        assertEquals(0, copy.missing(here("a/b#0", profiles = setOf("0", "11"))))
        val alone = copy.home(here("a/b#0", "work/w#0"))
        assertEquals(listOf("a/b#0", "work/w#0", null), alone.tiles.map { it.app })
        assertEquals(Guest(0, "work/x#0"), alone.tiles.last().guest)
        assertEquals(listOf("work/w#0"), alone.dock)
        // A file that doesn't say which was its own has the numbers alone to go by.
        val silent = read(written(Settings(home = home), profile = ""))
        assertEquals(home, silent.home(work))
        assertEquals(alone, silent.home(here("a/b#0", "work/w#0")))
    }

    @Test
    fun `the apps of a profile that is the private space here never come back on the Home`() {
        // Made on another phone, where 11 was the work profile; here 11 is the private space, which isn't among the profiles.
        val home = HomeLayout(listOf(Tile("1", app = "a/b#0"), Tile("2", app = "work/w#11", row = 1), Tile("3", guest = Guest(4, "work/x#11"), row = 2)), listOf("work/w#11"))
        val copy = read(written(Settings(home = home)))
        val spaceHere = here("a/b#0", "work/w#0", profiles = forTheHome(mapOf("0" to false, "11" to true)) + "0")
        val back = copy.home(spaceHere)
        assertEquals("they are those of the own profile", listOf("a/b#0", "work/w#0", null), back.tiles.map { it.app })
        assertEquals(Guest(0, "work/x#0"), back.tiles.last().guest)
        assertEquals(listOf("work/w#0"), back.dock)
        // Where 11 is a work profile they stay in it.
        val work = here("a/b#0", "work/w#11", widgets = setOf("work/x#11"), profiles = forTheHome(mapOf("0" to false, "11" to false)))
        assertEquals(home, copy.home(work))
    }

    @Test
    fun `a shortcut comes back where Android has it, and the others are counted apart from the apps`() {
        val site = pinKey("a", "site", 0)
        val person = pinKey("gone", "contact/7#home", 0)
        val action = pinKey("a", "new", 0)
        val atWork = pinKey("work", "mail", 11)
        val home = HomeLayout(dock = listOf("a/b#0", site))
            .add(Tile("1", app = person)).add(Tile("2", folder = Folder(listOf(site, action, "a/b#0")))).add(Tile("3", app = atWork)).add(Tile("4", app = action))
        val copy = read(written(Settings(home = home)))
        assertEquals("written as an app is", home, copy.settings.home)
        // On the phone it was made on Android has them all.
        val same = here("a/b#0", pins = setOf(site, person, action), profiles = setOf("0", "11"))
        assertEquals(home, copy.home(same))
        assertEquals(0 to 0, copy.missing(same) to copy.pinsLost(same))
        // On another one, with the app of two of them: one is an action of that app, that Android gives again. The site was
        // made by the app on the other phone, and the app of the contact isn't here at all.
        val other = here("a/b#0", pins = setOf(action), profiles = setOf("0", "11"))
        val back = copy.home(other)
        assertEquals("never the icon of its app in its place", listOf("a/b#0"), back.dock)
        assertEquals(listOf(action, "a/b#0"), back.tile("2")?.folder?.apps)
        assertEquals("the one of a profile that is closed waits", listOf(null, atWork, action), back.tiles.map { it.app })
        assertEquals("to install an app doesn't bring them back", 0, copy.missing(other))
        assertEquals(2, copy.pinsLost(other))
        assertEquals("without any of them", 3, copy.pinsLost(here("a/b#0", profiles = setOf("0", "11"))))
        // Another user of the phone: they are looked for in that profile, as the apps are.
        val moved = pinKey("a", "site", 10)
        val second = here("a/b#10", own = "10", pins = setOf(moved))
        assertEquals(listOf("a/b#10", moved), copy.home(second).dock)
        assertEquals(3, copy.pinsLost(second))
        // Before the apps are known nothing is lost.
        val early = here(widgets = emptySet(), profiles = setOf("0", "11"))
        assertEquals(home, copy.home(early))
        assertEquals(0, copy.pinsLost(early))
    }

    @Test
    fun `a copy with a measure and with shortcuts comes back with both`() {
        val site = pinKey("a", "site", 0)
        val person = pinKey("gone", "contact/7#home", 0)
        val action = pinKey("a", "new", 0)
        // Six columns and eight rows, and a dock of six with two of them in it. A folder with two of them, at the edge of a
        // page that four columns don't have; a page that a hand added; the Home opens on the second, and is locked.
        val home = HomeLayout(dock = listOf("a/b#0", site, "c/c#0", person, "e/f#0", action), shape = Shape(6, 8, 6))
            .put(Tile("1", app = "a/b#0"), 0, 0, 0).put(Tile("2", app = person), 0, 5, 7)
            .put(Tile("3", folder = Folder(listOf(site, "c/c#0", person))), 1, 5, 0).put(Tile("4", app = action), 1, 0, 7)
            .withPage().opening(1)
        val chosen = all.copy(home = home, locked = true)
        val copy = read(written(chosen))
        assertEquals(chosen, copy.settings)
        // On the phone it was made on Android has them all, and the Home is the one of the copy.
        val same = here("a/b#0", "c/c#0", "e/f#0", pins = setOf(site, person, action))
        assertEquals(home, copy.home(same))
        assertEquals(chosen, copy.over(all, same))
        assertEquals(0, copy.pinsLost(same))
        // On another one Android gives the action of an app again, and the other two are counted. They leave no hole in the
        // dock, the folder is the app that is left in it, in its place; and the measure, the page that a hand added, the
        // one that the Home opens and the lock are those of the copy. Nothing else has moved.
        val other = here("a/b#0", "c/c#0", "e/f#0", pins = setOf(action))
        val back = copy.home(other)
        assertEquals(2, copy.pinsLost(other))
        assertEquals(listOf("a/b#0", "c/c#0", "e/f#0", action), back.dock)
        assertEquals(listOf(Tile("1", app = "a/b#0"), Tile("3", app = "c/c#0", page = 1, col = 5), Tile("4", app = action, page = 1, row = 7)), back.tiles)
        assertEquals(listOf(Shape(6, 8, 6), setOf(2), 1, 3), listOf(back.shape, back.kept, back.first, back.pages))
        assertTrue(copy.over(all, other).locked)
        // Made in a smaller measure, which had put three of the dock on the pages: those two are lost, and no more. The dock
        // is not the one that the measure left, with a place free in it: what came out of it stays where it is, as what
        // a hand has moved does, also when the dock has six places again. All of it is on the grid.
        val small = read(written(all.copy(home = home.reshaped(Shape(3, 4, 3))))).home(other)
        assertEquals(back.apps.sorted(), small.apps.sorted())
        assertEquals(listOf(Shape(3, 4, 3), listOf("a/b#0", "c/c#0")), listOf(small.shape, small.dock))
        val again = small.reshaped(Shape(6, 8, 6))
        assertEquals(back.apps.sorted(), again.apps.sorted())
        assertEquals(small.dock, again.dock)
        assertTrue(small.tiles.all { it.col in 0..2 && it.row in 0..3 } && again.tiles.all { it.col in 0..5 && it.row in 0..7 })
        for (some in listOf(small, again)) assertEquals(some.tiles.size, some.tiles.map { Triple(it.page, it.col, it.row) }.toSet().size)
    }

    @Test
    fun `an app that isn't here leaves its place to the others`() {
        val home = read(written()).home(here("e/f#0"))
        assertEquals(listOf("2", "3"), home.tiles.map { it.id })
        assertEquals(listOf("e/f#0"), home.dock)
        // On a page full of them there is room again, and one that had nothing else is gone.
        val gone = (0 until 24).map { Tile("$it", app = "gone/g$it#0", col = it % 4, row = it / 4) }
        val last = Tile("last", app = "e/f#0", page = 1, col = 2, row = 3)
        assertEquals(HomeLayout(listOf(last.copy(page = 0))), read(written(Settings(home = HomeLayout(gone + last)))).home(here("e/f#0")))
        val here = gone[5].copy(app = "e/f#0")
        val roomy = read(written(Settings(home = HomeLayout(gone - gone[5] + here)))).home(here("e/f#0"))
        assertEquals(HomeLayout(listOf(here, Tile("new", app = "x/y#0"))), roomy.add(Tile("new", app = "x/y#0")))
    }

    @Test
    fun `the page it is put back from stays as it is, open or closed`() {
        val here = here("a/b#0", "e/f#0")
        for (first in listOf(true, false)) {
            val copy = read(written(all.copy(ready = first, welcome = !first)))
            assertEquals(all.copy(welcome = first), copy.over(Settings(ready = true, welcome = first), here))
        }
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
