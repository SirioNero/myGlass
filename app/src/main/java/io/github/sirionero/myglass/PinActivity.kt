package io.github.sirionero.myglass

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.Glazier
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.makeBackdrop
import io.github.sirionero.myglass.guest.CellGrid
import io.github.sirionero.myglass.guest.Cells
import io.github.sirionero.myglass.guest.Offer
import io.github.sirionero.myglass.guest.Preview
import io.github.sirionero.myglass.guest.isGuestAnswer
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.activity
import io.github.sirionero.myglass.home.roughly
import io.github.sirionero.myglass.ui.Card
import io.github.sirionero.myglass.ui.GroupTitle
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.Type
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What an app asks to have on the Home: a shortcut, as a site or a contact, or one of its widgets. Android brings the
 * question to the default Home, and the Home shows it over the app that asked: a panel of the glass of the theme comes
 * up from the bottom. Whatever the answer the user stays in that app; with a yes it is on the Home, on the page that
 * was in view or the first after it with room, and the Home shows where when they are back.
 */
class PinActivity : ComponentActivity() {
    /** Android asks the user about a widget, or the widget itself does: this waits behind them, and is not closed. */
    private var waiting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Over an app that is darkened, whatever it is and whatever the phone is set to: the bars have light signs.
        val clear = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(clear, clear)
        super.onCreate(savedInstanceState)
        // The panel comes up and goes down by itself: the window has nothing to move.
        if (Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        }
        val request = runCatching { getSystemService(LauncherApps::class.java).getPinItemRequest(intent) }.getOrNull()
        // A question is answered once: one that was answered, or that is nobody's, has nothing to show.
        if (request == null || !runCatching { request.isValid }.getOrDefault(false)) return leave()
        setContent { Asked(request, wait = { waiting = it }, done = ::leave) }
    }

    private fun leave() {
        finish()
        if (Build.VERSION.SDK_INT < 34) {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    override fun onStop() {
        super.onStop()
        // What was added is saved at once, as when a Home leaves the screen: myGlass may be stopped any time after this.
        Thread { myGlass.store.flush() }.start()
        // The user went elsewhere: the question doesn't come back later, out of nowhere.
        if (!waiting && !isChangingConfigurations) finish()
    }

    /** Android's answer about a widget of another app, or the widget's own once it is set up. */
    @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (isGuestAnswer(requestCode)) myGlass.guests.answered(this, requestCode, resultCode) else super.onActivityResult(requestCode, resultCode, data)
    }
}

/** What is asked for, once it was read. */
private sealed interface Wanted {
    class Shortcut(val icon: AppEntry) : Wanted
    class Widget(val offer: Offer, val cells: Cells, val grid: CellGrid, val like: RemoteViews?) : Wanted
}

private suspend fun MyGlass.read(request: LauncherApps.PinItemRequest, width: Float, height: Float): Wanted? = try {
    when (request.requestType) {
        LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT -> request.shortcutInfo?.let { apps.pins.drafts(listOf(it)).firstOrNull() }?.let(Wanted::Shortcut)
        LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET -> request.getAppWidgetProviderInfo(this)?.let { guests.offer(it) }?.let { offer ->
            // A Home that has not been measured since myGlass started, when Android started it only to ask: about the
            // cells that its measure has on this screen, to say how many a widget takes.
            val grid = apps.pins.seat.grid() ?: store.settings.value.home.shape.roughly(width, height)
            // What this very one will look like, if the app says so: a conversation, where its widget is one for each.
            val like = runCatching { request.extras?.getParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, RemoteViews::class.java) }.getOrNull()
            Wanted.Widget(offer, guests.wants(offer.info).first(grid), grid, like)
        }
        else -> null
    }
} catch (gone: CancellationException) {
    throw gone
} catch (e: Exception) {
    // Of what was asked for nothing is said: its name may be that of a person.
    Log.w("myGlass", "What an app asked to have on the Home could not be read: ${e.javaClass.simpleName}")
    null
}

@Composable
private fun Asked(request: LauncherApps.PinItemRequest, wait: (Boolean) -> Unit, done: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val context = LocalContext.current
    val app = context.myGlass
    // Android may have started myGlass only to ask this: then no Home has made the glass ready yet.
    Glazier.warm(context)
    val scope = rememberCoroutineScope()
    val settings by app.store.settings.collectAsState()
    val dark = isSystemInDarkTheme()
    val look = remember(settings.copy(home = HomeLayout()), dark) { settings.current(app.themes(settings), dark) }
    val density = LocalDensity.current
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val photo = settings.photos[look.id]
    // The glass of the theme as the Home has it, with the wallpaper of the Home in it: what is behind this window, the
    // app that asked, no app is given to read.
    val glass by produceState<Pair<Theme, Backdrop>?>(null, look, photo, width, height) {
        val backdrop = withContext(Dispatchers.Default) { makeBackdrop(app.wallpaper(look, app.store.settings.value), width, height, with(density) { 15.dp.toPx() }) }
        value = Theme(settings.readable(look, backdrop.lights), if (photo != null) backdrop.light else null) to backdrop
    }
    var read by remember { mutableStateOf(false) }
    val wanted by produceState<Wanted?>(null, request) {
        value = with(density) { app.read(request, width.toDp().value, height.toDp().value) }
        read = true
    }
    // What was read is let go whatever way this leaves the screen: an answer, the Home button, another app that asks in
    // its place. Not when the panel has gone down, which only an answer makes it do.
    DisposableEffect(Unit) {
        onDispose { (wanted as? Wanted.Shortcut)?.let { app.apps.pins.done(listOf(it.icon)) } }
    }
    val up = remember { Animatable(0f) }
    // The user has answered: a second touch, while the panel goes down, answers nothing.
    var answered by remember { mutableStateOf(false) }
    // The panel has been there long enough for a yes to be one: see [SEEN].
    var seen by remember { mutableStateOf(false) }
    // Android's own question about a widget is over this one, or the widget's: this is not seen under them, nor after.
    var behind by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (answered) behind = true }

    fun down() {
        scope.launch {
            up.animateTo(0f, tween(Motion.OVER))
            done()
        }
    }

    fun leave() {
        if (answered) return
        answered = true
        down()
    }

    fun add(what: Wanted) {
        if (answered || !seen) return
        answered = true
        when (what) {
            is Wanted.Shortcut -> scope.launch {
                if (!app.apps.pins.accept(request, what.icon)) Toast.makeText(context, R.string.pin_gone, Toast.LENGTH_LONG).show()
                down()
            }
            is Wanted.Widget -> {
                val activity = context.activity() ?: return down()
                wait(true)
                app.guests.add(activity, what.offer, what.cells, what.grid, null, from = app.apps.pins.seat.page(), asks = false) { tile ->
                    wait(false)
                    val id = tile?.let { app.store.settings.value.home.tile(it)?.guest?.id }
                    if (tile != null && id != null) {
                        // The app hears that it is there, and which one it is. The widget stays also where it doesn't.
                        runCatching { request.accept(Bundle().apply { putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, id) }) }
                        app.apps.pins.arrive(tile)
                    }
                    // Android asked nothing, and the panel is still there to go down.
                    if (behind) done() else down()
                }
            }
        }
    }

    LaunchedEffect(read) {
        if (read && wanted == null) {
            Toast.makeText(context, R.string.pin_gone, Toast.LENGTH_LONG).show()
            done()
        }
    }
    val (theme, backdrop) = glass ?: return@BoxWithConstraints
    // As large as the screen, and nobody else's: it goes with the panel. The shaders, which are those of the Home too, would
    // look through it until a Home draws again.
    DisposableEffect(backdrop) { onDispose { backdrop.free() } }
    val what = wanted ?: return@BoxWithConstraints
    LaunchedEffect(Unit) { up.animateTo(1f, Motion.Settle) }
    LaunchedEffect(Unit) {
        // From the frame that first draws it, not from when it was read.
        withFrameNanos { }
        delay(SEEN)
        seen = true
    }
    BackHandler { leave() }
    CompositionLocalProvider(LocalTheme provides theme, LocalBackdrop provides backdrop) {
        val title = stringResource(R.string.add_home)
        Box(
            Modifier
                .fillMaxSize()
                // Each thing on it paler, as the screens of the Home come and go, and not first a picture as large as the screen.
                .graphicsLayer {
                    alpha = if (behind) 0f else up.value.coerceIn(0f, 1f)
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                .background(Color.Black.copy(alpha = if (theme.look.dark) 0.44f else 0.3f))
                .pointerInput(Unit) { detectTapGestures { leave() } }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
        ) {
            Card(
                Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = WIDE)
                    // From under the edge of the screen, with all of itself.
                    .graphicsLayer { translationY = (1f - up.value) * (size.height + 80.dp.toPx()) }
                    .semantics {
                        paneTitle = title
                        // The way out for who can't touch outside it: a screen reader has a gesture for this.
                        dismiss {
                            leave()
                            true
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures { } },
                Pane.Card.copy(radius = 28.dp, tint = theme.floating, cover = maxOf(theme.look.glass.cover, SHEET)),
            ) {
                GroupTitle(title)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (what) {
                        is Wanted.Shortcut -> {
                            AppIcon(what.icon, ICON)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Say(what.icon.pin?.name ?: what.icon.label, lines = 2)
                                Say(stringResource(R.string.pin_from, what.icon.pin?.from.orEmpty()), Type.Small, theme.soft)
                            }
                        }
                        is Wanted.Widget -> {
                            Preview(what.offer, what.cells, what.grid, what.like, alone = true)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Say(what.offer.label, lines = 2)
                                Say(stringResource(R.string.pin_from, what.offer.app), Type.Small, theme.soft)
                                Say(stringResource(R.string.pin_widget, what.cells.w, what.cells.h), Type.Small, theme.soft)
                            }
                        }
                    }
                }
                Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(stringResource(R.string.cancel), onClick = ::leave)
                    PillButton(stringResource(R.string.add), main = true) { add(what) }
                }
            }
        }
    }
}

/** An icon as it is on the Home. */
private val ICON = 60.dp

/**
 * The panel is never wider than this. The window follows the app that asked: over one that lies on its side, or on a
 * wide screen, a panel from edge to edge would be a band, with its buttons far from what they are about.
 */
private val WIDE = 420.dp

/**
 * For so many milliseconds from when the panel is first drawn, "Aggiungi" answers nothing. An app chooses the moment it
 * asks: it can be the one in which a finger is coming down, on something of that app, where the button is about to be.
 * A no is answered at once: it changes nothing.
 */
private const val SEEN = 500L

/**
 * How much of what is behind it the glass of the panel covers, at least. What the glass lets through is the wallpaper
 * of the Home, and over another app that is not what is there: where a wallpaper has a strong colour, a card as those
 * of the other pages showed it as a stain, pink on the white of one theme and purple on the dark of another.
 */
private const val SHEET = 0.97f
