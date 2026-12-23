package io.github.sirionero.myglass

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.sirionero.myglass.apps.IconShape
import io.github.sirionero.myglass.home.HomeLayout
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
    /** The user's picture for a theme: a file in the app's folder. */
    val photos: Map<String, String> = emptyMap(),
    /** Null for the theme's. */
    val icons: IconLook? = null,
    val iconInk: IconInk? = null,
    /** The outline every icon is cut to, whatever the theme. */
    val iconShape: IconShape = IconShape.Squircle,
    val names: Boolean = true,
    val tilt: Boolean = true,
    /** Themes the user imported. */
    val imported: List<GlassTheme> = emptyList(),
    val home: HomeLayout = HomeLayout(),
    /** Whether the first Home was set up. */
    val ready: Boolean = false,
    /** Whether the themes, which the first time open by themselves, are still to be closed. */
    val welcome: Boolean = false,
) {
    /**
     * With the first Home, that [first] makes, and the themes to show. Once only, whoever asks: Android can have two
     * of our Homes open, one as an app and one as the Home. What was already put on the Home stays.
     */
    fun begun(first: () -> HomeLayout): Settings =
        if (ready) this else copy(ready = true, welcome = true, home = if (home == HomeLayout()) first() else home)

    fun themeId(dark: Boolean): String = if (!follow) theme else if (dark) night else day

    /** The theme to show, with the user's changes on it. */
    fun current(themes: List<GlassTheme>, dark: Boolean): GlassTheme {
        val id = themeId(dark)
        val plain = themes.firstOrNull { it.id == id } ?: themes.first()
        return plain.tuned(tunings[plain.id] ?: Tuning()).copy(icons = icons ?: plain.icons, iconInk = iconInk ?: plain.iconInk)
    }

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

    init {
        @OptIn(FlowPreview::class)
        scope.launch(Dispatchers.IO) { state.drop(1).debounce(250).collect { flush() } }
    }

    fun change(how: (Settings) -> Settings) {
        state.update(how)
        iconShape = state.value.iconShape
    }

    fun changeHome(how: (HomeLayout) -> HomeLayout) = change { it.copy(home = how(it.home)) }

    /** The themes of the first time were closed: they don't come back, here or in another Home that is open. */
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
        Log.w("myGlass", "The settings can't be read, starting again", e)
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
            Log.w("myGlass", "The settings can't be saved", e)
        }
    }
}
