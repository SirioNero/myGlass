package io.github.sirionero.myglass.search

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.EnumSet
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/*
 * The day and the hour written in words in what is typed in the search, for a new event: «dentista martedì alle 15», «cena sabato
 * 20:30», «12 gennaio ferie», «riunione domani dalle 9 alle 10», in Italian and in English together, whatever the language of the
 * phone. What is left once they are taken away is the title. Pure, with tests (WrittenTest, WrittenPhrasesTest): it runs at every
 * letter, and goes through what is typed once, a word at a time, with no expression that could go back over it.
 *
 * What is typed goes nowhere from here. The page of a new event in the calendar of the phone gets it ([extras]) only with a touch on
 * the row that says so, and the person looks at it there before saving it: where the words are not enough this says the most
 * common thing, but where an event may not be meant at all it says nothing. The rules are in .claude/note/ricerca-scrivere.md.
 */

/**
 * An event written in what is typed: its [title], what is left of the words once the day and the hour are taken away, with its
 * capitals and its accents; and when, on the clock of the phone. One with no [begin] is all day, from its [first] day to its [last].
 * One with a [begin] has an [end] where that is written («dalle 9 alle 10»), on its [last] day, which is the next one where it goes
 * on after midnight; where how long it lasts is written instead («per due ore»), [lasts] says it, and the end is so long after the
 * begin even where the clock jumps. Where the clock goes back an hour and the begin is in the hour that comes twice, [secondTime] says
 * whether it is the second one («tra due ore» typed at 01:50 that night). Of one that repeats, [every] says how often. [by] says what
 * of the words it was understood by.
 */
data class Written(
    val title: String,
    val first: LocalDate,
    val last: LocalDate = first,
    val begin: LocalTime? = null,
    val end: LocalTime? = null,
    val lasts: Duration? = null,
    val every: Repeat? = null,
    val by: Clue,
    val secondTime: Boolean = false,
) {
    val allDay: Boolean get() = begin == null
}

/**
 * What says when an event is, the surest of what the words said: an [Hour] («alle 15», «15:30», «dalle 9», «tra due ore»; not «stasera»,
 * that says only a part of the day), a [Date] with its month («12 gennaio», «12/1», «dal 3 al 10 agosto»), a [Weekday] («martedì»,
 * «ogni lunedì»), a day [FromToday] («oggi», «domani», «stasera», «tra tre giorni»), a day of the month by its number alone
 * ([DayNumber]: «il 12», «il primo del mese»), or only how [Often] («ogni mese»). Who shows the event decides by it whether to: one with
 * no hour nor date may be no event at all («meteo domani»).
 */
enum class Clue { Hour, Date, Weekday, FromToday, DayNumber, Often }

/** How often one repeats: every so many ([times]) days, weeks, months or years ([unit]); of the weeks, on these [days] where they are said. */
data class Repeat(val unit: ChronoUnit, val times: Int = 1, val days: Set<DayOfWeek> = emptySet()) {
    /** As a calendar writes it (`RRULE`, RFC 5545): «FREQ=WEEKLY;BYDAY=MO,TH». */
    val rule: String
        get() = buildString {
            append("FREQ=").append(
                when (unit) {
                    ChronoUnit.DAYS -> "DAILY"
                    ChronoUnit.WEEKS -> "WEEKLY"
                    ChronoUnit.MONTHS -> "MONTHLY"
                    else -> "YEARLY"
                },
            )
            if (times > 1) append(";INTERVAL=").append(times)
            if (days.isNotEmpty()) append(";BYDAY=").append(days.sorted().joinToString(",") { it.name.take(2) })
        }
}

/** The names that the page of a new event reads, as Android writes them in `CalendarContract`: `Events.TITLE`, `EXTRA_EVENT_BEGIN_TIME`… */
internal const val EVENT_TITLE = "title"
internal const val EVENT_BEGIN = "beginTime"
internal const val EVENT_END = "endTime"
internal const val EVENT_ALL_DAY = "allDay"
internal const val EVENT_RULE = "rrule"

/** The longest text that is read for an event: a longer one was pasted, and is not one. */
const val LONGEST_WRITTEN = 200

/**
 * The event written in [typed], at [now] on the clock of the phone ([zone]); null where there is none. [locale] says only in which
 * order a day and a month are written in numbers («12/1»): in that of its country. The words are those of Italian and of English
 * together, whatever the language, with or without accents and capitals. A text longer than [longest] is not read.
 *
 * Read as an [alarm] (Errand.kt), what is said after the words that wake is read as the clock that sets it hears it: «set an alarm for
 * 7» is at 7, and an hour from 1 to 3 with nothing else is the first of the night and of the afternoon to come ([readings]); an hour
 * that the clock skips that night is none.
 */
fun writtenIn(typed: String, now: Long, zone: ZoneId, locale: Locale, longest: Int = LONGEST_WRITTEN, alarm: Boolean = false): Written? {
    if (typed.length > longest) return null
    val tokens = tokens(typed)
    if (tokens.isEmpty()) return null
    val reading = Reading(tokens, monthFirst(locale), alarm)
    val heard = reading.heard() ?: return null
    if (heard.clash || !heard.strong) return null
    val title = title(typed, tokens, reading.taken) ?: return null
    // Of an hour with no day the day is today or tomorrow: where what is left looks like a day that was not read, better nothing.
    if (heard.dayless && reading.daylike()) return null
    return heard.at(title, hint(tokens, reading.taken), early(tokens, reading.taken), Instant.ofEpochMilli(now).atZone(zone), zone, alarm)
}

/**
 * How long all of [text] says that a timer is to run, in seconds: «10 minuti», «dieci minuti», «1 ora e 20», «mezz'ora», «un quarto
 * d'ora», «2 minutes and 30 seconds», «1h30», «1,5 ore»; from one second to a day ([LONGEST_TIMER]). Null where it says anything else
 * too, or no whole second: «10 minuti per la pasta», «alle 15», «25 ore». Signs at its end don't count. For Errand.kt.
 */
internal fun lengthOf(text: String): Long? {
    if (text.length > LONGEST_WRITTEN) return null
    val all = tokens(text)
    val end = all.indexOfLast { it.kind != Shape.Sign || it.plain !in CLOSING } + 1
    if (end == 0) return null
    val t = all.subList(0, end)
    val read = Reading(t, monthFirst = false).span(0) ?: return null
    if (read.next != t.size) return null
    val whole = Math.round(read.value)
    return whole.takeIf { kotlin.math.abs(read.value - whole) < 1e-6 && whole in 1..LONGEST_TIMER }
}

/**
 * What the page of a new event in the calendar of the phone is given (`Intent.ACTION_INSERT` on `CalendarContract.Events`), by the
 * names that Android reads: the title; whether it is all day; the begin and the end in milliseconds, on the clock of the phone
 * ([zone]), and of one all day the midnights in UTC of its first day and of the day after its last one, as Android has them; how it
 * repeats (`RRULE`). An end that is not written is an hour after the begin, an hour of time where the clock jumps: without one, some
 * calendars end it when it is opened.
 */
fun Written.extras(zone: ZoneId): Map<String, Any> {
    val extras = LinkedHashMap<String, Any>()
    extras[EVENT_TITLE] = title
    extras[EVENT_ALL_DAY] = allDay
    val begins = begins(zone)
    extras[EVENT_BEGIN] = begins
    extras[EVENT_END] = ends(zone) ?: (begins + AN_HOUR)
    every?.let { extras[EVENT_RULE] = it.rule }
    return extras
}

private const val AN_HOUR = 3_600_000L

/** When it begins, in milliseconds: of one all day, the midnight in UTC that begins its first day. */
fun Written.begins(zone: ZoneId): Long =
    begin?.let { ZonedDateTime.of(first, it, zone).second(secondTime).toInstant().toEpochMilli() } ?: first.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun ZonedDateTime.second(second: Boolean): ZonedDateTime = if (second) withLaterOffsetAtOverlap() else this

/** When it is over, in milliseconds, where that is written (else null, and the page of the calendar is given an hour): of one all day, the midnight in UTC after its last day. */
fun Written.ends(zone: ZoneId): Long? {
    val begin = begin ?: return last.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val from = ZonedDateTime.of(first, begin, zone).second(secondTime)
    lasts?.let { return from.plus(it).toInstant().toEpochMilli() }
    val at = ZonedDateTime.of(last, end ?: return null, zone)
    // Where the clock goes back an hour, the end is the second time of that hour if the first is not after the begin.
    return listOf(at, at.withLaterOffsetAtOverlap()).map { it.toInstant().toEpochMilli() }.firstOrNull { it > from.toInstant().toEpochMilli() }
}

private val MONTH_FIRST = ConcurrentHashMap<Locale, Boolean>()

/**
 * Whether the country of [locale] writes the month before the day in a date of numbers, as the United States do: there «12/1» is the
 * first of December. It is the order of its short dates, as Java has them.
 */
internal fun monthFirst(locale: Locale): Boolean = MONTH_FIRST.getOrPut(locale) {
    val pattern = runCatching { DateTimeFormatterBuilder.getLocalizedDateTimePattern(FormatStyle.SHORT, null, IsoChronology.INSTANCE, locale) }.getOrDefault("d/M/y")
    pattern.indexOf('M') in 0 until pattern.indexOf('d')
}

// The words.

private enum class Stretch { Minute, Hour, Day, Week, Month, Year }

/** A part of the day: what it says of an hour that can be read two ways, and the hour of one that says no other. */
private enum class Part { Morning, Afternoon, Evening, Night }

/** The numbers written as words, in Italian and in English: «alle tre», «tra due giorni», «for two hours». */
private val NUMBER_WORDS: Map<String, Int> = HashMap<String, Int>().apply {
    "un uno una".split(' ').forEach { put(it, 1) }
    ("due tre quattro cinque sei sette otto nove dieci undici dodici tredici quattordici quindici sedici diciassette diciotto " +
        "diciannove venti ventuno ventidue ventitre ventiquattro").split(' ').forEachIndexed { i, word -> put(word, i + 2) }
    ("one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen " +
        "twenty").split(' ').forEachIndexed { i, word -> put(word, i + 1) }
    mapOf("venticinque" to 25, "trenta" to 30, "trentacinque" to 35, "quaranta" to 40, "quarantacinque" to 45, "cinquanta" to 50, "cinquantacinque" to 55)
        .forEach { (word, n) -> put(word, n) }
    put("thirty", 30)
    put("forty", 40)
    put("fifty", 50)
}

/** The minutes that are written as words after an hour: «e dieci», «e venticinque», «at three thirty». */
private val MINUTE_WORDS = setOf(
    "cinque", "dieci", "quindici", "venti", "venticinque", "trenta", "trentacinque", "quaranta", "quarantacinque", "cinquanta",
    "cinquantacinque", "five", "ten", "fifteen", "twenty", "thirty", "forty", "fifty",
)

/** The tens of English, that a unit can follow: «twenty-five», «forty five». */
private val TENS = setOf("twenty", "thirty", "forty", "fifty")
private val ONE = setOf("un", "uno", "una", "a", "an", "one")

/**
 * The units of how long, as Italian and English write them. Of the minutes also what is still being typed after «min», and can be
 * nothing else: «tra 20 minu», «timer di 10 minut». So the card that it makes stays while the word is finished, and what is under it
 * does not jump by its height at two letters of it.
 */
private val UNITS_IT = mapOf(
    "minuto" to Stretch.Minute, "minuti" to Stretch.Minute, "min" to Stretch.Minute, "minu" to Stretch.Minute, "minut" to Stretch.Minute,
    "ora" to Stretch.Hour, "ore" to Stretch.Hour, "h" to Stretch.Hour,
    "giorno" to Stretch.Day, "giorni" to Stretch.Day, "gg" to Stretch.Day, "settimana" to Stretch.Week, "settimane" to Stretch.Week,
    "mese" to Stretch.Month, "mesi" to Stretch.Month, "anno" to Stretch.Year, "anni" to Stretch.Year,
)
private val UNITS_EN = mapOf(
    "minute" to Stretch.Minute, "minutes" to Stretch.Minute, "min" to Stretch.Minute, "mins" to Stretch.Minute, "minu" to Stretch.Minute,
    "minut" to Stretch.Minute, "hour" to Stretch.Hour,
    "hours" to Stretch.Hour, "hr" to Stretch.Hour, "hrs" to Stretch.Hour, "h" to Stretch.Hour, "day" to Stretch.Day, "days" to Stretch.Day,
    "week" to Stretch.Week, "weeks" to Stretch.Week, "month" to Stretch.Month, "months" to Stretch.Month, "year" to Stretch.Year, "years" to Stretch.Year,
)

private val PARTS = mapOf(
    "mattina" to Part.Morning, "mattino" to Part.Morning, "mattinata" to Part.Morning, "morning" to Part.Morning,
    "pomeriggio" to Part.Afternoon, "afternoon" to Part.Afternoon, "sera" to Part.Evening, "serata" to Part.Evening,
    "evening" to Part.Evening, "notte" to Part.Night, "nottata" to Part.Night, "night" to Part.Night,
)

/** The words that say a day and a part of it together. */
private val DAY_PARTS = mapOf(
    "stasera" to (0 to Part.Evening), "stamattina" to (0 to Part.Morning), "stamani" to (0 to Part.Morning),
    "stamane" to (0 to Part.Morning), "stanotte" to (0 to Part.Night), "domattina" to (1 to Part.Morning), "tonight" to (0 to Part.Evening),
    "tonite" to (0 to Part.Evening),
)

private val MONTHS: Map<String, Int> = HashMap<String, Int>().apply {
    "gennaio febbraio marzo aprile maggio giugno luglio agosto settembre ottobre novembre dicembre".split(' ').forEachIndexed { i, m -> put(m, i + 1) }
    "january february march april may june july august september october november december".split(' ').forEachIndexed { i, m -> put(m, i + 1) }
}

/** The months cut short, after a day: «12 gen», «3 sett.», «12 Jan». */
private val SHORT_MONTHS = mapOf(
    "gen" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "mag" to 5, "giu" to 6, "lug" to 7, "ago" to 8, "set" to 9, "sett" to 9, "ott" to 10,
    "nov" to 11, "dic" to 12, "jan" to 1, "jun" to 6, "jul" to 7, "aug" to 8, "sep" to 9, "sept" to 9, "oct" to 10, "dec" to 12,
)

/** The months that come before the day, as in English: «January 12», «Jan 12th». Of Italian, «Marzo 12» is not a date. */
private val MONTHS_BEFORE: Map<String, Int> =
    "january february march april may june july august september october november december".split(' ').withIndex().associate { (i, m) -> m to i + 1 } +
        mapOf("jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "jun" to 6, "jul" to 7, "aug" to 8, "sep" to 9, "sept" to 9, "oct" to 10, "nov" to 11, "dec" to 12)

/**
 * The days of the week cut short: «dinner Sat 8pm», «lun 18», «dentist 3pm tue». Only where a day, an hour or a part of the day follows
 * them, an hour comes right before, or «on»: «sun cream» is not Sunday. Not «mar», that is March too.
 */
private val SHORT_WEEKDAYS = mapOf(
    "mon" to DayOfWeek.MONDAY, "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY, "wed" to DayOfWeek.WEDNESDAY,
    "thu" to DayOfWeek.THURSDAY, "thur" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY, "fri" to DayOfWeek.FRIDAY,
    "sat" to DayOfWeek.SATURDAY, "sun" to DayOfWeek.SUNDAY, "lun" to DayOfWeek.MONDAY, "mer" to DayOfWeek.WEDNESDAY,
    "gio" to DayOfWeek.THURSDAY, "ven" to DayOfWeek.FRIDAY, "sab" to DayOfWeek.SATURDAY, "dom" to DayOfWeek.SUNDAY,
    "giov" to DayOfWeek.THURSDAY, "merc" to DayOfWeek.WEDNESDAY,
)

/** Tomorrow, as it is written in a hurry: «dinner tmrw at 8», «dmn alle 15». */
private val TOMORROW = mapOf("tmrw" to 1, "tmr" to 1, "dmn" to 1)

/**
 * Of the days cut short, those that are names too: with a capital, not at the start of what is typed, a name («cena con Gio alle 20»,
 * «dinner with Dom at 8»). «Lun», «Mer», «Ven», «Sab» are no names: with a capital they are days («dentista Lun alle 15»).
 */
private val NAMED_SHORT = setOf("gio", "dom")

/** The days of the week in more than one, that say how one repeats: «tutte le domeniche», «on Mondays». */
private val PLURAL_WEEKDAYS = mapOf(
    "mondays" to DayOfWeek.MONDAY, "tuesdays" to DayOfWeek.TUESDAY, "wednesdays" to DayOfWeek.WEDNESDAY, "thursdays" to DayOfWeek.THURSDAY,
    "fridays" to DayOfWeek.FRIDAY, "saturdays" to DayOfWeek.SATURDAY, "sundays" to DayOfWeek.SUNDAY, "sabati" to DayOfWeek.SATURDAY,
    "domeniche" to DayOfWeek.SUNDAY,
)

private val NOON = setOf("mezzogiorno", "mezzodi", "noon", "midday")
/** The words of a street, before a date in letters that is its name: «via 20 Settembre», «piazza 4 Novembre». */
private val STREETS = setOf("via", "viale", "piazza", "piazzale", "largo", "vicolo", "contrada", "borgo")
/** What can come after a day said by its number alone, «the 12th», «il 12»: not «5th Avenue», «1° piano», «3rd place». */
private val AFTER_A_DAY = setOf("at", "alle", "all", "ore", "h", "from", "dalle", "dall", "dal", "to", "al", "and", "e", "for", "per", "until", "fino")
private val MIDNIGHT = setOf("mezzanotte", "midnight")
private val HOUR_WORDS = setOf("ore", "h")
private val ARTICLES = setOf("il", "l", "lo", "the")
private val DAY_LEADS = setOf("di", "del", "dell", "dal", "dall", "da", "per", "entro", "on", "by", "for", "from")
private val NEXT = setOf("prossimo", "prossima", "next")
private val THIS = setOf("questo", "questa", "this")
/** What makes «il lunedì» one Monday: «il lunedì dopo», «il lunedì successivo». */
private val ONE_DAY = setOf("dopo", "successivo", "seguente", "prima", "precedente", "prossimo", "prossima", "scorso", "scorsa")
private val WEEK_WORDS = setOf("settimana", "week")

/** The weeks, the months and the years that «prossimo» and «next» say the next one of. */
private val PERIODS = mapOf(
    "settimana" to Stretch.Week, "week" to Stretch.Week, "mese" to Stretch.Month, "month" to Stretch.Month, "anno" to Stretch.Year,
    "year" to Stretch.Year,
)

/** What makes «la prossima settimana», «il prossimo anno» before it the name of something, and no time: «settimana bianca», «anno scolastico». */
private val NAMED_PERIODS = setOf("bianca", "santa", "scolastico", "accademico")

/** What says that something begins with the week, the month, the year after it: «dalla settimana prossima», «starting next month». */
private val FROM_WORDS = setOf("da", "dal", "dall", "dalla", "from", "starting")

/** What makes a day of the week a kind of day, and not one: «una domenica», «a Sunday». */
private val INDEFINITE = setOf("un", "uno", "una", "a", "an", "some", "qualche", "any", "qualsiasi", "qualunque")
private val OF_WORDS = setOf("di", "del", "della", "dello", "dei", "delle", "degli", "dell", "of")
private val OF = setOf("di", "of")
private val ORDINALS = setOf("st", "nd", "rd", "th")
private val DEGREES = setOf("°", "º")
private val FROM_DAY = setOf("dal", "dall", "da", "from")
private val TO_DAY = setOf("al", "all", "a", "to", "till", "until", "through", "thru")
private val TO_TIME = setOf("alle", "all", "a", "to", "till", "until", "til")
private val UNTIL = setOf("until", "till", "til")
private val AND = setOf("e", "and")
private val LE = setOf("le", "l")
private val DASHES = setOf("-", "–", "—")
private val EVERY = setOf("ogni", "every", "each")
private val ALL_THE = setOf("i", "gli", "le")
private val OTHER = setOf("other", "altro", "altra")
private val LIST_AND = setOf("e", "ed", "and")
private val HALF = setOf("mezza", "mezzo")
private val PART_LEADS = setOf("di", "del", "della", "dell", "in", "nel", "nella", "at")
private val ALONE_PART_LEADS = setOf("di", "la", "in", "nel", "nella", "at")

/** What can come right after the digits of an hour or of a day: «3pm», «12th», «1h». */
private val SUFFIXES = setOf("am", "pm", "st", "nd", "rd", "th", "h", "min")
private val MONEY = setOf("€", "$", "£", "¥", "₹", "¢")
private val MATH = setOf("×", "*", "+", "=", "^", "÷", "%", "‰", "#")

/**
 * What may end what is said after the minutes of the hours, beside what is said for kindness: that it is about so much, «tra un'ora e
 * venti circa», «più o meno», «an hour and twenty or so», and «ok», «okay», as a voice ends what it asks. They stay in the title.
 */
private val ROUGHLY = listOf(listOf("circa"), listOf("piu", "o", "meno"), listOf("or", "so"), listOf("ok"), listOf("okay"))

/** What a number that is not an hour nor a day is followed by: «15 euro», «3 persone», «2 kg», «15 minuti». */
private val UNIT_WORDS = (
    "euro eur euros dollari dollaro dollars dollar usd sterline pounds gbp chf franchi " +
        "kg g gr grammi etti hg mg l lt litri litro ml cl dl km m cm mm metri metro miglia miles mi ft piedi pollici inches " +
        "gb mb tb kb persone persona people person pezzi pezzo pz pcs volte times x posti seats percento percent cento gradi degrees " +
        "kcal cal calorie calories punti points giri rpm secondi seconds sec minuti minuto minutes ore hours giorni days settimane " +
        "weeks mesi months anni years anno year cup cups tazza tazze tazzina tazzine cucchiaio cucchiai cucchiaino cucchiaini tbsp tsp oz " +
        "lb lbs bicchiere bicchieri"
    ).split(' ').toHashSet()

/** The words that alone don't make a title, in Italian and in English. */
private val LITTLE = (
    "a an and at by for from in of on or the to with il lo la i gli le l un uno una di da del dello della dei degli delle dal " +
        "dallo dalla dai dagli dalle dall al allo alla ai agli alle all e ed o per con su sul sulla tra fra nel nello nella nei " +
        "negli nelle dell ne fino until till"
    ).split(' ').toHashSet()

/**
 * The same, for who reads a title: after the word of an alarm they make no name («sveglia per la palestra»), where another word is who
 * is to be woken («sveglia Anna»), and that is an event (Plan.kt); an alarm that the clock sets has nothing else (Errand.kt).
 */
internal val LITTLE_WORDS: Set<String> = LITTLE

/** What is done in the evening, and in the morning: they say the half of the day of an hour that can be read two ways. */
private val EVENING_WORDS = (
    "cena cenetta cenone apericena aperitivo aperitivi dinner supper drink drinks cocktail cocktails birra birre beer beers cinema " +
        "film movie movies teatro theatre theater concerto concert spettacolo show festa party discoteca disco karaoke pizza pizzata " +
        "opera gig"
    ).split(' ').toHashSet()
private val MORNING_WORDS = setOf("colazione", "breakfast")

/** What says that the number after it is a price or a version, and no hour: «costa 12.50», «versione 2.15». */
private val PRICED = setOf("costa", "costano", "costo", "prezzo", "price", "cost", "costs", "versione", "version", "ver", "release")

/** The seconds, that only a timer has: «90 secondi», «30 sec»; and, as of the minutes, what is still being typed after «sec». */
private val SECOND_WORDS = setOf("secondi", "secondo", "sec", "secs", "seconds", "second", "seco", "secon")

/** The quarters of an hour of a timer: «un quarto d'ora», «tre quarti d'ora», «a quarter of an hour», «un'ora e un quarto». */
private val QUARTERS = setOf("quarto", "quarti", "quarter", "quarters")

/**
 * The units of a timer as a clock writes them, a letter joined to the number: «10m», «2h 30m», «90s»; and what is still being typed
 * of «10min» and «90sec», so the card stays from the first letter. Spaced, «10 m» is metres, and nothing.
 */
private val SHORT_UNITS = mapOf("h" to 3600L, "m" to 60L, "mi" to 60L, "s" to 1L, "se" to 1L)

/** The numbers that a timer says as words beyond those of [NUMBER_WORDS]: «novanta secondi», «sixty seconds». */
private val TIMER_NUMBERS = mapOf("sessanta" to 60, "novanta" to 90, "sixty" to 60, "ninety" to 90)

/** The longest that a timer runs, as the clocks take it (`AlarmClock.EXTRA_LENGTH`): a day. */
const val LONGEST_TIMER = 86_400L

/**
 * What leaves early: of these, an hour from 4 to 7 with nothing else is of the morning («volo alle 6», «aereo alle 6», «alarm at 5»),
 * and so it is with the words that wake somebody («svegliami alle 6»).
 */
private val EARLY_WORDS = setOf("volo", "aereo", "treno", "partenza", "sveglia", "svegliami", "svegliarmi", "svegliaci", "svegliarci", "svegliare", "flight", "train", "alarm")

/**
 * «wake» leaves early only where it wakes somebody, as an alarm does: «wake me up at 6:30», «wake us at 5». A wake for somebody who has
 * died is of the evening, «funeral wake at 6», and so is «wake for grandpa at 5». They are words of an alarm too, before the word of it:
 * «set me an alarm for 7am», «set up alarms at 6» (Plan.kt, Errand.kt).
 */
internal val WOKEN = setOf("me", "us", "up")

/**
 * Whose the alarm or the timer is, which is nobody to wake either: «set my alarm at 7», «metti la mia sveglia alle 7», «metti le mie
 * sveglie», «metti il mio timer di 10 minuti», «set my timer for 10 minutes».
 */
internal val MINE = setOf("my", "mia", "mie", "mio", "miei")

/**
 * «sveglie» and «alarms» leave early only where all the title is of an alarm, with what sets it, how early, for whom, whose and the little
 * words: «metti le sveglie alle 6», «alarms at 5», «set alarms very early at 6», «set up alarms at 6». Things to do with them are of the
 * afternoon: «check alarms at 5», «comprare sveglie alle 5».
 */
private val ALARMS_EARLY = setOf("sveglie", "alarms")

/** The words of the search for the events: «impegni domani» looks for them, and writes none. */
private val SEARCH_WORDS = setOf(
    "impegni", "impegno", "appuntamenti", "appuntamento", "agenda", "calendario", "events", "event", "appointments", "appointment", "calendar",
)

/**
 * Names that have a day or an hour in them, and are not when anything is: songs, holidays. Their words are left as they are, so «Ruby
 * Tuesday» is no event, and «Ruby Tuesday domani» is one called so.
 */
private val NAMES: Map<String, List<List<String>>> = listOf(
    "ruby tuesday", "manic monday", "blue monday", "black friday", "cyber monday", "good friday", "fat tuesday", "super tuesday",
    "giving tuesday", "saturday night fever", "saturday night live", "friday night lights", "friday i m in love", "sunday bloody sunday",
    "lazy sunday", "martedi grasso", "giovedi grasso", "venerdi santo", "giovedi santo", "sabato santo", "domenica bestiale",
    "domani e un altro giorno", "tomorrow never dies", "tomorrow never knows", "stasera mi butto", "thank god it s friday",
    "wednesday addams", "friday night funkin", "tuesday s gone", "la domenica sportiva", "h 24", "24/7", "7/7",
).map { it.split(' ') }.groupBy { it[0] }

// The pieces of what is typed.

private enum class Shape { Word, Number, Sign }

/**
 * A piece of what is typed, from [from] to [to]: a word, as it is compared ([plain]: without accents and capitals); a number with the
 * signs between its digits («15:30», «12/1/2027»); or a sign. [spaced] where something keeps it apart from the one before it: a space,
 * an apostrophe, or the start. [cased] where a word has capitals and small letters both, as a name has: «Gio», «iPhone», not «GIO».
 */
private class Token(val from: Int, val to: Int, val kind: Shape, val plain: String, val spaced: Boolean, val cased: Boolean = false) {
    /** Of a number, its groups of digits and the signs between them: «15:30» is 15 and 30, and «:». */
    val groups: List<String> = if (kind == Shape.Number) plain.split(':', '.', '/', '-', ',') else emptyList()
    val signs: String = if (kind == Shape.Number) plain.filter { it !in '0'..'9' } else ""

    /** Of a number of no more than four digits and nothing else, its value. */
    val value: Int? = if (kind == Shape.Number && signs.isEmpty() && plain.length <= 4) plain.toInt() else null
}

private const val NUMBER_SIGNS = ":./-,"

/** What is typed, cut into its pieces: once from its start to its end. */
private fun tokens(text: String): List<Token> {
    val out = ArrayList<Token>()
    var i = 0
    var spaced = true
    while (i < text.length) {
        val c = text.codePointAt(i)
        val size = Character.charCount(c)
        when {
            isGap(c) || isApostrophe(c) -> {
                spaced = true
                i += size
            }
            c in '0'.code..'9'.code -> {
                val start = i
                i++
                while (i < text.length) {
                    val d = text[i]
                    if (d in '0'..'9' || (d in NUMBER_SIGNS && i + 1 < text.length && text[i + 1] in '0'..'9')) i++ else break
                }
                out += Token(start, i, Shape.Number, text.substring(start, i), spaced)
                spaced = false
            }
            Character.isLetter(c) || (Character.isDigit(c) && c >= 128) -> {
                val start = i
                i += size
                while (i < text.length) {
                    val d = text.codePointAt(i)
                    if (!(Character.isLetter(d) || isMark(d) || (Character.isDigit(d) && d >= 128))) break
                    i += Character.charCount(d)
                }
                val word = text.substring(start, i)
                out += Token(start, i, Shape.Word, plainWord(word), spaced, word.any { it.isUpperCase() } && word.any { it.isLowerCase() })
                spaced = false
            }
            else -> {
                val start = i
                i += size
                // The marks that go with a sign stay with it: an emoji and its variation.
                while (i < text.length && isMark(text.codePointAt(i))) i += Character.charCount(text.codePointAt(i))
                out += Token(start, i, Shape.Sign, text.substring(start, i), spaced)
                spaced = false
            }
        }
    }
    return out
}

private fun isGap(c: Int): Boolean = Character.isWhitespace(c) || Character.isSpaceChar(c) || Character.getType(c) == Character.FORMAT.toInt()

private fun isApostrophe(c: Int): Boolean = c == '\''.code || c == 0x2019 || c == 0x2018 || c == 0x02BC || c == '`'.code || c == 0x00B4

private fun isMark(c: Int): Boolean = when (Character.getType(c)) {
    Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt() -> true
    else -> false
}

private fun plainWord(word: String): String {
    val bare = if (word.all { it.code < 128 }) word else Normalizer.normalize(word, Normalizer.Form.NFD).filter { !isMark(it.code) }
    return bare.lowercase(Locale.ROOT)
}

// What the words say.

/** A day as it is said. */
private sealed interface Day {
    /** So many [days] after today: «oggi» is 0, «domani» 1, «tra tre giorni» 3. */
    data class After(val days: Int) : Day

    /** So many [months] after today: «tra un mese». */
    data class AfterMonths(val months: Int) : Day

    /**
     * The next [day] of the week, today too; the first one [after] today where it is the «prossimo» one: «venerdì prossimo» on a
     * Thursday is tomorrow, and «giovedì prossimo» is in a week. That of the week after this one where it is of [next] week: «next
     * Friday», «venerdì della prossima settimana». A week begins on Monday.
     */
    data class Weekday(val day: DayOfWeek, val after: Boolean = false, val next: Boolean = false) : Day

    /**
     * A [day] of a [month] of a [year], where they are said, and on a day of the week ([weekday]) where that is said too: «lunedì 12».
     * Of the month after this one where [ahead] is [Stretch.Month] («il 5 del mese prossimo»), of the year after this one where it is
     * [Stretch.Year] («12 marzo dell'anno prossimo»).
     */
    data class OfMonth(val day: Int, val month: Int? = null, val year: Int? = null, val weekday: DayOfWeek? = null, val ahead: Stretch? = null) : Day
}

/**
 * An hour as it is written: [h] and [m] on a clock of 24 hours where it is [sure]; else [h] from 1 to 12, that can be of the morning or
 * of the evening, and [m] the minutes after it (before it where they are less than none: «alle 7 meno un quarto»). [part] is the part
 * of the day written beside it, [pm] the half of the day that «am» and «pm» said, and [midnight] the end of the day it is on.
 */
private data class Hour(val h: Int, val m: Int = 0, val sure: Boolean = false, val part: Part? = null, val pm: Boolean? = null, val midnight: Boolean = false)

private sealed interface Bit
private class OnDay(val day: Day, val part: Part? = null) : Bit
private class AtTime(val clock: Hour) : Bit
private class Hours(val begin: Hour, val end: Hour) : Bit
private class Until(val clock: Hour) : Bit
private class Days(val first: Day, val last: Day) : Bit
private class Lasting(val minutes: Long = 0, val days: Int = 0) : Bit
private class Later(val minutes: Long) : Bit
private class Again(val repeat: Repeat) : Bit
private class InPart(val part: Part) : Bit

/**
 * The week, the month or the year after this one ([stretch]), said apart from the day: «la settimana prossima», «il mese prossimo»,
 * «next year»; [of] where a word joins it to the one before, as to say whose it is: «il menu della settimana prossima»; [from] where it
 * says when something begins: «ogni lunedì dalla settimana prossima».
 */
private class Ahead(val stretch: Stretch, val of: Boolean, val from: Boolean) : Bit
private object AllDay : Bit

/** An hour written so that it can't be, «at 25:00»: what is written is not understood. */
private object Wrong : Bit

/** What some words say ([bits]), and the first word after them. Where they are not [strong] they are not enough by themselves. */
private class Match(val to: Int, val bits: List<Bit>, val strong: Boolean = true) {
    constructor(to: Int, bit: Bit, strong: Boolean = true) : this(to, listOf(bit), strong)
}

/** Something read, and the first word after it; [formed] where it says by itself that it is an hour («15:30», «3pm»). */
private class Read<T>(val value: T, val next: Int, val formed: Boolean = true)

/** A day read, and the first word after it; [bare] where it is only a number, which only between two days is one («dal 3 al 10»). */
private class DayRead(val day: Day, val next: Int, val bare: Boolean = false)

/** Everything that the words said of when. */
private class Collected {
    val days = ArrayList<Day>(2)
    var last: Day? = null
    var begin: Hour? = null
    var end: Hour? = null
    var lasts: Long? = null
    var lastsDays: Int? = null
    var later: Long? = null
    var part: Part? = null
    var every: Repeat? = null
    var ahead: Ahead? = null
    var allDay = false
    var strong = false

    /** Two things that can't both be: two hours, two parts of the day, two ways of repeating. */
    var clash = false

    fun add(hit: Match) {
        if (hit.strong) strong = true
        for (bit in hit.bits) when (bit) {
            is OnDay -> {
                days += bit.day
                bit.part?.let(::partIs)
            }
            is AtTime -> if (begin == null) begin = bit.clock else if (begin != bit.clock) clash = true
            is Hours -> if (begin != null || end != null) clash = true else {
                begin = bit.begin
                end = bit.end
            }
            is Until -> if (end != null) clash = true else end = bit.clock
            is Days -> if (last != null) clash = true else {
                days += bit.first
                last = bit.last
            }
            is Lasting -> if (lasts != null || lastsDays != null) clash = true else if (bit.days > 0) lastsDays = bit.days else lasts = bit.minutes
            is Later -> if (later != null) clash = true else later = bit.minutes
            is Again -> if (every != null && every != bit.repeat) clash = true else every = bit.repeat
            is InPart -> partIs(bit.part)
            is Ahead -> if (ahead == null) ahead = bit else if (ahead?.stretch != bit.stretch) clash = true
            AllDay -> allDay = true
            Wrong -> clash = true
        }
    }

    /** Whether an hour is said, and nothing of its day: it is today, or tomorrow where today's is over. */
    val dayless: Boolean get() = begin != null && days.isEmpty() && last == null && every == null

    /** The surest of what the words said of when: an hour, else the surest of the days, else how often. */
    val clue: Clue
        get() {
            if (begin != null || later != null) return Clue.Hour
            val weekly = if (every?.days.isNullOrEmpty()) null else Clue.Weekday
            return (days.map { it.clue } + listOfNotNull(last?.clue, weekly)).minOrNull() ?: Clue.Often
        }

    private fun partIs(said: Part) {
        if (part != null && part != said) clash = true else part = said
    }
}

/**
 * The pieces of what is typed ([t]), read from the first to the last, once; [monthFirst] as [monthFirst] says; of an [alarm] as [writtenIn]
 * says.
 */
private class Reading(val t: List<Token>, val monthFirst: Boolean, alarm: Boolean = false) {
    /** The pieces that say when: what is left is the title. */
    val taken = BooleanArray(t.size)
    private val heard = Collected()

    /** Of an alarm, the first of the words that wake (Errand.kt): after it «for» says an hour, «set an alarm for 7». */
    private val wakes = if (alarm) t.indexOfFirst { it.kind == Shape.Word && it.plain in WAKING } else -1

    /**
     * Whether the words leave early, «treno», «volo», or wake somebody, «wake me up», «metti le sveglie»: then «7.10» is an hour. The
     * rule of [early], on all the words, as nothing is taken yet: «funeral wake 7.10» and «check alarms 7.10» are no hour.
     */
    private val leaves = early(t, BooleanArray(t.size))

    /** The first piece after the last hour that was read: «3pm tue», «06:40 sat». */
    private var hourEnd = -1

    /** The first piece after the last day that was read: «lunedì 9-11». */
    private var dayEnd = -1

    /** The pieces of a name, of a name with dots, of a street: none of them is a day that was not read. */
    private val names = BooleanArray(t.size)

    fun heard(): Collected? {
        var i = 0
        while (i < t.size) {
            val name = named(i)
            if (name > i) {
                for (k in i until name) names[k] = true
                i = name
                continue
            }
            if (dotted(i)) names[i] = true
            val hit = if (names[i]) null else at(i)
            if (hit == null) {
                i++
                continue
            }
            var to = hit.to
            // «tomorrow's meeting», «Friday's party»
            if (to > i && t[to - 1].kind == Shape.Word && word(to) == "s" && t[to].from == t[to - 1].to + 1) to++
            for (k in i until to) taken[k] = true
            if (hit.bits.any { it is AtTime || it is Hours }) hourEnd = to
            if (hit.bits.any { it is OnDay }) dayEnd = to
            heard.add(hit)
            if (heard.clash) return null
            i = to
        }
        return heard
    }

    private fun word(i: Int): String? = t.getOrNull(i)?.takeIf { it.kind == Shape.Word }?.plain
    private fun sign(i: Int): String? = t.getOrNull(i)?.takeIf { it.kind == Shape.Sign }?.plain
    private fun number(i: Int): Token? = t.getOrNull(i)?.takeIf { it.kind == Shape.Number }
    private fun isWord(i: Int, w: String) = word(i) == w
    private fun wordIn(i: Int, words: Set<String>) = word(i)?.let { it in words } == true
    private fun wordIn(i: Int, words: Map<String, *>) = word(i)?.let { it in words } == true
    private fun joined(i: Int) = t.getOrNull(i)?.spaced == false

    /** Whether the word at [i] is part of a name with dots in it: «Monday.com», «app.domani». */
    private fun dotted(i: Int): Boolean {
        if (t[i].kind != Shape.Word) return false
        val after = sign(i + 1) == "." && joined(i + 1) && word(i + 2) != null && joined(i + 2)
        val before = !t[i].spaced && sign(i - 1) == "." && word(i - 2) != null && joined(i - 1)
        return after || before
    }

    /** Where one of the [NAMES] begins at [i], the first word after it; else [i]. */
    private fun named(i: Int): Int {
        val names = NAMES[t[i].plain] ?: return i
        for (name in names) {
            if (i + name.size > t.size) continue
            if (name.indices.all { t[i + it].plain == name[it] && (it == 0 || t[i + it].kind != Shape.Sign) }) return i + name.size
        }
        return i
    }

    /** What the words from [i] say of when, if anything. */
    private fun at(i: Int): Match? =
        again(i) ?: later(i) ?: lasting(i) ?: allDay(i) ?: days(i) ?: hours(i) ?: until(i) ?: time(i) ?: day(i) ?: part(i) ?: ahead(i)

    /** A number that nothing glued before it makes something else: not «x4», «€15», «+39». */
    private fun freeBefore(i: Int): Boolean {
        val before = t.getOrNull(i - 1) ?: return true
        if (t[i].spaced) return before.kind != Shape.Sign || before.plain !in MONEY
        return before.kind == Shape.Sign && before.plain !in MONEY && before.plain !in MATH && before.plain !in DASHES
    }

    /** A number that what follows it doesn't make something else: not «15 euro», «3 persone», «12enne», «50%». */
    private fun freeAfter(i: Int): Boolean {
        val after = t.getOrNull(i + 1) ?: return true
        if (after.plain == "per" && word(i + 2) == "cento") return false
        // «16 gennaio 2027 ore 21»: «ore» says an hour, not how many
        if (after.plain in HOUR_WORDS && t.getOrNull(i + 2)?.kind == Shape.Number) return true
        return when (after.kind) {
            Shape.Word -> if (after.spaced) after.plain !in UNIT_WORDS else after.plain in SUFFIXES
            Shape.Sign -> after.plain !in MONEY && after.plain !in MATH
            Shape.Number -> true
        }
    }

    // How often: «ogni lunedì», «ogni due settimane», «tutti i giorni», «every Friday», «on Mondays», «weekly».
    private fun again(i: Int): Match? {
        var j = i
        if (wordIn(j, OF) && wordIn(j + 1, EVERY)) j++
        when (word(j)) {
            "daily" -> return Match(j + 1, Again(Repeat(ChronoUnit.DAYS)))
            "weekly" -> return Match(j + 1, Again(Repeat(ChronoUnit.WEEKS)))
            "monthly" -> return Match(j + 1, Again(Repeat(ChronoUnit.MONTHS)))
            "yearly", "annually" -> return Match(j + 1, Again(Repeat(ChronoUnit.YEARS)))
            "on" -> {
                if (word(j + 1) !in PLURAL_WEEKDAYS) return null
                val days = weekdays(j + 1) ?: return null
                return Match(days.next, Again(Repeat(ChronoUnit.WEEKS, days = days.value)))
            }
            "ogni", "every", "each" -> j++
            "il", "la" -> return habit(j)
            "tutti", "tutte" -> {
                if (!wordIn(j + 1, ALL_THE)) return null
                j += 2
            }
            else -> return null
        }
        var times = 1
        val count = number(j)?.takeIf { freeBefore(j) }?.value ?: NUMBER_WORDS[word(j)]?.takeIf { word(j) !in ONE }
        if (count != null && count in 2..99) {
            times = count
            j++
        } else if (wordIn(j, OTHER)) {
            times = 2
            j++
        }
        (UNITS_IT[word(j)] ?: UNITS_EN[word(j)])?.let { unit ->
            val every = when (unit) {
                Stretch.Day -> ChronoUnit.DAYS
                Stretch.Week -> ChronoUnit.WEEKS
                Stretch.Month -> ChronoUnit.MONTHS
                Stretch.Year -> ChronoUnit.YEARS
                else -> return null
            }
            return Match(j + 1, Again(Repeat(every, times)))
        }
        // «ogni mattina», «every evening»: every day, at that part of it
        PARTS[word(j)]?.let { part -> return if (times == 1) Match(j + 1, listOf(Again(Repeat(ChronoUnit.DAYS)), InPart(part))) else null }
        val days = weekdays(j) ?: return null
        val part = partAfterDay(days.next)
        val bits = mutableListOf<Bit>(Again(Repeat(ChronoUnit.WEEKS, times, days.value)))
        part?.let { bits += InPart(it.value) }
        return Match(part?.next ?: days.next, bits)
    }

    /**
     * «il lunedì», «la domenica», «il martedì e il giovedì»: every one of them, as Italian says it. Not «il lunedì 18», «il lunedì di
     * Pasqua», «il lunedì dopo».
     */
    private fun habit(j: Int): Match? {
        val days = EnumSet.of(WEEKDAYS[word(j + 1)] ?: return null)
        var k = j + 2
        while (sign(k) == "," || wordIn(k, LIST_AND)) {
            val at = if (isWord(k + 1, "il") || isWord(k + 1, "la")) k + 2 else k + 1
            days += WEEKDAYS[word(at)] ?: break
            k = at + 1
        }
        // «il lunedì 18» is one Monday; «il giovedì 16:30» every one, at that hour
        if ((number(k) != null && clock(k, cued = false) == null) || monthAt(k) != null || wordIn(k, OF_WORDS) || wordIn(k, ONE_DAY)) return null
        val part = partAfterDay(k)
        val bits = mutableListOf<Bit>(Again(Repeat(ChronoUnit.WEEKS, days = days)))
        part?.let { bits += InPart(it.value) }
        return Match(part?.next ?: k, bits)
    }

    /** One or more days of the week: «lunedì», «lunedì e giovedì», «Monday, Wednesday and Friday». */
    private fun weekdays(j: Int): Read<Set<DayOfWeek>>? {
        val first = weekdayAt(j) ?: return null
        val days = EnumSet.of(first)
        var k = j + 1
        while (sign(k) == "," || sign(k) == "&" || wordIn(k, LIST_AND)) {
            val more = weekdayAt(k + 1) ?: break
            days += more
            k += 2
        }
        return Read(days, k)
    }

    private fun weekdayAt(k: Int): DayOfWeek? = word(k)?.let { WEEKDAYS[it] ?: PLURAL_WEEKDAYS[it] }

    // From now: «tra tre giorni», «fra due ore», «tra mezz'ora», «in 3 days», «in an hour».
    private fun later(i: Int): Match? {
        val english = when (word(i)) {
            "tra", "fra" -> false
            "in" -> true
            else -> return null
        }
        val amount = amount(i + 1, english) ?: return null
        val (unit, count) = amount.value
        val whole = count.toInt()
        if (unit >= Stretch.Day && count != whole.toDouble()) return null
        val bit = when (unit) {
            Stretch.Minute -> Later(count.toLong())
            Stretch.Hour -> Later((count * 60).toLong())
            Stretch.Day -> OnDay(Day.After(whole))
            Stretch.Week -> OnDay(Day.After(whole * 7))
            Stretch.Month -> OnDay(Day.AfterMonths(whole))
            Stretch.Year -> OnDay(Day.AfterMonths(whole * 12))
        }
        return Match(amount.next, bit)
    }

    // How long: «per due ore», «per un'ora e mezza», «per tre giorni», «for 30 minutes».
    private fun lasting(i: Int): Match? {
        if (!isWord(i, "per") && !isWord(i, "for")) return null
        val amount = amount(i + 1, english = null) ?: return null
        val (unit, count) = amount.value
        val whole = count.toInt()
        val bit = when (unit) {
            Stretch.Minute -> Lasting(minutes = count.toLong())
            Stretch.Hour -> Lasting(minutes = (count * 60).toLong())
            Stretch.Day -> if (count == whole.toDouble()) Lasting(days = whole) else return null
            Stretch.Week -> if (count == whole.toDouble()) Lasting(days = whole * 7) else return null
            else -> return null
        }
        if (bit.minutes <= 0 && bit.days <= 0) return null
        return Match(amount.next, bit, strong = false)
    }

    /**
     * How long, from now or for an event ([later], [lasting]): a [quantity], and after its hours their minutes, or quarters of one,
     * «un'ora e un quarto», «2 ore e tre quarti», «1 ora e 20 minuti», «un'ora e venti», «an hour and twenty minutes», «an hour and a
     * quarter»; or quarters of an hour alone, «un quarto d'ora», «tre quarti d'ora», «a quarter of an hour». Where «e» or «and» after
     * the hours is followed by what could be their minutes and is not read, nothing: never a card with the wrong hour, and «e 20
     * persone» in its title.
     */
    private fun amount(j: Int, english: Boolean?): Read<Pair<Stretch, Double>>? {
        quarters(j, english)?.let { return Read(Stretch.Minute to it.value.first, it.next) }
        val amount = quantity(j, english) ?: return null
        val (unit, hours) = amount.value
        val k = amount.next
        if (unit != Stretch.Hour || hours != hours.toInt().toDouble() || !wordIn(k, AND)) return amount
        minutesAfter(k + 1)?.let { return Read(Stretch.Minute to hours * 60 + it.value, it.next) }
        return if (count(k + 1) != null || wordIn(k + 1, QUARTERS)) null else amount
    }

    /** The minutes after the hours, from [k], after «e» or «and»: «un quarto», «tre quarti», «20 minuti», «twenty minutes», «venti» alone. */
    private fun minutesAfter(k: Int): Read<Double>? {
        quartersAfter(k, 3600L)?.let { return Read(it.value.first, it.next) }
        val n = count(k) ?: return null
        val minutes = n.value
        if (minutes != minutes.toInt().toDouble() || minutes < 1 || minutes > 59) return null
        val unit = word(n.next)?.let { UNITS_IT[it] ?: UNITS_EN[it] }
        if (unit == Stretch.Minute) return Read(minutes, n.next + 1)
        // «un'ora e venti», «an hour and twenty»: alone, where it ends what is said ([closes]), «tra un'ora e venti, grazie», «tra
        // un'ora e venti circa»; not of something else, «e 20 persone», «e tre amici», «e 1 secondo», «e 20 30»; nor an article, «un'ora
        // e un po'».
        return if (unit == null && word(k) !in ONE && closes(n.next)) Read(minutes, n.next) else null
    }

    /**
     * Whether what is said ends at [k]: at the end, or at a sign that is not of money or of a sum, with nothing between but what is
     * said for kindness ([politeAtEnd]), «grazie», «per favore», and that it is about so much, «circa», «più o meno», «or so», or «ok»
     * ([ROUGHLY]), which stay in the title, as after «e mezza». Found for all the pieces the first time it is asked ([closed]).
     */
    private fun closes(k: Int): Boolean {
        var end = k
        while (word(end) != null) end++
        val after = t.getOrNull(end)
        if (after != null && (after.kind != Shape.Sign || after.plain in MONEY || after.plain in MATH)) return false
        var at = end
        while (at > k) { val kind = closing(k, at); if (kind == 0) return false; at -= kind }
        return true
    }

    /** [closes] of each piece, and of the end: null until it is asked. */
    private var closed: BooleanArray? = null

    /**
     * [closes] of each piece, and of the end, from the end back: each stretch of words is gone through once, from its last word, and
     * not again for each number in it, «tra due ore e venti tra due ore e venti …» (WrittenSpeedTest).
     */
    private fun closedFromTheEnd(): BooleanArray {
        val out = BooleanArray(t.size + 1)
        // [end] is what comes right after a stretch of words: the end, or a piece that is not a word.
        var end = t.size
        while (end >= 0) {
            var start = end
            while (start > 0 && t[start - 1].kind == Shape.Word) start--
            val after = t.getOrNull(end)
            if (after == null || (after.kind == Shape.Sign && after.plain !in MONEY && after.plain !in MATH)) {
                var at = end
                out[at] = true
                while (at > start) {
                    val kind = closing(start, at)
                    if (kind == 0) break
                    at -= kind
                    out[at] = true
                }
            }
            end = start - 1
        }
        return out
    }

    /** How many of the words from [from] until [to] may end what is said ([closes]), at their end: the longest, or none. */
    private fun closing(from: Int, to: Int): Int {
        val words = object : AbstractList<String>() {
            override val size = to - from
            override fun get(index: Int) = t[from + index].plain
        }
        val rough = ROUGHLY.maxOf { one -> if (one.size <= words.size && one.indices.all { words[words.size - one.size + it] == one[it] }) one.size else 0 }
        return maxOf(politeAtEnd(words), rough)
    }

    /** So many minutes, hours, days, weeks, months or years: «due ore», «mezz'ora», «1h30», «1,5 ore», «an hour and a half». */
    private fun quantity(j: Int, english: Boolean?): Read<Pair<Stretch, Double>>? {
        if (english != true && (isWord(j, "mezzora") || (isWord(j, "mezz") && isWord(j + 1, "ora")))) {
            return Read(Stretch.Hour to 0.5, if (isWord(j, "mezzora")) j + 1 else j + 2)
        }
        if (english != false && isWord(j, "half")) {
            val k = if (wordIn(j + 1, ONE)) j + 2 else j + 1
            if (isWord(k, "hour")) return Read(Stretch.Hour to 0.5, k + 1)
            return null
        }
        val count = count(j) ?: return null
        val k = count.next
        val unit = word(k)?.let { if (english == true) UNITS_EN[it] else UNITS_IT[it] ?: UNITS_EN[it] } ?: return null
        var n = count.value
        var next = k + 1
        if (english != true && isWord(next, "e") && wordIn(next + 1, HALF)) {
            n += 0.5
            next += 2
        } else if (english != false && isWord(next, "and") && wordIn(next + 1, ONE) && isWord(next + 2, "half")) {
            n += 0.5
            next += 3
        } else if (unit == Stretch.Hour && isWord(k, "h") && joined(next)) {
            // «1h30»
            val minutes = number(next)?.takeIf { it.plain.length == 2 }?.value
            if (minutes != null && minutes < 60) {
                n += minutes / 60.0
                next++
            }
        }
        return Read(unit to n, next)
    }

    /**
     * How long a timer is to run, from [j]: one amount or more, each of a smaller unit than the one before it, with «e», «and», a comma
     * or nothing between them («1 ora e 20 minuti», «2 minutes 30 seconds»), of which the last may be a number alone, of the unit that
     * comes after the one before it («1 ora e 20», «2 minuti e 30»), or after the hours quarters of an hour («un'ora e un quarto», «an
     * hour and three quarters»); «mezz'ora», «un quarto d'ora», «un'ora e mezza», «mezzo minuto», «half an hour», «an hour and a half»,
     * «half a minute», «1h30», «1,5 ore», «2h 30m», «90s», «a 10-minute timer». In seconds, and where it ends. Only a timer has seconds:
     * an event knows none ([quantity]).
     */
    fun span(j: Int): Read<Double>? {
        var k = j
        var seconds = 0.0
        var smallest = Long.MAX_VALUE
        while (k < t.size) {
            val apart = k > j && (wordIn(k, AND) || sign(k) == ",")
            val at = if (apart) k + 1 else k
            val amount = stint(at) ?: quartersAfter(at, smallest) ?: bare(at, smallest)?.takeIf { it.next == t.size } ?: break
            val (much, unit) = amount.value
            if (unit >= smallest) return null
            seconds += much * unit
            smallest = unit
            k = amount.next
        }
        return if (k == j) null else Read(seconds, k)
    }

    /** One amount of a timer from [k]: how many, and the seconds of its unit. */
    private fun stint(k: Int): Read<Pair<Double, Long>>? {
        quarters(k)?.let { return it }
        halfMinute(k)?.let { return it }
        short(k)?.let { return it }
        much(k)?.let { n ->
            var u = n.next
            // «a 10-minute timer»
            if (sign(u) in DASHES && joined(u) && joined(u + 1) && word(u + 1) != null) u++
            if (wordIn(u, SECOND_WORDS)) return Read(n.value to 1L, u + 1)
            // What [quantity] does not read: «a 10-minute timer», «novanta minuti».
            if (u != n.next || count(k) == null) (UNITS_EN[word(u)] ?: UNITS_IT[word(u)])?.let { stretch -> secondsOf(stretch)?.let { return Read(n.value to it, u + 1) } }
        }
        val amount = quantity(k, english = null) ?: return null
        val unit = secondsOf(amount.value.first) ?: return null
        return Read(amount.value.second to unit, amount.next)
    }

    /**
     * «un quarto d'ora», «tre quarti d'ora», «a quarter of an hour», «a quarter hour»: in Italian, in English, or in either where
     * [english] is null, as [quantity] has them. After «in», which is English, «in un quarto d'ora» is how long something takes, «faccio i
     * compiti in un quarto d'ora», and when is it from now nothing.
     */
    private fun quarters(k: Int, english: Boolean? = null): Read<Pair<Double, Long>>? {
        val n = count(k)
        val at = if (n != null && wordIn(n.next, QUARTERS)) n.next else if (wordIn(k, QUARTERS)) k else return null
        val many = if (at == k) 1.0 else n!!.value
        val next = when {
            english != true && (isWord(at + 1, "d") || isWord(at + 1, "di")) && isWord(at + 2, "ora") -> at + 3
            english != false && isWord(at + 1, "of") && wordIn(at + 2, ONE) && isWord(at + 3, "hour") -> at + 4
            english != false && isWord(at + 1, "hour") -> at + 2
            else -> return null
        }
        return Read(many * 15 to 60L, next)
    }

    /** «un'ora e un quarto», «2 ore e tre quarti», «an hour and a quarter»: after the hours ([after]), from one to three quarters of one. */
    private fun quartersAfter(k: Int, after: Long): Read<Pair<Double, Long>>? {
        if (after != 3600L) return null
        val n = count(k)
        val at = if (n != null && wordIn(n.next, QUARTERS)) n.next else if (wordIn(k, QUARTERS)) k else return null
        val many = if (at == k) 1.0 else n!!.value
        return if (many in setOf(1.0, 2.0, 3.0)) Read(many * 15 to 60L, at + 1) else null
    }

    /**
     * As a clock writes it, its letter joined to the number: «10m», «2h 30m», «90s», and the next one joined to the letter before it,
     * «2h30m», «5m30s». «1h30» is read as an event reads it ([quantity]).
     */
    private fun short(k: Int): Read<Pair<Double, Long>>? {
        val n = number(k)?.value ?: return null
        val unit = SHORT_UNITS[word(k + 1)]?.takeIf { joined(k + 1) } ?: return null
        if (unit == 3600L && number(k + 2) != null && joined(k + 2) && !(joined(k + 3) && word(k + 3)?.let { it in SHORT_UNITS } == true)) return null
        val glued = !t[k].spaced && word(k - 1)?.let { it in SHORT_UNITS } == true
        if (!glued && !freeBefore(k)) return null
        return Read(n.toDouble() to unit, k + 2)
    }

    /** «mezzo minuto», «half a minute», «half minute»: thirty seconds. */
    private fun halfMinute(k: Int): Read<Pair<Double, Long>>? {
        val at = when {
            isWord(k, "mezzo") -> k + 1
            isWord(k, "half") -> if (wordIn(k + 1, ONE)) k + 2 else k + 1
            else -> return null
        }
        val unit = word(at)?.let { UNITS_IT[it] ?: UNITS_EN[it] }
        return if (unit == Stretch.Minute) Read(0.5 to 60L, at + 1) else null
    }

    /**
     * «1 ora e 20», «2 minuti e 30»: a number alone, of the unit that comes [after] the one before it. Also joined to the letter of
     * that unit, while its own letter is still to come, «1m3», «1m30» before «1m30s»: [span] takes it only at the end.
     */
    private fun bare(k: Int, after: Long): Read<Pair<Double, Long>>? {
        val unit = when (after) {
            3600L -> 60L
            60L -> 1L
            else -> return null
        }
        val glued = number(k) != null && !t[k].spaced && word(k - 1)?.let { it in SHORT_UNITS } == true
        val n = (if (glued) number(k)?.value?.let { Read(it.toDouble(), k + 1) } else null) ?: much(k) ?: return null
        return Read(n.value to unit, n.next)
    }

    /** A count, for a timer: also «sessanta», «novanta», «sixty», «ninety», which an event does not read. */
    private fun much(k: Int): Read<Double>? = count(k) ?: TIMER_NUMBERS[word(k)]?.let { Read(it.toDouble(), k + 1) }

    private fun secondsOf(stretch: Stretch): Long? = when (stretch) {
        Stretch.Minute -> 60L
        Stretch.Hour -> 3600L
        else -> null
    }

    /** A count: «2», «1,5», «due», «un», «an», «twenty-five». */
    private fun count(j: Int): Read<Double>? {
        number(j)?.let { n ->
            if (!freeBefore(j)) return null
            n.value?.let { return Read(it.toDouble(), j + 1) }
            val g = n.groups
            if (g.size == 2 && (n.signs == "." || n.signs == ",") && g[0].length <= 2 && g[1].length == 1) return Read("${g[0]}.${g[1]}".toDouble(), j + 1)
            return null
        }
        val w = word(j) ?: return null
        if (w == "a" || w == "an") return Read(1.0, j + 1)
        val n = NUMBER_WORDS[w] ?: return null
        if (w in TENS) {
            val k = if (sign(j + 1) == "-") j + 2 else j + 1
            NUMBER_WORDS[word(k)]?.takeIf { it in 1..9 && word(k) !in ONE || word(k) == "one" }?.let { return Read((n + it).toDouble(), k + 1) }
        }
        return Read(n.toDouble(), j + 1)
    }

    // «tutto il giorno», «all day»: nothing more than that it is all day.
    private fun allDay(i: Int): Match? {
        val k = when {
            isWord(i, "tutto") && isWord(i + 1, "il") && isWord(i + 2, "giorno") -> i + 3
            isWord(i, "tutta") && isWord(i + 1, "la") && isWord(i + 2, "giornata") -> i + 3
            isWord(i, "all") && isWord(i + 1, "day") -> i + 2
            isWord(i, "all") && sign(i + 1) in DASHES && isWord(i + 2, "day") -> i + 3
            else -> return null
        }
        return Match(k, AllDay, strong = false)
    }

    // From a day to another: «dal 3 al 10 agosto», «da lunedì a venerdì», «from Monday to Friday», «3-10 agosto», «August 3-10».
    private fun days(i: Int): Match? {
        numbers(i)?.let { return it }
        dates(i)?.let { return it }
        val from = word(i) ?: return null
        if (from !in FROM_DAY) return null
        var j = i + 1
        if (wordIn(j, ARTICLES)) j++
        val a = dayAt(j) ?: return null
        var k = a.next
        if (isWord(k, "fino")) k++
        if (!wordIn(k, TO_DAY) && sign(k) !in DASHES) return null
        k++
        if (wordIn(k, ARTICLES)) k++
        val b = dayAt(k) ?: return null
        // Of «da 3 a 5 persone» nothing is a day: only «dal 3 al 10» is.
        if (a.bare && b.bare && from != "dal" && from != "dall") return null
        return Match(b.next, Days(earlier(a.day, b.day), b.day))
    }

    /** Two whole dates with a dash or «to» between them: «3 agosto - 10 agosto», «Aug 3 to Aug 10». */
    private fun dates(i: Int): Match? {
        val a = dateAt(i, articled = false, between = false)?.takeIf { (it.day as? Day.OfMonth)?.month != null } ?: return null
        val k = a.next
        if (sign(k) !in DASHES && !isWord(k, "to") && !isWord(k, "al")) return null
        val b = dateAt(k + 1, articled = false, between = false)?.takeIf { (it.day as? Day.OfMonth)?.month != null } ?: return null
        return Match(b.next, Days(a.day, b.day))
    }

    /** «3-10 agosto», «August 3-10». */
    private fun numbers(i: Int): Match? {
        var j = i
        val before = MONTHS_BEFORE[word(j)]
        if (before != null) {
            j++
            if (sign(j) == ".") j++
        }
        val n = number(j) ?: return null
        if (n.signs != "-" || n.groups.size != 2 || n.groups.any { it.length > 2 } || !freeBefore(j) || !freeAfter(j)) return null
        val a = n.groups[0].toInt()
        val b = n.groups[1].toInt()
        if (a !in 1..31 || b !in 1..31 || a > b) return null
        var k = j + 1
        val month = before ?: monthAt(if (wordIn(k, OF)) k + 1 else k)?.also { k = it.next }?.value ?: return null
        val year = yearAt(k)
        return Match(year?.next ?: k, Days(Day.OfMonth(a, month, year?.value), Day.OfMonth(b, month, year?.value)))
    }

    /** The first of two days, with the month of the second where it says none: «dal 28 al 3 gennaio» begins in December. */
    private fun earlier(first: Day, last: Day): Day {
        if (first !is Day.OfMonth || last !is Day.OfMonth || first.month != null || last.month == null) return first
        val back = first.day > last.day
        val month = if (back) (last.month + 10) % 12 + 1 else last.month
        return first.copy(month = month, year = last.year?.let { if (back && last.month == 1) it - 1 else it })
    }

    /** A day between two: «domani», «lunedì», «3», «3 agosto», «12/1». */
    private fun dayAt(j: Int): DayRead? {
        word(j)?.let { w ->
            DAYS_AFTER[w]?.let { return DayRead(Day.After(it), j + 1) }
            WEEKDAYS[w]?.let { return DayRead(Day.Weekday(it), j + 1) }
        }
        return dateAt(j, articled = false, between = true)
    }

    // From an hour to another: «dalle 9 alle 10», «dalle 21 a mezzanotte», «tra le 9 e le 10», «from 9 to 10», «15:00-16:00».
    private fun hours(i: Int): Match? {
        formedHours(i)?.let { return it }
        var j = i
        var between = false
        var loose = false
        when (word(j)) {
            "dalle", "dall", "from" -> j++
            "da" -> {
                j++
                loose = true
            }
            "between" -> {
                j++
                between = true
            }
            "tra", "fra" -> {
                if (!wordIn(j + 1, LE)) return null
                j += 2
                between = true
            }
            else -> return null
        }
        if (wordIn(j, HOUR_WORDS)) j++
        val a = clock(j, cued = true) ?: return null
        var k = a.next
        if (between) {
            if (!wordIn(k, AND)) return null
            k++
            if (wordIn(k, LE)) k++
        } else {
            if (isWord(k, "fino")) k++
            if (!wordIn(k, TO_TIME) && sign(k) !in DASHES) return null
            k++
        }
        if (wordIn(k, HOUR_WORDS)) k++
        val b = clock(k, cued = true) ?: return null
        // «da 3 a 5 persone» is not two hours: after «da» only hours that say they are.
        if (loose && !(a.formed && b.formed)) return null
        return Match(b.next, Hours(a.value, b.value))
    }

    /** «15:00-16:00», «ore 9-10», «3-4pm», «9:00 - 10:30», «9am to 11am». */
    private fun formedHours(i: Int): Match? {
        var j = i
        val cued = wordIn(j, HOUR_WORDS) || isWord(j, "alle") || isWord(j, "dalle")
        if (cued) j++
        val n = number(j)
        if (n != null && n.groups.size >= 2 && '-' in n.signs) {
            if (!freeBefore(j) && !cued) return null
            val g = n.groups
            val s = n.signs
            val pair = when {
                g.size == 4 && s.length == 3 && s[1] == '-' && s[0] in ":." && s[2] == s[0] -> clockOf(g[0], g[1])?.let { a -> clockOf(g[2], g[3])?.let { b -> a to b } }
                g.size == 2 && s == "-" && g.all { it.length <= 2 } -> {
                    val a = g[0].toInt()
                    val b = g[1].toInt()
                    if (a > 24 || b > 24) null else Hour(a, sure = a == 0 || a >= 13 || g[0][0] == '0') to Hour(b, sure = b == 0 || b >= 13 || g[1][0] == '0')
                }
                else -> null
            } ?: return null
            var k = j + 1
            var end = pair.second
            val half = half(k)
            if (half != null) {
                if (end.h !in 1..12) return null
                end = Hour(end.h % 12 + if (half.value) 12 else 0, end.m, sure = true, pm = half.value)
                k = half.next
            } else if (g.size == 2 && !cued && (j != dayEnd || (g[1].toInt() < g[0].toInt() && !pair.first.sure))) {
                // Two numbers and a dash are hours with a word, a half of the day, or right after a day: «riunione lunedì 9-11», «turno
                // sabato 22-6»; not «partita domenica 3-1»
                return null
            }
            if (!freeAfter(k - 1)) return null
            return Match(k, Hours(pair.first, end))
        }
        if (cued) return null
        val a = clock(i, cued = false) ?: return null
        if (!a.formed) return null
        var k = a.next
        if (sign(k) !in DASHES && !wordIn(k, setOf("to")) && !wordIn(k, UNTIL)) return null
        k++
        val b = clock(k, cued = false) ?: return null
        if (!b.formed) return null
        return Match(b.next, Hours(a.value, b.value))
    }

    private fun clockOf(hs: String, ms: String): Hour? {
        if (hs.length > 2 || ms.length != 2) return null
        val h = hs.toInt()
        val m = ms.toInt()
        if (h > 24 || m > 59 || (h == 24 && m > 0)) return null
        return Hour(h, m, sure = h == 0 || h >= 13 || hs[0] == '0')
    }

    // Up to an hour: «fino alle 18», «until 6pm».
    private fun until(i: Int): Match? {
        var j = when {
            isWord(i, "fino") && (wordIn(i + 1, TO_TIME) || isWord(i + 1, "a")) -> i + 2
            wordIn(i, UNTIL) -> i + 1
            else -> return null
        }
        if (wordIn(j, HOUR_WORDS)) j++
        val c = clock(j, cued = true) ?: return null
        return Match(c.next, Until(c.value))
    }

    // An hour: «alle 15», «alle 15:30», «15.30», «ore 15», «alle tre», «alle 8 e mezza», «at 3pm», «half past three», «a mezzogiorno».
    private fun time(i: Int): Match? {
        val j = cue(i)
        val c = clock(j ?: i, cued = j != null)
        if (c == null) {
            val k = j ?: return null
            val n = number(k) ?: return null
            val g = n.groups
            return if (n.signs == ":" && g[0].length <= 2 && g[1].length == 2 && clockOf(g[0], g[1]) == null) Match(k + 1, Wrong) else null
        }
        return Match(c.next, AtTime(c.value), strong = j != null || c.formed)
    }

    /**
     * The words that say that an hour comes: «alle», «all'», «ore», «h», «verso le», «entro le», «per le», «at», «@»; and «for» after
     * the words that wake, as a clock hears it: «set an alarm for 7». «dinner for 4», «a table for 2 at 8» are no hour.
     */
    private fun cue(j: Int): Int? {
        var k = j
        when (word(k)) {
            "alle", "all", "ore", "at", "around", "by", "dalle", "from" -> k++
            "for" -> if (wakes in 0..<j) k++ else return null
            "h" -> {
                k++
                if (sign(k) == ".") k++
            }
            "verso", "entro", "circa" -> {
                k++
                if (wordIn(k, LE)) k++
            }
            "per" -> {
                if (!wordIn(k + 1, LE)) return null
                k += 2
            }
            "intorno" -> {
                if (!isWord(k + 1, "alle") && !isWord(k + 1, "all")) return null
                k += 2
            }
            "a" -> {
                if (!wordIn(k + 1, NOON) && !wordIn(k + 1, MIDNIGHT)) return null
                k++
            }
            null -> if (sign(k) == "@") k++ else return null
            else -> return null
        }
        if (!wordIn(j, HOUR_WORDS) && wordIn(k, HOUR_WORDS)) {
            k++
            if (sign(k) == ".") k++
        }
        return k
    }

    /** An hour, from [j]; after the words that say one comes where it is [cued], else only one that says it is an hour. */
    private fun clock(j: Int, cued: Boolean): Read<Hour>? {
        var c: Hour
        var k = j + 1
        var formed = false
        var minutes = false
        var wordHour = false
        spokenEnglish(j)?.let { return it }
        val n = number(j)
        when {
            wordIn(j, NOON) -> c = Hour(12, 0, sure = true)
            wordIn(j, MIDNIGHT) -> c = Hour(0, 0, sure = true, midnight = true)
            n != null -> {
                if (!cued && !freeBefore(j)) return null
                if (!freeAfter(j)) return null
                // «at 5th Avenue»
                if (joined(j + 1) && (wordIn(j + 1, ORDINALS) || sign(j + 1) in DEGREES)) return null
                val g = n.groups
                if (g.size == 2 && n.signs.length == 1 && n.signs[0] in ":.,") {
                    val sign = n.signs[0]
                    if (sign == ',' && !cued) return null
                    // Not an hour, as clockOf says too; and «3.14159265358» is no number of minutes
                    if (g[0].length > 2 || g[1].length != 2) return null
                    // «John 3:16» is a verse
                    if (sign == ':' && !cued && g[0].length < 2 && g[1].toInt() % 5 != 0) return null
                    // «15.30» and «9.30» are hours; «3.50» and «1.99» are prices, and so are «costa 12.50», «versione 2.15»; «treno 7.10» is one
                    if (sign == '.' && !cued && (sign(j - 1) in MONEY || wordIn(j - 1, PRICED) || g[1].toInt() % (if (g[0].length < 2 && !leaves) 15 else 5) != 0)) return null
                    c = clockOf(g[0], g[1]) ?: return null
                    formed = true
                    minutes = true
                } else if (g.size == 1 && n.plain.length <= 2) {
                    val h = n.plain.toInt()
                    if (h > 24) return null
                    c = Hour(h, sure = h == 0 || h >= 13 || n.plain[0] == '0')
                    // «12 noon», «12 midnight»
                    if (h == 12 && wordIn(k, NOON)) {
                        c = Hour(12, sure = true)
                        k++
                        formed = true
                    } else if (h == 12 && wordIn(k, MIDNIGHT)) {
                        c = Hour(0, sure = true, midnight = true)
                        k++
                        formed = true
                    }
                } else {
                    return null
                }
            }
            else -> {
                if (!cued) return null
                val h = NUMBER_WORDS[word(j)]?.takeIf { it in 1..24 } ?: return null
                c = Hour(h, sure = h >= 13)
                wordHour = true
            }
        }
        if (!minutes) {
            minutesAfter(k, wordHour)?.let {
                c = c.copy(m = c.m + it.value)
                k = it.next
            }
        }
        when {
            isWord(k, "in") && isWord(k + 1, "punto") -> k += 2
            isWord(k, "o") && isWord(k + 1, "clock") -> k += 2
            isWord(k, "oclock") -> k++
        }
        half(k)?.let {
            if (c.midnight || c.h !in 1..12) return null
            c = Hour(c.h % 12 + if (it.value) 12 else 0, c.m, sure = true, pm = it.value)
            k = it.next
            formed = true
        }
        partAfter(k)?.let {
            c = c.copy(part = it.value)
            k = it.next
        }
        if (c.sure && !c.midnight && c.h * 60 + c.m !in 0..1440) return null
        if (c.sure && !c.midnight && c.part?.allows(c.h * 60 + c.m) == false) return null
        if (!cued && !formed && !wordIn(j, NOON) && !wordIn(j, MIDNIGHT)) return null
        return Read(c, k, formed)
    }

    /** The minutes in words after an hour: «e mezza», «e un quarto», «e tre quarti», «e 20», «meno un quarto», «meno dieci». */
    private fun minutesAfter(k: Int, wordHour: Boolean): Read<Int>? {
        val sign = when (word(k)) {
            "e" -> 1
            "meno" -> -1
            else -> {
                // «at three thirty», «at seven forty-five»
                if (!wordHour) return null
                val n = minuteCount(k) ?: return null
                return if (n.value >= 10) n else null
            }
        }
        val j = k + 1
        when {
            sign > 0 && wordIn(j, HALF) -> return Read(30, j + 1)
            isWord(j, "un") && isWord(j + 1, "quarto") -> return Read(15 * sign, j + 2)
            isWord(j, "quarto") -> return Read(15 * sign, j + 1)
            sign > 0 && isWord(j, "tre") && isWord(j + 1, "quarti") -> return Read(45, j + 2)
        }
        val n = minuteCount(j) ?: return null
        return Read(n.value * sign, n.next)
    }

    /** Minutes, in digits or in the words that say them: «20», «dieci», «twenty-five». */
    private fun minuteCount(k: Int): Read<Int>? {
        number(k)?.let { n ->
            val v = n.value ?: return null
            if (n.plain.length > 2 || v !in 1..59 || !freeAfter(k)) return null
            return Read(v, k + 1)
        }
        val w = word(k) ?: return null
        if (w !in MINUTE_WORDS) return null
        val n = NUMBER_WORDS.getValue(w)
        if (w in TENS) {
            val j = if (sign(k + 1) == "-") k + 2 else k + 1
            val unit = NUMBER_WORDS[word(j)]
            if (unit != null && unit in 1..9 && word(j) !in ONE) return Read(n + unit, j + 1)
        }
        return Read(n, k + 1)
    }

    /** «half past three», «a quarter to five», «ten past 3», «twenty to four». */
    private fun spokenEnglish(j: Int): Read<Hour>? {
        var k = j
        if (isWord(k, "a") && isWord(k + 1, "quarter")) k++
        val minutes = when {
            isWord(k, "half") -> 30
            isWord(k, "quarter") -> 15
            else -> {
                // «ten past three»; in digits only «5 minutes past 3»: «25 or 6 to 4» is a song
                val digits = number(k)?.value
                val n = digits ?: word(k)?.let { if (it in MINUTE_WORDS) NUMBER_WORDS[it] else null } ?: return null
                if (n !in 1..29) return null
                if (isWord(k + 1, "minutes") || isWord(k + 1, "minute")) k++ else if (digits != null) return null
                n
            }
        }
        k++
        val past = when (word(k)) {
            "past", "after" -> true
            "to", "before" -> if (minutes == 30) return null else false
            else -> return null
        }
        k++
        val hour = number(k)?.takeIf { it.plain.length <= 2 && freeAfter(k) }?.value ?: NUMBER_WORDS[word(k)]?.takeIf { word(k) !in ONE || word(k) == "one" } ?: return null
        if (hour !in 1..12) return null
        var c = Hour(hour, if (past) minutes else -minutes)
        k++
        half(k)?.let {
            c = Hour(hour % 12 + if (it.value) 12 else 0, c.m, sure = true, pm = it.value)
            k = it.next
        }
        partAfter(k)?.let {
            c = c.copy(part = it.value)
            k = it.next
        }
        return Read(c, k)
    }

    /** «am», «pm», «a.m.», «p.m.»: true for the second half of the day. */
    private fun half(k: Int): Read<Boolean>? {
        when (word(k)) {
            "am" -> return Read(false, k + 1)
            "pm" -> return Read(true, k + 1)
            "a", "p" -> if (sign(k + 1) == "." && isWord(k + 2, "m")) return Read(word(k) == "p", if (sign(k + 3) == ".") k + 4 else k + 3)
        }
        return null
    }

    /** The part of the day after an hour: «di sera», «del pomeriggio», «in the morning», «at night». */
    private fun partAfter(k: Int): Read<Part>? {
        var j = k
        if (wordIn(j, PART_LEADS)) j++
        if (isWord(j, "the")) j++
        val part = PARTS[word(j)] ?: return null
        return Read(part, j + 1)
    }

    /** The part of the day after a day: «domani sera», «lunedì mattina», «domani in serata», «tomorrow morning». */
    private fun partAfterDay(k: Int): Read<Part>? {
        var j = k
        if (isWord(j, "in") || isWord(j, "di") || isWord(j, "at")) j++
        if (isWord(j, "the")) j++
        val part = PARTS[word(j)] ?: return null
        return Read(part, j + 1)
    }

    // A day: «oggi», «stasera», «domani sera», «dopodomani», «lunedì», «lunedì prossimo», «il 12», «12 gennaio», «12/1», «next Monday».
    private fun day(i: Int): Match? {
        // «via 20 settembre», «piazza 1° maggio»: the name of a street, not a day; «in piazza domani», «via 31/12» are days
        if (wordIn(i - 1, STREETS)) spelled(i)?.let { end ->
            for (k in i until end) names[k] = true
            return null
        }
        var j = i
        var articled = false
        var led = false
        if (wordIn(j, DAY_LEADS)) {
            articled = isWord(j, "del") || isWord(j, "dell") || isWord(j, "dal") || isWord(j, "dall")
            led = true
            j++
        }
        // «la prossima domenica» as «il prossimo lunedì»
        if (wordIn(j, ARTICLES) || (isWord(j, "la") && wordIn(j + 1, NEXT))) {
            articled = true
            j++
        }
        // «il giorno 15»
        if (isWord(j, "giorno") && number(j + 1)?.value != null) {
            articled = true
            j++
        }
        // «la prossima settimana martedì», «next week on Tuesday»
        nextWeekAt(j)?.let { k ->
            weekday(i, if (wordIn(k, setOf("on", "di")) || sign(k) == ",") k + 1 else k, "next")?.let { return it }
        }
        val next = word(j)?.takeIf { it in NEXT }
        val near = next == null && wordIn(j, THIS)
        if (next != null || near) j++
        // «this morning», «questa sera»
        if (near) PARTS[word(j)]?.let { return Match(j + 1, OnDay(Day.After(0), it)) }
        if (next == null && !near) relative(j)?.let { return it }
        weekday(i, j, next)?.let { return it }
        if (next != null || near) return null
        val d = dateAt(j, articled, between = false, led = led)?.let(::nextYear) ?: return null
        val part = partAfterDay(d.next)
        return Match(part?.next ?: d.next, OnDay(d.day, part?.value))
    }

    /** «oggi», «domani», «dopo domani», «the day after tomorrow», «stasera», «domattina», «tonight», and the part of the day after them. */
    private fun relative(j: Int): Match? {
        val w = word(j) ?: return null
        var part: Part? = null
        var k: Int
        val n: Int
        when {
            w in DAY_PARTS -> {
                val (days, said) = DAY_PARTS.getValue(w)
                n = days
                part = said
                k = j + 1
            }
            w == "dopo" && isWord(j + 1, "domani") -> {
                n = 2
                k = j + 2
            }
            w == "day" && isWord(j + 1, "after") && isWord(j + 2, "tomorrow") -> {
                n = 2
                k = j + 3
            }
            else -> {
                n = DAYS_AFTER[w] ?: TOMORROW[w] ?: return null
                k = j + 1
            }
        }
        if (part == null) {
            partAfterDay(k)?.let {
                part = it.value
                k = it.next
            }
        }
        return Match(k, OnDay(Day.After(n), part))
    }

    /**
     * A day of the week, from [j]: «lunedì», «lunedì prossimo», «lunedì 12», «lunedì della prossima settimana», «Monday night»; after
     * the word before it, [nextSaid], where that is «prossimo» or «next».
     */
    private fun weekday(i: Int, j: Int, nextSaid: String?): Match? {
        var k = j + 1
        val dow = WEEKDAYS[word(j)] ?: SHORT_WEEKDAYS[word(j)]?.also { if (sign(k) == "." && joined(k)) k++ }?.takeIf {
            number(k) != null || monthAt(k) != null || wordIn(k, PARTS) || cue(k) != null || wordIn(j - 1, setOf("on", "di", "il")) || j == hourEnd
        }?.takeIf { !(word(j) in NAMED_SHORT && t[j].cased && j > 0) } ?: return null
        if (j == i && wordIn(i - 1, INDEFINITE)) return null
        // «venerdì prossimo» is the first Friday after today; «next Friday», as English has it, that of next week
        var after = nextSaid != null && nextSaid != "next"
        var nextWeek = nextSaid == "next"
        val next = after || nextWeek
        val week = nextWeekAt(k)
        if (week != null) {
            nextWeek = true
            k = week
        } else if (!next && wordIn(k, NEXT)) {
            if (isWord(k, "next")) nextWeek = true else after = true
            k++
        }
        // «domenica delle palme», «sabato del villaggio»: the name of something, not a day
        if (wordIn(k, OF_WORDS) && !wordIn(k + 1, PARTS) && !wordIn(k + 1, EVERY)) return null
        var day: Day = Day.Weekday(dow, after = after && !nextWeek, next = nextWeek)
        if (!after && !nextWeek) {
            var at = if (sign(k) == ",") k + 1 else k
            if (isWord(at, "the")) at++
            val date = dateAt(at, articled = true, between = false)?.let(::nextYear)
            if (date != null && date.day is Day.OfMonth) {
                day = date.day.copy(weekday = dow)
                k = date.next
            }
        }
        val part = partAfterDay(k)
        // «lun mer ven», «Mon/Wed», «lun-ven», «lunedì mar»: more days than one, where only one is read, are not that one
        if (listed(j - 1, -1) || listed(part?.next ?: k, 1)) return Match(part?.next ?: k, Wrong)
        return Match(part?.next ?: k, OnDay(day, part?.value))
    }

    /** Whether from [k], going by [step], a sign or a word that lists ([LISTED]) and another day of the week come, or the day alone. */
    private fun listed(k: Int, step: Int): Boolean {
        val at = if (sign(k) in LISTED || wordIn(k, LISTED)) k + step else k
        val w = word(at) ?: return false
        return w in WEEKDAYS || w in UNREAD_SHORT || (w in SHORT_WEEKDAYS && !(w in NAMED_SHORT && t[at].cased && at > 0))
    }

    /**
     * A date, from [j]: «primo maggio», «12 gennaio», «12 gennaio 2027», «12th of January», «1° maggio», «January 12», «12/1»,
     * «12/1/2027», «2027-01-12». A number alone where it has an article before it ([articled]: «il 12», «the 12th»), or is [between] two.
     */
    private fun dateAt(j: Int, articled: Boolean, between: Boolean, led: Boolean = false): DayRead? {
        if (isWord(j, "primo") || isWord(j, "first")) {
            ofTheMonth(j + 1)?.let { return DayRead(Day.OfMonth(1, ahead = it.value), it.next) }
            // «affitto il primo», «pay rent on the first», «il primo alle 10»: of the month, where nothing after it makes it the first of
            // something else («il primo piatto», «nel primo pomeriggio»)
            if (articled && (j + 1 == t.size || hourAt(j + 1) || sign(j + 1) in CLOSING)) {
                return DayRead(Day.OfMonth(1), j + 1)
            }
            val month = monthAt(if (wordIn(j + 1, OF)) j + 2 else j + 1) ?: return null
            val year = yearAt(month.next)
            return DayRead(Day.OfMonth(1, month.value, year?.value), year?.next ?: month.next)
        }
        val n = number(j)
        if (n != null) {
            val d = n.value
            if (d == null || n.plain.length > 2 || d !in 1..31) return numeric(j)
            if (!freeBefore(j) || half(j + 1) != null) return null
            var k = j + 1
            var ordinal = false
            if (joined(k) && (wordIn(k, ORDINALS) || sign(k) in DEGREES)) {
                ordinal = true
                k++
            } else if (!freeAfter(j)) {
                return null
            }
            val month = monthAt(if (wordIn(k, OF)) k + 1 else k)
            if (month != null) {
                val year = yearAt(month.next)
                return DayRead(Day.OfMonth(d, month.value, year?.value), year?.next ?: month.next)
            }
            ofTheMonth(k)?.let { if (ordinal || articled || led) return DayRead(Day.OfMonth(d, ahead = it.value), it.next) }
            // «5th Avenue», «1° piano»: a number that says which, not a day
            if (ordinal && !articled && !led && word(k) != null && !wordIn(k, AFTER_A_DAY) && !wordIn(k, PARTS)) return null
            if (ordinal || articled) return DayRead(Day.OfMonth(d), k)
            if (between) return DayRead(Day.OfMonth(d), k, bare = true)
            return null
        }
        val month = MONTHS_BEFORE[word(j)] ?: return null
        var k = j + 1
        if (sign(k) == ".") k++
        if (isWord(k, "the")) k++
        // «May first»
        if (isWord(k, "first")) return yearAt(k + 1).let { DayRead(Day.OfMonth(1, month, it?.value), it?.next ?: (k + 1)) }
        val dn = number(k) ?: return null
        val d = dn.value ?: return null
        if (dn.plain.length > 2 || d !in 1..31) return null
        k++
        if (joined(k) && wordIn(k, ORDINALS)) k++ else if (!freeAfter(k - 1)) return null
        val year = yearAt(k)
        return DayRead(Day.OfMonth(d, month, year?.value), year?.next ?: k)
    }

    /**
     * «next week», «of next week», «della prossima settimana», «della settimana prossima», «la prossima settimana», «settimana
     * prossima», «the following week», from [k]: where they are there, the first word after them.
     */
    private fun nextWeekAt(k: Int): Int? {
        var j = k
        if (wordIn(j, OF_WORDS)) j++
        if (isWord(j, "la") || isWord(j, "the")) j++
        return when {
            wordIn(j, NEXT) && wordIn(j + 1, WEEK_WORDS) -> j + 2
            isWord(j, "settimana") && wordIn(j + 1, NEXT) -> j + 2
            isWord(j, "following") && isWord(j + 1, "week") -> j + 2
            else -> null
        }
    }

    // The week, the month, the year after this one, apart from the day: «la settimana prossima riunione venerdì», «next week dentist
    // tuesday», «il mese prossimo», «next year». Not enough alone.
    private fun ahead(i: Int): Match? =
        aheadAt(i)?.let { Match(it.next, Ahead(it.value, of = wordIn(i, OF_WORDS), from = wordIn(i, FROM_WORDS)), strong = false) }

    /**
     * «la settimana prossima», «della prossima settimana», «il mese prossimo», «del prossimo mese», «dall'anno prossimo», «next week»,
     * «of next month», «the following year», from [k]: where they are there, which of them, and the first word after them. Not «la
     * prossima settimana bianca», «il prossimo anno scolastico», «la prossima settimana di ferie».
     */
    private fun aheadAt(k: Int): Read<Stretch>? {
        var j = k
        if (wordIn(j, OF_WORDS) || wordIn(j, FROM_WORDS)) j++
        if (wordIn(j, ARTICLES) || isWord(j, "la")) j++
        if (wordIn(j, NEXT) || isWord(j, "following")) {
            val stretch = PERIODS[word(j + 1)] ?: return null
            if (wordIn(j + 2, NAMED_PERIODS) || owned(j + 2)) return null
            return Read(stretch, j + 2)
        }
        val stretch = PERIODS[word(j)] ?: return null
        return if (wordIn(j + 1, NEXT) && !owned(j + 2)) Read(stretch, j + 2) else null
    }

    /** After a week, a month, a year, whether what follows says whose it is, and makes it a name: «la prossima settimana di ferie». */
    private fun owned(j: Int): Boolean = wordIn(j, OF_WORDS) && !wordIn(j + 1, PARTS)

    /** «12 marzo dell'anno prossimo», «June 12 next year»: a date with no year, of the next year where that is said right after it. */
    private fun nextYear(read: DayRead): DayRead {
        val day = read.day as? Day.OfMonth ?: return read
        if (day.month == null || day.year != null || day.ahead != null || wordIn(read.next, FROM_WORDS)) return read
        val year = aheadAt(read.next)?.takeIf { it.value == Stretch.Year } ?: return read
        return DayRead(day.copy(ahead = Stretch.Year), year.next, read.bare)
    }

    /** Where a day and its month in letters begin at [i], the first piece after them: «20 settembre», «1° maggio», «primo maggio». */
    private fun spelled(i: Int): Int? {
        if (number(i)?.value == null && !isWord(i, "primo")) return null
        var k = i + 1
        if (joined(k) && (wordIn(k, ORDINALS) || sign(k) in DEGREES)) k++
        if (wordIn(k, OF)) k++
        return monthAt(k)?.next
    }

    /**
     * Whether what is left looks like a day that was not read: a number from 1 to 31 alone or with a dot («dentista 9 alle 16:30»), a
     * day and its month with a dot or a dash («12-04»), a day cut short, a week, a weekend, or a day, a month, «oggi», «domani»,
     * «stasera» as they are or with a letter wrong («mertedi», «febbriao», «tomorow»). Not in a name, nor in a street.
     */
    fun daylike(): Boolean {
        for (i in t.indices) {
            if (taken[i] || names[i]) continue
            if (if (t[i].kind == Shape.Number) dayNumber(i) else t[i].kind == Shape.Word && dayWord(i)) return true
        }
        return false
    }

    /** A number that can be a day of the month: not a count, a measure, a price, a name with its number («Apollo 13»), an ordinal that says which. */
    private fun dayNumber(i: Int): Boolean {
        val n = t[i]
        val v = n.value ?: return dated(i)
        if (n.plain.length > 2 || v !in 1..31 || !freeBefore(i) || !freeAfter(i)) return false
        if (wordIn(i - 1, COUNTS) || (i - 1 > 0 && t[i - 1].cased)) return false
        // «5th Avenue», «1° piano»
        return !(joined(i + 1) && (wordIn(i + 1, ORDINALS) || sign(i + 1) in DEGREES) && word(i + 2) != null)
    }

    /**
     * A day and its month with a dot or a dash, in the order of the country, as [numeric] reads them beside an hour: «12-04», «12.04»,
     * «3.5.», «il 16.3». Not «costa 12.04», «versione 2.10», nor «sala 3-4», «partita 3-1», «aggiornamento 5.1»: a month of one digit
     * is one only with a dot after it or an article before it.
     */
    private fun dated(i: Int): Boolean {
        val n = t[i]
        val g = n.groups
        if (g.size != 2 || (n.signs != "." && n.signs != "-") || g[0].length > 2 || g[1].length > 2) return false
        val dot = n.signs == "." && sign(i + 1) == "." && joined(i + 1)
        if (g[1].length < 2 && !dot && !wordIn(i - 1, ARTICLES)) return false
        if (!freeBefore(i) || !freeAfter(i) || wordIn(i - 1, PRICED)) return false
        val (d, m) = if (monthFirst) g[1].toInt() to g[0].toInt() else g[0].toInt() to g[1].toInt()
        return valid(d, m)
    }

    /** A word that is a day, a month, a week, or one of them with a letter wrong. */
    private fun dayWord(i: Int): Boolean {
        val w = t[i].plain
        if (w in WEEK_WORDS || w == "weekend") return true
        // «sun», «sat» are words, and days only with a capital; «Gio», «Dom» with a capital are names
        if (w in SHORT_WEEKDAYS) return if (w in NAMED_SHORT) !(t[i].cased && i > 0) else w !in SHORT_WORDS || t[i].cased
        // «mar», «mart»: not read, but a day all the same; with a capital, after the start and with no dot, a name («cena al Mar Nero»)
        if (w in UNREAD_SHORT) return !(t[i].cased && i > 0) || (sign(i + 1) == "." && joined(i + 1))
        if (w in NOT_DAYS) return false
        val name = t[i].cased && i > 0
        for (day in DAY_WORDS) {
            if (w == day) return !(name && day in MONTHS)
            if (!name && day.length >= 6 && w.length >= 5 && misspelt(w, day)) return true
        }
        return false
    }

    /**
     * After a day, «del mese», «of the month», or «del mese prossimo», «del prossimo mese», «of next month»: where they are there, the
     * first word after them, and [Stretch.Month] where the month is the next one.
     */
    private fun ofTheMonth(k: Int): Read<Stretch?>? {
        if (!wordIn(k, OF_WORDS)) return null
        aheadAt(k)?.let { return if (it.value == Stretch.Month) Read(Stretch.Month, it.next) else null }
        val j = if (isWord(k + 1, "the")) k + 2 else k + 1
        return if (isWord(j, "mese") || isWord(j, "month")) Read(null, j + 1) else null
    }

    /** A date in numbers, in the order of the country: «12/1», «12/1/2027», «12.1.2027», «12-1-27», «2027-01-12». */
    private fun numeric(j: Int): DayRead? {
        val n = number(j) ?: return null
        if (!freeBefore(j) || !freeAfter(j)) return null
        val g = n.groups
        val s = n.signs
        val day = when {
            g.size == 2 && s == "/" -> {
                // «1/2 di latte» is half of it
                if (wordIn(j + 1, OF) && !wordIn(j + 2, PARTS)) return null
                pair(g[0], g[1])?.let { (d, m) -> Day.OfMonth(d, m) }
            }
            // «24.02 alle 9:30», «alle 10 il 24-02», «3.5. alle 15», «il 16.3 alle 10»: only beside an hour, else a price or a version
            // («costa 24.02»); with a month of one digit, only with a dot after it or an article before it («aggiornamento 5.1»)
            g.size == 2 && (s == "." || s == "-") -> {
                val dot = s == "." && sign(j + 1) == "." && joined(j + 1)
                if (g[0].length > 2 || g[1].length > 2 || (g[1].length < 2 && !dot && !wordIn(j - 1, ARTICLES))) return null
                // «costa 12.04 alle 15», «versione 2.10 alle 15»: a price, a version
                if (wordIn(j - 1, PRICED)) return null
                if (!afterHour(j) && !hourAt(if (dot) j + 2 else j + 1)) return null
                val (d, m) = if (monthFirst) g[1].toInt() to g[0].toInt() else g[0].toInt() to g[1].toInt()
                if (!valid(d, m)) return null
                return DayRead(Day.OfMonth(d, m), if (dot) j + 2 else j + 1)
            }
            g.size == 3 && s.length == 2 && s[0] == s[1] && s[0] in "/-." -> when {
                g[0].length == 4 -> if (g[1].length <= 2 && g[2].length <= 2 && valid(g[2].toInt(), g[1].toInt())) Day.OfMonth(g[2].toInt(), g[1].toInt(), g[0].toInt()) else null
                g[2].length == 2 || g[2].length == 4 -> pair(g[0], g[1])?.let { (d, m) -> Day.OfMonth(d, m, g[2].toInt().let { if (g[2].length == 2) 2000 + it else it }) }
                else -> null
            }
            else -> null
        } ?: return null
        return DayRead(day, j + 1)
    }

    /** Whether the last hour that was read ends right before [j], or before the words that lead to a day there: «alle 9:30 il 24.02». */
    private fun afterHour(j: Int): Boolean {
        var k = j
        while (k > 0 && k > hourEnd && (wordIn(k - 1, ARTICLES) || wordIn(k - 1, DAY_LEADS))) k--
        return k == hourEnd
    }

    /** Whether an hour begins at [k]: «alle 15», «9:30», «dalle 9 alle 10». */
    private fun hourAt(k: Int): Boolean = (hours(k) ?: time(k))?.let { hit -> hit.strong && hit.bits.any { it is AtTime || it is Hours } } == true

    /** A day and a month, in the order of the country, or in the other one where that is the only one that can be: «25/12» in New York. */
    private fun pair(a: String, b: String): Pair<Int, Int>? {
        if (a.length > 2 || b.length > 2) return null
        val x = a.toInt()
        val y = b.toInt()
        val (d, m) = if (monthFirst) y to x else x to y
        return if (valid(d, m)) d to m else if (valid(m, d)) m to d else null
    }

    private fun monthAt(k: Int): Read<Int>? {
        val w = word(k) ?: return null
        MONTHS[w]?.let { return Read(it, k + 1) }
        SHORT_MONTHS[w]?.let { return Read(it, if (sign(k + 1) == ".") k + 2 else k + 1) }
        return null
    }

    private fun yearAt(k: Int): Read<Int>? {
        val j = if (sign(k) == ",") k + 1 else k
        val n = number(j) ?: return null
        val y = n.value ?: return null
        if (n.plain.length != 4 || y !in 1900..2199 || !freeAfter(j)) return null
        return Read(y, j + 1)
    }

    // A part of the day by itself, after a word that joins it: «la sera», «in serata», «at night». Not enough alone.
    private fun part(i: Int): Match? {
        if (!wordIn(i, ALONE_PART_LEADS)) return null
        var j = i + 1
        if (isWord(j, "the")) j++
        val part = PARTS[word(j)] ?: return null
        return Match(j + 1, InPart(part), strong = false)
    }
}

/** The days, the months, and the words of today and tomorrow, that a word left in the title can be with a letter wrong. */
private val DAY_WORDS: List<String> = (WEEKDAYS.keys + MONTHS.keys + DAYS_AFTER.keys.filter { ' ' !in it } + DAY_PARTS.keys).distinct()

/** Words a letter away from a day, or a day themselves, that are none: «may», «la maggior parte», «domain». */
private val NOT_DAYS = setOf("may", "maggior", "domain")

/** The days cut short that are words of English too: days only with their capital, «Sat». */
private val SHORT_WORDS = setOf("sun", "sat", "wed", "mon")

/**
 * Tuesday cut short, that is not read: «mar» is March too, and «mart» is not the way most write it. Left in the title it looks like
 * a day that was not read.
 */
private val UNREAD_SHORT = setOf("mar", "mart")

/** What lists days of the week one after the other: «lun, mer», «Mon/Wed», «lun-ven», «lun e mer». */
private val LISTED = setOf(",", "/", "-", "–", "&", "+", "e", "ed", "and", "o", "or")

/** What makes a number a count, or says which one, and no day: «cena per 4», «table for 2», «room 3», «binario 9», «lezione 2». */
private val COUNTS = (
    "per for x n nr num numero number room stanza aula sala hall gate binario platform track piano floor tavolo table posto seat " +
        "camera ufficio office studio box porta door terminal linea line bus tram lezione lesson capitolo chapter episodio episode " +
        "puntata pagina page livello level"
    ).split(' ').toHashSet()

/** The keys of a keyboard, row by row: a letter typed for another is one of its neighbours. */
private val KEYS = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

private fun neighbours(a: Char, b: Char): Boolean {
    if (a in "aeiou" && b in "aeiou") return true
    for (r in KEYS.indices) {
        val c = KEYS[r].indexOf(a)
        if (c < 0) continue
        fun at(row: Int, col: Int) = KEYS.getOrNull(row)?.getOrNull(col) == b
        return at(r, c - 1) || at(r, c + 1) || at(r - 1, c) || at(r - 1, c + 1) || at(r + 1, c - 1) || at(r + 1, c)
    }
    return false
}

/**
 * Whether [typed] is [word] with a letter wrong, as fingers miss it: one more, one less, two swapped, or one for a neighbour on the
 * keyboard, or a vowel for another; the first one right. «mertedi», «domanj», «sabto», «febbriao»; not «aprire», «salato».
 */
private fun misspelt(typed: String, word: String): Boolean {
    if (typed == word || typed[0] != word[0] || kotlin.math.abs(typed.length - word.length) > 1) return false
    var i = 0
    while (i < typed.length && i < word.length && typed[i] == word[i]) i++
    return when {
        typed.length > word.length -> typed.regionMatches(i + 1, word, i, word.length - i)
        typed.length < word.length -> typed.regionMatches(i, word, i + 1, typed.length - i)
        neighbours(typed[i], word[i]) && typed.regionMatches(i + 1, word, i + 1, word.length - i - 1) -> true
        else -> i + 1 < word.length && typed[i] == word[i + 1] && typed[i + 1] == word[i] && typed.regionMatches(i + 2, word, i + 2, word.length - i - 2)
    }
}

private val LENGTHS = intArrayOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

private fun valid(d: Int, m: Int): Boolean = m in 1..12 && d in 1..LENGTHS[m - 1]

// When that is.

/** The hour of a part of the day that says no other: «domani sera» is at eight. */
private fun Part.usual(): Hour = when (this) {
    Part.Morning -> Hour(9, sure = true)
    Part.Afternoon -> Hour(15, sure = true)
    Part.Evening -> Hour(20, sure = true)
    Part.Night -> Hour(22, sure = true)
}

/** Whether an hour that can be read one way only ([minutes] after midnight) is in this part of the day: «stasera alle 09:00» is not. */
private fun Part.allows(minutes: Int): Boolean {
    val h = minutes / 60 % 24
    return when (this) {
        Part.Morning -> h in 4..12
        Part.Afternoon -> h in 12..19
        Part.Evening -> h >= 16 || h < 6
        Part.Night -> h >= 20 || h <= 6
    }
}

/**
 * The minutes after the midnight that begins the day it is on, at which this hour can be, in the part of the day that is [said], or
 * else that the title [hints] at: «cena alle 8» is in the evening. An hour from 1 to 6 with nothing else is of the afternoon, from 7 to
 * 11 of the morning, and 12 is noon; but where «oggi» is written and the morning is over, from 7 to 11 is of the evening too ([both]):
 * «oggi alle 9» at seven in the evening is at nine. From 4 to 6, of the morning where the title leaves [early] («volo alle 6»). Of an
 * [alarm], from 1 to 3 with nothing else is of the night and of the afternoon, as a clock rings at the first of them to come:
 * «svegliami alle 3» at eleven in the evening is at three in the night. One of the night after midnight is on the next day, but [today]
 * it can still be to come. More than one, the first one first.
 */
private fun Hour.readings(said: Part?, hints: Part?, today: Boolean, both: Boolean = false, early: Boolean = false, alarm: Boolean = false): IntArray {
    if (midnight) return intArrayOf(1440 + m)
    // «stasera alle 00:30», «sabato sera all'una», «stanotte alle 02:00»: an hour of the small hours, in the evening or the night of the
    // day that is said, is in the night after it; today, it can still be to come
    if (part == null && (said == Part.Evening || said == Part.Night)) {
        val small = when {
            sure -> (h * 60 + m).takeIf { h < 6 || (h == 6 && said == Part.Night) }
            said == Part.Evening && h in 1..3 -> h * 60 + m
            else -> null
        }
        if (small != null) return if (today) intArrayOf(small, 1440 + small) else intArrayOf(1440 + small)
    }
    if (sure) return intArrayOf(h * 60 + m)
    val am = h % 12 * 60 + m
    val pm = am + 720
    if (alarm && part == null && said == null && h in 1..3) return intArrayOf(am, pm)
    // «alle 3 di notte» is at three in the morning of the day that is said; «sabato notte alle 2», in the night after Saturday
    if (part == Part.Night && h <= 5) return if (today) intArrayOf(am, 1440 + am) else intArrayOf(am)
    // «stanotte alle 3 del mattino» too
    val own = if (part == Part.Morning && said == Part.Night && h <= 5) null else part
    return when (own ?: said ?: hints?.takeIf { h in 5..11 }) {
        Part.Morning -> intArrayOf(if (h == 12) 720 + m else am)
        Part.Afternoon -> intArrayOf(pm)
        Part.Evening -> intArrayOf(if (h == 12) 1440 + m else pm)
        Part.Night -> when {
            h == 12 -> intArrayOf(1440 + m)
            h <= 5 -> if (today) intArrayOf(am, 1440 + am) else intArrayOf(1440 + am)
            else -> intArrayOf(pm)
        }
        null -> when {
            h == 12 -> intArrayOf(720 + m)
            h <= 6 -> if (early && h >= 4) (if (both) intArrayOf(am, pm) else intArrayOf(am)) else intArrayOf(pm)
            both -> intArrayOf(am, pm)
            else -> intArrayOf(am)
        }
    }
}

/**
 * The begin of a range whose end says its half of the day: «dalle 7 alle 8 di sera» is from seven in the evening, «from 9 to 5pm» from
 * nine in the morning. The latest of its two readings that comes before the end. Where the end is an hour of a clock of 24 hours, or
 * noon where the title doesn't say the evening ([hint]), one from 1 to 6, that by itself is of the afternoon, is of the morning where
 * the afternoon would not come before it: «dalle 6 alle 14» is from six in the morning, and «dalle 3 alle 17» from three in the
 * afternoon, «dalle 6 alle 02:00» from six in the evening.
 */
private fun Hour.before(end: Hour, hint: Part?): Hour {
    if (sure || part != null || midnight) return this
    if (end.part == null && end.pm == null && !end.midnight) {
        if (h !in 1..6 || !(end.sure || (end.h == 12 && hint != Part.Evening))) return this
        val until = end.readings(null, null, today = false)[0]
        val am = h * 60 + m
        return if (am + 720 >= until && am < until) Hour(h, m, sure = true) else this
    }
    val until = end.readings(null, null, today = false)[0]
    val am = h % 12 * 60 + m
    val chosen = intArrayOf(am + 720, am).firstOrNull { it in 0 until until } ?: return this
    return Hour(chosen / 60, chosen % 60, sure = true)
}

/** The end, in minutes after the midnight of the day it begins on: the first time that it can be after [begin], within a day. */
private fun Hour.after(begin: Int): Int? {
    val options = if (sure || midnight || part != null) {
        intArrayOf(readings(null, null, today = false)[0].mod(1440))
    } else {
        val am = (h % 12 * 60 + m).mod(1440)
        intArrayOf(am, (am + 720).mod(1440))
    }
    var best = Int.MAX_VALUE
    for (option in options) {
        var at = option
        while (at <= begin) at += 1440
        if (at <= begin + 1440 && at < best) best = at
    }
    return best.takeIf { it != Int.MAX_VALUE }
}

/** How sure a day is of itself: of more than one, the surest says which day it is, and the others have to agree. */
private val Day.rank: Int
    get() = when (this) {
        is Day.After, is Day.AfterMonths -> 0
        is Day.OfMonth -> if (year != null) 0 else if (month != null) 1 else 2
        is Day.Weekday -> 3
    }

/** What a day says of when: a date with its month, a day of the week, one from today, or only a number. */
private val Day.clue: Clue
    get() = when (this) {
        is Day.After, is Day.AfterMonths -> Clue.FromToday
        is Day.Weekday -> Clue.Weekday
        is Day.OfMonth -> if (month != null) Clue.Date else if (weekday != null) Clue.Weekday else Clue.DayNumber
    }

/** The first day that it can be, from [today]. */
private fun Day.first(today: LocalDate): LocalDate? = when (this) {
    is Day.After -> today.plusDays(days.toLong())
    is Day.AfterMonths -> today.plusMonths(months.toLong())
    is Day.Weekday -> when {
        next -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(1).with(TemporalAdjusters.nextOrSame(day))
        after -> today.with(TemporalAdjusters.next(day))
        else -> today.with(TemporalAdjusters.nextOrSame(day))
    }
    is Day.OfMonth -> when {
        year != null && month != null -> if (day <= YearMonth.of(year, month).lengthOfMonth()) LocalDate.of(year, month, day) else null
        month != null -> nextOf(month, day, today)
        else -> nextOfMonth(day, today)
    }
}

/** Where its hour is over on [date], today, the next day that it can be: only of one that says no more than a day of the week or of a month. */
private fun Day.after(date: LocalDate): LocalDate? = when (this) {
    is Day.Weekday -> if (next || after) null else date.plusWeeks(1)
    is Day.OfMonth -> when {
        year != null || weekday != null -> null
        month != null -> nextOf(month, day, date.plusDays(1))
        else -> nextOfMonth(day, date.plusDays(1))
    }
    else -> null
}

/** Whether it can be [date]. */
private fun Day.allows(date: LocalDate, today: LocalDate): Boolean = when (this) {
    is Day.After -> date == today.plusDays(days.toLong())
    is Day.AfterMonths -> date == today.plusMonths(months.toLong())
    is Day.Weekday -> if (next || after) date == first(today) else date.dayOfWeek == day && !date.isBefore(today)
    is Day.OfMonth -> date.dayOfMonth == day && (month == null || date.monthValue == month) && (year == null || date.year == year) &&
        (weekday == null || date.dayOfWeek == weekday)
}

/** The last day of a range that begins on [first]: the first day that it can be from there. */
private fun Day.lastFrom(first: LocalDate, today: LocalDate): LocalDate? = when (this) {
    is Day.After, is Day.AfterMonths -> this.first(today)
    is Day.Weekday -> first.with(TemporalAdjusters.nextOrSame(day))
    is Day.OfMonth -> when {
        year != null -> this.first(today)
        month != null -> nextOf(month, day, first)
        else -> nextOfMonth(day, first)
    }?.takeIf { weekday == null || it.dayOfWeek == weekday }
}

/** The last day up to [today] that a day of a month with no year can be: of this month or year, or of one before. */
private fun Day.OfMonth.latest(today: LocalDate): LocalDate? {
    val yearly = month != null
    var at = if (month != null) YearMonth.of(today.year, month) else YearMonth.from(today)
    repeat(if (yearly) 9 else 13) {
        if (day <= at.lengthOfMonth()) at.atDay(day).let { if (!it.isAfter(today)) return it }
        at = if (yearly) at.minusYears(1) else at.minusMonths(1)
    }
    return null
}

/**
 * The same day in the week, the month or the year after this one ([stretch]), where only that is left to say: a day of the week, a day
 * with no month, a day and its month with no year.
 */
private fun Day.into(stretch: Stretch): Day = when {
    this is Day.Weekday -> if (stretch == Stretch.Week) copy(after = false, next = true) else this
    this !is Day.OfMonth || year != null || this.ahead != null -> this
    stretch == Stretch.Month && month == null -> copy(ahead = stretch)
    stretch == Stretch.Year && month != null -> copy(ahead = stretch)
    else -> this
}

/** Of the month or of the year after this one ([Day.OfMonth.ahead]), the date that it is from [today]: «il 5 del mese prossimo» on 3 March is 5 April. */
private fun Day.on(today: LocalDate): Day {
    if (this !is Day.OfMonth) return this
    return when (ahead) {
        Stretch.Month -> YearMonth.from(today).plusMonths(1).let { copy(month = it.monthValue, year = it.year, ahead = null) }
        Stretch.Year -> copy(year = today.year + 1, ahead = null)
        else -> this
    }
}

/** The first day of the week (a Monday), of the month or of the year after those of [today]. */
private fun Stretch.start(today: LocalDate): LocalDate = when (this) {
    Stretch.Week -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(1)
    Stretch.Month -> YearMonth.from(today).plusMonths(1).atDay(1)
    else -> LocalDate.of(today.year + 1, 1, 1)
}

/** Whether [date] is in the week (from Monday), the month or the year after those of [today]. */
private fun Stretch.holds(date: LocalDate, today: LocalDate): Boolean = when (this) {
    Stretch.Week -> start(today).let { !date.isBefore(it) && date.isBefore(it.plusWeeks(1)) }
    Stretch.Month -> YearMonth.from(date) == YearMonth.from(today).plusMonths(1)
    else -> date.year == today.year + 1
}

/** The first [day] of a month from [from] on, of the months that have it: «il 31» in April is the 31st of May. */
private fun nextOfMonth(day: Int, from: LocalDate): LocalDate? {
    var month = YearMonth.from(from)
    repeat(13) {
        if (day <= month.lengthOfMonth()) month.atDay(day).let { if (!it.isBefore(from)) return it }
        month = month.plusMonths(1)
    }
    return null
}

/** The first [day] of that [month] from [from] on, in the years that have it: what is over this year is of the next one, and the 29th of February of the next that has it. */
private fun nextOf(month: Int, day: Int, from: LocalDate): LocalDate? {
    for (year in from.year..from.year + 8) {
        val days = YearMonth.of(year, month)
        if (day <= days.lengthOfMonth()) days.atDay(day).let { if (!it.isBefore(from)) return it }
    }
    return null
}

/** The first day from [from] on that is one of [days]. */
private fun nextAmong(days: Set<DayOfWeek>, from: LocalDate): LocalDate {
    var date = from
    while (date.dayOfWeek !in days) date = date.plusDays(1)
    return date
}

/**
 * When the words said, at [now]; null where what they say can't be, or is not enough to say a day. Of an [alarm], also where its hour is
 * not on the clock that night, as it jumps: what it would ring at is not sure, and what is written can't be.
 */
private fun Collected.at(title: String, hint: Part?, early: Boolean, now: ZonedDateTime, zone: ZoneId, alarm: Boolean = false): Written? {
    val today = now.toLocalDate()
    val clock = now.toLocalDateTime()
    // The week, the month, the year said apart from the day («riunione il mese prossimo alle 10»): of a day, or of how it repeats
    val apart = ahead
    if (apart != null && days.isEmpty() && every == null) return null
    // «la settimana prossima riunione venerdì», «il mese prossimo dentista il 5», «l'anno prossimo compleanno 12 marzo»: of that one
    if (apart != null && !apart.of) days.replaceAll { it.into(apart.stretch) }
    // «il 5 del mese prossimo», «12 marzo dell'anno prossimo»: the days become the dates that they are from today, and so what the
    // event says it was understood by ([clue]) is a date
    days.replaceAll { it.on(today) }
    last = last?.on(today)
    val part = part
    val last = last
    val lastsDays = lastsDays
    val every = every
    later?.let { minutes ->
        if (days.isNotEmpty() || last != null || begin != null || end != null || part != null || every != null || lastsDays != null || allDay) return null
        // As much later as it says, on the clock: where it goes back an hour, maybe the second time of that hour
        val at = now.plusMinutes(minutes).truncatedTo(ChronoUnit.MINUTES)
        return timed(title, at.toLocalDateTime(), null, lasts, zone, null, Clue.Hour, second = at.isAfter(ZonedDateTime.of(at.toLocalDateTime(), zone)))
    }
    if (end != null && (begin == null || lasts != null)) return null
    val wholeDays = allDay || last != null || lastsDays != null
    if (wholeDays && (begin != null || lasts != null || part != null)) return null
    if (last != null && (every != null || lastsDays != null)) return null
    var start = begin ?: part?.usual()
    val end = end
    if (start != null && end != null && part == null) start = start.before(end, hint)
    if (start != null && part != null && start.sure && !start.midnight && !part.allows(start.h * 60 + start.m)) return null
    // «stasera alle 9 di mattina» can't be; «stanotte alle 3 del mattino» can
    if (start?.part != null && part != null && start.part != part && !part.allows(start.readings(null, null, today = false)[0])) return null
    for (day in days) if (day is Day.OfMonth && day.year != null && day.year !in today.year..today.year + 10) return null
    val spec = days.minByOrNull { it.rank }
    val on = every?.days.orEmpty()
    // «palestra ogni lunedì dalla settimana prossima», «yoga every tuesday starting next month»: from the first day of that one
    val since = if (apart?.from == true) apart.stretch.start(today) else today
    var date = when {
        spec != null -> spec.first(today) ?: return null
        on.isNotEmpty() -> nextAmong(on, since)
        else -> since
    }
    // «tra 99 anni»: no further than a year that is written can be
    if (date.year > today.year + 10) return null
    // «ferie dal 28 dicembre al 6 gennaio» on the 30th: the days that go on are those that began, not those of next year
    if (last != null && spec is Day.OfMonth && spec.year == null) {
        spec.latest(today)?.let { began -> if (last.lastFrom(began, today)?.isBefore(today) == false) date = began }
    }
    var minutes = 0
    if (start != null) {
        val readings = start.readings(part, hint, today = date == today, both = spec == Day.After(0), early = early, alarm = alarm)
        val ahead = if (date == today) readings.firstOrNull { date.atStartOfDay().plusMinutes(it.toLong()) > clock } else null
        minutes = ahead ?: readings[0]
        if (ahead == null && date == today) {
            // Over: the next day that it can be, where it says no more than that.
            val later = when {
                spec != null -> spec.after(date)
                on.isNotEmpty() -> nextAmong(on, date.plusDays(1))
                else -> date.plusDays(1)
            }
            if (later != null) {
                date = later
                minutes = start.readings(part, hint, today = false, early = early, alarm = alarm)[0]
            }
        }
    }
    if (days.any { !it.allows(date, today) }) return null
    if (on.isNotEmpty() && date.dayOfWeek !in on) return null
    if (start == null) {
        val lastDay = when {
            last != null -> last.lastFrom(date, today) ?: return null
            lastsDays != null -> date.plusDays(lastsDays - 1L)
            else -> date
        }
        if (lastDay.isBefore(date) || lastDay.isAfter(date.plusDays(366))) return null
        // «dal 28 dicembre al 6 gennaio dell'anno prossimo»: of days that begin before it, the last ones are in it
        if (apart != null && !apart.stretch.holds(date, today) && !apart.stretch.holds(lastDay, today)) return null
        return Written(title, date, lastDay, every = every, by = clue)
    }
    // «il menu della settimana prossima va fatto venerdì», «next week dentist tomorrow»: where the day is not in that week, month or
    // year, nothing
    if (apart != null && !apart.stretch.holds(date, today)) return null
    val from = date.atStartOfDay().plusMinutes(minutes.toLong())
    if (alarm && ZonedDateTime.of(from, zone).toLocalDateTime() != from) return null
    val until = end?.let { date.atStartOfDay().plusMinutes((it.after(minutes) ?: return null).toLong()) }
    return timed(title, from, until, lasts, zone, every, clue)
}

/**
 * One with hours, from [from] to [until] or for [lasts] minutes, on the clock as it is there: where it jumps, as it is after the jump;
 * where it goes back, the first time of the hour that comes twice, or the [second].
 */
private fun timed(
    title: String,
    from: LocalDateTime,
    until: LocalDateTime?,
    lasts: Long?,
    zone: ZoneId,
    every: Repeat?,
    by: Clue,
    second: Boolean = false,
): Written {
    val begins = ZonedDateTime.of(from, zone).second(second)
    val ends = until?.let { ZonedDateTime.of(it, zone) } ?: lasts?.let { begins.plusMinutes(it) }
    val begin = begins.toLocalDateTime()
    val end = ends?.toLocalDateTime()
    return Written(title, begin.toLocalDate(), (end ?: begin).toLocalDate(), begin.toLocalTime(), end?.toLocalTime(), lasts?.let(Duration::ofMinutes), every, by, second)
}

/**
 * The half of the day that the words of the title say, where they say one: «cena», «aperitivo», «cinema», «serata giochi», «date
 * night» the evening, «colazione» the morning.
 */
private fun hint(t: List<Token>, taken: BooleanArray): Part? {
    var evening = false
    var morning = false
    for (i in t.indices) {
        if (taken[i] || t[i].kind != Shape.Word) continue
        val part = PARTS[t[i].plain]
        if (t[i].plain in EVENING_WORDS || part == Part.Evening || part == Part.Night) evening = true
        if (t[i].plain in MORNING_WORDS || part == Part.Morning) morning = true
    }
    return if (evening == morning) null else if (evening) Part.Evening else Part.Morning
}

/**
 * Whether the words of the title leave early: «volo», «treno», «sveglia», «flight»; «wake» where it wakes somebody ([WOKEN]), and
 * «sveglie», «alarms» where all the title is of an alarm ([ALARMS_EARLY]), with the words that say how early ([EARLY_ALARM]), for whom
 * and whose, and as it is asked ([asked]): «metti le sveglie molto presto alle 6», «set up alarms at 6», «set my alarms at 5», «can you
 * set alarms at 6». So does who asks to be woken, «mi svegli alle 6?», «ci sveglieresti alle 6?» ([woken]).
 */
private fun early(t: List<Token>, taken: BooleanArray): Boolean {
    val title = woken(t.indices.filter { !taken[it] && t[it].kind == Shape.Word }.map { t[it].plain })
    val alarmed = asked(title) { it }.all { it in ALARMS_EARLY || it in SETS || it in LITTLE || it in EARLY_ALARM || it in WOKEN || it in MINE }
    return title.indices.any { i ->
        val word = title[i]
        word in EARLY_WORDS || word == "wake" && title.getOrNull(i + 1) in WOKEN || word in ALARMS_EARLY && alarmed
    }
}

// The title.

private val SEPARATORS = setOf(",", ";", ":", "-", "–", "—", "·", "|", "/", "•", "~", "_", "@")
private val CLOSING = setOf(",", ".", ";", ":", "!", "?", ")", "]", "}", "…", "»", "”")
private val OPENING = setOf("(", "[", "{", "«", "“", "¿", "¡")
private val BRACKETS = mapOf("(" to ")", "[" to "]", "{" to "}", "«" to "»", "“" to "”")

/** The signs that end a sentence: after what is said for kindness at the start, they go with it, «Per favore. Riunione alle 15». */
private val ENDS = setOf(".", "!", "?", "…")

/** The words that a dot shortens, which keep it at the end of a title: «visita dal dott.». */
private val SHORTENED = setOf("dott", "dr", "prof", "sig", "sigg", "ing", "avv", "arch", "geom", "rag", "ecc", "etc", "mr", "mrs", "ms", "st", "jr", "sr", "vs")

/**
 * What is left of [text] once what says when ([taken]) is taken away: each piece as it was typed, with one space between where
 * something was taken; the signs that were only there to keep the words apart at the two ends go, and so do brackets left empty. Null
 * where nothing is left that says what: only little words, signs, or the words that look for the events.
 */
private fun title(text: String, t: List<Token>, taken: BooleanArray): String? {
    fun separator(i: Int) = t[i].kind == Shape.Sign && t[i].plain in SEPARATORS
    // What is left, once: where something was taken (a cut), the bracket it leaves empty goes, and so does a separator after another.
    // What goes passes its cut on to what comes after it.
    val kept = ArrayList<Int>(t.size)
    val cut = ArrayList<Boolean>(t.size)
    var gap = false
    for (i in t.indices) {
        if (taken[i]) {
            gap = true
            continue
        }
        val left = kept.lastOrNull()
        if (gap && left != null) {
            if (t[left].kind == Shape.Sign && t[i].kind == Shape.Sign && BRACKETS[t[left].plain] == t[i].plain) {
                kept.removeAt(kept.lastIndex)
                cut.removeAt(cut.lastIndex)
                continue
            }
            if (separator(left) && separator(i)) continue
        }
        kept += i
        cut += gap
        gap = false
    }
    // The full stop that ends a sentence, as a voice writes it: not one of the dots of «...», nor that of a word shortened, «dott.», or
    // of an initial, «Marco B.», «S.p.A.».
    fun stop(i: Int): Boolean {
        if (t[i].plain != ".") return false
        val before = t.getOrNull(i - 1)?.takeIf { !t[i].spaced } ?: return true
        return when (before.kind) {
            Shape.Sign -> before.plain != "." && before.plain != "…"
            Shape.Word -> taken[i - 1] || (before.plain !in SHORTENED && before.plain.length > 1)
            Shape.Number -> true
        }
    }
    // The separators at the two ends go, and at the end that full stop. At the start so do the signs that end a sentence, with a space
    // after them, as a voice writes what says when before the rest: «Domani alle 15. Dentista.», «Stasera alle 20! Cena con Anna.».
    // Not those of a name: «.NET meetup».
    var first = 0
    while (first < kept.size && separator(kept[first])) first++
    var past = first
    while (past < kept.size && (separator(kept[past]) || t[kept[past]].plain in ENDS)) past++
    if (past < kept.size && t[kept[past]].spaced) first = past
    var last = kept.lastIndex
    while (last >= first && (separator(kept[last]) || stop(kept[last]))) last--
    if (first > last) return null
    fun worthy(from: Int, to: Int) = (from..to).any {
        val k = t[kept[it]]
        when (k.kind) {
            Shape.Word -> k.plain !in LITTLE && k.plain !in SEARCH_WORDS
            Shape.Number -> true
            Shape.Sign -> Character.getType(k.plain.codePointAt(0)) == Character.OTHER_SYMBOL.toInt()
        }
    }
    if (!worthy(first, last)) return null
    // What is said for kindness at the two ends is no part of it (Errand.kt), where something worthy is left: «sveglia Anna alle 7
    // grazie», «dentista martedì alle 15 per favore», «please dinner with Sam at 8». At the end only where what says when, or a sign,
    // keeps it apart from the rest: «viaggio per piacere», «Santa Maria delle Grazie», «party to say thank you» keep theirs. At the start
    // not where a name begins with it, its word and the next one with their capitals, or that word again: «Please Like Me», «Please
    // Please Me»; and with the separators after it, the signs that end its sentence, «Per favore. Riunione», «Please! Dinner».
    fun plain(from: Int, to: Int) = (from..to).map { t[kept[it]].plain }
    // Whether the sign at [i] ends a sentence: «!», «?», «…», a full stop, the last of «...».
    fun ends(i: Int) = t[i].plain in ENDS && (t[i].plain != "." || stop(i) || (!t[i].spaced && t.getOrNull(i - 1)?.plain == "."))
    // At the end the signs that end their sentence go with them, and only then: «cena alle 20, grazie!»; «Festa!» keeps its own. One
    // that ends the sentence before them keeps them apart, as a separator does: «Dentista domani alle 15. Grazie.».
    var bare = last
    while (bare > first && ends(kept[bare])) bare--
    val tail = politeAtEnd(plain(first, bare))
    if (tail in 1..bare - first) {
        val from = bare - tail + 1
        // Each word with its capital, and no sentence that ends before them, they are a name, as at the start: «cinema alle 21 Thank
        // You», «spettacolo alle 21 Grazie». Not all in capitals, nor after a full stop, where the capital is the sentence's.
        val named = !ends(kept[from - 1]) &&
            (from..bare).all { m -> t[kept[m]].cased && Character.isUpperCase(text.codePointAt(t[kept[m]].from)) }
        if (!named && (cut[from] || separator(kept[from - 1]) || ends(kept[from - 1]))) {
            var end = from - 1
            while (end >= first && (separator(kept[end]) || stop(kept[end]))) end--
            if (end >= first && worthy(first, end)) last = end
        }
    }
    val head = politeAtStart(plain(first, last))
    if (head in 1..last - first) {
        val next = first + head
        fun capital(m: Int) = t[kept[m]].kind == Shape.Word && Character.isUpperCase(text.codePointAt(t[kept[m]].from))
        if (!(capital(first) && capital(next)) && politeAtStart(plain(next, last)) == 0) {
            var start = next
            while (start <= last && (separator(kept[start]) || t[kept[start]].plain in ENDS)) start++
            if (start <= last && worthy(start, last)) first = start
        }
    }
    val out = StringBuilder()
    for (m in first..last) {
        val k = t[kept[m]]
        if (m > first) {
            val before = t[kept[m - 1]]
            if (cut[m]) {
                if (k.plain !in CLOSING && before.plain !in OPENING) out.append(' ')
            } else {
                appendGap(out, text, before.to, k.from)
            }
        }
        out.append(text, k.from, k.to)
    }
    return out.toString().trim().ifEmpty { null }
}

/** What was typed between two pieces, with a space where there were more. */
private fun appendGap(out: StringBuilder, text: String, from: Int, to: Int) {
    var spaced = false
    for (i in from until to) {
        val c = text[i]
        if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
            if (!spaced) out.append(' ')
            spaced = true
        } else {
            out.append(c)
            spaced = false
        }
    }
}
