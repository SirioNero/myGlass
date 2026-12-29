package io.github.sirionero.myglass.search

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.ui.FieldSign
import io.github.sirionero.myglass.ui.LocalTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** How much larger than itself the sign of the microphone is drawn where the voice is loudest. */
private const val BREATH = 0.22f

/**
 * The voice of the search of one Home (Hearing.kt): whether its field has the sign of the microphone, what the ears do, and what they
 * hear, which [write] puts in the field as if it had been typed, where nothing is [typed] in it. Whether it is on and allowed [sources]
 * say; who listens, [ears].
 */
@Stable
internal class Voice(private val ears: Ears, private val sources: Sources, private val typed: () -> String, private val write: (String) -> Unit) {
    /** Who listens on this phone, as Android said last: when the Home came, or came back, or the voice was turned on ([Looks]). */
    var recognition by mutableStateOf<Recognition?>(null)
        private set

    var hearing by mutableStateOf<Hearing>(Hearing.Still())
        private set

    /** How loud what it hears is, from 0 to 1 ([loudness]): only the drawing of the sign reads it, and nothing is laid out again for it. */
    val loud = mutableFloatStateOf(0f)

    private var sentences = 0

    /** How many times Android was to be asked again who listens ([look]). */
    private var looks by mutableIntStateOf(0)

    /** Whether the field has the sign of the microphone ([hears]). */
    val ready: Boolean get() = hears(sources.choices.voice, sources.voiceAllowed, recognition)

    val listening: Boolean get() = hearing is Hearing.Listening

    /**
     * Whether the microphone is allowed, and who listens, are asked of Android again: either may have changed in Android's settings. The
     * microphone at once; who listens away from the main thread ([Looks]), and until it answers the sign is that of the last answer.
     */
    fun look() {
        sources.lookAtMicrophone()
        looks++
    }

    fun touched() {
        if (ready || listening) hearing = hearing.touched(++sentences)
    }

    /**
     * The search has opened, [alone] and asked for (by its button, or by a finger that let it go to open), or with all the apps, or under
     * a finger that brings it and may take it back; or it is [back] from a page of Android as it was left, with what is [written] in it:
     * only the search alone that somebody asks for listens at once, and only if asked to. Who listens is the last that Android said:
     * asking again here would be on the main thread as the search comes, and one that has gone away says so as it is asked to listen.
     */
    fun opened(written: String, alone: Boolean, back: Boolean) {
        sources.lookAtMicrophone()
        hearing = hearing.opened(alone && ready && sources.choices.listenAtOnce, written, ++sentences, back)
    }

    fun wrote() {
        hearing = hearing.wrote()
    }

    fun left() {
        hearing = hearing.left()
    }

    /**
     * What the phone says goes to the [sentence] that it is said of; and when it said something last, in the time of [SystemClock.uptimeMillis].
     * What there is to ask of Android after it, away from the main thread, is asked while the sentence is [listened] to.
     */
    private inner class Heard(private val sentence: Int, private val listened: CoroutineScope) : Listened {
        var said = SystemClock.uptimeMillis()
            private set

        /** Whether the ears still listen to this sentence: what the phone says of another counts for nothing. */
        val mine: Boolean get() = (hearing as? Hearing.Listening)?.sentence == sentence

        /** The sentence is over, and the ears are [now]: the page "Search" says of them what there is to say after it ([trouble]). */
        fun over(now: Hearing) {
            hearing = now
            sources.voiceTrouble = trouble(now)
        }

        override fun partly(words: List<String>?) {
            said = SystemClock.uptimeMillis()
            hearing = hearing.partly(sentence, words)
        }

        override fun ended(words: List<String>?) {
            if (!mine) return
            // A letter that came as the sentence ended is in the field already, and the voice is told so only after this.
            val heard = hearing.ended(sentence, words, typed())
            over(heard.now)
            heard.words?.let(write)
        }

        override fun failed(error: Int) {
            // Android may have taken the microphone back meanwhile, or what listens may have gone: then the sign goes, and the page says why.
            sources.lookAtMicrophone()
            val allowed = sources.voiceAllowed
            if (mine && error == INSUFFICIENT_PERMISSIONS && allowed) {
                // myGlass has the microphone: whether the app that listens has its own is asked of Android, and until then the sentence goes on.
                val app = recognition?.app
                listened.launch {
                    val theirs = withContext(Dispatchers.IO) { ears.mayRecord(app) }
                    if (mine) over(hearing.failed(sentence, error, allowed, theirs))
                    look()
                }
                return
            }
            if (mine) over(hearing.failed(sentence, error, allowed))
            look()
        }

        override fun level(loud: Float) {
            said = SystemClock.uptimeMillis()
            this@Voice.loud.floatValue = loud
        }
    }

    /**
     * Who listens, asked of Android away from the main thread where the voice is on: as it is turned on, and each time it is asked to
     * [look]. The binder of the package manager, and the names of the apps, which the first time are read from their resources, are not
     * for the frame in which the search or the Home moves.
     */
    @Composable
    fun Looks() {
        LaunchedEffect(this) {
            snapshotFlow { sources.choices.voice to looks }.collectLatest { (on, _) ->
                val now = if (on) withContext(Dispatchers.IO) { ears.recognition() } else null
                // Another that listens may see myGlass, and have the language: what the last sentence said of the one before is not of it.
                if (now != recognition) sources.voiceTrouble = null
                recognition = now
            }
        }
    }

    /**
     * While it listens to a sentence the phone is asked once to listen, and stops as soon as that is over, for whatever reason: also as
     * soon as the search is not [free] any more, or the phone has said nothing of it for so long ([QUIET]). Where it is not free from the
     * start, as the search that is back from a page of Android under the page "Search", the phone is not even asked, and the sentence is over.
     */
    @Composable
    fun Listens(free: () -> Boolean) {
        val sentence = (hearing as? Hearing.Listening)?.sentence ?: return
        val frees by rememberUpdatedState(free)
        LaunchedEffect(sentence) {
            if (frees()) {
                val heard = Heard(sentence, this)
                val stop = ears.listen(heard)
                try {
                    while (true) {
                        val taken = withTimeoutOrNull(heard.said + QUIET - SystemClock.uptimeMillis()) { snapshotFlow { frees() }.first { !it } }
                        if (taken != null) break
                        // It may have said something meanwhile: then it waits again, for as long as is left from then.
                        if (SystemClock.uptimeMillis() - heard.said >= QUIET) {
                            if (heard.mine) heard.over(hearing.quiet(sentence))
                            return@LaunchedEffect
                        }
                    }
                } finally {
                    stop()
                    loud.floatValue = 0f
                }
            }
            left()
        }
    }
}

/**
 * The voice of the search that [searching] is: it listens only while that is [there], open or on its way to be, with nothing over it,
 * and the Home in the window that has the keys; what it hears goes to [write], where nothing is [typed] in the field.
 */
@Composable
internal fun rememberVoice(searching: Searching, there: () -> Boolean, typed: () -> String, write: (String) -> Unit): Voice {
    val context = LocalContext.current
    val writes by rememberUpdatedState(write)
    val present by rememberUpdatedState(there)
    val written by rememberUpdatedState(typed)
    val voice = remember(context, searching) { Voice(Ears(context), searching.sources, { written() }) { writes(it) } }
    val window = LocalWindowInfo.current
    val free = { present() && !searching.covered && window.isWindowFocused }
    LaunchedEffect(voice) {
        // Whatever takes the search away, or comes over it, stops the voice, and what it said of the sentence before goes.
        snapshotFlow(free).collect { if (!it) voice.left() }
    }
    LifecycleResumeEffect(voice) {
        // The Home is in front again, as after a page of Android, where another may have been chosen to listen, or installed, or taken away.
        voice.look()
        onPauseOrDispose { voice.left() }
    }
    voice.Looks()
    voice.Listens(free)
    return voice
}

/**
 * The signs at the end of the empty field: the microphone, where the voice is on, and then [more]. While it listens the microphone has
 * the accent, and breathes with the voice: in its drawing only, which nothing else follows.
 */
@Composable
internal fun VoiceSigns(voice: Voice, more: @Composable () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    if (voice.ready || voice.listening) {
        val listening = voice.listening
        val accent = LocalTheme.current.accent
        val breath = remember { Animatable(0f) }
        LaunchedEffect(listening) {
            if (!listening) return@LaunchedEffect breath.snapTo(0f)
            snapshotFlow { voice.loud.floatValue }.collectLatest { breath.animateTo(it, tween(120)) }
        }
        FieldSign(stringResource(if (listening) R.string.voice_stop else R.string.voice_speak), voice::touched) { ink ->
            MarkIcon(
                Mark.Microphone,
                if (listening) accent else ink,
                Modifier.graphicsLayer {
                    val larger = 1f + BREATH * breath.value
                    scaleX = larger
                    scaleY = larger
                },
                size = 20.dp,
            )
        }
    }
    more()
}

/**
 * What the empty field says: that it listens, what it has heard so far, or why it heard nothing; or else what it [usually] says. Of what
 * asking again doesn't change, only a few words: the page "Search" says all of it, with Apri ([Sources.voiceTrouble]).
 */
@Composable
internal fun Voice.hint(usually: String): String = when (val now = hearing) {
    is Hearing.Listening -> now.heard.ifEmpty { stringResource(R.string.voice_listening) }
    is Hearing.Still -> when (now.said) {
        null -> usually
        Unheard.NotUnderstood -> stringResource(R.string.voice_unheard)
        Unheard.Busy -> stringResource(R.string.voice_busy)
        Unheard.Failed -> stringResource(R.string.voice_failed)
        Unheard.Unseen -> stringResource(R.string.voice_unseen)
        Unheard.Deaf -> stringResource(R.string.voice_deaf)
        Unheard.Foreign, Unheard.NoLanguage -> stringResource(R.string.voice_no_language)
    }
}

/**
 * The same, where large letters leave no room for it: of what it has heard, the last words; of why it heard nothing, a word or two that
 * fit whole between the lens and the signs of a phone 360 dp wide with the largest letters (HearingTest). Not understood, it says to
 * try again. Whoever has the screen read hears all of it.
 */
@Composable
internal fun Voice.brief(usually: String): String = when (val now = hearing) {
    is Hearing.Listening -> if (now.heard.isEmpty()) stringResource(R.string.voice_listening) else lastWords(now.heard)
    is Hearing.Still -> when (now.said) {
        null -> usually
        Unheard.NotUnderstood -> stringResource(R.string.voice_failed_brief)
        Unheard.Busy -> stringResource(R.string.voice_busy_brief)
        Unheard.Failed -> stringResource(R.string.voice_failed_brief)
        Unheard.Unseen -> stringResource(R.string.voice_unseen_brief)
        Unheard.Deaf -> stringResource(R.string.voice_deaf_brief)
        Unheard.Foreign, Unheard.NoLanguage -> stringResource(R.string.voice_no_language_brief)
    }
}
