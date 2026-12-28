package io.github.sirionero.myglass.widget

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.apps.matching
import io.github.sirionero.myglass.glass.LocalBackdrop
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.glass
import io.github.sirionero.myglass.guest.Panel
import io.github.sirionero.myglass.home.FRAME_LINE
import io.github.sirionero.myglass.home.Grip
import io.github.sirionero.myglass.home.dotAt
import io.github.sirionero.myglass.home.drawDot
import io.github.sirionero.myglass.home.lineOver
import io.github.sirionero.myglass.home.standIn
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.Block
import io.github.sirionero.myglass.ui.ButtonHeight
import io.github.sirionero.myglass.ui.Chip
import io.github.sirionero.myglass.ui.Chips
import io.github.sirionero.myglass.ui.ChipsRow
import io.github.sirionero.myglass.ui.Exchange
import io.github.sirionero.myglass.ui.Field
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
import io.github.sirionero.myglass.ui.Hairline
import io.github.sirionero.myglass.ui.LocalPlanes
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.LocalUnder
import io.github.sirionero.myglass.ui.OnHome
import io.github.sirionero.myglass.ui.PageTop
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Plane
import io.github.sirionero.myglass.ui.Question
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Slider
import io.github.sirionero.myglass.ui.Stepper
import io.github.sirionero.myglass.ui.Swatches
import io.github.sirionero.myglass.ui.SwitchLine
import io.github.sirionero.myglass.ui.TallRowHeight
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.Under
import io.github.sirionero.myglass.ui.fadeTop
import io.github.sirionero.myglass.ui.fades
import io.github.sirionero.myglass.ui.finger
import io.github.sirionero.myglass.ui.overWallpaper
import io.github.sirionero.myglass.ui.pageSide
import io.github.sirionero.myglass.ui.press
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.nextUp
import kotlin.math.roundToInt

/** What the app picker is open for. */
private enum class Picking { Part, Tap }

/**
 * Where a widget is made: above, the widget itself, to touch, drag and stretch; below, the choices for
 * what is selected, or for the whole widget when nothing is. It is in cells of the size of [cell], and as large as the
 * Home has it, never more than a [page]: how large that is a finger says there, on the widget itself.
 *
 * The widget is on the wallpaper as on the Home, sharp, and what lies there with it is one capsule of glass; the choices
 * are on a plane, which here is only under them.
 *
 * @param accents whether what is written in the accent is in it on the Home ([Standing.accented])
 */
@Composable
fun Editor(
    start: WidgetSpec,
    live: Live,
    apps: List<AppEntry>,
    cell: DpSize,
    page: IntSize,
    accents: Boolean,
    save: (WidgetSpec) -> Unit,
    close: () -> Unit,
) {
    val context = LocalContext.current
    val theme = LocalTheme.current
    val scope = rememberCoroutineScope()
    var spec by remember { mutableStateOf(start) }
    var chosen by remember { mutableIntStateOf(-1) }
    var picking by remember { mutableStateOf<Picking?>(null) }
    val before = remember { mutableStateListOf<WidgetSpec>() }
    var lastStep by remember { mutableStateOf("") }

    /** Changes with the same [step] in a row, such as those of one drag, are undone together. */
    fun change(step: String, to: WidgetSpec) {
        if (to == spec) return
        if (step != lastStep || step.isEmpty()) {
            before += spec
            if (before.size > 60) before.removeAt(0)
        }
        lastStep = step
        spec = to
    }

    fun undo() {
        spec = before.removeLastOrNull() ?: return
        lastStep = ""
        if (chosen !in spec.parts.indices) chosen = -1
    }

    val part = spec.parts.getOrNull(chosen)
    fun edit(step: String, how: (Part) -> Part) {
        val now = spec.parts.getOrNull(chosen) ?: return
        change("$chosen/$step", spec.with(chosen, how(now)))
    }

    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { context.myGlass.keepPhoto(uri, 1600)?.let { name -> edit("photo") { it.copy(photo = name) } } }
    }
    fun pickPhoto() = photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    BackHandler {
        when {
            picking != null -> picking = null
            chosen >= 0 -> chosen = -1
            else -> close()
        }
    }

    // Under the bar at the bottom of the screen there is the bench, and under the one at the top the wallpaper.
    val planes = LocalPlanes.current
    DisposableEffect(planes) {
        planes.low = true
        onDispose { planes.low = false }
    }

    val screen = remember { Placed() }
    Column(Modifier.fillMaxSize().onPlaced { screen.there = it }.overWallpaper().statusBarsPadding().imePadding()) {
        OnHome {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Side, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.glass(Pane.Pill.copy(radius = Tools / 2)).padding(horizontal = 6.dp)) {
                    Tool(Glyph.Close, stringResource(R.string.cancel), onClick = close)
                    Tool(Glyph.Undo, stringResource(R.string.undo), there = before.isNotEmpty(), onClick = ::undo)
                    Tool(Glyph.Share, stringResource(R.string.share)) {
                        Exchange.share(context, "myGlass widget", GlassJson.encodeToString(WidgetSpec.serializer(), spec.copy(parts = spec.parts.map { it.copy(photo = "") })))
                    }
                }
                PillButton(stringResource(R.string.save), main = true) { save(spec) }
            }
        }
        Stage(
            spec,
            live,
            cell,
            page,
            accents,
            chosen,
            choose = { chosen = it },
            place = { index, moved -> change("$index/place", spec.with(index, moved)) },
            screen,
            Modifier.fillMaxWidth().weight(0.72f),
        )
        Bench(Modifier.weight(1f)) {
            if (part == null) {
                AddCard { kind ->
                    if (spec.parts.size < WidgetSpec.MAX_PARTS) {
                        change("", spec.adding(kind))
                        chosen = spec.parts.lastIndex
                        if (kind == PartKind.App) picking = Picking.Part
                        if (kind == PartKind.Photo) pickPhoto()
                    }
                }
                WidgetCard(spec, spec.wideIn(cell, page)) { step, to -> change(step, to) }
            } else {
                PartCard(part, chosen, ::edit, pickApp = { picking = it }, pickPhoto = ::pickPhoto, apps = apps)
                OrderCard(
                    copy = {
                        change("", spec.plus(part.copy(x = part.x + 0.05f, y = part.y + 0.05f)))
                        chosen = spec.parts.lastIndex
                    },
                    raise = { by ->
                        val to = chosen + by
                        if (to in spec.parts.indices) {
                            change("", spec.raise(chosen, by))
                            chosen = to
                        }
                    },
                    delete = {
                        change("", spec.minus(chosen))
                        chosen = -1
                    },
                    done = { chosen = -1 },
                )
            }
        }
    }

    // A page of its own, on a plane: nothing of what is behind it is seen through that.
    Plane(picking != null, coming = 220, going = 160, whole = true)
    AnimatedContent(picking, transitionSpec = { slideInVertically(tween(260)) { it / 14 } togetherWith ExitTransition.None using null }, label = "picking") { what ->
        if (what != null) Box(fades().fillMaxSize()) {
            AppPicker(apps, close = { picking = null }) { app ->
                if (what == Picking.Part) edit("app") { it.copy(app = app.key, tap = "app:${app.key}") } else edit("tap") { it.copy(tap = "app:${app.key}") }
                picking = null
            }
        }
    }
}

/** How far in from the edges of the screen the choices are, and the buttons over the widget: as on any page. */
private val Side = pageSide(Under.Plane)

private val BenchShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)

/** The bench that the choices are on: the plane of a page, that ends in round corners under the widget. */
@Composable
private fun Bench(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) = CompositionLocalProvider(LocalUnder provides Under.Plane) {
    Column(
        modifier
            .background(LocalTheme.current.plane.copy(alpha = 1f), BenchShape)
            .fadeTop(24.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Side, vertical = 24.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content,
    )
}

/** How high the capsule over the widget is, as the button beside it, and one of the buttons in it, which has no ground of its own. */
private val Tools = ButtonHeight

@Composable
private fun Tool(glyph: Glyph, label: String, there: Boolean = true, onClick: () -> Unit) = Box(
    Modifier.finger(Modifier.press(onClick = onClick).semantics { contentDescription = label }).size(48.dp, Tools),
    Alignment.Center,
) { GlyphIcon(glyph, LocalTheme.current.ink.copy(alpha = if (there) 1f else 0.3f)) }

/** A new part of this [kind], as it comes into a widget that is [into] so far ([adding]). */
internal fun newPart(kind: PartKind, into: WidgetSpec): Part = into.adding(kind).parts.last()

/**
 * This widget with a new part of this [kind] over all the others. One that lays itself out, as what plays, the events and the day
 * do, comes where there is room for it, and the others make room ([laidIn]); the rest come where they always did. The editor
 * leaves the widget in the cells that it has on the Home: only the Home changes how large it is.
 */
internal fun WidgetSpec.adding(kind: PartKind): WidgetSpec = when (kind) {
    PartKind.Text -> plus(Part(kind, x = 0.12f, y = 0.38f, w = 0.76f, h = 0.24f, text = "{weekday} {day}", weight = 600))
    PartKind.Ring -> plus(Part(kind, x = 0.25f, y = 0.25f, w = 0.5f, h = 0.5f, colour = "accent"))
    PartKind.Bar -> plus(Part(kind, x = 0.12f, y = 0.80f, w = 0.76f, h = 0.07f, colour = "accent", thick = 1f))
    PartKind.Dial -> plus(Part(kind, x = 0.12f, y = 0.12f, w = 0.76f, h = 0.76f, tap = "alarms"))
    PartKind.Month -> plus(Part(kind, x = 0.08f, y = 0.10f, w = 0.84f, h = 0.80f, tap = "calendar"))
    PartKind.Date -> Part(kind, measure = Measure.Day, colour = "accent", tap = "calendar").laidIn(this)
    PartKind.App -> plus(Part(kind, x = 0.33f, y = 0.33f, w = 0.34f, h = 0.34f))
    PartKind.Photo -> plus(Part(kind, x = 0.08f, y = 0.08f, w = 0.84f, h = 0.84f, thick = 0.3f))
    PartKind.Shape -> plus(Part(kind, x = 0.30f, y = 0.30f, w = 0.40f, h = 0.40f, colour = "accent", thick = 1f))
    PartKind.Pane -> plus(Part(kind, x = 0.20f, y = 0.30f, w = 0.60f, h = 0.40f, thick = 0.6f))
    PartKind.Playing, PartKind.Agenda -> Part(kind, colour = "accent").laidIn(this)
}

/**
 * The [widget] with this part, that lays itself out as what plays, the events and the day do, over all the others: all of it, if
 * there is nothing else there. Else beside what there is, and never over it, each of them has a form of its own for that: under
 * the lowest of the others, in a widget two rows high or more, where that leaves [UNDER] of it, and on the right of the rightmost,
 * in one that is a row high, where that leaves half of it. Where it doesn't, it takes so much at the bottom, or the right half, and
 * the largest of the others makes room: it ends as much higher as the others went into that, what is in it shrinks with it, and
 * what is under it goes up as much. Where that has one out of the widget, or on another, all of them go into the top instead, or
 * the left half, smaller as they are. Across, a widget a row high is one that is high, turned.
 */
private fun Part.laidIn(widget: WidgetSpec): WidgetSpec {
    if (widget.parts.isEmpty()) return widget.copy(parts = listOf(copy(x = 0f, y = 0f, w = 1f, h = 1f)))
    val row = widget.h < 2
    fun Part.turned(): Part = if (row) copy(x = y, y = x, w = h, h = w) else this
    val (others, from) = madeRoom(widget.parts.map { it.turned() }, if (row) 0.5f else UNDER)
    return widget.copy(parts = others.map { it.turned() } + copy(x = 0f, y = from, w = 1f, h = 1f - from).turned().inside())
}

/** How much of a widget two rows high or more a part that comes under the others takes at the least. */
private const val UNDER = 0.45f

/** What is not worth telling apart, in fractions of a widget and of its area: what is not counted in counting, and an overlap that is not seen. */
private const val HAIR = 0.0001f

/**
 * Where these [parts] go to leave [room] at the bottom of a widget for one more, as wide as it, and from where down that one is:
 * under them where they leave so much, else the bottom [room] ([laidIn]).
 */
private fun madeRoom(parts: List<Part>, room: Float): Pair<List<Part>, Float> {
    val end = parts.maxOf { it.y + it.h }
    if (1f - end >= room - HAIR) return parts to end
    val from = 1f - room
    val over = end - from
    val largest = parts.indices.maxBy { parts[it].w * parts[it].h }
    val big = parts[largest]
    val high = big.h - over
    val moved = parts.mapIndexed { at, part ->
        when {
            at == largest -> part.copy(h = high)
            part.within(big) -> part.copy(y = big.y + (part.y - big.y) * high / big.h, h = part.h * high / big.h)
            part.y >= big.y + big.h - HAIR -> part.copy(y = part.y - over)
            else -> part
        }
    }
    // Whether a part that moved has gone out of the widget, whether one is where the new one goes, and whether two that were apart are not.
    fun out(part: Part) = part.x < -HAIR || part.y < -HAIR || part.x + part.w > 1f + HAIR || part.y + part.h > 1f + HAIR
    fun under(part: Part) = part.w * (part.y + part.h - maxOf(part.y, from)).coerceAtLeast(0f)
    val fits = high >= Part.MIN && moved.indices.none { at ->
        val part = moved[at]
        part != parts[at] && out(part) || under(part) > HAIR ||
            moved.indices.any { other -> other != at && part.over(moved[other]) > HAIR && parts[at].over(parts[other]) <= HAIR }
    }
    return if (fits) moved to from else parts.map { it.copy(y = it.y * from, h = it.h * from) } to from
}

/** Whether this part is all in that one, [big]. */
private fun Part.within(big: Part): Boolean =
    x >= big.x - HAIR && y >= big.y - HAIR && x + w <= big.x + big.w + HAIR && y + h <= big.y + big.h + HAIR

/** How much of the widget this part and that one, [other], are both on. */
private fun Part.over(other: Part): Float =
    (minOf(x + w, other.x + other.w) - maxOf(x, other.x)).coerceAtLeast(0f) * (minOf(y + h, other.y + other.h) - maxOf(y, other.y)).coerceAtLeast(0f)

/**
 * Whether a widget saved as this brings onto the Home a part of this [kind], as what plays and the events, that it didn't have
 * [before] the editor: then what that part wants is asked for. A new widget had nothing before. One that had it was asked for
 * that when it came, and who said «Not now» then is not asked again each time the widget is saved.
 */
internal fun WidgetSpec.brings(kind: PartKind, before: WidgetSpec?): Boolean =
    parts.any { it.kind == kind } && before?.parts?.none { it.kind == kind } != false

/** The room that a cell of the Home leaves around a widget, on both sides together. */
private val Room = 14.dp

/** How wide a widget is on the Home, where a [cell] is so large and a [page] has so many: its cells, but for the room around it. */
private fun WidgetSpec.wideIn(cell: DpSize, page: IntSize): Dp = cell.width * w.coerceAtMost(page.width) - Room

/**
 * The corners as round as a finger has chosen them, [hand], for a widget: they stay so on the Home. As round as every pane too,
 * which a widget has where its file says nothing and goes less round with a quarter of its width ([roundIn]): chosen, it doesn't.
 */
internal fun Base.roundedBy(hand: Float): Base = copy(radius = if (hand == Base().radius) hand.nextUp() else hand)

/** The widget at the size it has on the Home, or as large as there is room for. */
@Composable
private fun Stage(
    spec: WidgetSpec,
    live: Live,
    cell: DpSize,
    page: IntSize,
    accents: Boolean,
    chosen: Int,
    choose: (Int) -> Unit,
    place: (Int, Part) -> Unit,
    screen: Placed,
    modifier: Modifier,
) = BoxWithConstraints(modifier, Alignment.Center) {
    val theme = LocalTheme.current
    val w = spec.wideIn(cell, page)
    val h = cell.height * spec.h.coerceAtMost(page.height) - Room
    val scale = minOf(1f, (maxWidth - 40.dp) / w, (maxHeight - 34.dp) / h)
    val now by rememberUpdatedState(spec)
    val selected by rememberUpdatedState(chosen)
    val density = LocalDensity.current
    var middle by remember { mutableStateOf(false to false) }
    // Kept away from the edges, so a small widget has room for the finger around it.
    val around = 24.dp
    // Here a widget is shown with nothing under it that its file doesn't give it: on no pane that came, which would lay its parts
    // further in. One that says so of itself is in the colours that are read there: those of the Home, but where that has a veil for
    // it over a photo, as the ink of the Home isn't read there without. And a glass that it has is on a turned Home the veil that all
    // glass is there, with what is on it in the ink of that Home. How it stands is not asked again for a part that only moves.
    var box by remember(w, h, scale) { mutableStateOf<Rect?>(null) }
    val auto = spec.base.ground == Ground.Auto
    val asks = auto || theme.veils != null && spec.base.ground == Ground.Glass
    val said = standIn(box.takeIf { asks }, spec, live, accents, spec.base to spec.parts.map { it.copy(x = 0f, y = 0f, w = 1f, h = 1f) }, if (auto) Panel.Off else Panel.Auto)
        .value.takeIf { asks } ?: Stand()
    // The part that is chosen is in the colour that is being chosen for it, read or not.
    val own = spec.parts.getOrNull(chosen)?.colour != "ink"
    val inIt = spec.label(chosen) ?: spec.agendaLabel(chosen) ?: spec.dayLabel(chosen) ?: chosen
    val shown = said.copy(colours = said.colours.mapIndexed { at, colour -> colour.takeUnless { own && at == inIt } })
    val inset = spec.base.inset(shown.came).dp * scale
    // The line around that part is seen on what is behind it: the wallpaper where the widget is, or the pane that it has.
    val backdrop = LocalBackdrop.current
    val pane = spec.base.pane(theme.own, shown)
    val line = remember(theme, backdrop, box, pane, shown.inked) { theme.own.lineOver(backdrop, box ?: Rect.Zero, pane, theme.under(shown.inked)) }
    Box(
        Modifier
            .requiredSize(w * scale + around * 2, h * scale + around * 2)
            .onPlaced { if (box == null) box = screen.box(it)?.deflate(with(density) { around.toPx() }) }
            .pointerInput(w, h, scale, inset) {
                val border = (around + inset).toPx()
                val across = size.width - border * 2
                val down = size.height - border * 2
                val grab = 30.dp.toPx()
                awaitEachGesture {
                    val first = awaitFirstDown()
                    first.consume()
                    val at = (first.position - Offset(border, border))
                    val old = now.parts.getOrNull(selected)
                    val corner = old?.let { dotOf(frameOf(it, Offset.Zero, Size(across, down))) }
                    val stretch = corner != null && (at - corner).getDistance() < grab
                    val hit = now.partAt(at.x / across, at.y / down)
                    // A part that is already selected can be dragged even from under another one.
                    val index = if (old != null && (stretch || old.holds(at.x / across, at.y / down))) selected else hit
                    val from = now.parts.getOrNull(index)
                    var way = Offset.Zero
                    var moving = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) {
                            if (!moving) choose(hit)
                            break
                        }
                        way += change.positionChange()
                        change.consume()
                        if (from == null) continue
                        if (!moving && way.getDistance() > viewConfiguration.touchSlop) {
                            moving = true
                            choose(index)
                        }
                        if (moving) {
                            val dx = way.x / across
                            val dy = way.y / down
                            val stepX = 1f / (now.w * 16)
                            val stepY = 1f / (now.h * 16)
                            if (stretch) {
                                place(index, from.stretched(snap(from.w + dx, stepX), snap(from.h + dy, stepY)))
                            } else {
                                val midX = abs(from.x + dx + from.w / 2 - 0.5f) < stepX * 0.7f
                                val midY = abs(from.y + dy + from.h / 2 - 0.5f) < stepY * 0.7f
                                middle = midX to midY
                                place(
                                    index,
                                    from.copy(
                                        x = if (midX) 0.5f - from.w / 2 else snap(from.x + dx, stepX),
                                        y = if (midY) 0.5f - from.h / 2 else snap(from.y + dy, stepY),
                                    ),
                                )
                            }
                        }
                    }
                    middle = false to false
                }
            }
            .semantics { contentDescription = "widget" },
        Alignment.Center,
    ) {
        WidgetView(spec, live, Modifier.requiredSize(w, h).graphicsLayer {
            scaleX = scale
            scaleY = scale
        }, shown, round = spec.base.roundIn(w.value))
        Canvas(Modifier.fillMaxSize()) {
            val border = with(density) { (around + inset).toPx() }
            val across = size.width - border * 2
            val down = size.height - border * 2
            val thin = 1.dp.toPx()
            val part = spec.parts.getOrNull(chosen) ?: return@Canvas
            if (middle.first) drawLine(line, Offset(size.width / 2, border), Offset(size.width / 2, size.height - border), thin)
            if (middle.second) drawLine(line, Offset(border, size.height / 2), Offset(size.width - border, size.height / 2), thin)
            val frame = frameOf(part, Offset(border, border), Size(across, down))
            drawRoundRect(line, frame.topLeft, frame.size, CornerRadius(Round.toPx()), Stroke(FRAME_LINE.toPx()))
            drawDot(dotOf(frame), theme.own.accent, theme.own.sheet)
        }
    }
}

/** How far out of the part that is chosen the line around it is, not to touch what is written there; and how round its corners are. */
private val Out = 4.dp
private val Round = 6.dp

/** That line, around a [part] of a widget whose parts have so much [room], from [at] on. */
private fun Density.frameOf(part: Part, at: Offset, room: Size): Rect =
    Rect(at + Offset(part.x * room.width, part.y * room.height), Size(part.w * room.width, part.h * room.height)).inflate(Out.toPx())

/** And where the dot on it is, which a finger pulls: on the curve of its last corner, as on the frame of a widget on the Home. */
private fun Density.dotOf(frame: Rect): Offset = dotAt(frame, Grip.BottomRight, Round.toPx(), 2f)

private fun snap(value: Float, step: Float): Float = (value / step).roundToInt() * step

@Composable
private fun AddCard(add: (PartKind) -> Unit) = Block(stringResource(R.string.add), opens = true) {
    Chips {
        for ((kind, name) in listOf(
            PartKind.Text to R.string.part_text,
            PartKind.Ring to R.string.part_ring,
            PartKind.Bar to R.string.part_bar,
            PartKind.Dial to R.string.part_dial,
            PartKind.Month to R.string.part_month,
            PartKind.Date to R.string.part_date,
            PartKind.App to R.string.part_app,
            PartKind.Photo to R.string.part_photo,
            PartKind.Shape to R.string.part_shape,
            PartKind.Pane to R.string.part_pane,
            PartKind.Playing to R.string.playing,
            PartKind.Agenda to R.string.agenda,
        )) Chip(stringResource(name), false, glyph = Glyph.Plus) { add(kind) }
    }
    Say(stringResource(R.string.editor_hint), Type.Small, LocalTheme.current.soft)
}

@Composable
private fun WidgetCard(spec: WidgetSpec, wide: Dp, change: (String, WidgetSpec) -> Unit) = Block(stringResource(R.string.the_widget)) {
    val theme = LocalTheme.current
    val base = spec.base
    fun ground(step: String, to: Base) = change("base/$step", spec.copy(base = to))
    Question(stringResource(R.string.background)) {
        Chips {
            for ((one, name) in listOf(Ground.Glass to R.string.ground_glass, Ground.Colour to R.string.ground_colour, Ground.None to R.string.ground_none, Ground.Auto to R.string.ground_auto)) {
                Chip(stringResource(name), base.ground == one, choice = true) { ground("", base.copy(ground = one, clear = null)) }
            }
        }
    }
    if (base.ground == Ground.Auto) Say(stringResource(R.string.ground_auto_detail), Type.Small, theme.soft)
    if (base.ground != Ground.None) {
        // The glass that comes where it is needed is that of the theme: only its corners and its relief are the widget's.
        if (base.ground != Ground.Auto) {
            Colours(listOf("theme", "accent"), base.colour ?: "theme") { ground("colour", base.copy(colour = it.takeIf { name -> name != "theme" })) }
            val clear = base.clear ?: if (base.ground == Ground.Glass) 1f - theme.look.glass.cover else 0.08f
            Slider(stringResource(R.string.transparency), clear) { ground("clear", base.copy(clear = it)) }
        }
        // As round as they are seen, on a widget as wide as it is: one cell of the usual grid, with nothing chosen, has 20.
        Slider(stringResource(R.string.corners), base.roundIn(wide.value), 0f, 60f) { ground("radius", base.roundedBy(it)) }
        Slider(stringResource(R.string.relief), base.relief, 0f, 2f, middle = true) { ground("relief", base.copy(relief = it)) }
    }
}

@Composable
private fun PartCard(
    part: Part,
    index: Int,
    edit: (String, (Part) -> Part) -> Unit,
    pickApp: (Picking) -> Unit,
    pickPhoto: () -> Unit,
    apps: List<AppEntry>,
) = Block(stringResource(nameOf(part.kind)), opens = true) {
    when (part.kind) {
        PartKind.Text -> {
            var text by remember(index) { mutableStateOf(TextFieldValue(part.text, TextRange(part.text.length))) }
            // Undo changes the text from outside.
            LaunchedEffect(part.text) { if (part.text != text.text) text = TextFieldValue(part.text, TextRange(part.text.length)) }
            Field(
                text,
                stringResource(R.string.text_hint),
                single = part.lines == 1,
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            ) {
                text = it
                edit("text") { p -> p.copy(text = it.text) }
            }
            Question(stringResource(R.string.placeholders)) {
                ChipsRow {
                    val there = stringResource(R.string.in_the_text)
                    for (one in PLACEHOLDERS) {
                        val used = "{$one}" in part.text
                        Chip(stringResource(placeholderName(one)), used, Modifier.semantics { if (used) stateDescription = there }) {
                            val at = text.selection
                            val new = text.text.replaceRange(at.min, at.max, "{$one}")
                            text = TextFieldValue(new, TextRange(at.min + one.length + 2))
                            edit("") { p -> p.copy(text = new) }
                        }
                    }
                }
            }
            Question(stringResource(R.string.weight)) {
                Chips {
                    for ((weight, name) in listOf(100 to R.string.thin, 300 to R.string.light_weight, 400 to R.string.regular, 500 to R.string.medium, 600 to R.string.semibold, 700 to R.string.bold)) {
                        Chip(stringResource(name), part.weight == weight, choice = true) { edit("") { it.copy(weight = weight) } }
                    }
                }
            }
            Question(stringResource(R.string.alignment)) {
                Chips {
                    for ((align, name) in listOf(PartAlign.Start to R.string.left, PartAlign.Centre to R.string.centre, PartAlign.End to R.string.right)) {
                        Chip(stringResource(name), part.align == align, choice = true) { edit("") { it.copy(align = align) } }
                    }
                }
            }
            Stepper(stringResource(R.string.lines), part.lines, 1..8) { lines -> edit("") { it.copy(lines = lines) } }
        }
        PartKind.Ring, PartKind.Bar -> Chips {
            for ((what, name) in listOf(
                Measure.Battery to R.string.battery, Measure.Storage to R.string.storage, Measure.Hour to R.string.hour, Measure.Day to R.string.day,
                Measure.Week to R.string.week, Measure.Month to R.string.month, Measure.Year to R.string.year,
            )) Chip(stringResource(name), part.measure == what, choice = true) { edit("") { it.copy(measure = what) } }
        }
        PartKind.Dial -> SwitchLine(stringResource(R.string.second_hand), null, part.seconds) { on -> edit("") { it.copy(seconds = on) } }
        PartKind.App -> {
            val app = apps.firstOrNull { it.key == part.app }
            PillButton(app?.label ?: stringResource(R.string.choose_app), glyph = Glyph.Search) { pickApp(Picking.Part) }
        }
        PartKind.Photo -> PillButton(stringResource(R.string.choose_photo), glyph = Glyph.Photo, onClick = pickPhoto)
        // Today, or the days of its month.
        PartKind.Date -> Chips {
            val month = part.measure == Measure.Month
            Chip(stringResource(R.string.day), !month, choice = true) { edit("") { it.copy(measure = Measure.Day) } }
            Chip(stringResource(R.string.month), month, choice = true) { edit("") { it.copy(measure = Measure.Month) } }
        }
        PartKind.Month, PartKind.Shape, PartKind.Pane, PartKind.Playing, PartKind.Agenda -> Unit
    }
    if (part.kind != PartKind.App && part.kind != PartKind.Photo) {
        Question(stringResource(R.string.colour)) {
            Colours(listOf("ink", "accent"), part.colour) { name -> edit("") { it.copy(colour = name) } }
            var hex by remember(index) { mutableStateOf(TextFieldValue(part.colour.takeIf { it.startsWith("#") }.orEmpty())) }
            Field(hex, "#RRGGBB", keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false)) {
                hex = it
                if (hexToArgb(it.text) != null) edit("hex") { p -> p.copy(colour = "#" + it.text.trim().removePrefix("#")) }
            }
        }
    }
    when (part.kind) {
        PartKind.Ring, PartKind.Dial -> Slider(stringResource(R.string.thickness), part.thick) { v -> edit("thick") { it.copy(thick = v) } }
        PartKind.Bar, PartKind.Shape, PartKind.Pane, PartKind.Photo -> Slider(stringResource(R.string.corners), part.thick) { v -> edit("thick") { it.copy(thick = v) } }
        else -> Unit
    }
    Slider(stringResource(R.string.opacity), part.alpha) { v -> edit("alpha") { it.copy(alpha = v) } }
    // What a touch does there is what its keys say, and beside them it opens the app. On the events it opens one, or the calendar.
    if (part.kind == PartKind.Playing || part.kind == PartKind.Agenda) return@Block

    Question(stringResource(R.string.on_tap)) {
        val link = part.tap.startsWith("url:")
        Chips {
            Chip(stringResource(R.string.tap_nothing), part.tap.isEmpty(), choice = true) { edit("") { it.copy(tap = "") } }
            Chip(stringResource(R.string.tap_alarms), part.tap == "alarms", choice = true) { edit("") { it.copy(tap = "alarms") } }
            Chip(stringResource(R.string.tap_calendar), part.tap == "calendar", choice = true) { edit("") { it.copy(tap = "calendar") } }
            Chip(stringResource(R.string.tap_torch), part.tap == "torch", choice = true) { edit("") { it.copy(tap = "torch") } }
            val target = apps.firstOrNull { part.tap == "app:${it.key}" }
            Chip(target?.label ?: stringResource(R.string.tap_app), target != null, choice = true) { pickApp(Picking.Tap) }
            Chip(stringResource(R.string.tap_link), link, choice = true) { edit("") { it.copy(tap = "url:") } }
        }
        if (link) {
            var address by remember(index) { mutableStateOf(TextFieldValue(part.tap.removePrefix("url:"))) }
            Field(address, "https://", keyboard = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false)) {
                address = it
                edit("url") { p -> p.copy(tap = "url:${it.text.trim()}") }
            }
        }
    }
}

/**
 * The colours of the theme, after these [first] ones. Its palette begins with the accent in most themes, and that is there
 * once: a part that has it by its place in the palette has it.
 */
@Composable
private fun Colours(first: List<String>, chosen: String, pick: (String) -> Unit) {
    val theme = LocalTheme.current
    val names = first + theme.palette.indices.map { "p${it + 1}" }.filter { theme.named(it) != theme.accent }
    Swatches(names, if (chosen !in names && theme.named(chosen) == theme.accent) "accent" else chosen, pick)
}

@Composable
private fun OrderCard(copy: () -> Unit, raise: (Int) -> Unit, delete: () -> Unit, done: () -> Unit) = Block {
    Chips {
        Chip(stringResource(R.string.done), false, glyph = Glyph.Check, onClick = done)
        Chip(stringResource(R.string.duplicate), false, glyph = Glyph.Copy, onClick = copy)
        Chip(stringResource(R.string.forward), false, glyph = Glyph.Up) { raise(1) }
        Chip(stringResource(R.string.backward), false, glyph = Glyph.Down) { raise(-1) }
        Chip(stringResource(R.string.delete), false, glyph = Glyph.Trash, onClick = delete)
    }
}

private fun nameOf(kind: PartKind): Int = when (kind) {
    PartKind.Text -> R.string.part_text
    PartKind.Ring -> R.string.part_ring
    PartKind.Bar -> R.string.part_bar
    PartKind.Dial -> R.string.part_dial
    PartKind.Month -> R.string.part_month
    PartKind.Date -> R.string.part_date
    PartKind.App -> R.string.part_app
    PartKind.Photo -> R.string.part_photo
    PartKind.Shape -> R.string.part_shape
    PartKind.Pane -> R.string.part_pane
    PartKind.Playing -> R.string.playing
    PartKind.Agenda -> R.string.agenda
}

private fun placeholderName(one: String): Int = when (one.substringBefore(':')) {
    "time" -> R.string.time
    "hour" -> R.string.hour
    "minute" -> R.string.minute
    "second" -> R.string.second
    "weekday" -> R.string.weekday
    "day" -> R.string.day
    "month" -> R.string.month
    "year" -> R.string.year
    "date" -> R.string.date
    "week" -> R.string.week
    "battery" -> R.string.battery
    "alarm" -> R.string.alarm
    "storage" -> R.string.storage
    else -> R.string.days_until
}

/** The page to choose an app from, on the plane that is behind it. */
@Composable
private fun AppPicker(apps: List<AppEntry>, close: () -> Unit, pick: (AppEntry) -> Unit) = CompositionLocalProvider(LocalUnder provides Under.Plane) {
    var query by remember { mutableStateOf(TextFieldValue()) }
    val shown = remember(apps, query.text) { apps.matching(query.text) }
    // Takes the touches that nothing on it wants: they must not reach what is behind.
    Column(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }.statusBarsPadding().imePadding()) {
        PageTop(stringResource(R.string.choose_app), close)
        Field(query, stringResource(R.string.search_apps), Modifier.padding(horizontal = Side, vertical = 12.dp), glyph = Glyph.Search) { query = it }
        LazyColumn(
            Modifier.weight(1f).fadeTop(12.dp),
            contentPadding = PaddingValues(start = Side, end = Side, bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
        ) {
            itemsIndexed(shown, key = { _, app -> app.key }) { at, app ->
                if (at > 0) Hairline()
                Row(
                    Modifier.fillMaxWidth().press { pick(app) }.defaultMinSize(minHeight = TallRowHeight),
                    Arrangement.spacedBy(12.dp),
                    Alignment.CenterVertically,
                ) {
                    AppIcon(app, 36.dp)
                    Say(app.label, lines = 1)
                }
            }
        }
    }
}
