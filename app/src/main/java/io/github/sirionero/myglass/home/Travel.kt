package io.github.sirionero.myglass.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.LocalLight
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.glass.rememberPanePainter
import io.github.sirionero.myglass.ui.FIELD_END
import io.github.sirionero.myglass.ui.FIELD_GAP
import io.github.sirionero.myglass.ui.FIELD_HINT
import io.github.sirionero.myglass.ui.FIELD_ROUND
import io.github.sirionero.myglass.ui.FIELD_SIGN
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.WordGlyph
import io.github.sirionero.myglass.ui.besideWords
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.readable
import kotlin.math.abs

/** The button of the search on the Home: how high it is, what is left at its ends, its lens or the room of each page there, and what is between that and the word. */
private val HIGH = 34.dp
private val END = 16.dp
private val LENS = 16.dp
private val PAGE = 14.dp
private val GAP = 6.dp

/** From the bar of the phone down to the field, and from its sides: it is as wide as the dock, and so is the pane of what is found. */
internal val FIELD_TOP = 12.dp
internal val FIELD_SIDE = 12.dp

/** What the button is made of. Where that is not known yet there is no way from it, nor to it. */
private val BUTTON = Pane.Pill.copy(radius = HIGH / 2)
private val NOWHERE = Rest(Rect(0f, 0f, 1f, 1f), 0f, 0f, 1f, 0f)

/**
 * The search is a button on the Home and a field at the top of the screen, and between the two always one thing, under a
 * finger or by itself. Its two ends are told by who lays them out. Where it is between them says [now], which is read as it
 * is drawn: for the search to move nothing is composed. It is [mirrored] on a phone that is read from the right.
 */
@Stable
class Travel(private val sheet: Sheet, internal val mirrored: Boolean, internal val front: GraphicsLayer) {
    /** The button where it is on the Home, and the field in its place. */
    internal var button by mutableStateOf(NOWHERE)
    internal var place by mutableStateOf(NOWHERE)

    /** Whether there is something written in the field, and not its hint, which begins with the word on the button. */
    internal var written by mutableStateOf(false)

    /**
     * The search is on its way, or is the field by now, and its button is not on the Home. Who draws the button there and who
     * draws it here both ask this and nothing else: there are never two of them, and never none.
     */
    internal val on: Boolean get() = sheet.travels && button !== NOWHERE && place !== NOWHERE

    internal val now: Passage by derivedStateOf { Passage(button, place, sheet.open, mirrored, written) }

    /** Where the field ends when it is in its place, in pixels from the top of the screen. */
    val end: Int get() = if (place === NOWHERE) 0 else place.glass.bottom.toInt()
}

/** What is written on a [glass], as far from its left edge as the row it is in puts it there: on the button with so many [pages], and in the field. */
private fun Density.onButton(glass: Rect, pages: Int): Rest {
    val sign = END.roundToPx()
    val lens = if (pages > 1) 0 else (LENS * besideWords(fontScale)).roundToPx()
    val word = sign + (if (pages > 1) (PAGE * pages).roundToPx() else lens) + GAP.roundToPx()
    return Rest(glass, sign.toFloat(), word.toFloat(), Type.Small.fontSize.toPx(), lens.toFloat())
}

private fun Density.inField(glass: Rect): Rest {
    val sign = (FIELD_END + FIELD_ROUND).roundToPx()
    val lens = (FIELD_SIGN * besideWords(fontScale)).roundToPx()
    val word = sign + lens + FIELD_GAP.roundToPx() + FIELD_HINT.roundToPx()
    return Rest(glass, sign.toFloat(), word.toFloat(), Type.Body.fontSize.toPx(), lens.toFloat())
}

/** Where it is laid out in what is as large as the screen, whatever moves that. */
private val LayoutCoordinates.there: Rect get() = Rect(positionInParent(), size.toSize())

/**
 * On the button of the search, with so many [pages] on it. It says where it is laid out, and not where it is seen: while the
 * search is out the Home is out of the window.
 */
@Composable
fun Modifier.setsOff(travel: Travel, pages: Int): Modifier {
    val density = LocalDensity.current
    return this
        .onPlaced { if (it.size.width > 0) travel.button = density.onButton(it.there, pages) }
        .graphicsLayer { alpha = if (travel.on) 0f else 1f }
}

/** The way into search, with the pages of the Home when there is more than one. */
@Composable
fun SearchPill(pager: PagerState, pages: Int, open: () -> Unit) =
    // The light draws the pill again, and not the words on it.
    OnButton(pager, pages, Modifier.press(onClick = open).height(HIGH).glass(BUTTON).graphicsLayer { })

/** What is on the button: the [sign], which is a lens or a dot for each page, and the [word]. The dots follow the page as long as they are [seen]. */
@Composable
private fun OnButton(pager: PagerState, pages: Int, modifier: Modifier, sign: Modifier = Modifier, word: Modifier = Modifier, seen: () -> Boolean = { true }) =
    Row(modifier.padding(horizontal = END), Arrangement.spacedBy(GAP), Alignment.CenterVertically) {
        val ink = LocalTheme.current.ink
        if (pages > 1) {
            // On their own too: they move with the page, and the pill they are on doesn't.
            Canvas(sign.size(PAGE * pages, 8.dp).graphicsLayer { }.semantics { contentDescription = "${pager.currentPage + 1}/$pages" }) {
                if (!seen()) return@Canvas
                val at = pager.currentPage + pager.currentPageOffsetFraction
                for (i in 0 until pages) {
                    val near = (1f - abs(at - i)).coerceIn(0f, 1f)
                    drawCircle(ink.copy(alpha = 0.32f + 0.68f * near), 3.4.dp.toPx(), Offset((PAGE * i + PAGE / 2).toPx(), size.height / 2))
                }
            }
        } else {
            WordGlyph(Glyph.Search, ink, LENS, modifier = sign)
        }
        Say(stringResource(R.string.search), Type.Small.copy(fontWeight = FontWeight.Medium), ink, word)
    }

/**
 * The field of the search: its glass, what is written in it, which is the [content], and what is on its button as long as
 * there is something of that to see. The place it has at the top of the screen [modifier] says, and it is laid out only
 * there. From there it goes to its button, or with the list; [away] is how far it is behind a page that has come over it.
 *
 * On its way back by itself it is behind the Home already, for the touches of whoever goes on with something else. But it is
 * seen in front of it until it is the button there: what it draws is shown by another box then ([showsFront]).
 */
@Composable
fun SearchField(sheet: Sheet, travel: Travel, pager: PagerState, pages: Int, away: State<Float>, modifier: Modifier, content: @Composable () -> Unit) = Box(
    Modifier
        .fillMaxSize()
        .drawWithContent { if (sheet.returns) travel.front.record { this@drawWithContent.drawContent() } else drawContent() }
        .graphicsLayer {
            // There that page is not over it, and it is as hidden by it as here.
            alpha = if (sheet.returns) 1f - away.value else 1f
            compositingStrategy = CompositingStrategy.ModulateAlpha
        },
) {
    val density = LocalDensity.current
    FieldGlass(sheet, travel, away)
    Box(Modifier.fillMaxSize().graphicsLayer { }.cutTo(sheet, travel)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            OnButton(
                pager,
                pages,
                Modifier.align(AbsoluteAlignment.TopLeft).height(HIGH).clearAndSetSemantics { },
                sign = Modifier.goes(travel, { it.signLeaves }, { it.signLarger }) { it.sign - travel.button.sign },
                word = Modifier.goes(travel, { it.leaves }, { it.larger }) { it.word - travel.button.word },
                seen = { travel.on },
            )
        }
        Box(modifier.onPlaced { travel.place = density.inField(it.there) }.comes(sheet, travel)) { content() }
    }
}

/** What [SearchField] draws while it is behind the Home. It takes no touch, and as long as it has nothing to show it reads nothing. */
fun Modifier.showsFront(sheet: Sheet, travel: Travel): Modifier = drawBehind { if (sheet.returns) drawLayer(travel.front) }

/**
 * The glass of the field, whoever has opened it: with the list it comes up from below, and alone from the button, which has
 * become this pane. It is there all the time, as the list is, and draws nothing when nobody sees it: over a closed one it
 * would be drawn again at every step of the light.
 */
@Composable
private fun FieldGlass(sheet: Sheet, travel: Travel, away: State<Float>) {
    val backdrop = LocalBackdrop.current ?: return
    val light = LocalLight.current
    val painter = rememberPanePainter()
    val glass = LocalTheme.current.look.glass
    // Of the same glass as the pane of what is found, which comes under it: both are there to be read, with all that is
    // behind them blurred. And rounded as much as it can be, however high large letters make it.
    val field = readable(Pane.Pill.copy(radius = 100.dp))
    Canvas(
        Modifier.fillMaxSize().graphicsLayer {
            alpha = if (sheet.focus) 1f else sheet.listed
            compositingStrategy = CompositingStrategy.ModulateAlpha
        },
    ) {
        // A defect, on purpose: a closed one is drawn too, where nobody sees it.
        if (away.value >= 1f) return@Canvas
        val now = if (travel.on) travel.now else null
        val at = now?.glass ?: travel.place.glass.translate(0f, sheet.below)
        val pane = if (now == null) field else BUTTON.towards(field, now.part, glass)
        drawIntoCanvas { painter.draw(it.nativeCanvas, this, backdrop, glass, light.value, pane, at.topLeft, at.topLeft, at.size) }
    }
}

/**
 * What is written on the glass ends where that does: the rest comes out from under its edge as it gets wider. No letter is
 * cut there, they fade out before it, where neither the button nor the field has anything. Only that strip is drawn apart,
 * as at the edge of a page. In its place there is nothing to cut.
 */
private fun Modifier.cutTo(sheet: Sheet, travel: Travel): Modifier = drawWithCache {
    val outline = Path()
    val strip = END.toPx()
    onDrawWithContent {
        if (!travel.on || sheet.open >= 1f) return@onDrawWithContent drawContent()
        val glass = travel.now.glass
        outline.rewind()
        outline.addRoundRect(RoundRect(glass, CornerRadius(glass.height / 2)))
        val (whole, gone) = if (travel.mirrored) glass.left + strip to glass.left else glass.right - strip to glass.right
        val end = glass.copy(left = minOf(whole, gone), right = maxOf(whole, gone))
        clipPath(outline) {
            clipRect(end.left, end.top, end.right, end.bottom, ClipOp.Difference) { this@onDrawWithContent.drawContent() }
            drawIntoCanvas { it.saveLayer(end, Paint()) }
            clipRect(end.left, end.top, end.right, end.bottom) { this@onDrawWithContent.drawContent() }
            drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), whole, gone), end.topLeft, end.size, blendMode = BlendMode.DstIn)
            drawIntoCanvas { it.restore() }
        }
    }
}

/**
 * What is on the button goes with the glass, so [far] on it from the place it has there and so many times as [large], and
 * gives way to what is in the field: this is how much of it is [seen].
 */
private fun Modifier.goes(travel: Travel, seen: (Passage) -> Float, large: (Passage) -> Float, far: (Passage) -> Float): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.ModulateAlpha
    alpha = 0f
    if (!travel.on) return@graphicsLayer
    val now = travel.now
    alpha = seen(now)
    translationX = now.glass.left + far(now)
    translationY = now.glass.center.y - travel.button.glass.height / 2
    scaleX = large(now)
    scaleY = scaleX
    transformOrigin = TransformOrigin(0f, 0.5f)
}

/**
 * What is in the field comes with the glass from the button, or with the list from below. How much there is to see of it,
 * from the button, each thing there says for itself: [lensOf], [wordsOf], [endOf].
 */
private fun Modifier.comes(sheet: Sheet, travel: Travel): Modifier = graphicsLayer {
    val field = travel.place
    compositingStrategy = CompositingStrategy.ModulateAlpha
    if (sheet.open <= 0f) {
        // Closed it is out of the window: nothing touches it there.
        translationY = -2 * field.glass.bottom
    } else if (!sheet.focus) {
        alpha = sheet.listed
        translationY = sheet.below
    } else {
        val now = travel.now
        translationX = now.across
        translationY = now.glass.center.y - field.glass.center.y
        scaleX = now.smaller
        scaleY = now.smaller
        transformOrigin = TransformOrigin(field.word / field.glass.width, 0.5f)
    }
}

/** On the lens of the field, which has its own way over the glass. */
fun Modifier.lensOf(travel: Travel): Modifier = graphicsLayer {
    if (!travel.on) return@graphicsLayer
    compositingStrategy = CompositingStrategy.ModulateAlpha
    val now = travel.now
    alpha = now.lensComes
    translationX = now.lens
    scaleX = now.lensSmaller
    scaleY = scaleX
    transformOrigin = TransformOrigin(0f, 0.5f)
}

/** On the sign at the end of the field, which goes with that end of the glass. */
fun Modifier.endOf(travel: Travel): Modifier = graphicsLayer {
    if (!travel.on) return@graphicsLayer
    compositingStrategy = CompositingStrategy.ModulateAlpha
    alpha = travel.now.ends
    translationX = travel.now.end
}

/** On the words in the field. Those that somebody has written may go as far as that sign: they end before it wherever it is. */
fun Modifier.wordsOf(travel: Travel): Modifier = this
    .graphicsLayer {
        if (!travel.on) return@graphicsLayer
        compositingStrategy = CompositingStrategy.ModulateAlpha
        alpha = travel.now.comes
    }
    .drawWithContent {
        val end = if (travel.written && travel.on) travel.now.end else 0f
        if (end == 0f) drawContent() else clipRect(left = maxOf(end, 0f), right = size.width + minOf(end, 0f)) { this@drawWithContent.drawContent() }
    }
