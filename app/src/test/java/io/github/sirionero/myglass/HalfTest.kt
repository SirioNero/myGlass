package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.HomeState
import io.github.sirionero.myglass.home.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The half of the day that Aspetto shows while a theme is chosen for it, which is the page's, and its pages', and not the phone's. */
class HalfTest {
    private val following = Settings(follow = true)

    private fun open(half: Boolean? = null) = HomeState().apply {
        screen = Screen.Look
        this.half = half
    }

    @Test
    fun `with nothing chosen the page is in the half of the day that the phone is in`() {
        assertTrue(open().dark(true, following))
        assertFalse(open().dark(false, following))
    }

    @Test
    fun `it shows the other half while it is open`() {
        assertTrue("the night on a phone in light mode", open(half = true).dark(false, following))
        assertFalse("the day on a phone in dark mode", open(half = false).dark(true, following))
    }

    @Test
    fun `the theme that is on is the one of the half that is shown, and the phone has its own`() {
        val settings = following.copy(day = "light", night = "monokai")
        val home = open(half = true)
        assertEquals("monokai", settings.themeId(home.dark(false, settings)))
        assertEquals("what the phone is told is of its own half", "light", settings.themeId(false))
    }

    @Test
    fun `closed, or with another page in its place, it is the half of the phone again`() {
        val home = open(half = true)
        home.screen = null
        assertFalse(home.dark(false, following))
        for (other in listOf(Screen.Gallery, Screen.Pages)) {
            home.screen = other
            assertFalse("$other", home.dark(false, following))
        }
        home.screen = Screen.Look
        home.home()
        assertFalse("the Home button closes it", home.dark(false, following))
        assertNull("and it is forgotten", home.half)
    }

    @Test
    fun `Licenze and Misure, its pages, wear the half that it shows, and it has it again when it is back from them`() {
        val home = open(half = true)
        for (page in listOf(Screen.Licenses, Screen.Measures)) {
            home.screen = page
            assertTrue("$page", home.dark(false, following))
            assertEquals("$page: the wallpaper of the phone's half is ready for the Home button", false, home.spare(false, following))
            home.screen = Screen.Look
            assertTrue("back from $page", home.dark(false, following))
        }
    }

    @Test
    fun `it is forgotten once nothing of Aspetto is open, or the phone is no longer followed`() {
        val home = open(half = true)
        for (page in listOf(Screen.Look, Screen.Licenses, Screen.Measures)) {
            home.screen = page
            assertTrue("$page", home.halved(following))
            assertFalse("$page, with a copy put back that doesn't follow the phone", home.halved(Settings(follow = false)))
        }
        for (other in listOf(null, Screen.Gallery, Screen.Pages)) {
            home.screen = other
            assertFalse("$other", home.halved(following))
        }
        assertFalse("the welcome of the first time", HomeState().apply { half = true }.halved(Settings(follow = true, welcome = true)))
    }

    @Test
    fun `made again by Android, it has the half that it showed`() {
        for (page in listOf(Screen.Look, Screen.Licenses, Screen.Measures)) {
            val home = HomeState().apply { again(page.word, 4, true) }
            assertTrue("$page", home.dark(false, following))
            assertEquals(page, home.screen)
        }
        val home = HomeState().apply { again(Screen.Look.word, 4) }
        assertNull("it showed the phone's", home.half)
        assertFalse(home.dark(false, following))
    }

    @Test
    fun `with one theme for all the day there is no half to show`() {
        assertFalse(open(half = true).dark(false, Settings(follow = false)))
        assertTrue(open(half = false).dark(true, Settings(follow = false)))
    }

    @Test
    fun `the welcome of the first time has the half of the phone`() {
        val first = Settings(follow = true, welcome = true)
        assertFalse(HomeState().apply { half = true }.dark(false, first))
    }

    @Test
    fun `while the other half is shown the wallpaper of the phone's own is kept ready`() {
        assertEquals("the day, on a phone in light mode that shows the night", false, open(half = true).spare(false, following))
        assertEquals("the night, on a phone in dark mode that shows the day", true, open(half = false).spare(true, following))
    }

    @Test
    fun `with the half of the phone on the screen there is nothing to keep`() {
        assertNull("nothing chosen", open().spare(false, following))
        assertNull("the half chosen is the phone's", open(half = false).spare(false, following))
        assertNull("one theme for all the day", open(half = true).spare(false, Settings(follow = false)))
        val home = open(half = true)
        home.home()
        assertNull("closed by the Home button: the page is gone", home.spare(false, following))
        assertNull("another page in its place", open(half = true).apply { screen = Screen.Gallery }.spare(false, following))
    }
}
