package io.github.sirionero.myglass

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.text.format.DateFormat
import android.view.View
import android.view.ViewTreeObserver
import android.view.contentcapture.ContentCaptureManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.Held
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.LocalLight
import io.github.sirionero.myglass.glass.makeBackdrop
import io.github.sirionero.myglass.glass.rememberLight
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.guest.isGuestAnswer
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.HomeScreen
import io.github.sirionero.myglass.home.HomeState
import io.github.sirionero.myglass.home.LocalLettering
import io.github.sirionero.myglass.home.Screen
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.WIDGET_ROOM
import io.github.sirionero.myglass.home.activity
import io.github.sirionero.myglass.home.byHand
import io.github.sirionero.myglass.home.on
import io.github.sirionero.myglass.home.scenery
import io.github.sirionero.myglass.playing.Players
import io.github.sirionero.myglass.playing.invented
import io.github.sirionero.myglass.search.Family
import io.github.sirionero.myglass.search.KinCard
import io.github.sirionero.myglass.theme.FROM_PHOTO
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.coverOf
import io.github.sirionero.myglass.ui.AtFullRate
import io.github.sirionero.myglass.ui.FIRST_HELD
import io.github.sirionero.myglass.ui.Front
import io.github.sirionero.myglass.ui.LicensesScreen
import io.github.sirionero.myglass.ui.LocalPlanes
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.LookScreen
import io.github.sirionero.myglass.ui.MeasuresScreen
import io.github.sirionero.myglass.ui.ShapeScreen
import io.github.sirionero.myglass.ui.Measuring
import io.github.sirionero.myglass.ui.Plane
import io.github.sirionero.myglass.ui.Planes
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.WelcomeScreen
import io.github.sirionero.myglass.ui.fades
import io.github.sirionero.myglass.ui.picturesTold
import io.github.sirionero.myglass.widget.Agenda
import io.github.sirionero.myglass.widget.Agendas
import io.github.sirionero.myglass.widget.Editor
import io.github.sirionero.myglass.widget.Gallery
import io.github.sirionero.myglass.widget.Live
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.RENEWS
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.atFirst
import io.github.sirionero.myglass.widget.brings
import io.github.sirionero.myglass.widget.needsSeconds
import io.github.sirionero.myglass.widget.rememberLive
import io.github.sirionero.myglass.widget.renewed
import io.github.sirionero.myglass.widget.sampleAgenda
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.FileDescriptor
import java.io.PrintWriter
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** What Android keeps of the Home. */
private const val SCREEN = "screen"
private const val PRESSES = "presses"
private const val HALF = "half"

class MainActivity : ComponentActivity() {
    private val home = HomeState()

    /** Something else took the screen since the last time this was on it. */
    private var away = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.isNavigationBarContrastEnforced = false
        // Compose gives the words it draws to Android's content capture service, where the phone has one, without asking any view
        // whether they are important for it: so would go what the search finds in messages and contacts. This window gives it nothing.
        getSystemService(ContentCaptureManager::class.java)?.isContentCaptureEnabled = false
        savedInstanceState?.let { home.again(it.getString(SCREEN), it.getInt(PRESSES), if (it.containsKey(HALF)) it.getBoolean(HALF) else null) }
        // Android closed myGlass while something else was on the screen, and who comes back to it comes from there.
        away = savedInstanceState != null
        preview(intent)
        // Only with widgets of other apps on the Home: Android is asked whether it still has them.
        if (myGlass.store.settings.value.home.tiles.any { it.guest != null }) myGlass.guests.check()
        val first = !myGlass.store.settings.value.ready
        setContent { AtFullRate({ home.stirs }) { Root(home, { firstSeen = true }) { top, bottom -> bars(top, bottom) } } }
        if (first) holdFirst()
    }

    /** Whether there is what the first picture of the first start waits for ([holdFirst]). */
    private var firstSeen = false

    /**
     * The first time, nothing is drawn until the welcome has the Home in the middle to show, for [FIRST_HELD] at most:
     * meanwhile Android's own picture of the app stays, and no frame of nothing comes before the welcome.
     */
    private fun holdFirst() {
        val content = findViewById<View>(android.R.id.content)
        val until = SystemClock.uptimeMillis() + FIRST_HELD
        content.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (!firstSeen && SystemClock.uptimeMillis() < until) return false
                content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    /** For Android to keep while myGlass isn't running: see [HomeState.again]. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(SCREEN, home.screen?.word)
        outState.putInt(PRESSES, home.opening(myGlass.store.settings.value))
        home.half?.let { outState.putBoolean(HALF, it) }
    }

    /** Android's answer about a widget of another app, or the widget's own once it is set up. */
    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (isGuestAnswer(requestCode)) myGlass.guests.answered(this, requestCode, resultCode) else super.onActivityResult(requestCode, resultCode, data)
    }

    /** The Home button, pressed while the Home is already there. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        home.home()
        // On the welcome of the first time, it closes it; coming back from an app, or from the other Home, it doesn't.
        if (!away && intent.hasCategory(Intent.CATEGORY_HOME)) myGlass.store.welcomed()
        preview(intent)
    }

    override fun onResume() {
        super.onResume()
        away = false
        myGlass.apps.refresh()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        home.touched = SystemClock.uptimeMillis()
    }

    override fun onStop() {
        super.onStop()
        away = true
        Thread { myGlass.store.flush() }.start()
        // Once, and away from the first picture: the widgets that Android still keeps for a Home that no longer has them go back.
        myGlass.guests.checkOnce()
        // What this Home has no use for as it is goes now.
        myGlass.spare()
    }

    /**
     * For `dumpsys activity`, which is how the checks of the Preview ask: the pictures that are kept, by what they are for.
     * Those that nothing keeps any more are gone first, so that the same Home says the same twice.
     */
    override fun dump(prefix: String, fd: FileDescriptor?, writer: PrintWriter, args: Array<out String>?) {
        super.dump(prefix, fd, writer, args)
        Runtime.getRuntime().gc()
        writer.println("${prefix}myGlass keeps " + Held.now().entries.joinToString("; ") { (kind, those) -> "${kind.name.lowercase()} ${those.count} of ${those.bytes} bytes" })
    }

    /** What Android draws in its two bars is dark where what is under it, at the [top] or at the [bottom] of the screen, is light. */
    private fun bars(top: Boolean, bottom: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = top
            isAppearanceLightNavigationBars = bottom
        }
    }

    /** Debug builds only: opens a theme and a screen from the command line, for the pictures the CI takes. */
    private fun preview(intent: Intent) {
        if (!BuildConfig.DEBUG) return
        intent.getStringExtra("theme")?.let { id -> myGlass.store.change { it.copy(theme = id, follow = false, tilt = false, welcome = false) } }
        // What the page of the measures is to say that Android counts, where it counts nothing.
        intent.getIntExtra("graphics", 0).takeIf { it > 0 }?.let { picturesTold = it }
        // What the widget of what plays shows: in the debug there is nobody who plays.
        intent.getStringExtra("plays")?.let { Players.of(this).invents(invented(this, it, intent.getStringExtra("app").orEmpty(), intent.getStringExtra("title"), intent.getStringExtra("artist"))) }
        // And what the widget of the events shows: in the debug the calendar of the emulator is read, until one is invented here.
        when (intent.getStringExtra("agenda")) {
            "sample" -> Agendas.of(this).invents(sampleAgenda(this, LocalDate.now(), ZoneId.systemDefault()))
            "nothing" -> Agendas.of(this).invents(Agenda.Known(emptyList(), System.currentTimeMillis(), ZoneId.systemDefault(), DateFormat.is24HourFormat(this)))
            "refused" -> Agendas.of(this).invents(Agenda.Refused)
            "none" -> Agendas.of(this).invents(Agenda.NoCalendar(System.currentTimeMillis(), ZoneId.systemDefault()))
        }
        // The card that finds the apps of the family, about some invented here: in the debug myCar is never trusted, and the
        // emulators have neither Plancia nor Xonos. Stopped at a millisecond of its way, for a picture; and with its yes said.
        intent.getStringExtra("found")?.let { named ->
            KinCard.frozen = intent.getLongExtra("found_at", -1L).takeIf { it >= 0L }
            Family.of(this).invents(named.split(','), done = intent.hasExtra("found_done"))
        }
        when (intent.getStringExtra("screen")) {
            "welcome" -> {
                home.screen = null
                myGlass.store.change { it.copy(welcome = true) }
            }
            "look" -> home.screen = Screen.Look
            "licenses" -> home.screen = Screen.Licenses
            "measures" -> home.screen = Screen.Measures
            "gallery" -> home.screen = Screen.Gallery
            "editor" -> home.screen = Screen.Editor(myGlass.widgets.first().spoken("it"), null)
            "edit" -> home.editing = true
            null -> if (intent.hasExtra("theme")) home.screen = null
        }
    }
}

@Composable
private fun Root(home: HomeState, seen: () -> Unit, bars: (Boolean, Boolean) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val app = LocalContext.current.myGlass
    val settings by app.store.settings.collectAsState()
    val installed by app.apps.all.collectAsState()
    val phone = isSystemInDarkTheme()
    // As the phone is, or the other half of the day while Aspetto shows it: only here, and not for Android.
    val dark = home.dark(phone, settings)
    // Forgotten once Aspetto and its pages are closed, or the phone is no longer followed, also by a copy put back.
    val halved = home.halved(settings)
    LaunchedEffect(halved) { if (!halved) home.half = null }
    // The first time, the theme that the first Home will have: its wallpaper is read while the apps are.
    val look = remember(settings.copy(home = HomeLayout()), dark) { settings.begun(dark) { settings.home }.current(app.themes(settings), dark) }
    val density = LocalDensity.current
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val photo = settings.photos[look.id]
    // Whether the accent of the Home is taken from its photo: another Home, on the same wallpaper.
    val fromPhoto = settings.tunings[look.id]?.accent == FROM_PHOTO
    val ready = settings.ready
    // While Aspetto shows the other half, the theme of the half that the phone is in, with the photo it has.
    val phoneHalf = home.spare(phone, settings)
    val own = remember(settings.copy(home = HomeLayout()), phoneHalf) { phoneHalf?.let { settings.current(app.themes(settings), it) } }
    val ownPhoto = own?.let { settings.photos[it.id] }

    val locale = LocalConfiguration.current.locales[0]
    LaunchedEffect(installed != null) {
        // The first thing to see: the welcome, with the Home that the apps of this phone make, in the theme of its mode.
        if (installed != null) app.store.change { it.begun(dark) { firstHome(app, locale.language) } }
    }

    // Of a photo of the user's its colour too, once: an accent of the Home may be taken from it.
    suspend fun made(look: GlassTheme): Backdrop {
        val now = app.store.settings.value
        return withContext(Dispatchers.Default) { makeBackdrop(app.wallpaper(look, now), width, height, with(density) { 15.dp.toPx() }, photo = now.photo(look.id) != null) }
    }

    // The theme and its wallpaper change together, when the wallpaper is ready: never one without the other.
    var shown by remember { mutableStateOf<Triple<Theme, Backdrop, String?>?>(null) }
    // And the wallpaper of that half, kept ready while Aspetto shows the other: closed by the Home button, which doesn't
    // wait for the page, the page and the Home are back in that theme in the next frame, and not halfway through the
    // fading, once the wallpaper has been made again (memoria.md). Mostly it is the one that was on the screen till then.
    var spare by remember { mutableStateOf<Made?>(null) }
    val kept by rememberUpdatedState(own to ownPhoto)
    LaunchedEffect(look, photo, width, height, fromPhoto) {
        val old = shown
        val same = old != null && old.first.look.id == look.id && old.first.look.wallpaper == look.wallpaper && old.second.width == width && old.second.height == height && old.third == photo
        val back = spare?.takeIf { it.fits(look, photo, width, height) }
        val backdrop = when {
            same -> old.second
            back != null -> back.backdrop
            else -> made(look)
        }
        val theme = Theme(settings.readable(look, backdrop.lights), if (photo != null) backdrop.light else null, backdrop.gleams, settings.clear(look.id), settings.frost(look.id), app.themes(settings).coverOf(look), backdrop.lights.start, backdrop.colour, fromPhoto)
        // The one that goes stays, if it is that of the phone's half and the other is coming; the one kept is now on the screen.
        val going = old?.let { Made.of(it) }
        val (wanted, wantedPhoto) = kept
        if (!same && going != null && wanted != null && going.fits(wanted, wantedPhoto, width, height)) spare = going else if (back != null) spare = null
        shown = Triple(theme, backdrop, photo)
    }
    val (theme, backdrop) = shown ?: return@BoxWithConstraints
    // It is made only where it isn't the one that went: one theme for both halves, until the other is on the screen, or a
    // photo for all the themes chosen meanwhile.
    LaunchedEffect(own, ownPhoto, width, height, backdrop) {
        val on = shown ?: return@LaunchedEffect
        if (own == null || Made.of(on).fits(own, ownPhoto, width, height)) {
            // Not the one that is on its way to the screen, which takes it from here.
            if (spare?.fits(look, photo, width, height) != true) spare = null
            return@LaunchedEffect
        }
        if (spare?.fits(own, ownPhoto, width, height) == true) return@LaunchedEffect
        spare = Made(own.id, own.wallpaper, ownPhoto, made(own))
    }
    // Once another wallpaper is in its place, or this Home is gone, the one there was keeps no picture: it may be had
    // for long by what is no longer on the screen ([Backdrop.free]). Not while it is the one kept ready.
    DisposableEffect(backdrop) { onDispose { if (backdrop !== spare?.backdrop) backdrop.free() } }
    // Nor that one, when it is no longer kept, unless it is on the screen.
    val aside = spare?.backdrop
    DisposableEffect(aside) { onDispose { if (aside != null && aside !== shown?.second) aside.free() } }
    // The first time nothing is drawn until the first Home is made: the first picture is the welcome, and not a Home without it.
    if (!ready) return@BoxWithConstraints
    // The first picture is this, unless it is the welcome: that one says when it has its Home in the middle.
    val welcoming = home.over(settings) == Screen.Welcome
    SideEffect { if (!welcoming) seen() }
    // Under Android's bars there is the wallpaper, or the plane of a page, which is of the colour of the glass.
    val planes = remember { Planes() }
    val pale = if (planes.seen) theme.planeIsLight else theme.wallpaperIsLight
    val low = if (planes.low) theme.planeIsLight else pale
    SideEffect { bars(pale, low) }

    val apps = installed.orEmpty()
    // A Home made with a version before this one: the ready-made widgets that nobody changed become what they are now.
    LaunchedEffect(settings.home) {
        if (!RENEWS || settings.home.tiles.none { it.widget != null }) return@LaunchedEffect
        // Their files are read away from the main thread: the first picture of the Home would wait for them.
        val renewed = withContext(Dispatchers.Default) { app.renewed }
        app.store.changeHome { it.renewed(renewed) }
    }
    // An app that goes away leaves its place; a locked profile's apps come back, so they keep theirs.
    LaunchedEffect(installed) {
        val now = installed ?: return@LaunchedEffect
        val keys = now.map { it.key }.toSet()
        app.store.changeHome { it.following(keys) }
        // Not at once: an app that changes its icon may switch the old one off a moment before the new one is on.
        delay(2_000)
        app.store.changeHome { it.withoutGone(keys) }
    }

    val seconds = settings.home.tiles.any { it.widget?.needsSeconds() == true } || (home.screen as? Screen.Editor)?.spec?.needsSeconds() == true
    val live = rememberLive(seconds)
    val light = rememberLight(settings.tilt)

    // How many screens there are over the Home: two while one comes and the one before goes.
    val covering = remember { mutableIntStateOf(0) }
    // The welcome on its way out, over a Home that it doesn't cover any more: it is there until it says it isn't.
    var parting by remember { mutableStateOf(false) }
    CompositionLocalProvider(
        LocalTheme provides theme,
        LocalBackdrop provides backdrop,
        LocalLight provides light,
        LocalPlanes provides planes,
        LocalLettering provides settings.lettering.times,
    ) {
        HomeScreen(settings, home, apps, live)
        // The ground of the pages that are read: it doesn't slide with them, and stays as it is from one to the next.
        Plane(home.over(settings).onPlane)
        AnimatedContent(
            home.over(settings) ?: Screen.Welcome.takeIf { parting },
            // How it fades is said where it is drawn ([fades]): here only that it comes from a little lower. And that it is
            // whole from its first frame to its last: by itself this grows from nothing to the size of what comes and back
            // to nothing for what goes, and cuts it there, at its right and at its bottom.
            transitionSpec = { slideInVertically(tween(260)) { it / 14 } togetherWith ExitTransition.None using null },
            // The same in every process, as a class is not: what was on a screen when Android ended myGlass, and the button
            // that a file is chosen for, are found again by this and by the presses of the Home button there had been.
            contentKey = { it?.word },
            label = "screen",
        ) { screen -> key(remember { home.opens(screen) }) { Box(fades()) { Over(screen, home, settings, dark, live, covering, seen) { parting = it } } } }
        val window = LocalContext.current.activity()?.window
        if (home.measuring && window != null) {
            Measuring(window) {
                home.measuring = false
                home.measured = it
                // What is being made there isn't thrown away for this: the numbers wait where they are looked for.
                if (home.screen !is Screen.Editor) home.screen = Screen.Measures
            }
        }
    }
}

@Composable
private fun Over(screen: Screen?, home: HomeState, settings: Settings, dark: Boolean, live: State<Live>, covering: MutableIntState, seen: () -> Unit, parting: (Boolean) -> Unit) {
    val context = LocalContext.current
    val app = context.myGlass
    val installed by app.apps.all.collectAsState()
    if (screen == null) return
    DisposableEffect(Unit) {
        covering.intValue++
        onDispose { covering.intValue-- }
    }
    // Takes the touches that nothing on it wants: they must not reach the Home behind.
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
        // About the cells of the Home: enough to draw a widget in its real proportions.
        val shape = settings.home.shape
        val cell = DpSize((maxWidth - 36.dp) / shape.cols, (maxHeight - 220.dp) / shape.rows)
        // The cells as the Home has measured them: a widget of another app is told its real size.
        val grid = home.grid ?: CellGrid(cell.width.value, cell.height.value, WIDGET_ROOM.value, shape.cols, shape.rows)
        // The page that was in front when the measure of the Home is chosen, wherever it is afterwards.
        val turn = remember(home) { { page: Int -> home.turn = page } }
        val scenery = scenery()
        // A widget that shows what plays was put on the Home: if Android doesn't say that to myGlass yet, the user is asked at once.
        // The same for one that shows the events, which myGlass may not read yet. Only for what it brings: not again for a widget
        // that had it [before] it was changed, whose question was answered then.
        fun asks(spec: WidgetSpec, before: WidgetSpec? = null) {
            if (spec.brings(PartKind.Playing, before) && !Players.of(context).allowed) home.allowing = true
            else if (spec.brings(PartKind.Agenda, before) && !Agendas.of(context).allowed) home.dating = true
        }
        when (screen) {
            Screen.Welcome -> WelcomeScreen(settings, dark, Front(DpSize(maxWidth, maxHeight), home.page, live, home.stands.on(scenery), turn), parting, seen)
            // It may go a moment after it is asked, with the half of the day of the phone (LookScreen): not to another page
            // once the Home button has closed it. And it is closed by Back too, which doesn't pass by the Home while it
            // shows the other half: so it is set in motion without a finger.
            Screen.Look -> LookScreen(settings, dark, { home.half = it }, Front(DpSize(maxWidth, maxHeight), home.page, live, home.stands.on(scenery), turn), licenses = { if (home.over(settings) == Screen.Look) home.screen = Screen.Licenses }, measures = { if (home.over(settings) == Screen.Look) home.screen = Screen.Measures }) {
                home.stirs++
                home.screen = null
                app.store.welcomed()
            }
            Screen.Pages -> ShapeScreen(settings, Front(DpSize(maxWidth, maxHeight), home.page, live, home.stands.on(scenery), turn)) { home.screen = null }
            Screen.Licenses -> LicensesScreen { home.screen = Screen.Look }
            Screen.Measures -> MeasuresScreen(
                home.measured,
                alone = { covering.intValue <= 1 },
                record = {
                    home.measure()
                    app.store.welcomed()
                },
            ) { home.screen = Screen.Look }
            Screen.Gallery -> Gallery(
                live.value,
                cell.height / cell.width,
                home.stands.accented,
                add = { spec ->
                    val new = tile(spec)
                    app.byHand(home, new.id) { it.add(new) }
                    home.show = new.id
                    home.screen = null
                    asks(spec)
                },
                create = { home.screen = Screen.Editor(it, null) },
                grid = grid,
                guest = { offer, cells ->
                    context.activity()?.let { activity ->
                        app.guests.add(activity, offer, cells, home.grid ?: grid, null) { tile ->
                            // Refused or given up: the list stays, to choose again.
                            if (tile != null) {
                                home.show = tile
                                home.screen = null
                            }
                        }
                    }
                },
            ) { home.screen = null }
            is Screen.Editor -> Editor(
                screen.spec,
                live.value,
                installed.orEmpty(),
                cell,
                IntSize(shape.cols, shape.rows),
                home.stands.accented,
                save = { spec ->
                    val new = tile(spec)
                    app.byHand(home, screen.tile ?: new.id) { if (screen.tile != null) it.replace(screen.tile, spec) else it.add(new) }
                    home.show = screen.tile ?: new.id
                    home.screen = null
                    // As it was when the editor opened, if it was on the Home.
                    asks(spec, screen.spec.takeIf { screen.tile != null })
                },
            ) { home.screen = null }
        }
    }
}

/** A wallpaper made for the theme [id], from its own [wallpaper] or from the user's [photo]: what else it may be shown for. */
private class Made(val id: String, val wallpaper: String, val photo: String?, val backdrop: Backdrop) {
    fun fits(look: GlassTheme, photo: String?, width: Int, height: Int): Boolean =
        id == look.id && wallpaper == look.wallpaper && this.photo == photo && backdrop.width == width && backdrop.height == height

    companion object {
        /** The one on the screen, with its theme and the photo it was made from. */
        fun of(shown: Triple<Theme, Backdrop, String?>) = Made(shown.first.look.id, shown.first.look.wallpaper, shown.third, shown.second)
    }
}

/** Whether a page lies on a plane: all of them but the editor of a widget, which has it only under what is chosen there. */
private val Screen?.onPlane: Boolean get() = this != null && this !is Screen.Editor

private fun tile(spec: WidgetSpec) = Tile(id = UUID.randomUUID().toString(), widget = spec, w = spec.w, h = spec.h)

/** The Home as it is the first time: the time, the battery, the day, and some apps. */
private fun firstHome(app: MyGlass, language: String): HomeLayout {
    val everyday = app.apps.everyday()
    val rest = app.apps.first(everyday)
    var layout = HomeLayout(dock = everyday.map { it.key })
    for (spec in app.widgets.atFirst()) layout = layout.add(tile(spec.spoken(language)))
    for (one in rest) layout = layout.add(Tile(id = UUID.randomUUID().toString(), app = one.key))
    return layout
}
