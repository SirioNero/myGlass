package io.github.sirionero.myglass.search

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.LINE
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type

/** The marks of the search, drawn as the glyphs of the rest of the app: one line on a 24 by 24 square. */
enum class Mark(val path: String) {
    Equals("M6 9.5H18M6 14.5H18"),
    Tune("M4.5 8H12.5M17.5 8H19.5M15 5.5A2.5 2.5 0 1 1 15 10.5A2.5 2.5 0 1 1 15 5.5M4.5 16H6.5M11.5 16H19.5M9 13.5A2.5 2.5 0 1 1 9 18.5A2.5 2.5 0 1 1 9 13.5"),

    /** The pages of Android's settings, on a phone where those have no icon of their own: the sliders say where the search looks. */
    Gear(
        "M10 5.9L10.4 3.9H13.6L14 5.9L16.3 7.2L18.2 6.6L19.8 9.4L18.3 10.7V13.3L19.8 14.6L18.2 17.4L16.3 16.8L14 18.1L13.6 20.1" +
            "H10.4L10 18.1L7.7 16.8L5.8 17.4L4.2 14.6L5.7 13.3V10.7L4.2 9.4L5.8 6.6L7.7 7.2ZM12 9.1A2.9 2.9 0 1 0 12 14.9A2.9 2.9 0 1 0 12 9.1",
    ),
    Call("M7 4.5H9.7L11.3 8.6L9.3 10.2A9.5 9.5 0 0 0 13.8 14.7L15.4 12.7L19.5 14.3V17A2.5 2.5 0 0 1 17 19.5A12.5 12.5 0 0 1 4.5 7A2.5 2.5 0 0 1 7 4.5Z"),
    Write("M6.5 5H17.5A2 2 0 0 1 19.5 7V13.5A2 2 0 0 1 17.5 15.5H11.5L7.5 19V15.5H6.5A2 2 0 0 1 4.5 13.5V7A2 2 0 0 1 6.5 5Z"),
    Bell("M5 16.5H19L17.2 13.7V9.7A5.2 5.2 0 0 0 6.8 9.7V13.7ZM10.2 19.2A2.2 2.2 0 0 0 13.8 19.2"),
    Paper("M9 4H13.5L18 8.5V18A2 2 0 0 1 16 20H9A2 2 0 0 1 7 18V6A2 2 0 0 1 9 4M13.5 4V7A1.5 1.5 0 0 0 15 8.5H18M10 12.5H15M10 16H15"),
    Picture(Glyph.Photo.path),
    Film("M6.5 5.5H17.5A2.5 2.5 0 0 1 20 8V16A2.5 2.5 0 0 1 17.5 18.5H6.5A2.5 2.5 0 0 1 4 16V8A2.5 2.5 0 0 1 6.5 5.5M10.2 9.2V14.8L14.8 12Z"),
    Note("M9.5 17.2V6.5L18 4.8V15.2M9.5 17.2A2.2 2.2 0 1 1 5.1 17.2A2.2 2.2 0 1 1 9.5 17.2M18 15.2A2.2 2.2 0 1 1 13.6 15.2A2.2 2.2 0 1 1 18 15.2"),
    Wave("M4.5 10.5V13.5M8.25 7.5V16.5M12 4.5V19.5M15.75 8.5V15.5M19.5 10.5V13.5"),
    Parcel("M12 4L19 7.8V16.2L12 20L5 16.2V7.8ZM5 7.8L12 11.6L19 7.8M12 11.6V20"),
    Person("M12 5A3.6 3.6 0 1 1 12 12.2A3.6 3.6 0 1 1 12 5M5 19.5C5.6 16.6 8.4 15 12 15C15.6 15 18.4 16.6 19 19.5"),
    Folder(Glyph.Files.path),
    Globe("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4M4 12H20M12 4C8.4 8 8.4 16 12 20C15.6 16 15.6 8 12 4"),
    Bag("M7.5 8.5H16.5A1.5 1.5 0 0 1 18 9.9L18.7 17.85A2 2 0 0 1 16.7 20H7.3A2 2 0 0 1 5.3 17.85L6 9.9A1.5 1.5 0 0 1 7.5 8.5M9 8.5V7.5A3 3 0 0 1 15 7.5V8.5"),

    /** What the search of the web suggests, and what puts one of those in the field. */
    Lens(Glyph.Search.path),
    Fill("M17.5 17.5L7 7M7 14.5V7H14.5"),

    /** The house, and what is in one. */
    House(Glyph.Home.path),
    Lamp("M9.25 17.25V16.4C9.25 15.2 8.4 14.4 7.6 13.4A5.6 5.6 0 1 1 16.4 13.4C15.6 14.4 14.75 15.2 14.75 16.4V17.25M9.25 17.25H14.75M10.5 20H13.5"),
    Plug("M9 4.5V8.5M15 4.5V8.5M6.75 8.5H17.25M7.25 8.5V11.5A4.75 4.75 0 0 0 12 16.25A4.75 4.75 0 0 0 16.75 11.5V8.5M12 16.25V20"),
    Fan(
        "M12 10.3A1.7 1.7 0 1 0 12 13.7A1.7 1.7 0 1 0 12 10.3M12.6 10.4C10.4 9.6 9.2 7.9 9.6 6C10 4.2 12.2 3.6 13.6 4.8C15.1 6.1 14.8 8.6 13.4 10.8" +
            "M13.09 13.32C14.88 11.81 16.95 11.63 18.4 12.92C19.75 14.17 19.17 16.37 17.44 16.99C15.56 17.63 13.54 16.12 12.34 13.81" +
            "M10.31 12.28C10.72 14.59 9.85 16.47 8 17.08C6.25 17.63 4.63 16.03 4.96 14.21C5.34 12.27 7.66 11.28 10.26 11.39",
    ),
    Blind("M4.5 5H19.5M6.5 5V15H17.5V5M6.5 8.33H17.5M6.5 11.67H17.5M12 15V18.5M12 19.4V19.5"),
    Dial("M6.35 17.65A8 8 0 1 1 17.65 17.65M12 12.5L15.4 9.1"),
    Speaker("M8.5 4H15.5A2 2 0 0 1 17.5 6V18A2 2 0 0 1 15.5 20H8.5A2 2 0 0 1 6.5 18V6A2 2 0 0 1 8.5 4M12 11.4A2.8 2.8 0 1 0 12 17A2.8 2.8 0 1 0 12 11.4M12 7.6V7.7"),

    /** One that cleans the floor, from above. */
    Robot("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4M12 7.4A1.9 1.9 0 1 0 12 11.2A1.9 1.9 0 1 0 12 7.4M7.6 15.4H16.4"),
    Run("M12 4A8 8 0 1 0 12 20A8 8 0 1 0 12 4M10.4 9V15L15.2 12Z"),
    Door("M6.75 19.5V6A2 2 0 0 1 8.75 4H15.25A2 2 0 0 1 17.25 6V19.5M4.5 19.5H19.5M14 11.9V12"),
    Gate("M4.75 19.5V5.5M19.25 19.5V5.5M4.75 8.5H19.25M4.75 16.5H19.25M8.4 8.5V16.5M12 8.5V16.5M15.6 8.5V16.5"),
    Garage("M4.5 19V10.2L12 5L19.5 10.2V19M8 19V12.5H16V19M8 15.75H16"),
    Lock("M7.5 11H16.5A1.5 1.5 0 0 1 18 12.5V18A1.5 1.5 0 0 1 16.5 19.5H7.5A1.5 1.5 0 0 1 6 18V12.5A1.5 1.5 0 0 1 7.5 11M8.5 11V8A3.5 3.5 0 0 1 15.5 8V11M12 14.6V15.9"),
    Shield("M12 4L18.5 6.4V11.4C18.5 15.4 16 18.5 12 20C8 18.5 5.5 15.4 5.5 11.4V6.4Z"),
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

/** The quiet ground of that. None where it is [bare], on a row that is lit: that lies on one itself, and it would be a box in a box. */
@Composable
private fun Modifier.tile(bare: Boolean): Modifier = if (bare) this else background(LocalTheme.current.hint, RoundedCornerShape(12.dp))

/** A mark at the start of a row, on its ground or [bare]. */
@Composable
internal fun MarkTile(mark: Mark, bare: Boolean = false) =
    Box(Modifier.size(MARK).tile(bare), Alignment.Center) { MarkIcon(mark, LocalTheme.current.ink) }

/** Two letters, for who has no photo, or the [mark] of what it is where the name has none, as a number. */
@Composable
internal fun Initials(name: String, mark: Mark) {
    val theme = LocalTheme.current
    val letters = remember(name) { initials(name) }
    // As the circle, and as the marks, they are as large whatever the letters of the phone are: two wide ones would be cut.
    val size = with(LocalDensity.current) { Type.Body.fontSize.value.dp.toSp() }
    Box(Modifier.size(MARK).background(theme.hint, CircleShape), Alignment.Center) {
        if (letters.isEmpty()) MarkIcon(mark, theme.ink) else Say(letters, Type.Body.copy(fontSize = size), lines = 1)
    }
}

/**
 * An app that is not here yet: its first letter, as its icon is not in the list. It is as quiet as the marks of the other rows:
 * that it can be downloaded the name of its group says.
 */
@Composable
internal fun ToFetch(name: String, bare: Boolean = false) {
    val letter = remember(name) { wordsOf(name).trim().take(1).uppercase() }
    Box(Modifier.size(MARK).tile(bare), Alignment.Center) { Say(letter, Type.Head, lines = 1) }
}
