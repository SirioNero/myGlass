package io.github.sirionero.myglass.playing

import android.graphics.Paint
import android.util.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.glass.drawTile
import io.github.sirionero.myglass.search.Mark
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.ui.LINE
import io.github.sirionero.myglass.ui.TextFont
import io.github.sirionero.myglass.ui.Theme
import java.util.Locale
import kotlin.math.roundToInt

/** The line of a note alone, which is larger than any other sign. */
private val NOTE_LINE = 2.dp

/** A key that the app has no answer for is there, so that nothing moves when it does: but it is seen that it isn't one now. */
private const val UNLIT = 0.3f

/** The signs of the keys, full, on a 24 by 24 square; that of a note is [Mark.Note]. */
private const val PLAY = "M8.5 5.8L18.5 12L8.5 18.2Z"
private const val PAUSE = "M7.4 6H9.6V18H7.4ZM14.4 6H16.6V18H14.4Z"
private const val AFTER = "M6.5 6.9L14.6 12L6.5 17.1ZM17.6 6.9V17.1"
private const val BEFORE = "M17.5 6.9L9.4 12L17.5 17.1ZM6.4 6.9V17.1"
private val PATHS by lazy { listOf(PLAY, PAUSE, AFTER, BEFORE, Mark.Note.path).associateWith { PathParser().parsePathString(it).toPath() } }

/** A triangle has its weight on its left: it is in the middle of the others a hair before it. */
private val OPTICAL = (-0.4f).dp

/** The colours that it is drawn in: of all that is written, of the name of the app, and of the tile of an icon that the theme draws on one; and how much there is of what has colours of its own. */
internal class Inks(val ink: Color, val label: Color, val tile: Color, val icons: Theme, val alpha: Float)

/**
 * What a cover is drawn with. Its outline is filled with the [picture], and not the picture cut to the outline, whose edge would be in
 * steps where it is small. What fills it is made once, and the outline once for each size that it has: not at every frame.
 */
internal class Filled(private val picture: ImageBitmap) {
    private val brush = ShaderBrush(ImageShader(picture))

    /** By how round it is, in pixels of the picture, and by the curve of its corners. Only the last ones: a widget that a finger is resizing has another at each frame. */
    private val outlines = LruCache<Pair<Float, Float>, Path>(8)

    /** Draws it in this [box] of [on], so [rounded] and with corners of the curve that the glass has ([corner]), and so much of it [seen]. */
    fun draw(on: DrawScope, box: Rect, rounded: Dp, corner: Float, seen: Float) = with(on) {
        // In whole pixels: where it is as large as the picture, each of them is one of that.
        val times = box.width.roundToInt() / picture.width.toFloat()
        val round = rounded / times
        val outline = outlines[round.value to corner] ?: Path().also {
            it.addOutline(Squircle(round, corner).createOutline(Size(picture.width.toFloat(), picture.height.toFloat()), layoutDirection, this))
            outlines.put(round.value to corner, it)
        }
        withTransform({
            translate(box.left, box.top)
            scale(times, times, Offset.Zero)
        }) { drawPath(outline, brush, seen) }
    }
}

/**
 * What plays, in a part [laid] out in the widget that this canvas is of. Nothing in it moves by itself: only what takes the place
 * of something else fades into it, each thing by itself, and what stays the same stays still.
 *
 * @param pushed how large each key is, under a finger
 * @param round how round the cover is, in dp, where it is ([io.github.sirionero.myglass.widget.coverRound])
 */
internal fun DrawScope.drawPlaying(frame: Frame, laid: Laid, inks: Inks, theme: Theme, shape: IconShape, measurer: TextMeasurer, locale: Locale, pushed: (Key) -> Float, round: Float) {
    translate(laid.at.x.dp.toPx(), laid.at.y.dp.toPx()) {
        val layout = laid.layout
        // Words that have the place of the note leave it out, as much as they are there: only those that are to be whole may.
        var noted = 1f
        frame.words.each({ last, next -> last.same(next, layout) }) { words, seen -> if (words.whole && !drawWords(words, layout, inks, seen, measurer, locale, draw = false)) noted -= seen }
        drawFace(frame.face, layout, inks, theme, shape, noted.coerceAtLeast(0f), round.dp)
        frame.words.each({ last, next -> last.same(next, layout) }) { words, seen -> drawWords(words, layout, inks, seen, measurer, locale) }
        frame.keys.each({ last, next -> last.same(next, layout) }) { keys, seen -> drawKeys(keys, layout, inks.ink, seen, pushed) }
    }
}

/** What goes, and what comes in its place. Where the two look the [same] it is there already: one fading into itself is a dip. */
private inline fun <T : Any> Turn<T>.each(same: (T, T) -> Boolean = { _, _ -> false }, draw: (T, Float) -> Unit) {
    val stays = before != null && now != null && same(before, now)
    if (before != null && !stays) draw(before, 1f - come)
    if (now != null) draw(now, if (stays) 1f else come)
}

private fun DrawScope.square(of: Rect) = Rect(Offset(of.left.dp.toPx(), of.top.dp.toPx()), Size(of.width.dp.toPx(), of.height.dp.toPx()))

/** What is in the place of the cover, which is so [round]; of a note only so much ([noted]): words may have its place. */
private fun DrawScope.drawFace(face: Turn<Face>, layout: PlayingLayout, inks: Inks, theme: Theme, shape: IconShape, noted: Float, round: Dp) {
    // A cover comes over the one before, which stays whole under it until it is hidden: both half there would be a dip.
    val covers = face.before?.art == Art.Cover && face.now?.art == Art.Cover
    face.each { one, come ->
        val seen = inks.alpha * if (covers && one === face.before) 1f else come
        val picture = one.picture
        when (one.art) {
            Art.Cover -> one.filled?.draw(this, square(layout.cover), round, theme.look.glass.corner, seen)
            Art.Icon -> if (picture != null) {
                val box = square(layout.icon)
                if (theme.look.icons == IconLook.Glass) {
                    drawTile(inks.tile.copy(alpha = inks.tile.alpha * seen), box.topLeft, box.size, box.width * (shape.radius ?: 0.5f), theme.look.glass.corner)
                    drawSquare(picture, box, seen, ColorFilter.tint(inks.icons.iconInk(one.key.orEmpty())))
                } else {
                    drawSquare(picture, box, seen)
                }
            }
            Art.Note -> {
                val box = square(layout.note(one.alone))
                val times = box.width / 24f
                withTransform({
                    translate(box.left, box.top)
                    scale(times, times, Offset.Zero)
                }) {
                    drawPath(PATHS.getValue(Mark.Note.path), inks.ink, come * noted, Stroke(NOTE_LINE.toPx() / times, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }
}

private fun DrawScope.drawSquare(picture: ImageBitmap, box: Rect, seen: Float, filter: ColorFilter? = null) = drawImage(
    picture,
    dstOffset = IntOffset(box.left.roundToInt(), box.top.roundToInt()),
    dstSize = IntSize(box.width.roundToInt(), box.height.roundToInt()),
    alpha = seen,
    colorFilter = filter,
    filterQuality = FilterQuality.Medium,
)

/** The words, where they are, and whether the note over them is there or they have its place ([Written.noted]): only that, if not to [draw]. */
private fun DrawScope.drawWords(words: Words, layout: PlayingLayout, inks: Inks, seen: Float, measurer: TextMeasurer, locale: Locale, draw: Boolean = true): Boolean {
    val across = layout.across(words.which) ?: return true
    val room = Constraints(maxWidth = (across.endInclusive - across.start).dp.roundToPx())
    fun lay(text: String, large: Float, weight: Int, step: Float, lines: Int): TextLayoutResult = evenly { even ->
        measurer.measure(
            text,
            TextStyle(
                fontFamily = TextFont,
                fontWeight = FontWeight(weight),
                fontSize = (large * layout.letters).dp.toSp(),
                lineHeight = (step * layout.letters).dp.toSp(),
                // All of it begins on one line, in whatever way it is read.
                textAlign = TextAlign.Left,
            ).let { if (even) it.copy(lineBreak = LineBreak.Heading) else it },
            TextOverflow.Ellipsis,
            maxLines = lines,
            constraints = room,
        )
    }

    fun title(lines: Int) = lay(words.title, PlayingLayout.TITLE, 600, PlayingLayout.STEP, lines)
    fun under(lines: Int) = words.under?.let { lay(it, PlayingLayout.SMALL, 500, PlayingLayout.LINE, lines) }

    fun put(text: TextLayoutResult, base: Float, colour: Color) = drawText(text, colour, Offset(across.start.dp.toPx(), base.dp.toPx() - text.firstBaseline), seen)

    val at = layout.write(words.art, words.which, words.label != null, { title(it).lineCount }, { most -> if (most == 0) 0 else under(most)?.lineCount ?: 0 }, words.whole)
    if (!draw) return at.noted
    if (at.label != null && words.label != null) put(lay(words.label.uppercase(locale), PlayingLayout.LABEL, 600, PlayingLayout.LINE, 1), at.label, inks.label)
    if (at.titles > 0) put(title(at.titles), at.title, inks.ink)
    if (at.unders > 0) under(at.unders)?.let { put(it, at.under, inks.ink) }
    return at.noted
}

/**
 * A text as [lay] lays it out, with lines as alike as they can be where it is all there on more than one: «Una luce accesa fino a /
 * tardi» left a word alone on the second. Where that takes more lines, or cuts it, it is as it was. The measurer keeps both: a text
 * that has the same room is laid out once, and not again at every frame.
 */
internal inline fun evenly(lay: (even: Boolean) -> TextLayoutResult): TextLayoutResult {
    val plain = lay(false)
    if (plain.lineCount < 2 || plain.didOverflowHeight || plain.isLineEllipsized(plain.lineCount - 1)) return plain
    val even = lay(true)
    return if (even.lineCount == plain.lineCount && !even.didOverflowHeight && !even.isLineEllipsized(even.lineCount - 1)) even else plain
}

private fun DrawScope.drawKeys(keys: Lit, layout: PlayingLayout, ink: Color, seen: Float, pushed: (Key) -> Float) = drawIntoCanvas { canvas ->
    // Full and with a round line, in one: two that are half there would be seen one over the other.
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL_AND_STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    for (spot in layout.keys(keys.which)) {
        val path = when (spot.key) {
            Key.Before -> BEFORE
            Key.Play -> if (keys.plays) PAUSE else PLAY
            Key.After -> AFTER
        }
        val times = spot.side.dp.toPx() / 24f * pushed(spot.key)
        val middle = Offset(spot.centre.x.dp.toPx() + if (path == PLAY) OPTICAL.toPx() else 0f, spot.centre.y.dp.toPx())
        paint.color = ink.copy(alpha = ink.alpha * seen * if (spot.key in keys.lit) 1f else UNLIT).toArgb()
        paint.strokeWidth = LINE.toPx() * 24f / spot.side.dp.toPx()
        val native = canvas.nativeCanvas
        native.save()
        native.translate(middle.x - 12f * times, middle.y - 12f * times)
        native.scale(times, times)
        native.drawPath(PATHS.getValue(path).asAndroidPath(), paint)
        native.restore()
    }
}
