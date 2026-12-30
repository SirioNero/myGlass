package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.LONGEST_WRITTEN
import io.github.sirionero.myglass.search.writtenIn
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale
import kotlin.random.Random

/**
 * How long an event written in words takes to be read (search/Written.kt): it is read at every letter. The machines of GitHub are not
 * phones, and share their time with others: the limits are far from what is measured, which is in the log. Texts made to be read
 * slowly, far longer than any that is read, take a time that grows as they do: nothing goes back over what it has read.
 */
class WrittenSpeedTest {
    private val now = LocalDateTime.parse(WRITTEN_AT).atZone(WRITTEN_ZONE).toInstant().toEpochMilli()

    /** The best of a few, in milliseconds: the rest of the machine is not what is measured. */
    private fun time(text: String, longest: Int = LONGEST_WRITTEN, times: Int = 5): Double = List(times) {
        val start = System.nanoTime()
        writtenIn(text, now, WRITTEN_ZONE, Locale.ITALY, longest)
        (System.nanoTime() - start) / 1e6
    }.min()

    @Test
    fun `a letter is read in the frame of a letter`() {
        val phrases = listOf(
            "dentista martedì alle 15", "riunione domani dalle 9 alle 10", "ferie dal 3 al 10 agosto", "chiamare Luca tra un'ora e mezza",
            "yoga every Monday and Thursday at 6pm", "Cena, domani, con Luca", "concerto sabato 16 gennaio 2027 ore 21", "Blade Runner 2049",
            "pilates il martedì, il giovedì e il sabato alle 18", "+39 333 1234567", "🎂 compleanno di Marco il 12",
        )
        val typed = phrases.flatMap { phrase -> phrase.indices.map { phrase.take(it + 1) } }
        repeat(30) { for (text in typed) writtenIn(text, now, WRITTEN_ZONE, Locale.ITALY) }
        val times = typed.map { time(it) }.sorted()
        println("written: one letter: %.3f ms, at most %.3f ms".format(Locale.ROOT, times[times.size / 2], times.last()))
        assertTrue("${times.last()}", times.last() < 10)
        // The longest that is read.
        val longest = ("cena domani alle 20 con Luca e Anna, ".repeat(10)).take(LONGEST_WRITTEN)
        val most = time(longest)
        println("written: $LONGEST_WRITTEN letters: %.3f ms".format(Locale.ROOT, most))
        assertTrue("$most", most < 10)
        // A longer one is not read at all.
        val pasted = "dentista martedì alle 15 ".repeat(400)
        assertNull(writtenIn(pasted, now, WRITTEN_ZONE, Locale.ITALY))
        assertTrue(time(pasted) < 1)
    }

    @Test
    fun `texts made to be read slowly take a time that grows as they do`() {
        val pieces = listOf(
            "alle ", "dalle 9 ", "dal 3 al ", "1/", "12:", "3-", "e mezza ", "meno un quarto ", "ogni lunedì e ", "il martedì e il ",
            "lunedì, ", "domani ", "tra due ore ", "tra due ore e venti ", "per due ore ", "Ruby ", "Friday ", "next ", "the 3rd of ",
            "via ", "🎂", "\u202B", "\u200D", "  ", "a.", "x", "9", "ْ", "e̊",
        )
        val words = listOf(
            "alle", "dalle", "e", "mezza", "meno", "un", "quarto", "il", "la", "lunedì", "domani", "ogni", "tra", "due", "ore", "3", "12/1",
            "15:30", "-", ",", "al", "agosto", "per", "settimane", "next", "Friday", "at", "pm", "5th", "of", "the", "month", "del", "mese",
            "dal", "fino", "tutti", "i", "giorni", "every", "other", "week", "from", "to", "noon", "mezzanotte", "sera", "notte", "'", ".",
        )
        val random = Random(7)
        val texts = pieces.map { it.repeat(100_000 / it.length) } + List(3) { List(20_000) { words[random.nextInt(words.size)] }.joinToString(" ") }
        for (text in texts) writtenIn(text.take(10_000), now, WRITTEN_ZONE, Locale.ITALY, Int.MAX_VALUE)
        var slowest = 0.0
        for (text in texts) {
            val took = time(text, Int.MAX_VALUE, times = 2)
            slowest = maxOf(slowest, took)
            assertTrue("«${text.take(30)}…»: $took ms", took < 2_000)
        }
        println("written: ${texts.size} texts of 100000 letters, the slowest in %.0f ms".format(Locale.ROOT, slowest))
        // What is left after a day is gone through once too: ten times as long is about ten times the time («domani - - - …»). So is
        // where what is said ends after the minutes of the hours, found once for all of them («tra due ore e venti …», with no sign).
        for ((first, piece) in listOf("domani " to "- ", "domani " to ", ", "" to "tra due ore e venti ")) {
            val short = first + piece.repeat(10_000 / piece.length)
            val long = first + piece.repeat(100_000 / piece.length)
            repeat(3) {
                time(short, Int.MAX_VALUE, times = 1)
                time(long, Int.MAX_VALUE, times = 1)
            }
            val once = time(short, Int.MAX_VALUE)
            val ten = time(long, Int.MAX_VALUE)
            println("written: «$first$piece…» of 10000 letters in %.1f ms, of 100000 in %.1f ms".format(Locale.ROOT, once, ten))
            assertTrue("«$first$piece…»: $once ms, ten times as long $ten ms", ten < 30 * once + 50)
        }
    }
}
