package io.github.sirionero.myglass.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.glass.PALER
import io.github.sirionero.myglass.glass.Pane
import io.github.sirionero.myglass.glass.Veil
import io.github.sirionero.myglass.glass.brightness
import io.github.sirionero.myglass.glass.lightAround
import io.github.sirionero.myglass.glass.veilOver
import io.github.sirionero.myglass.glass.veiled
import io.github.sirionero.myglass.theme.GlassLook
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconInk
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.argbToHex
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.iconPlates
import io.github.sirionero.myglass.theme.luminance
import io.github.sirionero.myglass.theme.tuned
import io.github.sirionero.myglass.theme.writingOn
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A theme ready to draw with.
 *
 * What lies on the Home has the ink and the glass of the Home, and what covers it has those of the theme. On the wallpaper of
 * the theme they are one; where they are not, over a photo that its glass can't lie on ([veilOver]), what is drawn on the
 * Home asks for its [home], what is of the theme wherever it is, as a widget, for its [own], and an icon of glass for its
 * [icons].
 */
@Immutable
class Theme private constructor(
    val look: GlassTheme,
    wallpaperLight: Float?,
    picture: ClosedFloatingPointRange<Float>?,
    darkest: Float?,
    sliders: Tuning,
    cover: Float,
    private val veil: Veiled?,
    photo: Int?,
    fromPhoto: Boolean,
    private val of: Theme?,
) {
    /**
     * @param wallpaperLight how light the wallpaper is, or null for the one the theme was drawn for, as it was drawn,
     * @param picture and from how dark to how bright it goes, for whoever draws a Home on it
     * @param clear where the user has the slider of the transparency,
     * @param frost and that of the blur
     * @param cover how much the glass covers in the file of the theme, whatever it does in [look]
     * @param darkest how dark the wallpaper is where it is darkest, but for a tenth of it, for whoever writes the names of the apps on it
     * @param photo the colour of the photo that the wallpaper is, if it has one ([io.github.sirionero.myglass.theme.photoColour]),
     * @param fromPhoto and whether the accent of the Home is to be taken from it ([io.github.sirionero.myglass.theme.FROM_PHOTO])
     */
    constructor(
        look: GlassTheme,
        wallpaperLight: Float? = null,
        picture: ClosedFloatingPointRange<Float>? = null,
        clear: Float = Tuning().clear,
        frost: Float = Tuning().frost,
        cover: Float = look.glass.cover,
        darkest: Float? = null,
        photo: Int? = null,
        fromPhoto: Boolean = false,
    ) : this(look, wallpaperLight, picture, darkest, Tuning(clear = clear, frost = frost), cover, null, photo, fromPhoto, null)

    /** What a Home is drawn on where that isn't the glass of a theme, its [own]: a veil, that is as it says [by] itself, before the sliders. */
    private class Veiled(val own: Theme, val by: Veil)

    val ink = colour(look.ink)

    /** The same for what says less. */
    val soft = ink.copy(alpha = if (veil == null) 0.74f else PALER)
    val accent = colour(look.accent)
    val palette = look.palette.map(::colour).ifEmpty { listOf(accent) }

    /** Text on the accent colour. */
    val onAccent = Color(writingOn(hexToArgb(look.accent) ?: 0))

    /** Text on the colour of the text, where that is the ground: a choice that is made. */
    val onInk = Color(writingOn(hexToArgb(look.ink) ?: 0))

    /**
     * What a choice that is made is filled with: the ink, for the accent is of what there is to do, and of what is on. On a
     * dark page there is less of it, or a button of the accent would shine less than what was chosen beside it.
     */
    val picked = ink.copy(alpha = if (luminance(look.page) > 0.5f) 0.88f else 0.72f)

    /** Names of the apps, which lie on the wallpaper and not on glass: a photo may need the other colour. */
    val onWallpaper = when {
        wallpaperLight == null -> ink
        wallpaperLight > 0.58f -> Color(0xFF0E1A26)
        else -> Color(0xFFF6F8FA)
    }
    val wallpaperIsLight = onWallpaper.red < 0.5f

    /** What gets darker behind a menu or a question. More where it is dark there already, under a light theme too: on a dark photo a little of it is not seen. */
    val dimmed: Color = Color.Black.copy(alpha = if (look.dark || !wallpaperIsLight) 0.34f else 0.20f)

    /** Whether the wallpaper is the one the theme was drawn for, as it was drawn, and not a photo or one made darker. */
    val onItsOwn = wallpaperLight == null

    /** The colour of what is there to be read on: that of the glass, if the text is read on it ([GlassTheme.sheet]). */
    val sheet = Color(look.sheet)

    /** And of what comes over a page or over the Home, is read there and goes, which over a night is darker ([GlassTheme.floating]). */
    val floating = Color(look.floating)

    /**
     * The colour of a light that is on, in the things of a house that are found: the gold that the file of the theme says
     * ([GlassTheme.lamp]), or that of its colours nearest to gold, made to stand out from the ground of a bar on what comes over
     * the Home ([floating]), which is the glass of the theme, or the veil of a Home (ui/Lamp.kt).
     */
    val lamp = Color(lampOf(look.lamp?.let(::hexToArgb), palette.map { it.toArgb() }, accent.toArgb(), ink.toArgb(), floating.toArgb()))

    /** What is written over it: the ink, or the colour of that pane, the one of the two that stands out from it more. */
    val onLamp = Color(onLampOf(lamp.toArgb(), ink.toArgb(), floating.toArgb()))

    /** The ground of a page: its colour ([GlassTheme.page]), with all but a hint of the blurred wallpaper hidden under it. */
    val plane = Color(look.page).copy(alpha = GlassLook.PLANE)

    /** Whether that ground is a light one: then what Android draws over it, in its bars, is dark. */
    val planeIsLight = luminance(look.page) > 0.5f

    /**
     * What a drawing made for the glass of the theme lies on where the pane under it is of another colour: of the colour of
     * that glass, or a dark drawing would be lost on a dark veil. A light one covers as much as the glass of the icons beside
     * it, right on the photo: all white it would shine more than they do. A dark one hides what is under it, which would take
     * from the colours of the drawings.
     */
    val plate = if (planeIsLight) sheet.copy(alpha = maxOf(look.glass.cover, Pane.READ)) else sheet

    /** A hint of the ink, for what lies on a pane without being a button: less of it on a light one, where with as much as a button has it is a grey box. */
    val hint = ink.copy(alpha = if (planeIsLight) 0.06f else GlassLook.QUIET)

    /**
     * What an icon lies on where there is a pane under it already, and it has no glass of its own: a [hint], or on
     * the veil of a turned Home, for a drawing that has the colours of the theme there too, its [plate].
     */
    val tile = if (veil == null || !veil.by.turned || look.iconInk == IconInk.Ink) hint else veil.own.plate

    /** What the old icons lie on: on a Home that isn't turned what they have on the pages of this theme too, whatever its glass is. */
    val iconPlates = (if (veil == null || veil.by.turned) look else veil.own.look).iconPlates

    /** The glass of a pane as small as an icon, with a lighter shadow ([GlassLook.SMALL]). Worked out once for the theme, and not at every draw. */
    val small = look.glass.run { copy(shade = shade * GlassLook.SMALL) }

    /**
     * What is found that Go opens lies on a hint of the ink, and has no colour of its own: a row on its pane, and an app right on
     * the wallpaper, in the colour that is written in there. On a light ground it is as little as a [hint], or it would be a grey
     * box, and on a dark one a little more. With what says less written as [soft] as elsewhere it would be the row that is read
     * the least: there it is paler by little, and on a veil not at all.
     */
    val marked = ink.marks(planeIsLight)
    val markedApp = onWallpaper.marks(wallpaperIsLight)
    val softMarked = if (veil == null) ink.copy(alpha = PALER) else ink

    /** How much a pane with lines to read on it covers at the least. */
    val reads = if (veil == null) Pane.READ else maxOf(veil.by.cover, look.glass.cover)

    /**
     * What is found lies on, as it is seen ([readable]): the colour of what floats over the Home ([floating]), as much of it as a
     * pane with lines to read covers. On a veil that is laid over the photo, as bright as that is on the whole: the colour of the
     * veil alone is darker than what is seen there, or lighter. Elsewhere it is that colour, as the theme was drawn.
     */
    val foundOn = Color(if (veil == null || wallpaperLight == null) look.floating else seenOver(look.floating, maxOf(look.glass.cover, reads), wallpaperLight))

    /**
     * The colour of what is over, among the events that are found: the one that the file of the theme says ([GlassTheme.past]), or
     * an orange, read by 4.5 to 1 on a capsule of itself over the card that Go opens, which has the ground that is [marked] over what
     * is found (ui/PastTint.kt).
     */
    val past = Color(pastOf(look.past?.let(::hexToArgb), laidOver(ink.toArgb(), marked.alpha, foundOn.toArgb())))

    /**
     * This theme as it was drawn, for what has its colours or its glass also on a veil: the icons of glass, the widgets, the thing
     * to do. And with the accent of its file, where the Home has one of its photo ([litBy]).
     */
    val own: Theme = veil?.own ?: of ?: this

    /** That one with as much glass as its file gives it, wherever the slider is: what is asked whether it can be read on. */
    val drawn: GlassTheme = veil?.own?.drawn ?: of?.drawn ?: look.copy(glass = look.glass.copy(cover = cover))

    /**
     * The theme whose glass and whose ink an icon of glass has: this one, on the Home as the dock beside it. But where that is
     * turned, one drawn in the accent or in the palette keeps the glass that those colours were chosen for. One drawn in the
     * ink goes with the Home there too: on the glass of the theme it would be what shines most.
     */
    val icons: Theme = if (veil == null || !veil.by.turned || look.iconInk == IconInk.Ink) this else own

    /** The veil that what lies on the Home has, over a photo that the glass of the theme isn't read on ([veilOver]); null where it is that glass. */
    private val homeVeil: Veil? = if (wallpaperLight == null || picture == null || veil != null || of != null) null else drawn.veilOver(picture, onWallpaper.toArgb())

    /** And what that Home is drawn with, where it has one ([veiled]), before an accent of its photo. */
    private val veiledLook: GlassTheme? = if (homeVeil == null || picture == null) null else look.veiled(picture, onWallpaper.toArgb(), homeVeil).tuned(sliders)

    /**
     * The accent that the Home can take from its photo: the colour of the photo ([photo]), lighter or darker, with its hue, until
     * it stands out by 4.5 to 1 from the glass of that Home, the veil or the glass of the theme, where it lies on the photo as
     * bright as that is on the whole; and further the same way, until a ring in it is seen on that glass wherever it is, as
     * [veiled] asks of the accent of a veil: a light one where the photo is brightest, a dark one where it is darkest. Worked
     * out once for a theme and its wallpaper. Null without a photo, or with one that has no colour; and the accent of the Home
     * only where it is chosen ([litBy]).
     */
    val photoAccent: Color? = if (photo == null || wallpaperLight == null || veil != null || of != null) null else {
        val onHome = veiledLook ?: look
        val darker = luminance(onHome.paneOver(wallpaperLight)) > 0.5f
        val read = standingOut(photo, onHome.paneOver(wallpaperLight), PHOTO_READ, darker)
        val hardest = picture?.let { if (darker) it.start else it.endInclusive } ?: wallpaperLight
        Color(standingOut(read, onHome.paneOver(hardest), PHOTO_SEEN, darker))
    }

    /**
     * The accent of the Home where it is not of the theme but of its photo, because so it is chosen: of the Home alone, and so of
     * the ring, the dots and the labels on it, and of nothing that covers it. Told by the theme and by its Home alike.
     */
    val litBy: Color? = of?.litBy ?: veil?.own?.litBy ?: photoAccent.takeIf { fromPhoto }

    /**
     * This theme for what lies on the Home: the same on the wallpaper of the theme, and on a photo that its glass is read on.
     * Else all of it is one veil with the writing of the names of the apps on it ([veilOver]), which covers more or less, and
     * blurs less, as the user wants the glass. Worked out once for a theme and its wallpaper.
     */
    val home: Theme = if (wallpaperLight == null || picture == null || veil != null || of != null) this else {
        val lit = litBy?.let { argbToHex(it.toArgb()) }
        when {
            homeVeil != null && veiledLook != null ->
                Theme(if (lit == null) veiledLook else veiledLook.copy(accent = lit), wallpaperLight, null, darkest, sliders, cover, Veiled(this, homeVeil), null, false, null)
            // An accent of its own is all that the Home has that the theme hasn't: the same glass, and nothing more to work out.
            lit != null -> Theme(look.copy(accent = lit), wallpaperLight, null, darkest, sliders, cover, null, null, false, this)
            else -> this
        }
    }

    /** The veil of that Home, covering as much as the user wants it to, or null for one that has the glass of the theme. */
    val veils: Veil? = home.veil?.by?.copy(cover = home.look.glass.cover)

    /**
     * What the one thing to do is filled with, and written in ([onMain]): the accent of the theme as it was drawn, on the bar of
     * a turned Home too. But on a Home whose accent is the colour of its photo ([litBy]) that one, which is all the accent there
     * is on it: «Fine» would be the only thing of another colour, a cold blue on a sunset. Pages and what covers the Home keep
     * the theme's.
     */
    val main: Color get() = if (litBy != null && home === this) accent else own.accent
    val onMain: Color get() = if (litBy != null && home === this) onAccent else own.onAccent

    /** The glass of a pane that is under a widget: that of the Home, if what is on it is in the ink of the Home ([inked]), and else that of the theme. */
    fun under(inked: Boolean): GlassLook = (if (inked) home else own).look.glass

    /**
     * The same for the one behind a widget of another app, which may be of the colour of the text on any Home, and says so by
     * its tint: a veil is in the place of the glass of the theme, or on a turned Home in that of such a pane.
     */
    fun under(pane: Pane): GlassLook = under(inked = veils?.turned == (pane.tint != null))

    /** What is written right on the ground, and not on a button: the ink, but on the wallpaper a photo may need the other colour. */
    fun on(under: Under): Color = if (under == Under.Wallpaper) onWallpaper else ink

    /** The same for what says less: as much lighter as [soft] is. */
    fun softOn(under: Under): Color = on(under).copy(alpha = soft.alpha)

    /** How much light there is around dark letters: told once for a theme and its photo, and the least on the wallpaper it was drawn for. */
    private val glow = lightAround(onWallpaper.toArgb(), darkest.takeUnless { onItsOwn })

    /**
     * What is around the name under an icon, where a photo may have any colour right behind it: darkness around light letters,
     * light around dark ones. Dark letters need less of it, and with as much as the others there would be a mist around every
     * name of a light Home: theirs is fainter, and nearer. Where the photo has something dark in it there is more of it, as
     * near ([lightAround]). In dp: the same on every screen.
     */
    fun halo(density: Density, colour: Color = onWallpaper): Shadow = with(density) {
        val drop = Offset(0f, 0.4.dp.toPx())
        if (colour.red > 0.5f) Shadow(Color.Black.copy(alpha = 0.55f), drop, 2.7.dp.toPx()) else Shadow(Color.White.copy(alpha = glow), drop, 1.5.dp.toPx())
    }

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

    private fun Color.marks(light: Boolean) = copy(alpha = if (light) 0.06f else 0.1f)
}

/** How much an accent taken from a photo stands out from the glass of the Home that it is on: as much as small writing, */
private const val PHOTO_READ = 4.5

/** and where that is hardest as much as a ring, as [veiled] asks of the accent of a veil. */
private const val PHOTO_SEEN = 3.0

/** As a grey, how bright the glass of this theme is where it lies on a wallpaper as bright as [behind]: what an accent on it stands out from. */
private fun GlassTheme.paneOver(behind: Float): Int {
    val tint = brightness(hexToArgb(glass.tint) ?: 0)
    val grey = ((behind + (tint - behind) * glass.cover).coerceIn(0f, 1f) * 255).roundToInt()
    return (0xFF shl 24) or (grey shl 16) or (grey shl 8) or grey
}

val LocalTheme = staticCompositionLocalOf<Theme> { error("No theme") }

/** Around what lies on the Home: it is drawn with the ink of the Home ([Theme.home]). */
@Composable
fun OnHome(content: @Composable () -> Unit) = CompositionLocalProvider(LocalTheme provides LocalTheme.current.home, content = content)

/** Around what covers the Home, where it is written in something that lies on it: it is as the theme was drawn. */
@Composable
fun OverHome(content: @Composable () -> Unit) = CompositionLocalProvider(LocalTheme provides LocalTheme.current.own, content = content)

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
