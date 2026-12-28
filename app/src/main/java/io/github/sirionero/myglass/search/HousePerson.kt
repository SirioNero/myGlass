package io.github.sirionero.myglass.search

import android.content.pm.PackageManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.ui.ButtonHeight
import io.github.sirionero.myglass.ui.LocalTheme
import io.github.sirionero.myglass.ui.Type
import io.github.sirionero.myglass.ui.finger
import io.github.sirionero.myglass.ui.press
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** How often the row of somebody says again since when they are where they are, while it is there. */
private const val TICK = 30_000L

/** The sign of where somebody is, before it. */
private val PLACE_SIGN = 14.dp

/**
 * Somebody of the house, among the contacts: their face, their name, where they are and since when, and the arrow that opens
 * the way there on the maps of the phone. The face is that of their [contact], if one alone has all the words of their name;
 * and a touch opens that, or else them in the source, if that shows them. "Go" never opens them in the source, nor the map
 * ([one] says what it does). All of it is as the house has it now, and the time is written again every half a minute.
 */
@Composable
internal fun PersonRow(searching: Searching, one: Found, best: Boolean, found: Thing, contact: Person?, sight: InSight) {
    val search = searching.search
    val now by search.house.now.collectAsStateWithLifecycle()
    val thing = now.thing(found.id) ?: found
    val source = search.keeper.label
    val context = LocalContext.current
    val words = context.resources
    val clock by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(TICK)
            value = System.currentTimeMillis()
        }
    }
    val line = thing.whereabouts(now.where, clock).line(source, search.numbers, { words.getString(it) }) { id, count -> words.getQuantityString(id, count) }
    val position = thing.arrow(now.where)
    // Which map opens the way there, and its name, as Android says them: not on the thread that draws. With the place it is of.
    val way by produceState<WayFrom?>(null, position, thing.title) {
        value = position?.let { at ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val packages = context.packageManager
                    wayTo(at, thing.title, PhoneMaps(packages))?.let { way ->
                        WayFrom(at, thing.title, way, way.app?.let { packages.getApplicationLabel(packages.getApplicationInfo(it, PackageManager.ApplicationInfoFlags.of(0))).toString() })
                    }
                }.getOrNull()
            }
        }
    }
    DisposableEffect(sight, found.id) { onDispose { sight.gone(found.id) } }
    Touched(
        searching, one, best, thing.title, "",
        if (contact != null) stringResource(R.string.find_open_contact) else stringResource(R.string.find_open_in, source),
        modifier = Modifier.onGloballyPositioned { sight.lies(found.id, it.boundsInWindow()) },
        opens = contact != null || thing.opens,
        lines = 2,
        under = { Where(line) },
        trailing = {
            // What was found out stays a moment longer than the place it was found from: until the way to where they are now is
            // there, the one to where they were is not shown. With no place there is no arrow.
            way?.takeIf { it.leadsTo(position, thing.title) }?.let { to ->
                val says = if (to.app == null) stringResource(R.string.house_way, thing.title) else stringResource(R.string.house_way_to, thing.title, to.app)
                WayButton(says) { searching.start(to.way.intent(), one.reached) }
            }
        },
    ) { if (contact != null) ContactFace(search.people, contact) else TintedInitials(thing.title, thing.id, Mark.Person) }
}

/** Where somebody is: the sign of home or of another place, the place, and softer since when and how old that is. */
@Composable
private fun Where(line: WhereLine) {
    val theme = LocalTheme.current
    Row(Modifier.padding(top = 1.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        when (line.home) {
            true -> MarkIcon(Mark.House, theme.ink, size = PLACE_SIGN)
            false -> SignIcon(HouseSign.Pin, theme.ink, size = PLACE_SIGN)
            null -> {}
        }
        val text = buildAnnotatedString {
            withStyle(SpanStyle(color = if (line.home == null) theme.soft else theme.ink, fontWeight = if (line.home == null) null else FontWeight.Medium)) { append(line.place) }
            line.rest?.let { withStyle(SpanStyle(color = theme.soft)) { append(BETWEEN + it) } }
        }
        BasicText(text, style = Type.Small, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** The arrow at the end of the row of somebody: as the other buttons of the rows, apart from the row for who has the screen read. */
@Composable
internal fun WayButton(says: String, run: () -> Unit) {
    val theme = LocalTheme.current
    Box(
        Modifier
            .finger(Modifier.press(onClick = run).semantics { contentDescription = says })
            .size(ButtonHeight)
            .background(theme.hint, CircleShape),
        Alignment.Center,
    ) { SignIcon(HouseSign.Arrow, theme.ink, size = 20.dp) }
}
