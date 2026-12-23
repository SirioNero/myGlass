package io.github.sirionero.myglass.system

import android.app.WallpaperColors
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import io.github.sirionero.myglass.Settings
import io.github.sirionero.myglass.glass.coverRect
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.theme.GlassTheme
import io.github.sirionero.myglass.theme.hexToArgb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Takes the theme out of the Home, to the whole phone, with nothing but what Android offers to any app.
 *
 * As the phone's wallpaper it draws the theme behind the lock screen too; and Android builds the colours
 * of quick settings, notifications, Settings and every app with dynamic colours from what a wallpaper
 * says its colours are (onComputeColors): here, the ones the theme names. When the theme changes, all
 * of it follows without asking again: the picture at once, the colours the next time the screen goes off,
 * which is when Android takes new ones from a wallpaper that changes by itself. It is still while nothing changes, so it uses no battery.
 */
class GlassWallpaper : WallpaperService() {
    private val dark = MutableStateFlow(false)

    override fun onCreate() {
        super.onCreate()
        dark.value = isDark(resources.configuration)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        dark.value = isDark(newConfig)
    }

    private fun isDark(config: Configuration) = config.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    override fun onCreateEngine(): Engine = GlassEngine()

    /** What the drawing depends on, and nothing else: moving an icon must not redraw it. */
    private data class Shown(val theme: GlassTheme, val photo: String?)

    private fun shown(settings: Settings, dark: Boolean): Shown {
        val theme = settings.current(myGlass.themes(settings), dark)
        return Shown(theme, settings.photos[theme.id])
    }

    private inner class GlassEngine : Engine() {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private var drawing: Job? = null
        private var picture: Bitmap? = null
        private var shown: Shown? = null

        override fun onCreate(holder: SurfaceHolder) {
            super.onCreate(holder)
            scope.launch {
                combine(myGlass.store.settings, dark, ::shown).distinctUntilChanged().collect { now ->
                    val coloursToo = shown?.theme?.system != now.theme.system || shown?.theme?.dark != now.theme.dark
                    shown = now
                    picture = withContext(Dispatchers.IO) { myGlass.wallpaper(now.theme, myGlass.store.settings.value) }
                    redraw()
                    if (coloursToo) notifyColorsChanged()
                }
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = redraw()

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = draw(holder)

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible) redraw()
        }

        override fun onDestroy() {
            scope.cancel()
            super.onDestroy()
        }

        private fun redraw() {
            drawing?.cancel()
            drawing = scope.launch { draw(surfaceHolder) }
        }

        private fun draw(holder: SurfaceHolder) {
            val bitmap = picture ?: return
            if (!holder.surface.isValid) return
            val canvas: Canvas = runCatching { holder.lockHardwareCanvas() }.getOrNull() ?: return
            try {
                val to = Rect(0, 0, canvas.width, canvas.height)
                canvas.drawBitmap(bitmap, coverRect(bitmap, canvas.width, canvas.height), to, Paint(Paint.FILTER_BITMAP_FLAG))
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
        }

        override fun onComputeColors(): WallpaperColors {
            val now = shown ?: shown(myGlass.store.settings.value, dark.value)
            return coloursOf(now.theme)
        }
    }

    companion object {
        fun coloursOf(theme: GlassTheme): WallpaperColors {
            val seeds = theme.system.ifEmpty { listOf(theme.accent) }.mapNotNull(::hexToArgb).map(Color::valueOf)
            val hints = if (theme.dark) WallpaperColors.HINT_SUPPORTS_DARK_THEME else WallpaperColors.HINT_SUPPORTS_DARK_TEXT
            return WallpaperColors(seeds.firstOrNull() ?: Color.valueOf(Color.GRAY), seeds.getOrNull(1), seeds.getOrNull(2), hints)
        }
    }
}
