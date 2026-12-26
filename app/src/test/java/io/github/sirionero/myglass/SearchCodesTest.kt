package io.github.sirionero.myglass

import io.github.sirionero.myglass.notices.Line
import io.github.sirionero.myglass.notices.Note
import io.github.sirionero.myglass.notices.written
import io.github.sirionero.myglass.search.CODE_WAITS
import io.github.sirionero.myglass.search.Message
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.Writer
import io.github.sirionero.myglass.search.find
import io.github.sirionero.myglass.search.hasCode
import io.github.sirionero.myglass.search.waits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What came with a code waits three hours before the search shows it, where Android doesn't do it itself. Nobody here is anybody. */
class SearchCodesTest {
    @Test
    fun `four to eight digits are a code, also in groups, and so is a word of letters and digits`() {
        for (said in listOf(
            "Il codice della banca è 482913",
            "Codice: 4829. Non darlo a nessuno",
            "Your code is 482 913",
            "PIN 48-29-13",
            "Il tuo codice:48291375",
            "G-482913 è il tuo codice di verifica",
            "Usa YDT-456 per entrare",
            "Codice AB12CD",
            "验证码：482913",
            "Codice ٤٨٢٩١٣",
            "Il codice è 482 913.",
            "Scade il 26/12/2026",
        )) assertTrue(said, hasCode(said))
    }

    @Test
    fun `fewer digits, amounts and times, and words without digits are not`() {
        for (said in listOf(
            "Ci vediamo al molo alle 10:30",
            "Sono 1.250,00 euro",
            "Porta le vele nuove",
            "Ho 3 gatti e 2 cani",
            "Il 26/12 al molo",
            "Con il 4G non si sente",
            "Prendi il treno delle 9",
            "Un codice nove cifre 123456789 è un'altra cosa",
            "",
        )) assertFalse(said, hasCode(said))
    }

    @Test
    fun `what came with a code waits three hours from when it came, and what the person wrote never does`() {
        val code = "Il codice è 482913"
        val now = 10 * CODE_WAITS
        assertTrue("just come", waits(code, now, mine = false, now = now))
        assertTrue("a moment before the three hours", waits(code, now - CODE_WAITS + 1, mine = false, now = now))
        assertFalse("three hours after", waits(code, now - CODE_WAITS, mine = false, now = now))
        assertTrue("a clock that was put back", waits(code, now + 60_000, mine = false, now = now))
        assertFalse("written here", waits(code, now, mine = true, now = now))
        assertFalse("without a code", waits("Ci vediamo al molo", now, mine = false, now = now))
    }

    private val bank = Writer("BancaProva")
    private val now = 10 * CODE_WAITS
    private val texts = listOf(
        Message(4, bank, "Il codice della banca è 482913", now - 60_000, mine = false),
        Message(3, bank, "Il codice per la carta è 551234", now - 2 * CODE_WAITS, mine = false),
        Message(2, bank, "La banca è chiusa domani", now - 120_000, mine = false),
        Message(1, bank, "Il codice della banca 771234 te lo mando io", now - 180_000, mine = true),
    )

    @Test
    fun `a text message with a code is not found until its three hours have gone, and with Android to do it, it is`() {
        assertEquals(listOf(3L, 2L, 1L), texts.find(Wanted("banca"), 10, now = now).map { it.message.id })
        assertEquals(listOf(4L, 3L, 2L, 1L), texts.find(Wanted("banca"), 10, now = now + CODE_WAITS).map { it.message.id })
        assertEquals("Android keeps them", listOf(4L, 3L, 2L, 1L), texts.find(Wanted("banca"), 10).map { it.message.id })
        assertEquals("a code is not found by itself either", emptyList<Long>(), texts.find(Wanted("482913"), 10, now = now).map { it.message.id })
    }

    @Test
    fun `in a notification the line with a code waits, and an older one that has what is looked for is shown`() {
        val note = Note("bank", "org.example.chat#0", now, true)
        val lines = listOf(Line("Banca Prova", "La banca apre alle nove", now - 600_000), Line("Banca Prova", "Il codice della banca è 482913", now - 60_000))
        val notice = listOf(written(note, null, "Banca Prova", lines, emptyList(), null, null)!!)
        assertEquals(listOf("La banca apre alle nove"), notice.find(Wanted("banca"), 10, opens = true, now = now).map { it.line.said })
        assertEquals(listOf("Il codice della banca è 482913"), notice.find(Wanted("banca"), 10, opens = true).map { it.line.said })
        assertEquals(emptyList<String>(), notice.find(Wanted("codice"), 10, opens = true, now = now).map { it.line.said })
        val answered = listOf(written(note, null, "Banca Prova", listOf(Line(null, "Il codice 482913 non è arrivato", now - 60_000, mine = true)), emptyList(), null, null)!!)
        assertEquals("written by the person", 1, answered.find(Wanted("codice"), 10, opens = true, now = now).size)
    }
}
