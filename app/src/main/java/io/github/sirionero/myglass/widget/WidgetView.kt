package io.github.sirionero.myglass.widget

import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.glass.Backdrop
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.LocalLight
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.PanePainter
import io.github.sirionero.myglass.glass.STILL_LIGHT
import io.github.sirionero.myglass.glass.drawTile
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.glass.held
import io.github.sirionero.myglass.glass.inSight
import io.github.sirionero.myglass.glass.rememberPanePainter
import io.github.sirionero.myglass.glass.sampleFor
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.playing.Follow
import io.github.sirionero.myglass.playing.Frame
import io.github.sirionero.myglass.playing.Inks
import io.github.sirionero.myglass.playing.Key
import io.github.sirionero.myglass.playing.Sight
import io.github.sirionero.myglass.playing.drawPlaying
import io.github.sirionero.myglass.playing.rememberSample
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Plates
import io.github.sirionero.myglass.ui.DisplayFont
import io.github.sirionero.myglass.ui.Keeps
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.TextFont
import io.github.sirionero.myglass.ui.Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.time.format.TextStyle as DayStyle
import java.time.temporal.WeekFields
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The pane a widget lies on, or null when its parts lie on the wallpaper; with corners as [round] as it is where it is ([roundIn]). */
fun Base.pane(theme: Theme, round: Float = radius): Pane? = when (ground) {
    Ground.None, Ground.Auto -> null
    Ground.Glass -> Pane.Card.copy(radius = round.dp, tint = colour?.let(theme::named), cover = clear?.let { 1f - it }, relief = relief)
    Ground.Colour -> Pane.Card.copy(radius = round.dp, tint = theme.named(colour ?: "accent"), cover = 1f - (clear ?: 0.08f), relief = relief)
}

/** The same where it stands like this on the Home: on the pane that came under it, which is of the glass that [Theme.under] says, or without the glass that was taken away. */
fun Base.pane(theme: Theme, stand: Stand, round: Float = radius): Pane? = when {
    stand.came -> Pane.Card.copy(radius = round.dp, cover = stand.cover, relief = relief)
    stand.bare -> null
    else -> pane(theme, round)
}

/**
 * What a widget has in place of a pane of its own, an icon of glass or a part that is glass, where there is a pane under
 * all of it already: a flat tile, with a hint of the ink. On a pane of another colour, the one that its file chose or the
 * veil of a turned Home, it is of the colour of the glass of the theme, which what is on it was drawn for. An icon that goes
 * with the Home has the one it has in the dock ([Theme.tile]). Null for one right on the wallpaper, where they are the glass
 * they are.
 */
private fun Base.tileOn(theme: Theme, stand: Stand): Color? = when {
    !stand.paned(this) -> null
    stand.themed(this) || stand.inked && theme.veils?.turned == false -> theme.tile
    else -> theme.plate
}

/** Draws a widget. Everything is on one canvas, so a widget costs the same with two parts or twenty. */
@Composable
fun WidgetView(spec: WidgetSpec, live: Live, modifier: Modifier = Modifier, stand: Stand = Stand(), lifted: Boolean = true, round: Float = spec.base.radius, framed: Boolean = false) =
    WidgetView(spec, rememberUpdatedState(live), modifier, stand, lifted, round = round, framed = framed)

/**
 * The same for one that stays, on the Home: what it shows is read while it is drawn, and a minute that passes composes
 * nothing. The Home says how it stands there: what it has under it, and the colours that are read. With a pane its parts
 * are further in than without, and they would jump there: it fades from one into the other.
 *
 * @param lifted whether its pane casts a shadow, as on the wallpaper
 * @param playing where it shows what plays: only on the Home. Anywhere else a part that does has a song that nobody has played
 * @param agenda what the calendar has, where it shows the events: only on the Home. Anywhere else there are events that nobody has
 * @param round how round the corners of its pane are, as it is where it is: whoever knows how wide that is says it ([roundIn])
 * @param framed whether its parts are as far in as on a pane that comes, where there is none: a window of a page has moved them. The
 * parts that lay themselves out are laid out as on that pane ([Base.playing])
 */
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun WidgetView(spec: WidgetSpec, live: State<Live>, modifier: Modifier = Modifier, stand: Stand = Stand(), lifted: Boolean = true, playing: Sight? = null, agenda: State<Agenda?>? = null, round: Float = spec.base.radius, framed: Boolean = false) {
    // Its file names the colours of the theme; what is of another on this Home is said by how it stands there.
    val theme = LocalTheme.current.own
    val painter = rememberPanePainter()
    val measurer = rememberTextMeasurer(cacheSize = 48)
    val shape = Shaped.shape(LocalContext.current, theme.look.icons)
    // How large the widget is, in pixels, for whoever reads its photos. Nothing that is composed reads it.
    val room = remember { mutableStateOf(IntSize.Zero) }
    val pictures = rememberPictures(spec, theme.look.icons, LocalTheme.current.iconPlates, shape) { room.value }
    // Where it shows today, TalkBack says all of the date, also where only its number is seen. It is read when it is said: a minute
    // that passes composes nothing.
    val said = if (spec.days().isEmpty()) Modifier else Modifier.semantics { stateDescription = live.value.run { DayWords.spoken(now.toLocalDate(), locale) } }
    val measured = modifier.onSizeChanged { room.value = it }.then(said)
    val plays = spec.parts.any { it.kind == PartKind.Playing }
    if (plays && playing != null) playing.Follow { density -> spec.coverSide(room.value, stand, density, framed) }
    val sight = if (!plays) null else playing ?: rememberSample()
    val dated = spec.parts.any { it.kind == PartKind.Agenda }
    val calendar = if (!dated) null else agenda ?: rememberAgendaSample()
    val context = LocalContext.current
    val words = if (!dated) null else remember(context, LocalConfiguration.current) { context.agendaWords() }
    updateTransition(stand, label = "stand").Crossfade(measured, tween(Motion.STAND), contentKey = { it.paned(spec.base) }) {
        Drawn(spec, live, it, lifted, theme, measurer, pictures, shape, painter, sight, calendar, words, round, framed)
    }
}

/** How many pixels the largest cover that it shows has on a side, in a widget that has so many of them. */
private fun WidgetSpec.coverSide(size: IntSize, stand: Stand, density: Density, framed: Boolean): Int = with(density) {
    val inset = base.inset(stand.came)
    val room = Size(size.width.toDp().value - inset * 2, size.height.toDp().value - inset * 2)
    playing().maxOf { base.playing(parts[it], room, stand, fontScale, framed).layout.cover.width }.dp.roundToPx()
}

/** A widget on its pane, or without one. */
@Composable
private fun Drawn(
    spec: WidgetSpec,
    live: State<Live>,
    stand: Stand,
    lifted: Boolean,
    theme: Theme,
    measurer: TextMeasurer,
    pictures: Map<String, ImageBitmap>,
    shape: IconShape,
    painter: PanePainter,
    sight: Sight?,
    calendar: State<Agenda?>?,
    words: AgendaWords?,
    round: Float,
    framed: Boolean,
) {
    val backdrop = LocalBackdrop.current
    val light = LocalLight.current
    val place = remember { Place() }
    val pane = spec.base.pane(theme, stand, round)
    val inset = spec.base.inset(stand.came).dp
    // Only a pane needs the light, and to know where it is: without any, a widget is not drawn again when these change.
    // On a pane there is none ([tileOn]).
    val panes = !stand.paned(spec.base) && spec.parts.any { it.kind == PartKind.Pane || (it.kind == PartKind.App && theme.look.icons == IconLook.Glass) }
    val glass = theme.under(stand.inked).run { if (lifted) this else copy(shade = 0f) }
    // One that shows only what plays, or the events, has nothing to do with the minutes: one that passes doesn't draw it again. The
    // events say themselves when what they show changes.
    val timed = spec.parts.any { it.kind != PartKind.Playing && it.kind != PartKind.Agenda }
    // The parts are not in the layer of the pane under them, which is drawn again with the light and with a page that turns.
    Box(Modifier.fillMaxSize().onGloballyPositioned { place.told(it, panes) }.then(if (pane != null) Modifier.glass(pane, glass).graphicsLayer { } else Modifier)) {
        Canvas(Modifier.fillMaxSize().padding(inset)) {
            // Out of sight, on another page or behind the list of the apps, it keeps what it showed: it reads nothing
            // that changes, and is not drawn again.
            if (place.shows() || place.live == null) {
                place.live = if (timed) live.value else Snapshot.withoutReadObservation { live.value }
                place.playing = sight?.frame()
                place.agenda = calendar?.value
                if (panes) place.light = light.value
            }
            val now = place.live ?: return@Canvas
            val origin = place.origin + Offset(inset.toPx(), inset.toPx())
            drawWidget(spec, stand, now, theme, measurer, pictures, shape, painter, backdrop, place.light, origin, place.playing, place.agenda, words, framed, round) { key -> sight?.push(key)?.scale ?: 1f }
        }
    }
}

/**
 * All that a widget shows, on a canvas as large as the room that its parts have, which is at [origin] on the wallpaper:
 * in the colours that it takes there, as it [stand]s.
 *
 * @param playing what plays, where it shows that: without, there is nothing in the place of it
 * @param agenda what the calendar has, where it shows the events, and the [words] they are written with: without, today alone
 * @param framed whether a window of a page has moved its parts in, as a pane that comes does ([WidgetView])
 * @param round how round the corners of its pane are, as it is where it is: as wide as the canvas and the parts are in from it ([roundIn])
 * @param pushed how large each key of that is, under a finger
 */
internal fun DrawScope.drawWidget(
    spec: WidgetSpec,
    stand: Stand,
    live: Live,
    theme: Theme,
    measurer: TextMeasurer,
    pictures: Map<String, ImageBitmap>,
    shape: IconShape,
    painter: PanePainter,
    backdrop: Backdrop?,
    light: Offset,
    origin: Offset,
    playing: Frame? = null,
    agenda: Agenda? = null,
    words: AgendaWords? = null,
    framed: Boolean = false,
    round: Float = spec.base.roundIn(size.width.toDp().value + spec.base.inset(stand.came) * 2),
    pushed: (Key) -> Float = { 1f },
) {
    val layered by lazy(LazyThreadSafetyMode.NONE) { spec.parts.layered() }
    val tile = spec.base.tileOn(theme, stand)
    // On a Home with no veil a pane of the glass of the theme is of the glass of the Home, which the accent of its photo was told for.
    val lit = theme.veils == null && theme.litBy != null && stand.themed(spec.base)
    val icons = if (stand.ofHome(spec.base) || lit) theme.home.icons else theme

    /** What the Home says of the colour of this [name] in the part that is there, which it has [given]: or nothing, and it is that of the theme. */
    fun told(at: Int, name: String, given: Int?): Color = when {
        given != null -> Color(given)
        // On that pane what is in the accent has the one of the Home until the Home says what is read there, and the ink is the theme's.
        lit && at !in layered && name == "accent" && stand.colours.isEmpty() && spec.parts[at].kind != PartKind.Pane -> theme.home.accent
        !stand.ofHome(spec.base) || at in layered -> Color.Unspecified
        // Right on the wallpaper, or on the veil of the Home, it is written like the names of the apps until the Home says
        // what is read there, and what is in the accent has that of the Home.
        name == "ink" -> theme.onWallpaper
        name == "accent" && stand.colours.isEmpty() && spec.parts[at].kind != PartKind.Pane -> theme.home.accent
        else -> Color.Unspecified
    }
    spec.parts.forEachIndexed { at, part ->
        val given = stand.colours.getOrNull(at)
        if (part.kind == PartKind.Playing) {
            fun colour(name: String, given: Int?) = told(at, name, given).takeOrElse { theme.named(name) }.let { it.copy(alpha = it.alpha * part.alpha) }
            val inks = Inks(colour("ink", given), colour(part.colour, spec.label(at)?.let(stand.colours::getOrNull)), tile ?: icons.tile, icons, part.alpha)
            val laid = spec.base.playing(part, Size(size.width.toDp().value, size.height.toDp().value), stand, fontScale, framed)
            if (playing != null) drawPlaying(playing, laid, inks, theme, shape, measurer, live.locale, pushed, coverRound(laid.layout.cover.width, stand.paned(spec.base) || framed, round))
            return@forEachIndexed
        }
        if (part.kind == PartKind.Agenda) {
            fun colour(name: String, given: Int?) = told(at, name, given).takeOrElse { theme.named(name) }.let { it.copy(alpha = it.alpha * part.alpha) }
            val ink = colour("ink", given)
            val behind = spec.agendaBehind(at, stand.paned(spec.base))?.let(stand.colours::getOrNull)
            val inks = AgendaInks(ink, colour(part.colour, spec.agendaLabel(at)?.let(stand.colours::getOrNull)), spec.base.agendaGround(stand, theme, behind, ink), part.alpha)
            val laid = spec.base.agenda(part, Size(size.width.toDp().value, size.height.toDp().value), stand, fontScale, framed)
            if (words != null) drawAgenda(agenda, live.now.toLocalDate(), laid, inks, words, measurer)
            return@forEachIndexed
        }
        val told = told(at, part.colour, given)
        // The middle of a dial, with its second hand, and the disc of today in a month are in the accent with nothing in the file that
        // says so: on a turned Home, or on one with the accent of its photo, it is that of the Home, as for the parts whose file names it;
        // where that has no veil, on a pane of the glass of the theme too.
        val accents = if (((theme.veils?.turned == true || theme.litBy != null) && stand.ofHome(spec.base) || lit) && at !in layered) theme.home else theme
        if (part.kind == PartKind.Date) {
            // As the events: what is written in the colour of the text, and the name in that of the part; today on a disc, as a month had it.
            fun colour(name: String, given: Int?) = told(at, name, given).takeOrElse { theme.named(name) }.let { it.copy(alpha = it.alpha * part.alpha) }
            val inks = DayInks(colour("ink", given), colour(part.colour, spec.dayLabel(at)?.let(stand.colours::getOrNull)), accents.accent, accents.onAccent)
            val today = live.now.toLocalDate()
            val first = WeekFields.of(live.locale).firstDayOfWeek
            val names = measurer.dayNames(this, live.locale, today.year)
            val laid = spec.base.day(part, Size(size.width.toDp().value, size.height.toDp().value), stand, fontScale, names, framed, MonthDays(today, first).weeks)
            drawDay(today, first, laid, inks, measurer, live.locale)
            return@forEachIndexed
        }
        drawPart(part, live, theme, measurer, pictures, shape, painter, backdrop, light, origin, told, tile, icons, accents)
    }
}

/** Where a widget is, and what it showed when it was last in sight. */
private class Place {
    var live: Live? = null
    var playing: Frame? = null
    var agenda: Agenda? = null
    var light = STILL_LIGHT
    var origin = Offset.Zero
        private set

    // Until it is told, it is: of the two mistakes, only a widget that is seen and not drawn again would show.
    private var seen = true

    /** Counts the times that what was drawn is no longer right. */
    private var stale by mutableIntStateOf(0)

    /** To ask while drawing: the widget is drawn again when it comes back into sight, or when its panes have moved. */
    fun shows(): Boolean = stale >= 0 && seen

    fun told(coordinates: LayoutCoordinates, panes: Boolean) {
        val window = coordinates.findRootCoordinates().size
        val right = coordinates.size.width.toFloat()
        val bottom = coordinates.size.height.toFloat()
        val now = inSight(
            coordinates.localToRoot(Offset.Zero),
            coordinates.localToRoot(Offset(right, 0f)),
            coordinates.localToRoot(Offset(right, bottom)),
            coordinates.localToRoot(Offset(0f, bottom)),
            window.width.toFloat(),
            window.height.toFloat(),
        )
        val at = coordinates.positionInWindow()
        if (now && (!seen || (panes && at != origin))) stale++
        origin = at
        seen = now
    }
}

/** The icon of an app is asked for this large in a widget, whatever place it has there. */
internal val WIDGET_ICON = 72.dp

/**
 * The icons and photos a widget shows, read once. A photo is read as large as its largest place in the widget, which has
 * so many pixels of [room] when it is laid out: its file is as large as a widget that takes the whole page would need,
 * and most photos are in a corner of a small one.
 */
@Composable
private fun rememberPictures(spec: WidgetSpec, look: IconLook, plates: Plates, shape: IconShape, room: () -> IntSize): Map<String, ImageBitmap> {
    val app = LocalContext.current.myGlass
    val installed by app.apps.all.collectAsState()
    val pictures = remember(look, shape) { mutableStateMapOf<String, ImageBitmap>() }
    val side = with(LocalDensity.current) { WIDGET_ICON.roundToPx() }
    val wanted = spec.parts.mapNotNull { part -> part.app.takeIf { part.kind == PartKind.App && it.isNotEmpty() } }.distinct()
    LaunchedEffect(wanted, look, plates, shape, installed) {
        for (name in wanted) {
            val entry = installed?.firstOrNull { it.key == name } ?: continue
            // One on the plate of the theme before stays until it is drawn on that of this one, as on the Home.
            val drawn = Shaped.icon(app, entry, look, plates, side, shape)
            if (pictures[name]?.asAndroidBitmap() !== drawn) pictures[name] = drawn.asImageBitmap()
        }
    }
    // The places of each photo, as parts of the widget.
    val photos = spec.parts.filter { it.kind == PartKind.Photo && it.photo.isNotEmpty() && '/' !in it.photo }.groupBy({ it.photo }) { Size(it.w, it.h) }
    // How large each file is, and by how much smaller it was read.
    val files = remember { mutableMapOf<String, IntSize>() }
    val read = remember(pictures) { mutableMapOf<String, Int>() }
    LaunchedEffect(photos, pictures) {
        snapshotFlow(room).collectLatest { all ->
            if (all.width <= 0 || all.height <= 0) return@collectLatest
            for ((name, places) in photos) {
                val file = app.photo(name).path
                val whole = files.getOrPut(name) {
                    withContext(Dispatchers.IO) { BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(file, it) }.run { IntSize(outWidth, outHeight) } }
                }
                val shrink = sampleFor(whole.width, whole.height, ceil(places.maxOf { it.width } * all.width).toInt(), ceil(places.maxOf { it.height } * all.height).toInt())
                if (read[name] == shrink) continue
                val picture = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file, BitmapFactory.Options().apply { inSampleSize = shrink }) } ?: continue
                read[name] = shrink
                pictures[name] = picture.held(Keeps.Photos).asImageBitmap()
            }
        }
    }
    return pictures
}

private fun DrawScope.drawPart(
    part: Part,
    live: Live,
    theme: Theme,
    measurer: TextMeasurer,
    pictures: Map<String, ImageBitmap>,
    shape: IconShape,
    painter: PanePainter,
    backdrop: Backdrop?,
    light: Offset,
    origin: Offset,
    told: Color,
    tile: Color?,
    icons: Theme,
    accents: Theme,
) {
    val at = Offset(part.x * size.width, part.y * size.height)
    val box = Size(part.w * size.width, part.h * size.height)
    val named = told.takeOrElse { theme.named(part.colour) }
    val colour = named.copy(alpha = named.alpha * part.alpha)
    // Round things stay round whatever the box.
    val side = box.minDimension
    val square = Rect(at + Offset((box.width - side) / 2, (box.height - side) / 2), Size(side, side))
    when (part.kind) {
        PartKind.Text -> {
            val text = fill(part.text, live)
            if (text.isNotBlank()) {
                val laid = measurer.fit(this, text, part, box)
                val x = at.x + part.align.from(box.width, laid.size.width.toFloat())
                drawText(laid, colour, Offset(x, at.y + (box.height - laid.size.height) / 2))
            }
        }
        PartKind.Ring -> {
            val width = side * (0.03f + 0.19f * part.thick)
            val ring = square.deflate(width / 2)
            val stroke = Stroke(width, cap = StrokeCap.Round)
            drawArc(colour.copy(alpha = colour.alpha * 0.18f), 0f, 360f, false, ring.topLeft, ring.size, style = stroke)
            val sweep = 360f * measure(part.measure, live)
            if (sweep > 0.5f) drawArc(colour, -90f, sweep, false, ring.topLeft, ring.size, style = stroke)
        }
        PartKind.Bar -> {
            val round = CornerRadius(box.minDimension / 2 * part.thick)
            drawRoundRect(colour.copy(alpha = colour.alpha * 0.18f), at, box, round)
            val part01 = measure(part.measure, live)
            val filled = if (box.width >= box.height) Size((box.width * part01).coerceAtLeast(box.height), box.height) else Size(box.width, (box.height * part01).coerceAtLeast(box.width))
            val from = if (box.width >= box.height) at else at + Offset(0f, box.height - filled.height)
            drawRoundRect(colour, from, filled, round)
        }
        PartKind.Dial -> drawDial(square, part, colour, accents, live)
        PartKind.Month -> drawMonth(at, box, part, colour, accents, live, measurer)
        // It is drawn by who knows what plays, or what the calendar has, and by who lays out today: see [drawWidget].
        PartKind.Playing, PartKind.Agenda, PartKind.Date -> Unit
        PartKind.Shape -> drawRoundRect(colour, at, box, CornerRadius(box.minDimension / 2 * part.thick))
        PartKind.Pane -> if (tile != null) {
            drawTile(if (part.colour == "ink") tile else colour, at, box, box.minDimension / 2 * part.thick, theme.look.glass.corner)
        } else if (backdrop != null) {
            val pane = Pane.Pill.copy(
                radius = (box.minDimension / 2 * part.thick).toDp(),
                tint = named.takeIf { part.colour != "ink" },
                cover = part.alpha.takeIf { part.colour != "ink" },
            )
            drawIntoCanvas { painter.draw(it.nativeCanvas, this, backdrop, theme.look.glass, light, pane, at, origin + at, box) }
        }
        PartKind.App -> {
            val picture = pictures[part.app]
            if (theme.look.icons == IconLook.Glass) {
                if (tile != null) {
                    drawTile(if (icons === theme) tile else icons.tile, square.topLeft, square.size, side * (shape.radius ?: 0.5f), theme.look.glass.corner)
                } else if (backdrop != null) {
                    val pane = Pane.Icon.copy(radius = (side * (shape.radius ?: 0.5f)).toDp())
                    drawIntoCanvas { painter.draw(it.nativeCanvas, this, backdrop, icons.small, light, pane, square.topLeft, origin + square.topLeft, square.size) }
                }
                if (picture != null) drawPicture(picture, square, ColorFilter.tint(icons.iconInk(part.app)))
            } else if (picture != null) {
                drawPicture(picture, square, null, part.alpha)
            }
            if (picture == null) drawRoundRect(theme.ink.copy(alpha = 0.10f), square.topLeft, square.size, CornerRadius(side * 0.28f))
        }
        PartKind.Photo -> {
            val round = CornerRadius(box.minDimension / 2 * part.thick)
            val picture = pictures[part.photo]
            if (picture == null) {
                drawRoundRect(theme.ink.copy(alpha = 0.10f), at, box, round)
            } else {
                clipPath(Path().apply { addRoundRect(RoundRect(Rect(at, box), round)) }) { drawCovering(picture, at, box, part.alpha) }
            }
        }
    }
}

private fun DrawScope.drawPicture(picture: ImageBitmap, to: Rect, filter: ColorFilter?, alpha: Float = 1f) = drawImage(
    picture,
    dstOffset = IntOffset(to.left.roundToInt(), to.top.roundToInt()),
    dstSize = IntSize(to.width.roundToInt(), to.height.roundToInt()),
    alpha = alpha,
    colorFilter = filter,
    filterQuality = FilterQuality.Medium,
)

private fun DrawScope.drawCovering(picture: ImageBitmap, at: Offset, box: Size, alpha: Float) {
    val scale = maxOf(box.width / picture.width, box.height / picture.height)
    val w = (box.width / scale).roundToInt().coerceIn(1, picture.width)
    val h = (box.height / scale).roundToInt().coerceIn(1, picture.height)
    drawImage(
        picture,
        srcOffset = IntOffset((picture.width - w) / 2, (picture.height - h) / 2),
        srcSize = IntSize(w, h),
        dstOffset = IntOffset(at.x.roundToInt(), at.y.roundToInt()),
        dstSize = IntSize(box.width.roundToInt(), box.height.roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.Medium,
    )
}

/**
 * Lays a text out as large as its box lets it be. For whoever draws it, and for whoever has to say how large it comes out. In
 * the pixels of [scope], whatever density the measurer was made in: a small drawing of the Home asks how its widgets stand with
 * the one of its own, and measured in that of the page every text was as wide as all its box, and over the wallpaper of all of
 * it a pane came that the Home doesn't have.
 */
internal fun TextMeasurer.fit(scope: Density, text: String, part: Part, box: Size): TextLayoutResult = with(scope) {
    val one = part.lines == 1
    val wide = if (one) Constraints() else Constraints(maxWidth = box.width.toInt().coerceAtLeast(1))
    fun lay(px: Float) = measure(
        text,
        TextStyle(
            fontFamily = if (px.toDp() > 22.dp) DisplayFont else TextFont,
            fontWeight = FontWeight(part.weight.coerceIn(100, 900)),
            fontSize = px.coerceAtLeast(1f).toSp(),
            letterSpacing = if (px.toDp() > 40.dp) (px * -0.02f).toSp() else androidx.compose.ui.unit.TextUnit.Unspecified,
            // Digits of one width where they change under the eyes.
            fontFeatureSettings = if (part.text.contains("{second", ignoreCase = true)) "tnum" else null,
            textAlign = when (part.align) {
                PartAlign.Start -> TextAlign.Start
                PartAlign.Centre -> TextAlign.Center
                PartAlign.End -> TextAlign.End
            },
        ),
        overflow = if (one) TextOverflow.Visible else TextOverflow.Ellipsis,
        softWrap = !one,
        maxLines = part.lines,
        constraints = wide,
        density = scope,
    )
    var px = box.height / part.lines / 1.21f
    var laid = lay(px)
    if (one) {
        // More than once: small letters are drawn wider for their size, so they shrink less than asked.
        repeat(4) {
            if (laid.size.width <= box.width) return laid
            px *= box.width / laid.size.width * 0.995f
            laid = lay(px)
        }
    } else {
        repeat(10) {
            if (!laid.hasVisualOverflow && laid.size.height <= box.height) return laid
            px *= 0.9f
            laid = lay(px)
        }
    }
    laid
}

/** [accents] is the theme whose accent it has in the middle, and in the hand that counts the seconds. */
private fun DrawScope.drawDial(square: Rect, part: Part, colour: Color, accents: Theme, live: Live) {
    val centre = square.center
    val r = square.width / 2
    fun point(turn: Float, far: Float) = (turn * 2 * PI).let { centre + Offset(sin(it).toFloat() * far * r, -cos(it).toFloat() * far * r) }
    for (i in 0 until 60) {
        val hour = i % 5 == 0
        drawLine(
            colour.copy(alpha = colour.alpha * if (hour) 0.85f else 0.28f),
            point(i / 60f, if (hour) 0.86f else 0.91f),
            point(i / 60f, 0.97f),
            r * if (hour) 0.030f else 0.014f,
            StrokeCap.Round,
        )
    }
    val now = live.now
    val hour = (now.hour % 12 + now.minute / 60f) / 12f
    val minute = (now.minute + if (part.seconds) now.second / 60f else 0f) / 60f
    val thick = r * (0.035f + 0.07f * part.thick)
    drawLine(colour, centre, point(hour, 0.50f), thick * 1.25f, StrokeCap.Round)
    drawLine(colour, centre, point(minute, 0.76f), thick, StrokeCap.Round)
    if (part.seconds) {
        val second = now.second / 60f
        drawLine(accents.accent, point(second + 0.5f, 0.14f), point(second, 0.84f), r * 0.022f, StrokeCap.Round)
    }
    drawCircle(accents.accent, thick * 0.85f, centre)
}

/** Today is on a disc in the accent of [accents], in the ink that is read on it. */
private fun DrawScope.drawMonth(at: Offset, box: Size, part: Part, colour: Color, accents: Theme, live: Live, measurer: TextMeasurer) {
    val today = live.now.toLocalDate()
    val first = WeekFields.of(live.locale).firstDayOfWeek
    val start = today.withDayOfMonth(1)
    val blank = (start.dayOfWeek.value - first.value + 7) % 7
    val weeks = (blank + today.lengthOfMonth() + 6) / 7
    val cw = box.width / 7
    val ch = box.height / (weeks + 1)
    val px = minOf(cw * 0.52f, ch * 0.68f)
    fun put(text: String, col: Int, row: Int, tint: Color, weight: Int) {
        val laid = measurer.measure(text, TextStyle(fontFamily = TextFont, fontWeight = FontWeight(weight), fontSize = px.coerceAtLeast(1f).toSp()))
        drawText(laid, tint, at + Offset(cw * (col + 0.5f) - laid.size.width / 2f, ch * (row + 0.5f) - laid.size.height / 2f))
    }
    for (i in 0 until 7) {
        val name = first.plus(i.toLong()).getDisplayName(DayStyle.NARROW_STANDALONE, live.locale)
        put(name.uppercase(live.locale), i, 0, colour.copy(alpha = colour.alpha * 0.5f), 600)
    }
    for (day in 1..today.lengthOfMonth()) {
        val cell = blank + day - 1
        val col = cell % 7
        val row = cell / 7 + 1
        val now = day == today.dayOfMonth
        if (now) drawCircle(accents.accent, minOf(cw, ch) * 0.49f, at + Offset(cw * (col + 0.5f), ch * (row + 0.5f)))
        put("$day", col, row, if (now) accents.onAccent else colour, if (now) 700 else part.weight)
    }
}
