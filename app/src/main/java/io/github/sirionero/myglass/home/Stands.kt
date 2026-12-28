package io.github.sirionero.myglass.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Veil
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.glass.coverOver
import io.github.sirionero.myglass.glass.lights
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.playing.Laid
import io.github.sirionero.myglass.playing.PlayingLayout
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.widget.AgendaLaid
import io.github.sirionero.myglass.widget.AgendaLayout
import io.github.sirionero.myglass.widget.Asked
import io.github.sirionero.myglass.widget.Dated
import io.github.sirionero.myglass.widget.DayLaid
import io.github.sirionero.myglass.widget.Ground
import io.github.sirionero.myglass.widget.Leaf
import io.github.sirionero.myglass.widget.Live
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.Pieces
import io.github.sirionero.myglass.widget.Seen
import io.github.sirionero.myglass.widget.Spot
import io.github.sirionero.myglass.widget.Stand
import io.github.sirionero.myglass.widget.Standing
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.agenda
import io.github.sirionero.myglass.widget.day
import io.github.sirionero.myglass.widget.dayNames
import io.github.sirionero.myglass.widget.days
import io.github.sirionero.myglass.widget.fit
import io.github.sirionero.myglass.widget.inset
import io.github.sirionero.myglass.widget.longest
import io.github.sirionero.myglass.widget.marks
import io.github.sirionero.myglass.widget.plain
import io.github.sirionero.myglass.widget.playing
import io.github.sirionero.myglass.widget.stands
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Under what a widget draws, one point of the wallpaper is read every so many pixels, each way, */
private const val STEP = 4

/** and one in so many is left out at each end: a speck isn't what the writing lies on. */
private const val SPECKS = 50

/** How long, in milliseconds, the theme and the wallpaper have to be the same before anything is worked out for a Home that a page of ours covers. */
private const val RESTS = 150L

/**
 * What the widgets of a Home are seen on, and in which colours: its wallpaper, the [veil] that its glass is made of, if it
 * isn't that of the theme, and all else that is [said] by the theme of how one stands there. With the same, how deep the
 * glass is or how the icons look changes nothing of it.
 */
internal data class Scenery(private val said: List<Any>, val veil: Veil?, val backdrop: Backdrop)

/** How the widgets stand on this one, as the Home has said it, or until it says it. */
internal fun Standing.on(scenery: Scenery?): Map<String, Stand> = on(scenery, scenery?.veil)

/** The one that is on the screen, or null while it has no wallpaper. */
@Composable
internal fun scenery(): Scenery? {
    // The same for who says how a widget stands and for who draws it, which is on the Home.
    val theme = LocalTheme.current.own
    val backdrop = LocalBackdrop.current ?: return null
    return remember(theme, backdrop) {
        val look = theme.look
        Scenery(listOf(look.id, look.ink, look.accent, look.turnedAccent ?: 0, theme.litBy ?: 0, look.palette, look.glass.tint, look.glass.cover, theme.onWallpaper, theme.onItsOwn), theme.veils, backdrop)
    }
}

/** All that [Stands] goes by. */
private data class Scene(val scenery: Scenery, val grid: Grid, val widgets: List<Tile>)

/**
 * Says how each widget of myGlass stands on this Home ([HomeState.stands]): which has a pane under it, and in which
 * colours it is read where it is. Worked out away from the main thread when the theme, the wallpaper, a widget or its
 * place change, and never while something is drawn. While something is in the user's fingers, or a side of a widget, all
 * of them stay as they were when it was taken: no pane comes or goes beside it, and there is nothing to work out for an
 * icon that only moves.
 * And while a page of ours covers the Home, where a theme is tried or a slider moved, it waits until that rests ([RESTS]).
 */
@Composable
internal fun Stands(home: HomeLayout, grid: Grid, state: HomeState, live: State<Live>) {
    val theme = LocalTheme.current
    val scenery = scenery() ?: return
    val backdrop = scenery.backdrop
    val app = LocalContext.current.myGlass
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val widgets = remember(home) { home.tiles.filter { it.widget != null } }
    val scene = Scene(scenery, grid, widgets)
    var settled by remember { mutableStateOf(scene) }
    if (state.carried == null && state.trial == null) settled = scene
    LaunchedEffect(settled) {
        if (state.over(app.store.settings.value) != null) delay(RESTS)
        val places = widgets.map { tile ->
            tile to Rect(
                grid.left + tile.col * grid.cellW + grid.room,
                grid.top + tile.row * grid.cellH + grid.room,
                grid.left + (tile.col + tile.w) * grid.cellW - grid.room,
                grid.top + (tile.row + tile.h) * grid.cellH - grid.room,
            )
        }
        val plain = widgets.filter { it.widget?.base?.plain == true }.mapTo(mutableSetOf()) { it.id }
        state.stands = Standing(standing(theme, backdrop, density, measurer, live.value, places), scenery, plain)
    }
}

/**
 * How these widgets stand, by the id of the tile of each: each in its box of the screen, with that wallpaper behind it. For
 * the Home, and for a page that shows what they will be there. Called on the main thread; most of it is done away from it.
 *
 * @param accents for such a page, whether what is written in the accent is in it on the Home ([Standing.accented])
 */
internal suspend fun standing(
    theme: Theme,
    backdrop: Backdrop,
    density: Density,
    measurer: TextMeasurer,
    now: Live,
    widgets: List<Pair<Tile, Rect>>,
    accents: Boolean = true,
): Map<String, Stand> {
    val glass = theme.look.glass
    // At their longest: nobody works this out again because the day changed.
    val texts = withContext(Dispatchers.Default) {
        widgets.associate { (tile, _) -> tile.id to tile.widget?.parts.orEmpty().map { if (it.kind == PartKind.Text) longest(it.text, now) else "" } }
    }
    // What only the main thread can say: how large the texts of each are laid out where it is.
    val places = widgets.mapNotNull { (tile, box) ->
        val spec = tile.widget ?: return@mapNotNull null
        val laid = spec.parts.mapIndexed { at, part ->
            val text = texts.getValue(tile.id)[at]
            if (text.isBlank()) null else measurer.fit(density, text, part, Size(part.w * box.width, part.h * box.height))
        }
        Triple(tile, box, laid)
    }
    // And how wide the names of a date are, where a widget shows one: measured there too, once.
    val names = if (widgets.any { (tile, _) -> tile.widget?.days()?.isNotEmpty() == true }) measurer.dayNames(density, now.locale, now.now.year) else null
    return withContext(Dispatchers.Default) {
        val asked = places.map { (tile, box, laid) ->
            val spec = checkNotNull(tile.widget)
            val base = spec.base
            val written = { at: Int -> laid[at]?.let { it.size.width / (spec.parts[at].w * box.width) } }
            // On a pane its parts are further in, and so much smaller, if it is one that comes.
            val inner = box.deflate(with(density) { base.inset(framed = true).dp.toPx() })
            // Behind each piece of what plays, where it is without a pane, and with one.
            val playing = { at: Int ->
                fun behind(box: Rect, stand: Stand): Pair<Laid, (Rect) -> Rect> = with(density) {
                    val laid = base.playing(spec.parts[at], Size(box.width.toDp().value, box.height.toDp().value), stand, fontScale)
                    laid to { piece -> piece.translate(laid.at).let { Rect(box.left + it.left.dp.toPx(), box.top + it.top.dp.toPx(), box.left + it.right.dp.toPx(), box.top + it.bottom.dp.toPx()) } }
                }
                val (bare, onScreen) = behind(box, Stand(bare = true))
                val (framed, onPane) = behind(inner, if (base.inset(framed = true) > 0f) Stand(came = true) else Stand())
                val here = bare.layout.grounds()
                val there = framed.layout.grounds()
                fun List<Rect>.all(lights: (Rect) -> ClosedFloatingPointRange<Float>) =
                    map(lights).reduceOrNull { a, b -> min(a.start, b.start)..max(a.endInclusive, b.endInclusive) }
                fun seen(here: List<Rect>, there: List<Rect>, body: Float): Seen? {
                    val sharp = here.map(onScreen)
                    val under = sharp.all { lights(backdrop.seenUnder(it), SPECKS) } ?: return null
                    return Seen(under, checkNotNull(there.map(onPane).ifEmpty { sharp }.all { lights(backdrop.softUnder(it)) }), body * bare.layout.letters)
                }
                Pieces(
                    seen(here.words, there.words, PlayingLayout.SMALL),
                    seen(listOfNotNull(here.label), listOfNotNull(there.label), PlayingLayout.LABEL),
                    seen(here.signs, there.signs, 0f),
                )
            }
            // The same for the events, and the colour behind the lines of the calendars: as it is seen there, and under a pane.
            val agenda = { at: Int ->
                fun behind(box: Rect, stand: Stand): Pair<AgendaLaid, (Rect?) -> Rect?> = with(density) {
                    val laid = base.agenda(spec.parts[at], Size(box.width.toDp().value, box.height.toDp().value), stand, fontScale)
                    laid to { piece -> piece?.translate(laid.at)?.let { Rect(box.left + it.left.dp.toPx(), box.top + it.top.dp.toPx(), box.left + it.right.dp.toPx(), box.top + it.bottom.dp.toPx()) } }
                }
                val (bare, onScreen) = behind(box, Stand(bare = true))
                val (framed, onPane) = behind(inner, if (base.inset(framed = true) > 0f) Stand(came = true) else Stand())
                val here = bare.layout.grounds()
                val there = framed.layout.grounds()
                fun seen(here: Rect?, there: Rect?, body: Float): Seen? {
                    val sharp = onScreen(here) ?: return null
                    return Seen(lights(backdrop.seenUnder(sharp), SPECKS), lights(backdrop.softUnder(onPane(there) ?: sharp)), body * bare.layout.letters)
                }
                Dated(
                    seen(here.words, there.words, AgendaLayout.SMALL),
                    seen(here.label, there.label, AgendaLayout.LABEL),
                    onScreen(here.lines)?.let { mean(backdrop.seenUnder(it)) },
                    onPane(there.lines)?.let { mean(backdrop.softUnder(it)) },
                )
            }
            // The same for today and its month: behind what is in the colour of the text, and behind the name.
            val day = { at: Int ->
                fun behind(box: Rect, stand: Stand): Pair<DayLaid, (Rect?) -> Rect?> = with(density) {
                    val laid = base.day(spec.parts[at], Size(box.width.toDp().value, box.height.toDp().value), stand, fontScale, checkNotNull(names))
                    laid to { piece -> piece?.translate(laid.at)?.let { Rect(box.left + it.left.dp.toPx(), box.top + it.top.dp.toPx(), box.left + it.right.dp.toPx(), box.top + it.bottom.dp.toPx()) } }
                }
                val (bare, onScreen) = behind(box, Stand(bare = true))
                val (framed, onPane) = behind(inner, if (base.inset(framed = true) > 0f) Stand(came = true) else Stand())
                val here = bare.layout.grounds()
                val there = framed.layout.grounds()
                fun seen(here: Rect?, there: Rect?, body: Float): Seen? {
                    val sharp = onScreen(here) ?: return null
                    return Seen(lights(backdrop.seenUnder(sharp), SPECKS), lights(backdrop.softUnder(onPane(there) ?: sharp)), body)
                }
                Leaf(seen(here.words, there.words, here.body), seen(here.label, there.label, bare.layout.label?.size ?: 0f))
            }
            val marks = spec.marks(written, { theme.named(it).toArgb() }, playing, agenda, day) { at ->
                val part = spec.parts[at]
                // As high as its box, where a shorter text may be laid out larger, and no wider than what is written.
                fun place(box: Rect): Rect {
                    val room = part.w * box.width
                    val wide = room * (written(at) ?: 1f)
                    val left = box.left + part.x * box.width + part.align.from(room, wide)
                    return Rect(left, box.top + part.y * box.height, left + wide, box.top + (part.y + part.h) * box.height)
                }
                val body = laid[at]?.let { with(density) { it.layoutInput.style.fontSize.toDp().value } } ?: 0f
                Seen(lights(backdrop.seenUnder(place(box)), SPECKS), lights(backdrop.softUnder(place(inner))), body)
            }
            val tint = when (base.ground) {
                Ground.Colour -> theme.named(base.colour ?: "accent").toArgb()
                Ground.Glass -> base.colour?.let { theme.named(it).toArgb() } ?: hexToArgb(glass.tint) ?: 0
                Ground.None, Ground.Auto -> hexToArgb(glass.tint) ?: 0
            }
            val cover = when (base.ground) {
                Ground.Colour -> 1f - (base.clear ?: 0.08f)
                Ground.Glass -> base.clear?.let { 1f - it } ?: glass.cover
                // The pane that comes: never less than that of the other widgets, and enough for what is behind this one, wherever
                // the user has the slider: it is to be read on.
                Ground.None, Ground.Auto -> max(glass.cover, theme.drawn.coverOver(lights(backdrop.softUnder(box))))
            }
            val spot = Spot(tile.page, tile.col, tile.row, tile.w, tile.h)
            Asked(tile.id, base, spot, tile.panel, marks, brightness(tint), cover, min(inner.width / box.width, inner.height / box.height))
        }
        // The accent that the Home has of its own: the colour of its photo, if so it is chosen, or the one of a turned Home.
        val accent = theme.litBy?.toArgb() ?: if (theme.veils?.turned == true) theme.look.turnedAccent?.let(::hexToArgb) else null
        stands(asked, theme.onWallpaper.toArgb(), theme.ink.toArgb(), theme.onItsOwn, theme.veils, accent, accents)
    }
}

/**
 * How one widget stands in a [box] of the screen that is not on the Home, or null until that is known: worked out when the
 * box is, and again when [spec], or what else is given as the [key], or the theme, or the wallpaper change.
 *
 * @param accents whether what is written in the accent is in it on the Home ([Standing.accented]): it is shown as it will be there
 * @param panel whether a pane may come under it, as the menu of a tile says it
 */
@Composable
internal fun standIn(box: Rect?, spec: WidgetSpec, live: Live, accents: Boolean, key: Any = spec, panel: Panel = Panel.Auto): State<Stand?> {
    val theme = LocalTheme.current
    val backdrop = LocalBackdrop.current
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer(cacheSize = 0)
    return produceState<Stand?>(null, key to panel, accents, theme, backdrop, box) {
        if (box == null || backdrop == null) return@produceState
        val tile = Tile(id = "one", widget = spec, w = spec.w, h = spec.h, panel = panel)
        value = standing(theme, backdrop, density, measurer, live, listOf(tile to box), accents).getValue(tile.id)
    }
}

/** All these points of the wallpaper together: the colour that they make. */
private fun mean(points: IntArray): Int {
    var red = 0L
    var green = 0L
    var blue = 0L
    for (point in points) {
        red += point shr 16 and 0xFF
        green += point shr 8 and 0xFF
        blue += point and 0xFF
    }
    val many = points.size.coerceAtLeast(1)
    return (0xFF shl 24) or ((red / many).toInt() shl 16) or ((green / many).toInt() shl 8) or (blue / many).toInt()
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
    val wide = sharp.width / part.width.toFloat()
    val high = sharp.height / part.height.toFloat()
    val line = IntArray(sharp.width)
    val points = IntArray(across * down)
    for (y in 0 until down) {
        sharp.getPixels(line, 0, sharp.width, 0, ((top - part.top + y * STEP) * high).toInt().coerceIn(0, sharp.height - 1), sharp.width, 1)
        for (x in 0 until across) points[y * across + x] = line[((left - part.left + x * STEP) * wide).toInt().coerceIn(0, sharp.width - 1)]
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
