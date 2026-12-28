package io.github.sirionero.myglass.widget

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock
import io.github.sirionero.myglass.apps.AppEntry
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.PhoneCalendar
import io.github.sirionero.myglass.myGlass

/** What a tap on a part of a widget does. */
object Taps {
    /** [itself] is what the icon of myGlass does, which is not opened as another app is: see Apps.launch. */
    fun run(context: Context, tap: String, apps: List<AppEntry>, itself: () -> Unit) {
        when {
            tap == "alarms" -> open(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))
            tap == "calendar" -> open(context, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
            tap == "torch" -> torch(context)
            tap.startsWith("app:") -> apps.firstOrNull { it.key == tap.removePrefix("app:") }?.let { context.myGlass.apps.launch(it, null, null, itself) }
            tap.startsWith("url:") -> link(tap.removePrefix("url:"))?.let { open(context, Intent(Intent.ACTION_VIEW, it)) }
        }
    }

    /**
     * Opens that time of an [event] in the calendar of the phone, with when it begins and ends ([PhoneCalendar.open]). Where no app
     * opens an event, the calendar opens.
     */
    fun event(context: Context, event: Event) {
        try {
            context.startActivity(PhoneCalendar(context).open(event).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
            open(context, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
        } catch (_: SecurityException) {
        }
    }

    /**
     * Only addresses that open a page, a mail, a number or a map: a widget may come from somebody else, and
     * must not start anything on the phone that the user can't see coming.
     */
    fun link(text: String): Uri? {
        val whole = if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:").containsMatchIn(text)) text.trim() else "https://${text.trim()}"
        return Uri.parse(whole).takeIf { it.scheme?.lowercase() in setOf("https", "http", "mailto", "tel", "geo") }
    }

    private fun open(context: Context, intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }

    /** Switches the torch to the opposite of what it is, which Android tells as soon as it is asked. */
    private fun torch(context: Context) {
        val camera = Torch.camera(context) ?: return
        val cameras = context.getSystemService(CameraManager::class.java)
        val once = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId != camera) return
                cameras.unregisterTorchCallback(this)
                Torch.set(context, !enabled)
            }
        }
        runCatching { cameras.registerTorchCallback(once, null) }
    }
}
