package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Filed
import io.github.sirionero.myglass.search.Folder
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.Tags
import io.github.sirionero.myglass.search.byGo
import io.github.sirionero.myglass.search.firstOf
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which of the rows "Go" on the keyboard may open, as they are in the app. */
class SearchGoTest {
    private val download = Folder("external_primary", "Download/")
    private fun file(name: String, type: String) = Found.Document(Filed(name.hashCode().toLong(), name, download, type, 0))

    @Test
    fun `Go opens nothing that plays`() {
        val files = Section(Group.Files, listOf(file("Voce.ogg", "audio/ogg"), file("Canzone.mp3", "audio/mpeg"), file("Testo.txt", "text/plain")))
        val web = Section(Group.Web, listOf(Found.Web("canzone")))
        assertEquals(file("Testo.txt", "text/plain").id, firstOf(emptyList(), listOf(files, web), all = true) { it.byGo }?.id)
        val songs = Section(Group.Files, files.rows.take(2))
        assertEquals("web", firstOf(emptyList(), listOf(songs, web), all = true) { it.byGo }?.id)
        assertEquals(null, firstOf(emptyList(), listOf(songs), all = true) { it.byGo })
    }

    @Test
    fun `Go passes over a song to what comes after it`() {
        val song = Tags().song("onde.mp3", download, "Onde corte", "Zufoli", null)
        val music = Section(Group.Music, listOf(Found.Tune(Filed(1, "onde.mp3", download, "audio/mpeg", 0, 2, song), song)))
        val files = Section(Group.Files, listOf(file("Onde.txt", "text/plain")))
        val web = Section(Group.Web, listOf(Found.Web("onde")))
        assertEquals(files.rows.first().id, firstOf(emptyList(), listOf(music, files, web), all = true) { it.byGo }?.id)
        assertEquals("web", firstOf(emptyList(), listOf(music, web), all = true) { it.byGo }?.id)
    }
}
