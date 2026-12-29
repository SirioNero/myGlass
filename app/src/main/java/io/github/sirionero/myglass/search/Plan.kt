package io.github.sirionero.myglass.search

import io.github.sirionero.myglass.events.DAY
import io.github.sirionero.myglass.events.DayWord
import io.github.sirionero.myglass.events.Every
import io.github.sirionero.myglass.events.Words
import io.github.sirionero.myglass.events.dayWord
import io.github.sirionero.myglass.events.first
import io.github.sirionero.myglass.events.hour
import io.github.sirionero.myglass.events.hours
import io.github.sirionero.myglass.events.plannedAloud
import io.github.sirionero.myglass.events.plannedPieces
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/*
 * A new event written in the search (Group.Plan): whether it has its card, and what that says of when it is. Pure, with tests
 * (PlanTest). What the words say is understood by Written.kt, which says what it understood the day by (Written.by); whether that is
 * enough for a card is decided here, with the rule of the design: an hour with its sign or a date with its month, and a title. A day
 * alone («dentista giovedì», «cena domani», «dentista il 12») only where the first word of the title is always an event: «meteo
 * domani» and «farmacia aperta domenica» are looked for. The card is the sister of that of an event that is found (EventCard.kt),
 * and says the days with the same words ([io.github.sirionero.myglass.events.planned]).
 */

/**
 * The first words of a title that make an event by themselves, in Italian and in English, as they are compared ([wordsOf]): a short
 * list, and none of them is something that is looked for, as «meteo», «orari», «treni», «cinema» or «farmacia» are. «Appuntamento»
 * is not here: with it Written.kt looks for the events, and writes none.
 */
private val ALWAYS = (
    "dentista medico dottore dottoressa visita analisi prelievo vaccino esame colloquio riunione lezione cena pranzo aperitivo " +
        "compleanno anniversario matrimonio palestra allenamento parrucchiere barbiere chiamata telefonata videochiamata udienza " +
        "dentist doctor checkup meeting interview exam lesson dinner lunch birthday anniversary wedding gym workout haircut call"
    ).split(' ').toHashSet()

/** What may be before that first word: «la riunione domani». */
private val ARTICLES = setOf("il", "lo", "la", "i", "gli", "le", "l", "un", "uno", "una", "the", "a", "an")

/**
 * The first words of a title that is no event but an alarm or a timer to be set, as a voice says it: «metti la sveglia alle sette»,
 * «svegliami alle 7», «imposta un timer per le 8», «set an alarm for 7am». They have no card of an event: an alarm that the clock can
 * set has one of its own (Errand.kt).
 */
private val ALARMS = "sveglia sveglie svegliami svegliarmi svegliaci svegliarci timer timers alarm alarms countdown".split(' ').toHashSet()

/**
 * What may be before those, with the articles: what sets an alarm or a timer, also as it is asked of somebody, «imposti la sveglia alle
 * 7?», «mi punti la sveglia?», «mi metteresti la sveglia alle 7?», and the other verbs that make one ([MAKES]), «crea una sveglia alle
 * 7», «aggiungi una sveglia», «fammi la sveglia alle 7», «add an alarm at 7». «comprare una sveglia» is something to do.
 */
internal val SETS = (
    "metti mettimi imposta impostami punta puntami attiva attivami avvia avviami programma set start imposti punti programmi attivi avvii " +
        "metteresti imposteresti punteresti programmeresti attiveresti avvieresti crea creami aggiungi aggiungimi fissa fissami fammi " +
        "programmami create add make"
    ).split(' ').toHashSet()

/**
 * Those of [SETS] that make many other things: they ask for an alarm only where its word comes right after them, and nothing of
 * something else after it ([asksForAlarm]). «aggiungi le pile alla sveglia», «crea la playlist della sveglia», «fissa la sveglia rotta»,
 * «make sure the alarm is on», «create alarm schedule» are things to do.
 */
internal val MAKES = setOf("crea", "creami", "aggiungi", "aggiungimi", "fissa", "fissami", "fammi", "create", "add", "make")

/** That it is a new one, before the word of an alarm or of a timer: «nuova sveglia alle 7», «new alarm at 7», «nuovo timer». */
internal val FRESH = setOf("nuova", "nuove", "nuovo", "nuovi", "new")

/**
 * What says why, after the word of an alarm: «svegliami alle 7 che ho il treno», «wake me up at 6 because I have a flight». The alarm is
 * asked, and no event; but the clock can't say why, and the hour may be that of what is said after it: no card of the clock either.
 */
internal val BECAUSE = setOf("che", "perche", "because", "cause")

/**
 * What may come after the word of an alarm and is nobody's name: «sveglia presto domani alle 6», «sveglia molto presto», «svegliami
 * prestissimo», «wake me up very early», as the little words.
 */
internal val EARLY_ALARM = setOf("presto", "prestissimo", "molto", "early", "very")

/**
 * Whether the event written in what is typed has its card: where it was understood by an hour or by a date with its month; by a day
 * alone, where the first word of its title is always an event; by how often alone («riunione ogni mese»), never. An alarm or a timer
 * has none.
 */
val Written.shown: Boolean
    get() = !alarm && when (by) {
        Clue.Hour, Clue.Date -> true
        Clue.Weekday, Clue.FromToday, Clue.DayNumber -> wordsOf(title).split(' ').firstOrNull { it.isNotEmpty() && it !in ARTICLES } in ALWAYS
        Clue.Often -> false
    }

/**
 * Whether the title is an alarm or a timer to be set ([ALARMS]), and no event: «wake me up» too, and with who it is for and whose before
 * it, «set me an alarm», «set up an alarm», «set my alarm», «metti la mia sveglia» ([WOKEN], [MINE]). Not where a name follows the word
 * of the alarm, once the articles are left out: who is to be woken, «sveglia Anna alle 7», «sveglia la nonna», is an event, as the card
 * of the clock could not say that name. A little word after it, «sveglia per la palestra», «presto» ([EARLY_ALARM]), or nothing, is an
 * alarm. What is said for kindness is nobody either, nor how it is asked, as for the head of the voice ([asked]): «svegliami alle 7
 * grazie», «please set an alarm at 7», «mi metti la sveglia alle 7?», «can you set an alarm at 7», «mi svegli alle 7?»; nor what a
 * voice says before it and after it, «Allora, svegliami alle 7», «Svegliami alle 7, va bene?», nor why, «svegliami alle 7 che ho il
 * treno» ([BECAUSE]). A sentence that asks for an alarm writes no event, wherever its words are ([asksForAlarm]): «metti subito la
 * sveglia alle 7»; unless a word of it is an event by itself ([ALWAYS]), «set up meeting about alarm system at 3», where it is an alarm
 * only as its words are in order: «mi svegli per la riunione alle 7?» is one.
 */
internal val Written.alarm: Boolean
    get() {
        if (alarmIn(title)) return true
        // Who it is said to, before a comma, also after what a voice says first: «Mamma, svegliami alle 7», «Mom, wake me up at 7»,
        // «Ehi Luca, svegliami alle 7», «Ok Google, svegliami alle 7». No event; nor the card of the clock (Errand.kt), as it was
        // asked of somebody else.
        val to = unopened(title.substringBefore(',', ""))
        return to.size == 1 && to[0] !in ALWAYS && alarmIn(title.substringAfter(','))
    }

/**
 * Whether the words of a [title] as a voice says them, with what it says before and after ([unopened]: «Allora, svegliami», «Svegliami,
 * va bene?»), ask for an alarm or a timer ([Written.alarm]).
 */
private fun alarmIn(title: String): Boolean {
    val all = unopened(title)
    if (asksForAlarm(all) && all.none { it in ALWAYS }) return true
    val words = asked(woken(all)) { it }.dropWhile { it in ARTICLES || it in SETS || it in WOKEN || it in MINE || it in FRESH || it in DOES }
    val first = words.firstOrNull() ?: return false
    if (first == "wake") return words.getOrNull(1).let { it == "me" || it == "us" || it == "up" }
    if (first !in ALARMS) return false
    val after = words.drop(1).firstOrNull { it !in ARTICLES }
    return after == null || after in LITTLE_WORDS || after in EARLY_ALARM || after in BECAUSE
}

/**
 * The title as the card says it, and as the calendar receives it: with its capital, where its first word is all small letters. One that
 * has a capital of its own keeps it as it is: «iPhone da riparare», «eBay».
 */
fun Written.heading(): String =
    if (title.takeWhile { !it.isWhitespace() }.any { it.isUpperCase() }) title else title.replaceFirstChar { it.titlecase() }

/**
 * Whether it repeats. Then its card does not say that the calendar app opens it filled in, but, in ink, that the repetition is to be
 * checked there: Etar takes the rule, Fossify Calendar opens it once (ricerca-scrivere.md).
 */
val Written.repeats: Boolean get() = every != null

/**
 * What the page of a new event of the calendar app receives: what was written ([Written.extras]), with the title of the card; but of
 * one all day not the midnights in UTC that Android writes in its calendar, which the calendar apps read each in its own way. Of its
 * first day and of its last a moment that is that day both in UTC and on the clock of the phone ([zone]), and no midnight, which some
 * apps take for the day before and some do not: whichever way an app reads them, its page has those days (ricerca-scrivere.md says
 * what each app does).
 */
fun Written.given(zone: ZoneId): Map<String, Any> {
    val extras = extras(zone) + (EVENT_TITLE to heading())
    return if (!allDay) extras else extras + mapOf(EVENT_BEGIN to midday(first, zone), EVENT_END to midday(last, zone))
}

/** The middle of the hours that are [day] both in UTC and on the clock of [zone]: as far from either midnight as can be. */
private fun midday(day: LocalDate, zone: ZoneId): Long {
    val noon = day.atTime(12, 0).toInstant(ZoneOffset.UTC)
    return noon.minusSeconds(zone.rules.getOffset(noon).totalSeconds / 2L).toEpochMilli()
}

/**
 * Whether what is [typed] is all the [name] of something that was found, an app, a song, somebody, a place: then it is that, and no
 * event, also where it has a day («Saturday in the Park» is a song). Accents, capitals and signs don't count.
 */
fun wholeName(typed: String, name: String?): Boolean {
    val words = wordsOf(typed)
    return name != null && words.isNotEmpty() && words == wordsOf(name)
}

/** Whether what is [typed] is all the name of one of the rows that were [found] ([wholeName]): then there is no card of a new event. */
fun namedIn(typed: String, found: List<Section<Found>>): Boolean {
    val words = wordsOf(typed)
    return words.isNotEmpty() && found.any { section -> section.rows.any { one -> one.names.any { it != null && wordsOf(it) == words } } }
}

/** The names of what was found, that may be typed whole: of an app, a song, somebody, a place, a room or a thing of the house. */
private val Found.names: List<String?>
    get() = when (this) {
        is Found.App -> listOf(app.label)
        is Found.Action -> listOf(name)
        is Found.Chat -> listOf(name)
        is Found.Human -> listOf(person.name, person.nick)
        is Found.Event -> listOf(event.title, event.place)
        is Found.OfHouse -> listOf(thing.title, thing.place)
        is Found.Board -> rooms.map { it.name }
        is Found.Somebody -> listOf(thing.title, contact?.name)
        is Found.Tune -> listOf(song.title.text)
        is Found.Download -> listOf(app.name)
        else -> emptyList()
    }

/**
 * The words of a new event that those of an event found don't have, as they are written in the middle of a sentence: [at] an hour
 * («alle %1$s»), every day of the week ([everyOn], «ogni %1$s»), and two of them ([and], «%1$s e %2$s»). The rest are those of [words].
 */
class PlanWords(val words: Words, val at: String, val everyOn: String, val and: String)

/** Between the first day and the last one, and between an hour and another of another day. */
private const val DASH = "–"

/**
 * When the event [written] is, as its card says it in its largest letters, [today] on the clock of the phone ([zone]): the pieces
 * that go on a line together, and break only between them, each with what goes after it. «Martedì 29,» «alle 15:00»; «Domani,»
 * «lunedì 28,» «9:00 – 10:00»; «Martedì 12 gennaio,» «tutto il giorno»; «Martedì 12 –» «sabato 16 gennaio»; «Ogni martedì,» «alle
 * 18:00». Of one that repeats otherwise than every week or every day, how often comes last, «ogni mese», or that it repeats.
 */
fun PlanWords.said(written: Written, today: LocalDate, zone: ZoneId): List<String> = with(words) {
    val out = ArrayList<String>()
    fun add(piece: String) {
        if (out.isNotEmpty() && !out.last().endsWith(DASH)) out[out.lastIndex] = out.last() + ","
        out += piece
    }
    val often = written.every
    val weekly = often?.takeIf { it.unit == ChronoUnit.WEEKS && it.times == 1 }
    val more = written.allDay && written.last != written.first
    when {
        weekly != null -> add(first(everyOn.format(weekdays(weekly, written.first))))
        often.daily -> add(first(every.getValue(Every.Day)))
        more -> {
            // The month once: «Martedì 12 – sabato 16 gennaio».
            val dates = dayWord(written.first, today) is DayWord.Date && dayWord(written.last, today) is DayWord.Date
            val month = written.first.month == written.last.month && written.first.year == written.last.year
            val start = if (dates && month) listOf("${written.first.dayOfWeek.named(locale)} ${written.first.dayOfMonth}") else plannedPieces(written.first, today)
            start.forEachIndexed { i, piece ->
                val one = if (i == 0) first(piece) else piece
                add(if (i == start.lastIndex) "$one $DASH" else one)
            }
            add(plannedPieces(written.last, today).joinToString(", "))
        }
        else -> plannedPieces(written.first, today).forEachIndexed { i, piece -> add(if (i == 0) first(piece) else piece) }
    }
    if (written.begin != null) {
        val begins = written.begins(zone)
        val ends = written.ends(zone)
        when {
            ends == null -> add(at.format(hour(begins, zone)))
            ends - begins < DAY -> add(hours(begins, ends, zone))
            else -> {
                add("${hour(begins, zone)} $DASH")
                add(plannedPieces(Instant.ofEpochMilli(ends).atZone(zone).toLocalDate(), today).joinToString(", "))
                add(hour(ends, zone))
            }
        }
    } else if (!more) {
        add(allDay)
    }
    if (often != null && weekly == null && !often.daily) add(every.getValue(often.kind))
    out
}

/**
 * A piece of [said] as the card writes it. Alone wider than a line, as with letters twice as large, it breaks at its spaces, never
 * inside a word, and a number stays with what comes after it: «domenica» «10 gennaio»; «09:00 –» «10:00»; «3:00 PM».
 */
fun String.numbersKept(): String = replace(AFTER_A_NUMBER, "\u00A0")

private val AFTER_A_NUMBER = Regex("(?<=\\d) ")

/** When the event [written] is, as it is read aloud, with the dates whole: «domani, venerdì 1 gennaio, alle 15:00». */
fun PlanWords.aloud(written: Written, today: LocalDate, zone: ZoneId): String = with(words) {
    val out = ArrayList<String>()
    val often = written.every
    val weekly = often?.takeIf { it.unit == ChronoUnit.WEEKS && it.times == 1 }
    val more = written.allDay && written.last != written.first
    out += when {
        weekly != null -> everyOn.format(weekdays(weekly, written.first))
        often.daily -> every.getValue(Every.Day)
        more -> days.format(plannedAloud(written.first, today), plannedAloud(written.last, today))
        else -> plannedAloud(written.first, today)
    }
    if (written.begin != null) {
        val begins = written.begins(zone)
        val ends = written.ends(zone)
        out += when {
            ends == null -> at.format(hour(begins, zone))
            ends - begins < DAY -> hoursSpoken.format(hour(begins, zone), hour(ends, zone))
            else -> "${hour(begins, zone)} $DASH ${plannedAloud(Instant.ofEpochMilli(ends).atZone(zone).toLocalDate(), today)}, ${hour(ends, zone)}"
        }
    } else if (!more) {
        out += allDay
    }
    if (often != null && weekly == null && !often.daily) out += every.getValue(often.kind)
    out.joinToString(", ")
}

private val Repeat?.daily: Boolean get() = this != null && unit == ChronoUnit.DAYS && times == 1

/** How the card of an event found says it: «ogni mese», «ogni anno», and that it repeats where it is not every one of them. */
private val Repeat.kind: Every
    get() = when {
        times != 1 -> Every.Other
        unit == ChronoUnit.MONTHS -> Every.Month
        unit == ChronoUnit.YEARS -> Every.Year
        unit == ChronoUnit.WEEKS -> Every.Week
        unit == ChronoUnit.DAYS -> Every.Day
        else -> Every.Other
    }

/** The days of the week [often] is on, from Monday, by their names: that of its first time ([from]) where none is said. */
private fun PlanWords.weekdays(often: Repeat, from: LocalDate): String {
    val names = often.days.ifEmpty { setOf(from.dayOfWeek) }.sorted().map { it.named(words.locale) }
    return if (names.size == 1) names[0] else and.format(names.dropLast(1).joinToString(", "), names.last())
}

private fun DayOfWeek.named(locale: Locale): String = getDisplayName(TextStyle.FULL, locale)
