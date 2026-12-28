package io.github.sirionero.myglass.guest

import io.github.sirionero.myglass.glass.contrast
import io.github.sirionero.myglass.theme.luminance
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * A widget of another app on the Home. [id] is the one Android gave it, and 0 when it has none: then the tile only
 * keeps its place, and asks to be put back. [provider] is written as the apps are: "package/class#profile". [panel]
 * is whether it has a pane of glass behind it.
 */
@Serializable
data class Guest(val id: Int = 0, val provider: String, val panel: Panel = Panel.Auto) {
    val bound: Boolean get() = id != 0
    val component: String get() = provider.substringBeforeLast('#')
    val pkg: String get() = component.substringBefore('/')
    val profile: String get() = provider.substringAfterLast('#', "")
}

fun providerKey(component: String, profile: Long): String = "$component#$profile"

/**
 * Whether a widget of another app has a pane of glass behind it on the Home: what the user chose for it, or left to the
 * Home, which gives one to a widget that would be lost on the wallpaper under it.
 */
@Serializable
enum class Panel {
    @SerialName("auto") Auto,
    @SerialName("on") On,
    @SerialName("off") Off;

    /** Whether there is a pane behind a widget that would be [lost] without one. */
    fun shows(lost: Boolean): Boolean = this == On || this == Auto && lost

    /**
     * The choice of who adds the pane, or takes it away. When that is what the Home does by itself it is left to the
     * Home again: the menu has two answers and not three, and a choice made on one theme is not in the way on another.
     */
    fun turned(lost: Boolean): Panel {
        val pane = !shows(lost)
        return if (pane == lost) Auto else if (pane) On else Off
    }

    /**
     * Whether the menu speaks of the pane at all: wherever there is one, or the user has said that there be none, and where
     * the widget would be lost, or leaves so much of its tile free that a pane is seen as what it lies on. Around a widget
     * that has a ground of its own it would only be a frame. Of one that can't be looked at, with no [tone], nobody knows.
     */
    fun offered(lost: Boolean, tone: Tone?): Boolean = this != Auto || lost || tone == null || tone.bare
}

/**
 * Whether a widget on the Home has lost its id. Android [has] the id for this provider, or for none: but it says
 * nothing also when it [mayStillSay], with the profile of the widget still closed or the phone in safe mode, and then
 * the widget is only not shown for now.
 */
fun Guest.lost(has: String?, mayStillSay: () -> Boolean): Boolean = if (has == null) !mayStillSay() else has != provider

data class Cells(val w: Int, val h: Int)

/**
 * How small a widget says that it can be made, in dp, by the [pixels] that Android has for it on a screen of this [density]: 0 there was
 * said, and means as small as anyone likes, which is 1 here. For one that says nothing Android puts the size above itself.
 */
internal fun leastSaid(pixels: Int, density: Float): Float = (pixels / density).coerceAtLeast(1f)

/**
 * What a widget says about its size, in dp, and 0 where it says nothing. [cellsW] and [cellsH] are the cells it would
 * like on a Home with a grid, [resize] the sides it lets the user change: 1 for the width, 2 for the height.
 */
data class Wants(
    val minW: Float,
    val minH: Float,
    val cellsW: Int = 0,
    val cellsH: Int = 0,
    val resize: Int = 0,
    val minResizeW: Float = 0f,
    val minResizeH: Float = 0f,
    val maxResizeW: Float = 0f,
    val maxResizeH: Float = 0f,
) {
    /** The size it gets when it is added. */
    fun first(grid: CellGrid): Cells {
        val w = grid.across(minW)
        val h = grid.down(minH)
        // Only together, as Android means them, and only if they fit the limits it gives for resizing.
        val wished = cellsW in least(w, grid.across(minResizeW), minResizeW)..most(w, grid.across(maxResizeW), maxResizeW, grid.cols) &&
            cellsH in least(h, grid.down(minResizeH), minResizeH)..most(h, grid.down(maxResizeH), maxResizeH, grid.rows)
        return if (wished) Cells(cellsW, cellsH) else Cells(w, h)
    }

    /** The widths the user can give it, now that it is [now] wide: never without that one. */
    fun widths(now: Int, grid: CellGrid): IntRange {
        if (resize and 1 == 0) return now..now
        val first = first(grid).w
        return minOf(now, least(first, grid.across(minResizeW), minResizeW))..maxOf(now, most(first, grid.across(maxResizeW), maxResizeW, grid.cols))
    }

    fun heights(now: Int, grid: CellGrid): IntRange {
        if (resize and 2 == 0) return now..now
        val first = first(grid).h
        return minOf(now, least(first, grid.down(minResizeH), minResizeH))..maxOf(now, most(first, grid.down(maxResizeH), maxResizeH, grid.rows))
    }

    // A limit above the size it starts with, or below it, is not a limit: so Android describes them.
    private fun least(first: Int, limit: Int, said: Float) = if (said > 0f) minOf(first, limit) else first
    private fun most(first: Int, limit: Int, said: Float, all: Int) = if (said > 0f) maxOf(first, limit) else all
}

/** The cells of this screen, in dp. A tile leaves [room] dp around what it shows. */
class CellGrid(val cellW: Float, val cellH: Float, val room: Float, val cols: Int, val rows: Int) {
    /** The cells that something at least [dp] wide takes. */
    fun across(dp: Float) = cells(dp, cellW, cols)
    fun down(dp: Float) = cells(dp, cellH, rows)

    /** The room that a widget of this many cells has, in dp. */
    fun width(cells: Int) = (cellW * cells - 2 * room).coerceAtLeast(1f)
    fun height(cells: Int) = (cellH * cells - 2 * room).coerceAtLeast(1f)

    private fun cells(dp: Float, cell: Float, all: Int): Int =
        if (cell <= 0f || dp.isNaN()) 1 else ceil((dp + 2 * room) / cell).toInt().coerceIn(1, all)
}

/**
 * How round the corners of a widget of another app are, in dp, where it has this much room: as those of any other pane, but
 * no more than a quarter of its shorter side. So in a cell of the usual grid of 4 columns it is about 20, as the torch of
 * myGlass beside it has in its file, and not a barrel; in a smaller cell it is less. Whatever follows its edge reads it here:
 * its pane, what it shows, its thread, arc and frame.
 */
fun guestRound(w: Float, h: Float): Float = minOf(ROUND, minOf(w, h) / 4)

/** As round as Pane.Card is. */
private const val ROUND = 30f

/**
 * What a picture is like, for where it can be shown: how much of it is there, from 0 for nothing to 1 for all of it,
 * how light that is, from 0 for black to 1 for white, and how light its [lines] are. Beside an icon a text is the least
 * of what is there, but it is what has to be read, and it is nearly all outline: the lines are told by the outlines.
 *
 * @param edges how much of what is there its outlines from side to side are. Writing has many; the end of a ground has two in
 *   each row, and the shadow under it none
 * @param bands the same of what a widget has on nothing, for each strip of it from the top ([BAND])
 * @param full in how many of the rows of points where a widget draws something that goes from side to side
 */
class Tone(
    val cover: Float,
    val light: Float,
    val lines: Float,
    private val edges: Float = 0f,
    private val bands: List<Tone> = emptyList(),
    private val full: Float = 0f,
) {
    /** Lines of a colour in between are neither: those are seen on a light ground and on a dark one. */
    internal val white: Boolean get() = lines > 0.6f
    internal val black: Boolean get() = lines < 0.47f

    /** Whether a widget lies on what is behind it, which is seen between what it draws, whatever that is. One with more of its own has a ground. */
    val bare: Boolean get() = cover < STILL_BARE

    /**
     * Whether the picture would be lost on a panel of the theme: most of it is air, and what is there is light as the
     * panels of a light theme are, or dark as those of a dark one. The widgets made to lie on a wallpaper are drawn
     * so, in white. So is the header of many a list, over rows that have a ground: a band made of lines is enough.
     */
    fun lostOn(darkPanels: Boolean): Boolean = bareOn(darkPanels) || bands.any { it.edges > LINES && it.bareOn(darkPanels) }

    private fun bareOn(darkPanels: Boolean): Boolean = cover > NOTHING && cover < 0.5f && if (darkPanels) light < 0.35f else light > 0.65f

    /**
     * Whether a widget would be lost on the wallpaper, where that is [ground] light: most of it is air, and its lines
     * are white on a light ground, or black on a dark one. One that [has] a pane for this keeps it for longer: there
     * it has a little less room, and what it draws takes more of it. Its pane must not come and go.
     */
    fun lostOver(ground: Float, has: Boolean): Boolean = lost(ground, has) != null

    /**
     * What of it would be lost there: all of it, or the first of its bands that would and is made of lines. So is the header
     * of a list in white on nothing, over rows that have a ground of their own: taken with those the widget is one that is
     * read anywhere.
     */
    internal fun lost(ground: Float, has: Boolean): Tone? =
        if (bareOver(ground, has) && against() == null) this else bands.firstOrNull { it.edges > (if (has) STILL_LINES else LINES) && it.bareOver(ground, has) }

    /**
     * The first of its bands that is made of lines of the other colour than most of its outlines are: over rows with a dark ground
     * those are the ends of the rows, and what is written on nothing is white. That is what has to be read.
     */
    internal fun against(): Tone? = bands.firstOrNull { it.cover > NOTHING && it.edges > LINES && if (black) it.white else white && it.black }

    private fun bareOver(ground: Float, has: Boolean): Boolean =
        cover > NOTHING && cover < (if (has) STILL_BARE else BARE) && (white && ground > LIGHT || black && ground < DARK)

    /**
     * Whether a widget is a card by itself: most of the rows where it draws something have a ground of its own from side to side.
     * It goes as far as the pane behind it does, and the two are one card, with what it writes on nothing on the glass: with the
     * pane showing all around it would be a panel in a panel. How much of its tile it leaves empty says nothing of that: the
     * list of an agenda is longer on some days. One that already lies so ([isOne]) goes on for longer: in another room it draws
     * something else, and must not go from one to the other and back.
     */
    fun card(isOne: Boolean): Boolean = full > if (isOne) STILL_CARD else CARD
}

/** With no more of it there than this there is nothing to see. */
private const val NOTHING = 0.004f

/** With less than this of it there a widget lies on what is behind it, with more it has a ground of its own. */
private const val BARE = 0.4f
private const val STILL_BARE = 0.65f

/** With more [Tone.edges] than this a band of a widget is made of lines; and with more than the second, where it has a pane for them. */
private const val LINES = 0.3f
private const val STILL_LINES = 0.2f

/** How high the bands of a widget are, in dp: as the header of a list. */
private const val BAND = 40f

/** With more than this of its rows full a widget is a card ([Tone.card]); and with more than the second, where it lies as one. */
private const val CARD = 0.5f
private const val STILL_CARD = 0.35f

/** A row is full, from side to side, with so many of its points at least so much there: its ends are round, or a little in. */
private const val SIDE_TO_SIDE = 0.9f
private const val THERE = 0.3f

/**
 * White lines are lost on a wallpaper lighter than [LIGHT], as the names of the apps would be, and black ones on one
 * darker than [DARK]: with no shadow of their own, as they mostly are, those are lost sooner.
 */
private const val LIGHT = 0.58f
private const val DARK = 0.42f

/**
 * How much of the wallpaper a pane hides behind a widget that would be lost on it, in hundredths: in black one number, in
 * white the least of these that white stands out from [READ] to 1 also where the wallpaper is white. The darker the pane
 * the less it takes, and what isn't needed is only a black tile on a light Home.
 */
private const val UNDER_BLACK = 75
private val UNDER_WHITE = 72..85
private const val READ = 6f

/** What a pane of glass is made of: the colour of the theme's writing or, not [inked], that of its glass. */
data class Backing(val inked: Boolean, val cover: Float)

/**
 * The pane to put behind a widget, where the wallpaper is [ground] light. Of the two colours that a theme has, here
 * [glass] and [ink] light, white lines get the darker, so a smoked glass in a light theme too, and black ones the
 * lighter. Where the widget would be lost the pane hides what is behind it more than the panes of the theme do;
 * anywhere else it is as [thin] as those.
 *
 * A widget with a ground of its own, with lines of another colour, or that could not be looked at ([tone] is null) is
 * seen as well as it was: behind it the pane is the theme's, as all the others.
 *
 * On a Home that is turned the others are one [veil] of the colour of the writing, which covers so much: so is this one, also
 * for such a widget, but where only the glass of the theme shows black lines, or white ones.
 *
 * Of a widget that is lost only in part, it is that part that says it: behind a header in white, over rows written in black on
 * white, a white pane would be one more thing it is lost on. So it is of one that isn't lost, behind which a pane is put by hand.
 */
fun backing(tone: Tone?, ground: Float, glass: Float, ink: Float, thin: Float, veil: Float? = null): Backing {
    val lost = tone?.lost(ground, has = true)
    val seen = lost ?: tone?.against() ?: tone
    if (seen == null || !seen.bare || !seen.white && !seen.black) return Backing(veil != null, veil ?: thin)
    val inked = if (seen.white) ink < glass else ink > glass
    val dark = minOf(ink, glass)
    val thick = if (seen.white) UNDER_WHITE.firstOrNull { contrast(1f, 1f - (1f - dark) * it / 100) >= READ } ?: UNDER_WHITE.last else UNDER_BLACK
    val least = if (inked && veil != null) veil else thin
    return Backing(inked, if (lost != null) maxOf(least, thick / 100f) else least)
}

/**
 * The tone of a picture, from its points, [across] in a row, as Android gives them: alpha, red, green, blue in one number.
 * Of a widget, with how [high] it is on the Home in dp, that of its bands too, and whether it is a card.
 */
fun toneOf(points: IntArray, across: Int = points.size, high: Float = 0f): Tone {
    var there = 0f
    var solid = 0f
    var light = 0f
    var outline = 0f
    var lines = 0f
    var sides = 0f
    // There is an outline where one point has more than the one beside it: it counts for as much as it has more, and
    // for as solid as it is. The soft edge of a shadow, a little at a time, counts for next to nothing.
    fun between(one: Int, other: Int): Float {
        val more = if (one ushr 24 > other ushr 24) one else other
        val weight = abs((one ushr 24) - (other ushr 24)) / 255f * (more ushr 24) / 255f
        outline += weight
        lines += weight * luminance(more)
        return weight
    }
    for ((at, point) in points.withIndex()) {
        val alpha = (point ushr 24) / 255f
        there += alpha
        // The thin shadow around a line counts little beside the line.
        solid += alpha * alpha
        light += alpha * alpha * luminance(point)
        if (at % across > 0) sides += between(point, points[at - 1])
        if (at >= across) between(point, points[at - across])
    }
    if (points.isEmpty()) return Tone(0f, 0f, 0f)
    val all = if (solid > 0f) light / solid else 0f
    val rows = if (high > 0f) List(points.size / across) { Row(points, it * across, across) } else emptyList()
    val bands = if (high > 0f) bandsOf(points, across, high, rows) else emptyList()
    val full = rows.count { it.full } / rows.count { it.cover > NOTHING }.coerceAtLeast(1).toFloat()
    return Tone(there / points.size, all, if (outline > 0f) lines / outline else all, if (solid > 0f) sides / solid else 0f, bands, full)
}

/** A row of the points of a widget, [across] of them [from] the first: how much of it is there, and whether that goes from side to side. */
private class Row(points: IntArray, from: Int, across: Int) {
    private val alphas = IntArray(across) { points[from + it] ushr 24 }
    val cover = alphas.sum() / (255f * across)
    val full = alphas.count { it >= THERE * 255 } >= SIDE_TO_SIDE * across

    /** Whether it is of a ground: a line of capitals takes as much of its row as one does, but it is full of outlines ([Tone.edges]). */
    val ground = cover >= BARE && (1 until across).sumOf { abs(alphas[it] - alphas[it - 1]) * maxOf(alphas[it], alphas[it - 1]) } <= LINES * alphas.sumOf { it * it }

    /** From where to where there is something in it, for one that is full. */
    val first get() = alphas.indexOfFirst { it >= THERE * 255 }
    val last get() = alphas.indexOfLast { it >= THERE * 255 }
}

/** A box in a picture, in its points: from [left] and [top] on, and up to [right] and [bottom]. */
data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * Where the ground of a widget is in a picture of it, [across] points wide: from the first of its rows that are full to the last,
 * with those right beside them that nearly are, as at the round corners of a card. Null where no row is full.
 */
fun groundIn(points: IntArray, across: Int): Bounds? {
    val rows = List(points.size / across) { Row(points, it * across, across) }
    val full = rows.filter { it.full }.ifEmpty { return null }
    var top = rows.indexOf(full.first())
    var bottom = rows.lastIndexOf(full.last()) + 1
    while (top > 0 && rows[top - 1].ground) top--
    while (bottom < rows.size && rows[bottom].ground) bottom++
    return Bounds(full.minOf { it.first }, top, full.maxOf { it.last } + 1, bottom)
}

/**
 * The bands of a widget this [high], each for what it has on the rows of points where there is no ground: the rows of a list
 * may begin a little under its header, and what is written on them is read anyway. Nor right beside one: a ground that begins
 * halfway through a row of points is half as solid there, and would count as something drawn that has no outlines.
 */
private fun bandsOf(points: IntArray, across: Int, high: Float, rows: List<Row>): List<Tone> {
    val band = (rows.size * BAND / high).roundToInt().coerceIn(1, rows.size)
    return rows.indices
        .filter { row -> (row - 1..row + 1).none { rows.getOrNull(it)?.ground == true } }
        .groupBy { it / band }.values
        .map { bare -> toneOf(IntArray(bare.size * across) { points[bare[it / across] * across + it % across] }, across) }
}

/**
 * When a widget is looked at for its tone, which takes a drawing of all of it: the first time at once, and then each
 * time after twice as long. A widget takes its look in the first seconds; a clock changes every minute, and looks the
 * same. One that nothing happened to for long may be at the start of a change, and is as when it was new.
 */
class Looks {
    private var last = 0L
    private var rest = 0L

    /** Something in the widget changed [now]: how long until the look at it. All times are in milliseconds. */
    fun wait(now: Long): Long {
        if (now - last > LONG_REST) rest = 0L
        return (last + rest - now).coerceAtLeast(0L)
    }

    fun looked(now: Long) {
        last = now
        rest = (rest * 2).coerceIn(REST, LONG_REST)
    }
}

/** How long after the first look at a widget the second may be, and at most after any other. */
private const val REST = 500L
private const val LONG_REST = 120_000L

/** The ids that Android keeps for us and nothing uses: they are given back. [waiting] are those being added now. */
fun leftover(kept: Collection<Int>, used: Collection<Int>, waiting: Collection<Int>): List<Int> =
    kept.filter { it != 0 && it !in used && it !in waiting }
