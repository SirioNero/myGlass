package io.github.sirionero.myglass

import io.github.sirionero.myglass.ui.Binks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

class BinksTest {
    private val letters = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"

    private fun sha256(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    /** Bech32: what is before the last 1, and the groups of five bits after it. */
    private fun bech32(text: String): Pair<String, List<Int>> {
        val at = text.lastIndexOf('1')
        val groups = text.substring(at + 1).map { letter -> letters.indexOf(letter).also { assertTrue("$letter is not a letter of bech32", it >= 0) } }
        return text.substring(0, at) to groups
    }

    @Test
    fun `they are the ones that were given, to the last letter`() {
        // Of the address and of the offer as they came, in a file: nobody types them, nor changes a letter of them.
        assertEquals("0af0291e989be7a6d61d55071f2d667ff640f2f07d9d3f8f455a6f81af8645df", sha256(Binks.BITCOIN))
        assertEquals("9740c72ad85856cff65eff6e83f47643a6d4ee18fe64867a01314b4abb013836", sha256(Binks.LIGHTNING))
        assertEquals("bitcoin:${Binks.BITCOIN}", Binks.Way.Bitcoin.link)
        assertEquals("lightning:${Binks.LIGHTNING}", Binks.Way.Lightning.link)
    }

    @Test
    fun `the Bitcoin address is a whole native SegWit one`() {
        val (human, data) = bech32(Binks.BITCOIN)
        assertEquals("bc", human)
        // BIP 173: over the human part, spread out, and the data, the checksum comes to 1.
        val generator = intArrayOf(0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3)
        var check = 1
        for (value in human.map { it.code shr 5 } + 0 + human.map { it.code and 31 } + data) {
            val top = check ushr 25
            check = ((check and 0x1ffffff) shl 5) xor value
            for (i in 0 until 5) if ((top shr i) and 1 == 1) check = check xor generator[i]
        }
        assertEquals(1, check)
        // Witness version 0, the 20 bytes of a key's hash in 32 groups, and the 6 of the checksum.
        assertEquals(0, data.first())
        assertEquals(1 + 32 + 6, data.size)
    }

    @Test
    fun `the Lightning offer is a whole BOLT12 offer`() {
        val (human, data) = bech32(Binks.LIGHTNING)
        assertEquals("lno", human)
        // An offer has no checksum: its bytes are a stream of records, each with a larger type than the one before, that
        // ends where they do.
        val bytes = mutableListOf<Int>()
        var held = 0
        var bits = 0
        for (group in data) {
            held = ((held shl 5) or group) and 0xfff
            bits += 5
            if (bits >= 8) {
                bits -= 8
                bytes += (held shr bits) and 0xff
            }
        }
        assertTrue("less than a byte left over", bits < 5)
        assertEquals("and nothing in it", 0, held and ((1 shl bits) - 1))
        fun number(at: Int): Pair<Long, Int> {
            val size = when (bytes[at]) {
                0xfd -> 2
                0xfe -> 4
                0xff -> 8
                else -> return bytes[at].toLong() to at + 1
            }
            return (1..size).fold(0L) { value, i -> (value shl 8) or bytes[at + i].toLong() } to at + 1 + size
        }
        val types = mutableListOf<Long>()
        var at = 0
        while (at < bytes.size) {
            val (type, afterType) = number(at)
            val (length, afterLength) = number(afterType)
            assertTrue("type $type after ${types.lastOrNull()}", types.all { it < type })
            types += type
            at = afterLength + length.toInt()
            assertTrue("the record of type $type ends inside the offer", at <= bytes.size)
        }
        // Somewhere to send what is paid: paths to the wallet, or the key of who is paid.
        assertTrue(types.toString(), 16L in types || 22L in types)
    }

    @Test
    fun `the README gives the same, in English and in Italian`() {
        // The page on GitHub is two files, one a language: README.md in English, README.it.md in Italian.
        for ((language, file) in listOf("English" to "../README.md", "Italian" to "../README.it.md")) {
            val text = File(file).readText()
            assertTrue("the address in $language", Binks.BITCOIN in text)
            assertTrue("the offer in $language", Binks.LIGHTNING in text)
        }
    }
}
