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
    Close("M6.5 6.5L17.5 17.5M17.5 6.5L6.5 17.5"),
    Check("M5 12.5L10 17.5L19.5 7"),
    Search("M11 5A6 6 0 1 1 11 17A6 6 0 1 1 11 5M15.5 15.5L20 20"),
    Trash("M5 7H19M9.5 7V5H14.5V7M7 7L8 19.5H16L17 7M10.5 10.5V16M13.5 10.5V16"),
    Copy("M9 9H19V19H9ZM15 9V5H5V15H9"),
    Up("M12 19V5.5M6 11.5L12 5.5L18 11.5"),
    Down("M12 5V18.5M6 12.5L12 18.5L18 12.5"),
    Fold("M7 9.5L12 14.5L17 9.5"),
    Share("M12 15V4M8 8L12 4L16 8M6 12V19.5H18V12"),
    Paste("M8 6H6V20H18V6H16M9 4H15V8H9Z"),
    Photo("M4 6H20V18H4ZM4 15.5L9 11L13 14.5L15.5 12.5L20 16.5M15.5 9.2V9.3"),
    Home("M4.5 11.5L12 5L19.5 11.5M6.5 10V19H17.5V10"),
    Unlock("M7.5 11H16.5A1.5 1.5 0 0 1 18 12.5V18A1.5 1.5 0 0 1 16.5 19.5H7.5A1.5 1.5 0 0 1 6 18V12.5A1.5 1.5 0 0 1 7.5 11M8.5 11V8A3.5 3.5 0 0 1 15.3 6.8M12 14.6V15.9"),
    Widget("M5 5H11V11H5ZM13 5H19V11H13ZM5 13H19V19H5Z"),
    Pages("M8 5.5H16V18.5H8ZM4.5 8V16M19.5 8V16"),
    Look("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4M12 4V20M12 8.5H18.9M12 12H20M12 15.5H18.9"),
    Info("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4M12 11V16M12 8V8.1"),
    Undo("M8.5 6L4.5 10L8.5 14M4.5 10H14A5 5 0 0 1 14 20H10"),
    Larger("M13.5 5H19V10.5M19 5L13.5 10.5M10.5 19H5V13.5M5 19L10.5 13.5"),
    Smaller("M19 10.5H13.5V5M13.5 10.5L19 5M5 13.5H10.5V19M10.5 13.5L5 19"),
    Edit("M5 19L6 15L15.5 5.5L18.5 8.5L9 18Z"),
    Folder("M7 4.5H17A2.5 2.5 0 0 1 19.5 7V17A2.5 2.5 0 0 1 17 19.5H7A2.5 2.5 0 0 1 4.5 17V7A2.5 2.5 0 0 1 7 4.5M9 9V9.1M15 9V9.1M9 15V15.1M15 15V15.1"),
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
