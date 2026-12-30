package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.FindRow
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.StateWords
import io.github.sirionero.myglass.search.Switched
import io.github.sirionero.myglass.search.numbersHeld
import io.github.sirionero.myglass.search.quoted
import io.github.sirionero.myglass.search.stateOf
import io.github.sirionero.myglass.ui.besideWords
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Font
import java.awt.font.FontRenderContext
import java.awt.font.TextAttribute
import java.awt.font.TextLayout
import java.io.File

/**
 * Words held together on the page of the search (U+00A0): Android goes on to the next line before all of them or after, and a run
 * of them wider than the line it breaks inside a word, where the line ends. Measured with the letters of myGlass, as large as the
 * largest letters of the phone make them.
 */
class HeldWordsTest {
    /** The letters of what a row says, kerned as Compose draws them: so wide is a text for each dp of how large. */
    private val font = Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/text_regular.otf"))
        .deriveFont(mapOf(TextAttribute.SIZE to 1000f, TextAttribute.KERNING to TextAttribute.KERNING_ON, TextAttribute.LIGATURES to TextAttribute.LIGATURES_ON))
    private val drawn = FontRenderContext(null, true, true)

    /** The letters of a chip's word (Named, in Kit.kt), which are medium. */
    private val medium = Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/text_medium.otf"))
        .deriveFont(mapOf(TextAttribute.SIZE to 1000f, TextAttribute.KERNING to TextAttribute.KERNING_ON, TextAttribute.LIGATURES to TextAttribute.LIGATURES_ON))

    /**
     * How large the letters of a row's detail (13.5 sp) are with the largest letters of the phone: Android doesn't double what is
     * already large, and makes them 25.5 dp. On the pictures of the emulator a line is a little narrower than measured so.
     */
    private val largest = 25.5f

    /** And those of the title of a row (16 sp): 28 dp. */
    private val largestTitle = 28f

    private fun wide(text: String, size: Float = largest): Float = TextLayout(text, font, drawn).advance / 1000f * size

    private fun texts(folder: String) = Regex("""<string name="(\w+)">(.*?)</string>""").findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2].replace("\\u00A0", "\u00A0") }

    /** What goes on to the next line all together: what is between two spaces that are not held. */
    private fun runs(text: String) = text.split(' ')

    @Test
    fun `in what the page says of privacy, words held together fit on a line of the narrowest phone`() {
        // As narrow as Android lets a phone be, 320 dp, less the 24 the page leaves at each side. All held, «“Show results from the
        // web”» was 344 dp: on a phone 360 dp wide it went on as «“Show re / sults from the web”».
        val line = 320f - 2 * 24f
        for ((folder, halves) in listOf(
            "values" to listOf("“Show\u00A0results", "from\u00A0the\u00A0web”"),
            "values-it" to listOf("“Mostra\u00A0risultati", "dal\u00A0web”"),
        )) {
            val runs = runs(texts(folder).getValue("search_private"))
            for (run in runs) assertTrue("$folder: «$run» is ${wide(run)} dp, the line $line", wide(run) <= line)
            // The label of the web goes on between its halves, and nowhere else.
            assertTrue("$folder: $runs", halves.joinToString(" ") in runs.joinToString(" "))
        }
    }

    @Test
    fun `the row that asks the web never leaves «web» alone, and its words held together fit in it on the narrowest phone`() {
        // At 200% «Mostra risultati dal / web» and «Show results from the / web». The words of a row begin after its mark: 320 dp, less
        // the field's 12 at each side, the pane's 6, the row's 16, the mark and the 12 after it.
        val column = 320f - 2 * 12f - 2 * 6f - 2 * 16f - 40f - 12f
        for ((folder, end) in listOf("values" to "from\u00A0the\u00A0web", "values-it" to "dal\u00A0web")) {
            val runs = runs(texts(folder).getValue("find_web_ask"))
            assertTrue("$folder: $runs", runs.last() == end)
            for (run in runs) assertTrue("$folder: «$run» is ${wide(run, largestTitle)} dp, the column $column", wide(run, largestTitle) <= column)
        }
    }

    @Test
    fun `what a row says back of what was written holds a number to a word, and what it holds fits in it on the narrowest phone`() {
        // Held to the numbers after it too, «“055 123 4567”» was one piece of 206 dp at 200%, and Android broke it inside a number; and a
        // number of more than four digits held to its word, «3331234567 domani”» was 284. Counted from the last point, «“333.123.4567
        // domani”» was 308, and the end of a word, «“COVID-19 sintomi”», 257, «“dell'11 settembre”» 242; of five digits «“10000
        // chilometri”» would be 245, and held to a long word «“2026 compleanno”» was 265 and «“1/1/26 capodanno”» 258. A number with
        // the sign of its unit, «“1.500.000 €”», is 182, and with a sign of money before it «“€ 1.500.000» 170. The column of a row as
        // above; under «Scritta in Note» what was written, all of it, with its letters smaller.
        val column = 320f - 2 * 12f - 2 * 6f - 2 * 16f - 40f - 12f
        val typed = listOf(
            "timer 10 minuti", "sveglia alle 7 e 30 domani", "055 123 4567", "chiama 055 123 4567 domani", "IT60 X054 2811 1010 0000 0123 456",
            "chiama 3331234567 domani", "3331234567 idraulico", "333.123.4567 domani", "1.500.000 abitanti", "covid19 sintomi", "COVID-19 sintomi",
            "10000 chilometri", "dell'11 settembre", "dall’11 novembre", "nell'800 musicisti", "festa dell'8 marzo", "affitto 750 € al mese",
            "casa 1.500.000 € milano", "2026 compleanno", "1/1/26 capodanno", "spesa € 120 settimana", "casa € 1.500.000",
        )
        for (said in typed) {
            for (run in runs("“${said.quoted()}”")) assertTrue("«$run» of «$said» is ${wide(run, largestTitle)} dp, the column $column", wide(run, largestTitle) <= column)
            for (run in runs(said.numbersHeld())) assertTrue("«$run» of «$said» is ${wide(run)} dp, the column $column", wide(run) <= column)
        }
    }

    @Test
    fun `a number is not held to a long word, and what a row says back of them fits in it on a phone 360 dp wide`() {
        // Held, «17 aggiornamento”» was 247 dp at 200%, wider than the column of a row of a phone 360 dp wide, and Android broke it
        // inside the word: «Cerca “android / 17 aggiornam / ento” sul web». Alone «aggiornamento”» is 212, more than the column of the
        // narrowest phone: so these are measured on a phone 360 dp wide, the column as above.
        val column = 360f - 2 * 12f - 2 * 6f - 2 * 16f - 40f - 12f
        for (said in listOf("android 17 aggiornamento", "windows 11 aggiornamento", "treno 18:40 prenotazione")) {
            for (run in runs("“${said.quoted()}”")) assertTrue("«$run» of «$said» is ${wide(run, largestTitle)} dp, the column $column", wide(run, largestTitle) <= column)
            for (run in runs(said.numbersHeld())) assertTrue("«$run» of «$said» is ${wide(run)} dp, the column $column", wide(run) <= column)
        }
    }

    @Test
    fun `under the switch of the music the album goes with the artist, and the sentence after it does not begin with it`() {
        // On even lines «Le canzoni del telefono: titolo, artista, / album. Lo permetti nella pagina di Android.», at 100% from 393 dp
        // up, and at 200% “title, artist, / album. Allow it on…”: the album went with what Android asks for. Held, it fits in the
        // column beside a switch of the narrowest phone (320 dp, less the margins and the switch), with the largest letters.
        val column = 320f - 2 * 24f - 64f
        for ((folder, held) in listOf("values" to "artist,\u00A0album", "values-it" to "artista,\u00A0album")) {
            val detail = texts(folder).getValue("search_music_detail")
            assertTrue("$folder: $detail", detail.endsWith(" $held"))
            assertTrue("$folder: «$held.» is ${wide("$held.")} dp, the column $column", wide("$held.") <= column)
        }
    }

    @Test
    fun `under Voce, words held together fit in the column beside Apri on a phone 360 dp wide`() {
        // What the page says under Voce after a no of Android, or of a sentence that asking again doesn't change (Stuck), has the page's
        // 24 dp at each side, 12 to its Apri, and Apri: its word in a chip's letters, 14 dp at each side. In English it is «Open», and the
        // column 206 dp: all held, «under “Voice input”.» was 239, and with the largest letters it went on inside a word.
        val page = File("src/main/java/io/github/sirionero/myglass/ui/HowYouSearch.kt").readText()
        val beside = Regex("""R\.string\.(\w+)""").findAll(page.substring(page.indexOf("Stuck("), page.lastIndexOf("Stuck("))).map { it.groupValues[1] }.toSet()
        assertTrue("$beside", beside.containsAll(listOf("search_voice_stuck", "search_voice_unseen", "search_voice_deaf", "search_voice_foreign", "search_voice_no_language")))
        for (folder in listOf("values", "values-it")) {
            val texts = texts(folder)
            val button = TextLayout(texts.getValue("open"), medium, drawn).advance / 1000f * largest + 2 * 14f
            val column = 360f - 2 * 24f - 12f - button
            for (name in beside) {
                for (run in runs(texts.getValue(name))) assertTrue("$folder: «$run» of $name is ${wide(run)} dp, the column $column", wide(run) <= column)
            }
        }
    }

    @Test
    fun `what the card of a clock that only opens says ends with its words held together, which fit beside its icon`() {
        // «Si apre Friend: lì lo / avvii tu» and «Opens Friend: start it / there» left the last word alone at 200%: the words of what
        // is to be done there go on to the next line all together. The column of the card is the screen less 112 dp: its sides, the
        // icon and the gap after it; 208 dp on the narrowest phone.
        val column = 320f - 112f
        for ((folder, ends) in listOf(
            "values" to listOf("start\u00A0it\u00A0there", "set\u00A0it\u00A0there"),
            "values-it" to listOf("lì\u00A0lo\u00A0avvii\u00A0tu", "lì\u00A0la\u00A0metti\u00A0tu"),
        )) {
            val texts = texts(folder)
            for ((name, end) in listOf("find_clock_opens_timer", "find_clock_opens_alarm").zip(ends)) {
                val run = runs(texts.getValue(name)).last()
                assertTrue("$folder: $name ends with «$run»", run == end)
                assertTrue("$folder: «$run» is ${wide(run)} dp, the column $column", wide(run) <= column)
            }
        }
    }

    @Test
    fun `in what a closed group says, words held together fit beside its arrow on a phone 360 dp wide`() {
        // The words have the page's 24 dp at the start, and at the end 10 to the arrow, which grows with the letters. On a narrower
        // phone «not timers and alarms», one thing, is wider than that. Of the music apps, which have their own names, only what
        // myGlass calls the songs and the files.
        val row = 360f - 2 * 24f - 10f - 22f * besideWords(2f)
        fun short(group: Group) = "search_short_" + group.name.replace(Regex("(?<=.)([A-Z])"), "_$1").lowercase()
        for (folder in listOf("values", "values-it")) {
            val texts = texts(folder)
            val words = listOf("all_on", "all_off", "some", "and", "nor").map { texts.getValue("search_finds_$it") }
            val said = StateWords(words[0], words[1], words[2], words[3], words[4])
            for (find in FindRow.entries.filter { it.groups.isNotEmpty() && it.groups.all { group -> short(group) in texts } }) {
                val names = find.groups.map { texts.getValue(short(it)) }
                for (on in 0 until (1 shl names.size)) {
                    val state = stateOf(names.mapIndexed { i, name -> Switched(name, on and (1 shl i) != 0) }, said)!!
                    for (run in runs(state)) assertTrue("$folder, $find: «$run» of «$state» is ${wide(run)} dp, the row $row", wide(run) <= row)
                }
            }
        }
    }
}
