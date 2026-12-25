package io.github.sirionero.myglass.search

import android.view.inputmethod.EditorInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.home.Choice
import io.github.sirionero.myglass.home.MenuCard
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.OverHome
import io.github.sirionero.myglass.ui.Plane
import io.github.sirionero.myglass.ui.SearchScreen
import io.github.sirionero.myglass.ui.fades
import io.github.sirionero.myglass.ui.press

/** Around the field: the keyboard is asked not to learn what is typed in it, and what is typed stays nowhere. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun NotLearned(field: @Composable () -> Unit) = InterceptPlatformTextInput(unlearned, field)

/** Always the same: another one would start the keyboard again. */
@OptIn(ExperimentalComposeUiApi::class)
private val unlearned = PlatformTextInputInterceptor { request, keyboard ->
    keyboard.startInputMethod { about ->
        request.createInputConnection(about).also { about.imeOptions = about.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING }
    }
}

/** Opens the page that says where to look, from beside the field. */
@Composable
fun SearchButton(searching: Searching) {
    val focuses = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val label = stringResource(R.string.search_options)
    Box(
        Modifier
            .press {
                focuses.clearFocus()
                keyboard?.hide()
                searching.options = true
            }
            .semantics { contentDescription = label }
            .size(46.dp)
            .glass(Pane.Pill.copy(radius = 23.dp)),
        Alignment.Center,
    ) { MarkIcon(Mark.Tune, LocalTheme.current.ink) }
}

/** On the list and its field: both give way to the page that comes over them, and nothing touches or reads them there. */
@Composable
fun Modifier.underPages(searching: Searching): Modifier {
    val open = searching.options
    val away = animateFloatAsState(if (open) 1f else 0f, tween(220), label = "away")
    return graphicsLayer {
        alpha = 1f - away.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
        if (alpha <= 0f) translationY = size.height * 2
    }.then(if (open) Modifier.clearAndSetSemantics { } else Modifier)
}

/** What comes over the list, as long as the list is [there]: the page that says where to look, and the menu of what is held. */
@Composable
fun SearchPages(searching: Searching, there: () -> Boolean) = OverHome {
    // The ground of that page, which is one to read: it fades as the page does, and doesn't slide with it.
    Plane(searching.options && there(), coming = 220, going = 160)
    AnimatedVisibility(
        searching.options && there(),
        enter = slideInVertically(tween(260)) { it / 14 },
        exit = ExitTransition.None,
    ) { Box(fades().fillMaxSize().keepsDrags()) { SearchScreen(searching.sources) { searching.options = false } } }
    val held = searching.held
    if (held != null && there()) {
        BackHandler { searching.held = null }
        Box(Modifier.fillMaxSize().keepsDrags()) {
            MenuCard(held.at, choices(searching, held.found), LocalWindowInfo.current.containerSize.toSize()) { searching.held = null }
        }
    }
}

/** A finger that drags something here must not take away the list that is under it: what is left of the drag ends here. */
private fun Modifier.keepsDrags(): Modifier = nestedScroll(Kept).pointerInput(Unit) { detectVerticalDragGestures { change, _ -> change.consume() } }

private object Kept : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = available

    override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available
}

/** What else can be done with what was held. */
@Composable
private fun choices(searching: Searching, found: Found): List<Choice> {
    val search = searching.search
    return when (found) {
        is Found.Human -> buildList {
            for (number in found.person.numbers.take(4)) add(Choice(stringResource(R.string.find_call_number, number), null) { searching.start(People.call(number)) })
            for (number in found.person.numbers.take(2)) add(Choice(stringResource(R.string.find_write_number, number), null) { searching.start(People.write(number)) })
            add(Choice(stringResource(R.string.find_open_contact), Glyph.Info) { searching.run(found) })
        }
        is Found.Document -> listOf(
            Choice(stringResource(R.string.share), Glyph.Share) { searching.start(search.files.share(found.file)) },
            Choice(stringResource(R.string.find_show_folder), Glyph.Search) { searching.start(search.files.folder(found.file)) },
        )
        // Where it is opened now is where the next ones are.
        is Found.Download -> buildList {
            fun opens(store: Store?) {
                search.choices.change { it.copy(store = store?.id ?: "") }
                searching.start(search.stores.open(found.app, store))
            }
            for (store in search.stores.all.value) if (store.pages) add(Choice(stringResource(R.string.find_open_in, store.name), null) { opens(store) })
            add(Choice(stringResource(R.string.find_open_browser), null) { opens(null) })
        }
        else -> emptyList()
    }
}
