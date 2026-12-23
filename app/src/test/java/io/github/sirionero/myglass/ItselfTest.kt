package io.github.sirionero.myglass

import io.github.sirionero.myglass.apps.firstApps
import io.github.sirionero.myglass.apps.isIconOf
import io.github.sirionero.myglass.apps.plainText
import io.github.sirionero.myglass.apps.rank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** myGlass among the apps: its own icon is told from the others, and it is not put on the first Home by itself. */
class ItselfTest {
    private val release = "io.github.sirionero.myglass"
    private val debug = "$release.dev"

    /** Both builds have the same class: only the package tells them apart. */
    private fun icon(packageName: String, profile: Int = 0) = "$packageName/$release.MainActivity#$profile"

    @Test
    fun `its own icon is the one of its whole package, in its profile`() {
        assertTrue(isIconOf(icon(release), release, 0))
        assertTrue(isIconOf(icon(debug), debug, 0))
        // Installed side by side, each of the two builds is another app to the other.
        assertFalse(isIconOf(icon(debug), release, 0))
        assertFalse(isIconOf(icon(release), debug, 0))
        // In the work profile it is another installation, with its own settings: it opens as any other app does.
        assertFalse(isIconOf(icon(release, 10), release, 0))
        assertTrue(isIconOf(icon(release, 10), release, 10))
        // A profile whose number only ends like this one's.
        assertFalse(isIconOf(icon(release, 110), release, 10))
        assertFalse(isIconOf("org.other/$release.MainActivity#0", release, 0))
    }

    @Test
    fun `without a profile, every icon of the package is its own`() {
        assertTrue(isIconOf(icon(release), release))
        assertTrue(isIconOf(icon(release, 10), release))
        assertFalse(isIconOf(icon(debug), release))
        assertFalse(isIconOf("org.other/.Main#0", release))
    }

    @Test
    fun `the first Home has the first eight apps that are not in its dock`() {
        val all = ('a'..'m').map { "org.$it/.Main#0" }
        val dock = listOf(all[1], all[4])
        val first = firstApps(all, dock, release) { it }
        assertEquals(8, first.size)
        assertEquals(all.filter { it !in dock }.take(8), first)
    }

    @Test
    fun `myGlass is not put on the first Home by itself, in any profile`() {
        // In alphabetical order it would be among the first eight.
        val all = listOf("org.a/.Main#0", "org.b/.Main#0", icon(release), icon(release, 10), icon(debug)) + ('c'..'k').map { "org.$it/.Main#0" }
        val first = firstApps(all, emptyList(), release) { it }
        assertEquals(8, first.size)
        assertTrue(first.none { isIconOf(it, release) })
        // The other build is another app, and takes its place like the others.
        assertEquals(listOf("org.a/.Main#0", "org.b/.Main#0", icon(debug), "org.c/.Main#0"), first.take(4))
        assertEquals("with fewer apps than places", listOf("org.a/.Main#0"), firstApps(listOf(icon(release), "org.a/.Main#0"), emptyList(), release) { it })
    }

    @Test
    fun `searching finds myGlass by its name`() {
        val label = plainText("myGlass")
        assertEquals(0, rank(label, plainText("my")))
        assertEquals(0, rank(label, plainText("MYGLASS")))
        assertNotNull(rank(label, plainText("glass")))
        assertEquals(0, rank(plainText("myGlass Dev"), plainText("myg")))
    }
}
