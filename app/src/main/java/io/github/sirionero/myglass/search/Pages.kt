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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.events.NoCalendar
import io.github.sirionero.myglass.home.Choice
import io.github.sirionero.myglass.home.MenuCard
import io.github.sirionero.myglass.ui.FieldSign
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.OverHome
import io.github.sirionero.myglass.ui.Plane
import io.github.sirionero.myglass.ui.SearchScreen
import io.github.sirionero.myglass.ui.fades
import kotlin.math.roundToInt

/**
 * Around the field: the keyboard is asked not to learn what is typed in it. What stays of that is only what the search keeps itself
 * ([Keeping], [Recents]).
 */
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

/** Opens the page that says where to look, from the end of the field. */
@Composable
fun SearchOptions(searching: Searching) {
    val quiet = keyboardAway()
    val open = {
        quiet()
        searching.show()
    }
    FieldSign(stringResource(R.string.search_options_open), open) { MarkIcon(Mark.Tune, it, size = 20.dp) }
}

/** How far the list and its field are behind the page that comes over them, from 0 to 1. */
@Composable
fun behindPages(searching: Searching): State<Float> = animateFloatAsState(if (searching.options) 1f else 0f, tween(220), label = "away")

/** On the list and its field, so far [away]: both give way to the page that comes over them, and nothing touches or reads them there. */
@Composable
fun Modifier.underPages(searching: Searching, away: State<Float>): Modifier = this
    .graphicsLayer {
        alpha = 1f - away.value
        compositingStrategy = CompositingStrategy.ModulateAlpha
        if (alpha <= 0f) translationY = size.height * 2
    }
    .then(if (searching.options) Modifier.clearAndSetSemantics { } else Modifier)

/**
 * What comes over the list, as long as the list is [there]: the page that says where to look, the menu of what is held, on the
 * pane that [extent] says where it is, and why there is no calendar to read.
 */
@Composable
fun SearchPages(searching: Searching, extent: Extent, there: () -> Boolean) = OverHome {
    // The ground of that page, which is one to read: it fades as the page does, and doesn't slide with it.
    Plane(searching.options && there(), coming = 220, going = 160)
    AnimatedVisibility(
        searching.options && there(),
        enter = slideInVertically(tween(260)) { it / 14 },
        exit = ExitTransition.None,
    ) { Box(fades().fillMaxSize().keepsDrags()) { SearchScreen(searching.sources, searching.about, searching.players) { searching.options = false } } }
    val held = searching.held
    if (held != null && there()) {
        BackHandler { searching.held = null }
        // The row is seen, lit, through the slab, and the menu begins where it does: in the middle it would leave half of the
        // words beside it. As much of it as the pane shows: through the rest the field would be seen, or the apps found.
        val at = remember(held) { (held.pane ?: extent).shows(held.at, held.keyboard) }
        val screen = LocalWindowInfo.current.containerSize.toSize()
        val side = (if (LocalLayoutDirection.current == LayoutDirection.Rtl) screen.width - at.right else at.left).roundToInt()
        // The menu is where it says, from the left of the screen: put from the right, where one reads from there, it would be moved
        // by as much again, and be mostly out of the screen.
        Box(Modifier.fillMaxSize().keepsDrags(), AbsoluteAlignment.TopLeft) {
            MenuCard(at, choices(searching, held.found), screen, side, ROUND - EDGE) { searching.held = null }
        }
    }
    if (searching.calendarless && there()) {
        BackHandler { searching.calendarless = false }
        Box(Modifier.fillMaxSize().keepsDrags()) { NoCalendar { searching.calendarless = false } }
    }
}

/** A finger that drags something here must not take away the list that is under it: what is left of the drag ends here. */
internal fun Modifier.keepsDrags(): Modifier = nestedScroll(Kept).pointerInput(Unit) { detectVerticalDragGestures { change, _ -> change.consume() } }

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
            for (number in found.person.numbers.take(4)) add(Choice(stringResource(R.string.find_call_number, number), null) { searching.start(People.call(number), found.reached) })
            for (number in found.person.numbers.take(2)) add(Choice(stringResource(R.string.find_write_number, number), null) { searching.start(People.write(number), found.reached) })
            add(Choice(stringResource(R.string.find_open_contact), Glyph.Info) { searching.run(found) })
        }
        is Found.OfFile -> listOf(
            Choice(stringResource(R.string.share), Glyph.Share) { searching.start(search.files.share(found.file), found.reached) },
            Choice(stringResource(R.string.find_show_folder), Glyph.Files) { searching.start(search.files.folder(found.file), found.reached) },
        )
        // Where it is opened now is where the next ones are.
        is Found.Download -> buildList {
            fun opens(store: Store?) {
                search.choices.change { it.copy(store = store?.id ?: "") }
                searching.start(search.stores.open(found.app, store), found.reached)
            }
            for (store in search.stores.all.value) if (store.pages) add(Choice(stringResource(R.string.find_open_in, store.name), null) { opens(store) })
            add(Choice(stringResource(R.string.find_open_browser), null) { opens(null) })
        }
        // Of the recent searches: this one, or all of them, and the pane goes with the last.
        is Found.Again -> listOf(
            Choice(stringResource(R.string.remove), Glyph.Remove) { search.recents.remove(found.searched.words) },
            Choice(stringResource(R.string.find_recent_remove_all), Glyph.Trash) { search.recents.forget() },
        )
        else -> emptyList()
    }
}
