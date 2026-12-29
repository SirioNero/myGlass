package io.github.sirionero.myglass.events

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.Cursor
import android.os.SystemClock
import android.provider.CalendarContract
import android.provider.CalendarContract.Instances
import android.text.format.DateFormat
import android.util.Log
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.search.eventApp
import io.github.sirionero.myglass.search.told
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import java.time.ZoneId
import java.util.Locale

/** What is read of each time: as few columns as tell what is in Events.kt. */
private val COLUMNS = arrayOf(
    Instances.EVENT_ID, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.TITLE, Instances.EVENT_LOCATION, Instances.DISPLAY_COLOR,
    Instances.ORIGINAL_ID, Instances.RRULE, Instances.RDATE, Instances.STATUS, Instances.SELF_ATTENDEE_STATUS,
)
private const val ID = 0
private const val BEGIN = 1
private const val END = 2
private const val ALL_DAY = 3
private const val TITLE = 4
private const val PLACE = 5
private const val COLOUR = 6
private const val ORIGINAL = 7
private const val RULE = 8
private const val DATES = 9
private const val STATUS = 10
private const val ANSWER = 11

/** What is read of each event from further back, from the table of the events: as few columns as tell its time (Before.kt). */
private val ROWS = arrayOf(
    CalendarContract.Events._ID, CalendarContract.Events.DTSTART, CalendarContract.Events.DTEND, CalendarContract.Events.DURATION,
    CalendarContract.Events.LAST_DATE, CalendarContract.Events.ALL_DAY, CalendarContract.Events.TITLE, CalendarContract.Events.EVENT_LOCATION,
    CalendarContract.Events.DISPLAY_COLOR, CalendarContract.Events.ORIGINAL_ID, CalendarContract.Events.RRULE, CalendarContract.Events.RDATE,
    CalendarContract.Events.STATUS, CalendarContract.Events.SELF_ATTENDEE_STATUS,
)
private const val ROW_ID = 0
private const val ROW_START = 1
private const val ROW_END = 2
private const val ROW_LENGTH = 3
private const val ROW_LAST = 4
private const val ROW_ALL_DAY = 5
private const val ROW_TITLE = 6
private const val ROW_PLACE = 7
private const val ROW_COLOUR = 8
private const val ROW_ORIGINAL = 9
private const val ROW_RULE = 10
private const val ROW_DATES = 11
private const val ROW_STATUS = 12
private const val ROW_ANSWER = 13

/**
 * The calendar of the phone, which myGlass only reads: Android asks the person for READ_CALENDAR, and WRITE_CALENDAR is not in
 * the manifest. This is the one part of myGlass that speaks with Android of events; what is read of them is decided in Events.kt.
 * Whoever calls it does so only while what wants them is on, and away from the thread that draws: as long as the search of the
 * events is off, and no widget shows them, nothing is asked, not even when myGlass starts.
 */
class PhoneCalendar(private val context: Context) {
    /** Whether Android allows it now. When it takes that back it ends myGlass, which starts again without it. */
    val allowed: Boolean get() = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /**
     * What there is in the calendars that the person sees, from [from] to [to] on the clock of the phone ([zone]), by the time each
     * begins ([byTime]); not what was cancelled or said no to ([counts]). Null when it can't be read, as when it is not allowed:
     * then nothing is known, which is not that nothing is there. What another app wrote in it passes through [told], and may be
     * missing, enormous or wrong: whatever goes wrong while it is read, only its kind is in the log. Once Android has served what was
     * asked for, [served] is told: who asks something else of the calendar after that does not hold this up (search/Planner.kt).
     */
    fun read(from: Long, to: Long, zone: ZoneId = ZoneId.systemDefault(), served: () -> Unit = {}): List<Event>? {
        if (!allowed) return null
        val range = asked(from, to)
        val uri = Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, range.first)
            ContentUris.appendId(it, range.last)
        }.build()
        val began = SystemClock.elapsedRealtime()
        return try {
            context.contentResolver.query(uri, COLUMNS, "${Instances.VISIBLE} = ?", arrayOf("1"), "${Instances.BEGIN} ASC")?.use { rows ->
                // The query has run where the calendar is, which hands the rows over: from here on they are only read here.
                served()
                val all = ArrayList<Event>()
                while (rows.moveToNext()) {
                    if (!counts(rows.intOrNull(STATUS), rows.intOrNull(ANSWER))) continue
                    val id = rows.getLong(ID)
                    val original = rows.longOrNull(ORIGINAL)
                    all += Event(
                        id = id,
                        series = original ?: id,
                        begin = rows.getLong(BEGIN),
                        end = rows.getLong(END),
                        allDay = rows.getInt(ALL_DAY) != 0,
                        title = told(rows.getString(TITLE)),
                        place = told(rows.getString(PLACE)),
                        colour = rows.intOrNull(COLOUR),
                        // One time that was changed of one that repeats is an event of its own, which has no rule.
                        every = everyOf(rows.getString(RULE)) ?: Every.Other.takeIf { original != null || !rows.isNull(DATES) },
                        times = timesOf(rows.getString(RULE)),
                    )
                }
                // How many and how long, which says nothing of what they are.
                Log.i("myGlass", "The calendar: ${all.size} times read in ${SystemClock.elapsedRealtime() - began} ms")
                all.between(from, to, zone).byTime(zone)
            }
        } catch (e: Exception) {
            Log.w("myGlass", "The calendar can't be read: ${e.javaClass.simpleName}")
            null
        }
    }

    /**
     * What is over in the calendars that the person sees, from [from] to [to] on the clock of the phone ([zone]), where the times read
     * by [read] do not go: from the table of the events, one row for each, and not a time for each time of one that repeats, which
     * from years back would be thousands. Of one that does not repeat, its time; of one that repeats and is over, its last time
     * ([time]); not what was cancelled or said no to. Null when it can't be read; in the log how many and in how long, and of an
     * error only its kind, as for the times.
     */
    fun before(from: Long, to: Long, zone: ZoneId = ZoneId.systemDefault()): List<Event>? {
        if (!allowed) return null
        val began = SystemClock.elapsedRealtime()
        return try {
            // Of all day its last moment is a midnight in UTC: a day more on each side, and what is too much is cut in over().
            val asked = "${CalendarContract.Events.VISIBLE} = ? AND ${CalendarContract.Events.DELETED} = ? AND ${CalendarContract.Events.LAST_DATE} >= ? AND ${CalendarContract.Events.LAST_DATE} < ?"
            // In the order of the table, which costs nothing: the same each time for the same calendar (Diary.sameAs). Which comes first
            // is said by those that look through them (apart, nextFirst), and sorting thousands here was time the first answer waited.
            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI, ROWS, asked, arrayOf("1", "0", "${from - DAY}", "${to + DAY}"), CalendarContract.Events._ID,
            )?.use { rows ->
                val all = ArrayList<Entry>()
                while (rows.moveToNext()) {
                    if (!counts(rows.intOrNull(ROW_STATUS), rows.intOrNull(ROW_ANSWER))) continue
                    all += Entry(
                        id = rows.getLong(ROW_ID),
                        start = rows.getLong(ROW_START),
                        end = rows.longOrNull(ROW_END),
                        length = rows.getString(ROW_LENGTH),
                        last = rows.longOrNull(ROW_LAST),
                        allDay = rows.getInt(ROW_ALL_DAY) != 0,
                        title = told(rows.getString(ROW_TITLE)),
                        place = told(rows.getString(ROW_PLACE)),
                        colour = rows.intOrNull(ROW_COLOUR),
                        original = rows.longOrNull(ROW_ORIGINAL),
                        rule = rows.getString(ROW_RULE),
                        dates = rows.getString(ROW_DATES),
                    )
                }
                val over = all.over(from, to, zone)
                // How many and how long, all that the first answer may wait for here, which says nothing of what they are; and not
                // «times», which the line of the times says.
                Log.i("myGlass", "The calendar further back: ${all.size} events read in ${SystemClock.elapsedRealtime() - began} ms")
                over
            }
        } catch (e: Exception) {
            Log.w("myGlass", "The calendar further back can't be read: ${e.javaClass.simpleName}")
            null
        }
    }

    /**
     * How many calendars the person sees: asked only where nothing was read, to tell a phone that has none from one where nothing
     * is planned ([reading]). Null where that can't be told. Nothing else is asked of them, and in the log there is only how many:
     * never their names, nor their accounts.
     */
    fun calendars(): Int? {
        if (!allowed) return null
        return try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI, arrayOf(CalendarContract.Calendars._ID), "${CalendarContract.Calendars.VISIBLE} = ?", arrayOf("1"), null,
            )?.use { it.count }?.also { Log.i("myGlass", "Calendars that can be read: $it") }
        } catch (e: Exception) {
            Log.w("myGlass", "Calendars can't be counted: ${e.javaClass.simpleName}")
            null
        }
    }

    /**
     * Each time that something changes in the calendar, for as long as it is collected: that something did, and nothing of what.
     * If Android does not allow it when that begins it ends at once, and whoever collects begins again once it does.
     */
    val changes: Flow<Unit>
        get() = callbackFlow {
            val watch = object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) {
                    trySend(Unit)
                }
            }
            val watching = allowed && runCatching { context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, watch) }.isSuccess
            if (!watching) close()
            awaitClose { if (watching) context.contentResolver.unregisterContentObserver(watch) }
        }.conflate()

    /**
     * What opens that time of [event] in the calendar app of the phone: with when it begins and ends, or of one that repeats it
     * would open another day.
     */
    fun open(event: Event): Intent = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id))
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end)
        .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, event.allDay)
}

/**
 * What the explanation of a phone with no calendar to read opens: the calendar app that may keep the events to itself, by its
 * [name], where it can be told which one ([keeperOf]); else, with no name, the calendar that Android opens, as a touch on the
 * widget does. Where no app opens a new event, nothing ([opens] is null).
 */
class CalendarKeeper(val name: String?, val opens: Intent?)

/**
 * Who opens a new event, which every calendar app does, as Android says it now: the same answer as for the card of a new event
 * ([eventApp]). Asked only where it is to be explained that there is no calendar to read, away from the thread that draws. Nothing
 * of it goes into the log.
 */
fun Context.calendarKeeper(): CalendarKeeper {
    val keeper = eventApp() ?: return CalendarKeeper(null, null)
    val opens = keeper.app?.let { packageManager.getLaunchIntentForPackage(it) }
        ?: return CalendarKeeper(null, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))
    return CalendarKeeper(keeper.name, opens)
}

/**
 * The words that say when an event is, in the language of myGlass's texts, with the names of the days and months in that same
 * one, which the file of those texts says (events_language): whichever of the languages of the phone Android takes the texts by,
 * and however it chooses it, they are never two. The hours as the phone writes them now, of 24 or of 12.
 */
fun Context.eventWords(): Words {
    val texts = resources
    return Words(
        today = texts.getString(R.string.events_today),
        tomorrow = texts.getString(R.string.events_tomorrow),
        yesterday = texts.getString(R.string.events_yesterday),
        now = texts.getString(R.string.events_now),
        untilHour = texts.getString(R.string.events_until_hour),
        allDay = texts.getString(R.string.events_all_day),
        fromHour = texts.getString(R.string.events_from_hour),
        days = texts.getString(R.string.events_days),
        untilDay = texts.getString(R.string.events_until_day),
        hoursSpoken = texts.getString(R.string.events_hours_spoken),
        every = mapOf(
            Every.Day to texts.getString(R.string.events_every_day),
            Every.Week to texts.getString(R.string.events_every_week),
            Every.Month to texts.getString(R.string.events_every_month),
            Every.Year to texts.getString(R.string.events_every_year),
            Every.Other to texts.getString(R.string.events_repeats),
        ),
        untitled = texts.getString(R.string.events_untitled),
        locale = Locale.forLanguageTag(texts.getString(R.string.events_language)),
        hours24 = DateFormat.is24HourFormat(this),
        everyTimes = mapOf(
            Every.Day to texts.getString(R.string.events_every_days),
            Every.Week to texts.getString(R.string.events_every_weeks),
            Every.Month to texts.getString(R.string.events_every_months),
            Every.Year to texts.getString(R.string.events_every_years),
        ),
        untilShort = texts.getString(R.string.events_until_short),
    )
}

private fun Cursor.intOrNull(column: Int): Int? = if (isNull(column)) null else getInt(column)

private fun Cursor.longOrNull(column: Int): Long? = if (isNull(column)) null else getLong(column)
