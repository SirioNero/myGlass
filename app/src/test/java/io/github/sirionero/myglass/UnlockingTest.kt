package io.github.sirionero.myglass

import io.github.sirionero.myglass.home.Unlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The list, or the search, for who has asked there for the private space, while Android asks for the lock of the phone. */
class UnlockingTest {
    private var now = 5_000L
    private var asked: Long? = null
    private val unlocking = Unlocking({ asked }) { now }

    /** As Apps.openSpace says it, for its row in the list, for the list from A to Z and for the search alike. */
    private fun ask() {
        asked = now
    }

    @Test
    fun `it stays while Android asks for the lock on a page of its own, and is there after it`() {
        ask()
        now += 800
        assertTrue(unlocking.stays(closed = true, presses = 3, lit = true))
        // Who gives the lock is back in ten seconds, or fewer.
        now += 10_000
        assertFalse("nobody has pressed the button of the Home", unlocking.goes(presses = 3))
    }

    @Test
    fun `the lock given quickly finds the list, and what is opened from the space that it opened takes it away`() {
        ask()
        now += 600
        assertTrue(unlocking.stays(closed = true, presses = 3, lit = true))
        now += 1_500
        assertFalse(unlocking.goes(presses = 3))
        // Still within the time that a question is waited for: an app of the space, which is open now.
        now += 2_000
        assertFalse(unlocking.stays(closed = false, presses = 3, lit = true))
    }

    @Test
    fun `who comes back after two minutes finds the Home`() {
        ask()
        now += 800
        assertTrue(unlocking.stays(closed = true, presses = 3, lit = true))
        now += 120_000
        assertTrue("whoever gives the lock is back long before", unlocking.goes(presses = 3))
        assertFalse("and it goes once", unlocking.goes(presses = 3))
    }

    @Test
    fun `the screen that goes off while Android asks for the lock takes it away`() {
        // Over the Home, which has only stood still: the screen going off is what stops it.
        ask()
        now += 3_000
        assertFalse(unlocking.stays(closed = true, presses = 3, lit = false))
        assertFalse(unlocking.goes(presses = 3))
        // On a page of its own, which stopped the Home with the screen on: off with it, and on again five minutes later.
        ask()
        now += 800
        assertTrue(unlocking.stays(closed = true, presses = 3, lit = true))
        now += 300_000
        assertTrue(unlocking.goes(presses = 3))
    }

    @Test
    fun `a call that comes while Android asks for the lock is the Home once it is over`() {
        ask()
        now += 4_000
        // Nothing tells the page of the call from that of the lock, which stops the Home as it does.
        assertTrue(unlocking.stays(closed = true, presses = 3, lit = true))
        now += 90_000
        assertTrue(unlocking.goes(presses = 3))
        // A call of a few seconds is not told from the lock given slowly: the list is there (difetti.md).
        ask()
        now += 4_000
        assertTrue(unlocking.stays(closed = true, presses = 3, lit = true))
        now += 30_000
        assertFalse(unlocking.goes(presses = 3))
    }

    @Test
    fun `who goes to the Home from that page finds the Home`() {
        ask()
        assertTrue(unlocking.stays(closed = true, presses = 3, lit = true))
        assertTrue(unlocking.goes(presses = 4))
        assertFalse("and it goes once", unlocking.goes(presses = 5))
    }

    @Test
    fun `whatever else stops the Home takes it away`() {
        assertFalse("the screen has gone off", unlocking.stays(closed = true, presses = 0, lit = false))
        assertFalse(unlocking.goes(presses = 1))
        // Asked over the Home, which has only stood still meanwhile: the one that comes next is an app, or the screen.
        ask()
        assertFalse(unlocking.goes(presses = 0))
        now += 1_000
        assertFalse(unlocking.stays(closed = true, presses = 0, lit = true))
    }

    @Test
    fun `so does what comes once the space is open, or long after it was asked for`() {
        ask()
        now += 1_000
        assertFalse("it had no lock to ask for, and this is one of its apps", unlocking.stays(closed = false, presses = 0, lit = true))
        ask()
        now += 20_000
        assertFalse("Android has asked nothing", unlocking.stays(closed = true, presses = 0, lit = true))
    }

    @Test
    fun `asked again once the Home was in front, it is waited for again`() {
        ask()
        assertFalse(unlocking.goes(presses = 0))
        now += 3_000
        ask()
        now += 500
        assertTrue("from the list from A to Z, or the search, after the row", unlocking.stays(closed = true, presses = 0, lit = true))
    }

    @Test
    fun `the second question is waited for from when the Home goes for it, and not for the first`() {
        ask()
        now += 800
        assertTrue(unlocking.stays(closed = true, presses = 3, lit = true))
        now += 120_000
        assertTrue(unlocking.goes(presses = 3))
        now += 5_000
        ask()
        now += 700
        assertTrue(unlocking.stays(closed = true, presses = 3, lit = true))
        now += 10_000
        assertFalse("a minute is counted from when the Home went this time", unlocking.goes(presses = 3))
    }

    @Test
    fun `nor is the list kept for a question that Android did not take`() {
        ask()
        asked = null
        now += 500
        assertFalse(unlocking.stays(closed = true, presses = 0, lit = true))
    }
}
