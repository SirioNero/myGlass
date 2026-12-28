package io.github.sirionero.myglass.widget

import io.github.sirionero.myglass.glass.Bare
import io.github.sirionero.myglass.glass.Mark
import io.github.sirionero.myglass.glass.Veil
import io.github.sirionero.myglass.glass.accentReads
import io.github.sirionero.myglass.glass.bare
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.glass.inked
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

/** The curve of every pane, which a widget has when its file says none. */
private val EVERY = Base().radius

/**
 * How round the corners of a widget are where it is so [wide], in dp: as its file says; but one that leaves them as round as
 * every other pane has no more than a quarter of its width. In a cell of the usual grid of 4 columns that is about 20: as round
 * as the torch beside it, which says 20 in its file, and as one of another app (`guestRound`), and not a barrel; two cells wide
 * or more, as every pane. With 5 or 6 columns it is less, with 3 it is more. The cover of what plays goes in a corner only where
 * its part is 120 dp wide or more, and there the pane is as round as every pane, so the cover stays parallel to it. One with a
 * curve chosen in the editor, 60 too, keeps it. Whatever follows the edge of a widget reads it here, with the cells it has:
 * never at a frame.
 */
fun Base.roundIn(wide: Float): Float = if (radius == EVERY) min(radius, wide / 4) else radius

/**
 * How a widget of myGlass stands where it is on the Home: what it has under it, and the colours it is drawn in. With
 * nothing said, it is as its file wants it.
 *
 * @param came whether a pane is under it that its file doesn't give it: that of the theme, or the veil of the Home
 * @param cover how much that pane covers, or null for as much as the glass of the theme
 * @param bare whether the ground of its file is not there: the user took its glass away
 * @param colours for each part the colour it takes in place of the one its file names, or null; and after those, what more there
 *   is of the parts that show what plays ([label])
 * @param lost whether the Home, left to itself, has a pane under it: what a choice in its menu is told against
 * @param inked whether the pane that came is the veil of the Home, and not of the glass of the theme: what is on it is in
 *   the ink of the Home, as what is written on the wallpaper
 * @param accented whether what is written in the accent is in it on this Home: the same for all of its widgets ([stands])
 */
data class Stand(
    val came: Boolean = false,
    val cover: Float? = null,
    val bare: Boolean = false,
    val colours: List<Int?> = emptyList(),
    val lost: Boolean = false,
    val inked: Boolean = false,
    val accented: Boolean = true,
) {
    /** Whether there is a pane under a widget with this ground, its own or the one that came. */
    fun paned(base: Base): Boolean = came || !bare && (base.ground == Ground.Glass || base.ground == Ground.Colour)

    /** Whether that pane is of the glass of the theme: not of a colour that its file chose, nor the veil of the Home. */
    fun themed(base: Base): Boolean = paned(base) && !inked && (came || base.ground == Ground.Glass && base.colour == null)

    /** Whether the icons in it go with the Home, as those beside it: right on the wallpaper, or on its veil. */
    fun ofHome(base: Base): Boolean = inked || !paned(base)

    /**
     * The same with another theme or another wallpaper, until it is said how it stands there: what it has under it is
     * still there, or its parts would move twice, but of the glass of now; and no colour is left of those before.
     *
     * @param veil what all that is glass is made of on the Home of now, if that isn't the glass of the theme: then a pane that
     *   came is of it already, or it would be a sheet for a moment. One that was a veil covers as much as it did, for in the
     *   evening only the theme is another, and the photo under it is the same
     * @param plain whether it has a glass that is only that of the theme ([Base.plain]), which is that veil too
     */
    fun meanwhile(veil: Veil?, plain: Boolean): Stand {
        val inks = veil != null && (came || plain && !bare)
        return copy(came = came || inks, cover = if (inks && inked) max(cover ?: 0f, veil.cover) else null, colours = emptyList(), inked = inks)
    }

    companion object {
        /** Before anything is known of the wallpaper under it: what its file and the user's choice say, and no pane that is only needed. */
        fun before(base: Base, panel: Panel): Stand = when (base.ground) {
            Ground.Glass -> Stand(bare = panel == Panel.Off, lost = true)
            Ground.Colour -> Stand(lost = true)
            Ground.None, Ground.Auto -> Stand(came = panel == Panel.On)
        }
    }
}

/** Whether the ground that its file gives a widget is the glass of the theme and no more: it says neither of what colour it is, nor how clear. */
val Base.plain: Boolean get() = ground == Ground.Glass && colour == null && clear == null

/**
 * How the widgets of a Home stand, each by the id of its tile, and on what that was [said]: the theme and the wallpaper of then.
 *
 * @param plain those with a glass of their own that is only that of the theme ([Base.plain])
 */
data class Standing(val all: Map<String, Stand> = emptyMap(), private val said: Any? = null, private val plain: Set<String> = emptySet()) {
    /** Whether what is written in the accent is in it on this Home: a page that shows a widget as it will be there asks it. */
    val accented: Boolean get() = all.values.all { it.accented }

    /**
     * The same on those that there are [now], with that [veil] for a Home whose glass isn't that of the theme. The Home shows
     * them in the very frame they come in, before anyone has looked at a widget there.
     */
    fun on(now: Any?, veil: Veil?): Map<String, Stand> = if (now == said) all else all.mapValues { (id, stand) -> stand.meanwhile(veil, id in plain) }
}

/** What each kind of part is to whoever says whether a widget is read. A kind that isn't here is one nobody can tell. */
private val MARKS = mapOf(
    PartKind.Text to Mark.Kind.Writing,
    // The days of a month are small numbers.
    PartKind.Month to Mark.Kind.Writing,
    // Its words. The name of the app and the keys lie elsewhere, and are told by themselves.
    PartKind.Playing to Mark.Kind.Writing,
    // Its words, all in the colour of the text. Today in the colour of the part lies elsewhere, and is told by itself.
    PartKind.Agenda to Mark.Kind.Writing,
    // The number, the month and the days, in the colour of the text. Its name in the colour of the part is told by itself.
    PartKind.Date to Mark.Kind.Writing,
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

/** The same for a part that shows what plays, behind the words that it may have, behind the name of the app and behind its keys: null for what it has no room for. */
class Pieces(val words: Seen? = null, val label: Seen? = null, val keys: Seen? = null)

/**
 * The same for a part that shows the events: behind its words, and behind today where it is in the colour of the part. And the
 * colour of the wallpaper behind the lines of the calendars, as it is seen right there ([behind]) and as a pane shows it ([soft]):
 * those lines take a colour that stands out from what they lie on.
 */
class Dated(val words: Seen? = null, val label: Seen? = null, val behind: Int? = null, val soft: Int? = null)

/** The same for a part that shows today, or its month: behind what is in the colour of the text, and behind its name in the colour of the part. */
class Leaf(val words: Seen? = null, val label: Seen? = null)

/**
 * What the parts of a widget are to who says whether it is read. One that lies on another ([beds]) asks nothing of the
 * wallpaper, which isn't what is behind it: it was given its colour for the one it lies on, and stays in it, and so does
 * that one, which has to be seen as it is. So does all that the user coloured in a widget that is to have no ground
 * whatever the wallpaper: there only what is in the colour of the text has the one that is read.
 *
 * There is one mark for each part, and after them [MORE_MARKS] for each that shows what plays: its words are in the colour of the
 * text, and it is the name of the app that is in the one of the part. Then [AGENDA_MARKS] for each that shows the events: today in
 * the colour of the part, and what the lines of the calendars lie on, which is there for who draws them and asks nothing. Then
 * [DAY_MARKS] for each that shows today, or its month: its name, in the colour of the part.
 *
 * @param written how far a text goes along its box, from 0 to 1, or null when it says nothing
 * @param named the colours of the theme on screen
 * @param playing asked of the parts that show what plays
 * @param agenda asked of the parts that show the events
 * @param day asked of the parts that show today, or its month
 * @param seen asked of what else lies on the wallpaper, and of nothing else
 */
fun WidgetSpec.marks(
    written: (Int) -> Float?,
    named: (String) -> Int,
    playing: (Int) -> Pieces = { Pieces() },
    agenda: (Int) -> Dated = { Dated() },
    day: (Int) -> Leaf = { Leaf() },
    seen: (Int) -> Seen,
): List<Mark> {
    val beds = parts.beds(written)
    val said = parts.mapIndexed { at, part -> part.kind != PartKind.Text || written(at) != null }
    fun piece(at: Int, kind: Mark.Kind, colour: String, weight: Int, here: Seen?) = when {
        beds[at] != null -> Mark(Mark.Kind.Aside, 0f..0f, named(colour), stays = true)
        here == null -> Mark(Mark.Kind.Aside, 0f..0f)
        else -> Mark(
            kind,
            here.under,
            if (colour == "ink") null else named(colour),
            colour == "accent",
            parts[at].alpha,
            here.body,
            weight,
            here.soft,
            base.ground == Ground.None && colour != "ink",
        )
    }
    val pieces = playing().associateWith(playing)
    val dated = agenda().associateWith(agenda)
    val leaves = days().associateWith(day)
    return parts.mapIndexed { at, part ->
        val kind = if (said[at]) part.kind.mark else Mark.Kind.Aside
        when {
            part.kind == PartKind.Playing -> piece(at, kind, "ink", 500, pieces.getValue(at).words)
            part.kind == PartKind.Agenda -> piece(at, kind, "ink", 500, dated.getValue(at).words)
            part.kind == PartKind.Date -> piece(at, kind, "ink", 500, leaves.getValue(at).words)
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
    } + pieces.flatMap { (at, here) ->
        listOf(piece(at, Mark.Kind.Writing, parts[at].colour, 600, here.label), piece(at, Mark.Kind.Sign, "ink", 400, here.keys))
    } + dated.flatMap { (at, here) ->
        fun behind(colour: Int?) = Mark(Mark.Kind.Aside, 0f..0f, colour, stays = colour != null)
        listOf(piece(at, Mark.Kind.Writing, parts[at].colour, 600, here.label), behind(here.behind), behind(here.soft))
    } + leaves.map { (at, here) -> piece(at, Mark.Kind.Writing, parts[at].colour, 600, here.label) }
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
 * @param marks what it draws ([WidgetSpec.marks])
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
}

/**
 * How each widget of a Home stands, by its id. One with glass only where it is needed has it where it isn't read without;
 * any but one on a colour has it, or doesn't, where the user chose so. With nothing under it the text is in the colour that
 * is read there, of the two that the [names] of the apps can have, and so is a part whose own colour isn't ([bare]). What is
 * written in the accent stays in the accent if all of it is read as such, on all the Home: one that isn't, and it is all in
 * the colour of the text, which on a pane is [text]. Not on a ground of another colour than the theme's ([Asked.coloured]):
 * there the accent is as the user put it, whatever it is elsewhere, and says nothing of the rest.
 *
 * On the wallpaper that the theme was [drawn] for one may do without in either of the two colours. A photo is light here and dark
 * there, and a clock in white over a widget in black is two Homes in one: over it a widget does without only in the colour of
 * the names of the apps.
 *
 * Widgets as high as each other, side by side on the same rows ([Spot.beside]), are not told apart by a pane that only
 * one of them needs: if one does, all of them have it, and it covers as much under each. One that the user has chosen
 * for goes its own way, and asks nothing of those beside it.
 *
 * @param veils what all that is glass on this Home is made of, if that isn't the glass of the theme
 *   ([io.github.sirionero.myglass.glass.veilOver]): the pane that comes under a widget is that veil, and covers more only where
 *   it has to: beside a dock and folders that are all that veil, one of the glass of the theme would be the only sheet. And
 *   so is a glass that its file gives it, if it is only that ([Base.plain]). The glass of the theme is left where something
 *   isn't read on a veil
 * @param accent the one that the Home has of its own, if it has one: taken from its photo ([io.github.sirionero.myglass.ui.Theme.litBy]),
 *   or the one that the theme has for a turned Home ([io.github.sirionero.myglass.theme.GlassTheme.turnedAccent]): what is in the
 *   accent is in this, right on the wallpaper and on the veil, and on a Home with no veil on the glass of the theme too
 * @param accents false for a widget that isn't on the Home, but on a page that shows it as it will be there, when what is written
 *   in the accent there is all in the colour of the text ([Standing.accented]): alone, it would be read where it is on that page
 */
fun stands(
    widgets: List<Asked>,
    names: Int,
    text: Int,
    drawn: Boolean = true,
    veils: Veil? = null,
    accent: Int? = null,
    accents: Boolean = true,
): Map<String, Stand> {
    /** How it is written is said for one with nothing under it, or on the veil. */
    class One(val asked: Asked, val marks: List<Mark>, val how: Bare, val lost: Boolean, val pane: Boolean, val tint: Float, val cover: Float, val inked: Boolean)
    val home = widgets.associateWith { asked -> if (accent == null) asked.marks else asked.marks.map { it.turned(accent) } }
    val read = widgets.associateWith { bare(home.getValue(it), names) }

    /** Whether it is read with nothing under it, in a colour that it may have there. */
    fun Asked.reads(): Boolean = (if (drawn) read.getValue(this) else written(home.getValue(this), names)).reads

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

    /** How bright the veil is that comes under all of these, and how much it covers: or null, when it is the glass of the theme. */
    fun veil(those: List<Asked>): Pair<Float, Float>? {
        val tint = brightness((veils ?: return null).tint)
        return tint to those.maxOf { inked(home.getValue(it), names, tint, it.smaller, veils.cover) ?: return null }
    }

    /**
     * Whether a pane of the glass of the theme has the accent of the Home on it too: on a Home with no veil that glass is the one of
     * the Home, which the accent of its photo was told for. On a veil that accent was told for the veil, and the glass of the theme
     * left there keeps its own.
     */
    val lit = veils == null && accent != null
    val all = widgets.map { asked ->
        val row = if (asked.base.ground == Ground.Auto) together(asked) else listOf(asked)
        val lost = when (asked.base.ground) {
            Ground.Glass, Ground.Colour -> true
            Ground.None -> false
            Ground.Auto -> row.any { !it.reads() }
        }
        val pane = asked.base.ground == Ground.Colour || asked.panel.shows(lost)
        val those = if (lost) row else listOf(asked)
        val veil = if (pane && (!asked.grounded || asked.base.plain)) veil(those) else null
        if (veil == null) {
            val ofHome = !pane || lit && !asked.coloured
            One(asked, if (ofHome) home.getValue(asked) else asked.marks, read.getValue(asked), lost, pane, asked.tint, those.maxOf { it.cover }, inked = false)
        } else {
            val (tint, cover) = veil
            val marks = home.getValue(asked)
            One(asked, marks, written(marks.map { it.on(tint, cover, asked.smaller) }, names), lost, pane, tint, cover, inked = true)
        }
    }
    fun One.apart() = pane && asked.coloured
    val accented = accents && all.all { it.apart() || accentReads(it.marks, it.tint, if (it.pane) it.cover else null) }
    return all.associate { one ->
        val colours = one.marks.mapIndexed { at, mark ->
            when {
                // Said, and not left to its file: with no pane under it, there the colour of the text is that of the names.
                mark.stays -> mark.colour
                mark.kind == Mark.Kind.Aside || mark.kind == Mark.Kind.Unknown -> null
                one.pane && !one.inked -> when {
                    mark.accented && !accented && !one.apart() -> text
                    // The rest as its file says, and on that glass what is in the accent in the one of the Home.
                    lit && !one.apart() -> accent.takeIf { mark.accent }
                    else -> null
                }
                mark.colour == null || mark.accented && !accented || !one.how.kept[at] -> one.how.ink
                else -> accent.takeIf { mark.accent }
            }
        }
        val came = one.pane && (!one.asked.grounded || one.inked)
        one.asked.id to Stand(came, if (came) one.cover else null, !one.pane && one.asked.grounded, colours, one.lost, one.inked, accented)
    }
}
