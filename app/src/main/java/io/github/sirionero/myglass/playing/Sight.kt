package io.github.sirionero.myglass.playing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect
import android.os.Process
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.ui.Keeps
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Push
import io.github.sirionero.myglass.widget.WIDGET_ICON
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * What is in the place of the cover, and its picture. For an icon also the [key] of its app, which says in which ink it is where the
 * theme gives it one; and for a note whether it is [alone], with no key beside it.
 */
@Immutable
internal data class Face(val art: Art, val picture: ImageBitmap? = null, val key: String? = null, val alone: Boolean = false) {
    /** What a cover is drawn with, for as long as it is there. */
    val filled: Filled? by lazy(LazyThreadSafetyMode.NONE) { picture?.let(::Filled) }
}

/** What is written, and what there is beside it: that says where it lies. What is under the title may have to be [whole] ([PlayingLayout.write]). */
@Immutable
internal data class Words(val label: String?, val title: String, val under: String?, val art: Art, val which: Keys, val whole: Boolean = false) {
    /** Whether [next] looks the same in this [layout]: only in a wide one a song has its words elsewhere without a cover. */
    fun same(next: Words, layout: PlayingLayout) = next.copy(which = which) == this && layout.across(next.which) == layout.across(which)
}

/** The keys, which of them have an answer, and whether the one in the middle stops what plays. */
@Immutable
internal data class Lit(val which: Keys, val lit: Set<Key>, val plays: Boolean) {
    /** Whether [next] looks the same in this [layout]: only in a tall one a song has its key elsewhere without a cover. */
    fun same(next: Lit, layout: PlayingLayout) = next.copy(which = which) == this && layout.keys(next.which) == layout.keys(which)
}

/** Something that takes the place of something else, [come] so far from 0 to 1: as it comes, what there was [before] goes. */
@Immutable
internal class Turn<out T : Any>(val before: T?, val now: T?, val come: Float)

/** What there is, of one kind, in a widget: another one takes its place before the eyes. */
@Stable
internal class Turning<T : Any> {
    /** Read where it is drawn, and nowhere else: it changes at every frame while one takes the place of another. */
    var turn by mutableStateOf(Turn<T>(null, null, 1f))
        private set

    /** The same is the same: nothing moves. */
    suspend fun to(next: T) {
        val before = turn.now
        if (next == before) return
        turn = Turn(before, next, 0f)
        try {
            animate(0f, 1f, animationSpec = tween(Motion.STAND)) { come, _ -> turn = Turn(before, next, come) }
        } finally {
            // What was there is let go, a cover too.
            turn = Turn(null, next, 1f)
        }
    }

    fun set(to: T) {
        turn = Turn(null, to, 1f)
    }
}

/** All that is drawn of it at one moment. */
@Immutable
internal class Frame(val face: Turn<Face>, val words: Turn<Words>, val keys: Turn<Lit>)

/**
 * What one widget shows of what plays, and the keys that a finger pushes on it. It is read where it is drawn, where it is touched
 * and where it is read out: another song composes nothing but what brings it here ([Follow]).
 */
@Stable
class Sight internal constructor(scope: CoroutineScope) {
    internal val face = Turning<Face>()
    internal val words = Turning<Words>()
    internal val keys = Turning<Lit>()

    /** What plays, and the app that it is about, if it has an icon here. */
    internal var playing by mutableStateOf<Playing?>(null)
        private set
    internal var app by mutableStateOf<AppEntry?>(null)
        private set

    private val pushes = Key.entries.associateWith { Push(scope, Motion.ICON_GIVES) }

    /** What gives way under a finger on this key. */
    fun push(key: Key): Push = pushes.getValue(key)

    internal fun frame() = Frame(face.turn, words.turn, keys.turn)

    internal fun hears(playing: Playing, app: AppEntry?) {
        this.playing = playing
        this.app = app
    }
}

/** What a widget shows of what plays, on the Home: it follows that as long as it is there and in view ([Follow]). */
@Composable
fun rememberSight(): Sight {
    val scope = rememberCoroutineScope()
    return remember { Sight(scope) }
}

/** The app of this package that the Home has an icon of. What is in the private space says nothing here, open or closed. */
private fun List<AppEntry>.of(name: String?): AppEntry? =
    if (name == null) null else firstOrNull { it.component.packageName == name && it.user == Process.myUserHandle() && !it.secret && it.pin == null }

/**
 * Brings to this what plays, for as long as the screen is in view. It is here that another song composes something, and nothing
 * of what it is drawn on.
 *
 * @param side how many pixels a cover has on a side where this is drawn
 */
@Composable
internal fun Sight.Follow(side: (Density) -> Int) {
    val context = LocalContext.current
    val players = remember(context) { Players.of(context) }
    val playing by players.now.collectAsStateWithLifecycle()
    val installed by context.myGlass.apps.all.collectAsState()
    val density = LocalDensity.current
    val large by rememberUpdatedState(side)
    LaunchedEffect(this, players, density) { snapshotFlow { large(density) }.collect { if (it > 0) players.shows(this@Follow, it) } }
    DisposableEffect(this, players) { onDispose { players.leaves(this@Follow) } }
    val late = remember(this) { playing == null || installed == null }
    // Nothing is said until both are known: a name that comes a moment later would be another change under the eyes.
    val said = playing ?: return
    val apps = installed ?: return
    val app = remember(said, apps) {
        apps.of(
            when (said) {
                Playing.Refused -> null
                is Playing.Silence -> said.last
                is Playing.Song -> said.app
            },
        )
    }
    val known = if (said is Playing.Silence && app == null) Playing.Silence(null) else said
    val nothing = stringResource(R.string.playing_nothing)
    val title = stringResource(R.string.playing)
    val refused = stringResource(R.string.playing_refused)
    val cover = (known as? Playing.Song)?.cover?.picture
    val icon = icon(app.takeIf { cover == null })
    val seen = when {
        cover != null -> Face(Art.Cover, cover)
        app == null -> Face(Art.Note, alone = known.which == Keys.None)
        // Until it is drawn there is what there was.
        icon == null -> null
        else -> Face(Art.Icon, icon, app.key)
    }
    val art = if (app == null) Art.Note else Art.Icon
    val written = when (known) {
        // What to do: cut, it would lose that.
        Playing.Refused -> Words(null, title, refused, art, known.which, whole = true)
        is Playing.Silence -> Words(null, nothing, app?.label, art, known.which)
        // Where only who plays it is known, that is all there is to say.
        is Playing.Song -> Words(app?.label, known.title ?: known.artist.orEmpty(), known.artist.takeIf { known.title != null }, art, known.which)
    }
    val lit = Lit(known.which, known.lit, known is Playing.Song && known.plays)
    // What is known when this is made is there in its first picture. What isn't comes before the eyes, as a change does.
    remember(this) {
        if (!late) {
            hears(known, app)
            words.set(written)
            keys.set(lit)
            seen?.let(face::set)
        }
    }
    LaunchedEffect(known, app) { hears(known, app) }
    LaunchedEffect(seen) { if (seen != null) face.to(seen) }
    LaunchedEffect(written) { words.to(written) }
    LaunchedEffect(lit) { keys.to(lit) }
}

/** The icon of [app] as the theme draws it, or null until it is. It is asked for as large as in any widget: that one is kept. */
@Composable
private fun icon(app: AppEntry?): ImageBitmap? {
    val context = LocalContext.current
    val look = LocalTheme.current.own.look.icons
    val plates = LocalTheme.current.iconPlates
    val shape = Shaped.shape(context, look)
    val side = with(LocalDensity.current) { WIDGET_ICON.roundToPx() }
    var icon by remember(app, look, shape, side) { mutableStateOf(app?.let { Shaped.now(context, it, look, plates, side, shape)?.asImageBitmap() }) }
    LaunchedEffect(app, look, plates, shape, side) {
        val drawn = Shaped.icon(context, app ?: return@LaunchedEffect, look, plates, side, shape)
        if (icon?.asAndroidBitmap() !== drawn) icon = drawn.asImageBitmap()
    }
    return icon
}

/** A song that nobody has ever played, for the page of the widgets and for the editor: they show the widget, and not what plays. */
@Composable
internal fun rememberSample(): Sight {
    val context = LocalContext.current
    val sight = rememberSight()
    val words = Words(stringResource(R.string.playing_sample_app), stringResource(R.string.playing_sample_title), stringResource(R.string.playing_sample_artist), Art.Cover, Keys.All)
    remember(sight, words) {
        sight.words.set(words)
        sight.keys.set(Lit(Keys.All, Key.entries.toSet(), plays = true))
    }
    LaunchedEffect(sight) {
        val cover = withContext(Dispatchers.IO) { runCatching { sampleCover(context, SAMPLE) }.getOrNull() } ?: return@LaunchedEffect
        sight.face.to(Face(Art.Cover, cover.held(Keeps.Photos).asImageBitmap()))
    }
    return sight
}

/** Its cover: a piece of one of the wallpapers of myGlass, so many pixels wide. */
private fun sampleCover(context: Context, side: Int): Bitmap? = context.assets.open("wallpapers/velvet.webp").use { from ->
    val all = checkNotNull(BitmapRegionDecoder.newInstance(from))
    try {
        // Of 1440 by 3120, whatever it is by now.
        val times = all.width / 1440f
        val piece = Rect((180 * times).toInt(), (40 * times).toInt(), (1440 * times).toInt(), (1300 * times).toInt())
        val read = all.decodeRegion(piece, BitmapFactory.Options().apply { inSampleSize = maxOf(1, Integer.highestOneBit(piece.width() / side)) })
        Bitmap.createScaledBitmap(read, side, side, true)
    } finally {
        all.recycle()
    }
}

/**
 * Debug builds only: that song, or no song, as if the app of this package played it ([Players.invents]). Of one that waits, that
 * has no cover or that has no other keys the [state] says so.
 */
internal fun invented(context: Context, state: String, app: String, title: String?, artist: String?): Playing = when (state) {
    "refused" -> Playing.Refused
    "silent" -> Playing.Silence(null)
    "nothing" -> Playing.Silence(app)
    else -> Playing.Song(
        app,
        title ?: context.getString(R.string.playing_sample_title),
        artist ?: context.getString(R.string.playing_sample_artist),
        plays = state != "waits",
        if (state == "radio") setOf(Key.Play) else Key.entries.toSet(),
        if (state == "bare") null else sampleCover(context, COVER_MOST)?.let { Cover(it.held(Keeps.Photos).asImageBitmap()) },
    )
}

private const val SAMPLE = 256

/** What is said of a widget that shows what plays to who doesn't see it, and what they can do there. Asked when somebody wants to know. */
internal class Told(val said: () -> String, val does: () -> List<CustomAccessibilityAction>)

/** @param press asks for a key, and [open] for the app that plays */
@Composable
internal fun Sight.told(press: (Key) -> Unit, open: () -> Unit): Told {
    val context = LocalContext.current
    return remember(this, context) {
        Told(
            said = {
                when (val now = playing) {
                    null -> context.getString(R.string.playing)
                    Playing.Refused -> "${context.getString(R.string.playing)}. ${context.getString(R.string.playing_refused)}"
                    is Playing.Silence -> listOfNotNull(context.getString(R.string.playing_nothing), app?.label).joinToString()
                    is Playing.Song -> context.getString(if (now.plays) R.string.playing_said else R.string.playing_said_paused, listOfNotNull(now.title, now.artist).joinToString())
                }
            },
            does = {
                val now = playing
                fun key(key: Key, name: Int) = if (now != null && key in now.lit) CustomAccessibilityAction(context.getString(name)) { press(key); true } else null
                listOfNotNull(
                    key(Key.Play, if (now is Playing.Song && now.plays) R.string.playing_pause else R.string.playing_play),
                    key(Key.After, R.string.playing_after),
                    key(Key.Before, R.string.playing_before),
                    app?.let { CustomAccessibilityAction(context.getString(R.string.open_app, it.label)) { open(); true } },
                )
            },
        )
    }
}
