package io.github.sirionero.myglass.playing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** What is in the place of the cover: it, the icon of the app where a song has none, or a note where there is no app to speak of. */
enum class Art { Cover, Icon, Note }

/**
 * Which keys there are room and use for, and what the words are beside: [All] those of a song, beside its cover; the same of a song that
 * has none, [Bare], beside the icon of its app; only the one that has an app go on, [Play]; or [None].
 */
enum class Keys {
    All, Bare, Play, None;

    /** They are those of a song. */
    val song: Boolean get() = this == All || this == Bare
}

/** A key where it is drawn: its sign is as large as [side] around [centre], and a finger has [FINGER] of it. */
data class Spot(val key: Key, val centre: Offset, val side: Float)

/**
 * How many lines there are, and where they rest.
 *
 * @param label where the name of the app rests, or null if it isn't there
 * @param title where the first line of the title does, that has so many [titles]
 * @param under and the first of what is under it, that has so many [unders]
 * @param noted whether the note over them is there: what is to be whole may have its place too ([PlayingLayout.write])
 */
data class Written(val label: Float?, val title: Float, val titles: Int, val under: Float, val unders: Int, val noted: Boolean = true)

/**
 * Where everything is in a part of a widget that shows what plays, so [wide] and [high]: the one place that says so, for who
 * draws it, for who asks what a finger is on, and for who looks at the wallpaper behind it. All in dp, from its top left corner.
 * It lays itself out, as a month does: a long title takes one more line or ends with dots, and never gets smaller.
 *
 * @param letters how large it is written, of the usual size
 */
class PlayingLayout(val wide: Float, val high: Float, val letters: Float = 1f) {
    /** The cover alone, a line of everything, the words beside the cover, under it, or under it with all the keys. */
    enum class Form { Cover, Strip, Wide, Tall, Large }

    val form: Form = when {
        wide < NARROW || high < LOW -> Form.Cover
        high >= STRIP && wide - high - GAP >= COLUMN -> Form.Wide
        high >= STRIP && wide >= ROOMY && high - UNDER_KEYS >= LARGE -> Form.Large
        high >= STRIP && high - UNDER >= SMALL_COVER -> Form.Tall
        wide - high >= ONE_KEY -> Form.Strip
        else -> Form.Cover
    }

    /** Where the cover is, and whatever is there in its place. Alone, it is at the top, on the line where the widgets beside it begin, and in the middle across. */
    val cover: Rect = when (form) {
        Form.Cover -> min(wide, high).let { side -> Rect(Offset((wide - side) / 2, 0f), Size(side, side)) }
        Form.Strip, Form.Wide -> Rect(0f, 0f, high, high)
        Form.Tall -> min(wide - BESIDE, high - UNDER).let { Rect(0f, 0f, it, it) }
        Form.Large -> min(wide, high - UNDER_KEYS).let { Rect(0f, 0f, it, it) }
    }

    /**
     * The form that it has with [which] keys. Without a song there is no cover for the words to be beside, and they would be far from
     * the icon, with nothing between the two: that is in its corner then, the key in the other, and the words under them, as in a tall one.
     */
    private fun form(which: Keys): Form = when {
        which.song || form == Form.Strip || form == Form.Cover -> form
        high - ICON - OVER_WORDS < (CAPS + STEP + TAIL) * letters -> form
        else -> Form.Tall
    }

    /** Where words begin beside [which] keys there are, and how far they go without any. */
    private fun left(which: Keys) = when (form(which)) {
        Form.Strip -> cover.right + 12f
        // Beside the icon, where there is no cover: there would be nothing between the two, for as wide as that is.
        Form.Wide -> (if (which == Keys.All) cover else icon).right + GAP
        else -> 0f
    }

    /** How much of a strip there is for words, beside so many keys. */
    private fun words(keys: Int) = wide - cover.right - 12f - if (keys == 0) 0f else EDGE + BETWEEN * (keys - 1) + BETWEEN / 2

    /**
     * The keys that there are. A narrow strip has only the one in the middle, and one that is narrower still has no words beside it.
     * The cover alone has the one that plays under it, where there is room for that as under a tall one: one cell wide and two high.
     */
    fun keys(which: Keys): List<Spot> {
        if (which == Keys.None) return emptyList()
        return when (form(which)) {
            Form.Cover -> if (high >= cover.height + UNDER) listOf(Spot(Key.Play, Offset(wide / 2, high - ROW), LARGE_SIGN)) else emptyList()
            Form.Strip -> {
                val two = which.song && words(2) >= WORDS
                listOfNotNull(
                    Spot(Key.Play, Offset(wide - EDGE - if (two) BETWEEN else 0f, high / 2), SIGN),
                    if (two) Spot(Key.After, Offset(wide - EDGE, high / 2), SMALL_SIGN) else null,
                )
            }
            // The keys are in one place, whatever the words are beside.
            Form.Wide -> row(cover.right + GAP, wide, which)
            // The middle of the cover, or of the icon where there is nothing else to be beside.
            Form.Tall -> listOf(Spot(Key.Play, Offset(wide - 13f, if (which == Keys.All) cover.center.y else icon.center.y), LARGE_SIGN))
            // As wide as the cover over them, or as three fingers need.
            Form.Large -> row(0f, max(cover.right, COLUMN), which)
        }
    }

    private fun row(from: Float, to: Float, which: Keys): List<Spot> {
        val y = high - ROW
        return listOfNotNull(
            if (which.song) Spot(Key.Before, Offset(from + 11.5f, y), SIGN) else null,
            Spot(Key.Play, Offset((from + to) / 2, y), LARGE_SIGN),
            if (which.song) Spot(Key.After, Offset(to - 11.5f, y), SIGN) else null,
        )
    }

    /** The key that a finger [at] this point is on, of [which] there are: it may be a little out of the part, where the widget goes on. */
    fun key(at: Offset, which: Keys): Key? = keys(which)
        .filter { abs(at.x - it.centre.x) <= FINGER / 2 && abs(at.y - it.centre.y) <= FINGER / 2 }
        .minByOrNull { (at - it.centre).getDistanceSquared() }?.key

    /** The square that an icon has in the place of the cover. In a strip it is in the middle of that, and elsewhere in its corner. */
    val icon: Rect = min(if (form == Form.Strip) 60f else ICON, cover.width).let { side ->
        if (form == Form.Strip || form == Form.Cover) Rect(cover.center, side / 2) else Rect(0f, 0f, side, side)
    }

    /** And the one of a note, whose line begins right over that of the words. In a strip with no room for any, it is in the middle if there is no key: [alone]. */
    fun note(alone: Boolean): Rect = when (form) {
        Form.Strip -> Rect(if (alone && across(Keys.None) == null) Offset(wide / 2, high / 2) else cover.center, min(NOTE, cover.width) / 2)
        Form.Cover -> Rect(cover.center, min(NOTE, cover.width) / 2)
        else -> Rect(-NOTE_IN, -NOTE_IN, NOTE - NOTE_IN, NOTE - NOTE_IN)
    }

    /** From where to where the words go across, beside [which] keys there are; null where there is no room for any. */
    fun across(which: Keys): ClosedFloatingPointRange<Float>? {
        val left = left(which)
        val room = when (form) {
            Form.Cover -> 0f
            Form.Strip -> words(keys(which).size)
            else -> wide - left
        }
        if (room < WORDS_LEAST) return null
        return left..left + room + if (form == Form.Strip && which == Keys.Play) NEARER else 0f
    }

    /**
     * Where what is written rests, as large as it is written here. [title] and [under] are asked how many lines each takes when it
     * may have so many, and [under] may take none. Who plays a song has one line, and its title the others. Where not all of it has
     * room there are fewer lines, first of the title: what is under it may be what there is to do.
     *
     * @param label whether the name of the app is over it, where there is a place for that
     * @param whole whether what is under the title is there all of it or not at all: it says what to do, and cut it would lose that.
     * Where it has no room under a note it has the place of the note too, which isn't there then ([Written.noted]); and where it has
     * none even so, the title is alone
     */
    fun write(art: Art, which: Keys, label: Boolean, title: (Int) -> Int, under: (Int) -> Int, whole: Boolean = false): Written = when (form(which)) {
        Form.Cover -> Written(null, 0f, 0, 0f, 0)
        Form.Strip -> {
            fun more(t: Int, u: Int) = STEP * (t - 1) + if (u == 0) 0f else STEP + LINE * (u - 1)
            // Of a song there is one line of each, and dots. What is said without one is there to its end, also in a narrow strip.
            val song = which.song
            val (titles, unders) = lines(if (song) 1 else 2, if (song) 1 else 3, title, under, whole) { t, u -> (CAPS + more(t, u) + TAIL) * letters <= high + SPILLS }
            // The middle of all the lines is in the middle of the strip.
            val first = high / 2 + (CAPS - more(titles, unders)) / 2 * letters
            Written(null, first, titles, first + (STEP * (titles - 1) + 20f) * letters, unders)
        }
        Form.Wide -> {
            val floor = high - TAIL * letters - if (keys(which).isEmpty()) 0f else ROW + LARGE_SIGN / 2 + 6f
            val named = label && (9.8f + 25f + STEP) * letters <= floor
            val first = (if (named) 9.8f + 25f else CAPS) * letters
            val (titles, unders) = lines(3, if (which.song) 1 else 4, title, under, whole) { t, u -> first + (STEP * (t - 1) + if (u == 0) 0f else STEP + LINE * (u - 1)) * letters <= floor }
            Written(if (named) 9.8f * letters else null, first, titles, first + STEP * titles * letters, unders)
        }
        Form.Tall, Form.Large -> {
            val last = high - if (form(which) == Form.Large && keys(which).isNotEmpty()) ROW + LARGE_SIGN / 2 + 16f else TAIL * letters
            // Those of a song without a cover are where they are with one.
            val ceiling = OVER_WORDS + if (which.song) cover.bottom else if (art == Art.Note) note(which == Keys.None).bottom else icon.bottom
            fun first(t: Int, u: Int) = last - (STEP * (t - 1) + if (u == 0) 0f else STEP + LINE * (u - 1)) * letters
            fun below(over: Float) = lines(2, if (which.song) 1 else 4, title, under, whole) { t, u -> first(t, u) - CAPS * letters >= over }
            val (titles, unders) = below(ceiling)
            // What has to be whole and has no room under the note has the place of the note too.
            val instead = if (whole && unders == 0 && art == Art.Note) below(0f).takeIf { it.second > 0 } else null
            val (t, u) = instead ?: (titles to unders)
            val at = first(t, u)
            Written(null, at, t, at + STEP * t * letters, u, noted = instead == null)
        }
    }

    /** As many lines as they take of each, or as many of them as [fits]: never less than one of the title. What is to be [whole] has all those that it takes, or none. */
    private fun lines(titles: Int, unders: Int, title: (Int) -> Int, under: (Int) -> Int, whole: Boolean, fits: (Int, Int) -> Boolean): Pair<Int, Int> {
        val most = min(title(titles), titles).coerceAtLeast(1)
        val tries = if (!whole) min(under(unders), unders) downTo 0 else under(Int.MAX_VALUE).let { all -> if (all in 1..unders) listOf(all, 0) else listOf(0) }
        for (u in tries) for (t in most downTo 1) if (fits(t, u)) return t to u
        return 1 to 0
    }

    /**
     * What of the wallpaper is behind all that is written and drawn in one colour, whatever plays and when nothing does: that colour
     * doesn't change with the song. The words of a song without a cover go from further in to the same end, and what is said without
     * a song may be in another place; and so may the signs.
     */
    fun grounds(): Grounds {
        fun words(which: Keys, said: Written) = across(which)?.let {
            val last = if (said.unders == 0) said.title + STEP * (said.titles - 1) * letters else said.under + LINE * (said.unders - 1) * letters
            Rect(it.start, said.title - CAPS * letters, it.endInclusive, last + TAIL * letters)
        }
        fun signs(which: Keys) = keys(which).map { Rect(it.centre, it.side / 2) }.reduceOrNull(::both)

        val song = write(Art.Cover, Keys.All, label = true, { it }, { it })
        // What there is to do without a song takes four lines in the narrowest place, and two where all of the first one has room.
        val roomy = across(Keys.None)?.run { endInclusive - start >= SAID * letters } == true
        // With fewer of them the title may have its second one, and all of it go higher; and all of them, which are whole, may have
        // the place of the note too.
        val silent = (0..if (roomy) 2 else 4).flatMap { most ->
            listOf(false, true).mapNotNull { whole -> words(Keys.None, write(Art.Note, Keys.None, label = false, { if (roomy) 1 else it }, { min(it, most) }, whole)) }
        }.reduceOrNull(::both)
        return Grounds(
            listOfNotNull(words(Keys.Bare, song), silent),
            song.label?.let { across(Keys.Bare)?.run { Rect(start, it - CAPS * letters, endInclusive, it + TAIL * letters) } },
            listOfNotNull(signs(Keys.All), signs(Keys.Play), note(alone = true)),
        )
    }

    /** The rectangle that both are in. */
    private fun both(a: Rect, b: Rect) = Rect(min(a.left, b.left), min(a.top, b.top), max(a.right, b.right), max(a.bottom, b.bottom))

    companion object {
        /** Lower than this it is a strip, and lower or narrower than these only the cover has room. */
        private const val STRIP = 100f
        private const val LOW = 36f
        private const val NARROW = 120f

        /** What a strip needs beside its cover for a key. */
        private const val ONE_KEY = 44f

        /** Between the cover and the words beside it, and how wide those have to be at the least. */
        private const val GAP = 16f
        private const val COLUMN = 112f

        /** What a cover leaves for the key beside it and for the words under it; where it would be smaller than that, a strip has a larger one. */
        private const val BESIDE = 40f
        private const val UNDER = 74f
        private const val SMALL_COVER = 48f

        /** What it leaves for the words with all the keys under them: in a part so wide, and if it is as large as that all the same. */
        private const val UNDER_KEYS = 118f
        private const val ROOMY = 220f
        private const val LARGE = 102f

        /** How large the signs of the keys are: in a strip, in a row, and the one in the middle. */
        private const val SMALL_SIGN = 24f
        private const val SIGN = 28f
        private const val LARGE_SIGN = 34f

        /** How far over the bottom the middle of a row of keys is. */
        private const val ROW = 15f

        /** From the last key of a strip to its end, from one to the next, and what a strip wants for its words before it gives up a key for them. */
        private const val EDGE = 20f
        private const val BETWEEN = 48f
        private const val WORDS = 96f

        /** And with less than this there are none: two or three letters and the dots are not a title. */
        private const val WORDS_LEAST = 72f

        /** Without a song they may go so much nearer to the one key that there is: so «riproduzione» is whole in three cells, right on the wallpaper. */
        private const val NEARER = 8f

        /** How much of a key a finger has: it is on each side of the middle of its sign. */
        const val FINGER = 48f
        private const val ICON = 64f
        private const val NOTE = 40f

        /** A note begins so far in from its square, more or less: it goes out by that. */
        private const val NOTE_IN = 4f

        /** In how much room for words «Android non lo permette ancora:» is one line, in letters of the usual size. */
        private const val SAID = 208f

        /** How large the letters are, and from the base of a line to that of the next, after one of the title and after one of what is under it. */
        const val TITLE = 16f
        const val SMALL = 13.5f
        const val LABEL = 12f
        const val STEP = 20.5f
        const val LINE = 17.5f

        /** How high a capital of the title is, and what goes under the line that it rests on. */
        private const val CAPS = 11.6f
        private const val TAIL = 3.6f

        /** Between the words and what is over them. */
        private const val OVER_WORDS = 8f

        /** The lines of a strip may go out of it by so much, over and under together: there the pane still goes on. */
        private const val SPILLS = 4.5f
    }
}

/** What is behind the words, the name of the app and the signs: in as many places as they may be in, or nothing for what is never there. */
class Grounds(val words: List<Rect>, val label: Rect?, val signs: List<Rect>)

/** The part laid out [at] this point of the widget. */
class Laid(val at: Offset, val layout: PlayingLayout)

/**
 * The part laid out in its [box] of a widget whose parts have so much [room], all in dp. It is never nearer than [edge] to where
 * the widget ends, whatever its box is: there it would touch the edge of a pane, or go beyond the line of the icons.
 */
fun laid(box: Rect, room: Size, edge: Float, letters: Float): Laid {
    val left = max(box.left, edge)
    val top = max(box.top, edge)
    val right = max(min(box.right, room.width - edge), left)
    val bottom = max(min(box.bottom, room.height - edge), top)
    return Laid(Offset(left, top), PlayingLayout(right - left, bottom - top, letters))
}
