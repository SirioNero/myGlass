package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.HomeState
import io.github.sirionero.myglass.home.Screen
import io.github.sirionero.myglass.ui.Count
import io.github.sirionero.myglass.ui.Frame
import io.github.sirionero.myglass.ui.Keeps
import io.github.sirionero.myglass.ui.Movement
import io.github.sirionero.myglass.ui.Pace
import io.github.sirionero.myglass.ui.Pictures
import io.github.sirionero.myglass.ui.Work
import io.github.sirionero.myglass.ui.movementOf
import io.github.sirionero.myglass.ui.sharesOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MeasuresTest {
    private val fast = listOf(60f, 90f, 120f)
    private val Double.nanos: Long get() = (this * 1e6).toLong()

    /** Frames that took so many milliseconds each, and might take [could]. */
    private fun took(vararg milliseconds: Double, could: Double = 11.0) =
        milliseconds.mapIndexed { i, it -> Frame((i * 8.33).nanos, it.nanos, could.nanos, (it / 2).nanos) }

    /** Frames that were begun [gaps] milliseconds apart. */
    private fun apart(gaps: List<Double>) = gaps.runningFold(1_000.0) { at, gap -> at + gap }.map { Frame(it.nanos, 5.0.nanos, 11.0.nanos, 2.0.nanos) }

    private fun paces(gaps: List<Double>, rates: List<Float> = fast) = movementOf(apart(gaps), rates).paces

    @Test
    fun `a frame is late when it takes longer than it might`() {
        val seen = movementOf(took(4.0, 10.9, 11.0, 11.1, 30.0), fast)
        assertEquals(5, seen.frames)
        assertEquals(2, seen.late)
    }

    @Test
    fun `without a word from Android on how long it may take no frame is late`() {
        assertEquals(0, movementOf(took(40.0, 50.0, could = 0.0), fast).late)
        assertEquals(0, movementOf(took(40.0, 50.0, could = -3.0), fast).late)
    }

    @Test
    fun `the time in the middle, the one that 95 frames in 100 stay within, and the worst`() {
        val seen = movementOf(took(*DoubleArray(100) { 100.0 - it }), fast)
        assertEquals(50f, seen.usual, 0.01f)
        assertEquals(95f, seen.most, 0.01f)
        assertEquals(100f, seen.worst, 0.01f)
        assertEquals(25f, seen.chip, 0.01f)
    }

    @Test
    fun `one frame alone is the usual one and the worst, and has no pace`() {
        val seen = movementOf(took(7.0), fast)
        assertEquals(listOf(7f, 7f, 7f), listOf(seen.usual, seen.most, seen.worst))
        assertEquals(emptyList<Pace>(), seen.paces)
    }

    @Test
    fun `when nothing has moved there are no numbers, and nothing breaks`() {
        assertEquals(Movement(0, 0, 0f, 0f, 0f, 0f, emptyList()), movementOf(emptyList(), fast))
    }

    @Test
    fun `frames that follow each other at the pace of the screen say that pace`() {
        assertEquals(listOf(Pace(120, 1f)), paces(List(50) { 8.33 }))
        assertEquals(listOf(Pace(90, 1f)), paces(List(50) { 11.11 }))
        assertEquals(listOf(Pace(60, 1f)), paces(List(50) { 16.67 }, listOf(60f)))
    }

    @Test
    fun `a clock that trembles a little doesn't change the pace`() {
        assertEquals(listOf(Pace(120, 1f)), paces(List(50) { 8.33 + (it % 5 - 2) * 0.2 }))
    }

    @Test
    fun `the pace of most of the frames comes first, with how many they are`() {
        assertEquals(listOf(Pace(120, 0.6f), Pace(60, 0.3f), Pace(40, 0.1f)), paces(List(30) { 16.67 } + List(60) { 8.33 } + List(10) { 25.0 }))
    }

    @Test
    fun `the time between two movements is not a slow movement`() {
        val movement = List(20) { 8.33 }
        assertEquals(listOf(Pace(120, 1f)), paces(movement + 700.0 + movement + 2_000.0 + movement))
    }

    @Test
    fun `frames told out of order are put in order`() {
        assertEquals(listOf(Pace(120, 1f)), movementOf(apart(List(50) { 8.33 }).shuffled(Random(3)), fast).paces)
    }

    @Test
    fun `slower than all the paces it knows is the slowest of them`() {
        assertEquals(listOf(Pace(30, 1f)), paces(List(9) { 80.0 }))
        assertEquals(listOf(Pace(15, 1f)), paces(List(9) { 80.0 }, listOf(60f)))
    }

    @Test
    fun `a screen that says nothing of itself has no pace`() {
        assertEquals(emptyList<Pace>(), paces(List(9) { 8.33 }, emptyList()))
    }

    @After
    fun off() {
        Count.on = false
    }

    @Test
    fun `nothing is counted until it is asked`() {
        val before = Count.homes to Count.tiles
        Count.home()
        Count.tile()
        assertEquals(before, Count.homes to Count.tiles)
        Count.on = true
        Count.home()
        repeat(3) { Count.tile() }
        assertEquals(before.first + 1 to before.second + 3, Count.homes to Count.tiles)
    }

    @Test
    fun `the Home that is measured is the one that is used, not the one that is changed`() {
        val home = HomeState().apply {
            editing = true
            screen = Screen.Measures
        }
        home.measure()
        assertTrue(home.measuring)
        assertFalse(home.editing)
        assertNull(home.over(Settings()))
    }

    @Test
    fun `the work of a recording is what was done since it began`() {
        assertEquals(Work(1, 2, 30, 0), Work(4, 12, 130, 8) - Work(3, 10, 100, 8))
    }

    private val mega = 1024L * 1024L

    @Test
    fun `the rest is what Android counts and myGlass does not keep`() {
        val kept = mapOf(Keeps.Wallpaper to Pictures(2, 17 * mega), Keeps.Icons to Pictures(150, 20 * mega))
        // A screen of four million pixels: a picture as large is 16 MB.
        val shares = sharesOf(kept, graphics = 133, pixels = 2048 * 2048)
        assertEquals(96, shares.rest)
        assertEquals(6, shares.screens)
        assertEquals(Pictures(0, 0), shares.kept[Keeps.Photos])
        assertEquals(listOf(17, 20, 0), Keeps.entries.map { shares.kept.getValue(it).mega })
    }

    @Test
    fun `where Android does not count the pictures there is no rest to say`() {
        val shares = sharesOf(mapOf(Keeps.Icons to Pictures(3, 5 * mega)), graphics = 0, pixels = 1080 * 2400)
        assertNull(shares.rest)
        assertNull(shares.screens)
        assertEquals(5, shares.kept.getValue(Keeps.Icons).mega)
    }

    @Test
    fun `the rest is never less than nothing`() {
        // What Android says can be minutes old, and a picture that is kept and not drawn is not on the graphics card.
        val shares = sharesOf(mapOf(Keeps.Wallpaper to Pictures(2, 40 * mega)), graphics = 30, pixels = 1080 * 2400)
        assertEquals(0, shares.rest)
        assertEquals(0, shares.screens)
    }

    @Test
    fun `the rest is said in screens to the nearest one`() {
        // A screen of 1080 by 2400 is 9.9 MB: 44 MB are four and a half of them.
        assertEquals(4, sharesOf(emptyMap(), graphics = 44, pixels = 1080 * 2400).screens)
        assertEquals(5, sharesOf(emptyMap(), graphics = 45, pixels = 1080 * 2400).screens)
        assertNull(sharesOf(emptyMap(), graphics = 45, pixels = 0).screens)
    }

    @Test
    fun `pictures that are there are not said to take nothing`() {
        assertEquals(0, Pictures(0, 0).mega)
        assertEquals(1, Pictures(4, 200_000).mega)
        assertEquals(3, Pictures(1, 2_700_000).mega)
    }
}
