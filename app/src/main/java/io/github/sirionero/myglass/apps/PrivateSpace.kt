package io.github.sirionero.myglass.apps

import android.app.ActivityOptions
import android.content.Context
import android.content.IntentSender
import android.content.pm.LauncherApps
import android.content.pm.LauncherUserInfo
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import io.github.sirionero.myglass.notices.startMode

/**
 * The private space of the phone, as this Home may show it: from Android 15, which shows it only to the Home of the phone
 * with ACCESS_HIDDEN_PROFILES. Of what is in it nothing is kept but here, in the memory, and only while it is open: not on
 * the disk, in a copy, in the log, on the Home or among the apps opened more. Its apps are not among those of [Apps.all].
 * [names] are those that the search finds it by, whole (see [asksForSpace]).
 */
sealed interface PrivateSpace {
    data object None : PrivateSpace

    /**
     * Closed. [hidden] when Android says that then nothing of it is to be seen: not even the row that opens it. [opening] when
     * Android is opening it, which takes a moment once its lock is given.
     */
    data class Closed(val user: UserHandle, val hidden: Boolean, val names: List<String>, val opening: Boolean = false) : PrivateSpace

    /**
     * Open, with its [apps], and what Android gives to open its [settings], if it does. [hidden] is whether it is to be seen
     * once it is closed again: so it closes at once, without asking Android.
     */
    data class Open(val user: UserHandle, val apps: List<AppEntry>, val settings: IntentSender?, val hidden: Boolean, val names: List<String>) : PrivateSpace
}

/**
 * Whether this profile is the private space, as Android says it to a Home. In doubt it is: of that nothing is to be known.
 * Before Android 15 there is none, and the profile that myGlass runs in never is.
 */
fun LauncherApps.isPrivate(user: UserHandle): Boolean {
    if (Build.VERSION.SDK_INT < 35 || user == Process.myUserHandle()) return false
    return runCatching { getLauncherUserInfo(user)?.userType?.let { it == UserManager.USER_TYPE_PROFILE_PRIVATE } }.getOrNull() ?: true
}

/**
 * Whether Android says that the private space is not to be seen at all while it is closed, which is a choice in its settings
 * ("Hide private space when it's locked"). It says so from Android 16, and there in doubt it is. To Android 15 the setting is
 * one that only the apps of the system read: there the row that opens it is always there.
 */
internal fun LauncherApps.hiddenWhenClosed(user: UserHandle): Boolean {
    if (Build.VERSION.SDK_INT < 36) return false
    return runCatching { getLauncherUserInfo(user)?.userConfig?.getBoolean(LauncherUserInfo.PRIVATE_SPACE_ENTRYPOINT_HIDDEN) }.getOrNull() != false
}

/** The page of the settings of the private space, which Android gives to a Home from Android 16. */
internal fun LauncherApps.spaceSettings(): IntentSender? = if (Build.VERSION.SDK_INT < 36) null else runCatching { privateSpaceSettingsIntent }.getOrNull()

/** Opens what Android has given for the private space, from here, which is in sight. Says so if nothing opens. */
fun Context.startFromSpace(sender: IntentSender) {
    runCatching {
        val mode = startMode(Build.VERSION.SDK_INT)
        val options = if (mode == null || Build.VERSION.SDK_INT < 34) null else ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(mode).toBundle()
        startIntentSender(sender, null, 0, 0, 0, options)
    }.onFailure { sayNotOpened(it) }
}
