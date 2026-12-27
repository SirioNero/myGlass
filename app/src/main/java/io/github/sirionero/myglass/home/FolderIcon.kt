package io.github.sirionero.myglass.home

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.util.LruCache
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.DotKey
import io.github.sirionero.myglass.apps.DotPlace
import io.github.sirionero.myglass.apps.DotSpot
import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.apps.dot
import io.github.sirionero.myglass.apps.dotFrom
import io.github.sirionero.myglass.apps.dotKeysOf
import io.github.sirionero.myglass.apps.dotLook
import io.github.sirionero.myglass.apps.dots
import io.github.sirionero.myglass.apps.folderDotFrom
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.LocalLight
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.PanePainter
import io.github.sirionero.myglass.glass.drawTile
import io.github.sirionero.myglass.glass.drawTileEdge
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.glass.halved
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.ui.Keeps
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.Push
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.springTo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil

/** A folder as it is seen: the Home works it out once for each change of it, and a tile is given the words ready. */
@Immutable
data class FolderLook(
    val name: String,
    /** What it is called when the user has given it no name. */
    val proposed: String,
    /** What a screen reader says of it. */
    val said: String,
    /** Those of its apps that are on the phone now. */
    val apps: List<AppEntry>,
    /** Of a large one, how a screen reader says that each of those with a place of their own opens. */
    val opens: List<String> = emptyList(),
)

/** The folders of [home] by their ids. One with none of its apps here isn't seen, as an app: they may be in a profile that is locked, and come back. */
fun looksOf(home: HomeLayout, here: Map<String, AppEntry>, words: Resources): Map<String, FolderLook> = buildMap {
    for (tile in home.docked + home.tiles) {
        val folder = tile.folder ?: continue
        val apps = folder.apps.mapNotNull(here::get)
        if (apps.isEmpty()) continue
        val proposed = words.getString(wordFor(folder.kind))
        val name = folder.name ?: proposed
        val plain = folder.name == null && folder.kind == null
        val said = if (plain) words.getQuantityString(R.plurals.folder_plain, apps.size, apps.size) else words.getQuantityString(R.plurals.folder_said, apps.size, name, apps.size)
        val opens = if (tile.large) apps.take(Minis.alone(apps.size)).map { words.getString(R.string.open_app, it.said) } else emptyList()
        put(tile.id, FolderLook(name, proposed, said, apps, opens))
    }
}

@StringRes
private fun wordFor(kind: FolderKind?): Int = when (kind) {
    null -> R.string.folder
    FolderKind.Games -> R.string.folder_games
    FolderKind.Music -> R.string.folder_music
    FolderKind.Video -> R.string.folder_video
    FolderKind.Photos -> R.string.folder_photos
    FolderKind.News -> R.string.folder_news
    FolderKind.Maps -> R.string.folder_maps
    FolderKind.Messages -> R.string.folder_messages
    FolderKind.Social -> R.string.folder_social
    FolderKind.People -> R.string.folder_people
    FolderKind.Internet -> R.string.folder_internet
    FolderKind.Tools -> R.string.folder_tools
    FolderKind.Work -> R.string.folder_work
}

/** How the small icons lie on the slab of a folder as large as an icon, with the icons in this [shape]. */
private fun minisOn(shape: IconShape) = Minis.on(round = (shape.onGlass.radius ?: 0.5f) > 0.4f)

/** The slab of a folder is glass as that of an icon of glass is, also in the themes where the icons are pictures. */
private fun slabPane(size: Dp, shape: IconShape): Pane = Pane.Icon.copy(radius = size * (shape.onGlass.radius ?: 0.5f))

/**
 * What the slab of a folder in the dock is made of, where a pane would lie on a pane: a hint of the ink, flat, as under an
 * icon that has glass elsewhere.
 */
internal val Theme.folderTile: Color get() = home.hint

/**
 * That tile, with the thread of light that the icons beside it have on their edge where they are pictures: without it a folder
 * would seem switched off among them, in a dark dock. Those of glass have none on that pane, and neither has the folder then.
 * There is as much of both as is [seen].
 */
internal fun DrawScope.drawFolderTile(theme: Theme, at: Offset, size: Size, radius: Float, seen: Float = 1f) {
    val corner = theme.look.glass.corner
    drawTile(theme.folderTile.run { copy(alpha = alpha * seen) }, at, size, radius, corner)
    if (theme.look.icons == IconLook.Glass) return
    val stops = IconArt.LIGHT.map { (part, white) -> part to Color.White.copy(alpha = white / 255f) }.toTypedArray()
    drawTileEdge(Brush.linearGradient(*stops, start = at, end = at + Offset(size.width * 0.75f, size.height)), at, size, radius, corner, 0.7.dp.toPx(), seen)
}

/** How large the picture of an app or of a folder is in the cells of its [tile], of this [size]: as [picture] says it, in dp. */
internal fun faceOf(tile: Tile, size: DpSize, icon: Dp, names: Boolean): DpSize = when {
    !tile.large -> DpSize(icon, icon)
    names -> DpSize(size.width - WIDGET_ROOM * 2, size.height - size.height / tile.h + icon)
    else -> DpSize(size.width - WIDGET_ROOM * 2, size.height - WIDGET_ROOM * 2)
}

/**
 * A closed folder: the pane that it is, and where the first of its apps are on it in small. In the dock it is [flat]: a tile
 * ([Theme.folderTile]), and no pane. One that is [large] is as large as a widget, and not as an icon.
 */
@Immutable
data class Slab(val pane: Pane, val minis: Minis, val flat: Boolean = false, val large: Boolean = false) {
    /** The pane to begin from when it opens: that of the dock under a tile has no edge there, nor a shadow. */
    val opens: Pane get() = if (flat) pane.copy(relief = 0f, lift = 0.dp, drop = 0.dp) else pane

    /** Its glass on a Home of this [theme]: its shadow is that of the icons beside it, or of the widgets. */
    fun glass(theme: Theme): GlassLook = theme.home.run { if (large) look.glass else small }

    companion object {
        /** One as large as an [icon], in the shape of the icons; or a [large] one of this [size], in pixels, with [count] apps, which is a pane like those of the widgets. */
        fun of(large: Boolean, size: IntSize, count: Int, icon: Dp, shape: IconShape, docked: Boolean = false): Slab =
            if (large) Slab(Pane.Card, Minis.large(size.height.toFloat() / size.width, count), large = true) else Slab(slabPane(icon, shape), minisOn(shape), docked)
    }
}

/**
 * A folder that is closed: a slab of glass of this [size], with the first of its [apps] on it in small. It has the shape of
 * the icons, unless it is [large]. The small icons are one picture, made away from the main thread: at rest a folder costs
 * one pane and one picture, as an icon of glass does; in the dock, which is a pane already, it is [flat] and costs none.
 * Those of an [arrival] go to their places first, and are then [arrived]. Where the icons have [dots], a small one has that of
 * all its apps together, its bite in the slab; a large one has one on each of its small icons, and on its last place. Either is
 * a dot and never a number, as on a collection: the bite of a number would take a piece of the small icons. A screen reader says
 * how many.
 */
@Composable
fun FolderIcon(
    apps: List<AppEntry>,
    size: DpSize,
    icon: Dp,
    large: Boolean,
    modifier: Modifier = Modifier,
    flat: Boolean = false,
    arrival: Arrival? = null,
    dots: Boolean = false,
    arrived: (Arrival) -> Unit = {},
) {
    val shape = Shaped.shape(LocalContext.current, LocalTheme.current.look.icons)
    val pixels = with(LocalDensity.current) { IntSize(size.width.roundToPx(), size.height.roundToPx()) }
    val slab = remember(pixels, icon, large, apps.size, shape) { Slab.of(large, pixels, apps.size, icon, shape) }
    val art = rememberMinis(apps, slab.minis, pixels, icon, shape)
    val theme = LocalTheme.current
    // The light draws the glass again, and not what is on it. It is that of the Home in a hand too, which carries it over all.
    val ground = if (flat) Modifier.drawBehind { drawFolderTile(theme, Offset.Zero, this.size, slab.pane.radius.toPx()) } else Modifier.glass(slab.pane, slab.glass(theme)).graphicsLayer { }
    // Never a number, whose bite would take a piece of the small icons. A small one has the dot of a dot alone, as large as its
    // slab says: no smaller than 6 dp, as on a small icon, it would do the same on the smallest Homes.
    val dotted = if (dots) dotLook(if (large) DotPlace.SmallOnHome else DotPlace.Home)?.copy(number = false) else null
    val keys = if (dotted == null) emptyList() else dotKeysOf(apps)
    val one = if (large) Modifier else Modifier.dot(dotted, keys.filterNotNull(), shape.folderDotFrom())
    Box(modifier.size(size).then(one).then(ground)) {
        val each = if (large) Modifier.dots(dotted, minisSpots(keys, slab.minis), shape.dotFrom()) else Modifier
        if (arrival == null) Canvas(Modifier.fillMaxSize().then(each)) { drawMinis(art.value) } else Arriving(arrival, apps, slab.minis, pixels, icon, large, shape, art, arrived)
    }
}

/**
 * Where the dots are on the small icons of a large folder, whose apps have these [keys]: on each that is alone in its place, and
 * on the last place for all the others together, also those that are not seen there.
 */
internal fun minisSpots(keys: List<DotKey?>, minis: Minis): List<DotSpot> {
    fun at(place: Int, of: List<DotKey>): DotSpot {
        val middle = minis.middle(place)
        return DotSpot(of, middle.x - minis.side / 2, middle.y - minis.side / 2, minis.side)
    }
    val alone = keys.take(minis.alone).mapIndexed { place, key -> at(place, listOfNotNull(key)) }
    return if (keys.size <= minis.alone) alone else alone + at(minis.alone, keys.drop(minis.alone).filterNotNull())
}

/** All the small icons, as one picture. */
private fun DrawScope.drawMinis(art: ImageBitmap?, alpha: Float = 1f) {
    if (art != null) drawImage(art, dstSize = IntSize(size.width.toInt(), size.height.toInt()), alpha = alpha, filterQuality = FilterQuality.Medium)
}

/** An icon on its way, as large as it was where it comes [from] and then as it is where it goes [to]. */
private class Coming(val from: Rect, val to: Rect, val icon: ImageBitmap, val ink: ColorFilter?)

/**
 * The apps of the [arrival] over those that were in the folder before, each on its way from where it was. The picture with
 * [all] of them comes out from under them when they are nearly there, and is what stays.
 */
@Composable
private fun Arriving(
    arrival: Arrival,
    apps: List<AppEntry>,
    minis: Minis,
    size: IntSize,
    icon: Dp,
    large: Boolean,
    shape: IconShape,
    all: State<ImageBitmap?>,
    arrived: (Arrival) -> Unit,
) {
    val theme = LocalTheme.current.home
    val context = LocalContext.current
    val density = LocalDensity.current
    val rest = remember(arrival) { apps.filter { it.key !in arrival.from } }
    val then = remember(arrival) { Slab.of(large, size, rest.size, icon, shape).minis }
    val before = remember(arrival) { MinisArt.now(minisOf(rest, then, size, icon, shape, theme, density)) }
    val coming = remember(arrival, apps, theme, shape, icon, minis) {
        apps.mapIndexedNotNull { index, app ->
            val from = arrival.from[app.key] ?: return@mapIndexedNotNull null
            // It was on the screen a moment ago: it is there.
            val art = Shaped.now(context, app, theme.look.icons, theme.iconPlates, with(density) { icon.roundToPx() }, shape) ?: return@mapIndexedNotNull null
            Coming(from, minis.square(index), art.asImageBitmap(), if (theme.look.icons == IconLook.Glass) ColorFilter.tint(theme.icons.iconInk(app.key)) else null)
        }
    }
    val way = remember(arrival) { mutableFloatStateOf(0f) }
    LaunchedEffect(arrival) {
        springTo(0f, 1f, Motion.Arrive) { way.floatValue = value }
        arrived(arrival)
    }
    DisposableEffect(arrival) { onDispose { arrived(arrival) } }
    Canvas(Modifier.fillMaxSize()) {
        val now = way.floatValue
        val shown = ((now - 0.6f) / 0.4f).coerceIn(0f, 1f)
        // One app more can have made the last place that of many: what was there goes.
        drawMinis(before, if (then == minis) 1f else 1f - shown)
        drawMinis(all.value, shown)
        for (one in coming) {
            val at = between(one.from, one.to, now)
            val wide = at.width * this.size.width / one.icon.width
            val high = at.height * this.size.width / one.icon.height
            withTransform({
                translate(at.left * this@Canvas.size.width, at.top * this@Canvas.size.width)
                scale(wide, high, pivot = Offset.Zero)
            }) { drawImage(one.icon, colorFilter = one.ink) }
        }
    }
}

/**
 * The small icons of these [apps] on a slab of this [size], in pixels, as one picture. Until that with an app more or less is
 * ready there is the one before, but none that was drawn for another theme, shape or size.
 */
@Composable
internal fun rememberMinis(apps: List<AppEntry>, minis: Minis, size: IntSize, icon: Dp, shape: IconShape): State<ImageBitmap?> {
    val theme = LocalTheme.current.home
    val context = LocalContext.current
    val wanted = minisOf(apps, minis, size, icon, shape, theme, LocalDensity.current)
    val art = remember(theme.look, shape, wanted.size, wanted.side) { mutableStateOf(MinisArt.now(wanted)) }
    LaunchedEffect(wanted) { if (wanted.there) art.value = MinisArt.now(wanted) ?: MinisArt.make(context, wanted, theme) }
    return art
}

private fun minisOf(apps: List<AppEntry>, minis: Minis, size: IntSize, icon: Dp, shape: IconShape, theme: Theme, density: Density) =
    MinisArt.Wanted(apps.take(minis.seen), minis, theme.look, shape, size, with(density) { icon.roundToPx() })

/** Once off the screen, those of a look that is none of [looks], or made from icons as large as none of [sides], go, as the icons do. */
internal fun spareMinis(looks: Set<IconLook>, sides: Set<Int>) = MinisArt.spare(looks, sides)

/** The small icons of the folders. The last few are kept: a Home that is made again finds them. */
private object MinisArt {
    /** On a slab of this [size], from icons of this [side], in pixels. */
    data class Wanted(val apps: List<AppEntry>, val minis: Minis, val look: GlassTheme, val shape: IconShape, val size: IntSize, val side: Int) {
        /** Whether there is anything to draw on: in a window that has no room, or not yet, a folder has none, and Android makes no picture without points. */
        val there: Boolean get() = size.width > 0 && size.height > 0 && side > 0
    }

    private val made = LruCache<Wanted, ImageBitmap>(12)

    fun now(wanted: Wanted): ImageBitmap? = made.get(wanted)

    fun spare(looks: Set<IconLook>, sides: Set<Int>) {
        made.snapshot().keys.filter { it.look.icons !in looks || (sides.isNotEmpty() && it.side !in sides) }.forEach { made.remove(it) }
    }

    suspend fun make(context: Context, wanted: Wanted, theme: Theme): ImageBitmap {
        val look = wanted.look.icons
        // The same pictures that the Home and the open folder have, so that they are all there by the time it opens.
        val icons = wanted.apps.map { Shaped.icon(context, it, look, theme.iconPlates, wanted.side, wanted.shape) }
        val inks = if (look == IconLook.Glass) wanted.apps.map { theme.icons.iconInk(it.key).toArgb() } else null
        // The drawings were made for the glass of the theme: on a veil they lie on its colour, or dark ones would be lost there.
        val plate = if (inks != null && theme.icons !== theme) theme.tile.toArgb() else null
        return withContext(Dispatchers.Default) {
            val on = On(plate, plate ?: theme.folderTile.toArgb(), wanted.shape)
            val all = together(icons, inks, wanted.minis, wanted.size, on)
            // It goes to the graphics memory now, and not in the frame that shows it.
            all.prepareToDraw()
            all.held(Keeps.Icons).asImageBitmap()
        }.also { made.put(wanted, it) }
    }

    /** The plate that each of the small icons lies on, if there is one, the tile of the [last] place, and the shape of them all. */
    private class On(val plate: Int?, val last: Int, val shape: IconShape)

    /**
     * The [icons] in small, each in its place, right on the slab: nine little frames in a pane are the busiest thing of a
     * Home, and what each has under it in the open folder comes as it opens. Those of glass are drawings in these [inks].
     * Those that aren't alone are in the last place together, in smaller still, as in a folder that is in this one.
     */
    private fun together(icons: List<Bitmap>, inks: List<Int>?, minis: Minis, size: IntSize, on: On): Bitmap {
        val out = createBitmap(size.width, size.height)
        val canvas = Canvas(out)
        val small = minis.side * size.width
        val points = on.shape.points(small)
        val outline = Path()
        outline.moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) outline.lineTo(points[i], points[i + 1])
        outline.close()
        val tile = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = on.plate ?: on.last }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        fun at(place: Int, draw: Canvas.() -> Unit) {
            val corner = minis.middle(place) * size.width.toFloat() - Offset(small / 2, small / 2)
            canvas.withTranslation(corner.x, corner.y, draw)
        }
        icons.take(minis.alone).forEachIndexed { index, icon ->
            if (inks != null) paint.colorFilter = PorterDuffColorFilter(inks[index], PorterDuff.Mode.SRC_IN)
            at(index) {
                if (on.plate != null) drawPath(outline, tile)
                drawBitmap(halved(icon, ceil(small).toInt()), null, RectF(0f, 0f, small, small), paint)
            }
        }
        val others = icons.drop(minis.alone)
        if (others.isNotEmpty()) at(minis.alone) {
            drawPath(outline, tile)
            val side = ceil(small).toInt()
            drawBitmap(together(others, inks?.drop(minis.alone), minisOn(on.shape), IntSize(side, side), on), 0f, 0f, null)
        }
        return out
    }
}

/**
 * Under an app that another one is held over, the slab of the folder that the two would make. It comes out from behind the
 * icon as [push] goes, while the icon gets smaller on it; at rest it isn't there, and nothing is drawn for it. [at] is where
 * the icon is in the window. While it is [away] there is no icon: it is on its way there from a folder that it was in. In the
 * dock it is [flat], as the folder will be.
 */
@Composable
fun Modifier.slab(push: Push, size: Dp, painter: PanePainter, away: State<Boolean>, flat: Boolean, at: () -> Offset): Modifier {
    val theme = LocalTheme.current
    val glass = theme.home.small
    val pane = slabPane(size, Shaped.shape(LocalContext.current, LocalTheme.current.look.icons))
    val backdrop = LocalBackdrop.current
    val light = LocalLight.current
    return drawWithContent {
        if (away.value) return@drawWithContent
        val large = push.scale
        if (large <= 1f) return@drawWithContent drawContent()
        val out = Size(this.size.width * large, this.size.height * large)
        val corner = Offset((this.size.width - out.width) / 2, (this.size.height - out.height) / 2)
        if (flat) {
            drawFolderTile(theme, corner, out, (pane.radius * large).toPx())
        } else if (backdrop != null) {
            drawIntoCanvas { painter.draw(it.nativeCanvas, this, backdrop, glass, light.value, pane.copy(radius = pane.radius * large), corner, at() + corner, out) }
        }
        scale(2f - large) { this@drawWithContent.drawContent() }
    }
}
