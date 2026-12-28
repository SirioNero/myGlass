package io.github.sirionero.myglass

import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import io.github.sirionero.myglass.apps.Apps
import io.github.sirionero.myglass.apps.Shaped
import io.github.sirionero.myglass.apps.iconLooks
import io.github.sirionero.myglass.apps.iconPlates
import io.github.sirionero.myglass.glass.Picture
import io.github.sirionero.myglass.guest.Guests
import io.github.sirionero.myglass.home.HomeLayout
import io.github.sirionero.myglass.home.Undo
import io.github.sirionero.myglass.home.spareMinis
import io.github.sirionero.myglass.home.spareShelves
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.widget.Renewed
import io.github.sirionero.myglass.widget.WidgetSpec
import io.github.sirionero.myglass.widget.inOrder
import io.github.sirionero.myglass.widget.keptOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class MyGlass : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var store: SettingsStore
        private set
    lateinit var apps: Apps
        private set

    /** What a hand has done to the Home while it is being changed, for it to be undone: the same for every Home there is, as the Home is. */
    lateinit var undo: Undo
        private set

    /** The Home, each time that it changes: for who keeps something for a widget there, and has nothing to write. */
    val home: Flow<HomeLayout> get() = store.settings.map { it.home }.distinctUntilChanged()

    /** The themes in assets/themes: light first, then in the order of their files. */
    val builtIn: List<GlassTheme> by lazy {
        json("themes").map { GlassJson.decodeFromString<GlassTheme>(it) }.sortedBy { ORDER.indexOf(it.id).let { at -> if (at < 0) 99 else at } }
    }

    /** The ready-made widgets in assets/widgets, in the order of the numbers that their files begin with. */
    val widgets: List<WidgetSpec> by lazy { json("widgets").map { GlassJson.decodeFromString<WidgetSpec>(it) } }

    /** The ready-made widgets that are no longer as they were published: each as it was, in every age kept in assets/widgets/before, and as its file is now. */
    val renewed: List<Renewed> by lazy {
        fun read(path: String) = GlassJson.decodeFromString<WidgetSpec>(assets.open(path).bufferedReader().use { it.readText() })
        assets.list("widgets/before").orEmpty().filter { it.endsWith(".json") }.sorted().mapNotNull { name ->
            runCatching { Renewed(read("widgets/before/$name"), read("widgets/${keptOf(name)}")) }.getOrNull()
        }
    }

    /** The widgets of other apps. Made on the main thread, and only when something asks for them. */
    val guests: Guests by lazy { Guests(this, store, undo, scope) }

    override fun onCreate() {
        super.onCreate()
        store = SettingsStore(this, scope)
        // Before whoever keeps something for the Home with Android: it asks here what can still be put back.
        undo = Undo({ store.settings.value.home }, change = store::changeHome)
        apps = Apps(this, scope)
        scope.launch { store.settings.map { it.home }.distinctUntilChanged().collect { undo.look() } }
    }

    /** With nothing of myGlass on the screen: what may never be asked for again, and is soon made again if it is, goes. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) spare()
    }

    /**
     * Lets go of the icons that the Home has no use for as it is: those of a look, or on a plate, that the themes in use
     * don't have, left by one that was tried; those of a size that was tried, or that only another screen of myGlass has;
     * those of the shortcuts that were in a menu. A Home that leaves the screen says so too, and not only Android
     * ([onTrimMemory]), which says nothing while myGlass is the wallpaper of the phone as well (seen in the emulator).
     */
    fun spare() {
        if (!::apps.isInitialized) return
        val settings = store.settings.value
        val themes = themes(settings)
        val looks = settings.iconLooks(themes)
        val plates = settings.iconPlates(themes)
        apps.spare(looks, plates)
        Shaped.spare(apps, looks, plates)
        spareMinis(looks, apps.sides.now)
        spareShelves(looks, apps.sides.now)
    }

    fun themes(settings: Settings): List<GlassTheme> = builtIn + settings.imported.filter { one -> builtIn.none { it.id == one.id } }

    private fun json(folder: String): List<String> = inOrder(assets.list(folder).orEmpty().filter { it.endsWith(".json") })
        .map { name -> assets.open("$folder/$name").bufferedReader().use { it.readText() } }

    /** The theme's wallpaper, or the user's picture in its place, and how it lies. Nothing is read yet but the names. */
    fun wallpaper(theme: GlassTheme, settings: Settings): Picture {
        val name = theme.wallpaper.substringAfterLast('/')
        val known = assets.list("wallpapers").orEmpty()
        val file = if (name in known) name else if (theme.dark) "dark.webp" else "light.webp"
        val own = Picture(settings.lay(theme.id)) { assets.open("wallpapers/$file") }
        val photo = settings.photo(theme.id) ?: return own
        return Picture(own.lay, own) { photo(photo).inputStream() }
    }

    fun photo(name: String): File = File(File(filesDir, "photos"), name.substringAfterLast('/'))

    /** Copies a picture the user picked into the app's folder, no larger than [side] pixels. */
    suspend fun keepPhoto(uri: Uri, side: Int): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > side) {
                    val scale = side / longest.toFloat()
                    decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
                }
            }
            val name = "${UUID.randomUUID()}.webp"
            photo(name).apply { parentFile?.mkdirs() }.outputStream().use { bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, it) }
            name
        }.getOrNull()
    }

    companion object {
        private val ORDER = listOf("light", "dark", "monokai")
    }
}

val Context.myGlass: MyGlass get() = applicationContext as MyGlass
