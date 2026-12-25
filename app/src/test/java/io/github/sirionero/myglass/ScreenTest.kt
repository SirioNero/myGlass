package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.HomeState
import io.github.sirionero.myglass.home.Screen
import io.github.sirionero.myglass.widget.WidgetSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The Home that Android makes again after it has ended myGlass, with a selector of files in front of it for one. */
class ScreenTest {
    private val editor = Screen.Editor(WidgetSpec(), "a tile")
    private val every = listOf(Screen.Look, Screen.Gallery, Screen.Pages, Screen.Licenses, Screen.Measures, editor)

    /** With a new screen this doesn't compile until it says whether that one comes back. */
    private fun comesBack(screen: Screen) = when (screen) {
        Screen.Look, Screen.Gallery, Screen.Pages, Screen.Licenses, Screen.Measures -> true
        is Screen.Editor -> false
    }

    /** What there is after myGlass was ended: a Home that has only what Android has kept of the one before. */
    private fun ended(state: HomeState) = HomeState().apply { again(state.screen?.word, state.homePresses) }

    @Test
    fun `the page that was open is open again`() {
        for (screen in every) {
            val before = HomeState().apply { this.screen = screen }
            assertEquals(screen.takeIf { comesBack(it) }, ended(before).screen)
        }
        assertNull(ended(HomeState()).screen)
    }

    @Test
    fun `each has a word of its own`() {
        assertEquals(every.size, every.map { it.word }.toSet().size)
        assertNull("a word of another version opens nothing", Screen.of("another"))
    }

    @Test
    fun `it is the same opening, and after the Home button another one`() {
        val before = HomeState()
        repeat(3) { before.home() }
        before.screen = Screen.Look
        val after = ended(before)
        assertEquals(before.homePresses, after.homePresses)
        // Android makes the Home again also because its button was pressed, and says so before anything is drawn.
        after.home()
        assertNull(after.screen)
        assertNotEquals("what the page of before had open is not for the next", before.homePresses, after.homePresses)
    }
}
