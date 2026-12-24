package io.github.sirionero.myglass

import io.github.sirionero.myglass.glass.sampleFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackdropTest {
    @Test
    fun `the card of a theme reads its wallpaper a quarter as wide`() {
        // A wallpaper as they come with myGlass, and a card on a phone 1080 pixels wide.
        assertEquals(4, sampleFor(1440, 3200, 290, 554))
        // Sixteen times fewer pixels: 1.2 MB in place of 18.4.
        assertEquals(1_152_000, 1440 / 4 * (3200 / 4) * 4)
    }

    @Test
    fun `a picture is never read smaller than what it has to cover`() {
        for ((width, height) in listOf(100 to 100, 290 to 554, 360 to 800, 361 to 800, 1080 to 2400, 1440 to 3200, 2000 to 4000)) {
            val sample = sampleFor(1440, 3200, width, height)
            assertTrue("$width by $height, read 1/$sample", sample == 1 || (1440 / sample >= width && 3200 / sample >= height))
            // And no larger than it takes: half of it would not cover.
            assertTrue("$width by $height, read 1/$sample", 1440 / (sample * 2) < width || 3200 / (sample * 2) < height)
        }
    }

    @Test
    fun `a wide picture is read by its shorter side`() {
        assertEquals(2, sampleFor(4000, 1200, 300, 600))
    }

    @Test
    fun `the whole picture is read when nothing says how large`() {
        assertEquals(1, sampleFor(1440, 3200, 0, 0))
        assertEquals(1, sampleFor(-1, -1, 290, 554))
    }
}
