package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.*
import io.github.sirionero.myglass.theme.GlassJson
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class FuzzFolders {
    private var n = 0
    private val gones = IntArray(4)
    private fun fresh() = "id${n++}"
    private val apps = (0 until 40).map { "p$it/.A#0" }

    private fun check(h: HomeLayout, what: String) {
        val cells = HashSet<Triple<Int, Int, Int>>()
        for (t in h.tiles) {
            assertTrue("$what: outside $t", t.col >= 0 && t.row >= 0 && t.w >= 1 && t.h >= 1 && t.col + t.w <= COLS && t.row + t.h <= ROWS && t.page >= 0)
            for (c in t.col until t.col + t.w) for (r in t.row until t.row + t.h) assertTrue("$what: two on $c,$r of page ${t.page}: ${h.tiles}", cells.add(Triple(t.page, c, r)))
            t.folder?.let { assertTrue("$what: folder with ${it.apps}", it.apps.size >= 2 && it.apps.distinct() == it.apps) }
            assertTrue("$what: nothing in $t", listOfNotNull(t.app, t.widget, t.guest, t.folder).size == 1)
            if (t.folder == null && t.app != null) assertTrue("$what: large app $t", t.w == 1 && t.h == 1)
        }
        assertTrue("$what: dock ${h.dock}", h.dock.size <= DOCK && h.dock.distinct() == h.dock)
        assertEquals("$what: dock folders", h.dock.filter { it.startsWith("folder:") }.map { it.removePrefix("folder:") }.toSet(), h.dockFolders.keys)
        h.dockFolders.values.forEach { assertTrue("$what: dock folder ${it.apps}", it.apps.size >= 2 && it.apps.distinct() == it.apps) }
        assertEquals("$what: docked", h.dock.size, h.docked.size)
        val ids = (h.tiles + h.docked).map { it.id }
        assertEquals("$what: ids twice $ids", ids.distinct(), ids)
        val pages = h.tiles.map { it.page }.distinct().sorted()
        assertEquals("$what: pages", pages.indices.toList(), pages)
    }

    private fun fewer(before: HomeLayout, h: HomeLayout) = before.apps.toMutableList().also { all -> h.apps.forEach { all.remove(it) } }

    private fun same(what: String, before: HomeLayout, h: HomeLayout) {
        assertEquals("$what: apps\nbefore ${before.tiles} ${before.docked}\nafter ${h.tiles} ${h.docked}", before.apps.toSet(), h.apps.toSet())
        val fewer = fewer(before, h)
        assertTrue("$what: $fewer gone", fewer.size in 0..2)
        gones[fewer.size]++
        // Fewer only where the dock had it already.
        fewer.forEach { assertTrue("$what: $it is not in the dock ${h.dock}", it in h.dock) }
    }

    private fun again(h: HomeLayout): HomeLayout {
        val text = GlassJson.encodeToString(Settings.serializer(), Settings(home = h, ready = true))
        val read = readSettings(text)
        assertTrue(read.whole)
        return read.settings.home
    }

    @Test
    fun nothingIsLost() {
        var into = 0; var moved = 0; var same = 0; var made = 0; var out = 0
        repeat(4000) { seed ->
            val r = Random(seed)
            var h = HomeLayout()
            repeat(r.nextInt(5, 30)) { h = h.add(Tile(id = fresh(), app = apps[r.nextInt(apps.size)]), r.nextInt(0, 3)) }
            repeat(r.nextInt(0, 5)) { h = h.toDock(apps[r.nextInt(apps.size)], r.nextInt(0, 4)) }
            // As it is saved: without the pages that [add] leaves empty before the one it was asked for.
            h = h.remove("nothing")
            check(h, "start $seed")
            repeat(60) { step ->
                val before = h
                val all = h.tiles + h.docked
                if (all.isEmpty()) return@repeat
                val folders = all.filter { it.folder != null }
                val what: String
                when (val k = r.nextInt(100)) {
                    in 0..64 -> {
                        // something is carried: from a page, from the dock, or out of a folder
                        val from: Origin
                        val tile: Tile
                        val f = folders.randomOrNull(r)
                        if (k < 20 && f != null) {
                            from = Origin.In(f.id)
                            val a = f.apps.random(r)
                            tile = Tile(id = "${f.id}/$a", app = a)
                        } else if (k < 35 && h.docked.isNotEmpty()) {
                            from = Origin.Dock
                            tile = h.docked.random(r)
                        } else {
                            if (h.tiles.isEmpty()) return@repeat
                            from = Origin.Page
                            tile = h.tiles.random(r)
                        }
                        val to = when (r.nextInt(3)) {
                            0 -> Landing.On(Spot(r.nextInt(0, h.pages + 1), r.nextInt(-1, COLS + 1), r.nextInt(-1, ROWS + 1)))
                            1 -> Landing.InDock(r.nextInt(-1, 6))
                            else -> Landing.Into(all.random(r).id)
                        }
                        what = "seed $seed step $step: $tile from $from to $to"
                        h = h.landed(tile, from, to, fresh())
                        if (h === before) same++ else if (to is Landing.Into) into++ else moved++
                        if (from is Origin.In) out++
                        assertEquals("$what: apps\nbefore ${before.tiles} ${before.docked}\nafter ${h.tiles} ${h.docked}", before.apps.toSet(), h.apps.toSet())
                        // Only what was the same app twice can be fewer: in the dock, or in the folder it goes into.
                        val fewer = fewer(before, h)
                        assertTrue("$what: $fewer gone", fewer.size in 0..2)
                        fewer.forEach { assertTrue("$what: $it is not in the dock ${h.dock}", it in h.dock || to is Landing.Into) }
                        gones[fewer.size]++
                    }
                    in 65..70 -> {
                        val f = folders.randomOrNull(r) ?: return@repeat
                        what = "seed $seed step $step: split $f"
                        h = h.split(f.id, r.nextInt(0, h.pages), ::fresh)
                        same(what, before, h)
                    }
                    in 71..78 -> {
                        val f = folders.randomOrNull(r) ?: return@repeat
                        val a = f.apps.random(r)
                        what = "seed $seed step $step: takenOut $a of $f"
                        h = h.takenOut(f.id, a, r.nextInt(0, h.pages), fresh())
                        same(what, before, h)
                    }
                    in 79..84 -> {
                        val f = h.tiles.filter { it.folder != null }.randomOrNull(r) ?: return@repeat
                        what = "seed $seed step $step: grown $f"
                        h = h.grown(f.id, !f.large)
                        assertEquals(what, !f.large, h.tile(f.id)!!.large)
                        same(what, before, h)
                    }
                    in 85..89 -> {
                        val f = folders.randomOrNull(r) ?: return@repeat
                        what = "seed $seed step $step: arranged $f"
                        h = h.arranged(f.id, f.apps.random(r), r.nextInt(-1, f.apps.size + 1)).named(f.id, "  n${r.nextInt()} ").kind(f.id, FolderKind.entries.random(r))
                        same(what, before, h)
                    }
                    in 90..93 -> {
                        val a = h.apps.random(r)
                        what = "seed $seed step $step: without $a"
                        h = h.without { it == a }
                        assertEquals(what, before.apps.toSet() - a, h.apps.toSet())
                    }
                    in 94..96 -> {
                        val a = h.apps.random(r)
                        val b = apps.random(r)
                        what = "seed $seed step $step: keyed $a $b"
                        h = h.keyed { if (it == a) b else it }
                        assertEquals(what, before.apps.map { if (it == a) b else it }.toSet(), h.apps.toSet())
                    }
                    else -> {
                        val t = all.random(r)
                        what = "seed $seed step $step: gone $t"
                        h = if (h.docked.any { it.id == t.id }) h.fromDock(t.entry) else h.remove(t.id)
                    }
                }
                check(h, what)
                if (step % 7 == 0) assertEquals("$what: read again", h, again(h))
            }
            made += h.tiles.count { it.folder != null } + h.dockFolders.size
        }
        println("gone ${gones.toList()} into $into moved $moved same $same out $out folders at the end $made")
    }
}
