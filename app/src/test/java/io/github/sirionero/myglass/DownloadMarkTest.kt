package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.letterOf
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadMarkTest {
    @Test
    fun `an app to download without its icon has the first letter of its name, without accents and in capitals`() {
        assertEquals("F", letterOf("Fennec F-Droid"))
        assertEquals("E", letterOf("éditeur"))
        assertEquals("2", letterOf("  2048"))
        assertEquals("T", letterOf("#tusky"))
        assertEquals("", letterOf("★ ★"))
    }
}
