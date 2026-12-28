package io.github.sirionero.myglass.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntRect
import io.github.sirionero.myglass.home.CELL_ROOM
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.PAGE_SIDE
import io.github.sirionero.myglass.home.Shape
import io.github.sirionero.myglass.home.Tile
import io.github.sirionero.myglass.home.fit
import io.github.sirionero.myglass.widget.Measure
import io.github.sirionero.myglass.widget.Part
import io.github.sirionero.myglass.widget.PartKind
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.atFirst
import io.github.sirionero.myglass.widget.dayLabel
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The card of a theme is drawn so many dp wide and high, of its own: how many pixels wide it is, the row of them says ([ThemeRow]). */
const val CARD_WIDE = 112f
const val CARD_HIGH = 214f

/**
 * The Home that myGlass begins with, as small as the card of a theme, which is a drawing of it. The card has the middle of
 * it: a phone is higher than a card is. What is drawn there is nearer together than on the Home, or there would be no room
 * for all of it. But how its widgets stand is asked where they are on the Home, on what is behind them there: so the answer
 * is the one that the Home gives.
 *
 * @param stock the ready-made widgets: the Home begins with some of them ([atFirst])
 * @param width how wide the screen is, in dp, and
 * @param height how high,
 * @param statusBar with this much of Android's at the top
 * @param navigation and this at the bottom
 * @param card how wide a card is, in pixels
 */
class FirstHome(stock: List<WidgetSpec>, width: Float, height: Float, statusBar: Float, navigation: Float, card: Int) {
    /** How high the card is, in pixels. */
    val cardHigh = (CARD_HIGH * card / CARD_WIDE).roundToInt()

    /** So many pixels of the card are a dp of that Home. */
    val times = max(card / width.coerceAtLeast(1f), cardHigh / height.coerceAtLeast(1f))

    /** All of that Home, in pixels of the card, */
    val wide = (width * times).roundToInt()
    val high = (height * times).roundToInt()

    /** and how much of it is out of the card at its left and at its top: as much as there is on the other side. */
    val left = (wide - card) / 2
    val top = (high - cardHigh) / 2

    /** Its widgets, each with its box on that Home, in the same pixels. */
    val widgets: List<Pair<Tile, Rect>> = fit(width, height, statusBar, navigation, Shape()).let { fit ->
        fun across(col: Int) = PAGE_SIDE + col * fit.cellW
        fun down(row: Int) = fit.top + row * fit.cellH
        stock.atFirst().foldIndexed(HomeLayout()) { index, home, spec -> home.add(Tile(id = "$index", widget = spec, w = spec.w, h = spec.h)) }.tiles.map { tile ->
            tile to Rect(
                (across(tile.col) + CELL_ROOM) * times,
                (down(tile.row) + CELL_ROOM) * times,
                (across(tile.col + tile.w) - CELL_ROOM) * times,
                (down(tile.row + tile.h) - CELL_ROOM) * times,
            )
        }
    }

    /** What a card needs of that Home: what it shows, and what is behind the widgets, which are asked how they stand there. */
    val seen: IntRect = widgets.fold(IntRect(left, top, left + card, top + cardHigh)) { all, (_, box) ->
        IntRect(
            min(all.left, floor(box.left).toInt()).coerceAtLeast(0),
            min(all.top, floor(box.top).toInt()).coerceAtLeast(0),
            max(all.right, ceil(box.right).toInt()).coerceAtMost(wide),
            max(all.bottom, ceil(box.bottom).toInt()).coerceAtMost(high),
        )
    }

    /** What a card draws of them: each is a part of one, and has the colour that it has on that Home. */
    val date = shown { "{DATE}" in it.text }
    val time = shown { "{time}" in it.text }
    val charge = shown { it.kind == PartKind.Ring }

    /** Of the part that shows today, its name, which is in the colour of the part, and its number, which is in that of the text. */
    val weekday = shown(mark = { spec, at -> checkNotNull(spec.dayLabel(at)) }) { it.today }
    val day = shown(colour = "ink") { it.today }

    /**
     * A [part] of a widget: the id of its [tile], and its place [at] among the parts there. What has the colour of it there is its
     * [mark] among those of the widget ([io.github.sirionero.myglass.widget.marks]), and is in this [colour] of the theme where the
     * Home says nothing: a part that shows today has more than one.
     */
    class Shown(val tile: String, val at: Int, val part: Part, val mark: Int = at, val colour: String = part.colour)

    private fun shown(colour: String? = null, mark: (WidgetSpec, Int) -> Int = { _, at -> at }, which: (Part) -> Boolean): Shown = widgets.firstNotNullOf { (tile, _) ->
        val spec = tile.widget ?: return@firstNotNullOf null
        spec.parts.withIndex().firstOrNull { which(it.value) }?.let { Shown(tile.id, it.index, it.value, mark(spec, it.index), colour ?: it.value.colour) }
    }
}

/** It shows today, and not its month. */
private val Part.today: Boolean get() = kind == PartKind.Date && measure != Measure.Month
