package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.Tuning
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsTest {
    private fun theme(id: String, dark: Boolean = true) =
        GlassTheme(id, mapOf("en" to id), dark, "$id.webp", ink = "#FFFFFF", accent = "#00FF00")

    private val builtIn = listOf(theme("light", dark = false), theme("dark"))

    @Test
    fun `nothing is kept for a theme that was deleted`() {
        val clear = { old: Settings -> old.copy(tunings = old.tunings + ("mine" to Tuning(clear = 1f))) }
        val with = Settings(theme = "mine", imported = listOf(theme("mine")))
        assertEquals(1f, with.changed("mine", builtIn + with.imported, clear).tunings.getValue("mine").clear)
        val without = with.copy(theme = "dark", imported = emptyList())
        assertEquals(without, without.changed("mine", builtIn, clear))
    }

    @Test
    fun `a theme that is not there any more gives way to another one`() {
        val settings = Settings(theme = "mine", follow = true, day = "gone", night = "dark")
        assertEquals("light", settings.current(builtIn, dark = false).id)
        assertEquals("dark", settings.current(builtIn, dark = true).id)
        assertEquals("light", settings.copy(follow = false).current(builtIn, dark = true).id)
    }
}
