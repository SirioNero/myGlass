package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.shown
import io.github.sirionero.myglass.search.writtenIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.Locale

/**
 * The four sentences of the head of the voice (search/Errand.kt) as people say them, and as a voice writes them: Whisper, myCar and
 * Home Assistant in the trials of design-1.0-voice.md, with their capitals, their final signs and their mistakes; and as a hand types
 * them, without accents or apostrophes. Fifty and more for each, then what looks like one and is not. On Monday 28 December 2026, at
 * ten in the evening in Rome; the names are made up.
 */
class ErrandPhrasesTest {
    private fun check(phrases: List<Pair<String, String>>, least: Int = 50) {
        assertTrue("${phrases.size}", phrases.size >= least)
        val wrong = phrases.mapNotNull { (typed, wanted) -> errandAt(typed).said().takeIf { it != wanted }?.let { "«$typed»: $it, not $wanted" } }
        assertEquals(wrong.joinToString("\n"), 0, wrong.size)
    }

    @Test
    fun `where X, fifty ways`() = check(
        listOf(
            "dov'è Anna" to "where Anna", "Dov'è Anna?" to "where Anna", "dov’è Anna Rossi" to "where Anna Rossi", "dove è Luca" to "where Luca",
            "Dove Anna?" to "where Anna", "dove si trova Luca" to "where Luca", "dove sta la nonna" to "where nonna", "where is Anna" to "where Anna",
            "Where's Luca?" to "where Luca", "where is grandma" to "where grandma", "Dov'è il nonno?" to "where nonno", "dov'è mamma" to "where mamma",
            "Dov'è papà?" to "where papà", "Dov'è Marco Bianchi?" to "where Marco Bianchi", "dove sta il gatto" to "where gatto",
            "dove si trova la mamma" to "where mamma", "where is Mom" to "where Mom", "where's dad" to "where dad", "Where is Sara?" to "where Sara",
            "where is the kid" to "where kid", "Dov'è Chiara." to "where Chiara", "DOV'È ANNA" to "where ANNA", "dov e Anna" to "where Anna",
            "dove e Luca" to "where Luca", "dov'e Luca" to "where Luca", "dove Luca" to "where Luca", "Dove si trova Paolo?" to "where Paolo",
            "dove sta Francesca" to "where Francesca", "where's Anna Rossi" to "where Anna Rossi", "per favore dov'è Anna" to "where Anna",
            "dov'è Anna per favore" to "where Anna", "Dov'è Luca, grazie." to "where Luca", "where is Anna please" to "where Anna",
            "please where is Luca" to "where Luca", "Dove sta Giorgio?" to "where Giorgio", "dove si trova la zia" to "where zia",
            "dov'è lo zio" to "where zio", "Where is Grandpa?" to "where Grandpa", "dov'è la Giulia" to "where Giulia", "dov'è il Marco" to "where Marco",
            "Dov'è Anna!?" to "where Anna", "«Dov'è Anna?»" to "where Anna", "dov'è Anna..." to "where Anna", "Dov è Anna" to "where Anna",
            "dov'é Anna" to "where Anna", "Where s Luca" to "where Luca", "dove sta Martina" to "where Martina", "dove si trova Lorenzo" to "where Lorenzo",
            "dov'è Elena?" to "where Elena", "Dove Elena." to "where Elena", "where's Mum" to "where Mum", "Dov'è la nonna Maria?" to "where nonna Maria",
            "dove sta lo zio Pino" to "where zio Pino", "Dove si trova Anna adesso?" to "where Anna adesso",
            // As Whisper and myCar wrote it, with a made-up name.
            "Dov'è Ada?" to "where Ada", "Dove Ada?" to "where Ada", "Dove Adda?" to "where Adda",
        ),
    )

    @Test
    fun `a verb of the house, fifty ways`() = check(
        listOf(
            "accendi la luce in cucina" to "On luce in cucina", "Accendi la luce in cucina." to "On luce in cucina", "spegni la plafoniera" to "Off plafoniera",
            "spegni le luci del soggiorno" to "Off luci del soggiorno", "apri le tapparelle in sala" to "Open tapparelle in sala", "chiudi la tenda" to "Close tenda",
            "apri Spotify" to "Open Spotify", "apri il wifi" to "Open wifi", "turn on the kitchen light" to "On kitchen light", "turn the porch light off" to "Off porch light",
            "accendere la luce" to "On luce", "spegnere il condizionatore" to "Off condizionatore", "aprire il garage" to "Open garage", "chiudere le persiane" to "Close persiane",
            "switch on the lamp" to "On lamp", "switch off the TV" to "Off TV", "turn off the lights" to "Off lights", "open the blinds" to "Open blinds",
            "close the curtains" to "Close curtains", "switch the fan on" to "On fan", "turn the heating on" to "On heating", "Accendi la TV." to "On TV",
            "spegni tutto" to "Off tutto", "accendi la lampada del salotto" to "On lampada del salotto", "Spegni la luce della camera." to "Off luce della camera",
            "apri la porta" to "Open porta", "chiudi il cancello" to "Close cancello", "apri le impostazioni" to "Open impostazioni", "apri WhatsApp" to "Open WhatsApp",
            "Apri Telegram." to "Open Telegram", "open Settings" to "Open Settings", "open Firefox" to "Open Firefox", "accendi il ventilatore" to "On ventilatore",
            "spegni la presa" to "Off presa", "accendi la stufa" to "On stufa", "spegni il riscaldamento" to "Off riscaldamento", "per favore accendi la luce" to "On luce",
            "accendi la luce per favore" to "On luce", "spegni la luce, grazie" to "Off luce", "please turn on the light" to "On light",
            "turn off the light please" to "Off light", "ACCENDI LA LUCE" to "On LUCE", "accendi luce cucina" to "On luce cucina", "spegni luci" to "Off luci",
            "Apri la finestra della cucina." to "Open finestra della cucina", "chiudi la serranda" to "Close serranda", "apri il bluetooth" to "Open bluetooth",
            "apri la fotocamera" to "Open fotocamera", "close the garage door" to "Close garage door", "open the front door" to "Open front door",
            "turn on the living room lights" to "On living room lights", "switch off the kitchen light" to "Off kitchen light", "accendi l'abat-jour" to "On abat-jour",
            "spegni l'albero di Natale" to "Off albero di Natale", "Accendi la luce in cucina!" to "On luce in cucina", "Spegni la luce in camera da letto" to "Off luce in camera da letto",
            // As Whisper and myCar wrote it; espeak's «A gente a ucce in cucchia.» is nothing.
            "Accendi la luce in cucina?" to "On luce in cucina",
        ),
    )

    @Test
    fun `a timer, fifty ways`() = check(
        listOf(
            "timer di 10 minuti" to "timer 600", "attiva un timer di dieci minuti" to "timer 600", "Attiva un timer di 10 minuti." to "timer 600",
            "imposta un timer da 5 min" to "timer 300", "metti il timer a mezz'ora" to "timer 1800", "timer 1 ora e 20" to "timer 4800", "timer di 90 secondi" to "timer 90",
            "set a timer for 10 minutes" to "timer 600", "set a 5 minute timer" to "timer 300", "timer for half an hour" to "timer 1800",
            "Attiva un timer di dieci minuti." to "timer 600", "avvia un timer di 3 minuti" to "timer 180", "fai partire un timer di 15 minuti" to "timer 900",
            "timer 10 minuti" to "timer 600", "timer da 20 minuti" to "timer 1200", "timer per 25 minuti" to "timer 1500", "metti un timer di un quarto d'ora" to "timer 900",
            "imposta il timer a 45 minuti" to "timer 2700", "timer di un'ora" to "timer 3600", "timer di un'ora e mezza" to "timer 5400", "timer di 2 ore" to "timer 7200",
            "timer 1h30" to "timer 5400", "timer di 1,5 ore" to "timer 5400", "timer di 2 minuti e 30 secondi" to "timer 150", "timer di 30 secondi" to "timer 30",
            "timer di un minuto" to "timer 60", "timer di sessanta secondi" to "timer 60", "timer di novanta minuti" to "timer 5400",
            "timer di tre quarti d'ora" to "timer 2700", "metti un timer di 8 minuti per favore" to "timer 480", "timer di 12 minuti, grazie" to "timer 720",
            "set a timer for 30 seconds" to "timer 30", "set timer for 15 minutes" to "timer 900", "start a timer for 20 minutes" to "timer 1200",
            "start a 10 minute timer" to "timer 600", "set a 2 hour timer" to "timer 7200", "timer for 45 minutes" to "timer 2700",
            "set a timer for an hour and a half" to "timer 5400", "set a timer for ninety seconds" to "timer 90", "timer for 1 hour 30 minutes" to "timer 5400",
            "set a timer for 1 hour and 15 minutes" to "timer 4500", "timer 5 min" to "timer 300", "timer 10 mins" to "timer 600", "timer 2 hrs" to "timer 7200",
            "timer 1 hr" to "timer 3600", "timer 45 secs" to "timer 45", "timer 10 sec" to "timer 10", "TIMER DI 10 MINUTI" to "timer 600", "timer di 24 ore" to "timer 86400",
            "set a timer for a quarter of an hour" to "timer 900", "please set a timer for 5 minutes" to "timer 300", "set a timer for 5 minutes please" to "timer 300",
            "timer di 1 ora, 20 minuti e 30 secondi" to "timer 4830", "timer di cinque minuti" to "timer 300", "timer di venti minuti" to "timer 1200",
            "timer di quaranta minuti" to "timer 2400", "set a timer for ten minutes" to "timer 600", "timer di 10 minuti." to "timer 600", "10 minute timer" to "timer 600",
            "a 10-minute timer" to "timer 600", "imposta un timer di 2 minuti e 30" to "timer 150",
            // How long as it is said, and as a clock writes it.
            "timer di un'ora e un quarto" to "timer 4500", "metti un timer di un'ora e tre quarti" to "timer 6300", "timer di mezzo minuto" to "timer 30",
            "set a timer for an hour and a quarter" to "timer 4500", "set a timer for three quarters of an hour" to "timer 2700",
            "set a timer for half a minute" to "timer 30", "timer 10m" to "timer 600", "timer 2h 30m" to "timer 9000", "timer 1h" to "timer 3600",
            "timer 90s" to "timer 90", "set a timer for 1h 30m" to "timer 5400", "Timer di un quarto d'ora." to "timer 900",
            // Who it is for and whose, between what sets it and its word, as for an alarm.
            "set me a timer for 10 minutes" to "timer 600", "start me a timer for 10 minutes" to "timer 600", "set up a timer for 10 minutes" to "timer 600",
            "set my timer for 10 minutes" to "timer 600", "mettimi un timer di 10 minuti" to "timer 600", "impostami un timer di 5 minuti" to "timer 300",
            "metti il mio timer di 10 minuti" to "timer 600", "avviami un timer di 3 minuti" to "timer 180", "attivami un timer di 20 minuti" to "timer 1200",
            "set me up a timer for 5 minutes" to "timer 300", "start me a 10 minute timer" to "timer 600", "Mettimi un timer di 10 minuti." to "timer 600",
            // As it is asked, with kind words anywhere.
            "Mi metti un timer di 10 minuti?" to "timer 600", "Can you set a timer for 10 minutes?" to "timer 600", "puoi mettere un timer di 5 minuti?" to "timer 300",
            "metti per favore un timer di 10 minuti" to "timer 600",
            // As Whisper, myCar and Home Assistant wrote it.
            "Attiva un timer di 10 minuti." to "timer 600", "attiva un timer di 10 minuti" to "timer 600",
        ),
    )

    @Test
    fun `an alarm, fifty ways`() = check(
        listOf(
            "sveglia alle 7" to "alarm 2026-12-29 07:00", "svegliami alle 7" to "alarm 2026-12-29 07:00", "metti la sveglia alle sette e mezza" to "alarm 2026-12-29 07:30",
            "Metti la sveglia alle sette." to "alarm 2026-12-29 07:00", "sveglia domani alle 6:45" to "alarm 2026-12-29 06:45", "punta la sveglia alle 5" to "alarm 2026-12-29 05:00",
            "sveglia alle 23" to "alarm 2026-12-28 23:00", "svegliami tra 20 minuti" to "alarm 2026-12-28 22:20", "set an alarm for 7am" to "alarm 2026-12-29 07:00",
            "wake me up at 6:30" to "alarm 2026-12-29 06:30", "sveglia alle 6" to "alarm 2026-12-29 06:00", "svegliami alle 6" to "alarm 2026-12-29 06:00",
            "sveglia alle 6:30" to "alarm 2026-12-29 06:30", "sveglia alle 6.30" to "alarm 2026-12-29 06:30", "sveglia alle 7 e un quarto" to "alarm 2026-12-29 07:15",
            "sveglia alle 8 meno un quarto" to "alarm 2026-12-29 07:45", "metti la sveglia alle 6" to "alarm 2026-12-29 06:00", "imposta la sveglia alle 7:15" to "alarm 2026-12-29 07:15",
            "imposta una sveglia per le 6" to "alarm 2026-12-29 06:00", "metti una sveglia alle 5:30" to "alarm 2026-12-29 05:30", "svegliami domani alle 7" to "alarm 2026-12-29 07:00",
            "svegliami alle sei e mezza" to "alarm 2026-12-29 06:30", "sveglia alle sei" to "alarm 2026-12-29 06:00", "Sveglia alle 7, per favore." to "alarm 2026-12-29 07:00",
            "per favore svegliami alle 7" to "alarm 2026-12-29 07:00", "svegliami alle 7 grazie" to "alarm 2026-12-29 07:00", "set an alarm for 6:30 am" to "alarm 2026-12-29 06:30",
            "set alarm at 7" to "alarm 2026-12-29 07:00", "set an alarm at 5am" to "alarm 2026-12-29 05:00", "alarm at 6:30" to "alarm 2026-12-29 06:30",
            "alarm for 7am" to "alarm 2026-12-29 07:00", "wake me up at 7" to "alarm 2026-12-29 07:00", "wake me at 6" to "alarm 2026-12-29 06:00",
            "Wake me up at 7:30." to "alarm 2026-12-29 07:30", "set an alarm for 11pm" to "alarm 2026-12-28 23:00", "set an alarm for tomorrow at 8" to "alarm 2026-12-29 08:00",
            "sveglia domani alle 8" to "alarm 2026-12-29 08:00", "metti la sveglia domani alle 6 e mezza" to "alarm 2026-12-29 06:30", "svegliami alle 5 e 40" to "alarm 2026-12-29 05:40",
            "sveglia alle 22:30" to "alarm 2026-12-28 22:30", "sveglia alle 23:59" to "alarm 2026-12-28 23:59", "svegliami alle 9" to "alarm 2026-12-29 09:00",
            "sveglia alle 10" to "alarm 2026-12-29 10:00", "sveglia alle 11" to "alarm 2026-12-29 11:00", "sveglia alle 13" to "alarm 2026-12-29 13:00",
            "svegliami tra un'ora" to "alarm 2026-12-28 23:00", "svegliami tra mezz'ora" to "alarm 2026-12-28 22:30", "sveglia tra 10 minuti" to "alarm 2026-12-28 22:10",
            "svegliami tra 2 ore" to "alarm 2026-12-29 00:00", "metti la sveglia alle 7 di mattina" to "alarm 2026-12-29 07:00", "sveglia alle 7:00" to "alarm 2026-12-29 07:00",
            "sveglia 7:00" to "alarm 2026-12-29 07:00", "SVEGLIA ALLE 7" to "alarm 2026-12-29 07:00", "Svegliami alle 6:15." to "alarm 2026-12-29 06:15",
            "metti la sveglia per le 7" to "alarm 2026-12-29 07:00", "Puntami la sveglia alle 6." to "alarm 2026-12-29 06:00",
            "sveglia presto domani alle 6" to "alarm 2026-12-29 06:00", "svegliami presto domani alle 6" to "alarm 2026-12-29 06:00",
            "set an alarm early tomorrow at 6" to "alarm 2026-12-29 06:00", "sveglia molto presto domani alle 6" to "alarm 2026-12-29 06:00",
            "svegliami prestissimo domani alle 6" to "alarm 2026-12-29 06:00", "wake me up very early tomorrow at 6" to "alarm 2026-12-29 06:00",
            "metti la sveglia alle 7 grazie" to "alarm 2026-12-29 07:00", "svegliami alle 7, thank you" to "alarm 2026-12-29 07:00",
            // Who it is for and whose, between what sets it and its word.
            "set me an alarm for 7am" to "alarm 2026-12-29 07:00", "set up an alarm at 7" to "alarm 2026-12-29 07:00", "set me up an alarm at 7" to "alarm 2026-12-29 07:00",
            "set my alarm at 7" to "alarm 2026-12-29 07:00", "metti la mia sveglia alle 7" to "alarm 2026-12-29 07:00", "set up alarms at 6" to "alarm 2026-12-29 06:00",
            // «for» after the words of an alarm, as a clock hears it; «per le» as always.
            "set an alarm for 7" to "alarm 2026-12-29 07:00", "Set an alarm for 6:45." to "alarm 2026-12-29 06:45", "wake me up for 7" to "alarm 2026-12-29 07:00",
            "set an alarm for seven thirty" to "alarm 2026-12-29 07:30", "sveglia per le 6 e mezza" to "alarm 2026-12-29 06:30",
            // As it is asked, with kind words anywhere.
            "Mi metti la sveglia alle 7?" to "alarm 2026-12-29 07:00", "Can you set an alarm at 7?" to "alarm 2026-12-29 07:00",
            "Could you wake me up at 6:30?" to "alarm 2026-12-29 06:30", "Mi puoi mettere la sveglia alle sette?" to "alarm 2026-12-29 07:00",
            "Ok, svegliami alle 7." to "alarm 2026-12-29 07:00", "Metti per favore la sveglia alle 6." to "alarm 2026-12-29 06:00",
            "Puoi svegliarci alle 7?" to "alarm 2026-12-29 07:00", "Potresti svegliarci alle 6?" to "alarm 2026-12-29 06:00",
            // As myCar wrote it; Whisper's «Mettilas Vialesete» is nothing.
            "Metti la sveglia alle sette." to "alarm 2026-12-29 07:00",
        ),
    )

    @Test
    fun `as a voice asks them, with what it says before them`() = check(
        listOf(
            // The house: what a voice says before it, «Ehi», «Ok», «Senti», «Allora», «Hey», «So», and how it is asked.
            "Ehi, accendi la luce in cucina" to "On luce in cucina", "Ehi, accendi la luce in cucina." to "On luce in cucina", "Ok, spegni la tv" to "Off tv",
            "Ok, spegni la tv." to "Off tv", "Okay, apri le tapparelle." to "Open tapparelle", "Senti, chiudi la tenda." to "Close tenda",
            "Allora, accendi la lampada del salotto." to "On lampada del salotto", "Dai, spegni tutto." to "Off tutto",
            "Puoi accendere la luce in cucina?" to "On luce in cucina", "Potresti spegnere la luce?" to "Off luce", "Mi puoi accendere la luce?" to "On luce",
            "Mi potresti aprire il garage?" to "Open garage", "Ci puoi spegnere la tv?" to "Off tv", "Mi accendi la luce in cucina?" to "On luce in cucina",
            "Mi spegni la tv?" to "Off tv", "Mi apri la porta?" to "Open porta", "Ci chiudi le persiane?" to "Close persiane", "Ehi, mi accendi la luce?" to "On luce",
            "Puoi per favore spegnere la luce?" to "Off luce", "Hey, turn on the kitchen light" to "On kitchen light", "Hey, turn on the kitchen light." to "On kitchen light",
            "Can you turn off the TV?" to "Off TV", "Could you switch on the lamp?" to "On lamp", "Could you please turn the porch light off?" to "Off porch light",
            "Would you open the blinds?" to "Open blinds", "Ok, close the curtains." to "Close curtains", "So, turn off the lights." to "Off lights",
            // Where somebody is.
            "Senti, dov'è Anna?" to "where Anna", "Sai dov'è Anna?" to "where Anna", "Mi dici dov'è Anna?" to "where Anna", "Dimmi dov'è Anna" to "where Anna",
            "Dimmi dov'è Anna." to "where Anna", "Mi sai dire dove si trova Luca?" to "where Luca", "Sapresti dirmi dov'è la nonna?" to "where nonna",
            "Puoi dirmi dove sta Marco?" to "where Marco", "Ehi, dov'è Sara?" to "where Sara", "Ok, dov'è il gatto?" to "where gatto",
            "Could you tell me where Anna is?" to "where Anna", "Do you know where Anna is?" to "where Anna", "Can you tell me where the kid is?" to "where kid",
            "Tell me where Luca is." to "where Luca", "Do you know where is Anna?" to "where Anna", "Hey, where is Anna?" to "where Anna", "So, where's Luca?" to "where Luca",
            "Ehi, per favore, dov'è Anna?" to "where Anna", "Senti, per favore, mi dici dov'è Anna?" to "where Anna",
            // A timer.
            "Fammi un timer di 10 minuti" to "timer 600", "Fammi un timer di 10 minuti." to "timer 600", "Mi fai un timer di 5 minuti?" to "timer 300",
            "Mi faresti un timer di 3 minuti?" to "timer 180", "Mi metteresti un timer di 10 minuti?" to "timer 600", "Crea un timer di 10 minuti." to "timer 600",
            "Nuovo timer di 10 minuti." to "timer 600", "Vorrei un timer di 10 minuti." to "timer 600", "Allora, timer di 10 minuti." to "timer 600",
            "Ehi, metti un timer di 5 minuti." to "timer 300", "Ok, set a timer for 10 minutes" to "timer 600", "Hey, set a timer for 10 minutes." to "timer 600",
            "I need a timer for 10 minutes" to "timer 600", "I'd like a timer for 5 minutes." to "timer 300", "Can I get a timer for 10 minutes?" to "timer 600",
            "Make a timer for 10 minutes." to "timer 600", "New timer for 10 minutes." to "timer 600", "No, timer di 10 minuti." to "timer 600",
            // An alarm.
            "Mi metti la sveglia alle 7?" to "alarm 2026-12-29 07:00", "Mettimi la sveglia alle 7" to "alarm 2026-12-29 07:00", "Vorrei una sveglia alle 7" to "alarm 2026-12-29 07:00",
            "Svegliami alle 7, per favore." to "alarm 2026-12-29 07:00", "Mi serve una sveglia alle 7." to "alarm 2026-12-29 07:00", "Voglio la sveglia alle 7." to "alarm 2026-12-29 07:00",
            "Wake me up at 7, please." to "alarm 2026-12-29 07:00", "I need an alarm at 7" to "alarm 2026-12-29 07:00", "I'd like an alarm at 7" to "alarm 2026-12-29 07:00",
            "Can I get an alarm at 7?" to "alarm 2026-12-29 07:00", "Ci fai una sveglia nuova alle 6?" to "alarm 2026-12-29 06:00",
            "Mi faresti una sveglia nuova alle 6?" to "alarm 2026-12-29 06:00", "Ci faresti una sveglia nuova alle 6?" to "alarm 2026-12-29 06:00",
            // With no verb, after a sign.
            "Sì, sveglia alle 7." to "alarm 2026-12-29 07:00", "No, sveglia alle 7." to "alarm 2026-12-29 07:00", "Allora, la sveglia alle 7." to "alarm 2026-12-29 07:00",
            "Hey, alarm at 7." to "alarm 2026-12-29 07:00", "Ok, allora, sveglia alle 7." to "alarm 2026-12-29 07:00",
            // Or after what is said for kindness, which is no word of what is said: it keeps them apart as a sign does.
            "Sì grazie sveglia alle 7" to "alarm 2026-12-29 07:00", "Ehi per favore sveglia alle 7" to "alarm 2026-12-29 07:00",
            "Hey please alarm at 7" to "alarm 2026-12-29 07:00", "Sì grazie timer di 10 minuti" to "timer 600",
        ),
    )

    @Test
    fun `an alarm asked as the reviews of the clock asked it`() = check(
        listOf(
            // With a word before and a piece after, as a voice says it.
            "Allora, svegliami alle 7." to "alarm 2026-12-29 07:00", "Ehi, svegliami alle 7." to "alarm 2026-12-29 07:00", "Senti, svegliami alle 7." to "alarm 2026-12-29 07:00",
            "Dai, svegliami alle 7." to "alarm 2026-12-29 07:00", "Va bene, svegliami alle 7." to "alarm 2026-12-29 07:00", "Ok allora svegliami alle 7." to "alarm 2026-12-29 07:00",
            "No, svegliami alle 8." to "alarm 2026-12-29 08:00", "Allora, svegliami domani alle 7." to "alarm 2026-12-29 07:00",
            "Svegliami alle 7, va bene?" to "alarm 2026-12-29 07:00", "Svegliami alle 7 allora." to "alarm 2026-12-29 07:00", "Hey, wake me up at 7." to "alarm 2026-12-29 07:00",
            "So, wake me up at 7." to "alarm 2026-12-29 07:00", "Well, wake me up at 7." to "alarm 2026-12-29 07:00", "Alright, wake me up at 7." to "alarm 2026-12-29 07:00",
            "Um, set an alarm for 7." to "alarm 2026-12-29 07:00", "Yes, set an alarm for 7." to "alarm 2026-12-29 07:00",
            // Asked of who wakes, and as it would be.
            "Mi svegli alle 7?" to "alarm 2026-12-29 07:00", "Ci svegli alle 7?" to "alarm 2026-12-29 07:00", "Mi metteresti la sveglia alle 7?" to "alarm 2026-12-29 07:00",
            "Mi imposteresti una sveglia alle 7?" to "alarm 2026-12-29 07:00", "Mi faresti la sveglia alle 7?" to "alarm 2026-12-29 07:00",
            "Mi sveglieresti alle 7?" to "alarm 2026-12-29 07:00", "Ci sveglieresti alle 6?" to "alarm 2026-12-29 06:00", "Mi fai la sveglia alle 7?" to "alarm 2026-12-29 07:00",
            "Metteresti la sveglia alle 7?" to "alarm 2026-12-29 07:00",
            // With another verb, or new.
            "Nuova sveglia alle 7." to "alarm 2026-12-29 07:00", "Crea una sveglia alle 7." to "alarm 2026-12-29 07:00", "Aggiungi una sveglia alle 7." to "alarm 2026-12-29 07:00",
            "Fissa la sveglia alle 7." to "alarm 2026-12-29 07:00", "Fammi la sveglia alle 7." to "alarm 2026-12-29 07:00", "Programmami la sveglia alle 7." to "alarm 2026-12-29 07:00",
            "Imposta una nuova sveglia alle 7." to "alarm 2026-12-29 07:00", "New alarm at 7." to "alarm 2026-12-29 07:00", "Create an alarm for 7 a.m." to "alarm 2026-12-29 07:00",
            "Add an alarm at 7." to "alarm 2026-12-29 07:00", "Make an alarm for 7am." to "alarm 2026-12-29 07:00", "svegliarci alle 6" to "alarm 2026-12-29 06:00",
            // From now, with quarters of an hour, and the minutes after the hours.
            "Svegliami tra un quarto d'ora." to "alarm 2026-12-28 22:15", "Wake me up in a quarter of an hour." to "alarm 2026-12-28 22:15",
            "Svegliami tra un'ora e un quarto." to "alarm 2026-12-28 23:15", "Wake me up in an hour and a quarter." to "alarm 2026-12-28 23:15",
            "Svegliami tra 1 ora e 20 minuti." to "alarm 2026-12-28 23:20", "Svegliami tra tre quarti d'ora." to "alarm 2026-12-28 22:45",
            // And that it is about then, as an event is read after the minutes: «circa», «più o meno», «or so».
            "Svegliami tra un'ora e venti circa." to "alarm 2026-12-28 23:20", "Svegliami alle 7 circa." to "alarm 2026-12-29 07:00",
            "Svegliami alle 7 più o meno." to "alarm 2026-12-29 07:00", "Wake me up at 7 or so." to "alarm 2026-12-29 07:00",
            // What the clock can't say, or is no alarm: nothing.
            "Mamma, svegliami alle 7." to "-", "Mom, wake me up at 7." to "-", "Svegliami alle 7 che ho il treno." to "-", "Mi svegli per la riunione alle 7?" to "-",
            "Mi fai la sveglia per la palestra alle 7?" to "-", "Ci svegli per la cena alle 7?" to "-", "Can you please wake Anna at 7?" to "-",
            "Could you please wake the kids at 7?" to "-", "ti svegli alle 7?" to "-", "mi fai una torta alle 7?" to "-", "svegliami Luca alle 6" to "-",
            "sveglia Anna alle 7" to "-", "Comprare una sveglia nuova alle 15" to "-", "Riparare la sveglia domani alle 15" to "-",
            "Ricordami di puntare la sveglia alle 22" to "-", "Buy an alarm clock tomorrow at 3pm" to "-", "Hey Siri, set an alarm for 7." to "-",
        ),
        least = 40,
    )

    @Test
    fun `what a voice says before them is what was said where none of the four follows it`() = check(
        listOf(
            // Alone, or before something else: a song, an app, a contact or a thing of the house may be called so, and is looked for as ever.
            "Ehi" to "-", "Senti" to "-", "Ok" to "-", "Okay" to "-", "Hey" to "-", "Hey Jude" to "-", "Dimmi" to "-", "Sai" to "-", "Ok Go" to "-",
            "Ok Google" to "-", "Senti chi parla" to "-", "Dimmi di sì" to "-", "Sai che ore sono?" to "-", "Mi metti in contatto con Anna" to "-", "Ehi tu" to "-",
            "Ok Google, accendi la luce" to "-", "Mi dici" to "-", "Do you know" to "-",
            // Who is called so, and what of the house.
            "dov'è Ok?" to "where Ok", "dov'è Senti?" to "where Senti", "where is Sai" to "where Sai", "accendi Ehi" to "On Ehi", "accendi Senti" to "On Senti",
            "Ok, dov'è Ok?" to "where Ok", "Senti, dov'è Senti?" to "where Senti", "spegni Hey Jude" to "Off Hey Jude",
            // Two orders, as they are asked too.
            "Puoi accendere la luce e spegnere la tv?" to "-", "Mi accendi la luce e mi spegni la tv?" to "-", "Ehi, accendi la luce e spegni la tv" to "-",
            "Sai dov'è Anna e accendi la luce" to "-",
            // Before an alarm or a timer with no verb, without a sign: words of what is said.
            "Si sveglia alle 7" to "-", "No sveglia alle 7" to "-", "Senti la sveglia alle 7?" to "-", "Ecco la sveglia alle 7" to "-",
            "No timer di 10 minuti" to "-", "Sì sveglia alle 7" to "-", "Allora sveglia alle 7" to "-", "Hey alarm at 7" to "-",
            "Allora timer di 10 minuti" to "-",
            // So a second one after a sign, without one after it: «Ok, no sveglia alle 7», «Sì, si sveglia alle 7» are no alarm either.
            "Ok, allora sveglia alle 7" to "-", "Ok, no sveglia alle 7" to "-", "Sì, si sveglia alle 7" to "-",
        ),
        least = 25,
    )

    @Test
    fun `what looks like one of them and is not, asks nothing`() = check(
        listOf(
            // Alone: the search of always, the actions of the clock among them.
            "dove" to "-", "dov'è" to "-", "where" to "-", "accendi" to "-", "apri" to "-", "spegni" to "-", "timer" to "-", "sveglia" to "-", "alarm" to "-",
            // Not where the sentence opens with it, or a longer word.
            "di dov'è Anna" to "-", "dovete chiamare Anna" to "-", "where to eat" to "-", "spegnimento automatico" to "-", "accensione auto" to "-",
            "aperitivo stasera" to "-", "chiusura negozi" to "-", "timeriffic" to "-", "svegliarsi presto" to "-",
            // A timer with an hour, a label, something to buy, more than a day.
            "timer alle 15" to "-", "timer di 10 minuti per la pasta" to "-", "comprare un timer da cucina" to "-", "timer di 25 ore" to "-",
            "set a timer for 7" to "-", "metti il mio timer alle 8" to "-", "set my timer at 8" to "-", "mettimi un timer alle 8" to "-",
            // An alarm on another day, that repeats, something to do, who is to be woken, with a label.
            "sveglia giovedì alle 7" to "-", "sveglia ogni giorno alle 7" to "-", "comprare una sveglia domani alle 15" to "-", "sveglia Anna alle 7" to "-",
            "sveglia la nonna alle 7" to "-", "sveglia per la palestra alle 7" to "-", "sveglia Anna alle 7 grazie" to "-", "timer forno alle 8" to "-",
            "sveglia per i miei alle 7" to "-", "mi metti la sveglia per Anna alle 7?" to "-", "puoi comprare una sveglia alle 15?" to "-",
            "Can you wake Anna at 7?" to "-", "Ti svegli alle 7?" to "-",
            // Two orders.
            "accendi la luce e spegni la tv" to "-", "dov'è Anna e accendi la luce" to "-",
            // What Whisper and espeak made of the words: nothing.
            "Mettilas Vialesete" to "-", "Mettilas vi alle sete." to "-", "A gente a ucce in cucchia." to "-", "Dentista martedielle 15" to "-",
            "Dentista Marte di alle 15" to "-", "Dentista martedì alle quindici?" to "-", "Dentista martedì alle 15." to "-",
        ),
        least = 30,
    )

    private fun written(typed: String) =
        writtenIn(typed, LocalDateTime.parse(ERRAND_AT).atZone(ERRAND_ZONE).toInstant().toEpochMilli(), ERRAND_ZONE, Locale.ITALY)

    @Test
    fun `an alarm that the clock sets has no card of an event, and one that it cannot say has one`() {
        for (typed in listOf("sveglia alle 7", "svegliami alle 7", "Metti la sveglia alle sette.", "set an alarm for 7am", "wake me up at 6:30", "sveglia per la palestra alle 7"))
            assertFalse(typed, written(typed)?.shown == true)
        // Where «Timer e sveglie» is off, or there is no clock, these have no card at all: neither of them makes an event.
        for (typed in listOf(
            "sveglia molto presto domani alle 6", "svegliami prestissimo domani alle 6", "svegliami alle 7 grazie", "metti la sveglia alle 7 grazie",
            "svegliami alle 7, thank you", "set me an alarm for 7am", "set up an alarm at 7", "set me up an alarm at 7", "set my alarm at 7",
            "metti la mia sveglia alle 7", "set up alarms at 6", "Puoi svegliarci alle 7?", "Mi svegli alle 7?", "Can you wake Anna at 7?",
            // A timer at an hour is no timer, nor an event called «Metti il mio timer».
            "metti il mio timer alle 8", "set my timer at 8", "mettimi un timer alle 8", "avviami un timer alle 8", "attivami un timer alle 8",
        )) assertFalse(typed, written(typed)?.shown == true)
        for (typed in listOf(
            "sveglia Anna alle 7", "sveglia la nonna alle 7", "comprare una sveglia domani alle 15", "accendi la luce alle 8", "Dentista martedì alle 15.",
            "timer forno alle 8", "sveglia Anna alle 7 grazie",
        )) assertTrue(typed, written(typed)?.shown == true)
        assertEquals("sveglia Anna", written("sveglia Anna alle 7")?.title)
        // «for» says an hour only after the words of an alarm: in an event it is who, or how many.
        for ((typed, title) in listOf("dinner for 4 at 8" to "dinner for 4", "table for 2 at 8" to "table for 2", "tickets for 7 at 9" to "tickets for 7"))
            assertEquals(typed, title, written(typed)?.title)
        assertEquals(null, written("dinner for 4"))
        // An event at 3 is in the afternoon, whatever the hour it is written at: only an alarm is the first three to come (ErrandTest).
        val night = LocalDateTime.parse("2026-12-28T23:00").atZone(ERRAND_ZONE).toInstant().toEpochMilli()
        for ((typed, wanted) in listOf("dentista alle 3" to "2026-12-29T15:00", "dentist at 3" to "2026-12-29T15:00", "riunione alle 2 e mezza" to "2026-12-29T14:30"))
            assertEquals(typed, wanted, writtenIn(typed, night, ERRAND_ZONE, Locale.ITALY)?.let { "${it.first}T${it.begin}" })
    }
}
