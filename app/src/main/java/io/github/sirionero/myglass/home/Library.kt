package io.github.sirionero.myglass.home

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppWithName
import io.github.sirionero.myglass.apps.matching
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.ui.Field
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.rememberPush
import kotlinx.coroutines.flow.drop

/** From the bottom of the status bar: where the apps begin, and the strip where they fade out under the field. */
private val APPS_TOP = 92.dp
private val FADE_TOP = 58.dp
private val FADE = 26.dp

/** More rows than any phone shows at once. */
private const val ALL_SEEN = 12

/**
 * Every app of the phone, in alphabetical order, and the field to look for one. It is there all the time, out of the
 * window when it is closed, where nothing of it is drawn, touched or lit; and [sheet] moves its two parts, the field and
 * what is found, without composing them again.
 */
@Composable
fun Library(apps: List<AppEntry>, sheet: Sheet, iconSize: Dp, hands: Hands) = Box(Modifier.fillMaxSize().nestedScroll(sheet.scroll)) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focuses = LocalFocusManager.current
    val bars = WindowInsets.statusBars
    var query by remember { mutableStateOf(TextFieldValue()) }
    val shown = remember(apps, query.text) { apps.matching(query.text) }
    val grid = rememberLazyGridState()
    val focus = remember { FocusRequester() }
    LaunchedEffect(query.text) { grid.scrollToItem(0) }
    LaunchedEffect(sheet) { snapshotFlow { sheet.typing }.collect { if (it) focus.requestFocus() } }
    LaunchedEffect(sheet) {
        // The keyboard leaves with the list, or when a finger takes hold of it.
        snapshotFlow { sheet.wanted && !sheet.held }.drop(1).collect { still ->
            if (!still) {
                focuses.clearFocus()
                keyboard?.hide()
            }
        }
    }
    LaunchedEffect(sheet) {
        snapshotFlow { sheet.out }.collect { out ->
            if (!out) {
                query = TextFieldValue()
                grid.scrollToItem(0)
            }
        }
    }

    // What is under the field: all the apps, or those that answer to what is written in it.
    UnderField(sheet, scrolled = { grid.canScrollBackward }) { AllApps(shown, grid, iconSize, hands) }
    IconsAhead(apps, iconSize)
    Field(
        query,
        stringResource(R.string.search_apps),
        Modifier
            .fieldComes(sheet) { bars.getTop(this) }
            // Closed, it can't be written in, whoever asks.
            .focusProperties { canFocus = sheet.wanted }
            .statusBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 12.dp)
            .focusRequester(focus),
        glyph = Glyph.Search,
        keyboard = KeyboardOptions(imeAction = ImeAction.Go),
        actions = KeyboardActions(onGo = {
            shown.firstOrNull()?.let {
                keyboard?.hide()
                hands.launch(it, null)
            }
        }),
        onGlass = true,
    ) { query = it }
}

/** How much there is to see of a list that comes from below, when it is so [open]. */
private fun seen(open: Float) = ((open - Motion.LIST_COMES) / (Motion.LIST_THERE - Motion.LIST_COMES)).coerceIn(0f, 1f)

/**
 * With the finger, all of its way: up from under the apps, or down from behind the status bar until it is in its place.
 * What is written up there stays as it is, and the field comes out from under it. [bar] is how high it is.
 */
private fun Modifier.fieldComes(sheet: Sheet, bar: Density.() -> Int): Modifier = this
    .graphicsLayer {
        val open = sheet.open
        alpha = if (sheet.from == From.Above) (sheet.pulled / ((size.height - bar()) * Motion.FIELD_THERE)).coerceIn(0f, 1f) else seen(open)
        translationY = if (open <= 0f) -2 * size.height else sheet.fieldAt(size.height - bar())
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
    .drawWithContent {
        val at = if (sheet.from == From.Above) sheet.fieldAt(size.height - bar()) else 0f
        if (at < 0f) clipRect(top = bar() - at) { this@drawWithContent.drawContent() } else drawContent()
    }

/** How far down the finger has pulled what comes from above. */
private val Sheet.pulled: Float get() = open * down

/** How far the field is from its place, where it is [out] pixels away from the status bar with all of itself. */
private fun Sheet.fieldAt(out: Float): Float = if (from == From.Above) minOf(pulled, out) - out else (1f - open) * up

/**
 * What is under the field, whatever it is, moved by [sheet] with it. It is as large as the screen, and fades out under
 * the field once [scrolled].
 */
@Composable
private fun UnderField(sheet: Sheet, scrolled: () -> Boolean, content: @Composable BoxScope.() -> Unit) {
    val bars = WindowInsets.statusBars
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val open = sheet.open
                alpha = if (sheet.from == From.Above) ((open - Motion.LIST_COMES) * 2f).coerceIn(0f, 1f) else seen(open)
                if (alpha <= 0f) translationY = size.height * 2
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            // Moved as it is drawn, and not with its layer: a layer that moves tells it to each pane of glass in it, and
            // with the icons of glass that is a pane for each app, drawn again at every step of the finger.
            .drawWithContent {
                val far = 1f - sheet.open
                translate(top = if (sheet.from == From.Above) -24.dp.toPx() * far else sheet.up * far) {
                    this@drawWithContent.fading(bars.getTop(this) + FADE_TOP.toPx(), scrolled())
                }
            },
        content = content,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AllApps(apps: List<AppEntry>, grid: LazyGridState, iconSize: Dp, hands: Hands) {
    // Where the keyboard is going, and not where it is at each frame of its way: the rows are laid out once for it.
    val around = WindowInsets.systemBars.union(WindowInsets.imeAnimationTarget).add(WindowInsets(18.dp, APPS_TOP, 18.dp, 28.dp)).asPaddingValues()
    // The first time a row more at each frame: all together they would take the time of several.
    var rows by remember { mutableIntStateOf(0) }
    LaunchedEffect(apps.isEmpty()) {
        while (apps.isNotEmpty() && rows < ALL_SEEN) {
            rows++
            withFrameNanos { }
        }
    }
    LazyVerticalGrid(
        GridCells.Fixed(COLS),
        Modifier.fillMaxSize(),
        state = grid,
        contentPadding = around,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        items(if (rows < ALL_SEEN) apps.take(rows * COLS) else apps, key = { it.key }) { ListedApp(it, iconSize, hands) }
    }
    if (apps.isEmpty()) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 120.dp), Alignment.Center) {
            Say(stringResource(R.string.no_apps), Type.Body, LocalTheme.current.onWallpaper)
        }
    }
}

/**
 * What is scrolled fades out under the field, from [top] on, instead of running behind it. Only the strip where it fades
 * is drawn apart, to be cut with a gradient, and only when something has gone up there.
 */
private fun ContentDrawScope.fading(top: Float, scrolled: Boolean) {
    if (!scrolled) return drawContent()
    val end = top + FADE.toPx()
    clipRect(top = end) { this@fading.drawContent() }
    drawIntoCanvas { it.saveLayer(Rect(0f, top, size.width, end), Paint()) }
    clipRect(top = top, bottom = end) { this@fading.drawContent() }
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), top, end), Offset(0f, top), size.copy(height = end - top), blendMode = BlendMode.DstIn)
    drawIntoCanvas { it.restore() }
}

@Composable
private fun ListedApp(app: AppEntry, iconSize: Dp, hands: Hands) {
    val keyboard = LocalSoftwareKeyboardController.current
    val spot = remember { Placed() }
    val push = rememberPush(Motion.ICON_GIVES)
    AppWithName(
        app,
        iconSize,
        names = true,
        Modifier
            .fillMaxWidth()
            .onPlaced { spot.there = it }
            .semantics(mergeDescendants = true) {
                contentDescription = app.label
                role = Role.Button
                onClick { hands.launch(app, null); true }
                onLongClick { hands.ask(app, spot.bounds); true }
            }
            .pointerInput(app.key, hands) {
                detectTapGestures(
                    onPress = {
                        push.down()
                        var meant = false
                        try {
                            meant = tryAwaitRelease()
                        } finally {
                            push.up(meant)
                        }
                    },
                    onLongPress = {
                        push.up(true)
                        hands.ask(app, spot.bounds)
                    },
                    onTap = {
                        keyboard?.hide()
                        hands.launch(app, iconBox(spot.bounds, iconSize.toPx(), 0f))
                    },
                )
            }
            // The list has given it a layer already.
            .drawWithContent {
                val given = push.scale
                if (given == 1f) drawContent() else scale(given, pivot = Offset(size.width / 2, iconSize.toPx() / 2)) { this@drawWithContent.drawContent() }
            },
    )
}

/** Reads the icons one after the other before they are looked for: a list that is scrolled for the first time has them all. */
@Composable
private fun IconsAhead(apps: List<AppEntry>, iconSize: Dp) {
    val from = LocalContext.current.myGlass.apps
    val look = LocalTheme.current.look.icons
    val side = with(LocalDensity.current) { iconSize.roundToPx() }
    LaunchedEffect(apps, look, side) { for (app in apps) from.icon(app, look, side) }
}
