package io.github.sirionero.myglass.widget

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/** What the phone knows at this moment, for the widgets to show. */
data class Live(
    val now: ZonedDateTime,
    val battery: Int = 100,
    val charging: Boolean = false,
    val alarm: ZonedDateTime? = null,
    /** Part of the storage in use, 0 to 1. */
    val storage: Float = 0f,
    val hours24: Boolean = true,
    val locale: Locale = Locale.getDefault(),
    val torch: Boolean = false,
)

/** The placeholders the editor offers, in the order it shows them. */
val PLACEHOLDERS = listOf(
    "time", "hour", "minute", "second", "weekday", "day", "month", "year", "date", "week",
    "battery", "alarm", "storage", "until:12-25",
)

private val placeholder = Regex("\\{([A-Za-z]+)(?::([^}]*))?\\}")

/**
 * Writes the moment into a text: "{weekday} {day}" becomes "mercoledì 23". A placeholder in capitals
 * gives capitals ({WEEKDAY}), with a 3 it gives the short form ({weekday:3}). One that doesn't exist
 * stays as it is written, so that a typo can be seen.
 */
fun fill(text: String, live: Live): String = placeholder.replace(text) { match ->
    val word = match.groupValues[1]
    val option = match.groupValues[2]
    val value = value(word.lowercase(Locale.ROOT), option, live) ?: return@replace match.value
    if (word.length > 1 && word.all { it.isUpperCase() }) value.uppercase(live.locale) else value
}

/**
 * The same text at its longest, by the letters: on the day and in the month with the longest names, and with two digits
 * wherever there can be two. For what is worked out once and has to hold for every day: how much of its box a text covers.
 */
fun longest(text: String, live: Live): String {
    fun on(month: Int, day: DayOfWeek): String {
        // From the 20th on and at midnight, the day and the hour have two digits, on a clock of 12 hours too.
        val then = live.now.withDayOfMonth(20).withMonth(month).with(TemporalAdjusters.nextOrSame(day)).withHour(0).withMinute(0)
        return fill(text, live.copy(now = then, battery = 100, storage = 1f, alarm = then))
    }
    val month = (1..12).maxBy { on(it, DayOfWeek.MONDAY).length }
    return DayOfWeek.entries.map { on(month, it) }.maxBy { it.length }
}

private fun value(word: String, option: String, live: Live): String? {
    val now = live.now
    val style = if (option == "3") TextStyle.SHORT else TextStyle.FULL
    fun two(n: Int) = n.toString().padStart(2, '0')
    fun hour(at: ZonedDateTime) = if (live.hours24) two(at.hour) else ((at.hour + 11) % 12 + 1).toString()
    return when (word) {
        "time" -> "${hour(now)}:${two(now.minute)}"
        "hour" -> hour(now)
        "minute" -> two(now.minute)
        "second" -> two(now.second)
        "weekday" -> now.dayOfWeek.getDisplayName(style, live.locale)
        "day" -> now.dayOfMonth.toString()
        "month" -> now.month.getDisplayName(style, live.locale)
        "year" -> now.year.toString()
        "date" -> now.format(DateTimeFormatter.ofPattern(if (monthFirst(live.locale)) "MMMM d" else "d MMMM", live.locale))
        "week" -> now.get(WeekFields.of(live.locale).weekOfWeekBasedYear()).toString()
        "battery" -> "${live.battery}%"
        "alarm" -> live.alarm?.let { "${hour(it)}:${two(it.minute)}" } ?: "–"
        "storage" -> "${(live.storage * 100).toInt()}%"
        "until" -> daysUntil(now.toLocalDate(), option)?.toString()
        else -> null
    }
}

private fun monthFirst(locale: Locale): Boolean = locale.language == "en" && locale.country in setOf("US", "")

/** Days to a date: "2027-06-01" once, "12-25" every year. */
fun daysUntil(today: LocalDate, date: String): Long? = runCatching {
    if (date.length > 5) return@runCatching ChronoUnit.DAYS.between(today, LocalDate.parse(date))
    val day = MonthDay.parse("--$date")
    val next = day.atYear(today.year).let { if (it.isBefore(today)) day.atYear(today.year + 1) else it }
    ChronoUnit.DAYS.between(today, next)
}.getOrNull()

/** How far along something is, 0 to 1. */
fun measure(what: Measure, live: Live): Float {
    val now = live.now
    val day = (now.hour * 3600 + now.minute * 60 + now.second) / 86400f
    return when (what) {
        Measure.Battery -> live.battery / 100f
        Measure.Storage -> live.storage
        Measure.Hour -> (now.minute * 60 + now.second) / 3600f
        Measure.Day -> day
        Measure.Week -> (now.get(WeekFields.of(live.locale).dayOfWeek()) - 1 + day) / 7f
        Measure.Month -> (now.dayOfMonth - 1 + day) / now.toLocalDate().lengthOfMonth()
        Measure.Year -> (now.dayOfYear - 1 + day) / now.toLocalDate().lengthOfYear()
    }.coerceIn(0f, 1f)
}

/** Whether the widget changes every second and not every minute. */
fun WidgetSpec.needsSeconds(): Boolean = parts.any {
    (it.kind == PartKind.Text && it.text.contains("{second", ignoreCase = true)) || (it.kind == PartKind.Dial && it.seconds)
}
