package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Numbers
import io.github.sirionero.myglass.search.sum
import io.github.sirionero.myglass.search.turned
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class SumsTest {
    private val italy = Numbers(Locale.ITALY)
    private val england = Numbers(Locale.UK)

    private fun sumIn(numbers: Numbers, typed: String) = sum(typed, numbers)?.let { numbers.write(it) }
    private fun turnedIn(numbers: Numbers, typed: String) = turned(typed, numbers)?.let { "${it.from} = ${numbers.write(it.amount, 6)} ${it.to}" }

    @Test
    fun `sums`() {
        assertEquals("84", sumIn(england, "12*7"))
        assertEquals("84", sumIn(england, "12 x 7 ="))
        assertEquals("14", sumIn(england, "(3+4)*2"))
        assertEquals("11", sumIn(england, "3+4*2"))
        assertEquals("1", sumIn(england, "100/3*3-99"))
        assertEquals("0.3", sumIn(england, "0.1+0.2"))
        assertEquals("1,024", sumIn(england, "2^10"))
        assertEquals("12", sumIn(england, "√16*3"))
        assertEquals("25", sumIn(england, "5²"))
        assertEquals("−2", sumIn(england, "5-7"))
        assertEquals("1", sumIn(england, "-5+6"))
    }

    @Test
    fun `a part of something, as people say it`() {
        assertEquals("12", sumIn(italy, "15% di 80"))
        assertEquals("12", sumIn(england, "15% of 80"))
        assertEquals("88", sumIn(england, "80+10%"))
        assertEquals("72", sumIn(england, "80 - 10%"))
        assertEquals("25", sumIn(italy, "100 diviso per 4"))
        assertEquals("12", sumIn(italy, "3 per 4"))
        assertEquals("9", sumIn(italy, "radice quadrata di 81"))
    }

    @Test
    fun `what is still being typed counts up to there`() {
        assertEquals("84", sumIn(england, "12*7+"))
        assertEquals("7", sumIn(england, "(3+4"))
    }

    @Test
    fun `numbers are read and written as in the country of the phone`() {
        assertEquals("5", sumIn(italy, "3,5+1,5"))
        assertEquals("1.235,5", sumIn(italy, "1.234,5+1"))
        assertEquals("1,235.5", sumIn(england, "1,234.5+1"))
        assertEquals("1.501", sumIn(italy, "1.500+1"))
        // A point is a decimal one too, unless it can only be a thousands one.
        assertEquals("2,5", sumIn(italy, "1.5+1"))
        assertEquals("1234567", italy.write(sum("1.234.566+1", italy)!!, apart = false))
        assertEquals("0,333333333333", sumIn(italy, "1/3"))
    }

    @Test
    fun `what is not a sum is left to the others`() {
        for (typed in listOf("12", "2048", "", "whatsapp", "k9", "mp3 player", "7zip", "1/0", "3+*4", "2)", "06-123456", "007", "4+", "9^9^9^9", "0^-1", "−")) {
            assertNull(typed, sum(typed, england))
        }
        // A date looks like one, as in every calculator.
        assertEquals("1,989", sumIn(england, "2024-12-23"))
        // A mobile number does not, unless somebody says that it is.
        for (typed in listOf("347-1234567", " 347/123456 ")) assertNull(typed, sum(typed, england))
        assertEquals("−1,234,220", sumIn(england, "347-1234567="))
        assertEquals("−11,998", sumIn(england, "347-12345"))
        assertEquals("−1,234,320", sumIn(england, "247-1234567"))
    }

    @Test
    fun `measures`() {
        assertEquals("3,5 km = 2,1748 mi", turnedIn(italy, "3,5 km in miglia"))
        assertEquals("20 °C = 68 °F", turnedIn(england, "20 c in f"))
        assertEquals("−40 °C = −40 °F", turnedIn(england, "-40c to f"))
        assertEquals("100 °F = 37,7778 °C", turnedIn(italy, "100 gradi fahrenheit in celsius"))
        assertEquals("5 ft 11 in = 180.34 cm", turnedIn(england, "5 ft 11 in in cm"))
        assertEquals("5 ft 11 in = 180.34 cm", turnedIn(england, "5'11\" in cm"))
        assertEquals("60 mph = 96,5606 km/h", turnedIn(italy, "60 miglia all'ora in km/h"))
        assertEquals("2 m² = 21.5278 ft²", turnedIn(england, "2 square metres in sq ft"))
        assertEquals("1.500 m = 1,5 km", turnedIn(italy, "1500 metri in km"))
        assertEquals("1 h 30 min = 90 min", turnedIn(england, "1 h 30 min in minutes"))
        assertEquals("2 GB = 2,000 MB", turnedIn(england, "2gb in mb"))
        assertEquals("100 CV = 73.5499 kW", turnedIn(england, "100 ps in kw"))
    }

    @Test
    fun `an amount alone is turned into what it is usually wanted in`() {
        assertEquals("10 km = 6.21371 mi", turnedIn(england, "10km"))
        assertEquals("180 lb = 81.6466 kg", turnedIn(england, "180 lb"))
        assertEquals("350 °F = 176,667 °C", turnedIn(italy, "350 fahrenheit"))
        // One letter may be the beginning of a word, and minutes are not turned into anything.
        for (typed in listOf("5 m", "5 c", "7 g", "20 min", "5 giga")) assertNull(typed, turned(typed, england))
    }

    @Test
    fun `what is not an amount of something is left to the others`() {
        for (typed in listOf("km", "5 km in kg", "10 km in km", "5 apples in kg", "3 cats", "-5 km in mi", "20 c 30 c in f", "wifi 5", "100 euro in dollari", "5 km in mi!")) {
            assertNull(typed, turned(typed, england))
        }
    }
}
