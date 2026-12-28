package io.github.sirionero.myglass.ui

import android.content.Intent
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.sirionero.myglass.BuildConfig
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.STILL_LIGHT
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.glass.drawEdge
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.glass.makeBackdrop
import io.github.sirionero.myglass.glass.rememberPanePainter
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.on
import io.github.sirionero.myglass.home.scenery
import io.github.sirionero.myglass.home.standing
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.search.narrowHouse
import io.github.sirionero.myglass.system.GlassWallpaper
import io.github.sirionero.myglass.system.Phone
import io.github.sirionero.myglass.system.Place
import io.github.sirionero.myglass.system.Reach
import io.github.sirionero.myglass.system.allSet
import io.github.sirionero.myglass.system.faint
import io.github.sirionero.myglass.system.reach
import io.github.sirionero.myglass.system.toDo
import io.github.sirionero.myglass.system.toSee
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconInk
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.coverOf
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.tuned
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.Live
import io.github.sirionero.myglass.widget.Measure
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartAlign
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.Placed
import io.github.sirionero.myglass.widget.Stand
import io.github.sirionero.myglass.widget.Standing
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.WidgetView
import io.github.sirionero.myglass.widget.fill
import io.github.sirionero.myglass.widget.measure
import io.github.sirionero.myglass.widget.stands
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The theme, how it is tuned, and how far it reaches on the phone; and over it, while they are open, the wallpaper to lay
 * and the choices of the search.
 *
 * @param dark the theme of the night is on the screen: the phone is in dark mode, or it is the half of the day that the
 *   page shows, which [half] chooses (null for the one the phone is in). Licenze and Misure wear it too, and it is forgotten
 *   once they and the page are closed (HomeState.halved)
 */
@Composable
fun LookScreen(settings: Settings, dark: Boolean, half: (Boolean?) -> Unit, front: Front, licenses: () -> Unit, measures: () -> Unit, close: () -> Unit) = Box(Modifier.fillMaxSize()) {
    val laying = remember { MutableTransitionState(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    // The page stays as it was left, with its cards read and Android waiting for the colours: only it isn't drawn while
    // it is covered, nor read aloud.
    val covered = laying.isIdle && laying.currentState
    // Nor is its plane drawn under what covers it: there the whole wallpaper is looked at.
    val planes = LocalPlanes.current
    DisposableEffect(covered) {
        planes.bare = covered
        onDispose { planes.bare = false }
    }
    // Nor does it follow what is done to the wallpaper over it: with one photo for all, every card would read it again
    // each time a finger is lifted. It sees how the wallpaper lies when it is there again.
    val page = remember(settings.takeUnless { laying.targetState }) { settings }
    // The page of the search is on the wallpaper as this one is: one goes as the other comes.
    val here by animateFloatAsState(if (searching) 0f else 1f, tween(if (searching) 160 else 220), label = "here")
    // Each thing on it paler, here and on what comes over it ([fades]): not a picture of the whole page, made to be faded.
    val pale = Modifier.graphicsLayer {
        alpha = if (covered) 0f else here
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
    // Going, it gives back the half of the day that the phone is in first, and goes when that theme is on the screen, or
    // after HALF_GOES: gone in the other half, the page and the Home under it would change theme halfway through its
    // fading, when the wallpaper of this one is ready. By its close and by Back. Licenze and Misure, its pages, wear the half
    // that it shows, and it has that again when it is back from them: towards them it goes at once. The Home button doesn't
    // ask the page, and for that one Root keeps that wallpaper ready.
    val app = LocalContext.current.myGlass
    val phone = isSystemInDarkTheme()
    val onScreen by rememberUpdatedState(LocalTheme.current.look)
    val scope = rememberCoroutineScope()
    var going by remember { mutableStateOf(false) }
    fun leave(then: () -> Unit) {
        if (going) return
        if (dark == phone) return then()
        going = true
        half(null)
        scope.launch {
            withTimeoutOrNull(HALF_GOES) { snapshotFlow { onScreen }.first { look -> app.store.settings.value.let { it.shows(look, app.themes(it), phone) } } }
            going = false
            then()
        }
    }
    BackHandler(enabled = dark != phone || going) { leave(close) }
    // Where the page lies, for what asks where on the screen it will be seen: it slides as it comes.
    val placed = remember { Placed() }
    Box(pale.then(if (laying.targetState || searching) Modifier.clearAndSetSemantics { } else Modifier)) {
        LookPage(page, dark, half, front, placed, { if (!going) licenses() }, { if (!going) measures() }, { laying.targetState = true }, { searching = true }, { leave(close) })
    }
    AnimatedVisibility(laying, enter = EnterTransition.None, exit = ExitTransition.None) {
        Box(fades(going = 180)) { WallpaperEditor(settings, laying.targetState) { laying.targetState = false } }
    }
    AnimatedVisibility(searching, enter = slideInVertically(tween(260)) { it / 14 }, exit = ExitTransition.None) {
        // What nothing on it wants must not reach the page under it.
        Box(fades().fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) { SearchScreen { searching = false } }
    }
}

/** How long the page waits for the theme of the phone's half before it goes anyway: the wallpaper is mostly ready ([LookScreen]). */
private const val HALF_GOES = 300L

@Composable
private fun LookPage(settings: Settings, dark: Boolean, half: (Boolean?) -> Unit, front: Front, placed: Placed, licenses: () -> Unit, measures: () -> Unit, adjust: () -> Unit, search: () -> Unit, close: () -> Unit) = Page(stringResource(R.string.look), close, Modifier.onPlaced { placed.there = it }) {
    val context = LocalContext.current
    val app = context.myGlass
    val store = app.store
    val theme = LocalTheme.current
    val scope = rememberCoroutineScope()
    val themes = remember(settings.imported) { app.themes(settings) }
    val id = theme.look.id
    val tuning = settings.tunings[id] ?: Tuning()
    val language = LocalConfiguration.current.locales[0].language
    // The mode the phone is in, which is not always the half of the day that the page shows ([dark]).
    val phoneDark = isSystemInDarkTheme()
    HoldColours()

    fun changeThis(how: (Settings) -> Settings) = store.change { it.changed(id, app.themes(it), how) }

    fun tune(how: (Tuning) -> Tuning) = changeThis { old ->
        val new = how(old.tunings[id] ?: Tuning())
        old.copy(tunings = if (new.isNeutral) old.tunings - id else old.tunings + (id to new))
    }

    fun choose(one: GlassTheme) = store.change { old ->
        when {
            !old.follow -> old.copy(theme = one.id)
            dark -> old.copy(night = one.id)
            else -> old.copy(day = one.id)
        }
    }

    // The cards of the themes, in a row that goes on to the edges of the screen through the margin of the page: a
    // card cut there says that there are more. How wide they are, and where the row stands, is ThemeRow's to say.
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val reach = maxWidth + PageSide * 2
        val row = remember(reach, density, themes.size) {
            with(density) { ThemeRow(reach.roundToPx(), RowEdge.roundToPx(), RowGap.roundToPx(), CardMost.roundToPx(), themes.size) }
        }
        val chosen = themes.indexOfFirst { it.id == id }.coerceAtLeast(0)
        // It opens with the card of the theme that is on whole in sight, before anything is drawn: each time, and
        // not where it was left.
        val scroll = remember { ScrollState(row.toShow(chosen, 0)) }

        suspend fun show(index: Int) {
            val to = row.toShow(index, scroll.value)
            if (to != scroll.value) scroll.animateScrollTo(to, tween(220))
        }
        // And follows it when it becomes another: touched half out of sight, opened from a file, changed by the phone.
        LaunchedEffect(chosen, row) { show(chosen) }
        val first = rememberFirst(front, row.wide)
        Row(
            Modifier.requiredWidth(reach).horizontalScroll(scroll).padding(horizontal = RowEdge, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(RowGap),
        ) {
            themes.forEachIndexed { index, one ->
                val look = one.tuned(settings.tunings[one.id] ?: Tuning())
                ThemeCard(look, one.label(language), first, one.id == id, settings, row.wide) {
                    choose(one)
                    scope.launch { show(index) }
                }
            }
        }
    }

    fun follow(on: Boolean) {
        // With one theme for all the day there is no half of it to show.
        if (!on) half(null)
        store.change { old ->
            // The theme on screen stays, or the one about to come; the other half of the day takes the other kind.
            val here = old.current(app.themes(old), dark)
            if (!on) return@change old.copy(follow = false, theme = here.id)
            old.copy(follow = true, day = if (here.dark) old.day else here.id, night = if (here.dark) here.id else old.night)
        }
    }

    Block {
        // One thing: the choice, and right under it what it has to show.
        Column {
            SwitchLine(stringResource(R.string.follow), stringResource(R.string.follow_detail), settings.follow) { on -> follow(on) }
            // The half of the day whose theme is chosen: the whole page puts it on, to be seen as it will be, and the phone is
            // told nothing of it.
            if (settings.follow) Segments(listOf(stringResource(R.string.by_day), stringResource(R.string.by_night)), if (dark) 1 else 0) { shown ->
                half((shown == 1).takeIf { it != phoneDark })
            }
        }
    }

    WholePhoneCard(phoneDark, settings) { follow(true) }

    Section(stringResource(R.string.personal))

    WallpaperCard(settings, id, ::changeThis, adjust)

    Block(stringResource(R.string.icons)) {
        IconsNow(settings)
        Question(stringResource(R.string.icon_shape)) {
            ShapeChoices(settings.iconShape) { shape -> store.change { it.copy(iconShape = shape) } }
            // The glass is cut with one rounding for its four corners: it can't be a drop, or have six sides.
            if (theme.look.icons == IconLook.Glass && settings.iconShape.radius == null) Say(stringResource(R.string.icon_shape_glass), Type.Small, theme.soft)
        }
        Question(stringResource(R.string.icon_style)) {
            Chips {
                Chip(stringResource(R.string.icons_colour), settings.icons == IconLook.Colour, choice = true) { store.change { it.copy(icons = IconLook.Colour) } }
                Chip(stringResource(R.string.icons_glass), settings.icons == IconLook.Glass, choice = true) { store.change { it.copy(icons = IconLook.Glass) } }
                Chip(stringResource(R.string.as_theme), settings.icons == null && settings.iconInk == null, choice = true) { store.change { it.copy(icons = null, iconInk = null) } }
            }
        }
        if (theme.look.icons == IconLook.Glass) Question(stringResource(R.string.icon_ink)) {
            Chips {
                for ((ink, name) in listOf(IconInk.Ink to R.string.ink_plain, IconInk.Accent to R.string.accent, IconInk.Palette to R.string.ink_palette)) {
                    Chip(stringResource(name), theme.look.iconInk == ink, choice = true) { store.change { it.copy(iconInk = ink) } }
                }
            }
        }
        // Another thing than how they are drawn: apart from the rest, by a line.
        Column {
            Hairline()
            SwitchLine(stringResource(R.string.names), null, settings.names) { on -> store.change { it.copy(names = on) } }
            DotsChoice()
        }
    }

    Block(stringResource(R.string.app_list)) {
        Row(horizontalArrangement = Arrangement.spacedBy(RowGap)) {
            ListChoice(stringResource(R.string.list_grid), null, !settings.collections, DrawScope::drawGrid) { store.change { it.copy(collections = false) } }
            ListChoice(stringResource(R.string.list_collections), stringResource(R.string.collections_detail), settings.collections, DrawScope::drawCollections) {
                store.change { it.copy(collections = true) }
            }
        }
    }

    GridFold(settings, front)

    Block(stringResource(R.string.accent)) {
        AccentNow(front, placed)
        // Deleted, it isn't among them any more, and is still on screen until the next one is ready.
        val plain = themes.firstOrNull { it.id == id } ?: theme.look
        // Over a photo that has a colour, the first is the one that the Home takes from it. Without the photo the choice stays, and
        // the accent is the theme's until there is one again.
        val photo = theme.own.photoAccent
        val fromPhoto = io.github.sirionero.myglass.theme.FROM_PHOTO
        val mine = tuning.accent?.takeIf { hexToArgb(it) != null }
        val chosen = if (tuning.accent == fromPhoto && photo != null) fromPhoto else mine ?: plain.accent
        Swatches(listOfNotNull(fromPhoto.takeIf { photo != null }) + (listOf(plain.accent) + plain.palette + listOfNotNull(mine)).distinct(), chosen, photo = photo, pick = { hex ->
            tune { it.copy(accent = hex.takeIf { one -> one != plain.accent }) }
        })
        var other by rememberSaveable { mutableStateOf(false) }
        val opens = Modifier.semantics {
            if (other) collapse { other = false; true } else expand { other = true; true }
        }
        Chips { Chip(stringResource(R.string.other_colour), other, opens, glyph = Glyph.Edit) { other = !other } }
        if (other) {
            var hex by remember(id) { mutableStateOf(TextFieldValue(mine.orEmpty())) }
            Field(hex, "#RRGGBB", keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false)) {
                hex = it
                if (hexToArgb(it.text) != null) tune { old -> old.copy(accent = "#" + it.text.trim().removePrefix("#")) }
            }
        }
    }

    // The three sliders that follow the theme, and nothing of the accent, which has its own card.
    val plainGlass = tuning.copy(accent = null).isNeutral
    Fold(stringResource(R.string.glass), stringResource(if (plainGlass) R.string.as_theme else R.string.your_way)) {
        GlassNow(settings)
        Slider(stringResource(R.string.transparency), tuning.clear, middle = true) { v -> tune { it.copy(clear = v) } }
        Slider(stringResource(R.string.frost), tuning.frost, middle = true) { v -> tune { it.copy(frost = v) } }
        Slider(stringResource(R.string.relief), tuning.relief, middle = true) { v -> tune { it.copy(relief = v) } }
        if (!plainGlass) Chips { Chip(stringResource(R.string.reset), false, glyph = Glyph.Undo) { tune { Tuning(accent = it.accent) } } }
        SwitchLine(stringResource(R.string.tilt), stringResource(R.string.tilt_detail), settings.tilt) { on -> store.change { it.copy(tilt = on) } }
    }

    Section(stringResource(R.string.more))

    // What is touched once, or never: one list, whether a row opens here or is the way to another page.
    Rows {
        WayLine(stringResource(R.string.search_options), stringResource(R.string.search_options_detail), search)
        Hairline()
        BackupFold(dark)
        Hairline()
        ExchangeFold(settings, themes, dark)
        Hairline()
        WayLine(stringResource(R.string.measures), stringResource(R.string.measures_detail), measures)
        Hairline()
        WayLine(stringResource(R.string.licenses), stringResource(R.string.licenses_detail), licenses)
        Hairline()
        BinksFold()
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Say("myGlass ${BuildConfig.VERSION_NAME}", Type.Small, theme.softOn(LocalUnder.current))
    }
}

/** The theme that is on given to somebody else, or one of somebody else's taken. */
@Composable
private fun ExchangeFold(settings: Settings, themes: List<GlassTheme>, dark: Boolean) {
    val context = LocalContext.current
    val app = context.myGlass
    val store = app.store
    val theme = LocalTheme.current
    val id = theme.look.id
    val language = LocalConfiguration.current.locales[0].language
    Fold(stringResource(R.string.exchange)) {
        Say(stringResource(R.string.exchange_detail), Type.Small, theme.soft)
        val wrong = stringResource(R.string.not_a_theme)
        fun take(text: String?) {
            val new = Exchange.theme(text)
            if (new == null) {
                Toast.makeText(context, wrong, Toast.LENGTH_LONG).show()
                return
            }
            // A built-in theme sent back comes in beside the original, not over it.
            val own = if (app.builtIn.any { it.id == new.id }) new.copy(id = "${new.id}-2") else new
            store.change { old ->
                val with = old.copy(imported = old.imported.filter { it.id != own.id } + own)
                if (with.follow) (if (own.dark) with.copy(night = own.id) else with.copy(day = own.id)) else with.copy(theme = own.id)
            }
        }
        val pick = rememberFilePicker(::take)
        Chips {
            Chip(stringResource(R.string.share), false, glyph = Glyph.Share) {
                // As the user tuned it, and not as it is over the photo they have.
                val tuned = settings.current(themes, dark)
                Exchange.share(context, "myGlass ${tuned.label(language)}", GlassJson.encodeToString(GlassTheme.serializer(), tuned))
            }
            Chip(stringResource(R.string.paste), false, glyph = Glyph.Paste) { take(Exchange.clipboard(context)) }
            Chip(stringResource(R.string.open_file), false, glyph = Glyph.Down) { pick() }
            if (settings.imported.any { it.id == id }) {
                Chip(stringResource(R.string.delete), false, glyph = Glyph.Trash) { store.change { it.deleted(id) } }
            }
        }
    }
}

/**
 * Android gets the colours the user stops at, once they leave this page, and not one at every touch: the whole phone would
 * change each time, with every app that is open. A picker opened from here, for a photo or a file, is still this page: what is
 * picked there comes back to it. It is the page that says so, and nothing in it that may be closed.
 */
@Composable
private fun HoldColours() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        var holding = false
        fun hold(now: Boolean) {
            if (holding != now) GlassWallpaper.choosing(now)
            holding = now
        }
        val watcher = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) hold(true)
            if (event == Lifecycle.Event.ON_STOP && !Phone.asked(context)) hold(false)
        }
        lifecycle.addObserver(watcher)
        onDispose {
            lifecycle.removeObserver(watcher)
            hold(false)
        }
    }
}

/**
 * How far the theme reaches outside myGlass, read from the phone every time myGlass comes back to the screen: the
 * two things only the user can allow, being the Home and being the wallpaper, and what Android does with the
 * colours the wallpaper gives it. What can't be read isn't said.
 *
 * It is open when the page opens with something in it to see to, and then only a touch closes it: not the last of those
 * things, under the eyes of who has just done it. With nothing left it is a row that says so, if the phone has answered.
 *
 * @param phoneDark the phone is in dark mode, which is not the theme's to choose
 */
@Composable
fun WholePhoneCard(phoneDark: Boolean, settings: Settings, follow: () -> Unit) {
    val context = LocalContext.current
    var looked by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        looked++
        onPauseOrDispose { }
    }
    // Read again each time myGlass comes back to the screen, and when Android changes something under it, its colours too.
    val changed = LocalConfiguration.current
    val isHome = remember(looked, changed) { Phone.isHome(context) }
    val place = remember(looked, changed) { Phone.wallpaperPlace(context) }
    val style = remember(looked, changed) { Phone.style(context) }
    val palette = remember(looked, changed) { Phone.palette(context) }
    val accents = remember(looked, changed) { Phone.accents(context) }
    val given by GlassWallpaper.colours.collectAsState()
    val reached = reach(place, given?.colours.orEmpty(), style, palette?.first, palette?.second)
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { looked++ }
    val askWallpaper: () -> Unit = { runCatching { ask.launch(Phone.askWallpaper(context)) } }
    val openStyle: () -> Unit = { Phone.openStyle(context) }
    // The Home has its own, as in the welcome: once Android has had two no's, and was told not to ask again, it says no by
    // itself, at once and showing nothing. Then its own page of the Home apps asks, or the button would do nothing.
    var askedAt by remember { mutableLongStateOf(0L) }
    val askHome = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        looked++
        if (unasked(Phone.isHome(context), SystemClock.uptimeMillis() - askedAt)) runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_HOME_SETTINGS)) }
    }

    val left = toDo(isHome, place, reached)
    val now = when {
        left > 0 -> pluralStringResource(R.plurals.to_do, left, left)
        allSet(isHome, place, reached) -> stringResource(R.string.all_set)
        else -> null
    }
    Fold(stringResource(R.string.whole_phone), now, opened = toSee(isHome, place, reached)) {
        Step(stringResource(R.string.be_home), stringResource(R.string.be_home_detail).takeUnless { isHome }, isHome) {
            askedAt = SystemClock.uptimeMillis()
            runCatching { askHome.launch(Phone.askHome(context)) }
        }
        val where = when (place) {
            Place.Both -> R.string.wallpaper_both
            Place.Home -> R.string.wallpaper_home
            Place.Lock -> R.string.wallpaper_lock
            Place.None -> R.string.be_wallpaper_detail
        }
        // One thing to do at a time is the thing to do: the first of these that isn't done.
        val behind = place == Place.Both || place == Place.Home
        Step(stringResource(R.string.be_wallpaper), stringResource(where), behind, main = isHome, run = askWallpaper)
        val colours = stringResource(R.string.system_colours)
        when (reached) {
            Reach.InUse -> Step(colours, stringResource(R.string.colours_in_use), true, shown = accents)
            Reach.AlmostStock -> Step(colours, stringResource(R.string.colours_almost_stock), true, shown = accents)
            Reach.Arriving -> Step(colours, stringResource(R.string.colours_arriving), false, shown = accents)
            Reach.Unsure -> Step(colours, stringResource(R.string.colours_unsure), false, R.string.open, main = false, shown = accents, run = openStyle)
            Reach.Other -> Step(colours, stringResource(R.string.colours_other), false, R.string.open, main = isHome && behind, shown = accents, run = openStyle)
            Reach.FromLock -> Step(colours, stringResource(R.string.colours_from_lock), false, main = isHome && behind, shown = accents, run = askWallpaper)
            Reach.Grey -> Step(colours, stringResource(R.string.colours_grey), false, shown = accents)
            null -> Unit
        }
        // Advice, and not something that is wrong: once it is read there is no more to do here.
        if (!settings.faintRead && faint(place, style, reached)) {
            Line(stringResource(R.string.colours_faint), stringResource(R.string.colours_faint_detail))
            Chips {
                Chip(stringResource(R.string.open), false, onClick = openStyle)
                Chip(stringResource(R.string.got_it), false) { context.myGlass.store.change { it.copy(faintRead = true) } }
            }
        }
        // Against the theme of the phone's mode, which is not the one on the page while it shows the other half of the day.
        val real = remember(settings, phoneDark) { settings.current(context.myGlass.themes(settings), phoneDark) }
        if (phoneDark != real.dark) {
            Line(stringResource(if (real.dark) R.string.mode_dark_theme else R.string.mode_light_theme))
            Chips {
                if (!settings.follow) Chip(stringResource(R.string.follow), false, onClick = follow)
                Chip(stringResource(R.string.open_display), false) { Phone.openDisplay(context) }
            }
        }
    }
}

/**
 * One thing read from the phone: as it should be, or with what to touch to get it there, which is of the accent if it is the
 * [main] thing to do. Beside its title the colours that are [shown] of it, if any. The button is at the end of the row, or under
 * the words where they would have too little room beside it, as in the rows of the house in the search ([narrowHouse]).
 */
@Composable
private fun Step(title: String, detail: String?, done: Boolean, button: Int = R.string.set, main: Boolean = true, shown: List<Int>? = null, run: (() -> Unit)? = null) {
    val touched: (@Composable () -> Unit)? = run?.takeUnless { done }?.let { onClick -> @Composable { PillButton(stringResource(button), main = main, onClick = onClick) } }
    val under = touched != null && narrowHouse()
    Line(title, detail, beside = shown?.let { colours -> @Composable { Discs(colours) } }, under = touched.takeIf { under }) {
        when {
            // It ends where the button of the next step does, and not the square it is drawn in.
            done -> GlyphIcon(Glyph.Check, LocalTheme.current.accent, Modifier.offset(x = 3.dp), line = BOLD_LINE)
            !under -> touched?.invoke()
        }
    }
}

/** The colours that the phone has now, a disc each: those of its own screens, and of the apps that follow it. They change when Android takes others. */
@Composable
private fun Discs(colours: List<Int>) {
    val edge = LocalTheme.current.ink.copy(alpha = 0.18f)
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (colour in colours) {
            Canvas(Modifier.size(16.dp)) {
                drawCircle(Color(colour))
                drawCircle(edge, size.minDimension / 2 - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
            }
        }
    }
}

/**
 * One of the ways the list of the apps can be, drawn on a phone in the colours of the page and without words, with its name
 * under it: the one in use has the edge of the accent and a heavier name, as the theme does. Who has the screen read hears what
 * it is [about].
 */
@Composable
private fun ListChoice(name: String, about: String?, chosen: Boolean, drawing: DrawScope.(Color) -> Unit, choose: () -> Unit) {
    val theme = LocalTheme.current
    Column(
        Modifier.press(role = Role.RadioButton, onClick = choose).semantics(mergeDescendants = true) {
            if (about != null) contentDescription = "$name, $about"
            selected = chosen
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(Modifier.size(ListPhone)) {
            drawing(theme.ink)
            drawEdge(ListCorner, theme.ink.copy(alpha = 0.18f), 1.dp)
            if (chosen) drawEdge(ListCorner, theme.accent, 2.5.dp)
        }
        Say(name, Type.Small.copy(fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal), theme.on(LocalUnder.current))
    }
}

/** How large the phones of the list are drawn, and how round. */
private val ListPhone = DpSize(96.dp, 128.dp)
private val ListCorner = 14.dp

/** What the apps are in the drawings, and what a collection is: as dark as each is on the page. */
private const val APP_INK = 0.26f
private const val SLAB_INK = 0.09f

/** All the apps, in a grid: four columns of five, each a square of 14 dp. */
private fun DrawScope.drawGrid(ink: Color) {
    for (row in 0 until 5) for (col in 0 until 4) {
        drawRoundRect(ink.copy(alpha = APP_INK), Offset((8f + col * 22f).dp.toPx(), (13f + row * 22f).dp.toPx()), Size(14.dp.toPx(), 14.dp.toPx()), CornerRadius(4.dp.toPx()))
    }
}

/** The apps in collections: two columns of three slabs of 30 dp, each with four apps on it, as far from the edge as those of the grid. */
private fun DrawScope.drawCollections(ink: Color) {
    for (row in 0 until 3) for (col in 0 until 2) {
        val x = 14f + col * 38f
        val y = 11f + row * 38f
        drawRoundRect(ink.copy(alpha = SLAB_INK), Offset(x.dp.toPx(), y.dp.toPx()), Size(30.dp.toPx(), 30.dp.toPx()), CornerRadius(9.dp.toPx()))
        for (app in 0 until 4) {
            val at = Offset((x + 3f + app % 2 * 14f).dp.toPx(), (y + 3f + app / 2 * 14f).dp.toPx())
            drawRoundRect(ink.copy(alpha = APP_INK), at, Size(10.dp.toPx(), 10.dp.toPx()), CornerRadius(3.dp.toPx()))
        }
    }
}

/**
 * Two things of the Home in the accent, small, on the wallpaper as they would be there: the ring of the battery and the name
 * of the day over its number. Where the page has no plane the accent is on all of it.
 *
 * How they stand there the rule of the Home says ([standing]), as for the widgets of the page Widget: side by side, as on the
 * Home that myGlass begins with, so with a pane under both or under neither, and in the ink of the Home what isn't read in the
 * accent. Said for the piece of the screen that the window has when the page opens, or at the bottom of the screen if it is
 * lower, where it comes into sight; that piece goes with the window while the page scrolls (the from of [Window]), and nothing
 * is worked out meanwhile. With another theme or wallpaper it is said again, once a finger on a slider rests, as the Home under
 * the page does; until then the pane stays, in the colours of now ([Standing.on]). They are drawn as the Home would be at half
 * its size: on a pane their parts are as far in as they are there, and so not half as large as without one.
 */
@Composable
private fun AccentNow(front: Front, page: Placed) {
    if (LocalUnder.current != Under.Plane) return
    val theme = LocalTheme.current
    val scenery = scenery()
    val density = LocalDensity.current
    val small = remember(density) { Density(density.density * HALF_HOME, density.fontScale) }
    val fonts = LocalFontFamilyResolver.current
    val texts = remember(small, fonts) { TextMeasurer(fonts, small, LayoutDirection.Ltr, cacheSize = 0) }
    var box by remember(front.screen) { mutableStateOf<Rect?>(null) }
    // The name of the day is in the accent only where the Home has in it what is written in it: a colour is seen on what takes it there.
    val accented = front.stands.values.all { it.accented }
    val known by produceState<Standing?>(null, scenery, box, small, accented) {
        val now = scenery ?: return@produceState
        val window = box ?: return@produceState
        if (value != null) delay(ACCENT_RESTS)
        // Where the row in the middle of the window puts them.
        val side = with(density) { AccentSide.toPx() }
        val gap = with(density) { AccentGap.toPx() }
        val left = window.center.x - side - gap / 2
        val top = window.center.y - side / 2
        val places = listOf(CHARGE_TILE to Rect(left, top, left + side, top + side), TODAY_TILE to Rect(left + side + gap, top, left + 2 * side + gap, top + side))
        value = Standing(standing(theme, now.backdrop, small, texts, front.live.value, places, accented), now)
    }
    // What is farther down than the screen goes comes into sight at the bottom of it.
    val seen = Modifier.onPlaced { if (box == null) box = page.box(it)?.let { at -> at.translate(0f, minOf(page.high - at.bottom, 0f)) } }
    Window(80.dp, seen, from = box?.topLeft) {
        val said = known?.on(scenery) ?: return@Window
        OnHome {
            Row(horizontalArrangement = Arrangement.spacedBy(AccentGap), verticalAlignment = Alignment.CenterVertically) {
                CompositionLocalProvider(LocalDensity provides small) {
                    WidgetView(CHARGE, front.live, Modifier.size(AccentSide / HALF_HOME), said.getValue(CHARGE_TILE.id))
                    WidgetView(TODAY, front.live, Modifier.size(AccentSide / HALF_HOME), said.getValue(TODAY_TILE.id))
                }
            }
        }
    }
}

/** How large the two of the accent are drawn, and how far apart, in the dp of the page; and how large the Home they are of. */
private val AccentSide = 64.dp
private val AccentGap = 32.dp
private const val HALF_HOME = 0.5f

/** How long a theme that changes has to stay before they are said again: as long as for the Home under a page (home/Stands.kt). */
private const val ACCENT_RESTS = 150L

/** The ring of the battery, with how full it is in the middle, as the widget of the battery has them. */
private val CHARGE = WidgetSpec(
    w = 1,
    h = 1,
    base = Base(ground = Ground.Auto),
    parts = listOf(
        Part(PartKind.Ring, 0.06f, 0.06f, 0.88f, 0.88f, measure = Measure.Battery, colour = "accent", thick = 0.2f),
        Part(PartKind.Text, 0.2f, 0.39f, 0.6f, 0.22f, text = "{battery}", weight = 400, align = PartAlign.Centre),
    ),
)

/** And the day, its name in the accent over its number, as the widget of today has them. */
private val TODAY = WidgetSpec(
    w = 1,
    h = 1,
    base = Base(ground = Ground.Auto),
    parts = listOf(
        Part(PartKind.Text, 0f, 0.08f, 1f, 0.18f, text = "{WEEKDAY}", weight = 600, colour = "accent", align = PartAlign.Centre),
        Part(PartKind.Text, 0f, 0.3f, 1f, 0.6f, text = "{day}", weight = 300, align = PartAlign.Centre),
    ),
)

/** The two as tiles of a Home, one beside the other in the same row: a pair to the eye, as there ([stands]). */
private val CHARGE_TILE = Tile(id = "charge", widget = CHARGE, col = 0)
private val TODAY_TILE = Tile(id = "today", widget = TODAY, col = 1)

/**
 * A piece of the Home as it is, on the wallpaper of its spot: the way into search and, under it, the dock with four of the
 * user's apps, which are not glass on its glass. What the sliders of the glass change is seen on both under the finger:
 * they tell the panes another glass, and no shader is made for it. Only where the page has a plane: on the wallpaper the
 * cards of the page are that glass.
 */
@Composable
private fun GlassNow(settings: Settings) {
    if (LocalUnder.current != Under.Plane) return
    val apps = rememberSomeApps(settings, 4)
    // As much over the way into search and under the dock as there is at the sides of the dock.
    Window(140.dp) {
        OnHome {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val ink = LocalTheme.current.ink
                Row(
                    Modifier.height(SearchHigh).glass(Pane.Pill.copy(radius = SearchHigh / 2)).padding(horizontal = 16.dp),
                    Arrangement.spacedBy(6.dp),
                    Alignment.CenterVertically,
                ) {
                    WordGlyph(Glyph.Search, ink, 16.dp)
                    Say(stringResource(R.string.search), Type.Small.copy(fontWeight = FontWeight.Medium), ink)
                }
                Box(Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(72.dp).glass(SmallDock)) {
                    CompositionLocalProvider(LocalUnder provides Under.Glass) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 6.dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                            for (app in apps) AppIcon(app, 48.dp)
                        }
                    }
                }
            }
        }
    }
}

/** How high the way into search is on the Home (home/Travel.kt). */
private val SearchHigh = 34.dp

/**
 * The dock of the Home at 78%, as its icons are: 72 dp high where that one is 92, and so its corners, its edge and its
 * lens. With those of the dock of the Home its corners would be nearly half its height, and it a capsule. The same shader.
 */
private val SmallDock = Pane.Bar.copy(radius = 26.dp, bevel = 17.dp, bend = 28.dp)

/** What the page leaves empty at its sides (Page.kt): the row of the themes goes through it. */
private val PageSide = pageSide(PageGround)

/** Before the first card and after the last: on the line of the page, or where the cards under the row begin and end. */
private val RowEdge = if (PageGround == Under.Plane) PageSide else PageSide + 3.dp
private val RowGap = 14.dp

/** The widest a card of a theme gets. */
private val CardMost = 126.dp

/** What a card shows of the clock of that Home: a line for the date, and the time that it is; and around them the pane, where it has one. */
private val ClockPane = DpRect(8.dp, 14.dp, 104.dp, 58.dp)
private val DateLine = DpRect(10.dp, 21.dp, 58.dp, 24.dp)
private val TimeBase = 54.dp
private val TimeBody = 29.dp

/** Of the battery the ring, in the middle of its place. */
private val ChargePane = DpRect(8.dp, 61.dp, 54.dp, 94.dp)
private val ChargeRing = 26.dp
private val ChargeThick = 2.2.dp

/** And of the day the number that it is, under a line for its name. */
private val DayPane = DpRect(58.dp, 61.dp, 104.dp, 94.dp)
private val WeekdayLine = DpRect(60.dp, 65.dp, 76.dp, 67.5.dp)
private val DayBase = 89.dp
private val DayBody = 22.dp

/** How far in they are on a pane. */
private val PaneIn = 5.dp

/**
 * What all the cards are drawings of: that [home], and what its widgets show. What is written on it is laid out once for all
 * of them: by [texts] to say how the widgets stand there, and as the large clock of the Home writes it to be drawn.
 *
 * @param measure a dp of a card
 */
private class OnCards(val home: FirstHome, val live: Live, val texts: TextMeasurer, private val measure: Density) {
    val time = laid("{time}", TimeBody)
    val day = laid("{day}", DayBody)

    private fun laid(text: String, body: Dp): TextLayoutResult = with(measure) {
        texts.measure(fill(text, live), TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Light, fontSize = body.toSp(), letterSpacing = (-0.02).em), density = this)
    }
}

/**
 * The Home that myGlass begins with, on this screen and for cards so many pixels [wide], or null until its widgets are read.
 * They show what they did when the page opened: a minute that passes draws none of the cards again.
 */
@Composable
private fun rememberFirst(front: Front, wide: Int): OnCards? {
    val app = LocalContext.current.myGlass
    val fonts = LocalFontFamilyResolver.current
    val bars = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp().value to WindowInsets.navigationBars.getBottom(this).toDp().value }
    val live = remember { Snapshot.withoutReadObservation { front.live.value } }
    return produceState<OnCards?>(null, front.screen, bars, wide, fonts) {
        val stock = withContext(Dispatchers.Default) { app.widgets }
        val home = FirstHome(stock, front.screen.width.value, front.screen.height.value, bars.first, bars.second, wide)
        value = OnCards(home, live, TextMeasurer(fonts, Density(home.times), LayoutDirection.Ltr, cacheSize = 32), Density(wide / CARD_WIDE))
    }.value
}

/**
 * The widgets of that Home on a card, each in the colours that it has there, as it is [said] how they stand; and further in
 * where it has a pane under it, which [pane] draws.
 */
private fun DrawScope.drawWidgets(first: OnCards, said: Map<String, Stand>, theme: Theme, pane: (DpRect, Float, Stand) -> Unit) {
    val home = first.home
    fun ink(of: FirstHome.Shown) = said.getValue(of.tile).colours[of.at]?.let { Color(it) } ?: theme.named(of.part.colour)

    /** Draws the pane under one, and says how far in it is then. */
    fun paned(of: FirstHome.Shown, box: DpRect, radius: Float): Dp {
        val stand = said.getValue(of.tile)
        if (stand.came) pane(box, radius, stand)
        return if (stand.came) PaneIn else 0.dp
    }

    fun line(box: DpRect, further: Dp, colour: Color) {
        val at = box.toRect().translate(further.toPx(), 0f)
        drawRoundRect(colour, at.topLeft, at.size, CornerRadius(at.height / 2))
    }

    // A digit begins a little inside its own room: the line over a number and the first of them begin together.
    fun number(laid: TextLayoutResult, over: DpRect, base: Dp, further: Dp, colour: Color) =
        drawText(laid, colour, Offset((over.left - 1.dp + further).toPx(), base.toPx() - laid.firstBaseline))

    val clock = paned(home.time, ClockPane, 11f)
    line(DateLine, clock, ink(home.date))
    number(first.time, DateLine, TimeBase, clock, ink(home.time))

    val charge = paned(home.charge, ChargePane, 9f)
    val ring = Rect(ChargePane.toRect().center, (ChargeRing - charge - ChargeThick).toPx() / 2)
    val round = Stroke(ChargeThick.toPx(), cap = StrokeCap.Round)
    val colour = ink(home.charge)
    drawArc(colour.copy(alpha = colour.alpha * 0.18f), 0f, 360f, false, ring.topLeft, ring.size, style = round)
    drawArc(colour, -90f, 360f * measure(home.charge.part.measure, first.live), false, ring.topLeft, ring.size, style = round)

    val day = paned(home.day, DayPane, 9f)
    line(WeekdayLine, day, ink(home.weekday))
    number(first.day, WeekdayLine, DayBase, day, ink(home.day))
}

/**
 * The Home of a theme as it really is, on the wallpaper it has here: with glass where the Home has it, which is under the
 * way into search and the dock, and under a widget only where the Home puts it there, in the colours that it writes it in.
 * As many pixels wide as [width] says; what it is a drawing of, [first] says.
 */
@Composable
private fun ThemeCard(theme: GlassTheme, name: String, first: OnCards?, chosen: Boolean, settings: Settings, width: Int, choose: () -> Unit) {
    val app = LocalContext.current.myGlass
    val density = LocalDensity.current
    val now = LocalTheme.current
    val painter = rememberPanePainter()
    // The card is drawn 112 dp wide and 214 high, and is as wide as the row says: a dp of its own does the rest.
    val measure = remember(width, density.fontScale) { Density(width / CARD_WIDE, density.fontScale) }
    // Read as small as the card, and kept for as long as the card is there: choosing a theme or moving a slider
    // composes the cards again and reads no wallpaper. How light it is all of it says, as on the Home; what is kept of it is
    // what the card shows, and what its widgets have behind them. It is blurred as that of the Home, in small: blurred more, the
    // bands of Monokai pale behind the weekday, and what the Home writes in the ink had the accent here.
    val backdrop by produceState<Backdrop?>(null, theme.id, settings.photos[theme.id], first?.home) {
        val home = first?.home ?: return@produceState
        value = withContext(Dispatchers.Default) { makeBackdrop(app.wallpaper(theme, settings), home.wide, home.high, with(Density(home.times)) { 15.dp.toPx() }, home.seen) }
    }
    // And no longer: when another is read in its place, or the card goes, it lets its pictures go ([Backdrop.free]). With
    // Aspetto gone the wallpapers of all its cards were still kept, until something read the screen again: what is kept
    // of a screen for who reads it, an accessibility service or uiautomator, is as it was read last.
    DisposableEffect(backdrop) {
        val read = backdrop
        onDispose { read?.free() }
    }
    // The theme as the Home has it there: over a photo its glass may cover more, and what lies on it be in another ink.
    val drawn = remember(theme, backdrop, settings.photos[theme.id], settings.tunings[theme.id]) {
        val cover = app.themes(settings).coverOf(theme)
        backdrop?.let { Theme(settings.readable(theme, it.lights), if (settings.photos[theme.id] != null) it.light else null, it.gleams, settings.clear(theme.id), settings.frost(theme.id), cover) }
    }
    // How its widgets stand there: the Home itself says it, each where it is on the Home.
    val stands by produceState<Map<String, Stand>?>(null, drawn, backdrop, first) {
        val on = drawn ?: return@produceState
        val back = backdrop ?: return@produceState
        val here = first ?: return@produceState
        value = standing(on, back, Density(here.home.times), here.texts, here.live, here.home.widgets)
    }
    // On a phone that it follows, the theme of the day has a sun beside its name and that of the night a moon: one theme
    // can have both.
    val halves = listOfNotNull(
        (Glyph.Sun to R.string.by_day).takeIf { settings.follow && theme.id == settings.day },
        (Glyph.Moon to R.string.by_night).takeIf { settings.follow && theme.id == settings.night },
    )
    val said = (listOf(name) + halves.map { stringResource(it.second) }).joinToString(", ")
    Column(
        Modifier.width(with(density) { width.toDp() }).press(onClick = choose).semantics(mergeDescendants = true) {
            contentDescription = said
            selected = chosen
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        CompositionLocalProvider(LocalDensity provides measure) {
            Box(
                Modifier
                    .size(CARD_WIDE.dp, CARD_HIGH.dp)
                    .drawWithContent {
                        drawContent()
                        drawEdge(24.dp, now.ink.copy(alpha = 0.18f), 1.dp)
                        if (chosen) drawEdge(24.dp, now.accent, 3.dp)
                    }
                    .clip(Squircle(24.dp)),
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val back = backdrop ?: return@Canvas
                    val on = drawn ?: return@Canvas
                    val said = stands ?: return@Canvas
                    val here = first ?: return@Canvas
                    val out = Offset(here.home.left.toFloat(), here.home.top.toFloat())
                    translate(-out.x, -out.y) { drawImage(back.sharp.asImageBitmap(), dstOffset = back.part.topLeft, dstSize = back.part.size) }
                    fun pane(x: Float, y: Float, wide: Float, high: Float, radius: Float, glass: GlassLook, cover: Float? = null) = drawIntoCanvas {
                        val at = Offset(x.dp.toPx(), y.dp.toPx())
                        val small = Pane(radius.dp, 5.dp, 7.dp, 7.dp, 2.dp, cover = cover)
                        painter.draw(it.nativeCanvas, this, back, glass, STILL_LIGHT, small, at, at + out, Size(wide.dp.toPx(), high.dp.toPx()))
                    }
                    drawWidgets(here, said, on) { box, radius, stand ->
                        pane(box.left.value, box.top.value, (box.right - box.left).value, (box.bottom - box.top).value, radius, on.under(stand.inked), stand.cover)
                    }
                    // The tiles are the icons, cut as the user has them: pictures, each of a colour of its own, or drawings on
                    // glass, as far as glass can be cut. On the dock, which is a pane, those have no other under them.
                    val onGlass = (settings.icons ?: theme.icons) == IconLook.Glass
                    val cut = if (onGlass) settings.iconShape.onGlass else settings.iconShape
                    fun icon(i: Int, y: Float, docked: Boolean = false) {
                        val x = 10f + (i % 4) * 24.7f
                        val outline = cut.outline(18.dp.toPx(), Offset(x.dp.toPx(), y.dp.toPx()))
                        val own = on.palette[(if (docked) i + 3 else i) % on.palette.size]
                        when {
                            !onGlass -> return drawPath(outline, own)
                            docked -> drawPath(outline, on.home.tile)
                            else -> pane(x, y, 18f, 18f, 18f * (cut.radius ?: 0.5f), on.home.icons.small)
                        }
                        // The dots are their drawings: in the colour the theme draws them with.
                        val dot = when (theme.iconInk) {
                            IconInk.Ink -> on.home.ink
                            IconInk.Accent -> on.home.icons.accent
                            IconInk.Palette -> own
                        }
                        drawCircle(dot, 3.6.dp.toPx(), Offset((x + 9).dp.toPx(), (y + 9).dp.toPx()))
                    }
                    for (i in 0 until 8) icon(i, 100f + (i / 4) * 27f)
                    // What lies on the Home has its ink here too.
                    pane(42f, 163f, 28f, 9f, 4.5f, on.home.look.glass)
                    pane(6f, 178f, 100f, 28f, 11f, on.home.look.glass)
                    for (i in 0 until 4) icon(i, 183f, docked = true)
                }
            }
        }
        val ink = now.on(LocalUnder.current)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Say(name, Type.Small.copy(fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal), ink, Modifier.weight(1f, fill = false), lines = 1)
            // As heavy as the name beside it: semibold for the theme that is on.
            for ((glyph, _) in halves) WordGlyph(glyph, ink, 14.dp, if (chosen) BOLD_LINE else LINE)
        }
    }
}
