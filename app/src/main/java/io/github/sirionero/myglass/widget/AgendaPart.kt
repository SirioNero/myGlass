package io.github.sirionero.myglass.widget

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.Said
import io.github.sirionero.myglass.events.Words
import io.github.sirionero.myglass.events.day
import io.github.sirionero.myglass.events.dayWord
import io.github.sirionero.myglass.events.first
import io.github.sirionero.myglass.events.firstDay
import io.github.sirionero.myglass.events.hour
import io.github.sirionero.myglass.events.line
import io.github.sirionero.myglass.events.wholeNames
import io.github.sirionero.myglass.home.nameScale
import io.github.sirionero.myglass.playing.evenly
import io.github.sirionero.myglass.search.Mark
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.ui.DisplayFont
import io.github.sirionero.myglass.ui.TextFont
import io.github.sirionero.myglass.ui.Theme
import io.github.sirionero.myglass.ui.laidOver
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.SIGN
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.SIGN_IN
import io.github.sirionero.myglass.widget.AgendaLayout.Companion.TAIL
import java.text.BreakIterator
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle as DayStyle
import java.util.Locale

/** How near the end of a widget the events are laid out at the most: on a pane of its own as far as on one that comes ([INSET]), and right on the wallpaper in line with the icons. */
private const val ON_PANE = INSET
private const val BARE = 8f

/** Right on the wallpaper it is written larger, as what the other widgets have fills a box that is so much larger there: two cells are 215 high, and 183 on a pane that came. */
private const val BARE_LETTERS = 215f / 183f

/**
 * A [part] that shows the events, laid out in a widget whose parts have so much [room], in dp, as it [stand]s there: as what plays
 * is. The one place that says so, for who draws it, for who asks which event a finger is on, and for who looks at the wallpaper
 * behind it.
 *
 * @param phone how large the letters of the phone are: it is written as much larger as the names of the apps are
 * @param framed whether something around the widget has moved its parts in already, as the window of a page does ([Base.playing])
 */
fun Base.agenda(part: Part, room: Size, stand: Stand, phone: Float, framed: Boolean = false): AgendaLaid {
    val paned = stand.paned(this)
    // As what plays: a pane that came moves the parts in already ([inset]), but not those of a widget with a glass of its own.
    val edge = if (framed || inset(stand.came) > 0f) 0f else if (paned) ON_PANE else BARE
    val box = Rect(Offset(part.x * room.width, part.y * room.height), Size(part.w * room.width, part.h * room.height))
    return agendaLaid(box, room, edge, nameScale(phone) * if (paned || framed) 1f else BARE_LETTERS)
}

/** The parts that show the events, by where they are among all of them. */
fun WidgetSpec.agenda(): List<Int> = parts.indices.filter { parts[it].kind == PartKind.Agenda }

/**
 * How many marks there are of such a part after those of all the parts and of what plays ([marks]): today in its own colour, and
 * the wallpaper behind the lines of the calendars, as it is seen there and as a pane shows it.
 */
internal const val AGENDA_MARKS = 3

/** Where the first of these is, among the colours that a widget is drawn in ([Stand.colours]): null for a part that has none. */
fun WidgetSpec.agendaLabel(at: Int): Int? = agenda().indexOf(at).takeIf { it >= 0 }?.let { parts.size + playing().size * MORE_MARKS + it * AGENDA_MARKS }

/** And the colour of the wallpaper behind the lines, for those to stand out from: as it is seen there, or under a pane. */
fun WidgetSpec.agendaBehind(at: Int, paned: Boolean): Int? = agendaLabel(at)?.plus(if (paned) 2 else 1)

/**
 * What the lines of the calendars lie on: the wallpaper as it is behind them, [behind], or the pane that the widget has over it,
 * of its own colour and covering so much. Where nothing has been said of the wallpaper yet, the other side of the [ink]: what is
 * written is read on it.
 */
internal fun Base.agendaGround(stand: Stand, theme: Theme, behind: Int?, ink: Color): Int {
    val wallpaper = behind ?: if (ink.luminanceOf() > 0.5f) DARK else LIGHT
    if (!stand.paned(this)) return wallpaper
    val glass = theme.under(stand.inked)
    val veil = theme.veils
    val (tint, cover) = when {
        stand.inked && veil != null -> veil.tint to (stand.cover ?: veil.cover)
        stand.came -> (hexToArgb(glass.tint) ?: LIGHT) to (stand.cover ?: glass.cover)
        ground == Ground.Colour -> theme.named(colour ?: "accent").toArgb() to 1f - (clear ?: 0.08f)
        else -> (colour?.let { theme.named(it).toArgb() } ?: hexToArgb(glass.tint) ?: LIGHT) to (clear?.let { 1f - it } ?: glass.cover)
    }
    return laidOver(tint or OPAQUE, cover.coerceIn(0f, 1f), wallpaper or OPAQUE)
}

private const val OPAQUE = 0xFF000000.toInt()
private const val DARK = 0xFF1C1C1E.toInt()
private const val LIGHT = 0xFFECECEE.toInt()

private fun Color.luminanceOf(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** The colours it is drawn in: all that is written, today in the colour of the part, and what the lines of the calendars lie on. */
internal class AgendaInks(val ink: Color, val label: Color, val ground: Int, val alpha: Float)

/**
 * The words it is written with, in the language of the texts of myGlass: those that say when an event is, with the hours of 24
 * and of 12 ([at]), and what it says when there is nothing to show, or nothing it may read; and where there is no calendar to read,
 * that ([none]), and what a touch tells ([why]); what TalkBack says of the line of a day ([line]), how many of it are not there
 * ([plus]), and how many of today's have no room ([others]).
 */
class AgendaWords(
    private val of24: Words,
    private val of12: Words,
    val name: String,
    val refused: String,
    val nothing: String,
    val week: String,
    val none: String,
    val why: String,
    private val lineSpoken: String,
    private val more: String,
    val others: (Int) -> String,
) {
    fun at(hours24: Boolean): Words = if (hours24) of24 else of12
    val locale: Locale get() = of24.locale

    /** «Tutto il giorno: Compleanno di Giulia, Convegno a Milano». */
    fun line(names: String): String = lineSpoken.format(locale, names)

    /** «+2». */
    fun plus(count: Int): String = more.format(locale, count)
}

/**
 * Whether the line of a day has only the names, «Compleanno di Giulia +1», or «Tutto il giorno ·» before them too: the one place
 * that chooses. Only the names, as the person chose on 29 December 2026 (design-full-days.md, 5): with the words before them a
 * name seldom has room.
 */
internal const val LINE_NAMES_ONLY = true

/** What a line of colour is, by that of its calendar and what it lies on: worked out once, and not at every frame. */
private val stood = HashMap<Long, Int>()

private fun Event.stroke(ground: Int, none: Int): Int {
    val own = colour ?: return none
    val key = (own.toLong() shl 32) or (ground.toLong() and 0xFFFFFFFFL)
    if (stood.size > 256) stood.clear()
    return stood.getOrPut(key) { line(ground, none) }
}

/** The sign of a calendar, which says what is missing; its line. */
private val CALENDAR by lazy { PathParser().parsePathString(Mark.Calendar.path).toPath() }
private val SIGN_LINE = 2.dp

/** Writes on a canvas, in dp from the top left corner of the part, as large as it is written there ([letters]). */
private class Pen(private val scope: DrawScope, private val measurer: TextMeasurer, private val letters: Float) {
    /**
     * Laid out in as many [lines] as it needs and has, no wider than [wide]; what is left over ends with dots, or is [overflow]. On
     * more than one, they are as alike as they can be where it is all there ([evenly]).
     */
    private fun laid(text: String, large: Float, weight: Int, wide: Float, lines: Int, step: Float, overflow: TextOverflow): TextLayoutResult = with(scope) {
        evenly { even ->
            measurer.measure(
                text,
                TextStyle(
                    fontFamily = TextFont,
                    fontWeight = FontWeight(weight),
                    fontSize = (large * letters).dp.toSp(),
                    lineHeight = (step * letters).dp.toSp(),
                    // All of it begins on one line, in whatever way it is read; and it is read in its own way, which Compose would
                    // take from the screen: the dots after a title read from the right would go after its first word.
                    textAlign = TextAlign.Left,
                    textDirection = TextDirection.Content,
                ).let { if (even) it.copy(lineBreak = LineBreak.Heading) else it },
                overflow,
                softWrap = lines > 1,
                maxLines = lines,
                constraints = if (wide == Float.MAX_VALUE) Constraints() else Constraints(maxWidth = wide.coerceAtLeast(1f).dp.roundToPx()),
            )
        }
    }

    /** Whether all of it has room on a line no wider than [wide]. */
    fun fits(text: String, large: Float, weight: Int, wide: Float): Boolean = !laid(text, large, weight, wide, 1, AgendaLayout.LINE, TextOverflow.Visible).didOverflowWidth

    /** Laid out in as many [lines] as it needs and has, no wider than [wide]; what is left over ends with dots. */
    fun lay(text: String, large: Float, weight: Int, wide: Float, lines: Int = 1, step: Float = AgendaLayout.LINE): TextLayoutResult {
        if (lines > 1 || !text.readFromTheRight()) return laid(text, large, weight, wide, lines, step, TextOverflow.Ellipsis)
        // A line read from the right that has no room lost its first letter where Compose and Android cut it: so it is cut here,
        // after the longest beginning that has room with the dots, and nothing of it is hidden. A title is 160 letters at the most,
        // and this takes eight tries at the most.
        fun whole(what: String) = laid(what, large, weight, wide, 1, step, TextOverflow.Visible)
        val all = whole(text)
        if (!all.didOverflowWidth) return all
        val ends = BreakIterator.getCharacterInstance().apply { setText(text) }
        val at = generateSequence(ends.first()) { ends.next().takeIf { it != BreakIterator.DONE } }.toList()
        fun upTo(end: Int) = whole(text.substring(0, at[end]).trimEnd() + "\u2026")
        var kept = 0
        var over = at.size - 1
        while (over - kept > 1) {
            val half = (kept + over) / 2
            if (upTo(half).didOverflowWidth) over = half else kept = half
        }
        return upTo(kept)
    }

    /** How wide all of it is on one line, in dp: what follows it begins there. */
    fun width(text: String, large: Float, weight: Int): Float = if (text.isEmpty()) 0f else width(laid(text, large, weight, Float.MAX_VALUE, 1, AgendaLayout.LINE, TextOverflow.Visible))

    /** And as it was laid out, cut or not. */
    fun width(text: TextLayoutResult): Float = with(scope) { (text.getLineRight(0) - text.getLineLeft(0)).toDp().value }

    /** Laid out in [lines] at the most, all of it, or null where it would end with dots. */
    fun uncut(text: String, large: Float, weight: Int, wide: Float, lines: Int): TextLayoutResult? =
        lay(text, large, weight, wide, lines).takeIf { it.layoutInput.text.text == text && !it.isLineEllipsized(it.lineCount - 1) }

    /** A number of today, in the thin letters of large numbers. */
    fun number(text: String, large: Float): TextLayoutResult = with(scope) {
        measurer.measure(text, TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight(300), fontSize = large.dp.toSp()))
    }

    /** Rests on the line [base], [x] in. */
    fun put(text: TextLayoutResult, x: Float, base: Float, colour: Color) = with(scope) {
        drawText(text, colour, Offset(x.dp.toPx(), base.dp.toPx() - text.firstBaseline))
    }
}

/**
 * The events, in a part [laid] out in the widget that this canvas is of: [agenda] as it is known, or null until it is, and the
 * day of [today] where nothing else says which it is. Nothing in it moves by itself.
 */
internal fun DrawScope.drawAgenda(agenda: Agenda?, today: LocalDate, laid: AgendaLaid, inks: AgendaInks, words: AgendaWords, measurer: TextMeasurer) {
    translate(laid.at.x.dp.toPx(), laid.at.y.dp.toPx()) {
        val layout = laid.layout
        val pen = Pen(this, measurer, layout.letters)
        if (agenda == Agenda.Refused) return@translate drawRefused(layout, inks, words, pen)
        val known = agenda as? Agenda.Known
        val day = known?.today ?: (agenda as? Agenda.NoCalendar)?.today ?: today
        val locale = words.locale
        val l = layout.letters
        val all = known?.listed().orEmpty()
        val lines = if (known == null) emptyList() else layout.lines(all, known.beyond)
        // How many of today's have no room, where that is written at the end of the name of today: «LUNEDÌ 28 +5».
        val plus = lines.firstNotNullOfOrNull { line -> (line.listed as? Listed.Others)?.count?.takeIf { line.lies == Lies.Today } }
        // Today: its name over the number, or over what comes; in a line the number alone, and alone where its name has no room.
        val name = day.dayOfWeek.getDisplayName(if (layout.form == AgendaLayout.Form.Day) DayStyle.SHORT else DayStyle.FULL, locale)
        when (layout.form) {
            AgendaLayout.Form.Narrow -> {
                val more = plus?.let { pen.lay(words.plus(it), AgendaLayout.LABEL, 600, layout.wide) }
                val room = layout.wide - (more?.let { pen.width(it) + PLUS_GAP * l } ?: 0f)
                pen.put(pen.lay("$name ${day.dayOfMonth}".uppercase(locale), AgendaLayout.LABEL, 600, room), 0f, layout.today, inks.label)
                more?.let { pen.put(it, layout.wide - pen.width(it), layout.today, inks.ink) }
            }
            AgendaLayout.Form.Wide -> pen.put(pen.lay(name.uppercase(locale), AgendaLayout.LABEL, 600, (AgendaLayout.COLUMN - AgendaLayout.IN) * l), 0f, layout.today, inks.label)
            AgendaLayout.Form.Day -> name.uppercase(locale).let { if (layout.named && pen.fits(it, AgendaLayout.LABEL, 600, layout.wide)) pen.put(pen.lay(it, AgendaLayout.LABEL, 600, layout.wide), 0f, layout.today, inks.label) }
            AgendaLayout.Form.Strip -> Unit
        }
        if (layout.numbered || layout.form == AgendaLayout.Form.Day) pen.put(pen.number("${day.dayOfMonth}", layout.numberSize), layout.numberX, layout.number, inks.ink)
        if (agenda is Agenda.NoCalendar) return@translate drawNone(layout, inks, words, pen)
        known ?: return@translate
        if (all.isEmpty()) return@translate drawNothing(layout, inks, words, pen)
        val said = words.at(known.hours24)
        val none = inks.ink.copy(alpha = inks.ink.alpha * 0.5f).toArgb()
        val wide = layout.wide - layout.words
        if (layout.form == AgendaLayout.Form.Day) {
            for (block in layout.dayBlocks(all)) drawBlock(block, layout, inks, said, known.zone, pen, none)
            return@translate
        }
        for (line in lines) when (val one = line.listed) {
            is Listed.Day -> pen.put(pen.lay(said.first(said.day(dayWord(one.day, day))).uppercase(locale), AgendaLayout.LABEL, 600, layout.wide - layout.left), layout.left, layout.dayName(line.top), inks.ink)
            is Listed.Line -> drawLine(one, line.top, layout, inks, said, words, pen, none)
            is Listed.Planned -> {
                drawStroke(layout.stroke(line.top), Color(one.event.stroke(inks.ground, none)).copy(alpha = inks.alpha))
                pen.put(pen.lay(one.event.title ?: said.untitled, AgendaLayout.TITLE, 600, wide, step = AgendaLayout.STEP), layout.words, layout.title(line.top), inks.ink)
                val beside = layout.dayBeside && maxOf(one.event.firstDay(known.zone), day) != day
                // The hours whole or not at all: with letters twice as large «Fino alle 10:…» lost the very hour. Where they have no room
                // they are said shorter, «Fino 10:45», «12:30», and only where those have none either nothing is: in the narrow widget
                // «Fino a mercoledì 30» left the line beside its title empty. TalkBack says them whole.
                val hours = pen.uncut(said.agendaHours(one.said, known.zone, beside), AgendaLayout.SMALL, 500, wide, 1)
                    ?: said.agendaShorter(one.said, known.zone, beside).firstNotNullOfOrNull { pen.uncut(it, AgendaLayout.SMALL, 500, wide, 1) }
                hours?.let { pen.put(it, layout.words, layout.hours(line.top), inks.ink) }
            }
            // How many of today's have no room: as the hours are written, where a title would be, resting as the name of a day; or
            // beside today, under its number, resting as the hours of the last; or at the end of the name of today, as it is drawn.
            is Listed.Others -> when (line.lies) {
                Lies.Row -> pen.put(pen.lay(words.others(one.count), AgendaLayout.SMALL, 500, wide), layout.words, layout.dayName(line.top), inks.ink)
                Lies.Number -> pen.put(pen.lay(words.others(one.count), AgendaLayout.SMALL, 500, (AgendaLayout.COLUMN - AgendaLayout.IN) * l), 0f, layout.hours(line.top), inks.ink)
                Lies.Today -> Unit
            }
        }
    }
}

/** Between the name of today and how many of today's have no room, at its end. */
private const val PLUS_GAP = 6f

/** A line of colour, thin, with round ends, where [at] says, in dp. */
private fun DrawScope.drawStroke(at: Rect, colour: Color) = drawRoundRect(
    colour,
    Offset(at.left.dp.toPx(), at.top.dp.toPx()),
    Size(at.width.dp.toPx(), at.height.dp.toPx()),
    CornerRadius(at.width.dp.toPx() / 2),
)

/**
 * The line of what lasts all of a day, over its first ([Listed.Line]): a short line of the colour of the first in it, and their
 * names, whole as many as have room, then how many are not there, «Compleanno di Giulia +1» ([wholeNames]); where the first has no
 * room with its «+N», it is cut. «Tutto il giorno ·» before them only where [LINE_NAMES_ONLY] says so. TalkBack says all of them.
 */
private fun DrawScope.drawLine(one: Listed.Line, top: Float, layout: AgendaLayout, inks: AgendaInks, said: Words, words: AgendaWords, pen: Pen, none: Int) {
    drawStroke(layout.lineStroke(top), Color(one.events.first().stroke(inks.ground, none)).copy(alpha = inks.alpha))
    val base = layout.lineBase(top)
    var x = layout.words
    var room = layout.wide - x
    if (!LINE_NAMES_ONLY) {
        val label = pen.lay("${said.first(said.allDay)} · ", AgendaLayout.SMALL, 500, room)
        pen.put(label, x, base, inks.ink)
        pen.width(label).let {
            x += it
            room -= it
        }
    }
    val names = one.events.map { it.title ?: said.untitled }
    fun more(left: Int) = if (left > 0) " ${words.plus(left)}" else ""
    val whole = wholeNames(names) { count, left -> pen.width(names.take(count).joinToString(", "), AgendaLayout.SMALL, 600) + pen.width(more(left), AgendaLayout.SMALL, 500) <= room }
    val plus = more(names.size - whole)
    val after = pen.width(plus, AgendaLayout.SMALL, 500)
    val laid = pen.lay(names.take(whole).joinToString(", "), AgendaLayout.SMALL, 600, room - after)
    pen.put(laid, x, base, inks.ink)
    if (plus.isNotEmpty()) pen.put(pen.lay(plus, AgendaLayout.SMALL, 500, after + 1f), x + pen.width(laid), base, inks.ink)
}

/**
 * In a widget with nothing else, one of today's first events under the number ([DayBlock]): its line of colour, «Fino» over its
 * hour where it goes on, the hour as large as it has room for whole, «10:45 AM» smaller than «10:45», and its title on two lines
 * where they have room.
 */
private fun DrawScope.drawBlock(block: DayBlock, layout: AgendaLayout, inks: AgendaInks, said: Words, zone: ZoneId, pen: Pen, none: Int) {
    val one = block.planned
    drawStroke(block.stroke, Color(one.event.stroke(inks.ground, none)).copy(alpha = inks.alpha))
    val room = layout.wide - block.x
    if (block.until) said.untilWord()?.let { pen.put(pen.lay(it, AgendaLayout.SMALL, 500, room), block.x, block.untilBase, inks.ink) }
    val at = when (val time = one.said) {
        is Said.Now -> time.end
        is Said.Hours -> time.begin
        is Said.From -> time.begin
        else -> return
    }
    val hour = said.hour(at, zone)
    val large = block.hour / layout.letters
    val fits = pen.width(hour, large, 600).let { if (it > room) large * room / it else large }
    pen.put(pen.lay(hour, fits, 600, room + 1f), block.x, block.hourBase, inks.ink)
    if (block.titled) pen.put(pen.lay(one.event.title ?: said.untitled, AgendaLayout.SMALL, 500, room, lines = 2, step = AgendaLayout.SMALL_LINE), block.x, block.titleBase, inks.ink)
}

/** «Fino» of «Fino 10:45», where it has a line of its own over the hour. */
private fun Words.untilWord(): String? = untilShort.split("%1\$s").map { it.trim() }.firstOrNull { it.isNotEmpty() }?.let(::first)

/**
 * Where it isn't allowed: the sign of a calendar in the place of today, the name of the widget, and what to do, as what plays
 * says it. The words rest at the bottom, under the sign; in a line they are beside it. What to do is there only if all of it has
 * room: cut, it would lose the very thing to do. Where it has none under the sign it has the place of the sign too, which isn't
 * drawn then; and where it has none even so, the name is alone, and TalkBack says it. Where they are, [AgendaLayout.refusedFrom] says.
 */
private fun DrawScope.drawRefused(layout: AgendaLayout, inks: AgendaInks, words: AgendaWords, pen: Pen) {
    val l = layout.letters
    val from = layout.refusedFrom
    val wide = layout.wide - from
    // Below the first line there is room for so many of what to do, under the sign or in its place too.
    fun told(most: Int) = if (most < 1) null else pen.uncut(words.refused, AgendaLayout.SMALL, 500, wide, most)
    val under = if (layout.form == AgendaLayout.Form.Day) null else told(layout.refusedLines)
    val instead = if (under != null || layout.form == AgendaLayout.Form.Day || layout.form == AgendaLayout.Form.Strip) null else told(layout.unsignedLines)
    val sign = when (layout.form) {
        AgendaLayout.Form.Day -> Rect(Offset(layout.wide / 2, layout.high / 2), SIGN / 2)
        AgendaLayout.Form.Strip -> Rect(-SIGN_IN, (layout.high - SIGN) / 2, SIGN - SIGN_IN, (layout.high + SIGN) / 2)
        else -> Rect(-SIGN_IN, -SIGN_IN, SIGN - SIGN_IN, SIGN - SIGN_IN)
    }
    val times = sign.width.dp.toPx() / 24f
    val corner = Offset(sign.left.dp.toPx(), sign.top.dp.toPx())
    if (instead == null) withTransform({
        translate(corner.x, corner.y)
        scale(times, times, Offset.Zero)
    }) {
        drawPath(CALENDAR, inks.ink, 1f, Stroke(SIGN_LINE.toPx() / times, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    if (layout.form == AgendaLayout.Form.Day) return
    val title = pen.lay(words.name, AgendaLayout.TITLE, 600, wide, step = AgendaLayout.STEP)
    val told = under ?: instead
    val first = layout.refusedFirst(told?.lineCount ?: 0)
    pen.put(title, from, first, inks.ink)
    told?.let { pen.put(it, from, first + AgendaLayout.STEP * l, inks.ink) }
}

/** Where there is nothing for seven days: that, and no more. */
private fun drawNothing(layout: AgendaLayout, inks: AgendaInks, words: AgendaWords, pen: Pen) {
    if (layout.form == AgendaLayout.Form.Day) return
    val l = layout.letters
    val strip = layout.form == AgendaLayout.Form.Strip
    val x = layout.across.start
    val wide = layout.across.endInclusive - x
    val title = pen.lay(words.nothing, AgendaLayout.TITLE, 600, wide, if (strip) 1 else 2, AgendaLayout.STEP)
    val under = pen.lay(words.week, AgendaLayout.SMALL, 500, wide, if (strip) 1 else 2)
    val titles = AgendaLayout.STEP * l * (title.lineCount - 1)
    // The second where it has room under the first; in a line what is written is in the middle of it, both or the first alone.
    val both = AgendaLayout.TITLE_BASE * l + titles + AgendaLayout.STEP * l + TAIL * l
    val second = (if (strip) 0f else layout.top) + both <= layout.high + 2f
    val tall = if (second) both else both - AgendaLayout.STEP * l
    val first = if (strip) (layout.high - tall) / 2 + AgendaLayout.TITLE_BASE * l else layout.top + AgendaLayout.TITLE_BASE * l
    pen.put(title, x, first, inks.ink)
    if (second) pen.put(under, x, first + titles + AgendaLayout.STEP * l, inks.ink)
}

/**
 * Where there is no calendar to read: that, and what a touch tells, where [drawNothing] would say that nothing is planned and laid
 * out as it does it ([AgendaLayout.noneLines]). What a touch tells is there only if all of it has room: cut, it would not say what
 * it says. In a line what is written is in the middle of it, both or the first alone.
 */
private fun drawNone(layout: AgendaLayout, inks: AgendaInks, words: AgendaWords, pen: Pen) {
    if (layout.form == AgendaLayout.Form.Day) return
    val strip = layout.form == AgendaLayout.Form.Strip
    val x = layout.across.start
    val wide = layout.across.endInclusive - x
    val title = pen.lay(words.none, AgendaLayout.TITLE, 600, wide, if (strip) 1 else 2, AgendaLayout.STEP)
    val under = layout.noneLines(title.lineCount).takeIf { it > 0 }?.let { pen.uncut(words.why, AgendaLayout.SMALL, 500, wide, it) }
    val first = layout.noneFirst(under?.lineCount ?: 0)
    pen.put(title, x, first, inks.ink)
    under?.let { pen.put(it, x, first + AgendaLayout.STEP * layout.letters * title.lineCount, inks.ink) }
}
