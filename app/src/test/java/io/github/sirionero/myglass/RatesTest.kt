package io.github.sirionero.myglass

import io.github.sirionero.myglass.ui.Ask
import io.github.sirionero.myglass.ui.Mode
import io.github.sirionero.myglass.ui.askOf
import io.github.sirionero.myglass.ui.ratesOf
import org.junit.Assert.assertEquals
import org.junit.Test

class RatesTest {
    private val fast = Mode(1080, 2424, 120f)
    private val slow = Mode(1080, 2424, 60f)

    @Test
    fun `the rates of a screen are told once each, the lowest first`() {
        assertEquals(listOf(60f, 90f, 120f), ratesOf(slow, listOf(fast, slow, Mode(1080, 2424, 90f), fast)))
    }

    @Test
    fun `a rate the screen has only at another size is not one of them`() {
        assertEquals(listOf(60f, 120f), ratesOf(fast, listOf(fast, slow, Mode(720, 1616, 144f))))
    }

    @Test
    fun `the way it works now is one of them, whatever else it says`() {
        assertEquals(listOf(120f), ratesOf(fast, emptyList()))
    }

    @Test
    fun `an adaptive screen is told to go high, and a fixed one how high`() {
        assertEquals(Ask.High, askOf(36, adaptive = true, rates = listOf(60f, 120f)))
        assertEquals(Ask.Rate(120f), askOf(36, adaptive = false, rates = listOf(60f, 90f, 120f)))
        assertEquals(Ask.Rate(60f), askOf(37, adaptive = false, rates = listOf(60f)))
    }

    @Test
    fun `Android 15 can't say which it is, and passes both on`() {
        assertEquals(Ask.High, askOf(35, adaptive = false, rates = listOf(60f, 120f)))
    }

    @Test
    fun `before Android 15 nobody listens`() {
        assertEquals(Ask.Nothing, askOf(34, adaptive = false, rates = listOf(60f, 120f)))
        assertEquals(Ask.Nothing, askOf(33, adaptive = true, rates = listOf(60f, 120f)))
    }
}
