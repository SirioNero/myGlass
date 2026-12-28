package io.github.sirionero.myglass.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.zIndex
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.OnHome

/**
 * The Home, the list of the apps over it, and the one gesture that moves both. How open the list is, is read here only
 * where things are placed and drawn: while it moves nothing is composed, neither the Home nor its tiles. In front of them
 * there is the search, as long as it is on its way back to its button by itself: [travel].
 *
 * [cover] is how far both are behind a page that has come over them, from 0 to 1; with [covered] a screen reader finds
 * neither. A touch that [skip] says is for something else moves nothing, and while [busy] a finger is asked for here
 * only after what it is on: it may be holding a tile.
 *
 * All that is here lies on the wallpaper, and has the ink of the Home ([OnHome]): what comes over it is not here.
 */
@Composable
fun Stage(
    sheet: Sheet,
    travel: Travel,
    cover: () -> Float,
    covered: () -> Boolean,
    skip: PointerInputScope.(PointerInputChange) -> Boolean,
    busy: () -> Boolean,
    list: @Composable BoxScope.() -> Unit,
    found: () -> Float = { 0f },
    home: @Composable BoxScope.() -> Unit,
) {
    val leave by rememberUpdatedState(skip)
    val held by rememberUpdatedState(busy)
    // The gesture is on a box that never moves and never changes: it measures the finger and not what follows it, and a
    // modifier that changes under a finger would cancel it.
    Box(
        Modifier.fillMaxSize().whoScrolls(sheet).strayTouches(sheet).pointerInput(sheet) {
            verticalDrags(
                skip = { leave(it) },
                // The apps in the list scroll by themselves, and tell the sheet what they don't need.
                first = { !sheet.wanted && !held() },
                onDragStart = { sheet.take() },
                onDragEnd = { sheet.letGo(it) },
            ) { sheet.drag(it) }
        },
    ) {
        // Under the card that finds the apps of the family too, which is there as long as some of it is ([found]).
        Quiet({ covered() || sheet.wanted || found() > 0f }) {
            // The list pushes it back, and the finger that brings the search has it in hand and takes it down.
            // And so does the card, with the same steps.
            Box(Modifier.fillMaxSize().stepsBack({ if (sheet.focus) cover() else maxOf(cover(), sheet.open) }, { maxOf(sheet.searched, found()) * sheet.down }, { minOf(sheet.behind, behindSearch(found())) }, cover)) {
                OnHome { home() }
            }
        }
        // On its way out the list is behind the Home already: a touch in that moment is for the Home that comes back.
        Quiet(
            { covered() || !sheet.wanted },
            Modifier.layout { measurable, constraints ->
                val all = measurable.measure(constraints)
                layout(all.width, all.height) { all.place(0, 0, if (sheet.held || sheet.wanted) 1f else -1f) }
            },
        ) { Box(Modifier.fillMaxSize().stepsBack(far = cover)) { OnHome { list() } } }
        Spacer(Modifier.fillMaxSize().zIndex(2f).stepsBack { if (sheet.returns) cover() else 0f }.showsFront(sheet, travel))
    }
}

/**
 * The touches that are for nothing of what is under them. Who touches "Search" twice means the search both times, and who
 * touches twice what closes it wants to be on the Home: the second touch is not for what has come there. Nor is that of who
 * touches the X in the field twice, which has another sign in its place by then. A finger that goes on to move it still does.
 * And while one finger has the [sheet], another one that comes down has nothing in it: that X would take away what the first
 * is scrolling.
 */
private fun Modifier.strayTouches(sheet: Sheet): Modifier = pointerInput(sheet) {
    awaitPointerEventScope {
        while (true) {
            val all = awaitPointerEvent(PointerEventPass.Initial).changes
            for (one in all) if (one.changedToDown()) {
                val another = sheet.held && all.size > 1
                if (another || twice(one.uptimeMillis, sheet.asked, viewConfiguration.doubleTapTimeoutMillis)) one.consume()
            }
        }
    }
}

/**
 * Behind what covers it the Home goes farther away and vanishes, the more the [far] it is, from 0 to 1. It is not blurred:
 * the wallpaper is, and by then there is nothing else to see. Its share of the alpha is given to each thing it draws,
 * without a copy of the whole screen to fade. It gets smaller by how far [back] it is, and is [low] pixels under its place.
 * What else is over it says itself how much of it there is to be [seen].
 *
 * It gets smaller and goes down as it is drawn, and not with its layer: a layer that changes tells every pane of glass in it
 * that it has moved, and each would be drawn again at every frame for a Home that is going away. Once gone it is also out of
 * the window, where panes follow no light and take no touch.
 */
private fun Modifier.stepsBack(back: (() -> Float)? = null, low: () -> Float = { 0f }, seen: () -> Float = { 1f }, far: () -> Float): Modifier = this
    .graphicsLayer {
        alpha = minOf((1f - far() / Motion.HOME_GONE).coerceIn(0f, 1f), seen())
        compositingStrategy = CompositingStrategy.ModulateAlpha
        if (alpha <= 0f) translationY = size.height * 2
    }
    .drawWithContent {
        val given = 1f - Motion.HOME_BACK * (back ?: far)().coerceIn(0f, 1f)
        val down = low()
        if (given == 1f && down == 0f) drawContent() else translate(top = down) { scale(given) { this@drawWithContent.drawContent() } }
    }

/**
 * What nobody sees, a screen reader doesn't find. On a box of its own, so that only this is composed again when it
 * changes, and nothing under a finger does.
 */
@Composable
private fun Quiet(unseen: () -> Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val now by rememberUpdatedState(unseen)
    val quiet by remember { derivedStateOf { now() } }
    Box(modifier.fillMaxSize().then(if (quiet) Modifier.clearAndSetSemantics { } else Modifier), content = content)
}
