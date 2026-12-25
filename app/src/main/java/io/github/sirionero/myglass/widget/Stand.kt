package io.github.sirionero.myglass.widget

import io.github.sirionero.myglass.glass.Mark
import io.github.sirionero.myglass.glass.accentReads
import io.github.sirionero.myglass.glass.bare
import io.github.sirionero.myglass.guest.Panel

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
 * @param came whether the pane of the theme is under it, which its file doesn't give it
 * @param cover how much that pane covers, or null for as much as the glass of the theme
 * @param bare whether the ground of its file is not there: the user took its glass away
 * @param colours for each part the colour it takes in place of the one its file names, or null
 * @param lost whether the Home, left to itself, has a pane under it: what a choice in its menu is told against
 */
data class Stand(
    val came: Boolean = false,
    val cover: Float? = null,
    val bare: Boolean = false,
    val colours: List<Int?> = emptyList(),
    val lost: Boolean = false,
) {
    /** Whether there is a pane under a widget with this ground, its own or the one that came. */
    fun paned(base: Base): Boolean = came || !bare && (base.ground == Ground.Glass || base.ground == Ground.Colour)

    companion object {
        /** As the page of the widgets shows one: with glass only where it is needed, on that glass. */
        fun shown(base: Base): Stand = Stand(came = base.ground == Ground.Auto)

        /** Before anything is known of the wallpaper under it: what its file and the user's choice say, and no pane that is only needed. */
        fun before(base: Base, panel: Panel): Stand = when (base.ground) {
            Ground.Glass -> Stand(bare = panel == Panel.Off, lost = true)
            Ground.Colour -> Stand(lost = true)
            Ground.None, Ground.Auto -> Stand(came = panel == Panel.On)
        }
    }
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
 * @param had whether the Home, left to itself, had a pane under it until now
 * @param tint how bright the pane under it is, that of its file or the one of the theme that comes when it has none,
 * @param cover and how much it covers
 */
class Asked(
    val id: String,
    val base: Base,
    val spot: Spot,
    val panel: Panel,
    val marks: List<Mark>,
    val had: Boolean,
    val tint: Float,
    val cover: Float,
) {
    /** Whether it is the Home that says if there is glass under it: it is drawn for that, and nobody chose from its menu. */
    val left: Boolean get() = base.ground == Ground.Auto && panel == Panel.Auto
}

/**
 * How each widget of a Home stands, by its id. One with glass only where it is needed has it where [bare] says it isn't
 * read without; any but one on a colour has it, or doesn't, where the user chose so. With nothing under it the text is
 * in the colour that is read there, of the two that the [names] of the apps can have, and so is a part whose own colour
 * isn't. What is written in the accent stays in the accent if all of it is read as such, on all the Home: one that
 * isn't, and it is all in the colour of the text, which on a pane is [text].
 *
 * Widgets as high as each other, side by side on the same rows ([Spot.beside]), are not told apart by a pane that only
 * one of them needs: if one does, all of them have it, and it covers as much under each. One that the user has chosen
 * for goes its own way, and asks nothing of those beside it.
 */
fun stands(widgets: List<Asked>, names: Int, text: Int): Map<String, Stand> {
    class One(val asked: Asked, val ink: Int, val kept: List<Boolean>, val lost: Boolean, val pane: Boolean, val cover: Float)
    val read = widgets.associateWith { bare(it.marks, names, it.had) }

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
    val all = widgets.map { asked ->
        val seen = read.getValue(asked)
        val row = if (asked.base.ground == Ground.Auto) together(asked) else listOf(asked)
        val lost = when (asked.base.ground) {
            Ground.Glass, Ground.Colour -> true
            Ground.None -> false
            Ground.Auto -> row.any { !read.getValue(it).reads }
        }
        val cover = if (lost) row.maxOf { it.cover } else asked.cover
        One(asked, seen.ink, seen.kept, lost, asked.base.ground == Ground.Colour || asked.panel.shows(lost), cover)
    }
    val accent = all.all { accentReads(it.asked.marks, it.asked.tint, if (it.pane) it.cover else null) }
    return all.associate { one ->
        val own = one.asked.base.ground == Ground.Glass || one.asked.base.ground == Ground.Colour
        val colours = one.asked.marks.mapIndexed { at, mark ->
            when {
                mark.kind == Mark.Kind.Aside || mark.kind == Mark.Kind.Unknown -> null
                one.pane -> if (mark.accented && !accent) text else null
                mark.colour == null || mark.accented && !accent || !one.kept[at] -> one.ink
                else -> null
            }
        }
        val came = one.pane && !own
        one.asked.id to Stand(came, if (came) one.cover else null, !one.pane && own, colours, one.lost)
    }
}
