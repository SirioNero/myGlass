package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.IconPack
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class IconPackTest {
    private fun pack(vararg lines: String, pictures: ByteArray = ByteArray(0)) = (lines.joinToString("") { "$it\n" } + "\n").toByteArray() + pictures

    @Test
    fun `each icon is where the index says, after it`() {
        val file = pack("F-Droid icons\t2026-12-23\t112", "org.one\t3\tGPL-3.0-or-later", "org.two\t2\tMIT", pictures = byteArrayOf(1, 2, 3, 4, 5))
        val icons = IconPack.read(file, file.size.toLong())!!
        val head = file.size - 5
        assertEquals(2, icons.size)
        assertEquals(head.toLong(), icons["org.one"]!!.at)
        assertEquals(3, icons["org.one"]!!.length)
        assertEquals("GPL-3.0-or-later", icons["org.one"]!!.license)
        assertEquals(head + 3L, icons["org.two"]!!.at)
        assertEquals("MIT", icons["org.two"]!!.license)
        assertNull(icons["org.three"])
        assertEquals(head, IconPack.length(file))
    }

    @Test
    fun `a file without icons has an index, and nothing in it`() {
        val file = pack("F-Droid icons\t2026-12-23\t112")
        assertEquals(0, IconPack.read(file, file.size.toLong())!!.size)
    }

    @Test
    fun `an index that is not all there, or not one, is none`() {
        val file = pack("F-Droid icons\t2026-12-23\t112", "org.one\t3\tMIT", pictures = byteArrayOf(1, 2, 3))
        // Cut before its end: more of the file has to be read.
        assertEquals(-1, IconPack.length(file.copyOf(20)))
        assertNull(IconPack.read(file.copyOf(20), file.size.toLong()))
        // A picture past the end of the file, one twice, a length that is not one, another file.
        assertNull(IconPack.read(file, file.size - 1L))
        val twice = pack("F-Droid icons\t2026-12-23\t112", "org.one\t1\tMIT", "org.one\t1\tMIT", pictures = byteArrayOf(1, 2))
        assertNull(IconPack.read(twice, twice.size.toLong()))
        val nothing = pack("F-Droid icons\t2026-12-23\t112", "org.one\t0\tMIT")
        assertNull(IconPack.read(nothing, nothing.size.toLong()))
        val other = pack("F-Droid\t2026-12-23", "org.one\t1\tMIT", pictures = byteArrayOf(1))
        assertNull(IconPack.read(other, other.size.toLong()))
    }

    private val assets = File("src/main/assets")
    private val file = assets.resolve(IconPack.NAME)

    /** How many pixels wide and high a WebP is, from the head of its first part. */
    private fun sides(webp: ByteArray): Pair<Int, Int> {
        fun byte(at: Int) = webp[at].toInt() and 0xFF
        assertEquals("RIFF", String(webp, 0, 4))
        assertEquals("WEBP", String(webp, 8, 4))
        return when (String(webp, 12, 4)) {
            "VP8X" -> (byte(24) or (byte(25) shl 8) or (byte(26) shl 16)) + 1 to (byte(27) or (byte(28) shl 8) or (byte(29) shl 16)) + 1
            "VP8 " -> ((byte(26) or (byte(27) shl 8)) and 0x3FFF) to ((byte(28) or (byte(29) shl 8)) and 0x3FFF)
            "VP8L" -> {
                val bits = byte(21) or (byte(22) shl 8) or (byte(23) shl 16) or (byte(24) shl 24)
                (bits and 0x3FFF) + 1 to (bits shr 14 and 0x3FFF) + 1
            }
            else -> error("a WebP that is neither VP8, VP8L nor VP8X")
        }
    }

    @Test
    fun `the icons in the app are pictures of 112 pixels, in the order of the list`() {
        val whole = file.readBytes()
        val icons = IconPack.read(whole, whole.size.toLong())
        assertNotNull(icons)
        val listed = File(assets, "fdroid.tsv").readLines().dropWhile { it.isNotEmpty() }.drop(1).map { it.substringBefore('\t') }
        val index = String(whole, 0, IconPack.length(whole), Charsets.UTF_8).lines().drop(1).filter { it.isNotEmpty() }.map { it.substringBefore('\t') }
        assertTrue("${index.size}", index.size > 500)
        assertEquals(icons!!.size, index.size)
        // The first apps of the list, those that have one, as many as there are.
        val at = index.map { listed.indexOf(it) }
        assertTrue(at.none { it < 0 })
        assertEquals(at.sorted(), at)
        var end = IconPack.length(whole).toLong()
        for (id in index) {
            val spot = icons[id]!!
            assertEquals(id, end, spot.at)
            end += spot.length
            assertEquals(id, 112 to 112, sides(whole.copyOfRange(spot.at.toInt(), (spot.at + spot.length).toInt())))
            assertTrue(id, spot.license.isNotBlank())
        }
        assertEquals(whole.size.toLong(), end)
    }

    @Test
    fun `whose each icon is, in the licenses, and which were left out`() {
        val whole = file.readBytes()
        val index = String(whole, 0, IconPack.length(whole), Charsets.UTF_8).lines().drop(1).filter { it.isNotEmpty() }.map { it.split('\t') }
        val owners = File("../licenses/F-Droid-icons.tsv").readLines().filter { it.isNotEmpty() }.map { it.split('\t') }
        assertEquals(listOf("package", "license", "source", "icon"), owners.first())
        assertTrue(owners.drop(1).all { it.size == 4 })
        val (taken, left) = owners.drop(1).partition { it[3] != "left out (NonFreeAssets)" }
        assertEquals(index.map { it[0] to it[2] }, taken.map { it[0] to it[1] })
        assertTrue(taken.all { it[3].startsWith("https://f-droid.org/repo/") })
        // Those whose assets are not free are among the same first apps, in the order of the list, and have no icon here.
        val listed = File(assets, "fdroid.tsv").readLines().dropWhile { it.isNotEmpty() }.drop(1).map { it.substringBefore('\t') }
        val at = owners.drop(1).map { listed.indexOf(it[0]) }
        assertTrue(at.none { it < 0 })
        assertEquals(at.sorted(), at)
        assertTrue(left.none { icons -> index.any { it[0] == icons[0] } })
    }

    @Test
    fun `the icons are no more than 8 MB`() {
        // That is what the owner of myGlass said yes to. More is asked again, before.
        assertTrue("${file.length()}", file.length() <= 8_000_000)
        assertArrayEquals("F-Droid icons\t".toByteArray(), file.readBytes().copyOf(14))
    }
}
