package io.github.sirionero.myglass

import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import io.github.sirionero.myglass.home.FIELD_SIDE
import io.github.sirionero.myglass.search.Hearing
import io.github.sirionero.myglass.search.INSUFFICIENT_PERMISSIONS
import io.github.sirionero.myglass.search.LANGUAGE_NOT_SUPPORTED
import io.github.sirionero.myglass.search.LANGUAGE_UNAVAILABLE
import io.github.sirionero.myglass.search.NO_MATCH
import io.github.sirionero.myglass.search.Over
import io.github.sirionero.myglass.search.QUIET
import io.github.sirionero.myglass.search.RECOGNIZER_BUSY
import io.github.sirionero.myglass.search.Recognition
import io.github.sirionero.myglass.search.SPEECH_TIMEOUT
import io.github.sirionero.myglass.search.TOO_MANY_REQUESTS
import io.github.sirionero.myglass.search.Unheard
import io.github.sirionero.myglass.search.asking
import io.github.sirionero.myglass.search.ended
import io.github.sirionero.myglass.search.failed
import io.github.sirionero.myglass.search.hears
import io.github.sirionero.myglass.search.lastWords
import io.github.sirionero.myglass.search.left
import io.github.sirionero.myglass.search.listeningIn
import io.github.sirionero.myglass.search.loudness
import io.github.sirionero.myglass.search.notAllowed
import io.github.sirionero.myglass.search.opened
import io.github.sirionero.myglass.search.partly
import io.github.sirionero.myglass.search.quiet
import io.github.sirionero.myglass.search.recognition
import io.github.sirionero.myglass.search.spoken
import io.github.sirionero.myglass.search.touched
import io.github.sirionero.myglass.search.trouble
import io.github.sirionero.myglass.search.unheard
import io.github.sirionero.myglass.search.wrote
import io.github.sirionero.myglass.ui.FIELD_END
import io.github.sirionero.myglass.ui.FIELD_GAP
import io.github.sirionero.myglass.ui.FIELD_HINT
import io.github.sirionero.myglass.ui.FIELD_ROUND
import io.github.sirionero.myglass.ui.FIELD_SIGN
import io.github.sirionero.myglass.ui.besideWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Font
import java.awt.font.FontRenderContext
import java.awt.font.TextAttribute
import java.awt.font.TextLayout
import java.io.File
import java.util.Locale

/**
 * The ears of the search (Hearing.kt): when they listen, when they stop, what of what they hear is shown and what is written, and
 * what the field says when a sentence brings no words. The phone listens, with the recognition chosen in its settings; one file of
 * myGlass talks with it, Ears.kt, and none records anything itself.
 */
class HearingTest {
    private val still = Hearing.Still()

    @Test
    fun `a touch listens to one sentence, and a touch while it listens stops, with nothing of that sentence`() {
        val listening = still.touched(1)
        assertEquals(Hearing.Listening(1), listening)
        val heard = listening.partly(1, listOf("comprare latte"))
        assertEquals(Hearing.Listening(1, "comprare latte"), heard)
        val stopped = heard.touched(2)
        assertEquals(still, stopped)
        // What the phone still says of it afterwards counts for nothing, the words that it understood too.
        assertEquals(still, stopped.partly(1, listOf("comprare latte e")))
        assertEquals(still, stopped.ended(1, listOf("comprare latte e pane")).now)
        assertNull(stopped.ended(1, listOf("comprare latte e pane")).words)
        assertEquals(still, stopped.failed(1, NO_MATCH, mayRecord = true))
        // The next touch listens to another sentence, which what is said of the one before does not reach.
        val again = stopped.touched(3)
        assertEquals(Hearing.Listening(3), again)
        assertEquals(again, again.partly(1, listOf("vecchie parole")))
        assertNull(again.ended(1, listOf("vecchie parole")).words)
    }

    @Test
    fun `once the sentence is over its words are written, as if typed, and nothing else happens`() {
        val heard = still.touched(1).partly(1, listOf("comprare")).partly(1, listOf("comprare latte e"))
        // What is understood so far is shown, and only the best of it, never written.
        assertEquals(Hearing.Listening(1, "comprare latte e"), heard)
        assertEquals(Hearing.Listening(1, "comprare latte e"), heard.partly(1, listOf("", " ")))
        val over = heard.ended(1, listOf("comprare latte e pane", "comprare latte e cane"))
        assertEquals("comprare latte e pane", over.words)
        // It does not listen any more: one sentence at a time, and the next only with another touch.
        assertEquals(still, over.now)
        // Nothing is said of it twice.
        assertNull(over.now.ended(1, listOf("comprare latte e pane")).words)
    }

    @Test
    fun `what the phone writes is taken as a line of text`() {
        assertEquals("comprare latte e pane", spoken(listOf("  comprare\nlatte\te   pane ")))
        assertEquals("dov'è Zoe Prova", spoken(listOf("", "   ", "dov'è Zoe Prova")))
        assertNull(spoken(listOf("", " \n ")))
        assertNull(spoken(emptyList()))
        assertNull(spoken(null))
        // No longer than a line.
        assertEquals(160, spoken(listOf("parola ".repeat(100)))!!.length)
        // A sentence with no words is one that nothing was understood of.
        assertEquals(Hearing.Still(Unheard.NotUnderstood), still.touched(1).ended(1, listOf(" ")).now)
        assertEquals(Hearing.Still(Unheard.NotUnderstood), still.touched(1).ended(1, null).now)
    }

    @Test
    fun `the full stop that ends a sentence goes, as Whisper writes one, and the capital stays`() {
        assertEquals("Comprare il latte", still.touched(1).ended(1, listOf(" Comprare il latte. ")).words)
        assertEquals("Comprare il latte", still.touched(1).partly(1, listOf("Comprare il latte.")).let { (it as Hearing.Listening).heard })
        assertEquals("Dentista martedì alle 15", spoken(listOf("Dentista martedì alle 15.")))
        assertEquals("Sveglia alle 7", spoken(listOf("Sveglia alle 7 .")))
        assertEquals("Uno. Due", spoken(listOf("Uno. Due.")))
        // Not the dots, nor that of a word shortened or of an initial: as at the end of a title.
        assertEquals("E poi...", spoken(listOf("E poi...")))
        assertEquals("E poi…", spoken(listOf("E poi…")))
        assertEquals("Visita dal dott.", spoken(listOf("Visita dal dott.")))
        assertEquals("Visita dal Dott.", spoken(listOf("Visita dal Dott.")))
        assertEquals("Dov'è Zoe B.", spoken(listOf("Dov'è Zoe B.")))
        assertEquals("Fattura S.p.A.", spoken(listOf("Fattura S.p.A.")))
        // Only a full stop, and only at the end.
        assertEquals("Dov'è Zoe?", spoken(listOf("Dov'è Zoe?")))
        assertEquals("Accendi la luce!", spoken(listOf("Accendi la luce!")))
        // A dot alone is no words: the next one, or nothing understood. Nor are dots alone, which have neither a letter nor a digit.
        assertEquals("timer", spoken(listOf(".", "timer")))
        assertNull(spoken(listOf(" . ")))
        assertNull(spoken(listOf("...")))
        assertNull(spoken(listOf(" … ")))
        assertNull(spoken(listOf("?!")))
        assertEquals("7", spoken(listOf("7.")))
        assertEquals(Hearing.Still(Unheard.NotUnderstood), still.touched(1).ended(1, listOf("...")).now)
    }

    @Test
    fun `what Whisper writes of the silence is not said, alone or at the end of a sentence`() {
        // As it writes it of a silence, or of a noise: nothing understood, and nothing in the field.
        for (unsaid in listOf(
            "Sottotitoli creati dalla comunità Amara.org", " Sottotitoli creati dalla comunità Amara.org.", "Sottotitoli e revisione a cura di QTSS",
            "Sottotitoli e revisione a cura di QTSS.", "Sottotitoli a cura di QTSS", "Grazie per la visione.", "Grazie per la visione!", "Thanks for watching!",
            "Thank you for watching.", "Thank you so much for watching!", "Subtitles by the Amara.org community", "THANKS FOR WATCHING",
            "Grazie per la visione. Sottotitoli creati dalla comunità Amara.org",
        )) {
            assertNull(unsaid, spoken(listOf(unsaid)))
            val over = still.touched(1).ended(1, listOf(unsaid))
            assertEquals(unsaid, Over(Hearing.Still(Unheard.NotUnderstood)), over)
            assertEquals(unsaid, still.touched(1), still.touched(1).partly(1, listOf(unsaid)))
        }
        // At the end of what was said it goes, and so does the full stop before it.
        assertEquals("Accendi la luce della veranda", spoken(listOf("Accendi la luce della veranda. Sottotitoli creati dalla comunità Amara.org")))
        assertEquals("Comprare il latte", spoken(listOf("Comprare il latte. Grazie per la visione.")))
        assertEquals("Comprare il latte", spoken(listOf("Comprare il latte, grazie per la visione!")))
        assertEquals("Set a timer for five minutes", spoken(listOf("Set a timer for five minutes. Thanks for watching!")))
        assertEquals("Dov'è Ada?", spoken(listOf("Dov'è Ada? Sottotitoli e revisione a cura di QTSS")))
        assertEquals("Comprare il latte", still.touched(1).ended(1, listOf("Comprare il latte. Thank you for watching.")).words)
        // What could be said stays: a thanks;
        assertEquals("Grazie", spoken(listOf("Grazie.")))
        assertEquals("Thank you", spoken(listOf("Thank you.")))
        assertEquals("you", spoken(listOf("you")))
        // what has more after it, words, letters of its last word, or a sign that doesn't end a line;
        assertEquals("Grazie per la visione del dentista", spoken(listOf("Grazie per la visione del dentista.")))
        assertEquals("Thanks for watching the kids", spoken(listOf("Thanks for watching the kids.")))
        assertEquals("Sottotitoli a cura di QTSSX", spoken(listOf("Sottotitoli a cura di QTSSX")))
        assertEquals("Grazie per la visione?", spoken(listOf("Grazie per la visione?")))
        // and a word that only ends so, with a letter right before the line: «grazie» of «disgrazie» is no thanks.
        assertEquals("Le disgrazie per la visione", spoken(listOf("Le disgrazie per la visione.")))
        assertEquals("Ringrazie per la visione", spoken(listOf("Ringrazie per la visione.")))
        assertEquals("Comprare il latte, disgrazie per la visione", spoken(listOf("Comprare il latte, disgrazie per la visione.")))
    }

    @Test
    fun `the words that keep their dot are those that keep it at the end of a title`() {
        val shortened = Regex("""private val SHORTENED = setOf\(([^)]*)\)""")
        val of = { name: String -> shortened.find(File("src/main/java/io/github/sirionero/myglass/search/$name").readText())?.groupValues?.get(1) }
        assertTrue(of("Written.kt") != null)
        assertEquals(of("Written.kt"), of("Hearing.kt"))
    }

    @Test
    fun `whoever writes stops it, and what is written counts`() {
        val heard = still.touched(1).partly(1, listOf("comprare latte"))
        val written = heard.wrote()
        assertEquals(still, written)
        assertNull(written.ended(1, listOf("comprare latte e pane")).words)
        // And what it said of the sentence before goes with the first letter.
        assertEquals(still, Hearing.Still(Unheard.Busy).wrote())
    }

    @Test
    fun `a letter that comes as the sentence ends counts, and the words of the sentence go`() {
        val heard = still.touched(1).partly(1, listOf("comprare latte"))
        // The letter is in the field before the voice is told that something was written there.
        val over = heard.ended(1, listOf("comprare latte e pane"), written = "q")
        assertNull(over.words)
        assertEquals(still, over.now)
        // So a recent search touched in that moment, or a word that the web offers.
        assertNull(heard.ended(1, listOf("comprare latte e pane"), written = "dentista domani").words)
        // With nothing written its words are written, as ever.
        assertEquals("comprare latte e pane", heard.ended(1, listOf("comprare latte e pane"), written = "").words)
    }

    @Test
    fun `where the phone says no more of a sentence, it is over as one that brought no words`() {
        // As Whisper does of a sentence that it writes as nothing: no words, and no error.
        val listening = still.touched(1).partly(1, listOf("comprare"))
        val quiet = listening.quiet(1)
        assertEquals(Hearing.Still(Unheard.NotUnderstood), quiet)
        // Nothing of it is written, also if the phone says something of it after all.
        assertNull(quiet.ended(1, listOf("comprare latte")).words)
        assertEquals(quiet, quiet.partly(1, listOf("comprare latte")))
        // Of another sentence nothing; and not listening, it is as it was.
        assertEquals(listening, listening.quiet(2))
        assertEquals(still, still.quiet(1))
        assertEquals(Hearing.Still(Unheard.Busy), Hearing.Still(Unheard.Busy).quiet(1))
        // Whisper says nothing while it waits for the voice and records it, 30 s at most, and on the emulator wrote them in 30 more:
        // a sentence that is only slow is not cut.
        assertTrue(QUIET >= 2 * 30_000)
    }

    @Test
    fun `leaving the search stops it, and it does not listen by itself when the search is back`() {
        val heard = still.touched(1).partly(1, listOf("dentista"))
        assertEquals(still, heard.left())
        assertEquals(still, Hearing.Still(Unheard.Failed).left())
        assertNull(heard.left().ended(1, listOf("dentista martedì")).words)
    }

    @Test
    fun `it listens as soon as the search opens only where it is asked to, and with nothing written`() {
        // Voice.opened asks only for the search alone, with the voice on and allowed.
        assertEquals(Hearing.Listening(4), still.opened(atOnce = true, written = "", next = 4))
        assertEquals(still, still.opened(atOnce = false, written = "", next = 4))
        // A search that was kept comes back with its words: those are what it is for.
        assertEquals(still, still.opened(atOnce = true, written = "monte bianco", next = 4))
        // Back from a page of Android, as it was left there, under the page "Search" or not, nobody has opened it: it does not listen.
        assertEquals(still, still.opened(atOnce = true, written = "", next = 4, back = true))
        assertEquals(still, still.opened(atOnce = false, written = "", next = 4, back = true))
        // What it said the last time is gone.
        assertEquals(still, Hearing.Still(Unheard.NotUnderstood).opened(atOnce = false, written = "", next = 5))
    }

    @Test
    fun `in the silence it stops and says nothing, and of the rest it says what can be done`() {
        assertNull(unheard(SPEECH_TIMEOUT, mayRecord = true))
        assertEquals(Unheard.NotUnderstood, unheard(NO_MATCH, mayRecord = true))
        assertEquals(Unheard.Busy, unheard(RECOGNIZER_BUSY, mayRecord = true))
        assertEquals(Unheard.Busy, unheard(TOO_MANY_REQUESTS, mayRecord = true))
        // Without the microphone the sign goes, and the page says why: the field says nothing. With it, the recognition does not see myGlass.
        assertNull(unheard(INSUFFICIENT_PERMISSIONS, mayRecord = false))
        assertEquals(Unheard.Unseen, unheard(INSUFFICIENT_PERMISSIONS, mayRecord = true))
        // Or it has no microphone itself, as Whisper says where it was refused it, or given it only that time: that app is to be given it.
        assertEquals(Unheard.Deaf, unheard(INSUFFICIENT_PERMISSIONS, mayRecord = true, earsMayRecord = false))
        assertNull(unheard(INSUFFICIENT_PERMISSIONS, mayRecord = false, earsMayRecord = false))
        // A language that it does not know, where nothing is to be downloaded: another one may know it. One that it has not downloaded yet.
        for (may in listOf(true, false)) {
            assertEquals(Unheard.Foreign, unheard(LANGUAGE_NOT_SUPPORTED, may))
            assertEquals(Unheard.NoLanguage, unheard(LANGUAGE_UNAVAILABLE, may))
        }
        // The network that it wanted, the sound, the client, the server, what it can't say: it did not listen.
        for (error in listOf(1, 2, 3, 4, 5, 11, 14, 15, 99)) assertEquals("$error", Unheard.Failed, unheard(error, mayRecord = true))
        val listening = still.touched(1)
        assertEquals(still, listening.failed(1, SPEECH_TIMEOUT, mayRecord = true))
        assertEquals(Hearing.Still(Unheard.Busy), listening.failed(1, RECOGNIZER_BUSY, mayRecord = true))
        assertEquals(still, listening.failed(1, INSUFFICIENT_PERMISSIONS, mayRecord = false))
        assertEquals(Hearing.Still(Unheard.Unseen), listening.failed(1, INSUFFICIENT_PERMISSIONS, mayRecord = true))
        assertEquals(Hearing.Still(Unheard.Deaf), listening.failed(1, INSUFFICIENT_PERMISSIONS, mayRecord = true, earsMayRecord = false))
        assertEquals(Hearing.Still(Unheard.Foreign), listening.failed(1, LANGUAGE_NOT_SUPPORTED, mayRecord = true))
        assertEquals(Hearing.Still(Unheard.NoLanguage), listening.failed(1, LANGUAGE_UNAVAILABLE, mayRecord = true))
        // Of a sentence that is not this one nothing.
        assertEquals(listening, listening.failed(2, RECOGNIZER_BUSY, mayRecord = true))
    }

    @Test
    fun `what asking again does not change the page says too, with Apri, until the next sentence is over`() {
        val listening = still.touched(1)
        // A recognition that does not see myGlass, or has no microphone, or lacks the language: the field has a few words, and the page all of it.
        assertEquals(Unheard.Unseen, trouble(listening.failed(1, INSUFFICIENT_PERMISSIONS, mayRecord = true)))
        assertEquals(Unheard.Deaf, trouble(listening.failed(1, INSUFFICIENT_PERMISSIONS, mayRecord = true, earsMayRecord = false)))
        assertEquals(Unheard.Foreign, trouble(listening.failed(1, LANGUAGE_NOT_SUPPORTED, mayRecord = true)))
        assertEquals(Unheard.NoLanguage, trouble(listening.failed(1, LANGUAGE_UNAVAILABLE, mayRecord = true)))
        assertEquals(listOf(Unheard.Unseen, Unheard.Deaf, Unheard.Foreign, Unheard.NoLanguage), Unheard.entries.filter { it.lasting })
        // Whatever the next sentence says, what the page said of the one before goes: words, nothing understood, busy, the silence.
        assertNull(trouble(listening.ended(1, listOf("Comprare il latte.")).now))
        assertNull(trouble(listening.ended(1, null).now))
        assertNull(trouble(listening.ended(1, listOf("Grazie per la visione.")).now))
        assertNull(trouble(listening.failed(1, RECOGNIZER_BUSY, mayRecord = true)))
        assertNull(trouble(listening.failed(1, NO_MATCH, mayRecord = true)))
        assertNull(trouble(listening.failed(1, SPEECH_TIMEOUT, mayRecord = true)))
        assertNull(trouble(listening.failed(1, 2, mayRecord = true)))
        assertNull(trouble(listening.quiet(1)))
        // Without the microphone the page says that, as of a place, and not this.
        assertNull(trouble(listening.failed(1, INSUFFICIENT_PERMISSIONS, mayRecord = false)))
        assertNull(trouble(listening.failed(1, INSUFFICIENT_PERMISSIONS, mayRecord = false, earsMayRecord = false)))
        assertNull(trouble(listening))
    }

    @Test
    fun `the numbers are those of Android`() {
        assertEquals(SpeechRecognizer.ERROR_SPEECH_TIMEOUT, SPEECH_TIMEOUT)
        assertEquals(SpeechRecognizer.ERROR_NO_MATCH, NO_MATCH)
        assertEquals(SpeechRecognizer.ERROR_RECOGNIZER_BUSY, RECOGNIZER_BUSY)
        assertEquals(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS, INSUFFICIENT_PERMISSIONS)
        assertEquals(SpeechRecognizer.ERROR_TOO_MANY_REQUESTS, TOO_MANY_REQUESTS)
        assertEquals(SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, LANGUAGE_NOT_SUPPORTED)
        assertEquals(SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE, LANGUAGE_UNAVAILABLE)
    }

    @Test
    fun `the recognition is asked to listen in the language in which myGlass speaks, with the country of the phone`() {
        fun asked(texts: String, vararg locales: String) = listeningIn(texts, locales.map(Locale::forLanguageTag))
        // A phone in Italian, or Italian chosen for myGlass alone in Android's settings, which comes before the phone's languages.
        assertEquals("it-IT", asked("it", "it-IT"))
        assertEquals("it-IT", asked("it", "it-IT", "en-US"))
        // Of the languages of the phone the first in that of the texts, as Android chose them: here after Spanish, which myGlass has not.
        assertEquals("it-CH", asked("it", "es-ES", "it-CH"))
        assertEquals("it-CH", asked("it", "it-CH", "it-IT"))
        // Of what Android 14 keeps beside the language, the units and the first day of the week (Regional preferences), only the country.
        assertEquals("it-IT", asked("it", "it-IT-u-fw-mon-mu-celsius"))
        // Chosen with no country, with none.
        assertEquals("it", asked("it", "it"))
        // In English, as the phone has it, British or American.
        assertEquals("en-GB", asked("en", "en-GB"))
        assertEquals("en-US", asked("en", "en-US", "it-IT"))
        assertEquals("en-US", asked("en", "es-ES", "en-US"))
        // A language that myGlass has not: there it speaks English, and so its ears listen, whatever the phone's.
        assertEquals("en", asked("en", "es-ES"))
        assertEquals("en", asked("en", "de-DE", "fr-FR"))
        assertEquals("en", asked("en"))
    }

    @Test
    fun `of each sentence the recognition is asked free text, the words so far, one answer, on the phone, the language, and nothing more`() {
        val app = "io.github.sirionero.myglass"
        val asked = mapOf(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL to RecognizerIntent.LANGUAGE_MODEL_FREE_FORM, RecognizerIntent.EXTRA_PARTIAL_RESULTS to true,
            RecognizerIntent.EXTRA_PREFER_OFFLINE to true, RecognizerIntent.EXTRA_MAX_RESULTS to 1, RecognizerIntent.EXTRA_CALLING_PACKAGE to app,
        )
        assertEquals(asked + (RecognizerIntent.EXTRA_LANGUAGE to "it-IT"), asking(app, "it", listOf(Locale.ITALY, Locale.US)))
        assertEquals(asked + (RecognizerIntent.EXTRA_LANGUAGE to "en-GB"), asking(app, "en", listOf(Locale.UK)))
        assertEquals(asked + (RecognizerIntent.EXTRA_LANGUAGE to "en"), asking(app, "en", listOf(Locale.forLanguageTag("es-ES"))))
        // All of it is what the Intent carries: Ears.kt puts nothing else in it, and the language is that of the texts it shows.
        val ears = File("src/main/java/io/github/sirionero/myglass/search/Ears.kt").readText()
        assertTrue("asking(context.packageName, context.getString(R.string.events_language), " in ears)
        assertFalse("putExtra(RecognizerIntent." in ears)
    }

    @Test
    fun `the sign breathes with the voice, and where it has little room the field shows the last words`() {
        assertEquals(0f, loudness(-2f), 0f)
        assertEquals(0f, loudness(-40f), 0f)
        assertEquals(1f, loudness(10f), 0f)
        assertEquals(1f, loudness(30f), 0f)
        assertEquals(0.5f, loudness(4f), 0.0001f)
        assertEquals(0f, loudness(Float.NaN), 0f)
        assertEquals("comprare latte", lastWords("comprare latte"))
        assertEquals("comprare latte e", lastWords("comprare latte e"))
        assertEquals("…latte e pane", lastWords("comprare latte e pane"))
    }

    /** The letters of the field, kerned as Compose draws them: so wide is a text for each dp of how large (HeldWordsTest). */
    private val font = Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/text_regular.otf"))
        .deriveFont(mapOf(TextAttribute.SIZE to 1000f, TextAttribute.KERNING to TextAttribute.KERNING_ON, TextAttribute.LIGATURES to TextAttribute.LIGATURES_ON))

    private fun texts(folder: String) = Regex("""<string name="(\w+)">(.*?)</string>""").findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2].replace("\\u00A0", "\u00A0") }

    @Test
    fun `where large letters leave no room in the field, what it says of the voice fits whole on a phone 360 dp wide`() {
        // The letters of the field (Body, 16 sp) are 28 dp with the largest letters of the phone. The hint has what is left between the lens,
        // which grows with them, and the signs of the microphone and of the page, a finger each; on the screen a line may be up to 2% wider
        // than measured here. Cut with «…», «Manca la lingua», «Non risponde» and «Non ho capito» said nothing at 360 dp, nor «I didn’t
        // understand» at 411. Whoever has the screen read hears all of it.
        val room = 360f - 2 * FIELD_SIDE.value - FIELD_END.value - 2 * FIELD_ROUND.value - FIELD_SIGN.value * besideWords(2f) - FIELD_GAP.value - 2 * 48f - FIELD_HINT.value
        val wide = { text: String -> TextLayout(text, font, FontRenderContext(null, true, true)).advance / 1000f * 28f }
        // What the field says in brief: the strings of Voice.brief.
        val brief = File("src/main/java/io/github/sirionero/myglass/search/Voice.kt").readText().substringAfter("internal fun Voice.brief(").substringBefore("\n}\n")
        val names = Regex("""R\.string\.(\w+)""").findAll(brief).map { it.groupValues[1] }.toSet()
        assertTrue("$names", names.containsAll(listOf("voice_listening", "voice_busy_brief", "voice_failed_brief", "voice_unseen_brief", "voice_deaf_brief", "voice_no_language_brief")))
        for (folder in listOf("values", "values-it")) {
            val texts = texts(folder)
            for (name in names) {
                val said = texts.getValue(name)
                assertTrue("$folder: $name «$said» is ${wide(said)} dp, the room ${room / 1.02f}", wide(said) * 1.02f <= room)
            }
        }
    }

    @Test
    fun `who listens is the one chosen in Android's settings, with the name of its app, and none is no voice`() {
        val whisper = "org.woheller69.whisper/com.whispertflite.WhisperRecognitionService"
        val friend = "io.github.sirionero.myglass.friend/io.github.sirionero.myglass.friend.Hears"
        val offered = mapOf(whisper to "Whisper", friend to "Friend")
        assertNull(recognition(whisper, emptyMap()))
        assertNull(recognition(null, emptyMap()))
        // With its app, where its languages are.
        assertEquals(Recognition("Whisper", "org.woheller69.whisper"), recognition(whisper, offered))
        // Another one chosen: the name is that of now.
        assertEquals(Recognition("Friend", "io.github.sirionero.myglass.friend"), recognition(friend, offered))
        // Not said, or one that is gone, of which Android is choosing another: there is one, without a name, nor an app.
        assertEquals(Recognition(null), recognition(null, offered))
        assertEquals(Recognition(null), recognition("org.gone/org.gone.Ears", offered))
        // Unless it is the only one: Android has nothing else to choose.
        assertEquals(Recognition("Whisper", "org.woheller69.whisper"), recognition(null, mapOf(whisper to "Whisper")))
        assertEquals(Recognition("Whisper", "org.woheller69.whisper"), recognition("org.gone/org.gone.Ears", mapOf(whisper to "Whisper")))
    }

    @Test
    fun `the sign is there with the voice on, the microphone allowed and something that listens, and else the page says why`() {
        val some = Recognition("Whisper")
        assertTrue(hears(on = true, allowed = true, recognition = some))
        assertTrue(hears(on = true, allowed = true, recognition = Recognition(null)))
        assertFalse(hears(on = false, allowed = true, recognition = some))
        assertFalse(hears(on = true, allowed = true, recognition = null))
        // Refused, or taken back later in Android's settings, or not given on the phone that a copy went to.
        assertFalse(hears(on = true, allowed = false, recognition = some))
        assertTrue(notAllowed(on = true, allowed = false, asking = false))
        // While Android asks, that is not known yet; off, nothing is refused.
        assertFalse(notAllowed(on = true, allowed = false, asking = true))
        assertFalse(notAllowed(on = false, allowed = false, asking = false))
        assertFalse(notAllowed(on = true, allowed = true, asking = false))
    }

    /** What talks with the ears of the phone, or records sound: in the classes of Android. */
    private val ears = Regex("""\bandroid\.speech\b|\bSpeechRecognizer\b|\bRecognitionListener\b|\bRecognizerIntent\b|\bRecognitionService\b|\bAudioRecord\b|\bMediaRecorder\b|\bAudioSource\b""")

    @Test
    fun `only one file talks with the ears of the phone, and nothing records sound`() {
        val code = File("src/main/java").walk().filter { it.extension == "kt" || it.extension == "java" }.toList()
        val found = code.filter { file ->
            file.useLines { lines -> lines.any { line -> line.trimStart().let { !it.startsWith("*") && !it.startsWith("/*") && !it.startsWith("//") } && ears.containsMatchIn(line) } }
        }
        assertEquals(listOf("Ears.kt"), found.map { it.name })
        val text = found.single().readText()
        assertTrue(found.single().path.replace('\\', '/').endsWith("io/github/sirionero/myglass/search/Ears.kt"))
        for (never in listOf("AudioRecord", "MediaRecorder", "EXTRA_AUDIO_SOURCE")) assertFalse(never, never in text)
        // The sound that the phone could give is let go as it comes.
        assertTrue("override fun onBufferReceived(buffer: ByteArray?) {}" in text)
        // The sound that it hears is never asked for; and in the log there are only numbers and names of errors, never the words.
        for (line in text.lines().filter { "Log." in it }) {
            assertTrue(line, "\$error" in line || "javaClass.simpleName" in line)
            for (no in listOf("results", "words", "partial", "heard")) assertFalse(line, no in line.substringAfter("Log."))
        }
    }

    @Test
    fun `the microphone is asked of Android once, and whoever listens is only seen`() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertEquals(1, Regex("""android\.permission\.RECORD_AUDIO\b""").findAll(manifest).count())
        assertTrue("""<action android:name="android.speech.RecognitionService" />""" in manifest)
        for (no in listOf("CAPTURE_AUDIO_OUTPUT", "MODIFY_AUDIO_SETTINGS", "FOREGROUND_SERVICE_MICROPHONE", "BIND_VOICE_INTERACTION")) assertFalse(no, no in manifest)
    }
}
