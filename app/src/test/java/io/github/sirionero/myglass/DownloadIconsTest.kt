package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.search.DownloadIcons
import io.github.sirionero.myglass.search.sampleOf
import io.github.sirionero.myglass.theme.Plates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
    fun `an icon is kept by the side of the plates of the theme, the same picture in all the themes of that side`() {
        val white = 0xFFFFFFFF.toInt()
        // Two light themes, whose dark plates are of two glasses, and a dark one.
        val light = Plates(white, 0xFF2D3440.toInt())
        val alsoLight = Plates(white, 0xFF40352D.toInt())
        val dark = Plates(0xFF2D3440.toInt(), white)
        assertNotEquals(light, alsoLight)
        val key = DownloadIcons.Key("org.example.app", 105, IconShape.Squircle, light)
        assertEquals(key, DownloadIcons.Key("org.example.app", 105, IconShape.Squircle, alsoLight))
        assertNotEquals(key, DownloadIcons.Key("org.example.app", 105, IconShape.Squircle, dark))
        assertNotEquals(key, DownloadIcons.Key("org.example.app", 105, IconShape.Circle, light))
        assertNotEquals(key, DownloadIcons.Key("org.example.app", 140, IconShape.Squircle, light))
    }

    @Test
    fun `what is no picture, or a picture larger than any icon, is not read`() {
        assertNull(sampleOf(0, 0, 105))
        assertNull(sampleOf(-1, 512, 105))
        assertNull(sampleOf(4097, 512, 105))
        assertNull(sampleOf(512, 100_000, 105))
    }
}
