package io.github.sirionero.myglass.theme

import kotlin.math.roundToInt

/*
 * The colour of a photo, for an accent of the Home that is taken from it. Over a photo the accent of a theme is a colour that
 * the photo doesn't know: a cold blue on a sunset. Who chooses so has in its place the most vivid colour of the photo, made
 * light or dark enough to be read on the Home (ui/Theme.kt). Worked out once for a photo, away from the main thread, on a copy
 * of it as small as [PHOTO_WIDE].
 */

/** What [Tuning.accent] says where the accent of the Home is taken from its photo: no colour, so a myGlass of before has the theme's. */
const val FROM_PHOTO = "photo"

/** How wide the copy of a photo is, in pixels, that its colours are looked for on. */
const val PHOTO_WIDE = 48

/** How many groups of colours a photo is seen in. */
private const val GROUPS = 6

/** How much of the photo a group of colours has to be, at the least, to be one of its colours: a flower is not the meadow. */
private const val SHARE = 0.05f

/** How far the strongest part of a colour has to be from its weakest, of 255, for it to be one and not a grey. */
private const val COLOURED = 16

/** How many times the groups are made again at the most: they stop moving long before. */
private const val ROUNDS = 30

/** How much of its light a photo keeps at the least, darkened as much as the user can ([io.github.sirionero.myglass.glass.shade]). */
private const val LEFT = 0.2f

/**
 * The colour of a photo, from the [pixels] of a small copy of it: the most vivid of the six groups of colours that it is seen
 * in, of those that are at least a twentieth of it. Each group is the mean of the points nearer to it than to the others, and a
 * group is more vivid the farther its strongest part is from its weakest. The groups begin from the darkest of the photo to the
 * brightest, at even steps, so the same photo has the same colour every time. Null for a photo that has no colour: grey,
 * nearly black, white.
 *
 * @param darkened how much of its light the copy lost to the darkening that the user laid over the photo
 *   ([io.github.sirionero.myglass.glass.shade]), which is given back to the colour found, up to 255: a light colour made darker
 *   is a duller one, and made light again to be read on the Home it would stay dull, nearly a grey. The groups are those of the
 *   darker copy: the darkening takes as much from every part of every point, so they are those of the photo as it is, but where
 *   two of them are nearly as vivid, which the rounding of a darker copy can turn the other way.
 */
fun photoColour(pixels: IntArray, darkened: Float = 0f): Int? {
    val count = pixels.size
    if (count == 0) return null
    val red = FloatArray(count) { (pixels[it] shr 16 and 0xFF).toFloat() }
    val green = FloatArray(count) { (pixels[it] shr 8 and 0xFF).toFloat() }
    val blue = FloatArray(count) { (pixels[it] and 0xFF).toFloat() }
    val order = (0 until count).sortedBy { 0.2126f * red[it] + 0.7152f * green[it] + 0.0722f * blue[it] }
    val groups = minOf(GROUPS, count)
    val middles = Array(groups) { group -> order[((group + 0.5f) * count / groups).toInt().coerceAtMost(count - 1)].let { floatArrayOf(red[it], green[it], blue[it]) } }
    val of = IntArray(count) { -1 }
    val many = IntArray(groups)
    for (round in 0 until ROUNDS) {
        var moved = false
        for (at in 0 until count) {
            var nearest = 0
            var least = Float.MAX_VALUE
            for (group in 0 until groups) {
                val m = middles[group]
                val r = red[at] - m[0]
                val g = green[at] - m[1]
                val b = blue[at] - m[2]
                val far = r * r + g * g + b * b
                if (far < least) {
                    least = far
                    nearest = group
                }
            }
            if (of[at] != nearest) {
                of[at] = nearest
                moved = true
            }
        }
        val sums = Array(groups) { FloatArray(3) }
        many.fill(0)
        for (at in 0 until count) {
            val sum = sums[of[at]]
            sum[0] += red[at]
            sum[1] += green[at]
            sum[2] += blue[at]
            many[of[at]]++
        }
        // One that has no points left keeps its place.
        for (group in 0 until groups) if (many[group] > 0) for (part in 0..2) middles[group][part] = sums[group][part] / many[group]
        if (!moved) break
    }
    val back = 1f / (1f - darkened).coerceIn(LEFT, 1f)
    val colours = (0 until groups).filter { many[it] >= SHARE * count }.map { group -> middles[group].map { (it * back).roundToInt().coerceIn(0, 255) } }
    val most = colours.maxByOrNull { it.max() - it.min() } ?: return null
    if (most.max() - most.min() < COLOURED) return null
    return (0xFF shl 24) or (most[0] shl 16) or (most[1] shl 8) or most[2]
}
