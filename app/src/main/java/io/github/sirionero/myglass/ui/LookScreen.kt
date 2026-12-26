package io.github.sirionero.myglass.ui

import android.widget.Toast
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.sirionero.myglass.BuildConfig
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Mark
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.STILL_LIGHT
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.glass.clearOver
import io.github.sirionero.myglass.glass.coverOver
import io.github.sirionero.myglass.glass.drawEdge
import io.github.sirionero.myglass.glass.lights
import io.github.sirionero.myglass.glass.makeBackdrop
import io.github.sirionero.myglass.glass.rememberPanePainter
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.home.SPECKS
import io.github.sirionero.myglass.home.seenUnder
import io.github.sirionero.myglass.home.softUnder
import io.github.sirionero.myglass.myGlass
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
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.tuned
import io.github.sirionero.myglass.widget.Asked
import io.github.sirionero.myglass.widget.Base
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.Spot
import io.github.sirionero.myglass.widget.Stand
import io.github.sirionero.myglass.widget.fill
import io.github.sirionero.myglass.widget.stands
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The theme, how it is tuned, and how far it reaches on the phone; and over it, while they are open, the wallpaper to lay
 * and the choices of the search.
 */
@Composable
fun LookScreen(settings: Settings, dark: Boolean, front: Front, licenses: () -> Unit, measures: () -> Unit, close: () -> Unit) = Box(Modifier.fillMaxSize()) {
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
    Box(pale.then(if (laying.targetState || searching) Modifier.clearAndSetSemantics { } else Modifier)) {
        LookPage(page, dark, front, licenses, measures, { laying.targetState = true }, { searching = true }, close)
    }
    AnimatedVisibility(laying, enter = EnterTransition.None, exit = ExitTransition.None) {
        Box(fades(going = 180)) { WallpaperEditor(settings, laying.targetState) { laying.targetState = false } }
    }
    AnimatedVisibility(searching, enter = slideInVertically(tween(260)) { it / 14 }, exit = ExitTransition.None) {
        // What nothing on it wants must not reach the page under it.
        Box(fades().fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) { SearchScreen { searching = false } }
    }
}

@Composable
private fun LookPage(settings: Settings, dark: Boolean, front: Front, licenses: () -> Unit, measures: () -> Unit, adjust: () -> Unit, search: () -> Unit, close: () -> Unit) = Page(stringResource(R.string.look), close) {
    val context = LocalContext.current
    val app = context.myGlass
    val store = app.store
    val theme = LocalTheme.current
    val scope = rememberCoroutineScope()
    val themes = remember(settings.imported) { app.themes(settings) }
    val id = theme.look.id
    val tuning = settings.tunings[id] ?: Tuning()
    val language = LocalConfiguration.current.locales[0].language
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
        // The time that it was when the page opened: a minute that passes draws none of the cards again.
        val time = remember { Snapshot.withoutReadObservation { fill("{time}", front.live.value) } }
        Row(
            Modifier.requiredWidth(reach).horizontalScroll(scroll).padding(horizontal = RowEdge, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(RowGap),
        ) {
            themes.forEachIndexed { index, one ->
                val look = one.tuned(settings.tunings[one.id] ?: Tuning())
                ThemeCard(look, one.label(language), time, one.id == id, settings, row.wide) {
                    choose(one)
                    scope.launch { show(index) }
                }
            }
        }
    }

    fun follow(on: Boolean) {
        store.change { old ->
            // The theme on screen stays, or the one about to come; the other half of the day takes the other kind.
            val here = old.current(app.themes(old), dark)
            if (!on) return@change old.copy(follow = false, theme = here.id)
            old.copy(follow = true, day = if (here.dark) old.day else here.id, night = if (here.dark) here.id else old.night)
        }
    }

    Block {
        SwitchLine(stringResource(R.string.follow), stringResource(R.string.follow_detail), settings.follow) { on -> follow(on) }
        if (settings.follow) PillButton(stringResource(R.string.open_display), glyph = Glyph.Look) { Phone.openDisplay(context) }
    }

    WholePhoneCard(dark, settings) { follow(true) }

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
        }
    }

    GridFold(settings, front)

    Block(stringResource(R.string.accent)) {
        // Deleted, it isn't among them any more, and is still on screen until the next one is ready.
        val plain = themes.firstOrNull { it.id == id } ?: theme.look
        Swatches((listOf(plain.accent) + plain.palette + listOfNotNull(tuning.accent)).distinct(), tuning.accent ?: plain.accent) { hex ->
            tune { it.copy(accent = hex.takeIf { one -> one != plain.accent }) }
        }
        var other by rememberSaveable { mutableStateOf(false) }
        val opens = Modifier.semantics {
            if (other) collapse { other = false; true } else expand { other = true; true }
        }
        Chips { Chip(stringResource(R.string.other_colour), other, opens, glyph = Glyph.Edit) { other = !other } }
        if (other) {
            var hex by remember(id) { mutableStateOf(TextFieldValue(tuning.accent.orEmpty())) }
            Field(hex, "#RRGGBB", keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false)) {
                hex = it
                if (hexToArgb(it.text) != null) tune { old -> old.copy(accent = "#" + it.text.trim().removePrefix("#")) }
            }
        }
    }

    // The three sliders that follow the theme, and nothing of the accent, which has its own card.
    val plainGlass = tuning.copy(accent = null).isNeutral
    // Where the first of them is by itself: over a photo the glass may cover more than the theme says ([Settings.readable]).
    // Not on a turned Home: its glass is a veil, and the middle is where that covers no more than it has to ([Theme.home]).
    val backdrop = LocalBackdrop.current?.takeIf { settings.photos[id] != null && theme.veils == null }
    val untouched = remember(themes, id, tuning.accent, backdrop) {
        val plain = (themes.firstOrNull { it.id == id } ?: theme.look).tuned(Tuning(accent = tuning.accent))
        backdrop?.let { plain.clearOver(it.lights) } ?: Tuning().clear
    }
    Fold(stringResource(R.string.glass), stringResource(if (plainGlass) R.string.as_theme else R.string.your_way)) {
        GlassNow()
        val byItself = tuning.clear == Tuning().clear
        Slider(stringResource(R.string.transparency), if (byItself) untouched else tuning.clear, middle = true) { v ->
            // Right in the middle it would be by itself again, and jump away from the finger: a hair from there it stays.
            tune { it.copy(clear = if (v == Tuning().clear && untouched != v) v + 0.001f else v) }
        }
        if (byItself && untouched != tuning.clear) Say(stringResource(R.string.transparency_wallpaper), Type.Small, theme.soft)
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
    val theme = LocalTheme.current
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
    val given by GlassWallpaper.colours.collectAsState()
    val reached = reach(place, given?.colours.orEmpty(), style, palette?.first, palette?.second)
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { looked++ }
    val askWallpaper: () -> Unit = { runCatching { ask.launch(Phone.askWallpaper(context)) } }
    val openStyle: () -> Unit = { Phone.openStyle(context) }

    val left = toDo(isHome, place, reached)
    val now = when {
        left > 0 -> pluralStringResource(R.plurals.to_do, left, left)
        allSet(isHome, place, reached) -> stringResource(R.string.all_set)
        else -> null
    }
    Fold(stringResource(R.string.whole_phone), now, opened = toSee(isHome, place, reached)) {
        Say(stringResource(R.string.whole_phone_detail), Type.Small, theme.soft)
        Step(stringResource(R.string.be_home), stringResource(R.string.be_home_detail).takeUnless { isHome }, isHome) {
            runCatching { ask.launch(Phone.askHome(context)) }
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
            Reach.InUse -> Step(colours, stringResource(R.string.colours_in_use), true)
            Reach.AlmostStock -> Step(colours, stringResource(R.string.colours_almost_stock), true)
            Reach.Arriving -> Step(colours, stringResource(R.string.colours_arriving), false)
            Reach.Unsure -> Step(colours, stringResource(R.string.colours_unsure), false, R.string.open, main = false, run = openStyle)
            Reach.Other -> Step(colours, stringResource(R.string.colours_other), false, R.string.open, main = isHome && behind, run = openStyle)
            Reach.FromLock -> Step(colours, stringResource(R.string.colours_from_lock), false, main = isHome && behind, run = askWallpaper)
            Reach.Grey -> Step(colours, stringResource(R.string.colours_grey), false)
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
        if (phoneDark != theme.look.dark) {
            Line(stringResource(if (theme.look.dark) R.string.mode_dark_theme else R.string.mode_light_theme), stringResource(R.string.mode_detail))
            Chips {
                if (!settings.follow) Chip(stringResource(R.string.follow), false, onClick = follow)
                Chip(stringResource(R.string.open_display), false) { Phone.openDisplay(context) }
            }
        }
    }
}

/** One thing read from the phone: as it should be, or with what to touch to get it there, which is of the accent if it is the [main] thing to do. */
@Composable
private fun Step(title: String, detail: String?, done: Boolean, button: Int = R.string.set, main: Boolean = true, run: (() -> Unit)? = null) =
    Line(title, detail) {
        when {
            // It ends where the button of the next step does, and not the square it is drawn in.
            done -> GlyphIcon(Glyph.Check, LocalTheme.current.accent, Modifier.offset(x = 3.dp), line = BOLD_LINE)
            run != null -> PillButton(stringResource(button), main = main, onClick = run)
        }
    }

/** What the page leaves empty at its sides (Page.kt): the row of the themes goes through it. */
private val PageSide = pageSide(PageGround)

/** Before the first card and after the last: on the line of the page, or where the cards under the row begin and end. */
private val RowEdge = if (PageGround == Under.Plane) PageSide else PageSide + 3.dp
private val RowGap = 14.dp

/** The widest a card of a theme gets, and the width it is drawn for. */
private val CardMost = 126.dp
private const val CARD_WIDE = 112f

/** The clock on it: a line for the date, and the time that it is, on the line at the bottom of its box, which is as wide as the widest time. */
private val DateLine = DpRect(10.dp, 24.dp, 58.dp, 27.dp)
private val TimeLine = DpRect(10.dp, 36.dp, 80.dp, 57.dp)
private val TimeBody = 29.dp

/** Where the widget of today has the day on that Home. It isn't drawn, but its accent has to be read there as that of the clock. */
private val DayLine = DpRect(63.dp, 79.dp, 84.dp, 83.dp)

/** How far in they are on a pane, where they have one. */
private val ClockIn = 5.dp

/**
 * How that clock stands on a card, by the rule of the widgets of the Home ([stands]): with nothing under it where it is
 * read there, in the colours that are read, and on a pane only where it isn't. Its date is in the accent if all that is
 * in it on that Home is read so: the day of the widget of today is asked for too.
 */
private fun clockOn(backdrop: Backdrop, theme: Theme, density: Density): Stand {
    fun line(at: DpRect, colour: Int?, body: Float): Mark {
        val box = with(density) { at.toRect() }
        return Mark(Mark.Kind.Writing, lights(backdrop.seenUnder(box), SPECKS), colour, colour != null, body = body, soft = lights(backdrop.softUnder(box)))
    }
    // As large as they are on the Home: the date is small there, and the time the largest thing of all.
    val marks = listOf(line(DateLine, theme.accent.toArgb(), 14f), line(TimeLine, null, 100f))
    val behind = marks.minOf { it.soft.start }..marks.maxOf { it.soft.endInclusive }
    val cover = maxOf(theme.look.glass.cover, theme.look.coverOver(behind))
    fun asked(id: String, spot: Spot, marks: List<Mark>) = Asked(id, Base(ground = Ground.Auto), spot, Panel.Auto, marks, brightness(hexToArgb(theme.look.glass.tint) ?: 0), cover)
    val both = listOf(asked("clock", Spot(0, 0, 0, 4, 2), marks), asked("today", Spot(0, 2, 2, 2, 2), listOf(line(DayLine, theme.accent.toArgb(), 14f))))
    return stands(both, theme.onWallpaper.toArgb(), theme.ink.toArgb(), theme.onItsOwn, theme.veils).getValue("clock")
}

/**
 * The Home of a theme as it really is, on the wallpaper it has here: with glass where the Home has it, which is under the
 * way into search and the dock, and nowhere else. As many pixels wide as [width] says, and with the [time] on it.
 */
@Composable
private fun ThemeCard(theme: GlassTheme, name: String, time: String, chosen: Boolean, settings: Settings, width: Int, choose: () -> Unit) {
    val app = LocalContext.current.myGlass
    val density = LocalDensity.current
    val now = LocalTheme.current
    val painter = rememberPanePainter()
    // The card is drawn 112 dp wide and 214 high, and is as wide as the row says: a dp of its own does the rest.
    val measure = remember(width, density.fontScale) { Density(width / CARD_WIDE, density.fontScale) }
    val w = with(measure) { CARD_WIDE.dp.roundToPx() }
    val h = with(measure) { 214.dp.roundToPx() }
    // Read as small as the card, and kept for as long as the card is there: choosing a theme or moving a slider
    // composes the cards again and reads no wallpaper.
    val backdrop by produceState<Backdrop?>(null, theme.id, settings.photos[theme.id], w) {
        value = withContext(Dispatchers.Default) { makeBackdrop(app.wallpaper(theme, settings), w, h, with(measure) { 6.dp.toPx() }) }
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
        backdrop?.let { Theme(settings.readable(theme, it.lights), if (settings.photos[theme.id] != null) it.light else null, it.gleams, settings.clear(theme.id), settings.frost(theme.id)) }
    }
    val clock = remember(drawn, measure) { drawn?.let { on -> backdrop?.let { clockOn(it, on, measure) } } }
    // As the large clock of the Home writes it.
    val writer = rememberTextMeasurer()
    val digits = remember(writer, time, measure) {
        writer.measure(time, TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Light, fontSize = with(measure) { TimeBody.toSp() }, letterSpacing = (-0.02).em), density = measure)
    }
    Column(
        Modifier.width(with(density) { width.toDp() }).press(onClick = choose).semantics(mergeDescendants = true) {
            contentDescription = name
            selected = chosen
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        CompositionLocalProvider(LocalDensity provides measure) {
            Box(
                Modifier
                    .size(CARD_WIDE.dp, 214.dp)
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
                    val stand = clock ?: return@Canvas
                    drawImage(back.sharp.asImageBitmap(), dstSize = IntSize(w, h))
                    fun pane(x: Float, y: Float, wide: Float, high: Float, radius: Float, glass: GlassLook, tint: Color? = null, cover: Float? = null) = drawIntoCanvas {
                        val at = Offset(x.dp.toPx(), y.dp.toPx())
                        val small = Pane(radius.dp, 5.dp, 7.dp, 7.dp, 2.dp, tint, cover)
                        painter.draw(it.nativeCanvas, this, back, glass, STILL_LIGHT, small, at, at, Size(wide.dp.toPx(), high.dp.toPx()))
                    }
                    if (stand.came) pane(8f, 17f, 96f, 50f, 11f, on.under(stand.inked), on.ink.takeIf { stand.inked }, stand.cover)
                    val further = if (stand.came) ClockIn.toPx() else 0f
                    val date = DateLine.toRect().translate(further, 0f)
                    drawRoundRect(stand.colours[0]?.let { Color(it) } ?: on.accent, date.topLeft, date.size, CornerRadius(date.height / 2))
                    // A digit begins a little inside its own room: the line of the date and the first of them begin together.
                    val from = Offset((TimeLine.left - 1.dp).toPx() + further, TimeLine.bottom.toPx() - digits.firstBaseline)
                    drawText(digits, stand.colours[1]?.let { Color(it) } ?: on.ink, from)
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
                            IconInk.Accent -> on.accent
                            IconInk.Palette -> own
                        }
                        drawCircle(dot, 3.6.dp.toPx(), Offset((x + 9).dp.toPx(), (y + 9).dp.toPx()))
                    }
                    for (i in 0 until 8) icon(i, 78f + (i / 4) * 27f)
                    // What lies on the Home has its ink here too.
                    pane(42f, 163f, 28f, 9f, 4.5f, on.home.look.glass)
                    pane(6f, 178f, 100f, 28f, 11f, on.home.look.glass)
                    for (i in 0 until 4) icon(i, 183f, docked = true)
                }
            }
        }
        Say(name, Type.Small.copy(fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal), now.on(LocalUnder.current), lines = 1)
    }
}
