package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.ofOtherLooks
import io.github.sirionero.myglass.theme.IconLook
import org.junit.Assert.assertEquals
import org.junit.Test

class IconsKeptTest {
    private val phone = "org.phone/org.phone.Main#0"
    private val notes = "org.notes/org.notes.Start#0"

    @Test
    fun `off the screen only the icons of the look in use stay`() {
        val names = listOf("$phone|Colour|180", "$phone|Glass|180", "$notes|Glass|126", "$notes|Colour|126")
        assertEquals(listOf("$phone|Colour|180", "$notes|Colour|126"), ofOtherLooks(names, IconLook.Glass, after = 1))
        assertEquals(listOf("$phone|Glass|180", "$notes|Glass|126"), ofOtherLooks(names, IconLook.Colour, after = 1))
    }

    @Test
    fun `an icon cut to another shape says its look one place earlier`() {
        val names = listOf("$phone|Colour|180|Circle", "$phone|Glass|180|Circle", "$notes|Glass|126|Drop")
        assertEquals(listOf("$phone|Colour|180|Circle"), ofOtherLooks(names, IconLook.Glass, after = 2))
    }

    @Test
    fun `with one look in use nothing goes`() {
        val names = listOf("$phone|Glass|180", "$notes|Glass|126", "$notes|Glass|180")
        assertEquals(emptyList<String>(), ofOtherLooks(names, IconLook.Glass, after = 1))
    }

    @Test
    fun `a name that says no look goes`() {
        assertEquals(listOf("180"), ofOtherLooks(listOf("180", "$phone|Glass|180"), IconLook.Glass, after = 1))
    }
}
