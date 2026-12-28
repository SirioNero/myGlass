package it.plancia.ha.door

import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runners.MethodSorters
import java.io.File
import java.nio.file.Files
import java.text.Normalizer

/**
 * The door of Plancia, as it is, with a real Home Assistant and a real Baikal behind it, on the machine of the run. What it
 * says to myGlass is checked against Baikal itself, never against Home Assistant: a line said written must be there once,
 * one said taken out must be gone, and nothing is ever there twice. Times and answers go to the report. All the words are
 * invented.
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class RealHouseTest {

    private class Noted(val result: String, val millis: Long, val undo: String?)

    /** One run of the door, as myGlass would make it, with its time. */
    private fun note(house: House, list: Listed, text: String): Noted {
        val start = System.nanoTime()
        val answer = house.note(list.id, list.title, text, null, null, null)
        return Noted(answer["result"] as String, (System.nanoTime() - start) / 1_000_000, answer["undo"] as String?)
    }

    private fun unnote(house: House, undo: String): Noted {
        val start = System.nanoTime()
        val answer = house.unnote(undo)
        return Noted(answer["result"] as String, (System.nanoTime() - start) / 1_000_000, null)
    }

    /** What myGlass writes on the row, in Italian, for an answer to a note, and to Annulla (search/Jot.kt). */
    private fun row(result: String, list: String) = when (result) {
        "done" -> "«Scritta in $list»"
        "sent" -> "«Forse scritta in $list» · «Controlla l’elenco»"
        "busy" -> "«Riprova tra poco»"
        "unavailable", "no_answer" -> "«L’elenco non risponde»"
        "changed" -> "«L’elenco non c’è più»"
        "not_allowed" -> "«Plancia non lo permette ancora»"
        else -> result
    }

    private fun rowOut(result: String, list: String) = when (result) {
        "done" -> "«Tolta dall’elenco»"
        "sent" -> "«Forse tolta da $list» · «Controlla l’elenco»"
        "changed" -> "«Cambiata nell’elenco: non tolta»"
        "late" -> "«Troppo tardi per annullare»"
        else -> row(result, list)
    }

    private class Listed(val id: String, val title: String, val calendar: String?)

    /** What a list keeps besides the text, as the door says it ([Keeps]). */
    private fun kept(keeps: Int) = listOfNotNull(
        "descrizione".takeIf { keeps and Keeps.DESCRIPTION != 0 },
        "giorno".takeIf { keeps and Keeps.DAY != 0 },
        "ora".takeIf { keeps and Keeps.TIME != 0 },
    ).joinToString("+").ifEmpty { "solo il testo" }

    /** Where a list really is: for one of Baikal, Baikal; for the others, Home Assistant, that keeps them. */
    private fun truth(list: Listed): Map<String, String> = list.calendar?.let { name ->
        baikal.items(name).associate { (it.uid ?: it.href) to (it.summary ?: "") }
    } ?: ha.items(list.id)

    private fun forget(list: Listed, uid: String) {
        if (list.calendar != null) {
            baikal.items(list.calendar).filter { it.uid == uid }.forEach { baikal.delete(it.href) }
        } else {
            ha.service("todo", "remove_item", list.id, mapOf("item" to uid))
        }
    }

    /** Waits until [ok] holds, or [limit] milliseconds; how long it took, or null. */
    private fun until(limit: Long, ok: () -> Boolean): Long? {
        val start = System.nanoTime()
        while (true) {
            if (ok()) return (System.nanoTime() - start) / 1_000_000
            if ((System.nanoTime() - start) / 1_000_000 > limit) return null
            Thread.sleep(250)
        }
    }

    /**
     * A note and, if the door gives an Annulla, the Annulla, on [list]; what Baikal or Home Assistant has before and after.
     * Fails only where the door says what is not so.
     */
    private fun both(list: Listed, label: String, text: String) {
        val house = house()
        if (seenToo) slow.seen()
        val before = truth(list)
        val sent = note(house, list, text)
        val after = truth(list)
        val line = line(text)
        val new = after.filterKeys { it !in before }
        val same = after.filterValues { it == line }.keys - before.keys
        report.say(
            "  ${list.title} · $label (${text.trim().length} segni): ${sent.result} in ${sent.millis} ms" +
                (if (sent.undo != null) ", con Annulla" else ", senza Annulla") +
                ". Sul server: ${same.size} con quel testo, ${new.size} nuove" +
                (if (new.size > same.size) " (una scritta diversa: «${new.values.first()}»)" else "") + ". La riga: ${row(sent.result, list.title)}",
        )
        when (sent.result) {
            "done" -> assertEquals("$label: done, and there is not one", 1, same.size)
            "sent" -> assertTrue("$label: twice", same.size <= 1)
            else -> assertEquals("$label: ${sent.result}, and something went", 0, new.size)
        }
        if (sent.result == "sent" && same.isEmpty()) {
            // The list may still be reading it back: what is there in a while is what the person will find.
            val later = until(20_000) { truth(list).filterValues { it == line }.isNotEmpty() }
            report.say("    «Forse scritta»: sul server ${if (later == null) "non c'è nemmeno dopo 20 s" else "c'è, dopo altri $later ms"}")
        }
        val undo = sent.undo
        if (undo != null) {
            val uid = same.single()
            val out = unnote(house, undo)
            val gone = uid !in truth(list)
            report.say("    Annulla: ${out.result} in ${out.millis} ms. Sul server ${if (gone) "non c'è più" else "c'è ancora"}. La riga: ${rowOut(out.result, list.title)}")
            if (out.result == "done") assertTrue("$label: taken out, and still there", gone)
            if (!gone) forget(list, uid)
        } else {
            truth(list).filterValues { it == line }.keys.filter { it !in before }.forEach { forget(list, it) }
        }
        if (seenToo) report.say("    Home Assistant a Baïkal: " + slow.seen().joinToString(" · "))
    }

    private var seenToo = false

    @Test
    fun a1_lists() {
        report.say("1. Gli elenchi (lists)")
        repeat(3) {
            val start = System.nanoTime()
            val answer = house().lists()
            val millis = (System.nanoTime() - start) / 1_000_000
            @Suppress("UNCHECKED_CAST")
            val titles = (answer["titles"] as Array<String>?).orEmpty()
            @Suppress("UNCHECKED_CAST")
            val ids = (answer["ids"] as Array<String>?).orEmpty()
            val keeps = (answer["keeps"] as IntArray?)?.toList().orEmpty()
            report.say("  ${answer["result"]} in $millis ms: " + ids.indices.joinToString(", ") { "«${titles[it]}» (${ids[it]}, tiene ${kept(keeps[it])})" } + ", al più ${answer["longest"]} segni")
        }
    }

    @Test
    fun b0_tooLong() {
        val before = truth(noteList)
        val sent = note(house(), noteList, "x".repeat(201))
        val after = truth(noteList)
        report.say("2. 201 segni su «Note»: ${sent.result} in ${sent.millis} ms, sul server ${after.size - before.size} nuove")
        assertEquals("not_allowed", sent.result)
        assertEquals(before.keys, after.keys)
    }

    @Test
    fun b1_notesOnNote() {
        report.say("2-3. Una nota e il suo Annulla, su «Note» di Baïkal (vuoto)")
        seenToo = true
        TEXTS.forEach { (label, text) -> both(noteList, label, text) }
        seenToo = false
    }

    @Test
    fun b2_notesOnLocal() {
        report.say("2-3. Lo stesso su «Elenco locale» di Home Assistant (la verità la dice Home Assistant)")
        TEXTS.take(6).forEach { (label, text) -> both(localList, label, text) }
    }

    @Test
    fun b3_notesOnShopping() {
        report.say("2-3. Lo stesso sulla lista della spesa di Home Assistant")
        TEXTS.take(6).forEach { (label, text) -> both(shoppingList, label, text) }
    }

    @Test
    fun b4_notesOnDefault() {
        report.say("2-3. Lo stesso su «Default calendar» di Baïkal, con 3.000 impegni e nessuna cosa da fare")
        seenToo = true
        TEXTS.take(3).forEach { (label, text) -> both(defaultList, label, text) }
        seenToo = false
    }

    @Test
    fun c1_notesOnMany() {
        report.say("4. Lo stesso su «Cose da fare» di Baïkal, con 1.500 voci, metà fatte")
        seenToo = true
        TEXTS.take(6).forEach { (label, text) -> both(manyList, label, text) }
        seenToo = false
    }

    @Test
    fun c2_twoInARow() {
        report.say("4. Due note di fila su «Cose da fare», la seconda appena la prima ha risposto")
        val first = note(house(), manyList, "Comprare il sale (di fila 1)")
        val second = note(house(), manyList, "Comprare lo zucchero (di fila 2)")
        report.say("  prima: ${first.result} in ${first.millis} ms; seconda: ${second.result} in ${second.millis} ms")
        val both = until(30_000) {
            val now = baikal.items("cose-da-fare").mapNotNull { it.summary }
            now.count { it == "Comprare il sale (di fila 1)" } == 1 && now.count { it == "Comprare lo zucchero (di fila 2)" } == 1
        }
        val inHa = until(30_000) { ha.items(manyList.id).values.containsAll(listOf("Comprare il sale (di fila 1)", "Comprare lo zucchero (di fila 2)")) }
        report.say("  sul server tutte e due, una volta: ${if (both == null) "no" else "sì"}; in Home Assistant tutte e due dopo ${inHa ?: "più di 30.000"} ms")
        baikal.items("cose-da-fare").filter { it.summary?.contains("(di fila") == true }.forEach { baikal.delete(it.href) }
    }

    /**
     * Baikal answers [millis] later (only to [only], if given) while the door writes and until Home Assistant shows the line;
     * then Baikal is as it was, and the test looks at what is on it.
     */
    private fun slowNote(millis: Int, only: String = "") {
        val text = "Prova lenta $millis${if (only.isEmpty()) "" else " $only"}: chiamare il tecnico"
        val line = line(text)
        val start = System.nanoTime()
        if (seenToo) slow.seen()
        slow.delay(millis, only)
        val sent: Noted
        val shown: Long?
        try {
            sent = note(house(), noteList, text)
            shown = until(90_000) { ha.items(noteList.id).values.contains(line) }?.let { (System.nanoTime() - start) / 1_000_000 }
        } finally {
            slow.delay(0)
        }
        val copies = baikal.items("note").count { it.summary == line }
        report.say(
            "  Baïkal ${millis / 1000} s più lento${if (only.isEmpty()) "" else " (solo $only)"}: ${sent.result} in ${sent.millis} ms" +
                (if (sent.undo != null) ", con Annulla" else "") + "; sul server $copies ${if (copies == 1) "copia" else "copie"}; " +
                "in Home Assistant ${shown?.let { "a $it ms dal tocco" } ?: "non ancora dopo 90 s"}. La riga: ${row(sent.result, noteList.title)}",
        )
        if (seenToo) report.say("    Home Assistant a Baïkal: " + slow.seen().joinToString(" · "))
        assertTrue("slow $millis: twice", copies <= 1)
        if (sent.result == "done") assertEquals(1, copies)
        if (sent.result !in listOf("done", "sent")) assertEquals("slow $millis: ${sent.result}, and it went", 0, copies)
        baikal.items("note").filter { it.summary == line }.forEach { baikal.delete(it.href) }
    }

    /** The door writes as Baikal is, then Annulla while Baikal answers [millis] later. */
    private fun slowUnnote(millis: Int) {
        val text = "Prova lenta $millis: togliere la nota"
        val house = house()
        val sent = note(house, noteList, text)
        val undo = sent.undo
        if (undo == null) {
            report.say("  Annulla con Baïkal ${millis / 1000} s più lento: la nota non ha dato Annulla (${sent.result}), niente da provare")
            baikal.items("note").filter { it.summary == line(text) }.forEach { baikal.delete(it.href) }
            return
        }
        val uid = baikal.items("note").single { it.summary == line(text) }.uid!!
        val start = System.nanoTime()
        slow.delay(millis)
        val out: Noted
        val shown: Long?
        try {
            out = unnote(house, undo)
            shown = until(90_000) { uid !in ha.items(noteList.id) }?.let { (System.nanoTime() - start) / 1_000_000 }
        } finally {
            slow.delay(0)
        }
        val gone = baikal.items("note").none { it.uid == uid }
        report.say(
            "  Annulla con Baïkal ${millis / 1000} s più lento: ${out.result} in ${out.millis} ms; sul server " +
                "${if (gone) "non c'è più" else "c'è ancora"}; in Home Assistant tolta ${shown?.let { "a $it ms dal tocco" } ?: "non ancora dopo 90 s"}. " +
                "La riga: ${rowOut(out.result, noteList.title)}",
        )
        if (out.result == "done") assertTrue(baikal.items("note").none { it.uid == uid })
        baikal.items("note").filter { it.uid == uid }.forEach { baikal.delete(it.href) }
    }

    @Test
    fun d1_slow() {
        report.say("5. Baïkal lento (ogni risposta arriva tanto dopo, quando Baïkal ha già fatto)")
        seenToo = true
        listOf(2_000, 3_000, 6_000, 12_000).forEach { slowNote(it) }
        slowNote(4_000, "REPORT")
        seenToo = false
        listOf(2_000, 3_000, 6_000, 12_000).forEach { slowUnnote(it) }
    }

    @Test
    fun d2_off() {
        report.say("5. Baïkal spento (nessuno risponde alla sua porta)")
        val text = "Prova spenta: comprare il latte"
        val first = house()
        slow.down()
        val sent = try {
            note(first, noteList, text)
        } finally {
            Thread.sleep(3_000)
            slow.up()
        }
        val copies = baikal.items("note").count { it.summary == line(text) }
        report.say("  una nota: ${sent.result} in ${sent.millis} ms; sul server $copies. La riga: ${row(sent.result, noteList.title)}")
        assertEquals("off: written", 0, copies)
        val touch = note(first, noteList, text)
        report.say("  riacceso, un altro tocco sulla stessa riga: ${touch.result} in ${touch.millis} ms. La riga: ${row(touch.result, noteList.title)}")
        val again = note(house(), noteList, text)
        report.say("  riacceso, la stessa nota (un'altra Plancia, o dopo un minuto): ${again.result} in ${again.millis} ms; sul server ${baikal.items("note").count { it.summary == line(text) }}")

        val house = house()
        val other = "Prova spenta: togliere la nota"
        val written = note(house, noteList, other)
        val undo = written.undo
        if (undo != null) {
            val uid = baikal.items("note").single { it.summary == line(other) }.uid!!
            slow.down()
            val out = try {
                unnote(house, undo)
            } finally {
                Thread.sleep(3_000)
                slow.up()
            }
            val still = baikal.items("note").any { it.uid == uid }
            report.say("  Annulla a Baïkal spento: ${out.result} in ${out.millis} ms; sul server ${if (still) "c'è ancora" else "non c'è più"}. La riga: ${rowOut(out.result, noteList.title)}")
            if (out.result == "done") assertTrue(!still)
            val retry = unnote(house, undo)
            report.say("  riacceso, di nuovo Annulla: ${retry.result} in ${retry.millis} ms; sul server ${if (baikal.items("note").any { it.uid == uid }) "c'è ancora" else "non c'è più"}")
        } else {
            report.say("  la nota per Annulla: ${written.result}, senza Annulla")
        }
        baikal.items("note").filter { it.summary == line(text) || it.summary == line(other) }.forEach { baikal.delete(it.href) }
    }

    @Test
    fun e1_event() {
        report.say("6. Un impegno da Home Assistant (calendar.create_event), come lo vede Baïkal")
        listOf(
            Triple("calendar.impegni", "impegni", mapOf("summary" to "Dentista (prova)", "start_date_time" to "2027-01-12 15:00:00", "end_date_time" to "2027-01-12 16:00:00")),
            Triple("calendar.impegni", "impegni", mapOf("summary" to "Ferie in montagna (prova)", "start_date" to "2027-01-20", "end_date" to "2027-01-24")),
            Triple("calendar.default_calendar", "default", mapOf("summary" to "Cena con Giulia (prova)", "start_date_time" to "2027-01-15 20:30:00", "end_date_time" to "2027-01-15 22:30:00")),
        ).forEach { (entity, calendar, data) ->
            val before = baikal.token(calendar)
            val start = System.nanoTime()
            val answer = ha.service("calendar", "create_event", entity, data)
            val millis = (System.nanoTime() - start) / 1_000_000
            val after = baikal.token(calendar)
            val found = baikal.items(calendar, "VEVENT", "20270101T000000Z", "20270201T000000Z").filter { it.summary == data["summary"] }
            report.say(
                "  ${data["summary"]} in $entity: ${if (answer["success"] == true) "fatto" else "no (${(answer["error"] as? Map<*, *>)?.get("code")})"} in $millis ms; " +
                    "su Baïkal ${found.size}, il segno del calendario ${if (before != after) "è cambiato" else "è lo stesso"}: " +
                    found.firstOrNull()?.lines?.filter { it.startsWith("DTSTART") || it.startsWith("DTEND") || it.startsWith("SUMMARY") }?.joinToString(" | ").orEmpty(),
            )
            found.forEach { baikal.delete(it.href) }
        }
    }

    @Test
    fun f1_logs() {
        val texts = TEXTS.map { line(it.second) } + listOf("chiamare il tecnico", "comprare il latte", "togliere la nota")
        val told = phone.log.filter { entry -> texts.any { it.isNotBlank() && entry.contains(it) } }
        report.say("Nel log della porta: ${phone.log.size} righe, ${phone.log.distinct().size} diverse: ${phone.log.distinct().joinToString(" · ")}")
        assertTrue("the log of the door has the words of a note", told.isEmpty())
    }

    companion object {
        private fun env(name: String) = System.getenv(name) ?: error("$name is missing")

        private lateinit var phone: JvmPhone
        private lateinit var ha: Ha
        private lateinit var baikal: Baikal
        private lateinit var slow: Slow
        private lateinit var report: Findings
        private lateinit var noteList: Listed
        private lateinit var localList: Listed
        private lateinit var shoppingList: Listed
        private lateinit var defaultList: Listed
        private lateinit var manyList: Listed

        /** A Plancia just started, with the door on, http allowed, and the notes allowed: nothing kept from another. */
        private fun house(): House {
            val dir = Files.createTempDirectory("plancia").toFile()
            return House(phone, Shelf(File(dir, "cache"), File(dir, "keep"))).apply {
                setOn(true)
                setPlain(true)
                setWrites(true)
            }
        }

        /** The words of the notes: what a person may type, and what can trip up iCalendar on the way. */
        val TEXTS: List<Pair<String, String>> = listOf(
            "corta" to "Comprare il pane",
            "200 segni" to ("Ricordarsi di chiamare il tecnico della caldaia per la revisione annuale, chiedere il preventivo per il " +
                "bruciatore nuovo, controllare la garanzia e fissare l'appuntamento entro la fine di gennaio, poi dirlo a Marta e ").take(200),
            "accenti" to "Perché è già lì: caffè, città, più, Niccolò e ÀÈÌÒÙ",
            "emoji" to "Torta 🎂 per la festa 🎉 di Lucia 👩‍👩‍👧 e bandiera 🇮🇹",
            "virgolette" to "Dire a Marco \"ci vediamo alle 8\", poi 'domani' e «sabato» “forse”",
            "cancelletto" to "# spesa: latte #urgente ##due",
            "due punti" to "Nota: ore 18:30; vino, pane e formaggio\\ portare",
            "accenti scomposti" to Normalizer.normalize("Perché la città è più bella", Normalizer.Form.NFD),
            "a capo" to "  prima riga\nseconda riga\r\nterza\tquarta  ",
            "finte righe" to "SUMMARY:finto\nSTATUS:COMPLETED\nEND:VTODO",
            "200 con emoji" to ("àèìòù🎂".repeat(40)).take(200),
        )

        @JvmStatic
        @BeforeClass
        fun open() {
            val folder = File(env("HOUSE_FOLDER"))
            report = Findings(File(env("HOUSE_REPORT")))
            val address = env("HOUSE_HA")
            val token = File(folder, "token").readText().trim()
            phone = JvmPhone(address, token)
            ha = Ha(address, token)
            baikal = Baikal(env("HOUSE_BAIKAL"), env("HOUSE_USER"), File(folder, "password").readText().trim())
            slow = Slow(env("HOUSE_SLOW"))
            slow.up()
            slow.delay(0)
            // The lists as the door gives them, once Home Assistant has all of them.
            var lists = emptyList<Pair<String, String>>()
            for (i in 0 until 60) {
                val answer = house().lists()
                @Suppress("UNCHECKED_CAST")
                lists = ((answer["ids"] as Array<String>?).orEmpty()).zip((answer["titles"] as Array<String>?).orEmpty())
                if (lists.size >= 6) break
                Thread.sleep(2_000)
            }
            fun find(id: String, calendar: String?) = Listed(id, lists.single { it.first == id }.second, calendar)
            noteList = find("todo.note", "note")
            localList = find("todo.elenco_locale", null)
            shoppingList = find("todo.shopping_list", null)
            defaultList = find("todo.default_calendar", "default")
            manyList = find("todo.cose_da_fare", "cose-da-fare")
            slow.seen()
        }

        @JvmStatic
        @AfterClass
        fun close() {
            if (::slow.isInitialized) {
                slow.up()
                slow.delay(0)
            }
            if (::ha.isInitialized) ha.close()
        }
    }
}
