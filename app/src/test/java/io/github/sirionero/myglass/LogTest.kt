package io.github.sirionero.myglass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What goes into the log of the phone, which is what somebody sends to be helped. */
class LogTest {
    /**
     * The words of an error with a file have a piece of the file, or its name. In those of the user there are names of
     * people and addresses of sites, that the ids of the shortcuts have, what the widgets say and which apps are opened:
     * of those errors the log has the kind alone, and so it has of all that the search does without: it reads files, contacts
     * and conversations. Whole, with where they come from, there are only those that have nothing of the user: what Android
     * and the widgets of other apps throw.
     */
    @Test
    fun `an error goes into the log whole only where it has nothing of the user`() {
        val whole = Regex("""\bLog\.[a-z]\(.*, \w+\)""")
        val found = File("src/main/java").walk().filter { it.extension == "kt" }.filter { file -> file.useLines { lines -> lines.any(whole::containsMatchIn) } }
        assertEquals(setOf("Apps.kt", "GuestView.kt", "Guests.kt"), found.map { it.name }.toSet())
    }

    /**
     * The kind of an error is the name of its class, and in a release too it says what went wrong: R8 gives the classes names
     * of a few letters, and "The copy can't be read: bm1" says nothing to anybody. So all that can be thrown keeps its name,
     * by the rules of myGlass, which the release reads. In the release, look-copy finds it so in the log.
     */
    @Test
    fun `the kind of an error has its name in a release too`() {
        val rules = File("proguard-rules.pro").readLines().map { it.trim() }
        assertTrue(rules.contains("-keepnames class * extends java.lang.Throwable"))
        val release = File("build.gradle.kts").readText().substringAfter("release {").substringBefore("}")
        assertTrue(release.contains("""proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")"""))
    }
}
