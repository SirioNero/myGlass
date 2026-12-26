package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.sampleOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadIconsTest {
    @Test
    fun `an icon is read as small as it can be, and still as large as it is drawn`() {
        // 40 dp are 105 pixels on a phone of 2.625, and 140 on one of 3.5: a picture of 112 is read as it is.
        assertEquals(1, sampleOf(112, 112, 105))
        assertEquals(1, sampleOf(112, 112, 140))
        assertEquals(4, sampleOf(512, 512, 105))
        assertEquals(2, sampleOf(512, 512, 140))
        assertEquals(2, sampleOf(512, 300, 105))
        assertEquals(32, sampleOf(4096, 4096, 105))
    }

    @Test
    fun `what is no picture, or a picture larger than any icon, is not read`() {
        assertNull(sampleOf(0, 0, 105))
        assertNull(sampleOf(-1, 512, 105))
        assertNull(sampleOf(4097, 512, 105))
        assertNull(sampleOf(512, 100_000, 105))
    }
}
