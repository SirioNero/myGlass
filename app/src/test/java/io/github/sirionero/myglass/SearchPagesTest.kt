package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Named
import io.github.sirionero.myglass.search.PhonePage
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.find
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The pages of Android's settings, as people call them. */
class SearchPagesTest {
    private val names = R.string::class.java.fields.filter { it.type == Int::class.java }.associate { it.getInt(null) to it.name }
    private fun texts(folder: String) = Regex("""<string name="(\w+)">(.*?)</string>""").findAll(File("src/main/res/$folder/strings.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }
    private val both = listOf(texts("values"), texts("values-it"))
    private fun PhonePage.title(texts: Map<String, String>) = texts.getValue(names.getValue(title))

    /** As Context.phonePages gives them, on a phone that has all the pages and speaks the language of [texts]. */
    private fun pages(texts: Map<String, String>) = PhonePage.entries.map { page -> Named(page, page.title(texts), both.map { page.title(it) } - page.title(texts), page.words) }
    private val english = pages(both[0])
    private val italian = pages(both[1])

    private fun List<Named<PhonePage>>.first(typed: String) = find(Wanted(typed)).firstOrNull()

    @Test
    fun `a page is found by its name`() {
        for (page in PhonePage.entries) {
            for (texts in both) assertEquals(page, pages(texts).first(page.title(texts)))
        }
    }

    @Test
    fun `and as people call it, in both languages whatever the phone speaks`() {
        val pages = mapOf(
            PhonePage.Wifi to listOf("wifi", "wi-fi", "wireless"),
            PhonePage.Network to listOf("rete", "internet"),
            PhonePage.Bluetooth to listOf("blue", "blutooth", "cuffie", "headphones"),
            PhonePage.Airplane to listOf("aereo", "flight mode", "airplane"),
            PhonePage.Sims to listOf("sim", "dati mobili", "mobile data", "5g"),
            PhonePage.Hotspot to listOf("hotspot", "tethering"),
            PhonePage.Display to listOf("schermo", "display"),
            PhonePage.DarkTheme to listOf("tema scuro", "dark mode"),
            PhonePage.TextSize to listOf("caratteri", "font", "testo grande"),
            PhonePage.Sound to listOf("suoneria", "volume", "ringtone"),
            PhonePage.DoNotDisturb to listOf("non disturbare", "disturb", "silenzia"),
            PhonePage.Notifications to listOf("notifiche", "notifications"),
            PhonePage.DefaultApps to listOf("app predefinite", "default browser"),
            PhonePage.Battery to listOf("batteria", "battery", "bateria"),
            PhonePage.Storage to listOf("spazio", "memoria", "storage"),
            PhonePage.Location to listOf("posizione", "gps", "location"),
            PhonePage.Security to listOf("sicurezza", "pin"),
            PhonePage.Fingerprint to listOf("impronta", "fingerprint"),
            PhonePage.Languages to listOf("lingua", "language"),
            PhonePage.Keyboards to listOf("tastiera", "keyboard"),
            PhonePage.DateTime to listOf("data e ora", "fuso orario", "time zone"),
            PhonePage.Updates to listOf("aggiornamenti", "update"),
            PhonePage.Developer to listOf("sviluppatore", "developer"),
        )
        for ((page, words) in pages) for (typed in words) for (phone in listOf(english, italian)) assertEquals(typed, page, phone.first(typed))
    }

    @Test
    fun `nothing is found for what is no page`() {
        val typed = "zz, pizza, calcolatrice, cal, rosa, casa, note, atac, inps, uber, teams, anna, passi, spese, foto, contatti, word, son, ata, del, mare"
        for (one in typed.split(", ") + "") assertEquals(one, emptyList<PhonePage>(), italian.find(Wanted(one)))
    }

    @Test
    fun `no two pages have the same name, nor open the same`() {
        for (texts in both) assertEquals(PhonePage.entries.size, PhonePage.entries.distinctBy { it.title(texts) }.size)
        assertEquals(PhonePage.entries.size, PhonePage.entries.distinctBy { it.action }.size)
    }
}
