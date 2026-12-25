package io.github.sirionero.myglass

import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.blankWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlankTest {
    @Test
    fun `a new widget has glass only where it is needed, and a file that says nothing of its ground still has it`() {
        assertEquals(Ground.Auto, blankWidget().base.ground)
        assertTrue(blankWidget().parts.isNotEmpty())
        // What the widgets already saved, or shared, are read with.
        assertEquals(Ground.Glass, Base().ground)
    }
}
