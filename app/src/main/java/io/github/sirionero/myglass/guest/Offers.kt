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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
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
import io.github.sirionero.myglass.ui.Glyph
import io.github.sirionero.myglass.ui.GlyphIcon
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
                    Say("${list.size}", Type.Small, theme.soft)
                    // It ends where the lines of the page do, and not the square it is drawn in.
                    GlyphIcon(Glyph.Fold, theme.soft, Modifier.offset(x = 5.dp).graphicsLayer { rotationZ = if (unfolded) 180f else 0f }, size = 18.dp)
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
 * colour that is seen on those pages, and in the middle of that.
 *
 * @param like what the app sent with its question, when it is the app that asks to have this widget on the Home
 */
@Composable
internal fun Preview(offer: Offer, cells: Cells, grid: CellGrid, like: RemoteViews? = null) {
    val theme = LocalTheme.current
    val corner = theme.look.glass.corner
    var failed by remember(offer.key) { mutableStateOf(offer.info.previewLayout == 0 && like == null) }
    var laidOut by remember(offer.key) { mutableStateOf<Tone?>(null) }
    val art = if (failed) rememberPicture(offer) else null
    val staged = (if (failed) art?.tone else laidOut)?.lostOn(theme.look.dark) == true
    // Known before there is anything to show: no row moves when its picture comes.
    val room = if (cells.h == 1) LOW else HIGH
    val wide = if (staged) WIDE - 2 * EDGE else WIDE
    val high = if (staged) room - 2 * EDGE else room
    val stage = remember(corner) { Squircle(16.dp, corner) }
    val w = grid.width(cells.w)
    val h = grid.height(cells.h)
    Box(
        Modifier.size(WIDE.dp, room.dp).then(if (staged) Modifier.background(theme.ink.copy(alpha = STAGE), stage) else Modifier),
        if (staged) Alignment.Center else Alignment.CenterStart,
    ) {
        if (failed) {
            if (art != null) Drawn(art, wide, high, w)
        } else {
            val scale = minOf(wide / w, high / h, 1f)
            val squircle = remember(corner, w, h) { Squircle(guestRound(w, h).dp, corner) }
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
                modifier = Modifier.layout { view, _ ->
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

/** The picture that an app gives of its widget, or its [icon], and the tone of it. */
private class Art(val picture: Drawable, val icon: Boolean, val tone: Tone?)

@Composable
private fun rememberPicture(offer: Offer): Art? {
    val context = LocalContext.current
    val art by produceState<Art?>(null, offer.key) {
        val density = context.resources.displayMetrics.densityDpi
        value = withContext(Dispatchers.IO) {
            val given = runCatching { offer.info.loadPreviewImage(context, density) }.getOrNull()
            (given ?: runCatching { offer.info.loadIcon(context, density) }.getOrNull())?.let { picture ->
                // Over the whole of the small copy: how much of a picture is air doesn't change with its proportions.
                Art(picture, icon = given == null, toneDrawn { picture.setBounds(0, 0, POINTS_W, POINTS_H); picture.draw(it) })
            }
        }
    }
    return art
}

/** The tone of what a widget shows in its view. */
internal fun toneOf(view: GuestView): Tone? {
    // A picture with something in it that only the screen can draw can't be looked at here: it is shown as it is.
    val whole = view.picture()?.takeUnless { it.requiresHardwareAcceleration() } ?: return null
    return toneDrawn(view.height / view.resources.displayMetrics.density) { it.drawPicture(whole, Rect(0, 0, POINTS_W, POINTS_H)) }
}

/** The tone of something that is drawn, from a small copy of it; null if it can't be drawn so. Of a widget, so [high] in dp, that of its bands too. */
private fun toneDrawn(high: Float = 0f, draw: (android.graphics.Canvas) -> Unit): Tone? = try {
    val small = Bitmap.createBitmap(POINTS_W, POINTS_H, Bitmap.Config.ARGB_8888)
    draw(android.graphics.Canvas(small))
    val points = IntArray(POINTS_W * POINTS_H)
    small.getPixels(points, 0, POINTS_W, 0, 0, POINTS_W, POINTS_H)
    small.recycle()
    toneOf(points, POINTS_W, high)
} catch (_: RuntimeException) {
    null
}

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
 * A picture of another app, whole and in its proportions in so much room, in dp. One of a widget has the corners that this will
 * have on the Home, where it is [across] wide, as small as the picture is of it. An icon has its own.
 */
@Composable
private fun Drawn(art: Art, wide: Float, high: Float, across: Float) {
    val density = LocalDensity.current.density
    val corner = LocalTheme.current.look.glass.corner
    val picture = art.picture
    val w = picture.intrinsicWidth.takeIf { it > 0 }?.div(density) ?: wide
    val h = picture.intrinsicHeight.takeIf { it > 0 }?.div(density) ?: high
    val fit = minOf(wide / w, high / h)
    val shape = remember(art, wide, across, corner) {
        val scale = w * fit / across
        if (art.icon) RectangleShape else Squircle((guestRound(across, h * fit / scale) * scale).dp, corner)
    }
    Canvas(Modifier.size((w * fit).dp, (h * fit).dp).clip(shape)) {
        picture.setBounds(0, 0, size.width.toInt(), size.height.toInt())
        drawIntoCanvas { picture.draw(it.nativeCanvas) }
    }
}
