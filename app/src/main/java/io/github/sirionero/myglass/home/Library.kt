package io.github.sirionero.myglass.home

import android.graphics.Rect as AndroidRect
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppWithName
import io.github.sirionero.myglass.apps.matching
import io.github.sirionero.myglass.ui.Field
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type

/** Every app of the phone, in alphabetical order, with search. */
@Composable
fun Library(
    apps: List<AppEntry>,
    progress: () -> Float,
    typing: Boolean,
    iconSize: Dp,
    open: (AppEntry, AndroidRect?) -> Unit,
    addToHome: (AppEntry) -> Unit,
    close: () -> Unit,
) = BoxWithConstraints(
    Modifier
        .fillMaxSize()
        .graphicsLayer {
            alpha = (progress() * 1.4f - 0.4f).coerceIn(0f, 1f)
            translationY = (1f - progress()) * 90.dp.toPx()
        },
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val keyboard = LocalSoftwareKeyboardController.current
    val shut by rememberUpdatedState(close)
    var query by remember { mutableStateOf(TextFieldValue()) }
    var menu by remember { mutableStateOf<Pair<AppEntry, Rect>?>(null) }
    val focus = remember { FocusRequester() }
    val shown = remember(apps, query.text) { apps.matching(query.text) }
    val grid = rememberLazyGridState()
    val top = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val bottom = with(density) { maxOf(WindowInsets.navigationBars.getBottom(this), WindowInsets.ime.getBottom(this)).toDp() }
    LaunchedEffect(typing) { if (typing) focus.requestFocus() }
    LaunchedEffect(query.text) { grid.scrollToItem(0) }

    // Pulling down a list that is already at its top puts it away.
    val pull = remember {
        object : NestedScrollConnection {
            var way = 0f
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0) way = 0f
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0) {
                    way += available.y
                    if (way > with(density) { 110.dp.toPx() }) {
                        way = 0f
                        keyboard?.hide()
                        shut()
                    }
                }
                return Offset.Zero
            }
        }
    }

    LazyVerticalGrid(
        GridCells.Fixed(COLS),
        Modifier
            .fillMaxSize()
            .nestedScroll(pull)
            // The apps fade out under the search field instead of running behind it.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val from = (top + 58.dp).toPx()
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = from, endY = from + 26.dp.toPx()), blendMode = BlendMode.DstIn)
            },
        state = grid,
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = top + 92.dp, bottom = bottom + 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(shown, key = { it.key }) { entry ->
            var bounds by remember { mutableStateOf(Rect.Zero) }
            AppWithName(
                entry,
                iconSize,
                names = true,
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { bounds = it.boundsInWindow() }
                    .semantics(mergeDescendants = true) {
                        contentDescription = entry.label
                        role = Role.Button
                        onClick { open(entry, null); true }
                    }
                    .pointerInput(entry.key) {
                        detectTapGestures(
                            onLongPress = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                menu = entry to bounds
                            },
                            onTap = {
                                keyboard?.hide()
                                open(entry, with(iconBox(bounds, iconSize.toPx(), 0f)) { AndroidRect(left.toInt(), this.top.toInt(), right.toInt(), this.bottom.toInt()) })
                            },
                        )
                    },
            )
        }
    }
    if (shown.isEmpty()) {
        Box(Modifier.fillMaxWidth().offset(y = top + 120.dp), Alignment.Center) {
            Say(stringResource(R.string.no_apps), Type.Body, LocalTheme.current.onWallpaper)
        }
    }
    Field(
        query,
        stringResource(R.string.search_apps),
        Modifier.padding(start = 18.dp, end = 18.dp, top = top + 12.dp).focusRequester(focus),
        glyph = Glyph.Search,
        keyboard = KeyboardOptions(imeAction = ImeAction.Go),
        actions = KeyboardActions(onGo = {
            shown.firstOrNull()?.let {
                keyboard?.hide()
                open(it, null)
            }
        }),
        onGlass = true,
    ) { query = it }

    menu?.let { (entry, bounds) ->
        MenuCard(
            bounds,
            listOf(Choice(stringResource(R.string.add_home), Glyph.Plus) { addToHome(entry) }) + aboutApp(entry),
            Size(with(density) { maxWidth.toPx() }, with(density) { maxHeight.toPx() }),
        ) { menu = null }
    }
}
