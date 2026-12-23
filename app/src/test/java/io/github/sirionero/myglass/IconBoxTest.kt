package io.github.sirionero.myglass

import androidx.compose.ui.geometry.Rect
import io.github.sirionero.myglass.home.iconBox
import org.junit.Assert.assertEquals
import org.junit.Test

/** The rectangle an app opens from is the one of its icon, wherever the icon is in its cell. */
class IconBoxTest {
    /** A cell of the Home on a phone 1080 pixels wide: the third of the fifth row. */
    private val cell = Rect(539f, 1370f, 785f, 1672f)
    private val side = 173f

    private fun assertBox(left: Float, top: Float, right: Float, bottom: Float, box: Rect) {
        assertEquals("left", left, box.left, 0.01f)
        assertEquals("top", top, box.top, 0.01f)
        assertEquals("right", right, box.right, 0.01f)
        assertEquals("bottom", bottom, box.bottom, 0.01f)
    }

    @Test
    fun `with its name under it, the icon is at the top of the cell and in its middle from side to side`() {
        assertBox(575.5f, 1388f, 748.5f, 1561f, iconBox(cell, side, 18f))
        // In the list of the apps there is no room above it.
        assertBox(575.5f, 1370f, 748.5f, 1543f, iconBox(cell, side, 0f))
    }

    @Test
    fun `alone, as in the dock, the icon is in the middle of the cell`() {
        val dock = Rect(47f, 2110f, 293f, 2352f)
        assertBox(83.5f, 2144.5f, 256.5f, 2317.5f, iconBox(dock, side, null))
    }

    @Test
    fun `it is a square as large as the icon, and never the cell`() {
        for (top in listOf(null, 0f, 18f)) {
            val box = iconBox(cell, side, top)
            assertEquals(side, box.width, 0.01f)
            assertEquals(side, box.height, 0.01f)
            assertEquals("as far from one side as from the other", box.left - cell.left, cell.right - box.right, 0.01f)
        }
    }
}
