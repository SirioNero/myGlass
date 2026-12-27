package io.github.sirionero.myglass

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.sirionero.myglass.apps.Dots
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.glass.clearOver
import io.github.sirionero.myglass.glass.overPhoto
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Lettering
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.IconInk
import io.github.sirionero.myglass.theme.IconLook
import io.github.sirionero.myglass.theme.Tuning
import io.github.sirionero.myglass.theme.tuned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.io.FileOutputStream

/** Everything the user chose, kept in one file on the phone. */
@Serializable
data class Settings(
    val theme: String = "dark",
    /** Light by day and [night] when Android goes dark, instead of [theme]. */
    val follow: Boolean = false,
    val day: String = "light",
    val night: String = "dark",
    val tunings: Map<String, Tuning> = emptyMap(),
    /** The user's picture for a theme: a file in the app's folder. What is shown is for [photo] to say. */
    @SerialName("photos")
    val photoOf: Map<String, String> = emptyMap(),
    /** One picture behind every theme, while there is one: theirs come back when it goes. */
    @SerialName("photo")
    val shared: String? = null,
    /** How the wallpapers lie: a picture of the user's by its file, a theme's own by the theme. Not in it: as it comes. */
    val lays: Map<String, Lay> = emptyMap(),
    /** Null for the theme's. */
    val icons: IconLook? = null,
    val iconInk: IconInk? = null,
    /** The outline every icon is cut to, whatever the theme. */
    val iconShape: IconShape = IconShape.Squircle,
    val names: Boolean = true,
    /** How large the names are written, and whether the icons of the dock have theirs too. */
    val lettering: Lettering = Lettering.Usual,
    val dockNames: Boolean = false,
    /** Whether the icons have a dot for the notifications of their apps, and whether it says how many. */
    val dots: Dots = Dots.None,
    /** Whether the list of the apps is in collections, and all of them are from A to Z under its field. */
    val collections: Boolean = false,
    /** How large the icons are: so much of what myGlass would choose for them, see [io.github.sirionero.myglass.home.fit]. */
    val iconSize: Float = 1f,
    /** Whether the Home is locked: then no finger moves anything on it, nor takes it away. */
    val locked: Boolean = false,
    val tilt: Boolean = true,
    /** Themes the user imported. */
    val imported: List<GlassTheme> = emptyList(),
    val home: HomeLayout = HomeLayout(),
    /** Whether the first Home was set up. */
    val ready: Boolean = false,
    /** Whether the welcome, which the first time opens by itself, is still to be closed. */
    val welcome: Boolean = false,
    /** Whether the advice on the phone's faint colours was read: it isn't given again. */
    val faintRead: Boolean = false,
) {
    /**
     * With the first Home, that [first] makes, and the welcome to show. Once only, whoever asks: Android can have two
     * of our Homes open, one as an app and one as the Home. What was already put on the Home stays. On a phone that is not
     * [dark] the theme is the light one, where nobody chose another: the first thing to see is not a dark theme on a light
     * phone, which the dark one by itself was.
     */
    fun begun(dark: Boolean, first: () -> HomeLayout): Settings = if (ready) this else copy(
        ready = true,
        welcome = true,
        theme = if (!dark && theme == "dark") "light" else theme,
        home = if (home == HomeLayout()) first() else home,
    )

    fun themeId(dark: Boolean): String = if (!follow) theme else if (dark) night else day

    /** The theme to show, with the user's changes on it. */
    fun current(themes: List<GlassTheme>, dark: Boolean): GlassTheme {
        val id = themeId(dark)
        val plain = themes.firstOrNull { it.id == id } ?: themes.first()
        return plain.tuned(tunings[plain.id] ?: Tuning()).copy(icons = icons ?: plain.icons, iconInk = iconInk ?: plain.iconInk)
    }

    /**
     * A theme with the user's changes on it, as it is seen over the wallpaper it has now, which goes from so dark to so
     * bright: over one it wasn't drawn for, a photo or its own made darker, its glass covers as much as it takes to read
     * what is on it. Not where the user moved the slider of the transparency: there it is as they want it. What else is
     * different there [overPhoto] says.
     */
    fun readable(look: GlassTheme, lights: ClosedFloatingPointRange<Float>): GlassTheme {
        if (photos[look.id] == null) return look
        val there = look.overPhoto()
        val touched = clear(look.id) != Tuning().clear
        return if (touched) there else there.tuned(Tuning(clear = there.clearOver(lights)))
    }

    /** Where the user has the slider of the transparency for a theme: in the middle, until it is moved. */
    fun clear(theme: String): Float = (tunings[theme] ?: Tuning()).clear

    /** The same for the slider of the blur. */
    fun frost(theme: String): Float = (tunings[theme] ?: Tuning()).frost

    /**
     * Whether the theme on screen, as it is over its wallpaper or as a photo makes it ([readable]), is the one to show now.
     * After a change it is still the one before, until the wallpaper of the next is ready.
     */
    fun shows(onScreen: GlassTheme, themes: List<GlassTheme>, dark: Boolean): Boolean =
        current(themes, dark).copy(glass = onScreen.glass, iconPlate = onScreen.iconPlate) == onScreen

    /** The user's picture behind a theme: a file in the app's folder, or null for the theme's own wallpaper. */
    fun photo(theme: String): String? = shared ?: photoOf[theme]

    /** How the wallpaper of a theme lies, the user's picture or its own. */
    fun lay(theme: String): Lay = lays[photo(theme) ?: theme] ?: Lay()

    /**
     * What the user made of the wallpaper of a theme, `photos["dark"]`: null when it is the theme's own as it comes. It is
     * another text whenever another picture is seen, or the same one is seen otherwise: who draws it makes it again then.
     */
    val photos: Seen get() = Seen(this)

    class Seen(private val settings: Settings) {
        operator fun get(theme: String): String? {
            val photo = settings.photo(theme)
            val lay = settings.lay(theme)
            return if (photo == null && lay == Lay()) null else "$photo $lay"
        }
    }

    /** A picture the user picked with [theme] on: in place of the one behind every theme if there is one, or of that theme's. */
    fun picked(theme: String, photo: String): Settings =
        (if (shared != null) copy(shared = photo) else copy(photoOf = photoOf + (theme to photo))).after(this)

    /** The theme's own wallpaper again. A picture that was behind every theme is gone from the others too. */
    fun unpicked(theme: String): Settings = copy(shared = null, photoOf = photoOf - theme).after(this)

    /** The picture behind [theme] put behind every other too, or left to it alone. */
    fun share(theme: String, on: Boolean): Settings = when {
        on -> copy(shared = photo(theme))
        shared == null -> this
        else -> copy(shared = null, photoOf = photoOf + (theme to shared)).after(this)
    }

    /** Without a theme the user had added, nor anything that was kept for it. Where it was on, one of myGlass's is. */
    fun deleted(id: String): Settings = copy(
        theme = if (theme == id) "dark" else theme,
        day = if (day == id) "light" else day,
        night = if (night == id) "dark" else night,
        imported = imported.filter { it.id != id },
        tunings = tunings - id,
        photoOf = photoOf - id,
        lays = lays - id,
    ).after(this)

    /** The wallpaper of a theme lies like this from now on, wherever the same picture is. */
    fun laid(theme: String, lay: Lay): Settings {
        val of = photo(theme) ?: theme
        return copy(lays = if (lay == Lay()) lays - of else lays + (of to lay))
    }

    /** The files of the user's pictures: those behind the themes, or that can be again, and those in the widgets. */
    val pictures: Set<String>
        get() = (photoOf.values + shared + home.tiles.flatMap { it.widget?.parts.orEmpty() }.map { it.photo }).filterNotNull().filter { it.isNotEmpty() }.toSet()

    /** Without how the pictures lay that [old] had and nothing has any more. */
    private fun after(old: Settings): Settings = copy(lays = lays - (old.pictures - pictures))

    /**
     * A change to what is kept for one theme: its sliders, its photo. A theme just deleted stays on screen until
     * the next one is ready, and nothing more is kept for it.
     */
    fun changed(id: String, themes: List<GlassTheme>, how: (Settings) -> Settings): Settings =
        if (themes.any { it.id == id }) how(this) else this
}

class SettingsStore(context: Context, scope: CoroutineScope) {
    private val file = AtomicFile(File(context.filesDir, "settings.json"))
    private val state = MutableStateFlow(read())
    val settings: StateFlow<Settings> get() = state

    /**
     * The shape of the icons, for whoever draws one: read where an icon is drawn, it draws that icon again when
     * another shape is chosen, and at no other change of the settings.
     */
    var iconShape by mutableStateOf(state.value.iconShape)
        private set

    /** The same for the dots of the notifications: an icon draws them, or stops, when another choice is made. */
    var dots by mutableStateOf(state.value.dots)
        private set

    init {
        @OptIn(FlowPreview::class)
        scope.launch(Dispatchers.IO) { state.drop(1).debounce(250).collect { flush() } }
    }

    fun change(how: (Settings) -> Settings) {
        state.update(how)
        iconShape = state.value.iconShape
        dots = state.value.dots
    }

    fun changeHome(how: (HomeLayout) -> HomeLayout) = change { it.copy(home = how(it.home)) }

    /** The welcome of the first time was closed: it doesn't come back, here or in another Home that is open. */
    fun welcomed() = change { it.copy(welcome = false) }

    /**
     * Saves at once: the app may be stopped as soon as it leaves the screen. One at a time, and each what there is when
     * its turn comes: of two Homes that save together, the last must not write what was there before.
     */
    @Synchronized
    fun flush() = write(state.value)

    private fun read(): Settings = try {
        val reading = readSettings(file.readFully().decodeToString())
        if (!reading.whole) {
            Log.w("myGlass", "Something in the settings can't be read and is left out")
            setAside(file.baseFile, move = false)
        }
        reading.settings
    } catch (_: java.io.FileNotFoundException) {
        Settings()
    } catch (e: Exception) {
        // The log has the kind of the error alone, here and wherever a file of the user's is read or saved: its own words
        // come with a piece of the file, where there are names of people, addresses of sites and what the widgets say.
        Log.w("myGlass", "The settings can't be read, starting again: ${e.javaClass.simpleName}")
        setAside(file.baseFile, move = true)
        Settings()
    }

    private fun write(settings: Settings) {
        var out: FileOutputStream? = null
        try {
            out = file.startWrite()
            out.write(GlassJson.encodeToString(Settings.serializer(), settings).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: Exception) {
            if (out != null) file.failWrite(out)
            Log.w("myGlass", "The settings can't be saved: ${e.javaClass.simpleName}")
        }
    }
}
