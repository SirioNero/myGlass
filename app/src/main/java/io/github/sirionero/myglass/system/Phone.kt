package io.github.sirionero.myglass.system

import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings

/** What Android lets the user hand over to myGlass, and where. */
object Phone {
    fun isHome(context: Context): Boolean = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    fun askHome(context: Context): Intent = context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME)

    fun isWallpaper(context: Context): Boolean =
        runCatching { WallpaperManager.getInstance(context).wallpaperInfo?.component == wallpaper(context) }.getOrDefault(false)

    private fun wallpaper(context: Context) = ComponentName(context, GlassWallpaper::class.java)

    /** Android's own screen, where the user sees the wallpaper and says for Home, lock screen or both. */
    fun askWallpaper(context: Context): Intent =
        Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, wallpaper(context))

    /** Wallpaper & style, where the phone's colours are taken from the wallpaper. */
    fun openStyle(context: Context) = open(context, Intent(Intent.ACTION_SET_WALLPAPER))

    /** The switch between light and dark, which no app may touch. */
    fun openDisplay(context: Context) = open(context, Intent(Settings.ACTION_DISPLAY_SETTINGS))

    private fun open(context: Context, intent: Intent) {
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
