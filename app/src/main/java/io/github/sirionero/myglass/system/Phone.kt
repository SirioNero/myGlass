package io.github.sirionero.myglass.system

import android.app.Activity
import android.app.ActivityManager
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings

/** What Android lets the user hand over to myGlass, and where. */
object Phone {
    fun isHome(context: Context): Boolean = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    fun askHome(context: Context): Intent = context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME)

    /** Where myGlass's wallpaper is. A lock screen with no wallpaper of its own shows the Home's. */
    fun wallpaperPlace(context: Context): Place = runCatching {
        val manager = WallpaperManager.getInstance(context)
        val home = manager.wallpaperInfo?.component == wallpaper(context)
        val lock = when {
            manager.getWallpaperId(WallpaperManager.FLAG_LOCK) < 0 -> home
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> manager.getWallpaperInfo(WallpaperManager.FLAG_LOCK)?.component == wallpaper(context)
            // Before Android 14 a lock screen's own wallpaper is always a picture.
            else -> false
        }
        when {
            home && lock -> Place.Both
            home -> Place.Home
            lock -> Place.Lock
            else -> Place.None
        }
    }.getOrDefault(Place.None)

    /**
     * What "Wallpaper & style" holds. Null when Android doesn't let it be read, or writes it in a way not known here:
     * the name of the setting is Android's own, and no promise to apps.
     */
    fun style(context: Context): PhoneStyle? =
        runCatching { readPhoneStyle(Settings.Secure.getString(context.contentResolver, "theme_customization_overlay_packages")) }.getOrNull()

    /** Two colours of the phone's palette as it is now, an accent and a neutral one; null when they can't be read. */
    fun palette(context: Context): Pair<Int, Int>? = runCatching {
        context.getColor(android.R.color.system_accent1_500) to context.getColor(android.R.color.system_neutral2_500)
    }.getOrNull()

    /** The three accents of the phone's palette as it is now, which the apps that follow its colours are in; null when they can't be read. */
    fun accents(context: Context): List<Int>? = runCatching {
        listOf(android.R.color.system_accent1_500, android.R.color.system_accent2_500, android.R.color.system_accent3_500).map(context::getColor)
    }.getOrNull()

    /**
     * Whether a screen of another app is on top of this one in its own task: one it asked something of, a picker, which
     * gives the user back to it. False when it can't be told.
     */
    fun asked(context: Context): Boolean = runCatching {
        val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
        val tasks = context.getSystemService(ActivityManager::class.java).appTasks.mapNotNull { it.taskInfo }
        val top = tasks.firstOrNull { it.taskId == activity?.taskId }?.topActivity
        top != null && top.packageName != context.packageName
    }.getOrDefault(false)

    private fun wallpaper(context: Context) = ComponentName(context, GlassWallpaper::class.java)

    /** Android's own screen, where the user sees the wallpaper and says for Home, lock screen or both. */
    fun askWallpaper(context: Context): Intent =
        Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, wallpaper(context))

    /**
     * Wallpaper & style, where the phone's colours are taken from the wallpaper. It is asked of Android's own app for
     * it first, so that it opens at once; where that app has another name Android shows every app that sets a
     * wallpaper, and Wallpaper & style is one of them.
     */
    fun openStyle(context: Context) {
        val ask = Intent(Intent.ACTION_SET_WALLPAPER)
        if (!open(context, Intent(ask).setPackage(STYLE))) open(context, ask)
    }

    /** The switch between light and dark, which no app may touch. */
    fun openDisplay(context: Context) {
        open(context, Intent(Settings.ACTION_DISPLAY_SETTINGS))
    }

    /** False when nothing on this phone answers. */
    private fun open(context: Context, intent: Intent): Boolean =
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    /** The app that is Wallpaper & style in Android as Google gives it out, and in GrapheneOS. */
    private const val STYLE = "com.android.wallpaper"
}
