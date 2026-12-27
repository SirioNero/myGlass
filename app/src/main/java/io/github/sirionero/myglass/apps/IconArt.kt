package io.github.sirionero.myglass.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.createBitmap
import io.github.sirionero.myglass.glass.halved
import io.github.sirionero.myglass.glass.squirclePoints
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Plates
import io.github.sirionero.myglass.theme.contrast
import io.github.sirionero.myglass.theme.ownPlates
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The outline the icons are cut to: the user's choice, the same in every theme. All of them drawn here, from numbers.
 *
 * @param radius its rounding as a part of its side, for the pane of glass under an icon; null where the glass, which
 * is cut with one rounding for its four corners, can't have this shape
 */
@Serializable
enum class IconShape(val radius: Float?) {
    /** The first one, and the one icons have until another is chosen: the curve of the panes of glass. */
    @SerialName("squircle") Squircle(IconArt.RADIUS),
    @SerialName("circle") Circle(0.5f),
    @SerialName("square") Square(0.18f),

    /** A circle that keeps one corner, at the top right. */
    @SerialName("drop") Drop(null),

    /** Six sides, a little less wide than it is high, with every corner softened. */
    @SerialName("hexagon") Hexagon(null);

    /** The shape of the glass under an icon: this one, or a circle where the glass can't be cut like this. */
    val onGlass: IconShape get() = if (radius == null) Circle else this

    /** The points of the outline on an icon [side] wide, [inset] inside its edge all round: x, y, x, y, ... */
    fun points(side: Float, inset: Float = 0f): FloatArray {
        val inner = side - 2 * inset
        val points = when (this) {
            Squircle, Square -> squirclePoints(inner, inner, side * radius!! - inset, 2.6f)
            Circle -> squirclePoints(inner, inner, inner / 2f, 2f, steps = 16)
            Drop -> rounded(inner, floatArrayOf(0.5f, 0.5f, 0.5f, 0.16f))
            Hexagon -> FloatArray(HEXAGON.size) { HEXAGON[it] * inner }
        }
        return FloatArray(points.size) { points[it] + inset }
    }
}

/**
 * Where the badge of a shortcut is on its icon, the small icon of the app it comes from: at the bottom right, in parts of
 * the side of the icon. Its [middle] is as far down as it is to the right, it is [size] wide, and has a [gap] of nothing
 * around it, or none.
 */
class BadgeSpot(val middle: Float, val size: Float, val gap: Float)

/**
 * The badge on an icon of this shape: all of it inside, close to the edge and as far from it on every side as the shape
 * lets it be, so that the icon of a shortcut has the outline of the others. On a picture nothing is taken away for it. On
 * [glass] it is a drawing beside another, of the same colour, and has a gap around it.
 */
fun IconShape.badge(glass: Boolean): BadgeSpot = if (glass) {
    when (onGlass) {
        IconShape.Squircle -> BadgeSpot(0.775f, 0.29f, 0.028f)
        IconShape.Square -> BadgeSpot(0.79f, 0.29f, 0.028f)
        else -> BadgeSpot(0.72f, 0.28f, 0.028f)
    }
} else {
    when (this) {
        IconShape.Squircle -> BadgeSpot(0.77f, 0.31f, 0f)
        IconShape.Square -> BadgeSpot(0.785f, 0.31f, 0f)
        IconShape.Circle, IconShape.Drop -> BadgeSpot(0.72f, 0.30f, 0f)
        IconShape.Hexagon -> BadgeSpot(0.705f, 0.30f, 0f)
    }
}

/**
 * The hair of a line around a badge on a picture: light or dark, the one that is seen more on the colour that the badge has along its
 * [rim]. It is for where the picture is of that colour too, and the badge would look like a piece of the picture that is missing.
 * Where the picture is of another one the badge is seen by itself.
 */
internal fun hairAround(rim: List<Int>): Int {
    val colour = commonest(rim)
    return listOf(LIGHT_HAIR, DARK_HAIR).maxBy { line ->
        val covers = (line ushr 24) / 255f
        fun part(shift: Int) = ((colour shr shift and 0xFF) * (1 - covers) + (line shr shift and 0xFF) * covers).roundToInt() shl shift
        contrast(part(16) or part(8) or part(0), colour)
    }
}

private const val LIGHT_HAIR = 0x66FFFFFF
private const val DARK_HAIR = 0x1F000000

/** A square with a rounding of its own at each corner, as parts of its side: bottom right, bottom left, top left, top right. */
private fun rounded(size: Float, radii: FloatArray, steps: Int = 14): FloatArray {
    val points = FloatArray(4 * (steps + 1) * 2)
    var i = 0
    for (quarter in 0 until 4) {
        val r = radii[quarter] * size
        val cx = if (quarter == 0 || quarter == 3) size - r else r
        val cy = if (quarter < 2) size - r else r
        for (step in 0..steps) {
            val a = (quarter + step / steps.toFloat()) * PI.toFloat() / 2f
            points[i++] = cx + r * cos(a)
            points[i++] = cy + r * sin(a)
        }
    }
    return points
}

/**
 * The corners of the hexagon in a square of side 1, from the top one and clockwise. As wide as the square it would
 * look squashed, and as narrow as one with six equal sides it would look small beside the other shapes.
 */
private val SIX = floatArrayOf(0.5f, 0f, 0.96f, 0.25f, 0.96f, 0.75f, 0.5f, 1f, 0.04f, 0.75f, 0.04f, 0.25f)

/**
 * The outline of the hexagon in a square of side 1. Softened, its top and its bottom corners end a little inside the
 * square: it is stretched back to the edges, as much at the bottom as at the top.
 */
private val HEXAGON: FloatArray = softened(SIX, 0.11f).let { soft ->
    var top = 1f
    for (i in 1 until soft.size step 2) top = minOf(top, soft[i])
    FloatArray(soft.size) { if (it % 2 == 1) (soft[it] - top) / (1f - 2 * top) else soft[it] }
}

/**
 * A polygon in a square of side 1 with its corners softened: each side is left [cut] before its corner, and the next
 * one is taken as far after it, along a curve that bends towards the corner.
 */
private fun softened(corners: FloatArray, cut: Float, steps: Int = 6): FloatArray {
    val count = corners.size / 2
    val points = FloatArray(count * (steps + 1) * 2)
    var i = 0
    for (corner in 0 until count) {
        val x = corners[2 * corner]
        val y = corners[2 * corner + 1]
        // The point of a side that is [cut] away from this corner, towards the corner at its other end.
        fun towards(other: Int): Pair<Float, Float> {
            val dx = corners[2 * other] - x
            val dy = corners[2 * other + 1] - y
            val far = hypot(dx, dy)
            return x + dx / far * cut to y + dy / far * cut
        }
        val (fromX, fromY) = towards((corner + count - 1) % count)
        val (toX, toY) = towards((corner + 1) % count)
        for (step in 0..steps) {
            val t = step / steps.toFloat()
            val u = 1f - t
            points[i++] = u * u * fromX + 2 * u * t * x + t * t * toX
            points[i++] = u * u * fromY + 2 * u * t * y + t * t * toY
        }
    }
    return points
}

/** An icon that was drawn, and which of its plates it has in it, if any: see [Plated]. */
class Drawn(val art: Bitmap, val plated: Plated)

/**
 * Of the two plates of an old icon, its own light one and its own dark one, which is in it: none, or that of one side. They are of its
 * colour and of no theme, and an icon on one is the same picture in every theme where it lies there. In a menu (bare, see [IconArt.of])
 * the plate goes or stays by the side that the theme tries first, see [Plates.light]: what lies on one there is of that side.
 */
enum class Plated { No, Light, Dark }

/** The side of the plate that an old icon tries first under these [Plates]. */
internal val Plates.side get() = if (light) Plated.Light else Plated.Dark

/** Redraws the icons of the apps so that they belong to the theme. */
object IconArt {
    /** Android's adaptive icons are drawn on 108 units, of which the middle 72 are seen. */
    private const val BLEED = 108f / 72f

    /**
     * The density to ask Android for an icon at that is drawn [side] pixels wide. In [layers] it is 108 dp wide, and drawn with what
     * is past its edge; an old one is of 48 dp, and drawn a little larger than its side where it is a tile, see [large].
     */
    fun density(side: Int, layers: Boolean): Int = if (layers) densityFor(108, ceil(side * BLEED).toInt()) else densityFor(48, large(side))

    /**
     * An icon as a [look] wants it: see [glyph] and [colour]. One that is [marked] has a badge coming on it, and a sign makes room for that;
     * one that is [bare] lies in a row of a menu, small, and gives nothing of its size to a plate that it can do without.
     */
    fun of(icon: Drawable, look: IconLook, side: Int, cut: IconShape, plates: Plates, marked: Boolean = false, bare: Boolean = false): Drawn =
        if (look == IconLook.Glass) Drawn(glyph(icon, side, cut, marked), Plated.No) else colour(icon, side, cut, plates, marked, bare)

    /**
     * The icon of a shortcut with the [mark] of its app on it, small, where [badge] says: drawn in the same look, and cut
     * to the same shape. Around it on a picture there is a hair of a line, see [hairAround]. On glass, where the two are
     * drawings of one colour, it is a full tile of that colour, and the drawing of the app is a hole in it.
     */
    fun badged(icon: Drawn, mark: Drawable, look: IconLook, cut: IconShape, plates: Plates): Drawn {
        val glass = look == IconLook.Glass
        val shape = if (glass) cut.onGlass else cut
        val spot = cut.badge(glass)
        val side = icon.art.width
        val small = badgeSide(side, look, cut)
        val at = (side * spot.middle - small / 2f).roundToInt().toFloat()
        val badge = of(mark, look, small, shape, plates)
        val under = Paint(Paint.ANTI_ALIAS_FLAG)
        val around = side * if (glass) spot.gap else HAIR
        if (glass) {
            under.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            // The tile where there is nothing of the drawing: what was there goes.
            val tile = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_OUT)
            }
            Canvas(badge.art).drawPath(outline(shape, small.toFloat()), tile)
        } else {
            // Past the thread of light that it has along its edge.
            val rim = shape.points(small.toFloat(), small * 0.08f).map { it.toInt().coerceIn(0, small - 1) }
            under.color = hairAround(rim.chunked(2) { (x, y) -> badge.art.getPixel(x, y) })
        }
        val canvas = Canvas(icon.art)
        canvas.save()
        canvas.translate(at - around, at - around)
        canvas.drawPath(outline(shape, small + 2 * around), under)
        canvas.restore()
        canvas.drawBitmap(badge.art, at, at, null)
        badge.art.recycle()
        return Drawn(icon.art, together(icon.plated, badge.plated, plates))
    }

    /**
     * The icon of an app of another profile, as the work one, with the [sign] of that profile on it: Android's own, as Android drew it
     * [badgeSide] wide. It lies where the badge of a shortcut does, all inside the shape and beside the drawing of the icon, which was put
     * aside for it ([of], marked). On a picture it has a hair of a line around it, as that badge has: Android's is white, and so are many
     * icons. On glass, where the icon is a drawing of one colour, it is of that colour, with Android's drawing a hole in it (see [holed]),
     * and a gap around it.
     */
    fun profiled(icon: Drawn, sign: Bitmap, look: IconLook, cut: IconShape): Drawn {
        val glass = look == IconLook.Glass
        val spot = cut.badge(glass)
        val side = icon.art.width
        val small = sign.width
        val at = (side * spot.middle - small / 2f).roundToInt().toFloat()
        val around = side * if (glass) spot.gap else HAIR
        val pixels = sign.pixels()
        // Under it, its own outline a little larger: the gap, where the drawing of the icon goes, or the hair.
        val under = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val larger = RectF(at - around, at - around, at + small + around, at + small + around)
        val canvas = Canvas(icon.art)
        if (glass) {
            under.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            canvas.drawBitmap(sign, null, larger, under)
            sign.setPixels(holed(pixels), 0, small, 0, 0, small, small)
        } else {
            under.colorFilter = PorterDuffColorFilter(hairAround(pixels.filter { it ushr 24 >= SEEN }), PorterDuff.Mode.SRC_IN)
        }
        // Whatever Android draws, nothing of it is past the shape, nor on glass where the pane takes the light: it is drawn apart, and
        // cut there, and the edge of the icon is as it was.
        canvas.saveLayer(null, null)
        if (!glass) canvas.drawBitmap(sign, null, larger, under)
        canvas.drawBitmap(sign, at, at, null)
        mask(canvas, side, if (glass) outline(cut.onGlass, side.toFloat(), side * RIM) else outline(cut, side.toFloat()))
        canvas.restore()
        return icon
    }

    /**
     * The plate in a picture of two icons, [one] and [other]: that of either, where only one has one, or both the same. On two sides
     * it is the side of these [plates], which chose them: under the other side the two may lie on the same one, as another picture.
     */
    private fun together(one: Plated, other: Plated, plates: Plates): Plated = when {
        one == Plated.No -> other
        other == Plated.No || other == one -> one
        else -> plates.side
    }

    /** How large the icon of its app is on that of a shortcut, [side] pixels wide. */
    fun badgeSide(side: Int, look: IconLook, cut: IconShape): Int = (side * cut.badge(look == IconLook.Glass).size).roundToInt().coerceAtLeast(1)

    /** An icon as it is when its app has turned it off: still in its place, and plainly not to be opened. */
    fun faded(icon: Drawn, look: IconLook): Drawn {
        val out = createBitmap(icon.art.width, icon.art.height)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        if (look == IconLook.Glass) {
            paint.alpha = 96
        } else {
            paint.alpha = 132
            paint.colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        }
        Canvas(out).drawBitmap(icon.art, 0f, 0f, paint)
        icon.art.recycle()
        return Drawn(out, icon.plated)
    }

    /** The icon's own colours, cut to [cut] and with a thread of light on the edge, as thin as that of the glass. [marked] and [bare] are as in [of]. */
    fun colour(icon: Drawable, side: Int, cut: IconShape, plates: Plates, marked: Boolean = false, bare: Boolean = false): Drawn {
        val drawn = square(icon, side, cut, plates)
        if (bare && drawn.plated == plates.side) {
            // A menu is as light, or as dark, as the plates of its theme: what is seen on the plate it tries first is seen on the menu. And
            // it goes on being an icon of that side: in a theme of the other one it may need its plate.
            drawn.art.eraseColor(Color.TRANSPARENT)
            draw(icon, Canvas(drawn.art), side, 1f)
            return drawn
        }
        if (marked) aside(drawn.art, icon, groundOf(drawn.art.pixels(), side)?.colour) { square(icon, it, cut, plates).art }
        val canvas = Canvas(drawn.art)
        val shape = outline(cut, side.toFloat())
        mask(canvas, side, shape)
        thread(canvas, side.toFloat(), shape)
        mask(canvas, side, shape)
        // In a menu it has kept its plate because it is lost on the side of the theme, and is of that side: under a theme of the
        // other one it has none there.
        return if (bare && drawn.plated != Plated.No) Drawn(drawn.art, plates.side) else drawn
    }

    /** All that the shape [cut] is cut out of: the drawing of an [icon], and its ground up to the corners. */
    private fun square(icon: Drawable, side: Int, cut: IconShape, plates: Plates): Drawn {
        val out = createBitmap(side, side)
        val canvas = Canvas(out)
        var plated = Plated.No
        if (icon is AdaptiveIconDrawable) {
            draw(icon.background, canvas, side, BLEED)
            draw(icon.foreground, canvas, side, BLEED)
        } else {
            val seen = pixelsOf(icon, LOOKED)
            val own = ownColour(seen, LOOKED)
            val full = if (own == null) fullTile(seen, LOOKED) else null
            val disc = if (own == null && full == null) discOf(seen, LOOKED) else null
            if (own != null) {
                val large = (side * if (cut.square) LARGE else largestIn(cut.points(1f), seen, LOOKED, own)).roundToInt()
                val tile = ownTile(pixelsOf(icon, large), large, own)
                // A white tile is a stamp: its drawing, as large, lies on its own pale plate, as that of the others on theirs.
                val white = if (isWhite(own)) ownTile(seen, LOOKED, own)?.drawingAlone(LOOKED) else null
                val alone = white?.let { tile?.drawingAlone(large) }
                if (white != null && alone != null) {
                    out.middleOf(alone, large)
                    plated = onPale(canvas, white)
                } else {
                    tile?.let { out.middleOf(it.pixels, large) }
                    canvas.drawColor(own, PorterDuff.Mode.DST_OVER)
                }
            } else if (full != null) {
                fill(out, icon, full, cut)
            } else if (disc != null && (cut == IconShape.Circle && !disc.past || disc.even && !disc.ringed)) {
                // So is a white disc, where its ground is told along its rim. But a disc in a thin white ring, as the dial of a clock, is a
                // disc only in a round shape: in another its ring would go on to the corners and be a white tile, and it lies on its plate
                // as any old icon with an outline of its own.
                val on = if (isWhite(disc.colour)) onGround(seen, LOOKED) else null
                val white = on?.let { drawingOff(seen, LOOKED, it) }
                if (on != null && white != null && layAlone(out, icon, disc, cut, on)) {
                    plated = onPale(canvas, white)
                } else {
                    lay(out, icon, disc, cut)
                }
            } else {
                // An old icon has its own outline: it goes on a plate, a little smaller, light or dark and of its colour. Which one, its
                // drawing says: in the one size that it is looked at in, or it would be on one plate on the Home and on the other in the search.
                draw(icon, canvas, side, OLD)
                val plate = plates.under(seen)
                canvas.drawColor(plate.colour, PorterDuff.Mode.DST_OVER)
                plated = if (plate.light) Plated.Light else Plated.Dark
            }
        }
        return Drawn(out, plated)
    }

    /**
     * Puts the sign that an [icon] is, if it is one, beside the badge that comes on it, see [asideOf]: it is [drawn] again as large as it is
     * there, alone, and its [ground] goes on around it. On glass it has none.
     */
    private fun aside(out: Bitmap, icon: Drawable, ground: Int?, drawn: (side: Int) -> Bitmap) {
        if (signOf(pixelsOf(icon, LOOKED), LOOKED) == null) return
        fun alone(art: Bitmap) = art.pixels().also { for (at in it.indices) if (ground != null && apart(it[at], ground) <= SAME) it[at] = 0 }
        val aside = asideOf(alone(out), out.width) ?: return
        val sign = drawn((out.width * aside.part).roundToInt())
        sign.setPixels(alone(sign), 0, sign.width, 0, 0, sign.width, sign.height)
        out.eraseColor(ground ?: Color.TRANSPARENT)
        Canvas(out).drawBitmap(sign, (out.width * aside.x).roundToInt().toFloat(), (out.width * aside.y).roundToInt().toFloat(), null)
        sign.recycle()
    }

    private fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    /**
     * The drawing alone of an old [icon] that is a tile or a disc, in a square of [large]: of one colour, see [OwnTile], or with a ground,
     * see [onGround]. Null for another. What it is was seen in one size, or it would be a tile on the Home and none in the search.
     */
    private fun offTile(icon: Drawable, large: Int): IntArray? {
        val seen = pixelsOf(icon, LOOKED)
        val colour = ownColour(seen, LOOKED)
        if (colour == null) {
            if (fullTile(seen, LOOKED) == null && discOf(seen, LOOKED) == null) return null
            val on = onGround(seen, LOOKED) ?: return null
            return pixelsOf(icon, large).also { offGround(it, large, on) }
        }
        val found = ownTile(seen, LOOKED, colour)?.find(LOOKED) ?: return null
        return ownTile(pixelsOf(icon, large), large, colour)?.also { it.cutOut(large, found) }?.pixels
    }

    /**
     * Fills [out] with an old [icon] that is a [tile], see [FullTile]. In a square shape it is as large as the shape, and the line it has
     * along its edge is past that. A round one would cut away what it has near its corners: there it is smaller, and what is at its
     * sides goes on to the edge, see [goneOn]. So it is in a square shape if nothing of its drawing comes to them, and hardly smaller.
     */
    private fun fill(out: Bitmap, icon: Drawable, tile: FullTile, cut: IconShape) {
        val side = out.width
        val canvas = Canvas(out)
        val wide = tile.right - tile.left
        val high = tile.bottom - tile.top
        val size = side * if (!cut.square) FULL_ROUND / minOf(wide, high) else if (tile.even) FULL_EVEN / maxOf(wide, high) else FULL / minOf(wide, high)
        val x = (side - (tile.left + tile.right) * size) / 2
        val y = (side - (tile.top + tile.bottom) * size) / 2
        icon.setBounds(x.roundToInt(), y.roundToInt(), (x + size).roundToInt(), (y + size).roundToInt())
        icon.draw(canvas)
        val whole = closed(out.pixels(), side)
        out.setPixels(whole, 0, side, 0, 0, side, side)
        if (!cut.square || tile.even) {
            val on = goneOn(whole, side, (x + tile.left * size).roundToInt(), (y + tile.top * size).roundToInt(), (x + tile.right * size).roundToInt(), (y + tile.bottom * size).roundToInt(), even = cut.square)
            out.setPixels(on, 0, side, 0, 0, side, side)
        }
        // Round corners can be rounder than those of the shape.
        canvas.drawColor(tile.colour, PorterDuff.Mode.DST_OVER)
    }

    /**
     * Fills [out] with an old [icon] that is a [disc], see [Disc]. A round shape is as large as the disc, and the line that it has along
     * its rim is past that. In the others the disc is a little smaller, without that line and its shadow, and its colour goes on.
     */
    private fun lay(out: Bitmap, icon: Drawable, disc: Disc, cut: IconShape) {
        val side = out.width
        val canvas = Canvas(out)
        val round = cut == IconShape.Circle || cut == IconShape.Drop
        val wide = if (round && !disc.past) FULL else DISC
        val size = side * wide / disc.wide
        val x = side / 2f - disc.x * size
        val y = side / 2f - disc.y * size
        icon.setBounds(x.roundToInt(), y.roundToInt(), (x + size).roundToInt(), (y + size).roundToInt())
        icon.draw(canvas)
        if (disc.even && !disc.past) mask(canvas, side, outline(IconShape.Circle, side.toFloat(), side * (1 - wide * RIMLESS) / 2))
        canvas.drawColor(disc.colour, PorterDuff.Mode.DST_OVER)
    }

    /**
     * Puts under what is drawn in a [canvas] the pale plate of a [drawing], as it is alone at [LOOKED]: that of an old icon that was a white
     * tile or disc, which was drawn for a light ground. In every theme.
     */
    private fun onPale(canvas: Canvas, drawing: IntArray): Plated {
        canvas.drawColor(ownPlates(drawing).light, PorterDuff.Mode.DST_OVER)
        return Plated.Light
    }

    /**
     * Lays in [out] the drawing alone of an old [icon] that is a white [disc], as large and where [lay] would lay the disc, without
     * what was found [on] its ground. False where nothing of it is left, and nothing is laid.
     */
    private fun layAlone(out: Bitmap, icon: Drawable, disc: Disc, cut: IconShape, on: On): Boolean {
        val side = out.width
        val round = cut == IconShape.Circle || cut == IconShape.Drop
        val size = (side * (if (round && !disc.past) FULL else DISC) / disc.wide).roundToInt()
        val alone = drawingOff(pixelsOf(icon, size), size, on) ?: return false
        val x = (side / 2f - disc.x * size).roundToInt()
        val y = (side / 2f - disc.y * size).roundToInt()
        val picture = createBitmap(size, size)
        picture.setPixels(alone, 0, size, 0, 0, size, size)
        Canvas(out).drawBitmap(picture, x.toFloat(), y.toFloat(), null)
        picture.recycle()
        return true
    }

    /** A shape that has a square's corners, or nearly: the others cut away what an icon has near its own. */
    private val IconShape.square get() = this == IconShape.Squircle || this == IconShape.Square

    /** The points of an icon, all of it, [side] pixels wide. */
    private fun pixelsOf(icon: Drawable, side: Int): IntArray {
        val whole = createBitmap(side, side)
        val canvas = Canvas(whole)
        if (icon is AdaptiveIconDrawable) {
            draw(icon.background, canvas, side, BLEED)
            draw(icon.foreground, canvas, side, BLEED)
        } else draw(icon, canvas, side, 1f)
        return whole.pixels().also { whole.recycle() }
    }

    private fun large(side: Int) = (side * LARGE).roundToInt()

    /** Puts here what is in the middle of a square of [large] by [large] [pixels]. */
    private fun Bitmap.middleOf(pixels: IntArray, large: Int) = setPixels(pixels, (large - width) / 2 * (large + 1), large, 0, 0, width, height)

    /**
     * The thread of light on the [outline] of an icon, which is the middle of it: the half outside is cut away, and 0.7 dp are
     * left on an icon of 64. Under it a hair of dark, or a white icon would have no edge on a light dock.
     */
    private fun thread(canvas: Canvas, side: Float, outline: Path) {
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = side * THREAD
            color = Color.argb(16, 0, 0, 0)
        }
        canvas.drawPath(outline, line)
        // How opaque the paint is counts for what it is filled with too.
        line.color = Color.BLACK
        line.shader = LinearGradient(
            0f, 0f, side * 0.75f, side,
            LIGHT.map { (_, white) -> Color.argb(white, 255, 255, 255) }.toIntArray(),
            LIGHT.map { (at, _) -> at }.toFloatArray(),
            Shader.TileMode.CLAMP,
        )
        canvas.drawPath(outline, line)
    }

    /** Only the drawing, in white on nothing: the glass colours it. [cut] is the shape of that glass, and [marked] is as in [of]. */
    fun glyph(icon: Drawable, side: Int, cut: IconShape = IconShape.Squircle, marked: Boolean = false): Bitmap {
        val out = drawing(icon, side, cut)
        if (marked) aside(out, icon, null) { drawing(icon, it, cut) }
        // One that its app made for glass can go on past the edge: it ends where the glass takes the light.
        mask(Canvas(out), side, outline(cut, side.toFloat(), side * RIM))
        return out
    }

    private fun drawing(icon: Drawable, side: Int, cut: IconShape): Bitmap {
        (icon as? AdaptiveIconDrawable)?.monochrome?.let { mono ->
            val out = createBitmap(side, side)
            draw(mono, Canvas(out), side, BLEED)
            return whiten(out)
        }
        // No drawing of its own: take what stands out from the icon's background.
        val whole = createBitmap(side, side)
        val large = large(side)
        val alone = if (icon is AdaptiveIconDrawable) null else offTile(icon, large)
        if (alone != null) {
            // The drawing alone, and no larger than those of the others: its tile was in place of the glass.
            val tile = createBitmap(large, large)
            tile.setPixels(alone, 0, large, 0, 0, large, large)
            val size = (large * within(alone, large, side * DRAWING)).roundToInt()
            val from = (side - size) / 2
            Canvas(whole).drawBitmap(tile, null, Rect(from, from, from + size, from + size), Paint(Paint.FILTER_BITMAP_FLAG))
            tile.recycle()
            return whole
        }
        // How it is told from that is found in one size, or it would be a drawing on the Home and a blot in the search.
        val (seen, ground) = onItsGround(icon, LOOKED)
        val found = find(seen, LOOKED, ground)
        val (pixels, behind) = onItsGround(icon, side)
        cutOut(pixels, side, behind.takeIf { ground != null }, found)
        whole.setPixels(pixels, 0, side, 0, 0, side, side)
        // An old one is never as large as its square.
        if (icon !is AdaptiveIconDrawable) return whole
        cutOut(seen, LOOKED, ground, found)
        return if (fills(seen, LOOKED)) pictured(whole, cut) else whole
    }

    /** An [icon] with no drawing of its own in a square of [side], and what is behind each point of it, see [groundBehind]: null where that can't be told. */
    private fun onItsGround(icon: Drawable, side: Int): Pair<IntArray, IntArray?> {
        val whole = createBitmap(side, side)
        val canvas = Canvas(whole)
        fun pixels() = IntArray(side * side).also { whole.getPixels(it, 0, side, 0, 0, side, side) }
        var behind: IntArray? = null
        if (icon is AdaptiveIconDrawable) {
            draw(icon.foreground, canvas, side, BLEED)
            val front = pixels()
            whole.eraseColor(Color.TRANSPARENT)
            draw(icon.background, canvas, side, BLEED)
            behind = groundBehind(pixels(), front)
            draw(icon.foreground, canvas, side, BLEED)
        } else draw(icon, canvas, side, OLD)
        return (pixels() to behind).also { whole.recycle() }
    }

    /**
     * The [drawing] of an icon that [fills] its square, as a landscape does. Its ground is a part of it: it is a small picture in the
     * middle of the glass, of the shape of the icon and as large as the drawings of the others, faint where the ground was.
     */
    private fun pictured(drawing: Bitmap, cut: IconShape): Bitmap {
        val side = drawing.width
        val from = (side * (1f - DRAWING) / 2f).roundToInt()
        val small = side - 2 * from
        val picture = createBitmap(small, small)
        val canvas = Canvas(picture)
        canvas.drawColor(Color.argb((255 * FAINT).roundToInt(), 255, 255, 255))
        canvas.drawBitmap(drawing, null, Rect(0, 0, small, small), Paint(Paint.FILTER_BITMAP_FLAG))
        mask(canvas, small, outline(cut, small.toFloat()))
        drawing.eraseColor(Color.TRANSPARENT)
        Canvas(drawing).drawBitmap(picture, from.toFloat(), from.toFloat(), null)
        picture.recycle()
        return drawing
    }

    /**
     * The drawing of an [icon] that is a sign, white on nothing, cut where it ends and [long] on its longer side. One with a
     * drawing that Android can colour, [mono], says itself that it is; the others are looked at, see [signOf]. Null for a picture.
     */
    fun sign(icon: Drawable, mono: Drawable?, long: Int): Bitmap? {
        // Two or three times as large as it will be, for most of them: the ground is around it.
        val side = long * 4
        val whole = createBitmap(side, side)
        val canvas = Canvas(whole)
        if (mono != null) {
            draw(mono, canvas, side, BLEED)
            whiten(whole)
        } else if (icon is AdaptiveIconDrawable) {
            draw(icon.background, canvas, side, BLEED)
            draw(icon.foreground, canvas, side, BLEED)
        } else {
            draw(icon, canvas, side, 1f)
        }
        val pixels = IntArray(side * side)
        whole.getPixels(pixels, 0, side, 0, 0, side, side)
        val sign = if (mono != null) pixels else signOf(pixels, side) ?: return null
        val (left, top, right, bottom) = boxOf(sign, side) ?: return null
        whole.setPixels(sign, 0, side, 0, 0, side, side)
        val scale = long.toFloat() / maxOf(right - left, bottom - top)
        val wide = ((right - left) * scale).roundToInt().coerceAtLeast(1)
        val high = ((bottom - top) * scale).roundToInt().coerceAtLeast(1)
        val out = createBitmap(wide, high)
        val alone = halved(Bitmap.createBitmap(whole, left, top, right - left, bottom - top), wide)
        Canvas(out).drawBitmap(alone, null, Rect(0, 0, wide, high), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun draw(what: Drawable?, canvas: Canvas, side: Int, scale: Float) {
        what ?: return
        val size = (side * scale).toInt()
        val from = (side - size) / 2
        what.setBounds(from, from, from + size, from + size)
        what.draw(canvas)
    }

    /** The points of the first shape of the icons, [inset] inside its edge all round: x, y, x, y, ... */
    fun outlinePoints(side: Float, inset: Float): FloatArray = IconShape.Squircle.points(side, inset)

    private fun outline(cut: IconShape, side: Float, inset: Float = 0f): Path {
        val points = cut.points(side, inset)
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

    /** Rounding of an icon of the first shape, as a part of its side. */
    const val RADIUS = 17f / 60f

    /** How wide the thread of light on the outline of an icon is, as a part of its side: half of it is seen. */
    private const val THREAD = 0.022f

    /** How much white there is along that thread, of 255, from the corner that the light comes from to the other side. */
    val LIGHT = listOf(0f to 88, 0.55f to 28, 1f to 44)

    /** How much of the hair of a line under a badge is seen around it, as a part of the side of the icon. */
    internal const val HAIR = 0.010f

    /** How large an old icon is drawn on its plate, or on glass, as a part of the side: beside the others it looks as large as they do. */
    private const val OLD = 0.72f

    /** How large an old icon is that is a tile, as a part of the side of a square shape: the line along its edge is past that of the shape. */
    private const val FULL = 1.04f

    /** And cut to a circle, a drop or a hexagon: larger, what it has near its corners would go. */
    private const val FULL_ROUND = 0.86f

    /** And in a square shape if its sides go on: as large as that of one colour, see [large], with room around its drawing. */
    private const val FULL_EVEN = 0.96f

    /** How wide an old icon is that is a disc, as a part of the side of a shape that is not round: around it there is its own colour. */
    private const val DISC = 0.90f

    /** And how much of it is left without its rim. */
    private const val RIMLESS = 0.955f

    /** An icon is looked at this large to know what it is, and where its drawing is: as large as the finest that Android has of an old one. */
    private const val LOOKED = 192

    /** How large the drawings of the others are on glass, at the most, as a part of its side: so is that of a tile, and what is [pictured]. */
    private const val DRAWING = 0.66f

    /** What a drawing leaves free along the edge of its glass, as a part of the side. */
    const val RIM = 0.04f
}
