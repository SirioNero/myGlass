package io.github.sirionero.myglass.search

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Process
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Motion
import io.github.sirionero.myglass.ui.PillButton
import io.github.sirionero.myglass.ui.Say
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.finger
import io.github.sirionero.myglass.ui.press
import kotlin.math.roundToInt

/** How much of its ink the row that asks has while it waits for an answer, as a button of the house. */
private const val WAITS = 0.4f

/** What moves less than this has not moved under the finger. */
private val SLIGHT = 4.dp

/** The corners of a picture, and how large it is on the card. */
private val PICTURE_ROUND = 12.dp
private val CARD = CARD_PICTURE.dp
private val ROW = ROW_PICTURE.dp

/** No picture larger than this on a side is read: what comes for a page of Wikipedia is 250 points wide. */
private const val LONGEST = 4096

/**
 * The row of the results from the web. Until somebody touches it it only says what a touch would send, and where: nothing is
 * asked. Touched, it says that it asks; and what comes takes its place, at the end of everything, where nothing over it moves.
 * What came for other words is not of these: in the frame in which they change, it asks again.
 */
@Composable
internal fun FromWebRow(searching: Searching, one: Found.FromWeb, sight: InSight) {
    val web = searching.search.fromWeb
    val all by web.now.collectAsStateWithLifecycle()
    val now = all.takeIf { it.words != null && it.words == WebPlaces.words(one.typed) } ?: WebNow.Unasked
    when (now) {
        WebNow.Unasked, is WebNow.Asking -> AskRow(searching, one, sight.calm, waits = now is WebNow.Asking)
        is WebNow.Shown -> Column {
            WebHeading()
            Shown(searching, now.found, now.words, sight.calm)
        }
        is WebNow.Empty -> Column {
            WebHeading()
            Say(stringResource(R.string.find_web_nothing, one.typed.quoted()), Type.Body, LocalTheme.current.soft, Modifier.padding(horizontal = ROW_SIDE, vertical = 14.dp))
        }
        is WebNow.Silent -> Column {
            WebHeading()
            Silent(searching, one, way = now.way)
        }
    }
}

/**
 * As the title of the other groups, with at the other end of the line where it comes from. Who answers is never cut: with the
 * largest letters it goes under the title, and on two lines if it has to. What Wikipedia writes is free, as long as it is said
 * that it is of Wikipedia.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WebHeading() = FlowRow(Modifier.fillMaxWidth().padding(start = ROW_SIDE, end = ROW_SIDE, bottom = 8.dp), Arrangement.SpaceBetween) {
    val soft = LocalTheme.current.soft
    Say(stringResource(R.string.find_from_web), Type.Small.copy(fontWeight = FontWeight.Medium), soft, Modifier.padding(end = 10.dp).semantics { heading() }, lines = 2)
    Say(stringResource(R.string.find_web_sources), Type.Small, soft, lines = 2)
}

/**
 * Before the touch, and while it asks. That it sends what is written, and to whom, it says every time: it is the one row that
 * takes something out of the phone, and not into another app.
 */
@Composable
private fun AskRow(searching: Searching, one: Found.FromWeb, calm: Calm, waits: Boolean) {
    val theme = LocalTheme.current
    val quiet = keyboardAway()
    val knock = remember(calm) { Knock(calm) }
    val typed = one.typed
    SideEffect { knock.says(typed, SystemClock.uptimeMillis()) }
    val asking = stringResource(R.string.find_web_asking)
    WebRow(
        knock,
        does = null,
        label = stringResource(R.string.find_web_ask_said),
        state = asking.takeIf { waits },
        enabled = !waits,
        run = {
            // The keyboard makes room for what comes.
            quiet()
            searching.run(one)
        },
    ) {
        MarkTile(Mark.Globe)
        Column(Modifier.weight(1f).clearAndSetSemantics { }, Arrangement.spacedBy(1.dp)) {
            // What it does, and to whom it sends the words, all of it: the row grows (Found.saysWhatItDoes).
            Say(stringResource(R.string.find_web_ask), Type.Body, if (waits) theme.ink.copy(alpha = WAITS) else theme.ink)
            Say(if (waits) asking else stringResource(R.string.find_web_sends, typed.quoted()), Type.Small, theme.soft)
        }
    }
}

/** What came: one card, the other pages of Wikipedia under it, and the titles that it suggests and that are not among those. */
@Composable
private fun Shown(searching: Searching, found: WebFound, words: String, calm: Calm) {
    val pictures by searching.search.fromWeb.pictures.collectAsStateWithLifecycle()
    val open = stringResource(R.string.find_open_browser)
    var first = true
    fun hair(): Boolean = (!first).also { first = false }
    found.card?.let { card ->
        key("card") {
            WebRow(rememberKnock(calm, "card ${card.opens}"), does = open, vertical = 12.dp, top = true, run = { searching.start(page(card.opens), Reached(Reached.WIKI)) }) {
                if (card.picture != null) Frame(card.picture, CARD, pictures) else MarkTile(Mark.Paper)
                Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
                    Say(card.title, Type.Head, lines = 2)
                    card.description?.let { Say(it, Type.Small, LocalTheme.current.soft, lines = 1) }
                    card.extract?.let { Say(it, Type.Small, modifier = Modifier.padding(top = if (card.description != null) 4.dp else 0.dp), lines = 3) }
                    // Whose words they are, under them: on two lines with the largest letters.
                    Say(stringResource(R.string.find_web_sources), Type.Label, LocalTheme.current.soft, Modifier.padding(top = 3.dp), lines = 2)
                }
            }
        }
        hair()
    }
    for (one in found.pages) key("page ${one.url}") {
        if (hair()) Hair()
        WebRow(rememberKnock(calm, one.url), does = open, run = { searching.start(page(one.url), Reached(Reached.WIKI)) }) {
            if (one.picture != null) Frame(one.picture, ROW, pictures) else MarkTile(Mark.Paper)
            Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
                Say(one.title, Type.Body, lines = 2)
                one.description?.let { Say(it, Type.Small, LocalTheme.current.soft, lines = 1) }
            }
        }
    }
    val fill = stringResource(R.string.find_web_fill)
    for (one in found.suggestions) key("suggestion ${one.url}") {
        if (hair()) Hair()
        val write = { searching.write(one.title) }
        // Its page of Wikipedia, in the browser: myGlass asks nothing more for a suggestion.
        WebRow(
            rememberKnock(calm, "suggestion ${one.url}"),
            does = open,
            actions = listOf(CustomAccessibilityAction(fill) { write(); true }),
            run = { searching.start(page(one.url), Reached(Reached.WIKI)) },
        ) {
            MarkTile(Mark.Paper)
            // On two lines at the most, and on four where the screen is narrow for the letters, as the rows of the house: on one,
            // with the largest letters, all of them were «Monte Bi…», and on two, on the narrowest screen, «Monte / Bianco di …».
            BasicText(added(one.title, words).said(), Modifier.weight(1f), Type.Body.copy(color = LocalTheme.current.ink), maxLines = if (narrowHouse()) 4 else 2, overflow = TextOverflow.Ellipsis)
            // Only the arrow, in the colour of what says less: with a disc of its own and the tile at the start, four rows of
            // them were eight grey shapes, which weighed more than the card. It ends where the rest does, and has room for a finger.
            MarkIcon(Mark.Fill, LocalTheme.current.soft, Modifier.finger(Modifier.press(onClick = write).semantics { contentDescription = fill }), size = 20.dp)
        }
    }
}

/** What was typed as it is, and what the suggestion adds to it in bold. */
private fun Pair<String, String>.said(): AnnotatedString = buildAnnotatedString {
    append(first)
    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(second) }
}

/** Nothing came in time, or there is no way to the network: what can be done, and again. */
@Composable
private fun Silent(searching: Searching, one: Found.FromWeb, way: Boolean) {
    val theme = LocalTheme.current
    Column(Modifier.fillMaxWidth().padding(start = ROW_SIDE, end = ROW_SIDE, top = 6.dp, bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
        Say(stringResource(R.string.find_web_silent), Type.Body, theme.soft)
        if (!way) Say(stringResource(R.string.find_web_no_way), Type.Small, theme.soft)
        // The same words, to the same: nothing goes out that has not gone already.
        PillButton(stringResource(R.string.find_web_again)) { searching.run(one) }
    }
}

/** A page of the web, in the app that opens it: the browser, as a rule. */
private fun page(url: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)

@Composable
internal fun rememberKnock(calm: Calm, of: String): Knock {
    val knock = remember(calm) { Knock(calm) }
    SideEffect { knock.says(of, SystemClock.uptimeMillis()) }
    return knock
}

/**
 * A row of the results from the web. A touch counts only by the rules of [knock]: what came from the web may come right under a
 * finger that was on its way to the row that asked for it. Who has the screen read, or uses a keyboard, comes the other way. The
 * row lies on the ground of a row that is touched as long as the finger is on it. Whoever says nothing of itself is called
 * [label], and what it does is [does]; what it is doing is its [state].
 */
@Composable
internal fun WebRow(
    knock: Knock,
    does: String?,
    run: () -> Unit,
    label: String? = null,
    state: String? = null,
    enabled: Boolean = true,
    actions: List<CustomAccessibilityAction> = emptyList(),
    vertical: Dp = 8.dp,
    top: Boolean = false,
    high: Dp = 58.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val theme = LocalTheme.current
    var held by remember { mutableStateOf(false) }
    val act by rememberUpdatedState(run)
    val can by rememberUpdatedState(enabled)
    val slight = with(LocalDensity.current) { SLIGHT.toPx() }
    Row(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { knock.lies(it.positionInWindow().y, slight, SystemClock.uptimeMillis()) }
            .background(if (held && enabled) theme.ink.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(ROUND - EDGE))
            .semantics(mergeDescendants = true) {
                if (label != null) contentDescription = label
                if (state != null) stateDescription = state
                if (actions.isNotEmpty()) customActions = actions
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled, onClickLabel = does, role = Role.Button) {
                if (knock.click(SystemClock.uptimeMillis())) act()
            }
            .pointerInput(knock) {
                awaitEachGesture {
                    // Taken here, as on a button of the house: nothing else is told of this finger but the list, which may take it to scroll.
                    val down = awaitFirstDown().also { it.consume() }
                    knock.down(down.uptimeMillis)
                    held = true
                    try {
                        val up = waitForUpOrCancellation()
                        if (up == null || (up.position - down.position).getDistance() > viewConfiguration.touchSlop) knock.lost() else if (knock.up() && can) act()
                        up?.consume()
                    } finally {
                        held = false
                    }
                }
            }
            .heightIn(min = high)
            .padding(horizontal = ROW_SIDE, vertical = vertical),
        Arrangement.spacedBy(ROW_GAP),
        if (top) Alignment.Top else Alignment.CenterVertically,
        content,
    )
}

/**
 * The place of a picture, there from the first frame: empty, with its thread, until the picture comes, and then it comes in.
 * One that did not come is its [mark] on the ground of a tile, a sheet of paper as a rule, as where there was none to come: the
 * thread is for a picture, and for its place. As large, and as round ([round]): nothing moves.
 */
@Composable
internal fun Frame(url: String, side: Dp, pictures: Map<String, ImageBitmap?>, mark: Mark = Mark.Paper, round: Dp = PICTURE_ROUND) {
    val theme = LocalTheme.current
    val shape = RoundedCornerShape(round)
    val image = pictures[url]
    val shown = remember(url) { Animatable(if (image != null) 1f else 0f) }
    LaunchedEffect(image) { if (image != null) shown.animateTo(1f, tween(Motion.STAND)) else shown.snapTo(0f) }
    val lost = image == null && url in pictures
    Box(
        Modifier
            .size(side)
            .clip(shape)
            .drawBehind { image?.let { drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = shown.value) } }
            .then(if (lost) Modifier.background(theme.hint) else Modifier.border(1.dp, theme.ink.copy(alpha = 0.12f), shape)),
        Alignment.Center,
    ) { if (lost) MarkIcon(mark, theme.ink) }
}

/**
 * The icon of a browser, of the profile that myGlass is in, flat as those of the other apps on the rows; the globe for one that
 * is not among the apps.
 */
@Composable
internal fun BrowserMark(app: String, apps: List<AppEntry>, bare: Boolean) {
    val entry = remember(app, apps) { apps.firstOrNull { it.pin == null && it.component.packageName == app && it.user == Process.myUserHandle() } }
    if (entry != null) AppMark(entry, bare) else MarkTile(Mark.Globe, bare)
}

/**
 * A picture of the web as large as it is drawn, [side] dp a side at [density], cut square from its middle. Never larger than
 * [LONGEST] on a side, and only in the memory. Null if it is none.
 */
internal fun webPicture(bytes: ByteArray, side: Int, density: Float): ImageBitmap? {
    val wanted = (side * density).roundToInt().coerceAtLeast(1)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val wide = bounds.outWidth
    val high = bounds.outHeight
    if (wide <= 0 || high <= 0 || wide > LONGEST || high > LONGEST) return null
    var sample = 1
    while (minOf(wide, high) / (sample * 2) >= wanted) sample *= 2
    val read = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    val edge = minOf(read.width, read.height)
    val square = Bitmap.createBitmap(read, (read.width - edge) / 2, (read.height - edge) / 2, edge, edge)
    return (if (edge == wanted) square else Bitmap.createScaledBitmap(square, wanted, wanted, true)).asImageBitmap()
}
