package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.spared
import io.github.sirionero.myglass.theme.IconLook
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the collections of the list keep of the pictures of their small icons, once myGlass is out of sight. */
class ShelvesKeptTest {
    private val glass = setOf(IconLook.Glass)
    private val colour = setOf(IconLook.Colour)
    private val sides = setOf(180, 126)

    @Test
    fun `one made from icons as the Home draws them stays`() {
        assertFalse(spared(IconLook.Glass, 180, glass, sides))
        assertFalse(spared(IconLook.Colour, 126, colour + glass, sides))
    }

    @Test
    fun `one of a look that is not in use goes`() {
        assertTrue(spared(IconLook.Glass, 180, colour, sides))
    }

    @Test
    fun `one made from icons of a size that the Home has no more goes`() {
        assertTrue(spared(IconLook.Colour, 150, colour, sides))
    }

    @Test
    fun `before there was a Home its sizes say nothing, and the look still does`() {
        assertFalse(spared(IconLook.Colour, 150, colour, emptySet()))
        assertTrue(spared(IconLook.Glass, 150, colour, emptySet()))
    }
}
