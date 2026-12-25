package io.github.sirionero.myglass.apps

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.os.UserHandle
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.Keeps
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * An app as the theme draws it: its own icon with a lit edge, or its drawing on a pane of glass; in the shape the user chose.
 * What an app asked to have on the Home is drawn in the same way, with the [badge] of its app on it: it is part of the
 * picture, and nothing more to lay out or to draw. [flat] is for one on a pane, small beside a line of words, as in a
 * menu: there it has no glass of its own and casts no shadow.
 */
@Composable
fun AppIcon(app: AppEntry, size: Dp, modifier: Modifier = Modifier, badge: Boolean = true, flat: Boolean = false) {
    val theme = LocalTheme.current
    val context = LocalContext.current
    val look = theme.look.icons
    val shape = Shaped.shape(context, look)
    val side = with(LocalDensity.current) { size.roundToPx() }
    // A new state for each look and shape: an icon drawn for another one must not be seen in this one, even for a moment.
    var art by remember(app, look, side, shape, badge) { mutableStateOf(Shaped.now(context, app, look, side, shape, badge)?.asImageBitmap()) }
    LaunchedEffect(app, look, side, shape, badge) { if (art == null) art = Shaped.icon(context, app, look, side, shape, badge).asImageBitmap() }
    // And the state before lets go of its picture. What a layer has read to be drawn, Compose has until something leaves
    // the screen, though the layer itself is gone, as that of an icon of glass is with a theme that has none.
    DisposableEffect(app, look, side, shape, badge) { onDispose { art = null } }
    val ground = if (flat) {
        // A pane on a pane is a porthole. A drawing has a quiet tile under it; a picture is all there is.
        if (look == IconLook.Glass) Modifier.background(theme.ink.copy(alpha = 0.09f), RoundedCornerShape(size * (shape.radius ?: 0.5f))) else Modifier
    } else if (look == IconLook.Glass) {
        // The light draws the glass again, and not the drawing on it.
        Modifier.glass(Pane.Icon.copy(radius = size * (shape.radius ?: 0.5f))).graphicsLayer { }
    } else {
        val shade = hexToArgb(theme.look.glass.shadow) ?: 0
        // The same shadow the glass casts, for an icon that is a picture. What draws it is made once for the
        // icon and its theme, not at every draw.
        Modifier.drawWithCache {
            val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
            paint.color = Color(shade).copy(alpha = theme.look.glass.shade * 0.8f).run { android.graphics.Color.argb(alpha, red, green, blue) }
            val r = (size * IconArt.RADIUS).toPx()
            val left = 1.dp.toPx()
            val top = 4.dp.toPx()
            val wide = this.size.width - 2.dp.toPx()
            val high = this.size.height - 1.dp.toPx()
            // The first shape as it always was; the others by their outline, over the same place.
            val outline = if (shape == IconShape.Squircle) null else android.graphics.Path().apply {
                val points = shape.points(1f)
                moveTo(left + points[0] * wide, top + points[1] * high)
                for (i in 2 until points.size step 2) lineTo(left + points[i] * wide, top + points[i + 1] * high)
                close()
            }
            // Blurred once, in a picture that all the icons of this size draw in their colour: see Shade.
            val cast = Shade.of(Shade.Of(this.size.width, this.size.height, r, 7.dp.toPx(), shape), android.graphics.RectF(left, top, left + wide, top + high)) { canvas, blurred ->
                if (outline == null) canvas.drawRoundRect(left, top, left + wide, top + high, r, r, blurred) else canvas.drawPath(outline, blurred)
            }
            onDrawBehind { drawIntoCanvas { it.nativeCanvas.drawBitmap(cast.picture, cast.x, cast.y, paint) } }
        }
    }
    Box(modifier.size(size).then(ground)) {
        Canvas(Modifier.fillMaxSize()) {
            art?.let {
                drawImage(
                    it,
                    dstSize = IntSize(this.size.width.toInt(), this.size.height.toInt()),
                    colorFilter = if (look == IconLook.Glass) ColorFilter.tint(theme.iconInk(app.key)) else null,
                    filterQuality = FilterQuality.Medium,
                )
            }
        }
    }
}

/** An app with its name under it. [icon] is for the icon alone, and [seen] is as in [Named]. */
@Composable
fun AppWithName(
    app: AppEntry,
    size: Dp,
    names: Boolean,
    modifier: Modifier = Modifier,
    onGlass: Boolean = false,
    icon: Modifier = Modifier,
    seen: (() -> Float)? = null,
) = Named(app.label, names, modifier, onGlass, seen) { AppIcon(app, size, icon) }

/**
 * A [picture] with its [name] under it, as an app and a folder are on the Home. [seen] says how much of the name there is
 * to see, from 0 to 1, where it comes and goes: it is read only as the name is drawn. The picture is [glass] where the
 * icons are, and a folder always.
 */
@Composable
fun Named(
    name: String,
    names: Boolean,
    modifier: Modifier = Modifier,
    onGlass: Boolean = false,
    seen: (() -> Float)? = null,
    glass: Boolean = LocalTheme.current.look.icons == IconLook.Glass,
    picture: @Composable () -> Unit,
) {
    val theme = LocalTheme.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        picture()
        if (names) {
            val colour = if (onGlass) theme.ink else theme.onWallpaper
            val halo = if (colour.red > 0.5f) Color.Black.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.55f)
            // The name is not drawn again with the glass over it either: it has a shadow to blur.
            val apart = when {
                seen != null -> Modifier.graphicsLayer {
                    alpha = seen()
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                }
                glass -> Modifier.graphicsLayer { }
                else -> Modifier
            }
            Say(
                name,
                Type.Label.copy(shadow = Shadow(halo, Offset(0f, 1f), 7f)),
                colour,
                apart.fillMaxWidth().padding(horizontal = 3.dp),
                lines = 1,
                align = TextAlign.Center,
            )
        }
    }
}

/**
 * The icons in the shape the user chose, for whoever draws one or gets it ready. Apps draws and keeps the icons by app,
 * look and size, and knows the first shape only: the others are drawn and kept here in the same way, and forgotten when
 * their app changes.
 */
object Shaped {
    /** By their size and not by their number: a phone with fine pixels has icons of 200 KB. An eighth of what an app may have. */
    private val icons = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount / 1024 + 1
    }

    /** The shape that was chosen when what is kept here was last looked through. */
    private var worn: IconShape? = null
    private var watching = false

    private fun name(app: AppEntry, look: IconLook, side: Int, shape: IconShape, badge: Boolean) = "${app.art}|$look|$side|$shape${if (badge) "" else "|bare"}"

    /** The shape of the icons in a look: read while something is composed, it is composed again when another is chosen. */
    fun shape(context: Context, look: IconLook): IconShape = context.myGlass.store.iconShape.let { if (look == IconLook.Glass) it.onGlass else it }

    /** An icon that is ready, or null. */
    fun now(context: Context, app: AppEntry, look: IconLook, side: Int, shape: IconShape, badge: Boolean = true): Bitmap? =
        if (shape == IconShape.Squircle) context.myGlass.apps.iconNow(app, look, side, badge) else icons.get(name(app, look, side, shape, badge))

    /** Called on the main thread; the drawing is done away from it. */
    suspend fun icon(context: Context, app: AppEntry, look: IconLook, side: Int, shape: IconShape, badge: Boolean = true): Bitmap {
        // One shape at a time: those of the shape before are of no use to anybody. With the first shape back too, whose
        // icons are not kept here. The shape as it was chosen, and not as it is cut here: one that is a circle on glass
        // has its icons in both, where the theme of the day and that of the night draw them in the two ways.
        val chosen = context.myGlass.store.iconShape
        if (chosen != worn) ofOtherShapes(icons.snapshot().keys, chosen).forEach { icons.remove(it) }
        worn = chosen
        if (shape == IconShape.Squircle) return context.myGlass.apps.icon(app, look, side, badge)
        watch(context)
        val name = name(app, look, side, shape, badge)
        return icons.get(name) ?: withContext(Dispatchers.Default) {
            val art = context.myGlass.apps.draw(app, look, side, shape, badge)
            icons.put(name, art.held(Keeps.Icons))
            // It goes to the graphics memory now, and not in the frame that shows it.
            art.prepareToDraw()
            art
        }
    }

    /** As [apps] does for the icons it keeps: off the screen, those that the Home doesn't have as it is go. */
    fun spare(apps: Apps, looks: Set<IconLook>) {
        apps.unused(icons.snapshot().keys, looks).forEach { icons.remove(it) }
    }

    /** As Apps does for the icons it keeps: an app that changes takes its own with it. */
    private fun watch(context: Context) {
        if (watching) return
        watching = true
        fun forget(vararg packages: String) = icons.snapshot().keys.filter { key -> packages.any { key.startsWith("$it/") } }.forEach { icons.remove(it) }
        context.applicationContext.getSystemService(LauncherApps::class.java).registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = forget(packageName)
            override fun onPackageAdded(packageName: String, user: UserHandle) = forget(packageName)
            override fun onPackageChanged(packageName: String, user: UserHandle) = forget(packageName)
            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = forget(*packageNames)
            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = forget(*packageNames)
        })
    }
}
