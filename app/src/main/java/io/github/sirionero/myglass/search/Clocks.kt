package io.github.sirionero.myglass.search

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process
import android.provider.AlarmClock
import androidx.compose.runtime.Immutable
import io.github.sirionero.myglass.apps.AppEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/*
 * Who sets a timer or an alarm on this phone (Group.Clock): the clock apps that answer for AlarmClock.ACTION_SET_TIMER and
 * ACTION_SET_ALARM, among those of the list of the apps. Android is asked each time the search gets ready (Search.warm), away from the
 * thread that draws, as for a new event (EventInsert.kt): no line of `<queries>`, as the clocks are seen by their icon. Which one is
 * used is decided by a pure rule (chooseClock, in Errand.kt).
 *
 * A clock is asked only with a touch on the card that names it, and it receives only numbers: how long, or the hour and the minutes.
 * The clock of Android wants SET_ALARM, which myGlass has for this alone and Android gives without asking: then it starts the timer,
 * or sets the alarm, and opens on it. One whose activity wants a permission that myGlass has not is only opened, as from the list of
 * the apps, with nothing given to it; its card says so.
 */

/** The clock that sets a [timer], and the one that sets an [alarm]: null where none of the apps does. */
@Immutable
data class ClockApps(val timer: ClockApp? = null, val alarm: ClockApp? = null)

/** Who sets a timer and an alarm on this phone, as Android said it the last time it was asked. */
class Clocks internal constructor(private val context: Context) {
    private val now = MutableStateFlow(ClockApps())

    /** Until Android has been asked, none: then there is no card, nor its switch on the page. */
    val apps: StateFlow<ClockApps> = now.asStateFlow()

    /** Asks Android again, of the apps of the [list], with those [opened] more first. Not on the thread that draws. */
    internal fun look(list: List<AppEntry>, opened: (AppEntry) -> Double) {
        val mine = list.filter { it.pin == null && !it.secret && it.user == Process.myUserHandle() }
        val by = mine.groupBy { it.component.packageName }
        fun of(action: String): ClockApp? {
            val ask = Intent(action)
            val all = clocksFor(ask, by)
            val chosen = runCatching { context.packageManager.resolveActivity(ask, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())) }
                .getOrNull()?.activityInfo?.packageName?.takeIf { it != "android" }
            return chooseClock(all, chosen) { app -> by[app].orEmpty().maxOfOrNull(opened) ?: 0.0 }
        }
        now.value = ClockApps(of(AlarmClock.ACTION_SET_TIMER), of(AlarmClock.ACTION_SET_ALARM))
    }

    /** The clocks that answer for [ask] and are among the apps ([by] their packages), each once, with whether myGlass may ask it. */
    private fun clocksFor(ask: Intent, by: Map<String, List<AppEntry>>): List<ClockApp> {
        val found = runCatching { context.packageManager.queryIntentActivities(ask, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())) }
            .getOrDefault(emptyList())
        return found.mapNotNull { it.activityInfo }
            .filter { it.exported && by[it.packageName] != null }
            .distinctBy { it.packageName }
            .map { info ->
                val wants = info.permission
                val may = wants == null || context.checkSelfPermission(wants) == PackageManager.PERMISSION_GRANTED
                ClockApp(info.packageName, info.name, by.getValue(info.packageName).first().label, may)
            }
    }

    /** The entry of [clock] in the list of the apps: its icon on the card, and what a touch opens where myGlass may not ask it. */
    internal fun entryOf(clock: ClockApp, list: List<AppEntry>): AppEntry? =
        list.firstOrNull { it.pin == null && !it.secret && it.component.packageName == clock.app && it.user == Process.myUserHandle() }
}

/**
 * What [clock] is asked for [errand], with a touch on its card: a timer of so many seconds, or an alarm at that hour and minute, and
 * no word; to that activity and no other. It opens with what it set, so that the person sees it, and may take it away there.
 */
internal fun clockIntent(clock: ClockApp, errand: Errand): Intent? {
    val intent = when (errand) {
        is Errand.Timer -> Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, errand.seconds.toInt())
        is Errand.Alarm -> Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, errand.time.hour).putExtra(AlarmClock.EXTRA_MINUTES, errand.time.minute)
        is Errand.Where, is Errand.Turn -> return null
    }
    return intent.putExtra(AlarmClock.EXTRA_SKIP_UI, false).setClassName(clock.app, clock.activity)
}
