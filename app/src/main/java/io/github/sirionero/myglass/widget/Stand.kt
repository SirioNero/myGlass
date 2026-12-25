package io.github.sirionero.myglass.widget

import io.github.sirionero.myglass.glass.Bare
import io.github.sirionero.myglass.glass.Mark
import io.github.sirionero.myglass.glass.ON_DARK
import io.github.sirionero.myglass.glass.ON_LIGHT
import io.github.sirionero.myglass.glass.accentReads
import io.github.sirionero.myglass.glass.bare
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.glass.inkOver
import io.github.sirionero.myglass.glass.inked
import io.github.sirionero.myglass.glass.isLight
import io.github.sirionero.myglass.glass.written
import io.github.sirionero.myglass.guest.Panel
import kotlin.math.max
import kotlin.math.min

/** How far in from its edge a widget lays its parts out when a pane came under it, in dp. */
const val INSET = 16f

/**
 * How far in from its edge a widget lays its parts out, in dp on each side. One that has a ground only where it is
 * needed, or none, is drawn right up to its box, in line with the icons beside it: when it is [framed], with the pane
 * of the theme around it, it would touch that. A ground of its own was drawn with its parts where they are. The one
 * place that says so, for whoever draws a widget and whoever asks which part a finger is on.
 */
fun Base.inset(framed: Boolean): Float = if (framed && (ground == Ground.Auto || ground == Ground.None)) INSET else 0f

/**
 * How a widget of myGlass stands where it is on the Home: what it has under it, and the colours it is drawn in. With
 * nothing said, it is as its file wants it.
 *
 * @param came whether a pane is under it that its file doesn't give it: that of the theme, or the veil of a turned Home
 * @param cover how much that pane covers, or null for as much as the glass of the theme
 * @param bare whether the ground of its file is not there: the user took its glass away
 * @param colours for each part the colour it takes in place of the one its file names, or null
 * @param lost whether the Home, left to itself, has a pane under it: what a choice in its menu is told against
 * @param inked whether the pane that came is of the colour of the text of the theme, and not of its glass: what is on it
 *   is in the colour of what is written on the wallpaper
 */
data class Stand(
    val came: Boolean = false,
    val cover: Float? = null,
    val bare: Boolean = false,
    val colours: List<Int?> = emptyList(),
    val lost: Boolean = false,
    val inked: Boolean = false,
) {
    /** Whether there is a pane under a widget with this ground, its own or the one that came. */
    fun paned(base: Base): Boolean = came || !bare && (base.ground == Ground.Glass || base.ground == Ground.Colour)

    /** Whether that pane is of the glass of the theme: not of a colour that its file chose, nor the veil of a turned Home. */
    fun themed(base: Base): Boolean = paned(base) && !inked && (came || base.ground == Ground.Glass && base.colour == null)

    /** Whether the icons in it go with a turned Home, as those beside it: right on the wallpaper, or on the veil of that Home. */
    fun ofHome(base: Base): Boolean = inked || !paned(base)

    /**
     * The same with another theme or another wallpaper, until it is said how it stands there: what it has under it is
     * still there, or its parts would move twice, but of the glass of now; and no colour is left of those before.
     */
    fun meanwhile(): Stand = copy(cover = null, colours = emptyList(), inked = false)

    companion object {
        /** Before anything is known of the wallpaper under it: what its file and the user's choice say, and no pane that is only needed. */
        fun before(base: Base, panel: Panel): Stand = when (base.ground) {
            Ground.Glass -> Stand(bare = panel == Panel.Off, lost = true)
            Ground.Colour -> Stand(lost = true)
            Ground.None, Ground.Auto -> Stand(came = panel == Panel.On)
        }
    }
}

/** How the widgets of a Home stand, each by the id of its tile, and on what that was [said]: the theme and the wallpaper of then. */
data class Standing(val all: Map<String, Stand> = emptyMap(), private val said: Any? = null) {
    /** The same on those that there are [now]. The Home shows them in the very frame they come in, before anyone has looked at a widget there. */
    fun on(now: Any?): Map<String, Stand> = if (now == said) all else all.mapValues { it.value.meanwhile() }
}

/** What each kind of part is to whoever says whether a widget is read. A kind that isn't here is one nobody can tell. */
private val MARKS = mapOf(
    PartKind.Text to Mark.Kind.Writing,
    // The days of a month are small numbers.
    PartKind.Month to Mark.Kind.Writing,
    PartKind.Ring to Mark.Kind.Sign,
    PartKind.Bar to Mark.Kind.Sign,
    PartKind.Dial to Mark.Kind.Sign,
    PartKind.Shape to Mark.Kind.Sign,
    PartKind.App to Mark.Kind.Aside,
    PartKind.Photo to Mark.Kind.Aside,
    PartKind.Pane to Mark.Kind.Aside,
)

val PartKind.mark: Mark.Kind get() = MARKS[this] ?: Mark.Kind.Unknown

/** Drawn fainter than this, a shape shows more of what is behind it than of itself: what is on it lies on that. */
private const val FAINT = 0.5f

/** How far a text goes along its box as long as nobody has laid it out: half of it, from where it is aligned. */
private const val HALF = 0.5f

/**
 * For each part of a widget, the one that it lies on: the last of those before it that is under half of it or more, and
 * is a shape, a photo or a glass of the widget's own. Null for a part with nothing but the ground of the widget, or the
 * wallpaper, behind.
 *
 * @param written how far a text goes along its box, from 0 to 1
 */
fun List<Part>.beds(written: (Int) -> Float? = { HALF }): List<Int?> = mapIndexed { at, part ->
    val wide = part.w * if (part.kind == PartKind.Text) written(at) ?: HALF else 1f
    val left = part.x + part.align.from(part.w, wide)
    (at - 1 downTo 0).firstOrNull { under ->
        val bed = this[under]
        bed.carries && holds(bed.x, bed.w, left, wide) && holds(bed.y, bed.h, part.y, part.h)
    }
}

/** Whether what lies on it has it behind, and not the wallpaper. The glass of the theme is made to be written on, however little it covers. */
private val Part.carries: Boolean
    get() = when (kind) {
        PartKind.Shape -> alpha >= FAINT
        PartKind.Photo -> photo.isNotEmpty() && alpha >= FAINT
        PartKind.Pane -> colour == "ink" || alpha >= FAINT
        else -> false
    }

/** Whether something so [wide], that begins [at], holds half of what is so [long] and begins [from]. */
private fun holds(at: Float, wide: Float, from: Float, long: Float): Boolean = min(at + wide, from + long) - max(at, from) >= long / 2

/** The parts of a widget that lie on another, and those they lie on: their colours were chosen to go together, and stay those of the file wherever it is. */
fun List<Part>.layered(): Set<Int> = beds().let { beds -> indices.filter { beds[it] != null || it in beds }.toSet() }

/** What there is behind a part of a widget where it is on the Home ([Mark]), and how large it is written there. */
class Seen(val under: ClosedFloatingPointRange<Float>, val soft: ClosedFloatingPointRange<Float> = under, val body: Float = 0f)

/**
 * What the parts of a widget are to who says whether it is read. One that lies on another ([beds]) asks nothing of the
 * wallpaper, which isn't what is behind it: it was given its colour for the one it lies on, and stays in it, and so does
 * that one, which has to be seen as it is. So does all that the user coloured in a widget that is to have no ground
 * whatever the wallpaper: there only what is in the colour of the text has the one that is read.
 *
 * @param written how far a text goes along its box, from 0 to 1, or null when it says nothing
 * @param named the colours of the theme on screen
 * @param seen asked of what lies on the wallpaper, and of nothing else
 */
fun WidgetSpec.marks(written: (Int) -> Float?, named: (String) -> Int, seen: (Int) -> Seen): List<Mark> {
    val beds = parts.beds(written)
    val said = parts.mapIndexed { at, part -> part.kind != PartKind.Text || written(at) != null }
    return parts.mapIndexed { at, part ->
        val kind = if (said[at]) part.kind.mark else Mark.Kind.Aside
        when {
            kind == Mark.Kind.Aside || kind == Mark.Kind.Unknown -> Mark(kind, 0f..0f)
            beds[at] != null -> Mark(Mark.Kind.Aside, 0f..0f, named(part.colour), stays = true)
            else -> {
                val carries = beds.indices.any { said[it] && beds[it] == at }
                val stays = carries || base.ground == Ground.None && part.colour != "ink"
                val here = seen(at)
                Mark(
                    kind,
                    here.under,
                    if (part.colour == "ink" && !stays) null else named(part.colour),
                    part.colour == "accent",
                    part.alpha,
                    here.body,
                    part.weight,
                    here.soft,
                    stays,
                )
            }
        }
    }
}

/** Where a widget is on the Home: its page, its first cell, and how many it takes across and down. */
data class Spot(val page: Int, val col: Int, val row: Int, val w: Int, val h: Int) {
    /** Whether the two are a pair to the eye: as high as each other, on the same rows, one beginning where the other ends. */
    fun beside(other: Spot): Boolean =
        page == other.page && row == other.row && h == other.h && (col + w == other.col || other.col + other.w == col)
}

/**
 * What [stands] is told of a widget on the Home.
 *
 * @param panel what the user chose for the pane under it
 * @param marks what it draws, one for each of its parts
 * @param tint how bright the pane under it is, that of its file or the one of the theme that comes when it has none,
 * @param cover and how much it covers
 * @param smaller how much smaller its parts are laid out on a pane that comes under it, which they stay away from the edge of
 */
class Asked(
    val id: String,
    val base: Base,
    val spot: Spot,
    val panel: Panel,
    val marks: List<Mark>,
    val tint: Float,
    val cover: Float,
    val smaller: Float = 1f,
) {
    /** Whether it is the Home that says if there is glass under it: it is drawn for that, and nobody chose from its menu. */
    val left: Boolean get() = base.ground == Ground.Auto && panel == Panel.Auto

    /** Whether its file gives it a ground: glass, or a colour. */
    val grounded: Boolean get() = base.ground == Ground.Glass || base.ground == Ground.Colour

    /** Whether that ground is of a colour chosen for it, and not of the theme: what is written on it was chosen with that. */
    val coloured: Boolean get() = base.ground == Ground.Colour || base.ground == Ground.Glass && base.colour != null

    /** Whether its ground is the glass of the theme and no more: its file says neither of what colour it is, nor how clear. */
    val plain: Boolean get() = base.ground == Ground.Glass && base.colour == null && base.clear == null
}

/** From this many times on one pane is seen much more than another ([Mark.shift]). */
private const val MUCH = 1.5f

/**
 * How each widget of a Home stands, by its id. One with glass only where it is needed has it where [bare] says it isn't
 * read without; any but one on a colour has it, or doesn't, where the user chose so. With nothing under it the text is
 * in the colour that is read there, of the two that the [names] of the apps can have, and so is a part whose own colour
 * isn't. What is written in the accent stays in the accent if all of it is read as such, on all the Home: one that
 * isn't, and it is all in the colour of the text, which on a pane is [text]. Not on a ground of another colour than the
 * theme's ([Asked.coloured]): there the accent is as the user put it, whatever it is elsewhere, and says nothing of the rest.
 *
 * Widgets as high as each other, side by side on the same rows ([Spot.beside]), are not told apart by a pane that only
 * one of them needs: if one does, all of them have it, and it covers as much under each. One that the user has chosen
 * for goes its own way, and asks nothing of those beside it.
 *
 * The pane that comes is the glass of the theme. But on a wallpaper that isn't the one [drawn] for that theme, a dark
 * photo under a light theme or the reverse, what lies on it is written in the other colour, and there the pane is of the
 * colour of the text ([inked]) with that same writing on it: a white sheet under one of three white widgets would be the
 * brightest thing on that Home. The same for all of a row. What is read in neither colour may be nearer to one by a hair:
 * it is turned from that of the names only if the pane that goes with theirs would be seen much more ([MUCH]). Else on a
 * Home written in white a photo in half light brings white sheets under a light theme, and white veils under a dark one.
 *
 * @param veils how much covers all that is glass on this Home, if it is turned ([io.github.sirionero.myglass.glass.veilOver]):
 *   the pane that comes under a widget is that veil, whatever is nearer there, and covers more only where it has to: beside
 *   a dock and folders that are all that veil, one of the glass of the theme would be the only sheet. And so is a glass that
 *   its file gives it, if it is only that ([Asked.plain]). The glass of the theme is left where something isn't read on a veil
 */
fun stands(widgets: List<Asked>, names: Int, text: Int, drawn: Boolean = true, veils: Float? = null): Map<String, Stand> {
    /** How it is written is said for one with nothing under it, or on a pane that is inked. */
    class One(val asked: Asked, val how: Bare, val lost: Boolean, val pane: Boolean, val tint: Float, val cover: Float, val inked: Boolean)
    val read = widgets.associateWith { bare(it.marks, names) }

    /** This one, those beside it, those beside them and so on, as long as it is the Home that says. */
    fun together(first: Asked): List<Asked> {
        val row = mutableListOf(first)
        var at = 0
        while (at < row.size) {
            val one = row[at++]
            for (other in widgets) if (other.left && other !in row && other.spot.beside(one.spot)) row += other
        }
        return row
    }

    /** What is written on the pane that comes under all of these, and how much it covers, when it is of the colour of the text: or null, when it is the glass of the theme. */
    fun veil(those: List<Asked>): Pair<Int, Float>? {
        if (drawn) return null
        val ink = if (isLight(text)) ON_LIGHT else ON_DARK
        val tint = brightness(text)
        val cover = those.maxOf { (if (veils == null) inked(it.marks, ink, tint, it.smaller) else inked(it.marks, ink, tint, it.smaller, veils)) ?: return null }
        if (veils != null) return ink to cover
        val nearer = isLight(inkOver(those.map { it.marks }, names)) == isLight(ink)
        val named = isLight(names) == isLight(ink)
        if (nearer == named || those.all { read.getValue(it).reads }) return if (nearer) ink to cover else null
        val glass = those.maxOf { it.cover }
        val ofGlass = those.sumOf { one -> one.marks.sumOf { it.shift(one.tint, glass).toDouble() } }
        val ofVeil = those.sumOf { one -> one.marks.sumOf { it.shift(tint, cover).toDouble() } }
        val veiled = if (named) ofVeil <= ofGlass * MUCH else ofGlass > ofVeil * MUCH
        return if (veiled) ink to cover else null
    }
    val all = widgets.map { asked ->
        val row = if (asked.base.ground == Ground.Auto) together(asked) else listOf(asked)
        val lost = when (asked.base.ground) {
            Ground.Glass, Ground.Colour -> true
            Ground.None -> false
            Ground.Auto -> row.any { !read.getValue(it).reads }
        }
        val pane = asked.base.ground == Ground.Colour || asked.panel.shows(lost)
        val those = if (lost) row else listOf(asked)
        val veil = if (pane && (!asked.grounded || veils != null && asked.plain)) veil(those) else null
        if (veil == null) {
            One(asked, read.getValue(asked), lost, pane, asked.tint, those.maxOf { it.cover }, inked = false)
        } else {
            val (ink, cover) = veil
            val tint = brightness(text)
            One(asked, written(asked.marks.map { it.on(tint, cover, asked.smaller) }, ink), lost, pane, tint, cover, inked = true)
        }
    }
    fun One.apart() = pane && asked.coloured
    val accent = all.all { it.apart() || accentReads(it.asked.marks, it.tint, if (it.pane) it.cover else null) }
    return all.associate { one ->
        val colours = one.asked.marks.mapIndexed { at, mark ->
            when {
                // Said, and not left to its file: with no pane under it, there the colour of the text is that of the names.
                mark.stays -> mark.colour
                mark.kind == Mark.Kind.Aside || mark.kind == Mark.Kind.Unknown -> null
                one.pane && !one.inked -> if (mark.accented && !accent && !one.apart()) text else null
                mark.colour == null || mark.accented && !accent || !one.how.kept[at] -> one.how.ink
                else -> null
            }
        }
        val came = one.pane && (!one.asked.grounded || one.inked)
        one.asked.id to Stand(came, if (came) one.cover else null, !one.pane && one.asked.grounded, colours, one.lost, one.inked)
    }
}
