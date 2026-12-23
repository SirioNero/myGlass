package io.github.sirionero.myglass

import io.github.sirionero.myglass.ui.paragraphs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class LicensesTest {
    private val folder = File("src/main/assets/licenses")
    private fun words(text: String) = text.split(Regex("\\s+")).filter { it.isNotEmpty() }

    @Test
    fun `the app carries the whole licenses`() {
        assertEquals(File("../LICENSE").readText(), folder.resolve("AGPL-3.0.txt").readText())
        assertEquals(File("../licenses/Inter-OFL.txt").readText(), folder.resolve("OFL-1.1.txt").readText())
        // As apache.org gives it.
        val hash = MessageDigest.getInstance("SHA-256").digest(folder.resolve("Apache-2.0.txt").readBytes()).joinToString("") { "%02x".format(it) }
        assertEquals("cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30", hash)
    }

    @Test
    fun `no word is lost on a narrow screen`() {
        val files = folder.listFiles().orEmpty()
        assertEquals(3, files.size)
        for (file in files) {
            val cut = paragraphs(file.readText())
            assertEquals(file.name, words(file.readText()), words(cut.joinToString("\n")))
            // Small enough to be laid out one at a time while the text scrolls.
            assertTrue(file.name, cut.all { it.length < 2500 })
        }
    }

    @Test
    fun `lines are joined, titles are not`() {
        val text = "    A TITLE\n  Version 1\n\n  The first line of a paragraph, which goes on for a while and\nends here.\n\n\n----\nLast"
        assertEquals(listOf("A TITLE\nVersion 1", "The first line of a paragraph, which goes on for a while and ends here.", "----\nLast"), paragraphs(text))
    }
}
