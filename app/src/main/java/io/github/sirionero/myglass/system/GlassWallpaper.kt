package io.github.sirionero.myglass.system

import android.app.WallpaperColors
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAndroidRectF
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.glass.Lay
import io.github.sirionero.myglass.glass.coverRect
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.theme.hexToArgb
import io.github.sirionero.myglass.theme.systemColours
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Takes the theme out of the Home, to the whole phone, with nothing but what Android offers to any app.
 *
 * As the phone's wallpaper it draws the theme behind the lock screen too; and Android builds the colours
 * of quick settings, notifications, Settings and every app with dynamic colours from what a wallpaper
 * says its colours are (onComputeColors). The first one is the one that counts: the accent the user chose,
 * or else the most present colour of the photo they set as wallpaper, or else the first one the theme names
 * ([systemColours]).
 *
 * When any of these changes, all of it follows without asking again: the picture at once, the colours when
 * Android takes new ones from a wallpaper that changes by itself, which is at once on some systems and when the
 * screen is locked on others. The whole phone changes when it does, and the open screens of most apps are made
 * again; the Home is not, it takes the new colours as it is. So Android is told when the user has finished
 * choosing, and not at every colour they try ([choosing]).
 *
 * It is still while nothing changes, so it uses no battery; and it keeps no picture: the surface it draws on does.
 */
class GlassWallpaper : WallpaperService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val dark = MutableStateFlow(false)

    /** The colours of the last photo looked at: finding them takes reading the picture. */
    private var found: Pair<Photo, List<Int>>? = null

    override fun onCreate() {
        super.onCreate()
        dark.value = isDark(resources.configuration)
        scope.launch(Dispatchers.Default) {
            combine(myGlass.store.settings, dark, ::source).distinctUntilChanged()
                .map { from -> Given(systemColours(from.accent, from.photo?.let(::coloursIn).orEmpty(), from.theme), from.dark) }
                .distinctUntilChanged()
                .collect { given.value = it }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        given.value = null
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        dark.value = isDark(newConfig)
    }

    private fun isDark(config: Configuration) = config.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    override fun onCreateEngine(): Engine = GlassEngine()

    /** A photo of the user's, and how it lies: the colours are of the part of it that is seen. */
    private data class Photo(val name: String, val lay: Lay)

    /** What the colours depend on, and nothing else: moving a slider must not work them out again. */
    private data class Source(val accent: Int?, val photo: Photo?, val theme: List<Int>, val dark: Boolean)

    private fun source(settings: Settings, dark: Boolean): Source {
        val themes = myGlass.themes(settings)
        val now = settings.current(themes, dark)
        val plain = themes.firstOrNull { it.id == now.id } ?: now
        // The user's own accent is one that isn't the theme's: the theme's stands for the colours it names for Android.
        val accent = hexToArgb(now.accent)?.takeIf { it != hexToArgb(plain.accent) }
        val photo = settings.photo(now.id)?.let { Photo(it, settings.lay(now.id).spot) }
        return Source(accent, photo, now.system.ifEmpty { listOf(plain.accent) }.mapNotNull(::hexToArgb), now.dark)
    }

    /**
     * The colours Android itself would find in a photo, the most present first, in the part of it that is on screen.
     * None when the file can't be read: then the theme's own wallpaper is shown, and its colours are given.
     */
    private fun coloursIn(photo: Photo): List<Int> {
        found?.let { (last, colours) -> if (last == photo) return colours }
        val colours = runCatching {
            val file = myGlass.photo(photo.name).path
            val whole = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(file, it) }
            var shrink = 1
            while (maxOf(whole.outWidth, whole.outHeight) / (shrink * 2) >= ENOUGH) shrink *= 2
            val small = BitmapFactory.decodeFile(file, BitmapFactory.Options().apply { inSampleSize = shrink }) ?: return@runCatching emptyList()
            val screen = Size(resources.displayMetrics.widthPixels.toFloat(), resources.displayMetrics.heightPixels.toFloat())
            val seen = Rect().also { photo.lay.part(Size(small.width.toFloat(), small.height.toFloat()), screen).toAndroidRectF().round(it) }
            val part = Bitmap.createBitmap(small, seen.left, seen.top, seen.width().coerceAtLeast(1), seen.height().coerceAtLeast(1))
            val there = WallpaperColors.fromBitmap(part)
            if (part !== small) part.recycle()
            small.recycle()
            listOfNotNull(there.primaryColor, there.secondaryColor, there.tertiaryColor).map { it.toArgb() }
        }.getOrDefault(emptyList())
        found = photo to colours
        return colours
    }

    /** What the picture depends on, and nothing else: moving an icon or a slider must not read it again. */
    private data class Shown(val photo: String?, val wallpaper: String, val lay: Lay, val dark: Boolean, val width: Int, val height: Int)

    private fun shown(settings: Settings, dark: Boolean, size: Pair<Int, Int>?): Shown? {
        val (width, height) = size ?: return null
        val theme = settings.current(myGlass.themes(settings), dark)
        // Behind the lock screen it lies as it does on the Home, but sharp and with all its light: there are no names there.
        return Shown(settings.photo(theme.id), theme.wallpaper, settings.lay(theme.id).spot, theme.dark, width, height)
    }

    /** The wallpaper as large as the surface it is drawn on, and no larger: a photo can have twice the pixels of the screen. */
    private fun fitted(width: Int, height: Int): Bitmap? = runCatching {
        val settings = myGlass.store.settings.value
        myGlass.wallpaper(settings.current(myGlass.themes(settings), dark.value), settings).on(width, height).first
    }.getOrNull()

    private inner class GlassEngine : Engine() {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val size = MutableStateFlow<Pair<Int, Int>?>(null)

        /** What the surface has to show. */
        private var wanted: Shown? = null

        /** The picture on its way to the surface, and what it is of. */
        private var drawing: Job? = null
        private var making: Shown? = null

        /** A picture that the surface didn't take: it is tried again when the wallpaper is seen. */
        private var owed = false

        /** What Android was given last by this engine. */
        private var said: Given? = null

        override fun onCreate(holder: SurfaceHolder) {
            super.onCreate(holder)
            // When it starts too: after an update of myGlass, or when the phone starts, Android has the colours of before
            // and doesn't ask. When it does, its question is already waiting on this thread, and this comes after it.
            if (!isPreview) scope.launch(Dispatchers.Main) {
                combine(given, busy) { now, choosing -> now.takeIf { choosing == 0 } }.filterNotNull().collect { now ->
                    if (said != now) notifyColorsChanged()
                }
            }
            scope.launch {
                combine(myGlass.store.settings, dark, size, ::shown).filterNotNull().distinctUntilChanged().collect { now ->
                    wanted = now
                    redraw()
                }
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            if (width > 0 && height > 0) size.value = width to height
            // A surface of another size wants another picture, which comes by itself.
            if (wanted?.let { it.width == width && it.height == height } == true) redraw()
        }

        // Android asks for a surface that is new too, with nothing on it, and of some of those it says nothing else.
        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = redraw()

        // What was drawn is still on the surface: a wallpaper that is seen again has nothing to do.
        override fun onVisibilityChanged(visible: Boolean) {
            if (visible && owed) redraw()
        }

        override fun onDestroy() {
            scope.cancel()
            super.onDestroy()
        }

        /**
         * Reads the picture, draws it and lets it go: the surface keeps what is drawn on it. A picture already on its
         * way is the one to draw, and it is drawn on the surface there is when it arrives.
         */
        private fun redraw() {
            val now = wanted ?: return
            if (drawing?.isActive == true && making == now) return
            drawing?.cancel()
            making = now
            drawing = scope.launch {
                var picture: Bitmap? = null
                try {
                    // Left where the end of this finds it, and not given back: what is read for one that was told to
                    // stop meanwhile is given to nobody, and would wait for the garbage collector, as large as the screen.
                    withContext(Dispatchers.IO) { picture = fitted(now.width, now.height) }
                    val read = picture
                    if (isActive) owed = read == null || !draw(surfaceHolder, read)
                } finally {
                    picture?.recycle()
                }
            }
        }

        /**
         * Whether the surface took the [picture]. Without the graphics card: what draws there keeps the picture a second
         * time, and never stops, so that Android never empties the graphics card of what the Home left on it.
         */
        private fun draw(holder: SurfaceHolder, picture: Bitmap): Boolean {
            if (!holder.surface.isValid) return false
            val canvas: Canvas = runCatching { holder.lockCanvas() }.getOrNull() ?: return false
            try {
                val to = Rect(0, 0, canvas.width, canvas.height)
                canvas.drawBitmap(picture, coverRect(picture, canvas.width, canvas.height), to, Paint(Paint.FILTER_BITMAP_FLAG))
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
            return true
        }

        override fun onComputeColors(): WallpaperColors {
            // Android asks a wallpaper that starts when it has no colours of it, as when it was just set. A photo's may take
            // a moment more: it waits for them here, rather than give the theme's and then the photo's, which would change
            // the whole phone twice.
            val now = given.value
                ?: runBlocking { withTimeoutOrNull(WAIT) { given.filterNotNull().first() } }
                ?: source(myGlass.store.settings.value, dark.value).let { Given(systemColours(it.accent, emptyList(), it.theme), it.dark) }
            said = now
            val colours = now.colours.map(Color::valueOf)
            val hints = if (now.dark) WallpaperColors.HINT_SUPPORTS_DARK_THEME else WallpaperColors.HINT_SUPPORTS_DARK_TEXT
            return WallpaperColors(colours.firstOrNull() ?: Color.valueOf(Color.GRAY), colours.getOrNull(1), colours.getOrNull(2), hints)
        }
    }

    /** What Android is given: the colours, the first being the one it builds its palette from, and whether the picture is a dark one. */
    data class Given(val colours: List<Int>, val dark: Boolean)

    companion object {
        /** A photo is read this large to find its colours, on its longer side: Android looks at far fewer pixels. */
        private const val ENOUGH = 256

        /** How long Android is kept waiting for the colours, in milliseconds, before it gets the ones known without the photo. */
        private const val WAIT = 1500L

        private val given = MutableStateFlow<Given?>(null)
        private val busy = MutableStateFlow(0)

        /** What Android has been given, or is about to be. Null while myGlass isn't the wallpaper, or is starting. */
        val colours: StateFlow<Given?> get() = given

        /**
         * Said while the user is on the screen where colours are chosen, and unsaid when they leave it: Android gets
         * the colours they stopped at, once.
         */
        fun choosing(now: Boolean) = busy.update { (it + if (now) 1 else -1).coerceAtLeast(0) }
    }
}
