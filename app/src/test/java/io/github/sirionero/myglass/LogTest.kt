package io.github.sirionero.myglass

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** What goes into the log of the phone, which is what somebody sends to be helped. */
class LogTest {
    /**
     * The words of an error with a file have a piece of the file, or its name. In those of the user there are names of
     * people and addresses of sites, that the ids of the shortcuts have, what the widgets say and which apps are opened:
     * of those errors the log has the kind alone. Whole, with where they come from, there are only those that have nothing
     * of the user: what Android and the widgets of other apps throw, and what the search makes of the apps and of the list
     * of F-Droid.
     */
    @Test
    fun `an error goes into the log whole only where it has nothing of the user`() {
        val whole = Regex("""\bLog\.[a-z]\(.*, \w+\)""")
        val found = File("src/main/java").walk().filter { it.extension == "kt" }.filter { file -> file.useLines { lines -> lines.any(whole::containsMatchIn) } }
        assertEquals(setOf("Apps.kt", "GuestView.kt", "Guests.kt", "Search.kt"), found.map { it.name }.toSet())
    }
}
