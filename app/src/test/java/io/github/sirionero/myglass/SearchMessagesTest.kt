package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.ByNumber
import io.github.sirionero.myglass.search.InMessages
import io.github.sirionero.myglass.search.Message
import io.github.sirionero.myglass.search.Person
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.Writer
import io.github.sirionero.myglass.search.find
import io.github.sirionero.myglass.search.inMessages
import io.github.sirionero.myglass.search.named
import io.github.sirionero.myglass.search.numberKey
import io.github.sirionero.myglass.search.pieceOf
import io.github.sirionero.myglass.search.wordsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The text messages: what is found in them, and what a row says of one. Nobody here is anybody. */
class SearchMessagesTest {
    private val ada = Writer("+390551234567")
    private val bank = Writer("BancaProva")
    private val short = Writer("48382")

    /** The newest first, as Android is asked for them. */
    private val messages = listOf(
        message(9, ada, "Ci vediamo al molo dopo la regata"),
        message(8, bank, "Il suo estratto conto è pronto"),
        message(7, ada, "Arrivo alle nove, al molo vecchio", mine = true),
        message(6, short, "Il pacco è arrivato: l’ufficio è aperto fino alle 18"),
        message(5, ada, "La macchina è dal carrozziere"),
        message(4, bank, "Nuova carta spedita: attivala sull’app"),
    )

    private fun message(id: Long, who: Writer, said: String, mine: Boolean = false) = Message(id, who, said, 1000 + id, mine)

    private val people = ByNumber(listOf(Person(1, "one", "Ada Prova", "Adina", "Molo Vecchio", listOf("333 7654321", "055 1234567"), null)).named())

    private fun found(typed: String, most: Int = 10) = messages.find(Wanted(typed), most, people)
    private fun ids(typed: String, most: Int = 10) = found(typed, most).map { it.message.id }

    @Test
    fun `every word that is typed begins one of the message, and the newest is first`() {
        assertEquals(listOf(9L, 7L), ids("molo"))
        assertEquals(listOf(9L), ids("molo", most = 1))
        assertEquals(listOf(7L), ids("molo vec"))
        assertEquals("in whatever order", listOf(7L), ids("nove arriv"))
        assertEquals("without accents, capitals and signs", listOf(8L), ids("E PRONTO"))
        assertEquals("also after an apostrophe", listOf(6L), ids("ufficio"))
        assertEquals("not in the middle of a word", emptyList<Long>(), ids("rrivo"))
        assertEquals("nor in another message", emptyList<Long>(), ids("regata nove"))
    }

    @Test
    fun `no mistake is forgiven, as something always looks like what was typed`() {
        for (typed in listOf("regatta", "molto", "mollo", "pacchi", "carozziere")) assertEquals(typed, emptyList<Long>(), ids(typed))
    }

    @Test
    fun `the little words don't count, and three letters are needed without them`() {
        assertEquals(listOf(9L), ids("dopo la regata"))
        assertEquals(listOf(9L), ids("la regata del molo"))
        assertEquals("one alone is only on its way", listOf(9L, 7L), ids("il molo"))
        for (typed in listOf("", " ", "m", "mo", "il m", "al mo", "la l", ".,;")) {
            assertFalse(typed, Wanted(typed).inMessages)
            assertEquals(typed, emptyList<Long>(), ids(typed))
        }
        for (typed in listOf("mol", "il mol", "48382")) assertTrue(typed, Wanted(typed).inMessages)
    }

    @Test
    fun `with little words only, the last is the start of another`() {
        val some = listOf(message(3, ada, "Per favore, dal molo"), message(2, ada, "Serve il permesso per il porto"), message(1, ada, "Dalie e perle"))
        fun of(typed: String) = some.find(Wanted(typed), 10).map { it.message.id }
        assertEquals("not each message that has it", listOf(2L, 1L), of("per"))
        assertEquals(listOf(1L), of("dal"))
        assertEquals(listOf(2L, 1L), of("di per"))
        assertEquals("the word that was meant is in sight, and not the little one before it", "…prima: serve il permesso", piece("Per dirtelo prima: serve il permesso", "per"))
        // With another word it may be whatever begins so, or what somebody is still typing would go and come back.
        for (typed in listOf("favore", "favore d", "favore da", "favore dal", "favore dal m")) assertEquals(typed, listOf(3L), of(typed))
    }

    @Test
    fun `a message is found by who wrote it, by name or by number`() {
        assertEquals(listOf(9L, 7L, 5L), ids("ada"))
        assertEquals(listOf(9L, 7L, 5L), ids("ada pro"))
        assertEquals(listOf(8L, 4L), ids("bancap"))
        assertEquals(listOf(6L), ids("48382"))
        // As it is written in Android's list, without the prefix, and with the signs that people write in a number.
        for (typed in listOf("+390551234567", "0551234567", "055 1234567", "055 12345", "1234567")) assertEquals(typed, listOf(9L, 7L, 5L), ids(typed))
        val without = listOf(message(1, Writer("055 1234567"), "Ci vediamo al molo"))
        for (typed in listOf("+39 055 1234567", "00390551234567", "0551234567")) assertEquals("known without the prefix: $typed", 1, without.find(Wanted(typed), 10).size)
        for (typed in listOf("+39 055 1234568", "390551234")) assertEquals("another one: $typed", 0, without.find(Wanted(typed), 10).size)
        assertEquals("a few digits are a year or an amount", emptyList<Long>(), ids("2345"))
        assertEquals("only by the name that the row shows", emptyList<Long>(), ids("adina"))
        assertEquals("and by what is written there, but not by the company", listOf(7L), ids("vecchio"))
        assertEquals("nobody has said that the contacts may be read", emptyList<Long>(), messages.find(Wanted("ada"), 10).map { it.message.id })
    }

    @Test
    fun `it is by who wrote it only when nothing that was typed is left for the words`() {
        fun byWho(typed: String) = found(typed).map { it.said.byWho }
        assertEquals(listOf(true, true, true), byWho("ada"))
        assertEquals(listOf(true, true, true), byWho("0551234567"))
        assertEquals(listOf(false), byWho("ada regata"))
        assertEquals(listOf(false, false), byWho("molo"))
        // A word that is in both is in the name.
        val both = listOf(message(1, bank, "BancaProva: nuovo accesso"))
        assertTrue(both.find(Wanted("bancaprova"), 10).single().said.byWho)
    }

    @Test
    fun `a row says who, when, and whether it was written here`() {
        val (first, second) = found("molo")
        assertEquals("Ada Prova", first.said.who)
        assertEquals(1009L, first.said.time)
        assertFalse(first.said.mine)
        assertTrue(second.said.mine)
        assertEquals("one", first.person?.key)
        val stranger = messages.find(Wanted("molo"), 1).single()
        assertEquals("+390551234567", stranger.said.who)
        assertNull(stranger.person)
    }

    @Test
    fun `a number without a name is written as it is here, and is still the one that is answered`() {
        val row = messages.find(Wanted("molo"), 1, shown = { it.chunked(3).joinToString(" ") }).single()
        assertEquals("+39 055 123 456 7", row.said.who)
        assertEquals("+390551234567", row.message.who.number)
        assertEquals("a name stays as it is", "Ada Prova", messages.find(Wanted("molo"), 1, people, shown = { "" }).single().said.who)
    }

    @Test
    fun `the same number is written in many ways`() {
        val one = numberKey("+39 055 123 4567")
        for (other in listOf("+390551234567", "0551234567", "055-1234567", "(055) 1234567", "0039 0551234567", "055.123.4567", "٠٥٥١٢٣٤٥٦٧", "551234567")) assertEquals(other, one, numberKey(other))
        for (other in listOf("+39 055 123 4568", "51234567", "1234567", "+39 055 123 456", "", "Ada")) assertNotEquals(other, one, numberKey(other))
        // The last nine are enough, and with fewer all of them have to be the same.
        assertEquals(numberKey("+41 551234567"), numberKey("551234567"))
        assertNotEquals(numberKey("12345678"), numberKey("+39 12345678"))
        assertEquals(numberKey("48382"), numberKey("48 382"))
        assertNotEquals(numberKey("48382"), numberKey("348382"))
        // What has letters in it is a name, also with digits.
        assertEquals(numberKey("BancaProva"), numberKey("bancaprova "))
        assertNotEquals(numberKey("Prova24"), numberKey("24"))
        assertNotEquals(numberKey("-"), numberKey("+"))
    }

    private fun piece(said: String, typed: String) = pieceOf(said, InMessages(Wanted(typed)))

    @Test
    fun `the piece of a message has the first word that was looked for in sight`() {
        val long = "Domani mattina passo a prendere le chiavi dal fornaio, poi andiamo alla regata"
        assertEquals("near the start it is all there", long, piece(long, "passo"))
        assertEquals("…a prendere le chiavi dal fornaio, poi andiamo alla regata", piece(long, "chiavi"))
        assertEquals("the first of them, wherever it was typed", "…a prendere le chiavi dal fornaio, poi andiamo alla regata", piece(long, "regata chiavi"))
        assertEquals("the little words are no reason to begin anywhere", "…poi andiamo alla regata", piece(long, "le regata"))
        // By who wrote it: from the start.
        assertEquals(long, piece(long, "ada"))
        assertEquals("", piece("", "ada"))
        assertEquals("a short one is all in sight", "Le chiavi sono dal fornaio", piece("Le chiavi sono dal fornaio", "fornaio"))
        // Where nothing ends near it, right from it.
        assertEquals("…regata", piece("x".repeat(60) + "@regata", "regata"))
        assertEquals("…Perché no", piece("Dimmelo quando arrivi. " + "!".repeat(30) + "Perché no", "perche"))
    }

    @Test
    fun `wherever the word is, it is at the start of the piece or a little after it`() {
        val words = "Uno due tre quattro cinque sei sette otto nove dieci undici dodici tredici quattordici quindici sedici diciassette diciotto diciannove venti".split(" ")
        for (word in words) {
            val piece = piece(words.joinToString(" "), word)
            val at = piece.indexOf(word)
            assertTrue("$word: $piece", at in 0..19)
            assertTrue("$word: $piece", piece.startsWith("Uno") || piece.startsWith("…") && piece[1].isLetter())
            assertTrue(" $word".lowercase() in wordsOf(piece))
        }
    }

    @Test
    fun `an accent by itself, an emoji or a long message do no harm to the piece`() {
        assertEquals("…da casa e poi il caffe\u0300 al molo", piece("Prima passiamo da casa e poi il caffe\u0300 al molo", "caffè"))
        val moons = "\uD83C\uDF19".repeat(20)
        assertEquals("…regata $moons", piece("$moons regata $moons", "regata"))
        val endless = piece("regata " + "\uD83C\uDF19".repeat(400), "regata")
        assertTrue("${endless.length}", endless.length <= 160 && !endless.last().isHighSurrogate())
    }

    @Test
    fun `a search that is not needed any more stops`() {
        var asked = 0
        assertTrue(runCatching { messages.find(Wanted("molo"), 10) { asked++; error("stop") } }.isFailure)
        assertEquals(1, asked)
    }
}
