package io.github.sirionero.myglass.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Mark
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.glass.coverOver
import io.github.sirionero.myglass.glass.lights
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.widget.Asked
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.Live
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.Spot
import io.github.sirionero.myglass.widget.fit
import io.github.sirionero.myglass.widget.longest
import io.github.sirionero.myglass.widget.mark
import io.github.sirionero.myglass.widget.stands
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max

/** Under what a widget draws, one point of the wallpaper is read every so many pixels, each way, */
private const val STEP = 4

/** and one in so many is left out at each end: a speck isn't what the writing lies on. */
private const val SPECKS = 50

/** All that [Stands] goes by. */
private data class Scene(val theme: Theme, val backdrop: Backdrop, val grid: Grid, val widgets: List<Tile>)

/**
 * Says how each widget of myGlass stands on this Home ([HomeState.stands]): which has a pane under it, and in which
 * colours it is read where it is. Worked out away from the main thread when the theme, the wallpaper, a widget or its
 * place change, and never while something is drawn. While something is in the user's fingers all of them stay as they
 * were when it was lifted: no pane comes or goes beside it, and there is nothing to work out for an icon that only moves.
 */
@Composable
internal fun Stands(home: HomeLayout, grid: Grid, state: HomeState, live: State<Live>) {
    val theme = LocalTheme.current
    val backdrop = LocalBackdrop.current ?: return
    val app = LocalContext.current.myGlass
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val widgets = remember(home) { home.tiles.filter { it.widget != null } }
    val scene = Scene(theme, backdrop, grid, widgets)
    var settled by remember { mutableStateOf(scene) }
    if (state.carried == null) settled = scene
    LaunchedEffect(settled) {
        val before = state.stands
        val glass = theme.look.glass
        // The glass as the theme was drawn, whatever the user did to its transparency: a pane that comes is to be read on.
        val file = app.themes(app.store.settings.value).firstOrNull { it.id == theme.look.id }
        val drawn = if (file == null) theme.look else theme.look.copy(glass = glass.copy(cover = file.glass.cover))
        val now = live.value
        // At their longest: nobody works this out again because the day changed.
        val texts = withContext(Dispatchers.Default) {
            widgets.associate { tile -> tile.id to tile.widget?.parts.orEmpty().map { if (it.kind == PartKind.Text) longest(it.text, now) else "" } }
        }
        // What only the main thread can say: where each one is, and how large its texts are laid out there.
        val places = widgets.mapNotNull { tile ->
            val spec = tile.widget ?: return@mapNotNull null
            val box = Rect(
                grid.left + tile.col * grid.cellW + grid.room,
                grid.top + tile.row * grid.cellH + grid.room,
                grid.left + (tile.col + tile.w) * grid.cellW - grid.room,
                grid.top + (tile.row + tile.h) * grid.cellH - grid.room,
            )
            val laid = spec.parts.mapIndexed { at, part ->
                val text = texts.getValue(tile.id)[at]
                if (text.isBlank()) null else measurer.fit(density, text, part, Size(part.w * box.width, part.h * box.height))
            }
            Triple(tile, box, laid)
        }
        state.stands = withContext(Dispatchers.Default) {
            val asked = places.map { (tile, box, laid) ->
                val spec = checkNotNull(tile.widget)
                val marks = spec.parts.mapIndexed { at, part ->
                    val text = laid[at]
                    val kind = if (part.kind == PartKind.Text && text == null) Mark.Kind.Aside else part.kind.mark
                    // As high as its box, where a shorter text may be laid out larger, and no wider than what is written.
                    val room = part.w * box.width
                    val wide = text?.size?.width?.toFloat() ?: room
                    val left = box.left + part.x * box.width + part.align.from(room, wide)
                    val under = Rect(left, box.top + part.y * box.height, left + wide, box.top + (part.y + part.h) * box.height)
                    if (kind == Mark.Kind.Aside || kind == Mark.Kind.Unknown) {
                        Mark(kind, 0f..0f)
                    } else {
                        Mark(
                            kind,
                            lights(backdrop.seenUnder(under), SPECKS),
                            if (part.colour == "ink") null else theme.named(part.colour).toArgb(),
                            part.colour == "accent",
                            part.alpha,
                            text?.let { with(density) { it.layoutInput.style.fontSize.toDp().value } } ?: 0f,
                            part.weight,
                            lights(backdrop.softUnder(under)),
                        )
                    }
                }
                val base = spec.base
                val tint = when (base.ground) {
                    Ground.Colour -> theme.named(base.colour ?: "accent").toArgb()
                    Ground.Glass -> base.colour?.let { theme.named(it).toArgb() } ?: hexToArgb(glass.tint) ?: 0
                    Ground.None, Ground.Auto -> hexToArgb(glass.tint) ?: 0
                }
                val cover = when (base.ground) {
                    Ground.Colour -> 1f - (base.clear ?: 0.08f)
                    Ground.Glass -> base.clear?.let { 1f - it } ?: glass.cover
                    // The pane that comes: never less than that of the other widgets, and enough for what is behind this one.
                    Ground.None, Ground.Auto -> max(glass.cover, drawn.coverOver(lights(backdrop.softUnder(box))))
                }
                val spot = Spot(tile.page, tile.col, tile.row, tile.w, tile.h)
                Asked(tile.id, base, spot, tile.panel, marks, base.ground == Ground.Auto && before[tile.id]?.lost == true, brightness(tint), cover)
            }
            stands(asked, theme.onWallpaper.toArgb(), theme.ink.toArgb())
        }
    }
}

/** The wallpaper as it is seen under a box of the screen, one point every [STEP] pixels each way. */
private fun Backdrop.seenUnder(box: Rect): IntArray {
    // One picture from here to the end, whatever the main thread does with the wallpaper meanwhile.
    val sharp = sharp
    val left = box.left.toInt().coerceIn(0, width - 1)
    val top = box.top.toInt().coerceIn(0, height - 1)
    val across = (box.right.toInt().coerceIn(left + 1, width) - left + STEP - 1) / STEP
    val down = (box.bottom.toInt().coerceIn(top + 1, height) - top + STEP - 1) / STEP
    // One that the user blurred has fewer pixels than the screen.
    val wide = sharp.width / width.toFloat()
    val high = sharp.height / height.toFloat()
    val line = IntArray(sharp.width)
    val points = IntArray(across * down)
    for (y in 0 until down) {
        sharp.getPixels(line, 0, sharp.width, 0, ((top + y * STEP) * high).toInt().coerceIn(0, sharp.height - 1), sharp.width, 1)
        for (x in 0 until across) points[y * across + x] = line[((left + x * STEP) * wide).toInt().coerceIn(0, sharp.width - 1)]
    }
    return points
}

/** The same as a pane shows it: all the points that its blurred copy, which is small, has there. */
private fun Backdrop.softUnder(box: Rect): IntArray {
    val soft = soft
    val across = soft.width / width.toFloat()
    val down = soft.height / height.toFloat()
    val left = (box.left * across).toInt().coerceIn(0, soft.width - 1)
    val top = (box.top * down).toInt().coerceIn(0, soft.height - 1)
    val w = ceil(box.width * across).toInt().coerceIn(1, soft.width - left)
    val h = ceil(box.height * down).toInt().coerceIn(1, soft.height - top)
    return IntArray(w * h).also { soft.getPixels(it, 0, w, left, top, w, h) }
}
