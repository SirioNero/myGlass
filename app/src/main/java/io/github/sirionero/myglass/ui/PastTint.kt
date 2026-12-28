package io.github.sirionero.myglass.ui

import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.toned

/*
 * The colour of what is over, among the events that are found: an orange, which every theme has. A tint, and not a light nor a
 * button: the capsule «Passato» over the title of the card is of it at 16% over the card, with its word written in it, and no
 * glass. Worked out once for a theme and the pane it lies on, as its gold is (Lamp.kt).
 */

/** The orange of what is over where the file of the theme says none: of hue 28°, as HSL counts it. */
private const val ORANGE = 0xFFFF871F.toInt()

/** How much of it the capsule has under its word, over the ground of the card. */
const val PAST_GROUND = 0.16f

/**
 * How much its word stands out from the capsule: a little more than the 4.5 to 1 that small writing has to, so that it still does on
 * the real glass, which lets a little of what is behind through and is a little darker than the card that the theme works out.
 */
private const val READ = 4.6

private const val WHITE = 0xFFFFFFFF.toInt()
private const val BLACK = 0xFF000000.toInt()

/**
 * The colour of what is over, for a theme: the one that its file says ([told]), or else an orange. Then lighter or darker, of its
 * hue, until its word is read by 4.6 to 1 on itself at 16% over the [ground] of the card: lighter where white stands out from that
 * more than black, else darker. Where none is, the last one that it came to.
 */
fun pastOf(told: Int?, ground: Int): Int {
    val start = told ?: ORANGE
    val darker = contrast(ground, WHITE) < contrast(ground, BLACK)
    var light = lightness(start)
    var colour = start
    while (contrast(colour, laidOver(colour, PAST_GROUND, ground)) < READ && (if (darker) light > 0f else light < 1f)) {
        light = (if (darker) light - STEP else light + STEP).coerceIn(0f, 1f)
        colour = toned(start, light, 1f)
    }
    return colour
}
