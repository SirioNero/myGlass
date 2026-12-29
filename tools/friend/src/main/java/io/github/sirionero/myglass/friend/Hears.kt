package io.github.sirionero.myglass.friend

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

/** Where the friend keeps what its ears are to say ([Hears]), as a check told it through the Writer. */
internal const val HEARS = "hears"

/** The words of each sentence, one after the other; how long each takes, in ms; and the error that the sentence ends with, 0 for none. */
internal const val WORDS = "words"
internal const val STEP = "step"
internal const val ERROR = "error"

/**
 * What a check tells the ears of the friend to say of the next sentences, until it tells them something else: as `am broadcast` with
 * `--es words "…" --el step 3000 --ei error 7`.
 */
internal fun Context.hears(intent: Intent) {
    getSharedPreferences(HEARS, Context.MODE_PRIVATE).edit()
        .putString(WORDS, intent.getStringExtra(WORDS).orEmpty())
        .putLong(STEP, intent.getLongExtra(STEP, 700))
        .putInt(ERROR, intent.getIntExtra(ERROR, 0))
        .commit()
}

/**
 * The ears of the phone, as the recognition that Android's settings choose would be (Whisper, on GrapheneOS), for the voice of the
 * search: these hear nothing. Of each sentence they say what a check told them ([hears]): one word more each step, as louder and softer
 * sound, then all the words; or else, at the end, the error that they were told; with no words and no error, the silence. Asked to stop
 * they say what they had, and asked to cancel they say no more. In the log only that they were asked and how it ended, never a word.
 * There are none until a check turns them on (pm enable) and chooses them in Android's settings (voice_recognition_service).
 */
class Hears : RecognitionService() {
    private val later = Handler(Looper.getMainLooper())
    private var said = emptyList<String>()

    /** Whether a sentence is on, between the start and its end, an error or a cancel. */
    private var listening = false

    override fun onStartListening(intent: Intent, listener: Callback) {
        later.removeCallbacksAndMessages(null)
        val told = getSharedPreferences(HEARS, MODE_PRIVATE)
        val words = told.getString(WORDS, null).orEmpty().split(' ').filter { it.isNotEmpty() }
        val step = told.getLong(STEP, 700)
        // With no words and no error, the silence: as a real one, it says so once it has waited.
        val error = told.getInt(ERROR, 0).let { if (it == 0 && words.isEmpty()) SpeechRecognizer.ERROR_SPEECH_TIMEOUT else it }
        Log.i("Friend", "The ears are asked to listen by ${intent.getStringExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE) ?: "somebody"}: ${words.size} words, then ${if (error == 0) "the end" else "error $error"}")
        said = emptyList()
        // Who is busy says so at once.
        if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) return end(listener, error)
        listening = true
        tell { listener.readyForSpeech(Bundle()) }
        if (words.isNotEmpty()) tell { listener.beginningOfSpeech() }
        for (count in 1..words.size) {
            later.postDelayed({
                said = words.take(count)
                tell { listener.rmsChanged(if (count % 2 == 0) 4f else 9f) }
                tell { listener.partialResults(results(said)) }
            }, step * count)
        }
        later.postDelayed({
            if (words.isNotEmpty()) {
                tell { listener.rmsChanged(-2f) }
                tell { listener.endOfSpeech() }
            }
            if (error != 0) end(listener, error) else ended(listener, words)
        }, step * (words.size + 1))
    }

    override fun onStopListening(listener: Callback) {
        later.removeCallbacksAndMessages(null)
        tell { listener.endOfSpeech() }
        if (said.isEmpty()) end(listener, SpeechRecognizer.ERROR_SPEECH_TIMEOUT) else ended(listener, said)
    }

    override fun onCancel(listener: Callback) {
        later.removeCallbacksAndMessages(null)
        listening = false
        Log.i("Friend", "The ears are cancelled, after ${said.size} words")
    }

    /**
     * Once the app that asked has done with its SpeechRecognizer (destroy), Android cancels the sentence and lets the ears go: it unbinds
     * them right after the cancel, and on a slow phone that comes first, sometimes, with the cancel then lost. The sentence is cancelled
     * all the same, and so it is said (voice-typing with Android 17 and voice-leaving with 15, 29 December 2026: no onCancel and no word
     * more; with 17 Android froze the friend soon after, as an app with nothing on).
     */
    override fun onDestroy() {
        later.removeCallbacksAndMessages(null)
        if (listening) Log.i("Friend", "The ears are cancelled, after ${said.size} words, as Android lets them go")
        listening = false
        super.onDestroy()
    }

    private fun ended(listener: Callback, words: List<String>) {
        listening = false
        Log.i("Friend", "The ears give the ${words.size} words of the sentence")
        tell { listener.results(results(words)) }
    }

    private fun end(listener: Callback, error: Int) {
        later.removeCallbacksAndMessages(null)
        listening = false
        Log.i("Friend", "The ears end with error $error")
        tell { listener.error(error) }
    }

    private fun results(words: List<String>) = Bundle().apply {
        putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(words.joinToString(" ")))
        putFloatArray(SpeechRecognizer.CONFIDENCE_SCORES, floatArrayOf(0.9f))
    }

    /** Who asked may have gone meanwhile: then nobody is told. */
    private fun tell(what: () -> Unit) {
        runCatching(what).onFailure { Log.i("Friend", "The ears can't tell: ${it.javaClass.simpleName}") }
    }
}
