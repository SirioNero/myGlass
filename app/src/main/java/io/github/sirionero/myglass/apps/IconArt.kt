package io.github.sirionero.myglass.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.createBitmap
import io.github.sirionero.myglass.glass.squirclePoints
import kotlin.math.abs

/** Redraws the icons of the apps so that they belong to the theme. */
object IconArt {
    /** Android's adaptive icons are drawn on 108 units, of which the middle 72 are seen. */
    private const val BLEED = 108f / 72f

    /** The icon's own colours, in the shape of the glass and with its lit edge. */
    fun colour(icon: Drawable, side: Int): Bitmap {
        val out = createBitmap(side, side)
        val canvas = Canvas(out)
        val shape = outline(side.toFloat())
        if (icon is AdaptiveIconDrawable) {
            draw(icon.background, canvas, side, BLEED)
            draw(icon.foreground, canvas, side, BLEED)
        } else {
            // An old icon has its own outline: it goes on a plate, a little smaller.
            canvas.drawColor(0xFFF2F4F7.toInt())
            draw(icon, canvas, side, 0.72f)
        }
        mask(canvas, side, shape)
        val s = side.toFloat()
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        // A broad faint light for the relief, then the bright line of the edge.
        for ((width, strength) in listOf(s * 0.075f to 46, s * 0.030f to 150)) {
            line.strokeWidth = width
            line.shader = LinearGradient(
                0f, 0f, s * 0.75f, s,
                intArrayOf(Color.argb(strength, 255, 255, 255), Color.argb(strength / 8, 255, 255, 255), Color.argb(strength / 2, 255, 255, 255)),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawPath(shape, line)
        }
        mask(canvas, side, shape)
        return out
    }

    /** Only the drawing, in white on nothing: the glass colours it. */
    fun glyph(icon: Drawable, side: Int): Bitmap {
        (icon as? AdaptiveIconDrawable)?.monochrome?.let { mono ->
            val out = createBitmap(side, side)
            draw(mono, Canvas(out), side, BLEED)
            return whiten(out)
        }
        // No drawing of its own: take what stands out from the icon's background.
        val whole = createBitmap(side, side)
        val canvas = Canvas(whole)
        if (icon is AdaptiveIconDrawable) {
            draw(icon.background, canvas, side, BLEED)
            draw(icon.foreground, canvas, side, BLEED)
        } else {
            draw(icon, canvas, side, 0.80f)
        }
        val pixels = IntArray(side * side)
        whole.getPixels(pixels, 0, side, 0, 0, side, side)
        cutOut(pixels, side)
        whole.setPixels(pixels, 0, side, 0, 0, side, side)
        return whole
    }

    private fun draw(what: Drawable?, canvas: Canvas, side: Int, scale: Float) {
        what ?: return
        val size = (side * scale).toInt()
        val from = (side - size) / 2
        what.setBounds(from, from, from + size, from + size)
        what.draw(canvas)
    }

    private fun outline(side: Float): Path {
        val points = squirclePoints(side, side, side * RADIUS, 2.6f)
        return Path().apply {
            moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
            close()
        }
    }

    private fun mask(canvas: Canvas, side: Int, shape: Path) {
        val outside = Path().apply {
            fillType = Path.FillType.INVERSE_WINDING
            addPath(shape)
        }
        canvas.save()
        canvas.clipRect(0, 0, side, side)
        canvas.drawPath(outside, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        canvas.restore()
    }

    private fun whiten(bitmap: Bitmap): Bitmap {
        Canvas(bitmap).drawColor(Color.WHITE, PorterDuff.Mode.SRC_IN)
        return bitmap
    }

    /** Rounding of an icon, as a part of its side. */
    const val RADIUS = 17f / 60f
}

/** Turns an icon into a white drawing whose opacity is how far each point is from the background. */
fun cutOut(pixels: IntArray, side: Int) {
    // The background is what the icon has most of along a frame a little inside its edge.
    val inset = side / 8
    val frame = ArrayList<Int>()
    for (i in inset until side - inset) {
        frame += pixels[inset * side + i]
        frame += pixels[(side - 1 - inset) * side + i]
        frame += pixels[i * side + inset]
        frame += pixels[i * side + side - 1 - inset]
    }
    val ground = frame.groupingBy { it and 0xFFF0F0F0.toInt() }.eachCount().maxByOrNull { it.value }?.key ?: 0
    val clear = (ground ushr 24) < 0x40
    fun away(p: Int): Int = if (clear) {
        (p ushr 24)
    } else {
        maxOf(
            abs((p shr 16 and 0xF0) - (ground shr 16 and 0xF0)),
            abs((p shr 8 and 0xF0) - (ground shr 8 and 0xF0)),
            abs((p and 0xF0) - (ground and 0xF0)),
        ) * (p ushr 24) / 255
    }
    val most = pixels.maxOf(::away).coerceAtLeast(24)
    for (i in pixels.indices) {
        val alpha = (away(pixels[i]) * 1.35f / most * 255).toInt().coerceIn(0, 255)
        pixels[i] = (alpha shl 24) or 0xFFFFFF
    }
}
