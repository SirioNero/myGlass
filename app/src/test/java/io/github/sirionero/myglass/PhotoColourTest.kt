package io.github.sirionero.myglass

import io.github.sirionero.myglass.theme.PHOTO_WIDE
import io.github.sirionero.myglass.theme.photoColour
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/** The colour of a photo, that the accent of the Home can be taken from: the most vivid of its groups of colours, or none. */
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
        // With some grain, that colour as the grain has it: of the groups that the grain makes, the most vivid.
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

    /** A photo darkened [by] so much as the glass sees it: each part of each point keeps as much of its light, in whole levels. */
    private fun IntArray.darker(by: Float) = IntArray(size) { at -> listOf(16, 8, 0).map { ((this[at] shr it and 0xFF) * (1 - by)).roundToInt() }.let { (r, g, b) -> rgb(r, g, b) } }

    @Test
    fun `of a sunset it is the light of the sun on the sky, and not the blue over it nor the hills`() {
        val sunset = sunset()
        val colour = photoColour(sunset)
        assertNotNull(colour)
        assertTrue("${colour!!.said()} is not an orange: its hue is ${hue(colour)}", hue(colour) in 15f..45f)
        assertEquals("the same photo, the same colour", colour, photoColour(sunset))
    }

    @Test
    fun `a photo that the user darkened has the colour of the photo as it is, and is light again on the Home`() {
        val sunset = sunset()
        val colour = photoColour(sunset)!!
        // As much as Regola darkens the photo of the Preview for Carta, and for Chiaro: the same colour, give or take three levels.
        for (by in listOf(0.44f, 0.24f)) {
            val darkened = photoColour(sunset.darker(by), darkened = by)
            assertNotNull("$by", darkened)
            val apart = listOf(16, 8, 0).maxOf { abs((darkened!! shr it and 0xFF) - (colour shr it and 0xFF)) }
            assertTrue("darkened by $by it is ${darkened!!.said()}, and not ${colour.said()}", apart <= 3)
        }
        // Without its light it would be the same colour darker, which made light again would be a dull one, nearly a grey.
        val dull = photoColour(sunset.darker(0.44f))!!
        assertTrue("${dull.said()} is as light as ${colour.said()}", listOf(16, 8, 0).all { (dull shr it and 0xFF) < (colour shr it and 0xFF) * 0.6f })
        // A grey photo darkened has no colour still, and one with a quiet colour keeps it however dark the user wants it.
        val random = Random(6)
        assertNull(photoColour(photo { _, _ -> random.nextInt(30, 230).let { rgb(it, it, it) } }.darker(0.8f), darkened = 0.8f))
        val sand = rgb(150, 132, 110)
        val dark = photoColour(photo { _, _ -> sand }.darker(0.8f), darkened = 0.8f)
        assertNotNull(dark)
        assertTrue("${dark!!.said()} is not ${sand.said()}", listOf(16, 8, 0).all { abs((dark shr it and 0xFF) - (sand shr it and 0xFF)) <= 3 })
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
