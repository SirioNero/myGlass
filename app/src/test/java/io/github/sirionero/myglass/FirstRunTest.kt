package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.HomeState
import io.github.sirionero.myglass.home.Screen
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.theme.GlassJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Android can have two of our Homes open, one as an app and one as the Home: each has its HomeState, the settings are one. */
class FirstRunTest {
    private fun home(id: String) = HomeLayout().add(Tile(id = id, app = "org.a/.Main#0"))

    private fun reopened(settings: Settings) = readSettings(GlassJson.encodeToString(Settings.serializer(), settings)).settings

    @Test
    fun `the first Home is made once, whoever asks`() {
        val first = Settings().begun(dark = true) { home("one") }
        assertEquals(home("one"), first.home)
        assertEquals(first, first.begun(dark = true) { throw AssertionError("made again") })
        val changed = first.copy(home = first.home.remove("one"), welcome = false)
        assertEquals("not even when the user emptied it", changed, changed.begun(dark = true) { throw AssertionError("made again") })
    }

    @Test
    fun `what is put on the Home before the apps are read stays there`() {
        val begun = Settings(home = home("mine")).begun(dark = true) { home("one") }
        assertEquals(home("mine"), begun.home)
        assertTrue(begun.ready && begun.welcome)
    }

    @Test
    fun `the welcome is in every Home until it is closed in one`() {
        val app = HomeState()
        val other = HomeState()
        assertNull(app.over(Settings()))
        val begun = Settings().begun(dark = true) { home("one") }
        for (state in listOf(app, other)) assertEquals(Screen.Welcome, state.over(begun))
        app.screen = Screen.Licenses
        assertEquals("what is opened over it is over it", Screen.Licenses, app.over(begun))
        app.home()
        assertEquals("the Home button from elsewhere brings back to it", Screen.Welcome, app.over(begun))
        val closed = begun.copy(welcome = false)
        for (state in listOf(app, other)) assertNull(state.over(closed))
        other.screen = Screen.Look
        assertEquals("opened by the user", Screen.Look, other.over(closed))
    }

    @Test
    fun `closed or not, they are the same after a restart`() {
        val begun = Settings().begun(dark = true) { home("one") }
        assertEquals(begun, reopened(begun))
        assertEquals(begun, reopened(begun).begun(dark = true) { home("another") })
        val closed = begun.copy(welcome = false)
        assertEquals(closed, reopened(closed).begun(dark = true) { home("another") })
    }

    @Test
    fun `who has settings from before never sees it`() {
        assertFalse(readSettings("""{ "theme": "light", "ready": true }""").settings.begun(dark = true) { home("one") }.welcome)
        assertFalse("nor who has settings that can't be read whole", readSettings("""{ "theme": [], "ready": true }""").settings.begun(dark = true) { home("one") }.welcome)
    }

    @Test
    fun `a light phone begins with the light theme, and a dark one with the dark`() {
        assertEquals("light", Settings().begun(dark = false) { home("one") }.theme)
        assertEquals("dark", Settings().begun(dark = true) { home("one") }.theme)
        assertEquals("one that is chosen already stays", "monokai", Settings(theme = "monokai").begun(dark = false) { home("one") }.theme)
        val following = Settings(follow = true, day = "paper").begun(dark = false) { home("one") }
        assertEquals("the theme of the day is the user's", "paper", following.themeId(dark = false))
    }

    @Test
    fun `who updates keeps the theme of before on a light phone`() {
        val before = readSettings("""{ "ready": true, "home": { "dock": ["org.a/.Main#0"] } }""").settings
        val after = before.begun(dark = false) { home("one") }
        assertEquals("dark", after.theme)
        assertFalse(after.welcome)
    }

    @Test
    fun `with what each version saved there is no welcome, and nothing changes`() {
        for ((version, saved) in published()) {
            val read = readSettings(saved).settings
            // The Home that the version saved once its first time was closed, as the Preview has it; the others have something
            // of everything, and the welcome too.
            if (version.endsWith("-home")) assertFalse(version, read.welcome)
            for (dark in listOf(false, true)) {
                assertEquals(version, read, read.begun(dark) { throw AssertionError("made again for $version") })
            }
        }
    }

    @Test
    fun `a Home that is lost begins again, with the welcome`() {
        val again = readSettings("""{ "ready": true, "home": 3 }""").settings.begun(dark = true) { home("one") }
        assertEquals(home("one") to true, again.home to again.welcome)
    }
}
