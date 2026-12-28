package io.github.sirionero.myglass.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.apps.AppWithName
import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.PhotoLights
import io.github.sirionero.myglass.glass.SHARP_ENOUGH
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.glass.halved
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.glass.overPhoto
import io.github.sirionero.myglass.glass.shade
import io.github.sirionero.myglass.glass.spread
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.system.GlassWallpaper
import io.github.sirionero.myglass.system.Phone
import io.github.sirionero.myglass.system.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * The wallpaper as it is behind the Home, and what can be there: the theme's, or a photo, for one theme or for all.
 *
 * @param change changes what is kept for [theme]
 */
@Composable
fun WallpaperCard(settings: Settings, theme: String, change: ((Settings) -> Settings) -> Unit, adjust: () -> Unit) = Block(stringResource(R.string.wallpaper), opens = true) {
    val app = LocalContext.current.myGlass
    val scope = rememberCoroutineScope()
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { app.keepPhoto(uri, 3200)?.let { name -> change { it.picked(theme, name) } } }
    }
    val photo = settings.photo(theme)
    val pick = { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val both = arrayOf(stringResource(R.string.choose_photo) to pick, stringResource(R.string.adjust) to adjust)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 16.dp
        val high = NowWide * (LocalBackdrop.current?.run { height / width.toFloat() } ?: 0f)
        // Where the words have the room, what can be done with it is beside it too, down to where it ends; else it is under it.
        val beside = both.maxOf { (word, _) -> pillWide(word) } <= maxWidth - NowWide - gap && high >= ButtonHeight * 3
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = if (beside) Alignment.Top else Alignment.CenterVertically) {
                WallpaperNow(adjust)
                Column(Modifier.weight(1f).heightIn(min = if (beside) high else 0.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    // What is there now, and whether it was moved, blurred or darkened.
                    Column(Modifier.padding(bottom = if (beside) 12.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Say(stringResource(if (photo == null) R.string.theme_wallpaper else R.string.own_photo))
                        if (settings.lay(theme) != Lay()) Say(stringResource(R.string.your_way), Type.Small, LocalTheme.current.soft)
                    }
                    if (beside) Stacked(*both)
                }
            }
            if (!beside) Both(*both)
        }
    }
    if (photo != null) Rows {
        Line(stringResource(R.string.theme_wallpaper)) { Chip(stringResource(R.string.put_back), false) { change { it.unpicked(theme) } } }
        Hairline()
        SwitchLine(stringResource(R.string.every_theme), null, settings.shared != null) { on -> change { it.share(theme, on) } }
    }
}

/** Two things to do that are worth as much, side by side and as wide as each other; or one under the other, where a word has no room. */
@Composable
private fun Both(vararg both: Pair<String, () -> Unit>) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val gap = 8.dp
    if (both.maxOf { (word, _) -> pillWide(word) } <= (maxWidth - gap) / 2) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) { for ((word, run) in both) PillButton(word, Modifier.weight(1f), onClick = run) }
    } else {
        Stacked(*both)
    }
}

@Composable
private fun Stacked(vararg both: Pair<String, () -> Unit>) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    for ((word, run) in both) PillButton(word, Modifier.fillMaxWidth(), onClick = run)
}

/** How wide the wallpaper is in that group. */
private val NowWide = 76.dp

/** The wallpaper of the Home, as small as a card: the very picture that is behind it. */
@Composable
private fun WallpaperNow(touch: () -> Unit) {
    val backdrop = LocalBackdrop.current ?: return
    val theme = LocalTheme.current
    val wide = with(LocalDensity.current) { NowWide.roundToPx() }
    val image by produceState(backdrop.sharp.asImageBitmap(), backdrop, wide) {
        value = withContext(Dispatchers.Default) { halved(backdrop.sharp, wide) }.asImageBitmap()
    }
    val shape = remember { Squircle(16.dp) }
    Canvas(
        // Its button says what it does: read aloud, there is only that one.
        Modifier.width(NowWide).aspectRatio(backdrop.width / backdrop.height.toFloat()).clearAndSetSemantics { }.press(onClick = touch).clip(shape),
    ) {
        drawImage(image, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
        drawOutline(shape.createOutline(size, layoutDirection, this), theme.ink.copy(alpha = 0.22f), style = Stroke(1.5.dp.toPx()))
    }
}

/**
 * The wallpaper as large as the Home, to lay it with the fingers and to see at once what blurring and darkening do to
 * it, and to the names on it. The picture is read once, when this opens, and moved, blurred and darkened by the
 * graphics card; what the Home is made of again changes when the finger is lifted.
 *
 * @param open it is there to be used, and not on its way out
 */
@Composable
fun WallpaperEditor(settings: Settings, open: Boolean, done: () -> Unit) {
    val app = LocalContext.current.myGlass
    val now = LocalTheme.current
    val id = now.look.id
    val photo = settings.photo(id)
    var lay by remember(id, photo) { mutableStateOf(settings.lay(id)) }
    var held by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    // What a finger does here is said until a finger is here: then it is known.
    var touched by remember { mutableStateOf(false) }

    fun keep() = app.store.change { old -> old.changed(id, app.themes(old)) { if (it.photo(id) == photo) it.laid(id, lay) else it } }

    fun leave() {
        keep()
        done()
    }
    BackHandler(open, ::leave)
    LaunchedEffect(lay, held) { if (!held) keep() }

    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                try {
                    held = true
                    touched = true
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                    } while (event.changes.any { it.pressed })
                } finally {
                    held = false
                    moving = false
                }
            }
        },
    ) {
        val wide = constraints.maxWidth
        val high = constraints.maxHeight
        val screen = Size(wide.toFloat(), high.toFloat())
        val sheet by produceState<Sheet?>(null, id, photo, wide, high) {
            var made: Sheet? = null
            try {
                // Left where the end of this finds it: read for a screen that was closed meanwhile, it is given to nobody.
                withContext(Dispatchers.Default) { made = runCatching { Sheet(app.wallpaper(now.look, app.store.settings.value).whole(wide, high)) }.getOrNull() }
                value = made
                awaitCancellation()
            } finally {
                // It goes with this screen, or with the picture it was of, and not when the garbage collector finds it: a
                // photo can be three times the screen there. Nothing draws it from here on.
                if (value === made) value = null
                made?.free()
            }
        }
        val backdrop = LocalBackdrop.current
        Canvas(
            Modifier
                .fillMaxSize()
                .pointerInput(id, photo, screen) {
                    detectTransformGestures { at, pan, by, _ ->
                        val picture = sheet?.size ?: return@detectTransformGestures
                        moving = true
                        lay = lay.moved(picture, screen, at, pan, by)
                    }
                }
                .graphicsLayer {
                    // Android counts a blur by its radius, and makes it spread by a little more than half of that.
                    val radius = (spread(lay.blur, size.width) - 0.5f) / 0.57735f
                    renderEffect = if (sheet != null && radius > 0f) BlurEffect(radius, radius, TileMode.Clamp) else null
                    clip = true
                },
        ) {
            val picture = sheet
            if (picture != null) {
                laid(picture, lay.part(picture.size, screen))
                drawRect(Color.Black, alpha = shade(lay.dark))
            } else if (backdrop != null) {
                // Until it is read, the one of the Home, which is the same: it is only not to be moved yet.
                drawImage(backdrop.sharp.asImageBitmap(), dstSize = IntSize(wide, high))
            }
        }

        // The names are in the colour the Home will have them in, without waiting for the finger to be lifted.
        val light by remember(id, photo, screen) {
            derivedStateOf { sheet?.let { Theme(now.look, it.lit.light(lay.part(it.size, screen)) * (1f - shade(lay.dark))).wallpaperIsLight } }
        }
        // And the icons are as it will have them: a photo can turn that Home, and what lies on it with it.
        val lights by remember(id, photo, screen) { derivedStateOf { sheet?.let { it.lit.lights(lay.part(it.size, screen), lay.dark) } } }
        // How dark it is somewhere says how much light there is around their names.
        val darkest by remember(id, photo, screen) { derivedStateOf { sheet?.let { it.lit.lights(lay.part(it.size, screen), lay.dark, out = 10).start } } }
        val plain = photo == null && lay == Lay()
        val theme = remember(now, light, lights, darkest, plain) {
            // As a theme is over a wallpaper that isn't its own as it was drawn, see [Settings.readable]. With the accent that the
            // Home has of its photo, if it has one: read here as it is there.
            val lit = now.litBy?.toArgb()
            light.takeUnless { plain }?.let { Theme(now.look.overPhoto(), if (it) 1f else 0f, lights, settings.clear(id), settings.frost(id), now.drawn.glass.cover, darkest, lit, lit != null) } ?: now
        }
        val apps = rememberSomeApps(settings, 4)
        val names = settings.names
        CompositionLocalProvider(LocalTheme provides theme) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Say(stringResource(R.string.wallpaper), Type.Title, theme.onWallpaper, Modifier.weight(1f), lines = 1)
                    // It lies on the photo, as «Fine» does on a Home that is being changed: in the accent that Home has.
                    OnHome { PillButton(stringResource(R.string.done), main = true, onClick = ::leave) }
                }
                val there by animateFloatAsState(if (moving) 0f else 1f, tween(180), label = "there")
                UnderIcons(Modifier.fillMaxWidth().weight(1f), { there }) {
                    OnHome {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                            for (one in apps) AppWithName(one, 58.dp, names, Modifier.weight(1f))
                        }
                    }
                    Card(
                        Modifier
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .graphicsLayer { alpha = there }
                            // What it leaves empty is not the picture under it.
                            .pointerInput(Unit) { detectTapGestures { } },
                    ) {
                        // With letters as large as Android makes them it can be taller than what there is under the title: then
                        // what is chosen scrolls, fading out where it goes on, and the button that takes it all back stays under it, whole.
                        val scroll = rememberScrollState()
                        Column(
                            Modifier.weight(1f, fill = false).drawWithContent {
                                val most = 24.dp.toPx()
                                fadingOut(minOf(scroll.value.toFloat(), most), minOf((scroll.maxValue - scroll.value).toFloat(), most), aside = ASIDE.toPx())
                            }.verticalScroll(scroll),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // Gone, it makes the card shorter at its top: what is under it, at the bottom of the screen, stays where it is.
                            if (!touched) Say(stringResource(R.string.adjust_detail), Type.Small, theme.soft)
                            Slider(stringResource(R.string.enlarge), lay.zoom, 1f, Lay.CLOSEST) { zoom ->
                                val picture = sheet?.size
                                lay = if (picture == null) lay.copy(zoom = zoom) else lay.moved(picture, screen, screen.center, Offset.Zero, zoom / lay.zoom)
                            }
                            Slider(stringResource(R.string.blur), lay.blur) { lay = lay.copy(blur = if (it < SHARP_ENOUGH) 0f else it) }
                            Slider(stringResource(R.string.darken), lay.dark) { lay = lay.copy(dark = if (it < SHARP_ENOUGH) 0f else it) }
                            // Of the lock screen only while myGlass's wallpaper is there: asked again when it starts or goes.
                            val given by GlassWallpaper.colours.collectAsState()
                            val locked = remember(given) { Phone.wallpaperPlace(app).let { it == Place.Both || it == Place.Lock } }
                            if (locked) Say(stringResource(R.string.darken_detail_lock), Type.Small, theme.soft)
                        }
                        Chip(stringResource(R.string.undo_changes), false, Modifier.alpha(if (lay == Lay()) 0.4f else 1f), Glyph.Undo) { lay = Lay() }
                    }
                }
            }
        }
    }
}

/**
 * Some icons, and a panel at the end of the room there is. With large letters the panel comes up to the icons and over them:
 * then they aren't drawn, or there would be a strip of them along its top, but for as much as the panel isn't [there].
 */
@Composable
private fun UnderIcons(modifier: Modifier, there: () -> Float, content: @Composable () -> Unit) = Layout(content, modifier) { (icons, panel), limits ->
    val free = limits.copy(minWidth = 0, minHeight = 0)
    val under = panel.measure(free)
    val over = icons.measure(free)
    val top = limits.maxHeight - under.height
    layout(limits.maxWidth, limits.maxHeight) {
        over.placeWithLayer(0, 0) {
            alpha = if (over.height <= top) 1f else 1f - there()
            compositingStrategy = CompositingStrategy.ModulateAlpha
        }
        under.place((limits.maxWidth - under.width) / 2, top)
    }
}

/** A whole picture, ready to be moved about under the fingers, and how light it is here and there. */
private class Sheet(bitmap: Bitmap) {
    val size = Size(bitmap.width.toFloat(), bitmap.height.toFloat())
    val lit: PhotoLights
    private val kept: Bitmap
    val image: ImageBitmap

    init {
        val across = 40
        val down = (across * bitmap.height / bitmap.width).coerceIn(1, 400)
        val small = Bitmap.createScaledBitmap(halved(bitmap, across), across, down, true)
        lit = PhotoLights(size, IntArray(across * down).also { small.getPixels(it, 0, across, 0, 0, across, down) }, across)
        // In the memory of the graphics card, and nowhere else.
        val there = bitmap.copy(Bitmap.Config.HARDWARE, false)
        if (there != null) bitmap.recycle()
        kept = (there ?: bitmap).held(Keeps.Wallpaper)
        image = kept.asImageBitmap()
    }

    /** Lets the picture go. What was drawn with it stays as it is; it can't be drawn again. */
    fun free() = kept.recycle()
}

/** Draws a part of a picture over all there is to draw on. */
private fun DrawScope.laid(sheet: Sheet, part: Rect) = withTransform({
    scale(size.width / part.width, size.height / part.height, Offset.Zero)
    translate(-part.left, -part.top)
}) { drawImage(sheet.image) }
