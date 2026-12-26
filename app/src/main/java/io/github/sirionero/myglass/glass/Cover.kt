package io.github.sirionero.myglass.glass

import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.photoPlate
import io.github.sirionero.myglass.theme.tuned
import io.github.sirionero.myglass.theme.turnedPlates
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** How much the text of a theme has to stand out from its glass, as WCAG counts it: from 1, not at all, to 21, black on white. */
private const val TEXT = 4.5f

/** The same for its accent: as little as the themes of myGlass get to over the wallpapers they were drawn with. */
private const val ACCENT = 2.1f

/** A colour that hardly stands out from the glass alone, one the user chose maybe, has to keep only so much of that. */
private const val KEPT = 0.6f

/**
 * A light glass, with dark text on it, is still a light one over a dark picture if, where the picture is darkest, it
 * has this much of the brightness of its own colour. It can be read on long before, and there it is a grey: milk in
 * water.
 */
private const val LIGHT = 0.85f

/** A picture is a dark one from here down, */
private const val DARK = 0.2f

/** and not at all from here up: over one in between the glass has that much less to keep. */
private const val MIDDLE = 0.5f

/**
 * Where the slider of the transparency ([Tuning.clear]) is for the glass of this theme over a picture that goes from so
 * dark to so bright ([lights]): one of two places, and none between them. In the middle, the theme as it was drawn, as
 * long as its glass is glass of its own colour there, with words that can be read on it, where the picture is farthest
 * from that colour. Else at its end, where a pane is a sheet that hides all but a hint of the picture
 * ([io.github.sirionero.myglass.theme.GlassLook.PLANE]): glass that covers as much as it just takes to be read on is a
 * grey halfway, neither glass nor its colour.
 */
fun GlassTheme.clearOver(picture: ClosedFloatingPointRange<Float>): Float {
    val tint = brightness(hexToArgb(glass.tint) ?: 0)

    /** How bright a pane is, as the theme was drawn, with this behind it. */
    fun pane(behind: Float) = behind + (tint - behind) * glass.cover
    fun reads(colour: String, enough: Float): Boolean {
        val writing = brightness(hexToArgb(colour) ?: 0)
        // Where it is lost first: a dark one where the picture is dark, a light one where it is bright.
        val behind = if (writing < tint) picture.start else picture.endInclusive
        return contrast(pane(behind), writing) >= min(enough, contrast(tint, writing) * KEPT)
    }
    val text = brightness(hexToArgb(ink) ?: 0)
    val own = when {
        // Pale text on a pale glass, or dark on dark: there is no light glass to keep, nor a dark one.
        contrast(tint, text) < TEXT -> true
        // A light glass is one with dark text, that is read on it as such: seen where the picture is darkest.
        tint > text -> pane(picture.start) >= least(tint, picture.start)
        // A dark one is the same thing in a mirror: seen where the picture is brightest.
        else -> 1f - pane(picture.endInclusive) >= least(1f - tint, 1f - picture.endInclusive)
    }
    return if (own && reads(ink, TEXT) && reads(accent, ACCENT)) Tuning().clear else 0f
}

/**
 * How bright a light glass of this colour is at least, where the picture behind it is [darkest], to be still a light
 * glass: [LIGHT] of its colour over a dark picture, less and less up to one that isn't dark at all, which asks only
 * that it is no darker for the glass. And never more than its colour: over a picture lighter than the glass, which
 * can only be as light as it is, that would be asked in vain.
 */
private fun least(tint: Float, darkest: Float): Float =
    min(tint, darkest + (tint * LIGHT - darkest) * ((MIDDLE - darkest) / (MIDDLE - DARK)).coerceIn(0f, 1f))

/**
 * From how dark to how bright a picture is ([brightness]), but for a tenth of it at each end: a lamp or a shadow isn't the
 * picture. Under one thing that is to be read on it less is left [out], one point in so many: there every point counts.
 */
fun lights(pixels: IntArray, out: Int = 10): ClosedFloatingPointRange<Float> = lightsOf(FloatArray(pixels.size) { brightness(pixels[it]) }, out)

/** The same for points that are known by how bright they are, and are put in order here. */
fun lightsOf(points: FloatArray, out: Int = 10): ClosedFloatingPointRange<Float> {
    points.sort()
    val gone = points.size / out
    return points[gone]..points[points.size - 1 - gone]
}

/** What a picture has in it is about this root of the light it gives. */
private const val GAMMA = 2.2f

/** How bright a colour is, from 0 to 1: the grey that gives as much light, a number like those that the glass mixes. */
fun brightness(argb: Int): Float {
    fun light(shift: Int) = ((argb shr shift and 0xFF) / 255f).pow(GAMMA)
    return (0.2126f * light(16) + 0.7152f * light(8) + 0.0722f * light(0)).pow(1 / GAMMA)
}

/** How much two greys stand out from each other, from 1 to 21. */
fun contrast(one: Float, other: Float): Float {
    val a = one.pow(GAMMA) + 0.05f
    val b = other.pow(GAMMA) + 0.05f
    return max(a, b) / min(a, b)
}

/** What isn't small writing has to stand out this much from what is behind it: large writing, a ring, a bar, the hands of a dial. */
private const val SIGN = 3f

/** Writing is large from this body on, in dp, */
private const val LARGE = 24f

/** or from this one if it is as heavy as this. */
private const val LARGE_HEAVY = 19f
private const val HEAVY = 700

/** The two colours of what is written on a wallpaper and not on glass, as the names of the apps are: on a light one, */
const val ON_LIGHT = 0xFF0E1A26.toInt()

/** and on a dark one. */
const val ON_DARK = 0xFFF6F8FA.toInt()

/**
 * One thing that a widget draws, for [bare] to say whether it is read where it is.
 *
 * @param under from how dark to how bright the wallpaper is under what it covers of its box, as it is seen: [lights], with a fiftieth left out
 * @param colour its colour, or null for the colour of the text: then it takes the one that is read there
 * @param accent whether that colour is the accent of the theme
 * @param body how large writing is laid out, in dp
 * @param soft the wallpaper there as a pane shows it, blurred: [lights] of the copy that the glass has
 * @param stays whether it is in that colour wherever it is, and never in that of the text because that one is read better
 */
class Mark(
    val kind: Kind,
    val under: ClosedFloatingPointRange<Float>,
    val colour: Int? = null,
    val accent: Boolean = false,
    val alpha: Float = 1f,
    val body: Float = 0f,
    val weight: Int = 400,
    val soft: ClosedFloatingPointRange<Float> = under,
    val stays: Boolean = false,
) {
    enum class Kind {
        /** Read letter by letter. */
        Writing,

        /** Seen at a glance: a ring, a bar, a shape, the hands of a dial. */
        Sign,

        /** Nothing to read: a photo, an icon, a glass of its own. */
        Aside,

        /** Something nobody said how to tell: it asks for the pane. */
        Unknown,
    }

    /** Writing in the accent: the same on all the Home, so it may have to take the colour of the text for another widget's sake. */
    val accented: Boolean get() = accent && kind == Kind.Writing && !stays

    /** How much it has to stand out from what is behind it. */
    val enough: Float get() = if (kind == Kind.Writing && body < LARGE && (body < LARGE_HEAVY || weight < HEAVY)) TEXT else SIGN

    /** The same on a pane of a colour as bright as [tint] that covers this much, counted as [clearOver] counts it, where it is laid out [smaller]. */
    fun on(tint: Float, cover: Float, smaller: Float = 1f): Mark {
        fun pane(behind: Float) = behind + (tint - behind) * cover
        return Mark(kind, pane(soft.start)..pane(soft.endInclusive), colour, accent, alpha, body * smaller, weight, soft, stays)
    }

    /** The same in another [accent], if it is in that of the theme and not there to go with something else in the widget. */
    fun turned(accent: Int): Mark = if (this.accent && !stays) Mark(kind, under, accent, true, alpha, body, weight, soft) else this
}

/**
 * What [bare] says of a widget: whether all of it [reads] with only the wallpaper behind, the colour that its text takes
 * there ([ink]), and for each part whether it has [kept] a colour of its own.
 */
class Bare(val reads: Boolean, val ink: Int, val kept: List<Boolean>)

/** Whether a colour is one of the light ones, which are read on something dark. */
fun isLight(argb: Int): Boolean = brightness(argb) >= MIDDLE

/** Whether each part of these is in its own colour, read or not: one that [stays][Mark.stays], and all of them where they tell one thing from another. */
private fun own(marks: List<Mark>): List<Boolean> {
    val told = marks.mapNotNull { mark -> mark.colour.takeIf { mark.kind != Mark.Kind.Aside && !mark.accented && !mark.stays } }.distinct().size > 1
    return marks.map { it.colour != null && (it.stays || told && !it.accented) }
}

/**
 * By how much the part of a widget that is read worst passes what it has to, with its text in this [ink]: 1 is just
 * enough. Of all its parts, or only of those that have a say in that colour, being [written] in it.
 */
private fun least(marks: List<Mark>, ink: Int, written: Boolean = false): Float = own(marks).zip(marks).minOfOrNull { (own, mark) ->
    when {
        mark.kind == Mark.Kind.Aside || written && (own || mark.kind == Mark.Kind.Unknown) -> Float.MAX_VALUE
        mark.kind == Mark.Kind.Unknown -> 0f
        else -> {
            val inText = apart(brightness(ink), mark.alpha, mark.under) / mark.enough
            val inIts = mark.colour?.let { apart(brightness(it), mark.alpha, mark.under) / mark.enough }
            if (inIts == null || mark.accented) inText else if (own) inIts else max(inIts, inText)
        }
    }
} ?: Float.MAX_VALUE

/**
 * What a widget is written in on the wallpaper, one colour for all of it, of two: that of the [names] of the apps, which
 * lie on it as it does, or the other one. The one that all of it is read in, and of two that do, the first; where neither
 * does, the one in which what is read worst is read better.
 */
private fun inkOver(marks: List<Mark>, names: Int): Int {
    val other = if (isLight(names)) ON_LIGHT else ON_DARK
    val first = least(marks, names, written = true)
    return if (first >= 1f || first >= least(marks, other, written = true)) names else other
}

/**
 * Whether a widget can do without a pane where it is, with its text in the colour that is read there ([inkOver]). A part
 * with a colour of its own keeps it where that is read, and takes the colour of the text where it isn't;
 * but where there are more of these colours they tell one thing from another, as those of three rings do: each stays,
 * and has to be read as it is, as one that [stays][Mark.stays] anyway has to. One thing that isn't read, or that nobody
 * can tell, and the widget asks for its pane, whatever it had until now: nothing of this moves by itself, so it can't
 * come and go, and the same Home is the same after a change of theme and back, and after a restart.
 */
fun bare(marks: List<Mark>, names: Int): Bare = written(marks, inkOver(marks, names))

/** The same with its text in this [ink], whichever is read better: how it is on what is behind these [marks]. */
fun written(marks: List<Mark>, ink: Int): Bare {
    val kept = own(marks).zip(marks) { own, mark ->
        mark.colour != null && (mark.kind == Mark.Kind.Aside || own || apart(brightness(mark.colour), mark.alpha, mark.under) >= mark.enough)
    }
    return Bare(least(marks, ink) >= 1f, ink, kept)
}

/** How much a pane that is [inked] covers at the most, in hundredths, and in which steps it comes to that. */
private const val MOST_INKED = 85
private const val INKED_BY = 5

/** What is on it is read by this much more than it has to: half a photo shows through a veil, and nobody drew the two together. */
private const val SPARE = 1.1f

/**
 * How much a pane covers that is of a colour as bright as [tint], and not of the glass of the theme, where what is on it is
 * written in this [ink], that of the wallpaper: as little as it takes. Null when a colour that has to stay as it is, as
 * those of three rings, isn't read on it however much it covers: those were drawn for the glass of the theme.
 *
 * @param from how much it covers at the least: under a widget as much as all that is glass on that Home ([veilOver])
 */
fun inked(marks: List<Mark>, ink: Int, tint: Float, smaller: Float = 1f, from: Float): Float? {
    fun reads(cover: Float) = least(marks.map { it.on(tint, cover, smaller) }, ink)
    val first = (from * 100).roundToInt()
    val covers = (first..max(first, MOST_INKED) step INKED_BY).map { it / 100f }
    return covers.firstOrNull { reads(it) >= SPARE } ?: covers.last().takeIf { reads(it) >= 1f }
}

/** How much the veil of a Home covers at the least, in hundredths: there are several things on it, and thick ones are as many dark plates. */
private const val THINNEST = 30

/** What says less is written on that veil with so much of its colour: as pale as it is on the glass of a theme, it would ask for a thicker one. */
const val PALER = 0.86f

/**
 * Of a wallpaper that is behind a Home so little is left out at each end, one point in so many ([lights]), for whoever says
 * how its veil is: a lamp in a dark photo, a candle or the moon, isn't the photo, but it may be right behind the word
 * «Cerca». With a tenth of it left out the veil didn't know of a lamp as large as the dock, and white was written on it.
 */
const val GLEAM = 100

/**
 * What all that is glass on a Home is made of where that isn't the glass of the theme ([veilOver]): of this [tint], and
 * covering so much.
 *
 * @param turned whether the names of the apps are read there in a colour of the other side than the text of the theme
 */
data class Veil(val tint: Int, val cover: Float, val turned: Boolean)

/**
 * The one veil that there is on a Home over a [picture] that isn't the wallpaper of this theme, a photo or its own made
 * darker, where the glass of the theme can't be what lies there. All that does, the dock and the way into search, the
 * folders, the field over the apps and what is found, and the pane that comes under a widget ([inked]), is that veil with
 * the writing of the [names] of the apps on it, one colour for all of the Home. Which one, there are two cases:
 *
 * - the names are of the other side than the text of the theme, white over a dark photo with a light theme, or dark over a
 *   light one with a dark theme. The Home is turned: the glass of the theme would be the brightest thing on it, or the
 *   darkest, with its own colours turned around. The veil is of the colour of the text.
 * - they are of the same side, but the glass that the theme was drawn with isn't read on all of that picture ([clearOver]):
 *   that of a dark theme over a dusk with some light in it. A sheet of it under each thing would be as many slabs of slate.
 *   The veil is of the colour that its pages lie on ([GlassTheme.page]): of those it has it is the farthest from its text,
 *   and the one that covers least.
 *
 * It covers as little as it takes to read small writing on it, the [PALER] too, on the darkest and on the brightest of that
 * picture, and is a sheet where nothing less is enough. That is of all but a hundredth of it at each end ([GLEAM]): right on a
 * light as small as that a word is still read less well than it should. And in the place of the glass of the theme it covers
 * no less than that: one drawn as paper stays paper.
 *
 * Null where the glass of the theme stays. To be asked of the theme as it was drawn, wherever the user has the slider.
 */
fun GlassTheme.veilOver(picture: ClosedFloatingPointRange<Float>, names: Int): Veil? {
    val text = hexToArgb(ink) ?: 0
    val turned = isLight(names) != isLight(text)
    // A glass that is like the text of its theme is let be by [clearOver]: more of it would do nothing for that. A veil does.
    val read = least(listOf(Mark(Mark.Kind.Writing, picture).on(brightness(hexToArgb(glass.tint) ?: 0), glass.cover)), text) >= 1f
    if (!turned && read && clearOver(picture) > 0f) return null
    val tint = if (turned) text else page
    val cover = inked(listOf(Mark(Mark.Kind.Writing, picture, alpha = PALER)), names, brightness(tint), from = THINNEST / 100f) ?: GlassLook.PLANE
    return Veil(tint, if (turned) cover else max(cover, glass.cover), turned)
}

/** How deep the shadow of a pane is at the most over a photo: as deep as a light theme has it. */
private const val OVER_PHOTO = 0.12f

/**
 * This theme over a picture that it wasn't drawn for, a photo or its own wallpaper made darker, before anybody asks how much
 * of its glass is read there. Its shadow is black: one of the blue that a light theme casts on its light wallpaper would be a
 * glow on a dark photo. And it is no deeper than [OVER_PHOTO]: a dark theme has one that is seen on its nearly black
 * wallpaper, and around every pane on a photo with some light in it nearly a third of that light would be gone. What its old
 * icons lie on is no longer of the colour of that wallpaper either ([photoPlate]).
 */
fun GlassTheme.overPhoto(): GlassTheme =
    copy(iconPlate = photoPlate, glass = glass.copy(shadow = "#000000", shade = min(glass.shade, OVER_PHOTO)))

/** How much shadow there is at the most on a Home that has a veil and is light. */
private const val BY_DAY = 0.08f

/**
 * How much of the thread of light there is at the least all around the veil of a Home that is dark: over a photo that is
 * nearly black that veil is as dark as the photo, and a closed folder is told from it by this line alone.
 */
private const val LINED = 0.30f

/**
 * And as much more of it as it takes to see this much of it, for a theme whose whole thread is fainter ([GlassLook.rim]): as
 * much as the light one has with that, or what is on the Home would have a finer line in the evening than by day.
 */
private const val LINE_SEEN = 0.255f

/**
 * This theme as what lies on a Home with this [veil] is drawn with: the glass is the veil, and the text is of the colour of
 * the [names]. Its accent stays if a sign in it is seen there, wherever on that [picture], and else is of the colour of the
 * names too; on a turned Home it is the one that the theme has for that ([GlassTheme.turnedAccent]), if it has one. Its shadow
 * is that of any theme over a picture that isn't its own ([overPhoto]), and over a light one it is fainter ([BY_DAY]), or by day
 * the shadows would be what is seen first. And over a dark one its line is seen all around, as much of it in every theme
 * ([LINED], [LINE_SEEN]). The old icons have another plate only where the Home is turned.
 *
 * All that shows through is blurred: a theme lets a little of its own wallpaper through as it is, which has no lines, and of a
 * photo the edge of a roof or a branch would run under the names of the dock.
 */
fun GlassTheme.veiled(picture: ClosedFloatingPointRange<Float>, names: Int, veil: Veil): GlassTheme {
    val accent = turnedAccent.takeIf { veil.turned } ?: accent
    val sign = Mark(Mark.Kind.Sign, picture, hexToArgb(accent) ?: 0, stays = true).on(brightness(veil.tint), veil.cover)
    val light = isLight(names)
    return copy(
        dark = light,
        ink = argbToHex(names),
        accent = if (least(listOf(sign), names) >= 1f) accent else argbToHex(names),
        iconPlate = if (veil.turned) argbToHex(turnedPlates.usual) else iconPlate,
        glass = glass.copy(
            tint = argbToHex(veil.tint),
            cover = veil.cover,
            frost = 1f,
            outline = if (light) maxOf(glass.outline, LINED, LINE_SEEN / glass.rim).coerceAtMost(1f) else glass.outline,
            shade = if (light) glass.shade else minOf(glass.shade, BY_DAY),
        ),
    )
}

/** How dark it gets behind the search alone, for what is there to stand out: over a wallpaper that is written on in white, */
private const val BEHIND = 0.34f

/** over a light one, which with more than this would only be grey, */
private const val BEHIND_BY_DAY = 0.08f

/** and over one that the veil of the Home takes a good part of the light from already. */
private const val BEHIND_A_LITTLE = 0.12f

/**
 * How dark it gets behind the search alone, once it is open. The wallpaper says it and not the theme, which can have a photo
 * of the other kind behind it: whether it is a [light] one. And where the Home has a [Veil] so does that, which the search lies
 * on too: it covers this much of the photo ([veil], null where that is glass of the theme) and is as bright as its [tint].
 * Veil and black both take from the light of the photo, and where the one takes as much as the other they are one tone, and
 * nothing is seen of the search but its thread of light. Of a photo that is nearly black a veil takes hardly any: it is seen
 * there because the photo gets darker than it. Of a dusk it takes a third or more, and is seen as the darker of the two, with
 * only a little black behind it. Nothing between the two: a fifth of black is too little for the one, and too much for the other.
 *
 * It is what most of the photo is like that counts, the grey that [half] of it is darker than. How much the veil covers doesn't
 * say it: a night with a lamp in it has a thick one, for what is written right on the lamp, and is nearly black all the same.
 */
fun darkBehind(light: Boolean, half: Float, veil: Float?, tint: Float): Float = when {
    light -> BEHIND_BY_DAY
    veil != null && veil * (half - tint) > half * (BEHIND + BEHIND_A_LITTLE) / 2 -> BEHIND_A_LITTLE
    else -> BEHIND
}

/**
 * Whether what a widget writes in the accent is read as such: on the wallpaper alone with [cover] null, or on a pane of
 * a colour as bright as [tint] that covers this much, counted as [clearOver] counts the glass of a theme.
 */
fun accentReads(marks: List<Mark>, tint: Float, cover: Float?): Boolean = marks.all { mark ->
    if (!mark.accented || mark.colour == null) return@all true
    val behind = if (cover == null) mark.under else mark.on(tint, cover).under
    apart(brightness(mark.colour), mark.alpha, behind) >= TEXT
}

/** How much light there is around dark letters right on a photo. This hint of it where they are read by themselves: more would be a mist around every name of a light Home, */
private const val HINT = 0.3f

/** and this much where they aren't: with it, as near to them as that hint is, they are read on a dark wood too. */
private const val GLOW = 0.8f

/**
 * How much light there is around the names of the apps, where they are dark [letters] right on the wallpaper. A photo that is light as
 * a whole may have something dark in it, and there they aren't read by themselves: how dark it is says it, the [darkest] of the photo
 * with a tenth of it left out ([lights]), or null for the wallpaper that a theme was drawn for. It is the same for all the names of a
 * Home: one with more light around it than the one beside it would be seen first.
 */
fun lightAround(letters: Int, darkest: Float?): Float = if (darkest == null || contrast(brightness(letters), darkest) >= TEXT) HINT else GLOW

/** Less than this a thin line is lost on what is behind it. A little less than a sign should have is not worth another colour around one widget alone. */
private const val LOST = 2f

/**
 * Whether a thin line right on a photo is in the [accent] of the theme, or else in the colour of the [names] of the apps:
 * told by how light the photo is on the [whole], and [under] what the line goes around. One of the two comes first, so that
 * the line is the same around every widget of a Home: the accent, if on the photo as a whole it is seen as a sign has to
 * be, or else the other. Only where that one is [LOST], and the other less, it is the second.
 */
fun accentLines(accent: Int, names: Int, whole: Float, under: Float): Boolean {
    fun seen(colour: Int, behind: Float) = contrast(brightness(colour), behind)
    val first = seen(accent, whole) >= SIGN
    val here = seen(accent, under)
    val other = seen(names, under)
    return if (first) here >= LOST || here >= other else other < LOST && here > other
}

/**
 * The same for a line on the pane of a widget, which its file may have in any colour, the [accent] itself: null where that is
 * seen on it as a sign has to be, or else the colour that is farther from the pane, of the two that the names of the apps can
 * have. How bright it is there its [tint] says, as far as it [cover]s what is [under] it.
 */
fun lineOn(tint: Int, cover: Float, under: Float, accent: Int): Int? {
    val behind = under + (brightness(tint) - under) * cover
    fun seen(colour: Int) = contrast(brightness(colour), behind)
    return if (seen(accent) >= SIGN) null else listOf(ON_LIGHT, ON_DARK).maxBy(::seen)
}

/**
 * How much the pane of a theme covers when it comes under a widget that can't do without, where the wallpaper goes from
 * so dark to so bright: what [clearOver] says there, the glass that was drawn or a sheet.
 */
fun GlassTheme.coverOver(picture: ClosedFloatingPointRange<Float>): Float = tuned(Tuning(clear = clearOver(picture))).glass.cover

/** The least that a colour this bright, drawn this opaque, stands out from anything as bright as what is [behind] it. */
private fun apart(colour: Float, alpha: Float, behind: ClosedFloatingPointRange<Float>): Float {
    if (colour in behind) return 1f
    fun over(grey: Float) = contrast(grey + (colour - grey) * alpha, grey)
    return min(over(behind.start), over(behind.endInclusive))
}
