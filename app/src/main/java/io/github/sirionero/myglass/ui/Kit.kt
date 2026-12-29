package io.github.sirionero.myglass.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.theme.FROM_PHOTO
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.writingOn
import kotlin.math.roundToInt

@Composable
fun Say(
    text: String,
    style: TextStyle = Type.Body,
    colour: Color = LocalTheme.current.ink,
    modifier: Modifier = Modifier,
    lines: Int = Int.MAX_VALUE,
    align: TextAlign? = null,
) = BasicText(
    text,
    modifier,
    style.copy(color = colour, textAlign = align ?: TextAlign.Unspecified),
    maxLines = lines,
    overflow = TextOverflow.Ellipsis,
)

/** Shrinks a little under the finger, like something that can be pushed. */
@Composable
fun Modifier.press(label: String? = null, role: Role = Role.Button, enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "press")
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(source, indication = null, enabled = enabled, onClickLabel = label, role = role, onClick = onClick)
}

/** How high whatever is pushed is drawn: a capsule, a choice, a round button. */
val ButtonHeight = 40.dp

/** How wide and how high it is for a finger, at the least: more than it is drawn. */
private val Finger = 48.dp

/** What the two halves of [finger] say to each other while they are measured, one right after the other each time. */
private class FingerRoom {
    private var offered = Constraints()
    private var wide = 0
    private var high = 0

    /** Takes what there is room for, and says how large the drawing is: around it, nothing knows of the finger. */
    val outside = Modifier.layout { measurable, constraints ->
        val least = Finger.roundToPx()
        offered = constraints
        val all = measurable.measure(constraints.copy(maxWidth = maxOf(constraints.maxWidth, least), maxHeight = maxOf(constraints.maxHeight, least)))
        // What the other half has just found.
        val more = wide
        val higher = high
        layout(all.width - more, all.height - higher) { all.place(-(more / 2), -(higher / 2)) }
    }

    /** Is as large as a finger needs, with the drawing as large as it would be anyway in the middle of it. */
    val inside = Modifier.layout { measurable, _ ->
        val least = Finger.roundToPx()
        val drawn = measurable.measure(offered)
        val more = maxOf(least - drawn.width, 0)
        val higher = maxOf(least - drawn.height, 0)
        wide = more
        high = higher
        layout(drawn.width + more, drawn.height + higher) { drawn.place(more / 2, higher / 2) }
    }
}

/**
 * Room for a finger around something that is drawn smaller than a finger needs. [touched], which is what takes the
 * touches and says what this is, is 48 dp wide and high at the least; what comes after it in the chain is drawn as large
 * as it was, in the middle of that room; and who lays this out is told the size of the drawing. So nothing moves, here
 * or around it, and a touch a little off the drawing is still its own, also where something under it takes touches too.
 *
 * Compose does part of this by itself: it gives a touch near something small to it, but only where nothing else is
 * touched there, which is not so on a card that swallows touches, or on the Home.
 */
@Composable
fun Modifier.finger(touched: Modifier): Modifier {
    val room = remember { FingerRoom() }
    return this then room.outside then touched then room.inside
}

/** How high a row is, at the least, which is what a finger asks for: one with a button in it is as high as one with a switch, or with nothing. */
val RowHeight = 48.dp

/** And one with a line under its title that says more, or that opens something. */
val TallRowHeight = 56.dp

/** What the ink covers of a pane where something on it can be pushed, or written in. */
private const val QUIET = GlassLook.QUIET

/** How much of the ink what says less has on such a ground, as the hint of a field: with as little as [Theme.soft] it would be lost there. */
private const val ON_QUIET = 0.86f

/** What the ink covers of the line between two rows of one list. */
private const val HAIRLINE = 0.12f

/** What there is under what is drawn here: it says what a button, a choice or a group of a page is made of. */
enum class Under {
    /** The wallpaper, as on the Home and over the list of the apps: what could not be read by itself has a pane of glass. */
    Wallpaper,

    /** The ground of a page, all of one colour ([Plane]): everything is flat on it, and a pane would melt into it. */
    Plane,

    /** A pane of glass, as in a [Card]: never another one on it. Who makes a pane with glass() and puts a button on it says so. */
    Glass,
}

val LocalUnder = staticCompositionLocalOf { Under.Wallpaper }

/** What a button that isn't the thing to do here lies on: a sheet of glass on the wallpaper, a hint of ink on a plane or on a pane. */
@Composable
private fun Modifier.quiet(radius: Dp = ButtonHeight / 2): Modifier =
    if (LocalUnder.current == Under.Wallpaper) glass(Pane.Pill.copy(radius = radius)) else clip(CircleShape).background(LocalTheme.current.ink.copy(alpha = QUIET))

@Composable
fun RoundButton(glyph: Glyph, label: String, modifier: Modifier = Modifier, size: Dp = ButtonHeight, colour: Color? = null, onClick: () -> Unit) {
    val theme = LocalTheme.current
    Box(
        modifier
            .finger(Modifier.press(onClick = onClick).semantics { contentDescription = label })
            .size(size)
            .quiet(size / 2),
        Alignment.Center,
    ) { GlyphIcon(glyph, colour ?: theme.ink) }
}

/** How the word of a [PillButton] is written, how far it is from the ends, and what there is before it. */
private val PillWord = Type.Body.copy(fontWeight = FontWeight.SemiBold)
private val PillSide = 18.dp
private val PillGlyph = 20.dp
private val PillGap = 8.dp

/** How wide a [PillButton] is with all of its word in sight: for who has only its sign to show where that is too much. */
@Composable
fun pillWide(text: String, glyph: Boolean = false): Dp {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val word = remember(measurer, text) { with(density) { measurer.measure(text, PillWord, softWrap = false, maxLines = 1).size.width.toDp() } }
    return word + PillSide * 2 + if (glyph) PillGlyph * besideWords() + PillGap else 0.dp
}

/** A capsule, flat: filled with the accent for the one thing to do here ([Theme.main]), and quiet for the rest. */
@Composable
fun PillButton(text: String, modifier: Modifier = Modifier, glyph: Glyph? = null, main: Boolean = false, onClick: () -> Unit) {
    val theme = LocalTheme.current
    // The one thing to do is of the full accent on the bar of a turned Home too, and of the photo's where the Home has it.
    val ink = if (main) theme.onMain else theme.ink
    Row(
        modifier
            .finger(Modifier.press(onClick = onClick))
            .height(ButtonHeight)
            .then(if (main) Modifier.clip(CircleShape).background(theme.main) else Modifier.quiet())
            .padding(horizontal = PillSide),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            WordGlyph(glyph, ink, PillGlyph, BOLD_LINE)
            Spacer(Modifier.width(PillGap))
        }
        Say(text, PillWord, ink, lines = 1)
    }
}

/**
 * A choice among a few, or something small to do. The one made is filled with the ink, and never with the accent: that is
 * of the thing to do here, which is a [PillButton].
 *
 * @param choice it is one of a few choices, and [chosen] is whether it is the one made: who has the screen read aloud is
 *   told. Not for something to do that is only coloured as [chosen]: of that, "selected" would be a wrong thing to hear,
 *   and what its colour says is said by its [modifier]
 */
@Composable
fun Chip(text: String, chosen: Boolean, modifier: Modifier = Modifier, glyph: Glyph? = null, choice: Boolean = false, onClick: () -> Unit) {
    val theme = LocalTheme.current
    val ink = if (chosen) theme.onInk else theme.ink
    Row(
        modifier
            .finger(Modifier.press(onClick = onClick).then(if (choice) Modifier.semantics { selected = chosen } else Modifier))
            .defaultMinSize(minHeight = ButtonHeight)
            .clip(CircleShape)
            .background(if (chosen) theme.picked else theme.ink.copy(alpha = QUIET))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (glyph != null) {
            WordGlyph(glyph, ink, 17.dp)
            Spacer(Modifier.width(6.dp))
        }
        // With letters as large as Android makes them it can be wider than the page: it goes on, and isn't cut.
        Box(contentAlignment = Alignment.Center) {
            // As wide as when it is the one made, which is in heavier letters: a choice moves nothing of what is beside it.
            if (choice && !chosen) Say(text, Picked, Color.Transparent, Modifier.clearAndSetSemantics { }, lines = 2)
            Say(text, if (chosen) Picked else Named, ink, lines = 2)
        }
    }
}

/** What the part that is shown lies on in [Segments]: paper on a light page, and on a dark one a little more light. */
private val Theme.raised: Color get() = if (planeIsLight) sheet else ink.copy(alpha = 0.2f)

/**
 * Which of a few parts of a page there is to see: their names in one quiet track as wide as the page, with the one that is
 * shown raised from it. It is neutral, for the accent is of what there is to do. A name that has no room goes on two lines.
 */
@Composable
fun Segments(names: List<String>, shown: Int, modifier: Modifier = Modifier, show: (Int) -> Unit) {
    val theme = LocalTheme.current
    // The track is as high as whatever is pushed, and a finger has a little more, over it and under it.
    val more = (Finger - ButtonHeight) / 2
    val track = theme.ink.copy(alpha = QUIET)
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min).drawBehind {
            drawRoundRect(track, Offset(0f, more.toPx()), size.copy(height = size.height - 2 * more.toPx()), CornerRadius((ButtonHeight / 2).toPx()))
        }.padding(horizontal = 3.dp),
    ) {
        names.forEachIndexed { index, name ->
            val here = index == shown
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { show(index) }
                    .semantics { selected = here }
                    .padding(vertical = more + 3.dp)
                    .defaultMinSize(minHeight = ButtonHeight - 6.dp)
                    .then(if (here) Modifier.background(theme.raised, RoundedCornerShape(ButtonHeight / 2 - 3.dp)) else Modifier)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                Alignment.Center,
            ) { Say(name, Type.Small.copy(fontWeight = if (here) FontWeight.SemiBold else FontWeight.Medium), lines = 2, align = TextAlign.Center) }
        }
    }
}

/** So many of them that they would push the rest off the page: on one row, which goes on to the edges of the screen through the margins of the page. */
@Composable
fun ChipsRow(content: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val side = pageSide(LocalUnder.current)
    Row(
        Modifier.requiredWidth(maxWidth + side * 2).horizontalScroll(rememberScrollState()).padding(horizontal = side),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

/** Choices, or small things to do, one beside the other: on more rows where they have no room, and those as full as each other. */
@Composable
fun Chips(modifier: Modifier = Modifier, content: @Composable () -> Unit) = EvenRows(modifier.fillMaxWidth(), content = content)

@Composable
fun Card(modifier: Modifier = Modifier, pane: Pane = readable(Pane.Card.copy(radius = 28.dp)), content: @Composable ColumnScope.() -> Unit) =
    CompositionLocalProvider(LocalUnder provides Under.Glass) {
        Column(
            modifier.fillMaxWidth().glass(pane).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }

/** What a group is about: the same wherever one begins, and a heading for who has the page read aloud. */
@Composable
fun GroupTitle(title: String, modifier: Modifier = Modifier) = Say(title, Type.Head, modifier = modifier.semantics { heading() })

/**
 * A group of a page: what it is about, if that has to be said, and what there is to read and to choose. On a plane it is
 * no more than that, with no pane and no margins of its own: a group is told from the next by its title and by the room
 * over it. Where the wallpaper is under it, it is a [Card].
 *
 * @param opens it is the first under the title of a section, which is the one that has the room over it: its own title
 * stays near that one, or the title of the section would be as far from its groups as from what came before
 */
@Composable
fun Block(title: String? = null, modifier: Modifier = Modifier, opens: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    if (LocalUnder.current != Under.Plane) {
        Card(modifier) {
            if (title != null) GroupTitle(title)
            content()
        }
        return
    }
    // With the gap of the page a title has 32 dp over it, twice what there is between two groups without one.
    Column(modifier.fillMaxWidth().padding(top = if (title != null && !opens) 16.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (title != null) GroupTitle(title)
        content()
    }
}

/** How round the corners of a [Window] are, unless something else is said: as those of the cards of the themes. */
private val WindowRadius = 24.dp

/**
 * A hole in the plane of a page, to see on the Home what is being chosen here: the wallpaper as it is at that spot of
 * the screen, sharp, with a thin line around it, and on it what the caller puts there, which has the wallpaper under it
 * as on the Home. Only to look at: nothing in it is touched, and it isn't read aloud.
 *
 * @param from the spot of the screen that is seen in it wherever it is, for what is shown as it is there; null for its own
 */
@Composable
fun Window(height: Dp, modifier: Modifier = Modifier, radius: Dp = WindowRadius, from: Offset? = null, content: @Composable BoxScope.() -> Unit) {
    val shape = squircle(radius)
    CompositionLocalProvider(LocalUnder provides Under.Wallpaper) {
        Box(
            modifier
                .fillMaxWidth()
                .height(height)
                .clearAndSetSemantics { }
                .outlined(shape)
                .clip(shape)
                .overWallpaper(from),
            Alignment.Center,
            content = content,
        )
    }
}

/** Has the wallpaper behind it as it is on the Home at that spot of the screen, sharp; or as it is at another one, wherever this goes. */
@Composable
fun Modifier.overWallpaper(from: Offset? = null): Modifier = this then BehindElement(LocalBackdrop.current, from)

/** Corners of this [radius] with the curve that the panes of the theme have. */
@Composable
fun squircle(radius: Dp): Shape {
    val corner = LocalTheme.current.look.glass.corner
    return remember(radius, corner) { Squircle(radius, corner) }
}

/** A thin line of the ink around what is shown on a page as it is on the Home. */
@Composable
fun Modifier.outlined(shape: Shape): Modifier {
    val line = LocalTheme.current.ink.copy(alpha = 0.18f)
    return drawWithCache {
        val edge = shape.createOutline(size, layoutDirection, this)
        onDrawWithContent {
            drawContent()
            drawOutline(edge, line, style = Stroke(1.dp.toPx()))
        }
    }
}

private data class BehindElement(private val backdrop: Backdrop?, private val from: Offset?) : ModifierNodeElement<BehindNode>() {
    override fun create() = BehindNode(backdrop, from)

    override fun update(node: BehindNode) {
        node.backdrop = backdrop
        node.from = from
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "behind"
    }
}

/**
 * Draws the wallpaper as it lies on the screen where this is. Like a pane of glass it is told where it is and keeps that
 * in a field; the picture it doesn't keep: it asks for it when it draws. A picture and no shader, and no copy of it.
 */
private class BehindNode(var backdrop: Backdrop?, var from: Offset?) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {
    private var origin = Offset.Zero
    private val all = android.graphics.RectF()
    private val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val at = coordinates.positionInWindow()
        if (at == origin) return
        origin = at
        if (from == null) invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        val backdrop = backdrop
        val sharp = backdrop?.sharp
        if (backdrop != null && sharp != null && !sharp.isRecycled) {
            // The whole wallpaper, which may have fewer pixels than the screen, over the whole screen: what isn't here is cut.
            val here = from ?: origin
            all.set(-here.x, -here.y, backdrop.width - here.x, backdrop.height - here.y)
            drawContext.canvas.nativeCanvas.drawBitmap(sharp, null, all, paint)
        }
        drawContent()
    }
}

/** A pane to read long texts on, of the colour of what floats over the rest: strong colours behind it stay a hint ([Pane.toRead]). */
@Composable
fun readable(pane: Pane): Pane = LocalTheme.current.run { pane.toRead(look.glass.cover, reads).copy(tint = pane.tint ?: floating) }

/** What a slider, a plus and minus or a few choices are about: small beside what they set, and as dark as any text, to be found. */
private val Named = Type.Small.copy(fontWeight = FontWeight.Medium)

/** And a choice that is made. */
private val Picked = Type.Small.copy(fontWeight = FontWeight.SemiBold)

/** What a row says under its title: its lines are about as long as each other, and no word is alone on the last. */
internal val Detail = Type.Small.copy(lineBreak = LineBreak.Heading)

/** What a question is about, on as many lines as the letters need: as long as each other, as those of what is said under it. */
private val Asks = Named.copy(lineBreak = LineBreak.Heading)

/** One of the questions of a group that has more than one: what it is about right over its answers, and well under the one before. */
@Composable
fun Question(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Say(title, Asks)
        content()
    }

/**
 * A row with its title, what is said under it if anything, and at its end what is touched for it; [beside] the title what is
 * shown of it, or under it where it has no room. What is touched for it goes [under] all of that instead, at its start, where
 * the words would have too little room beside it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Line(
    title: String,
    detail: String? = null,
    modifier: Modifier = Modifier,
    style: TextStyle = Type.Body,
    beside: (@Composable () -> Unit)? = null,
    under: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) = Row(
    modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = if (detail != null) TallRowHeight else RowHeight)
        // Inside that height: a row that says no more than two lines is as high as it was.
        .padding(vertical = if (LocalTouching.current) 8.dp else 0.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        // A title that needs two lines, with large letters, has them about as long as each other, as the detail: "Impostazioni /
        // di Android", not "Impostazioni di / Android".
        val titled = style.copy(lineBreak = LineBreak.Heading)
        if (beside == null) {
            Say(title, titled)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Say(title, titled)
                Box(Modifier.align(Alignment.CenterVertically)) { beside() }
            }
        }
        if (detail != null) Say(detail, Detail, LocalTheme.current.soft)
        // 8 dp under the words, with the 2 that are between them.
        if (under != null) Box(Modifier.padding(top = 6.dp)) { under() }
    }
    trailing()
}

/** A row that is the way to another page: all of it is touched, and the sign at its end says that it goes on elsewhere. */
@Composable
fun WayLine(title: String, detail: String? = null, go: () -> Unit) =
    Line(title, detail, Modifier.clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = go)) {
        // The sign of what opens, turned to the side where the line ends; it ends where the lines of the page do, and not the square it
        // is drawn in. It grows with the letters, as the one of a Fold.
        val turn = if (LocalLayoutDirection.current == LayoutDirection.Rtl) 90f else -90f
        WordGlyph(Glyph.Fold, LocalTheme.current.soft, 22.dp, modifier = Modifier.offset(x = 8.dp * besideWords()).graphicsLayer { rotationZ = turn })
    }

/** Whether the rows written here touch, with only a line between two: then one that says much keeps some room over and under it. */
internal val LocalTouching = staticCompositionLocalOf { false }

/**
 * The rows of one list, one under the other. On a plane they touch, and who writes them puts a [Hairline] between two;
 * in a card they are as far apart as all there is in it, with nothing between.
 */
@Composable
fun Rows(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val touching = LocalUnder.current == Under.Plane
    CompositionLocalProvider(LocalTouching provides touching) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (touching) 0.dp else 12.dp), content = content)
    }
}

/** The line between two rows of the same list, and nowhere else: as wide as they are, from one margin of the page to the other. */
@Composable
fun Hairline() {
    if (LocalUnder.current != Under.Plane) return
    Box(Modifier.fillMaxWidth().height(1.dp).background(LocalTheme.current.ink.copy(alpha = HAIRLINE)))
}

/**
 * A white knob, and the soft shadow it lies in: on the white panes of a light theme that is all there is to see of it,
 * so it is a little wider than the knob all around and darkest right at its edge. Made once, and drawn where the knob is.
 *
 * @param spread how much wider than the knob its shadow is, all around
 * @param drop how much lower the shadow is
 * @param dark how much of black the shadow is, where it is darkest
 * @param half and how much half way out: with less than half of that it goes away softly, and doesn't end at a ring
 */
private class Knob(private val radius: Float, density: Density, spread: Dp, drop: Dp, dark: Float, half: Float) {
    private val soft = radius + with(density) { spread.toPx() }
    private val under = Offset(0f, with(density) { drop.toPx() })
    private val edge = radius - with(density) { 1.dp.toPx() }

    /**
     * Two shadows, one over the other: a straight one that is [half] as dark as said when it is half way out, and one that
     * ends there, for what is missing at the edge. One gradient with a bend in it would be the only one of its kind here.
     */
    private val shadows = listOf(soft to 2 * half, (edge + soft) / 2 to (dark - 2 * half) / (1 - 2 * half)).filter { it.second > 0f }.map { (end, most) ->
        val black = Color.Black.copy(alpha = most)
        end to Brush.radialGradient(0f to black, edge / end to black, 1f to Color.Transparent, center = under, radius = end)
    }

    fun draw(scope: DrawScope, at: Offset) = scope.translate(at.x, at.y) {
        for ((end, shadow) in shadows) drawCircle(shadow, end, under)
        drawCircle(Color.White, radius, Offset.Zero)
    }
}

/** The knob of a slider lies on the page, and has the shadow that shows it there; one that lies in something else says its own. */
@Composable
private fun rememberKnob(radius: Dp, spread: Dp = 8.dp, drop: Dp = 2.dp, dark: Float = 0.14f, half: Float = 0.04f): Knob {
    val density = LocalDensity.current
    return remember(density, radius, spread, drop, dark, half) { Knob(with(density) { radius.toPx() }, density, spread, drop, dark, half) }
}

private val SwitchHeight = 31.dp

/**
 * A row with a switch at its end. Who has the screen read hears what is [heard] in place of the title and the detail, if anything.
 * What is to be read before it is turned on, [more], is a paragraph of its own under the row, in the same letters and ink: the switch
 * stays by its name, in a row as high as the others, and the paragraph ends where the column of the switches begins.
 */
@Composable
fun SwitchLine(title: String, detail: String?, on: Boolean, heard: String? = null, more: String? = null, change: (Boolean) -> Unit) {
    val theme = LocalTheme.current
    val at by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 500f), label = "switch")
    val haptics = LocalHapticFeedback.current
    // Its shadow stays in the capsule, which is 2 dp wider than the knob all around, and leaves the accent of one colour.
    val knob = rememberKnob(SwitchHeight / 2 - 2.dp, spread = 2.dp, drop = 0.5.dp, dark = 0.16f, half = 0.08f)
    // All of it is one thing to touch and to hear, the paragraph too; without one it is the row and nothing else, as high as ever.
    Column(
        // With its state: a switch that Android knows only as a switch is never said to be on.
        Modifier.fillMaxWidth().toggleable(on, remember { MutableInteractionSource() }, indication = null, role = Role.Switch) {
            haptics.performHapticFeedback(if (on) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
            change(it)
        }.then(if (heard == null) Modifier else Modifier.semantics { contentDescription = heard }),
    ) {
        Line(title, detail) {
            Box(
                Modifier.size(52.dp, SwitchHeight).drawBehind {
                    val round = CornerRadius(size.height / 2)
                    drawRoundRect(theme.ink.copy(alpha = 0.16f), cornerRadius = round)
                    drawRoundRect(theme.accent.copy(alpha = theme.accent.alpha * at), cornerRadius = round)
                    knob.draw(this, Offset(size.height / 2 + (size.width - size.height) * at, size.height / 2))
                },
            )
        }
        // As wide as the words over it: the switch and the 12 dp before it are not over it. Where the rows touch it is right under the
        // 8 dp that the row keeps under it, and keeps as much under itself: with 8 more it was as far from its switch as from the row
        // after. Elsewhere 8 dp under the row. Its lines even, as those of the detail.
        if (more != null) {
            val touching = LocalTouching.current
            Say(more, Detail, theme.soft, Modifier.padding(top = if (touching) 0.dp else 8.dp, end = 52.dp + 12.dp, bottom = if (touching) 8.dp else 0.dp))
        }
    }
}

/** Half of the knob of a slider, and how far from the ends of its track the middle of it stops: it ends where the track does. */
private val SliderKnob = 12.dp

@Composable
fun Slider(title: String, value: Float, from: Float = 0f, to: Float = 1f, middle: Boolean = false, change: (Float) -> Unit) {
    val theme = LocalTheme.current
    val send by rememberUpdatedState(change)
    val head = rememberKnob(SliderKnob)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Say(title, Named)
        Box(
            Modifier
                .fillMaxWidth()
                // Drawn 36 dp high, and taken by a finger over 48: only where the finger is from side to side counts.
                .finger(
                    Modifier
                        .semantics {
                            contentDescription = title
                            progressBarRangeInfo = ProgressBarRangeInfo(value, from..to)
                            setProgress { send(it.coerceIn(from, to)); true }
                        }
                        .pointerInput(from, to, middle) {
                            val end = SliderKnob.toPx()
                            fun at(x: Float): Float {
                                var part = ((x - end) / (size.width - 2 * end)).coerceIn(0f, 1f)
                                if (middle && kotlin.math.abs(part - 0.5f) < 0.025f) part = 0.5f
                                return from + (to - from) * part
                            }
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                // A vertical movement is the page scrolling, not the slider.
                                val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                                if (drag != null) {
                                    send(at(drag.position.x))
                                    horizontalDrag(drag.id) {
                                        it.consume()
                                        send(at(it.position.x))
                                    }
                                } else if (currentEvent.changes.all { !it.pressed && !it.isConsumed }) {
                                    send(at(down.position.x))
                                }
                            }
                        }
                )
                .height(36.dp)
                .drawBehind {
                    val end = SliderKnob.toPx()
                    val y = size.height / 2
                    val x = end + (size.width - 2 * end) * ((value - from) / (to - from)).coerceIn(0f, 1f)
                    val thick = 4.dp.toPx()
                    val round = CornerRadius(thick / 2)
                    // As wide as the words over it.
                    drawRoundRect(theme.ink.copy(alpha = 0.16f), Offset(0f, y - thick / 2), Size(size.width, thick), round)
                    val start = if (middle) size.width / 2 else 0f
                    // At its least nothing is lit: of the end that the knob covers there would be a point to see beside it.
                    if (middle || x > end) drawRoundRect(theme.accent, Offset(minOf(start, x), y - thick / 2), Size(kotlin.math.abs(x - start), thick), round)
                    head.draw(this, Offset(x, y))
                },
        )
    }
}

/** A number to choose, one step at a time. Who can't see it hears it when it changes, and with its name when it is touched. */
@Composable
fun Stepper(title: String, value: Int, range: IntRange, change: (Int) -> Unit) = Line(title, style = Named) {
    val theme = LocalTheme.current
    // The number is no wider than what the room for a finger leaves it, on both sides: as much as there was, in all.
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((Finger - ButtonHeight) / 2)) {
        for (step in listOf(-1, 1)) {
            if (step == 1) {
                Say(
                    "$value",
                    Type.Head,
                    modifier = Modifier.width(38.dp - (Finger - ButtonHeight)).semantics {
                        contentDescription = "$title: $value"
                        liveRegion = LiveRegionMode.Polite
                    },
                    align = TextAlign.Center,
                )
            }
            val can = value + step in range
            Box(
                Modifier
                    .finger(Modifier.press(enabled = can) { change(value + step) }.semantics { contentDescription = "$title ${if (step < 0) "−" else "+"}" })
                    .size(ButtonHeight)
                    .clip(CircleShape)
                    .background(theme.ink.copy(alpha = QUIET)),
                Alignment.Center,
            ) { GlyphIcon(if (step < 0) Glyph.Minus else Glyph.Plus, theme.ink.copy(alpha = if (can) 1f else 0.3f), size = 18.dp, line = BOLD_LINE) }
        }
    }
}

/**
 * A sign at the end of a [Field], for something that can be done there. It has all the width that a finger needs, and is no
 * higher than what is written before it: the field is as high with it as without.
 */
@Composable
fun FieldSign(label: String, onClick: () -> Unit, sign: @Composable (Color) -> Unit) = Box(
    Modifier.finger(Modifier.press(onClick = onClick).semantics { contentDescription = label }).width(Finger),
    Alignment.Center,
) { sign(LocalTheme.current.ink.copy(alpha = ON_QUIET)) }

/**
 * In a [Field] with a sign before what is written: how far that is from the edge, and how much farther on glass, where the
 * ends are round; how large it is, and what is between the two. And how much farther on than what will be written the hint
 * is, or the caret would be over its first letter.
 */
internal val FIELD_END = 14.dp
internal val FIELD_ROUND = 6.dp
internal val FIELD_SIGN = 19.dp
internal val FIELD_GAP = 9.dp
internal val FIELD_HINT = 3.dp

/**
 * Where something is written. At its end there may be [signs], each a [FieldSign]. Where there is no room for the [hint] it is
 * a [brief] one. One that lies [onGlass] has no ground of its own, and whoever moves it can move its sign apart, with
 * [lens], and its [words]. While it is [listening] its hint is what is heard so far, to be written as it is: those words are where
 * they will be, and the caret is not there until they are.
 */
@Composable
fun Field(
    value: TextFieldValue,
    hint: String,
    modifier: Modifier = Modifier,
    brief: String = hint,
    glyph: Glyph? = null,
    single: Boolean = true,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
    onGlass: Boolean = false,
    lens: Modifier = Modifier,
    words: Modifier = Modifier,
    signs: (@Composable () -> Unit)? = null,
    listening: Boolean = false,
    change: (TextFieldValue) -> Unit,
) {
    val theme = LocalTheme.current
    val ground = if (onGlass) Modifier else Modifier.clip(RoundedCornerShape(16.dp)).background(theme.ink.copy(alpha = QUIET))
    // What is chosen in it has the colour of the caret, as its handles: the search chooses all its words when it opens again.
    val chosen = remember(theme.accent) { TextSelectionColors(handleColor = theme.accent, backgroundColor = theme.accent.copy(alpha = 0.4f)) }
    val line = remember { WordsLine() }
    CompositionLocalProvider(LocalTextSelectionColors provides chosen) {
        BasicTextField(
            value,
            change,
            modifier.fillMaxWidth().then(ground),
            textStyle = Type.Body.copy(color = theme.ink),
            cursorBrush = SolidColor(if (listening) Color.Transparent else theme.accent),
            singleLine = single,
            keyboardOptions = keyboard,
            keyboardActions = actions,
            onTextLayout = { line.laid.value = it },
            decorationBox = { inner ->
                val more = if (onGlass) FIELD_ROUND else 0.dp
                Row(Modifier.padding(start = FIELD_END + more, top = 13.dp, end = if (signs == null) FIELD_END + more else more, bottom = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (glyph != null) {
                        WordGlyph(glyph, theme.ink.copy(alpha = ON_QUIET), FIELD_SIGN, modifier = lens)
                        Spacer(Modifier.width(FIELD_GAP))
                    }
                    Box(Modifier.weight(1f).then(words)) {
                        if (value.text.isEmpty()) Hint(hint, brief, if (listening) Modifier else Modifier.padding(start = FIELD_HINT))
                        if (single) OneLine(value.selection, line, inner) else inner()
                    }
                    signs?.invoke()
                }
            },
        )
    }
}

/** All of a [hint], or the [brief] one where large letters leave no room for it. Whoever has the screen read hears all of it there too. */
@Composable
private fun Hint(hint: String, brief: String, modifier: Modifier) {
    val pale = LocalTheme.current.ink.copy(alpha = ON_QUIET)
    Layout(
        {
            Say(hint, colour = pale, lines = 1)
            if (brief != hint) Say(brief, colour = pale, lines = 1, modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(hint) })
        },
        modifier,
    ) { said, room ->
        val fits = said.first().maxIntrinsicWidth(room.maxHeight) <= room.maxWidth
        val one = (if (fits) said.first() else said.last()).measure(room.copy(minWidth = 0, minHeight = 0))
        layout(one.width, one.height) { one.place(0, 0) }
    }
}

/**
 * The words of a [Field] on one line. Longer than the line, they go so far that the caret is always seen, as Compose's field moves
 * them; here, where it is known how much of them is hidden at each end, they fade away there (WordsLine). Compose's field is given
 * all the room its words want, and doesn't move them: a finger can't drag them aside any more, and a caret taken to an end brings
 * the words after it, as before. What is hidden is cut where they are laid too, and not only where they are drawn: Compose's field
 * takes a touch to the part of its words that is seen, and cut only where drawn, they were all seen for it. A touch on the lens
 * took the caret to a letter hidden before the line, and at each one the words jumped on as far as the finger was from where they
 * began (29 December 2026).
 */
@Composable
private fun OneLine(selection: TextRange, line: WordsLine, inner: @Composable () -> Unit) {
    val most = with(LocalDensity.current) { Type.Body.fontSize.toPx() } * FIELD_FADE
    Layout(inner, Modifier.clipToBounds().drawWithCache {
        val layer = Paint()
        onDrawWithContent {
            val ltr = layoutDirection == LayoutDirection.Ltr
            val left = if (ltr) line.before.floatValue else line.after.floatValue
            val right = if (ltr) line.after.floatValue else line.before.floatValue
            clipRect(left, 0f, size.width - right, size.height) { this@onDrawWithContent.drawContent() }
            if (left > 0f) fadingAside(0f, left, listOf(Color.Transparent, Color.Black), layer)
            if (right > 0f) fadingAside(size.width - right, size.width, listOf(Color.Black, Color.Transparent), layer)
        }
    }, remember(selection, line, most) { WordsPolicy(selection, line, most) })
}

/**
 * How the words of a [Field] on one line are laid: as in Compose's field, they have all the room they want only when they want more
 * than there is. What the line asks for is what they ask, and only laying them out moves them.
 */
private class WordsPolicy(private val selection: TextRange, private val line: WordsLine, private val most: Float) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val words = measurables.first()
        val room = constraints.maxWidth
        val long = constraints.hasBoundedWidth && words.maxIntrinsicWidth(constraints.maxHeight) >= room
        val all = words.measure(if (long) constraints.copy(maxWidth = Constraints.Infinity) else constraints)
        val seen = minOf(all.width, room).coerceAtLeast(constraints.minWidth)
        val follows = line.follow(selection)
        val thick = 2.dp.roundToPx()
        val laid = line.laid.value
        if (laid == null) {
            line.place(0f, 0f, 0f, all.width, all.width, thick, most)
        } else {
            // From the start of the line, which is on the right of right-to-left words.
            val wide = all.width.toFloat()
            val x = laid.getCursorRect(follows.coerceIn(0, laid.layoutInput.text.length)).left
            val rtl = layoutDirection == LayoutDirection.Rtl
            val caret = if (rtl) wide - x - thick else x
            val first = if (rtl) wide - laid.getLineRight(0) else laid.getLineLeft(0)
            val last = if (rtl) wide - laid.getLineLeft(0) else laid.getLineRight(0)
            line.place(caret, first, last, all.width, seen, thick, most)
        }
        return layout(seen, all.height) { all.placeRelative(-line.offset.roundToInt(), 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurables.first().minIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = measurables.first().maxIntrinsicWidth(height)
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = measurables.first().minIntrinsicHeight(width)
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = measurables.first().maxIntrinsicHeight(width)
}

/** How far the words of a [Field] on one line fade at an end where they go on, at the most: so many times as large as they are. */
private const val FIELD_FADE = 0.75f

/** Until then, so many times as far as what is hidden at that end. */
private const val FADE_GROWS = 4f

/**
 * Where the words [laid] in a [Field] on one line are: how far they are moved toward its start, so that the caret is seen, and how
 * far they fade at each end where they go on, [before] it and [after] it. Four times as far as is hidden there ([FADE_GROWS]),
 * never more than [FIELD_FADE] of a letter, and never over the caret: a letter there fades instead of being cut, and none fades, all
 * at once, when the words begin to go on. Cut, at 200% the first letter was half of one: «ıccendi luce veranda»; with a fade as long
 * as what was hidden, 6 dp of it, what was left of that «a» still read so, only lighter. At 200% the fade is whole, 21 dp, once a
 * little more than 5 dp are hidden.
 */
internal class WordsLine {
    val laid = mutableStateOf<TextLayoutResult?>(null)
    var offset = 0f
        private set
    val before = mutableFloatStateOf(0f)
    val after = mutableFloatStateOf(0f)

    /** What was chosen before, and the end of it that the words follow. */
    private var was = TextRange.Zero
    private var follows = 0

    /** The end of what is chosen that the words follow: the one that changed last, as in Compose's field. */
    fun follow(selection: TextRange): Int {
        follows = when {
            selection.start != was.start -> selection.start
            selection.end != was.end -> selection.end
            else -> follows
        }
        was = selection
        return follows
    }

    /** All in pixels from the start of the line: the words are [wide], from [first] to [last], [seen] of them; the caret is [thick] at [caret]. */
    fun place(caret: Float, first: Float, last: Float, wide: Int, seen: Int, thick: Int, most: Float) {
        if (wide <= seen) {
            offset = 0f
            before.floatValue = 0f
            after.floatValue = 0f
            return
        }
        // All of the caret is seen, its end first.
        offset += when {
            caret + thick > offset + seen -> caret + thick - offset - seen
            caret < offset -> caret - offset
            else -> 0f
        }
        offset = offset.coerceIn(0f, (wide - seen).toFloat())
        before.floatValue = minOf(FADE_GROWS * (offset - first), most, caret - offset).coerceAtLeast(0f)
        after.floatValue = minOf(FADE_GROWS * (last - offset - seen), most, offset + seen - caret - thick).coerceAtLeast(0f)
    }
}

/** What is drawn between [from] and [to], seen as much as the first and the last of [seen] say, from one to the other. */
private fun ContentDrawScope.fadingAside(from: Float, to: Float, seen: List<Color>, layer: Paint) {
    val strip = Rect(from, 0f, to, size.height)
    drawIntoCanvas { it.saveLayer(strip, layer) }
    clipRect(from, 0f, to, size.height) { this@fadingAside.drawContent() }
    drawRect(Brush.horizontalGradient(seen, from, to), strip.topLeft, strip.size, blendMode = BlendMode.DstIn)
    drawIntoCanvas { it.restore() }
}

/**
 * The theme's colours to choose from. [chosen] is written as in a widget's file. Read aloud, one that is something in the
 * theme is called that, and the others by which one of these they are: how it is written in a file says nothing there.
 * [FROM_PHOTO] is the colour that the Home takes from its [photo]: it has the sign of a photo on it, and is called so.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Swatches(names: List<String>, chosen: String?, pick: (String) -> Unit, photo: Color? = null) {
    val theme = LocalTheme.current
    // The colour of the photo is not one of the others: they are counted without it.
    val before = if (names.firstOrNull() == FROM_PHOTO) 1 else 0
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEachIndexed { at, name ->
            val colour = if (name == FROM_PHOTO) photo ?: theme.accent else theme.named(name)
            val said = when (name) {
                FROM_PHOTO -> stringResource(R.string.accent_from_photo)
                "theme" -> stringResource(R.string.as_theme)
                "ink" -> stringResource(R.string.colour_of_text)
                "accent" -> stringResource(R.string.accent)
                else -> stringResource(R.string.colour_among, at + 1 - before, names.size - before)
            }
            Box(
                Modifier
                    .finger(
                        Modifier.press { pick(name) }.semantics {
                            contentDescription = said
                            selected = name == chosen
                        },
                    )
                    .size(ButtonHeight)
                    .drawBehind {
                        drawCircle(colour, size.minDimension * 0.36f)
                        drawCircle(theme.ink.copy(alpha = 0.25f), size.minDimension * 0.36f, style = Stroke(1.dp.toPx()))
                        if (name == chosen) drawCircle(theme.ink, size.minDimension * 0.47f, style = Stroke(2.dp.toPx()))
                    },
                Alignment.Center,
            ) { if (name == FROM_PHOTO) GlyphIcon(Glyph.Photo, Color(writingOn(colour.toArgb())), size = 16.dp) }
        }
    }
}
