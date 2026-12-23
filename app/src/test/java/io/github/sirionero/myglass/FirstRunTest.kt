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
        val first = Settings().begun { home("one") }
        assertEquals(home("one"), first.home)
        assertEquals(first, first.begun { throw AssertionError("made again") })
        val changed = first.copy(home = first.home.remove("one"), welcome = false)
        assertEquals("not even when the user emptied it", changed, changed.begun { throw AssertionError("made again") })
    }

    @Test
    fun `what is put on the Home before the apps are read stays there`() {
        val begun = Settings(home = home("mine")).begun { home("one") }
        assertEquals(home("mine"), begun.home)
        assertTrue(begun.ready && begun.welcome)
    }

    @Test
    fun `the themes are in every Home until they are closed in one`() {
        val app = HomeState()
        val other = HomeState()
        assertNull(app.over(Settings()))
        val begun = Settings().begun { home("one") }
        for (state in listOf(app, other)) assertEquals(Screen.Look, state.over(begun))
        app.screen = Screen.Licenses
        assertEquals("what is opened from them is over them", Screen.Licenses, app.over(begun))
        app.home()
        assertEquals("the Home button from elsewhere brings back to them", Screen.Look, app.over(begun))
        val closed = begun.copy(welcome = false)
        for (state in listOf(app, other)) assertNull(state.over(closed))
        other.screen = Screen.Look
        assertEquals("opened by the user", Screen.Look, other.over(closed))
    }

    @Test
    fun `closed or not, they are the same after a restart`() {
        val begun = Settings().begun { home("one") }
        assertEquals(begun, reopened(begun))
        assertEquals(begun, reopened(begun).begun { home("another") })
        val closed = begun.copy(welcome = false)
        assertEquals(closed, reopened(closed).begun { home("another") })
    }

    @Test
    fun `who has settings from before never sees them`() {
        assertFalse(readSettings("""{ "theme": "light", "ready": true }""").settings.begun { home("one") }.welcome)
        assertFalse("nor who has settings that can't be read whole", readSettings("""{ "theme": [], "ready": true }""").settings.begun { home("one") }.welcome)
    }

    @Test
    fun `a Home that is lost begins again, with the themes`() {
        val again = readSettings("""{ "ready": true, "home": 3 }""").settings.begun { home("one") }
        assertEquals(home("one") to true, again.home to again.welcome)
    }
}
