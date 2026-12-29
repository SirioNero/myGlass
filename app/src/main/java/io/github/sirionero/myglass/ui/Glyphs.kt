package io.github.sirionero.myglass.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How thick the line of a sign is, however large the sign: as the stems of the words beside it are, or a little more. */
internal val LINE = 1.6.dp

/** The line of a sign beside a word in the weight of a button. */
internal val BOLD_LINE = 1.8.dp

/** The app's own signs, drawn with one line on a 24 by 24 square. */
enum class Glyph(val path: String) {
    Plus("M12 5V19M5 12H19"),
    Minus("M6 12H18"),
    Close("M6 6L18 18M18 6L6 18"),
    Check("M5 12.5L10 17.5L19.5 7"),
    Search("M11 5A6 6 0 1 1 11 17A6 6 0 1 1 11 5M15.5 15.5L20 20"),
    Trash("M4.5 7H19.5M9 7V6A1.75 1.75 0 0 1 10.75 4.25H13.25A1.75 1.75 0 0 1 15 6V7M6.5 7L7.3 17.9A2 2 0 0 0 9.3 19.75H14.7A2 2 0 0 0 16.7 17.9L17.5 7"),
    Copy(
        "M11.25 9H17.25A2.25 2.25 0 0 1 19.5 11.25V17.25A2.25 2.25 0 0 1 17.25 19.5H11.25A2.25 2.25 0 0 1 9 17.25V11.25A2.25 2.25 0 0 1 11.25 9" +
            "M15 9V6.75A2.25 2.25 0 0 0 12.75 4.5H6.75A2.25 2.25 0 0 0 4.5 6.75V12.75A2.25 2.25 0 0 0 6.75 15H9",
    ),
    Up("M12 19V5.5M6 11.5L12 5.5L18 11.5"),
    Down("M12 5V18.5M6 12.5L12 18.5L18 12.5"),
    Fold("M7 9.5L12 14.5L17 9.5"),
    Share("M12 15V4M8 8L12 4L16 8M6 12V17.5A2 2 0 0 0 8 19.5H16A2 2 0 0 0 18 17.5V12"),

    /** That what is touched opens another app: one goes out of here. */
    Out("M14 5.5H18.5V10M18.5 5.5L11.5 12.5M17 13.5V17A1.5 1.5 0 0 1 15.5 18.5H7A1.5 1.5 0 0 1 5.5 17V8.5A1.5 1.5 0 0 1 7 7H10.5"),
    Paste(
        "M8.5 6H7.75A2 2 0 0 0 5.75 8V18A2 2 0 0 0 7.75 20H16.25A2 2 0 0 0 18.25 18V8A2 2 0 0 0 16.25 6H15.5" +
            "M9.75 4H14.25A1.25 1.25 0 0 1 15.5 5.25V6.75A1.25 1.25 0 0 1 14.25 8H9.75A1.25 1.25 0 0 1 8.5 6.75V5.25A1.25 1.25 0 0 1 9.75 4",
    ),
    Photo(
        "M6.5 5.5H17.5A2.5 2.5 0 0 1 20 8V16A2.5 2.5 0 0 1 17.5 18.5H6.5A2.5 2.5 0 0 1 4 16V8A2.5 2.5 0 0 1 6.5 5.5" +
            "M4.5 16L9 11.5L12.75 15L15 13L19.5 17M15.25 9.25V9.35",
    ),
    Home("M4.5 11.5L12 5L19.5 11.5M6.5 10V17A2 2 0 0 0 8.5 19H15.5A2 2 0 0 0 17.5 17V10"),
    Unlock("M7.5 11H16.5A1.5 1.5 0 0 1 18 12.5V18A1.5 1.5 0 0 1 16.5 19.5H7.5A1.5 1.5 0 0 1 6 18V12.5A1.5 1.5 0 0 1 7.5 11M8.5 11V8A3.5 3.5 0 0 1 15.3 6.8M12 14.6V15.9"),
    Pages("M10 5H14A2.25 2.25 0 0 1 16.25 7.25V16.75A2.25 2.25 0 0 1 14 19H10A2.25 2.25 0 0 1 7.75 16.75V7.25A2.25 2.25 0 0 1 10 5M4.25 8V16M19.75 8V16"),
    /** A drop of glass with the light on it. */
    Look("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4M7.6 12A4.4 4.4 0 0 1 12 7.6"),

    /**
     * The day, beside the name of the theme that the phone has by day; drawn small, as a word is. Its rays are long for its
     * size: at 14 dp, with the line and its round ends, short ones are dots around a ring, and the name would seem to have
     * a cogwheel beside it.
     */
    Sun(
        "M12 7.8A4.2 4.2 0 1 0 12 16.2A4.2 4.2 0 1 0 12 7.8M12 4L12 1.6M17.66 6.34L19.35 4.65M20 12L22.4 12M17.66 17.66L19.35 19.35" +
            "M12 20L12 22.4M6.34 17.66L4.65 19.35M4 12L1.6 12M6.34 6.34L4.65 4.65",
    ),

    /** And the night. */
    Moon("M19.5 13.21A7.6 7.6 0 1 1 11.55 4.41A6 6 0 0 0 19.5 13.21Z"),
    Info("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4M12 11V16M12 8V8.1"),
    Undo("M8.5 5L4.5 9L8.5 13M4.5 9H14A5 5 0 0 1 14 19H10"),
    Larger("M13.5 4.5H19.5V10.5M19.5 4.5L13.5 10.5M10.5 19.5H4.5V13.5M4.5 19.5L10.5 13.5"),
    Smaller("M19.5 10.5H13.5V4.5M13.5 10.5L19.5 4.5M4.5 13.5H10.5V19.5M10.5 13.5L4.5 19.5"),
    Edit("M5 19L6 15L15.5 5.5L18.5 8.5L9 18Z"),
    Folder(
        "M7 4.5H17A2.5 2.5 0 0 1 19.5 7V17A2.5 2.5 0 0 1 17 19.5H7A2.5 2.5 0 0 1 4.5 17V7A2.5 2.5 0 0 1 7 4.5" +
            "M9.1 8.3A0.8 0.8 0 1 0 9.1 9.9A0.8 0.8 0 1 0 9.1 8.3M14.9 8.3A0.8 0.8 0 1 0 14.9 9.9A0.8 0.8 0 1 0 14.9 8.3" +
            "M9.1 14.1A0.8 0.8 0 1 0 9.1 15.7A0.8 0.8 0 1 0 9.1 14.1M14.9 14.1A0.8 0.8 0 1 0 14.9 15.7A0.8 0.8 0 1 0 14.9 14.1",
    ),

    /** One of files, with its tab: [Folder] is one of apps. */
    Files("M6.5 5.75H9.2A2 2 0 0 1 10.7 6.4L11.7 7.55A2 2 0 0 0 13.2 8.2H17.5A2 2 0 0 1 19.5 10.2V16.5A2 2 0 0 1 17.5 18.5H6.5A2 2 0 0 1 4.5 16.5V7.75A2 2 0 0 1 6.5 5.75"),

    /** The apps of a folder, each on its own again. */
    Split(
        "M6.25 4.5H8.25A1.75 1.75 0 0 1 10 6.25V8.25A1.75 1.75 0 0 1 8.25 10H6.25A1.75 1.75 0 0 1 4.5 8.25V6.25A1.75 1.75 0 0 1 6.25 4.5" +
            "M15.75 4.5H17.75A1.75 1.75 0 0 1 19.5 6.25V8.25A1.75 1.75 0 0 1 17.75 10H15.75A1.75 1.75 0 0 1 14 8.25V6.25A1.75 1.75 0 0 1 15.75 4.5" +
            "M6.25 14H8.25A1.75 1.75 0 0 1 10 15.75V17.75A1.75 1.75 0 0 1 8.25 19.5H6.25A1.75 1.75 0 0 1 4.5 17.75V15.75A1.75 1.75 0 0 1 6.25 14" +
            "M15.75 14H17.75A1.75 1.75 0 0 1 19.5 15.75V17.75A1.75 1.75 0 0 1 17.75 19.5H15.75A1.75 1.75 0 0 1 14 17.75V15.75A1.75 1.75 0 0 1 15.75 14",
    ),

    /** Away from where it is, but not from the phone: that is [Trash]. */
    Remove("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4M8.5 12H15.5"),

    /** A bottle with sake in it, for Binks: the way to pour one in Bitcoin. */
    Bottle("M10.25 3.75H13.75M11 3.75V7.25C11 8.25 7.25 9.5 7.25 12.75V18.25A2 2 0 0 0 9.25 20.25H14.75A2 2 0 0 0 16.75 18.25V12.75C16.75 9.5 13 8.25 13 7.25V3.75M7.25 13.75H16.75"),

    /** And the way with Lightning. */
    Bolt("M13.25 3.75L6.75 13H11.75L10.75 20.25L17.25 11H12.25Z"),

    /** What a music app plays at once: its middle is that of the square, as the eye sees a triangle. */
    Play("M8.9 6.3V17.7L18.3 12Z"),
}

/**
 * How many times as large as it is said a sign is beside a word: larger letters have it larger with them, up to half as large
 * again, from where it would be seen before the word. One that is alone, in a round button, stays as it is.
 */
internal fun besideWords(fontScale: Float): Float = fontScale.coerceIn(1f, 1.5f)

@Composable
fun besideWords(): Float = besideWords(LocalDensity.current.fontScale)

/** A sign beside a word, which it grows with ([besideWords]), and its line with it. */
@Composable
fun WordGlyph(glyph: Glyph, colour: Color, size: Dp, line: Dp = LINE, modifier: Modifier = Modifier) {
    val times = besideWords()
    GlyphIcon(glyph, colour, modifier, size * times, line * times)
}

@Composable
fun GlyphIcon(glyph: Glyph, colour: Color, modifier: Modifier = Modifier, size: Dp = 22.dp, line: Dp = LINE) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 24f
        scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(path, colour, style = Stroke(line.toPx() / k, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
