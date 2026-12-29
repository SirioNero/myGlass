package io.github.sirionero.myglass.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.sirionero.myglass.R
import io.github.sirionero.myglass.search.Ears
import io.github.sirionero.myglass.search.Sources
import io.github.sirionero.myglass.search.Unheard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * How one searches, at the top of the page "Search" (design-search-page.md, §1): with the voice too, which listens with the recognition
 * chosen on the phone (Hearing.kt). It is off at first, and Android asks for the microphone only when it is turned on; after a no it
 * says so, as a place does, and what can be done; and so after a sentence that the recognition refused for a reason that asking again
 * doesn't change ([Sources.voiceTrouble]). Where the phone has nothing that listens there is no switch: it says what is missing. Who
 * listens is asked of Android each time the page is in front, and so the name under the switch is that of now.
 */
@Composable
internal fun HowYouSearch(sources: Sources) {
    val context = LocalContext.current
    val ears = remember(context) { Ears(context) }
    // As the page comes, for it to be laid out as it is; then each time it is in front again, away from the main thread.
    var recognition by remember(ears) { mutableStateOf(ears.recognition()) }
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(ears) {
        val asking = scope.launch { recognition = withContext(Dispatchers.IO) { ears.recognition() } }
        onPauseOrDispose { asking.cancel() }
    }
    val theme = LocalTheme.current
    val name = recognition?.name
    Section(stringResource(R.string.search_how))
    Block {
        Rows {
            if (recognition == null) {
                Line(stringResource(R.string.search_voice), stringResource(R.string.search_voice_none))
            } else {
                val finds = if (name != null) stringResource(R.string.search_voice_detail, name) else stringResource(R.string.search_voice_detail_any)
                val on = sources.choices.voice && sources.voiceAllowed
                val said = when {
                    sources.voiceRefused -> stringResource(R.string.search_refused)
                    !sources.voiceAllowed -> "$finds. ${stringResource(R.string.find_allow_window)}."
                    else -> finds
                }
                Column {
                    SwitchLine(stringResource(R.string.search_voice), said, on) { sources.turnVoice(it) }
                    if (sources.voiceRefused) Stuck(stringResource(R.string.search_voice_stuck)) { sources.details() }
                    // What the last sentence said, where asking again doesn't change it: the field has a few words of it, and here is all.
                    val mend = when (sources.voiceTrouble.takeIf { on }) {
                        Unheard.Unseen -> R.string.search_voice_unseen
                        Unheard.Deaf -> R.string.search_voice_deaf
                        Unheard.Foreign -> R.string.search_voice_foreign
                        Unheard.NoLanguage -> R.string.search_voice_no_language
                        else -> null
                    }
                    if (mend != null) Stuck(stringResource(mend)) { sources.mendVoice(recognition?.app) }
                }
                if (on) {
                    Hairline()
                    SwitchLine(stringResource(R.string.search_listen_at_once), stringResource(R.string.search_listen_at_once_detail), sources.choices.listenAtOnce) {
                        sources.listenAtOnce(it)
                    }
                }
            }
        }
        // Where the sound goes, under the switches: on even lines, as every sentence of the page (Detail).
        if (recognition != null) {
            Say(if (name != null) stringResource(R.string.search_voice_sound, name) else stringResource(R.string.search_voice_sound_any), Detail, theme.soft)
        }
    }
}
