package io.github.sirionero.myglass.search

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

/**
 * The signs of the house that a [Mark] does not have, drawn by us as the marks are: on a square of 24, with the line of them all.
 * What a player does, the way to somebody, and where somebody is.
 */
internal enum class HouseSign(val path: String) {
    Play("M8.5 5.8L18.5 12L8.5 18.2Z"),

    /** Two bars, farther from each other than they are wide: any nearer they look like a book that is open. */
    Pause(
        "M6.5 5.5H8.5A1 1 0 0 1 9.5 6.5V17.5A1 1 0 0 1 8.5 18.5H6.5A1 1 0 0 1 5.5 17.5V6.5A1 1 0 0 1 6.5 5.5Z" +
            "M15.5 5.5H17.5A1 1 0 0 1 18.5 6.5V17.5A1 1 0 0 1 17.5 18.5H15.5A1 1 0 0 1 14.5 17.5V6.5A1 1 0 0 1 15.5 5.5Z",
    ),

    /** A square with round corners: what stops, as a blind that moves. */
    Stop("M8 6.5H16A1.5 1.5 0 0 1 17.5 8V16A1.5 1.5 0 0 1 16 17.5H8A1.5 1.5 0 0 1 6.5 16V8A1.5 1.5 0 0 1 8 6.5Z"),

    /** A kite that points up and to the right: the way there. */
    Arrow("M18.5 5.5L5.5 10.9L11 13L13.1 18.5Z"),

    /** A drop with a circle in it: a place that is not home. */
    Pin("M12 20.5C12 20.5 5.5 14.6 5.5 10A6.5 6.5 0 0 1 18.5 10C18.5 14.6 12 20.5 12 20.5ZM12 7.6A2.4 2.4 0 1 1 12 12.4A2.4 2.4 0 1 1 12 7.6Z"),
}

@Composable
internal fun SignIcon(sign: HouseSign, colour: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val path = remember(sign) { PathParser().parsePathString(sign.path).toPath() }
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 24f
        scale(k, k, pivot = Offset.Zero) { drawPath(path, colour, style = Stroke(LINE.toPx() / k, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    }
}
