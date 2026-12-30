package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Accent
import io.github.sirionero.myglass.search.AlarmDay
import io.github.sirionero.myglass.search.ClockApp
import io.github.sirionero.myglass.search.ClockApps
import io.github.sirionero.myglass.search.Errand
import io.github.sirionero.myglass.search.Found
import io.github.sirionero.myglass.search.Group
import io.github.sirionero.myglass.search.LONGEST_WRITTEN
import io.github.sirionero.myglass.search.TimerPart
import io.github.sirionero.myglass.search.Verb
import io.github.sirionero.myglass.search.accentOf
import io.github.sirionero.myglass.search.chooseClock
import io.github.sirionero.myglass.search.clock
import io.github.sirionero.myglass.search.clockCard
import io.github.sirionero.myglass.search.dayWord
import io.github.sirionero.myglass.search.errandIn
import io.github.sirionero.myglass.search.lengthOf
import io.github.sirionero.myglass.search.nextDayWord
import io.github.sirionero.myglass.search.rings
import io.github.sirionero.myglass.search.ringsOn
import io.github.sirionero.myglass.search.sendable
import io.github.sirionero.myglass.search.spanOf
import io.github.sirionero.myglass.search.spanPieces
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.random.Random

/** Monday 28 December 2026, at ten in the evening in Rome: the moment of the examples of the design (design-1.0-head.md). */
internal const val ERRAND_AT = "2026-12-28T22:00"
internal val ERRAND_ZONE: ZoneId = ZoneId.of("Europe/Rome")

internal fun errandAt(typed: String, at: String = ERRAND_AT, locale: Locale = Locale.ITALY): Errand? =
    errandIn(typed, LocalDateTime.parse(at).atZone(ERRAND_ZONE).toInstant().toEpochMilli(), ERRAND_ZONE, locale)

/** What a sentence asks, short: «where Anna», «On luce in cucina», «timer 600», «alarm 2026-12-29 07:00»; «-» for nothing. */
internal fun Errand?.said(): String = when (this) {
    null -> "-"
    is Errand.Where -> "where $who"
    is Errand.Turn -> "$verb $what"
    is Errand.Timer -> "timer $seconds"
    is Errand.Alarm -> "alarm $day $time"
}

/**
 * The head of the voice (search/Errand.kt): the four sentences, as the design writes them, what is not one of them, and the rules of
 * the card that sets a timer or an alarm. The phrases as a voice writes them are in ErrandPhrasesTest.
 */
class ErrandTest {
    private fun said(typed: String, at: String = ERRAND_AT) = errandAt(typed, at).said()

    private fun check(vararg pairs: Pair<String, String>) {
        for ((typed, wanted) in pairs) assertEquals(typed, wanted, said(typed))
    }

    @Test
    fun `where X, as the design writes it, looks for X among the people`() {
        check(
            "dov'è Anna" to "where Anna", "Dov'è Anna?" to "where Anna", "dov’è Anna Rossi" to "where Anna Rossi", "dove è Luca" to "where Luca",
            "Dove Anna?" to "where Anna", "dove si trova Luca" to "where Luca", "dove sta la nonna" to "where nonna", "where is Anna" to "where Anna",
            "Where's Luca?" to "where Luca", "where is grandma" to "where grandma",
        )
        // Not alone, not where the sentence does not open with it, nor a word that only begins so.
        check("dove" to "-", "dov'è" to "-", "Dove?" to "-", "where is" to "-", "di dov'è Anna" to "-", "dovete chiamare Anna" to "-", "where to eat" to "-")
        // A sentence taken wrong only adds a search for X, which finds nobody: the song is still found by the search of always.
        check("Dov'è l'amore" to "where amore")
    }

    @Test
    fun `a verb of the house looks for X among the things, with that verb`() {
        check(
            "accendi la luce in cucina" to "On luce in cucina", "Accendi la luce in cucina." to "On luce in cucina", "spegni la plafoniera" to "Off plafoniera",
            "spegni le luci del soggiorno" to "Off luci del soggiorno", "apri le tapparelle in sala" to "Open tapparelle in sala", "chiudi la tenda" to "Close tenda",
            "apri Spotify" to "Open Spotify", "apri il wifi" to "Open wifi", "turn on the kitchen light" to "On kitchen light",
            "turn the porch light off" to "Off porch light", "accendere la luce" to "On luce", "switch off the TV" to "Off TV", "close the blinds" to "Close blinds",
        )
        check("accendi" to "-", "apri" to "-", "spegnimento automatico" to "-", "turn on" to "-", "accendi la" to "-", "turn the off" to "-")
        // An hour makes it no thing: X finds none, and the card of a new event stays as it was.
        check("accendi la luce alle 8" to "On luce alle 8")
        // The gate is found and shown, with no button: that is for HouseRow, not for the sentence.
        check("apri il cancello" to "Open cancello")
    }

    @Test
    fun `a timer says how long, from a second to a day`() {
        check(
            "timer di 10 minuti" to "timer 600", "attiva un timer di dieci minuti" to "timer 600", "Attiva un timer di 10 minuti." to "timer 600",
            "imposta un timer da 5 min" to "timer 300", "metti il timer a mezz'ora" to "timer 1800", "timer 1 ora e 20" to "timer 4800",
            "timer di 90 secondi" to "timer 90", "set a timer for 10 minutes" to "timer 600", "set a 5 minute timer" to "timer 300",
            "timer for half an hour" to "timer 1800",
        )
        check(
            "timer" to "-", "timer alle 15" to "-", "timer di 10 minuti per la pasta" to "-", "comprare un timer da cucina" to "-", "timer di 25 ore" to "-",
            "timer di 0 minuti" to "-", "timer di 10" to "-", "attiva un timer" to "-", "set a timer" to "-",
        )
        // As a voice writes them, with the full stop.
        check("Timer di 15 minuti." to "timer 900", "Timer di un quarto d'ora." to "timer 900", "Timer di un'ora e un quarto." to "timer 4500")
    }

    @Test
    fun `how long a timer runs is read whole, or not at all`() {
        for ((text, seconds) in listOf(
            "10 minuti" to 600L, "dieci minuti" to 600L, "un minuto" to 60L, "1 secondo" to 1L, "mezz'ora" to 1800L, "un quarto d'ora" to 900L,
            "tre quarti d'ora" to 2700L, "un'ora e mezza" to 5400L, "half an hour" to 1800L, "an hour and a half" to 5400L, "1h30" to 5400L,
            "1,5 ore" to 5400L, "1 ora e 20" to 4800L, "1 ora e 20 minuti" to 4800L, "2 minuti e 30 secondi" to 150L, "2 minuti e 30" to 150L,
            "90 secondi" to 90L, "sessanta secondi" to 60L, "novanta minuti" to 5400L, "ninety seconds" to 90L, "sixty minutes" to 3600L,
            "24 ore" to 86_400L, "10 min" to 600L, "5 mins" to 300L, "2 hrs" to 7200L, "1 hr" to 3600L, "10 sec" to 10L, "45 secs" to 45L,
            "1 ora, 20 minuti e 30 secondi" to 4830L, "2 minutes 30 seconds" to 150L, "a quarter of an hour" to 900L, "a quarter hour" to 900L,
            "10 minuti." to 600L, "1 hour and 15 minutes" to 4500L,
            // As they are said: the quarters after the hours, half a minute.
            "un'ora e un quarto" to 4500L, "un'ora e tre quarti" to 6300L, "2 ore e un quarto" to 8100L, "an hour and a quarter" to 4500L,
            "an hour and three quarters" to 6300L, "three quarters of an hour" to 2700L, "mezzo minuto" to 30L, "half a minute" to 30L,
            "mezzo minuto e 10 secondi" to 40L, "un'ora e un quarto d'ora" to 4500L, "mezz'ora e un quarto" to 2700L,
            // As a clock writes them, the letter joined to the number.
            "10m" to 600L, "2h 30m" to 9000L, "2h30m" to 9000L, "1h" to 3600L, "90s" to 90L, "5m30s" to 330L, "1h 30m 20s" to 5420L, "24h" to 86_400L,
        )) assertEquals(text, seconds, lengthOf(text))
        for (text in listOf(
            "", "10", "alle 15", "10 minuti per la pasta", "25 ore", "0 minuti", "minuti", "20 minuti e 2 ore", "1 ora e", "10 minuti e 20 minuti",
            "un secondo e mezzo", "domani", "10 giorni", "1,25 secondi", "dieci", "10:00", "quarto", "-5 minuti",
            // A quarter is of an hour, after the hours only; a letter spaced from its number can be another word (metres).
            "un quarto", "tre quarti", "10 minuti e un quarto", "un'ora e cinque quarti", "10 m", "90 s", "25h", "0m", "x10m",
        )) assertNull(text, lengthOf(text))
    }

    @Test
    fun `an alarm is the first moment to come with its hour, and no other`() {
        check(
            "sveglia alle 7" to "alarm 2026-12-29 07:00", "svegliami alle 7" to "alarm 2026-12-29 07:00",
            "metti la sveglia alle sette e mezza" to "alarm 2026-12-29 07:30", "Metti la sveglia alle sette." to "alarm 2026-12-29 07:00",
            "sveglia domani alle 6:45" to "alarm 2026-12-29 06:45", "punta la sveglia alle 5" to "alarm 2026-12-29 05:00",
            "sveglia alle 23" to "alarm 2026-12-28 23:00", "svegliami tra 20 minuti" to "alarm 2026-12-28 22:20",
            "set an alarm for 7am" to "alarm 2026-12-29 07:00", "wake me up at 6:30" to "alarm 2026-12-29 06:30",
        )
        // Not the first time that hour comes: better nothing than the wrong day. Nor what repeats, nor what is something to do.
        check(
            "sveglia" to "-", "sveglia giovedì alle 7" to "-", "sveglia ogni giorno alle 7" to "-", "comprare una sveglia domani alle 15" to "-",
            "sveglia Anna alle 7" to "-", "sveglia per la palestra alle 7" to "-", "svegliami" to "-", "set an alarm" to "-",
            "sveglia dalle 7 alle 8" to "-", "sveglia il 12 gennaio alle 7" to "-",
        )
        // Earlier in the day the same hour is today.
        assertEquals("alarm 2026-12-28 07:00", said("sveglia alle 7", "2026-12-28T05:30"))
        assertEquals("alarm 2026-12-28 23:00", said("sveglia stasera alle 23"))
        assertEquals("-", said("sveglia domani alle 23"))
        // «presto» is nobody to wake.
        check("sveglia presto domani alle 6" to "alarm 2026-12-29 06:00", "svegliami presto domani alle 6" to "alarm 2026-12-29 06:00")
        // Nor do the words of early keep «sveglie» and «alarms» from the morning, as they are of an alarm too; what is done with the
        // alarms is no alarm.
        check(
            "metti le sveglie presto alle 6" to "alarm 2026-12-29 06:00", "metti le sveglie molto presto alle 6" to "alarm 2026-12-29 06:00",
            "sveglie prestissimo alle 5" to "alarm 2026-12-29 05:00", "set alarms early at 5" to "alarm 2026-12-29 05:00",
            "set alarms very early at 6" to "alarm 2026-12-29 06:00", "check alarms at 5" to "-",
        )
    }

    @Test
    fun `the second time of an hour, the night the clock goes back, is no alarm`() {
        // On 31 October 2027 in Rome 02:30 comes twice: two hours after 01:30 is the second one, an hour after the first. The clock is
        // told only the hour, and would ring at the first one.
        assertEquals("-", said("svegliami tra 2 ore", "2027-10-31T01:30"))
        assertEquals("-", said("wake me up in 2 hours", "2027-10-31T01:30"))
        // The first time that hour comes, and an hour that comes once, are alarms.
        assertEquals("alarm 2027-10-31 02:30", said("svegliami tra un'ora", "2027-10-31T01:30"))
        assertEquals("alarm 2027-10-31 03:30", said("svegliami tra 3 ore", "2027-10-31T01:30"))
    }

    @Test
    fun `after the words of an alarm «for» says its hour, as «at» does, and nowhere else`() {
        check(
            "set an alarm for 7" to "alarm 2026-12-29 07:00", "wake me up for 7" to "alarm 2026-12-29 07:00", "set an alarm for seven" to "alarm 2026-12-29 07:00",
            "set an alarm for 6:30" to "alarm 2026-12-29 06:30", "set me an alarm for 6" to "alarm 2026-12-29 06:00", "set an alarm for 7 tomorrow" to "alarm 2026-12-29 07:00",
            "alarm for 8" to "alarm 2026-12-29 08:00", "metti la sveglia per le 7" to "alarm 2026-12-29 07:00", "sveglia per le 6 e mezza" to "alarm 2026-12-29 06:30",
        )
        // How long is no hour: an alarm that lasts is none. Of a timer «for 7» is no length, and nothing.
        check("set an alarm for 10 minutes" to "-", "set an alarm for 2 hours" to "-", "set a timer for 7" to "-", "timer for 7" to "-")
    }

    @Test
    fun `an alarm at 1, 2 or 3 with nothing else is the first of the night and of the afternoon to come`() {
        // As the user decided on 29 December 2026: as a clock rings, the first three to come, at three in the night or in the afternoon.
        // Only of an alarm: an event at 3 stays in the afternoon (ErrandPhrasesTest).
        fun at(typed: String, at: String, locale: Locale = Locale.ITALY) = errandAt(typed, at, locale).said()
        assertEquals("alarm 2026-12-29 03:00", at("svegliami alle 3", "2026-12-28T23:00"))
        assertEquals("alarm 2026-12-28 15:00", at("svegliami alle 3", "2026-12-28T10:00"))
        assertEquals("alarm 2026-12-28 03:00", at("svegliami alle 3", "2026-12-28T02:00"))
        assertEquals("alarm 2026-12-29 03:00", at("svegliami alle 3", "2026-12-28T15:30"))
        // At the hour itself that one is over: the next.
        assertEquals("alarm 2026-12-28 15:00", at("svegliami alle 3", "2026-12-28T03:00"))
        assertEquals("alarm 2026-12-29 03:00", at("svegliami alle 3", "2026-12-28T15:00"))
        // With its minutes too, and only from 1 to 3; in English the same.
        for ((typed, wanted) in listOf(
            "svegliami alle 2 e mezza" to "alarm 2026-12-29 02:30", "svegliami alle 3:15" to "alarm 2026-12-29 03:15",
            "svegliami all'una" to "alarm 2026-12-29 01:00", "svegliami alle 3 meno un quarto" to "alarm 2026-12-29 02:45",
            "svegliami alle 3:00" to "alarm 2026-12-29 03:00", "svegliami alle 4" to "alarm 2026-12-29 04:00", "svegliami alle 12" to "alarm 2026-12-29 12:00",
        )) assertEquals(typed, wanted, at(typed, "2026-12-28T23:00"))
        for ((typed, wanted) in listOf(
            "wake me up at 3" to "alarm 2026-12-29 03:00", "set an alarm at 2:30" to "alarm 2026-12-29 02:30", "set an alarm at 1.30" to "alarm 2026-12-29 01:30",
        )) assertEquals(typed, wanted, at(typed, "2026-12-28T23:00", Locale.UK))
        // What is written says which: the part of the day, «am» and «pm», a clock of 24 hours.
        assertEquals("alarm 2026-12-29 03:00", at("svegliami alle 3 di notte", "2026-12-28T10:00"))
        assertEquals("alarm 2026-12-29 03:00", at("sveglia alle 3 del mattino", "2026-12-28T10:00"))
        assertEquals("alarm 2026-12-29 15:00", at("svegliami alle 3 del pomeriggio", "2026-12-28T23:00"))
        assertEquals("alarm 2026-12-29 15:00", at("wake me up at 3pm", "2026-12-28T23:00", Locale.UK))
        assertEquals("alarm 2026-12-29 03:00", at("wake me up at 3am", "2026-12-28T10:00", Locale.UK))
        assertEquals("alarm 2026-12-29 03:00", at("svegliami alle 03:00", "2026-12-28T10:00"))
        assertEquals("alarm 2026-12-29 15:00", at("svegliami alle 15", "2026-12-28T23:00"))
        assertEquals("alarm 2026-12-29 03:00", at("svegliami stanotte alle 3", "2026-12-28T23:00"))
        assertEquals("alarm 2026-12-29 03:00", at("svegliami stanotte alle 3", "2026-12-28T10:00"))
        // A day counts only where it is that one: «domani» at ten in the morning is the night after; at two in the night the three to
        // come is today, and it is nothing.
        assertEquals("alarm 2026-12-29 03:00", at("sveglia domani alle 3", "2026-12-28T10:00"))
        assertEquals("-", at("sveglia domani alle 3", "2026-12-28T02:00"))
        assertEquals("alarm 2026-12-28 15:00", at("sveglia oggi alle 3", "2026-12-28T10:00"))
        assertEquals("-", at("sveglia oggi alle 3", "2026-12-28T16:00"))
    }

    @Test
    fun `an hour that the clock skips is no alarm, and of an hour that comes twice the second does not count`() {
        // On 28 March 2027 in Rome the clock jumps from 02:00 to 03:00: 02:30 is not on it that night. What a clock would ring at is
        // not sure, and the card would say an hour that was not written: nothing. An event there is as it is after the jump (WrittenTest).
        assertEquals("-", said("sveglia alle 02:30", "2027-03-27T23:00"))
        assertEquals("-", said("svegliami alle 2:30", "2027-03-27T23:00"))
        assertEquals("-", said("svegliami alle 2:30", "2027-03-28T01:00"))
        assertEquals("alarm 2027-03-28 03:00", said("svegliami alle 3", "2027-03-27T23:00"))
        assertEquals("alarm 2027-03-28 14:30", said("svegliami alle 2:30", "2027-03-28T04:00"))
        // On 31 October 2027 02:30 comes twice. The night before, an alarm at 2:30 is at 02:30, which the clock says either time.
        assertEquals("alarm 2027-10-31 02:30", said("svegliami alle 2:30", "2027-10-30T23:00"))
        assertEquals("alarm 2027-10-31 02:30", said("sveglia alle 02:30", "2027-10-30T23:00"))
        // Once the first is over, the second does not count: in the first of the two hours, the afternoon; in the second, where 02:30
        // is to come again, nothing, as which of them was meant is not sure.
        assertEquals("alarm 2027-10-31 14:30", said("svegliami alle 2:30", "2027-10-31T02:45"))
        val second = ZonedDateTime.of(LocalDateTime.parse("2027-10-31T02:15"), ERRAND_ZONE).withLaterOffsetAtOverlap().toInstant().toEpochMilli()
        assertEquals("-", errandIn("svegliami alle 2:30", second, ERRAND_ZONE, Locale.ITALY).said())
    }

    @Test
    fun `while the unit is being typed the card stays`() {
        // «min» is the minutes already, and so is all that comes after it: the card does not go and come back at each letter.
        fun from(typed: String, first: String, wanted: String) {
            for (end in typed.indexOf(first) + first.length..typed.length) assertEquals(typed.take(end), wanted, said(typed.take(end)))
        }
        from("timer di 10 minuti", "10 min", "timer 600")
        from("set a timer for 10 minutes", "10 min", "timer 600")
        from("timer di 30 secondi", "30 sec", "timer 30")
        from("set a timer for 30 seconds", "30 sec", "timer 30")
        from("timer di 1 minuto", "1 min", "timer 60")
        from("svegliami tra 20 minuti", "20 min", "alarm 2026-12-28 22:20")
        from("wake me up in 20 minutes", "20 min", "alarm 2026-12-28 22:20")
        // Joined to the number, from its first letter.
        from("timer 10minuti", "10m", "timer 600")
        from("timer 90secondi", "90s", "timer 90")
        // All joined, as a clock writes it: the number after the letter of a unit is of the next one while its own letter is still
        // to come, so the card stays at each digit, «1m3» a minute and three seconds, «1m30» a minute and a half, as «1m30s».
        for ((typed, first) in listOf("timer 1m30s" to "1m", "timer 2m15s" to "2m", "set a timer for 3m30s" to "3m", "timer 2h15m30s" to "2h")) {
            for (end in typed.indexOf(first) + first.length..typed.length) assertTrue(typed.take(end), said(typed.take(end)).startsWith("timer "))
        }
        check(
            "timer 1m3" to "timer 63", "timer 1m30" to "timer 90", "timer 1m30s" to "timer 90", "timer 2h1" to "timer 7260", "timer 2h15" to "timer 8100",
            "timer 2h15m3" to "timer 8103", "timer 2h15m30" to "timer 8130", "timer 2h15m30s" to "timer 8130", "set a timer for 3m3" to "timer 183",
        )
        // Spaced, as before; and a number joined to what is no unit is nothing.
        check("timer 5m 3" to "timer 303", "timer 5m 30" to "timer 330", "timer 1x3" to "-", "timer 1m3x" to "-")
        // A piece that can be another word is nothing, as it was.
        check("timer di 10 m" to "-", "timer di 10 mi" to "-", "timer di 30 se" to "-")
    }

    @Test
    fun `capitals, accents, the signs at the end and kind words at the two ends don't count`() {
        check(
            "DOV'È ANNA" to "where ANNA", "dov e Anna" to "where Anna", "dov'é Anna!" to "where Anna", "«Dov'è Anna?»" to "where Anna",
            "per favore accendi la luce" to "On luce", "accendi la luce, per favore." to "On luce", "spegni la luce, grazie" to "Off luce",
            "Spegni la luce. Grazie mille!" to "Off luce", "please turn on the light" to "On light", "turn off the light please" to "Off light",
            "set a timer for 5 minutes, thanks" to "timer 300", "svegliami alle 7, thank you" to "alarm 2026-12-29 07:00",
        )
        // Kind words alone are nothing.
        check("per favore" to "-", "grazie" to "-", "please" to "-", "grazie mille" to "-", "thank you" to "-")
    }

    @Test
    fun `a question that asks for an alarm or a timer sets it, as an order does, with kind words anywhere`() {
        check(
            "mi metti la sveglia alle 7?" to "alarm 2026-12-29 07:00", "can you set an alarm at 7" to "alarm 2026-12-29 07:00",
            "could you wake me up at 7" to "alarm 2026-12-29 07:00", "metti per favore la sveglia alle 7" to "alarm 2026-12-29 07:00",
            "ok svegliami alle 7" to "alarm 2026-12-29 07:00", "grazie svegliami alle 7" to "alarm 2026-12-29 07:00",
            "svegliami alle 7 ti prego" to "alarm 2026-12-29 07:00", "mi imposti la sveglia alle 7?" to "alarm 2026-12-29 07:00",
            "mi punti la sveglia alle 6?" to "alarm 2026-12-29 06:00", "mi programmi la sveglia alle 7" to "alarm 2026-12-29 07:00",
            "mi attivi la sveglia alle 7?" to "alarm 2026-12-29 07:00", "would you set an alarm for 7am please" to "alarm 2026-12-29 07:00",
            "will you wake me up at 6:30?" to "alarm 2026-12-29 06:30", "can you please set an alarm at 6" to "alarm 2026-12-29 06:00",
            "puoi mettere la sveglia alle 7?" to "alarm 2026-12-29 07:00", "mi puoi mettere la sveglia alle 6?" to "alarm 2026-12-29 06:00",
            "potresti svegliarmi alle 7?" to "alarm 2026-12-29 07:00", "mi puoi svegliare alle 6?" to "alarm 2026-12-29 06:00",
            "perfavore svegliami alle 7" to "alarm 2026-12-29 07:00", "svegliami per piacere alle 7" to "alarm 2026-12-29 07:00",
            "Ok, metti la sveglia alle 7." to "alarm 2026-12-29 07:00", "can you set alarms at 6" to "alarm 2026-12-29 06:00",
            "mi metti un timer di 10 minuti?" to "timer 600", "can you set a timer for 10 minutes" to "timer 600",
            "mi imposti un timer di 5 minuti" to "timer 300", "mi fai partire un timer di 3 minuti?" to "timer 180",
            "puoi mettere un timer di 10 minuti?" to "timer 600", "could you set a 5 minute timer please" to "timer 300",
            "ti prego metti un timer di 10 minuti" to "timer 600", "ok timer di 10 minuti" to "timer 600",
            "potresti far partire un timer di 15 minuti?" to "timer 900", "mi raccomando svegliami alle 7" to "alarm 2026-12-29 07:00",
            "puoi svegliarci alle 7?" to "alarm 2026-12-29 07:00", "potresti svegliarci alle 6?" to "alarm 2026-12-29 06:00",
        )
        // What is no alarm stays nothing, as it is asked too: somebody else to wake, another day, a label, something to do.
        check(
            "mi metti la sveglia per Anna alle 7?" to "-", "can you set an alarm on Thursday at 7" to "-", "mi metti un timer alle 15?" to "-",
            "puoi comprare una sveglia alle 15?" to "-", "mi svegli Anna alle 7?" to "-", "can you wake Anna at 7" to "-",
            "svegliare alle 7" to "-",
        )
        // Who asks to be woken, of whom wakes them, as «svegliami»: «mi svegli alle 7?», «ci svegli alle 7?», and as it is asked of what
        // sets it, «mi fai la sveglia alle 7?».
        check(
            "mi svegli alle 7?" to "alarm 2026-12-29 07:00", "mi svegli tra 20 minuti?" to "alarm 2026-12-28 22:20", "ci svegli alle 7?" to "alarm 2026-12-29 07:00",
            "mi fai la sveglia alle 7?" to "alarm 2026-12-29 07:00", "Mi svegli alle 6?" to "alarm 2026-12-29 06:00",
        )
        // Who is asked to wake somebody else: what it asks is not sure, and nothing; nor where «wake» wakes nobody, whose 6 is of the
        // afternoon; nor «ti svegli», which asks whether somebody wakes.
        check(
            "could you wake the kids at 7?" to "-", "can you wake at 6" to "-", "can you wake at 7" to "-", "ti svegli alle 7?" to "-",
        )
        // Two orders, as they are asked too.
        check("accendi la luce e mi metti la sveglia alle 7" to "-", "spegni la tv e mi imposti un timer di 10 minuti" to "-")
    }

    @Test
    fun `two orders ask nothing, nor a text longer than an event`() {
        check(
            "accendi la luce e spegni la tv" to "-", "accendi la luce, spegni la tv" to "-", "dov'è Anna? Accendi la luce" to "-",
            "turn on the light and open the door" to "-", "set a timer for 5 minutes and start it" to "-", "apri la porta e poi chiudi la finestra" to "-",
            // What sets a timer or an alarm for whom is an order too: else the house would get «luce e mettimi un timer di 10 minuti».
            "accendi la luce e mettimi un timer di 10 minuti" to "-", "spegni la tv e impostami la sveglia alle 7" to "-",
            "apri la porta e attivami la sveglia alle 7" to "-", "accendi la luce e avviami un timer di 10 minuti" to "-",
        )
        // «e» alone is no second order.
        check("accendi la luce e la tv" to "On luce e la tv", "metti la sveglia alle sette e mezza" to "alarm 2026-12-29 07:30")
        val long = "accendi la luce " + "in cucina ".repeat(30)
        assertTrue(long.length > LONGEST_WRITTEN)
        assertEquals("-", said(long))
    }

    @Test
    fun `X is what was typed, without the article before it`() {
        check(
            "dov'è la Giulia" to "where Giulia", "dov'è l'Anna" to "where Anna", "accendi l'abat-jour" to "On abat-jour", "spegni gli altoparlanti" to "Off altoparlanti",
            "turn on the lamp" to "On lamp", "open a window" to "Open window", "where is my phone" to "where my phone", "spegni lo stereo" to "Off stereo",
        )
        // An article alone, or a little word, is no X.
        check("dov'è il" to "-", "accendi le" to "-", "turn on the" to "-", "dove per" to "-", "where in" to "-")
    }

    @Test
    fun `only a timer and an alarm have the card of a clock`() {
        assertTrue(Errand.Timer(600).clock)
        assertTrue(Errand.Alarm(LocalDate.of(2026, 12, 29), LocalTime.of(7, 0)).clock)
        assertFalse(Errand.Where("Anna").clock)
        assertFalse(Errand.Turn(Verb.On, "luce").clock)
    }

    @Test
    fun `an alarm rings today if its hour is still to come, else tomorrow`() {
        fun on(time: String, at: String) = ringsOn(LocalTime.parse(time), LocalDateTime.parse(at).atZone(ERRAND_ZONE).toInstant().toEpochMilli(), ERRAND_ZONE).toString()
        assertEquals("2026-12-28", on("23:00", ERRAND_AT))
        assertEquals("2026-12-29", on("22:00", ERRAND_AT))
        assertEquals("2026-12-29", on("07:00", ERRAND_AT))
        assertEquals("2026-12-28", on("22:01", ERRAND_AT))
        assertEquals("2026-12-29", on("00:00", "2026-12-28T23:59"))
        val alarm = Errand.Alarm(LocalDate.of(2026, 12, 29), LocalTime.of(7, 0))
        assertEquals(LocalDateTime.parse("2026-12-29T07:00").atZone(ERRAND_ZONE).toInstant().toEpochMilli(), alarm.rings(ERRAND_ZONE))
    }

    @Test
    fun `an alarm of the small hours is tonight from the noon before, and stays so after midnight`() {
        fun millis(at: String) = LocalDateTime.parse(at).atZone(ERRAND_ZONE).toInstant().toEpochMilli()
        fun word(day: String, time: String, at: String) = Errand.Alarm(LocalDate.parse(day), LocalTime.parse(time)).dayWord(millis(at), ERRAND_ZONE)
        // «svegliami alle 3» at eleven in the evening, from noon on, and after midnight until it rings.
        for (at in listOf("2026-12-28T23:00", "2026-12-28T12:00", "2026-12-28T18:30", "2026-12-29T00:00", "2026-12-29T00:30", "2026-12-29T02:59"))
            assertEquals(at, AlarmDay.Tonight, word("2026-12-29", "03:00", at))
        // Before noon the night is still far: «Domani».
        for (at in listOf("2026-12-28T11:59", "2026-12-28T10:00", "2026-12-28T00:30"))
            assertEquals(at, AlarmDay.Tomorrow, word("2026-12-29", "03:00", at))
        // From midnight to 04:59; at 05:00 the morning.
        assertEquals(AlarmDay.Tonight, word("2026-12-29", "00:00", "2026-12-28T22:00"))
        assertEquals(AlarmDay.Tonight, word("2026-12-29", "04:59", "2026-12-28T22:00"))
        assertEquals(AlarmDay.Tomorrow, word("2026-12-29", "05:00", "2026-12-28T22:00"))
        assertEquals(AlarmDay.Tomorrow, word("2026-12-29", "07:00", "2026-12-28T23:50"))
        // In the day, as the day is: at 07:00 tomorrow is «Oggi» after midnight, at 23:00 today «Oggi».
        assertEquals(AlarmDay.Today, word("2026-12-29", "07:00", "2026-12-29T00:10"))
        assertEquals(AlarmDay.Today, word("2026-12-28", "23:00", "2026-12-28T22:00"))
        assertEquals(AlarmDay.Today, word("2026-12-28", "15:00", "2026-12-28T10:00"))
        // At 02:00 «svegliami alle 3» rings at three today, in the same night.
        assertEquals(AlarmDay.Tonight, word("2026-12-28", "03:00", "2026-12-28T02:00"))
        // The word may change at noon and at midnight, and the card looks again then.
        assertEquals(millis("2026-12-28T12:00"), nextDayWord(millis("2026-12-28T10:00"), ERRAND_ZONE))
        assertEquals(millis("2026-12-29T00:00"), nextDayWord(millis("2026-12-28T12:00"), ERRAND_ZONE))
        assertEquals(millis("2026-12-29T00:00"), nextDayWord(millis("2026-12-28T22:00"), ERRAND_ZONE))
        assertEquals(millis("2026-12-29T12:00"), nextDayWord(millis("2026-12-29T00:00"), ERRAND_ZONE))
    }

    @Test
    fun `how long a timer is goes in pieces that stay whole`() {
        val say = { part: TimerPart, n: Int -> "$n ${part.name.lowercase()}" }
        fun pieces(seconds: Long) = spanPieces(spanOf(seconds), say, "e %1\$s").joinToString(" | ")
        assertEquals("10 minutes", pieces(600))
        assertEquals("30 minutes", pieces(1800))
        assertEquals("1 hours | e 30 minutes", pieces(5400))
        assertEquals("1 minutes | e 30 seconds", pieces(90))
        assertEquals("1 hours, | 20 minutes | e 30 seconds", pieces(4830))
        assertEquals("24 hours", pieces(86_400))
        assertEquals("1 hours | e 1 seconds", pieces(3601))
        assertEquals(listOf(TimerPart.Seconds to 1), spanOf(1))
    }

    private fun clock(app: String, name: String = app, may: Boolean = true, activity: String = "$app.Set") = ClockApp(app, activity, name, may)

    @Test
    fun `the card is there only with its source on, a clock that sets it, and an alarm still to ring`() {
        val clock = clock("org.clock", "Clock")
        val clocks = ClockApps(timer = clock, alarm = clock)
        val now = LocalDateTime.parse(ERRAND_AT).atZone(ERRAND_ZONE).toInstant().toEpochMilli()
        val all = Group.entries.toSet()
        val timer = errandAt("timer di 10 minuti")
        val alarm = errandAt("sveglia alle 7") as Errand.Alarm
        fun card(errand: Errand?, on: Set<Group> = all, of: ClockApps = clocks, at: Long = now) = clockCard(errand, on, of, at, ERRAND_ZONE)
        assertEquals(Found.Clock(Errand.Timer(600), clock), card(timer))
        assertEquals(Found.Clock(alarm, clock), card(alarm))
        // «Timer e sveglie» off, or no clock that sets it: no card.
        assertNull(card(timer, on = all - Group.Clock))
        assertNull(card(alarm, on = all - Group.Clock))
        assertNull(card(timer, of = ClockApps(alarm = clock)))
        assertNull(card(alarm, of = ClockApps(timer = clock)))
        assertNull(card(timer, of = ClockApps()))
        // An alarm that has rung has none, and nor have the other errands.
        assertNull(card(alarm, at = alarm.rings(ERRAND_ZONE)))
        assertNull(card(errandAt("dov'è Anna")))
        assertNull(card(errandAt("accendi la luce")))
        assertNull(card(null))
        // Without the card the words are those of always: they may go to a music app, as the search under them has «Cerca … in» and
        // the apps to download. Only under the card are they as sure as a sum.
        for (typed in listOf("timer di 10 minuti", "sveglia alle 7", "wake me at 6")) {
            assertTrue(typed, sendable(typed, sum = card(errandAt(typed), on = all - Group.Clock) != null))
            assertTrue(typed, sendable(typed, sum = card(errandAt(typed), of = ClockApps()) != null))
            assertFalse(typed, sendable(typed, sum = card(errandAt(typed)) != null))
        }
    }

    @Test
    fun `the clock that Android opens, if myGlass may ask it, else the one opened more, then by name`() {
        val android = clock("com.android.deskclock", "Orologio", may = false)
        val fossify = clock("org.fossify.clock", "Clock")
        val you = clock("com.clockyou", "Clock You")
        val opened = mapOf("org.fossify.clock" to 2.0, "com.clockyou" to 5.0)
        fun of(vararg all: ClockApp, chosen: String? = null) = chooseClock(all.toList(), chosen) { opened[it] ?: 0.0 }?.app
        assertEquals(null, of())
        assertEquals("com.android.deskclock", of(android))
        assertEquals("com.android.deskclock", of(android, chosen = "com.android.deskclock"))
        // Where the one that Android opens wants a permission that myGlass has not, one that it may ask goes first, the one opened more.
        assertEquals("com.clockyou", of(android, fossify, you, chosen = "com.android.deskclock"))
        assertEquals("org.fossify.clock", of(android, fossify, you, chosen = "org.fossify.clock"))
        assertEquals("org.fossify.clock", of(android, fossify))
        // Opened as much: by name, then by app.
        assertEquals("org.fossify.clock", chooseClock(listOf(you, fossify), null) { 0.0 }?.app)
        assertEquals("a", chooseClock(listOf(clock("b", "Clock"), clock("a", "Clock")), null) { 0.0 }?.app)
        // None that it may ask: among all, the one Android opens, else the same order.
        val other = clock("com.other", "Altro", may = false)
        assertEquals("com.other", of(android, other, chosen = "com.other"))
        assertEquals("com.other", of(other, android))
    }

    @Test
    fun `the accent is on the first row whose button says the verb, as long as it says it, and passes to no other`() {
        val says = mutableMapOf("a" to Verb.Off, "b" to Verb.On, "c" to Verb.On)
        assertEquals("b", accentOf(listOf("a", "b", "c"), says::get, Verb.On, null))
        assertEquals(null, accentOf(listOf("a", "b", "c"), says::get, Verb.Close, null))
        assertEquals("b", accentOf(listOf("a", "b", "c"), says::get, Verb.On, "b"))
        says["b"] = Verb.Off
        assertEquals("touched, it says the other verb: no other row has it", null, accentOf(listOf("a", "b", "c"), says::get, Verb.On, "b"))
        val accent = Accent(Verb.On)
        assertEquals("c", accent.of(listOf("a", "b", "c"), says::get))
        accent.drawn("c")
        // A row that comes before it later does not take it.
        says["a"] = Verb.On
        assertEquals("c", accent.of(listOf("a", "b", "c"), says::get))
        accent.drawn("a")
        assertEquals("c", accent.held)
        assertEquals(null, Accent(null).of(listOf("a"), says::get))
    }

    @Test
    fun `random words never fail, and never take long`() {
        val words = (
            "dov'è dove è si trova sta where is where's accendi spegni apri chiudi turn on off switch open close timer di da per a for of " +
                "attiva imposta metti avvia fai partire set start sveglia svegliami alarm wake me up alle at tra 7 10 1h30 1,5 mezz'ora quarto " +
                "un una il la le the e and , . ? ! ' - « » minuti ore secondi min h hours minutes seconds domani oggi stasera giovedì ogni " +
                "per favore grazie please thanks Anna luce cucina 23:59 6:45 7am pm novanta sixty mezza mezzo meno 🎂 \u200D ْ e̊"
            ).split(' ')
        val random = Random(28)
        val typed = List(20_000) { List(random.nextInt(1, 12)) { words[random.nextInt(words.size)] }.joinToString(if (random.nextBoolean()) " " else "") } +
            List(2_000) { String(CharArray(random.nextInt(0, 60)) { random.nextInt(0, 0x3000).toChar() }) }
        fun time(text: String): Double {
            val start = System.nanoTime()
            errandAt(text)
            lengthOf(text)
            return (System.nanoTime() - start) / 1e6
        }
        // Once through all of them, which is where one would fail; then the slowest again, the best of a few: the rest of the machine
        // is not what is measured.
        val slow = typed.map { it to time(it) }.sortedByDescending { it.second }.take(20).map { it.first }
        val slowest = slow.maxOf { text -> List(5) { time(text) }.min() }
        println("errand: ${typed.size} random sentences, the slowest in %.2f ms".format(Locale.ROOT, slowest))
        assertTrue("$slowest", slowest < 10)
    }
}
