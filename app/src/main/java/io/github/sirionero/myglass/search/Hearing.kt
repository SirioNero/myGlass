package io.github.sirionero.myglass.search

import java.util.Locale

/*
 * The ears of the search (design-1.0-voice.md): when they listen, and what becomes of what they hear. They are not myGlass's: the
 * search asks the phone to listen, with the recognition chosen in its settings, and only Ears.kt talks with that. Here is the rest,
 * with nothing of Android, and with its tests (HearingTest).
 */

/**
 * What the ears do now. They listen only with the search open and in front, one sentence at a time: after a touch on their sign
 * ([touched]), or, with "Listen as soon as I open Search", as soon as the search alone opens with nothing written ([opened]). Whatever
 * is written stops them, and what is written counts ([wrote]); so does the search closing, or anything coming over it ([left]). Once
 * the sentence is over its words are in the field as if written ([ended]), and nothing starts by itself: a finger on its row does that,
 * or Go, as for what is typed. In the silence they stop, and say nothing ([failed]); where the phone says no more of a sentence, it is
 * over as one with no words ([quiet]).
 */
internal sealed interface Hearing {
    /** Not listening. [said] is why the last sentence brought no words, where that is worth saying: the empty field says it, until anything else comes. */
    data class Still(val said: Unheard? = null) : Hearing

    /**
     * Listening to the [sentence]th sentence since the Home began, which tells it from one before or after it: what the phone still says of
     * another is not for this one. [heard] is what it has understood of it so far, which the empty field shows in place of its hint.
     */
    data class Listening(val sentence: Int, val heard: String = "") : Hearing
}

/** What the phone has said of a sentence, as the search takes it: how the ears are [now], and the [words] to write in the field, if any. */
internal data class Over(val now: Hearing, val words: String? = null)

/** Why a sentence brought no words, where the empty field says so. */
internal enum class Unheard {
    /** Something was heard, and nothing understood. */
    NotUnderstood,

    /** The recognition was listening for another, or was asked too much: in a moment it may listen. */
    Busy,

    /** It did not listen, for a reason of its own: the network that it wanted, the sound, the server, or what it is itself. Asking again may do. */
    Failed,

    /**
     * With the microphone allowed, and the app that listens having its own, it says that myGlass may not record: it doesn't see myGlass, and
     * it would need to, to know that it may (as Parakeetype, which Android does not let see myGlass). Asking again doesn't change that:
     * another one, chosen in Android's settings, may.
     */
    Unseen,

    /**
     * It says that it may not record, and it is so: the app that listens has no microphone itself, as Whisper says where it was refused it,
     * or given it only that time, or had it taken back. Not myGlass, but that app is to be given it, on its page of Android.
     */
    Deaf,

    /**
     * It doesn't know the language that it is asked to listen in, the one in which myGlass speaks ([listeningIn]): that is not among its
     * own, and nothing is to be downloaded. Another one may.
     */
    Foreign,

    /** It has the language that it is asked to listen in, but not yet downloaded: that is done in the app itself. */
    NoLanguage,
    ;

    /** Whether asking again doesn't change it: then the page "Search" also says what can be done, with Apri ([trouble]). */
    val lasting: Boolean get() = this == Unseen || this == Deaf || this == Foreign || this == NoLanguage
}

/** A touch on the sign: it listens to a sentence, the [next] one; or, while it listens, it stops, and nothing of that sentence counts. */
internal fun Hearing.touched(next: Int): Hearing = if (this is Hearing.Listening) Hearing.Still() else Hearing.Listening(next)

/**
 * The search alone has opened, with what is [written] in it: with "Listen as soon as I open Search" ([atOnce]) it listens to the [next]
 * sentence, unless something is written already (a search that was kept, and is back with its words: those are what it is for), or it
 * is only [back] from a page of Android, as it was left there: only who opens it has it listen. Whatever it said of the last time is gone.
 */
internal fun Hearing.opened(atOnce: Boolean, written: String, next: Int, back: Boolean = false): Hearing =
    if (atOnce && !back && written.isEmpty()) Hearing.Listening(next) else Hearing.Still()

/** Something is written in the field, or taken away from it: it stops listening, and what is written counts. What it said before goes. */
internal fun Hearing.wrote(): Hearing = Hearing.Still()

/** The search has closed, or something has come over it, or the Home is not in front any more: it stops listening, and nothing of that counts. */
internal fun Hearing.left(): Hearing = wrote()

/** What the phone has understood so far of a [sentence], best first: shown, and never written, until the sentence is over. Of another nothing. */
internal fun Hearing.partly(sentence: Int, words: List<String>?): Hearing =
    if (this is Hearing.Listening && this.sentence == sentence) spoken(words)?.let { copy(heard = it) } ?: this else this

/**
 * The [sentence] is over, and these are its [words], best first: written in the field, as if typed. Where there are none the phone has
 * understood nothing; and what it says of another sentence, one that was stopped, counts for nothing. Nor do they where the field has
 * something [written] in it meanwhile, a letter or a recent search that came as the sentence ended, before the voice was told so: what
 * is written counts, and the words go.
 */
internal fun Hearing.ended(sentence: Int, words: List<String>?, written: String = ""): Over {
    if (this !is Hearing.Listening || this.sentence != sentence) return Over(this)
    if (written.isNotEmpty()) return Over(Hearing.Still())
    val spoken = spoken(words)
    return Over(Hearing.Still(if (spoken == null) Unheard.NotUnderstood else null), spoken)
}

/**
 * The phone has said nothing more of the [sentence] for [QUIET] ms, neither words nor an error, nor how loud it is: the sentence is over,
 * as one that brought no words. So Whisper does of a sentence that it writes as nothing (WhisperRecognitionService: no results, no
 * error), and the field would say Ti ascolto until a touch.
 */
internal fun Hearing.quiet(sentence: Int): Hearing =
    if (this is Hearing.Listening && this.sentence == sentence) Hearing.Still(Unheard.NotUnderstood) else this

/**
 * How long the phone may say nothing of a sentence, in ms. Whisper says nothing while it waits for the voice and records it, 30 s at
 * most, and then while it writes, which on the emulator took 30 s more: a sentence quiet for less may only be slow.
 */
internal const val QUIET = 60_000L

/**
 * The [sentence] has brought no words, for this [error] of SpeechRecognizer, where myGlass [mayRecord] or not, and the app that listens
 * ([earsMayRecord]): see [unheard].
 */
internal fun Hearing.failed(sentence: Int, error: Int, mayRecord: Boolean, earsMayRecord: Boolean = true): Hearing =
    if (this is Hearing.Listening && this.sentence == sentence) Hearing.Still(unheard(error, mayRecord, earsMayRecord)) else this

/**
 * Of the words that the phone says, the best that has anything in it, a letter or a digit, on one line: what another app says passes
 * from [told]. Without what Whisper writes of the silence ([unsaid]), and without the full stop that ends a sentence, as Whisper writes
 * one ([unstopped]); the capital stays, as typed. Of «...», or of the subtitles of a silence, nothing: the sentence brought no words.
 */
internal fun spoken(words: List<String>?): String? =
    words?.firstNotNullOfOrNull { told(it)?.let(::unsaid)?.let(::unstopped)?.takeIf { said -> said.any(Char::isLetterOrDigit) } }

/**
 * What Whisper writes of a silence, or of a noise, as if it had been said: the last line of the subtitles of the videos that it learned
 * from. It comes alone, or at the end of what was said. Only whole sentences that nobody says to a search, whatever their capitals and
 * the signs at their end: «Grazie.», or «you», could be said, and stay.
 */
private val UNSAID = listOf(
    "Sottotitoli creati dalla comunità Amara.org", "Sottotitoli e revisione a cura di QTSS", "Sottotitoli a cura di QTSS", "Grazie per la visione",
    "Subtitles by the Amara.org community", "Thanks for watching", "Thank you for watching", "Thank you so much for watching",
)

/** What ends a sentence, or a line of subtitles. */
private const val ENDS = ".!…"

/**
 * The [text] without what Whisper writes of the silence at its end ([UNSAID]), as often as it is there, and without the comma before
 * it: of a text that is only that, nothing. Where a word ends with those words, it is not them, and stays.
 */
private fun unsaid(text: String): String {
    var said = text
    while (true) {
        val bare = said.trimEnd { it.isWhitespace() || it in ENDS }
        val line = UNSAID.firstOrNull { bare.endsWith(it, ignoreCase = true) && bare.getOrNull(bare.length - it.length - 1)?.isLetterOrDigit() != true }
            ?: return said
        said = bare.dropLast(line.length).trimEnd { it.isWhitespace() || it in ",;:" }
    }
}

/** The words that a dot shortens, which keep it at the end of what is said, «dal dott.»: those that keep it at the end of a title (Written.kt). */
private val SHORTENED = setOf("dott", "dr", "prof", "sig", "sigg", "ing", "avv", "arch", "geom", "rag", "ecc", "etc", "mr", "mrs", "ms", "st", "jr", "sr", "vs")

/**
 * The [text] without the full stop that ends it, as a voice writes it, «Comprare il latte.»: what is said is a search, as if typed,
 * and the field, the row of a note and the recent searches would keep it. Not one of the dots of «...» or «…», nor that of a word
 * shortened, «dott.», or of an initial, «Marco B.», «S.p.A.», as at the end of a title (Written.kt).
 */
private fun unstopped(text: String): String {
    if (!text.endsWith('.')) return text
    val before = text.dropLast(1)
    val last = before.lastOrNull() ?: return before
    if (last == '.' || last == '…') return text
    val word = before.takeLastWhile { it.isLetter() }
    return if (word.isNotEmpty() && (word.length == 1 || word.lowercase(Locale.ROOT) in SHORTENED)) text else before.trimEnd()
}

/** Of what was [heard] so far, the last [count] words, after "…" where there were more: what the field shows of it where it has little room. */
internal fun lastWords(heard: String, count: Int = 3): String {
    val words = heard.split(' ').filter { it.isNotEmpty() }
    return if (words.size <= count) heard else "…" + words.takeLast(count).joinToString(" ")
}

/**
 * Of an error of SpeechRecognizer, by its number: what the empty field says of it, or null for nothing. In the silence it says nothing,
 * and so where Android has taken the microphone from myGlass: the sign is gone then, and the page "Search" says why. With the
 * microphone, a recognition that refuses for permissions is one that has none itself, where Android says that the app that listens
 * may not record ([earsMayRecord]); else one that doesn't see myGlass (it needs to, to know that it may listen). A language that it
 * doesn't know is not one that it has not downloaded yet: the first wants another one, the second the app itself.
 */
internal fun unheard(error: Int, mayRecord: Boolean, earsMayRecord: Boolean = true): Unheard? = when (error) {
    SPEECH_TIMEOUT -> null
    NO_MATCH -> Unheard.NotUnderstood
    RECOGNIZER_BUSY, TOO_MANY_REQUESTS -> Unheard.Busy
    INSUFFICIENT_PERMISSIONS -> if (!mayRecord) null else if (earsMayRecord) Unheard.Unseen else Unheard.Deaf
    LANGUAGE_NOT_SUPPORTED -> Unheard.Foreign
    LANGUAGE_UNAVAILABLE -> Unheard.NoLanguage
    else -> Unheard.Failed
}

/**
 * What the page "Search" is to say of the ears, once a sentence is over and they are [now]: why it brought no words, where asking again
 * doesn't change that ([Unheard.lasting]); else nothing, and what it said of the sentence before goes.
 */
internal fun trouble(now: Hearing): Unheard? = (now as? Hearing.Still)?.said?.takeIf { it.lasting }

/** The errors of SpeechRecognizer that are told apart, by their numbers in Android: HearingTest has them from there. */
internal const val SPEECH_TIMEOUT = 6
internal const val NO_MATCH = 7
internal const val RECOGNIZER_BUSY = 8
internal const val INSUFFICIENT_PERMISSIONS = 9
internal const val TOO_MANY_REQUESTS = 10
internal const val LANGUAGE_NOT_SUPPORTED = 12
internal const val LANGUAGE_UNAVAILABLE = 13

/** How loud what is heard is, from 0 to 1, of the level that the phone says of it in dB (onRmsChanged): from about -2, nothing, to 10. */
internal fun loudness(rmsDb: Float): Float = if (rmsDb.isNaN()) 0f else ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)

/**
 * Who listens on this phone: the recognition that Android has chosen, by the [name] of its app where that is known, and its [app], the
 * package, where its languages are: Apri opens it, for one that it lacks ([Unheard.NoLanguage]), and its page of Android for the
 * microphone that it has not ([Unheard.Deaf]).
 */
internal data class Recognition(val name: String?, val app: String? = null)

/**
 * Of the recognitions of the phone, by the component of each with the name of its app, the one [chosen] in Android's settings
 * (voice_recognition_service), both written as Android flattens a component: who listens, and by what name. Null where the phone has
 * none: then the voice has nothing to listen with. Where Android has not said which one, or not one of them, it is choosing another,
 * as when the one that was chosen goes away: that is the only one there is, if there is one, and else it has no name, nor an app.
 */
internal fun recognition(chosen: String?, offered: Map<String, String>): Recognition? {
    if (offered.isEmpty()) return null
    val which = chosen?.takeIf { it in offered } ?: offered.keys.singleOrNull()
    return Recognition(which?.let(offered::get), which?.substringBefore('/'))
}

/**
 * The language that the recognition is asked to listen in, as a tag of BCP 47: the one in which myGlass speaks, that of its [texts]
 * ("it", "en"), which Android chose from the [locales] of its configuration, those of the phone or the one chosen for myGlass alone in
 * Android's settings; with the country of the first of them in that language, as the phone has it, «it-IT», «en-GB», and nothing else
 * of it. Where none of them is in that language, as on a phone in Spanish, of which myGlass has no texts, it speaks English: the
 * language alone. So Whisper hears in it, and not in the one of its own settings (WhisperRecognitionService, which takes only what is
 * before the «-»), and Google's own is told which one it is to have downloaded.
 */
internal fun listeningIn(texts: String, locales: List<Locale>): String {
    val language = Locale.forLanguageTag(texts).language
    val country = locales.firstOrNull { it.language == language }?.country.orEmpty()
    return if (country.isEmpty()) language else "$language-$country"
}

/** Whether the field has the sign of the microphone: the voice turned on, the microphone allowed by Android, and something that listens. */
internal fun hears(on: Boolean, allowed: Boolean, recognition: Recognition?): Boolean = on && allowed && recognition != null

/**
 * Whether the voice was turned on, but Android does not allow the microphone: as long as its question is on the screen that is not known.
 * So it is also where the microphone was taken back later, in Android's settings, and where a copy has brought the voice from another phone.
 */
internal fun notAllowed(on: Boolean, allowed: Boolean, asking: Boolean): Boolean = on && !allowed && !asking
