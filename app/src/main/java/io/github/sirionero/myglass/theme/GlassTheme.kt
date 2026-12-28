package io.github.sirionero.myglass.theme

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Reads and writes themes, widgets and settings: tolerant when reading, readable when writing. */
val GlassJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
    prettyPrint = true
    coerceInputValues = true
}

@Serializable
enum class IconLook {
    /** The app's own icon, with a lit edge. */
    @SerialName("colour") Colour,

    /** Only the icon's drawing, on a pane of glass. */
    @SerialName("glass") Glass,
}

@Serializable
enum class IconInk {
    @SerialName("ink") Ink,
    @SerialName("accent") Accent,

    /** One of the palette's colours for each app. */
    @SerialName("palette") Palette,
}

/**
 * How the panes are made. Every value but the colours goes from 0 to about 1. With none of them said a pane is a thin
 * sheet: the same all over, a thread of light on its edge, a wide and faint shadow.
 */
@Serializable
data class GlassLook(
    val tint: String = "#FFFFFF",
    /** How much the tint covers what is behind the pane. */
    val cover: Float = 0.30f,
    /** 0 = clear, 1 = frosted. */
    val frost: Float = 0.88f,
    /** Saturation of what shows through; 1 leaves it as it is. */
    val vivid: Float = 1.35f,
    /** How deep the edge is: its width, and the light and shade on it. 0 = a flat sheet, [DEEP] and more = a bevel. */
    val relief: Float = 0.12f,
    /** The thread of light along the edge, on the side the light comes from. */
    val rim: Float = 0.7f,
    /** How much of that thread there is all around, on the sides away from the light too. */
    val outline: Float = 0.08f,
    /** How much the edge bends what is behind it. */
    val bend: Float = 1f,
    /** How much the edge separates the colours. */
    val split: Float = 0.05f,
    /** 2 = circular corners; higher = the curve starts earlier. */
    val corner: Float = 2.6f,
    val shadow: String = "#000000",
    val shade: Float = 0.14f,
) {
    companion object {
        /** A relief this deep has the whole bevel of its pane; the themes of myGlass, which are sheets, have much less. */
        const val DEEP = 0.75f

        /**
         * How much the tint covers where the glass is no pane but a plane, with all but a hint of the wallpaper hidden
         * under it: the ground of a page, which is there to be read and chosen on, and no slider moves it. A pane is
         * the same sheet where the slider of the transparency ends, and over a photo that leaves it no glass to be
         * (`clearOver`).
         */
        const val PLANE = 0.92f

        /**
         * How much the ink covers of a plane, or of a pane, where there is something on it that can be pushed or written
         * in, or an icon that has glass elsewhere: flat, and no more than a hint.
         */
        const val QUIET = 0.09f

        /**
         * How much of the shadow of a pane there is under a small one, which is what an icon or a closed folder has, and
         * under an icon that is a picture: they lie near the wallpaper, and many side by side.
         */
        const val SMALL = 0.5f
    }
}

/** How much small text has to stand out from what it is written on, as WCAG counts it. */
private const val READ = 4.5

/** A theme is one JSON file in assets/themes, or one the user shares: see docs/THEMES.md. */
@Serializable
data class GlassTheme(
    val id: String,
    /** By language code; "en" is the one used when the phone's language is missing. */
    val name: Map<String, String>,
    val dark: Boolean,
    /** A file in assets/wallpapers. */
    val wallpaper: String,
    /** Text and drawings. */
    val ink: String,
    val accent: String,
    /**
     * The accent on a Home that is turned, whose writing is of the other side than [ink]: that of a light theme is as a rule too
     * dark to be seen over a dark photo. Without it, what isn't seen there in the [accent] is in the colour of the writing.
     */
    val turnedAccent: String? = null,
    /** What the pages lie on, for a theme whose night is darker than its glass. Without it, the colour of the glass ([page]). */
    val plane: String? = null,
    /** Colours for the drawings of glass icons and for widgets (p1, p2, ...). */
    val palette: List<String> = emptyList(),
    /**
     * The colour of a light that is on, in the things of a house: its gold. Without it, that of the [palette] or the [accent]
     * whose hue is the nearest to gold. Either way made lighter or darker, of its hue, to stand out where it lies (ui/Lamp.kt).
     */
    val lamp: String? = null,
    /**
     * The colour of what is over, among the events that are found: «Passato» over the title of the card. Without it, an orange.
     * Either way made lighter or darker, of its hue, to be read where it lies (ui/PastTint.kt).
     */
    val past: String? = null,
    /** Up to three colours Android builds the palette of the whole phone from, unless the user chose their own ([systemColours]). */
    val system: List<String> = emptyList(),
    val icons: IconLook = IconLook.Colour,
    /** What glass icons are drawn with. */
    val iconInk: IconInk = IconInk.Ink,
    /**
     * Which of their two plates the old icons try first, by whether this colour is light: what they lie on is their own, of the
     * colour of their drawing ([ownPlates]). Null for the side of the theme ([iconPlates]). The themes of myGlass don't say it; a
     * file made for a myGlass of before may.
     */
    @SerialName("plate") val iconPlate: String? = null,
    val glass: GlassLook = GlassLook(),
) {
    fun label(language: String): String = name[language] ?: name["en"] ?: name.values.firstOrNull() ?: id

    /**
     * The colour of what is there to be read on, with all but a hint of the wallpaper hidden: a menu, a question, a page
     * whose theme gives it no colour of its own ([page]). It is that of the glass, which the text is read on. But a glass
     * that lets nearly everything through can be of any colour, white under white text too, as that of a dark theme that
     * doesn't say: then it is nearly black or white, the one of the two that the text stands out from.
     */
    val sheet: Int
        get() {
            val text = hexToArgb(ink) ?: 0
            return hexToArgb(glass.tint)?.takeIf { contrast(text, it) >= READ } ?: writingOn(text)
        }

    /** The colour of the plane that the pages lie on: the theme's own for it, if the text is read there, else that of the [sheet]. */
    val page: Int get() = plane?.let(::hexToArgb)?.takeIf { contrast(hexToArgb(ink) ?: 0, it) >= READ } ?: sheet

    /**
     * The colour of what comes over a page or over the Home, is read there and goes: a menu, a question, an open folder, what
     * is found. Half way from the [page] to the [sheet]: over a night the glass of a dark theme, with nothing of the wallpaper
     * in it, is a slab of slate. Where those two are one, as in every light theme, it is that one.
     */
    val floating: Int
        get() {
            val page = page
            val sheet = sheet
            fun half(shift: Int) = ((page shr shift and 0xFF) + (sheet shr shift and 0xFF)) / 2 shl shift
            val between = (0xFF shl 24) or half(16) or half(8) or half(0)
            return between.takeIf { contrast(hexToArgb(ink) ?: 0, it) >= READ } ?: sheet
        }

    /** Null when it can be used, otherwise what is wrong with it. */
    fun problem(): String? = when {
        id.isBlank() -> "id is empty"
        name.isEmpty() -> "name is empty"
        else -> (listOfNotNull(ink, accent, turnedAccent, plane, iconPlate, lamp, past, glass.tint, glass.shadow) + palette + system)
            .firstOrNull { hexToArgb(it) == null }
            ?.let { "$it is not a colour" }
    }
}

/** The user's three sliders over a theme: 0.5 leaves the theme as it was drawn. */
@Serializable
data class Tuning(
    val clear: Float = 0.5f,
    val frost: Float = 0.5f,
    val relief: Float = 0.5f,
    /** A colour instead of the theme's accent. */
    val accent: String? = null,
) {
    val isNeutral: Boolean get() = this == Tuning()
}

private fun around(value: Float, low: Float, middle: Float, high: Float): Float {
    val v = value.coerceIn(0f, 1f)
    return if (v <= 0.5f) low + (middle - low) * (v / 0.5f) else middle + (high - middle) * ((v - 0.5f) / 0.5f)
}

/** What the slider of the relief adds at its end to the relief of a theme: a sheet becomes a pane with a deep bevel. */
private const val DEEPER = 1.2f

fun GlassTheme.tuned(by: Tuning): GlassTheme {
    if (by.isNeutral) return this
    val chosen = by.accent?.takeIf { hexToArgb(it) != null }
    return copy(
        accent = chosen ?: accent,
        // The one that the user has chosen is theirs on any Home.
        turnedAccent = turnedAccent.takeIf { chosen == null },
        glass = glass.copy(
            cover = around(by.clear, maxOf(GlassLook.PLANE, glass.cover), glass.cover, 0f),
            frost = around(by.frost, 0f, glass.frost, 1f),
            relief = around(by.relief, 0f, glass.relief, glass.relief + DEEPER),
            rim = around(by.relief, glass.rim * 0.35f, glass.rim, minOf(glass.rim * 1.5f, 1f)),
            bend = around(by.relief, 0f, glass.bend, glass.bend * 1.6f),
        ),
    )
}

/** How much the glass of a theme covers as its file has it, among all [of these][this]: [look] is as the user's sliders make it. */
fun List<GlassTheme>.coverOf(look: GlassTheme): Float = (firstOrNull { it.id == look.id } ?: look).glass.cover
