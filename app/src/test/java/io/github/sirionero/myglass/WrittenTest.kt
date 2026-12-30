package io.github.sirionero.myglass

import io.github.sirionero.myglass.search.Clue
import io.github.sirionero.myglass.search.LONGEST_WRITTEN
import io.github.sirionero.myglass.search.Written
import io.github.sirionero.myglass.search.monthFirst
import io.github.sirionero.myglass.search.writtenIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import kotlin.random.Random

/** Thursday 14 January 2027, at half past ten in the morning: when the phrases of these tests are typed, unless they say otherwise. */
internal const val WRITTEN_AT = "2027-01-14T10:30"
internal val WRITTEN_ZONE: ZoneId = ZoneId.of("Europe/Rome")

/**
 * What [writtenIn] finds in [typed], typed [at] in [zone] on a phone of [locale], as a line: «dentista | 2027-01-19 15:00», «ferie |
 * 2027-08-03..2027-08-10», «yoga | 2027-01-15 09:00-10:00 (60m) FREQ=WEEKLY;BYDAY=FR»; «-» where it finds none.
 */
internal fun writtenLine(typed: String, at: String = WRITTEN_AT, locale: Locale = Locale.ITALY, zone: ZoneId = WRITTEN_ZONE): String =
    writtenIn(typed, LocalDateTime.parse(at).atZone(zone).toInstant().toEpochMilli(), zone, locale)?.line() ?: "-"

internal fun Written.line(): String = buildString {
    append(title).append(" | ").append(first)
    if (last != first) append("..").append(last)
    begin?.let { append(' ').append(it) }
    end?.let { append('-').append(it) }
    lasts?.let { append(" (").append(it.toMinutes()).append("m)") }
    every?.let { append(' ').append(it.rule) }
}

/**
 * The rules of the events written in words (search/Written.kt, .claude/note/ricerca-scrivere.md): what they say where the words are
 * not enough, and where they say nothing. The phrases as people write them are in WrittenPhrasesTest.
 */
class WrittenTest {
    @Test
    fun `an hour without a day is the next that comes`() {
        assertEquals("dentista | 2027-01-14 15:00", writtenLine("dentista alle 15"))
        assertEquals("dentista | 2027-01-15 15:00", writtenLine("dentista alle 15", at = "2027-01-14T16:00"))
        // At the minute itself it is over.
        assertEquals("dentista | 2027-01-15 15:00", writtenLine("dentista alle 15", at = "2027-01-14T15:00"))
        assertEquals("dentista | 2027-01-15 00:30", writtenLine("dentista alle 00:30"))
        // At midnight, the end of the day it is on.
        assertEquals("festa | 2027-01-15 00:00", writtenLine("festa a mezzanotte"))
    }

    @Test
    fun `an hour that can be read two ways is the usual one`() {
        // From 1 to 6 of the afternoon, from 7 to 11 of the morning, 12 at noon.
        assertEquals("riunione | 2027-01-14 13:00", writtenLine("riunione alle 1"))
        assertEquals("riunione | 2027-01-14 15:00", writtenLine("riunione alle 3"))
        assertEquals("riunione | 2027-01-14 18:00", writtenLine("riunione alle 6"))
        assertEquals("riunione | 2027-01-15 07:00", writtenLine("riunione alle 7"))
        assertEquals("riunione | 2027-01-14 11:00", writtenLine("riunione alle 11"))
        assertEquals("riunione | 2027-01-14 12:00", writtenLine("riunione alle 12"))
        assertEquals("riunione | 2027-01-15 09:00", writtenLine("riunione alle 9"))
        // Not where the minutes, a zero, the day or the words say which.
        assertEquals("riunione | 2027-01-15 06:45", writtenLine("riunione alle 06:45"))
        assertEquals("riunione | 2027-01-14 20:00", writtenLine("riunione alle 8 di sera"))
        assertEquals("riunione | 2027-01-15 06:00", writtenLine("riunione alle 6 di mattina"))
        assertEquals("riunione | 2027-01-14 15:00", writtenLine("riunione alle 3 del pomeriggio"))
        assertEquals("riunione | 2027-01-15 03:00", writtenLine("riunione alle 3 di notte"))
        assertEquals("riunione | 2027-01-17 02:00", writtenLine("riunione sabato notte alle 2"))
        assertEquals("meeting | 2027-01-15 07:00", writtenLine("meeting at 7am"))
        assertEquals("meeting | 2027-01-14 19:00", writtenLine("meeting at 7pm"))
        assertEquals("riunione | 2027-01-14 19:00", writtenLine("riunione alle 19"))
    }

    @Test
    fun `today at nine is the nine that is still to come`() {
        assertEquals("riunione | 2027-01-14 21:00", writtenLine("riunione oggi alle 9", at = "2027-01-14T19:00"))
        assertEquals("riunione | 2027-01-14 09:00", writtenLine("riunione oggi alle 9", at = "2027-01-14T08:00"))
        // Both over: what is written is today, and the usual one of the two.
        assertEquals("riunione | 2027-01-14 09:00", writtenLine("riunione oggi alle 9", at = "2027-01-14T22:00"))
        // Without «oggi», tomorrow morning.
        assertEquals("riunione | 2027-01-15 09:00", writtenLine("riunione alle 9", at = "2027-01-14T19:00"))
        // A part of today that is over is still today: it is what is written.
        assertEquals("palestra | 2027-01-14 09:00", writtenLine("palestra stamattina"))
    }

    @Test
    fun `an hour of the small hours, in the evening or the night of a day, is in the night after it`() {
        // Friday 15 January, at ten past eleven in the evening: with the zero as without it.
        val late = "2027-01-15T23:10"
        assertEquals("turno | 2027-01-16 02:00", writtenLine("turno stanotte alle 02:00", at = late))
        assertEquals("turno | 2027-01-16 02:00", writtenLine("turno stanotte alle 2", at = late))
        assertEquals("volo | 2027-01-16 01:30", writtenLine("volo stanotte alle 01:30", at = late))
        assertEquals("partita | 2027-01-16 00:30", writtenLine("partita stasera alle 00:30", at = late))
        assertEquals("festa | 2027-01-17 00:30", writtenLine("festa sabato sera alle 00:30", at = late))
        assertEquals("festa | 2027-01-17 01:00", writtenLine("festa sabato notte alle 01:00", at = late))
        assertEquals("festa | 2027-01-17 01:00", writtenLine("festa domani notte alle 01:00", at = late))
        assertEquals("festa | 2027-01-17 01:00", writtenLine("festa domani notte alle 1", at = late))
        // In the evening, from one to three.
        assertEquals("festa | 2027-01-16 01:00", writtenLine("festa stasera all'una", at = "2027-01-15T18:10"))
        assertEquals("festa | 2027-01-17 01:00", writtenLine("festa sabato sera alle 1", at = "2027-01-15T18:10"))
        assertEquals("festa | 2027-01-15 17:00", writtenLine("festa stasera alle 5", at = "2027-01-15T12:00"))
        // Tonight it can still be to come, just after midnight.
        assertEquals("turno | 2027-01-15 02:00", writtenLine("turno stanotte alle 02:00", at = "2027-01-15T00:10"))
        // «di notte» after the hour is the small hours of the day that is said.
        assertEquals("festa | 2027-01-16 03:00", writtenLine("sabato alle 3 di notte festa", at = "2027-01-15T18:10"))
    }

    @Test
    fun `the title says the half of the day of an hour that can be read two ways`() {
        assertEquals("cena | 2027-01-14 20:00", writtenLine("cena alle 8"))
        assertEquals("cinema | 2027-01-14 21:00", writtenLine("cinema alle 9"))
        assertEquals("aperitivo | 2027-01-15 19:00", writtenLine("aperitivo domani alle 7"))
        assertEquals("colazione | 2027-01-15 06:00", writtenLine("colazione alle 6"))
        assertEquals("serata giochi | 2027-01-16 21:00", writtenLine("serata giochi sabato alle 9"))
        assertEquals("dinner | 2027-01-15 20:00", writtenLine("dinner tomorrow at 8"))
        // Both halves in the title say neither.
        assertEquals("colazione e cena | 2027-01-15 08:00", writtenLine("colazione e cena alle 8"))
        // Not against what the hour says.
        assertEquals("cena | 2027-01-15 08:00", writtenLine("cena alle 8 di mattina"))
        // What leaves early leaves in the morning, from 4 to 7.
        assertEquals("volo | 2027-01-15 06:00", writtenLine("volo domani alle 6"))
        assertEquals("treno | 2027-01-15 06:45", writtenLine("treno alle 6:45"))
        assertEquals("partenza | 2027-01-15 04:00", writtenLine("partenza alle 4"))
        assertEquals("sveglia | 2027-01-15 07:00", writtenLine("sveglia alle 7"))
        assertEquals("flight | 2027-01-15 05:00", writtenLine("flight at 5"))
        assertEquals("alarm | 2027-01-15 06:00", writtenLine("alarm at 6"))
        // So do all the words of an alarm, as «sveglia» does.
        assertEquals("svegliami | 2027-01-15 06:00", writtenLine("svegliami alle 6"))
        assertEquals("svegliarmi | 2027-01-15 05:00", writtenLine("svegliarmi alle 5"))
        assertEquals("svegliaci | 2027-01-15 06:30", writtenLine("svegliaci alle 6:30"))
        assertEquals("sveglie | 2027-01-15 06:00", writtenLine("sveglie alle 6"))
        assertEquals("wake me up | 2027-01-15 06:00", writtenLine("wake me up at 6"))
        assertEquals("wake me up | 2027-01-15 06:30", writtenLine("wake me up at 6:30"))
        assertEquals("wake us | 2027-01-15 05:00", writtenLine("wake us at 5"))
        assertEquals("alarms | 2027-01-15 05:00", writtenLine("alarms at 5"))
        assertEquals("metti le sveglie | 2027-01-15 06:00", writtenLine("metti le sveglie alle 6"))
        // The words of early are of an alarm too: «sveglie» and «alarms» with them leave early.
        assertEquals("metti le sveglie presto | 2027-01-15 06:00", writtenLine("metti le sveglie presto alle 6"))
        assertEquals("metti le sveglie molto presto | 2027-01-15 06:00", writtenLine("metti le sveglie molto presto alle 6"))
        assertEquals("set alarms early | 2027-01-15 05:00", writtenLine("set alarms early at 5"))
        assertEquals("check alarms early | 2027-01-14 17:00", writtenLine("check alarms early at 5"))
        // And who they are for, and whose.
        assertEquals("set up alarms | 2027-01-15 06:00", writtenLine("set up alarms at 6"))
        assertEquals("set me up alarms | 2027-01-15 06:00", writtenLine("set me up alarms at 6"))
        assertEquals("set my alarms | 2027-01-15 05:00", writtenLine("set my alarms at 5"))
        assertEquals("metti le mie sveglie | 2027-01-15 06:00", writtenLine("metti le mie sveglie alle 6"))
        // A wake for somebody who has died is of the evening, and so is what wakes nobody; what is done with the alarms is of the day.
        assertEquals("funeral wake | 2027-01-14 18:00", writtenLine("funeral wake at 6"))
        assertEquals("wake for grandpa | 2027-01-14 17:00", writtenLine("wake for grandpa at 5"))
        assertEquals("the wake | 2027-01-14 16:00", writtenLine("the wake at 4"))
        assertEquals("check alarms | 2027-01-14 17:00", writtenLine("check alarms at 5"))
        assertEquals("comprare sveglie | 2027-01-14 17:00", writtenLine("comprare sveglie alle 5"))
        assertEquals("aereo per Napoli | 2027-04-02 06:50", writtenLine("aereo per Napoli il 2 aprile alle 6:50"))
        assertEquals("aereo | 2027-01-15 06:00", writtenLine("aereo domani alle 6"))
        assertEquals("aereo per Londra | 2027-01-15 05:40", writtenLine("aereo per Londra alle 5:40"))
        assertEquals("volo | 2027-01-14 15:00", writtenLine("volo alle 3"))
        assertEquals("treno | 2027-01-14 18:00", writtenLine("treno alle 6 di sera"))
        assertEquals("riunione | 2027-01-14 18:00", writtenLine("riunione alle 6"))
    }

    @Test
    fun `a day that is over this year is of the next one`() {
        assertEquals("ferie | 2028-01-12", writtenLine("ferie 12 gennaio"))
        assertEquals("ferie | 2027-01-14", writtenLine("ferie 14 gennaio"))
        assertEquals("ferie | 2027-01-15", writtenLine("ferie 15 gennaio"))
        assertEquals("ferie | 2028-01-01", writtenLine("ferie 1 gennaio", at = "2027-12-31T23:00"))
        // An hour of today that is over: the next day that it can be, of what is written.
        assertEquals("ferie | 2028-01-14 09:00", writtenLine("ferie 14 gennaio alle 9"))
        assertEquals("dentista | 2027-02-14 09:00", writtenLine("dentista il 14 alle 9"))
        // A year that is written is not changed: an event before today is what is asked.
        assertEquals("dentista | 2027-01-12", writtenLine("dentista 12/1/2027"))
    }

    @Test
    fun `days that go on are those that began`() {
        // On 30 December, the holidays that began on the 28th; those over this year are of the next one.
        assertEquals("ferie | 2026-12-28..2027-01-06", writtenLine("ferie dal 28 dicembre al 6 gennaio", at = "2026-12-30T10:00"))
        assertEquals("ferie | 2026-12-28..2027-01-06", writtenLine("ferie dal 28 al 6 gennaio", at = "2026-12-30T10:00"))
        assertEquals("ferie | 2027-01-10..2027-01-20", writtenLine("ferie dal 10 al 20 gennaio"))
        assertEquals("ferie | 2027-01-10..2027-01-20", writtenLine("ferie dal 10 al 20"))
        assertEquals("ferie | 2028-01-01..2028-01-10", writtenLine("ferie dal 1 al 10 gennaio"))
    }

    @Test
    fun `the 31st of a month without it is of the next month that has it`() {
        assertEquals("affitto | 2027-03-31", writtenLine("affitto il 31", at = "2027-02-03T10:00"))
        assertEquals("affitto | 2027-03-30", writtenLine("affitto il 30", at = "2027-02-03T10:00"))
        assertEquals("affitto | 2027-03-29", writtenLine("affitto il 29", at = "2027-02-03T10:00"))
        assertEquals("affitto | 2028-02-29", writtenLine("affitto il 29", at = "2028-02-03T10:00"))
        assertEquals("affitto | 2027-05-31", writtenLine("affitto il 31", at = "2027-04-10T10:00"))
        assertEquals("affitto | 2027-01-31", writtenLine("affitto il 31"))
    }

    @Test
    fun `the 29th of February is of the next year that has it`() {
        assertEquals("festa | 2028-02-29", writtenLine("festa 29 febbraio"))
        assertEquals("festa | 2032-02-29", writtenLine("festa 29 febbraio", at = "2028-03-01T10:00"))
        assertEquals("festa | 2028-02-29", writtenLine("festa 29/2"))
        assertEquals("-", writtenLine("festa 29/2/2027"))
    }

    @Test
    fun `a day that can't be is nothing`() {
        for (typed in listOf("visita 31 aprile", "visita il 30 febbraio", "visita 32 gennaio", "visita 13/13", "visita 31/4", "visita 0/1"))
            assertEquals(typed, "-", writtenLine(typed))
        // A year far away is a year of something else: «4 marzo 1943».
        for (typed in listOf("compleanno 12/1/1990", "compleanno 12/1/2040", "compleanno 4 marzo 1943", "compleanno 12/1/26"))
            assertEquals(typed, "-", writtenLine(typed))
        assertEquals("compleanno | 2037-01-12", writtenLine("compleanno 12/1/2037"))
    }

    @Test
    fun `a day and a month in numbers are in the order of the country`() {
        assertEquals("dentista | 2028-01-12", writtenLine("dentista 12/1"))
        assertEquals("dentista | 2028-01-12", writtenLine("dentista 12/1", locale = Locale.UK))
        assertEquals("dentista | 2027-12-01", writtenLine("dentista 12/1", locale = Locale.US))
        assertEquals("dentista | 2027-12-01", writtenLine("dentista 1/12"))
        // Where only the other order can be, that one.
        assertEquals("dentista | 2027-12-25", writtenLine("dentista 25/12", locale = Locale.US))
        assertEquals("dentista | 2027-01-18", writtenLine("dentista 1/18"))
        assertEquals("dentista | 2027-03-05", writtenLine("dentista 2027-03-05", locale = Locale.US))
        assertEquals("dentista | 2027-03-05", writtenLine("dentista 05.03.2027"))
        assertEquals("dentista | 2027-05-03", writtenLine("dentista 05.03.2027", locale = Locale.US))
        assertTrue(monthFirst(Locale.US))
        assertTrue(monthFirst(Locale.JAPAN))
        for (locale in listOf(Locale.ITALY, Locale.UK, Locale.GERMANY, Locale.FRANCE, Locale.forLanguageTag("es-ES"), Locale.forLanguageTag("it-CH")))
            assertFalse("$locale", monthFirst(locale))
        // The language of the phone doesn't change the words.
        assertEquals("dentist | 2027-01-19 15:00", writtenLine("dentist martedì alle 15", locale = Locale.JAPAN))
        assertEquals("dentista | 2027-01-19 15:00", writtenLine("dentista Tuesday at 3pm", locale = Locale.GERMANY))
    }

    @Test
    fun `a day of the week is the next that comes, the first after today where it is the «prossimo» one, and «next» is of next week`() {
        assertEquals("dentista | 2027-01-14", writtenLine("dentista giovedì"))
        assertEquals("dentista | 2027-01-14 15:00", writtenLine("dentista giovedì alle 15"))
        assertEquals("dentista | 2027-01-21 09:00", writtenLine("dentista giovedì alle 9"))
        assertEquals("dentista | 2027-01-15", writtenLine("dentista venerdì"))
        assertEquals("dentista | 2027-01-15", writtenLine("dentista questo venerdì"))
        // «venerdì prossimo» on a Thursday is tomorrow (the Crusca: «giovedì prossimo», said on a Wednesday, is the day after).
        assertEquals("dentista | 2027-01-15", writtenLine("dentista venerdì prossimo"))
        assertEquals("dentista | 2027-01-15", writtenLine("dentista il prossimo venerdì"))
        assertEquals("dentista | 2027-01-21", writtenLine("dentista giovedì prossimo"))
        assertEquals("dentista | 2027-01-18", writtenLine("dentista lunedì prossimo"))
        assertEquals("dentista | 2027-01-15 15:00", writtenLine("dentista venerdì prossimo alle 15"))
        // On Thursday 31 December, the 1st of January; on Friday, a week later.
        assertEquals("dentista | 2027-01-01 15:00", writtenLine("dentista venerdì prossimo alle 15", at = "2026-12-31T10:00"))
        assertEquals("dentista | 2027-01-08 15:00", writtenLine("dentista venerdì prossimo alle 15", at = "2027-01-01T10:00"))
        // Of next week: «della prossima settimana», and «next» in English, where «this» and «next» are two.
        assertEquals("dentista | 2027-01-22", writtenLine("dentista venerdì della prossima settimana"))
        assertEquals("dentista | 2027-01-18", writtenLine("dentista lunedì della prossima settimana"))
        assertEquals("dentist | 2027-01-22", writtenLine("dentist next Friday"))
        assertEquals("dentist | 2027-01-22", writtenLine("dentist Friday next week"))
        assertEquals("dentist | 2027-01-15", writtenLine("dentist this Friday"))
        // On Sunday the next week begins tomorrow.
        assertEquals("dentista | 2027-01-18", writtenLine("dentista lunedì prossimo", at = "2027-01-17T10:00"))
        assertEquals("dentista | 2027-01-24", writtenLine("dentista domenica prossima", at = "2027-01-17T10:00"))
        assertEquals("dentist | 2027-01-18", writtenLine("dentist next Monday", at = "2027-01-17T10:00"))
    }

    @Test
    fun `next week is said after the day or before it`() {
        // On Monday 22 February: Tuesday 2 March, not tomorrow.
        val monday = "2027-02-22T07:05"
        assertEquals("dentista | 2027-03-02", writtenLine("dentista martedì la prossima settimana", at = monday))
        assertEquals("dentista | 2027-03-02", writtenLine("dentista martedì settimana prossima", at = monday))
        assertEquals("dentista | 2027-03-02 15:00", writtenLine("dentista martedì la settimana prossima alle 15", at = monday))
        assertEquals("dentista | 2027-03-02 15:00", writtenLine("dentista la prossima settimana martedì alle 15", at = monday))
        assertEquals("dentist | 2027-03-02", writtenLine("dentist Tuesday the following week", at = monday))
        assertEquals("dentist | 2027-03-02 15:00", writtenLine("dentist next week on Tuesday at 3pm", at = monday))
        // «la prossima domenica» as «il prossimo lunedì»: the first after today, and the article goes with it.
        assertEquals("pranzo | 2027-02-28", writtenLine("pranzo la prossima domenica", at = monday))
        assertEquals("dentista | 2027-02-23", writtenLine("dentista il prossimo martedì", at = monday))
    }

    @Test
    fun `next week, next month and next year apart from the day move it there, and with no day are nothing`() {
        // On Tuesday 9 March: the day of the week of next week, before it or after it, with words between.
        val tuesday = "2027-03-09T12:00"
        assertEquals("riunione | 2027-03-19 10:00", writtenLine("la settimana prossima riunione venerdì alle 10", at = tuesday))
        assertEquals("riunione | 2027-03-19 10:00", writtenLine("la prossima settimana riunione venerdì alle 10", at = tuesday))
        assertEquals("cena | 2027-03-19", writtenLine("settimana prossima cena venerdì", at = tuesday))
        assertEquals("dentista | 2027-03-19 10:00", writtenLine("dentista venerdì alle 10 la settimana prossima", at = tuesday))
        assertEquals("dentist | 2027-03-16 15:00", writtenLine("next week dentist tuesday 3pm", at = tuesday, locale = Locale.US))
        assertEquals("ferie | 2027-03-15..2027-03-19", writtenLine("la settimana prossima ferie da lunedì a venerdì", at = tuesday))
        assertEquals("dentista | 2027-03-16 10:00", writtenLine("la settimana prossima dentista il 16 alle 10", at = tuesday))
        // On 3 March, «il mese prossimo» and «il 5» are 5 April; «l'anno prossimo» and «12 marzo» are of 2028.
        val third = "2027-03-03T10:00"
        assertEquals("dentista | 2027-04-05 10:00", writtenLine("il mese prossimo dentista il 5 alle 10", at = third))
        assertEquals("ferie | 2027-04-03..2027-04-10", writtenLine("il mese prossimo ferie dal 3 al 10", at = third))
        assertEquals("compleanno | 2028-03-12", writtenLine("l'anno prossimo compleanno 12 marzo", at = tuesday))
        // Right after the day.
        assertEquals("dentista | 2027-04-05 10:00", writtenLine("dentista il 5 del mese prossimo alle 10", at = third))
        assertEquals("dentista | 2027-04-05 10:00", writtenLine("dentista il 5 del prossimo mese alle 10", at = third))
        assertEquals("dentist | 2027-04-05", writtenLine("dentist on the 5th of next month", at = third, locale = Locale.US))
        assertEquals("affitto | 2027-04-01", writtenLine("affitto il primo del mese prossimo", at = third))
        assertEquals("compleanno | 2028-03-12", writtenLine("compleanno il 12 marzo dell'anno prossimo", at = tuesday))
        assertEquals("matrimonio | 2028-06-12", writtenLine("matrimonio il 12 giugno del prossimo anno", at = tuesday))
        assertEquals("wedding | 2028-06-12", writtenLine("wedding June 12 next year", at = tuesday, locale = Locale.US))
        // Where it says that something begins then, from the first day of it.
        assertEquals("palestra | 2027-03-15 FREQ=WEEKLY;BYDAY=MO", writtenLine("palestra ogni lunedì dalla settimana prossima", at = "2027-03-08T08:00"))
        assertEquals("yoga | 2027-04-06 FREQ=WEEKLY;BYDAY=TU", writtenLine("yoga ogni martedì dal mese prossimo", at = tuesday))
        assertEquals("yoga | 2027-04-06 FREQ=WEEKLY;BYDAY=TU", writtenLine("yoga every tuesday starting next month", at = tuesday, locale = Locale.US))
        // The name of something, not a time: what is around it is read as ever.
        assertEquals("la prossima settimana bianca | 2028-02-03..2028-02-10", writtenLine("la prossima settimana bianca dal 3 al 10 febbraio", at = tuesday))
        assertEquals("la prossima settimana di ferie | 2027-08-03..2027-08-10", writtenLine("la prossima settimana di ferie dal 3 al 10 agosto", at = tuesday))
        // With no day, with a day that is not in it, with a day «of» it that may be before it: nothing, not a day that is wrong.
        val nothing = listOf(
            "riunione il mese prossimo alle 10", "dentist next month at 3pm", "riunione l'anno prossimo alle 10", "la settimana prossima riunione",
            "next week dentist tomorrow", "la settimana prossima dentista il 26 alle 10", "dentista il 31 del mese prossimo",
            "il menu della settimana prossima va fatto venerdì alle 10", "riunione sul budget del mese prossimo venerdì alle 10",
            "palestra ogni giorno la settimana prossima",
        )
        for (one in nothing) assertEquals(one, "-", writtenLine(one, at = tuesday))
    }

    @Test
    fun `a day alone is read too, and the event says what it was understood by`() {
        val now = LocalDateTime.parse(WRITTEN_AT).atZone(WRITTEN_ZONE).toInstant().toEpochMilli()
        fun by(typed: String) = writtenIn(typed, now, WRITTEN_ZONE, Locale.ITALY)?.by
        // An hour, or a date with its month: what the drawing shows as an event.
        for (typed in listOf("dentista martedì alle 15", "cena 20:30", "riunione dalle 9", "chiamare Luca tra due ore", "pillola ogni giorno alle 8", "meeting at 3pm"))
            assertEquals(typed, Clue.Hour, by(typed))
        for (typed in listOf("ferie 12 gennaio", "dentista 12/1", "ferie dal 3 al 10 agosto", "compleanno ogni anno il 3 marzo", "cena venerdì 17 settembre", "dal 28 al 3 gennaio ferie"))
            assertEquals(typed, Clue.Date, by(typed))
        // A day alone, that who shows it decides about: «dentista giovedì» is an event, «meteo domani» is looked for.
        for (typed in listOf("dentista giovedì", "farmacia aperta domenica", "yoga ogni lunedì", "dentista lunedì 18", "ferie da lunedì a venerdì"))
            assertEquals(typed, Clue.Weekday, by(typed))
        for (typed in listOf("meteo domani", "cena stasera", "cena domani sera", "chiamare Luca tra tre giorni"))
            assertEquals(typed, Clue.FromToday, by(typed))
        for (typed in listOf("compleanno di Marco il 12", "affitto il primo del mese", "affitto il 5 di ogni mese", "ferie dal 3 al 10"))
            assertEquals(typed, Clue.DayNumber, by(typed))
        for (typed in listOf("affitto ogni mese", "piante ogni 3 giorni"))
            assertEquals(typed, Clue.Often, by(typed))
        assertEquals("meteo | 2027-01-15", writtenLine("meteo domani"))
        assertEquals("farmacia aperta | 2027-01-17", writtenLine("farmacia aperta domenica"))
    }

    @Test
    fun `the day beside an hour, as it is written in a hurry`() {
        assertEquals("visita | 2027-01-15 10:00", writtenLine("visita il giorno 15 alle 10"))
        assertEquals("visita | 2027-03-15 10:00", writtenLine("visita giorno 15 marzo alle 10"))
        // A day cut short right after an hour.
        assertEquals("dentist | 2027-01-19 15:00", writtenLine("dentist 3pm tue"))
        assertEquals("flight | 2027-01-16 06:40", writtenLine("flight 06:40 sat"))
        assertEquals("dentista | 2027-01-20 15:00", writtenLine("dentista merc alle 15"))
        assertEquals("dentista | 2027-01-14 15:00", writtenLine("dentista giov alle 15"))
        // A day and a month with a dot or a dash, beside an hour only: alone they are a price or a version.
        assertEquals("dentista | 2027-02-24 09:30", writtenLine("dentista 24.02 9:30"))
        assertEquals("dentista | 2027-02-24 09:30", writtenLine("dentista alle 9:30 il 24.02"))
        assertEquals("dentista | 2027-02-24 10:00", writtenLine("dentista 24-02 alle 10"))
        assertEquals("dentista | 2027-05-03 15:00", writtenLine("dentista 3.5. alle 15"))
        assertEquals("-", writtenLine("costa 24.02"))
        assertEquals("rilascio versione 2.10 | 2027-01-14 15:00", writtenLine("rilascio versione 2.10 alle 15"))
        assertEquals("rilascio versione 2.10 | 2027-01-14 15:00", writtenLine("alle 15 rilascio versione 2.10"))
        // With a month of one digit, where a dot after it or an article before it says that it is one.
        assertEquals("dentista | 2027-03-16 10:00", writtenLine("dentista il 16.3 alle 10"))
        assertEquals("dentista | 2028-01-05 10:00", writtenLine("dentista il 5-1 alle 10"))
        assertEquals("dinner | 2027-01-15 20:00", writtenLine("dinner tmrw at 8"))
        assertEquals("dentista | 2027-01-15 15:00", writtenLine("dmn alle 15 dentista"))
        assertEquals("party | 2027-01-14 20:00", writtenLine("party tonite"))
        // «Gio» and «Dom» with a capital, after the start, are names; the other days cut short are days with a capital too.
        assertEquals("cena con Gio | 2027-01-14 20:00", writtenLine("cena con Gio alle 20"))
        assertEquals("dinner with Dom | 2027-01-14 20:00", writtenLine("dinner with Dom at 8"))
        assertEquals("cena | 2027-01-14 20:00", writtenLine("Gio alle 20 cena"))
        // On Tuesday 9 March at noon.
        val tuesday = "2027-03-09T12:00"
        assertEquals("dentista | 2027-03-15 15:00", writtenLine("dentista Lun alle 15", at = tuesday))
        assertEquals("cena | 2027-03-13 20:30", writtenLine("cena Sab 20:30", at = tuesday))
        assertEquals("Riunione | 2027-03-10 09:30", writtenLine("Riunione Mer 9:30", at = tuesday))
        assertEquals("dentista | 2027-03-12 15:00", writtenLine("dentista Ven alle 15", at = tuesday))
        assertEquals("dentista | 2027-03-10 15:00", writtenLine("dentista Merc alle 15", at = tuesday))
        assertEquals("dentista | 2027-03-11 15:00", writtenLine("dentista Giov alle 15", at = tuesday))
    }

    @Test
    fun `an hour with no day is nothing where what is left looks like a day`() {
        // A day with a letter wrong, a number alone, a week: the day would be today or tomorrow, and may be another.
        val typed = listOf(
            "dentista mertedi alle 15", "dentista domanj alle 15", "dentista sabto alle 15", "dentista domenca alle 15", "dentista venrdi alle 15",
            "dentista 24 febbriao alle 15", "dentist tomorow at 3pm", "dentist wednsday at 3pm", "dentist thrusday at 3pm", "dentista 9 alle 16:30",
            "dentista 9. alle 16:30", "riunione settimana prossima alle 15", "brunch weekend alle 11", "dentist at 3pm, Tue", "riunione marzo alle 15",
            "una domenica alle 10", "dentista mar alle 15", "dentista mart 15:00", "dentista Mar. alle 15", "mar alle 15 dentista",
            "alle 15 dentista 12-04", "15.30 visita 12.04", "alle 15 dentista il 16.3", "alle 15 dentista 3.5.", "alle 20 cena per 12.04",
        )
        for (one in typed) assertEquals(one, "-", writtenLine(one, at = "2027-02-22T07:05"))
        // Not a word that is no day, a count, a name with its number, a name, a street, a room, a version, a score.
        val events = listOf(
            "aprire il negozio alle 9" to "aprire il negozio", "pranzo salato alle 13" to "pranzo salato", "saggio di danza alle 17" to "saggio di danza",
            "cena per 4 alle 20" to "cena per 4", "Meeting in room 3 at 4" to "Meeting in room 3", "cinema Apollo 13 alle 21" to "cinema Apollo 13",
            "cena con Domenico alle 20" to "cena con Domenico", "riunione con Paolo Marzo alle 15" to "riunione con Paolo Marzo",
            "Ruby Tuesday alle 15" to "Ruby Tuesday", "appuntamento in via 20 settembre alle 15" to "appuntamento in via 20 settembre",
            "sun cream at 3pm" to "sun cream", "Monday.com demo alle 15" to "Monday.com demo", "cena al Mar Nero alle 20" to "cena al Mar Nero",
            "riunione alle 10 sala 3-4" to "riunione sala 3-4", "aggiornamento 5.1 alle 10" to "aggiornamento 5.1", "partita 3-1 alle 21" to "partita 3-1",
        )
        for ((one, title) in events) assertEquals(one, title, writtenLine(one, at = "2027-02-22T07:05").substringBefore(" |"))
        // With a day, what is left is the title.
        assertEquals("dentista mertedi | 2027-02-23 15:00", writtenLine("dentista mertedi domani alle 15", at = "2027-02-22T07:05"))
    }

    @Test
    fun `a day of the week and one of the month say the same day, or nothing`() {
        assertEquals("dentista | 2027-01-18", writtenLine("dentista lunedì 18"))
        assertEquals("dentista | 2027-01-19 10:00", writtenLine("dentista martedì 19 gennaio alle 10"))
        assertEquals("-", writtenLine("dentista lunedì 19"))
        assertEquals("-", writtenLine("cena venerdì 17"))
        assertEquals("cena | 2027-09-17", writtenLine("cena venerdì 17 settembre"))
        assertEquals("cena | 2027-01-15", writtenLine("cena domani venerdì"))
        assertEquals("-", writtenLine("cena domani lunedì"))
        assertEquals("cena | 2027-01-14", writtenLine("cena oggi giovedì"))
    }

    @Test
    fun `hours from one to another`() {
        assertEquals("yoga | 2027-01-15 09:00-10:00", writtenLine("yoga dalle 9 alle 10"))
        assertEquals("yoga | 2027-01-14 18:00-19:30", writtenLine("yoga dalle 18 alle 19:30"))
        // The begin is in the half of the day of the end.
        assertEquals("palestra | 2027-01-14 19:00-20:00", writtenLine("palestra dalle 7 alle 8 di sera"))
        assertEquals("meeting | 2027-01-14 15:00-16:00", writtenLine("meeting 3-4pm"))
        assertEquals("meeting | 2027-01-15 09:00-17:00", writtenLine("meeting from 9 to 5"))
        // Before an hour of 24 hours, or noon, one from 1 to 6 is of the morning where the afternoon would not come before it.
        assertEquals("turno | 2027-01-15 06:00-14:00", writtenLine("turno dalle 6 alle 14 domani"))
        assertEquals("lavoro | 2027-01-15 05:00-13:00", writtenLine("lavoro dalle 5 alle 13"))
        assertEquals("lavoro | 2027-01-15 06:00-18:00", writtenLine("lavoro dalle 6 alle 18"))
        assertEquals("lavoro | 2027-01-15 06:00-12:00", writtenLine("lavoro dalle 6 alle 12"))
        assertEquals("turno | 2027-01-15 06:00-14:00", writtenLine("turno domani 6:00-14:00"))
        assertEquals("turno | 2027-01-15 06:30-14:30", writtenLine("turno domani dalle 6.30 alle 14.30"))
        assertEquals("turno | 2027-01-15 06:00-14:00", writtenLine("turno ore 6-14"))
        assertEquals("turno | 2027-01-15 06:00-08:00", writtenLine("turno dalle 6 alle 08:00"))
        assertEquals("shift | 2027-01-15 06:00-14:00", writtenLine("shift tomorrow from 6 to 14"))
        // Of the afternoon where it comes before the end; where the title says the evening, «alle 12» is midnight.
        assertEquals("riunione | 2027-01-14 15:00-17:00", writtenLine("riunione dalle 3 alle 17"))
        assertEquals("cena | 2027-01-14 18:00-21:00", writtenLine("cena dalle 6 alle 21"))
        assertEquals("festa | 2027-01-14..2027-01-15 18:00-00:00", writtenLine("festa dalle 6 alle 12"))
        assertEquals("festa | 2027-01-14..2027-01-15 21:00-00:00", writtenLine("festa dalle 9 alle 12"))
        // An end before the begin is on the next day.
        assertEquals("turno | 2027-01-14..2027-01-15 22:00-06:00", writtenLine("turno dalle 22 alle 6"))
        assertEquals("festa | 2027-01-14..2027-01-15 18:00-02:00", writtenLine("festa dalle 6 alle 2"))
        assertEquals("festa | 2027-01-14..2027-01-15 18:00-02:00", writtenLine("festa dalle 6 alle 02:00"))
        assertEquals("cena | 2027-01-14..2027-01-15 20:00-00:00", writtenLine("cena dalle 20 a mezzanotte"))
        // Two numbers and a dash right after a day are hours too; not where the second before the first is no hour («3-1» is a score).
        assertEquals("riunione | 2027-01-18 09:00-11:00", writtenLine("riunione lunedì 9-11"))
        assertEquals("riunione | 2027-01-15 09:00-11:00", writtenLine("riunione domani 9-11"))
        assertEquals("lezione | 2027-01-14 14:00-16:00", writtenLine("lezione giovedì 14-16"))
        assertEquals("visita | 2027-01-18 15:00-16:00", writtenLine("visita lunedì 3-4"))
        assertEquals("turno | 2027-01-16..2027-01-17 22:00-06:00", writtenLine("turno sabato 22-6"))
        assertEquals("partita 3-1 | 2027-01-17", writtenLine("partita domenica 3-1"))
        assertEquals("-", writtenLine("palestra 10-12"))
        // From an hour alone: the begin.
        assertEquals("riunione | 2027-01-15 09:00", writtenLine("riunione dalle 9"))
        // Up to an hour alone is not enough.
        assertEquals("-", writtenLine("riunione fino alle 17"))
        assertEquals("riunione | 2027-01-14 11:00-13:00", writtenLine("riunione alle 11 fino alle 13"))
    }

    @Test
    fun `how long it lasts`() {
        assertEquals("riunione | 2027-01-14 15:00-17:00 (120m)", writtenLine("riunione alle 15 per due ore"))
        assertEquals("yoga | 2027-01-15 07:00-08:30 (90m)", writtenLine("yoga domani alle 7 per 90 minuti"))
        assertEquals("yoga | 2027-01-15 07:00-08:30 (90m)", writtenLine("yoga domani alle 7 per un'ora e mezza"))
        assertEquals("meeting | 2027-01-14 14:00-15:30 (90m)", writtenLine("meeting at 2 for an hour and a half"))
        assertEquals("ferie | 2027-01-18..2027-01-31", writtenLine("ferie da lunedì per due settimane"))
        assertEquals("ferie | 2027-01-15..2027-01-19", writtenLine("ferie da domani per 5 giorni"))
        // How long, and no when: nothing.
        assertEquals("-", writtenLine("ferie per tre giorni"))
        assertEquals("-", writtenLine("yoga per un'ora"))
        // Hours and whole days don't go together.
        assertEquals("-", writtenLine("ferie domani alle 15 per tre giorni"))
    }

    @Test
    fun `from now`() {
        assertEquals("chiamare Luca | 2027-01-14 12:30", writtenLine("chiamare Luca fra due ore"))
        assertEquals("chiamare Luca | 2027-01-14 10:40", writtenLine("chiamare Luca tra 10 minuti"))
        assertEquals("chiamare Luca | 2027-01-14 11:00", writtenLine("chiamare Luca tra mezz'ora"))
        assertEquals("call Bob | 2027-01-14 11:00", writtenLine("call Bob in half an hour"))
        assertEquals("chiamare Luca | 2027-01-17", writtenLine("chiamare Luca tra tre giorni"))
        assertEquals("chiamare Luca | 2027-01-21", writtenLine("chiamare Luca tra una settimana"))
        assertEquals("chiamare Luca | 2027-02-14", writtenLine("chiamare Luca tra un mese"))
        assertEquals("chiamare Luca | 2027-01-17 15:00", writtenLine("chiamare Luca tra tre giorni alle 15"))
        // From now and another day can't both be.
        assertEquals("-", writtenLine("chiamare Luca tra due ore domani"))
        // Over midnight, the next day.
        assertEquals("chiamare Luca | 2027-01-15 01:30", writtenLine("chiamare Luca tra due ore", at = "2027-01-14T23:30"))
        // No further than a year that is written can be: ten years.
        assertEquals("rinnovare il passaporto | 2037-01-14", writtenLine("rinnovare il passaporto tra 10 anni"))
        for (typed in listOf("chiamare Luca tra 11 anni", "chiamare Luca tra 99 anni", "chiamare Luca tra 9999 anni", "chiamare Luca tra 9999 settimane"))
            assertEquals(typed, "-", writtenLine(typed))
    }

    @Test
    fun `from now and how long, with the minutes after the hours, or quarters of an hour`() {
        val at = "2026-12-28T22:00"
        // The minutes after the hours, or quarters of one, as a voice says them: never «e un quarto» in the title, and an hour too early.
        assertEquals("chiamare Luca | 2026-12-28 23:15", writtenLine("chiamare Luca tra un'ora e un quarto", at))
        assertEquals("chiamare Luca | 2026-12-28 23:20", writtenLine("chiamare Luca tra 1 ora e 20 minuti", at))
        assertEquals("chiamare Luca | 2026-12-28 23:20", writtenLine("chiamare Luca tra un'ora e 20", at))
        assertEquals("chiamare Luca | 2026-12-28 23:20", writtenLine("chiamare Luca tra un'ora e venti", at))
        // A number alone is minutes where it ends what is said, or only what is said for kindness comes after it.
        assertEquals("chiamare Luca | 2026-12-28 23:20", writtenLine("chiamare Luca tra un'ora e venti per favore", at))
        assertEquals("Chiamare Luca | 2026-12-28 23:20", writtenLine("Chiamare Luca tra un'ora e venti, grazie.", at))
        assertEquals("call Sam | 2026-12-28 23:20", writtenLine("call Sam in an hour and twenty please", at))
        // So that it is about then, and «ok», as a voice ends what it asks: they stay in the title, as after «e mezza».
        assertEquals("chiamare Luca circa | 2026-12-28 23:20", writtenLine("chiamare Luca tra un'ora e venti circa", at))
        assertEquals("chiamare Luca più o meno | 2026-12-28 23:20", writtenLine("chiamare Luca tra un'ora e venti più o meno", at))
        assertEquals("chiamare Luca ok | 2026-12-28 23:20", writtenLine("chiamare Luca tra un'ora e venti ok", at))
        assertEquals("Chiamare Luca circa | 2026-12-28 23:20", writtenLine("Chiamare Luca tra un'ora e venti circa, grazie.", at))
        assertEquals("call Sam or so | 2026-12-28 23:20", writtenLine("call Sam in an hour and twenty or so", at))
        assertEquals("chiamare Luca circa | 2026-12-28 23:30", writtenLine("chiamare Luca tra un'ora e mezza circa", at))
        assertEquals("chiamare Luca | 2026-12-29 00:15", writtenLine("chiamare Luca tra due ore e un quarto", at))
        assertEquals("chiamare Luca | 2026-12-29 00:45", writtenLine("chiamare Luca tra 2 ore e tre quarti", at))
        assertEquals("chiamare Luca | 2026-12-28 23:01", writtenLine("chiamare Luca tra un'ora e un minuto", at))
        assertEquals("call Sam | 2026-12-28 23:20", writtenLine("call Sam in an hour and twenty minutes", at))
        assertEquals("call Sam | 2026-12-28 23:15", writtenLine("call Sam in an hour and a quarter", at))
        assertEquals("call Sam | 2026-12-28 23:05", writtenLine("call Sam in an hour and 5 minutes", at))
        assertEquals("Ricordami di chiamare Luca | 2026-12-28 23:15", writtenLine("Ricordami di chiamare Luca tra un'ora e un quarto.", at))
        assertEquals("riunione | 2026-12-29 10:00-11:15 (75m)", writtenLine("riunione domani alle 10 per un'ora e un quarto", at))
        assertEquals("meeting | 2026-12-29 10:00-11:15 (75m)", writtenLine("meeting tomorrow at 10 for an hour and a quarter", at))
        assertEquals("riunione | 2026-12-29 10:00-11:20 (80m)", writtenLine("riunione domani alle 10 per 1 ora e 20 minuti", at))
        // Quarters of an hour alone.
        assertEquals("chiamare Luca | 2026-12-28 22:15", writtenLine("chiamare Luca tra un quarto d'ora", at))
        assertEquals("chiamare Luca | 2026-12-28 22:45", writtenLine("chiamare Luca tra tre quarti d'ora", at))
        assertEquals("call Sam | 2026-12-28 22:15", writtenLine("call Sam in a quarter of an hour", at))
        assertEquals("call Sam | 2026-12-28 22:15", writtenLine("call Sam in a quarter hour", at))
        assertEquals("riunione | 2026-12-29 10:00-10:15 (15m)", writtenLine("riunione domani alle 10 per un quarto d'ora", at))
        assertEquals("meeting | 2026-12-29 10:00-10:15 (15m)", writtenLine("meeting tomorrow at 10 for a quarter of an hour", at))
        // «In», which is English, before Italian quarters says how long something takes, and when it is nothing.
        for (typed in listOf("Faccio i compiti in un quarto d'ora", "chiamare Luca in tre quarti d'ora", "Lezione di yoga in un quarto d'ora"))
            assertEquals(typed, "-", writtenLine(typed, at))
        // What follows the hours with «e» and is not their minutes: nothing, rather than a wrong hour and «e 20 persone» in the title.
        for (typed in listOf(
            "cena tra un'ora e 20 persone", "chiamare Luca tra un'ora e 3 giorni", "chiamare Luca tra un'ora e 90 minuti", "chiamare Luca tra un'ora e un po'",
            "chiamare Luca tra un'ora e una telefonata", "cena tra un'ora e tre amici", "dinner in an hour and two friends",
            "chiamare Luca tra 1 ora e 1 secondo", "chiamare Luca tra un'ora e 20 30", "cena tra un'ora e 20 €", "chiamare Luca tra un'ora e 20 + 5",
            "chiamare Luca tra un'ora e venti circa per la cena", "cena tra un'ora e venti circa persone",
        ))
            assertEquals(typed, "-", writtenLine(typed, at))
        // As before: the half, and the hours alone.
        assertEquals("chiamare Luca | 2026-12-28 23:30", writtenLine("chiamare Luca tra un'ora e mezza", at))
        assertEquals("riunione | 2026-12-29 10:00-12:00 (120m)", writtenLine("riunione domani alle 10 per 2 ore", at))
    }

    @Test
    fun `how often it repeats`() {
        assertEquals("yoga | 2027-01-18 FREQ=WEEKLY;BYDAY=MO", writtenLine("yoga ogni lunedì"))
        assertEquals("yoga | 2027-01-14 FREQ=WEEKLY;BYDAY=MO,TH", writtenLine("yoga ogni giovedì e lunedì"))
        assertEquals("yoga | 2027-01-14 21:00 FREQ=WEEKLY;BYDAY=TH", writtenLine("yoga ogni giovedì alle 21"))
        assertEquals("yoga | 2027-01-21 09:00 FREQ=WEEKLY;BYDAY=TH", writtenLine("yoga ogni giovedì alle 9"))
        assertEquals("affitto | 2027-01-14 FREQ=MONTHLY", writtenLine("affitto ogni mese"))
        assertEquals("affitto | 2027-02-05 FREQ=MONTHLY", writtenLine("affitto il 5 di ogni mese"))
        assertEquals("riunione | 2027-01-14 FREQ=WEEKLY;INTERVAL=2", writtenLine("riunione ogni due settimane"))
        assertEquals("review | 2027-01-14 FREQ=WEEKLY;INTERVAL=2", writtenLine("review every other week"))
        assertEquals("piante | 2027-01-14 FREQ=DAILY;INTERVAL=3", writtenLine("piante ogni 3 giorni"))
        assertEquals("compleanno | 2027-03-03 FREQ=YEARLY", writtenLine("compleanno ogni anno il 3 marzo"))
        assertEquals("pillola | 2027-01-15 08:00 FREQ=DAILY", writtenLine("pillola ogni giorno alle 8"))
        // A range and a repeat don't go together.
        assertEquals("-", writtenLine("ferie dal 3 al 10 agosto ogni anno"))
        // Two ways of repeating can't both be.
        assertEquals("-", writtenLine("yoga ogni lunedì ogni mese"))
    }

    @Test
    fun `small readings that were wrong`() {
        // «il giovedì» with an hour is every Thursday, as with «alle»; with a day of the month, one.
        assertEquals("lezione | 2027-01-14 16:30 FREQ=WEEKLY;BYDAY=TH", writtenLine("lezione il giovedì 16:30"))
        assertEquals("lezione | 2027-01-14 16:30 FREQ=WEEKLY;BYDAY=TH", writtenLine("lezione il giovedì alle 16:30"))
        assertEquals("lezione | 2027-01-18", writtenLine("lezione il lunedì 18"))
        // «il primo» is of the month, where nothing after it makes it the first of something else.
        assertEquals("affitto | 2027-02-01", writtenLine("affitto il primo"))
        assertEquals("pagare | 2027-02-01 10:00", writtenLine("pagare il primo alle 10"))
        assertEquals("pay rent | 2027-02-01", writtenLine("pay rent on the first"))
        assertEquals("cena il primo piatto | 2027-01-14 20:00", writtenLine("cena il primo piatto alle 20"))
        // «il primo pomeriggio» is early in the afternoon
        assertEquals("riunione il primo pomeriggio | 2027-01-18", writtenLine("riunione il primo pomeriggio di lunedì"))
        assertEquals("-", writtenLine("riunione il primo pomeriggio"))
        // A price, a version; the hour of a train.
        assertEquals("-", writtenLine("costa 12.50"))
        assertEquals("-", writtenLine("versione 2.15"))
        assertEquals("Treno Roma | 2027-01-15 07:10", writtenLine("Treno Roma 7.10 domani"))
        // «7.10» with no word before it is an hour also where the words wake somebody; not where a wake is for somebody who has died, or
        // where the alarms are checked.
        assertEquals("wake me up | 2027-01-15 07:10", writtenLine("wake me up 7.10"))
        assertEquals("metti le sveglie | 2027-01-15 06:40", writtenLine("metti le sveglie 6.40"))
        assertEquals("metti le sveglie molto molto presto | 2027-01-15 06:40", writtenLine("metti le sveglie molto molto presto 6.40"))
        assertEquals("-", writtenLine("funeral wake 7.10"))
        assertEquals("-", writtenLine("the wake 6.40"))
        assertEquals("-", writtenLine("check alarms 7.10"))
    }

    @Test
    fun `the title keeps its capitals and its accents, and loses only the words that joined a date`() {
        assertEquals("Caffè con Niccolò | 2027-01-14 15:00", writtenLine("Caffè con Niccolò alle 15"))
        assertEquals("Cena, con Luca | 2027-01-15", writtenLine("Cena, domani, con Luca"))
        assertEquals("Cena | 2027-01-15 20:00", writtenLine("Cena (domani alle 20)"))
        assertEquals("Dentista | 2027-01-15 15:00", writtenLine("Dentista - domani 15:00"))
        assertEquals("dentista | 2027-01-15 15:00", writtenLine("domani alle 15: dentista"))
        assertEquals("la riunione | 2027-01-15 09:00", writtenLine("la riunione di domani alle 9"))
        assertEquals("compleanno di Marco | 2027-02-12", writtenLine("compleanno di Marco il 12"))
        assertEquals("cena da Mario | 2027-01-15 20:00", writtenLine("cena da Mario venerdì alle 20"))
        assertEquals("pagare l'affitto | 2027-02-01", writtenLine("pagare l'affitto il primo del mese"))
        assertEquals("party | 2027-01-15", writtenLine("tomorrow's party"))
        assertEquals("meeting | 2027-01-19 15:00", writtenLine("Tuesday's meeting at 3"))
        // More spaces are one, and none at the ends.
        assertEquals("cena | 2027-01-15 20:00", writtenLine("  cena   domani   alle  20  "))
        assertEquals("cena con Luca | 2027-01-15", writtenLine("cena con  Luca domani"))
    }

    @Test
    fun `the full stop that ends a sentence is not of the title, the dots of a word shortened and of an initial are`() {
        // As a voice writes what is said.
        assertEquals("Dentista | 2027-01-19 15:00", writtenLine("Dentista martedì alle 15."))
        assertEquals("Metti la sveglia | 2027-01-15 07:00", writtenLine("Metti la sveglia alle 7."))
        assertEquals("dentista | 2027-01-15 15:00", writtenLine("domani alle 15 dentista."))
        assertEquals("Dentista con Marco | 2027-01-15 15:00", writtenLine("Dentista con Marco domani alle 15 ."))
        assertEquals("Dentista | 2027-01-15 15:00", writtenLine("Dentista, domani alle 15."))
        assertEquals("Dentista | 2027-01-15 15:00", writtenLine("Dentista domani alle 15;"))
        assertEquals("Dentista | 2027-01-15 15:00", writtenLine("Dentista domani alle 15,"))
        // What says when first, as a voice writes it: the sign that ends its sentence goes with it, and the title does not begin with
        // it; not where the sign begins a name.
        assertEquals("Dentista | 2027-01-15 15:00", writtenLine("Domani alle 15. Dentista."))
        assertEquals("Cena con Anna | 2027-01-14 20:00", writtenLine("Stasera alle 20! Cena con Anna."))
        assertEquals("Dentist | 2027-01-15 15:00", writtenLine("Tomorrow at 3pm. Dentist."))
        assertEquals("dentista | 2027-01-15 15:00", writtenLine("Domani alle 15... dentista"))
        assertEquals(".NET meetup | 2027-01-15 18:00", writtenLine("domani alle 18 .NET meetup"))
        // A word shortened, an initial, the dots.
        assertEquals("visita dal dott. | 2027-01-15 15:00", writtenLine("domani alle 15 visita dal dott."))
        assertEquals("visita dal dott. | 2027-01-15 15:00", writtenLine("visita dal dott. domani alle 15"))
        assertEquals("cena con Marco B. | 2027-01-15 20:00", writtenLine("cena con Marco B. domani alle 20"))
        assertEquals("riunione con Acme S.p.A. | 2027-01-15 10:00", writtenLine("riunione domani alle 10 con Acme S.p.A."))
        assertEquals("cena... | 2027-01-15 20:00", writtenLine("cena domani alle 20..."))
        assertEquals("cena… | 2027-01-15 20:00", writtenLine("cena domani alle 20…"))
        // And in the middle a full stop is what was typed.
        assertEquals("Cena. Poi cinema | 2027-01-15 20:00", writtenLine("Cena. Poi cinema domani alle 20"))
    }

    @Test
    fun `what is said for kindness at the two ends is not of the title, where it is kindness and something is left`() {
        fun title(typed: String) = writtenLine(typed).substringBefore(" | ")
        for ((typed, wanted) in listOf(
            "sveglia Anna alle 7 grazie" to "sveglia Anna", "dentista martedì alle 15 per favore" to "dentista", "please dinner with Sam at 8" to "dinner with Sam",
            "Please dinner with Sam at 8" to "dinner with Sam", "Per favore cena con Sam alle 8" to "cena con Sam", "per favore, cena alle 8" to "cena",
            "per favore dentista alle 15 grazie" to "dentista", "domani per favore dentista alle 15" to "dentista", "cena alle 20, grazie" to "cena",
            "Dentista martedì alle 15, grazie." to "Dentista", "dentista alle 15 grazie mille" to "dentista", "dinner at 8 thank you" to "dinner",
            "lezione alle 15 please" to "lezione", "cena alle 20 thanks" to "cena", "Madonna delle Grazie alle 10 grazie" to "Madonna delle Grazie",
            // The sign that ends their sentence goes with them, as a voice writes it: the title does not begin with it.
            "Per favore. Riunione alle 15" to "Riunione", "Please. Dinner with Sam at 8." to "Dinner with Sam", "Please! Dinner at 8" to "Dinner",
            "Per favore? Cena alle 20" to "Cena", "per favore... cena alle 20" to "cena", "per favore… cena alle 20" to "cena",
            // At the end, with the sign that ends them, and after one that ends the sentence before them.
            "cena alle 20, grazie!" to "cena", "riunione alle 15 per favore!" to "riunione", "dinner at 8, thanks!" to "dinner",
            "Dentista domani alle 15. Grazie." to "Dentista", "dinner at 8. Thank you!" to "dinner", "cena alle 20, grazie mille!!" to "cena",
            "dentista alle 15 per favore?" to "dentista", "Cena alle 20! Grazie" to "Cena!", "cena alle 20, grazie…" to "cena",
            // With a capital that a sentence gives them, or all of them in capitals, or not each word with its capital.
            "Cena alle 20. Grazie" to "Cena", "CENA ALLE 20 GRAZIE" to "CENA", "cinema alle 21 Thank you" to "cinema",
        )) assertEquals(typed, wanted, title(typed))
        // In the middle they stay; at the end next to the rest, where they say something: a name, what is said, how a trip is; at the
        // start where they begin a name, with their capitals; alone.
        for ((typed, wanted) in listOf(
            "Thank you party at 8" to "Thank you party", "Grazie a tutti alle 20" to "Grazie a tutti", "festa per favore no alle 20" to "festa per favore no",
            "cena per favore alle 20" to "cena per favore", "visita a Santa Maria delle Grazie sabato alle 10" to "visita a Santa Maria delle Grazie",
            "sabato alle 10 visita a Santa Maria delle Grazie" to "visita a Santa Maria delle Grazie", "viaggio per piacere domani alle 9" to "viaggio per piacere",
            "party to say thank you at 8" to "party to say thank you", "dinner to give thanks at 8" to "dinner to give thanks",
            "festa per dire grazie alle 20" to "festa per dire grazie", "Please Please Me alle 21" to "Please Please Me", "Please Like Me alle 21" to "Please Like Me",
            "Per Favore Ristorante alle 20" to "Per Favore Ristorante", "please please dinner at 8" to "please please dinner", "grazie alle 20" to "grazie",
            "per favore alle 20" to "per favore", "thank you at 8" to "thank you",
            // A sign of their own stays where they stay, and where there are none.
            "festa alle 20!" to "festa!", "festa per dire grazie alle 20!" to "festa per dire grazie!", "grazie! alle 20" to "grazie!",
            "visita dal dott. Grazie alle 10" to "visita dal dott. Grazie",
            // At the end too where each of their words has its capital, as in a name, and no sentence ends before them.
            "cinema alle 21 Thank You" to "cinema Thank You", "spettacolo alle 21 Grazie" to "spettacolo Grazie", "film alle 21: Thank You" to "film: Thank You",
            "messa domenica alle 10 Grazie" to "messa Grazie",
        )) assertEquals(typed, wanted, title(typed))
    }

    @Test
    fun `the words are the same with or without accents and capitals`() {
        for (typed in listOf("cena domani alle 20", "CENA DOMANI ALLE 20", "cena Domani Alle 20", "cena DOMANI alle 20"))
            assertEquals(typed, "20:00", writtenLine(typed).substringAfterLast(' '))
        for (typed in listOf("dentista martedì", "dentista martedi", "dentista Martedi'", "dentista MARTEDÌ", "dentista marted\u0069\u0300"))
            assertEquals(typed, "2027-01-19", writtenLine(typed).substringAfterLast(' '))
    }

    @Test
    fun `nothing where an event may not be meant`() {
        // A day or an hour alone has no title: what is looked for is the day.
        for (typed in listOf("domani", "oggi", "stasera", "alle 15", "il 12", "12 gennaio", "lunedì", "tomorrow at 3", "dal 3 al 10 agosto"))
            assertEquals(typed, "-", writtenLine(typed))
        // The words of the search for the events look for them.
        for (typed in listOf("impegni domani", "agenda domani", "appuntamenti lunedì", "calendario 12 gennaio", "events tomorrow"))
            assertEquals(typed, "-", writtenLine(typed))
        // A number is an hour or a day only where something says so.
        for (typed in listOf("Formula 1", "Apollo 13", "Windows 11", "Blade Runner 2049", "iPhone 15", "Android 17", "COVID-19", "mp3"))
            assertEquals(typed, "-", writtenLine(typed))
        // Of something else: money, sums, units, fractions, telephones, streets, verses.
        val others = listOf(
            "100 euro", "costa 3.50", "caffè 1.99", "€12.50", "3×4", "3x4", "15 minuti di yoga", "yoga 15 minuti", "sconto 50%",
            "1/2 kg di farina", "3/4 di latte", "1/2 cup sugar", "16:9", "333 1234567", "+39 333 1234567", "02 1234 5678",
            "347.123.4567", "via 20 settembre", "piazza 4 novembre", "1° piano", "5th Avenue", "John 3:16", "il 3 per cento",
            "alle 5 persone", "da 3 a 5 persone",
        )
        for (typed in others) assertEquals(typed, "-", writtenLine(typed))
        // Names with a day in them: songs, holidays, a surname, an app.
        val names = listOf(
            "venerdì 17", "Marzo", "Paolo Marzo", "Ruby Tuesday", "Manic Monday", "Black Friday", "martedì grasso", "venerdì santo",
            "Domenica delle palme", "Il sabato del villaggio", "Mezzogiorno di fuoco", "High Noon", "Friday I'm in Love",
            "Domani è un altro giorno", "Tomorrow Never Dies", "Monday.com", "Friday Night Funkin'", "farmacia h24", "aperto 7/7",
        )
        for (typed in names) assertEquals(typed, "-", writtenLine(typed))
        // A name in an event is the title.
        assertEquals("Ruby Tuesday | 2027-01-15", writtenLine("Ruby Tuesday domani"))
        assertEquals("Marzo | 2027-01-15", writtenLine("Marzo domani"))
    }

    @Test
    fun `a date in letters after the word of a street is its name, and only that`() {
        for (typed in listOf("via 20 settembre", "piazza 4 novembre", "piazza 1° maggio", "piazza primo maggio", "viale 25 aprile"))
            assertEquals(typed, "-", writtenLine(typed))
        assertEquals("cena in via 20 settembre | 2027-01-15 20:00", writtenLine("cena in via 20 settembre domani alle 20"))
        // The days after them are days: on Monday 22 February, at five past seven.
        val monday = "2027-02-22T07:05"
        assertEquals("aperitivo in piazza | 2027-02-23 19:00", writtenLine("aperitivo in piazza domani alle 19", at = monday))
        assertEquals("mercatino in piazza | 2027-02-27 10:00", writtenLine("mercatino in piazza sabato alle 10", at = monday))
        assertEquals("mercatino in piazza | 2027-02-27", writtenLine("mercatino in piazza sabato", at = monday))
        assertEquals("festa al borgo | 2027-02-27 21:00", writtenLine("festa al borgo sabato alle 21", at = monday))
        assertEquals("andare via | 2027-02-23 08:00", writtenLine("andare via domani alle 8", at = monday))
        assertEquals("festa in piazza | 2027-12-31 22:00", writtenLine("festa in piazza 31/12 alle 22", at = "2027-12-20T10:00"))
    }

    @Test
    fun `two days, two hours or two ways of repeating that disagree are nothing`() {
        val typed = listOf(
            "cena domani o dopodomani", "cena lunedì martedì mercoledì", "cena il 3, il 4 e il 5 maggio", "riunione domani alle 9 e alle 15",
            "riunione domani alle 9, dopodomani alle 10, venerdì alle 11", "cena stasera alle 9 di mattina", "riunione domattina alle 15",
            "riunione stasera alle 09:00",
            // Days cut short one after the other, where only the one before the hour would be read.
            "palestra lun mer ven alle 7", "palestra lun e mer alle 7", "palestra lun, mer, ven alle 7", "palestra lun/mer/ven alle 7",
            "palestra lun-ven alle 7", "gym mon wed fri at 7am", "gym Mon/Wed at 7am", "dentista lunedì mar alle 15", "festa Ven Sab alle 22",
        )
        for (one in typed) assertEquals(one, "-", writtenLine(one))
        // Names are no days in a row: «Gio» and «Dom» after the start.
        assertEquals("cena con Gio e Dom | 2027-01-15", writtenLine("cena venerdì con Gio e Dom"))
        assertEquals("cena Gio | 2027-01-15 20:00", writtenLine("cena venerdì Gio alle 20"))
        // The same said twice is said once.
        assertEquals("cena | 2027-01-15", writtenLine("cena domani, domani"))
    }

    @Test
    fun `a longer text is not read`() {
        val long = "cena domani alle 20 " + "x".repeat(LONGEST_WRITTEN)
        assertEquals("-", writtenLine(long))
        val now = LocalDateTime.parse(WRITTEN_AT).atZone(WRITTEN_ZONE).toInstant().toEpochMilli()
        assertEquals(LONGEST_WRITTEN + 20, long.length)
        assertNull(writtenIn(long, now, WRITTEN_ZONE, Locale.ITALY))
        assertEquals("2027-01-15", writtenIn(long, now, WRITTEN_ZONE, Locale.ITALY, longest = Int.MAX_VALUE)?.first?.toString())
        assertEquals("-", writtenLine(""))
        assertEquals("-", writtenLine("   "))
    }

    @Test
    fun `a long number is no hour, and no text of digits and signs makes the reading fail`() {
        // Digits too many for an hour after «.» or «:», anywhere in the text: no hour, and nothing that can't be read.
        for (typed in listOf("pi greco 3.14159265358", "41.9027835160", "versione 1.2345678901", "2:3000000000", "cena alle 3.14159265358"))
            assertEquals(typed, "-", writtenLine(typed))
        assertEquals("cena, pi greco 3.14159265358 | 2027-01-15 20:00", writtenLine("cena domani alle 20, pi greco 3.14159265358"))
        // It is read at every letter: of texts of digits, signs and the words around them, every one as it is typed.
        val pieces = listOf(
            "0", "1", "3", "9", "12", "24", "31", "59", "60", "99", "2027", "14159265358", "3000000000", "99999999999999999999", ":", ".", "/",
            "-", ",", " ", " ", "°", "%", "€", "h", "am", "pm", "th", "alle ", "ore ", "dal ", "al ", "il ", "tra ", "e ", "per ", "the ", "at ",
            "gennaio ", "domani ", "lunedì ", "sab ", "notte ", "via ", "ogni ", "anni ", "giorno ",
        )
        val times = listOf(WRITTEN_AT, "2027-10-31T01:50", "2027-03-28T01:30", "2027-12-31T23:59", "2028-02-29T12:00")
        val random = Random(11)
        repeat(5_000) {
            val text = buildString { repeat(1 + random.nextInt(12)) { append(pieces[random.nextInt(pieces.size)]) } }
            val at = LocalDateTime.parse(times[random.nextInt(times.size)]).atZone(WRITTEN_ZONE).toInstant().toEpochMilli()
            val locale = if (random.nextBoolean()) Locale.ITALY else Locale.US
            for (end in 1..text.length) {
                val typed = text.take(end)
                val written = runCatching { writtenIn(typed, at, WRITTEN_ZONE, locale) }
                assertTrue("«$typed»: ${written.exceptionOrNull()}", written.isSuccess)
            }
        }
    }

    @Test
    fun `odd texts are read as the others`() {
        assertEquals("🎂 compleanno di Marco | 2027-02-12", writtenLine("🎂 compleanno di Marco il 12"))
        assertEquals("👨\u200D👩\u200D👧 festa | 2027-01-15 16:00", writtenLine("👨\u200D👩\u200D👧 festa domani alle 16"))
        assertEquals("cena 🍕 | 2027-01-15 20:00", writtenLine("cena domani alle 20 🍕"))
        // Right to left, and its marks.
        assertEquals("اجتماع | 2027-01-15 15:00", writtenLine("اجتماع domani alle 15"))
        assertEquals("اجتماع | 2027-01-15 15:00", writtenLine("\u202Bاجتماع\u202C domani alle 15"))
        assertEquals("ישיבה | 2027-01-15 15:00", writtenLine("ישיבה tomorrow at 3pm"))
        assertEquals("cena | 2027-01-15 20:00", writtenLine("cena\tdomani\u00A0alle\u2009 20"))
        // Only an emoji is a title.
        assertEquals("🎂 | 2027-01-15", writtenLine("🎂 domani"))
        assertEquals("-", writtenLine("!!! domani ???"))
    }

    @Test
    fun `where the clock jumps an hour is as it is after the jump`() {
        // In Rome, on 28 March 2027 the clock goes from 2 to 3.
        assertEquals("riunione | 2027-03-28 03:30", writtenLine("riunione alle 02:30", at = "2027-03-28T01:00"))
        assertEquals("riunione | 2027-03-28 03:00-04:00 (60m)", writtenLine("riunione alle 02:00 per un'ora", at = "2027-03-28T01:00"))
        assertEquals("chiamare Luca | 2027-03-28 04:30", writtenLine("chiamare Luca tra due ore", at = "2027-03-28T01:30"))
        // On 31 October 2027 it goes from 3 back to 2: two hours from half past one, half past two the second time.
        assertEquals("chiamare Luca | 2027-10-31 02:30", writtenLine("chiamare Luca tra due ore", at = "2027-10-31T01:30"))
    }
}
