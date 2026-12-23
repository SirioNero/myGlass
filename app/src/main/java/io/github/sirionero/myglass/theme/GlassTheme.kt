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

/** How the panes are made. Every value but the colours goes from 0 to about 1. */
@Serializable
data class GlassLook(
    val tint: String = "#FFFFFF",
    /** How much the tint covers what is behind the pane. */
    val cover: Float = 0.30f,
    /** 0 = clear, 1 = frosted. */
    val frost: Float = 0.88f,
    /** Saturation of what shows through; 1 leaves it as it is. */
    val vivid: Float = 1.35f,
    /** Light and shade on the bevel. */
    val relief: Float = 0.75f,
    /** The bright line along the edge. */
    val rim: Float = 0.8f,
    /** How much the bevel bends what is behind it. */
    val bend: Float = 1f,
    /** How much the bevel separates the colours. */
    val split: Float = 0.05f,
    /** 2 = circular corners; higher = the curve starts earlier. */
    val corner: Float = 2.6f,
    val shadow: String = "#000000",
    val shade: Float = 0.4f,
)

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
    /** Colours for the drawings of glass icons and for widgets (p1, p2, ...). */
    val palette: List<String> = emptyList(),
    /** Up to three colours Android builds the palette of the whole phone from, unless the user chose their own ([systemColours]). */
    val system: List<String> = emptyList(),
    val icons: IconLook = IconLook.Colour,
    /** What glass icons are drawn with. */
    val iconInk: IconInk = IconInk.Ink,
    val glass: GlassLook = GlassLook(),
) {
    fun label(language: String): String = name[language] ?: name["en"] ?: name.values.firstOrNull() ?: id

    /** Null when it can be used, otherwise what is wrong with it. */
    fun problem(): String? = when {
        id.isBlank() -> "id is empty"
        name.isEmpty() -> "name is empty"
        else -> (listOf(ink, accent, glass.tint, glass.shadow) + palette + system)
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

fun GlassTheme.tuned(by: Tuning): GlassTheme {
    if (by.isNeutral) return this
    return copy(
        accent = by.accent?.takeIf { hexToArgb(it) != null } ?: accent,
        glass = glass.copy(
            cover = around(by.clear, maxOf(0.86f, glass.cover), glass.cover, 0f),
            frost = around(by.frost, 0f, glass.frost, 1f),
            relief = around(by.relief, 0f, glass.relief, glass.relief * 1.9f),
            rim = around(by.relief, glass.rim * 0.35f, glass.rim, minOf(glass.rim * 1.5f, 1f)),
            bend = around(by.relief, 0f, glass.bend, glass.bend * 1.6f),
        ),
    )
}
