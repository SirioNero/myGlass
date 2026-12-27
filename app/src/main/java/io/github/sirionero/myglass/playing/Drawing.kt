package io.github.sirionero.myglass.playing

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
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

/** How round a cover is: the pane it lies on is 30, and it is 16 further in. Their curves are one beside the other. */
private val ROUND = 14.dp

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
 * What plays, in a part [laid] out in the widget that this canvas is of. Nothing in it moves by itself: only what takes the place
 * of something else fades into it, each thing by itself, and what stays the same stays still.
 *
 * @param pushed how large each key is, under a finger
 */
internal fun DrawScope.drawPlaying(frame: Frame, laid: Laid, inks: Inks, theme: Theme, shape: IconShape, measurer: TextMeasurer, locale: Locale, pushed: (Key) -> Float) {
    translate(laid.at.x.dp.toPx(), laid.at.y.dp.toPx()) {
        val layout = laid.layout
        drawFace(frame.face, layout, inks, theme, shape)
        frame.words.each { words, seen -> drawWords(words, layout, inks, seen, measurer, locale) }
        frame.keys.each { keys, seen -> drawKeys(keys, layout, inks.ink, seen, pushed) }
    }
}

/** What goes, and what comes in its place. */
private inline fun <T : Any> Turn<T>.each(draw: (T, Float) -> Unit) {
    before?.let { draw(it, 1f - come) }
    now?.let { draw(it, come) }
}

private fun DrawScope.square(of: Rect) = Rect(Offset(of.left.dp.toPx(), of.top.dp.toPx()), Size(of.width.dp.toPx(), of.height.dp.toPx()))

private fun DrawScope.drawFace(face: Turn<Face>, layout: PlayingLayout, inks: Inks, theme: Theme, shape: IconShape) {
    // A cover comes over the one before, which stays whole under it until it is hidden: both half there would be a dip.
    val covers = face.before?.art == Art.Cover && face.now?.art == Art.Cover
    val cover = square(layout.cover)
    val outline by lazy(LazyThreadSafetyMode.NONE) { Path().apply { addOutline(Squircle(ROUND, theme.look.glass.corner).createOutline(cover.size, layoutDirection, this@drawFace)) } }
    face.each { one, come ->
        val seen = inks.alpha * if (covers && one === face.before) 1f else come
        val picture = one.picture
        when (one.art) {
            Art.Cover -> if (picture != null) translate(cover.left, cover.top) { clipPath(outline) { drawSquare(picture, Rect(Offset.Zero, cover.size), seen) } }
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
                    drawPath(PATHS.getValue(Mark.Note.path), inks.ink, come, Stroke(NOTE_LINE.toPx() / times, cap = StrokeCap.Round, join = StrokeJoin.Round))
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

private fun DrawScope.drawWords(words: Words, layout: PlayingLayout, inks: Inks, seen: Float, measurer: TextMeasurer, locale: Locale) {
    val across = layout.across(words.which) ?: return
    val room = Constraints(maxWidth = (across.endInclusive - across.start).dp.roundToPx())
    fun lay(text: String, large: Float, weight: Int, step: Float, lines: Int): TextLayoutResult = measurer.measure(
        text,
        TextStyle(
            fontFamily = TextFont,
            fontWeight = FontWeight(weight),
            fontSize = (large * layout.letters).dp.toSp(),
            lineHeight = (step * layout.letters).dp.toSp(),
            // All of it begins on one line, in whatever way it is read.
            textAlign = TextAlign.Left,
        ),
        TextOverflow.Ellipsis,
        maxLines = lines,
        constraints = room,
    )

    fun title(lines: Int) = lay(words.title, PlayingLayout.TITLE, 600, PlayingLayout.STEP, lines)
    fun under(lines: Int) = words.under?.let { lay(it, PlayingLayout.SMALL, 500, PlayingLayout.LINE, lines) }

    fun put(text: TextLayoutResult, base: Float, colour: Color) = drawText(text, colour, Offset(across.start.dp.toPx(), base.dp.toPx() - text.firstBaseline), seen)

    val at = layout.write(words.art, words.which, words.label != null, { title(it).lineCount }, { most -> if (most == 0) 0 else under(most)?.lineCount ?: 0 })
    if (at.label != null && words.label != null) put(lay(words.label.uppercase(locale), PlayingLayout.LABEL, 600, PlayingLayout.LINE, 1), at.label, inks.label)
    if (at.titles > 0) put(title(at.titles), at.title, inks.ink)
    if (at.unders > 0) under(at.unders)?.let { put(it, at.under, inks.ink) }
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
