package io.github.sirionero.myglass.glass

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import androidx.core.graphics.createBitmap
import io.github.sirionero.myglass.theme.PHOTO_WIDE
import io.github.sirionero.myglass.theme.luminance
import io.github.sirionero.myglass.theme.photoColour
import io.github.sirionero.myglass.ui.Keeps
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * What the glass looks through: the wallpaper as it lies on the screen, sharp and blurred.
 *
 * The Home draws its own wallpaper instead of showing Android's, because Android doesn't let an app
 * read the pixels behind it. The blur is made once per wallpaper, so a pane costs one texture read
 * more and not a blur of its own.
 *
 * @param part what there is of the sharp one, of [width] by [height] pixels: all of it on a Home, less where less is shown
 * @param colour the colour of a photo of the user's, for an accent of the Home taken from it ([photoColour]): null for any other
 *   wallpaper, for a photo that has no colour, and for one whose file can't be read
 */
class Backdrop(sharp: Bitmap, soft: Bitmap, val width: Int, val height: Int, val part: IntRect = IntRect(0, 0, width, height), val colour: Int? = null) {
    /** The wallpaper of the Home. One the user blurred has fewer pixels than the screen: it is stretched over it. */
    var sharp: Bitmap = sharp
        private set

    /**
     * The same in small, for the glass; and for whoever asks how light it is, all of it or under something, so that
     * what is written on it can be read. As it is seen: after what the user does to it, blurring and darkening.
     */
    var soft: Bitmap = soft
        private set
    var sharpShader: Shader = sharp.over(part)
        private set
    var softShader: Shader = soft.over(IntRect(0, 0, width, height))
        private set

    /** Average brightness, 0 to 1: tells what colour the names of the apps can be read in. */
    val light: Float

    /** From how dark to how bright it is: tells how much the glass has to cover for what is on it to be read ([clearOver]). */
    val lights: ClosedFloatingPointRange<Float>

    /** The same with nearly nothing of it left out: a small light may be right behind what is written on the veil of a Home ([veilOver]). */
    val gleams: ClosedFloatingPointRange<Float>

    /** Half of it is darker than this, and half is brighter: what most of a night is like, also with a lamp in it ([darkBehind]). */
    val half: Float

    init {
        val some = some(soft)
        light = (some.sumOf { luminance(it).toDouble() } / some.size).toFloat()
        lights = lights(some)
        gleams = lights(some, GLEAM)
        half = lights(some, 2).start
    }

    /**
     * Lets its pictures go, one of which is as large as the screen: said on the main thread by who made it, once another
     * wallpaper is in its place. Not all that was given this one gives it back then. What goes out of sight in the list
     * of the apps and in the pages of the Home is put aside as it is, to be used again, by what lays them out, and it
     * hears of nothing until then: it would keep the wallpaper of a theme that was left for as long as it waits. And what
     * is kept of a screen for who reads it, an accessibility service or uiautomator, is as it was when it was read last,
     * with all that has gone since: the cards of Aspetto still had their wallpapers 12 seconds after it was closed, and
     * no longer once the screen was read again (seen in the emulator). The pictures are not recycled, which would bring
     * down whoever is drawing one: they go when nobody has them.
     */
    fun free() {
        sharp = nothing
        soft = nothing
        sharpShader = nothing.over(part)
        softShader = sharpShader
        Glazier.forget(this)
    }

    private fun Bitmap.over(part: IntRect): Shader = BitmapShader(this, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).also {
        it.filterMode = BitmapShader.FILTER_MODE_LINEAR
        it.setLocalMatrix(
            Matrix().apply {
                setScale(part.width / width.toFloat(), part.height / height.toFloat())
                postTranslate(part.left.toFloat(), part.top.toFloat())
            },
        )
    }
}

/** What a wallpaper that was let go has in place of its pictures: one clear pixel. */
private val nothing: Bitmap by lazy { createBitmap(1, 1) }

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * A wallpaper in its file, and how it lies on the screen. It is read when it is asked for, no larger than that takes,
 * and what is read is let go at once: whole, a photo is 30 MB or more.
 *
 * @param instead what is shown when the file can't be read
 */
class Picture(val lay: Lay, private val instead: Picture? = null, private val open: () -> InputStream) {
    /**
     * What of it is on a screen, on [width] by [height] pixels: the Home, the lock screen, the card of a theme. And whether that
     * is this picture, and not the one shown [instead] because its file can't be read.
     */
    fun on(width: Int, height: Int): Pair<Bitmap, Boolean> {
        val screen = Size(width.toFloat(), height.toFloat())
        val read = read { whole -> lay.part(whole, screen).let { sampleFor(it.width.toInt(), it.height.toInt(), width, height) } }
            ?: return checkNotNull(instead) { "A wallpaper can't be read" }.on(width, height).first to false
        val part = lay.part(Size(read.width.toFloat(), read.height.toFloat()), screen)
        val out = createBitmap(width, height)
        val lie = Matrix().apply {
            setTranslate(-part.left, -part.top)
            postScale(width / part.width, height / part.height)
        }
        Canvas(out).drawBitmap(read, lie, Paint(Paint.FILTER_BITMAP_FLAG))
        read.recycle()
        return out to true
    }

    /** All of it, as large as it must be to cover a screen when it isn't enlarged: to be moved about. */
    fun whole(width: Int, height: Int): Bitmap {
        val read = read { sampleFor(it.width.toInt(), it.height.toInt(), width, height) }
            ?: return checkNotNull(instead) { "A wallpaper can't be read" }.whole(width, height)
        val scale = max(width / read.width.toFloat(), height / read.height.toFloat())
        if (scale >= 1f) return read
        val out = Bitmap.createScaledBitmap(read, (read.width * scale).roundToInt().coerceAtLeast(1), (read.height * scale).roundToInt().coerceAtLeast(1), true)
        if (out !== read) read.recycle()
        return out
    }

    private fun read(sample: (Size) -> Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val how = BitmapFactory.Options().apply { inSampleSize = sample(Size(bounds.outWidth.toFloat(), bounds.outHeight.toFloat())) }
        open().use { BitmapFactory.decodeStream(it, null, how) }
    }.getOrNull()
}

private const val SHRINK = 8

/**
 * Lays a wallpaper over a screen of [width] by [height], blurred and darkened as the user wants it on the Home, and
 * blurs a copy of what comes out by about [blur] pixels: the glass is over the wallpaper as it is seen.
 *
 * @param only what is shown of that screen, if not all of it: no more of the wallpaper is kept than that. How light it is
 *   all of it says
 * @param photo whether it is a photo of the user's: then its colour is looked for too, once ([Backdrop.colour]), if its file
 *   can be read: the wallpaper of the theme shown in its place is not that photo
 */
fun makeBackdrop(picture: Picture, width: Int, height: Int, blur: Float, only: IntRect? = null, photo: Boolean = false): Backdrop {
    val lay = picture.lay
    val haze = haze(spread(lay.blur, width.toFloat()))
    fun part(of: Int, by: Float) = (of * by).roundToInt().coerceAtLeast(1)
    val (sharp, read) = picture.on(part(width, haze?.scale ?: 1f), part(height, haze?.scale ?: 1f))
    // Of the part of the photo that is on the screen, before it is blurred and darkened: the same however the user wants it.
    val colour = if (photo && read) colourOf(sharp) else null
    if (haze != null) soften(sharp, haze.radius)
    if (lay.dark > 0f) Canvas(sharp).drawColor(Color.argb((shade(lay.dark) * 255).roundToInt(), 0, 0, 0))
    val small = cover(sharp, max(width / SHRINK, 1), max(height / SHRINK, 1))
    soften(small, max((blur / SHRINK * 0.95f).roundToInt(), 1))
    // One that the user blurred is much smaller than the screen already.
    if (only == null || haze != null) return Backdrop(sharp.held(Keeps.Wallpaper), small.held(Keeps.Wallpaper), width, height, colour = colour)
    val shown = Bitmap.createBitmap(sharp, only.left, only.top, only.width, only.height)
    if (shown !== sharp) sharp.recycle()
    return Backdrop(shown.held(Keeps.Wallpaper), small.held(Keeps.Wallpaper), width, height, only, colour)
}

/**
 * The colour of a picture ([photoColour]), looked for on a copy of it [PHOTO_WIDE] pixels wide, which goes at once. It is
 * halved as long as it is twice as wide as that or more, each point of a half the mean of four: drawn smaller at once, each
 * point would be of the few that it falls on, which another Android, or the same photo a little smaller, has others of. The
 * halves go as soon as the next one is made: the first is a quarter of the screen.
 */
private fun colourOf(picture: Bitmap): Int? {
    var half = picture
    while (half.width / 2 >= PHOTO_WIDE && half.height >= 2) {
        val next = Bitmap.createScaledBitmap(half, half.width / 2, half.height / 2, true)
        if (half !== picture) half.recycle()
        half = next
    }
    val high = (half.height * PHOTO_WIDE / half.width.toFloat()).roundToInt().coerceAtLeast(1)
    val copy = Bitmap.createScaledBitmap(half, PHOTO_WIDE, high, true)
    if (half !== picture && half !== copy) half.recycle()
    val pixels = IntArray(PHOTO_WIDE * high)
    copy.getPixels(pixels, 0, PHOTO_WIDE, 0, 0, PHOTO_WIDE, high)
    if (copy !== picture) copy.recycle()
    return photoColour(pixels)
}

private fun soften(bitmap: Bitmap, radius: Int) {
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    softenPixels(pixels, bitmap.width, bitmap.height, radius)
    bitmap.setPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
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

/** A picture halved as long as it is still [width] pixels wide or more: drawn much smaller than it is, a thin line comes out broken. */
fun halved(picture: Bitmap, width: Int): Bitmap {
    var out = picture
    while (out.width / 2 >= width.coerceAtLeast(1) && out.height >= 2) out = Bitmap.createScaledBitmap(out, out.width / 2, out.height / 2, true)
    return out
}

/** Scales a picture to fill a size, cutting what sticks out on the longer side. */
private fun cover(picture: Bitmap, width: Int, height: Int): Bitmap {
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

/** One pixel in four each way: as many as it takes to say how light a picture is. */
private fun some(bitmap: Bitmap): IntArray {
    val step = 4
    val across = (bitmap.width + step - 1) / step
    val down = (bitmap.height + step - 1) / step
    return IntArray(across * down) { bitmap.getPixel(it % across * step, it / across * step) }
}
