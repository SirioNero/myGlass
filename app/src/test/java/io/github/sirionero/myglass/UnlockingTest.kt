package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.Unlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The list, for who has asked there for the private space, while Android asks for the lock of the phone. */
class UnlockingTest {
    private var now = 5_000L
    private val unlocking = Unlocking { now }

    @Test
    fun `it stays while Android asks for the lock on a page of its own, and is there after it`() {
        unlocking.asks()
        now += 800
        assertTrue(unlocking.stays(closed = true, presses = 3))
        now += 60_000
        assertFalse("nobody has pressed the button of the Home", unlocking.goes(presses = 3))
    }

    @Test
    fun `who goes to the Home from that page finds the Home`() {
        unlocking.asks()
        assertTrue(unlocking.stays(closed = true, presses = 3))
        assertTrue(unlocking.goes(presses = 4))
        assertFalse("and it goes once", unlocking.goes(presses = 5))
    }

    @Test
    fun `whatever else stops the Home takes it away`() {
        assertFalse("the screen has gone off", unlocking.stays(closed = true, presses = 0))
        assertFalse(unlocking.goes(presses = 1))
        // Asked over the Home, which has only stood still meanwhile: the one that comes next is an app, or the screen.
        unlocking.asks()
        assertFalse(unlocking.goes(presses = 0))
        now += 1_000
        assertFalse(unlocking.stays(closed = true, presses = 0))
    }

    @Test
    fun `so does what comes once the space is open, or long after it was asked for`() {
        unlocking.asks()
        now += 1_000
        assertFalse("it had no lock to ask for, and this is one of its apps", unlocking.stays(closed = false, presses = 0))
        unlocking.asks()
        now += 20_000
        assertFalse("Android has asked nothing", unlocking.stays(closed = true, presses = 0))
    }
}
