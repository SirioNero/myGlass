package io.github.sirionero.myglass.home

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.LocalLight
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.PanePainter
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.glass.halved
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.hexToArgb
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
        put(tile.id, FolderLook(name, proposed, said, apps))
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

/** How the small icons lie on the slab of a folder, with the icons in this [shape]. */
fun minisOn(shape: IconShape) = Minis.on(round = (shape.onGlass.radius ?: 0.5f) > 0.4f)

/** The slab of a folder is glass as that of an icon of glass is, also in the themes where the icons are pictures. */
fun slabPane(size: Dp, shape: IconShape): Pane = Pane.Icon.copy(radius = size * (shape.onGlass.radius ?: 0.5f))

/**
 * A folder that is closed: a slab of glass in the shape of the icons, with the first of its [apps] on it in small. They are
 * one picture, made away from the main thread: at rest a folder costs one pane and one picture, as an icon of glass does.
 * Those of an [arrival] go to their places first, and are then [arrived].
 */
@Composable
fun FolderIcon(apps: List<AppEntry>, size: Dp, modifier: Modifier = Modifier, arrival: Arrival? = null, arrived: (Arrival) -> Unit = {}) {
    val shape = Shaped.shape(LocalContext.current, LocalTheme.current.look.icons)
    val art = rememberMinis(apps.take(PEEK), size, shape)
    // The light draws the glass again, and not what is on it.
    Box(modifier.size(size).glass(slabPane(size, shape)).graphicsLayer { }) {
        if (arrival == null) Canvas(Modifier.fillMaxSize()) { minis(art.value) } else Arriving(arrival, apps, size, shape, art, arrived)
    }
}

/** All the small icons, as one picture. */
private fun DrawScope.minis(art: ImageBitmap?, alpha: Float = 1f) {
    if (art != null) drawImage(art, dstSize = IntSize(size.width.toInt(), size.height.toInt()), alpha = alpha, filterQuality = FilterQuality.Medium)
}

/** An icon on its way, as large as it was where it comes [from] and then as it is where it goes [to]. */
private class Coming(val from: Rect, val to: Rect, val icon: ImageBitmap, val ink: ColorFilter?)

/**
 * The apps of the [arrival] over those that were in the folder before, each on its way from where it was. The picture with
 * [all] of them comes out from under them when they are nearly there, with the shadows that go with it, and is what stays.
 */
@Composable
private fun Arriving(arrival: Arrival, apps: List<AppEntry>, size: Dp, shape: IconShape, all: State<ImageBitmap?>, arrived: (Arrival) -> Unit) {
    val theme = LocalTheme.current
    val context = LocalContext.current
    val side = with(LocalDensity.current) { size.roundToPx() }
    val before = remember(arrival) { MinisArt.now(MinisArt.Wanted(apps.filter { it.key !in arrival.from }.take(PEEK), theme.look, shape, side)) }
    val coming = remember(arrival, apps, theme, shape, side) {
        apps.mapIndexedNotNull { index, app ->
            val from = arrival.from[app.key] ?: return@mapIndexedNotNull null
            // It was on the screen a moment ago: it is there.
            val icon = Shaped.now(context, app, theme.look.icons, side, shape) ?: return@mapIndexedNotNull null
            Coming(from, minisOn(shape).square(index), icon.asImageBitmap(), if (theme.look.icons == IconLook.Glass) ColorFilter.tint(theme.iconInk(app.key)) else null)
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
        minis(before)
        minis(all.value, ((now - 0.6f) / 0.4f).coerceIn(0f, 1f))
        for (one in coming) {
            val at = between(one.from, one.to, now)
            val wide = at.width * this.size.width / one.icon.width
            val high = at.height * this.size.height / one.icon.height
            withTransform({
                translate(at.left * this@Canvas.size.width, at.top * this@Canvas.size.height)
                scale(wide, high, pivot = Offset.Zero)
            }) { drawImage(one.icon, colorFilter = one.ink) }
        }
    }
}

/** Until the picture with an app more or less is ready there is the one before, but none that was drawn for another theme or shape. */
@Composable
private fun rememberMinis(apps: List<AppEntry>, size: Dp, shape: IconShape): State<ImageBitmap?> {
    val theme = LocalTheme.current
    val context = LocalContext.current
    val side = with(LocalDensity.current) { size.roundToPx() }
    val wanted = MinisArt.Wanted(apps, theme.look, shape, side)
    val art = remember(theme.look, shape, side) { mutableStateOf(MinisArt.now(wanted)) }
    LaunchedEffect(wanted) { art.value = MinisArt.now(wanted) ?: MinisArt.make(context, wanted, theme) }
    return art
}

/** The small icons of the folders. The last few are kept: a Home that is made again finds them. */
private object MinisArt {
    data class Wanted(val apps: List<AppEntry>, val look: GlassTheme, val shape: IconShape, val side: Int)

    private val made = LruCache<Wanted, ImageBitmap>(12)

    fun now(wanted: Wanted): ImageBitmap? = made.get(wanted)

    suspend fun make(context: Context, wanted: Wanted, theme: Theme): ImageBitmap {
        val look = wanted.look.icons
        // The same pictures that the Home and the open folder have, so that they are all there by the time it opens.
        val icons = wanted.apps.map { Shaped.icon(context, it, look, wanted.side, wanted.shape) }
        val inks = if (look == IconLook.Glass) wanted.apps.map { theme.iconInk(it.key).toArgb() } else null
        val glass = wanted.look.glass
        val under = if (inks != null) theme.ink.copy(alpha = if (wanted.look.dark) 0.14f else 0.08f) else Color(hexToArgb(glass.shadow) ?: 0).copy(alpha = glass.shade * 0.8f)
        return withContext(Dispatchers.Default) {
            val all = together(icons, inks, under.toArgb(), wanted.shape, wanted.side, context.resources.displayMetrics.density)
            // It goes to the graphics memory now, and not in the frame that shows it.
            all.prepareToDraw()
            all.asImageBitmap()
        }.also { made.put(wanted, it) }
    }

    /**
     * The [icons] in small, each in its place. Those of glass are drawings in these [inks], and each lies on a plate of the
     * colour [under] it: a pane for each would cost more than the folder. The others have there the shadow that they have
     * when they are large, as much smaller as they are.
     */
    private fun together(icons: List<Bitmap>, inks: List<Int>?, under: Int, shape: IconShape, side: Int, density: Float): Bitmap {
        val out = createBitmap(side, side)
        val canvas = Canvas(out)
        val minis = minisOn(shape)
        val small = minis.side * side
        val dp = density * minis.side
        val points = shape.points(small)
        val outline = Path()
        outline.moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) outline.lineTo(points[i], points[i + 1])
        outline.close()
        val ground = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = under }
        if (inks == null) {
            outline.transform(Matrix().apply {
                setScale(1f - 2 * dp / small, 1f - dp / small)
                postTranslate(dp, 4 * dp)
            })
            ground.maskFilter = BlurMaskFilter(7 * dp, BlurMaskFilter.Blur.NORMAL)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        icons.forEachIndexed { index, icon ->
            val corner = minis.middle(index) * side.toFloat() - Offset(small / 2, small / 2)
            if (inks != null) paint.colorFilter = PorterDuffColorFilter(inks[index], PorterDuff.Mode.SRC_IN)
            canvas.withTranslation(corner.x, corner.y) {
                drawPath(outline, ground)
                drawBitmap(halved(icon, ceil(small).toInt()), null, RectF(0f, 0f, small, small), paint)
            }
        }
        return out
    }
}

/**
 * Under an app that another one is held over, the slab of the folder that the two would make. It comes out from behind the
 * icon as [push] goes, while the icon gets smaller on it; at rest it isn't there, and nothing is drawn for it. [at] is where
 * the icon is in the window. While it is [away] there is no icon: it is on its way there from a folder that it was in.
 */
@Composable
fun Modifier.slab(push: Push, size: Dp, painter: PanePainter, away: State<Boolean>, at: () -> Offset): Modifier {
    val glass = LocalTheme.current.look.glass
    val pane = slabPane(size, Shaped.shape(LocalContext.current, LocalTheme.current.look.icons))
    val backdrop = LocalBackdrop.current
    val light = LocalLight.current
    return drawWithContent {
        if (away.value) return@drawWithContent
        val large = push.scale
        if (large <= 1f) return@drawWithContent drawContent()
        val out = Size(this.size.width * large, this.size.height * large)
        val corner = Offset((this.size.width - out.width) / 2, (this.size.height - out.height) / 2)
        if (backdrop != null) {
            drawIntoCanvas { painter.draw(it.nativeCanvas, this, backdrop, glass, light.value, pane.copy(radius = pane.radius * large), corner, at() + corner, out) }
        }
        scale(2f - large) { this@drawWithContent.drawContent() }
    }
}
