package io.github.sirionero.myglass.theme

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/*
 * The colour of a photo, for an accent of the Home that is taken from it. Over a photo the accent of a theme is a colour that
 * the photo doesn't know: a cold blue on a sunset. Who chooses so has in its place the colour that the photo is seen in, made
 * light or dark enough to be read on the Home (ui/Theme.kt). Worked out once for a photo, away from the main thread, on a copy
 * of it as small as [PHOTO_WIDE].
 */

/** What [Tuning.accent] says where the accent of the Home is taken from its photo: no colour, so a myGlass of before has the theme's. */
const val FROM_PHOTO = "photo"

/** How wide the copy of a photo is, in pixels, that its colours are looked for on. */
const val PHOTO_WIDE = 48

/** How far the strongest part of a point has to be from its weakest, of 255, for it to have a colour at all and not be a grey. */
private const val COLOURED = 16

/** In how many steps the circle of the hues is counted: five degrees each. */
private const val HUES = 72

/** How many of those steps a hue reaches on each side, counting less and less the farther they are: thirty degrees. */
private const val REACH = 6

/** How much of the photo a hue has to be to count at all, a flower is not the meadow, and from how much it counts all of it. */
private const val LEAST = 0.03
private const val ENOUGH = 0.07

/**
 * The colour of a photo, from the [pixels] of a small copy of it: that of the hue whose colour weighs most in it, the mean of its
 * points. Null for a photo that has no colour: grey, nearly black, white.
 *
 * A point weighs as much as it is vivid past a grey (the strongest of its parts less the weakest), squared: the light of a
 * sunset outweighs the wider sky over it, which is paler. A hue counts its neighbours up to thirty degrees away, less and less,
 * and as much of the photo as it is: nothing under three hundredths, all of it from seven, so a speck of colour is not the
 * colour of the photo. Then the colour is the mean of the points of that hue, as much as they weigh.
 *
 * Nothing in this goes from one thing to another by a hair: a grey begins to have a colour little by little, and a hue to count
 * as a part of the photo. So the same photo, read again a little otherwise (smaller, compressed again, drawn by another version
 * of Android), has the same colour. Groups of colours, and the most vivid of them, don't: where two are nearly as vivid the
 * least rounding makes it the other one, a blue sky in the place of a sunset. A clear point is no part of the photo: it doesn't
 * weigh, nor count in how much of the photo a hue is.
 */
fun photoColour(pixels: IntArray): Int? {
    val step = 360.0 / HUES
    val weights = DoubleArray(HUES)
    val many = DoubleArray(HUES)
    val hues = DoubleArray(pixels.size)
    val weigh = DoubleArray(pixels.size)
    var area = 0.0
    for ((at, point) in pixels.withIndex()) {
        val alpha = (point ushr 24) / 255.0
        area += alpha
        val red = point shr 16 and 0xFF
        val green = point shr 8 and 0xFF
        val blue = point and 0xFF
        val most = maxOf(red, green, blue)
        val vivid = most - minOf(red, green, blue)
        if (alpha == 0.0 || vivid <= COLOURED) continue
        val sixth = when (most) {
            red -> (green - blue) / vivid.toDouble()
            green -> 2 + (blue - red) / vivid.toDouble()
            else -> 4 + (red - green) / vivid.toDouble()
        }
        val hue = (sixth * 60 + 360) % 360
        val past = (vivid - COLOURED).toDouble()
        val weight = alpha * past * past
        val seen = alpha * minOf(past / COLOURED, 1.0)
        // Between the two steps that it falls between, as near as it is to each.
        val place = hue / step
        val low = floor(place).toInt() % HUES
        val high = (low + 1) % HUES
        val toHigh = place - floor(place)
        weights[low] += weight * (1 - toHigh)
        weights[high] += weight * toHigh
        many[low] += seen * (1 - toHigh)
        many[high] += seen * toHigh
        hues[at] = hue
        weigh[at] = weight
    }
    if (area == 0.0) return null
    var best = -1
    var top = 0.0
    for (hue in 0 until HUES) {
        var mass = 0.0
        var share = 0.0
        for (by in -REACH..REACH) {
            val other = (hue + by + HUES) % HUES
            mass += weights[other] * (REACH + 1 - abs(by)) / (REACH + 1)
            share += many[other]
        }
        val score = mass * ((share / area - LEAST) / (ENOUGH - LEAST)).coerceIn(0.0, 1.0)
        if (score > top) {
            top = score
            best = hue
        }
    }
    if (best < 0) return null
    val centre = best * step
    val sums = DoubleArray(3)
    var all = 0.0
    for ((at, point) in pixels.withIndex()) {
        if (weigh[at] == 0.0) continue
        val apart = abs((hues[at] - centre + 540) % 360 - 180)
        val weight = weigh[at] * (1 - apart / ((REACH + 1) * step)).coerceIn(0.0, 1.0)
        sums[0] += (point shr 16 and 0xFF) * weight
        sums[1] += (point shr 8 and 0xFF) * weight
        sums[2] += (point and 0xFF) * weight
        all += weight
    }
    if (all == 0.0) return null
    val (red, green, blue) = sums.map { (it / all).roundToInt().coerceIn(0, 255) }
    if (maxOf(red, green, blue) - minOf(red, green, blue) < COLOURED) return null
    return (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
}
