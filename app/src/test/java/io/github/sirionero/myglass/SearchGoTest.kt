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

    /** What Go opens when these are found, in the order in which they came. */
    private fun goes(vararg found: Section<Found>) = firstOf(emptyList(), found.toList(), all = true) { it.byGo }?.id
    private val web = Section(Group.Web, listOf(Found.Web("onde")))

    @Test
    fun `Go opens nothing that plays, nor what is under it`() {
        val voice = file("Onde.ogg", "audio/ogg")
        val text = file("Onde.txt", "text/plain")
        assertEquals(null, goes(web, Section(Group.Files, listOf(voice, text))))
        assertEquals(text.id, goes(web, Section(Group.Files, listOf(text, voice))))
        assertEquals("web", goes(web))
    }

    @Test
    fun `with a song at the top Go opens nothing`() {
        val song = Tags().song("onde.mp3", download, "Onde corte", "Zufoli", null)
        val music = Section(Group.Music, listOf(Found.Tune(Filed(1, "onde.mp3", download, "audio/mpeg", 0, 2, song), song)))
        val files = Section(Group.Files, listOf(file("Onde.txt", "text/plain")))
        assertEquals(null, goes(files, web, music))
        assertEquals(null, goes(web, music))
        // What is over the songs it does open.
        val people = Section(Group.People, listOf(Found.Call("123456")))
        assertEquals("call", goes(files, web, music, people))
        assertEquals("sum", firstOf(listOf(Section(Group.Sums, listOf(Found.Sum("1+1", "2", "2")))), listOf(music, web), all = true) { it.byGo }?.id)
    }
}
