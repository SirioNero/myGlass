package io.github.sirionero.myglass.search

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.ui.LINE
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type

/** The marks of the search, drawn as the glyphs of the rest of the app: one line on a 24 by 24 square. */
enum class Mark(val path: String) {
    Equals("M6 9.5H18M6 14.5H18"),
    Tune("M4.5 8H12.5M17.5 8H19.5M15 5.5A2.5 2.5 0 1 1 15 10.5A2.5 2.5 0 1 1 15 5.5M4.5 16H6.5M11.5 16H19.5M9 13.5A2.5 2.5 0 1 1 9 18.5A2.5 2.5 0 1 1 9 13.5"),
    Call("M7 4.5H9.7L11.3 8.6L9.3 10.2A9.5 9.5 0 0 0 13.8 14.7L15.4 12.7L19.5 14.3V17A2.5 2.5 0 0 1 17 19.5A12.5 12.5 0 0 1 4.5 7A2.5 2.5 0 0 1 7 4.5Z"),
    Write("M6.5 5H17.5A2 2 0 0 1 19.5 7V13.5A2 2 0 0 1 17.5 15.5H11.5L7.5 19V15.5H6.5A2 2 0 0 1 4.5 13.5V7A2 2 0 0 1 6.5 5Z"),
    Paper("M7 4H13.5L18 8.5V20H7ZM13.5 4V8.5H18M10 12.5H15M10 16H15"),
    Picture("M4 6H20V18H4ZM4 15.5L9 11L13 14.5L15.5 12.5L20 16.5M15.5 9.2V9.3"),
    Film("M4 6H20V18H4ZM10.2 9.2V14.8L14.8 12Z"),
    Note("M9.5 17.2V6.5L18 4.8V15.2M9.5 17.2A2.2 2.2 0 1 1 5.1 17.2A2.2 2.2 0 1 1 9.5 17.2M18 15.2A2.2 2.2 0 1 1 13.6 15.2A2.2 2.2 0 1 1 18 15.2"),
    Parcel("M12 4L19 7.8V16.2L12 20L5 16.2V7.8ZM5 7.8L12 11.6L19 7.8M12 11.6V20"),
    Person("M12 5A3.6 3.6 0 1 1 12 12.2A3.6 3.6 0 1 1 12 5M5 19.5C5.6 16.6 8.4 15 12 15C15.6 15 18.4 16.6 19 19.5"),
    Folder("M4.5 6.5H9.8L11.8 8.8H19.5V18.5H4.5Z"),
    Globe("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4M4 12H20M12 4C8.4 8 8.4 16 12 20C15.6 16 15.6 8 12 4"),
    Bag("M6 8.5H18L19 20H5ZM9 8.5V7.5A3 3 0 0 1 15 7.5V8.5"),
    Fetch("M12 4V14.5M7.8 10.3L12 14.5L16.2 10.3M5 16.5V19.5H19V16.5"),
}

@Composable
fun MarkIcon(mark: Mark, colour: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val path = remember(mark) { PathParser().parsePathString(mark.path).toPath() }
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 24f
        scale(k, k, pivot = Offset.Zero) { drawPath(path, colour, style = Stroke(LINE.toPx() / k, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    }
}

/** How large is what stands at the start of a row. */
internal val MARK = 40.dp

/** A mark on its ground, at the start of a row. */
@Composable
internal fun MarkTile(mark: Mark) {
    val theme = LocalTheme.current
    Box(Modifier.size(MARK).background(theme.ink.copy(alpha = 0.08f), RoundedCornerShape(12.dp)), Alignment.Center) { MarkIcon(mark, theme.ink) }
}

/** Two letters on a colour of the theme, for who has no photo. */
@Composable
internal fun Initials(name: String) {
    val theme = LocalTheme.current
    val letters = remember(name) { wordsOf(name).split(' ').filter { it.isNotEmpty() }.let { it.take(1) + it.drop(1).takeLast(1) }.joinToString("") { it.take(1).uppercase() } }
    Box(Modifier.size(MARK).background(theme.accent.copy(alpha = 0.22f), CircleShape), Alignment.Center) { Say(letters, Type.Body, lines = 1) }
}

/** An app that is not here yet: its first letter, with the sign that it can be fetched. Its icon is not in the list. */
@Composable
internal fun ToFetch(name: String) {
    val theme = LocalTheme.current
    val letter = remember(name) { wordsOf(name).trim().take(1).uppercase() }
    val colour = theme.palette[Math.floorMod(name.hashCode(), theme.palette.size)]
    Box(Modifier.size(MARK)) {
        Box(Modifier.size(MARK).background(colour.copy(alpha = 0.24f), RoundedCornerShape(12.dp)), Alignment.Center) { Say(letter, Type.Head, lines = 1) }
        Box(Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp).size(18.dp).background(theme.accent, CircleShape), Alignment.Center) {
            MarkIcon(Mark.Fetch, theme.onAccent, size = 12.dp)
        }
    }
}
