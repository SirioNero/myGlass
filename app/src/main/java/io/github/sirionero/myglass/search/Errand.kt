package io.github.sirionero.myglass.search

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

/*
 * The head of the voice: four sentences that the search understands, as a voice says them or a hand types them («dov'è Anna»,
 * «accendi la luce in cucina», «timer di 10 minuti», «sveglia alle 7»), in Italian and in English together. Pure, with tests
 * (ErrandTest, ErrandPhrasesTest). What is understood adds to the search, and takes nothing from it: the X of a sentence is looked for
 * also where the sentence says, as if it were typed alone, and the rest is the search of always. The one thing it takes away is under
 * the card of a timer or an alarm, which the words make as sure as a sum: there nothing writes them anywhere.
 *
 * Nothing is done by itself. What a sentence asks is done only by a finger on its row, never by "Go", which a keyboard that listens
 * may press with nobody looking; before that touch nothing of it leaves, and after it the clock receives only numbers. The rules are in
 * .claude/note/ricerca-scrivere.md and ricerca-casa.md.
 */

/** What a sentence asks, among the four that the search understands. */
sealed interface Errand {
    /** «dov'è Anna», «where is Anna»: [who] among the people, as it was typed, without the article before it. */
    data class Where(val who: String) : Errand

    /**
     * «accendi la luce in cucina», «turn the porch light off»: [what] among the things of the house, as it was typed, without the
     * article before it, with the button of that [verb] marked; that of «apri» and «open» also among the apps and the pages of Android.
     */
    data class Turn(val verb: Verb, val what: String) : Errand

    /** «timer di 10 minuti»: a timer of so many [seconds], from one to a day. */
    data class Timer(val seconds: Long) : Errand

    /** «sveglia alle 7»: the alarm that the clock rings at [time], whose first time is on [day]. */
    data class Alarm(val day: LocalDate, val time: LocalTime) : Errand
}

/** Whether a clock sets it: a timer or an alarm, which have a card of their own (Group.Clock). */
val Errand.clock: Boolean get() = this is Errand.Timer || this is Errand.Alarm

/**
 * What [typed] asks, at [at] on the clock of the phone ([zone]); null where it is none of the four. [locale] says only in which order a
 * day and a month are written in numbers, as for an event. The sentence opens with its form: capitals, accents, apostrophes and the
 * signs at its end don't count, nor do «per favore», «grazie», «please» at its two ends; of a timer and an alarm anywhere, nor how it
 * is asked, «mi metti la sveglia alle 7?» ([asked]). A text longer than an event is read ([LONGEST_WRITTEN]), or with two orders in
 * it («accendi la luce e spegni la tv»), asks nothing.
 */
fun errandIn(typed: String, at: Long, zone: ZoneId, locale: Locale): Errand? {
    if (typed.length > LONGEST_WRITTEN) return null
    val all = piecesOf(typed)
    val words = polite(all) { it.plain }
    if (words.isEmpty() || twoOrders(words)) return null
    val text = typed.substring(words.first().from, words.last().to)
    val from = words.first().from
    val shifted = words.map { Word(it.from - from, it.to - from, it.plain, it.apart) }
    return timer(text, shifted) ?: alarm(text, shifted, at, zone, locale) ?: where(text, shifted) ?: turn(text, shifted)
}

/** A word of what is typed, from [from] to [to], as it is compared ([plain]); [apart] where a sign keeps it from the one before: «,», «.». */
private class Word(val from: Int, val to: Int, val plain: String, val apart: Boolean)

/** The signs that end a sentence, or a part of it: after one, another order may begin. */
private const val STOPS = ",;.!?:"

/** The words of [text], once from its start to its end: letters and digits, with the accents on them. */
private fun piecesOf(text: String): List<Word> {
    val out = ArrayList<Word>()
    var i = 0
    var apart = false
    while (i < text.length) {
        val c = text.codePointAt(i)
        if (!Character.isLetterOrDigit(c)) {
            if (c < 128 && c.toChar() in STOPS) apart = true
            i += Character.charCount(c)
            continue
        }
        val start = i
        while (i < text.length) {
            val d = text.codePointAt(i)
            if (!Character.isLetterOrDigit(d) && Character.getType(d) != Character.NON_SPACING_MARK.toInt()) break
            i += Character.charCount(d)
        }
        out += Word(start, i, wordsOf(text.substring(start, i)).trim(), apart && out.isNotEmpty())
        apart = false
    }
    return out
}

/** What is said for kindness at the start of a sentence, and at its end: it asks nothing. */
private val POLITE_START = listOf(listOf("per", "favore"), listOf("per", "piacere"), listOf("please"))
private val POLITE_END = POLITE_START + listOf(listOf("grazie"), listOf("grazie", "mille"), listOf("thanks"), listOf("thank", "you"))

/**
 * The [words] without what is said for kindness at their two ends, each as it is compared ([plain]); what is only that stays. For the
 * title of an alarm too (Plan.kt): «svegliami alle 7 grazie» wakes nobody called «grazie».
 */
internal fun <T> polite(words: List<T>, plain: (T) -> String): List<T> {
    var from = 0
    var to = words.size
    var again = true
    while (again && from < to) {
        again = false
        for (one in POLITE_START) if (to - from > one.size && one.indices.all { plain(words[from + it]) == one[it] }) {
            from += one.size
            again = true
        }
        for (one in POLITE_END) if (to - from > one.size && one.indices.all { plain(words[to - one.size + it]) == one[it] }) {
            to -= one.size
            again = true
        }
    }
    return words.subList(from, to)
}

/** How many of the first of [words], each as it is compared, are said for kindness at the start of a sentence: the longest, or none. */
internal fun politeAtStart(words: List<String>): Int =
    POLITE_START.maxOfOrNull { one -> if (one.size <= words.size && one.indices.all { words[it] == one[it] }) one.size else 0 } ?: 0

/** How many of the last of [words] are said for kindness at the end of a sentence: the longest, or none. */
internal fun politeAtEnd(words: List<String>): Int =
    POLITE_END.maxOfOrNull { one -> if (one.size <= words.size && one.indices.all { words[words.size - one.size + it] == one[it] }) one.size else 0 } ?: 0

/** What is said for kindness anywhere in what asks for an alarm or a timer, and «ok»; the longest first. */
private val KIND = listOf(
    listOf("per", "favore"), listOf("per", "piacere"), listOf("ti", "prego"), listOf("mi", "raccomando"), listOf("grazie", "mille"), listOf("thank", "you"),
    listOf("perfavore"), listOf("grazie"), listOf("please"), listOf("thanks"), listOf("ok"), listOf("okay"),
)

/** How a question that asks for it opens: «can you set an alarm at 7», «mi puoi mettere la sveglia alle 7?»; the longest first. */
private val QUESTIONS = listOf(
    listOf("can", "you"), listOf("could", "you"), listOf("would", "you"), listOf("will", "you"), listOf("mi", "puoi"), listOf("mi", "potresti"),
    listOf("puoi"), listOf("potresti"),
)

/** What sets it after «puoi» and «potresti»: «puoi mettere la sveglia alle 7?», «potresti farmi partire un timer?»; the longest first. */
private val TO_SET = listOf(listOf("far", "partire"), listOf("fare", "partire"), listOf("farmi", "partire")) + (
    "mettere mettermi impostare impostarmi puntare puntarmi attivare attivarmi avviare avviarmi programmare programmarmi"
    ).split(' ').map { listOf(it) }

/**
 * The [words] of what asks for an alarm or a timer, each as it is compared ([plain]), as an order says them: without what is said
 * for kindness anywhere ([KIND]: «metti per favore la sveglia alle 7», «ok svegliami alle 7», «svegliami alle 7 ti prego»), the
 * opening of a question ([QUESTIONS], «can you set an alarm at 7», «could you wake me up at 7»; «puoi mettere la sveglia alle 7?»,
 * with what sets it, [TO_SET]) and «mi» before what sets it, as it is asked of somebody: «mi metti la sveglia alle 7?», «mi imposti un
 * timer di 10 minuti?», «mi fai partire un timer?» ([SETS]).
 */
internal fun <T> asked(words: List<T>, plain: (T) -> String): List<T> {
    fun longest(forms: List<List<String>>, i: Int) =
        forms.firstOrNull { form -> i + form.size <= words.size && form.indices.all { plain(words[i + it]) == form[it] } }?.size ?: 0
    val out = ArrayList<T>(words.size)
    var i = 0
    var question = false
    while (i < words.size) {
        val kind = longest(KIND, i)
        if (kind > 0) {
            i += kind
            continue
        }
        if (question) {
            question = false
            val sets = longest(TO_SET, i)
            if (sets > 0) {
                i += sets
                continue
            }
        }
        val opens = if (out.isEmpty()) longest(QUESTIONS, i) else 0
        if (opens > 0) {
            question = plain(words[i + opens - 1]).let { it == "puoi" || it == "potresti" }
            i += opens
            continue
        }
        val next = words.getOrNull(i + 1)?.let(plain)
        if (plain(words[i]) == "mi" && next != null && (next in SETS || next == "fai")) {
            i++
            continue
        }
        out += words[i++]
    }
    return out
}

/** What asks for something to be done before «you», to whom is asked: «can you», «could you»; in Italian, «puoi», «potresti». */
private val CAN = setOf("can", "could", "would", "will")

/**
 * Whether [words] ask for an alarm, wherever their words are: one that wakes ([WAKING]; «wake» only where it wakes somebody, as for
 * the hour, Written.kt, or where it is asked, «can you wake Anna at 7»), and one that sets it ([SETS]) or asks for it; «svegli» after
 * «mi» and «ci» does both, «mi svegli alle 7?», and «fai» after «mi» asks, «mi fai la sveglia alle 7?». «metti subito la sveglia alle
 * 7», «sveglia alle 7, me la metti?», «puoi mettere la sveglia alle 7?» write no event (Plan.kt), even where the clock can't be told
 * what they ask. «ricordami di puntare la sveglia alle 22» is something to do, and one; «ti svegli alle 7?» asks nothing.
 */
internal fun asksForAlarm(words: List<String>): Boolean {
    fun you(i: Int) = words.getOrNull(i) == "you" && words.getOrNull(i - 1) in CAN
    fun wakesUs(i: Int) = words[i] == "svegli" && words.getOrNull(i - 1).let { it == "mi" || it == "ci" }
    return words.indices.any { i -> words[i] in WAKING && (words[i] != "wake" || words.getOrNull(i + 1) in WOKEN || you(i - 1)) || wakesUs(i) } &&
        words.indices.any { i ->
            words[i] in SETS || words[i] == "puoi" || words[i] == "potresti" || you(i) || wakesUs(i) || words[i] == "fai" && words.getOrNull(i - 1) == "mi"
        }
}

/** What joins two orders: «accendi la luce e spegni la tv», «then». */
private val THEN = setOf("e", "ed", "and", "poi", "then")

/**
 * The words that begin an order: after [THEN], or after a sign that ends a part of the sentence, another one begins. What sets an
 * alarm or a timer ([SETS]) too, also as it is asked, after «mi»: «accendi la luce e mi metti la sveglia alle 7».
 */
private val ORDERS = (
    "accendi accendere spegni spegnere apri aprire chiudi chiudere turn switch open close svegliami svegliarmi wake dov dove where"
    ).split(' ').toHashSet() + SETS

/** Whether the [words] give two orders: then the sentence asks nothing, as nobody can tell which one is meant. */
private fun twoOrders(words: List<Word>): Boolean {
    fun order(i: Int) = words[i].plain in ORDERS || words[i].plain == "mi" && words.getOrNull(i + 1)?.plain in SETS
    return order(0) && (1 until words.size).any { i -> order(i) && (words[i].apart || words[i - 1].plain in THEN) }
}

/** The articles before an X: «dov'è la nonna», «accendi le luci», «where is the dog». */
private val ARTICLES = setOf("il", "lo", "la", "i", "gli", "le", "l", "un", "uno", "una", "the", "a", "an")

/** The rest of [text] from the word at [k] of [words], without the article before it; null where nothing is left, or only little words. */
private fun rest(text: String, words: List<Word>, k: Int, until: Int = words.size): String? {
    var at = k
    if (at < until - 1 && words[at].plain in ARTICLES) at++
    if (at >= until || words[at].plain in LITTLE_WORDS) return null
    return text.substring(words[at].from, words[until - 1].to)
}

/** Whether [words] begin with all of [form], from [k]. */
private fun opens(words: List<Word>, form: List<String>, k: Int = 0): Boolean =
    k + form.size <= words.size && form.indices.all { words[k + it].plain == form[it] }

// 1. Where.

/** The forms of «dov'è X», the longest first: as Whisper and Home Assistant write it too, «dove X». */
private val WHERE = listOf(
    listOf("dove", "si", "trova"), listOf("dov", "e"), listOf("dove", "e"), listOf("dove", "sta"), listOf("where", "is"),
    listOf("where", "s"), listOf("dove"), listOf("where"),
)

/** «dov'è Anna», «dove si trova Luca», «dove sta la nonna», «Dove Anna?», «where is grandma»: X among the people. */
private fun where(text: String, words: List<Word>): Errand.Where? {
    val form = WHERE.firstOrNull { opens(words, it) } ?: return null
    return rest(text, words, form.size)?.let(Errand::Where)
}

// 2. The house.

/** The verbs of the house that open a sentence, and what each asks; the longest first. */
private val TURNS = listOf(
    listOf("turn", "on") to Verb.On, listOf("switch", "on") to Verb.On, listOf("turn", "off") to Verb.Off, listOf("switch", "off") to Verb.Off,
    listOf("accendi") to Verb.On, listOf("accendere") to Verb.On, listOf("spegni") to Verb.Off, listOf("spegnere") to Verb.Off,
    listOf("apri") to Verb.Open, listOf("aprire") to Verb.Open, listOf("chiudi") to Verb.Close, listOf("chiudere") to Verb.Close,
    listOf("open") to Verb.Open, listOf("close") to Verb.Close,
)

/** «turn the porch light off»: the verb at the end. */
private val TURNED = mapOf("on" to Verb.On, "off" to Verb.Off)

/** «accendi la luce in cucina», «chiudi la tenda», «apri Spotify», «turn on the kitchen light», «turn the porch light off». */
private fun turn(text: String, words: List<Word>): Errand.Turn? {
    TURNS.firstOrNull { (form, _) -> opens(words, form) }?.let { (form, verb) -> return rest(text, words, form.size)?.let { Errand.Turn(verb, it) } }
    val first = words.first().plain
    val last = TURNED[words.last().plain]
    if ((first == "turn" || first == "switch") && last != null && words.size > 2) return rest(text, words, 1, words.size - 1)?.let { Errand.Turn(last, it) }
    return null
}

// 3. A timer.

/** What may set a timer, before it; and for whom, «mettimi», «set me», «set up»; and as it is asked, «mi imposti un timer?» ([asked]). */
private val TIMER_VERBS = listOf(
    listOf("fai", "partire"), listOf("attiva"), listOf("imposta"), listOf("metti"), listOf("avvia"), listOf("attivami"), listOf("impostami"),
    listOf("mettimi"), listOf("avviami"), listOf("attivi"), listOf("imposti"), listOf("avvii"), listOf("set"), listOf("start"),
)

/** What may be between «timer» and how long: «timer di 10 minuti», «timer da 5 min», «metti il timer a mezz'ora», «for 10 minutes». */
private val TIMER_LINKS = setOf("di", "da", "per", "a", "for", "of")

/**
 * «timer di 10 minuti», «attiva un timer di dieci minuti», «imposta un timer da 5 min», «metti il timer a mezz'ora», «timer 1 ora e
 * 20», «set a timer for 10 minutes», «set a 5 minute timer». As for an alarm, who it is for and whose may be between what sets it and
 * its word: «mettimi un timer di 10 minuti», «set me a timer», «set up a timer», «set my timer», «metti il mio timer» ([WOKEN],
 * [MINE]). How long is all the rest ([lengthOf]): «timer di 10 minuti per la pasta» has a label, which is for later, and «timer alle
 * 15» an hour, and no length. As it is asked, as an order: «mi metti un timer di 10 minuti?», «can you set a timer for 10 minutes»
 * ([asked]).
 */
private fun timer(text: String, all: List<Word>): Errand.Timer? {
    val words = asked(all) { it.plain }
    if (words.isEmpty()) return null
    var k = TIMER_VERBS.firstOrNull { opens(words, it) }?.size ?: 0
    if (k > 0) while (k < words.size && words[k].plain in WOKEN) k++
    if (k < words.size && words[k].plain in ARTICLES) k++
    if (k < words.size && words[k].plain in MINE) k++
    if (k >= words.size) return null
    if (words[k].plain == "timer") {
        var at = k + 1
        if (at < words.size && words[at].plain in TIMER_LINKS) at++
        if (at >= words.size) return null
        return lengthOf(text.substring(words[at].from, words.last().to))?.let(Errand::Timer)
    }
    // «set a 5 minute timer»
    if (words.last().plain != "timer" || words.size - k < 2) return null
    return lengthOf(text.substring(words[k].from, words[words.size - 2].to))?.let(Errand::Timer)
}

// 4. An alarm.

/**
 * The words that wake: one of them makes an alarm, and after it the words are read as a clock hears them (Written.kt). «svegliare»
 * only where it is asked, «mi puoi svegliare alle 7?» ([asksForAlarm]): «svegliare Anna» is somebody else's. «svegliarci» as
 * «svegliarmi»: «puoi svegliarci alle 7?».
 */
internal val WAKING = setOf("sveglia", "sveglie", "svegliami", "svegliarmi", "svegliaci", "svegliarci", "svegliare", "alarm", "alarms", "wake")

/**
 * What may be in the title of an alarm, beside the words that wake, and the little ones: «metti la sveglia», «wake me up», «set me up an
 * alarm» ([WOKEN]), «set my alarm», «metti la mia sveglia» ([MINE], only before the word that wakes: «sveglia per i miei» is somebody
 * else's), «sveglia presto domani alle 6», «sveglia molto presto», «svegliami prestissimo» ([EARLY_ALARM]).
 */
private val OF_AN_ALARM = SETS + EARLY_ALARM + WOKEN + MINE

/**
 * «sveglia alle 7», «svegliami alle 7», «metti la sveglia alle sette e mezza», «sveglia domani alle 6:45», «svegliami tra 20 minuti»,
 * «set an alarm for 7am», «wake me up at 6:30»: what [writtenIn] reads with an hour, as an alarm, that neither repeats nor ends, with a
 * title made only of the words of an alarm ([WAKING], [OF_AN_ALARM], the little ones), and whose moment is the first to come with that
 * hour: when the alarm that the clock sets will ring. «svegliami alle 3» is the first three to come, of the night or of the afternoon.
 * «domani», «stasera», a day count only where they are that one: «sveglia giovedì alle 7» on a Monday is nothing, better than the wrong
 * day. A timer is never an alarm: «timer alle 15» is no length, and nothing. Nor is the second time of an hour that comes twice, the
 * night the clock goes back («svegliami tra 2 ore» at 01:30): the clock is told only the hour, and rings at the first one; nor an hour
 * that the clock skips, the night it jumps.
 */
private fun alarm(text: String, words: List<Word>, at: Long, zone: ZoneId, locale: Locale): Errand.Alarm? {
    if (words.none { it.plain in WAKING }) return null
    val written = writtenIn(text, at, zone, locale, alarm = true) ?: return null
    val begin = written.begin ?: return null
    if (written.by != Clue.Hour || written.every != null || written.end != null || written.lasts != null || written.last != written.first) return null
    if (written.secondTime) return null
    val title = asked(wordsOf(written.title).split(' ').filter { it.isNotEmpty() }) { it }
    // The first word that wakes somebody: «wake» alone wakes nobody, «can you wake at 7», and with it «at 6» is of the afternoon
    // (Written.kt).
    val wakes = title.indices.firstOrNull { title[it] in WAKING && (title[it] != "wake" || title.getOrNull(it + 1) in WOKEN) } ?: return null
    if (title.any { it !in WAKING && it !in OF_AN_ALARM && it !in LITTLE_WORDS } || !written.alarm) return null
    if (title.drop(wakes).any { it in MINE }) return null
    val time = LocalTime.of(begin.hour, begin.minute)
    return Errand.Alarm(written.first, time).takeIf { it.day == ringsOn(time, at, zone) }
}

/** The day on which a clock that is told [time] at [at] ([zone]) rings for the first time: today, if that is still to come, or tomorrow. */
fun ringsOn(time: LocalTime, at: Long, zone: ZoneId): LocalDate {
    val now = Instant.ofEpochMilli(at).atZone(zone)
    val today = now.toLocalDate()
    return if (today.atTime(time).atZone(zone).isAfter(now)) today else today.plusDays(1)
}

/** When the alarm rings, in milliseconds, on the clock of [zone]: once that is past, its card goes. */
fun Errand.Alarm.rings(zone: ZoneId): Long = day.atTime(time).atZone(zone).toInstant().toEpochMilli()

/** The word that says the day an alarm rings on its card: «Oggi», «Domani», «Stanotte». */
enum class AlarmDay { Today, Tomorrow, Tonight }

/** The small hours, of the night that has «Stanotte» on the card of an alarm: until 05:00. */
private val SMALL_HOURS_END: LocalTime = LocalTime.of(5, 0)

/**
 * The word for the day the alarm rings, at [now] on the clock of [zone]. Where it rings in the small hours, from midnight to 05:00,
 * and its eve is past noon, «Stanotte»: who reads «Domani, alle 03:00» at eleven in the evening may think of the night after. So it
 * stays after midnight, until it rings; before noon the night is still far, and it is «Domani». Else «Oggi» or «Domani», as the
 * day is.
 */
fun Errand.Alarm.dayWord(now: Long, zone: ZoneId): AlarmDay {
    val at = Instant.ofEpochMilli(now).atZone(zone)
    val eve = day.minusDays(1).atTime(LocalTime.NOON).atZone(zone)
    return when {
        time < SMALL_HOURS_END && !at.isBefore(eve) -> AlarmDay.Tonight
        day == at.toLocalDate() -> AlarmDay.Today
        else -> AlarmDay.Tomorrow
    }
}

/** The next moment after [now] at which [dayWord] may say another word, on the clock of [zone]: noon or midnight, the nearer. */
fun nextDayWord(now: Long, zone: ZoneId): Long {
    val at = Instant.ofEpochMilli(now).atZone(zone)
    val noon = at.toLocalDate().atTime(LocalTime.NOON).atZone(zone)
    val next = if (at.isBefore(noon)) noon else at.toLocalDate().plusDays(1).atStartOfDay(zone)
    return next.toInstant().toEpochMilli()
}

// What the card says.

/** The parts of a timer as its card says them: so many hours, minutes and seconds, those that are not none. «1 ora e 30 minuti». */
enum class TimerPart { Hours, Minutes, Seconds }

/** How long a timer of so many [seconds] is, in its parts, the largest first: a minute and a half is «1 minuto e 30 secondi». */
fun spanOf(seconds: Long): List<Pair<TimerPart, Int>> = listOf(
    TimerPart.Hours to (seconds / 3600).toInt(), TimerPart.Minutes to (seconds % 3600 / 60).toInt(), TimerPart.Seconds to (seconds % 60).toInt(),
).filter { it.second > 0 }

/**
 * The pieces of how long a timer is, as its card writes them, that go on a line together and break only between them: «1 ora» «e 30
 * minuti»; «1 ora,» «20 minuti» «e 30 secondi». [say] writes one part, «30 minuti», and [then] the last after another, «e %1$s».
 */
fun spanPieces(parts: List<Pair<TimerPart, Int>>, say: (TimerPart, Int) -> String, then: String): List<String> = parts.mapIndexed { i, (span, n) ->
    val one = say(span, n)
    when {
        i > 0 && i == parts.lastIndex -> then.format(one)
        parts.size > 2 && i < parts.lastIndex - 1 -> "$one,"
        else -> one
    }
}

// The card.

/**
 * The card of a timer or an alarm that [errand] asks for, with the sources that are [on]: where «Timer e sveglie» is on, where a clock
 * of the phone sets it ([clocks], as Android said them), and of an alarm only until it rings ([now], on the wall clock of [zone]). Null
 * where there is none: then the words are those of always, whatever they ask, and the search is that of always under them, with «Cerca
 * … in» a music app and the apps to download (Search.canSend). Only under the card are they as sure as a sum.
 */
fun clockCard(errand: Errand?, on: Set<Group>, clocks: ClockApps, now: Long, zone: ZoneId): Found.Clock? {
    if (Group.Clock !in on) return null
    return when (errand) {
        is Errand.Timer -> clocks.timer?.let { Found.Clock(errand, it) }
        is Errand.Alarm -> clocks.alarm?.takeIf { errand.rings(zone) > now }?.let { Found.Clock(errand, it) }
        is Errand.Where, is Errand.Turn, null -> null
    }
}

// Which clock.

/**
 * An app that answers for a timer or an alarm (`AlarmClock.ACTION_SET_TIMER`, `ACTION_SET_ALARM`): its package ([app]) with the
 * [activity] that does, its [name] as in the list of the apps, and whether myGlass [may] ask it: where that activity wants no
 * permission, or one that myGlass has (`ActivityInfo.permission`), as `SET_ALARM`, which the clock of Android wants. Where it wants
 * another one, its card only opens it.
 */
data class ClockApp(val app: String, val activity: String, val name: String, val may: Boolean)

/**
 * Which of the [clocks] the card uses: the one that Android opens ([chosen], by its package), if myGlass may ask it; else, of those it
 * may ask, the one opened more ([opened]), then by name. Where it may ask none, the same order among all of them, which it only opens.
 * None where there is no clock: then there is no card, nor its line on the page.
 */
fun chooseClock(clocks: List<ClockApp>, chosen: String?, opened: (String) -> Double): ClockApp? {
    val order = compareByDescending<ClockApp> { opened(it.app) }.thenBy { it.name.lowercase(Locale.ROOT) }.thenBy { it.app }.thenBy { it.activity }
    val may = clocks.filter { it.may }
    return may.firstOrNull { it.app == chosen } ?: may.minWithOrNull(order) ?: clocks.firstOrNull { it.app == chosen } ?: clocks.minWithOrNull(order)
}

// The button of the house.

/**
 * Which of the rows of the house has its button in the accent, for a sentence that asked a [verb]: the first, in the order they are,
 * whose button says that verb now ([says], by its id); it has it as long as its button says it, and it passes to no other. [held] is
 * the one that had it, and stays the one ([Accent]).
 */
fun accentOf(rows: List<String>, says: (String) -> Verb?, verb: Verb, held: String?): String? =
    if (held != null) held.takeIf { says(it) == verb } else rows.firstOrNull { says(it) == verb }

/**
 * Who has had the accent for these words: once one has had it, no other does ([accentOf]). Written after it is drawn. The [rows] of
 * the house are those that are drawn, in their order: the results say them before the rows are drawn.
 */
class Accent(val verb: Verb?) {
    var held: String? = null
        private set

    var rows: List<String> = emptyList()

    /** The one that has it now, among these [rows]. */
    fun of(rows: List<String>, says: (String) -> Verb?): String? = verb?.let { accentOf(rows, says, it, held) }

    /** It was drawn on [one]: from now on it is that one or none. */
    fun drawn(one: String?) {
        if (held == null && one != null) held = one
    }
}
