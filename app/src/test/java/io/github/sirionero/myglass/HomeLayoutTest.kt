package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.follow
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Place
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.place
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** The measure of the Home when nobody has chosen another. */
private val COLS = Shape().cols
private val ROWS = Shape().rows

class HomeLayoutTest {
    private fun app(id: String) = Tile(id = id, app = "app.$id/.Main#0")
    private fun widget(id: String, w: Int, h: Int) = Tile(id = id, widget = WidgetSpec(w = w, h = h), w = w, h = h)

    private fun check(layout: HomeLayout) {
        for (tile in layout.tiles) {
            assertTrue("$tile is off the page", tile.col >= 0 && tile.row >= 0 && tile.col + tile.w <= COLS && tile.row + tile.h <= ROWS)
            assertTrue("$tile overlaps", layout.tiles.none { it.id != tile.id && it.covers(tile.page, tile.col, tile.row, tile.w, tile.h) })
        }
        assertEquals(layout.tiles.size, layout.tiles.map { it.id }.toSet().size)
        assertEquals("no empty page in between", layout.tiles.map { it.page }.toSet().size.coerceAtLeast(1), layout.pages)
    }

    @Test
    fun `a full page goes on to the next one`() {
        var layout = HomeLayout()
        repeat(COLS * ROWS + 1) { layout = layout.add(app("a$it")) }
        check(layout)
        assertEquals(2, layout.pages)
    }

    @Test
    fun `what is under a dropped widget moves to the closest cells`() {
        var layout = HomeLayout()
        repeat(4) { layout = layout.add(app("a$it")) }
        layout = layout.put(widget("w", 4, 2), 0, 0, 0)
        check(layout)
        assertEquals(setOf(2), layout.tiles.filter { it.app != null }.map { it.row }.toSet())
    }

    @Test
    fun `two apps swap`() {
        var layout = HomeLayout()
        repeat(COLS * ROWS) { layout = layout.add(app("a$it")) }
        layout = layout.move("a0", 0, 3, 5)
        check(layout)
        val byId = layout.tiles.associateBy { it.id }
        assertEquals(3 to 5, byId.getValue("a0").let { it.col to it.row })
        assertEquals(0 to 0, byId.getValue("a23").let { it.col to it.row })
    }

    @Test
    fun `an edited widget has the cells it had, whatever its file says, and nothing around it moves`() {
        val three = Shape(cols = 3)
        // Larger in its file than on the page it was added to, which has a column more now, with two apps in it.
        val narrow = HomeLayout(shape = three).add(widget("w", 4, 2)).reshaped(Shape()).put(app("a"), 0, 3, 0).put(app("b"), 0, 3, 1)
        assertEquals(Place(0, 0, 0, 3, 2), narrow.tile("w")?.place)
        // Smaller in its file: saved from the editor while a page had a column less, and then as wide again as it was.
        val less = HomeLayout().add(widget("w", 4, 2)).add(app("a")).reshaped(three)
        val wide = less.replace("w", checkNotNull(less.tile("w")?.toEdit)).reshaped(Shape())
        assertEquals(Place(0, 0, 0, 4, 2) to 3, wide.tile("w")?.let { it.place to it.widget?.w })
        for (home in listOf(narrow, wide)) {
            val old = checkNotNull(home.tile("w"))
            val edited = checkNotNull(old.toEdit)
            assertEquals("its editor opens it as large as it is there", old.w to old.h, edited.w to edited.h)
            for (spec in listOf(edited, checkNotNull(old.widget), WidgetSpec(w = 1, h = 6))) {
                val saved = spec.copy(parts = listOf(Part(PartKind.Text, text = "{time}")))
                val now = home.replace("w", saved)
                check(now)
                assertEquals(home.tiles.map { it.id to it.place }, now.tiles.map { it.id to it.place })
                assertEquals(old.copy(widget = saved.copy(w = old.w, h = old.h)), now.tile("w"))
            }
        }
        assertNull("only a widget of myGlass has an editor", app("a").toEdit)
    }

    /** From the menu of a widget on this ground its pane was put or taken away, then it was saved from the editor like that: what is left of the first choice. */
    private fun edited(ground: Ground, panel: Panel, now: Base): Panel {
        val was = WidgetSpec(base = Base(ground = ground), parts = listOf(Part(PartKind.Text, text = "{time}")))
        val home = HomeLayout().add(Tile(id = "w", widget = was, w = 2, h = 2)).panelled("w", panel)
        return home.replace("w", was.copy(base = now)).tiles.single().panel
    }

    @Test
    fun `a ground chosen in the editor counts more than what the menu was told before`() {
        // Its glass taken away, then glass chosen again; a pane put under it, then no ground at all; and the other ones.
        for (was in Ground.entries) for (now in Ground.entries) for (panel in Panel.entries) {
            assertEquals("$panel, from $was to $now", if (was == now) panel else Panel.Auto, edited(was, panel, Base(ground = now)))
        }
    }

    @Test
    fun `glass that the menu took away comes back when the editor sees to it, and not when only what is on it changes`() {
        val glass = Base(ground = Ground.Glass)
        for (touched in listOf(glass.copy(clear = 0.4f), glass.copy(colour = "accent"), glass.copy(radius = 12f), glass.copy(relief = 0f))) {
            assertEquals("$touched", Panel.Auto, edited(Ground.Glass, Panel.Off, touched))
        }
        val was = WidgetSpec(parts = listOf(Part(PartKind.Text, text = "{time}")))
        val home = HomeLayout().add(Tile(id = "w", widget = was, w = 2, h = 2)).panelled("w", Panel.Off)
        assertEquals(Panel.Off, home.replace("w", was.with(0, was.parts[0].copy(weight = 300))).tiles.single().panel)
        // The corners of a pane that the menu put under a widget are those of that pane: it stays.
        assertEquals(Panel.On, edited(Ground.Auto, Panel.On, Base(ground = Ground.Auto, radius = 12f)))
        assertEquals(Panel.Off, edited(Ground.Auto, Panel.Off, Base(ground = Ground.Auto, radius = 12f)))
    }

    @Test
    fun `a page left empty closes`() {
        val layout = HomeLayout().add(app("a")).put(app("b"), 1, 0, 0).put(app("c"), 2, 0, 0)
        assertEquals(3, layout.pages)
        val less = layout.remove("b")
        check(less)
        assertEquals(2, less.pages)
    }

    @Test
    fun `the dock holds four`() {
        var layout = HomeLayout()
        listOf("a", "b", "c", "d", "e").forEach { layout = layout.toDock(it, 9) }
        assertEquals(listOf("a", "b", "c", "d"), layout.dock)
        assertEquals(listOf("d", "a", "b", "c"), layout.toDock("d", 0).dock)
    }

    @Test
    fun `an app that changes its icon stays where it is`() {
        val old = "org.a/org.a.IconClassic#0"
        val new = "org.a/org.a.IconBlack#0"
        val parts = listOf(Part(PartKind.App, app = old, tap = "app:$old"), Part(PartKind.Text, tap = "alarms"), Part(PartKind.Text, tap = "url:app:$old"))
        val layout = HomeLayout(dock = listOf("org.b/.Main#0", old)).put(Tile(id = "a", app = old), 0, 2, 3)
            .put(Tile(id = "w", widget = WidgetSpec(parts = parts), w = 2, h = 2), 0, 0, 0)
        val there = listOf(new, "org.b/.Main#0", "org.ab/.Main#0")
        val now = layout.following(there)
        check(now)
        assertEquals(layout.tiles.first { it.id == "a" }.copy(app = new), now.tiles.first { it.id == "a" })
        assertEquals(listOf("org.b/.Main#0", new), now.dock)
        val widget = now.tiles.first { it.id == "w" }.widget!!
        assertEquals(new to "app:$new", widget.parts[0].app to widget.parts[0].tap)
        assertEquals(parts.drop(1), widget.parts.drop(1))
        assertEquals("nothing left to follow", now, now.following(there))
        assertEquals("and back", layout, now.following(there - new + old))
    }

    @Test
    fun `an app with more than one icon keeps them apart`() {
        val phone = "org.a/org.a.Phone#0"
        val contacts = "org.a/org.a.Contacts#0"
        val both = listOf(phone, contacts)
        assertEquals(both, follow(both, both).values.toList())
        // One of the two changes: it goes to the new one and not to the other, which has its own place.
        assertEquals("org.a/org.a.PhoneNew#0", follow(both, listOf(contacts, "org.a/org.a.PhoneNew#0"))[phone])
        assertEquals("org.a/org.a.PhoneNew#0", follow(listOf(phone), listOf(contacts, "org.a/org.a.PhoneNew#0"))[phone])
        // Both change: one each.
        val changed = follow(both, listOf("org.a/org.a.ui.One#0", "org.a/org.a.ui.Two#0"))
        assertEquals(2, changed.values.toSet().size)
        // Only one is left: the dock doesn't show it twice.
        assertEquals(listOf(contacts), HomeLayout(dock = both).following(listOf(contacts)).dock)
    }

    @Test
    fun `an app is followed only within its package and its profile`() {
        val key = "org.a/.Main#0"
        for (other in listOf("org.a/.Other#10", "org.ab/.Main#0", "org/.a#0")) assertEquals(emptyMap<String, String>(), follow(listOf(key), listOf(other)))
        // Uninstalled: it leaves its place, and what it had around stays.
        val layout = HomeLayout(dock = listOf(key)).add(Tile(id = "a", app = key)).add(app("b"))
        val there = setOf("app.b/.Main#0")
        assertEquals(layout, layout.following(there))
        val less = layout.following(there).without { it !in there }
        assertEquals(listOf("b"), less.tiles.map { it.id })
        assertEquals(layout.tiles.last(), less.tiles.last())
        assertEquals(emptyList<String>(), less.dock)
    }

    @Test
    fun `whatever is dropped wherever, no two tiles share a cell`() {
        val random = Random(7)
        var layout = HomeLayout()
        repeat(12) { layout = layout.add(app("a$it")) }
        repeat(4) { layout = layout.add(widget("w$it", 1 + random.nextInt(4), 1 + random.nextInt(3))) }
        repeat(2000) {
            val tile = layout.tiles.random(random)
            layout = layout.move(tile.id, random.nextInt(layout.pages + 1), random.nextInt(-2, 7), random.nextInt(-2, 9))
            check(layout)
            assertEquals(16, layout.tiles.size)
        }
    }
}
