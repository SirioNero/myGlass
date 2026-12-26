package io.github.sirionero.myglass.system

import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.huesApart
import io.github.sirionero.myglass.theme.isGrey
import io.github.sirionero.myglass.theme.seen
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Where myGlass's wallpaper is. */
enum class Place { Both, Home, Lock, None }

/**
 * What the phone's "Wallpaper & style" holds, as far as Android lets an app read it.
 *
 * @param fromWallpaper whether the colours come from a wallpaper and not from a colour picked there; null: not said
 * @param fromLock the wallpaper they come from is the lock screen's (Android 13 to 15)
 * @param style how the palette is built, in Android's own words (`TONAL_SPOT`, `VIBRANT`…); null: as it starts
 * @param seed the colour the palette is built from, when Android writes it
 */
data class PhoneStyle(val fromWallpaper: Boolean?, val fromLock: Boolean, val style: String?, val seed: Int?) {
    /** The colours hardly show: it is the way Android starts with, or a greyer one. */
    val faint: Boolean get() = style == null || style in FAINT
}

private const val KEY = "android.theme.customization."
private val KNOWN = listOf("color_source", "theme_style", "system_palette", "accent_color", "seed_color_list", "color_both", "color_index")
private val FAINT = setOf("TONAL_SPOT", "SPRITZ", "MONOCHROMATIC")

/**
 * Reads the setting `theme_customization_overlay_packages`. Null whenever it isn't what is expected: nothing, not
 * JSON, or JSON with none of the names known here. Then nothing is said about it, rather than guessed.
 */
fun readPhoneStyle(setting: String?): PhoneStyle? {
    val all = runCatching { Json.parseToJsonElement(setting.orEmpty()) as? JsonObject }.getOrNull() ?: return null
    if (KNOWN.none { KEY + it in all }) return null
    fun text(name: String) = (all[KEY + name] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() }
    val source = text("color_source")
    return PhoneStyle(
        fromWallpaper = when (source) {
            "preset" -> false
            "home_wallpaper", "lock_wallpaper" -> true
            else -> null
        },
        fromLock = source == "lock_wallpaper",
        style = text("theme_style")?.uppercase(),
        seed = text("system_palette")?.let(::hexToArgb),
    )
}

/** How far the colours myGlass gives have got. */
enum class Reach {
    /** The phone's palette is built from them. */
    InUse,

    /** The same, and they are about the ones Android has anyway. */
    AlmostStock,

    /** Android has them, and takes them when the screen is locked. */
    Arriving,

    /** The same, as far as can be told: the phone doesn't say where it takes its colours from. */
    Unsure,

    /** Another colour is chosen in "Wallpaper & style", and Android keeps it. */
    Other,

    /** Android takes them from the lock screen's wallpaper, which isn't myGlass's. */
    FromLock,

    /** There is no colour to give: Android builds nothing from a grey, and uses its own blue. */
    Grey,
}

/** The blue Android builds its palette from when it is given nothing it can use. */
private const val STOCK = 0xFF1B6EF3.toInt()

/** Hues this close are taken for the same colour, in degrees. Android's palettes keep the hue they are built from within a few. */
private const val SAME_HUE = 25.0
private const val STOCK_HUE = 12.0

/** A colour of the palette greyer than this says nothing of the hue it was built from. */
private const val TELLING = 4.0

/**
 * Whether the palette of the phone is the one built from the first of [colours], the ones myGlass gives.
 *
 * A guess, since Android tells no app which colour its palette comes from: [accent] and [neutral] are two colours
 * of the palette as it is now (`system_accent1_500` and `system_neutral2_500`), and one of them has the hue of the
 * colour the palette was built from in every way Android has of building it; the neutral one is a little off it
 * in some. Two colours of about the same hue can't be told apart, and don't need to be.
 *
 * Null when nothing can be said: the wallpaper isn't myGlass's, or the palette has no colour in it.
 */
fun reach(place: Place, colours: List<Int>, style: PhoneStyle?, accent: Int?, neutral: Int?): Reach? {
    val first = colours.firstOrNull() ?: return null
    if (place == Place.None) return null
    if (isGrey(first)) return Reach.Grey
    val hue = seen(first).hue
    val telling = listOfNotNull(accent, neutral).map(::seen).filter { it.chroma >= TELLING }
    if (telling.any { huesApart(it.hue, hue) <= SAME_HUE }) {
        return if (huesApart(hue, seen(STOCK).hue) <= STOCK_HUE) Reach.AlmostStock else Reach.InUse
    }
    // Android keeps the colour it has while it is still among the ones it is given.
    val kept = style?.seed?.let { seed -> colours.drop(1).any { it and 0xFFFFFF == seed and 0xFFFFFF } } == true
    return when {
        style?.fromWallpaper == false || kept -> Reach.Other
        style?.fromLock == true && place == Place.Home -> Reach.FromLock
        telling.isEmpty() || place == Place.Lock -> null
        style == null -> Reach.Unsure
        else -> Reach.Arriving
    }
}

/**
 * How many things there still are for the user to do, until myGlass is on the whole phone: be the Home, be behind it, and
 * give the colours. Not one of them is what Android does by itself, as taking new colours when the screen is next locked; nor
 * what the phone doesn't say for sure, nor what nobody can do, as getting colours out of a grey.
 */
fun toDo(isHome: Boolean, place: Place, reach: Reach?): Int =
    listOf(!isHome, place == Place.Lock || place == Place.None, reach == Reach.Other || reach == Reach.FromLock).count { it }

/**
 * Whether it can be said that all of it is in place: nothing is left to do, and the phone has told what became of the colours.
 * Where it doesn't say, or nothing can be told of them, neither is said.
 */
fun allSet(isHome: Boolean, place: Place, reach: Reach?): Boolean = toDo(isHome, place, reach) == 0 && reach != null && reach != Reach.Unsure

/** Whether there is something for the user to see to: what is left to do, or colours that the phone doesn't say it has taken. */
fun toSee(isHome: Boolean, place: Place, reach: Reach?): Boolean = toDo(isHome, place, reach) > 0 || reach == Reach.Unsure

/** Whether to say that the colours would show more in another variant of "Wallpaper & style". */
fun faint(place: Place, style: PhoneStyle?, reach: Reach?): Boolean =
    style != null && style.faint && style.fromWallpaper != false && (place == Place.Both || place == Place.Home) &&
        reach != Reach.Other && reach != Reach.FromLock && reach != Reach.Grey
