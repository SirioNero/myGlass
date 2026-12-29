package io.github.sirionero.myglass.widget

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.events.Event
import io.github.sirionero.myglass.events.PhoneCalendar
import io.github.sirionero.myglass.events.Reading
import io.github.sirionero.myglass.events.Words
import io.github.sirionero.myglass.events.eventWords
import io.github.sirionero.myglass.events.monotonic
import io.github.sirionero.myglass.events.nextChange
import io.github.sirionero.myglass.events.reading
import io.github.sirionero.myglass.events.stillAfter
import io.github.sirionero.myglass.home.shows
import io.github.sirionero.myglass.myGlass
import io.github.sirionero.myglass.playing.Told
import io.github.sirionero.myglass.search.opensPage
import io.github.sirionero.myglass.search.search
import io.github.sirionero.myglass.ui.Ask
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * What the calendar of the phone has for the widgets of the events: one for the whole app, which asks Android through the same
 * [PhoneCalendar] as the search. What is in it is decided in Agenda.kt.
 *
 * It reads as long as somebody looks at [now], and not a moment longer: away from the thread that draws, once when somebody begins
 * to look, again when something changes in the calendar and it is still ([stillAfter]), when the next of what it shows begins or
 * ends, at midnight, and when the clock or the time zone of the phone are changed. Never every minute. What it read is said only
 * where it shows something else than what was said ([Agenda.Known.sameAs]): nothing is drawn again for nothing. While nobody looks
 * it listens to nothing, and what it said last stays, only in memory: who comes back sees that until it is read again, a moment
 * later. Once no widget of the events is on the Home, nor can be put back there, it goes ([letGo]). Nothing of an event goes into
 * the log, on disk or anywhere else.
 */
class Agendas private constructor(private val context: Context) {
    private val calendar = PhoneCalendar(context)
    private val said = MutableStateFlow<Agenda?>(null)
    private val asked = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** What there is to show, or null until it is known for the first time. */
    val now: StateFlow<Agenda?> get() = said

    /** Whether Android lets myGlass read the calendar. When it takes that back it ends myGlass, which starts again without it. */
    val allowed: Boolean get() = calendar.allowed

    /** See [invents]. */
    @Volatile private var invented = false

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            said.subscriptionCount.map { it > 0 }.distinctUntilChanged().collectLatest { looked -> if (looked) follow() }
        }
        // The widget may go while nobody looks, as when a hand can't put it back any more: the Home is no longer being changed.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            val app = context.myGlass
            combine(app.home, app.undo.steps) { _, _ -> }.collect { letGo() }
        }
    }

    /**
     * What was read goes where nobody looks at it and no widget on the Home shows the events, nor can be put back there with
     * «Annulla» ([shows]): of no use to anybody any more. While the Home is out of sight it stays, or it would flash when the Home is
     * back. Not what was invented.
     */
    private fun letGo() = synchronized(this) {
        if (said.value != null && said.subscriptionCount.value == 0 && !invented && !context.myGlass.undo.seen().shows(PartKind.Agenda)) said.value = null
    }

    /** Android has just allowed it, which it says to nobody: it is read again at once. */
    fun again() {
        asked.tryEmit(Unit)
    }

    /**
     * Somebody is back on the screen, maybe from a page where Android was asked for the calendar: by the search, or on its page for
     * myGlass. Android says that to nobody, so where it wasn't allowed it is read again; where it was nothing is done.
     */
    fun back() {
        if (said.value == Agenda.Refused && calendar.allowed) asked.tryEmit(Unit)
    }

    /** Debug builds only, for the pictures the CI takes: this is what the calendar has, and it isn't read any more. */
    fun invents(what: Agenda) = synchronized(this) {
        invented = true
        said.value = what
    }

    /** Says [what] was read, unless something was invented meanwhile: then it says nothing, now and after. */
    private fun shows(what: Agenda?): Boolean = synchronized(this) {
        if (!invented) said.value = what
        !invented
    }

    /** All that is listened to while somebody looks, until nobody does: then this is cancelled, and lets go of all of it. */
    private suspend fun follow() = coroutineScope {
        if (invented) return@coroutineScope
        // What is read at once (the clock, the zone, the day, a yes), and the calendar that changed, which is read once it is still.
        val again = Channel<Unit>(Channel.CONFLATED)
        val changed = Channel<Unit>(Channel.CONFLATED)
        val changes = object : BroadcastReceiver() {
            override fun onReceive(from: Context, intent: Intent) {
                again.trySend(Unit)
            }
        }
        val filter = IntentFilter(Intent.ACTION_TIME_CHANGED).apply {
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        context.registerReceiver(changes, filter, Context.RECEIVER_NOT_EXPORTED)
        val told = launch { asked.collect { again.trySend(Unit) } }
        // It ends at once where Android doesn't allow it, and begins again once it does.
        var watch: Job? = null
        try {
            while (true) {
                if (watch?.isActive != true && calendar.allowed) watch = launch { calendar.changes.collect { changed.trySend(Unit) } }
                val at = System.currentTimeMillis()
                val zone = ZoneId.systemDefault()
                // Where nothing is read, Android is asked in the same moment whether there is a calendar to read nothing in. Of what is
                // read the first are kept, and how many more today has is counted in the same moment ([agendaOf]).
                val (read, what) = withContext(Dispatchers.IO) {
                    calendar.read(at, agendaEnd(at, zone), zone).let { all ->
                        all?.let { agendaOf(it, at, zone, DateFormat.is24HourFormat(context)) } to reading(all, calendar::calendars)
                    }
                }
                // What can't be read is not known: what was there stays, which is not that nothing is there.
                val known = when {
                    what == Reading.NoCalendar -> Agenda.NoCalendar(at, zone)
                    read != null -> read
                    !calendar.allowed -> Agenda.Refused
                    else -> said.value
                }
                // What shows the same as before is not said again, or the widget would be drawn again for nothing.
                val was = said.value
                if (!shows(if (was is Agenda.Known && known is Agenda.Known && was.sameAs(known)) was else known)) return@coroutineScope
                val next = read?.events.orEmpty().nextChange(at, zone)
                withTimeoutOrNull((next - System.currentTimeMillis()).coerceAtLeast(0L) + LATE) {
                    select {
                        again.onReceive { }
                        // A calendar that syncs says many times that it changed: it is read once it is still, or every so often.
                        changed.onReceive { changed.stillAfter(monotonic()) }
                    }
                }
            }
        } finally {
            told.cancel()
            watch?.cancel()
            context.unregisterReceiver(changes)
            letGo()
        }
    }

    companion object {
        /** It is read a little after an event begins or ends, so that it is surely over by then. */
        private const val LATE = 50L

        @Volatile private var only: Agendas? = null

        fun of(context: Context): Agendas = only ?: synchronized(this) { only ?: Agendas(context.applicationContext).also { only = it } }
    }
}

/** What the calendar has, for a widget on the Home that shows it: only while the Home is in sight is it read. */
@Composable
fun rememberAgenda(): State<Agenda?> {
    val context = LocalContext.current
    val agendas = remember(context) { Agendas.of(context) }
    LifecycleResumeEffect(agendas) {
        agendas.back()
        onPauseOrDispose { }
    }
    return agendas.now.collectAsStateWithLifecycle()
}

/**
 * What a widget shows anywhere but on the Home, on the page of the widgets and in the editor: events that nobody has, today and
 * tomorrow, as they are at 9:41 of today. Nothing is read.
 */
@Composable
fun rememberAgendaSample(): State<Agenda?> {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(context, configuration) { mutableStateOf(sampleAgenda(context, LocalDate.now(), ZoneId.systemDefault())) }
}

/** Those events on [today]: a coffee that goes on, the dentist, and a dinner tomorrow evening, each in the colour of a calendar. */
fun sampleAgenda(context: Context, today: LocalDate, zone: ZoneId): Agenda.Known {
    fun at(day: LocalDate, hour: Int, minute: Int) = day.atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()
    val tomorrow = today.plusDays(1)
    val events = listOf(
        Event(-1, -1, at(today, 9, 0), at(today, 10, 15), false, context.getString(R.string.agenda_sample_coffee), null, SAMPLE_ORANGE, null),
        Event(-2, -2, at(today, 12, 30), at(today, 13, 0), false, context.getString(R.string.agenda_sample_dentist), null, SAMPLE_BLUE, null),
        Event(-3, -3, at(tomorrow, 20, 0), at(tomorrow, 23, 0), false, context.getString(R.string.agenda_sample_dinner), null, SAMPLE_GREEN, null),
    )
    return Agenda.Known(events, at(today, 9, 41), zone, DateFormat.is24HourFormat(context))
}

/** The colours of three calendars that nobody has: as Android gives them, never seen as they are where they don't stand out. */
private const val SAMPLE_ORANGE = 0xFFFF9A76.toInt()
private const val SAMPLE_BLUE = 0xFF7CB7FF.toInt()
private const val SAMPLE_GREEN = 0xFF8FD07A.toInt()

/** The words the widget is written with, in the language of the texts of myGlass. */
fun Context.agendaWords(): AgendaWords {
    val words = eventWords()
    return AgendaWords(
        words.withHours(of24 = true),
        words.withHours(of24 = false),
        getString(R.string.agenda),
        getString(R.string.playing_refused),
        getString(R.string.events_nothing),
        getString(R.string.agenda_week),
        getString(R.string.events_none),
        getString(R.string.events_none_why),
        getString(R.string.events_line_spoken),
        getString(R.string.events_line_more),
    ) { resources.getQuantityString(R.plurals.agenda_others, it, it) }
}

/** The same words, with the hours of 24 or of 12. */
private fun Words.withHours(of24: Boolean) = Words(today, tomorrow, yesterday, now, untilHour, allDay, fromHour, days, untilDay, hoursSpoken, every, untitled, locale, of24, everyTimes, untilShort)

/**
 * What a widget of the events [shows], in a box of [room] dp as it [stand]s there, for who reads it out: what it says, the events
 * that may be opened from there ([open]), where there is no calendar to read what a touch does, which is to tell [why], and where
 * Android doesn't allow it what it does then, which is to [ask].
 */
@Composable
internal fun agendaTold(spec: WidgetSpec, shows: State<Agenda?>, room: () -> Size, stand: () -> Stand, open: (Event) -> Unit, why: () -> Unit, ask: () -> Unit): Told {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    // The tile may have another size by the time it is read out.
    val measured by rememberUpdatedState(room)
    val standing by rememberUpdatedState(stand)
    val opens by rememberUpdatedState(open)
    val asks by rememberUpdatedState(ask)
    val tells by rememberUpdatedState(why)
    return remember(spec, shows, context, configuration) {
        val words = context.agendaWords()
        fun shown(known: Agenda.Known) = spec.agenda().firstOrNull()?.let { at ->
            spec.base.agenda(spec.parts[at], measured(), standing(), configuration.fontScale).layout.run { lines(known.listed(), known.beyond) }
        }.orEmpty()
        Told(
            said = {
                when (val now = shows.value) {
                    null -> context.getString(R.string.agenda)
                    Agenda.Refused -> "${context.getString(R.string.agenda)}. ${context.getString(R.string.playing_refused)}"
                    is Agenda.Known -> now.told(shown(now), words.at(now.hours24), "${words.nothing} ${words.week}", words.others, words::line)
                    is Agenda.NoCalendar -> now.told(words.at(true), words.none, words.why)
                }
            },
            does = {
                when (val now = shows.value) {
                    Agenda.Refused -> listOf(CustomAccessibilityAction(context.getString(R.string.agenda_ask)) { asks(); true })
                    is Agenda.NoCalendar -> listOf(CustomAccessibilityAction(context.getString(R.string.events_none_title)) { tells(); true })
                    // Each event shown, those in the line of a day too.
                    is Agenda.Known -> shown(now).flatMap { (it.listed as? Listed.Line)?.events ?: listOfNotNull((it.listed as? Listed.Planned)?.event) }.map { event ->
                        CustomAccessibilityAction(context.getString(R.string.open_app, event.title ?: words.at(now.hours24).untitled)) { opens(event); true }
                    }
                    null -> emptyList()
                }
            },
        )
    }
}

/**
 * Asks to read the calendar: first in our words, then Android does. One yes is for the search too, where the events are then on,
 * unless somebody said otherwise there ([io.github.sirionero.myglass.search.Search.calendarGiven]). A no is a no: nothing asks again
 * by itself. After two Android says no at once, without asking: then its page for myGlass opens, where it can still be allowed,
 * and the question waits under it until it is.
 */
@Composable
internal fun AllowCalendar(close: () -> Unit) {
    val context = LocalContext.current
    val agendas = remember(context) { Agendas.of(context) }
    var asked by remember { mutableLongStateOf(0L) }
    fun given() {
        context.search.calendarGiven()
        agendas.again()
        close()
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { yes ->
        when {
            yes -> given()
            SystemClock.uptimeMillis() - asked < ANSWERED_ALONE -> context.opensPage()
            else -> close()
        }
    }
    LifecycleResumeEffect(agendas) {
        if (agendas.allowed) given()
        onPauseOrDispose { }
    }
    Ask(
        stringResource(R.string.agenda_ask),
        stringResource(R.string.agenda_ask_detail),
        no = stringResource(R.string.not_now),
        yes = stringResource(R.string.go_on),
        close = close,
    ) {
        asked = SystemClock.uptimeMillis()
        ask.launch(Manifest.permission.READ_CALENDAR)
    }
}

/** Sooner than this, it was Android that said no, and not the person. */
private const val ANSWERED_ALONE = 500L
