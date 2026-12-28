package io.github.sirionero.myglass.widget

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.github.sirionero.myglass.apps.IconArt
import io.github.sirionero.myglass.home.nameScale
import io.github.sirionero.myglass.playing.Laid
import io.github.sirionero.myglass.playing.laid
import kotlin.math.max
import kotlin.math.min

/** How near the end of a widget what plays is laid out at the most: on a pane of its own as far as on one that comes ([INSET]), and right on the wallpaper in line with the icons. */
private const val ON_PANE = INSET
private const val BARE = 8f

/** Right on the wallpaper it is written larger, as what the other widgets have fills a box that is so much larger there: two cells are 215 high, and 183 on a pane that came. */
private const val BARE_LETTERS = 215f / 183f

/**
 * A [part] that shows what plays, laid out in a widget whose parts have so much [room], in dp, as it [stand]s there. The one place
 * that says so, for who draws it, for who asks which key a finger is on, and for who looks at the wallpaper behind it.
 *
 * @param phone how large the letters of the phone are: it is written as much larger as the names of the apps are
 * @param framed whether something around the widget has moved its parts in already, as a pane that comes does: the window of a page
 * that shows it as it will be. It is laid out as on that pane, and not as far in again and larger
 */
fun Base.playing(part: Part, room: Size, stand: Stand, phone: Float, framed: Boolean = false): Laid {
    val paned = stand.paned(this)
    // A pane that came moves the parts of most widgets in already ([inset]); not of one with a glass of its own, that is made of the veil of the Home by then.
    val edge = if (framed || inset(stand.came) > 0f) 0f else if (paned) ON_PANE else BARE
    val box = Rect(Offset(part.x * room.width, part.y * room.height), Size(part.w * room.width, part.h * room.height))
    return laid(box, room, edge, nameScale(phone) * if (paned || framed) 1f else BARE_LETTERS)
}

/** How round a cover is, in dp: at the least on a pane, and at the most right on the wallpaper, where it is as round as on the pane of two cells. */
private const val COVER_LEAST = 4f
private const val COVER_MOST = 14f

/**
 * How round a cover of so many dp on a [side] is, in dp. On a pane, which is so [round] ([roundIn]), its curve is beside that of the
 * pane, which is [ON_PANE] further out; right on the wallpaper it is as round as an icon of its size.
 */
fun coverRound(side: Float, paned: Boolean, round: Float): Float = if (paned) max(COVER_LEAST, round - ON_PANE) else min(COVER_MOST, side * IconArt.RADIUS)

/** The parts that show what plays, by where they are among all of them. */
fun WidgetSpec.playing(): List<Int> = parts.indices.filter { parts[it].kind == PartKind.Playing }

/** How many marks there are of such a part after those of all the parts ([marks]): the name of the app, and the keys. */
internal const val MORE_MARKS = 2

/** Where the first of these is, among the colours that a widget is drawn in ([Stand.colours]): null for a part that has none. */
fun WidgetSpec.label(at: Int): Int? = playing().indexOf(at).takeIf { it >= 0 }?.let { parts.size + it * MORE_MARKS }
