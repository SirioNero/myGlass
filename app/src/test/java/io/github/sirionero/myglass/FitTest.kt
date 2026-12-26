package io.github.sirionero.myglass

import io.github.sirionero.myglass.guest.Cells
import io.github.sirionero.myglass.guest.Wants
import io.github.sirionero.myglass.home.Fit
import io.github.sirionero.myglass.home.ICON_SIZES
import io.github.sirionero.myglass.home.LARGEST_ICON
import io.github.sirionero.myglass.home.Largest
import io.github.sirionero.myglass.home.Lettering
import io.github.sirionero.myglass.home.NAMES_GROW
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.fit
import io.github.sirionero.myglass.home.largest
import io.github.sirionero.myglass.home.nameScale
import io.github.sirionero.myglass.home.roughly
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

/** How large the cells, the icons and the dock of the Home are, for a measure of it and a screen. */
class FitTest {
    /** Screens in dp: wide, high, the status bar and the bar of Android under the Home. */
    private val phone = listOf(412f, 915f, 28f, 24f)
    private val screens = listOf(phone, listOf(393f, 851f, 24f, 48f), listOf(360f, 800f, 24f, 16f), listOf(600f, 960f, 24f, 0f), listOf(360f, 640f, 24f, 48f))

    /** A name of the usual size, with the letters as large as Android has them at first. */
    private val name = 15f
    private val all = Shape.COLS.flatMap { cols -> Shape.ROWS.flatMap { rows -> Shape.DOCK.map { dock -> Shape(cols, rows, dock) } } }

    private fun on(screen: List<Float> = phone, shape: Shape = Shape(), size: Float = 1f, name: Float = this.name, dockNames: Boolean = false) =
        fit(screen[0], screen[1], screen[2], screen[3], shape, size, name, dockNames)

    private fun most(shape: Shape, screen: List<Float> = phone, name: Float = this.name, dockNames: Boolean = false) =
        largest(screen[0], screen[1], screen[2], screen[3], shape, name, dockNames)

    /** As the Home is, and its drawing, when this size is saved: no larger than it can be there. */
    private fun seen(shape: Shape, size: Float, screen: List<Float> = phone, name: Float = this.name, dockNames: Boolean = false) =
        on(screen, shape, minOf(size, most(shape, screen, name, dockNames).size), name, dockNames)

    @Test
    fun `the names grow with the letters of the phone, but not until they are all cut`() {
        for (phone in listOf(0.85f, 1f, 1.15f, 1.3f)) assertEquals("as large as the phone has its letters", phone, nameScale(phone), 0f)
        for (phone in listOf(1.5f, 1.8f, 2f)) assertEquals(NAMES_GROW, nameScale(phone), 0f)
        // What is chosen for them counts all the same there, or three choices would be one.
        for (phone in listOf(1f, 1.3f, 2f)) {
            val (small, usual, large) = Lettering.entries.map { nameScale(phone, it.times) }
            assertTrue("$phone: $small, $usual, $large", small < usual * 0.9f && large > usual * 1.1f)
        }
    }

    @Test
    fun `without a choice everything is where it always was`() {
        for (screen in screens.dropLast(1)) for (names in listOf(name, 0f)) {
            val (width, height, statusBar, navigation) = screen
            // As the Home worked it out before it had a measure to choose.
            val dockTop = height - maxOf(navigation - 6f, 12f) - 92f
            val searchTop = dockTop - 46f
            val top = statusBar + 10f
            val cellW = (width - 18f * 2) / 4
            val cellH = (searchTop - 6f - top) / 6
            val icon = minOf(cellW * 0.68f, cellH * 0.66f, 66f)
            assertEquals("$screen", Fit(top, cellW, cellH, icon, searchTop, dockTop, 92f, cellW), on(screen, name = names))
            assertEquals("$screen: nothing is in the way of that", on(screen, name = names), seen(Shape(), 1f, screen, names))
        }
        // On a screen so low the name under an icon had no room for all of itself: there the icon leaves it some.
        val low = on(screens.last())
        assertTrue("${low.icon}", low.icon < minOf(low.cellW * 0.68f, low.cellH * 0.66f) && low.icon > 40f)
        assertEquals(low.cellH, 7f + low.icon + 6f + name, 0.01f)
        val here = seen(Shape(), 1f, screens.last())
        assertEquals("the choice ends before that there, and nothing is seen of it", low.icon, here.icon, 0.01f)
        assertEquals(low.copy(icon = here.icon), here)
    }

    @Test
    fun `the icons are from seven to thirteen tenths of that`() {
        val usual = on().icon
        assertEquals(usual * 0.7f, on(size = 0.7f).icon, 0.01f)
        assertEquals(usual * 0.85f, on(size = 0.85f).icon, 0.01f)
        assertEquals(usual * 1.3f, on(size = 1.3f).icon, 0.01f)
        assertEquals("and no more than that", on(size = 1.3f), on(size = 5f))
        assertEquals(on(size = 0.7f), on(size = 0f))
        assertEquals(0.7f..1.3f, ICON_SIZES)
        // The dock is as high as larger icons need, and the pages have that much less.
        assertEquals(92f, on(size = 0.7f).dockH, 0.01f)
        assertEquals(usual * 1.3f + 26f, on(size = 1.3f).dockH, 0.01f)
        assertEquals(on().dockTop - (on(size = 1.3f).dockH - 92f), on(size = 1.3f).dockTop, 0.01f)
    }

    @Test
    fun `never so large that two of them touch, or that one is over a name`() {
        var limited = 0
        for (screen in screens) for (shape in all) for (size in listOf(0.7f, 1f, 1.3f)) for (letters in Lettering.entries) for (names in 0..2) {
            val name = if (names == 0) 0f else this.name * letters.times
            val fit = on(screen, shape, size, name, dockNames = names == 2)
            val what = "$screen $shape $size $name ${names == 2}: $fit"
            assertEquals(what, screen[0] - 36f, fit.cellW * shape.cols, 0.01f)
            assertEquals(what, fit.searchTop - 6f - fit.top, fit.cellH * shape.rows, 0.01f)
            assertTrue(what, fit.dockW * shape.dock <= fit.cellW * shape.cols + 0.01f && fit.dockW <= fit.cellW)
            assertTrue(what, fit.icon >= 1f && fit.icon <= fit.cellW - 8f + 0.01f && fit.icon <= fit.dockW - 8f + 0.01f)
            assertTrue("$what: no more than was asked for", fit.icon <= minOf(fit.cellW * 0.68f, fit.cellH * 0.66f, 66f) * size + 0.01f)
            // A name under an icon is whole, down to the smallest icon there can be for it.
            if (name == 0f) assertTrue(what, fit.icon <= fit.cellH - 8f + 0.01f) else assertTrue(what, 7f + fit.icon + 6f + name <= fit.cellH + 0.01f || fit.icon <= 28.01f)
            // And the dock has room for its icons, with their names if they have them.
            assertTrue(what, fit.dockH >= 92f && fit.icon + (if (names == 2) 6f + name + 14f else 26f) <= fit.dockH + 0.01f)
            assertEquals(what, screen[1] - maxOf(screen[3] - 6f, 12f), fit.dockTop + fit.dockH, 0.01f)
            if (fit.icon < minOf(fit.cellW * 0.68f, fit.cellH * 0.66f, 66f) * size - 0.01f) limited++
        }
        assertTrue("$limited", limited > 100)
    }

    @Test
    fun `a dock with more places than a page has columns has narrower places, and never wider ones`() {
        val six = on(shape = Shape(4, 6, 6))
        assertEquals((412f - 36f) / 6, six.dockW, 0.01f)
        assertEquals("every icon is as large as those of the dock can be", six.dockW - 8f, six.icon, 0.01f)
        val three = on(shape = Shape(6, 8, 3))
        assertEquals(three.cellW, three.dockW, 0.01f)
        assertEquals(on(shape = Shape(6, 8, 6)), three)
    }

    @Test
    fun `the size of the icons is chosen up to where it still changes them`() {
        // As it always was, and wherever nothing is in the way: all of it.
        assertEquals(Largest(1.3f, false), most(Shape()))
        assertEquals(Largest(1.3f, false), most(Shape(3, 4, 3)))
        // More places in the dock than columns on a page: its places are narrower, and every icon is as large as those.
        assertEquals(Largest(0.86f, true), most(Shape(4, 6, 6)))
        assertEquals(Largest(1.06f, true), most(Shape(4, 6, 5)))
        assertEquals(Largest(0.83f, true), most(Shape(3, 4, 6)))
        assertEquals(on(shape = Shape(4, 6, 6), size = 1.3f).icon, on(shape = Shape(4, 6, 6), size = 0.86f).icon, 0.001f)
        assertTrue(on(shape = Shape(4, 6, 6), size = 0.85f).icon < on(shape = Shape(4, 6, 6), size = 0.86f).icon)
        // Many columns: two icons would touch on the page itself, a little before the end.
        assertEquals(Largest(1.29f, false), most(Shape(6, 8, 6)))
        // Whatever the screen, the measure and the names: nothing is larger beyond it, and a step before it something is smaller.
        var dock = 0
        var grid = 0
        var one = 0
        val sizes = (70..130).map { it / 100f }
        for (screen in screens) for (shape in all) for (letters in Lettering.entries) for (names in 0..2) {
            val name = if (names == 0) 0f else this.name * letters.times
            val found = most(shape, screen, name, names == 2)
            val what = "$screen $shape $name ${names == 2}: $found"
            val icons = sizes.associateWith { on(screen, shape, it, name, names == 2).icon }
            assertTrue(what, found.size in sizes)
            // A finger stops at the size that myGlass would choose from a hundredth further: where they could be so much larger, it ends there.
            assertTrue(what, found.size != 1.01f)
            val end = if (found.size == 1f && icons.getValue(1.01f) > icons.getValue(1f) + 0.01f) 1.01f.also { one++ } else found.size
            assertEquals(what, icons.values.max(), icons.getValue(end), 0.01f)
            for (size in sizes) if (size < end) assertTrue("$what at $size", icons.getValue(size) < icons.getValue(end) - 0.01f)
            // And up to there each step makes them larger.
            for ((size, next) in sizes.zipWithNext()) if (next <= end) assertTrue("$what at $next", icons.getValue(next) > icons.getValue(size))
            val fit = on(screen, shape, end, name, names == 2)
            assertEquals(what, found.dock, shape.dock > shape.cols && fit.icon > fit.dockW - 8.02f)
            if (found.size < 1.3f) if (found.dock) dock++ else grid++
        }
        assertTrue("$dock $grid $one", dock > 100 && grid > 100 && one > 10)
    }

    @Test
    fun `a size chosen in a Home that had room for it is here the largest there is, and the dock doesn't grow for it`() {
        // Eight rows of three. Beyond the end of the choice the dock is higher, for icons that have no room; and they are smaller for that.
        val eight = Shape(3, 8, 3)
        assertEquals(Largest(1.04f, false), most(eight))
        val (end, beyond) = on(shape = eight, size = 1.04f) to on(shape = eight, size = 1.3f)
        assertEquals(listOf(61, 95), listOf(end.icon, end.dockH).map { it.roundToInt() })
        assertEquals(listOf(59, 112), listOf(beyond.icon, beyond.dockH).map { it.roundToInt() })
        assertEquals(end, seen(eight, 1.3f))
        // Up to there it is as large as it was chosen, and in a Home with room for it all of it is there again.
        assertEquals(on(shape = eight, size = 0.9f), seen(eight, 0.9f))
        assertEquals(on(size = 1.3f), seen(Shape(), 1.3f))
        // On a low screen, with large names in the dock too, five dp of each icon and thirty of the dock.
        val large = name * Lettering.Large.times
        val low = seen(Shape(3, 6, 3), 1.3f, screens.last(), large, true)
        val before = on(screens.last(), Shape(3, 6, 3), 1.3f, large, true)
        assertTrue("$low, and not $before", low.icon > before.icon + 4.8f && low.dockH < before.dockH - 29f)
        val rows = seen(Shape(3, 7, 3), 1.3f, screens.last(), large, true)
        assertEquals("as high as it always was", 92f, rows.dockH, 0.01f)
        // Where the end would be a hundredth over what myGlass would choose, it is that.
        assertEquals(1f, most(Shape(3, 7, 3), screens[1], large).size)
        // Whatever the screen, the measure and the names: what is saved beyond the end changes nothing, and nothing would be larger without that.
        var worse = 0
        for (screen in screens) for (shape in all) for (letters in Lettering.entries) for (names in 0..2) {
            val name = if (names == 0) 0f else this.name * letters.times
            val found = most(shape, screen, name, names == 2)
            val what = "$screen $shape $name ${names == 2}: $found"
            val here = on(screen, shape, found.size, name, names == 2)
            for (size in (70..130 step 5).map { it / 100f }) {
                val fit = seen(shape, size, screen, name, names == 2)
                val alone = on(screen, shape, size, name, names == 2)
                assertEquals("$what, saved $size", if (size < found.size) alone else here, fit)
                // Less than a dp of it, where the choice ends a hundredth before.
                assertTrue("$what, saved $size: $fit, and not $alone", fit.icon >= alone.icon - (if (found.size == 1f) 0.7f else 0.01f) && fit.dockH <= alone.dockH)
                if (fit.icon > alone.icon + 1f || fit.dockH < alone.dockH - 1f) worse++
            }
        }
        assertTrue("$worse", worse > 1000)
    }

    @Test
    fun `with their names the icons of the dock have a higher dock`() {
        val named = on(dockNames = true)
        assertEquals(7f + named.icon + 6f + name + 7f, named.dockH, 0.01f)
        assertTrue(named.dockH > 92f && named.cellH < on().cellH)
        assertEquals("with no names anywhere there are none in the dock", on(name = 0f), on(name = 0f, dockNames = true))
    }

    @Test
    fun `no icon is larger than the largest there is`() {
        // What is kept to draw an icon from, as the picture of a site or of a contact, is kept that large: 66 dp and three tenths more.
        assertEquals(85.8f, LARGEST_ICON, 0.001f)
        val wide = listOf(listOf(900f, 1400f, 24f, 0f), listOf(1280f, 800f, 24f, 0f))
        var most = 0f
        for (screen in screens + wide) for (shape in all) for (size in listOf(0.7f, 1f, 1.3f, 5f)) for (names in listOf(0f, name)) {
            val icon = on(screen, shape, size, names, names > 0f).icon
            assertTrue("$screen $shape $size: $icon", icon <= LARGEST_ICON + 0.001f)
            most = maxOf(most, icon)
        }
        assertEquals("and some are that large", LARGEST_ICON, most, 0.001f)
    }

    @Test
    fun `a Home that was not seen yet has about the cells of its measure`() {
        // The Home of always, as its cells were reckoned for what an app asks to have on it, before it had a measure to choose.
        val usual = Shape().roughly(411f, 914f)
        assertEquals(listOf((411f - 36f) / 4, (914f - 200f) / 6, 7f), listOf(usual.cellW, usual.cellH, usual.room))
        assertEquals(4 to 6, usual.cols to usual.rows)
        for (shape in all) for (screen in screens) {
            val (width, height, statusBar, navigation) = screen
            val rough = shape.roughly(width, height)
            val seen = on(screen, shape, minOf(1f, most(shape, screen).size))
            assertEquals("$shape", shape.cols to shape.rows, rough.cols to rough.rows)
            // As wide as they are, whatever the bars of Android; and nearly as high, whatever they are.
            assertEquals("$shape $screen", seen.cellW, rough.cellW, 0.001f)
            assertTrue("$shape $screen: ${rough.cellH} for ${seen.cellH}", rough.cellH > seen.cellH * 0.9f && rough.cellH < seen.cellH * 1.1f)
            // With the names in the dock too, or icons as large as they get, the pages have a little less.
            assertTrue("$shape $screen", on(screen, shape, 1.3f, name * 1.16f, true).cellH > rough.cellH * 0.8f)
        }
        // A widget that wants 250 dp by 110 takes the cells that are that wide where it goes: more of them where they are narrower.
        val wants = Wants(minW = 250f, minH = 110f)
        assertEquals(Cells(3, 2), wants.first(usual))
        assertEquals(Cells(5, 2), wants.first(Shape(6, 8, 4).roughly(411f, 914f)))
        assertEquals(Cells(3, 1), wants.first(Shape(3, 4, 3).roughly(411f, 914f)))
    }
}
