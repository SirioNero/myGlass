package io.github.sirionero.myglass

import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.place
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.Measure
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.Renewed
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.keptOf
import io.github.sirionero.myglass.widget.renewed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StockTest {
    private fun widget(file: File) = GlassJson.decodeFromString<WidgetSpec>(file.readText())
    private val now = File("src/main/assets/widgets").listFiles().orEmpty().filter { it.extension == "json" }.associate { it.name to widget(it) }
    private val before = File("src/main/assets/widgets/before").listFiles().orEmpty().associate { it.name to widget(it) }
    private val stock = before.map { (name, was) -> Renewed(was, now.getValue(keptOf(name))) }

    /** Each file of now, with every age of it that is kept, as a Home may have it. */
    private fun ages(file: String) = before.filterKeys { keptOf(it) == file }.values + now.getValue(file)

    /** The widgets of before as a Home has them, in the language that they were put there in. */
    private val old = before.values.flatMap { listOf(it.spoken("it"), it.spoken("en")) }

    /**
     * The Home that each version of a Release left, used as a person would (see the release Preview, `published`), if it has
     * widgets of before. The one of a version that came out with those of now has nothing to renew: that it stays as it is,
     * the test of all that a published version saved sees.
     */
    private val homes = published().filterKeys { it.endsWith("-home") }.mapValues { (_, saved) -> readSettings(saved).settings.home }
        .filterValues { home -> home.tiles.any { it.widget in old } }.also { assertTrue("only ${it.keys}", it.keys.containsAll(listOf("0.3.0-home", "0.4.0-home"))) }

    private fun onEveryHome(how: (HomeLayout) -> Unit) = homes.forEach { (version, home) ->
        try {
            how(home)
        } catch (e: Throwable) {
            throw AssertionError("On the Home of $version: ${e.message}", e)
        }
    }

    private fun HomeLayout.named(name: String) = tiles.first { it.widget?.name?.get("it") == name }

    @Test
    fun `each widget kept as it was published still has a file of its name, and is another by now`() {
        assertTrue(before.size >= 8)
        for ((name, was) in before) {
            assertTrue(name, keptOf(name) in now.keys)
            assertNotEquals(name, was, now.getValue(keptOf(name)))
        }
        // Of one that changed again after a Release, the age in between has the name of the file and then that of the version.
        assertEquals("5-month.json", keptOf("5-month.json"))
        assertEquals("5-month.json", keptOf("5-month.0.7.0.json"))
    }

    @Test
    fun `a ready-made widget has glass only where it is needed, but for the one that is a button`() {
        for ((name, was) in before) {
            // The torch is a button, and has always had its glass.
            if (keptOf(name) == "9-torch.json") {
                assertEquals(name, Ground.Glass, was.base.ground)
                continue
            }
            // Those of the first age had glass everywhere; one of a later age, only where it is needed already.
            assertEquals(name, if (name == keptOf(name)) Ground.Glass else Ground.Auto, was.base.ground)
            assertEquals(name, Ground.Auto, now.getValue(keptOf(name)).base.ground)
        }
        assertEquals(listOf("9-torch.json"), now.keys.filter { now.getValue(it).base.ground != Ground.Auto })
        assertEquals(Ground.Glass, now.getValue("9-torch.json").base.ground)
    }

    @Test
    fun `a Home made with the published version gets the widgets of now where it never changed them`() = onEveryHome { home ->
        val after = home.renewed(stock)
        for ((name, file) in listOf("Orologio grande" to "1-clock.json", "Batteria" to "2-battery.json", "Oggi" to "3-date.json")) {
            val was = home.named(name)
            // As the first Home of that version put it there, in whatever language: as it was then, or already as it is.
            assertTrue(name, ages(file).any { was.widget == it.spoken("it") || was.widget == it.spoken("en") })
            val tile = after.named(name)
            assertEquals(name, now.getValue(file).spoken("it"), tile.widget)
            assertEquals(name, was.copy(widget = tile.widget), tile)
        }
        // Everything else is as it was: the apps, the widget of another app, and the one made by hand.
        val stockNames = setOf("Orologio grande", "Batteria", "Oggi")
        assertEquals(home.tiles.filter { it.widget?.name?.get("it") !in stockNames }, after.tiles.filter { it.widget?.name?.get("it") !in stockNames })
        assertEquals(home.named("Fatto a mano"), after.named("Fatto a mano"))
        assertEquals(home.dock, after.dock)
        assertEquals(home.tiles.map { it.id }, after.tiles.map { it.id })
        // Once is enough.
        assertSame(after, after.renewed(stock))
    }

    /** The ready-made widgets that saved.sh puts on the Home of a version say in their id which file each comes from. */
    @Test
    fun `after the update there is all that a published version saved, but for the ready-made widgets that nobody had changed`() {
        var readyMade = 0
        for ((version, saved) in published()) {
            val was = readSettings(saved).settings
            val after = was.copy(home = was.home.renewed(stock))
            for (tile in was.home.tiles) {
                val file = tile.id.substringAfter("ready-made-", "").ifEmpty { continue }
                assertEquals("$version $file", now.getValue("$file.json").spoken("it"), after.home.tile(tile.id)?.widget)
                readyMade++
            }
            // With those as they were, it is all as it was.
            val back = after.home.tiles.zip(was.home.tiles) { tile, then -> if (then.widget in old) tile.copy(widget = then.widget) else tile }
            assertEquals(version, was, after.copy(home = after.home.copy(tiles = back)))
            // And what this version writes of it, it reads.
            val again = readSettings(GlassJson.encodeToString(Settings.serializer(), after))
            assertTrue(version, again.whole)
            assertEquals(version, after, again.settings)
        }
        assertTrue("$readyMade", readyMade >= 9)
    }

    /** Oggi and Mese of 0.7.0 began lower than what plays and the events, on the same row: they begin on their line now. */
    @Test
    fun `a Home that the version before saved gets the day and the month of now`() {
        val saved = readSettings(published().getValue("0.7.0")).settings.home
        val after = saved.renewed(stock)
        for (file in listOf("3-date", "5-month")) {
            val was = saved.tile("ready-made-$file")?.widget
            assertEquals(file, before.getValue("$file.0.7.0.json").spoken("it"), was)
            assertEquals(file, now.getValue("$file.json").spoken("it"), after.tile("ready-made-$file")?.widget)
            // A part that lays itself out, as the events, in all of the widget: on their lines (DayLayoutTest).
            val part = now.getValue("$file.json").parts.single()
            assertEquals(file, PartKind.Date, part.kind)
            assertEquals(file, listOf(0f, 0f, 1f, 1f), listOf(part.x, part.y, part.w, part.h))
        }
        // And so does the Home that it made at its first start, in the Preview; with its Oggi changed by a hair it is somebody's own.
        val first = readSettings(published().getValue("0.7.0-home")).settings.home
        assertEquals(now.getValue("3-date.json").spoken("it"), first.renewed(stock).named("Oggi").widget)
        val today = first.named("Oggi")
        val mine = first.replace(today.id, checkNotNull(today.widget).let { it.with(1, it.parts[1].copy(h = 0.55f)) })
        assertSame(mine, mine.renewed(stock))
    }

    /**
     * Oggi and Mese of 0.8.0 were words in boxes, unread in one cell: who has them as they were gets those that lay themselves out,
     * where they were and as large, and so the torch that is as round as the panes beside it. Those that somebody changed stay.
     */
    @Test
    fun `a Home of the version before gets the day, the month and the torch of now, and keeps those it changed`() {
        assertEquals(Measure.Day, now.getValue("3-date.json").parts.single().measure)
        assertEquals(Measure.Month, now.getValue("5-month.json").parts.single().measure)
        for (language in listOf("it", "en")) {
            val was = HomeLayout(
                tiles = listOf(
                    Tile("oggi", widget = before.getValue("3-date.0.8.0.json").spoken(language), col = 0, row = 0, w = 2, h = 2),
                    Tile("mese", widget = before.getValue("5-month.0.8.0.json").spoken(language).copy(w = 4, h = 1), page = 1, col = 0, row = 3, w = 4, h = 1),
                    Tile("torcia", widget = before.getValue("9-torch.json").spoken(language), col = 2, row = 0, w = 1, h = 1, panel = Panel.Off),
                ),
            )
            val after = was.renewed(stock)
            assertEquals(language, now.getValue("3-date.json").spoken(language), after.tile("oggi")?.widget)
            assertEquals(language, now.getValue("5-month.json").spoken(language).copy(w = 4, h = 1), after.tile("mese")?.widget)
            assertEquals(language, now.getValue("9-torch.json").spoken(language), after.tile("torcia")?.widget)
            // Nothing moves, and nothing that was chosen for them changes.
            assertEquals(language, was.tiles.map { it.copy(widget = null) }, after.tiles.map { it.copy(widget = null) })
            assertSame(after, after.renewed(stock))
        }
        // One whose day somebody moved by a hair, or whose torch has another curve, is somebody's own.
        val today = before.getValue("3-date.0.8.0.json").spoken("it")
        val torch = before.getValue("9-torch.json").spoken("it")
        for (mine in listOf(today.with(1, today.parts[1].copy(y = 0.14f)), torch.copy(base = torch.base.copy(radius = 12f)))) {
            val home = HomeLayout(tiles = listOf(Tile("mine", widget = mine, w = mine.w, h = mine.h)))
            assertSame(home, home.renewed(stock))
        }
    }

    @Test
    fun `a copy that somebody changed is never touched`() = onEveryHome { home ->
        val clock = home.named("Orologio grande")
        val spec = clock.widget!!
        for (changed in listOf(
            spec.copy(parts = spec.parts.mapIndexed { at, part -> if (at == 0) part.copy(x = part.x + 0.01f) else part }),
            spec.copy(base = spec.base.copy(radius = 12f)),
            spec.copy(name = mapOf("it" to "Il mio")),
            spec.copy(parts = spec.parts.drop(1)),
        )) {
            val mine = HomeLayout(tiles = listOf(clock.copy(widget = changed)))
            assertSame(mine, mine.renewed(stock))
        }
        val made = HomeLayout(tiles = listOf(home.named("Fatto a mano")))
        assertSame(made, made.renewed(stock))
        val none = HomeLayout(tiles = listOf(Tile(id = "an-app", app = "a/b#0")))
        assertSame(none, none.renewed(stock))
    }

    @Test
    fun `where it is, the cells it takes and what was chosen for its pane stay`() {
        val old = Tile(id = "clock", widget = before.getValue("1-clock.json").spoken("en"), page = 2, col = 1, row = 3, w = 3, h = 2, panel = Panel.Off)
        val after = HomeLayout(tiles = listOf(old)).renewed(stock).tiles.single()
        assertEquals(old.copy(widget = now.getValue("1-clock.json").spoken("en")), after)
        assertEquals(Panel.Off, after.panel)
    }

    @Test
    fun `one that only got another size is still that one, and keeps the size`() = onEveryHome { home ->
        val clock = home.named("Orologio grande")
        val small = checkNotNull(home.stretched(clock.id, clock.place.copy(w = clock.w - 1, h = 1)))
        val after = small.renewed(stock).named("Orologio grande")
        assertEquals(clock.place.copy(w = clock.w - 1, h = 1), after.place)
        assertEquals(now.getValue("1-clock.json").spoken("it").copy(w = clock.w - 1, h = 1), after.widget)
        // One that was changed too is somebody's own, whatever its size.
        val changed = small.replace(clock.id, checkNotNull(small.named("Orologio grande").widget).copy(base = clock.widget!!.base.copy(radius = 12f)))
        assertEquals(12f, changed.renewed(stock).named("Orologio grande").widget!!.base.radius, 0f)
    }

    @Test
    fun `one tile alone can be asked for, as its menu does`() = onEveryHome { home ->
        val after = home.renewed(stock, only = home.named("Oggi").id)
        assertEquals(home.named("Orologio grande"), after.named("Orologio grande"))
        assertNotEquals(home.named("Oggi"), after.named("Oggi"))
        assertSame(home, home.renewed(stock, only = "nobody"))
        assertSame(home, home.renewed(stock, only = home.named("Fatto a mano").id))
    }

    @Test
    fun `a copy is known in the language it was made in, and its fixed texts stay in that`() {
        val was = WidgetSpec(
            name = mapOf("en" to "Days"),
            parts = listOf(io.github.sirionero.myglass.widget.Part(io.github.sirionero.myglass.widget.PartKind.Text, text = "days to go")),
            texts = mapOf("it" to mapOf("days to go" to "giorni ancora")),
        )
        val one = Renewed(was, was.copy(w = 3))
        assertEquals("giorni ancora", one.instead(was.spoken("it"))!!.parts.single().text)
        assertEquals("days to go", one.instead(was.spoken("fr"))!!.parts.single().text)
        assertEquals(3, one.instead(was.spoken("it"))!!.w)
        // The file itself, with its texts in every language, is not what a Home has.
        assertNull(one.instead(was))
    }
}
