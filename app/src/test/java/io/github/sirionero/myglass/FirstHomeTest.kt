package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import io.github.sirionero.myglass.home.Place
import io.github.sirionero.myglass.home.place
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.ui.FirstHome
import io.github.sirionero.myglass.widget.Measure
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.Seen
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.inOrder
import io.github.sirionero.myglass.widget.marks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/** The Home that the cards of the themes are drawings of, on the screens that there are. */
class FirstHomeTest {
    private val stock = File("src/main/assets/widgets").let { folder ->
        inOrder(folder.list().orEmpty().filter { it.endsWith(".json") }).map { GlassJson.decodeFromString<WidgetSpec>(File(folder, it).readText()) }
    }

    private fun home(width: Float, height: Float, card: Int, statusBar: Float = 28f) = FirstHome(stock, width, height, statusBar, 24f, card)

    @Test
    fun `on a phone the card has the middle of the Home, from side to side`() {
        for ((width, height) in listOf(360f to 800f, 393f to 851f, 411.43f to 914.29f, 412f to 915f, 448f to 998f)) for (card in 240..460 step 7) {
            val home = home(width, height, card)
            assertEquals("$width by $height", card, home.wide)
            assertEquals(0, home.left)
            assertTrue("${home.high} of ${home.cardHigh}", home.high > home.cardHigh)
            // As much is out of it under the card as over it.
            assertTrue(abs(home.high - home.cardHigh - home.top * 2) <= 1)
            assertEquals("not stretched", height / width, home.high / home.wide.toFloat(), 0.01f)
        }
    }

    @Test
    fun `on a wider screen it has all its height, and the middle of it across`() {
        for ((width, height) in listOf(673f to 841f, 840f to 900f, 1280f to 800f, 360f to 640f)) for (card in listOf(200, 294, 361)) {
            val home = home(width, height, card)
            assertEquals("$width by $height", home.cardHigh, home.high)
            assertEquals(0, home.top)
            assertTrue("${home.wide} of $card", home.wide > card)
            assertTrue(abs(home.wide - card - home.left * 2) <= 1)
        }
    }

    @Test
    fun `its widgets are where the Home has them, as small as the card`() {
        // As measured in the photos of the emulator, in dp: the clock across the page, and under it the battery beside the day.
        val seen = listOf(listOf(25f, 69.4f, 386.4f, 285f), listOf(25f, 299f, 198.7f, 514.6f), listOf(212.7f, 299f, 386.4f, 514.6f))
        for (card in listOf(266, 294, 1080)) {
            val home = home(411.43f, 914.29f, card, statusBar = 52.4f)
            assertEquals(listOf(Place(0, 0, 0, 4, 2), Place(0, 0, 2, 2, 2), Place(0, 2, 2, 2, 2)), home.widgets.map { (tile, _) -> tile.place })
            home.widgets.map { it.second }.forEachIndexed { index, box ->
                val here = listOf(box.left, box.top, box.right, box.bottom).map { it / home.times }
                here.zip(seen[index]) { now, then -> assertEquals("$card: $here", then, now, 1f) }
            }
        }
    }

    @Test
    fun `of the wallpaper a card needs what it shows and what is behind the widgets, and no more`() {
        for ((width, height) in listOf(360f to 640f, 360f to 800f, 411.43f to 914.29f, 448f to 998f, 673f to 841f, 1280f to 800f)) for (card in listOf(200, 272, 294, 361)) {
            val home = home(width, height, card, statusBar = 52.4f)
            val seen = home.seen
            val said = "$width by $height, $card"
            assertTrue("$said: $seen", seen.left >= 0 && seen.top >= 0 && seen.right <= home.wide && seen.bottom <= home.high)
            val shown = Rect(home.left.toFloat(), home.top.toFloat(), (home.left + card).toFloat(), (home.top + home.cardHigh).toFloat())
            for (box in home.widgets.map { it.second } + shown) {
                assertTrue("$said: $seen without $box", seen.left <= box.left && seen.top <= box.top && seen.right >= box.right && seen.bottom >= box.bottom)
            }
        }
        // On a phone it is the card, to the pixel: a wallpaper as high as the Home would be a seventh more, nine times.
        val home = home(411.43f, 914.29f, 272, statusBar = 52.4f)
        assertEquals(IntRect(0, home.top, 272, home.top + home.cardHigh), home.seen)
    }

    @Test
    fun `what a card draws of them is in the widgets that a Home begins with`() {
        val home = home(412f, 915f, 294)
        assertEquals(listOf("0", "0", "1", "2", "2"), listOf(home.date, home.time, home.charge, home.weekday, home.day).map { it.tile })
        for (shown in listOf(home.date, home.time, home.charge, home.weekday, home.day)) {
            assertEquals(shown.part, home.widgets.first { it.first.id == shown.tile }.first.widget?.parts?.get(shown.at))
        }
        assertEquals(Measure.Battery, home.charge.part.measure)
        // Today is one part, that lays itself out: its number has the mark of the part, and its name the one after all the parts.
        assertEquals(home.weekday.part, home.day.part)
        assertEquals(PartKind.Date, home.day.part.kind)
        assertEquals(listOf(0, 0, 0, 1, 0), listOf(home.date, home.time, home.charge, home.weekday, home.day).map { it.mark - it.at })
        val today = checkNotNull(home.widgets.first { it.first.id == home.day.tile }.first.widget)
        assertEquals(today.parts.size + 1, today.marks({ null }, { 0 }) { Seen(0f..1f, 0f..1f, 0f) }.size)
        // What the rule of the accent is about, on a card as on the Home.
        assertEquals(listOf("accent", "ink", "accent", "accent", "ink"), listOf(home.date, home.time, home.charge, home.weekday, home.day).map { it.colour })
    }
}
