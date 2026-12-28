package io.github.sirionero.myglass.home

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.provider.Settings
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.apps.DotPlace
import io.github.sirionero.myglass.apps.Gathered
import io.github.sirionero.myglass.apps.Gathering
import io.github.sirionero.myglass.apps.GatheringApp
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.apps.dot
import io.github.sirionero.myglass.apps.dotFrom
import io.github.sirionero.myglass.apps.dotKeysOf
import io.github.sirionero.myglass.apps.dotLook
import io.github.sirionero.myglass.apps.dotSaying
import io.github.sirionero.myglass.apps.gather
import io.github.sirionero.myglass.apps.isIconOf
import io.github.sirionero.myglass.apps.nameLetters
import io.github.sirionero.myglass.apps.said
import io.github.sirionero.myglass.apps.saysDots
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.glass.halved
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.search.Kinds
import io.github.sirionero.myglass.search.Often
import io.github.sirionero.myglass.search.keyboardAway
import io.github.sirionero.myglass.search.readListed
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Plates
import io.github.sirionero.myglass.ui.Keeps
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.LocalUnder
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.OnHome
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.Under
import io.github.sirionero.myglass.ui.rememberPush
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.ceil

/** Between two collections side by side, and from the name of one to the collection under it. */
private val ACROSS = 20.dp
private val DOWN = 16.dp

/** From a collection to its name. */
private val TO_NAME = 8.dp

/** Between the rows of the apps of the private space, as in the list of all of them. */
private val SPACE_ROWS = 20.dp

/**
 * How near to each other, and to the edge, the icons of a collection may be at the least, and how far at the most, of their
 * size. Out of that they are as large as a collection is wide over this, and a quarter of that is around them.
 */
private val LEAST_MARGIN = 12.dp
private const val MOST_MARGIN = 0.4f
private const val FIT = 2.75f

/** At the most, and then the others are in the collection open. */
private const val LARGE = 3
private const val SMALL = 4

/**
 * How a collection [side] wide lies: its icons are [icon] large, with [margin] around them and between them, and are drawn
 * as large as those of the list, [drawn]: those pictures are there already. The fourth place has four small icons in it.
 */
@Immutable
internal class ShelfFit(val side: Dp, val icon: Dp, val margin: Dp, val drawn: Dp) {
    /** How much larger an icon is here than it is drawn. */
    val scale: Float get() = icon / drawn

    /** The small icons in the fourth place, and how far they are from each other. */
    val small: Dp get() = (icon - icon / 8) / 2
    val apart: Dp get() = icon / 8

    /** Where the place [at], from 0 to 3, begins in the collection: two across, two down. */
    fun x(at: Int): Dp = margin + (icon + margin) * (at % 2)
    fun y(at: Int): Dp = margin + (icon + margin) * (at / 2)

    /**
     * Where the middle of the icons in the column [at] is, of all the collections side by side, from where the first one begins:
     * two to a collection, and the collections [ACROSS] apart. The apps of the private space under them are there too, each as
     * wide as from one icon to the next in a collection, [pitch].
     */
    fun middle(at: Int): Dp = (side + ACROSS) * (at / 2) + x(at % 2) + icon / 2
    val pitch: Dp get() = icon + margin

    /**
     * How large the icons of those apps are: as these, where these are smaller than in the list, and never larger than there. In
     * a place [pitch] wide, one as large as in the list would be cut to it, and drawn narrower than it is high.
     */
    val spaced: Dp get() = minOf(icon, drawn)
}

/** As large as the icons of the list, where that leaves a margin that is neither too small nor too large for them. */
internal fun fitOf(side: Dp, drawn: Dp): ShelfFit {
    val margin = (side - drawn * 2) / 3
    if (margin >= LEAST_MARGIN && margin <= drawn * MOST_MARGIN) return ShelfFit(side, drawn, margin, drawn)
    val icon = side / FIT
    return ShelfFit(side, icon, icon / 4, drawn)
}

/** What the collection is called. */
internal val Gathering.title: Int
    get() = when (this) {
        Gathering.MostUsed -> R.string.find_most
        Gathering.New -> R.string.collection_new
        Gathering.Talk -> R.string.collection_talk
        Gathering.Social -> R.string.collection_social
        Gathering.Pictures -> R.string.collection_pictures
        Gathering.Music -> R.string.collection_music
        Gathering.Maps -> R.string.collection_maps
        Gathering.Reading -> R.string.collection_reading
        Gathering.Work -> R.string.collection_work
        Gathering.Security -> R.string.collection_security
        Gathering.Health -> R.string.collection_health
        Gathering.Games -> R.string.collection_games
        Gathering.Tools -> R.string.collection_tools
        Gathering.Other -> R.string.collection_other
    }

/** The apps of a collection that are large on it, and those that are small in its fourth place. */
internal val Gathered<AppEntry>.large: List<AppEntry> get() = if (apps.size <= SMALL || gathering == Gathering.MostUsed) apps.take(SMALL) else apps.take(LARGE)
internal val Gathered<AppEntry>.small: List<AppEntry> get() = if (apps.size <= SMALL || gathering == Gathering.MostUsed) emptyList() else apps.subList(LARGE, minOf(apps.size, LARGE + SMALL))

/** What Android and F-Droid say of the apps, for the collections: read once for each list of them. */
private class Facts(val kinds: Kinds, val categories: Map<String, List<String>>, val settings: String?)

/** It takes a moment: Android is asked what each app answers to, and the list of F-Droid is read. */
private fun readFacts(context: Context, apps: List<AppEntry>): Facts {
    val packages = apps.mapTo(HashSet()) { it.component.packageName }
    // By the names that the categories have in English, whatever the phone speaks.
    val categories = try {
        context.assets.open("fdroid.tsv").bufferedReader().useLines { lines -> readListed(lines, italian = false, android = Int.MAX_VALUE) { it in packages } }
            .associate { listed -> listed.it.id to listed.it.kinds.map { it.names.first().words } }
    } catch (e: IOException) {
        emptyMap()
    }
    val settings = context.packageManager.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)?.activityInfo?.packageName
    return Facts(Kinds.read(context), categories, settings)
}

/**
 * The collections of these [apps], [now], for how much each was [opened]. Only what who has the phone installed is new, and not
 * myGlass, [itself]: it would be alone on a whole glass for whom has just installed it, who sees that it is there.
 */
private fun gathered(apps: List<AppEntry>, facts: Facts, opened: Map<String, Often>, now: Long, itself: String): List<Gathered<AppEntry>> = gather(
    apps.map { app ->
        val info = app.info
        val own = info != null && (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && !isIconOf(app.key, itself)
        GatheringApp(
            app,
            facts.kinds[app],
            facts.categories[app.component.packageName].orEmpty(),
            settings = app.component.packageName == facts.settings,
            installed = info?.firstInstallTime?.takeIf { own },
            opened = opened[app.key]?.now(now) ?: 0.0,
        )
    },
    now,
)

/**
 * The collections of these [apps]. They are put in order at first, and then again only when the list is [settled] out of
 * sight: never while somebody looks at them. Of another list of apps at once, or an app gone would still be there.
 */
@Composable
internal fun rememberCollections(apps: List<AppEntry>, settled: () -> Boolean): State<List<Gathered<AppEntry>>> {
    val context = LocalContext.current
    val shelves = remember { mutableStateOf(emptyList<Gathered<AppEntry>>()) }
    val calm by rememberUpdatedState(settled)
    LaunchedEffect(apps) {
        if (apps.isEmpty()) return@LaunchedEffect
        val facts = withContext(Dispatchers.IO) { readFacts(context, apps) }
        var first = true
        combine(snapshotFlow { calm() }, context.myGlass.apps.opened.now) { closed, opened -> closed to opened }.collect { (closed, opened) ->
            if (!closed && !first) return@collect
            first = false
            val now = System.currentTimeMillis()
            shelves.value = withContext(Dispatchers.Default) { gathered(apps, facts, opened, now, context.packageName) }
        }
    }
    return shelves
}

/**
 * The collections, two or more side by side as the Home has columns, and after them the private space, whose apps are in
 * [cols] columns as in the list: each as [app] shows one of them, with an icon as large as it is told. The collections go up
 * behind the [field], which ends so far down, as the apps of the list do; [opening] opens one.
 */
@Composable
internal fun Collections(
    shelves: List<Gathered<AppEntry>>,
    grid: LazyGridState,
    padding: PaddingValues,
    cols: Int,
    iconSize: Dp,
    hands: Hands,
    opening: Opening,
    field: () -> Int,
    modifier: Modifier,
    app: @Composable (AppEntry, Dp) -> Unit,
) {
    val space by LocalContext.current.myGlass.apps.privateSpace.collectAsState()
    val across = maxOf(2, cols / 2)
    LaunchedEffect(shelves) { opening.follow(shelves) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val way = LocalLayoutDirection.current
        val side = (maxWidth - padding.calculateStartPadding(way) - padding.calculateEndPadding(way) - ACROSS * (across - 1)) / across
        val fit = remember(side, iconSize) { fitOf(side, iconSize) }
        LazyVerticalGrid(
            GridCells.Fixed(across),
            modifier.fillMaxSize().scrollsAlone(grid),
            state = grid,
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(ACROSS),
            verticalArrangement = Arrangement.spacedBy(DOWN),
        ) {
            items(shelves, key = { it.gathering.name }) { Shelf(it, fit, hands, opening, field) }
            privateSpace(space, across * 2, SPACE_ROWS, past = 0.dp, shelves = fit) { app(it, fit.spaced) }
        }
    }
}

/**
 * One collection: a pane of glass as a large folder of the Home is, with the ink of the Home, and its name under it. Its
 * first apps are large on it, and the next ones small in its last place, which opens it, as the glass held does.
 */
@Composable
private fun Shelf(shelf: Gathered<AppEntry>, fit: ShelfFit, hands: Hands, opening: Opening, field: () -> Int) = OnHome {
    val name = stringResource(shelf.gathering.title)
    val spot = remember { Placed() }
    val small = shelf.small
    val opens = shelf.gathering != Gathering.MostUsed
    // All of it, also where the list cuts it: it opens from there.
    val open by rememberUpdatedState(newValue = { opening.open(shelf, spot.whole, fit) })
    // While it is open it is there, and not here: its name neither, which comes back with it.
    val away = Modifier.graphicsLayer { alpha = if (opening.hides(shelf.gathering)) 0f else 1f }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(fit.side)
                .onPlaced { spot.there = it }
                .then(away)
                .glass(Pane.Shelf)
                // The light draws the glass again, and not the icons on it.
                .graphicsLayer { }
                .then(if (opens) Modifier.pointerInput(shelf.gathering) { detectTapGestures(onLongPress = { open() }) } else Modifier),
        ) {
            CompositionLocalProvider(LocalUnder provides Under.Glass) {
                shelf.large.forEachIndexed { at, one -> key(one.key) { LargeApp(one, at, fit, hands, field) } }
                if (small.isNotEmpty()) Smalls(small, name, shelf.apps.size - LARGE, fit, open, shelf.apps.drop(LARGE))
            }
        }
        Spacer(Modifier.height(TO_NAME))
        ShelfName(name, shelf.apps.size, away)
    }
}

/** Its name, as the names of the Home are written: first of all that is said of it. It goes with the collection, by [modifier]. */
@Composable
private fun ShelfName(name: String, count: Int, modifier: Modifier) {
    val theme = LocalTheme.current
    val colour = theme.onWallpaper
    val style = with(LocalDensity.current) { Type.Label.copy(fontSize = nameLetters().toSp(), shadow = theme.halo(this, colour)) }
    val said = pluralStringResource(R.plurals.collection_said, count, name, count)
    Say(
        name,
        style,
        colour,
        modifier
            .fillMaxWidth()
            .padding(horizontal = 3.dp)
            .semantics {
                heading()
                contentDescription = said
            },
        lines = 1,
        align = TextAlign.Center,
    )
}

/** A large app, at its place [at] on the collection. It is touched and held as one of the list. */
@Composable
private fun LargeApp(app: AppEntry, at: Int, fit: ShelfFit, hands: Hands, field: () -> Int) {
    val quiet = keyboardAway()
    val spot = remember { Placed() }
    val push = rememberPush(Motion.ICON_GIVES)
    val dots = dotSaying(listOf(app))
    Box(
        Modifier
            .offset(fit.x(at), fit.y(at))
            .size(fit.icon)
            .onPlaced { spot.there = it }
            .semantics(mergeDescendants = true) {
                contentDescription = dots.said(app.said)
                role = Role.Button
                onClick { hands.launch(app, spot.bounds); true }
                onLongClick { quiet(); hands.ask(app, spot.bounds, field(), picture = spot.whole, glass = true); true }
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
                        quiet()
                        // Lifted from where it is, as large as it is and flat as on the glass: all of it, also where the list cuts it.
                        hands.ask(app, spot.bounds, field(), picture = spot.whole, glass = true)
                    },
                    onTap = {
                        quiet()
                        hands.launch(app, spot.bounds)
                    },
                )
            }
            .graphicsLayer {
                val now = push.scale * fit.scale
                scaleX = now
                scaleY = now
            },
        Alignment.Center,
    ) { AppIcon(app, fit.drawn, Modifier.requiredSize(fit.drawn), dot = DotPlace.SmallOnHome) }
}

/**
 * The small icons in the last place, as one picture: a touch there opens the collection, anywhere in the place and halfway
 * into the margin around it. Who has the screen read is told how many more apps there are. The place has the dot of [all] the
 * apps that are in it, also those that are not seen there.
 */
@Composable
private fun Smalls(apps: List<AppEntry>, name: String, more: Int, fit: ShelfFit, open: () -> Unit, all: List<AppEntry>) {
    val push = rememberPush(Motion.ICON_GIVES)
    val opens by rememberUpdatedState(open)
    val said = pluralStringResource(R.plurals.collection_more, more, name, more)
    val dots = dotSaying(all)
    val dotted = dotLook(DotPlace.SmallOnHome)
    val keys = if (dotted == null) emptyList() else dotKeysOf(all).filterNotNull()
    val shape = Shaped.shape(LocalContext.current, LocalTheme.current.look.icons)
    val art = rememberSmalls(apps, fit)
    val half = fit.margin / 2
    Box(
        Modifier
            .offset(fit.x(LARGE) - half, fit.y(LARGE) - half)
            .size(fit.icon + fit.margin)
            .semantics {
                contentDescription = dots.said(said)
                role = Role.Button
                onClick { opens(); true }
            }
            .saysDots(dots)
            .pointerInput(Unit) {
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
                    onTap = { opens() },
                )
            }
            .graphicsLayer {
                scaleX = push.scale
                scaleY = push.scale
            }
            .padding(half),
    ) {
        Canvas(Modifier.fillMaxSize().dot(dotted, keys, shape.dotFrom())) {
            art.value?.let { drawImage(it, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium) }
        }
    }
}

/** The picture of the small icons of these [apps], made away from the main thread; until it is ready, none. */
@Composable
private fun rememberSmalls(apps: List<AppEntry>, fit: ShelfFit): State<ImageBitmap?> {
    val context = LocalContext.current
    val theme = LocalTheme.current
    val density = LocalDensity.current
    val shape = Shaped.shape(context, theme.look.icons)
    val wanted = with(density) { SmallsArt.Wanted(apps, theme.look, theme.iconPlates, shape, fit.icon.roundToPx(), fit.drawn.roundToPx()) }
    val art = remember(wanted) { mutableStateOf(SmallsArt.now(wanted)) }
    LaunchedEffect(wanted) { if (art.value == null && wanted.side > 0 && wanted.drawn > 0) art.value = SmallsArt.make(context, wanted, theme) }
    return art
}

/** As [spareMinis] does for the folders: off the screen, the pictures of small icons that the Home as it is would not draw go. */
internal fun spareShelves(looks: Set<IconLook>, sides: Set<Int>) = SmallsArt.spare(looks, sides)

/**
 * Whether a picture of small icons of this [look], made from icons [drawn] pixels large, is of no use to a Home whose icons
 * are of these [looks] and as large as these [sides]: before there was a Home, the sides say nothing.
 */
internal fun spared(look: IconLook, drawn: Int, looks: Set<IconLook>, sides: Set<Int>): Boolean = look !in looks || sides.isNotEmpty() && drawn !in sides

/** The pictures of the small icons of the collections: the last ones are kept, for a list that is opened again. */
private object SmallsArt {
    /** Of these [apps], [side] pixels large, from their icons as large as those of the list, [drawn]. */
    data class Wanted(val apps: List<AppEntry>, val look: GlassTheme, val plates: Plates, val shape: IconShape, val side: Int, val drawn: Int)

    private val made = LruCache<Wanted, ImageBitmap>(16)

    fun now(wanted: Wanted): ImageBitmap? = made.get(wanted)

    fun spare(looks: Set<IconLook>, sides: Set<Int>) {
        made.snapshot().keys.filter { spared(it.look.icons, it.drawn, looks, sides) }.forEach { made.remove(it) }
    }

    suspend fun make(context: Context, wanted: Wanted, theme: Theme): ImageBitmap {
        val look = wanted.look.icons
        // The same pictures that the list has, and the collection open.
        val icons = wanted.apps.map { Shaped.icon(context, it, look, wanted.plates, wanted.drawn, wanted.shape) }
        val inks = if (look == IconLook.Glass) wanted.apps.map { theme.icons.iconInk(it.key).toArgb() } else null
        // The drawings were made for the glass of the theme: on a veil they lie on its colour, as in a folder.
        val plate = if (inks != null && theme.icons !== theme) theme.tile.toArgb() else null
        return withContext(Dispatchers.Default) {
            val side = wanted.side
            val out = createBitmap(side, side)
            val canvas = Canvas(out)
            val apart = side / 8f
            val small = (side - apart) / 2f
            val points = wanted.shape.points(small)
            val outline = Path()
            outline.moveTo(points[0], points[1])
            for (i in 2 until points.size step 2) outline.lineTo(points[i], points[i + 1])
            outline.close()
            val tile = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = plate ?: 0 }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            icons.forEachIndexed { index, icon ->
                if (inks != null) paint.colorFilter = PorterDuffColorFilter(inks[index], PorterDuff.Mode.SRC_IN)
                canvas.withTranslation(index % 2 * (small + apart), index / 2 * (small + apart)) {
                    if (plate != null) drawPath(outline, tile)
                    drawBitmap(halved(icon, ceil(small).toInt()), null, RectF(0f, 0f, small, small), paint)
                }
            }
            // It goes to the graphics memory now, and not in the frame that shows it.
            out.prepareToDraw()
            out.held(Keeps.Icons).asImageBitmap()
        }.also { made.put(wanted, it) }
    }
}

/** Where the icons of a collection are in the window, when it lies [at] there: those of its [apps] that it shows, in their order. */
internal fun ShelfFit.places(at: Rect, apps: List<AppEntry>, gathering: Gathering, density: Density): List<Rect> = with(density) {
    val shelf = Gathered(gathering, apps)
    val large = shelf.large.size
    val icon = this@places.icon.toPx()
    val small = this@places.small.toPx()
    val apart = this@places.apart.toPx()
    val scale = at.width / side.toPx()
    apps.indices.map { index ->
        val rect = when {
            index < large -> Rect(Offset(x(index).toPx(), y(index).toPx()), Size(icon, icon))
            index < large + SMALL -> {
                val inner = index - large
                Rect(Offset(x(LARGE).toPx() + inner % 2 * (small + apart), y(LARGE).toPx() + inner / 2 * (small + apart)), Size(small, small))
            }
            // The others come from the middle of the small ones, from nothing.
            else -> Rect(Offset(x(LARGE).toPx() + icon / 2, y(LARGE).toPx() + icon / 2), Size.Zero)
        }
        Rect(at.left + rect.left * scale, at.top + rect.top * scale, at.left + rect.right * scale, at.top + rect.bottom * scale)
    }
}
