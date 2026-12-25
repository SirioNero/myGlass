package io.github.sirionero.myglass.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconInk
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.luminance
import io.github.sirionero.myglass.theme.writingOn
import kotlin.math.abs

/** A theme ready to draw with. */
@Immutable
class Theme(val look: GlassTheme, wallpaperLight: Float? = null) {
    val ink = colour(look.ink)
    val soft = ink.copy(alpha = 0.74f)
    val accent = colour(look.accent)
    val palette = look.palette.map(::colour).ifEmpty { listOf(accent) }

    /** Text on the accent colour. */
    val onAccent = Color(writingOn(hexToArgb(look.accent) ?: 0))

    /** Names of the apps, which lie on the wallpaper and not on glass: a photo may need the other colour. */
    val onWallpaper = when {
        wallpaperLight == null -> ink
        wallpaperLight > 0.58f -> Color(0xFF0E1A26)
        else -> Color(0xFFF6F8FA)
    }
    val wallpaperIsLight = onWallpaper.red < 0.5f

    /** Whether the wallpaper is the one the theme was drawn for, as it was drawn, and not a photo or one made darker. */
    val onItsOwn = wallpaperLight == null

    /** The colour of what is there to be read on: that of the glass, if the text is read on it ([GlassTheme.sheet]). */
    val sheet = Color(look.sheet)

    /** The ground of a page: that colour, with all but a hint of the blurred wallpaper hidden under it. */
    val plane = sheet.copy(alpha = GlassLook.PLANE)

    /** Whether that ground is a light one: then what Android draws over it, in its bars, is dark. */
    val planeIsLight = luminance(look.sheet) > 0.5f

    /** What is written right on the ground, and not on a button: the ink, but on the wallpaper a photo may need the other colour. */
    fun on(under: Under): Color = if (under == Under.Wallpaper) onWallpaper else ink

    /** The same for what says less: as much lighter as [soft] is. */
    fun softOn(under: Under): Color = on(under).copy(alpha = soft.alpha)

    /** "ink", "accent", "p1" or "#RRGGBB", as themes and widgets write them. */
    fun named(name: String): Color = when {
        name == "ink" -> ink
        name == "accent" -> accent
        name == "theme" -> colour(look.glass.tint)
        name.length == 2 && name[0] == 'p' && name[1].isDigit() -> palette[(name[1].digitToInt() - 1).coerceAtLeast(0) % palette.size]
        else -> hexToArgb(name)?.let { Color(it) } ?: ink
    }

    fun iconInk(app: String): Color = when (look.iconInk) {
        IconInk.Ink -> ink
        IconInk.Accent -> accent
        IconInk.Palette -> palette[abs(app.substringBefore('/').hashCode() % palette.size)]
    }

    private fun colour(hex: String) = Color(hexToArgb(hex) ?: 0xFF888888.toInt())
}

val LocalTheme = staticCompositionLocalOf<Theme> { error("No theme") }

val TextFont = FontFamily(
    Font(R.font.text_regular, FontWeight.Normal),
    Font(R.font.text_medium, FontWeight.Medium),
    Font(R.font.text_semibold, FontWeight.SemiBold),
)

/** For large text: finer details and tighter spacing. */
val DisplayFont = FontFamily(
    Font(R.font.display_thin, FontWeight.Thin),
    Font(R.font.display_light, FontWeight.Light),
    Font(R.font.display_regular, FontWeight.Normal),
    Font(R.font.display_semibold, FontWeight.SemiBold),
    Font(R.font.display_bold, FontWeight.Bold),
)

object Type {
    val Title = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = (-0.4).sp)

    /** The title of a part of a page: a real step between the title of the page and that of a group. */
    val Section = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, letterSpacing = (-0.3).sp)
    val Head = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    val Body = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Normal, fontSize = 16.sp)
    val Small = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Normal, fontSize = 13.5.sp, lineHeight = 18.sp)
    val Label = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Medium, fontSize = 12.sp)
}
