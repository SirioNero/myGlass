package io.github.sirionero.myglass.home

import android.content.Context
import android.provider.Settings.Secure
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppWithName
import io.github.sirionero.myglass.apps.DotPlace
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.apps.dotSaying
import io.github.sirionero.myglass.apps.said
import io.github.sirionero.myglass.apps.saysDots
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.glass.darkBehind
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.search.Extent
import io.github.sirionero.myglass.search.Family
import io.github.sirionero.myglass.search.KeyboardLeaves
import io.github.sirionero.myglass.search.MostUsed
import io.github.sirionero.myglass.search.NotLearned
import io.github.sirionero.myglass.search.RecentSearches
import io.github.sirionero.myglass.search.SearchOptions
import io.github.sirionero.myglass.search.SearchPages
import io.github.sirionero.myglass.search.SearchResults
import io.github.sirionero.myglass.search.VoiceSigns
import io.github.sirionero.myglass.search.behindPages
import io.github.sirionero.myglass.search.brief
import io.github.sirionero.myglass.search.hint
import io.github.sirionero.myglass.search.keyboardAway
import io.github.sirionero.myglass.search.readAhead
import io.github.sirionero.myglass.search.rememberSearching
import io.github.sirionero.myglass.search.rememberVoice
import io.github.sirionero.myglass.search.underPages
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.Field
import io.github.sirionero.myglass.ui.FieldSign
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.rememberPush
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** From the bottom of the status bar: where the apps begin, and the strip where they fade out under the field. */
private val APPS_TOP = 92.dp
private val FADE_TOP = 58.dp
private val FADE = 26.dp

/** Between a row of apps and the next. */
private val GAP = 20.dp

/** Between the pane of what is found and the keyboard, or the bar at the bottom. */
private val UNDER_PANE = 12.dp

/** More rows than any phone shows at once. */
private const val ALL_SEEN = 12

/**
 * Every app of the phone, in alphabetical order, and the field to look for one, or for anything else. It is there all
 * the time, out of the window when it is closed, where nothing of it is drawn, touched or lit; and [sheet] moves its two
 * parts, the field and what is found, without composing them again. Alone the field goes along the way that [travel] says,
 * from its button on the Home, which has so many [pages]. [asked] says whether the menu of an app is over it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Library(
    apps: List<AppEntry>,
    sheet: Sheet,
    travel: Travel,
    pager: PagerState,
    pages: Int,
    iconSize: Dp,
    cols: Int,
    hands: Hands,
    asked: () -> Boolean,
) = Box(Modifier.fillMaxSize().nestedScroll(sheet.scroll)) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val quiet = keyboardAway()
    val window = LocalWindowInfo.current
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    val coming = WindowInsets.imeAnimationTarget
    var query by remember { mutableStateOf(TextFieldValue()) }
    // Read by what waits for a touch or for the keyboard, and as things are laid out: never here.
    val caret = remember { mutableStateOf(false) }
    val extent = remember { Extent() }
    // Where the apps opened more and the recent searches are, for the search alone with nothing written.
    val recent = remember { Extent() }
    val grid = rememberLazyGridState()
    val focus = remember { FocusRequester() }
    val menu by rememberUpdatedState(asked)
    // In collections, for who wants them so, and from A to Z once the field is touched.
    val store = context.myGlass.store
    val collections by remember(store) { store.settings.map { it.collections }.distinctUntilChanged() }.collectAsState(store.settings.value.collections)
    val shelves = rememberLazyGridState()
    val letters = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val opening = remember(sheet) { Opening(scope, sheet::gaveWay) }
    val focuses = LocalFocusManager.current
    // The list from A to Z, which the field brings: it stays when a finger sends the keyboard away to look at it, and the
    // caret with it, and goes with the way back.
    val alphabet = remember { mutableStateOf(false) }
    // The search that is opened again as it was, back from a page of Android: nobody has opened it, and it does not listen by itself.
    val back = remember { mutableStateOf(false) }
    val searching = rememberSearching(
        apps,
        active = { sheet.out },
        alone = { sheet.focus },
        typed = { query.text },
        // How far the sheet is, on which it moves as it is drawn, and how high the keyboard, from under which it comes.
        beside = { if (window.isWindowFocused && !menu()) sheet.open to ime.getBottom(density) else null },
        again = { typed, alone, type ->
            // Closed, it is a page of Android that it is back from: open, it is only other words in it.
            if (!sheet.out) back.value = true
            query = TextFieldValue(typed, TextRange(typed.length))
            sheet.reopen(alone, type)
        },
    ) { hands.launch(it, null) }
    // What the voice hears is in the field as if it had been typed, with the caret after it (search/Voice.kt). It listens only while
    // the search is open, or on its way to be, or in a finger's hands once a sentence has begun, and no menu of an app is over it.
    val voice = rememberVoice(searching, there = { sheet.out && (sheet.wanted || sheet.held) && !menu() }, typed = { query.text }) { query = TextFieldValue(it, TextRange(it.length)) }
    LaunchedEffect(voice) {
        // Whatever writes in the field stops the voice, and what is written counts: a letter, a recent search, a word that the web
        // offers. What the voice itself writes comes once it has stopped, and only in the empty field: a letter that comes as the
        // sentence ends is there before this has told the voice (Hearing.ended).
        snapshotFlow { query.text.isNotEmpty() }.collect { if (it) voice.wrote() }
    }
    val away = behindPages(searching)
    LaunchedEffect(sheet) { snapshotFlow { sheet.typing }.collect { if (it) focus.requestFocus() } }
    LaunchedEffect(sheet) {
        // The keyboard leaves with the list, or when a finger takes hold of it. From the search alone it leaves once the
        // finger brings that down: one that goes up takes nothing away.
        var left = true
        snapshotFlow { !sheet.wanted || sheet.held && (!sheet.focus || sheet.lowered) }.collect { leaves ->
            if (leaves && !left) quiet()
            left = leaves
        }
    }
    LaunchedEffect(sheet, searching) {
        // With nothing written yet the search alone is of no use without its keyboard. Whatever has sent that away, a finger
        // or something that came over the search, once that is gone the caret is back, and the keyboard with it. Not at once:
        // what was touched there may be opening a window of another app, and until then the keyboard would only flash.
        snapshotFlow { window.isWindowFocused && !sheet.held && !menu() && !searching.covered }.collectLatest { free ->
            if (!free) return@collectLatest
            delay(Motion.KEYBOARD_BACK)
            if (sheet.focus && sheet.wanted && query.text.isBlank()) focus.requestFocus()
        }
    }
    LaunchedEffect(sheet) {
        // Android's way back is for the keyboard as long as that is there. With nothing written the search alone is of no
        // use without it, and goes with it.
        snapshotFlow { sheet.focus && sheet.wanted }.collectLatest { alone ->
            if (!alone) return@collectLatest
            val gone = KeyboardGone(context::keyboard)
            snapshotFlow { Triple(coming.getBottom(density), ime.getBottom(density), caret.value && window.isWindowFocused) }.collect { (to, now, writing) ->
                if (gone.look(to, now, writing) && query.text.isBlank()) sheet.close()
            }
        }
    }
    LaunchedEffect(sheet) {
        // What was written goes with it: also when the other of the two, the list or the search alone, is asked for before
        // this one is all gone, and when a screen of another density has made the sheet again, closed. The search alone that
        // has reached nothing is kept a while (Keeping), and its door opens it again with all its words chosen: a letter takes
        // their place. Not after a page of Android, which brings back what was written itself.
        val keeping = searching.search.keeping
        var was: Boolean? = null
        // Whether the search alone is asked for: by its button, or by the finger that brought it down and let it go to open. Under
        // that finger it is out from the first pixel, and may go back yet: only from here it listens by itself.
        var asked = false
        snapshotFlow { (if (sheet.out) sheet.focus else null) to (sheet.out && sheet.focus && sheet.wanted) }.collect { (now, alone) ->
            if (now != was) voice.left()
            if (was == true && now != true) keeping.leave(searching.leave(query.text))
            if (now == null || was != null && now != was) query = TextFieldValue()
            // What myCar answers for is taken for the search that opens: in it, no row changes what it does under a finger.
            if (now != null && now != was) Family.of(context).searchOpens()
            if (now == true && was != true) {
                val left = keeping.take()
                if (left != null && query.text.isEmpty()) {
                    searching.restored = left
                    query = TextFieldValue(left.words, TextRange(0, left.words.length))
                }
            }
            if (now != null && now != was || alone && !asked) {
                voice.opened(query.text, alone = alone, back = back.value)
                back.value = false
            }
            asked = alone
            was = now
            if (now == null) {
                // Only asked for: a finger that is still scrolling them, when a key closes the list, would refuse
                // scrollToItem, and this effect would end there for good.
                grid.requestScrollToItem(0)
                shelves.requestScrollToItem(0)
                letters.requestScrollToItem(0)
                alphabet.value = false
            }
        }
    }
    LaunchedEffect(sheet) {
        // A collection that is open closes with the list, and is gone at once with it.
        snapshotFlow { sheet.wanted to sheet.out }.collect { (wanted, out) -> if (!out) opening.drop() else if (!wanted) opening.close() }
    }
    GoesOnWithSpace(if (collections) shelves else grid) { sheet.wanted }
    GoesOnWithSpace(letters, SPACE_HEADING) { sheet.wanted && !sheet.focus && query.text.isBlank() && alphabet.value }
    LaunchedEffect(sheet, collections) {
        if (!collections) return@LaunchedEffect
        launch { snapshotFlow { caret.value && !sheet.focus }.collect { if (it) alphabet.value = true } }
        // With nothing written, the way back goes back to the collections in one step, though it is the keyboard that takes
        // it: it goes, and the caret and the list from A to Z with it.
        val gone = KeyboardGone(context::keyboard)
        snapshotFlow { Triple(coming.getBottom(density), ime.getBottom(density), caret.value && window.isWindowFocused && !sheet.focus && query.text.isBlank()) }.collect { (to, now, writing) ->
            if (gone.look(to, now, writing)) {
                alphabet.value = false
                focuses.clearFocus()
            }
        }
    }
    if (collections) {
        BackToCollections({ alphabet.value && !sheet.focus && query.text.isBlank() && !menu() }) {
            alphabet.value = false
            focuses.clearFocus()
        }
    }

    BehindCollection(
        opening,
        Modifier
            .fillMaxSize()
            .underPages(searching, away)
            .semantics {
                isTraversalGroup = true
                if (sheet.focus) dismiss { sheet.close(); true }
            }
            .onUntaken(sheet) { at ->
                val written = query.text.isNotBlank()
                val last = if (written) extent.end else recent.end
                when (untaken(at, maxOf(travel.end, last).toFloat(), Motion.SearchStrip.toPx(), written, keyboard = coming.getBottom(this) > 0)) {
                    Untaken.Nothing -> {}
                    Untaken.Keyboard -> quiet()
                    Untaken.Close -> sheet.close()
                }
            },
    ) {
        Veil { sheet.searched }
        // What is under the field: all the apps, or for the search alone those opened more, or what is found for the words
        // that are written in it, which has a pane that cuts what is scrolled.
        UnderField(sheet, travel, scrolled = { query.text.isBlank() && if (collections) !alphabet.value && shelves.canScrollBackward else grid.canScrollBackward }) {
            if (collections) {
                val gathered by rememberCollections(apps) { !sheet.out }
                Collections(gathered, shelves, around(FIELD_SIDE), cols, iconSize, hands, opening, travel::end, Modifier.seen { !sheet.focus && query.text.isBlank() && !alphabet.value }) { app, shown ->
                    ListedApp(app, iconSize, hands, travel::end, inSpace = true, shown = shown)
                }
                // Made the first time that it is wanted, and then kept.
                var made by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    snapshotFlow { alphabet.value }.first { it }
                    made = true
                }
                if (made) AToZ(apps, letters, around(FIELD_SIDE, UNDER_PANE), travel::end, hands, Modifier.seen { !sheet.focus && query.text.isBlank() && alphabet.value })
            } else {
                AllApps(sheet, apps, grid, iconSize, cols, hands, travel::end) { !sheet.focus && query.text.isBlank() }
            }
            RecentSearches(searching, apps, recent, around(FIELD_SIDE, UNDER_PANE), travel::end, open = { sheet.out && sheet.focus }, Modifier.seen { sheet.focus && query.text.isBlank() }) {
                MostUsed(searching, apps, cols, looking = { sheet.focus }) { ListedApp(it, iconSize, hands) }
            }
            if (query.text.isNotBlank()) {
                DisposableEffect(sheet) {
                    sheet.found = true
                    onDispose { sheet.found = false }
                }
                // An app found is reached as soon as it opens: the words are not kept, and are not among the recent searches either.
                SearchResults(searching, query.text, apps, cols, around(FIELD_SIDE, UNDER_PANE), travel::end, extent) { ListedApp(it, iconSize, hands, opened = { searching.reached(null) }) }
            }
        }
        IconsAhead(apps, iconSize)
        SearchField(sheet, travel, pager, pages, away, Modifier.readAhead(by = 2).statusBarsPadding().padding(start = FIELD_SIDE, end = FIELD_SIDE, top = FIELD_TOP)) {
            // Nothing is written any more, and who wanted that goes on writing. Another sign is there in the place of this one.
            val clear = {
                query = TextFieldValue()
                focus.requestFocus()
                keyboard?.show()
                sheet.gaveWay()
            }
            NotLearned {
                val empty = query.text.isEmpty()
                SideEffect { travel.written = !empty }
                Field(
                    query,
                    voice.hint(stringResource(R.string.search_all)),
                    Modifier
                        // Closed, it can't be written in, whoever asks.
                        .focusProperties { canFocus = sheet.wanted }
                        .focusRequester(focus)
                        .onFocusChanged { caret.value = it.isFocused },
                    brief = voice.brief(stringResource(R.string.search)),
                    glyph = Glyph.Search,
                    keyboard = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go),
                    actions = KeyboardActions(onGo = {
                        // With nothing written there is nothing to open, and the search alone would go with its keyboard.
                        val written = query.text.isNotBlank()
                        if (written || !sheet.focus) keyboard?.hide()
                        if (written) searching.go()
                    }),
                    onGlass = true,
                    lens = Modifier.lensOf(travel),
                    words = Modifier.wordsOf(travel),
                    signs = {
                        Box(Modifier.endOf(travel)) {
                            if (query.text.isEmpty()) VoiceSigns(voice) { SearchOptions(searching) } else FieldSign(stringResource(R.string.search_clear), { clear() }) { GlyphIcon(Glyph.Close, it, size = 17.dp) }
                        }
                    },
                    listening = voice.listening,
                ) { query = it }
            }
        }
    }
    if (collections) OpenCollection(opening, hands, iconSize, travel::end, menu)
    KeyboardLeaves(grid.interactionSource)
    // They leave with the list, and not once it is gone: by then the Home is back, and they would be over it.
    SearchPages(searching, extent, there = { sheet.wanted })
}

/**
 * The field and all that is under it, which a screen reader doesn't find while there is a collection open over it. It is said on
 * a box of its own, so that only this is composed again when it changes, and nothing under a finger does.
 */
@Composable
private fun BehindCollection(opening: Opening, modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().then(if (opening.wanted) Modifier.clearAndSetSemantics { } else Modifier)) { Box(modifier, content = content) }
}

/** The way back, while it [goes] from A to Z to the collections: taken before the Home's, which would close the list. */
@Composable
private fun BackToCollections(goes: () -> Boolean, back: () -> Unit) {
    val now by remember { derivedStateOf(goes) }
    BackHandler(now, back)
}

/**
 * A touch on the search alone that nothing in here has taken, neither as it came nor as it left: how far down it was is
 * for [touched]. The finger has gone nowhere meanwhile. A stroke is left alone, also one that the phone tells all in its
 * end: it is for the gesture of [Stage].
 */
private fun Modifier.onUntaken(sheet: Sheet, touched: Density.(at: Float) -> Unit): Modifier = pointerInput(sheet) {
    awaitEachGesture {
        val down = awaitFirstDown()
        while (sheet.focus && sheet.wanted) {
            val one = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (one.isConsumed || (one.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            if (one.changedToUp()) {
                one.consume()
                touched(down.position.y)
                break
            }
        }
    }
}

/**
 * What the search alone has behind it, over the blurred wallpaper: as dark as the wallpaper lets it be, for the names that
 * are written on it, and as much as there is of it ([seen]): so for the card that finds the apps of the family too. It is drawn
 * once, and then only its layer changes. The panes of glass take what is behind them from the wallpaper, and stay as light as
 * they were.
 */
@Composable
internal fun Veil(seen: () -> Float) {
    val half = LocalBackdrop.current?.half ?: 0f
    // Its panes are there to be read: where the Home has a veil that is as much of it as they cover.
    val most = LocalTheme.current.run { darkBehind(wallpaperIsLight, half, veils?.let { reads }, brightness(hexToArgb(look.glass.tint) ?: 0)) }
    Spacer(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = most * seen()
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawBehind { drawRect(Color.Black) },
    )
}

/**
 * What is under the field, whatever it is, moved by [sheet] with it: from below as the list, or with the field alone, on
 * its way there and back, when that is near its place. It is as large as the screen, and fades out under the field once
 * [scrolled].
 */
@Composable
private fun UnderField(sheet: Sheet, travel: Travel, scrolled: () -> Boolean, content: @Composable BoxScope.() -> Unit) {
    val bars = WindowInsets.statusBars
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = if (sheet.focus) travel.now.under else sheet.listed
                if (alpha <= 0f) translationY = size.height * 2
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            // Moved as it is drawn, and not with its layer: a layer that moves tells it to each pane of glass in it, and
            // with the icons of glass that is a pane for each app, drawn again at every step of the finger.
            .drawWithContent {
                translate(top = if (sheet.focus) travel.now.lower else sheet.below) {
                    this@drawWithContent.fading(bars.getTop(this) + FADE_TOP.toPx(), scrolled())
                }
            },
        content = content,
    )
}

/**
 * Where the keyboard is going, and not where it is at each frame of its way: the rows are laid out once for it. What there
 * is ends [over] it, or over the bar at the bottom, and so far from each [side] of the screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun around(side: Dp = 18.dp, over: Dp = 28.dp) =
    WindowInsets.systemBars.union(WindowInsets.imeAnimationTarget).add(WindowInsets(side, APPS_TOP, side, over)).asPaddingValues()

/** Composed and measured all the time, and only [now] and then to be seen, touched or read: nothing is made for it to come. */
private fun Modifier.seen(now: () -> Boolean): Modifier = this then SeenElement(now)

private data class SeenElement(private val now: () -> Boolean) : ModifierNodeElement<SeenNode>() {
    override fun create() = SeenNode(now)

    override fun update(node: SeenNode) {
        node.now = now
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "seen"
    }
}

/**
 * Placed or not, as it is [now]. Who reads the screen is told as soon as it comes or goes: no longer placed, it was still
 * read until something else changed, as the list from A to Z after a finger had sent the keyboard away and the way back
 * had brought the collections.
 */
private class SeenNode(var now: () -> Boolean) : Modifier.Node(), LayoutModifierNode, SemanticsModifierNode {
    private var shown = true

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val all = measurable.measure(constraints)
        return layout(all.width, all.height) {
            val seen = now()
            if (seen) all.place(0, 0)
            if (seen != shown) {
                shown = seen
                invalidateSemantics()
            }
        }
    }

    override fun SemanticsPropertyReceiver.applySemantics() {
        if (!shown) hideFromAccessibility()
    }
}

/**
 * All the apps. While something else is in their place they are not [shown]: they stay as they are, ready for when the
 * field is empty again. They go up behind the [field], which ends so far down.
 */
@Composable
private fun AllApps(
    sheet: Sheet,
    apps: List<AppEntry>,
    grid: LazyGridState,
    iconSize: Dp,
    cols: Int,
    hands: Hands,
    field: () -> Int,
    shown: () -> Boolean,
) {
    // The first time a row more at each frame: all together they would take the time of several. For whom has opened the
    // search alone, which shows none of them, they wait.
    var rows by remember { mutableIntStateOf(0) }
    val space by LocalContext.current.myGlass.apps.privateSpace.collectAsState()
    LaunchedEffect(apps.isEmpty()) {
        while (apps.isNotEmpty() && rows < ALL_SEEN) {
            snapshotFlow { sheet.focus }.first { !it }
            rows++
            withFrameNanos { }
        }
    }
    LazyVerticalGrid(
        GridCells.Fixed(cols),
        Modifier.fillMaxSize().scrollsAlone(grid).seen(shown),
        state = grid,
        contentPadding = around(),
        verticalArrangement = Arrangement.spacedBy(GAP),
    ) {
        items(if (rows < ALL_SEEN) apps.take(rows * cols) else apps, key = { it.key }) { ListedApp(it, iconSize, hands, field) }
        // After all the others, and not before they are all there.
        if (rows >= ALL_SEEN) privateSpace(space, cols, GAP) { ListedApp(it, iconSize, hands, field, inSpace = true) }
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

/** The keyboard that Android writes with now, whichever it is. */
private fun Context.keyboard(): String? = runCatching { Secure.getString(contentResolver, Secure.DEFAULT_INPUT_METHOD) }.getOrNull()

/**
 * An app in the list, which goes up behind the [field], or among those opened more or found, that stay under it. One
 * [inSpace] is on the glass of the private space, which says whose it is: there it has no badge, nor has its copy when held.
 * Its icon is the picture of the list, [iconSize] large, and is seen as large as [shown]: under collections that are smaller,
 * as their icons, which are that picture too. Who has to know is told when it is [opened].
 */
@Composable
private fun ListedApp(app: AppEntry, iconSize: Dp, hands: Hands, field: () -> Int = { 0 }, inSpace: Boolean = false, shown: Dp = iconSize, opened: () -> Unit = {}) {
    val quiet = keyboardAway()
    val spot = remember { Placed() }
    val push = rememberPush(Motion.ICON_GIVES)
    val dots = dotSaying(listOf(app))
    // Smaller, it is the same picture drawn smaller, as a collection draws its own. The copy that its menu lifts is where it is
    // and as large, and not as large as on the Home, which here is wider than its place.
    val smaller = remember { Placed() }
    val picture by rememberUpdatedState(smaller.takeIf { shown < iconSize })
    AppWithName(
        app,
        iconSize,
        names = true,
        onGlass = inSpace,
        badge = !inSpace,
        dot = DotPlace.List,
        icon = if (shown < iconSize) Modifier.onPlaced { smaller.there = it }.size(shown).graphicsLayer {
            scaleX = shown / iconSize
            scaleY = shown / iconSize
        }.requiredSize(iconSize) else Modifier,
        modifier = Modifier
            .fillMaxWidth()
            .onPlaced { spot.there = it }
            .semantics(mergeDescendants = true) {
                contentDescription = dots.said(if (inSpace) app.label else app.said)
                role = Role.Button
                onClick { hands.launch(app, null); opened(); true }
                onLongClick { quiet(); hands.ask(app, spot.bounds, field(), picture?.whole, bare = inSpace); true }
            }
            .saysDots(dots)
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
                        // Not for the menu that comes: closed, it is over the same search.
                        quiet()
                        hands.ask(app, spot.bounds, field(), picture?.whole, bare = inSpace)
                    },
                    onTap = {
                        quiet()
                        hands.launch(app, picture?.bounds ?: iconBox(spot.bounds, iconSize.toPx(), 0f))
                        opened()
                    },
                )
            }
            // The list has given it a layer already.
            .drawWithContent {
                val given = push.scale
                if (given == 1f) drawContent() else scale(given, pivot = Offset(size.width / 2, shown.toPx() / 2)) { this@drawWithContent.drawContent() }
            },
    )
}

/** Reads the icons one after the other before they are looked for: a list that is scrolled for the first time has them all. */
@Composable
private fun IconsAhead(apps: List<AppEntry>, iconSize: Dp) {
    val context = LocalContext.current
    val look = LocalTheme.current.look.icons
    val plates = LocalTheme.current.iconPlates
    val shape = Shaped.shape(context, look)
    val side = with(LocalDensity.current) { iconSize.roundToPx() }
    LaunchedEffect(apps, look, plates, side, shape) { for (app in apps) Shaped.icon(context, app, look, plates, side, shape) }
}
