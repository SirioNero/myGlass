package io.github.sirionero.myglass.glass

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.core.graphics.createBitmap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * What the glass looks through: the wallpaper as it lies on the screen, sharp and blurred.
 *
 * The Home draws its own wallpaper instead of showing Android's, because Android doesn't let an app
 * read the pixels behind it. The blur is made once per wallpaper, so a pane costs one texture read
 * more and not a blur of its own.
 */
class Backdrop(val sharp: Bitmap, val soft: Bitmap, val width: Int, val height: Int) {
    val sharpShader: Shader = sharp.over()
    val softShader: Shader = soft.over()

    /** Average brightness, 0 to 1: tells what colour the names of the apps can be read in. */
    val light: Float = average(soft)

    private fun Bitmap.over(): Shader = BitmapShader(this, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also {
        it.filterMode = BitmapShader.FILTER_MODE_LINEAR
        it.setLocalMatrix(
            Matrix().apply { setScale(this@Backdrop.width / width.toFloat(), this@Backdrop.height / height.toFloat()) },
        )
    }
}

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private const val SHRINK = 8

/** Lays [picture] over a screen of [width] by [height] and blurs a copy of it by about [blur] pixels. */
fun makeBackdrop(picture: Bitmap, width: Int, height: Int, blur: Float): Backdrop {
    val sharp = cover(picture, width, height)
    val small = cover(sharp, max(width / SHRINK, 1), max(height / SHRINK, 1))
    val pixels = IntArray(small.width * small.height)
    small.getPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
    softenPixels(pixels, small.width, small.height, max((blur / SHRINK * 0.95f).roundToInt(), 1))
    small.setPixels(pixels, 0, small.width, 0, 0, small.width, small.height)
    return Backdrop(sharp, small, width, height)
}

/**
 * By how much a picture of [pictureWidth] by [pictureHeight] pixels can be read smaller and still cover [width] by
 * [height] without being stretched: a power of two, as Android reads them.
 */
fun sampleFor(pictureWidth: Int, pictureHeight: Int, width: Int, height: Int): Int {
    if (pictureWidth <= 0 || pictureHeight <= 0 || width <= 0 || height <= 0) return 1
    var sample = 1
    while (pictureWidth / (sample * 2) >= width && pictureHeight / (sample * 2) >= height) sample *= 2
    return sample
}

/** Scales a picture to fill a size, cutting what sticks out on the longer side. */
fun cover(picture: Bitmap, width: Int, height: Int): Bitmap {
    val out = createBitmap(width, height)
    Canvas(out).drawBitmap(picture, coverRect(picture, width, height), Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
    return out
}

fun coverRect(picture: Bitmap, width: Int, height: Int): Rect {
    val scale = max(width / picture.width.toFloat(), height / picture.height.toFloat())
    val w = (width / scale).roundToInt().coerceIn(1, picture.width)
    val h = (height / scale).roundToInt().coerceIn(1, picture.height)
    val left = (picture.width - w) / 2
    val top = (picture.height - h) / 2
    return Rect(left, top, left + w, top + h)
}

private fun average(bitmap: Bitmap): Float {
    val step = 4
    var sum = 0.0
    var count = 0
    for (y in 0 until bitmap.height step step) for (x in 0 until bitmap.width step step) {
        sum += io.github.sirionero.myglass.theme.luminance(bitmap.getPixel(x, y))
        count++
    }
    return if (count == 0) 0f else (sum / count).toFloat()
}
