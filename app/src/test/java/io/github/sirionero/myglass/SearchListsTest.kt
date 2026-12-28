package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Answers
import io.github.sirionero.myglass.search.AppKind
import io.github.sirionero.myglass.search.Choices
import io.github.sirionero.myglass.search.Filed
import io.github.sirionero.myglass.search.Folder
import io.github.sirionero.myglass.search.Go
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.INSIDE
import io.github.sirionero.myglass.search.Person
import io.github.sirionero.myglass.search.Piece
import io.github.sirionero.myglass.search.Section
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.among
import io.github.sirionero.myglass.search.downloads
import io.github.sirionero.myglass.search.few
import io.github.sirionero.myglass.search.find
import io.github.sirionero.myglass.search.firstOf
import io.github.sirionero.myglass.search.gather
import io.github.sirionero.myglass.search.installed
import io.github.sirionero.myglass.search.meanings
import io.github.sirionero.myglass.search.named
import io.github.sirionero.myglass.search.numberIn
import io.github.sirionero.myglass.search.offers
import io.github.sirionero.myglass.search.patience
import io.github.sirionero.myglass.search.people
import io.github.sirionero.myglass.search.pieces
import io.github.sirionero.myglass.search.readListed
import io.github.sirionero.myglass.search.then
import io.github.sirionero.myglass.search.underTitledWeb
import io.github.sirionero.myglass.search.wordsOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SearchListsTest {
    private val bills = Folder("external_primary", "Documents/Bollette/")
    private val camera = Folder("external_primary", "DCIM/Camera/")
    private val download = Folder("external_primary", "Download/")

    /** The newest first, as Android is asked for them. */
    private val files = listOf(
        file(1, "IMG_20261223_101500.jpg", camera),
        file(2, "Luce dicembre 2025.pdf", bills),
        file(3, "2025-11.pdf", bills),
        file(4, "ricevuta-bollettino.pdf", download),
        file(5, "Bolletta gas 2025.pdf", download),
        file(6, "2024-01.pdf", bills),
        file(7, "Perché.txt", download),
        file(8, "Lista di Natale.txt", download),
    )

    private fun file(id: Long, name: String, folder: Folder) = Filed(id, name, folder, "application/pdf", 1000 - id)
    private fun files(typed: String, most: Int = 10) = files.find(Wanted(typed), most).map { it.id }

    @Test
    fun `files are found by their name, the newest first`() {
        assertEquals(listOf(1L), files("img"))
        assertEquals(listOf(7L), files("perche"))
        assertEquals(listOf(2L, 3L, 5L), files("2025").take(3))
        assertEquals(listOf(2L), files("2025", most = 1))
        assertTrue(files("i").isEmpty())
        assertTrue(files("zzz").isEmpty())
    }

    @Test
    fun `the words of a file may be in its folder`() {
        // First those with both in the name, then those that need the folder for one.
        assertEquals(listOf(2L, 3L), files("bollette 2025"))
        assertEquals(listOf(5L), files("bolletta 2025"))
        // All the files of a folder, after those with that name.
        assertEquals(listOf(1L), files("camera"))
        assertEquals(listOf(4L, 5L, 2L, 3L, 6L), files("bollett"))
    }

    @Test
    fun `the little words between the others are not in the way`() {
        assertEquals(listOf(5L), files("bolletta del gas"))
        assertEquals(listOf(8L), files("lista di natale"))
        assertEquals(listOf(8L), files("lista per natale"))
        assertTrue(files("bolletta del telefono").isEmpty())
    }

    @Test
    fun `a search that is not needed any more stops`() {
        var asked = 0
        val stopped = runCatching { files.find(Wanted("2025"), 10) { asked++; error("stop") } }
        assertTrue(stopped.isFailure)
        assertEquals(1, asked)
    }

    private val people = listOf(
        person(1, "Anna Bianchi", numbers = listOf("+39 333 1234567", "02 7654321")),
        person(2, "Nicolò Rossi", nick = "Nico", numbers = listOf("06 5551234")),
        person(3, "Marta Verdi", work = "Officina Rossi"),
    ).named()

    private fun person(id: Long, name: String, nick: String? = null, work: String? = null, numbers: List<String> = emptyList()) =
        Person(id, "key$id", name, nick, work, numbers, null)

    private fun people(typed: String) = people.people(Wanted(typed), 10).map { it.id }

    @Test
    fun `people are found by name, nickname, company and number`() {
        assertEquals(listOf(1L), people("anna"))
        assertEquals(listOf(1L), people("bianchi an"))
        assertEquals(listOf(2L), people("nicolo"))
        assertEquals(listOf(2L), people("nico"))
        // By her company after who is called so.
        assertEquals(listOf(2L, 3L), people("rossi"))
        assertEquals(listOf(1L), people("3331234"))
        assertEquals(listOf(1L), people("333 123"))
        assertEquals(listOf(2L), people("5551234"))
        assertEquals(listOf(1L), people("bianhci"))
    }

    @Test
    fun `a number can be called, a sum, a date or a year with a minus cannot`() {
        assertEquals("112", numberIn("112"))
        assertEquals("+39 333 1234567", numberIn(" +39 333 1234567 "))
        assertEquals("(02) 765-4321", numberIn("(02) 765-4321"))
        assertEquals("*100#", numberIn("*100#"))
        for (typed in listOf("347-1234567", "347/123456", "333-123-4567", "06.12.34.56.78", "20-12-201234")) assertEquals(typed, numberIn(typed))
        for (typed in listOf("12", "12*7", "100-20", "3.5 km", "anna 333", "1234567+1", "+", "")) assertNull(typed, numberIn(typed))
        for (typed in listOf("24/12/2026", "24/12/202", "1.12.1999", "24-12-2026", "2026-12-24", "2026/12/1")) assertNull(typed, numberIn(typed))
    }

    private val list = listOf(
        "F-Droid\t2026-12-23", "Weather\tMeteo", "Podcast", "",
        "org.breezy\tBreezy Weather\t\tForecasts for every day\tPrevisioni per ogni giorno\t0",
        "de.antenna\tAntennaPod\t\tListen to your shows\t\t1",
        "org.old\tOld Sky\tCielo vecchio\tWeather of yesterday\t\t0",
        "org.new\tNew Sky\t\tFor the next Android\t\t0\t37",
        "org.radio\tRadioDroid\t\tInternet radio, and a podcast or two",
        "org.nameless",
    )

    private fun ids(typed: String, here: Set<String> = emptySet(), italian: Boolean = true) =
        readListed(list.asSequence(), italian, 36).downloads(Wanted(typed), 10) { it in here }.map { it.id }

    @Test
    fun `the list of the apps to download is read in the language of the phone`() {
        val italian = readListed(list.asSequence(), true, 36).map { it.it }
        assertEquals(listOf("Breezy Weather", "AntennaPod", "Cielo vecchio", "RadioDroid"), italian.map { it.name })
        assertEquals("Previsioni per ogni giorno", italian[0].about)
        assertEquals("Listen to your shows", italian[1].about)
        val english = readListed(list.asSequence(), false, 37).map { it.it }
        assertEquals(listOf("Breezy Weather", "AntennaPod", "Old Sky", "New Sky", "RadioDroid"), english.map { it.name })
        assertEquals("Forecasts for every day", english[0].about)
    }

    @Test
    fun `a list that is broken costs only what is broken`() {
        fun names(rows: List<String>) = readListed(rows.asSequence(), true, 36).map { it.it.name }
        // Something else in its place is no list.
        for (other in listOf(emptyList(), listOf(""), listOf("<html>", "a\tb"), listOf("\uFFFD\uFFFD\tb"))) assertTrue("$other", names(other).isEmpty())
        // Where it ends too soon, what comes before is there.
        val whole = listOf("Breezy Weather", "AntennaPod", "Cielo vecchio", "RadioDroid")
        assertEquals(listOf(0, 0, 0, 0, 0, 1, 2, 3, 3, 4, 4), (0..list.size).map { names(list.take(it)).size })
        for (letters in 0..list[4].length) assertTrue(names(list.take(4) + list[4].take(letters)).size <= 1)
        // Rows that say nothing, a kind that is not there, an Android that is no number.
        val rows = listOf("", "\t\t\t", "org.a\tOne\t\t\t\t9,x,,-1", "org.b\tTwo\t\t\t\t0\tnew", "\uFFFD\uFFFD")
        assertEquals(listOf("One", "Two") + whole, names(list.take(4) + rows + list.drop(4)))
    }

    @Test
    fun `apps to download are found by name, by kind and by what they say`() {
        assertEquals(listOf("org.breezy", "org.old"), ids("meteo"))
        // In the other language too.
        assertEquals(listOf("org.old"), ids("sky"))
        assertEquals(listOf("de.antenna", "org.radio"), ids("podcast"))
        assertEquals(listOf("org.breezy"), ids("giorno"))
        assertEquals(listOf("de.antenna"), ids("antenapod"))
        // Not those that the phone has already.
        assertEquals(listOf("org.old"), ids("meteo", here = setOf("org.breezy")))
        assertTrue(ids("me").isEmpty())
    }

    /** Apps of the list, with what they say of themselves, and what each of them was found by when it should not. */
    private val random = listOf(
        "Radar del viaggio on the road", "RoadEagle", "De Fide: Offline Catholic app for prayer and the rosary", // rosa de
        "Inter Profile Sharing", "Share To InputStick", // inps
        "Wave Lines Live Wallpaper", "WaveUp", "Waterfly III", // waze
        "DankChat", "DAPNET", "Da non fare", // dazn, nonna
        "Alovoa", "gloomy", // glovo
        "TerraTactician Expandoria", // atac
        "Taison", "TailSocks: Local SOCKS5 proxy", // taxi
        "BiliDownOut", "bicyweather", // bici
        "Fatto", "SkyPulse", "OUI Lookup and Database", "Gravel", "Tiny Travel Tracker", // gatto, skype, outlook, brave
        "Tower Collector", "NC Collectives", // bolle
        "Another notes app", "Petals: Traccia Cannabis", "Marxist Tamil", // anna, marta
        "Shattered Pixel Dungeon", "Post Writer", "Taler Point-of-Sale Terminal", // spid, poste
        "Calendar Import-Export", "AgePony: cifratura e firma", "Sky Map: Una finestra sul cielo", // cie
        "Verdetto: scanner barcode", "Ameixa Monochrome", "Round Sync", "Red Screen: Mostra una schermata rossa", // ebay, chrome, ros
    ).map { it.split(": ") }

    private fun among(apps: List<List<String>>, typed: String) =
        readListed((listOf("F-Droid\t2026-12-23", "") + apps.mapIndexed { i, it -> "app.n$i\t${it[0]}\t\t${it.getOrElse(1) { "" }}" }).asSequence(), true, 37)
            .downloads(Wanted(typed), 10) { false }.map { it.name }

    @Test
    fun `no app to download is better than any`() {
        val typed = "rosa de, rosa dei venti, ros, inps, waze, dazn, nonna, glovo, atac, taxi, bici, gatto, skype, outlook, brave, bolle, bolletta, " +
            "anna, marta, mario rossi, calogero, spid, poste, cie, ebay, chrome, whatsapp, trenitalia"
        for (one in typed.split(", ")) assertEquals(one, emptyList<String>(), among(random, one))
    }

    @Test
    fun `an app to download is still found with a letter wrong`() {
        val apps = listOf("Telegram X FOSS", "Fennec F-Droid", "Fencing Scores", "Transistor - Simple Radio App", "Wikipedia", "AntennaPod", "Calcolatrice M3", "Radar")
            .map { listOf(it) }
        for ((typed, name) in listOf(
            "telgram" to 0, "telegrma" to 0, "teelgram" to 0, "tellegram" to 0, "telegran" to 0, "telgram foss" to 0, "fenec" to 1, "radoi" to 3, "wikipdia" to 4,
            "antenapod" to 5, "calcolatirce" to 6,
        )) assertEquals(typed, listOf(apps[name][0]), among(apps, typed))
        // Only if there is none without, and in one word of five letters or more: not in short ones, and not in two.
        assertEquals(listOf("Radar"), among(apps, "radar"))
        for (typed in listOf("radr", "telgrm", "telgram radoi")) assertEquals(typed, emptyList<String>(), among(apps, typed))
    }

    @Test
    fun `all the words are in the same app, wherever they are`() {
        val apps = listOf("Fennec F-Droid: Browse the web", "Open Markdown Notes", "Easy Notes: Private, Markdown supported notes", "Web Notes", "SimplyTranslate Mobile")
            .map { it.split(": ") }
        assertEquals(listOf("Fennec F-Droid"), among(apps, "fennec web"))
        assertEquals(listOf("Fennec F-Droid"), among(apps, "web fennec"))
        // By name before what they say; the last word may be without its end, and the others without one letter.
        assertEquals(listOf("Open Markdown Notes", "Easy Notes"), among(apps, "note markdown"))
        assertEquals(listOf("Open Markdown Notes", "Easy Notes"), among(apps, "notes mark"))
        assertEquals(listOf("Web Notes", "Fennec F-Droid"), among(apps, "web"))
        assertTrue(among(apps, "fennec markdown").isEmpty())
        // A capital inside a name is where another word starts.
        assertEquals(listOf("SimplyTranslate Mobile"), among(apps, "translate"))
        assertTrue(among(apps, "late").isEmpty())
    }

    @Test
    fun `an app that says what it is only in English is found in Italian too`() {
        val apps = listOf(
            "Bike Hub", "Rides: Routes for every bicycle", "Paseo: A step counter", "Open Reader: Reads PDF files", "Cardiogram", "Cards", "Pixel Wheels: A racing game",
            "Vidyo: Watch videos", "Quiet: To fall asleep",
        ).map { it.split(": ") }
        fun of(typed: String) = among(apps, typed)
        for (typed in listOf("bici", "bicic", "biciclette", "ciclismo")) assertEquals(typed, listOf("Bike Hub", "Rides"), of(typed))
        assertEquals(listOf("Open Reader"), of("leggere pdf"))
        assertEquals(listOf("Open Reader"), of("app per leggere i pdf"))
        // What it means is a whole word: a car is no card.
        assertEquals(emptyList<String>(), of("macchina"))
        assertEquals(listOf("Cards"), of("carte"))
        // From six letters, before it is all there: "video" is only itself.
        for (typed in listOf("contap", "contapassi")) assertEquals(typed, listOf("Paseo"), of(typed))
        assertEquals(listOf("Vidyo"), of("video"))
        for (typed in listOf("videogiochi", "giochi", "giochi gratis", "free games")) assertEquals(typed, listOf("Pixel Wheels"), of(typed))
        assertEquals(emptyList<String>(), of("app gratis"))
    }

    @Test
    fun `two letters find an app to download only when they say something`() {
        val apps = listOf("Quran Reader", "Binary Eye: Scans QR and other codes", "QRieux", "Fennec F-Droid: Browse the web", "To Do", "Tvheadend", "Remote: For a TV").map { it.split(": ") }
        assertEquals(listOf("QRieux", "Binary Eye"), among(apps, "qr"))
        assertEquals(listOf("Tvheadend", "Remote"), among(apps, "tv"))
        for (typed in listOf("to", "do", "qu", "re", "fe")) assertEquals(typed, emptyList<String>(), among(apps, typed))
        // Known by another name.
        assertEquals(listOf("Fennec F-Droid"), among(apps, "firefox"))
    }

    @Test
    fun `the words in Italian are there once, and written as they are compared`() {
        val words = meanings.flatMap { it.first }
        for (one in words.map { it.removeSuffix("-") } + meanings.flatMap { it.second }) assertEquals(" $one", wordsOf(one))
        for (one in words) assertEquals(one, 1, words.count { it == one || it.endsWith('-') && one.startsWith(it.dropLast(1)) })
    }

    @Test
    fun `an app of the phone is found by what F-Droid says of it`() {
        val list = listOf("F-Droid\t2026-12-23", "Password & 2FA", "Keyboard", "", "org.keepass\tKeePassDX\tCassaforte KeePassDX\tPassword manager with autofill\t\t0,1")
        val apps = listOf(
            installed("KeePassDX", "KeePassDX", null, emptyList(), readListed(list.asSequence(), true, 36).single()),
            installed("Chess Clock", "Chess Clock", null, emptyList(), null),
            installed("Meteo", "Meteo", "Weather", listOf(AppKind.Weather), null),
        )
        fun of(typed: String) = apps.find(Wanted(typed), guess = true)
        for (typed in listOf("password", "passwo", "cassaforte", "password manager", "gestore di password", "autofill password")) assertEquals(typed, listOf("KeePassDX"), of(typed))
        // Not by a kind that it does not say itself to be of, nor by a word that is only somewhere in its line.
        for (typed in listOf("keyboard", "manager", "gestore", "autofill")) assertEquals(typed, emptyList<String>(), of(typed))
        // In Italian what has its name in English, and with the words that every app is looked for with.
        assertEquals(listOf("Chess Clock"), of("scacchi"))
        for (typed in listOf("app meteo", "meteo gratis", "la migliore app per il meteo")) assertEquals(typed, listOf("Meteo"), of(typed))
    }

    @Test
    fun `an app that many people know passes a word in the name of another`() {
        // How far they are from the top of the list, where the apps that more people know are.
        val apps = mapOf(
            0 to "Vault\t\tPasswords and passkeys\t\t0,1", 10 to "Morse\t\tA keyboard of dots\tUna tastiera di punti", 50 to "Heli\t\tKeyboard with swipes\t\t0",
            90 to "Tastiera antica", 1000 to "Tastiera ignota", 1900 to "Tastiera",
        )
        val list = listOf("F-Droid\t2026-12-23", "Keyboard & IME\tTastiera e metodi di inserimento", "Password & 2FA", "") +
            List(2000) { "app.n$it\t" + (apps[it] ?: "Another") }
        assertEquals(
            listOf("Tastiera", "Tastiera antica", "Heli", "Vault", "Morse", "Tastiera ignota"),
            readListed(list.asSequence(), true, 37).downloads(Wanted("tastiera"), 10) { false }.map { it.name },
        )
    }

    @Test
    fun `the little words are not looked for`() {
        val apps = listOf("Shopping List: Una lista per la spesa", "Lista della spesa", "Pachli for Mastodon: Per chi scrive", "Forkgram", "Permission Manager")
            .map { it.split(": ") }
        assertEquals(listOf("Lista della spesa", "Shopping List"), among(apps, "lista della spesa"))
        assertEquals(listOf("Lista della spesa", "Shopping List"), among(apps, "la lista di spesa"))
        assertEquals(listOf("Forkgram"), among(apps, "for"))
        assertEquals(listOf("Permission Manager"), among(apps, "per"))
        assertTrue(among(apps, "della").isEmpty())
    }

    @Test
    fun `the list in the app is whole`() {
        val apps = readListed(File("src/main/assets/fdroid.tsv").readLines().asSequence(), true, 37).map { it.it }
        assertTrue("${apps.size}", apps.size > 3000)
        assertEquals(apps.size, apps.map { it.id }.toSet().size)
        assertTrue(apps.none { it.id.isBlank() || it.name.isBlank() })
        assertTrue(apps.count { it.about.isNotEmpty() } > apps.size * 0.9)
    }

    @Test
    fun `the apps that people know are among the first of the list in the app`() {
        val apps = readListed(File("src/main/assets/fdroid.tsv").readLines().asSequence(), true, 37)
        val known = listOf(
            "meteo" to "org.breezyweather", "musica" to "org.oxycblt.auxio", "podcast" to "de.danoeh.antennapod", "tastiera" to "helium314.keyboard",
            "password" to "com.kunzisoft.keepass.libre", "email" to "com.fsck.k9", "pdf reader" to "com.foobnix.pro.pdf.reader",
            "video player" to "org.videolan.vlc", "mappe" to "app.organicmaps", "galleria" to "org.fossify.gallery",
            // In Italian, what says only in English what it is.
            "bici" to "app.organicmaps", "contapassi" to "org.secuso.privacyfriendlyactivitytracker", "tradurre" to "com.bnyro.translate",
            "autenticatore" to "com.beemdevelopment.aegis", "leggere pdf" to "com.foobnix.pro.pdf.reader",
        )
        val far = known.filter { (typed, id) -> apps.downloads(Wanted(typed), 5) { false }.none { it.id == id } }
        // F-Droid changes every day: one or two may be gone, but if they are more it is the order that is wrong.
        assertTrue("$far", far.size <= 2)
    }

    private fun section(group: Group, vararg rows: String) = Section(group, rows.toList())
    private fun List<Section<String>>.said() = joinToString(" ") { "${it.group}${it.rows}" }

    @Test
    fun `what arrives goes under what is there, and an empty group is not there`() {
        val now = listOf(section(Group.Apps, "a"), section(Group.Web, "w"))
        val then = now.then(listOf(section(Group.Downloads, "d"), section(Group.Files, "f"), section(Group.People), section(Group.Apps, "again")))
        assertEquals("Apps[a] Web[w] Files[f] Downloads[d]", then.said())
    }

    @Test(timeout = 20_000)
    fun `the slow sources are shown together, and who is late goes under the rest`() = runBlocking {
        val shown = ArrayList<String>()
        val late = late()
        gather(
            listOf(
                { delay(30); section(Group.Downloads, "d") },
                { section(Group.People, "p") },
                { late[0].await(); section(Group.Files, "f") },
                { error("no permission any more") },
            ),
            listOf(section(Group.Web, "w")),
            patience = 150,
        ) {
            shown += it.all.said()
            late.getOrNull(shown.size - 1)?.complete(Unit)
        }
        assertEquals(listOf("People[p] Downloads[d] Web[w]", "People[p] Downloads[d] Web[w] Files[f]"), shown)
    }

    @Test(timeout = 20_000)
    fun `a place that was just allowed has the time to come to its own, and the others do not wait as long`() = runBlocking {
        // As long as the calendar took the first time, on an emulator: the day asked for was under all the rest.
        val first: suspend () -> Section<String> = { delay(997); section(Group.Events, "e") }
        suspend fun shown(patience: Long) = ArrayList<String>().also { all -> gather(listOf(first), listOf(section(Group.Web, "w")), patience) { all += it.all.said() } }
        assertEquals(listOf("Events[e] Web[w]"), shown(patience(read = false, allowed = true)))
        assertEquals(listOf("Web[w]", "Web[w] Events[e]"), shown(patience(read = false, allowed = false)))
        assertTrue("with every list there a letter waits less than with one to read", patience(read = true, allowed = false) < patience(read = false, allowed = false))
        // «accendi la luce», with the house still to be woken: as long as for a place just allowed, whatever else is read.
        for (read in listOf(true, false)) assertEquals(patience(read = false, allowed = true), patience(read = read, allowed = false, house = true))
    }

    private fun Piece<String>.said() = when (this) {
        is Piece.Rows -> "${section.group}${section.rows}"
        is Piece.Offers -> "offers$groups"
    }

    /** Who waits for one of these answers only once what is before it is on the screen, however slow the machine is. */
    private fun late() = List(2) { CompletableDeferred<Unit>() }

    @Test(timeout = 20_000)
    fun `nothing on the screen moves, whatever comes and however late`() = runBlocking {
        val now = listOf(section(Group.Apps, "a"), section(Group.Pages, "s"))
        val shown = ArrayList<List<String>>()
        val late = late()
        gather(
            listOf(
                { late[1].await(); section(Group.People, "p") },
                { section(Group.Downloads, "d") },
                { late[0].await(); section(Group.Files, "f") },
                { late[0].await(); section(Group.Stores) },
                { late[1].await(); section(Group.Downloads, "again") },
            ),
            listOf(section(Group.Web, "w")),
            patience = 20,
        ) { found ->
            shown += pieces(now, found, listOf(Group.People, Group.Files)).map { it.said() }
            late.getOrNull(shown.size - 1)?.complete(Unit)
        }
        // Also what is offered: a group that comes late goes under it, after those that came before.
        assertEquals("Apps[a] Pages[s] Downloads[d] Web[w] offers[People, Files] Files[f] People[p]", shown.last().joinToString(" "))
        assertEquals(3, shown.size)
        for ((before, after) in shown.zipWithNext()) assertEquals(before, after.take(before.size))
    }

    @Test(timeout = 20_000)
    fun `what comes while the rows are covered goes to its place`() = runBlocking {
        val shown = ArrayList<Answers<String>>()
        val late = late()
        gather(
            listOf({ late[1].await(); section(Group.Music, "m") }, { section(Group.Downloads, "d") }, { late[0].await(); section(Group.Files, "f") }),
            listOf(section(Group.Web, "w")),
            patience = 20,
            seen = { shown.size < 2 },
        ) { found ->
            shown += found
            late.getOrNull(shown.size - 1)?.complete(Unit)
        }
        assertEquals(listOf("Downloads[d] Web[w] | ", "Downloads[d] Web[w] | Files[f]", "Music[m] Downloads[d] Web[w] | Files[f]"), shown.map { "${it.first.said()} | ${it.late.said()}" })
        // Of what is there already nothing comes a second time, nor a group without rows.
        assertEquals("Music[m] Downloads[d] Web[w] Files[f]", shown.last().among(listOf(section(Group.Files, "again"), section(Group.Web, "again"), section(Group.People))).all.said())
    }

    @Test
    fun `at most two places are offered, from three letters`() {
        assertEquals("first the house, where an app has one", listOf(Group.House, Group.People), offers("cal") { true })
        assertEquals(listOf(Group.People, Group.Files), offers("cal") { it != Group.House })
        assertEquals("who has said something to the first is offered the next", listOf(Group.Files, Group.Sms), offers("cal") { it != Group.House && it != Group.People })
        assertEquals(listOf(Group.Sms, Group.Notices), offers("cal") { it != Group.House && it != Group.People && it != Group.Files })
        assertEquals(listOf(Group.Notices), offers("cal") { it == Group.Notices })
        assertEquals(emptyList<Group>(), offers("ca ") { true })
        assertEquals(emptyList<Group>(), offers("calendar") { false })
        assertEquals("without any, there is no place for them", listOf("Web[w]"), pieces(emptyList(), Answers(listOf(section(Group.Web, "w"))), emptyList()).map { it.said() })
    }

    @Test
    fun `what is offered under the web that has its title is as far from it as a group`() {
        val offered = listOf(Group.People)
        val under = pieces(listOf(section(Group.Pages, "s")), Answers(listOf(section(Group.Web, "w"), section(Group.FromWeb, "f"))), offered)
        assertEquals("Pages[s] Web[w] FromWeb[f] offers[People]", under.joinToString(" ") { it.said() })
        assertEquals(true, under.underTitledWeb(3))
        assertEquals("not the web itself", false, under.underTitledWeb(1))
        // First on the pane the web says where it looks, without a title: there they stay near.
        val first = pieces(emptyList(), Answers(listOf(section(Group.Web, "w"))), offered)
        assertEquals(false, first.underTitledWeb(1))
        assertEquals(false, pieces(listOf(section(Group.Pages, "s")), Answers(emptyList()), offered).underTitledWeb(1))
    }

    @Test(timeout = 20_000)
    fun `of two that are late neither is lost`() = runBlocking {
        val shown = ArrayList<String>()
        val late = late()
        gather(listOf({ late[1].await(); section(Group.People, "p") }, { late[0].await(); section(Group.Files, "f") }), emptyList(), patience = 20) {
            shown += it.all.said()
            late.getOrNull(shown.size - 1)?.complete(Unit)
        }
        assertEquals(listOf("", "Files[f]", "Files[f] People[p]"), shown)
    }

    @Test(timeout = 20_000)
    fun `who is asked aside is not waited for, neither to show the rest nor to say that all have answered`() = runBlocking {
        val shown = ArrayList<String>()
        val never = CompletableDeferred<Unit>()
        val aside: List<suspend () -> Section<String>> = listOf({ never.await(); section(Group.House, "h") })
        val late = late()
        val job = launch {
            gather(
                listOf({ section(Group.Files, "f") }, { late[0].await(); section(Group.People, "p") }), listOf(section(Group.Web, "w")), patience = 10,
                aside = aside, all = { shown += "all" },
            ) {
                shown += it.all.said()
                late.getOrNull(shown.size - 1)?.complete(Unit)
            }
        }
        while ("all" !in shown) delay(5)
        assertEquals(listOf("Files[f] Web[w]", "Files[f] Web[w] People[p]", "all"), shown)
        assertTrue(job.isActive)
        never.complete(Unit)
        job.join()
        assertEquals("under all the rest, whatever its place", "Files[f] Web[w] People[p] House[h]", shown.last())
        // With nobody to wait for, not even a moment; but one that has answered by then is in its place.
        shown.clear()
        val fast = CompletableDeferred<Unit>()
        gather(listOf({ fast.complete(Unit); delay(30); section(Group.Files, "f") }), emptyList(), patience = 10_000, aside = listOf({ fast.await(); section(Group.House, "h") })) { shown += it.all.said() }
        assertEquals(listOf("House[h] Files[f]"), shown)
    }

    @Test
    fun `the things of a house that come late do not change what Go opens`() {
        val house = section(Group.House, "h")
        val web = section(Group.Web, "w")
        val late = Answers(listOf(web), listOf(house))
        assertEquals("w", firstOf(emptyList(), late.waited, all = true) { true })
        // In their place they count, and one that Go may not open is not passed over.
        assertEquals("h", firstOf(emptyList(), Answers(listOf(house, web)).waited, all = true) { true })
        assertNull(firstOf(emptyList(), Answers(listOf(house, web)).waited, all = true) { it != "h" })
        assertEquals("others that come late do, as Go waits for them", "p", firstOf(emptyList(), Answers(listOf(web), listOf(section(Group.People, "p"))).waited, all = true) { true })
    }

    @Test
    fun `under what the phone has found there is one app to download, and three where there is nothing else`() {
        val web = listOf(Group.Downloads, Group.Web, Group.Stores)
        assertEquals("nothing else", 3, web.few(Group.Downloads))
        for (one in Group.entries.filter { it < Group.Downloads } - INSIDE - Group.Plan) assertEquals("under $one", 1, (listOf(one) + web).few(Group.Downloads))
        assertEquals("the web is not of the phone", 3, listOf(Group.Web, Group.Downloads).few(Group.Downloads))
        for (one in INSIDE) assertEquals("nor are the rows inside the music and video apps", 3, (listOf(one) + web).few(Group.Downloads))
        assertEquals("nor is the card of a new event, made of the words", 3, (listOf(Group.Plan) + web).few(Group.Downloads))
        assertEquals("over all of them", 3, (listOf(Group.Plan) + INSIDE + web).few(Group.Downloads))
        assertEquals("under what the phone found too", 1, (listOf(Group.Files, Group.Plan) + INSIDE + web).few(Group.Downloads))
        assertEquals("who came late is under them, and moves nothing", 3, (web + Group.People).few(Group.Downloads))
        // The others have as many whatever is there, but the apps of videos, which are one as the web.
        for (one in Group.entries - Group.Downloads - Group.Sms - Group.Notices - Group.Web - Group.Watch) for (over in listOf(emptyList(), listOf(Group.Apps))) assertEquals("$one", 3, (over + one).few(one))
        for (over in listOf(emptyList(), listOf(Group.Apps))) assertEquals(1, (over + Group.Watch).few(Group.Watch))
    }

    @Test
    fun `of the web there is the browser of the phone, and the others for who asks for them`() {
        for (over in listOf(emptyList(), listOf(Group.Apps), listOf(Group.Downloads))) assertEquals(1, (over + Group.Web + Group.Stores).few(Group.Web))
    }

    @Test
    fun `beside anything else there are two messages, and three where there is nothing else`() {
        for (one in listOf(Group.Sms, Group.Notices)) {
            assertEquals(3, listOf(one).few(one))
            for (other in Group.entries - one) {
                assertEquals("under $other", 2, listOf(other, one).few(one))
                assertEquals("over $other", 2, listOf(one, other).few(one))
            }
        }
        val one = Group.Notices
        // What comes late goes under them: with a row less now, it would come up under a finger.
        assertEquals(3, listOf(one, Group.Web).few(one, together = 1))
        assertEquals(3, listOf(one, Group.Web).few(one, together = 0))
        // And they may be late themselves.
        assertEquals(2, listOf(Group.Web, one).few(one, together = 1))
        assertEquals(2, listOf(Group.Web, one, Group.Files).few(one, together = 1))
    }

    @Test
    fun `the best is the first by the order of the groups, and not the first that came`() {
        val later = listOf(section(Group.Web, "w"), section(Group.Files, "f", "g"), section(Group.People, "p"))
        assertEquals("a", firstOf(listOf(section(Group.Apps, "a", "b"), section(Group.Pages, "c")), later, all = false) { true })
        assertNull(firstOf(emptyList(), later, all = false) { true })
        assertEquals("p", firstOf(emptyList(), later, all = true) { true })
        assertNull(firstOf(emptyList<Section<String>>(), emptyList(), all = true) { true })
    }

    @Test
    fun `when Go may not open the first of all there is no best`() {
        val later = listOf(section(Group.Web, "w"), section(Group.Files, "f", "g"), section(Group.People, "p"))
        assertEquals("p", firstOf(emptyList(), later, all = true) { it == "p" })
        assertNull(firstOf(emptyList(), later, all = true) { it != "p" })
        assertNull(firstOf(emptyList(), later.dropLast(1), all = true) { it != "f" })
        // So with what is there at once, whatever comes later.
        val now = listOf(section(Group.Apps, "a"), section(Group.Pages, "s"))
        assertEquals("a", firstOf(now, later, all = true) { it == "a" })
        for (all in listOf(false, true)) assertNull(firstOf(now, later, all) { it != "a" })
    }

    @Test
    fun `Go waits to know what is best, unless something else happens`() {
        var typed = ""
        val opened = ArrayList<String>()
        val go = Go({ typed }) { it: String -> opened += it }
        fun after(then: () -> Unit): List<String> {
            opened.clear()
            typed = "an"
            go.forget()
            go.found(typed, null, known = false)
            go.press()
            then()
            repeat(2) { go.found(typed, "$typed: person", known = true) }
            return opened.toList()
        }
        assertEquals(listOf("an: person"), after { })
        assertEquals("another letter", emptyList<String>(), after { typed = "ann" })
        assertEquals("a row was touched", emptyList<String>(), after { go.stop() })
        assertEquals("nothing was found", emptyList<String>(), after { go.found(typed, null, known = true) })
        go.press()
        assertEquals("at once", listOf("an: person"), opened)
    }

    @Test
    fun `Go right after a letter is for the words with that letter`() {
        var typed = "ma"
        val opened = ArrayList<String>()
        val go = Go({ typed }) { it: String -> opened += it }
        go.press()
        go.found("ma", "Maps", known = true)
        assertEquals("before there was anything on the screen", listOf("Maps"), opened)
        typed = "mai"
        go.press()
        assertEquals("what is still there was found for less", listOf("Maps"), opened)
        go.found("mai", "Mail", known = true)
        assertEquals(listOf("Maps", "Mail"), opened)
        typed = "mail"
        go.press()
        typed = "mailb"
        go.found("mailb", "Mailbox", known = true)
        assertEquals("and one more letter came first", listOf("Maps", "Mail"), opened)
    }

    @Test
    fun `nothing is waited for when nothing is asked`() = runBlocking {
        val shown = ArrayList<String>()
        gather(emptyList(), listOf(section(Group.Web, "w")), patience = 60_000) { shown += it.all.said() }
        assertEquals(listOf("Web[w]"), shown)
    }

    @Test
    fun `another letter stops what was looked for`() = runBlocking {
        val shown = ArrayList<String>()
        val job = launch { gather(listOf(suspend { awaitCancellation() }), listOf(section(Group.Web, "w")), patience = 50) { shown += it.all.said() } }
        delay(10)
        job.cancelAndJoin()
        delay(80)
        assertTrue(shown.isEmpty())
    }

    @Test
    fun `files, people, the house and messages are looked for only when somebody wants them`() {
        assertEquals(Group.entries - Group.Files - Group.People - Group.Music - Group.House - Group.Sms - Group.Notices - Group.Events, on(Choices()))
        assertTrue(Group.Files in Choices().with(Group.Files, true))
        assertFalse(Group.Web in Choices().with(Group.Web, false))
    }

    @Test
    fun `the music goes with the files until somebody says otherwise`() {
        val files = Choices().with(Group.Files, true)
        assertTrue(Group.Music in files)
        assertFalse(Group.Music in files.with(Group.Files, false))
        assertFalse(Group.Music in files.with(Group.Music, false))
        assertTrue(Group.Files in files.with(Group.Music, false))
        assertTrue(Group.Music in Choices().with(Group.Music, true))
        assertFalse(Group.Files in Choices().with(Group.Music, true))
        // As the version before this one wrote it, for who had turned the files on.
        assertTrue(Group.Music in choices("""{"groups": {"Files": true}}"""))
    }

    @Test
    fun `the conversations go with what is inside the apps until somebody says otherwise`() {
        assertTrue(Group.Chats in Choices())
        // As the versions up to the 0.5.0 wrote it, when the conversations were in there.
        val off = choices("""{"groups":{"Actions":false}}""")
        assertFalse(Group.Actions in off)
        assertFalse(Group.Chats in off)
        assertFalse(Group.Chats in Choices().with(Group.Actions, false))
        assertTrue(Group.Chats in off.with(Group.Chats, true))
        assertFalse(Group.Actions in off.with(Group.Chats, true))
        assertTrue(Group.Chats in Choices().with(Group.Chats, true).with(Group.Actions, false))
        assertTrue(Group.Actions in Choices().with(Group.Chats, false))
        assertFalse(Group.Chats in Choices().with(Group.Chats, false).with(Group.Actions, true))
    }

    private fun on(choices: Choices) = Group.entries.filter { it in choices }

    private val forgiving = Json { ignoreUnknownKeys = true }

    /** search.json as the app reads it, written by this version or by another one. */
    private fun choices(file: String) = forgiving.decodeFromString(Choices.serializer(), file)

    @Test
    fun `a source that is not written, or that nobody knows, turns nothing on`() {
        val first = listOf(
            Group.Sums, Group.Clock, Group.Apps, Group.Actions, Group.Chats, Group.Pages, Group.Plan, Group.Listen, Group.Watch, Group.Downloads, Group.Web,
            Group.Stores, Group.Jot, Group.FromWeb,
        )
        // One by one: a new group has to be in this list too, or it is off.
        assertEquals(first, on(Choices()))
        // Older versions wrote only what somebody had changed, and a newer one may have groups that are not here.
        assertEquals(first, on(choices("{}")))
        assertEquals(first, on(choices("""{"groups": {}, "quiet": ["Files"], "store": "org.fdroid.fdroid"}""")))
        assertEquals(first, on(choices("""{"groups": {"Lights": true, "files": true, "PEOPLE": true, "": true}, "asked": ["Files", "People"]}""")))
        assertEquals(first - Group.Web, on(choices("""{"groups": {"Web": false, "Lights": true}}""")))
    }
}
