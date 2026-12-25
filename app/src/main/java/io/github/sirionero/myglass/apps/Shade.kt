package io.github.sirionero.myglass.apps

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import androidx.core.graphics.createBitmap
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.ui.Keeps
import kotlin.math.ceil
import kotlin.math.floor

/**
 * The shadow under an icon that is a picture, blurred once for all the icons of a size and a shape, and drawn as a
 * picture in the colour of the paint.
 *
 * Blurred as it is drawn, the graphics card makes a picture of the blurred shadow for each size it has on the screen, and
 * a page that turns, or a Home that steps back, has a new size at every frame. It keeps them all for as long as the
 * Home is on the screen: in the emulator sixty of them, 3 MB, after a few pages turned, and more at every round. And it
 * blurs each of them in the very frames in which something moves.
 */
internal object Shade {
    /** What a shadow depends on: the size of the icon in pixels, how round its corners are, how far it is blurred, and its shape. */
    data class Of(val width: Float, val height: Float, val round: Float, val soft: Float, val shape: IconShape)

    /** The picture of a shadow, and where its corner is from that of the icon. */
    class Cast(val picture: Bitmap, val x: Float, val y: Float)

    // The Home, the list of the apps, a widget, the screens that show a few icons: each has a size of its own.
    private val made = LruCache<Of, Cast>(8)

    fun cachedPictures(): Collection<Bitmap> = made.snapshot().values.map { it.picture }

    /** The shadow that is [within] these bounds before it is blurred, as [draw] draws it with the paint that blurs. */
    fun of(wanted: Of, within: RectF, draw: (Canvas, Paint) -> Unit): Cast = made.get(wanted) ?: run {
        val room = shadeRoom(within.left, within.top, within.right, within.bottom, wanted.soft)
        val picture = createBitmap(room.width, room.height, Bitmap.Config.ALPHA_8)
        val canvas = Canvas(picture)
        canvas.translate(-room.x.toFloat(), -room.y.toFloat())
        draw(canvas, Paint(Paint.ANTI_ALIAS_FLAG).apply { maskFilter = BlurMaskFilter(wanted.soft, BlurMaskFilter.Blur.NORMAL) })
        // It goes to the graphics memory now, and not in the frame that shows it.
        picture.prepareToDraw()
        Cast(picture.held(Keeps.Icons, "shade $wanted"), room.x.toFloat(), room.y.toFloat()).also { made.put(wanted, it) }
    }
}

/** Where the picture of a shadow lies from the corner of its icon, and how large it is, in pixels. */
data class Room(val x: Int, val y: Int, val width: Int, val height: Int)

/**
 * The room for a shape between these bounds once it is blurred by [soft]. Android spreads a blur three times as far as
 * what it blurs by, which is a little more than half of [soft]. One pixel more, and a corner on a whole pixel: the
 * picture is drawn where it was made, and nothing of it is cut.
 */
fun shadeRoom(left: Float, top: Float, right: Float, bottom: Float, soft: Float): Room {
    val out = 3 * (0.57735f * soft + 0.5f) + 1
    val x = floor(minOf(left, right) - out).toInt()
    val y = floor(minOf(top, bottom) - out).toInt()
    return Room(x, y, ceil(maxOf(left, right) + out).toInt() - x, ceil(maxOf(top, bottom) + out).toInt() - y)
}
