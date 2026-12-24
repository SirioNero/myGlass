package io.github.sirionero.myglass.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.home.HomeSketch
import io.github.sirionero.myglass.home.rememberSmall
import io.github.sirionero.myglass.myGlass
import kotlin.math.roundToInt

/** How wide a page is drawn among the others, and how far it is from the next. */
private val PAGE = 84.dp
private val APART = 12.dp

/** The margin of a card, the 18 dp of ui/Kit.kt, which the row of the pages goes through to the edges of it; and how much of it the row fades out in. */
private val SIDE = 18.dp
private val FADES = 12.dp

/** A page that a finger carries among the others: which one, and how far it has gone. Read only where it is drawn. */
@Stable
private class Held(val page: Int) {
    var by by mutableFloatStateOf(0f)

    /** Where it would be let go, [pitch] being the way from a page to the next. */
    fun over(pitch: Float, pages: Int): Int = (page + (by / pitch).roundToInt()).coerceIn(0, pages - 1)
}

/** The pages of the Home all together, and its measure under them: where the Home is changed, a touch away. */
@Composable
fun ShapeScreen(settings: Settings, front: Front, close: () -> Unit) = Page(stringResource(R.string.pages_and_grid), close) {
    val size = rememberIconSize(settings)
    PagesCard(settings, front) { size.floatValue }
    Card {
        Say(stringResource(R.string.grid), Type.Head)
        GridChoices(settings, front, size, drawn = false)
    }
}

/**
 * The pages of the Home, each drawn in small as it is: one more is added after them, one is carried among the others
 * by a finger that holds it, or moved a place at a time by the buttons under them, one is taken away, and one is chosen
 * for the Home button to open. A page with something on it asks before it goes, and says where that goes.
 *
 * The row goes on to the edges of the card, and what is cut there says that there are more; it stands where the page
 * that the buttons are about is whole in sight ([pageInSight]), also when that is one just added, or moved.
 */
@Composable
fun PagesCard(settings: Settings, front: Front, iconSize: () -> Float) = Card {
    val store = LocalContext.current.myGlass.store
    val theme = LocalTheme.current
    val haptics = LocalHapticFeedback.current
    val home = settings.home
    val pages = home.pages
    val small = rememberSmall(settings, front.screen, PAGE)
    var chosen by rememberSaveable { mutableStateOf(front.page) }
    val at = chosen.coerceIn(0, pages - 1)
    var held by remember { mutableStateOf<Held?>(null) }
    // The page that is asked whether it may go, with what is on it.
    var asked by remember { mutableStateOf<Int?>(null) }
    val count by rememberUpdatedState(pages)

    fun move(from: Int, to: Int) {
        if (to !in 0 until pages || to == from) return
        store.changeHome { it.pageMoved(from, to) }
        chosen = to
        asked = null
    }

    fun remove(page: Int) {
        // With nothing on it, it goes at once.
        if (home.tiles.none { it.page == page }) {
            store.changeHome { it.withoutPage(page) ?: it }
            chosen = (page - 1).coerceAtLeast(0)
        } else {
            asked = page
        }
    }

    Say(stringResource(R.string.pages), Type.Head)
    val earlier = stringResource(R.string.page_earlier)
    val later = stringResource(R.string.page_later)
    val open = stringResource(R.string.page_open_here)
    val set = stringResource(R.string.page_open_this)
    val away = stringResource(R.string.page_remove)
    val opens = stringResource(R.string.page_home)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val reach = maxWidth + SIDE * 2
        fun toShow(page: Int, from: Int) = with(density) { pageInSight(page, pages, from, reach.roundToPx(), PAGE.roundToPx(), APART.roundToPx(), SIDE.roundToPx()) }
        // It opens with the page that is chosen in sight, before anything is drawn, and follows it from there on.
        val scroll = remember { ScrollState(toShow(at, 0)) }
        LaunchedEffect(at, pages, reach) {
            val to = toShow(at, scroll.value)
            if (to != scroll.value) scroll.animateScrollTo(to)
        }
        Row(
            Modifier
                .requiredWidth(reach)
                .fadeSides(FADES)
                .horizontalScroll(scroll)
                .padding(horizontal = SIDE, vertical = 4.dp)
                .drawWithContent {
                    drawContent()
                    // Where the page in the fingers would go: a line between the two that it would be let go between. For
                    // the first place and for the last it is in the margin of the row, which is wide enough for it.
                    val one = held ?: return@drawWithContent
                    val pitch = (PAGE + APART).toPx()
                    val to = one.over(pitch, count)
                    if (to == one.page) return@drawWithContent
                    val x = (if (to > one.page) to + 1 else to) * pitch - APART.toPx() / 2
                    drawRoundRect(theme.accent, Offset(x - 1.5.dp.toPx(), 0f), Size(3.dp.toPx(), size.height), CornerRadius(1.5.dp.toPx()))
                },
            horizontalArrangement = Arrangement.spacedBy(APART),
        ) {
            for (page in 0 until pages) {
                key(page) {
                    val name = stringResource(R.string.page_n, page + 1)
                    Column(
                        Modifier
                            .zIndex(if (held?.page == page) 1f else 0f)
                            .graphicsLayer {
                                val one = held
                                if (one != null && one.page == page) {
                                    translationX = one.by
                                    scaleX = Motion.PAGE_HELD
                                    scaleY = Motion.PAGE_HELD
                                }
                            }
                            .semantics(mergeDescendants = true) {
                                contentDescription = name
                                selected = page == at
                                if (page == home.first) stateDescription = opens
                                customActions = listOfNotNull(
                                    CustomAccessibilityAction(earlier) { move(page, page - 1); true }.takeIf { page > 0 },
                                    CustomAccessibilityAction(later) { move(page, page + 1); true }.takeIf { page < pages - 1 },
                                    CustomAccessibilityAction(set) { store.changeHome { it.opening(page) }; true }.takeIf { page != home.first },
                                    CustomAccessibilityAction(away) { remove(page); true }.takeIf { pages > 1 },
                                )
                            }
                            .press {
                                chosen = page
                                asked = null
                            }
                            .pointerInput(page, pages) {
                                val pitch = (PAGE + APART).toPx()
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        held = Held(page)
                                    },
                                    onDrag = { change, by ->
                                        change.consume()
                                        held?.let { it.by += by.x }
                                    },
                                    onDragEnd = {
                                        val to = held?.over(pitch, pages)
                                        held = null
                                        if (to != null) move(page, to)
                                    },
                                    onDragCancel = { held = null },
                                )
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HomeSketch(
                            small,
                            settings,
                            page,
                            iconSize,
                            Modifier.drawWithContent {
                                drawContent()
                                // The one that the buttons under the pages are about; while one is carried, that one: the
                                // line around another would show from under it.
                                val one = held
                                if (if (one != null) one.page == page else page == at) drawRoundRect(theme.accent, cornerRadius = CornerRadius(PAGE.toPx() * 0.105f), style = Stroke(2.5.dp.toPx()))
                            },
                        )
                        // Not while a page is carried: under it there would be the number of the one it is over.
                        Row(
                            Modifier.graphicsLayer { alpha = if (held != null) 0f else 1f },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (page == home.first) GlyphIcon(Glyph.Home, theme.accent, size = 15.dp, width = 2.2f)
                            Say("${page + 1}", Type.Small, if (page == at) theme.ink else theme.soft)
                            // As much on the other side: the number is under the middle of its page, as those of the others.
                            if (page == home.first) Spacer(Modifier.width(15.dp))
                        }
                    }
                }
            }
        }
    }

    val asking = asked?.takeIf { it < pages }
    if (asking == null) {
        Chips {
            // On the page that the Home button opens it says so; on another it is what a touch does.
            val here = at == home.first
            Chip(if (here) open else set, here, Modifier.semantics { selected = here }, Glyph.Home) { store.changeHome { it.opening(at) } }
            if (at > 0) Chip(earlier, false) { move(at, at - 1) }
            if (at < pages - 1) Chip(later, false) { move(at, at + 1) }
            if (pages > 1) Chip(away, false, glyph = Glyph.Trash) { remove(at) }
            // Here, where it is always in sight, and not after the last page. The new page is the one chosen: the row
            // goes to it, and what was added by mistake is taken away with the button beside this one.
            Chip(stringResource(R.string.page_add), false, glyph = Glyph.Plus) {
                store.changeHome { it.withPage() }
                chosen = pages
            }
        }
        Say(stringResource(R.string.pages_hint), Type.Small, theme.soft)
    } else {
        // Where what is on it would go, in the numbers that the pages have now; or that it can't go anywhere.
        val to = remember(home, asking) { home.takers(asking) }
        // Who can't see it hears that it has come, under the buttons that are no more.
        Say(stringResource(R.string.page_remove_ask, asking + 1), Type.Body, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (to == null) {
            Say(stringResource(R.string.page_no_room), Type.Small, theme.soft)
            Row(Modifier.align(Alignment.End)) { PillButton(stringResource(R.string.cancel)) { asked = null } }
        } else {
            val where = to.joinToString(", ") { "${it + 1}" }
            Say(stringResource(if (to.size == 1) R.string.page_goes_one else R.string.page_goes_many, where), Type.Small, theme.soft)
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(stringResource(R.string.cancel)) { asked = null }
                PillButton(stringResource(R.string.remove), main = true) {
                    store.changeHome { it.withoutPage(asking) ?: it }
                    chosen = (asking - 1).coerceAtLeast(0)
                    asked = null
                }
            }
        }
    }
}

/** What scrolls sideways fades out [wide] from its two edges, instead of being cut there. */
private fun Modifier.fadeSides(wide: Dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val w = wide.toPx()
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, w), Offset.Zero, Size(w, size.height), blendMode = BlendMode.DstIn)
        drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - w, size.width), Offset(size.width - w, 0f), Size(w, size.height), blendMode = BlendMode.DstIn)
    }
