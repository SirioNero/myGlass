package io.github.sirionero.myglass.search

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import io.github.sirionero.myglass.apps.AppEntry

/** What each app of the phone is for: what it answers to, by its package, and what it says of itself. */
class Kinds private constructor(private val answers: Map<String, Set<AppKind>>) {
    /** A shortcut is for nothing that its app is for: a site is not a browser, for the name of a folder. */
    operator fun get(app: AppEntry): Set<AppKind> {
        val info = app.info ?: return emptySet()
        return answers[app.component.packageName].orEmpty() + listOfNotNull(BY_CATEGORY[info.applicationInfo.category])
    }

    companion object {
        /** Asks Android for the packages that answer to what every phone has an app for: it takes a moment. */
        fun read(context: Context): Kinds {
            fun of(category: String) = Intent(Intent.ACTION_MAIN).addCategory(category)
            fun shows(address: String) = Intent(Intent.ACTION_VIEW, Uri.parse(address))
            val asks = listOf(
                AppKind.Phone to Intent(Intent.ACTION_DIAL),
                AppKind.Messages to Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                AppKind.Messages to of(Intent.CATEGORY_APP_MESSAGING),
                AppKind.Contacts to of(Intent.CATEGORY_APP_CONTACTS),
                AppKind.Mail to of(Intent.CATEGORY_APP_EMAIL),
                AppKind.Mail to Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")),
                AppKind.Browser to shows("https://example.org").addCategory(Intent.CATEGORY_BROWSABLE),
                AppKind.Camera to Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                AppKind.Clock to Intent(AlarmClock.ACTION_SHOW_ALARMS),
                AppKind.Calendar to of(Intent.CATEGORY_APP_CALENDAR),
                AppKind.Calculator to of(Intent.CATEGORY_APP_CALCULATOR),
                AppKind.Files to of(Intent.CATEGORY_APP_FILES),
                AppKind.Store to of(Intent.CATEGORY_APP_MARKET),
                AppKind.Store to shows("market://details?id=app"),
                AppKind.Weather to of("android.intent.category.APP_WEATHER"),
                AppKind.Maps to of(Intent.CATEGORY_APP_MAPS),
                AppKind.Maps to shows("geo:0,0"),
                AppKind.Audio to of(Intent.CATEGORY_APP_MUSIC),
                AppKind.Image to of(Intent.CATEGORY_APP_GALLERY),
            )
            val kinds = HashMap<String, MutableSet<AppKind>>()
            for ((kind, ask) in asks) {
                val who = runCatching { context.packageManager.queryIntentActivities(ask, PackageManager.ResolveInfoFlags.of(0)) }.getOrDefault(emptyList())
                for (one in who) kinds.getOrPut(one.activityInfo.packageName) { LinkedHashSet() } += kind
            }
            return Kinds(kinds)
        }

        private val BY_CATEGORY = mapOf(
            ApplicationInfo.CATEGORY_GAME to AppKind.Game,
            ApplicationInfo.CATEGORY_AUDIO to AppKind.Audio,
            ApplicationInfo.CATEGORY_VIDEO to AppKind.Video,
            ApplicationInfo.CATEGORY_IMAGE to AppKind.Image,
            ApplicationInfo.CATEGORY_SOCIAL to AppKind.Social,
            ApplicationInfo.CATEGORY_NEWS to AppKind.News,
            ApplicationInfo.CATEGORY_MAPS to AppKind.Maps,
            ApplicationInfo.CATEGORY_PRODUCTIVITY to AppKind.Productivity,
            ApplicationInfo.CATEGORY_ACCESSIBILITY to AppKind.Accessibility,
        )
    }
}
