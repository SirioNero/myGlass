package io.github.sirionero.myglass.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.apps.nameLetters
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.STILL_LIGHT
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.glass.drawEdge
import io.github.sirionero.myglass.glass.drawTile
import io.github.sirionero.myglass.glass.makeBackdrop
import io.github.sirionero.myglass.glass.rememberPanePainter
import io.github.sirionero.myglass.guest.guestRound
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.playing.Follow
import io.github.sirionero.myglass.playing.rememberSight
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.LINE
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.besideWords
import io.github.sirionero.myglass.widget.Live
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.Stand
import io.github.sirionero.myglass.widget.agenda
import io.github.sirionero.myglass.widget.agendaWords
import io.github.sirionero.myglass.widget.drawWidget
import io.github.sirionero.myglass.widget.inset
import io.github.sirionero.myglass.widget.pane
import io.github.sirionero.myglass.widget.playing
import io.github.sirionero.myglass.widget.rememberAgenda
import io.github.sirionero.myglass.widget.roundIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * The pictures of the apps are asked this large for a small drawing of the Home, whatever size the Home has them in; and
 * for one at least [WIDE] wide on the screen, as a phone among three that the welcome shows, [PICTURE_WIDE]. That is a
 * size that the Home does not keep for something else, as it keeps those of the search
 * ([io.github.sirionero.myglass.search.MARK]) and of the widgets ([io.github.sirionero.myglass.widget.WIDGET_ICON]): what
 * the welcome asked for goes with it.
 */
private val PICTURE = 30.dp
internal val PICTURE_WIDE = 42.dp

/**
 * From so wide on the screen a drawing of the Home has the names of the apps and the word of the search written, and not as lines.
 * The phone in the middle of the welcome is: 254 dp, 175 with letters twice as large, 172 on a screen of 360 by 640. The other
 * drawings are 132 wide at the most, and lines are read better there.
 */
private val WIDE = 160.dp

/**
 * How round the round rectangle is that holds the outline of a phone ([Squircle]) the closest, against the radius of that
 * outline. What lies on a drawing that has such corners stays in it: the shadow of the dock reaches them. The graphics
 * card works a round rectangle out as it draws, where the outline itself would be a picture again.
 */
internal const val HOLDS = 0.79f

/** On the button of the search, as on the Home: its ends, the lens or the room of a dot for each page, and what is between that and the word. */
private const val PILL_HIGH = 34f
private const val PILL_END = 16f
private const val PILL_LENS = 16f
private const val PILL_PAGE = 14f
private const val PILL_GAP = 6f

/**
 * What small drawings of the Home are made on: the [screen] of the Home, a [density] in which a dp of the Home is as
 * small as it is drawn, and the wallpaper as it lies on the Home, in so many pixels.
 */
@Immutable
class Small(val screen: DpSize, val density: Density, val backdrop: Backdrop?)

/**
 * For drawings of a Home as large as [screen], each of them this [width] wide, in the theme [look]: the one on the screen,
 * or another that who asks shows. The wallpaper is read once for all of them, as small as they are and away from the main
 * thread.
 */
@Composable
fun rememberSmall(settings: Settings, screen: DpSize, width: Dp, look: GlassTheme = LocalTheme.current.look): Small {
    val app = LocalContext.current.myGlass
    val density = LocalDensity.current
    val measure = remember(width, screen, density) { Density(density.density * (width / screen.width), density.fontScale) }
    val w = with(density) { width.roundToPx() }
    val h = (w * (screen.height / screen.width)).roundToInt()
    val backdrop by produceState<Backdrop?>(null, look.id, look.wallpaper, settings.photos[look.id], w, h) {
        value = withContext(Dispatchers.Default) { makeBackdrop(app.wallpaper(look, app.store.settings.value), w, h, with(measure) { 15.dp.toPx() }) }
    }
    // It goes with the drawings, or when another is read in its place, as that of a card of a theme does ([Backdrop.free]).
    DisposableEffect(backdrop) {
        val read = backdrop
        onDispose { read?.free() }
    }
    return remember(screen, measure, backdrop) { Small(screen, measure, backdrop) }
}

/**
 * One [page] of the Home with its dock, in small: where everything is and how large, in the colours of the theme and
 * under its glass. It is a drawing, and not a Home composed a second time: the icons are pictures made once, a name is
 * a line as long as it is. A widget shows what it shows there, on its pane if it has one: that is what the [stands] of
 * the Home say. What one of another app shows nobody else can draw: it is two lines, in the room it takes. How large the
 * icons are is read while it is drawn: under a finger that chooses it, nothing is composed again.
 *
 * One that is at least [WIDE] wide on the screen is a phone to look at, and not a map of where things are: the names
 * and the word of the search are written, as small as the rest, and the icons are asked larger.
 *
 * @param framed it has the corners and the edge of a phone; one that isn't has them from who shows it, which may change them
 * @param corners where it isn't [framed], how round the corners of its wallpaper are, in pixels: read as it is drawn. Who shows
 *   it then needs no cut of that shape, which on the graphics card is a picture of the cut, made again whenever the drawing
 *   changes size, as at each frame of a swipe: about 1 MB for a large one (the welcome). Its other things are far from the corners
 * @param whole said once there is all of it to see: the wallpaper and the icons
 */
@Composable
fun HomeSketch(
    small: Small,
    settings: Settings,
    page: Int,
    stands: Map<String, Stand>,
    live: State<Live>,
    iconSize: () -> Float,
    modifier: Modifier = Modifier,
    framed: Boolean = true,
    corners: () -> Float = { 0f },
    whole: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = context.myGlass
    val theme = LocalTheme.current
    // What lies on the Home has its ink here too, and its glass.
    val lies = theme.home
    val density = LocalDensity.current
    val painter = rememberPanePainter()
    val home = settings.home
    val installed by app.apps.all.collectAsState()
    // With what the apps put on the Home, a site or a contact: in the drawing too it is an icon among theirs.
    val byKey = iconsByKey(installed.orEmpty())
    val look = theme.look.icons
    val cut = Shaped.shape(context, look)
    val on = remember(home, page) { home.tiles.filter { it.page == page } }
    val docked = remember(home, byKey) { home.docked.filter { tile -> tile.folder?.apps?.any { it in byKey } ?: (tile.app in byKey) } }
    val written = small.screen.width * (small.density.density / density.density) >= WIDE
    val side = with(density) { (if (written) PICTURE_WIDE else PICTURE).roundToPx() }
    val wanted = remember(on, docked) { (on + docked).flatMap { it.folder?.apps?.take(PEEK) ?: it.widget?.parts?.map(Part::app) ?: listOfNotNull(it.app) }.distinct() }
    // Whether the icons there are now are those of the apps as they are, and not of none, before the apps are read.
    var made by remember { mutableStateOf(false) }
    val arts by produceState(emptyMap<String, ImageBitmap>(), wanted, byKey, look, lies.iconPlates, cut, side) {
        value = wanted.mapNotNull { key -> byKey[key]?.let { key to Shaped.icon(context, it, look, lies.iconPlates, side, cut).asImageBitmap() } }.toMap()
        made = installed != null
    }
    val said by rememberUpdatedState(whole)
    val all = made && small.backdrop != null
    LaunchedEffect(all) { if (all) said() }
    // What is written where it is: the names of the folders, as the Home has them, and the word of the search.
    val folders = remember(home, byKey, written) { if (written) looksOf(home, byKey, context.resources) else emptyMap() }
    val searchWord = stringResource(R.string.search)
    val lens = remember { PathParser().parsePathString(Glyph.Search.path).toPath() }
    val beside = besideWords()
    val bars = with(density) { WindowInsets.statusBars.getTop(this).toDp().value to WindowInsets.navigationBars.getBottom(this).toDp().value }
    val letter = density.nameLetters(settings.lettering.times).value
    val dockNames = settings.names && settings.dockNames
    val plays = remember(on) { on.any { it.widget?.playing()?.isNotEmpty() == true } }
    val sight = if (plays) rememberSight().apply { Follow { 0 } } else null
    val dated = remember(on) { on.any { it.widget?.agenda()?.isNotEmpty() == true } }
    val calendar = if (dated) rememberAgenda() else null
    val words = if (dated) remember(context, LocalConfiguration.current) { context.agendaWords() } else null
    // The Home has no larger icons than these, whatever size is saved. Worked out here, and not at each step of a finger.
    val most = remember(small.screen, bars, home.shape, letter, dockNames) {
        largest(small.screen.width.value, small.screen.height.value, bars.first, bars.second, home.shape, letter * NAME_HIGH, dockNames).size
    }
    // The corners of a phone, as small as the rest.
    val round = with(density) { with(small.density) { (small.screen.width * 0.105f).toPx() }.toDp() }
    Box(
        if (!framed) modifier else modifier
            .drawWithContent {
                drawContent()
                drawEdge(round, theme.ink.copy(alpha = 0.2f), 1.dp)
            }
            .clip(Squircle(round)),
    ) {
        // In here a dp is one of the Home: what the Home measures is drawn as it is, and comes out small.
        CompositionLocalProvider(LocalDensity provides small.density) {
            // Each text is laid out once, with room for the numbers of a month and what is beside it.
            val measurer = rememberTextMeasurer(cacheSize = 96)
            Canvas(Modifier.size(small.screen)) {
                val back = small.backdrop ?: return@Canvas
                val curve = corners()
                if (curve > 0f) {
                    // Its shader lays the wallpaper over all of the drawing, as the glass reads it.
                    drawOutline(Squircle(curve.toDp()).createOutline(size, layoutDirection, this), ShaderBrush(back.sharpShader))
                    drawContext.canvas.save()
                    drawContext.canvas.clipPath(Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(curve * HOLDS))) })
                } else {
                    drawImage(back.sharp.asImageBitmap(), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
                }
                val fit = fit(small.screen.width.value, small.screen.height.value, bars.first, bars.second, home.shape, minOf(iconSize(), most), letter * NAME_HIGH, dockNames)
                val icon = fit.icon.dp.toPx()
                val room = CELL_ROOM.dp.toPx()

                fun glass(pane: Pane, at: Offset, size: Size, of: GlassLook = lies.look.glass) = drawIntoCanvas {
                    painter.draw(it.nativeCanvas, this, back, of, STILL_LIGHT, pane, at, at, size)
                }

                fun picture(key: String, at: Offset, side: Float) {
                    val art = arts[key] ?: return
                    drawImage(
                        art,
                        dstOffset = IntOffset(at.x.roundToInt(), at.y.roundToInt()),
                        dstSize = IntSize(side.roundToInt(), side.roundToInt()),
                        colorFilter = if (look == IconLook.Glass) ColorFilter.tint(lies.icons.iconInk(key)) else null,
                        filterQuality = FilterQuality.Medium,
                    )
                }

                /**
                 * A name: written as the Home writes it, on one line in the middle of its cell, where the drawing is large
                 * enough to read it; or else a line as long as it is, of so many [letters], and no longer than its cell is wide.
                 */
                fun name(text: String, letters: Int, middle: Float, top: Float, wide: Float, colour: Color) {
                    val high = letter.dp.toPx()
                    if (written) {
                        val style = Type.Label.copy(color = colour, fontSize = letter.dp.toSp(), shadow = theme.halo(this, colour))
                        val laid = measurer.measure(text, style, TextOverflow.Ellipsis, softWrap = false, maxLines = 1, constraints = Constraints(maxWidth = (wide - 6.dp.toPx()).toInt().coerceAtLeast(0)))
                        drawText(laid, topLeft = Offset(middle - laid.size.width / 2f, top + (high * NAME_HIGH - laid.size.height) / 2))
                        return
                    }
                    val long = minOf(letters * high * 0.5f, wide - 6.dp.toPx()).coerceAtLeast(high)
                    val thick = high * 0.5f
                    drawRoundRect(colour.copy(alpha = 0.8f), Offset(middle - long / 2, top + (high * NAME_HIGH - thick) / 2), Size(long, thick), CornerRadius(thick / 2))
                }

                /** What is in a cell, or in so many of them, with its corner [at] this point. What is [docked] lies on a pane already, and has no other. */
                fun thing(tile: Tile, at: Offset, cell: Size, names: Boolean, ink: Color, docked: Boolean = false) {
                    val spec = tile.widget
                    val folder = tile.folder
                    val key = tile.app
                    val inside = Rect(at + Offset(room, room), Size(cell.width - room * 2, cell.height - room * 2))
                    when {
                        spec != null -> {
                            val stand = stands[tile.id] ?: Stand.before(spec.base, tile.panel)
                            spec.base.pane(theme, stand, spec.base.roundIn(inside.width.toDp().value))?.let { glass(it, inside.topLeft, inside.size, theme.under(stand.inked)) }
                            val parts = inside.deflate(spec.base.inset(stand.came).dp.toPx())
                            if (parts.isEmpty) return
                            inset(parts.left, parts.top, size.width - parts.right, size.height - parts.bottom) {
                                drawWidget(spec, stand, live.value, theme, measurer, arts, cut, painter, back, STILL_LIGHT, parts.topLeft, sight?.frame(), calendar?.value, words)
                            }
                        }
                        tile.guest != null -> {
                            val corner = inside.topLeft
                            val under = app.guests.behind[tile.guest.id]?.pane
                            if (under != null) {
                                glass(under, corner, inside.size, theme.under(under))
                            } else {
                                // With nothing under it only this says how much room it takes.
                                val line = Stroke(with(density) { 1.dp.toPx() })
                                val round = guestRound(inside.width.toDp().value, inside.height.toDp().value).dp
                                translate(corner.x, corner.y) { drawOutline(Squircle(round).createOutline(inside.size, layoutDirection, this), theme.onWallpaper.copy(alpha = 0.22f), style = line) }
                            }
                            // Where its first words would be. On a pane of the colour of the text they are of the colour of the glass.
                            val colour = if (under == null) theme.onWallpaper else if (under.tint == null) theme.ink else theme.named("theme")
                            val edge = 14.dp.toPx()
                            val thick = 7.dp.toPx()
                            if (inside.width > edge * 3 && inside.height > edge * 2 + thick) {
                                drawRoundRect(colour.copy(alpha = 0.8f), corner + Offset(edge, edge), Size(minOf(inside.width * 0.5f, 110.dp.toPx()), thick), CornerRadius(thick / 2))
                                if (inside.height > edge * 2 + thick * 3) {
                                    drawRoundRect(theme.accent, corner + Offset(edge, edge + thick * 2), Size(minOf(inside.width * 0.3f, 64.dp.toPx()), thick * 0.7f), CornerRadius(thick / 2))
                                }
                            }
                        }
                        folder != null -> {
                            val keys = folder.apps.filter { it in byKey }
                            if (keys.isEmpty()) return
                            val face = faceOf(tile, DpSize(cell.width.toDp(), cell.height.toDp()), fit.icon.dp, names).let { Size(it.width.toPx(), it.height.toPx()) }
                            val corner = at + Offset((cell.width - face.width) / 2, if (names) room else (cell.height - face.height) / 2)
                            val slab = Slab.of(tile.large, IntSize(face.width.roundToInt(), face.height.roundToInt()), keys.size, fit.icon.dp, cut)
                            if (docked) drawFolderTile(theme, corner, face, slab.pane.radius.toPx()) else glass(slab.pane, corner, face, slab.glass(lies))
                            for (index in 0 until minOf(keys.size, slab.minis.seen)) {
                                val square = slab.minis.square(index)
                                if (square.width <= 0f) continue
                                val side = square.width * face.width
                                // As on the Home, where drawings made for the glass of the theme lie on its colour if the folder is a veil.
                                if (look == IconLook.Glass && lies.icons !== lies) drawTile(lies.tile, corner + square.topLeft * face.width, Size(side, side), side * (cut.radius ?: 0.5f), theme.look.glass.corner)
                                picture(keys[index], corner + square.topLeft * face.width, side)
                            }
                            if (names) name(folders[tile.id]?.name.orEmpty(), folder.name?.length ?: 7, at.x + cell.width / 2, corner.y + face.height + NAME_GAP.dp.toPx(), cell.width, ink)
                        }
                        key != null -> {
                            val entry = byKey[key] ?: return
                            val corner = at + Offset((cell.width - icon) / 2, if (names) room else (cell.height - icon) / 2)
                            if (look == IconLook.Glass) {
                                val round = icon * (cut.radius ?: 0.5f)
                                if (docked) drawTile(lies.tile, corner, Size(icon, icon), round, theme.look.glass.corner) else glass(Pane.Icon.copy(radius = round.toDp()), corner, Size(icon, icon), lies.icons.small)
                            } else if (key !in arts) {
                                // Its picture is on its way.
                                drawRoundRect(ink.copy(alpha = 0.16f), corner, Size(icon, icon), CornerRadius(icon * IconArt.RADIUS))
                            }
                            picture(key, corner, icon)
                            if (names) name(entry.label, entry.label.length, at.x + cell.width / 2, corner.y + icon + NAME_GAP.dp.toPx(), cell.width, ink)
                        }
                    }
                }

                val cell = Size(fit.cellW.dp.toPx(), fit.cellH.dp.toPx())
                for (tile in on) {
                    thing(tile, Offset(PAGE_SIDE.dp.toPx() + cell.width * tile.col, fit.top.dp.toPx() + cell.height * tile.row), Size(cell.width * tile.w, cell.height * tile.h), settings.names, theme.onWallpaper)
                }
                // The way into search and the dock, which are on every page.
                if (written) {
                    // As the Home has it: the lens and the word, and the pill as wide as they are.
                    val word = measurer.measure(searchWord, Type.Small.copy(color = lies.ink, fontWeight = FontWeight.Medium), softWrap = false, maxLines = 1)
                    val pages = home.pages
                    val glyph = (PILL_LENS * beside).dp.toPx()
                    val sign = if (pages > 1) (PILL_PAGE * pages).dp.toPx() else glyph
                    val pill = Size(PILL_END.dp.toPx() * 2 + sign + PILL_GAP.dp.toPx() + word.size.width, PILL_HIGH.dp.toPx())
                    val corner = Offset((size.width - pill.width) / 2, fit.searchTop.dp.toPx())
                    glass(Pane.Pill.copy(radius = (PILL_HIGH / 2).dp), corner, pill)
                    val from = corner.x + PILL_END.dp.toPx()
                    if (pages > 1) {
                        for (i in 0 until pages) {
                            drawCircle(lies.ink.copy(alpha = if (i == page) 1f else 0.32f), 3.4.dp.toPx(), Offset(from + (PILL_PAGE * i + PILL_PAGE / 2).dp.toPx(), corner.y + pill.height / 2))
                        }
                    } else {
                        val k = glyph / 24f
                        translate(from, corner.y + (pill.height - glyph) / 2) {
                            scale(k, k, pivot = Offset.Zero) {
                                drawPath(lens, lies.ink, style = Stroke((LINE * beside).toPx() / k, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                        }
                    }
                    drawText(word, topLeft = Offset(from + sign + PILL_GAP.dp.toPx(), corner.y + (pill.height - word.size.height) / 2))
                } else {
                    val pill = Size(104.dp.toPx(), 34.dp.toPx())
                    glass(Pane.Pill.copy(radius = 17.dp), Offset((size.width - pill.width) / 2, fit.searchTop.dp.toPx()), pill)
                }
                glass(Pane.Bar, Offset(12.dp.toPx(), fit.dockTop.dp.toPx()), Size(size.width - 24.dp.toPx(), fit.dockH.dp.toPx()))
                val wide = fit.dockW.dp.toPx()
                val left = 18.dp.toPx()
                val gap = (size.width - left * 2 - docked.size * wide) / (docked.size + 1)
                docked.forEachIndexed { index, tile ->
                    thing(tile, Offset(left + gap * (index + 1) + wide * index, fit.dockTop.dp.toPx()), Size(wide, fit.dockH.dp.toPx()), dockNames, lies.ink, docked = true)
                }
                if (curve > 0f) drawContext.canvas.restore()
            }
        }
    }
}

/**
 * How the widgets of [page] stand in a drawing of [small], in the theme [drawn] that it is drawn in: worked out on the
 * drawing's own wallpaper, each where the drawing has it, as the Home works out its own ([Stands]). Null until there are
 * the wallpaper and the theme, and then until it is known.
 */
@Composable
internal fun sketchStands(small: Small, settings: Settings, page: Int, drawn: Theme?, live: State<Live>): Map<String, Stand>? {
    val density = LocalDensity.current
    val bars = with(density) { WindowInsets.statusBars.getTop(this).toDp().value to WindowInsets.navigationBars.getBottom(this).toDp().value }
    val letter = density.nameLetters(settings.lettering.times).value
    val home = settings.home
    val dockNames = settings.names && settings.dockNames
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val stands by produceState<Map<String, Stand>?>(null, small, drawn, home, page, bars, letter, dockNames, settings.iconSize) {
        val back = small.backdrop ?: return@produceState
        val on = drawn ?: return@produceState
        val wide = small.screen.width.value
        val high = small.screen.height.value
        val most = largest(wide, high, bars.first, bars.second, home.shape, letter * NAME_HIGH, dockNames).size
        val fit = fit(wide, high, bars.first, bars.second, home.shape, minOf(settings.iconSize, most), letter * NAME_HIGH, dockNames)
        // In the pixels of the drawing, which are those of its wallpaper: as HomeSketch has them.
        val k = small.density.density
        val places = home.tiles.filter { it.page == page && it.widget != null }.map { tile ->
            val left = PAGE_SIDE + fit.cellW * tile.col
            val top = fit.top + fit.cellH * tile.row
            tile to Rect((left + CELL_ROOM) * k, (top + CELL_ROOM) * k, (left + fit.cellW * tile.w - CELL_ROOM) * k, (top + fit.cellH * tile.h - CELL_ROOM) * k)
        }
        value = standing(on, back, small.density, measurer, live.value, places)
    }
    return stands
}
