package io.github.sirionero.myglass.search

import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.runtime.Immutable
import io.github.sirionero.myglass.events.keeperOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.ZoneId

/*
 * Who opens a new event on this phone, already filled in (Group.Plan): the page of a new event of a calendar app, which Android opens
 * for Intent.ACTION_INSERT on CalendarContract.Events, with no permission. The person saves it there, or not. Android is asked once
 * each time the search gets ready (Search.warm), away from the thread that draws, and so again when the apps change.
 *
 * What is typed goes to it only with a touch on the card that names it, and to no other app: only where more apps open it and none of
 * them is the one that Android opens, it asks the person which, and the card says no name. Nothing of it goes into the log.
 */

/** What the page of a new event is of, as the calendar apps ask for it: `CalendarContract.Events.CONTENT_URI` is of this type. */
private const val EVENTS = "vnd.android.cursor.dir/event"

/** The page of a new event, in the calendar app that Android opens for it. */
private fun newEvent(): Intent = Intent(Intent.ACTION_INSERT).setDataAndType(CalendarContract.Events.CONTENT_URI, EVENTS)

/**
 * Who opens a new event: the [app] that does, by its package, with its [activity] that does and its [name]; or, where more do and none
 * of them is the one that Android opens, none of them (all null), and Android asks the person which.
 */
@Immutable
data class EventApp(val app: String? = null, val activity: String? = null, val name: String? = null) {
    /**
     * Its page of a new event, filled in with [written] on the clock of the phone ([zone]), as [given] has it: the title as its card
     * writes it, with its capital. Of the one app that the card names, and of no other.
     */
    fun intent(written: Written, zone: ZoneId): Intent {
        val intent = newEvent()
        for ((key, value) in written.given(zone)) {
            when (value) {
                is Long -> intent.putExtra(key, value)
                is Boolean -> intent.putExtra(key, value)
                else -> intent.putExtra(key, value.toString())
            }
        }
        if (app != null && activity != null) intent.setClassName(app, activity)
        return intent
    }
}

/** Who opens a new event on this phone, as Android said it the last time it was asked. */
class NewEvents internal constructor(private val context: Context) {
    private val now = MutableStateFlow<EventApp?>(null)

    /** Null where no app opens a new event, and until Android has been asked: then there is no card, nor its switch on the page. */
    val app: StateFlow<EventApp?> = now.asStateFlow()

    /** Asks Android again. Not on the thread that draws. */
    internal fun look() {
        now.value = context.eventApp()
    }
}

/**
 * The one that Android opens, or the only one ([keeperOf]); with more and none chosen, nobody in particular; null where none opens a
 * new event. The same question for the card of a new event and for the app that may keep the events to itself
 * ([io.github.sirionero.myglass.events.calendarKeeper]).
 */
internal fun Context.eventApp(): EventApp? {
    val ask = newEvent()
    val all = packageManager.anyFor(ask).map { it.activityInfo }
    if (all.isEmpty()) return null
    val chosen = packageManager.oneFor(ask)?.activityInfo
    val app = keeperOf(all.map { it.packageName }, chosen?.packageName) ?: return EventApp()
    val one = chosen?.takeIf { it.packageName == app } ?: all.first { it.packageName == app }
    return EventApp(one.packageName, one.name, one.applicationInfo.loadLabel(packageManager).toString())
}
