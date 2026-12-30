package io.github.sirionero.myglass.search

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import io.github.sirionero.myglass.R
import java.util.Locale

/** Where Android writes which recognition it has chosen. It lets every app read it (`@Readable` in Settings.java), and no app write it. */
private const val CHOSEN = "voice_recognition_service"

/** No name of an app that listens is longer, where it is said. */
private const val NAME = 40

/** What the phone says of the sentence that it listens to, on the main thread: [Ears.listen] sends it here, and Voice.kt takes it. */
internal interface Listened {
    fun partly(words: List<String>?)

    fun ended(words: List<String>?)

    fun failed(error: Int)

    /** How loud it is now, from 0 to 1 ([loudness]): the sign breathes with it. */
    fun level(loud: Float)
}

/**
 * The only part of myGlass that talks with the ears of the phone, SpeechRecognizer: they are those of the recognition chosen in
 * Android's settings (Whisper, on GrapheneOS), with the microphone that Android allows myGlass (RECORD_AUDIO). myGlass has no
 * recognizer of its own and no network here: the sound goes from the microphone to that app, and only its words come back, one
 * sentence at a time. They go to [Listened], and from there into the field (Hearing.kt): never into the log, or anywhere else.
 */
internal class Ears(private val context: Context) {
    /**
     * Who listens on this phone, by the name of its app; null where nothing does. Asked of Android each time, as the search opens and the
     * page "Search" comes: another may have been chosen meanwhile, or installed, or taken away. That it sees them is the line of
     * `<queries>` for RecognitionService in the manifest.
     */
    fun recognition(): Recognition? {
        val apps = context.packageManager
        val offered = runCatching { apps.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0) }.getOrDefault(emptyList()).mapNotNull { it.serviceInfo }
            .associate { info -> ComponentName(info.packageName, info.name).flattenToString() to (told(info.applicationInfo.loadLabel(apps), NAME) ?: info.packageName) }
        val chosen = runCatching { Settings.Secure.getString(context.contentResolver, CHOSEN) }.getOrNull()?.let(ComponentName::unflattenFromString)?.flattenToString()
        return recognition(chosen, offered)
    }

    /**
     * Whether Android lets the [app] that listens record, itself: a recognition without the microphone says that it may not, as one that
     * doesn't see myGlass does (Unheard.Deaf, Unheard.Unseen). Asked of the package manager, away from the main thread; it sees that app
     * by the same line of `<queries>`. Where the app is not known, or Android doesn't say, it is as if it may.
     */
    fun mayRecord(app: String?): Boolean = app == null ||
        runCatching { context.packageManager.checkPermission(Manifest.permission.RECORD_AUDIO, app) == PackageManager.PERMISSION_GRANTED }.getOrDefault(true)

    /**
     * Listens to one sentence, with the recognition that Android has chosen now, and tells [heard] what it hears, until the sentence is
     * over or what this gives back stops it. Each sentence has a SpeechRecognizer of its own, made here and gone with it: the one chosen
     * may be another the next time.
     */
    fun listen(heard: Listened): () -> Unit {
        val ears = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrElse {
            Log.w("myGlass", "The phone can't be asked to listen: ${it.javaClass.simpleName}")
            heard.failed(SpeechRecognizer.ERROR_CLIENT)
            return {}
        }
        var over = false
        ears.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                if (!over) heard.level(loudness(rmsdB))
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (!over) heard.level(0f)
            }

            override fun onError(error: Int) {
                if (over) return
                over = true
                // Its number, and nothing of what was said.
                Log.i("myGlass", "The recognition did not listen to a sentence: error $error")
                heard.failed(error)
            }

            override fun onResults(results: Bundle?) {
                if (over) return
                over = true
                heard.ended(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION))
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (!over) heard.partly(partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION))
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val locales = context.resources.configuration.locales
        val asked = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        for ((name, value) in asking(context.packageName, context.getString(R.string.events_language), List(locales.size()) { locales[it] })) {
            when (value) {
                is Boolean -> asked.putExtra(name, value)
                is Int -> asked.putExtra(name, value)
                else -> asked.putExtra(name, value.toString())
            }
        }
        runCatching { ears.startListening(asked) }.onFailure {
            Log.w("myGlass", "The phone was asked to listen in vain: ${it.javaClass.simpleName}")
            over = true
            heard.failed(SpeechRecognizer.ERROR_CLIENT)
        }
        return {
            over = true
            runCatching {
                ears.cancel()
                ears.destroy()
            }
        }
    }
}

/**
 * What the ears ask of the recognition for each sentence, as the extras of its Intent: free text, with the words so far, and one answer;
 * on the phone, where it can, with no network asked for; who asks, the [app]; and in which language: the one in which myGlass speaks,
 * of its [texts] and of the [locales] of its configuration ([listeningIn]), not the one of the recognition's own settings. Nothing
 * else: which languages it prefers, and only those, are for the question of its languages (ACTION_GET_LANGUAGE_DETAILS), not for this.
 */
internal fun asking(app: String, texts: String, locales: List<Locale>): Map<String, Any> = mapOf(
    RecognizerIntent.EXTRA_LANGUAGE_MODEL to RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
    RecognizerIntent.EXTRA_PARTIAL_RESULTS to true,
    RecognizerIntent.EXTRA_PREFER_OFFLINE to true,
    RecognizerIntent.EXTRA_MAX_RESULTS to 1,
    RecognizerIntent.EXTRA_CALLING_PACKAGE to app,
    RecognizerIntent.EXTRA_LANGUAGE to listeningIn(texts, locales),
)
