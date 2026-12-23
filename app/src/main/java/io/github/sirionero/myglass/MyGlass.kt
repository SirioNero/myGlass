package io.github.sirionero.myglass

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import io.github.sirionero.myglass.apps.Apps
import io.github.sirionero.myglass.glass.sampleFor
import io.github.sirionero.myglass.guest.Guests
import io.github.sirionero.myglass.theme.GlassJson
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.widget.WidgetSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.UUID

class MyGlass : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    lateinit var store: SettingsStore
        private set
    lateinit var apps: Apps
        private set

    /** The themes in assets/themes: light first, then in the order of their files. */
    val builtIn: List<GlassTheme> by lazy {
        json("themes").map { GlassJson.decodeFromString<GlassTheme>(it) }.sortedBy { ORDER.indexOf(it.id).let { at -> if (at < 0) 99 else at } }
    }

    /** The ready-made widgets in assets/widgets, in the order of their file names. */
    val widgets: List<WidgetSpec> by lazy { json("widgets").map { GlassJson.decodeFromString<WidgetSpec>(it) } }

    /** The widgets of other apps. Made on the main thread, and only when something asks for them. */
    val guests: Guests by lazy { Guests(this, store, scope) }

    override fun onCreate() {
        super.onCreate()
        store = SettingsStore(this, scope)
        apps = Apps(this, scope)
    }

    fun themes(settings: Settings): List<GlassTheme> = builtIn + settings.imported.filter { one -> builtIn.none { it.id == one.id } }

    private fun json(folder: String): List<String> = assets.list(folder).orEmpty().filter { it.endsWith(".json") }.sorted()
        .map { name -> assets.open("$folder/$name").bufferedReader().use { it.readText() } }

    /** The theme's wallpaper, or the user's picture in its place: whole, for the Home and for the phone's wallpaper. */
    fun wallpaper(theme: GlassTheme, settings: Settings): Bitmap = wallpaper(theme, settings, 0, 0)

    /**
     * The same, read no larger than it takes to cover [width] by [height] pixels. The card of a theme is some 300 by
     * 560 of them: read whole, the wallpaper of each of the nine themes asked for 18 MB only to be made that small;
     * read a quarter as wide it asks for a little more than 1.
     */
    fun wallpaper(theme: GlassTheme, settings: Settings, width: Int, height: Int): Bitmap {
        settings.photos[theme.id]?.let { name -> read(width, height) { photo(name).inputStream() }?.let { return it } }
        val name = theme.wallpaper.substringAfterLast('/')
        val known = assets.list("wallpapers").orEmpty()
        val file = if (name in known) name else if (theme.dark) "dark.webp" else "light.webp"
        return read(width, height) { assets.open("wallpapers/$file") }!!
    }

    /** A picture read as large as it is, or with [width] and [height] only as large as they need: see [sampleFor]. */
    private fun read(width: Int, height: Int, open: () -> InputStream): Bitmap? = runCatching {
        val how = BitmapFactory.Options()
        if (width > 0 && height > 0) {
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            open().use { BitmapFactory.decodeStream(it, null, size) }
            how.inSampleSize = sampleFor(size.outWidth, size.outHeight, width, height)
        }
        open().use { BitmapFactory.decodeStream(it, null, how) }
    }.getOrNull()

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
