package io.github.sirionero.myglass.guest

import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.widget.RemoteViews
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppIcon
import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.apps.plainText
import io.github.sirionero.myglass.apps.rank
import io.github.sirionero.myglass.glass.Squircle
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.ui.Block
import io.github.sirionero.myglass.ui.Field
import io.github.sirionero.myglass.ui.FoldArrow
import io.github.sirionero.myglass.ui.FoldGap
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.Hairline
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Rows
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.TallRowHeight
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.press
import io.github.sirionero.myglass.ui.squircle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** With more apps than these, the list can be searched. */
private const val MANY = 6

/** With no more widgets than these, they are all shown without a touch. */
private const val FEW = 6

/**
 * The room for the picture of a widget in the list, in dp: as wide for all, which keeps their names in line, and [LOW] for one
 * of a single row of cells, which would be larger here than on the Home, or in the middle of nothing. And what a picture on a
 * stage leaves free around it.
 */
private const val WIDE = 148f
private const val HIGH = 100f
private const val LOW = 56f
private const val EDGE = 8f

/** How much of the colour of the writing a stage is made of: enough for a white picture to be read on a white page. */
private const val STAGE = 0.7f

/** A picture is looked at in this many points, across and down, to know its tone. */
private const val POINTS_W = 144
private const val POINTS_H = 96

/**
 * The widgets that the apps of the phone offer, to choose one for the Home: an app a row, which opens on its widgets,
 * each as it says it looks and with the cells it takes on this screen.
 */
@Composable
fun Offers(grid: CellGrid, add: (Offer, Cells) -> Unit) {
    val guests = LocalContext.current.myGlass.guests
    val theme = LocalTheme.current
    val found by produceState<List<Offer>?>(null, guests.offered) { value = guests.offers() }
    val offers = found
    Block {
        Say(stringResource(R.string.guest_apps_detail), Type.Small, theme.soft)
        // Nothing while Android is asked: it takes a moment, and an empty list would be a wrong answer.
        if (offers != null) {
            if (offers.isEmpty()) Say(stringResource(R.string.no_app_widgets)) else OfferList(offers, grid, add)
        }
    }
}

@Composable
private fun OfferList(offers: List<Offer>, grid: CellGrid, add: (Offer, Cells) -> Unit) {
    val installed by LocalContext.current.myGlass.apps.all.collectAsState()
    val theme = LocalTheme.current
    var wanted by remember { mutableStateOf(TextFieldValue()) }
    var open by remember { mutableStateOf(emptySet<String>()) }
    val groups = remember(offers) { offers.groupBy { it.group } }
    val word = plainText(wanted.text)
    val shown = remember(groups, word) {
        if (word.isEmpty()) {
            groups
        } else {
            // By the name of the app, which brings all its widgets, or by the name of a widget.
            groups.mapValues { (_, list) -> if (rank(plainText(list.first().app), word) != null) list else list.filter { rank(plainText(it.label), word) != null } }
                .filterValues { it.isNotEmpty() }
        }
    }
    // A few are all in sight at once; more than that, and each app opens on its own, for each picture is a widget drawn.
    val few = remember(shown) { shown.values.sumOf { it.size } <= FEW }
    if (groups.size > MANY) Field(wanted, stringResource(R.string.search_widgets), glyph = Glyph.Search) { wanted = it }
    if (shown.isEmpty()) Say(stringResource(R.string.no_widgets), Type.Small, theme.soft)
    Rows {
        for ((group, list) in shown) {
            key(group) {
                val first = list.first()
                val unfolded = few || group in open
                val entry = remember(installed, group) {
                    installed.orEmpty().firstOrNull { "${it.component.packageName}#${it.key.substringAfterLast('#')}" == group }
                }
                if (group != shown.keys.first()) Hairline()
                Row(
                    Modifier.fillMaxWidth().press { open = if (group in open) open - group else open + group }.defaultMinSize(minHeight = TallRowHeight),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (entry != null) AppIcon(entry, 36.dp) else UnlistedIcon(first, 36.dp)
                    Say(first.app, lines = 1, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(FoldGap), verticalAlignment = Alignment.CenterVertically) {
                        Say("${list.size}", Type.Small, theme.soft)
                        FoldArrow { if (unfolded) 180f else 0f }
                    }
                }
                if (unfolded) Column(Modifier.padding(top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (offer in list) key(offer.key) { OfferRow(offer, grid) { add(offer, it) } }
                }
            }
        }
    }
}

@Composable
private fun OfferRow(offer: Offer, grid: CellGrid, add: (Cells) -> Unit) {
    val guests = LocalContext.current.myGlass.guests
    val theme = LocalTheme.current
    val cells = remember(offer, grid) { guests.wants(offer.info).first(grid) }
    val size = "${cells.w} × ${cells.h}"
    Row(
        Modifier.fillMaxWidth().press { add(cells) }.semantics { contentDescription = "${offer.label}, $size" },
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Preview(offer, cells, grid)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Say(offer.label, lines = 2)
            Say(size, Type.Small, theme.soft)
        }
    }
}

/**
 * The widget as it says it looks: laid out as large as it will be on the Home, and made smaller to fit. Where the
 * app gives no such thing, or it can't be shown, the picture it gives, or its icon. Whichever it is, it begins where the
 * lines of the page do.
 *
 * A widget made to lie on a wallpaper is drawn in white with nothing behind it, and on the page of a light theme it
 * would not be seen: a picture that would be lost there lies on a stage of the colour of the writing, which is the
 * colour that is seen on those pages, and in the middle of that. Where the widget is a card by itself, with only its
 * header on nothing, the stage is as large as the card, as its pane is on the Home.
 *
 * @param like what the app sent with its question, when it is the app that asks to have this widget on the Home
 * @param alone it is not one of a list, whose names begin on one line: it takes no more room from side to side than it is wide
 */
@Composable
internal fun Preview(offer: Offer, cells: Cells, grid: CellGrid, like: RemoteViews? = null, alone: Boolean = false) {
    val theme = LocalTheme.current
    val corner = theme.look.glass.corner
    var failed by remember(offer.key) { mutableStateOf(offer.info.previewLayout == 0 && like == null) }
    var laidOut by remember(offer.key) { mutableStateOf<Tone?>(null) }
    // Known before there is anything to show: no row moves when its picture comes.
    val room = if (cells.h == 1) LOW else HIGH
    val w = grid.width(cells.w)
    val h = grid.height(cells.h)
    val stage = theme.ink.copy(alpha = STAGE)
    val art = if (failed) rememberPicture(offer, h, room, stage) else null
    val tone = if (failed) art?.tone else laidOut
    val lost = tone?.lostOn(theme.look.dark) == true
    // A card has its stage right behind it, as large as it is.
    val staged = lost && !tone.card(isOne = false)
    val round = remember(corner) { Squircle(16.dp, corner) }
    val size = if (alone) Modifier.height(room.dp) else Modifier.size(WIDE.dp, room.dp)
    Box(
        size.then(if (staged) Modifier.background(stage, round).padding(horizontal = EDGE.dp) else Modifier),
        if (staged) Alignment.Center else Alignment.CenterStart,
    ) {
        if (failed) {
            if (art != null) Drawn(art, w)
        } else {
            val edges = if (staged) 2 * EDGE else 0f
            val scale = minOf((WIDE - edges) / w, (room - edges) / h, 1f)
            val squircle = remember(corner, w, h) { Squircle(guestRound(w, h).dp, corner) }
            val behind = remember(corner, w, h, scale) { Squircle((guestRound(w, h) * scale).dp, corner) }
            AndroidView(
                factory = { context ->
                    GuestView(context).apply {
                        preview(offer.info, like)
                        // What it looks like can be told once it has a size, and what is in it has one too.
                        var looked = false
                        addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                            if (!looked && view.width > 0 && view.height > 0) {
                                looked = true
                                view.post { laidOut = toneOf(view as GuestView) }
                            }
                        }
                    }
                },
                modifier = Modifier.then(if (lost && !staged) Modifier.background(stage, behind) else Modifier).layout { view, _ ->
                    val whole = view.measure(Constraints.fixed(w.dp.roundToPx(), h.dp.roundToPx()))
                    // It takes the room that it is seen in, and not that of the Home.
                    layout((whole.width * scale).toInt(), (whole.height * scale).toInt()) {
                        whole.placeWithLayer(0, 0) {
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0f)
                            shape = squircle
                            clip = true
                        }
                    }
                },
                update = { if (it.broken) failed = true },
            )
        }
    }
}

/** The picture that an app gives of its widget, or its [icon], as large as it is drawn; its tone; and where the [ground] of the widget is in it, if that is a card. */
private class Art(val image: ImageBitmap, val icon: Boolean, val tone: Tone, val ground: Bounds?)

/** That picture of a widget which is so [high] on the Home, for so much [room] from top to bottom, in dp; on the [stage] already, if it is a card that would be lost. */
@Composable
private fun rememberPicture(offer: Offer, high: Float, room: Float, stage: Color): Art? {
    val context = LocalContext.current
    val dark = LocalTheme.current.look.dark
    val art by produceState<Art?>(null, offer.key, stage, dark) {
        val metrics = context.resources.displayMetrics
        fun drawn(picture: Drawable, icon: Boolean): Art {
            // Over the whole of the small copy: how much of a picture is air doesn't change with its proportions.
            val points = small { picture.setBounds(0, 0, POINTS_W, POINTS_H); picture.draw(it) }
            val tone = toneOf(points, POINTS_W, if (icon) 0f else high)
            val lost = tone.lostOn(dark)
            val card = tone.card(isOne = false)
            val edges = if (lost && !card) 2 * EDGE else 0f
            // A header on nothing may begin at the very top of the picture, where the curve of the stage would cut it: that goes on over it.
            val over = if (lost && card && groundIn(points, POINTS_W)?.top != 0) EDGE else 0f
            // Whole, and in its proportions.
            val w = picture.intrinsicWidth.takeIf { it > 0 } ?: POINTS_W
            val h = picture.intrinsicHeight.takeIf { it > 0 } ?: POINTS_H
            val fit = minOf((WIDE - edges) / w, (room - edges - over) / h) * metrics.density
            val top = (over * metrics.density).toInt()
            val image = Bitmap.createBitmap((w * fit).toInt().coerceAtLeast(1), top + (h * fit).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(image)
            if (lost && card) canvas.drawColor(stage.toArgb())
            picture.setBounds(0, top, image.width, image.height)
            picture.draw(canvas)
            return Art(image.asImageBitmap(), icon, tone, if (card && !lost) groundIn(image.points(), image.width) else null)
        }
        value = withContext(Dispatchers.IO) {
            // One that can't be drawn is as none at all.
            runCatching { offer.info.loadPreviewImage(context, metrics.densityDpi)?.let { drawn(it, icon = false) } }.getOrNull()
                ?: runCatching { offer.info.loadIcon(context, metrics.densityDpi)?.let { drawn(it, icon = true) } }.getOrNull()
        }
    }
    return art
}

/** The tone of what a widget shows in its view. */
internal fun toneOf(view: GuestView): Tone? {
    // A picture with something in it that only the screen can draw can't be looked at here: it is shown as it is.
    val whole = view.picture()?.takeUnless { it.requiresHardwareAcceleration() } ?: return null
    return try {
        toneOf(small { it.drawPicture(whole, Rect(0, 0, POINTS_W, POINTS_H)) }, POINTS_W, view.height / view.resources.displayMetrics.density)
    } catch (_: RuntimeException) {
        null
    }
}

/** The points of a small copy of something that is drawn. */
private fun small(draw: (android.graphics.Canvas) -> Unit): IntArray {
    val copy = Bitmap.createBitmap(POINTS_W, POINTS_H, Bitmap.Config.ARGB_8888)
    draw(android.graphics.Canvas(copy))
    return copy.points().also { copy.recycle() }
}

private fun Bitmap.points() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

/** The icon of an app that is in no list of the apps, as a part of Android itself: in the look and the shape of those of the other rows. */
@Composable
private fun UnlistedIcon(offer: Offer, size: Dp) {
    val context = LocalContext.current
    val theme = LocalTheme.current
    val look = theme.look.icons
    val glass = look == IconLook.Glass
    val plates = theme.iconPlates
    val shape = Shaped.shape(context, look)
    val side = with(LocalDensity.current) { size.roundToPx() }
    val icon by produceState<ImageBitmap?>(null, offer.group, look, plates, side, shape) {
        val density = context.resources.displayMetrics.densityDpi
        value = withContext(Dispatchers.IO) { runCatching { offer.info.loadIcon(context, density)?.let { IconArt.of(it, look, side, shape, plates).art.asImageBitmap() } }.getOrNull() }
    }
    Canvas(Modifier.size(size).then(if (glass) Modifier.background(theme.tile, squircle(size * (shape.radius ?: 0.5f))) else Modifier)) {
        icon?.let { drawImage(it, colorFilter = if (glass) ColorFilter.tint(theme.icons.iconInk(offer.group)) else null) }
    }
}

/**
 * A picture of another app. One of a widget has the corners that this will have on the Home, where it is [across] wide, as small
 * as the picture is of it: around its ground, if it is a card, and what it has past that is as it is. An icon has its own.
 *
 * The outline is filled with the picture, and not the picture cut to the outline, whose edge would be in steps.
 */
@Composable
private fun Drawn(art: Art, across: Float) {
    val corner = LocalTheme.current.look.glass.corner
    val image = art.image
    val size = with(LocalDensity.current) { DpSize(image.width.toDp(), image.height.toDp()) }
    Spacer(
        Modifier.size(size).drawWithCache {
            val all = Bounds(0, 0, image.width, image.height)
            val part = art.ground ?: all
            val scale = image.width / across
            val round = guestRound(across, (part.bottom - part.top) / scale) * scale
            val outline = Path().apply {
                addOutline(Squircle(round.toDp(), corner).createOutline(Size((part.right - part.left).toFloat(), (part.bottom - part.top).toFloat()), layoutDirection, this@drawWithCache))
                translate(Offset(part.left.toFloat(), part.top.toFloat()))
            }
            val filled = ShaderBrush(ImageShader(image))
            onDrawBehind {
                if (art.icon) {
                    drawImage(image)
                } else {
                    if (part != all) clipRect(part.left.toFloat(), part.top.toFloat(), part.right.toFloat(), part.bottom.toFloat(), ClipOp.Difference) { drawImage(image) }
                    drawPath(outline, filled)
                }
            }
        },
    )
}
