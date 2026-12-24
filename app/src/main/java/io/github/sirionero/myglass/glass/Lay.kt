package io.github.sirionero.myglass.glass

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * How a wallpaper lies on the screen, and what the Home, which draws its own, does to it: blurred and darkened, so that
 * the names on it can be read. A choice of the user, kept with the others: the picture stays as it is in its file.
 */
@Serializable
data class Lay(
    /** The point of the picture in the middle of the screen, from 0 to 1 of its width and of its height. */
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    /** How many times larger than it takes to cover the screen. */
    val zoom: Float = 1f,
    /** From nothing to as much as there is. */
    val blur: Float = 0f,
    val dark: Float = 0f,
) {
    /** With every number in its limits, for one that was read from a file: a picture no times larger can't be enlarged. */
    fun sound() = Lay(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f), zoom.coerceIn(1f, CLOSEST), blur.coerceIn(0f, 1f), dark.coerceIn(0f, 1f))

    /** Only where the picture lies: all that counts for the phone's wallpaper, which shows it sharp. */
    val spot: Lay get() = copy(blur = 0f, dark = 0f)

    private fun scale(picture: Size, screen: Size): Float =
        max(screen.width / picture.width, screen.height / picture.height) * zoom.coerceIn(1f, CLOSEST)

    /** The part of the picture that is on the screen, in the picture's pixels: inside it, whatever the numbers are. */
    fun part(picture: Size, screen: Size): Rect {
        val scale = scale(picture, screen)
        val wide = min(screen.width / scale, picture.width)
        val high = min(screen.height / scale, picture.height)
        val left = (x * picture.width - wide / 2).coerceIn(0f, picture.width - wide)
        val top = (y * picture.height - high / 2).coerceIn(0f, picture.height - high)
        return Rect(Offset(left, top), Size(wide, high))
    }

    /**
     * After fingers around the point [at] of the screen moved by [pan] and opened [by] so many times: what was under
     * them still is, as long as the picture covers the screen.
     */
    fun moved(picture: Size, screen: Size, at: Offset, pan: Offset, by: Float): Lay {
        val under = part(picture, screen).topLeft + at / scale(picture, screen)
        val new = copy(zoom = (zoom * by).coerceIn(1f, CLOSEST))
        val centre = under + (screen.center - at - pan) / new.scale(picture, screen)
        // Kept as it is seen: beyond the edge of the picture, a finger that comes back would move nothing for a while.
        return new.about(centre, picture).let { it.about(it.part(picture, screen).center, picture) }
    }

    private fun about(point: Offset, picture: Size) = copy(x = point.x / picture.width, y = point.y / picture.height)

    companion object {
        /** As near as a picture gets: beyond, a photo is only its pixels. */
        const val CLOSEST = 4f
    }
}

private val Size.center: Offset get() = Offset(width / 2, height / 2)

/** A slider that is almost at its beginning is at its beginning: a picture that isn't blurred must be easy to get back. */
const val SHARP_ENOUGH = 0.04f

/**
 * How far a blur spreads, as the standard deviation of a Gaussian one in pixels of a picture [width] pixels wide: by
 * little at first, where a little is seen.
 */
fun spread(blur: Float, width: Float): Float = if (blur < SHARP_ENOUGH) 0f else (0.0025f + 0.0575f * blur * blur) * width

/** How opaque the black over the wallpaper is: at its most, something of the picture is still there. */
fun shade(dark: Float): Float = dark.coerceIn(0f, 1f) * 0.8f

/** A blur made on a picture that many times smaller, with a box of that radius passed three times over it. */
class Haze(val scale: Float, val radius: Int)

/**
 * The cheapest way to a blur that spreads by [spread] pixels: on as few of them as still draw it smooth when they are
 * laid over the screen again. Null when there is nothing to do.
 */
fun haze(spread: Float): Haze? {
    if (spread <= 0f) return null
    var radius = 1
    while (radius < 4 && boxes(radius + 1) <= spread / 2) radius++
    return Haze(min(1f, boxes(radius) / spread), radius)
}

/** The standard deviation of three passes of a box of a radius (see [softenPixels]). */
fun boxes(radius: Int): Float = sqrt(radius * (radius + 1f))
