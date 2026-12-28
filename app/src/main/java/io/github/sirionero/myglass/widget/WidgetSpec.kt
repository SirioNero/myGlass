package io.github.sirionero.myglass.widget

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import io.github.sirionero.myglass.theme.hexToArgb

@Serializable
enum class PartKind {
    @SerialName("text") Text,
    @SerialName("ring") Ring,
    @SerialName("bar") Bar,
    @SerialName("dial") Dial,
    @SerialName("month") Month,
    @SerialName("app") App,
    @SerialName("photo") Photo,
    @SerialName("shape") Shape,
    @SerialName("pane") Pane,

    /** What plays, laid out by itself in its box: its cover, its words and its keys. A version that doesn't know it leaves the part out. */
    @SerialName("playing") Playing,

    /** The events of the calendar, laid out by themselves in its box: today, and what comes. A version that doesn't know it leaves the part out. */
    @SerialName("agenda") Agenda,

    /**
     * Today, laid out by itself in its box at every size, as the events are: its name, its number, the month and the year, where
     * they have room. With [Part.measure] "month", the days of its month where they have room. A version that doesn't know it
     * leaves the part out.
     */
    @SerialName("date") Date,
}

@Serializable
enum class PartAlign {
    @SerialName("start") Start,
    @SerialName("centre") Centre,
    @SerialName("end") End;

    /** How far from the start of a box this wide something as wide as [wide] lies. */
    fun from(box: Float, wide: Float): Float = when (this) {
        Start -> 0f
        Centre -> (box - wide) / 2
        End -> box - wide
    }
}

/**
 * One thing drawn on a widget. Its box is in fractions of the widget (0 to 1), so a widget keeps its
 * look at any size; text and drawings fill the box, so resizing the box is resizing what it shows.
 */
@Serializable
data class Part(
    val kind: PartKind,
    val x: Float = 0.1f,
    val y: Float = 0.1f,
    val w: Float = 0.8f,
    val h: Float = 0.3f,
    /** Text with placeholders such as {time}: see Fill.kt. */
    val text: String = "",
    /** What a ring or a bar measures: see Measure. A date shows today, or with "month" the days of its month. */
    val measure: Measure = Measure.Battery,
    /** "ink", "accent", "p1".."p9" (the theme's palette) or "#RRGGBB". Of what plays it is that of the name of the app: the rest is in the ink. */
    val colour: String = "ink",
    val alpha: Float = 1f,
    /** 100 to 900. */
    val weight: Int = 500,
    val align: PartAlign = PartAlign.Start,
    val lines: Int = 1,
    /** Thickness of rings and hands, rounding of bars, shapes, panes and photos: 0 to 1. */
    val thick: Float = 0.5f,
    /** The second hand of a dial. */
    val seconds: Boolean = false,
    /** The app's key, for an app. */
    val app: String = "",
    /** A file in the app's own folder, for a photo. */
    val photo: String = "",
    /** What a tap does: "", "alarms", "calendar", "torch", "app:<key>" or "url:<address>". */
    val tap: String = "",
) {
    fun holds(px: Float, py: Float): Boolean = px >= x && px <= x + w && py >= y && py <= y + h

    /** Kept on the widget, and never too small to be picked up again. */
    fun inside(): Part {
        val width = w.coerceIn(MIN, 1f)
        val height = h.coerceIn(MIN, 1f)
        return copy(w = width, h = height, x = x.coerceIn(0f, 1f - width), y = y.coerceIn(0f, 1f - height))
    }

    /** Pulled by its lower right corner to a new size, as far as the edges of the widget. */
    fun stretched(toW: Float, toH: Float): Part = copy(w = upTo(1f - x, toW), h = upTo(1f - y, toH))

    /** At an edge there may be a hair less than [MIN] left, and a range that ends before it starts is an error. */
    private fun upTo(room: Float, wanted: Float): Float = wanted.coerceIn(MIN, room.coerceAtLeast(MIN))

    companion object {
        const val MIN = 0.02f
    }
}

@Serializable
enum class Measure {
    @SerialName("battery") Battery,
    @SerialName("storage") Storage,
    @SerialName("hour") Hour,
    @SerialName("day") Day,
    @SerialName("week") Week,
    @SerialName("month") Month,
    @SerialName("year") Year,
}

@Serializable
enum class Ground {
    @SerialName("glass") Glass,
    @SerialName("colour") Colour,
    @SerialName("none") None,

    /** Nothing, where what is on it can be read on the wallpaper; where it can't, the glass of the theme. A version that doesn't know it reads glass. */
    @SerialName("auto") Auto,
}

/** What the parts lie on. Null values follow the theme. */
@Serializable
data class Base(
    val ground: Ground = Ground.Glass,
    val colour: String? = null,
    /** 0 = opaque, 1 = clear. */
    val clear: Float? = null,
    /** Corner radius in dp. */
    val radius: Float = 30f,
    /** 0 = flat, 1 = as the theme, 2 = twice as deep. */
    val relief: Float = 1f,
)

/** A widget is one JSON file: in assets/widgets the ready-made ones, or shared between people. */
@Serializable
data class WidgetSpec(
    val name: Map<String, String> = emptyMap(),
    /** Cells of the Home it takes. */
    val w: Int = 2,
    val h: Int = 2,
    val base: Base = Base(),
    val parts: List<Part> = emptyList(),
    /** Fixed texts in other languages: language, then the text as written in [parts], then its translation. */
    val texts: Map<String, Map<String, String>> = emptyMap(),
) {
    /** The widget in one language, as it goes on the Home. */
    fun spoken(language: String): WidgetSpec {
        val words = texts[language].orEmpty()
        return copy(parts = parts.map { it.copy(text = words[it.text] ?: it.text) }, texts = emptyMap())
    }

    fun label(language: String): String = name[language] ?: name["en"] ?: name.values.firstOrNull() ?: ""

    /** The part a finger picks: the topmost one. */
    fun partAt(x: Float, y: Float): Int = parts.indexOfLast { it.holds(x, y) }

    fun with(index: Int, part: Part): WidgetSpec =
        if (index !in parts.indices) this else copy(parts = parts.toMutableList().apply { set(index, part.inside()) })

    fun plus(part: Part): WidgetSpec = copy(parts = parts + part.inside())

    fun minus(index: Int): WidgetSpec = copy(parts = parts.filterIndexed { i, _ -> i != index })

    /** Moves a part over (+1) or under (-1) its neighbour. */
    fun raise(index: Int, by: Int): WidgetSpec {
        val to = index + by
        if (index !in parts.indices || to !in parts.indices) return this
        return copy(parts = parts.toMutableList().apply { add(to, removeAt(index)) })
    }

    /** The keys of the apps its parts show or open. */
    fun apps(): List<String> = parts.flatMap { listOf(it.app, if (it.tap.startsWith("app:")) it.tap.removePrefix("app:") else "") }.filter { it.isNotEmpty() }

    fun withApps(now: (String) -> String): WidgetSpec = copy(
        parts = parts.map { it.copy(app = now(it.app), tap = if (it.tap.startsWith("app:")) "app:" + now(it.tap.removePrefix("app:")) else it.tap) },
    )

    /** What somebody else's file may contain, brought within what the editor can handle. */
    fun safe(): WidgetSpec = copy(
        w = w.coerceIn(1, WIDEST),
        h = h.coerceIn(1, TALLEST),
        base = base.copy(
            colour = base.colour?.takeIf(::isColour),
            clear = base.clear?.coerceIn(0f, 1f),
            radius = base.radius.coerceIn(0f, 60f),
            relief = base.relief.coerceIn(0f, 2f),
        ),
        parts = parts.take(MAX_PARTS).map {
            it.inside().copy(
                text = it.text.take(MAX_TEXT),
                colour = if (isColour(it.colour)) it.colour else "ink",
                alpha = it.alpha.coerceIn(0f, 1f),
                weight = it.weight.coerceIn(100, 900),
                lines = it.lines.coerceIn(1, 12),
                thick = it.thick.coerceIn(0f, 1f),
                // A photo is a file of whoever made the widget: it isn't here.
                photo = "",
            )
        },
        // They take the place of the texts above, in the phone's language.
        texts = texts.mapValues { (_, words) -> words.entries.associate { it.key.take(MAX_TEXT) to it.value.take(MAX_TEXT) } },
    )

    companion object {
        const val MAX_PARTS = 40
        const val MAX_TEXT = 400

        /** The cells of a page of the largest Home that can be chosen: a widget is never larger. On a smaller one it is as large as a page. */
        const val WIDEST = 6
        const val TALLEST = 8

        fun isColour(value: String): Boolean =
            value == "ink" || value == "accent" || Regex("p[1-9]").matches(value) || hexToArgb(value) != null
    }
}
