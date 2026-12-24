package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.AppKind
import io.github.sirionero.myglass.search.Fit
import io.github.sirionero.myglass.search.Name
import io.github.sirionero.myglass.search.Named
import io.github.sirionero.myglass.search.Often
import io.github.sirionero.myglass.search.Wanted
import io.github.sirionero.myglass.search.find
import io.github.sirionero.myglass.search.most
import io.github.sirionero.myglass.search.opened
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    /** The apps of an Italian phone, as they are called there, in English, and for what they are. */
    private val apps = listOf(
        app("Agenda", kinds = listOf(AppKind.Calendar)),
        app("Calcolatrice", "Calculator", AppKind.Calculator),
        app("Calendario", "Calendar", AppKind.Calendar),
        app("Camera", kinds = listOf(AppKind.Camera)),
        app("Chat", kinds = listOf(AppKind.Social)),
        app("F-Droid", kinds = listOf(AppKind.Store)),
        app("File", "Files", AppKind.Files),
        app("Galleria", "Gallery", AppKind.Image),
        app("Gmail", kinds = listOf(AppKind.Mail)),
        app("Google Maps", kinds = listOf(AppKind.Maps)),
        app("Impostazioni", "Settings"),
        app("Messaggi", "Messages", AppKind.Messages),
        app("Meteo", "Weather", AppKind.Weather),
        app("Organic Maps", kinds = listOf(AppKind.Maps)),
        app("Orologio", "Clock", AppKind.Clock),
        app("Perché no?"),
        app("PosteID"),
        app("Signal", kinds = listOf(AppKind.Messages)),
        app("Spotify", kinds = listOf(AppKind.Audio)),
        app("Telefono", "Phone", AppKind.Phone),
        app("Vanadium", kinds = listOf(AppKind.Browser)),
        app("WhatsApp", kinds = listOf(AppKind.Social)),
        app("WhatsApp Business", kinds = listOf(AppKind.Social)),
        app("YouTube", kinds = listOf(AppKind.Video)),
        app("YouTube Music", kinds = listOf(AppKind.Audio)),
    )

    private fun app(name: String, english: String? = null, vararg kind: AppKind, kinds: List<AppKind> = kind.toList()) =
        Named(name, name, listOfNotNull(english), kinds.flatMap { it.words })

    private fun find(typed: String, opened: Map<String, Double> = emptyMap()) = apps.find(Wanted(typed), guess = true) { opened[it] ?: 0.0 }
    private fun fit(typed: String, name: String) = Name(name).find(Wanted(typed), forgiving = true)

    @Test
    fun `the start of any word finds a name`() {
        assertEquals(listOf("Google Maps", "Organic Maps"), find("map"))
        assertEquals(listOf("Google Maps"), find("goo ma"))
        // The last one is Settings in English.
        assertEquals(listOf("Signal", "Spotify", "Impostazioni"), find("s"))
        assertEquals(listOf("F-Droid"), find("droid"))
        assertEquals(listOf("F-Droid"), find("fdroid"))
    }

    @Test
    fun `accents, capitals, signs and spaces don't count`() {
        for (typed in listOf("perche", "PERCHÉ", "perchè no", "perche' no")) assertEquals(listOf("Perché no?"), find(typed))
        assertEquals(listOf("YouTube", "YouTube Music"), find("you tube"))
        assertEquals("WhatsApp", find("whats app").first())
        assertTrue(find("  ").isEmpty())
        assertTrue(find("?!").isEmpty())
    }

    @Test
    fun `a text that was pasted is looked for by its beginning`() {
        val text = "Il testo che qualcuno ha copiato da una pagina, parola per parola. ".repeat(500)
        val wanted = Wanted(text)
        assertEquals(text, wanted.typed)
        assertEquals(Wanted(text.take(200)).words, wanted.words)
        assertEquals(Fit.Start, Name(text.take(300)).find(wanted))
        assertTrue(find(text).isEmpty())
    }

    @Test
    fun `the first letters of more words find a name`() {
        assertEquals(listOf("Gmail", "Google Maps"), find("gm"))
        assertEquals(listOf("Google Maps"), find("gmap"))
        assertEquals(listOf("YouTube Music"), find("ytm"))
        assertEquals(listOf("YouTube", "YouTube Music"), find("yt"))
        assertEquals(listOf("WhatsApp Business"), find("wab"))
        // One letter is not the start of two words.
        assertEquals(Fit.Start, fit("g", "Google Maps"))
        assertNull(fit("gz", "Google Maps"))
    }

    @Test
    fun `one mistake is forgiven from four letters up`() {
        assertEquals(listOf("Spotify"), find("spotfy"))
        assertEquals(listOf("Calcolatrice"), find("calcolatirce"))
        assertEquals(listOf("Spotify"), find("spotyfy"))
        assertEquals(listOf("Spotify"), find("sspotify"))
        assertEquals(listOf("WhatsApp", "WhatsApp Business"), find("watsapp"))
        assertEquals(listOf("Telefono"), find("telfono"))
        assertEquals(listOf("Google Maps"), find("google mpas"))
        // Two mistakes, or three letters, are another word.
        assertTrue(find("spttfy").isEmpty())
        assertTrue(find("spp").isEmpty())
    }

    @Test
    fun `a mistake is looked for only when nothing else is found`() {
        // "calc" is one letter away from "cale".
        assertEquals(listOf("Calcolatrice"), find("calc"))
        assertEquals(Fit.Almost, fit("calc", "Calendario"))
    }

    @Test
    fun `the little words count only while something has them`() {
        assertEquals(listOf("Calcolatrice"), find("la calcolatrice"))
        assertEquals(listOf("Google Maps", "Organic Maps"), find("the maps"))
        assertEquals(listOf("Perché no?"), find("perche no"))
        // The last one may be on its way to be another word.
        assertEquals(listOf("calendario", "de"), Wanted("calendario de").telling.words)
        assertEquals(listOf("calendario", "scuola"), Wanted("calendario della scuola").telling.words)
        assertEquals(listOf("di", "la"), Wanted("di la").telling.words)
        assertTrue(find("calcolatrice di").isEmpty())
    }

    @Test
    fun `in a long list nothing is guessed`() {
        val names = listOf("Anna De Luca", "Cesare Bianchi", "Giovanni Rossi", "Luca Verdi", "Pascale Neri", "Rossana Costa", "Centro delle notifiche", "To Do")
        val list = names.map { Named(it, it) }
        fun of(typed: String) = list.find(Wanted(typed))
        // Not by the middle of a word, nor by first letters, nor by a start that is only alike.
        for (typed in listOf("cal", "gr", "adl", "casa", "rosa", "roso", "giovana", "note", "del", "de")) assertEquals(typed, emptyList<String>(), of(typed))
        assertEquals(listOf("Giovanni Rossi"), of("giovani"))
        assertEquals(listOf("Giovanni Rossi"), of("rosis giovanni"))
        assertEquals(listOf("Luca Verdi", "Anna De Luca"), of("luca"))
        assertEquals(listOf("Anna De Luca"), of("de luca"))
        assertEquals(listOf("Centro delle notifiche"), of("notif"))
        assertEquals(listOf("Centro delle notifiche"), of("centro notifiche"))
        assertEquals(listOf("Centro delle notifiche"), of("centro di notifiche"))
        // A little word is still the start of a name.
        assertEquals(listOf("To Do"), of("to"))
    }

    @Test
    fun `an app is found by its name in English and by what it is for`() {
        assertEquals(listOf("Impostazioni"), find("settings"))
        assertEquals(listOf("Calcolatrice"), find("calculator"))
        assertEquals(listOf("Spotify", "YouTube Music"), find("musica"))
        assertEquals(listOf("Google Maps", "Organic Maps"), find("mappe"))
        assertEquals(listOf("Camera", "Galleria"), find("foto"))
        for (typed in listOf("qr", "qr code", "codice qr")) assertEquals(typed, listOf("Camera"), find(typed))
        assertEquals(listOf("Orologio"), find("sveglia"))
        assertEquals(listOf("Vanadium"), find("internet"))
    }

    @Test
    fun `its own name comes before the English one, and that before what it is for`() {
        // The music of YouTube Music is in its name, and Spotify is only for that.
        assertEquals(listOf("YouTube Music", "Spotify"), find("music"))
        assertEquals("Meteo", find("weather").single())
        assertEquals(listOf("Messaggi", "Signal"), find("messag"))
        // The whole name comes first, whatever is opened more.
        assertEquals("WhatsApp", find("whatsapp", mapOf("WhatsApp Business" to 9.0)).first())
        assertEquals(Fit.Whole, fit("whatsapp", "WhatsApp"))
        assertEquals(Fit.Whole, fit("whats app", "WhatsApp"))
    }

    @Test
    fun `among names as good as each other the app that is opened more comes first`() {
        assertEquals(listOf("Calendario", "Calcolatrice"), find("cal", mapOf("Calendario" to 3.0, "Calcolatrice" to 1.0)).take(2))
        assertEquals(listOf("Calcolatrice", "Calendario"), find("cal", mapOf("Calendario" to 1.0, "Calcolatrice" to 3.0)).take(2))
        // Not only the first word counts: whoever opens Organic Maps every day finds it first.
        assertEquals("Organic Maps", find("maps", mapOf("Organic Maps" to 5.0)).first())
        // Without a preference the shorter name, and last those that are only for that: the calendar and the calls.
        assertEquals(listOf("Calendario", "Calcolatrice", "Agenda", "Telefono"), find("cal"))
    }

    @Test
    fun `the letters inside a name find it last`() {
        assertEquals(listOf("Telefono"), find("fono"))
        assertEquals(Fit.Inside, fit("fono", "Telefono"))
        // Two letters are inside too many names.
        assertNull(fit("fo", "Telefono"))
        assertEquals("PosteID", find("steid").single())
    }

    @Test
    fun `what is inside an app is found with the name of the app too`() {
        val actions = listOf(
            Named("mum", "Mum", inside = "WhatsApp"),
            Named("mum in Signal", "Mum", inside = "Signal"),
            Named("tab", "New incognito tab", inside = "Vanadium"),
        )
        fun of(typed: String) = actions.find(Wanted(typed))
        assertEquals(listOf("mum", "mum in Signal"), of("mum"))
        assertEquals(listOf("mum"), of("mum what"))
        assertEquals(listOf("mum in Signal"), of("signal mum"))
        assertEquals(listOf("tab"), of("incognito"))
        assertEquals(listOf("tab"), of("vanadium incognito"))
        // The app alone does not bring all it can do.
        assertTrue(of("whatsapp").isEmpty())
        assertTrue(of("vanadium").isEmpty())
    }

    @Test
    fun `an app opened today comes before one that was opened more last summer`() {
        val day = 24 * 3600 * 1000L
        var count = emptyMap<String, Often>()
        repeat(20) { count = count.opened("old", it * day) }
        val now = 200 * day
        repeat(2) { count = count.opened("new", now) }
        assertEquals(listOf("new", "old"), count.most(4, now) { true })
        assertEquals(listOf("old"), count.most(4, now) { it != "new" })
        assertEquals(listOf("new"), count.most(1, now) { true })
        // What was counted is worth half after a week.
        assertEquals(1.0, count.getValue("new").now(now + 7 * day), 1e-9)
        // And not more, if the clock goes back.
        assertEquals(2.0, count.getValue("new").now(now - 30 * day), 1e-9)
    }

    @Test
    fun `the count does not grow forever`() {
        var count = emptyMap<String, Often>()
        repeat(400) { count = count.opened("app$it", it * 1000L) }
        assertTrue(count.size <= 300)
        assertTrue("app399" in count)
        assertFalse("app0" in count)
    }
}
