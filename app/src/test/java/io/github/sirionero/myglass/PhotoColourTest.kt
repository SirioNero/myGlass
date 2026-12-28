package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.PHOTO_WIDE
import io.github.sirionero.myglass.theme.photoColour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.random.Random

/** The colour of a photo, that the accent of the Home can be taken from: that of the hue whose colour weighs most in it, or none. */
class PhotoColourTest {
    /** A copy of a photo as small as the one that is looked at, for a phone: 48 by 107. */
    private val high = 107

    private fun photo(colour: (x: Int, y: Int) -> Int) = IntArray(PHOTO_WIDE * high) { colour(it % PHOTO_WIDE, it / PHOTO_WIDE) }

    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    private fun Int.said() = "#" + (this and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')

    /** The hue of a colour, in degrees. */
    private fun hue(argb: Int): Float {
        val r = (argb shr 16 and 0xFF) / 255f
        val g = (argb shr 8 and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val most = maxOf(r, g, b)
        val apart = most - minOf(r, g, b)
        if (apart == 0f) return 0f
        val sixth = when (most) {
            r -> (g - b) / apart
            g -> 2 + (b - r) / apart
            else -> 4 + (r - g) / apart
        }
        return (sixth * 60 + 360) % 360
    }

    @Test
    fun `a grey photo has no colour, however light or dark its parts are`() {
        val random = Random(1)
        assertNull(photoColour(photo { _, _ -> random.nextInt(30, 230).let { rgb(it, it, it) } }))
        // A black and white one with the grain of a film: a level more of one part here and there.
        assertNull(photoColour(photo { _, y -> (40 + y).let { rgb(it + random.nextInt(-3, 4), it + random.nextInt(-3, 4), it + random.nextInt(-3, 4)) } }))
    }

    @Test
    fun `a photo nearly black has no colour`() {
        val random = Random(2)
        assertNull(photoColour(photo { _, _ -> rgb(random.nextInt(0, 13), random.nextInt(0, 13), random.nextInt(0, 15)) }))
    }

    @Test
    fun `a white photo has none either`() {
        val random = Random(3)
        assertNull(photoColour(photo { _, _ -> rgb(random.nextInt(238, 256), random.nextInt(238, 256), random.nextInt(240, 256)) }))
    }

    @Test
    fun `a photo of one colour has that colour`() {
        val teal = rgb(31, 132, 140)
        assertEquals(teal.said(), photoColour(photo { _, _ -> teal })?.said())
        // With some grain, that colour as the grain has it, where its more vivid points weigh more.
        val random = Random(4)
        val grainy = photoColour(photo { _, _ -> rgb(200 + random.nextInt(-8, 9), 60 + random.nextInt(-8, 9), 40 + random.nextInt(-8, 9)) })
        assertNotNull(grainy)
        val (r, g, b) = listOf(16, 8, 0).map { grainy!! shr it and 0xFF }
        assertTrue("${grainy!!.said()} is not the red of the photo", r in 192..208 && g in 52..68 && b in 32..48)
    }

    /** A sunset, with the grain of a photo. */
    private fun sunset(): IntArray {
        val random = Random(5)
        return photo { _, y ->
            val down = y / (high - 1f)
            val (r, g, b) = when {
                // From a blue sky, at the top, to the orange of the low sun.
                down < 0.45f -> (down / 0.45f).let { t -> Triple(58 + (250 - 58) * t, 92 + (178 - 92) * t, 150 + (122 - 150) * t) }
                // The hills, far ones taken by the haze, near ones dark.
                down < 0.75f -> Triple(110f, 86f, 112f)
                else -> Triple(34f, 38f, 62f)
            }
            rgb(r.toInt() + random.nextInt(-4, 5), g.toInt() + random.nextInt(-4, 5), b.toInt() + random.nextInt(-4, 5))
        }
    }

    /** The same photo read again a little otherwise: each part of each point off by up to [by] levels, as a [seed] says. */
    private fun IntArray.otherwise(by: Int, seed: Int): IntArray {
        val random = Random(seed)
        return IntArray(size) { at -> listOf(16, 8, 0).map { (this[at] shr it and 0xFF) + random.nextInt(-by, by + 1) }.let { (r, g, b) -> rgb(r, g, b) } }
    }

    /** The same blurred a little, as a smaller photo is once it is as large as the screen: each point the mean of those around it. */
    private fun IntArray.softer(): IntArray = IntArray(size) { at ->
        val x = at % PHOTO_WIDE
        val y = at / PHOTO_WIDE
        val around = (-1..1).flatMap { dy -> (-1..1).map { dx -> (x + dx).coerceIn(0, PHOTO_WIDE - 1) + (y + dy).coerceIn(0, high - 1) * PHOTO_WIDE } }
        listOf(16, 8, 0).map { shift -> around.sumOf { this[it] shr shift and 0xFF } / around.size }.let { (r, g, b) -> rgb(r, g, b) }
    }

    private fun Int.near(other: Int, levels: Int) = listOf(16, 8, 0).all { abs((this shr it and 0xFF) - (other shr it and 0xFF)) <= levels }

    @Test
    fun `the same photo read again otherwise has the same colour, also where two of its colours are nearly as strong`() {
        // A sea under a sky that the evening makes orange at the bottom, half and half: the orange is a little more vivid.
        val random = Random(7)
        val evening = photo { _, y -> if (y < high / 2) rgb(40 + random.nextInt(-6, 7), 110 + random.nextInt(-6, 7), 200 + random.nextInt(-6, 7)) else rgb(225 + random.nextInt(-6, 7), 140 + random.nextInt(-6, 7), 50 + random.nextInt(-6, 7)) }
        for ((photo, hue) in listOf(sunset() to 15f..45f, evening to 20f..40f)) {
            val colour = photoColour(photo)!!
            assertTrue("${colour.said()} has a hue of ${hue(colour)}", hue(colour) in hue)
            // Compressed again, or drawn by another Android, and smaller, as myGlass is shown it: never the other colour.
            for (seed in 1..20) for (way in listOf(photo.otherwise(4, seed), photo.softer().otherwise(2, seed), photo.otherwise(1, seed).softer())) {
                val again = photoColour(way)
                assertNotNull(again)
                assertTrue("${again!!.said()} and not ${colour.said()}", again.near(colour, 6))
            }
        }
    }

    /** A copy of a photo as Android made it, from a file in the resources of the tests. */
    private fun copy(name: String): IntArray {
        val picture = ImageIO.read(File("src/test/resources/photo/$name"))
        return picture.getRGB(0, 0, picture.width, picture.height, null, 0, picture.width)
    }

    @Test
    fun `the photo of the Preview as two ways of drawing it make it has one colour, where groups of colours had two`() {
        // Darkened by 0.3, and halved and blurred as the glass has it, in the two ways that two versions of Android may round:
        // the most vivid of six groups was the light of the sunset in one and the blue of the sky in the other.
        val one = photoColour(copy("evening-one.png"))!!
        val other = photoColour(copy("evening-other.png"))!!
        assertTrue("${one.said()} is not an orange: its hue is ${hue(one)}", hue(one) in 15f..45f)
        assertTrue("${other.said()} and not ${one.said()}", other.near(one, 3))
    }

    @Test
    fun `what is clear in a picture is nothing of it, and not black`() {
        val orange = rgb(240, 150, 60)
        val grey = rgb(120, 120, 120)
        // Half of it clear: the colour of the other half, as it is.
        assertEquals(orange.said(), photoColour(photo { _, y -> if (y < high / 2) 0 else orange })?.said())
        // Two rows of colour in a clear picture are all of it, and in a grey one too little of it.
        assertEquals(orange.said(), photoColour(photo { _, y -> if (y < 2) orange else 0 })?.said())
        assertNull(photoColour(photo { _, y -> if (y < 2) orange else grey }))
        // A point half clear weighs half as much: here what is clear doesn't take the red away, nor gives it a hue it hasn't.
        val red = rgb(220, 30, 40)
        val halfClear = red and 0xFFFFFF or (0x80 shl 24)
        assertEquals(red.said(), photoColour(photo { _, y -> if (y < 40) halfClear else grey })?.said())
        assertNull(photoColour(photo { _, _ -> 0 }))
        assertNull(photoColour(IntArray(0)))
    }

    @Test
    fun `a speck of colour is not the colour of the photo, a part of it is`() {
        val red = rgb(220, 30, 40)
        val grey = rgb(120, 120, 120)
        // A flower in a grey street: three rows in a hundred and seven.
        assertNull(photoColour(photo { _, y -> if (y < 3) red else grey }))
        assertEquals(red.said(), photoColour(photo { _, y -> if (y < 11) red else grey })?.said())
        // Of two colours the more vivid, though the other is more of the photo.
        val sky = rgb(150, 170, 200)
        assertEquals(red.said(), photoColour(photo { _, y -> if (y < 20) red else sky })?.said())
    }
}
